package io.github.willrieske.spellcraft.morph;

import io.github.willrieske.spellcraft.Spellcraft;
import io.github.willrieske.spellcraft.spell.rules.MorphMotion;
import io.github.willrieske.spellcraft.spell.rules.MorphMotion.Flight;
import io.github.willrieske.spellcraft.spell.rules.MorphMotion.Keys;
import io.github.willrieske.spellcraft.spell.rules.MorphMotion.Style;
import io.github.willrieske.spellcraft.spell.rules.MorphMotion.Velocity;
import io.github.willrieske.spellcraft.spell.rules.MorphMovement;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import java.util.Optional;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.animal.nautilus.AbstractNautilus;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Moves the shells of the kinds in {@link MorphMovement} in place of vanilla's {@code travel}. The velocity has two parts:
 * the steered one eases toward what the keys ask for, the push (a hit, a dash) dies down. Kinds change their own velocity
 * around {@code travel} (a squid, a bat, a parrot, a blaze, a wither, a dolphin on land), so the velocity is kept here and
 * never read back from the entity. Morph Movement spec §11.
 */
@EventBusSubscriber(modid = Spellcraft.MODID)
public final class ShellMotion {
    private static final double TICKS_PER_SECOND = 20.0;

    /** The rise that lifts a swimmer over a bank ({@code LivingEntity.jumpOutOfFluid}). */
    private static final double OUT_OF_WATER = 0.3;

    /** The room above a bank that a swimmer needs to climb it ({@code LivingEntity.jumpOutOfFluid}). */
    private static final double OUT_OF_WATER_ROOM = 0.6;

    /** How far a shell must go in a tick to count as moving, squared. */
    private static final double MOVED_SQR = 1.0E-4;

    /** The share of its flying speed that a shell keeps in water. */
    private static final double FLYING_IN_WATER = 0.5;

    /** How much shorter than asked a step along one axis must be to count as blocked. */
    private static final double BLOCKED = 1.0E-5;

    /** What a shell is doing. Public because the GameTests read it. */
    public enum Mode {
        /** Vanilla's own movement. */
        WALK,
        /** In the air by its own power. */
        FLY,
        /** Swimming, or hovering in water. */
        SWIM,
        /** Hopping on land, or in the air between two hops. */
        FLOP
    }

    /** A shell's motion on the side that simulates it. Mutable: it changes every tick. */
    public static final class State {
        /** Whether a walker-flyer flies, and the double-jump's timer. */
        public Flight flight = Flight.GROUNDED;

        /** The part of the velocity the keys steer. */
        Velocity steered = Velocity.ZERO;

        /** The part of the velocity that hits and dashes gave. */
        Velocity push = Velocity.ZERO;

        /** What the shell did on its last tick. Public because the GameTests read it. */
        public Mode mode = Mode.WALK;

        /** Whether the shell stood on the ground at the end of its last own move. */
        boolean grounded;

        /** The entity's velocity at the end of its last tick, or null when vanilla moves it. */
        @Nullable
        Vec3 recorded;

        /** A style that wins over the player's setting, for tests, or null. */
        public @Nullable Style style;

        /** The dragon's wing beat, client only. */
        float flap;

        /** Where the server saw the shell on its last tick, or null. */
        @Nullable
        Vec3 seenAt;

        /** The height at which the server saw a dragon shell on its last tick, or NaN before the first. */
        double seenY = Double.NaN;

        /**
         * The positions that a listener refused to a dragon shell, each with the game time up to which they are not asked
         * about again. Morph Movement spec §12.3.
         */
        final Long2LongOpenHashMap refused = new Long2LongOpenHashMap();
    }

    private ShellMotion() {}

    /**
     * The motion state of a shell.
     *
     * @param shell the shell
     * @return its state, made when it is first asked for
     */
    public static State stateOf(Mob shell) {
        return shell.getData(MorphAttachments.SHELL_MOTION);
    }

    /**
     * The movement of a shell's kind.
     *
     * @param entity any entity
     * @return its row of the table, or empty if it is no shell or its kind only walks
     */
    public static Optional<MorphMovement> movementOf(Entity entity) {
        return Shells.isShell(entity)
                ? MorphMovement.of(EntityType.getKey(entity.getType()).toString())
                : Optional.empty();
    }

    /**
     * Whether {@code entity} is a shell of a kind that flies, in the air or not.
     *
     * @param entity any entity
     * @return whether it can fly
     */
    public static boolean flies(Entity entity) {
        return movementOf(entity).filter(MorphMovement::flies).isPresent();
    }

