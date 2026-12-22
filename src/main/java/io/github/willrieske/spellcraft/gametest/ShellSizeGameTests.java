package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.morph.MorphEntry;
import io.github.willrieske.spellcraft.morph.Shells;
import io.github.willrieske.spellcraft.spell.rules.MorphRules;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.cubemob.Slime;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** The rider's size and seat, and the shell's scale (Morph spec §6.3, §6.5, §6.9, §14 Rider). */
final class ShellSizeGameTests {
    private ShellSizeGameTests() {}

    /** Registers every test of this class; {@code SpellcraftGameTests} calls it once. */
    static void registerAll() {
        eyes("wolf_built_by_spawn", EntityTypes.WOLF, true);
        eyes("horse", EntityTypes.HORSE, false);
        eyes("slime", EntityTypes.SLIME, false);
        add("a_released_rider_is_full_size_again", ShellSizeGameTests::aReleasedRiderIsFullSizeAgain);
        add(
                "a_rider_let_out_by_other_means_is_full_size_again",
                ShellSizeGameTests::aRiderLetOutByOtherMeansIsFullSizeAgain);
        add("a_scale_is_seen_at_once", ShellSizeGameTests::aScaleIsSeenAtOnce);
        add("the_scale_changes_the_shells_box", ShellSizeGameTests::theScaleChangesTheShellsBox);
        add("an_out_of_range_scale_is_clamped_by_vanilla", ShellSizeGameTests::anOutOfRangeScaleIsClampedByVanilla);
        add("a_growing_shell_shifts_off_a_wall", ShellSizeGameTests::aGrowingShellShiftsOffAWall);
        add("a_growing_slime_is_not_shifted", ShellSizeGameTests::aGrowingSlimeIsNotShifted);
        add("the_slide_ends_at_exactly_full_size", ShellSizeGameTests::theSlideEndsAtExactlyFullSize);
    }

    /** Registers {@code body} as the padded test {@code shell_size_<name>}, in the shared batch. */
    private static void add(String name, Consumer<GameTestHelper> body) {
        FangGameTests.addPadded(SHARED, "shell_size_" + name, body);
    }

    private static void eyes(String name, EntityType<? extends Mob> type, boolean builtBySpawn) {
        add(
                "a_riders_eyes_sit_at_the_eyes_of_a_" + name,
                helper -> aRidersEyesSitAtTheShellsEyes(helper, type, builtBySpawn));
    }

    /**
     * Puts a two-block-high stone wall in the cell east of the test's hang spot (x = 2, z = 1) and removes it when the
     * test ends.
     *
     * @param helper the test's helper
     */
    private static void buildWall(GameTestHelper helper) {
        for (int dy = 0; dy < 2; dy++) {
            BlockPos pos = new BlockPos(2, (int) MorphTestSupport.HANG.y + dy, 1);
            helper.setBlock(pos, Blocks.STONE);
            GameTestSupport.whenDone(helper, () -> helper.setBlock(pos, Blocks.AIR));
        }
    }

