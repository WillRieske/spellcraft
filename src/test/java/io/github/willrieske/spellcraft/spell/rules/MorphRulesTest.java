package io.github.willrieske.spellcraft.spell.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Morph spec §6.3, §14 (Rider, The change). */
class MorphRulesTest {
    /** The slide of a default change (60 ticks): what {@code MorphRules.slideTicks(60)} gives. */
    private static final int SLIDE_TICKS = MorphRules.slideTicks(60);

    @Nested
    class SlideStartScale {
        /**
         * When the old and the new shape are given, slideStartScale should answer the smaller of old height over new
         * height and old width over new width, held inside Minecraft's scale range.
         *
         * <p>Method under test: {@link MorphRules#slideStartScale(float, float, float, float)}
         */
        @ParameterizedTest(name = "{0}x{1} to {2}x{3} starts at {4}")
        @CsvSource({
            // a player (0.6 x 1.8) to a wolf (0.6 x 0.85): the width ratio, 1, is the smaller
            "0.6, 1.8, 0.6, 0.85, 1.0",
            // a player to a ravager (1.95 x 2.2): the width ratio is the smaller
            "0.6, 1.8, 1.95, 2.2, 0.3076923",
            // a player to a ghast (4 x 4)
            "0.6, 1.8, 4.0, 4.0, 0.15",
            // a ghast to a player: the height ratio is the smaller, and it is above 1
            "4.0, 4.0, 0.6, 1.8, 2.2222223",
            // a tiny shape to a huge one: held at the smallest scale
            "0.25, 0.25, 8.0, 8.0, 0.0625",
            // a huge shape to a tiny one: held at the largest scale
            "8.0, 8.0, 0.25, 0.25, 16.0"
        })
        void theSmallerRatioInsideTheScaleRange(
                float oldWidth, float oldHeight, float newWidth, float newHeight, float expected) {
            assertThat(MorphRules.slideStartScale(oldWidth, oldHeight, newWidth, newHeight))
                    .isCloseTo(expected, within(1.0e-5F));
        }

