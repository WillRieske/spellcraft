package io.github.willrieske.spellcraft.morph;

import io.github.willrieske.spellcraft.Spellcraft;
import io.github.willrieske.spellcraft.effect.ModEffects;
import io.github.willrieske.spellcraft.evoking.FreeSpots;
import io.github.willrieske.spellcraft.spell.rules.MorphRules;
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
        if (!player.isAlive()
                || player.isSpectator()
                || player.isSleeping()
                || !player.hasEffect(ModEffects.MORPHATION)
                || state.flatMap(MorphState::change).isPresent()) {
            return;
        }
        if (wanted.isEmpty()) {
            if (state.isPresent()) {
                changeBack(player);
            }
            return;
        }
        BuiltInRegistries.ENTITY_TYPE
                .getOptional(wanted.get())
                .filter(kind -> MorphKinds.isCollectable(kind)
                        && state.map(MorphState::kind).filter(kind::equals).isEmpty())
                .flatMap(
                        kind -> player.getExistingData(MorphAttachments.LIBRARY).flatMap(library -> library.get(kind)))
                .ifPresent(entry -> morph(player, entry));
    }

    /**
     * Turns {@code player} into the mob of {@code entry}: builds it at its start size, puts the player in it at the
     * feet of the shape being left (the old shell is discarded), borrows its health and armor, drops the effects it is
     * immune to and writes a morph state with a change at tick 0. If the mob cannot be built or placed nothing changes
     * and the player is told. Morph Part 3 spec §5.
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
        Optional<MorphEntry> from = Optional.ofNullable(old).map(MorphEntry::of);
        LivingEntity leaving = old != null ? old : player;
        EntityDimensions full = shell.getDimensions(shell.getPose());
        float start =
                MorphRules.slideStartScale(leaving.getBbWidth(), leaving.getBbHeight(), full.width(), full.height());
        Shells.setScale(shell, start);
        if (!become(player, shell, Shells.feetOf(player))) {
            refuse(player, entry.kind());
            return false;
        }
        player.setData(
                MorphAttachments.MORPH_STATE,
                new MorphState(entry.kind(), Optional.of(new MorphState.Change(0, start, false, from))));
        return true;
    }

    /**
     * Builds the shape a reversed change goes back to: the mob of {@code entry}, at full size and with no change, at
     * the shell's feet if its whole box is free there, else at the nearest spot within 8 blocks where it is. If the mob
     * cannot be built, no spot is free or the level refuses it, the player becomes themself ({@link #end}, no smoke).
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
        Mob shell = entry.create(level);
        if (shell == null) {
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
        if (feet == null || !become(player, shell, feet)) {
            end(player, false);
            return;
        }
        player.setData(MorphAttachments.MORPH_STATE, new MorphState(entry.kind(), Optional.empty()));
    }

    /**
     * Puts the player in a built mob with its health, armor and immunities. The caller writes the morph state.
     *
     * @param player the player
     * @param shell the built mob, not yet in the level
     * @param feet where the shell stands
     * @return true if the player is in the shell
     */
    static boolean become(ServerPlayer player, Mob shell, Vec3 feet) {
        if (!Shells.enter(player.level(), shell, player, feet)) {
            return false;
        }
        MorphBody.wear(player, shell);
        for (MobEffectInstance effect : List.copyOf(player.getActiveEffects())) {
            if (!canBeAffected(shell, effect)) {
                player.removeEffect(effect.getEffect());
            }
        }
        return true;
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
     * armor (keeping the share; a dead player stays at 0), and puts a living player where a standing player fits. With
     * {@code smoke} it leaves the smoke cloud at the shell's feet. Morph Part 3 spec §7.
     *
     * @param player the morphed player
     * @param smoke whether to leave smoke
     */
    public static void end(ServerPlayer player, boolean smoke) {
        ServerLevel level = player.level();
        Vec3 feet = Shells.feetOf(player);
        boolean wasMorphed = Shells.shellOf(player) != null
                || player.getExistingData(MorphAttachments.MORPH_STATE).isPresent();
        player.removeData(MorphAttachments.MORPH_STATE);
        Shells.release(player);
        MorphBody.take(player);
        if (player.position().distanceToSqr(feet) > FEET_TOLERANCE) {
            // A shell that is already being removed (a killed dragon) was not released: the player still sits at seat
            // height, and its items would drop there.
            player.teleportTo(feet.x, feet.y, feet.z);
        }
        if (wasMorphed && player.isAlive()) {
            place(player, feet);
        }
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
     * a spectator or Morphation is gone. Does not touch a dead player. Morph Part 3 spec §7.
     */
    private static void check(ServerPlayer player) {
        if (!player.isAlive()) {
            return;
        }
        Optional<MorphState> state = player.getExistingData(MorphAttachments.MORPH_STATE);
        Mob shell = Shells.shellOf(player);
        if (state.isEmpty()) {
            if (shell != null || MorphBody.isWorn(player)) {
                end(player, false);
            }
        } else if (shell == null
                || shell.isRemoved()
                || !shell.getType().equals(state.get().kind())
                || player.isSpectator()
                || !player.hasEffect(ModEffects.MORPHATION)) {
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
