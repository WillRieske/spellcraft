package io.github.willrieske.spellcraft.morph;

import com.mojang.logging.LogUtils;
import io.github.willrieske.spellcraft.Spellcraft;
import io.github.willrieske.spellcraft.effect.CureImmune;
import io.github.willrieske.spellcraft.effect.ModEffects;
import io.github.willrieske.spellcraft.evoking.FreeSpots;
import io.github.willrieske.spellcraft.spell.rules.MorphRules;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.slf4j.Logger;

/**
 * Turning a player into a library mob and back: the request, the way in, the way out, the death of a morphed player and
 * the per-tick check that keeps a player's state, shell and borrowed body in step. Server thread only. Morph Part 3
 * spec §5, §7.
 */
@EventBusSubscriber(modid = Spellcraft.MODID)
public final class Morphing {
    /** The chat line for a mob that cannot be built here: "You cannot morph into %s here." */
    public static final String CANNOT_KEY = "message.spellcraft.morph.cannot";

    /** How far, squared, the player may be from the shell's feet before it is moved back there. */
    private static final double FEET_TOLERANCE = 1.0E-4;

    private static final Logger LOGGER = LogUtils.getLogger();

    private Morphing() {}

    /**
     * Handles a player's request for a shape: {@code wanted} names a kind, or is empty for "Yourself". Ignored unless
     * the player is alive, not a spectator, awake, has Morphation, is not in the middle of a change, is not already
     * that shape, and (for a kind) the kind is collectable and the player's library has it. Morph Part 3 spec §5; Morph
     * spec §6.1.
     *
     * @param player the requesting player
     * @param wanted the kind's id, or empty for Yourself
     */
    public static void request(ServerPlayer player, Optional<Identifier> wanted) {
        Optional<MorphState> state = player.getExistingData(MorphAttachments.MORPH_STATE);
        String refusal = refusalOf(player, state);
        if (refusal != null) {
            LOGGER.debug("Ignored a morph request from {}: {}", player.getName().getString(), refusal);
            return;
        }
        if (wanted.isEmpty()) {
            if (state.isPresent()) {
                changeBack(player);
            }
            return;
        }
        Optional<EntityType<?>> kind = BuiltInRegistries.ENTITY_TYPE.getOptional(wanted.get());
        if (kind.isEmpty() || !MorphKinds.isCollectable(kind.get())) {
            LOGGER.debug(
                    "Ignored a morph request from {}: {} is not a kind to morph into",
                    player.getName().getString(),
                    wanted.get());
            return;
        }
        if (state.map(MorphState::kind).filter(kind.get()::equals).isPresent()) {
            LOGGER.debug(
                    "Ignored a morph request from {}: already a {}",
                    player.getName().getString(),
                    wanted.get());
            return;
        }
        Optional<MorphEntry> entry =
                player.getExistingData(MorphAttachments.LIBRARY).flatMap(library -> library.get(kind.get()));
        if (entry.isEmpty()) {
            LOGGER.debug(
                    "Ignored a morph request from {}: {} is not in the library",
                    player.getName().getString(),
                    wanted.get());
            return;
        }
        morph(player, entry.get());
    }

    /** Why a request from {@code player} is ignored whatever it asks for, or null if it is not. */
    private static String refusalOf(ServerPlayer player, Optional<MorphState> state) {
        if (!player.isAlive()) {
            return "dead";
        }
        if (player.isSpectator()) {
            return "a spectator";
        }
        if (player.isSleeping()) {
            return "asleep";
        }
        if (!player.hasEffect(ModEffects.MORPHATION)) {
            return "no Morphation";
        }
        return state.flatMap(MorphState::change).isPresent() ? "in the middle of a change" : null;
    }

