package io.github.willrieske.spellcraft.spell.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import net.jqwik.api.Assume;
import net.jqwik.api.ForAll;
import net.jqwik.api.Group;
import net.jqwik.api.Property;
import net.jqwik.api.constraints.FloatRange;
import net.jqwik.api.constraints.IntRange;
import net.jqwik.api.constraints.Scale;

/** Morph spec §6.3, §14 (Rider, The change). */
class MorphRulesPropertiesTest {
    // jqwik refuses static @Group classes, so ClassCanBeStatic cannot apply.
    @Group
    @SuppressWarnings("ClassCanBeStatic")
    class SlideStartScale {
        /**
         * For any two shapes, slideStartScale should answer a scale inside Minecraft's range.
         *
         * <p>Method under test: {@link MorphRules#slideStartScale(float, float, float, float)}
         */
        @Property
        void staysInsideTheScaleRange(
                @ForAll @FloatRange(min = 0.05F, max = 20.0F) float oldWidth,
                @ForAll @FloatRange(min = 0.05F, max = 20.0F) float oldHeight,
                @ForAll @FloatRange(min = 0.05F, max = 20.0F) float newWidth,
                @ForAll @FloatRange(min = 0.05F, max = 20.0F) float newHeight) {
            assertThat(MorphRules.slideStartScale(oldWidth, oldHeight, newWidth, newHeight))
                    .isBetween(MorphRules.MIN_SCALE, MorphRules.MAX_SCALE);
        }

        /**
         * For any two shapes whose start scale was not lifted to the smallest scale, the new shape at its start scale
         * should be no taller and no wider than the old shape (the shell fits inside the shape the player was in).
         *
         * <p>Method under test: {@link MorphRules#slideStartScale(float, float, float, float)}
         */
        @Property
        void neverBiggerThanTheOldShape(
                @ForAll @FloatRange(min = 0.05F, max = 20.0F) float oldWidth,
                @ForAll @FloatRange(min = 0.05F, max = 20.0F) float oldHeight,
                @ForAll @FloatRange(min = 0.05F, max = 20.0F) float newWidth,
                @ForAll @FloatRange(min = 0.05F, max = 20.0F) float newHeight) {
            // Arrange
            Assume.that(Math.min(oldHeight / newHeight, oldWidth / newWidth) >= MorphRules.MIN_SCALE);
            // Act
            float start = MorphRules.slideStartScale(oldWidth, oldHeight, newWidth, newHeight);
            // Assert
            assertThat(start * newHeight).isLessThanOrEqualTo(oldHeight * 1.0001F);
            assertThat(start * newWidth).isLessThanOrEqualTo(oldWidth * 1.0001F);
        }
    }

    @Group
    @SuppressWarnings("ClassCanBeStatic")
    class SlideScale {
        /**
         * For any start scale and any tick, slideScale should answer a value between the start scale and 1, whichever
         * way the slide runs.
         *
         * <p>Method under test: {@link MorphRules#slideScale(float, int, int)}
         */
        @Property
        void staysBetweenTheStartAndOne(
                @ForAll @FloatRange(min = 0.0625F, max = 16.0F) @Scale(4) float start,
                @ForAll @IntRange(min = -10, max = 200) int tick,
                @ForAll @IntRange(min = 1, max = 100) int slideTicks) {
            assertThat(MorphRules.slideScale(start, tick, slideTicks))
                    .isBetween(Math.min(start, 1.0F), Math.max(start, 1.0F));
        }

        /**
         * For any start scale, a later tick should never be farther from 1 than an earlier tick: the slide only
         * moves toward its end.
         *
         * <p>Method under test: {@link MorphRules#slideScale(float, int, int)}
         */
        @Property
        void onlyMovesTowardOne(
                @ForAll @FloatRange(min = 0.0625F, max = 16.0F) @Scale(4) float start,
                @ForAll @IntRange(min = 0, max = 100) int tick,
                @ForAll @IntRange(min = 1, max = 100) int slideTicks) {
            // Act
            float earlier = Math.abs(1.0F - MorphRules.slideScale(start, tick, slideTicks));
            float later = Math.abs(1.0F - MorphRules.slideScale(start, tick + 1, slideTicks));
            // Assert
            assertThat(later).isLessThanOrEqualTo(earlier + 1.0e-6F);
        }

        /**
         * For any start scale, slideScale should answer exactly 1 at the last tick and after it.
         *
         * <p>Method under test: {@link MorphRules#slideScale(float, int, int)}
         */
        @Property
        void isExactlyOneFromTheLastTickOn(
                @ForAll @FloatRange(min = 0.0625F, max = 16.0F) @Scale(4) float start,
                @ForAll @IntRange(min = 1, max = 100) int slideTicks,
                @ForAll @IntRange(min = 0, max = 50) int extra) {
            assertThat(MorphRules.slideScale(start, slideTicks + extra, slideTicks))
                    .isEqualTo(1.0F);
        }
    }

    @Group
    @SuppressWarnings("ClassCanBeStatic")
    class RiderSeatY {
        /**
         * For any shell and rider, a rider attached at riderSeatY should have its eyes at the shell's eyes: the
         * shell's seat height, minus the attachment height, plus the rider's eye height, is the shell's eye height.
         *
         * <p>Method under test: {@link MorphRules#riderSeatY(float, float, float)}
         */
        @Property
        void theEyesMeet(
                @ForAll @FloatRange(min = 0.0F, max = 16.0F) float shellEye,
                @ForAll @FloatRange(min = 0.0F, max = 16.0F) float shellSeat,
                @ForAll @FloatRange(min = 0.0F, max = 2.0F) float riderEye) {
            // Act
            float seat = MorphRules.riderSeatY(shellEye, shellSeat, riderEye);
            // Assert
            assertThat(shellSeat - seat + riderEye).isCloseTo(shellEye, within(1.0e-4F));
        }
    }

    @Group
    @SuppressWarnings("ClassCanBeStatic")
    class CarryHealth {
        /**
         * For any whole-number health and full healths, carryHealth should answer a whole number from 1 to the new
         * full health.
         *
         * <p>Method under test: {@link MorphRules#carryHealth(float, float, float)}
         */
        @Property
        void aWholeNumberInsideTheNewRange(
                @ForAll @IntRange(min = 1, max = 1024) int oldMax,
                @ForAll @IntRange(min = 1, max = 1024) int newMax,
                @ForAll @IntRange(min = 1, max = 1024) int health) {
            Assume.that(health <= oldMax);
            // Act
            float carried = MorphRules.carryHealth(health, oldMax, newMax);
            // Assert
            assertThat(carried).isEqualTo((float) Math.floor(carried)).isBetween(1.0F, (float) newMax);
        }

        /**
         * For any health that the first change did not lift to 1, changing there and back should never answer more
         * than the health the player began with.
         *
         * <p>Method under test: {@link MorphRules#carryHealth(float, float, float)}
         */
        @Property
        void thereAndBackNeverGains(
                @ForAll @IntRange(min = 1, max = 1024) int a,
                @ForAll @IntRange(min = 1, max = 1024) int b,
                @ForAll @IntRange(min = 1, max = 1024) int health) {
            Assume.that(health <= a);
            Assume.that((double) health * b / a >= 1.0);
            // Act
            float there = MorphRules.carryHealth(health, a, b);
            float back = MorphRules.carryHealth(there, b, a);
            // Assert
            assertThat(back).isLessThanOrEqualTo((float) health);
        }
    }
}
