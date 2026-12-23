package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import com.mojang.logging.LogUtils;
import io.github.willrieske.spellcraft.morph.Shells;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

/** Steering a shell by its rider's input (Morph spec §6.12, §14 Steering 2). */
final class ShellSteeringGameTests {
    /** The batch of the sweep: it runs alone, so no other test's mob is near the mobs it spawns. */
    private static final String SWEEP = "morph_sweep";

    /** Ticks each kind is steered for in the sweep. */
    private static final int SWEEP_TICKS = 6;

    /**
     * Body ticks of the sweep: room for 150 kinds at {@code SWEEP_TICKS + 2} ticks each (the steering ticks, one tick
     * to mount and one pause). At 26.3.0.23-beta the sweep has 93 vanilla kinds with attributes (the {@code .put(}
     * lines of {@code DefaultAttributes}) plus 3 of this mod's, about 96 kinds, so about 770 ticks (about 40 seconds)
     * of the 1200 the budget allows: a margin of half. A NeoForge bump that adds kinds eats it silently; raise the 150
     * when the sweep's report shows more than about 140 kinds.
     */
    private static final int SWEEP_BODY_TICKS = 150 * (SWEEP_TICKS + 2);

    /** The least distance a steered shell must cover to count as steered. */
    private static final double MOVED = 0.02;

    /**
     * The kinds a rider cannot steer, by id, predicted from the sources and confirmed by the sweep: squid and
     * glow squid ({@code Squid.travel} ignores the input) and the shulker ({@code getDeltaMovement} is always zero).
     * The ender dragon is not one: {@code Shells.onDragonTick} flies it. Every change goes into docs/api-notes.md
     * §29, "Kinds that do not steer", with the reason.
     */
    private static final Set<String> NOT_STEERED =
            Set.of("minecraft:glow_squid", "minecraft:shulker", "minecraft:squid");

    /** Logs the sweep's per-kind report, which is copied into docs/api-notes.md §29, "Kinds that do not steer". */
    private static final Logger LOGGER = LogUtils.getLogger();

    private ShellSteeringGameTests() {}

    /** Registers every steering test; {@code SpellcraftGameTests} calls it once. */
    static void registerAll() {
        kind("wolf", EntityTypes.WOLF);
        kind("slime", EntityTypes.SLIME);
        kind("cod", EntityTypes.COD);
        kind("wither", EntityTypes.WITHER);
        kind("pig", EntityTypes.PIG);
        kind("horse", EntityTypes.HORSE);
        FangGameTests.addPadded(
                SHARED, "shell_steering_turns_the_shell_to_its_rider", ShellSteeringGameTests::turnsTheShellToItsRider);
        FangGameTests.addPadded(SHARED, "shell_steering_passes_the_jump_key", ShellSteeringGameTests::passesTheJumpKey);
        FangGameTests.addPadded(
                SHARED,
                "shell_steering_uses_the_kinds_movement_speed",
                ShellSteeringGameTests::usesTheKindsMovementSpeed);
        FangGameTests.addPadded(
                SHARED,
                "shell_steering_the_server_leaves_a_real_riders_shell_still",
                ShellSteeringGameTests::theServerLeavesARealRidersShellStill);
        FangGameTests.addPadded(
                SHARED,
                "shell_steering_a_saddled_horse_that_is_no_shell_rides_as_in_vanilla",
                ShellSteeringGameTests::aSaddledHorseThatIsNoShellRidesAsInVanilla);
        FangGameTests.addPadded(
                SHARED,
                "shell_steering_walks_on_the_ground_and_steps_up",
                ShellSteeringGameTests::walksOnTheGroundAndStepsUp);
        FangGameTests.addPadded(SHARED, "shell_steering_a_cod_shell_swims", ShellSteeringGameTests::aCodShellSwims);
        FangGameTests.addPadded(
                SHARED,
                "shell_steering_a_horse_shell_walks_backward_at_full_speed",
                ShellSteeringGameTests::aHorseShellWalksBackwardAtFullSpeed);
        FangGameTests.addPadded(
                SHARED, "shell_steering_strafes_to_the_riders_left", ShellSteeringGameTests::strafesToTheRidersLeft);
        FangGameTests.addPadded(
                SHARED,
                "shell_steering_a_pig_shell_stands_still_without_input",
                ShellSteeringGameTests::aPigShellStandsStillWithoutInput);
        FangGameTests.addPadded(
                SWEEP, "shell_steering_sweep_every_kind", SWEEP_BODY_TICKS, ShellSteeringGameTests::sweepEveryKind);
    }

