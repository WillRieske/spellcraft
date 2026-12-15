package io.github.willrieske.spellcraft.morph;

import io.github.willrieske.spellcraft.Spellcraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * What makes a mob a player's shell (Morph spec §11, §14): a real mob the player sits hidden inside and steers. Later
 * tasks of this part add the steering, the mount rules, the set-up, the hit that passes to the rider and the rider's
 * size.
 *
 * <p>Morph spec §6.2.
 */
@EventBusSubscriber(modid = Spellcraft.MODID)
public final class Shells {
    private Shells() {}

    /**
     * Whether {@code entity} is a shell. True on both sides: the marker is synced. Cheap enough for the hot paths that
     * ask it for every mob every tick (a presence test, no allocation).
     *
     * @param entity any entity
     * @return true if it carries the shell marker
     */
    public static boolean isShell(Entity entity) {
        return entity.hasData(MorphAttachments.SHELL);
    }

    /**
     * Marks {@code mob} as a shell. Call it before the mob joins the level, so the marker reaches clients with the mob
     * itself (docs/api-notes.md §29, Attachment sync).
     *
     * @param mob the mob to mark
     */
    public static void mark(Mob mob) {
        mob.setData(MorphAttachments.SHELL, Boolean.TRUE);
    }

    /**
     * The player inside {@code shell}: its first passenger, if the entity is a shell and that passenger is a player.
     * The rider is never stored; it is whoever sits there. Morph spec §13 (Shell marker).
     *
     * @param shell any entity
     * @return the rider, or null
     */
    public static @Nullable Player riderOf(Entity shell) {
        return isShell(shell) && shell.getFirstPassenger() instanceof Player player ? player : null;
    }

    /**
     * The shell {@code player} sits in.
     *
     * @param player any player
     * @return the shell, or null if the player rides nothing or something that is not a shell
     */
    public static @Nullable Mob shellOf(Player player) {
        return player.getVehicle() instanceof Mob mob && isShell(mob) ? mob : null;
    }

    /**
     * Who steers {@code mob}: its rider if it is a shell with a player in it, else vanilla's answer. This ignores what
     * vanilla asks for (a saddle, a carrot on a stick, body armor, a mob passenger) and the no-AI flag, which vanilla
     * lets take the controller away. Called by {@code ShellControllerMixin} on both sides. Morph spec §6.2, §14
     * (Steering 1).
     *
     * @param mob the vehicle
     * @param vanilla what vanilla's {@code getControllingPassenger} answered
     * @return the entity that steers the mob, or null
     */
    public static @Nullable LivingEntity controller(Mob mob, @Nullable LivingEntity vanilla) {
        Player rider = riderOf(mob);
        return rider != null ? rider : vanilla;
    }

    /**
     * The input a shell moves by: its rider's strafe and forward input, unchanged (a ridden horse halves the strafe
     * and slows walking backward; a shell does neither, it walks as its rider would). On the controlling client these
     * are the keys; on the server they are 0 for a real player, and the server does not move the shell anyway
     * (docs/api-notes.md §29, Who simulates). Morph spec §6.12.
     *
     * @param rider the player in the shell
     * @return the input vector for {@code LivingEntity.travel}
     */
    public static Vec3 riddenInput(Player rider) {
        return new Vec3(rider.xxa, 0.0, rider.zza);
    }

    /**
     * Turns {@code shell} to where its rider looks (body and head at once, as a ridden horse turns) and passes the
     * rider's jump key on. Runs every tick on both sides. Morph spec §6.12.
     *
     * @param shell the shell
     * @param rider the player in it
     */
    public static void turnToRider(LivingEntity shell, Player rider) {
        shell.setYRot(rider.getYRot());
        shell.setXRot(rider.getXRot() * 0.5F);
        shell.yRotO = shell.getYRot();
        shell.yBodyRot = shell.getYRot();
        shell.yHeadRot = shell.getYRot();
        shell.setJumping(rider.isJumping());
    }

    /**
     * The speed a shell is steered at: the kind's movement-speed attribute. Not {@code getSpeed()}, which is 0 for a
     * mob whose AI does not run. Morph spec §14 (Steering 2).
     *
     * @param shell the shell
     * @return the speed for {@code LivingEntity.setSpeed}
     */
    public static float riddenSpeed(LivingEntity shell) {
        return (float) shell.getAttributeValue(Attributes.MOVEMENT_SPEED);
    }

    /**
     * The player whose dismount {@link #release} is making right now, else null: the one dismount from a live shell
     * that is allowed. Naming the player (not a bare flag) keeps every other player's shell protected during the call.
     */
    private static @Nullable ServerPlayer releasing;

    /**
     * Whether {@code player} is in a shell, so the sneak key must not ask to get off. Called by
     * {@code RiderSneakMixin}; the Mixin is applied on both sides, but its only callers (the rider's ride tick and
     * {@code ServerPlayer.tick}) run on the server in practice. Morph spec §6.14.
     *
     * @param player any player
     * @return true if the player rides a shell
     */
    public static boolean keepsRiding(Player player) {
        return shellOf(player) != null;
    }

