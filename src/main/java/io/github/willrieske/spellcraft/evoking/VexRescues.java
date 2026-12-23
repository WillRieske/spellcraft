package io.github.willrieske.spellcraft.evoking;

import io.github.willrieske.spellcraft.Spellcraft;
import io.github.willrieske.spellcraft.effect.ModEffects;
import io.github.willrieske.spellcraft.spell.rules.RescuePush;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Bound Vexes rescue their summoner (Parts 4–5 spec §5, §6.2): driven from the player's tick, this class finds the
 * need, picks the rescuer and applies the push itself, so a rescue never waits on a vex's goals. The rescuer's
 * {@link RescueGoal} only keeps the vex at the player's side. All state is transient.
 *
 * <p>Functional spec §10.1, §10.2, §10.3, §10.4, §10.5.
 */
@EventBusSubscriber(modid = Spellcraft.MODID)
public final class VexRescues {
    /** What a rescue is for. */
    public enum Kind {
        /** The lava pull. */
        LAVA,
        /** The drowning push. */
        DROWNING,
        /** The void catch. */
        VOID
    }

    /** How far the rescuer may be when a lava or drowning rescue starts. Functional spec §10.1. */
    public static final double RESCUER_RANGE = 16.0;

    /** How far the rescuer may be when a void catch starts. Functional spec §10.1. */
    public static final double VOID_RESCUER_RANGE = 64.0;

    /** A lava pull lasts at most this long. Functional spec §10.3. */
    public static final int LAVA_LIMIT = 60;

    /** A lava pull ends when the player has been out of lava this long. */
    public static final int OUT_OF_LAVA = 10;

    /** After a lava pull, none starts for the same player for this long. Functional spec §10.3. */
    public static final int LAVA_PAUSE = 20;

    /** How long the rescuer shows what it used (the bucket, the apple) after the rescue's work is done. */
    public static final int TAIL = 20;

    /**
     * A drowning push starts when the player has less air than this (ticks of air supply). Functional spec §10.5.
     */
    public static final int LOW_AIR = 60;

    /** A drowning push lasts at most this long. Functional spec §10.5. */
    public static final int DROWNING_LIMIT = 200;

    /** The open water above the player head may reach up at most this far to the air. Functional spec §10.5. */
    public static final int WAY_UP = 32;

    /** How far to the right of the way the player faces the rescuer hangs. */
    private static final double SIDE = 0.6;

    /** How far above the player's feet the rescuer hangs. */
    private static final double SIDE_HEIGHT = 1.2;

    /** How many splash particles the Nether's water bucket makes. */
    private static final int SPLASHES = 12;

    /**
     * One running rescue. {@code tailUntil} is 0 until the work is done; {@code tailItem} is what the tail shows and
     * {@code conjured} says the hand holds the tail's item.
     */
    private static final class Rescue {
        /** What the rescue is for. */
        final Kind kind;

        /** The vex doing it. */
        final BoundVex rescuer;

        /** The game time it started. */
        final long start;

        /** How many ticks in a row the player has been out of lava. */
        int outOfLava;

        /** The game time the tail ends, or 0 while the rescue's work goes on. */
        long tailUntil;

        /** What the tail shows in the rescuer's hand, or null while the rescue's work goes on. */
        ItemStack tailItem;

        /**
         * Whether the rescuer's hand holds {@link #tailItem} put there by this rescue, which the end of the rescue
         * must take away. A job's {@code stop} may dismiss it; the tail then conjures it again and this stays true.
         */
        boolean conjured;

        /** Starts a rescue of {@code kind} by {@code rescuer} at game time {@code start}. */
        Rescue(Kind kind, BoundVex rescuer, long start) {
            this.kind = kind;
            this.rescuer = rescuer;
            this.start = start;
        }
    }

    /** The running rescue of each player. */
    private static final Map<UUID, Rescue> RUNNING = new HashMap<>();

    /** The game time before which no lava pull starts for each player. */
    private static final Map<UUID, Long> LAVA_PAUSED_UNTIL = new HashMap<>();

    private VexRescues() {}