    /**
     * Whether a server that forbids flying must let {@code entity} float: a shell of a kind that flies, or a shell that is
     * a Ghast, a Phantom or an Allay by class (a subclass from another mod has no row in the table).
     *
     * @param entity any entity
     * @return whether it may float
     */
    public static boolean mayFloat(Entity entity) {
        return flies(entity)
                || (Shells.isShell(entity)
                        && (entity instanceof Ghast || entity instanceof Phantom || entity instanceof Allay));
    }

    /**
     * The rider's keys as the simulating side knows them.
     *
     * @param rider the rider
     * @return its keys
     */
    static Keys keysOf(Player rider) {
        return new Keys(rider.xxa, rider.zza, rider.isJumping(), rider.isShiftKeyDown());
    }

    /**
     * A speed of the table in blocks a tick, changed by what changes the shell's movement speed (Speed, Slowness).
     *
     * @param shell the shell
     * @param perSecond the table's speed
     * @return blocks a tick
     */
    static double speed(LivingEntity shell, double perSecond) {
        return perSecond / TICKS_PER_SECOND * speedFactor(shell);
    }

    /** The movement-speed attribute's value over its base value. */
    static double speedFactor(LivingEntity shell) {
        double base = shell.getAttributeBaseValue(Attributes.MOVEMENT_SPEED);
        return base > 0.0 ? shell.getAttributeValue(Attributes.MOVEMENT_SPEED) / base : 1.0;
    }

    /**
     * Moves a shell for one tick if it flies. Called by {@code ShellSteeringMixin} in place of vanilla's {@code travel},
     * only on the side that simulates the shell.
     *
     * @param vehicle the ridden mob
     * @return true if it was moved, false to let vanilla move it
     */
    public static boolean travel(LivingEntity vehicle) {
        Player rider = Shells.riderOf(vehicle);
        MorphMovement kind = movementOf(vehicle).orElse(null);
        if (rider == null || kind == null || !(vehicle instanceof Mob shell)) {
            return false;
        }
        State state = stateOf(shell);
        Keys keys = keysOf(rider);
        if (kind.type() == MorphMovement.Type.WALKER_FLYER) {
            state.flight = state.flight.tick(keys.jump());
        }
        enter(shell, state, modeOf(shell, rider, kind, state));
        switch (state.mode) {
            case WALK -> {
                return false;
            }
            case FLY -> fly(shell, rider, kind, state, keys);
            case SWIM -> swim(shell, rider, kind, state, keys);
            case FLOP -> flop(shell, rider, state, keys);
        }
        return true;
    }

    private static Mode modeOf(Mob shell, Player rider, MorphMovement kind, State state) {
        if (rider.isSleeping()) {
            return Mode.WALK; // ShellLife lays the shell down
        }
        return switch (kind.type()) {
            case ALWAYS_FLYER -> Mode.FLY;
            case WALKER_FLYER -> state.flight.flying() ? Mode.FLY : Mode.WALK;
            case SWIMMER -> shell.isInWater() ? Mode.SWIM : kind.flops() && !shell.isInLava() ? Mode.FLOP : Mode.WALK;
        };
    }

    /** Starts a new mode: a shell that vanilla moved goes on with the velocity it has. */
    private static void enter(Mob shell, State state, Mode mode) {
        if (state.mode == mode) {
            return;
        }
        if (state.mode == Mode.WALK) {
            state.steered = of(shell.getDeltaMovement());
            state.push = Velocity.ZERO;
        }
        state.grounded = shell.onGround();
        state.mode = mode;
    }

    private static void fly(Mob shell, Player rider, MorphMovement kind, State state, Keys keys) {
        double speed = speed(shell, kind.air()) * (shell.isInWater() ? FLYING_IN_WATER : 1.0);
        Velocity wanted =
                MorphMotion.wanted(keys, rider.getYRot(), rider.getXRot(), FlyingStyles.of(shell, state), speed);
        glide(shell, state, wanted);
        if (shell.onGround()) {
            state.flight = state.flight.landed(); // a move down is the only one that reports the ground
        }
    }

