package io.github.willrieske.spellcraft.morph;

import io.github.willrieske.spellcraft.Spellcraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.consume_effects.TeleportRandomlyConsumeEffect;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Changes a morphed player back, in smoke, before anything moves them: a teleport, a portal, an ender pearl or chorus
 * fruit. The smoke stays at the place the player leaves. Morph spec §6.16; Morph Part 3 spec §7.
 */
@EventBusSubscriber(modid = Spellcraft.MODID)
public final class ShellTravel {
    private ShellTravel() {}

    /**
     * Changes a morphed player back before it, or its shell, travels. {@code ServerPlayer.teleport} posts this event
     * for every teleport, in the same dimension too ({@code /tp}, ender pearls, portals), and {@code Entity.teleport}
     * posts it for a shell that stands in a portal (a riding player cannot use one). The changed-back player then
     * travels as vanilla moves any player; a shell is discarded when its player changes back, so it does not travel.
     * Runs last, and not for an event another mod canceled. Morph spec §6.16; Morph Part 3 spec §7.
     *
     * <p>Limits, reported to Will, with no rule added in Part 1: a portal reaches this event only if the shell passes
     * {@code canUsePortal(false)} and {@code canTeleport}. Dragon and wither shells never do
     * ({@code EnderDragon.java:879-881}, {@code WitherBoss.java:558-560}) and a heart-bound Creaking does not
     * ({@code Creaking.java:351}): no event fires and the rider stays in. The End's exit is no limit: it never
     * reaches this event for a rider who has not seen the credits ({@code EndPortalBlock.java:54-60},
     * {@code Entity.java:2740-2744}, {@code Entity.java:3346-3353}), so {@link #onShellTick} changes that rider back,
     * unless the shell is a kind that cannot use a portal at all.
     *
     * @param event the travel about to happen
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onTravel(EntityTravelToDimensionEvent event) {
        releaseBeforeTravel(event.getEntity());
    }

    /**
     * Lets a rider out before a command, an ender pearl or chorus fruit teleports it. Chorus fruit moves the player
     * without {@code ServerPlayer.teleport}, so only this event sees it. Only a player's own teleport counts: the same
     * event also fires for a shell's own teleport (an Enderman hurt by fire, a fall or an arrow; a shulker), where
     * vanilla carries the rider along, and a shell that travels by {@code /tp} or a portal reaches {@link #onTravel}
     * through {@code Entity.teleport}. Runs last, and not for a canceled event.
     *
     * <p>The event comes before the later failure points, so a try that is refused afterwards (an out-of-bounds
     * {@code /tp}, a pearl whose travel another mod cancels) leaves a player changed back who did not move. That is
     * within the spec ("change the player back first"); do not move the release later.
     *
     * <p>Chorus fruit is the exception to "first": vanilla tests the landing spot against the player's box before it
     * posts this event, so {@link #onItemUseTick} releases the rider a step earlier. Here it only catches what that
     * misses: a teleporting consumable with no eating time, and any other item that teleports. For those the spot has
     * been tested with the rider's 0.1 box, and the player can end inside blocks at full size (docs/api-notes.md §29,
     * Chorus fruit). Morph spec §6.16; Morph Part 3 spec §7.
     *
     * @param event the teleport about to happen (every kind of {@code EntityTeleportEvent})
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onTeleport(EntityTeleportEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            changeBackIfIn(player);
        }
    }

    /**
     * Lets a rider out on the last tick of eating a food that teleports it at random (chorus fruit), before the effect
     * runs. Vanilla tests the landing spot against the player's current box, and only then posts the teleport event
     * {@link #onTeleport} listens to ({@code LivingEntity.checkPositionAndTeleport},
     * {@code LivingEntity.java:3838-3862}): a rider still 0.1 wide would be moved to a spot that only a box that small
     * fits, then grow there. The consume effects run inside {@code finishUsingItem}, before
     * {@code LivingEntityUseItemEvent.Finish} is posted, so this tick event is the last one ahead of the spot test. It
     * fires only on the tick that finishes the item (a duration of 1 or less), so a half-eaten fruit does not end the
     * morph. The release comes one step before the teleport effect runs, so if no landing spot is found or a listener
     * cancels the teleport, the morph has ended with no teleport. A consumable with no eating time never posts it
     * (docs/api-notes.md §29, Chorus fruit); {@link #onTeleport} stays as the fallback for that and for every other
     * item that teleports. Morph spec §6.16; Morph Part 3 spec §7.
     *
     * @param event a tick of a living entity's use of an item
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onItemUseTick(LivingEntityUseItemEvent.Tick event) {
        if (event.getEntity() instanceof ServerPlayer player
                && event.getDuration() <= 1
                && teleportsRandomly(event.getItem())) {
            changeBackIfIn(player);
        }
    }

    /** Whether eating {@code stack} runs a random teleport ({@code TeleportRandomlyConsumeEffect}). */
    private static boolean teleportsRandomly(ItemStack stack) {
        Consumable consumable = stack.get(DataComponents.CONSUMABLE);
        return consumable != null
                && consumable.onConsumeEffects().stream().anyMatch(TeleportRandomlyConsumeEffect.class::isInstance);
    }