    /**
     * Runs {@link #tick} after each server player's tick.
     *
     * @param event the post-tick event
     */
    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            tick(player);
        }
    }

    /**
     * Drops a player's rescue and the rest of their state when they log out.
     *
     * @param event the logout event
     */
    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        drop(id);
        VoidCatch.forget(id);
        LAVA_PAUSED_UNTIL.remove(id);
    }

    /**
     * One step for {@code player}: notes where they last stood, carries a running rescue on, or starts the first
     * rescue they need. Public so GameTests can step a mock player, which gets no player tick.
     * Functional spec §10.1, §10.2.
     *
     * @param player the player
     */
    public static void tick(ServerPlayer player) {
        UUID id = player.getUUID();
        if (!player.isAlive() || player.isSpectator()) {
            drop(id);
            return;
        }
        VoidCatch.recordGround(player);
        if (player.hasEffect(ModEffects.GHOSTRAIL)) {
            // It takes no damage and is flying: a pull, a push or a catch would fight its flight (Parts 6-7 spec §7.3)
            drop(id);
            return;
        }
        Rescue rescue = RUNNING.get(id);
        if (rescue != null) {
            if (!holds(rescue.rescuer, player)) {
                drop(id);
            } else {
                carryOn(player, rescue);
            }
            return;
        }
        startFirstNeeded(player);
    }

    /**
     * The kind of rescue running for {@code player}.
     *
     * @param player the player
     * @return the kind, or empty when none runs (a tail counts as running)
     */
    public static Optional<Kind> running(ServerPlayer player) {
        return Optional.ofNullable(RUNNING.get(player.getUUID())).map(rescue -> rescue.kind);
    }

    /**
     * The vex rescuing {@code player}.
     *
     * @param player the player
     * @return the rescuer, or empty when no rescue runs
     */
    public static Optional<BoundVex> rescuer(ServerPlayer player) {
        return Optional.ofNullable(RUNNING.get(player.getUUID())).map(rescue -> rescue.rescuer);
    }

    /**
     * The online player that {@code vex} is rescuing, in the vex's own level.
     *
     * @param vex the vex
     * @return the player, or empty when the vex rescues nobody
     */
    static Optional<ServerPlayer> rescuedBy(BoundVex vex) {
        MinecraftServer server = vex.level().getServer();
        if (server == null) {
            return Optional.empty();
        }
        for (Map.Entry<UUID, Rescue> entry : RUNNING.entrySet()) {
            if (entry.getValue().rescuer.equals(vex)) {
                ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
                return player != null && player.level().equals(vex.level()) ? Optional.of(player) : Optional.empty();
            }
        }
        return Optional.empty();
    }

    /** Drops every rescue (giving hands back) and forgets every player; called when the server stops. */
    static void clear() {
        for (UUID id : List.copyOf(RUNNING.keySet())) {
            drop(id);
        }
        RUNNING.clear();
        VoidCatch.clear();
        LAVA_PAUSED_UNTIL.clear();
    }

    /** Starts the first rescue {@code player} needs and has a rescuer for; the void is tested first. */
    private static void startFirstNeeded(ServerPlayer player) {
        if (VoidCatch.needsCatch(player)) {
            VoidCatch.catchFromVoid(player);
        } else if (needsLavaPull(player)) {
            start(player, Kind.LAVA, RESCUER_RANGE);
        } else if (needsDrowningPush(player)) {
            start(player, Kind.DROWNING, RESCUER_RANGE);
        }
    }

    /**
     * Starts a rescue that begins as a tail (the void catch): {@code vex} is placed at the player's side and shows
     * {@code item} for {@link #TAIL} ticks.
     */
    static void startTail(ServerPlayer player, BoundVex vex, Kind kind, ItemStack item, long now) {
        Rescue rescue = new Rescue(kind, vex, now);
        RUNNING.put(player.getUUID(), rescue);
        placeBeside(vex, player);
        showInHand(rescue, item, now);
    }

    /**
     * Whether {@code player} is under water, low on air, and open water leads up to air. Functional spec §10.5.
     */
    private static boolean needsDrowningPush(ServerPlayer player) {
        return wantsDrowningPush(player)
                && player.isUnderWater()
                && player.getAirSupply() < LOW_AIR
                && hasWayUp(player);
    }

    /**
     * Whether {@code player} is the kind of player a drowning push is for: Overworld, not immune, pushable.
     * Functional spec §10.2, §10.5.
     */
    private static boolean wantsDrowningPush(ServerPlayer player) {
        return player.level().dimension().equals(Level.OVERWORLD)
                && canBePushed(player)
                && !player.hasEffect(MobEffects.WATER_BREATHING)
                && !player.hasEffect(MobEffects.CONDUIT_POWER);
    }

    /**
     * Whether open water leads from the player head straight up to air within {@link #WAY_UP} blocks: every block on
     * the way is water with no collision. Under a ceiling there is no push (it would pin the player to the roof).
     * Functional spec §10.5.
     */
    private static boolean hasWayUp(ServerPlayer player) {
        ServerLevel level = player.level();
        BlockPos.MutableBlockPos pos =
                BlockPos.containing(player.getEyePosition()).mutable();
        for (int step = 0; step <= WAY_UP; step++) {
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) {
                return true;
            }
            if (!state.getFluidState().is(FluidTags.SWIMMABLE)
                    || !state.getCollisionShape(level, pos).isEmpty()) {
                return false;
            }
            pos.move(Direction.UP);
        }
        return false;
    }

    /**
     * Whether {@code player} may be pushed by a rescue at all: not creative and not riding. Functional spec §10.2.
     */
    private static boolean canBePushed(ServerPlayer player) {
        return !player.isCreative() && !player.isPassenger();
    }

    /** Whether {@code player} is in lava and no rule keeps a vex from pulling them out. Functional spec §10.3. */
    private static boolean needsLavaPull(ServerPlayer player) {
        long now = player.level().getGameTime();
        return player.isInLava()
                && wantsLavaPull(player)
                && now >= LAVA_PAUSED_UNTIL.getOrDefault(player.getUUID(), 0L);
    }

    /**
     * Whether {@code player} is the kind of player a lava pull is for: not immune, pushable.
     * Functional spec §10.2, §10.3.
     */
    private static boolean wantsLavaPull(ServerPlayer player) {
        ResourceKey<Level> dimension = player.level().dimension();
        return (dimension.equals(Level.OVERWORLD) || dimension.equals(Level.NETHER))
                && canBePushed(player)
                && !player.hasEffect(MobEffects.FIRE_RESISTANCE);
    }

    /**
     * Starts a rescue of {@code kind} when a rescuer is within {@code range}; it goes to the player's side. The
     * move can take the rescuer away from the target it was fighting: it keeps that target only if the target is
     * still within the vex's reach from the player's side, otherwise the vex's own rules drop it.
     * Functional spec §10.1.
     */
    private static void start(ServerPlayer player, Kind kind, double range) {
        UUID id = player.getUUID();
        nearestRescuer(player, range).ifPresent(vex -> {
            Rescue rescue = new Rescue(kind, vex, player.level().getGameTime());
            RUNNING.put(id, rescue);
            placeBeside(vex, player);
            carryOn(player, rescue);
        });
    }

    /** The nearest vex within {@code range} that {@link #holds} {@code player}, if any. Functional spec §10.1. */
    static Optional<BoundVex> nearestRescuer(ServerPlayer player, double range) {
        return player
                .level()
                .getEntitiesOfClass(
                        BoundVex.class,
                        player.getBoundingBox().inflate(range),
                        vex -> holds(vex, player) && vex.distanceTo(player) <= range)
                .stream()
                .min(Comparator.comparingDouble(vex -> vex.distanceToSqr(player)));
    }

    /**
     * Whether {@code vex} can (still) rescue {@code player}: alive, here, following, and theirs.
     * Functional spec §10.1.
     */
    private static boolean holds(BoundVex vex, ServerPlayer player) {
        return vex.isAlive()
                && !vex.isRemoved()
                && !vex.isStaying()
                && vex.level().equals(player.level())
                && vex.isSummonedBy(player.getUUID());
    }

    /** One tick of a running rescue: the tail counts down, otherwise the kind's work goes on. */
    private static void carryOn(ServerPlayer player, Rescue rescue) {
        long now = player.level().getGameTime();
        if (rescue.tailUntil != 0) {
            if (now >= rescue.tailUntil) {
                drop(player.getUUID());
            }
            return;
        }
        switch (rescue.kind) {
            case LAVA -> lava(player, rescue, now);
            case DROWNING -> drowning(player, rescue, now);
            case VOID ->
                throw new IllegalStateException(
                        "a void catch starts as a tail (startTail) and never has work to carry on: " + rescue.kind);
        }
    }

    /**
     * One tick of a drowning push: ends at the surface, when the way up closes, on the limit or when not needed.
     * Functional spec §10.5.
     */
    private static void drowning(ServerPlayer player, Rescue rescue, long now) {
        if (!wantsDrowningPush(player)
                || !player.isUnderWater()
                || !hasWayUp(player)
                || now - rescue.start >= DROWNING_LIMIT) {
            drop(player.getUUID());
            return;
        }
        push(player, RescuePush.drowningPush(vector(player.getKnownMovement())));
    }

    /** One tick of a lava pull: counts the ticks out of lava, ends the pull, or pushes. Functional spec §10.3. */
    private static void lava(ServerPlayer player, Rescue rescue, long now) {
        if (!wantsLavaPull(player)) {
            drop(player.getUUID());
            return;
        }
        if (player.isInLava()) {
            rescue.outOfLava = 0;
        } else {
            rescue.outOfLava++;
        }
        boolean out = rescue.outOfLava > 0;
        if (rescue.outOfLava >= OUT_OF_LAVA || (out && player.onGround()) || now - rescue.start >= LAVA_LIMIT) {
            endLava(player, rescue, now, out);
            return;
        }
        if (!out) {
            RescuePush.Vector v = vector(player.getKnownMovement());
            Vec3 at = player.position();
            push(
                    player,
                    StandableSpots.shore(player.level(), at)
                            .map(spot -> RescuePush.lavaPull(v, spot.getX() + 0.5 - at.x, spot.getZ() + 0.5 - at.z))
                            .orElseGet(() -> RescuePush.lavaLift(v)));
        }
    }

    /**
     * Ends a lava pull: starts the pause, then in the Nether (player out of lava) the bucket and its tail.
     * Functional spec §10.3, §10.4.
     */
    private static void endLava(ServerPlayer player, Rescue rescue, long now, boolean out) {
        LAVA_PAUSED_UNTIL.put(player.getUUID(), now + LAVA_PAUSE);
        if (out && player.level().dimension().equals(Level.NETHER)) {
            douse(player);
            showInHand(rescue, new ItemStack(Items.WATER_BUCKET), now);
        } else {
            drop(player.getUUID());
        }
    }

    /**
     * The Nether's water bucket: the sounds, the splash, the fire out. No water block is placed.
     * Functional spec §10.4.
     */
    private static void douse(ServerPlayer player) {
        ServerLevel level = player.level();
        level.playSound(
                null,
                player.getX(),
                player.getY(),
                player.getZ(),
                SoundEvents.BUCKET_EMPTY,
                SoundSource.NEUTRAL,
                1.0F,
                1.0F);
        level.playSound(
                null,
                player.getX(),
                player.getY(),
                player.getZ(),
                SoundEvents.FIRE_EXTINGUISH,
                SoundSource.NEUTRAL,
                0.7F,
                1.0F);
        level.sendParticles(
                ParticleTypes.SPLASH, player.getX(), player.getY(0.5), player.getZ(), SPLASHES, 0.3, 0.5, 0.3, 0.0);
        player.clearFire();
    }

    /**
     * Starts the tail: the rescue remembers {@code item} and shows it for {@link #TAIL} ticks. The item is conjured
     * here whenever the rescuer's hand is not conjured (every vex with no AI, which never runs {@link RescueGoal} and
     * has no job, and a vex with AI between jobs or in a job's approach). A job may still be running, though: when
     * {@link RescueGoal} preempts it, the job's {@code stop} dismisses the hand, and that would take the item with it.
     * So the goal keeps conjuring the item on each of its ticks ({@link #conjureTail(BoundVex)}), which repairs such a
     * dismissal on the same or the next tick.
     */
    private static void showInHand(Rescue rescue, ItemStack item, long now) {
        rescue.tailItem = item;
        rescue.tailUntil = now + TAIL;
        conjureTail(rescue);
    }

    /**
     * Called by {@link RescueGoal} on each of its ticks: when {@code vex}'s rescue is in its tail and has an item,
     * puts the item in the vex's main hand if the hand is not conjured. This is self-healing: a job that was
     * preempted dismisses the hand in its {@code stop}, after the tail may have conjured the item at its start, and
     * the next call conjures it again. Does nothing in any other state, and nothing while a job's own conjured item
     * is in the hand (that item is the job's to dismiss).
     *
     * @param vex the vex that may be a rescuer
     */
    static void conjureTail(BoundVex vex) {
        for (Rescue rescue : RUNNING.values()) {
            if (rescue.rescuer.equals(vex)) {
                conjureTail(rescue);
                return;
            }
        }
    }

    /**
     * Conjures the tail's item if the rescue is in its tail, has an item and the rescuer's main hand is not conjured;
     * keeps {@link Rescue#conjured} true exactly while the hand holds this rescue's item.
     */
    private static void conjureTail(Rescue rescue) {
        if (rescue.tailUntil == 0 || rescue.tailItem == null) {
            return;
        }
        if (!rescue.rescuer.isConjured(EquipmentSlot.MAINHAND)) {
            rescue.rescuer.conjure(EquipmentSlot.MAINHAND, rescue.tailItem);
            rescue.conjured = true;
        } else if (!holdsTailItem(rescue)) {
            rescue.conjured = false;
        }
    }

    /** Whether the rescuer's main hand holds the item this rescue conjured (and not a job's own conjured item). */
    private static boolean holdsTailItem(Rescue rescue) {
        return rescue.conjured
                && rescue.tailItem != null
                && rescue.rescuer.isConjured(EquipmentSlot.MAINHAND)
                && ItemStack.matches(rescue.rescuer.getMainHandItem(), rescue.tailItem);
    }

    /** Gives the player the velocity {@code v} and marks it for sending to their client. */
    private static void push(ServerPlayer player, RescuePush.Vector v) {
        player.setDeltaMovement(v.x(), v.y(), v.z());
        player.syncVelocity = true;
    }

    /** The pure core's vector for {@code v}. */
    private static RescuePush.Vector vector(Vec3 v) {
        return new RescuePush.Vector(v.x, v.y, v.z);
    }

    /**
     * Ends the player's rescue, whatever its state, and gives the rescuer's hand back if it currently holds this
     * rescue's item (a job's own conjured item is never dismissed here).
     */
    private static void drop(UUID player) {
        Rescue rescue = RUNNING.remove(player);
        if (rescue != null && rescue.rescuer.isAlive() && holdsTailItem(rescue)) {
            rescue.rescuer.dismiss(EquipmentSlot.MAINHAND);
        }
    }

    /**
     * The point at a player's side where their rescuer hangs: 0.6 blocks to the right of the way they face, 1.2 above
     * their feet.
     *
     * @param player the player
     * @return the point
     */
    static Vec3 sideOf(ServerPlayer player) {
        double yaw = Math.toRadians(player.getYRot());
        return player.position().add(-Math.cos(yaw) * SIDE, SIDE_HEIGHT, -Math.sin(yaw) * SIDE);
    }

    /**
     * Puts {@code vex} at the player's side, still. Vexes pass through blocks, so any point works. A target out of
     * the vex's reach from there is dropped by the vex's own rules, not here. Functional spec §10.1.
     *
     * @param vex the rescuer
     * @param player the player
     */
    static void placeBeside(BoundVex vex, ServerPlayer player) {
        Vec3 side = sideOf(player);
        vex.setPos(side.x, side.y, side.z);
        vex.setDeltaMovement(Vec3.ZERO);
    }
}