    /**
     * Turns {@code player} into the mob of {@code entry}: builds it at its start size, puts the player in it at the
     * feet of the shape being left (the old shell is discarded), borrows its health and armor, drops the effects it is
     * immune to (the state keeps them, for a reversal) and writes a morph state with a change at tick 0. If the mob
     * cannot be built, the level refuses to place it, or the player's mount will not let go, the player is told and
     * returns false. A refusal before the old shell is released changes nothing, except that a player who rides
     * another mount (a horse, a boat) has already got off it: the dismount is the first thing done, once the mob is
     * built, at vanilla's dismount spot. A refusal inside {@code Shells.enter}, after the old shell was released,
     * leaves the player in no shell with the old state still written; the next check changes the player back (Morph
     * Part 3 spec §11). Only a mod that cancels the join can cause the second. A mod that cancels the dismount
     * ({@code EntityMountEvent}) leaves the player on the mount, and the morph is refused. Morph Part 3 spec §5.
     *
     * @param player the morphing player
     * @param entry the mob to become
     * @return true if the player is now in the new shell
     */
    public static boolean morph(ServerPlayer player, MorphEntry entry) {
        ServerLevel level = player.level();
        Mob old = Shells.shellOf(player);
        Mob shell = entry.create(level);
        if (shell == null) {
            refuse(player, entry.kind());
            return false;
        }
        if (old == null && player.isPassenger()) {
            // A player on a horse, boat or the like gets off first, at vanilla's own dismount spot: the shell then
            // starts there and not at the seat's height (Entity.startRiding would leave the mount at the seat).
            player.stopRiding();
            if (player.isPassenger()) {
                // Another mod refused the dismount: the player is still on the mount, and a shell cannot start there.
                refuse(player, entry.kind());
                return false;
            }
        }
        Optional<MorphEntry> from = Optional.ofNullable(old).map(MorphEntry::of);
        LivingEntity leaving = old != null ? old : player;
        EntityDimensions full = shell.getDimensions(shell.getPose());
        float start =
                MorphRules.slideStartScale(leaving.getBbWidth(), leaving.getBbHeight(), full.width(), full.height());
        Shells.setScale(shell, start);
        float lift = player.getExistingData(MorphAttachments.MORPH_STATE)
                .map(MorphState::lift)
                .orElse(0.0F);
        Optional<Became> became = become(player, shell, Shells.feetOf(player), lift);
        if (became.isEmpty()) {
            refuse(player, entry.kind());
            return false;
        }
        player.setData(
                MorphAttachments.MORPH_STATE,
                new MorphState(
                        entry.kind(),
                        Optional.of(new MorphState.Change(
                                0, start, false, from, became.get().removed())),
                        became.get().lift()));
        dress(player, shell);
        return true;
    }

    /**
     * Builds the shape a reversed change goes back to: the mob of {@code entry}, at full size and with no change, at
     * the shell's feet if its whole box is free there, else at the nearest spot within 8 blocks where it is. If the mob
     * cannot be built, no spot is free or the level refuses it, the player becomes themself ({@link #end}, no smoke).
     * The effects that the change took from the player are given back once the old shape is back (or, if the player
     * becomes themself, by {@link #end}).
     *
     * <p>Runs inside the old shell's own tick, and the old shell is discarded in it (as {@link #end} does). The level
     * then reads the old shell's passengers, and the release has already emptied them, so nothing asks the rider to
     * get off the new shell; were it asked, {@code Shells.mustStay} would refuse, because the rider is alive and its
     * shell is live. Morph Part 3 spec §6 (The reversal).
     *
     * @param player the morphed player, riding the shell that was changing
     * @param entry the shape the player had before the change
     */
    public static void restore(ServerPlayer player, MorphEntry entry) {
        ServerLevel level = player.level();
        Optional<MorphState> state = player.getExistingData(MorphAttachments.MORPH_STATE);
        Mob shell = entry.create(level);
        if (shell == null) {
            LOGGER.warn("Could not rebuild {} for {}; the player becomes themself", entry.kind(), player.getName());
            end(player, false);
            return;
        }
        EntityDimensions full = shell.getDimensions(shell.getPose());
        Vec3 here = Shells.feetOf(player);
        Vec3 feet = FreeSpots.fits(level, player, full, here)
                ? here
                : FreeSpots.nearest(level, player, full, BlockPos.containing(here))
                        .map(Vec3::atBottomCenterOf)
                        .orElse(null);
        Optional<Became> became = feet == null
                ? Optional.empty()
                : become(player, shell, feet, state.map(MorphState::lift).orElse(0.0F));
        if (became.isEmpty()) {
            LOGGER.warn("Could not put {} back in {}; the player becomes themself", player.getName(), entry.kind());
            end(player, false);
            return;
        }
        player.setData(
                MorphAttachments.MORPH_STATE,
                new MorphState(entry.kind(), Optional.empty(), became.get().lift()));
        dress(player, shell);
        giveBack(
                player,
                state.flatMap(MorphState::change)
                        .map(MorphState.Change::removed)
                        .orElse(List.of()));
    }

    /**
     * Shows the player's gear on a new shell at once. The display is otherwise refreshed at the end of the shell's
     * ticks, and in its first tick a zombie with no helmet yet can catch fire in the sun. Call it after the morph state
     * is written: the state decides the extra slots. Morph Part 4 spec §5.
     */
    private static void dress(ServerPlayer player, Mob shell) {
        ShellDisplay.refresh(shell, player);
    }