    /**
     * Changes a rider back when its shell touches an End portal block in the End and the rider has not seen the
     * credits, so the player then stands in the portal themself and vanilla shows the credits
     * ({@code EndPortalBlock.entityInside}). A shell never does: it is a passenger's vehicle, whose portal use
     * vanilla refuses ({@code Entity.canTeleport} says no while a passenger has not seen the credits). Server side
     * only; the dimension is tested first, so the rest costs nothing elsewhere. Its order against {@code
     * Morphing.onShellTick} and {@code MorphChange.onShellTick} does not matter: each starts by asking
     * {@code Shells.riderOf}, which is empty once any of them has changed the rider back. Morph spec §6.16; Morph Part
     * 3 spec §7.
     *
     * @param event the end of any entity's tick
     */
    @SubscribeEvent
    public static void onShellTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof Mob shell
                && shell.level() instanceof ServerLevel level
                && level.dimension().equals(Level.END)
                && Shells.isShell(shell)
                && Shells.riderOf(shell) instanceof ServerPlayer rider) {
            leaveAtTheEndExit(shell, rider);
        }
    }

    /**
     * Changes {@code rider} back, with smoke, if it has not seen the credits, the shell can use a portal at all
     * ({@code canUsePortal(false)}: a dragon, a wither and a heart-bound creaking cannot) and the box of a standing
     * player at the shell's feet meets an End portal block: where the player would stand in the portal themself.
     * Public so a GameTest can drive it outside the End; {@link #onShellTick} calls it in the End only.
     *
     * @param shell the shell the rider is in
     * @param rider the rider
     * @return true if the rider was changed back
     */
    public static boolean leaveAtTheEndExit(Mob shell, ServerPlayer rider) {
        if (rider.seenCredits || !shell.canUsePortal(false) || !touchesAnEndPortal(shell, rider)) {
            return false;
        }
        Morphing.changeBack(rider);
        return true;
    }

    /**
     * Whether the box of a standing {@code rider} at the feet of {@code shell} meets the shape of an End portal block.
     */
    private static boolean touchesAnEndPortal(Mob shell, ServerPlayer rider) {
        AABB box = rider.getDimensions(Pose.STANDING).makeBoundingBox(shell.position());
        for (BlockPos pos : BlockPos.betweenClosed(
                BlockPos.containing(box.getMinPosition()), BlockPos.containing(box.getMaxPosition()))) {
            BlockState state = shell.level().getBlockState(pos);
            if (state.is(Blocks.END_PORTAL)
                    && Shapes.joinIsNotEmpty(
                            state.getShape(shell.level(), pos).move(pos), Shapes.create(box), BooleanOp.AND)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Lets out the player who travels, or the rider of the shell that does.
     *
     * @param traveler the entity that is about to travel
     */
    private static void releaseBeforeTravel(Entity traveler) {
        if (traveler instanceof ServerPlayer player) {
            changeBackIfIn(player);
        } else if (Shells.riderOf(traveler) instanceof ServerPlayer rider) {
            changeBackIfIn(rider);
        }
    }

    /**
     * Changes {@code player} back with smoke if they are in a shell; does nothing for a player in no shell.
     *
     * @param player the player about to travel
     */
    private static void changeBackIfIn(ServerPlayer player) {
        if (Shells.shellOf(player) != null) {
            Morphing.changeBack(player);
        }
    }
}
