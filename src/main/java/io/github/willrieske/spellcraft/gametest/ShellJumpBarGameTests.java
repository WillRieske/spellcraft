package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.morph.ShellMotion;
import io.github.willrieske.spellcraft.spell.rules.MorphMotion;
import java.lang.reflect.Field;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PlayerRideableJumping;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.nautilus.AbstractNautilus;
import net.minecraft.world.phys.Vec3;

/** The jump strength bar of horse-like shells (Morph Movement spec §6.1 to §6.4). */
final class ShellJumpBarGameTests {
    private static final int FULL = 100;
    private static final int TAP = 0;

    /** What a nautilus's dash in water multiplies the charge's scale and its speed by; a tap's scale is 0.4. */
    private static final double DASH_IN_WATER = 1.2;

    private static final double TAP_SCALE = 0.4;

    private static final double FLOAT_ERROR = 1.01;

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
        for (EntityType<? extends Mob> type : List.of(EntityTypes.HORSE, EntityTypes.CAMEL, EntityTypes.NAUTILUS)) {
            add(
                    "a_baby_keeps_the_bar_" + ShellMotionTestSupport.kindName(type),
                    helper -> aBabyKeepsTheBar(helper, type));
        }
        add("a_llama_has_no_bar", ShellJumpBarGameTests::aLlamaHasNoBar);
        add("a_full_charge_jumps_higher", ShellJumpBarGameTests::aFullChargeJumpsHigher);
        add("holding_jump_does_not_hop", ShellJumpBarGameTests::holdingJumpDoesNotHop);
        add("a_camel_dashes", ShellJumpBarGameTests::aCamelDashes);
        add("a_nautilus_dashes_in_water", ShellJumpBarGameTests::aNautilusDashesInWater);
        add("a_nautilus_dash_ends", ShellJumpBarGameTests::aNautilusDashEnds);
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
     * When an unsaddled mob of this kind is a shell, should be able to jump by the bar and take a jump from it; when it is
     * no shell, should neither.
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
            // A camel takes a jump only on the ground, and these two hang in the air.
            shell.setOnGround(true);
            plain.setOnGround(true);
            ((PlayerRideableJumping) shell).onPlayerJump(FULL);
            ((PlayerRideableJumping) plain).onPlayerJump(FULL);
            helper.assertTrue(pendingJump(shell) > 0.0F, "the shell has a jump waiting");
            helper.assertValueEqual(pendingJump(plain), 0.0F, "the mob without a saddle has none");
        });
    }

    /**
     * When a baby of this kind is a shell, should have the bar as a grown one does: vanilla refuses a baby a saddle, but a
     * library entry can be a baby, and the bar does not ask the age.
     *
     * <p>Method under test: {@link ShellMotion#hasJumpBar}
     *
     * <p>Morph Movement spec §6.1.
     */
    static void aBabyKeepsTheBar(GameTestHelper helper, EntityType<? extends Mob> type) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, type);
        shell.setBaby(true);

        // Act & Assert
        afterTheCamelCanStand(helper, () -> {
            helper.assertTrue(shell.isBaby(), "setup: the shell is a baby");
            helper.assertTrue(ShellMotion.hasJumpBar(shell), "the baby has the bar");
            helper.assertTrue(((PlayerRideableJumping) shell).canJump(), "the baby can jump by the bar");
            shell.setOnGround(true);
            ((PlayerRideableJumping) shell).onPlayerJump(FULL);
            helper.assertTrue(pendingJump(shell) > 0.0F, "the baby has a jump waiting");
        });
    }

    /**
     * Reads the jump a horse or a nautilus keeps until its next ridden tick. The field is protected and the two classes
     * share no supertype that holds it, so it is read through reflection.
     */
    private static float pendingJump(Mob mob) {
        Class<?> owner = mob instanceof AbstractHorse ? AbstractHorse.class : AbstractNautilus.class;
        try {
            Field field = owner.getDeclaredField("playerJumpPendingScale");
            field.setAccessible(true);
            return field.getFloat(mob);
        } catch (ReflectiveOperationException e) {
            throw new LinkageError("setup: the pending jump is readable", e);
        }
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
     * When a nautilus shell's rider lets go of an empty bar and then presses nothing, should the shell be as good as still
     * 40 ticks later: the dash is a push, and a push dies down. The bound is what the dash would still be after 40
     * fades, from {@code MorphMotion.fade}. The dash is 1.2 times the charge's scale times the nautilus's movement speed
     * ({@code AbstractNautilus.executeRidersJump} in water); the scale of an empty bar is 0.4, so the dash is short and
     * the pool is long enough that no wall ends it.
     *
     * <p>Method under test: {@code ShellMotion.glide}
     *
     * <p>Morph Movement spec §6.3.
     */
    static void aNautilusDashEnds(GameTestHelper helper) {
        // Arrange
        int ticksAfter = 40;
        ShellMotionTestSupport.pool(helper, 24);
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.NAUTILUS);
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        rider.setYRot(0.0F);
        rider.setXRot(0.0F);
        MorphMotion.Velocity left = new MorphMotion.Velocity(
                0.0, 0.0, DASH_IN_WATER * TAP_SCALE * shell.getAttributeValue(Attributes.MOVEMENT_SPEED));
        for (int tick = 0; tick < ticksAfter; tick++) {
            left = MorphMotion.fade(left);
        }
        double bound = left.length() * FLOAT_ERROR; // Minecraft works the dash out in float
        Vec3[] before = new Vec3[1];
        double start = shell.getZ();

        // Act and assert
        helper.startSequence()
                .thenExecuteAfter(3, () -> ((PlayerRideableJumping) shell).onPlayerJump(TAP))
                .thenExecuteAfter(
                        6,
                        () -> helper.assertTrue(
                                shell.getZ() - start > 1.0, "setup: dashed south, got " + (shell.getZ() - start)))
                .thenExecuteAfter(ticksAfter - 6, () -> before[0] = shell.position())
                .thenExecuteAfter(1, () -> {
                    double step = shell.position().subtract(before[0]).length();
                    helper.assertTrue(shell.getZ() - start < 20.0, "setup: no wall stopped the dash");
                    helper.assertTrue(step <= bound, "the dash is over, a tick's step " + step + " against " + bound);
                })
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
