package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.morph.ShellMotion;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PlayerRideableJumping;

/** The jump strength bar of horse-like shells (Morph Movement spec §6.1 to §6.4). */
final class ShellJumpBarGameTests {
    private static final int FULL = 100;
    private static final int TAP = 0;

    private static final List<EntityType<? extends Mob>> KINDS = List.of(
            EntityTypes.HORSE,
            EntityTypes.DONKEY,
            EntityTypes.MULE,
            EntityTypes.SKELETON_HORSE,
            EntityTypes.ZOMBIE_HORSE,
            EntityTypes.CAMEL,
            EntityTypes.CAMEL_HUSK,
            EntityTypes.NAUTILUS,
            EntityTypes.ZOMBIE_NAUTILUS);

    private ShellJumpBarGameTests() {}

    /** Registers every jump bar test; {@code SpellcraftGameTests} calls it once. */
    static void registerAll() {
        for (EntityType<? extends Mob> type : KINDS) {
            add("has_the_bar_" + ShellMotionTestSupport.kindName(type), helper -> hasTheBar(helper, type));
        }
        add("a_llama_has_no_bar", ShellJumpBarGameTests::aLlamaHasNoBar);
        add("a_full_charge_jumps_higher", ShellJumpBarGameTests::aFullChargeJumpsHigher);
        add("holding_jump_does_not_hop", ShellJumpBarGameTests::holdingJumpDoesNotHop);
        add("a_camel_dashes", ShellJumpBarGameTests::aCamelDashes);
        add("a_nautilus_dashes_in_water", ShellJumpBarGameTests::aNautilusDashesInWater);
        add("a_nautilus_does_not_rise_with_jump", ShellJumpBarGameTests::aNautilusDoesNotRiseWithJump);
        add("a_skeleton_horse_rises_in_water", ShellJumpBarGameTests::aSkeletonHorseRisesInWater);
    }

    private static void add(String name, Consumer<GameTestHelper> body) {
        FangGameTests.addPadded(SHARED, "shell_jump_bar_" + name, body);
    }

    /**
     * Waits until a camel can stand: a camel made without {@code finalizeSpawn} has its last pose change at tick 0 and is in
     * a pose transition until game time 52, so it refuses to move and cannot jump. A world's first ticks fall in that time
     * when only one class of tests runs.
     */
    private static void afterTheCamelCanStand(GameTestHelper helper, Runnable then) {
        helper.startSequence()
                .thenWaitUntil(
                        () -> helper.assertTrue(helper.getLevel().getGameTime() > 60, "setup: a camel can stand"))
                .thenExecute(then)
                .thenSucceed();
    }

