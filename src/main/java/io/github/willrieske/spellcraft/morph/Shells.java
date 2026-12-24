package io.github.willrieske.spellcraft.morph;

import io.github.willrieske.spellcraft.Spellcraft;
import io.github.willrieske.spellcraft.spell.rules.MorphRules;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundMoveVehiclePacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityAttachment;
import net.minecraft.world.entity.EntityAttachments;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.golem.CopperGolem;
import net.minecraft.world.entity.boss.enderdragon.DragonFlightHistory;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.living.LivingConversionEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobDespawnEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * What makes a mob a player's shell (Morph spec §11, §14): a real mob the player sits hidden inside and steers. This
 * class builds and releases a shell, and holds the rules of a shell's life: who steers it, what keeps its rider in,
 * how a hit on it reaches the rider, and the rider's and a dragon shell's size and flight.
 *
 * <p>Morph spec §6.2.
 */
@EventBusSubscriber(modid = Spellcraft.MODID)
public final class Shells {
    /**
     * The player whose dismount {@link #release} is making right now, else null: the one dismount from a live shell
     * that is allowed. Naming the player (not a bare flag) keeps every other player's shell protected during the call.
     * Server thread only: the static is shared by every level, and is safe because {@link #release} and the mount
     * event both run on the server thread.
     */
    private static @Nullable ServerPlayer releasing;

    /** How far ahead of a dragon's position its head sits ({@code EnderDragon.aiStep}). */
    private static final float DRAGON_HEAD = 6.5F;

    /** How far ahead of a dragon's position its neck sits. */
    private static final float DRAGON_NECK = 5.5F;

    /** How far ahead of a dragon's position its body part sits. */
    private static final float DRAGON_BODY = 0.5F;

    /** How far behind a dragon's position its tail starts; each tail part sits {@link #DRAGON_TAIL_STEP} further. */
    private static final float DRAGON_TAIL_ROOT = 1.5F;

    /** The distance from one tail part to the next. */
    private static final float DRAGON_TAIL_STEP = 2.0F;

    /** How far to each side of a dragon's position a wing sits. */
    private static final float DRAGON_WING = 4.5F;

    /**
     * The rider a hit on its shell is being given to right now, else null: the one hit a rider takes. Naming the rider
     * (not a bare flag) keeps every other rider protected while it is set, as {@link #releasing} does. Server thread
     * only, like {@link #releasing}.
     */
    private static @Nullable Player passingTo;

    /** A rider's width and height: small enough that nothing can click or hit it inside its shell. */
    private static final float RIDER_SIZE = 0.1F;

    /** A rider's eye height above its feet. */
    private static final float RIDER_EYE = 0.05F;

    /**
     * The damage types that hurt a rider directly when they have no attacker: starvation, poison and wither effect
     * damage, and plain magic ({@code data/spellcraft/tags/damage_type/reaches_a_rider.json}). Its drowning and
     * suffocation are not in it. Morph spec §6.15, §14 (Health and damage).
     */
    private static final TagKey<DamageType> REACHES_A_RIDER =
            TagKey.create(Registries.DAMAGE_TYPE, Spellcraft.id("reaches_a_rider"));