    /**
     * Gives a player back the effects that a change took away, after the change ended in the old shape or the player
     * became themself. A dead player gets none. The instances themselves are given back, not copies: a copy would drop
     * the weaker effect that a stronger one of the same kind hides ({@code MobEffectInstance.hiddenEffect}). Morph
     * Part 3 spec §6 (The reversal).
     *
     * @param player the player
     * @param removed the effects the change removed
     */
    private static void giveBack(ServerPlayer player, List<MobEffectInstance> removed) {
        if (player.isAlive()) {
            removed.forEach(player::addEffect);
        }
    }

    /**
     * Forgets the curable effects that the running change took from a player, because a cure (milk, a totem) cleared
     * the player's effects: the reversal would otherwise give a cured effect back. Effects that are {@link CureImmune}
     * are kept. Does nothing for a player with no change running. Limit: {@code /effect clear <effect>} does not pass
     * the cures' one place ({@code Cures}), so it is not seen: an effect the player no longer has posts no removal
     * event, and a reversal gives it back. Morph Part 3 spec §6 (The reversal).
     *
     * @param player the player who was cured
     */
    public static void forgetCured(ServerPlayer player) {
        Optional<MorphState> state = player.getExistingData(MorphAttachments.MORPH_STATE);
        Optional<MorphState.Change> change = state.flatMap(MorphState::change);
        if (change.isEmpty()) {
            return;
        }
        List<MobEffectInstance> kept = change.get().removed().stream()
                .filter(effect -> effect.getEffect().value() instanceof CureImmune)
                .toList();
        if (kept.size() != change.get().removed().size()) {
            player.setData(
                    MorphAttachments.MORPH_STATE,
                    new MorphState(
                            state.get().kind(),
                            Optional.of(change.get().withRemoved(kept)),
                            state.get().lift()));
        }
    }

    /**
     * What a player brings out of {@link #become}.
     *
     * @param lift the lift of the new shape's health ({@link MorphState#lift})
     * @param removed the effects removed because the new kind is immune to them
     */
    private record Became(float lift, List<MobEffectInstance> removed) {}

    /**
     * Puts the player in a built mob with its health, armor and immunities. The caller writes the morph state.
     *
     * @param player the player
     * @param shell the built mob, not yet in the level
     * @param feet where the shell stands
     * @param lift the lift of the shape the player leaves ({@link MorphState#lift}), 0 for the player themself
     * @return what the player brings out, or empty if the level refused the shell
     */
    private static Optional<Became> become(ServerPlayer player, Mob shell, Vec3 feet, float lift) {
        if (!Shells.enter(player.level(), shell, player, feet)) {
            return Optional.empty();
        }
        float newLift = MorphBody.wear(player, shell, lift);
        List<MobEffectInstance> removed = new ArrayList<>();
        for (MobEffectInstance effect : List.copyOf(player.getActiveEffects())) {
            if (!canBeAffected(shell, effect)) {
                removed.add(effect);
                player.removeEffect(effect.getEffect());
            }
        }
        return Optional.of(new Became(newLift, List.copyOf(removed)));
    }

    // CommonHooks.canMobEffectBeApplied would post Applicable for the shell, which ShellEffects hands to the rider
    @SuppressWarnings("deprecation")
    private static boolean canBeAffected(Mob shell, MobEffectInstance effect) {
        return shell.canBeAffected(effect);
    }

    /**
     * Lets the player out of its shell and back to themself, leaving smoke where they stand. The one way back (Morph
     * Part 3 spec §7).
     *
     * @param player the morphed player
     */
    public static void changeBack(ServerPlayer player) {
        end(player, true);
    }

    /**
     * Ends the morph: clears the state, frees the rider, discards the shell, gives back the player's own health and
     * armor (keeping the share; a dead player stays at 0), and puts a living player where a standing player fits. A
     * living player whose change was still running (going forward or back) gets back the effects the change took
     * away; a dead player gets none. With {@code smoke} it leaves the smoke cloud at the shell's feet. Morph Part 3
     * spec §6 (The reversal), §7.
     *
     * @param player the morphed player
     * @param smoke whether to leave smoke
     */
    public static void end(ServerPlayer player, boolean smoke) {
        ServerLevel level = player.level();
        Vec3 feet = Shells.feetOf(player);
        Optional<MorphState> state = player.getExistingData(MorphAttachments.MORPH_STATE);
        boolean wasMorphed = Shells.shellOf(player) != null || state.isPresent();
        player.removeData(MorphAttachments.MORPH_STATE);
        Shells.release(player);
        MorphBody.take(player, state.map(MorphState::lift).orElse(0.0F));
        if (player.position().distanceToSqr(feet) > FEET_TOLERANCE) {
            // A shell that is already being removed (a killed dragon) was not released: the player still sits at seat
            // height, and its items would drop there.
            player.teleportTo(feet.x, feet.y, feet.z);
        }
        if (wasMorphed && player.isAlive()) {
            place(player, feet);
        }
        giveBack(
                player,
                state.flatMap(MorphState::change)
                        .map(MorphState.Change::removed)
                        .orElse(List.of()));
        if (smoke) {
            MorphSmoke.cloud(level, feet);
        }
    }