    /**
     * When an unsaddled mob of this kind is a shell, should be able to jump by the bar; when it is no shell, should not.
     *
     * <p>Method under test: the wrapped {@code isSaddled} call in {@code canJump}
     *
     * <p>Morph Movement spec §6.1, §13.2.
     */
    static void hasTheBar(GameTestHelper helper, EntityType<? extends Mob> type) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, type);
        Mob plain = MorphTestSupport.plain(helper, type);

        // Act & Assert
        afterTheCamelCanStand(helper, () -> {
            helper.assertTrue(((PlayerRideableJumping) shell).canJump(), "the shell can");
            helper.assertFalse(((PlayerRideableJumping) plain).canJump(), "the mob without a saddle cannot");
        });
    }

    /**
     * When a llama is a shell, should have no bar, as in Minecraft.
     *
     * <p>Method under test: the wrapped {@code isSaddled} call in {@code canJump}
     *
     * <p>Morph Movement spec §6.4.
     */
    static void aLlamaHasNoBar(GameTestHelper helper) {
        // Arrange & Act
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.LLAMA);

        // Assert
        helper.assertFalse(((PlayerRideableJumping) shell).canJump(), "a llama shell cannot");
        helper.succeed();
    }

    /**
     * Jumps a horse shell with {@code charge} and, 20 ticks later, stores the highest point above its start in
     * {@code height[0]}, then runs {@code then}.
     */
    private static void jump(GameTestHelper helper, int charge, double[] height, Runnable then) {
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.HORSE);
        shell.setNoGravity(false);
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        double[] ground = new double[1];
        BoundVexTestSupport.everyTick(helper, () -> height[0] = Math.max(height[0], shell.getY() - ground[0]));
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(shell.onGround(), "setup: the horse stands"))
                .thenExecute(() -> {
                    ground[0] = shell.getY();
                    height[0] = 0.0;
                    ((PlayerRideableJumping) shell).onPlayerJump(charge);
                })
                .thenExecuteAfter(20, () -> {
                    rider.discard();
                    shell.discard();
                    then.run();
                });
    }

    /**
     * When a horse shell's rider lets go of a full bar, should the horse jump at least a block and a half, and clearly
     * higher than after a tap.
     *
     * <p>Method under test: the kind's own {@code tickRidden}, which {@code ShellSteeringMixin} runs
     *
     * <p>Morph Movement spec §6.2, §13.3.
     */
    static void aFullChargeJumpsHigher(GameTestHelper helper) {
        // Arrange
        ShellMotionTestSupport.floor(helper, 9);
        double[] full = new double[1];
        double[] tap = new double[1];

        // Act and assert
        jump(
                helper,
                FULL,
                full,
                () -> jump(helper, TAP, tap, () -> {
                    helper.assertTrue(full[0] > 1.5, "a full bar jumps high, got " + full[0]);
                    helper.assertTrue(tap[0] > 0.1, "a tap jumps a little, got " + tap[0]);
                    helper.assertTrue(full[0] > tap[0] + 0.5, "full " + full[0] + " against a tap's " + tap[0]);
                    helper.succeed();
                }));
    }

    /**
     * When a horse shell's rider holds jump, should the horse stay on the ground: the bar fills.
     *
     * <p>Method under test: {@link ShellMotion#takesJumpKey}
     *
     * <p>Morph Movement spec §6.2.
     */
    static void holdingJumpDoesNotHop(GameTestHelper helper) {
        // Arrange
        ShellMotionTestSupport.floor(helper, 9);
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.HORSE);
        shell.setNoGravity(false);
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);

        // Act
        ShellMotionTestSupport.hold(helper, rider, 0.0F, 0.0F, true, false);

        // Assert
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(shell.onGround(), "setup: the horse stands"))
                .thenExecuteAfter(10, () -> helper.assertTrue(shell.onGround(), "and still stands"))
                .thenSucceed();
    }

    /**
     * When a camel shell's rider lets go of a full bar, should the camel dash south and have to wait for the next dash.
     *
     * <p>Method under test: the kind's own {@code tickRidden}, which {@code ShellSteeringMixin} runs
     *
     * <p>Morph Movement spec §6.3.
     */
    static void aCamelDashes(GameTestHelper helper) {
        // Arrange
        ShellMotionTestSupport.floor(helper, 9);
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.CAMEL);
        shell.setNoGravity(false);
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        rider.setYRot(0.0F);
        double start = shell.getZ();

        // Act and assert
        helper.startSequence()
                .thenWaitUntil(
                        () -> helper.assertTrue(helper.getLevel().getGameTime() > 60, "setup: a camel can stand"))
                .thenWaitUntil(() -> helper.assertTrue(shell.onGround(), "setup: the camel stands"))
                .thenExecute(() -> ((PlayerRideableJumping) shell).onPlayerJump(FULL))
                .thenExecuteAfter(6, () -> {
                    helper.assertTrue(shell.getZ() - start > 2.0, "dashed south, got " + (shell.getZ() - start));
                    helper.assertTrue(((PlayerRideableJumping) shell).getJumpCooldown() > 0, "and must wait");
                })
                .thenSucceed();
    }

    /**
     * When a nautilus shell in water hovers and its rider lets go of a full bar, should the nautilus dash south.
     *
     * <p>Method under test: {@link ShellMotion#addPush}
     *
     * <p>Morph Movement spec §6.3, §13.4.
     */
    static void aNautilusDashesInWater(GameTestHelper helper) {
        // Arrange
        ShellMotionTestSupport.pool(helper, 8);
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.NAUTILUS);
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        rider.setYRot(0.0F);
        rider.setXRot(0.0F);
        double start = shell.getZ();

        // Act and assert
        helper.startSequence()
                .thenExecuteAfter(3, () -> ((PlayerRideableJumping) shell).onPlayerJump(FULL))
                .thenExecuteAfter(
                        6,
                        () -> helper.assertTrue(
                                shell.getZ() - start > 2.0, "dashed south, got " + (shell.getZ() - start)))
                .thenSucceed();
    }

    /**
     * When a nautilus shell is in water and its rider holds jump, should the nautilus stay at its height: the key charges
     * the bar, it does not lift the nautilus.
     *
     * <p>Method under test: {@code ShellMotion.swim}
     *
     * <p>Morph Movement spec §6.3.
     */
    static void aNautilusDoesNotRiseWithJump(GameTestHelper helper) {
        // Arrange
        ShellMotionTestSupport.pool(helper, 3);
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.NAUTILUS);
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        double start = shell.getY();

        // Act
        ShellMotionTestSupport.hold(helper, rider, 0.0F, 0.0F, true, false);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(
                        10,
                        () -> helper.assertTrue(
                                Math.abs(shell.getY() - start) < 0.1, "it stays, moved " + (shell.getY() - start)))
                .thenSucceed();
    }

    /**
     * When a skeleton horse shell is under water and its rider holds jump, should rise: it is the one horse that
     * Minecraft does not let float under a rider.
     *
     * <p>Method under test: {@link ShellMotion#takesJumpKey}
     *
     * <p>Morph Movement spec §6.2, §13.3.
     */
    static void aSkeletonHorseRisesInWater(GameTestHelper helper) {
        // Arrange
        ShellMotionTestSupport.pool(helper, 3);
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.SKELETON_HORSE);
        shell.setNoGravity(false);
        shell.setPos(helper.absoluteVec(MorphTestSupport.HANG.add(0.0, -2.0, 0.0)));
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        double start = shell.getY();

        // Act
        ShellMotionTestSupport.hold(helper, rider, 0.0F, 0.0F, true, false);

        // Assert
        helper.startSequence()
                .thenWaitUntil(
                        () -> helper.assertTrue(shell.getY() > start + 1.0, "rises, got " + (shell.getY() - start)))
                .thenSucceed();
    }
}