    /** Registers {@link #steers} for one kind, as {@code shell_steering_steers_<name>}. */
    private static void kind(String name, EntityType<? extends Mob> type) {
        FangGameTests.addPadded(SHARED, "shell_steering_steers_" + name, helper -> steers(helper, type));
    }

    /**
     * When the rider of a shell of this kind looks west (yaw 90) and holds forward for ten ticks, the shell should
     * move west and face west: a direction a spawned shell (yaw 0) does not already face.
     *
     * <p>Method under test: {@link Shells#riddenInput}, {@link Shells#turnToRider} and {@link Shells#riddenSpeed},
     * through the Mixin on {@code LivingEntity.travelRidden}
     *
     * <p>Morph spec §6.12.
     */
    static void steers(GameTestHelper helper, EntityType<? extends Mob> type) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, type);
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        double startZ = shell.getZ();
        double startX = shell.getX();
        rider.setYRot(90.0F);

        // Act
        BoundVexTestSupport.everyTick(helper, () -> rider.zza = 1.0F);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(10, () -> {
                    double west = startX - shell.getX();
                    helper.assertTrue(west > MOVED, "the shell moved west, got " + west);
                    helper.assertTrue(
                            Math.abs(shell.getZ() - startZ) < west, "and not sideways, got " + (shell.getZ() - startZ));
                    helper.assertValueEqual(shell.getYRot(), 90.0F, "it faces west");
                })
                .thenSucceed();
    }

    /**
     * When the rider of a wolf shell looks south and holds strafe left for ten ticks, the shell should move east (a
     * player's left when it looks south) and not along its facing.
     *
     * <p>Method under test: {@link Shells#riddenInput}, through the Mixin on {@code LivingEntity.travelRidden}
     *
     * <p>Morph spec §6.12.
     */
    static void strafesToTheRidersLeft(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        Vec3 start = shell.position();
        rider.setYRot(0.0F);

        // Act
        BoundVexTestSupport.everyTick(helper, () -> rider.xxa = 1.0F);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(10, () -> {
                    Vec3 moved = shell.position().subtract(start);
                    helper.assertTrue(moved.x > MOVED, "the shell strafed east, got " + moved.x);
                    helper.assertTrue(Math.abs(moved.z) < moved.x, "and not along its facing, got " + moved.z);
                })
                .thenSucceed();
    }

    /**
     * When the rider of a wolf shell looks west (yaw 90) and up (pitch 40), the wolf's body and head should face west
     * on the next ticks and its pitch should be half its rider's.
     *
     * <p>Method under test: {@link Shells#turnToRider}
     *
     * <p>Morph spec §6.12.
     */
    static void turnsTheShellToItsRider(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);

        // Act
        rider.setYRot(90.0F);
        rider.setXRot(40.0F);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    helper.assertValueEqual(shell.getYRot(), 90.0F, "the shell's yaw");
                    helper.assertValueEqual(shell.getXRot(), 20.0F, "the shell's pitch is half its rider's");
                    helper.assertValueEqual(shell.yBodyRot, 90.0F, "the shell's body yaw");
                    helper.assertValueEqual(shell.yHeadRot, 90.0F, "the shell's head yaw");
                })
                .thenSucceed();
    }

    /**
     * When the rider of a wolf shell holds the jump key, the wolf should be jumping on the next ticks; when the rider
     * lets go, it should stop.
     *
     * <p>Method under test: {@link Shells#turnToRider}
     *
     * <p>Morph spec §6.12.
     */
    static void passesTheJumpKey(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);

        // Act
        rider.setJumping(true);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(shell.isJumping(), "the shell jumps while its rider holds jump");
                    rider.setJumping(false);
                })
                .thenExecuteAfter(2, () -> helper.assertFalse(shell.isJumping(), "and stops when the rider lets go"))
                .thenSucceed();
    }

    /**
     * When a wolf shell is ridden, its speed should be the wolf's movement-speed attribute, not the 0 a mob whose AI
     * does not run would have.
     *
     * <p>Method under test: {@link Shells#riddenSpeed}
     *
     * <p>Morph spec §14 (Steering 2).
     */
    static void usesTheKindsMovementSpeed(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        shell.setSpeed(0.0F);

        // Act
        MorphTestSupport.simRider(helper, shell);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(
                        2,
                        () -> helper.assertValueEqual(
                                shell.getSpeed(),
                                (float) shell.getAttributeValue(Attributes.MOVEMENT_SPEED),
                                "the shell's speed"))
                .thenSucceed();
    }

    /**
     * When a real (client authoritative) player rides a wolf shell and holds forward, the server should turn the shell
     * to the rider but not move it: moving a ridden mob is the client's job, and the server only accepts the client's
     * moves.
     *
     * <p>Method under test: {@link Shells#turnToRider}, and vanilla's {@code LivingEntity.travelRidden}
     *
     * <p>Morph spec §10.
     */
    static void theServerLeavesARealRidersShellStill(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        Vec3 start = shell.position();
        rider.setYRot(90.0F);

        // Act
        BoundVexTestSupport.everyTick(helper, () -> rider.zza = 1.0F);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(10, () -> {
                    helper.assertTrue(shell.position().distanceTo(start) < 1.0e-6, "the server did not move the shell");
                    helper.assertValueEqual(shell.getYRot(), 90.0F, "but it turned the shell to its rider");
                })
                .thenSucceed();
    }

    /**
     * When a player rides a saddled horse that is not a shell and holds forward, the horse should move as vanilla
     * moves it: the steering Mixin leaves every mob that is not a shell alone. When the rider then holds back, the
     * horse should walk at a quarter of the forward distance, not the full distance a shell walks
     * ({@code AbstractHorse.getRiddenInput}); this is what goes red if the Mixin drops its {@code isShell} guard. When
     * the rider then looks east, the horse should turn to it ({@code AbstractHorse.tickRidden},
     * {@code AbstractHorse.java:722-726}), which goes red if the turn Mixin stops calling the original for a mob that
     * is no shell. The speed Mixin cannot be pinned the same way: a horse's own ridden speed is its movement-speed
     * attribute, which is what a shell uses.
     *
     * <p>Method under test: the Mixin on {@code LivingEntity.travelRidden}, on a mob that is not a shell
     *
     * <p>Morph spec §14 (Steering 2).
     */
    static void aSaddledHorseThatIsNoShellRidesAsInVanilla(GameTestHelper helper) {
        // Arrange
        Horse horse = MorphTestSupport.plain(helper, EntityTypes.HORSE);
        horse.setTamed(true);
        horse.setItemSlot(EquipmentSlot.SADDLE, new ItemStack(Items.SADDLE));
        ServerPlayer rider = MockPlayers.serverSimulated(helper, GameType.SURVIVAL);
        MorphTestSupport.mount(helper, rider, horse);
        helper.assertFalse(Shells.isShell(horse), "setup: the horse is not a shell");
        helper.assertTrue(rider.equals(horse.getControllingPassenger()), "setup: vanilla lets the rider control it");
        double[] distance = new double[2];

        // Act and Assert
        walkForwardThenBack(helper, horse, rider, distance)
                .thenExecuteAfter(0, () -> {
                    helper.assertTrue(distance[1] > MOVED, "setup: the horse also moved north, got " + distance[1]);
                    helper.assertTrue(
                            distance[1] < 0.5 * distance[0],
                            "vanilla walks a ridden horse backward at a quarter, got " + distance[1] + " of "
                                    + distance[0]);
                    rider.setYRot(-90.0F);
                })
                .thenExecuteAfter(
                        4,
                        () -> helper.assertValueEqual(
                                horse.getYRot(), -90.0F, "the horse turned to where its rider looks, as in vanilla"))
                .thenSucceed();
    }

    /**
     * Holds forward for ten ticks with the rider looking south, puts {@code mob} back where it started, then holds
     * back for ten ticks. The distances walked are written to {@code distance}: forward south at index 0, backward
     * north at index 1. The returned sequence has run both walks when its next step runs; the caller adds the
     * assertions on the distances and ends the test. Asserts that the mob walked forward at all.
     *
     * @param helper the test's helper
     * @param mob the ridden mob
     * @param rider the player in or on it, whose moves the server simulates
     * @param distance where the two distances are written (two elements)
     * @return the test's sequence, after both walks
     */
    private static GameTestSequence walkForwardThenBack(
            GameTestHelper helper, Mob mob, ServerPlayer rider, double[] distance) {
        Vec3 start = mob.position();
        float[] key = {1.0F};
        rider.setYRot(0.0F);
        BoundVexTestSupport.everyTick(helper, () -> rider.zza = key[0]);
        return helper.startSequence()
                .thenExecuteAfter(10, () -> {
                    distance[0] = mob.getZ() - start.z;
                    helper.assertTrue(distance[0] > MOVED, "setup: the mob walked forward, got " + distance[0]);
                    // The mob is moved, not its mounted rider: moving a mounted player would release it.
                    mob.setPos(start);
                    mob.setDeltaMovement(Vec3.ZERO);
                    key[0] = -1.0F;
                })
                .thenExecuteAfter(10, () -> distance[1] = start.z - mob.getZ());
    }

    /**
     * When a wolf shell stands on a stone floor with gravity on and its rider holds forward, the wolf should walk
     * south along the floor and up a one-block step onto a stone plateau (a controlled mob steps up full blocks); and
     * when the rider then lets go of forward and holds jump, the wolf should leave the ground. Every other test hangs
     * its shell in the air with no gravity, where the air branch of {@code travel} applies; this one is the ground.
     *
     * <p>Method under test: the Mixin on {@code LivingEntity.travelRidden} ({@link Shells#riddenInput},
     * {@link Shells#riddenSpeed}, {@link Shells#turnToRider}) on the ground
     *
     * <p>Morph spec §6.12.
     */
    static void walksOnTheGroundAndStepsUp(GameTestHelper helper) {
        // Arrange
        // The floor is one block under HANG (so the shell stands on it at HANG) and the plateau one block higher from
        // the step's edge on; both lie in the cleared air of the padded box, relative to the test's structure.
        int floorY = (int) MorphTestSupport.HANG.y - 1;
        for (int x = -1; x <= 3; x++) {
            for (int z = -1; z <= 9; z++) {
                helper.setBlock(new BlockPos(x, floorY, z), Blocks.STONE);
                if (z >= 4) {
                    helper.setBlock(new BlockPos(x, floorY + 1, z), Blocks.STONE);
                }
            }
        }
        double stepEdgeZ = helper.absoluteVec(new Vec3(0.0, 0.0, 4.0)).z;
        double plateauTopY = helper.absoluteVec(MorphTestSupport.HANG.add(0.0, 1.0, 0.0)).y;
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        shell.setNoGravity(false);
        shell.setPos(helper.absoluteVec(MorphTestSupport.HANG));
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        rider.setYRot(0.0F);
        boolean[] holdForward = {true};

        // Act
        BoundVexTestSupport.everyTick(helper, () -> rider.zza = holdForward[0] ? 1.0F : 0.0F);

        // Assert
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        shell.getZ() > stepEdgeZ + 1.0, "the shell walked past the step's edge, got z " + shell.getZ()))
                .thenExecute(() -> {
                    holdForward[0] = false;
                    helper.assertTrue(
                            Math.abs(shell.getY() - plateauTopY) < 1.0e-3,
                            "the shell stepped up onto the plateau, got y " + shell.getY());
                    helper.assertTrue(shell.onGround(), "and stands on it");
                    rider.setJumping(true);
                })
                .thenWaitUntil(() -> helper.assertFalse(shell.onGround(), "the shell hops while its rider holds jump"))
                .thenSucceed();
    }

    /**
     * When a cod shell floats in water and its rider holds forward, the cod should swim south. A fish swims by its
     * own fixed water acceleration (0.01, {@code AbstractFish.travelInWater}), which ignores the ridden speed, so
     * this test only asks that it moves.
     *
     * <p>Method under test: the Mixin on {@code LivingEntity.travelRidden}, on a kind whose water travel is its own
     *
     * <p>Morph spec §6.12.
     */
    static void aCodShellSwims(GameTestHelper helper) {
        // Arrange
        BlockPos middle = BlockPos.containing(MorphTestSupport.HANG);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    helper.setBlock(middle.offset(dx, dy, dz), Blocks.WATER);
                }
            }
        }
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.COD);
        shell.setPos(helper.absoluteVec(MorphTestSupport.HANG));
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        double startZ = shell.getZ();
        rider.setYRot(0.0F);

        // Act
        BoundVexTestSupport.everyTick(helper, () -> rider.zza = 1.0F);

        // Assert
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        shell.getZ() - startZ > MOVED, "the cod swam south, got " + (shell.getZ() - startZ)))
                .thenSucceed();
    }

    /**
     * When the rider of a horse shell holds back for ten ticks, the shell should move north about as far as it moves
     * south when its rider holds forward for ten ticks, not the quarter of that a ridden horse walks backward in
     * vanilla ({@code AbstractHorse.getRiddenInput}). Only the steering Mixin takes the horse's own input away, so
     * this test goes red if that wrap stops applying to a kind that overrides the method.
     *
     * <p>Method under test: {@link Shells#riddenInput}, through the Mixin on {@code LivingEntity.travelRidden}, on a
     * kind whose own {@code getRiddenInput} slows backward walking
     *
     * <p>Morph spec §6.12.
     */
    static void aHorseShellWalksBackwardAtFullSpeed(GameTestHelper helper) {
        // Arrange
        Horse shell = MorphTestSupport.shell(helper, EntityTypes.HORSE);
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        double[] distance = new double[2];

        // Act and Assert
        walkForwardThenBack(helper, shell, rider, distance)
                .thenExecuteAfter(
                        0,
                        () -> helper.assertTrue(
                                distance[1] > 0.5 * distance[0],
                                "backward covered more than half of forward's " + distance[0] + ", got " + distance[1]))
                .thenSucceed();
    }

    /**
     * When the rider of a pig shell holds no key for ten ticks, the shell should stay where it is. A ridden pig walks
     * forward by itself in vanilla ({@code Pig.getRiddenInput} always answers "forward"), so
     * {@code shell_steering_steers_pig} passes with or without the steering Mixin; only the Mixin takes the pig's own
     * input away, and this test goes red if that wrap stops applying to the pig.
     *
     * <p>Method under test: {@link Shells#riddenInput}, through the Mixin on {@code LivingEntity.travelRidden}, on a
     * kind whose own {@code getRiddenInput} ignores its rider
     *
     * <p>Morph spec §6.12.
     */
    static void aPigShellStandsStillWithoutInput(GameTestHelper helper) {
        // Arrange
        Pig shell = MorphTestSupport.shell(helper, EntityTypes.PIG);
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        Vec3 start = shell.position();
        rider.setYRot(0.0F);

        // Act: the rider holds no key, so there is nothing to do but wait

        // Assert
        helper.startSequence()
                .thenExecuteAfter(10, () -> {
                    double moved = shell.position().distanceTo(start);
                    helper.assertTrue(moved < MOVED, "the pig shell stayed put, moved " + moved);
                })
                .thenSucceed();
    }

    /**
     * When every registered kind that has attributes is built as a shell in turn and its rider holds forward, each
     * kind that is a mob should be controlled by the rider, no kind should die or be removed while it is steered, and
     * the kinds that do not move should be exactly the recorded list. The full report is logged for
     * docs/api-notes.md §29. This builds raw mobs with the no-AI and no-gravity flags, not shells from entries: Task
     * 7b's {@code every_kind_builds_a_shell} builds each kind through {@code MorphTestSupport.spawn}.
     *
     * <p>Method under test: {@link Shells#controller} and the steering Mixin, for every kind
     *
     * <p>Morph spec §16 (step 1: "every registered living kind builds a shell that steers").
     */
    static void sweepEveryKind(GameTestHelper helper) {
        // Arrange
        ServerPlayer rider = MockPlayers.serverSimulated(helper, GameType.SURVIVAL);
        // Not mounted yet, so moving it is safe (a mounted player would be released); each shell spawns at HANG too.
        MockPlayers.moveTo(helper, rider, MorphTestSupport.HANG);
        List<EntityType<?>> kinds = BuiltInRegistries.ENTITY_TYPE.stream()
                .filter(DefaultAttributes::hasSupplier)
                .filter(type -> !EntityTypes.PLAYER.equals(type))
                .sorted(Comparator.comparing(type -> EntityType.getKey(type).toString()))
                .toList();
        Set<String> notSteered = new TreeSet<>();
        Set<String> died = new TreeSet<>();
        List<String> report = new ArrayList<>();

        // Act
        sweep(helper, rider, kinds, 0, new Outcome(notSteered, died, report));
    }

    /**
     * What the sweep finds out.
     *
     * @param notSteered the kinds that stayed alive and did not move
     * @param died the kinds that died or were removed while steered (they say nothing about steering)
     * @param report one line per kind
     */
    private record Outcome(Set<String> notSteered, Set<String> died, List<String> report) {}

    /**
     * Sweeps the kind at {@code index}: builds it as a shell at HANG, mounts {@code rider} on it, lets the rider hold
     * forward for {@link #SWEEP_TICKS} ticks, records the outcome, discards the shell, then, one tick later, calls
     * itself for the next index. At the end it asserts the outcome. Recursion through delays, not a loop, because each
     * kind needs game ticks to pass.
     *
     * @param helper the test's helper
     * @param rider the server-simulated mock player
     * @param kinds every kind to sweep, in order
     * @param index the kind to sweep in this call
     * @param outcome where the outcomes are collected
     */
    private static void sweep(
            GameTestHelper helper, ServerPlayer rider, List<EntityType<?>> kinds, int index, Outcome outcome) {
        if (index == kinds.size()) {
            // Assert
            LOGGER.info("Morph sweep ({} kinds):\n{}", kinds.size(), String.join("\n", outcome.report()));
            helper.assertTrue(
                    outcome.died().isEmpty(), "kinds that died or were removed while steered: " + outcome.died());
            helper.assertValueEqual(outcome.notSteered(), NOT_STEERED, "the kinds a rider cannot steer");
            helper.succeed();
            return;
        }
        Set<String> notSteered = outcome.notSteered();
        Set<String> died = outcome.died();
        List<String> report = outcome.report();
        EntityType<?> type = kinds.get(index);
        String id = EntityType.getKey(type).toString();
        Runnable next = () -> sweep(helper, rider, kinds, index + 1, outcome);
        Entity entity = type.create(helper.getLevel(), EntitySpawnReason.MOB_SUMMONED);
        if (!(entity instanceof Mob shell)) {
            report.add(id + ": " + (entity == null ? "cannot be created here" : "not a mob"));
            next.run();
            return;
        }
        Vec3 at = helper.absoluteVec(MorphTestSupport.HANG);
        shell.snapTo(at.x, at.y, at.z, 0.0F, 0.0F);
        shell.setNoAi(true);
        shell.setNoGravity(true);
        Shells.mark(shell);
        helper.getLevel().addFreshEntity(shell);
        // Also discards it if the test fails or throws before the delayed callback below does.
        GameTestSupport.whenDone(helper, shell::discard);
        rider.setYRot(0.0F);
        rider.zza = 1.0F;
        if (!rider.startRiding(shell, true, false) || !rider.equals(shell.getControllingPassenger())) {
            throw helper.assertionException(id + " cannot be ridden and controlled as a shell");
        }
        MorphTestSupport.adopt(rider, shell); // each kind is its own morph, or the check would change the rider back
        helper.runAfterDelay(SWEEP_TICKS, () -> {
            if (!shell.isAlive()) {
                died.add(id);
                report.add(id + ": died or was removed");
                shell.discard();
                helper.runAfterDelay(1, next);
                return;
            }
            double south = shell.getZ() - at.z;
            if (south <= MOVED) {
                notSteered.add(id);
            }
            report.add(id + ": moved " + south + ", speed " + shell.getAttributeValue(Attributes.MOVEMENT_SPEED));
            shell.discard();
            helper.runAfterDelay(1, next);
        });
    }
}