    /**
     * Swims where the rider looks. At a bank it climbs as vanilla's {@code jumpOutOfFluid} does: that method is
     * protected, so its test is repeated here, with the height before the move taken away as vanilla does.
     */
    private static void swim(Mob shell, Player rider, MorphMovement kind, State state, Keys keys) {
        double oldY = shell.getY();
        // The jump key of a kind with a bar charges it: it does not lift the shell.
        Keys steering = hasJumpBar(shell) ? new Keys(keys.strafe(), keys.forward(), false, keys.sneak()) : keys;
        glide(
                shell,
                state,
                MorphMotion.wanted(steering, rider.getYRot(), rider.getXRot(), Style.LOOK, speed(shell, kind.water())));
        Vec3 velocity = shell.getDeltaMovement();
        boolean pushes = keys.forward() != 0.0F || keys.strafe() != 0.0F;
        if (pushes
                && shell.horizontalCollision
                && shell.isFree(velocity.x, velocity.y + OUT_OF_WATER_ROOM - (shell.getY() - oldY), velocity.z)) {
            state.steered = new Velocity(state.steered.x(), OUT_OF_WATER, state.steered.z());
            shell.setDeltaMovement(to(state.steered.plus(state.push)));
        }
    }

    /**
     * Hops off the ground toward the keys, or falls until the next hop. Fish, guardians and dolphins hop at random by
     * themselves; that is overwritten. The state remembers the ground, because a dolphin's own hop hides it.
     */
    private static void flop(Mob shell, Player rider, State state, Keys keys) {
        state.steered = state.grounded
                ? MorphMotion.hop(keys, rider.getYRot())
                : MorphMotion.drift(state.steered, keys, rider.getYRot(), !shell.isNoGravity());
        go(shell, state);
        state.push = MorphMotion.fade(state.push);
    }

    /**
     * One tick without gravity: eases toward {@code wanted}, moves by that plus the push, and lets the push die down.
     *
     * @param shell the shell
     * @param state its state
     * @param wanted the velocity the keys ask for
     */
    static void glide(Mob shell, State state, Velocity wanted) {
        state.steered = MorphMotion.ease(state.steered, wanted);
        go(shell, state);
        state.push = MorphMotion.fade(state.push);
        shell.resetFallDistance();
    }

    /**
     * Moves the shell by its velocity, with collision (a vex and a dragon have none of their own, and the server refuses a
     * vehicle's move into a block), and drops the parts of the velocity that a block stopped.
     */
    private static void go(Mob shell, State state) {
        Vec3 step = to(state.steered.plus(state.push));
        Vec3 before = shell.position();
        boolean ghost = shell.noPhysics;
        shell.noPhysics = false;
        try {
            shell.setDeltaMovement(step);
            shell.move(MoverType.SELF, step);
        } finally {
            shell.noPhysics = ghost;
        }
        Vec3 went = shell.position().subtract(before);
        boolean stopX = shell.horizontalCollision && Math.abs(went.x - step.x) > BLOCKED;
        boolean stopZ = shell.horizontalCollision && Math.abs(went.z - step.z) > BLOCKED;
        boolean stopY = shell.verticalCollision;
        state.steered = state.steered.blocked(stopX, stopY, stopZ);
        state.push = state.push.blocked(stopX, stopY, stopZ);
        state.grounded = shell.onGround();
        shell.setDeltaMovement(to(state.steered.plus(state.push)));
    }

    static Velocity of(Vec3 vector) {
        return new Velocity(vector.x, vector.y, vector.z);
    }

    static Vec3 to(Velocity velocity) {
        return new Vec3(velocity.x(), velocity.y(), velocity.z());
    }

    /**
     * Whether {@code entity} is a shell of a kind with Minecraft's jump strength bar. Morph Movement spec §6.1.
     *
     * @param entity any entity
     * @return whether its rider charges jumps
     */
    public static boolean hasJumpBar(Entity entity) {
        return Shells.isShell(entity)
                && MorphMovement.hasJumpBar(EntityType.getKey(entity.getType()).toString());
    }

    /**
     * Adds what a kind's own code gave a swimming shell (a nautilus's dash) to its push. A shell that vanilla moves keeps
     * it in its velocity. On the first tick in water the dash is in the velocity that {@code enter} takes over, so it is
     * not added here.
     *
     * <p>The test goes by the mode of the previous tick. A dash on the tick the shell leaves the water therefore still
     * leaves a push behind, which {@code enter} clears on the next change from walking.
     *
     * @param vehicle the shell
     * @param dash the velocity that was added
     */
    public static void addPush(LivingEntity vehicle, Vec3 dash) {
        if (vehicle instanceof Mob shell && !dash.equals(Vec3.ZERO)) {
            State state = stateOf(shell);
            if (state.mode != Mode.WALK) {
                state.push = state.push.plus(of(dash));
            }
        }
    }