    /** The id of the saved scale modifier on a shell; fixed, so setting it again replaces it. */
    private static final Identifier SCALE_ID = Spellcraft.id("morph_scale");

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
     * What {@code viewer} can point at: {@code pickable}, but never the shell it sits in, nor a part of it. The rider's
     * eyes are inside its shell, and vanilla's searches count a box around the eyes as the nearest thing in sight.
     * Called by {@code OwnShellCrosshairMixin} and {@code OwnShellBoatMixin}. Morph spec §6.22.
     *
     * @param viewer whose eyes the search starts at, or null
     * @param pickable vanilla's filter
     * @return {@code pickable} itself for a viewer in no shell
     */
    public static Predicate<Entity> lookingThroughOwnShell(@Nullable Entity viewer, Predicate<Entity> pickable) {
        Mob shell = viewer instanceof Player player ? shellOf(player) : null;
        if (shell == null) {
            return pickable;
        }
        return entity -> !shell.equals(Collecting.resolve(entity)) && pickable.test(entity);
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
     * @param shell the shell
     * @param rider the player in the shell
     * @return the input vector for {@code LivingEntity.travel}; zero for a {@linkplain #isSolid solid} shell
     */
    public static Vec3 riddenInput(LivingEntity shell, Player rider) {
        return isSolid(shell) ? Vec3.ZERO : new Vec3(rider.xxa, 0.0, rider.zza);
    }

    /**
     * Whether {@code shell} is too stiff to be steered: a fully oxidized copper golem, which vanilla freezes in place
     * as a statue. Its rider can look around but not move it. Morph spec §6.21, §14 (Special kinds).
     *
     * @param shell the shell
     * @return true for a copper golem whose weather state is oxidized
     */
    public static boolean isSolid(LivingEntity shell) {
        return shell instanceof CopperGolem golem && golem.getWeatherState() == WeatheringCopper.WeatherState.OXIDIZED;
    }

    /**
     * Turns {@code shell} to where its rider looks (body and head at once, as a ridden horse turns) and passes the
     * rider's jump key on. Runs every tick on both sides. Morph spec §6.12.
     *
     * @param shell the shell
     * @param rider the player in it
     */
    public static void turnToRider(LivingEntity shell, Player rider) {
        if (isSolid(shell)) {
            shell.setJumping(false);
            return;
        }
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
     * Whether {@code mob} must not turn into a statue: a copper golem shell never does, since the statue replaces the
     * mob with a block and drops its rider out of it ({@code CopperGolem.turnToStatue} discards the mob). Called by
     * {@code ShellCopperGolemMixin}; its tarnishing is not touched. Morph spec §6.21, §14 (Special kinds).
     *
     * @param mob the copper golem that is about to roll for a statue
     * @return true if it is a shell
     */
    public static boolean blocksStatue(Mob mob) {
        return isShell(mob);
    }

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
     * Takes {@code rider} out of its shell, puts the rider at the shell's feet at a player's size and discards the
     * shell (it drops nothing: a discard is not a death). Vanilla's dismount would put the player on top of the mob;
     * the player is moved back with {@code teleportTo}, which tells the client, and keeps the fall the shell had. Does
     * nothing for a player who is in no shell, or whose shell is being removed (a removal already lets its rider go,
     * and asking again inside that dismount would run it twice). The mobs that fight the shell for the rider are
     * angry at the rider again ({@code ShellTargets.returnAll}), unless the rider is dead. Morph spec §7.2; Morph Part
     * 3 spec D8.
     *
     * @param rider the player to let out
     */
    public static void release(ServerPlayer rider) {
        Mob shell = shellOf(rider);
        if (shell == null || shell.isRemoved()) {
            return;
        }
        Vec3 feet = shell.position();
        double fall = shell.fallDistance;
        releasing = rider;
        try {
            rider.stopRiding();
        } finally {
            releasing = null;
        }
        rider.refreshDimensions();
        // Vanilla put the player on top of the mob; teleportTo tells the client, which setPos would not.
        rider.teleportTo(feet.x, feet.y, feet.z);
        rider.fallDistance = fall;
        // The rider is out, so the target event no longer redirects a mob that is pointed at it.
        ShellTargets.returnAll(shell, rider);
        shell.discard();
    }

    /**
     * Where a morph starts: the shell's position if {@code player} is in one, else the player's own.
     *
     * @param player the player who morphs
     * @return the position to build the next shell at
     */
    public static Vec3 feetOf(ServerPlayer player) {
        Mob shell = shellOf(player);
        return shell != null ? shell.position() : player.position();
    }

    /**
     * The mount rules, on the server (the client follows the server's passenger packets; canceling there would only
     * desync it). Refused: a rider leaving its live shell, unless {@link #release} is doing it or vanilla must be let
     * through (the rider died, became a spectator or disconnected); a rider mounting anything else; anybody mounting a
     * shell that already has a passenger; a shell mounting anything. A removed shell always lets go, and a shell
     * removed as killed (an ender dragon under {@code /kill}) kills the rider it lets go (§7.6). Morph spec §6.14, §14
     * (Dismount and mount rules).
     *
     * <p>Sleep is not a rule here: {@code LivingEntity.startSleeping} calls {@code stopRiding()} and ignores the
     * refusal, so a rider can start sleeping while it stays a passenger ({@code LivingEntity.java:3964-3966},
     * {@code ServerPlayer.java:1275-1328}). {@link ShellLife} relies on it: the shell lies down in the rider's bed
     * (Morph spec §6.17), pinned by {@code ShellMountGameTests}.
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
            if (mounting instanceof ServerPlayer player && isShell(vehicle)) {
                if (mustStay(player, vehicle)) {
                    event.setCanceled(true);
                } else if (vehicle.getRemovalReason() == Entity.RemovalReason.KILLED && player.isAlive()) {
                    // A shell removed as killed (/kill on an ender dragon, which removes it without a hit) kills its
                    // rider, as a hit on any other shell does (Morph spec §7.6). Entity.setRemoved sets the removal
                    // reason, then stops every passenger riding, and only then tells the level
                    // (docs/api-notes.md §29, A killed shell), so this dismount is the last point that still knows
                    // the rider.
                    player.kill(player.level());
                }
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
     * <p>Also sets a ridden dragon shell's no-AI and no-gravity flags again if something cleared them ({@code /data
     * merge}, another mod): with the flag clear, the dragon's own {@code aiStep} runs its phases and moves it on a side
     * that may not simulate it, which throws and stops the server's tick. Morph spec §14 (Special kinds); row 17 of
     * the plan's departures from the spec.
     *
     * @param event the tick about to run for any entity
     */
    @SubscribeEvent
    public static void onShellTick(EntityTickEvent.Pre event) {
        Entity entity = event.getEntity();
        if (!entity.level().isClientSide() && isShell(entity) && riderOf(entity) == null) {
            entity.discard();
            event.setCanceled(true);
        } else if (entity instanceof EnderDragon dragon
                && (!dragon.isNoAi() || !dragon.isNoGravity())
                && !entity.level().isClientSide()
                && isShell(dragon)) {
            applyDragonFlags(dragon);
        }
    }

    /**
     * Gives a dragon shell the flags that keep its own phases from running and its rider from being kicked for
     * floating.
     *
     * @param dragon the dragon shell
     */
    private static void applyDragonFlags(EnderDragon dragon) {
        dragon.setNoAi(true);
        dragon.setNoGravity(true);
    }

    /**
     * Puts {@code rider} in {@code shell}, a built mob that is not in the level yet: lets the rider out of any shell
     * it is in (the old shell is discarded), places the new one at {@code feet} facing the way the rider faces, with
     * the rider's fall, marks it (before it joins the level, so the marker reaches clients with the mob), sets it up,
     * makes the rider its owner where the kind can be owned, adds it to the level and mounts the rider by force. Mobs
     * that were hunting the rider stop or, if the rider provoked them, hunt the shell; the fights of the shell the
     * rider leaves go along to the new one. Morph spec §6.2, §17.
     *
     * @param level the rider's level
     * @param shell the built mob, not yet in the level
     * @param rider the player who will be inside
     * @param feet where the shell stands
     * @return true if the rider is in the shell; false, with the shell not left in the level, if the level or the
     *     mount refused it (the rider is then in no shell)
     */
    public static boolean enter(ServerLevel level, Mob shell, ServerPlayer rider, Vec3 feet) {
        Mob old = shellOf(rider);
        Set<UUID> handed = old != null ? ShellTargets.handedOver(old) : Set.of();
        release(rider);
        shell.snapTo(feet.x, feet.y, feet.z, rider.getYRot(), 0.0F);
        shell.fallDistance = rider.fallDistance;
        mark(shell);
        apply(shell);
        own(shell, rider);
        if (!level.addFreshEntity(shell)) {
            return false;
        }
        if (!rider.startRiding(shell, true, false)) {
            shell.discard();
            return false;
        }
        rider.refreshDimensions();
        ShellTargets.dropAll(rider, handed);
        return true;
    }

    /**
     * Flies a dragon shell by its rider and places its parts, after each of the dragon's ticks, on both sides. No
     * event or Mixin of the other shells reaches the dragon: its {@code aiStep} never calls {@code travel}, and with
     * the no-AI flag a dragon shell carries it moves nothing and places no part (docs/api-notes.md §29, Ender dragon).
     * Morph spec §14 (Special kinds).
     *
     * @param event the end of any entity's tick
     */
    @SubscribeEvent
    public static void onDragonTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof EnderDragon dragon) {
            Player rider = riderOf(dragon);
            if (rider != null) {
                flyDragon(dragon, rider);
                placeDragonParts(dragon);
            }
        }
    }

    /**
     * One tick of a dragon shell's flight. Turns the dragon so that its head leads where its rider looks (a dragon's
     * head points away from its yaw, so the yaw is the rider's plus 180) and, on the side that simulates the dragon,
     * moves it one step: the rider's client in play, the server for a rider the server simulates. Then records the
     * flight history, which the client draws the dragon's facing and tilt from and which vanilla does not record for a
     * dragon with the no-AI flag. The record comes after the turn (vanilla records first): the first record of a new
     * shell fills the whole history, and with the yaw from before the turn the tail would swing around for half a
     * second after every morph.
     *
     * @param dragon the dragon shell
     * @param rider the player in it
     */
    private static void flyDragon(EnderDragon dragon, Player rider) {
        float yaw = Mth.wrapDegrees(rider.getYRot() + 180.0F);
        dragon.setYRot(yaw);
        dragon.yRotO = yaw;
        dragon.yBodyRot = yaw;
        dragon.yHeadRot = yaw;
        if (dragon.canSimulateMovement()) {
            Vec3 step = dragonStep(rider, riddenSpeed(dragon));
            dragon.setDeltaMovement(step);
            dragon.move(MoverType.SELF, step);
        } else {
            dragon.setDeltaMovement(Vec3.ZERO);
        }
        dragon.flightHistory.record(dragon.getY(), dragon.getYRot());
    }

    /**
     * The step of one tick of a dragon shell's flight: along its rider's line of sight (pitch included) for the
     * forward input, level and sideways for the strafe input, never faster than {@code speed}. No input, no step: a
     * dragon hangs. A stand-in until piece 2 gives flying kinds their own movement (Morph spec §6.12).
     *
     * @param rider the player in the dragon
     * @param speed the blocks a tick at full input
     * @return the step to move by
     */
    private static Vec3 dragonStep(Player rider, float speed) {
        float yaw = rider.getYRot() * Mth.DEG_TO_RAD;
        Vec3 forward = rider.getLookAngle().scale(rider.zza);
        Vec3 sideways = new Vec3(Mth.cos(yaw), 0.0, Mth.sin(yaw)).scale(rider.xxa);
        Vec3 input = forward.add(sideways);
        return (input.lengthSqr() > 1.0 ? input.normalize() : input).scale(speed);
    }

    /**
     * Puts a dragon's eight parts where vanilla puts them for a dragon at this spot, yaw and flight history: the
     * formulas of {@code EnderDragon.aiStep} (EnderDragon.java:283-337) with a turn speed of 0, which is what a no-AI
     * dragon has. The parts are the boxes that take hits and clicks. Each part's old position is set first, as
     * vanilla does, so a part is never seen jumping from where it was built.
     *
     * @param dragon the dragon shell
     */
    private static void placeDragonParts(EnderDragon dragon) {
        // In the order of EnderDragon's constructor: head, neck, body, three tail parts, two wings.
        EnderDragonPart[] parts = dragon.getSubEntities();
        for (EnderDragonPart part : parts) {
            part.setOldPosAndRot();
        }
        DragonFlightHistory history = dragon.flightHistory;
        float tilt = (float) (history.get(5).y() - history.get(10).y()) * 10.0F * Mth.DEG_TO_RAD;
        float tiltCos = Mth.cos(tilt);
        float tiltSin = Mth.sin(tilt);
        float yaw = dragon.getYRot() * Mth.DEG_TO_RAD;
        float sin = Mth.sin(yaw);
        float cos = Mth.cos(yaw);
        // A sitting phase holds the head one block low; a new dragon's hovering phase counts as sitting.
        float headY = dragon.getPhaseManager().getCurrentPhase().isSitting()
                ? -1.0F
                : (float) (history.get(5).y() - history.get(0).y());
        placePart(
                dragon,
                parts[0],
                sin * DRAGON_HEAD * tiltCos,
                headY + tiltSin * DRAGON_HEAD,
                -cos * DRAGON_HEAD * tiltCos);
        placePart(
                dragon,
                parts[1],
                sin * DRAGON_NECK * tiltCos,
                headY + tiltSin * DRAGON_NECK,
                -cos * DRAGON_NECK * tiltCos);
        placePart(dragon, parts[2], sin * DRAGON_BODY, 0.0, -cos * DRAGON_BODY);
        DragonFlightHistory.Sample near = history.get(5);
        for (int i = 0; i < 3; i++) {
            DragonFlightHistory.Sample far = history.get(12 + i * 2);
            float tailYaw = yaw + Mth.wrapDegrees(far.yRot() - near.yRot()) * Mth.DEG_TO_RAD;
            float length = (i + 1) * DRAGON_TAIL_STEP;
            placePart(
                    dragon,
                    parts[3 + i],
                    -(sin * DRAGON_TAIL_ROOT + Mth.sin(tailYaw) * length) * tiltCos,
                    far.y() - near.y() - (length + DRAGON_TAIL_ROOT) * tiltSin + 1.5,
                    (cos * DRAGON_TAIL_ROOT + Mth.cos(tailYaw) * length) * tiltCos);
        }
        placePart(dragon, parts[6], cos * DRAGON_WING, 2.0, sin * DRAGON_WING);
        placePart(dragon, parts[7], -cos * DRAGON_WING, 2.0, -sin * DRAGON_WING);
    }

    /** Puts {@code part} at ({@code x}, {@code y}, {@code z}) from its dragon's position. */
    private static void placePart(EnderDragon dragon, EnderDragonPart part, double x, double y, double z) {
        part.setPos(dragon.getX() + x, dragon.getY() + y, dragon.getZ() + z);
    }

    /**
     * Sets a mob up as a shell. Safe to run again: it runs at creation and each time a marked mob joins a level (a
     * shell loaded with its rider is rebuilt by vanilla with its kind's goals). It makes the mob persistent, and it
     * picks up no items ({@code setCanPickUpLoot(false)}, and {@code ShellPickupMixin} for the kinds whose own
     * {@code canPickUpLoot} ignores the flag, an allay and a sulfur cube). It takes no item from a dispenser
     * ({@code ShellDispenserMixin}, {@code ShellSulfurCubeMixin}, {@code ShellChestMixin}), no target, and no goals.
     * A ridden shell's goals and brain do not run anyway (docs/api-notes.md §29, Who simulates); clearing the goals
     * covers the moment before the rider is on. An ender dragon shell also gets the no-AI and no-gravity flags, and a
     * ghast, phantom or allay shell the no-gravity flag (Morph spec §14, Special kinds). Morph spec §14 (Shell). A
     * shell of another mod's kind is also reset to a calm, healthy mob: no-AI off, full health, no fire, full air,
     * not frozen, not invulnerable, no absorption (its entry keeps all but the deny-list).
     *
     * @param shell the mob
     */
    public static void apply(Mob shell) {
        shell.setPersistenceRequired();
        shell.setCanPickUpLoot(false);
        shell.setTarget(null);
        shell.goalSelector.removeAllGoals(goal -> true);
        shell.targetSelector.removeAllGoals(goal -> true);
        if (shell instanceof EnderDragon dragon) {
            // The dragon's aiStep runs its phases unless it has the no-AI flag: it does not ask who controls it. The
            // dragon has no gravity of its own, and the no-gravity flag keeps a server that forbids flight from
            // kicking its rider for floating (docs/api-notes.md §29, Ender dragon shell).
            applyDragonFlags(dragon);
        } else if (floatsAlways(shell)) {
            // These three fly through travelFlying, which applies no gravity (LivingEntity.java:2538-2556; Ghast,
            // Phantom and Allay override travel with nothing else), so the flag changes no steering. It keeps a
            // server that forbids flight from kicking the rider for floating (docs/api-notes.md §29, Floating
            // vehicles).
            shell.setNoGravity(true);
        }
        if (!MorphEntry.isVanilla(shell.getType())) {
            // Another mod's kind keeps all its saved data but the deny-list (MorphEntry.NOT_APPEARANCE), so reset the
            // state a mob might carry that makes a shell unfair or stuck. Morph spec §14 (Shell).
            shell.setNoAi(false);
            shell.setHealth(shell.getMaxHealth());
            shell.setRemainingFireTicks(0);
            shell.setAirSupply(shell.getMaxAirSupply());
            shell.setTicksFrozen(0);
            shell.setPermanentlyInvulnerable(false);
            shell.setAbsorptionAmount(0.0F);
        }
    }

    /** Whether {@code shell} is a kind that hovers in the air: a ghast, a phantom or an allay. */
    private static boolean floatsAlways(Mob shell) {
        return shell instanceof Ghast || shell instanceof Phantom || shell instanceof Allay;
    }

    /**
     * Makes {@code rider} the owner of a shell whose kind can be owned, so a wolf shell is tame to the player riding
     * it whoever owned the wolf collected. Without {@code tame(Player)}: that fires the taming advancement. The owner
     * is saved with the mob, so a loaded shell keeps it. Morph spec §2.3.
     */
    private static void own(Mob shell, ServerPlayer rider) {
        if (shell instanceof TamableAnimal pet) {
            pet.setTame(true, false);
            pet.setOwner(rider);
        } else if (shell instanceof AbstractHorse horse) {
            horse.setTamed(true);
            horse.setOwner(rider);
        }
    }

    /**
     * Sets a marked mob up again when it joins a level on the server (a login, a chunk load). Morph spec §14 (Shell).
     *
     * @param event any entity joining a level
     */
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof Mob mob && isShell(mob)) {
            apply(mob);
            mob.refreshDimensions();
        }
    }

    /**
     * Keeps a shell from despawning. The persistence flag alone is not enough: vanilla discards a persistent monster on
     * Peaceful (docs/api-notes.md §29, Keeping a shell). Morph spec §14 (Shell).
     *
     * @param event the despawn check of any mob
     */
    @SubscribeEvent
    public static void onDespawn(MobDespawnEvent event) {
        if (isShell(event.getEntity())) {
            event.setResult(MobDespawnEvent.Result.DENY);
        }
    }

    /**
     * A shell that dies anyway drops nothing. Morph spec §7.2.
     *
     * @param event the drops of any dying entity
     */
    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) {
        if (isShell(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    /**
     * A shell that dies anyway gives no experience. Morph spec §7.2.
     *
     * @param event the experience of any dying entity
     */
    @SubscribeEvent
    public static void onExperience(LivingExperienceDropEvent event) {
        if (isShell(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    /**
     * A shell never turns into another kind (a zombie shell under water, a pig shell struck by lightning). Morph spec
     * §14 (Shell).
     *
     * @param event a conversion about to start
     */
    @SubscribeEvent
    public static void onConversion(LivingConversionEvent.Pre event) {
        if (isShell(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    /**
     * Gives a hit on a shell to its rider. This event comes after the kind's own immunities and before blocking and
     * armor (docs/api-notes.md §29, Damage), so its amount is the amount before armor. The rider takes it through its
     * own {@code hurtServer}, with the same damage source: the player's armor, enchantments, totem, PvP rule, cooldown
     * and death are vanilla's. A hit the rider took costs the shell nothing (amount 0), and the shell still flinches;
     * a hit the rider refused is canceled for the shell too. The shell's own invulnerability window is set to 0
     * ticks: without that, vanilla's cooldown test in {@code LivingEntity.hurtServer} (a hit of at most
     * {@code lastHurt} inside the window is dropped) would see the shell's 0-damage hit and answer "not hurt", with no
     * flinch, to a second hit that the rider did take. Only the rider's own cooldown should count. A blow by the
     * rider's own hand (it is both the causing and the direct entity) is refused. That is asked here and not in
     * {@code AttackEntityEvent} because a sweep posts no such event for the mobs it reaches. A spear never gets here:
     * vanilla spares its user's own dragon. Runs last, so it passes the amount other mods settled on. The rider's own
     * event then runs every handler once more with that amount, so a handler that changes the amount (another mod's,
     * say) works on it twice for a hit on a shell. The mod's own Bound Vex End crit skips a shell with a rider for this
     * reason. Morph spec §6.11, §6.15, §6.22, §14 (Health and damage).
     *
     * @param event a hit about to land on any living entity
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onShellHurt(LivingIncomingDamageEvent event) {
        LivingEntity shell = event.getEntity();
        if (!(shell.level() instanceof ServerLevel level) || !(riderOf(shell) instanceof ServerPlayer rider)) {
            return;
        }
        DamageSource source = event.getSource();
        if (rider.equals(source.getEntity()) && rider.equals(source.getDirectEntity())) {
            event.setCanceled(true); // the rider's own blow; its arrows and explosions have another direct entity
            return;
        }
        if (source.is(DamageTypes.FREEZE) && !rider.canFreeze()) {
            event.setCanceled(true); // the rider's leather armor keeps the cold out, as for any player
            return;
        }
        Player wasPassingTo = passingTo;
        passingTo = rider;
        boolean taken;
        try {
            taken = rider.hurtServer(level, source, event.getAmount());
        } finally {
            passingTo = wasPassingTo;
        }
        if (taken && !shell.isRemoved()) {
            event.setAmount(0.0F);
            event.setInvulnerabilityTicks(0);
        } else {
            event.setCanceled(true);
        }
    }

    /**
     * Refuses damage aimed at a rider itself. What gets through: a hit passed from its shell ({@link #onShellHurt});
     * damage that bypasses invulnerability ({@code /kill}, the void), which kills the player the normal way; and the
     * bare damage types of {@code spellcraft:reaches_a_rider} (starvation, poison, wither effect, plain magic) or a
     * potion the rider drinks ({@link #reachesARider}). Freezing is not one: the shell shares the effect and passes its
     * own hit on. Runs first. Morph spec §6.15, §7.5.
     *
     * @param event a hit about to land on any living entity
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRiderHurt(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof Player player
                && !player.equals(passingTo)
                && shellOf(player) != null
                && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                && !reachesARider(event.getSource(), player)) {
            event.setCanceled(true);
            if (event.getSource().getEntity() instanceof Mob attacker) {
                ShellTargets.settle(attacker, player);
            }
        }
    }

    /**
     * Whether {@code source} is damage that hurts {@code rider} directly. Three kinds do:
     * <ul>
     *   <li>a type in {@code spellcraft:reaches_a_rider} with no causing and no direct entity;
     *   <li>{@code thorns}, which is aimed at the attacker: a rider who hit a Thorns wearer or a guardian takes it as
     *       any player does, and it never also hits the shell (Morph Part 4 spec D7);
     *   <li>{@code indirect_magic} whose causing and direct entity are both the rider (a potion the rider drinks).
     * </ul>
     * The entity test on the last matters: a hit with another attacker (evoker fangs, a splash potion of harming)
     * also hits the shell, which passes it on, and would otherwise hit the rider twice. Morph spec §6.19, §14
     * (Rider).
     */
    private static boolean reachesARider(DamageSource source, Player rider) {
        boolean bare = source.is(REACHES_A_RIDER) && source.getEntity() == null && source.getDirectEntity() == null;
        boolean thorns = source.is(DamageTypes.THORNS);
        boolean drunk = source.is(DamageTypes.INDIRECT_MAGIC)
                && rider.equals(source.getEntity())
                && rider.equals(source.getDirectEntity());
        return bare || thorns || drunk;
    }

    /**
     * Gives a rider its size: tiny, with its seat chosen so that its eyes are at the shell's eyes
     * ({@code MorphRules.riderSeatY}). Posted on both sides whenever a player's size is worked out, so the client's
     * camera sits at the shell's eyes too. A player who is in no shell keeps vanilla's size. Morph spec §6.9, §14
     * (Rider).
     *
     * @param event the size of any entity being worked out
     */
    @SubscribeEvent
    public static void onSize(EntityEvent.Size event) {
        if (event.getEntity() instanceof Player player) {
            Mob shell = shellOf(player);
            if (shell != null) {
                event.setNewSize(riderSize(shell, player));
            }
        }
    }

    /**
     * The rider's size in {@code shell}: 0.1 square, its eyes {@code RIDER_EYE} up, its vehicle attachment at
     * {@code MorphRules.riderSeatY}.
     *
     * @param shell the shell the player rides
     * @param rider the player
     * @return the size to give the player
     */
    private static EntityDimensions riderSize(Mob shell, Player rider) {
        float seat = (float) (shell.getPassengerRidingPosition(rider).y - shell.getY());
        float attach = MorphRules.riderSeatY(shell.getEyeHeight(), seat, RIDER_EYE);
        return EntityDimensions.fixed(RIDER_SIZE, RIDER_SIZE)
                .withEyeHeight(RIDER_EYE)
                .withAttachments(EntityAttachments.builder().attach(EntityAttachment.VEHICLE, 0.0F, attach, 0.0F));
    }

    /**
     * Keeps a rider's size current, on both sides: each tick while it is in a shell (the shell's eyes move while it
     * grows), and after it left one for as long as its box is narrower than the size vanilla gives it (it is still tiny
     * then). The check compares with {@code getDimensions(pose)}, which includes the player's scale attribute, so a
     * player whose own scale attribute makes it small is not refreshed every tick. It does not include a smaller size
     * that another mod sets in {@code EntityEvent.Size}: such a player stays narrower than {@code getDimensions}
     * reports, so it is refreshed (and the size event posted) on every tick, whether or not it was ever in a shell. The
     * cost is one refresh per tick for that player, and nothing is wrong with the size. Not seen with a real mod.
     * Vanilla only works a player's size out again when its pose changes. Morph spec §6.9.
     *
     * @param event the end of any entity's tick
     */
    @SubscribeEvent
    public static void onRiderTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof Player player
                && (shellOf(player) != null
                        || player.getBbWidth()
                                < player.getDimensions(player.getPose()).width())) {
            player.refreshDimensions();
        }
    }

    /**
     * Sets a shell's scale through one saved modifier, so the scale survives a save and a load, and refreshes the size
     * at once. Vanilla shifts a grown mob to nearby free space if it is at most 4 wide and tall, except cube mobs and
     * the vex (docs/api-notes.md §29, Size). Vanilla clamps the scale to {@code MorphRules.MIN_SCALE} to
     * {@code MorphRules.MAX_SCALE} in the attribute, so this does not. Kinds that sanitize their scale (the ender
     * dragon always 1, the shulker at most 3, the happy ghast at most 1) show less than asked. Morph spec §6.3, §6.5.
     *
     * @param shell the shell
     * @param scale the scale to show, inside Minecraft's 0.0625 to 16
     */
    public static void setScale(Mob shell, float scale) {
        AttributeInstance instance = shell.getAttribute(Attributes.SCALE);
        if (instance != null) {
            instance.addOrReplacePermanentModifier(
                    new AttributeModifier(SCALE_ID, scale - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            shell.refreshDimensions();
        }
    }

    /**
     * Removes the scale modifier, so the shell is exactly its true size, and refreshes the size at once. Morph spec
     * §14 (The change).
     *
     * @param shell the shell
     */
    public static void clearScale(Mob shell) {
        AttributeInstance instance = shell.getAttribute(Attributes.SCALE);
        if (instance != null) {
            instance.removeModifier(SCALE_ID);
            shell.refreshDimensions();
        }
    }

    /**
     * Whether the shell still carries the slide's scale modifier ({@link #setScale}): a change is not finished.
     *
     * @param shell the shell
     * @return true if the modifier is on the shell
     */
    public static boolean hasScale(Mob shell) {
        AttributeInstance instance = shell.getAttribute(Attributes.SCALE);
        return instance != null && instance.getModifier(SCALE_ID) != null;
    }

    /**
     * Sends the rider's client the shell's position, after the server moved or resized the shell: the client owns the
     * shell's movement and would otherwise keep its old place. Does nothing for a shell with no player in it.
     *
     * @param shell the shell
     */
    public static void tellRider(Mob shell) {
        if (riderOf(shell) instanceof ServerPlayer rider) {
            rider.connection.send(ClientboundMoveVehiclePacket.fromEntity(shell));
        }
    }
}
