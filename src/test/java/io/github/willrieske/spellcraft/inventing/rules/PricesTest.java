package io.github.willrieske.spellcraft.inventing.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Unit tests for {@link Prices}. Inventing spec §7.1, §7.3. */
class PricesTest {
    /** Tests for {@link Prices#emeralds(int)}. */
    @Nested
    class Emeralds {
        /**
         * When a number has been raised by steps, emeralds should be two to the steps, less one, and stop at the
         * largest 64-bit value instead of wrapping.
         *
         * <p>Method under test: {@link Prices#emeralds(int)}
         */
        @ParameterizedTest(name = "[{index}] {0} steps -> {1}")
        @CsvSource({
            "0, 0",
            "1, 1",
            "4, 15",
            "14, 16383",
            "62, 4611686018427387903",
            "63, 9223372036854775807",
            "64, 9223372036854775807",
            "100000, 9223372036854775807"
        })
        void isTwoToTheStepsLessOne(int steps, long expected) {
            assertThat(Prices.emeralds(steps)).isEqualTo(expected);
        }
    }

    /** Tests for {@link Prices#emeralds(int)} and {@link Prices#nextStep(int)} on a negative count. */
    @Nested
    class NegativeSteps {
        /**
         * When the step count is negative, emeralds should throw instead of giving a small or negative price.
         *
         * <p>Method under test: {@link Prices#emeralds(int)}
         */
        @Test
        void emeraldsRefusesANegativeCount() {
            assertThatThrownBy(() -> Prices.emeralds(-1)).isInstanceOf(IllegalArgumentException.class);
        }

        /**
         * When the step count is negative, nextStep should throw instead of wrapping its shift.
         *
         * <p>Method under test: {@link Prices#nextStep(int)}
         */
        @Test
        void nextStepRefusesANegativeCount() {
            assertThatThrownBy(() -> Prices.nextStep(-1)).isInstanceOf(IllegalArgumentException.class);
        }
    }

    /** Tests for {@link Prices#nextStep(int)}. */
    @Nested
    class NextStep {
        /**
         * When a number stands at some steps, nextStep should be the price of the step after: 1, 2, 4, 8.
         *
         * <p>Method under test: {@link Prices#nextStep(int)}
         */
        @ParameterizedTest(name = "[{index}] after {0} steps -> {1}")
        @CsvSource({"0, 1", "1, 2", "2, 4", "3, 8", "62, 4611686018427387904", "63, 9223372036854775807"})
        void doublesEachStep(int steps, long expected) {
            assertThat(Prices.nextStep(steps)).isEqualTo(expected);
        }
    }

    /** Tests for {@link Prices#add(long, long)}. */
    @Nested
    class Add {
        /**
         * When two prices would pass the largest 64-bit value, add should stop there.
         *
         * <p>Method under test: {@link Prices#add(long, long)}
         */
        @Test
        void stopsAtTheLargestValue() {
            // Act
            long overflowing = Prices.add(Long.MAX_VALUE, 5);
            long small = Prices.add(3, 4);

            // Assert
            assertThat(overflowing).isEqualTo(Long.MAX_VALUE);
            assertThat(small).isEqualTo(7);
        }

        /**
         * When both prices are zero, add should give zero and not the largest value.
         *
         * <p>Method under test: {@link Prices#add(long, long)}
         */
        @Test
        void givesZeroForTwoZeros() {
            assertThat(Prices.add(0, 0)).isZero();
        }
    }

    /** Tests for {@link Prices#quarter(int)}. */
    @Nested
    class Quarter {
        /**
         * When a starting durability is quartered, quarter should round up and never be less than 1.
         *
         * <p>Method under test: {@link Prices#quarter(int)}
         */
        @ParameterizedTest(name = "[{index}] start {0} -> {1}")
        @CsvSource({"2031, 508", "16, 4", "5, 2", "1, 1", "2147483647, 536870912"})
        void roundsUpAndIsAtLeastOne(int start, int expected) {
            assertThat(Prices.quarter(start)).isEqualTo(expected);
        }
    }

    /** Tests for {@link Prices#netherite(int, int)}. */
    @Nested
    class Netherite {
        /**
         * When a durability is at, just above and far above the start, or unlimited, netherite should be nothing,
         * one ingot per quarter above the start rounded up, and 128.
         *
         * <p>Method under test: {@link Prices#netherite(int, int)}
         */
        @ParameterizedTest(name = "[{index}] start {0}, durability {1} -> {2}")
        @CsvSource({
            "2031, 1, 0",
            "2031, 2031, 0",
            "2031, 2032, 1",
            "2031, 2539, 1",
            "2031, 2540, 2",
            "16, 524, 127",
            "16, -1, 128",
            "2147483647, -1, 128"
        })
        void isOneIngotPerQuarterAboveTheStart(int start, int durability, long expected) {
            assertThat(Prices.netherite(start, durability)).isEqualTo(expected);
        }
    }
}