    /**
     * Whether a shell takes its rider's jump key as a jump. Not while it is moved here: jump then means "rise", and
     * vanilla would add its own jump to it. Morph Movement spec §11.1. A kind with a jump bar gets the key only in a
     * liquid, and not a nautilus or a kind that floats when ridden.
     *
     * <p>On a side that does not simulate the shell the flight state never advances, so a walker-flyer's server copy may
     * get the key and keeps {@code isJumping()} while the rider holds it: on the ground it runs {@code jumpFromGround}
     * and posts {@code LivingJumpEvent} about every ten ticks, and {@code travelRidden} zeroes the velocity it gave
     * (docs/api-notes.md §37). Nothing clears the flag itself.
     *
     * @param shell the shell
     * @param rider the rider
     * @return whether vanilla may see the key
     */
    static boolean takesJumpKey(LivingEntity shell, Player rider) {
        if (!(shell instanceof Mob mob) || rider.isSleeping()) {
            return true;
        }
        if (hasJumpBar(shell)) {
            // The key charges the bar. Only a skeleton horse still needs it in water: it does not float under a rider.
            return shell.isInLiquid()
                    && !(shell instanceof AbstractNautilus)
                    && !shell.is(EntityTypeTags.CAN_FLOAT_WHILE_RIDDEN);
        }
        return movementOf(mob)
                .map(kind -> modeOf(mob, rider, kind, stateOf(mob)) == Mode.WALK)
                .orElse(true);
    }

    /**
     * Finds what changed a shell's velocity between two of its ticks. A velocity packet is absolute, as for any vehicle
     * that its rider's game simulates: the velocity becomes the hit's. The change (the velocity now minus the recorded
     * one) is shared out by {@link MorphMotion#absorb}: the part against the steering takes from the steered part first,
     * and the rest is a push. {@code steered + push} then equals the packet's velocity, and the steering wins back what
     * it lost within a few ticks (it eases by half each tick, a push fades by a tenth). An explosion's packet and a
     * body's push add to the velocity, and the same change is right for them. A velocity of exactly zero is no change:
     * the server's copy of a ridden shell always has it, and sends it after a hit that came before the shell's tick
     * (docs/api-notes.md §37).
     *
     * @param event a tick about to run for any entity
     */
    @SubscribeEvent
    public static void onTickStart(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof Mob shell) || !Shells.isShell(shell)) {
            return;
        }
        State state = shell.getExistingData(MorphAttachments.SHELL_MOTION).orElse(null);
        if (state == null || state.recorded == null) {
            return;
        }
        Vec3 now = shell.getDeltaMovement();
        if (!now.equals(state.recorded) && !now.equals(Vec3.ZERO)) {
            MorphMotion.Split split = MorphMotion.absorb(state.steered, state.push, of(now.subtract(state.recorded)));
            state.steered = split.steered();
            state.push = split.push();
        }
        state.recorded = null;
    }

    /**
     * Undoes what a kind did to its own velocity and facing after {@code travel} (a squid, a bat, a parrot, a dolphin on
     * land) and records the velocity for {@link #onTickStart}, on the side that simulates the shell. The server of a real
     * rider turns a shell it does not simulate to its rider and clears that shell's velocity.
     *
     * @param event the end of any entity's tick
     */
    @SubscribeEvent
    public static void onTickEnd(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Mob shell) || shell instanceof EnderDragon) {
            return;
        }
        Player rider = Shells.riderOf(shell);
        if (rider == null || movementOf(shell).isEmpty()) {
            return;
        }
        State state = stateOf(shell);
        if (!shell.level().isClientSide()) {
            // Only its brain says that a guardian moves, which lays its spikes down on every screen.
            if (shell instanceof Guardian guardian) {
                boolean moved = state.seenAt != null && state.seenAt.distanceToSqr(shell.position()) > MOVED_SQR;
                guardian.setMoving(moved);
                state.seenAt = shell.position();
            }
            if (!shell.canSimulateMovement()) {
                Shells.turnToRider(shell, rider); // a squid turns itself by its velocity, which is zero here
                shell.setDeltaMovement(
                        Vec3.ZERO); // Dolphin.tick adds a hop after travelRidden; travelRidden clears it next tick
            }
        }
        if (shell.canSimulateMovement() && state.mode != Mode.WALK) {
            Shells.turnToRider(shell, rider);
            Vec3 velocity = to(state.steered.plus(state.push));
            shell.setDeltaMovement(velocity);
            state.recorded = velocity;
        }
    }

    /**
     * A shell of a kind that flies takes no fall damage, nor does its rider (the event comes before the rider gets a
     * share). Morph Movement spec §2.7, §11.5.
     *
     * @param event a landing of any living entity
     */
    @SubscribeEvent
    public static void onFall(LivingFallEvent event) {
        if (flies(event.getEntity())) {
            event.setCanceled(true);
        }
    }
}
