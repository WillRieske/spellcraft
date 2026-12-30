package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.morph.ShellMotion;
import io.github.willrieske.spellcraft.morph.Shells;
import io.github.willrieske.spellcraft.spell.rules.MorphMovement;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Swimming shells: speed, hovering, leaping, flopping, walking ashore (Morph Movement spec §5). */
final class ShellSwimmingGameTests {
    private static final Vec3 SOUTH = new Vec3(0.0, 0.0, 1.0);
    private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);
    private static final Vec3 DOWN = new Vec3(0.0, -1.0, 0.0);

    private static final List<EntityType<? extends Mob>> SWIMMERS = List.of(
            EntityTypes.COD,
            EntityTypes.SALMON,
            EntityTypes.TROPICAL_FISH,
            EntityTypes.PUFFERFISH,
            EntityTypes.TADPOLE,
            EntityTypes.SQUID,
            EntityTypes.GLOW_SQUID,
            EntityTypes.DOLPHIN,
            EntityTypes.GUARDIAN,
            EntityTypes.ELDER_GUARDIAN,
            EntityTypes.NAUTILUS,
            EntityTypes.ZOMBIE_NAUTILUS,
            EntityTypes.AXOLOTL,
            EntityTypes.TURTLE,
            EntityTypes.FROG,
            EntityTypes.DROWNED);

    private static final List<EntityType<? extends Mob>> FLOPPERS =
            List.of(EntityTypes.COD, EntityTypes.SQUID, EntityTypes.GUARDIAN, EntityTypes.DOLPHIN);

    private static final List<EntityType<? extends Mob>> SLOW_WALKERS =
            List.of(EntityTypes.FROG, EntityTypes.AXOLOTL, EntityTypes.NAUTILUS, EntityTypes.ZOMBIE_NAUTILUS);

    private ShellSwimmingGameTests() {}

    /** Registers every swimming test; {@code SpellcraftGameTests} calls it once. */
    static void registerAll() {
        for (EntityType<? extends Mob> type : SWIMMERS) {
            String name = ShellMotionTestSupport.kindName(type);
            boolean nautilus = type.equals(EntityTypes.NAUTILUS) || type.equals(EntityTypes.ZOMBIE_NAUTILUS);
            add("swims_forward_" + name, helper -> swims(helper, type, 1.0F, false, false, 0.0F, SOUTH));
            // A nautilus does not rise with the jump key (spec §6.3): its "up" is the rider looking straight up.
            add(
                    "swims_up_" + name,
                    nautilus
                            ? helper -> swims(helper, type, 1.0F, false, false, -90.0F, UP)
                            : helper -> swims(helper, type, 0.0F, true, false, 0.0F, UP));
            add("swims_down_" + name, helper -> swims(helper, type, 0.0F, false, true, 0.0F, DOWN));
            add("hovers_in_water_" + name, helper -> hoversInWater(helper, type));
        }
        for (EntityType<? extends Mob> type : FLOPPERS) {
            add("flops_" + ShellMotionTestSupport.kindName(type), helper -> flops(helper, type));
        }
        for (EntityType<? extends Mob> type : SLOW_WALKERS) {
            add("walks_" + ShellMotionTestSupport.kindName(type), helper -> walks(helper, type));
        }
        add("dives_where_its_rider_looks", ShellSwimmingGameTests::divesWhereItsRiderLooks);
        add("a_dolphin_leaps_out", ShellSwimmingGameTests::aDolphinLeapsOut);
        add("a_turtle_climbs_a_bank", ShellSwimmingGameTests::aTurtleClimbsABank);
        add("a_cod_ignores_jump_on_land", ShellSwimmingGameTests::aCodIgnoresJumpOnLand);
        add("a_cod_in_lava_walks", ShellSwimmingGameTests::aCodInLavaWalks);
        add("a_guardian_shows_that_it_moves", ShellSwimmingGameTests::aGuardianShowsThatItMoves);
        add("a_bee_in_water_flies_at_half_speed", ShellSwimmingGameTests::aBeeInWaterFliesAtHalfSpeed);
    }

    private static void add(String name, Consumer<GameTestHelper> body) {
        FangGameTests.addPadded(SHARED, "shell_swimming_" + name, body);
    }

    private static MorphMovement movement(EntityType<?> type) {
        return MorphMovement.of(EntityType.getKey(type).toString()).orElseThrow();
    }

    /**
     * When the rider of a swimming shell of this kind holds one key in water (or, for a nautilus going up, looks straight
     * up and holds forward), should the shell go that way at the kind's speed of the table.
     *
     * <p>Method under test: {@link ShellMotion#travel}
     *
     * <p>Morph Movement spec §5.2, §7.
     */
    static void swims(
            GameTestHelper helper,
            EntityType<? extends Mob> type,
            float forward,
            boolean jump,
            boolean sneak,
            float pitch,
            Vec3 direction) {
        // Arrange
        ShellMotionTestSupport.pool(helper, 8);
        Mob shell = MorphTestSupport.shell(helper, type);
        // The tank is 6 deep and a dolphin covers 3.85 blocks in 8 ticks: start away from the nearest limit. (An elder
        // guardian's box then reaches above the water in the down test; it still touches the water, so it still swims.)
        if (direction.equals(UP)) {
            shell.setPos(helper.absoluteVec(MorphTestSupport.HANG.add(0.0, -2.5, 0.0)));
        } else if (direction.equals(DOWN)) {
            shell.setPos(helper.absoluteVec(MorphTestSupport.HANG.add(0.0, 1.5, 0.0)));
        }
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        rider.setYRot(0.0F);
        rider.setXRot(pitch);
        Vec3[] before = new Vec3[1];

        // Act
        ShellMotionTestSupport.hold(helper, rider, 0.0F, forward, jump, sneak);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(ShellMotionTestSupport.UP_TO_SPEED + 1, () -> before[0] = shell.position())
                .thenExecuteAfter(
                        1,
                        () -> ShellMotionTestSupport.assertSpeed(
                                helper,
                                shell,
                                before[0],
                                direction,
                                movement(type).water()))
                .thenSucceed();
    }

    /**
     * When the rider of a swimming shell holds no key in water, should the shell neither sink nor rise, although gravity
     * acts on it.
     *
     * <p>Method under test: {@link ShellMotion#travel}
     *
     * <p>Morph Movement spec §5.2.
     */
    static void hoversInWater(GameTestHelper helper, EntityType<? extends Mob> type) {
        // Arrange
        ShellMotionTestSupport.pool(helper, 3);
        Mob shell = MorphTestSupport.shell(helper, type);
        shell.setNoGravity(false);
        MorphTestSupport.simRider(helper, shell);
        Vec3[] start = new Vec3[1];

        // Act: no key is held

        // Assert
        helper.startSequence()
                .thenExecuteAfter(5, () -> start[0] = shell.position())
                .thenExecuteAfter(10, () -> {
                    double moved = shell.position().distanceTo(start[0]);
                    helper.assertTrue(moved < 0.02, "the shell hovers, moved " + moved);
                })
                .thenSucceed();
    }

    /**
     * When a salmon's rider looks 45 degrees down in water and holds forward, should the salmon go down as fast as south.
     *
     * <p>Method under test: {@link ShellMotion#travel}
     *
     * <p>Morph Movement spec §5.2.
     */
    static void divesWhereItsRiderLooks(GameTestHelper helper) {
        // Arrange
        ShellMotionTestSupport.pool(helper, 8);
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.SALMON);
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        rider.setYRot(0.0F);
        rider.setXRot(45.0F);
        Vec3 start = shell.position();

        // Act
        ShellMotionTestSupport.hold(helper, rider, 0.0F, 1.0F, false, false);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(5, () -> {
                    Vec3 moved = shell.position().subtract(start);
                    helper.assertTrue(moved.y < -0.5, "down, got " + moved.y);
                    helper.assertTrue(Math.abs(moved.y + moved.z) < 0.1, "and as far south, got " + moved);
                })
                .thenSucceed();
    }

    /**
     * When a dolphin swims straight up out of the water, should rise at least a block above it, and then fall back.
     *
     * <p>Method under test: {@link ShellMotion#travel}
     *
     * <p>Morph Movement spec §5.3.
     */
    static void aDolphinLeapsOut(GameTestHelper helper) {
        // Arrange
        ShellMotionTestSupport.pool(helper, 3);
        double surface = helper.absoluteVec(MorphTestSupport.HANG.add(0.0, 3.0, 0.0)).y;
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.DOLPHIN);
        shell.setNoGravity(false);
        shell.setNoAi(false);
        shell.setPos(helper.absoluteVec(MorphTestSupport.HANG.add(0.0, -2.5, 0.0)));
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        rider.setXRot(-90.0F);

        // Act
        ShellMotionTestSupport.hold(helper, rider, 0.0F, 1.0F, false, false);

        // Assert
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(shell.getY() > surface + 1.0, "leaps, got " + shell.getY()))
                .thenWaitUntil(() -> helper.assertTrue(shell.getY() < surface, "falls back, got " + shell.getY()))
                .thenSucceed();
    }

    /**
     * When a turtle swims at the surface toward a bank whose top is level with the water's top layer, should end up on
     * the bank: only the climb code can lift it, because it looks level.
     *
     * <p>Method under test: {@link ShellMotion#travel}
     *
     * <p>Morph Movement spec §5.3, §11.2.
     */
    static void aTurtleClimbsABank(GameTestHelper helper) {
        // Arrange: the pool's south wall and what lies behind it are stone, level with the water's top layer, so the
        // stone's top is 0.11 above the surface
        ShellMotionTestSupport.pool(helper, 3);
        int top = (int) MorphTestSupport.HANG.y + 2;
        for (int x = -3; x <= 5; x++) {
            for (int z = 5; z <= 9; z++) {
                helper.setBlock(new BlockPos(x, top, z), Blocks.STONE);
                helper.setBlock(new BlockPos(x, top - 1, z), Blocks.STONE);
            }
        }
        double bank = helper.absoluteVec(new Vec3(0.0, top + 1.0, 0.0)).y;
        double edge = helper.absoluteVec(new Vec3(0.0, 0.0, 5.0)).z;
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.TURTLE);
        shell.setNoGravity(false);
        // Vanilla's room test (Entity.isFree) refuses a box that touches a block holding any fluid, however thin its
        // layer, so a box lifted 0.6 needs its bottom in the first block above the water: bottom 10.45, lifted 11.05.
        shell.setPos(helper.absoluteVec(MorphTestSupport.HANG.add(0.0, 2.45, 0.0)));
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        rider.setYRot(0.0F);
        rider.setXRot(0.0F);

        // Act
        ShellMotionTestSupport.hold(helper, rider, 0.0F, 1.0F, false, false);

        // Assert
        helper.startSequence()
                .thenWaitUntil(() -> {
                    helper.assertTrue(shell.getY() >= bank - 0.01, "on the bank, got " + (shell.getY() - bank));
                    helper.assertTrue(shell.getZ() > edge, "past its edge, got " + (shell.getZ() - edge));
                })
                .thenSucceed();
    }

    /**
     * When a flopper of this kind lies on land and its rider holds forward, should hop off the ground and get south at
     * 2 blocks a second, exactly not sideways: the hop of {@code ShellMotion}, not the kind's own (a cod's own hop walks
     * 8 blocks or more in the same 40 ticks).
     *
     * <p>Method under test: {@link ShellMotion#travel}
     *
     * <p>Morph Movement spec §5.4.
     */
    static void flops(GameTestHelper helper, EntityType<? extends Mob> type) {
        // Arrange
        ShellMotionTestSupport.floor(helper, 9);
        Mob shell = MorphTestSupport.shell(helper, type);
        shell.setNoGravity(false);
        shell.setNoAi(false); // a dolphin's own hop runs only with its AI
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        rider.setYRot(0.0F);
        Vec3 start = shell.position();
        double[] highest = {start.y};

        // Act
        ShellMotionTestSupport.hold(helper, rider, 0.0F, 1.0F, false, false);
        BoundVexTestSupport.everyTick(helper, () -> highest[0] = Math.max(highest[0], shell.getY()));

        // Assert
        helper.startSequence()
                .thenExecuteAfter(40, () -> {
                    Vec3 moved = shell.position().subtract(start);
                    helper.assertTrue(highest[0] - start.y > 0.5, "it hopped, got " + (highest[0] - start.y));
                    helper.assertTrue(moved.z > 3.0 && moved.z < 4.5, "south at 2 blocks a second, got " + moved.z);
                    helper.assertTrue(Math.abs(moved.x) < 1.0E-3, "and exactly not sideways, got " + moved.x);
                })
                .thenSucceed();
    }

    /**
     * When a cod lies on land and its rider holds jump, should not pass the jump key on to vanilla.
     *
     * <p>Method under test: {@link ShellMotion#takesJumpKey}
     *
     * <p>Morph Movement spec §5.4, §11.1.
     */
    static void aCodIgnoresJumpOnLand(GameTestHelper helper) {
        // Arrange
        ShellMotionTestSupport.floor(helper, 3);
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.COD);
        shell.setNoGravity(false);
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);

        // Act
        ShellMotionTestSupport.hold(helper, rider, 0.0F, 0.0F, true, false);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(5, () -> helper.assertFalse(shell.isJumping(), "vanilla never sees the key"))
                .thenSucceed();
    }

    /**
     * When a cod shell hangs in a block of lava, should its mode be {@code WALK}: swimmers in lava move as vanilla moves
     * them, and a flopper hops only out of the water.
     *
     * <p>Method under test: {@code ShellMotion.modeOf}
     *
     * <p>Morph Movement spec §5.6.
     */
    static void aCodInLavaWalks(GameTestHelper helper) {
        // Arrange
        for (int x = 0; x <= 2; x++) {
            for (int y = 7; y <= 9; y++) {
                for (int z = 0; z <= 2; z++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.LAVA);
                }
            }
        }
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.COD);
        shell.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 200));
        MorphTestSupport.simRider(helper, shell);

        // Act: no key is held

        // Assert
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(shell.isInLava(), "setup: the cod is in lava");
                    helper.assertValueEqual(ShellMotion.stateOf(shell).mode, ShellMotion.Mode.WALK, "the mode");
                })
                .thenSucceed();
    }

    /**
     * When a guardian shell swims with a moving rider, should the guardian show that it moves (its spikes lie down).
     *
     * <p>Method under test: {@link ShellMotion#onTickEnd}
     *
     * <p>Morph Movement spec §11.4.
     */
    static void aGuardianShowsThatItMoves(GameTestHelper helper) {
        // Arrange
        ShellMotionTestSupport.pool(helper, 8);
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.GUARDIAN);
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        rider.setYRot(0.0F);

        // Act
        ShellMotionTestSupport.hold(helper, rider, 0.0F, 1.0F, false, false);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(5, () -> helper.assertTrue(((Guardian) shell).isMoving(), "the guardian moves"))
                .thenSucceed();
    }

    /**
     * When a bee shell that flies swims in water and its rider holds forward, should it go at half its flying speed.
     *
     * <p>Method under test: {@link ShellMotion#travel}
     *
     * <p>Morph Movement spec §2.6.
     */
    static void aBeeInWaterFliesAtHalfSpeed(GameTestHelper helper) {
        // Arrange
        ShellMotionTestSupport.pool(helper, 8);
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.BEE);
        ShellMotion.State state = ShellMotion.stateOf(shell);
        state.flight = state.flight.tick(true).tick(false).tick(true).tick(false);
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        rider.setYRot(0.0F);
        rider.setXRot(0.0F);
        Vec3[] before = new Vec3[1];

        // Act
        ShellMotionTestSupport.hold(helper, rider, 0.0F, 1.0F, false, false);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(ShellMotionTestSupport.UP_TO_SPEED + 1, () -> before[0] = shell.position())
                .thenExecuteAfter(
                        1,
                        () -> ShellMotionTestSupport.assertSpeed(
                                helper,
                                shell,
                                before[0],
                                SOUTH,
                                movement(EntityTypes.BEE).air() * 0.5))
                .thenSucceed();
    }

    /**
     * When a shell of a kind with a walking speed walks south on stone, should go at that speed.
     *
     * <p>Method under test: {@link Shells#riddenSpeed}
     *
     * <p>Morph Movement spec §5.5, §11.6.
     */
    static void walks(GameTestHelper helper, EntityType<? extends Mob> type) {
        // Arrange
        ShellMotionTestSupport.floor(helper, 9);
        Mob shell = MorphTestSupport.shell(helper, type);
        shell.setNoGravity(false);
        shell.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 1000)); // a zombie nautilus burns in daylight
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        rider.setYRot(0.0F);
        Vec3[] before = new Vec3[1];

        // Act
        ShellMotionTestSupport.hold(helper, rider, 0.0F, 1.0F, false, false);

        // Assert: over a second, because a frog's friction on the ground is not a player's
        helper.startSequence()
                .thenExecuteAfter(10, () -> before[0] = shell.position())
                .thenExecuteAfter(20, () -> {
                    double perSecond = shell.position().subtract(before[0]).z;
                    double expected = movement(type).land();
                    helper.assertTrue(
                            Math.abs(perSecond - expected) < expected * ShellMotionTestSupport.SPEED_ERROR,
                            "walks " + expected + " blocks a second, got " + perSecond);
                })
                .thenSucceed();
    }
}