    /** Moves a player who does not fit at {@code feet} to the nearest spot where a standing player does. */
    private static void place(ServerPlayer player, Vec3 feet) {
        EntityDimensions standing = player.getDimensions(Pose.STANDING);
        if (!FreeSpots.fits(player.level(), player, standing, feet)) {
            FreeSpots.nearest(player.level(), player, standing, BlockPos.containing(feet))
                    .map(Vec3::atBottomCenterOf)
                    .ifPresent(spot -> player.teleportTo(spot.x, spot.y, spot.z));
        }
    }

    /** Tells {@code player} that a mob of {@code kind} cannot be built here. */
    private static void refuse(ServerPlayer player, EntityType<?> kind) {
        player.sendSystemMessage(Component.translatable(CANNOT_KEY, kind.getDescription()));
    }

    /**
     * The check for a rider, run at the end of its shell's tick. A rider's own tick is posted inside the shell's tick
     * of its passengers, and vanilla resets the rider's fall right after it, so a morph that ended there would lose the
     * fall the release carried over. Morph Part 3 spec §5, §7.
     *
     * @param event the end of any entity's tick
     */
    @SubscribeEvent
    public static void onShellTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof Mob shell
                && Shells.isShell(shell)
                && Shells.riderOf(shell) instanceof ServerPlayer rider) {
            check(rider);
        }
    }

    /**
     * The check for a player who is in no shell, run at the end of its own tick (a rider is checked on its shell's
     * tick, {@link #onShellTick}). Morph Part 3 spec §7.
     *
     * @param event the end of any entity's tick
     */
    @SubscribeEvent
    public static void onPlayerTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && Shells.shellOf(player) == null) {
            check(player);
        }
    }

    /**
     * The check of a living server player: a player with no state is let out of any shell and loses any borrowed body
     * (no smoke); a player with a state changes back when its shell is gone, its kind is not the state's, the player is
     * a spectator, Morphation is gone or the shell still has the slide's scale though the state has no change. Does not
     * touch a dead player. Morph Part 3 spec §7.
     */
    private static void check(ServerPlayer player) {
        if (!player.isAlive()) {
            return;
        }
        Optional<MorphState> state = player.getExistingData(MorphAttachments.MORPH_STATE);
        Mob shell = Shells.shellOf(player);
        String name = player.getName().getString();
        if (state.isEmpty()) {
            if (shell != null || MorphBody.isWorn(player)) {
                LOGGER.info(
                        "Repairing {}: no morph state, but {}",
                        name,
                        shell != null ? "in a shell" : "wearing a borrowed body");
                end(player, false);
            }
            return;
        }
        String reason = null;
        if (shell == null) {
            reason = "its shell is gone";
        } else if (shell.isRemoved()) {
            reason = "its shell was removed";
        } else if (!shell.getType().equals(state.get().kind())) {
            reason = "its shell is not a " + state.get().kind().getDescriptionId();
        } else if (player.isSpectator()) {
            reason = "it is a spectator";
        } else if (!player.hasEffect(ModEffects.MORPHATION)) {
            reason = "Morphation is gone";
        } else if (state.get().change().isEmpty() && Shells.hasScale(shell)) {
            // A change that cannot be read loads as no change; the shell would keep its start size for good. Not
            // clearScale: that would jump to full size with no room test.
            reason = "its change was lost";
        }
        if (reason != null) {
            LOGGER.info("Changing {} back: {}", name, reason);
            changeBack(player);
        }
    }

    /**
     * A morphed player's death: the shell goes, the player stands at its feet (so the items drop there) and the state
     * is cleared. Health is not touched. Lowest priority, so a death another mod cancels is not seen. Morph Part 3 spec
     * §7.
     *
     * @param event any living entity's death
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.hasData(MorphAttachments.MORPH_STATE)) {
            end(player, false);
        }
    }
}