    /**
     * Takes {@code rider} out of its shell and discards the shell (it drops nothing: a discard is not a death). The
     * player stays where it is. Does nothing for a player who is in no shell. Part 3's change back builds on this.
     * Morph spec §7.2.
     *
     * @param rider the player to let out
     */
    public static void release(ServerPlayer rider) {
        Mob shell = shellOf(rider);
        if (shell == null) {
            return;
        }
        releasing = rider;
        try {
            rider.stopRiding();
        } finally {
            releasing = null;
        }
        shell.discard();
    }

    /**
     * The mount rules, on the server (the client follows the server's passenger packets; canceling there would only
     * desync it). Refused: a rider leaving its live shell, unless {@link #release} is doing it or vanilla must be let
     * through (the rider died, became a spectator or disconnected); a rider mounting anything else; anybody mounting a
     * shell that already has a passenger; a shell mounting anything. A removed shell always lets go. Morph spec
     * §6.14, §14 (Dismount and mount rules).
     *
     * <p>Sleep is not a rule here, and Part 1 does not work around it: {@code LivingEntity.startSleeping} calls
     * {@code stopRiding()} and ignores the refusal, so a rider can start sleeping while it stays a passenger
     * ({@code LivingEntity.java:3964-3966}, {@code ServerPlayer.java:1275-1328}). Morph spec §6.14 does not mention
     * sleep; this is a finding reported to Will, pinned by {@code ShellMountGameTests}.
     *
     * @param event the mount or dismount about to happen
     */
    @SubscribeEvent
    public static void onMount(EntityMountEvent event) {
        if (event.getLevel().isClientSide()) {
            return;
        }
        Entity mounting = event.getEntityMounting();
        Entity vehicle = event.getEntityBeingMounted();
        if (event.isDismounting()) {
            if (mounting instanceof ServerPlayer player && isShell(vehicle) && mustStay(player, vehicle)) {
                event.setCanceled(true);
            }
        } else if (isShell(mounting)
                || (isShell(vehicle) && vehicle.isVehicle())
                || (mounting instanceof Player player && ridesAnotherShell(player, vehicle))) {
            event.setCanceled(true);
        }
    }

    private static boolean mustStay(ServerPlayer player, Entity shell) {
        return !player.equals(releasing)
                && shell.isAlive()
                && player.isAlive()
                && !player.isSpectator()
                && !player.hasDisconnected();
    }

    private static boolean ridesAnotherShell(Player player, Entity vehicle) {
        Mob shell = shellOf(player);
        return shell != null && !shell.equals(vehicle);
    }

    /**
     * Discards a shell that has no player in it, before its tick runs, so its own AI never gets a tick. Not at
     * {@code EntityJoinLevelEvent}: a login adds the saved shell to the level before its rider mounts it
     * (docs/api-notes.md §29, Login and logout as a rider). Server only. Morph spec §17.
     *
     * @param event the tick about to run for any entity
     */
    @SubscribeEvent
    public static void onShellTick(EntityTickEvent.Pre event) {
        Entity entity = event.getEntity();
        if (!entity.level().isClientSide() && isShell(entity) && riderOf(entity) == null) {
            entity.discard();
            event.setCanceled(true);
        }
    }

    /**
     * Lets a rider out before it, or its shell, travels. {@code ServerPlayer.teleport} posts this event for every
     * teleport, in the same dimension too ({@code /tp}, ender pearls, portals), and {@code Entity.teleport} posts it
     * for a shell that stands in a portal (a riding player cannot use one). The released player then travels as
     * vanilla moves any player; a shell is discarded by the release, so it does not travel. Runs last, and not for an
     * event another mod canceled. Morph spec §6.16.
     *
     * <p>Limits, reported to Will, with no rule added in Part 1: a portal reaches this event only if the shell passes
     * {@code canUsePortal(false)} and {@code canTeleport}. Dragon and wither shells never do
     * ({@code EnderDragon.java:879-881}, {@code WitherBoss.java:558-560}); a heart-bound Creaking does not
     * ({@code Creaking.java:351}); and the End's exit never does for a rider who has not seen the credits
     * ({@code EndPortalBlock.java:54-60}, {@code Entity.java:2740-2744}, {@code Entity.java:3346-3353}). In those
     * cases no event fires and the rider stays in.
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
     * within the spec ("change the player back first"); do not move the release later. Morph spec §6.16.
     *
     * @param event the teleport about to happen (every kind of {@code EntityTeleportEvent})
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onTeleport(EntityTeleportEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            release(player);
        }
    }

    /**
     * Lets out the player who travels, or the rider of the shell that does.
     *
     * @param traveler the entity that is about to travel
     */
    private static void releaseBeforeTravel(Entity traveler) {
        if (traveler instanceof ServerPlayer player) {
            release(player);
        } else if (riderOf(traveler) instanceof ServerPlayer rider) {
            release(rider);
        }
    }
}