        /**
         * When any size is zero, negative, NaN or infinite, slideStartScale should refuse it: a shape with no size is a
         * caller bug, and a NaN would reach the scale attribute.
         *
         * <p>Method under test: {@link MorphRules#slideStartScale(float, float, float, float)}
         */
        @ParameterizedTest(name = "{0}x{1} to {2}x{3} is refused")
        @CsvSource({
            "0, 1, 1, 1",
            "1, 0, 1, 1",
            "1, 1, 0, 1",
            "1, 1, 1, 0",
            "-1, 1, 1, 1",
            "NaN, 1, 1, 1",
            "1, NaN, 1, 1",
            "1, 1, NaN, 1",
            "1, 1, 1, NaN",
            "Infinity, 1, 1, 1",
            "1, 1, 1, Infinity"
        })
        void rejectsASizeThatIsNotPositiveAndFinite(float oldWidth, float oldHeight, float newWidth, float newHeight) {
            assertThatThrownBy(() -> MorphRules.slideStartScale(oldWidth, oldHeight, newWidth, newHeight))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    class SlideScale {
        /**
         * When the slide is at its first tick, halfway, at its last tick and past it, slideScale should answer the
         * start scale, the middle, and exactly 1 from the last tick on.
         *
         * <p>Method under test: {@link MorphRules#slideScale(float, int, int)}
         */
        @ParameterizedTest(name = "start {0}, tick {1} of {2} is {3}")
        @CsvSource({
            "0.5, 0, 40, 0.5",
            "0.5, 10, 40, 0.625",
            "0.5, 20, 40, 0.75",
            "0.5, 40, 40, 1.0",
            "0.5, 41, 40, 1.0",
            "0.5, -3, 40, 0.5",
            "2.0, 20, 40, 1.5",
            "2.0, 40, 40, 1.0"
        })
        void slidesInAStraightLineToOne(float start, int tick, int slideTicks, float expected) {
            assertThat(MorphRules.slideScale(start, tick, slideTicks)).isCloseTo(expected, within(1.0e-6F));
        }

        /**
         * When the slide has reached its last tick, slideScale should answer exactly 1, not a value near it: the
         * spec sets the scale to exactly 1 at the end. The starts 2.65 and 1.97 are ones whose straight-line formula
         * rounds to 1.0000001 and 0.99999994 at the last tick, so only an explicit end test gives exactly 1; 0.3 is
         * one the formula already gets right.
         *
         * <p>Method under test: {@link MorphRules#slideScale(float, int, int)}
         */
        @ParameterizedTest(name = "start {0} ends at exactly 1")
        @CsvSource({"2.65", "1.97", "0.3"})
        void endsAtExactlyOne(float start) {
            assertThat(MorphRules.slideScale(start, SLIDE_TICKS, SLIDE_TICKS)).isEqualTo(1.0F);
        }

        /**
         * When the slide is given no ticks, slideScale should refuse it.
         *
         * <p>Method under test: {@link MorphRules#slideScale(float, int, int)}
         */
        @Test
        void rejectsASlideWithNoTicks() {
            assertThatThrownBy(() -> MorphRules.slideScale(0.5F, 0, 0)).isInstanceOf(IllegalArgumentException.class);
        }

        /**
         * When the start scale is NaN or infinite, slideScale should refuse it: a NaN would reach the scale attribute.
         *
         * <p>Method under test: {@link MorphRules#slideScale(float, int, int)}
         */
        @ParameterizedTest(name = "start {0} is refused")
        @CsvSource({"NaN", "Infinity", "-Infinity"})
        void rejectsAStartThatIsNotFinite(float start) {
            assertThatThrownBy(() -> MorphRules.slideScale(start, 0, SLIDE_TICKS))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    class RiderSeatY {
        /**
         * When a shell's eye height and seat height and the rider's eye height are given, riderSeatY should answer the
         * rider's vehicle attachment height that puts the rider's eyes at the shell's eyes.
         *
         * <p>Method under test: {@link MorphRules#riderSeatY(float, float, float)}
         */
        @ParameterizedTest(name = "shell eye {0}, seat {1}, rider eye {2} gives {3}")
        @CsvSource({
            // a wolf: eyes at 0.68, seat at 0.85; the rider's eyes are 0.05 above its feet
            "0.68, 0.85, 0.05, 0.22",
            // a shell whose seat is at its eyes: the rider attaches at its own eyes
            "1.0, 1.0, 0.05, 0.05",
            // a tall shell with a low seat
            "2.5, 1.0, 0.05, -1.45"
        })
        void putsTheRidersEyesAtTheShellsEyes(float shellEye, float shellSeat, float riderEye, float expected) {
            assertThat(MorphRules.riderSeatY(shellEye, shellSeat, riderEye)).isCloseTo(expected, within(1.0e-6F));
        }
    }

    @Nested
    class CarryHealth {
        /**
         * When a player's full health changes, carryHealth should keep the same share of full, rounded down to a
         * point, at least one point and at most the new full health.
         *
         * <p>Method under test: {@link MorphRules#carryHealth(float, float, float, float)}
         *
         * <p>Morph spec §6.7.
         */
        @ParameterizedTest(name = "{0} of {1} becomes {3} of {2}")
        @CsvSource({
            "20, 20, 8, 8",
            "10, 20, 8, 4",
            "7, 20, 8, 2",
            // 2.8 rounds down, 0.4 is lifted to 1
            "1, 20, 8, 1",
            "4, 8, 20, 10",
            "300, 300, 20, 20",
            "19, 20, 300, 285",
            "0.5, 20, 20, 1",
            // more than full (a modifier just went away) is held at full
            "24, 20, 8, 8"
        })
        void theShareRoundedDownToAPoint(float health, float oldMax, float newMax, float expected) {
            // Act
            MorphRules.Carried carried = MorphRules.carryHealth(health, 0.0F, oldMax, newMax);
            // Assert
            assertThat(carried.health()).isEqualTo(expected);
        }

        /**
         * When the floor lifts a share to one point, carryHealth should answer the lift (the health given minus the
         * exact share), and no lift when nothing was lifted.
         *
         * <p>Method under test: {@link MorphRules#carryHealth(float, float, float, float)}
         *
         * <p>Morph spec §6.7.
         */
        @ParameterizedTest(name = "{0} of {1} to {2}: lift {3}")
        @CsvSource({
            // 1 of 20 to a kind with 1: the exact share is 0.05
            "1, 20, 1, 0.95",
            // 1 of 20 to a kind with 4: the exact share is 0.2
            "1, 20, 4, 0.8",
            "20, 20, 4, 0",
            "10, 20, 8, 0",
            "7, 20, 8, 0"
        })
        void theFloorReportsWhatItAdded(float health, float oldMax, float newMax, float lift) {
            // Act
            MorphRules.Carried carried = MorphRules.carryHealth(health, 0.0F, oldMax, newMax);
            // Assert
            assertThat(carried.lift()).isCloseTo(lift, within(1.0e-6F));
        }

        /**
         * When a player at 1 of 20 becomes a kind with 1 or 4 full health and changes back, carryHealth should take
         * the lift off first, so that the player is at 1 of 20 again and not at 20 of 20, and healing in between
         * counts as it should.
         *
         * <p>Method under test: {@link MorphRules#carryHealth(float, float, float, float)}
         *
         * <p>Morph spec §6.7.
         */
        @ParameterizedTest(name = "1 of 20 to {0}, healed by {1}: {2} of 20 on the way back")
        @CsvSource({"1, 0, 1", "4, 0, 1", "4, 2, 11", "4, 3, 16"})
        void aLiftedShareDoesNotHealOnTheWayBack(float shellMax, float healed, float back) {
            // Arrange
            MorphRules.Carried there = MorphRules.carryHealth(1.0F, 0.0F, 20.0F, shellMax);
            float healthThere = Math.min(shellMax, there.health() + healed);
            // Act
            MorphRules.Carried again = MorphRules.carryHealth(healthThere, there.lift(), shellMax, 20.0F);
            // Assert
            assertThat(again.health()).isEqualTo(back);
            assertThat(again.lift()).isZero();
        }

        /**
         * When a share lies a hair under a whole point, carryHealth should round it down, with no lift to take off: the
         * float allowance belongs to a lift taken off and not to a plain share. With a lift of a few millionths, the
         * allowance stays far smaller than that.
         *
         * <p>Method under test: {@link MorphRules#carryHealth(float, float, float, float)}
         *
         * <p>Morph spec §6.7.
         */
        @ParameterizedTest(name = "{0} of {2} with lift {1} becomes {4} of {3}")
        @CsvSource({
            // 999.99988 of 1000 without a lift: rounded down
            "0.99999994, 0, 1, 1000, 999",
            // 2.999995 with a lift of 0.000005: rounded down, not up to 3
            "3, 0.000005, 10, 10, 2"
        })
        void theAllowanceIsOnlyForFloatError(float health, float lift, float oldMax, float newMax, float expected) {
            // Act
            MorphRules.Carried carried = MorphRules.carryHealth(health, lift, oldMax, newMax);
            // Assert
            assertThat(carried.health()).isEqualTo(expected);
        }

        /**
         * When health or either full health is zero, negative, NaN or infinite, or the lift is negative or NaN,
         * carryHealth should refuse it: a dead player is not carried, and a NaN would reach the health attribute.
         *
         * <p>Method under test: {@link MorphRules#carryHealth(float, float, float, float)}
         *
         * <p>Morph spec §6.7.
         */
        @ParameterizedTest(name = "carryHealth({0}, {1}, {2}, lift {3}) is refused")
        @CsvSource({
            "0, 20, 20, 0",
            "-1, 20, 20, 0",
            "NaN, 20, 20, 0",
            "1, 0, 20, 0",
            "1, 20, 0, 0",
            "1, Infinity, 20, 0",
            "1, 20, NaN, 0",
            "1, 20, Infinity, 0",
            "1, 20, -1, 0",
            "1, 20, 20, -0.5",
            "1, 20, 20, NaN"
        })
        void nonsenseIsRefused(float health, float oldMax, float newMax, float lift) {
            // Act, Assert
            assertThatThrownBy(() -> MorphRules.carryHealth(health, lift, oldMax, newMax))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    class SlideTicks {
        /**
         * When a change takes some ticks, slideTicks should answer two thirds of them, at least one.
         *
         * <p>Method under test: {@link MorphRules#slideTicks(int)}
         *
         * <p>Morph spec §6.3.
         */
        @ParameterizedTest(name = "a change of {0} ticks slides for {1}")
        @CsvSource({"60, 40", "20, 13", "2, 1", "1, 1"})
        void twoThirdsAndAtLeastOne(int changeTicks, int expected) {
            // Act
            int ticks = MorphRules.slideTicks(changeTicks);
            // Assert
            assertThat(ticks).isEqualTo(expected);
        }

        /**
         * When a change takes an absurd number of ticks, slideTicks should still answer two thirds of them: doubling
         * the largest int must not wrap around to a negative or tiny slide.
         *
         * <p>Method under test: {@link MorphRules#slideTicks(int)}
         *
         * <p>Morph spec §6.3.
         */
        @ParameterizedTest(name = "a change of {0} ticks slides for {1}")
        @CsvSource({"2147483647, 1431655764", "1610612736, 1073741824"})
        void aHugeChangeDoesNotOverflow(int changeTicks, int expected) {
            // Act
            int ticks = MorphRules.slideTicks(changeTicks);
            // Assert
            assertThat(ticks).isEqualTo(expected);
        }

        /**
         * When a change takes zero or fewer ticks, slideTicks should refuse it.
         *
         * <p>Method under test: {@link MorphRules#slideTicks(int)}
         *
         * <p>Morph spec §6.3.
         */
        @ParameterizedTest(name = "a change of {0} ticks is refused")
        @CsvSource({"0", "-1"})
        void aChangeWithNoTicksIsRefused(int changeTicks) {
            // Act, Assert
            assertThatThrownBy(() -> MorphRules.slideTicks(changeTicks)).isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    class Breath {
        /**
         * When a rider is in a shell, breath should answer the shell's air as a share of its full air, on the
         * player's scale, from 0 to the player's full air. A tiny share shows 0.
         *
         * <p>Method under test: {@link MorphRules#breath(int, int, int)}
         *
         * <p>Morph spec §6.18.
         */
        @ParameterizedTest(name = "{0} of {1} air shows {3} of {2}")
        @CsvSource({
            "300, 300, 300, 300",
            "0, 300, 300, 0",
            "-20, 300, 300, 0",
            "3000, 6000, 300, 150",
            "150, 300, 300, 150",
            "400, 300, 300, 300",
            "10, 0, 300, 0",
            "1, 6000, 300, 0",
            // the smallest full air a player can have is still allowed
            "300, 300, 1, 1"
        })
        void theShareOfTheShellsBreath(int air, int maxAir, int playerMaxAir, int expected) {
            // Act
            int shown = MorphRules.breath(air, maxAir, playerMaxAir);
            // Assert
            assertThat(shown).isEqualTo(expected);
        }

        /**
         * When the player's full air is zero or less, breath should refuse it.
         *
         * <p>Method under test: {@link MorphRules#breath(int, int, int)}
         *
         * <p>Morph spec §6.18.
         */
        @ParameterizedTest(name = "breath({0}, {1}, {2}) is refused")
        @CsvSource({"10, 300, 0", "10, 300, -1"})
        void noFullAirIsRefused(int air, int maxAir, int playerMaxAir) {
            // Act, Assert
            assertThatThrownBy(() -> MorphRules.breath(air, maxAir, playerMaxAir))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    class Constants {
        /**
         * When the smallest scale is read, it should be Minecraft's scale attribute minimum, 0.0625.
         *
         * <p>Field under test: {@link MorphRules#MIN_SCALE}
         */
        @Test
        void minScaleIsTheAttributeMinimum() {
            assertThat(MorphRules.MIN_SCALE).isEqualTo(0.0625F);
        }

        /**
         * When the largest scale is read, it should be Minecraft's scale attribute maximum, 16.
         *
         * <p>Field under test: {@link MorphRules#MAX_SCALE}
         */
        @Test
        void maxScaleIsTheAttributeMaximum() {
            assertThat(MorphRules.MAX_SCALE).isEqualTo(16.0F);
        }
    }
}