    /**
     * When a player rides a shell of this kind, the player should be tiny and its eyes should be at the height of the
     * shell's eyes. For the wolf the shell is built by {@link Shells#spawn} from {@code MorphEntry.of(...)} of a plain
     * wolf, the production path, and the rider should be tiny at once, with no tick in between.
     *
     * <p>Method under test: {@link Shells#onSize}, {@link Shells#onRiderTick} and {@link Shells#spawn}
     *
     * <p>Morph spec §6.9.
     */
    static void aRidersEyesSitAtTheShellsEyes(
            GameTestHelper helper, EntityType<? extends Mob> type, boolean builtBySpawn) {
        // Arrange
        Mob shell;
        ServerPlayer rider;
        if (builtBySpawn) {
            Mob plain = helper.spawn(type, MorphTestSupport.HANG);
            plain.setNoAi(true);
            plain.setNoGravity(true);
            GameTestSupport.whenDone(helper, plain::discard);
            rider = MockPlayers.inLevel(helper, GameType.SURVIVAL);
            GameTestSupport.whenDone(helper, rider::discard);
            MockPlayers.moveTo(helper, rider, MorphTestSupport.HANG);

            // Act
            shell = Shells.spawn(helper.getLevel(), MorphEntry.of(plain), rider);
            if (shell == null) {
                throw helper.assertionException("setup: the shell was built");
            }
            MorphTestSupport.adopt(rider, shell);
            GameTestSupport.whenDone(helper, shell::discard);
            shell.setNoGravity(true);

            // Assert: at once, with no tick between the mount and the check
            helper.assertValueEqual(rider.getBbWidth(), 0.1F, "the rider's width at once");
            helper.assertValueEqual(rider.getBbHeight(), 0.1F, "the rider's height at once");
        } else {
            shell = MorphTestSupport.shell(helper, type);

            // Act
            rider = MorphTestSupport.rider(helper, shell);
        }

        // Assert
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    helper.assertValueEqual(rider.getBbWidth(), 0.1F, "the rider's width");
                    helper.assertValueEqual(rider.getBbHeight(), 0.1F, "the rider's height");
                    helper.assertTrue(
                            Math.abs(rider.getEyeY() - shell.getEyeY()) < 0.01,
                            "the rider's eyes are at the shell's eyes, rider " + rider.getEyeY() + ", shell "
                                    + shell.getEyeY());
                })
                .thenSucceed();
    }

    /**
     * When a rider is released, the rider should have a player's size and eye height again at once.
     *
     * <p>Method under test: {@link Shells#release}
     *
     * <p>Morph spec §7.2.
     */
    static void aReleasedRiderIsFullSizeAgain(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        rider.refreshDimensions();
        helper.assertValueEqual(rider.getBbHeight(), 0.1F, "setup: the rider is tiny");

        // Act
        Shells.release(rider);

        // Assert
        helper.assertValueEqual(rider.getBbHeight(), 1.8F, "the player's height");
        helper.assertValueEqual(rider.getEyeHeight(), 1.62F, "the player's eye height");
        helper.succeed();
    }

    /**
     * When a spectator switch lets a rider out of its shell (not {@code release}), the rider's next end of tick should
     * give it a player's size again: nothing else refreshes a player whose pose does not change. The test delivers the
     * end of the tick by hand, so it does not depend on a mock player being in the level's entity tick list.
     *
     * <p>Method under test: {@link Shells#onRiderTick}
     *
     * <p>Morph spec §6.9.
     */
    static void aRiderLetOutByOtherMeansIsFullSizeAgain(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        rider.refreshDimensions();
        helper.assertValueEqual(rider.getBbHeight(), 0.1F, "setup: the rider is tiny");
        rider.setGameMode(GameType.SPECTATOR); // vanilla takes a spectator off its vehicle; the mount rule lets it go
        rider.setGameMode(GameType.SURVIVAL);
        helper.assertTrue(rider.getVehicle() == null, "setup: the rider is out of the shell");
        helper.assertValueEqual(rider.getBbHeight(), 0.1F, "setup: it is still tiny: nothing has refreshed it");

        // Act
        Shells.onRiderTick(new EntityTickEvent.Post(rider));

        // Assert
        helper.assertValueEqual(rider.getBbHeight(), 1.8F, "the player's height");
        helper.succeed();
    }

    /**
     * When a cow shell is given a scale of a quarter, its box should be a quarter as high in the same tick.
     *
     * <p>Method under test: {@link Shells#setScale}
     *
     * <p>Morph spec §6.3.
     */
    static void aScaleIsSeenAtOnce(GameTestHelper helper) {
        // Arrange
        Cow shell = MorphTestSupport.shell(helper, EntityTypes.COW);
        MorphTestSupport.rider(helper, shell);
        float height = shell.getBbHeight();

        // Act
        Shells.setScale(shell, 0.25F);

        // Assert
        helper.assertTrue(
                Math.abs(shell.getBbHeight() - height * 0.25F) < 1.0e-3F,
                "a quarter as high at once, got " + shell.getBbHeight());
        helper.succeed();
    }

    /**
     * When a ravager shell is given a scale of a quarter, its box should be a quarter as wide two ticks later and its
     * rider's eyes should still be at its eyes; when the scale is cleared, the box should be full width again.
     *
     * <p>Method under test: {@link Shells#setScale} and {@link Shells#clearScale}
     *
     * <p>Morph spec §6.3.
     */
    static void theScaleChangesTheShellsBox(GameTestHelper helper) {
        // Arrange
        Ravager shell = MorphTestSupport.shell(helper, EntityTypes.RAVAGER);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        float width = shell.getType().getDimensions().width();

        // Act
        Shells.setScale(shell, 0.25F);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(
                            Math.abs(shell.getBbWidth() - width * 0.25F) < 1.0e-4F,
                            "a quarter as wide, got " + shell.getBbWidth());
                    helper.assertTrue(
                            Math.abs(rider.getEyeY() - shell.getEyeY()) < 0.01,
                            "the rider's eyes followed the smaller shell");
                    Shells.clearScale(shell);
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertValueEqual(shell.getScale(), 1.0F, "the cleared scale");
                    helper.assertValueEqual(shell.getBbWidth(), width, "the full width");
                })
                .thenSucceed();
    }

    /**
     * When a scale far above and far below Minecraft's range is set on a shell, vanilla's attribute should clamp it
     * to {@code MorphRules.MAX_SCALE} and {@code MorphRules.MIN_SCALE}, so {@code setScale} needs no clamp of its own.
     *
     * <p>Method under test: {@link Shells#setScale}
     *
     * <p>Morph spec §6.3.
     */
    static void anOutOfRangeScaleIsClampedByVanilla(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        MorphTestSupport.rider(helper, shell);

        // Act
        Shells.setScale(shell, 100.0F);
        float tooBig = shell.getScale();
        Shells.setScale(shell, 0.0F);
        float tooSmall = shell.getScale();

        // Assert
        helper.assertValueEqual(tooBig, MorphRules.MAX_SCALE, "a scale of 100 is clamped to the maximum");
        helper.assertValueEqual(tooSmall, MorphRules.MIN_SCALE, "a scale of 0 is clamped to the minimum");
        helper.succeed();
    }

    /**
     * When a small cow shell beside a wall grows to full size, vanilla should shift it to free space: afterwards it
     * touches no block and stands farther from the wall.
     *
     * <p>Method under test: {@link Shells#clearScale}, through vanilla's {@code fudgePositionAfterSizeChange}
     *
     * <p>Morph spec §6.5.
     */
    static void aGrowingShellShiftsOffAWall(GameTestHelper helper) {
        // Arrange: the cow's middle is 0.2 from a wall on its east side; at full width (0.9) it would be inside it
        Cow shell = MorphTestSupport.shell(helper, EntityTypes.COW);
        Vec3 beside = helper.absoluteVec(new Vec3(1.8, MorphTestSupport.HANG.y, 1.5));
        shell.setPos(beside);
        MorphTestSupport.rider(helper, shell);
        Shells.setScale(shell, 0.25F);

        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    buildWall(helper);
                    helper.assertTrue(
                            helper.getLevel().noCollision(shell), "setup: the small cow fits beside the wall");
                    // Act
                    Shells.clearScale(shell);
                })
                // Assert
                .thenExecuteAfter(2, () -> {
                    helper.assertValueEqual(shell.getScale(), 1.0F, "the cow's scale");
                    helper.assertTrue(helper.getLevel().noCollision(shell), "the grown cow is not inside the wall");
                    helper.assertTrue(shell.getX() < beside.x, "it moved away from the wall, x " + shell.getX());
                })
                .thenSucceed();
    }

    /**
     * When a small slime shell beside a wall grows to full size, vanilla should not shift it: a cube mob puts its
     * position back after every size change, so it stays where it was (and may now be inside the wall). This records
     * vanilla's behavior, so a change in it is noticed.
     *
     * <p>Method under test: {@link Shells#clearScale}, through {@code AbstractCubeMob.refreshDimensions}
     *
     * <p>Morph spec §6.5.
     */
    static void aGrowingSlimeIsNotShifted(GameTestHelper helper) {
        // Arrange: the same set-up as the cow's
        Slime shell = MorphTestSupport.shell(helper, EntityTypes.SLIME);
        Vec3 beside = helper.absoluteVec(new Vec3(1.8, MorphTestSupport.HANG.y, 1.5));
        shell.setPos(beside);
        MorphTestSupport.rider(helper, shell);
        Shells.setScale(shell, 0.25F);

        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    buildWall(helper);
                    // Act
                    Shells.clearScale(shell);
                })
                // Assert
                .thenExecuteAfter(2, () -> {
                    helper.assertValueEqual(shell.getScale(), 1.0F, "the slime's scale");
                    helper.assertValueEqual(shell.getX(), beside.x, "the slime was not moved in x");
                    helper.assertValueEqual(shell.getZ(), beside.z, "the slime was not moved in z");
                })
                .thenSucceed();
    }

    /**
     * When a ravager shell is slid from its start scale over the spec's forty ticks and the modifier is then cleared,
     * the shell should be partly grown halfway and exactly full size at the end.
     *
     * <p>Method under test: {@link Shells#setScale} and {@link Shells#clearScale}, driven by
     * {@code MorphRules.slideScale}
     *
     * <p>Morph spec §6.3, §14 (The change).
     */
    static void theSlideEndsAtExactlyFullSize(GameTestHelper helper) {
        // Arrange
        Ravager shell = MorphTestSupport.shell(helper, EntityTypes.RAVAGER);
        MorphTestSupport.rider(helper, shell);
        EntityDimensions full = shell.getType().getDimensions();
        float start = MorphRules.slideStartScale(0.6F, 1.8F, full.width(), full.height());
        int[] tick = {0};

        // Act
        BoundVexTestSupport.everyTick(helper, () -> {
            int now = tick[0]++;
            if (now < MorphRules.SLIDE_TICKS) {
                Shells.setScale(shell, MorphRules.slideScale(start, now, MorphRules.SLIDE_TICKS));
            } else if (now == MorphRules.SLIDE_TICKS) {
                Shells.clearScale(shell);
            }
        });

        // Assert
        helper.startSequence()
                .thenExecuteAfter(
                        MorphRules.SLIDE_TICKS / 2,
                        () -> helper.assertTrue(
                                shell.getScale() > start && shell.getScale() < 1.0F,
                                "partly grown, scale " + shell.getScale()))
                .thenExecuteAfter(MorphRules.SLIDE_TICKS / 2 + 4, () -> {
                    helper.assertValueEqual(shell.getScale(), 1.0F, "the scale at the end");
                    helper.assertValueEqual(shell.getBbHeight(), full.height(), "the height at the end");
                })
                .thenSucceed();
    }
}
