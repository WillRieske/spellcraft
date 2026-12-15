package io.github.willrieske.spellcraft.inventing.rules;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Unit tests for {@link DurabilityRule}. Inventing spec §3.4. */
class DurabilityRuleTest {
    /** Tests for {@link DurabilityRule#bound(int)}. */
    @Nested
    class Bound {
        /**
         * When a starting durability is small, large or near the largest whole number, bound should be the start plus
         * 127 quarters, and never pass the most durability Minecraft can store.
         *
         * <p>Method under test: {@link DurabilityRule#bound(int)}
         */
        @ParameterizedTest(name = "[{index}] start {0} -> {1}")
        @CsvSource({"16, 524", "2031, 66547", "1, 128", "2147483000, 2147483647", "2147483647, 2147483647"})
        void isTheStartPlusOneHundredTwentySevenQuarters(int start, long expected) {
            assertThat(DurabilityRule.bound(start)).isEqualTo(expected);
        }
    }

    /** Tests for {@link DurabilityRule#parse(String, int)}. */
    @Nested
    class Parse {
        /**
         * When the field was never typed in, parse should follow the starting durability.
         *
         * <p>Method under test: {@link DurabilityRule#parse(String, int)}
         */
        @ParameterizedTest
        @ValueSource(strings = {"", "  "})
        void followsTheStartWhenEmpty(String text) {
            assertThat(DurabilityRule.parse(text, 2031)).isEqualTo(new DurabilityRule.Parsed(true, 2031));
        }

        /**
         * When the field holds digits within range, parse should give that number.
         *
         * <p>Method under test: {@link DurabilityRule#parse(String, int)}
         */
        @ParameterizedTest(name = "[{index}] \"{0}\" -> {1}")
        @CsvSource({"1, 1", "109, 109", "465, 465", "' 465 ', 465", "524, 524"})
        void readsDigits(String text, int expected) {
            assertThat(DurabilityRule.parse(text, 16)).isEqualTo(new DurabilityRule.Parsed(true, expected));
        }

        /**
         * When the field holds the largest whole number and the start allows it, parse should accept it, and refuse
         * one more.
         *
         * <p>Method under test: {@link DurabilityRule#parse(String, int)}
         */
        @ParameterizedTest(name = "[{index}] \"{0}\" -> valid {1}")
        @CsvSource({"2147483647, true", "2147483648, false"})
        void stopsAtTheLargestWholeNumber(String text, boolean valid) {
            assertThat(DurabilityRule.parse(text, 2147483000).valid()).isEqualTo(valid);
        }

        /**
         * When the field holds oo or the infinity sign, parse should give unlimited.
         *
         * <p>Method under test: {@link DurabilityRule#parse(String, int)}
         */
        @ParameterizedTest
        @ValueSource(strings = {"oo", "OO", "\u221e"})
        void readsUnlimited(String text) {
            assertThat(DurabilityRule.parse(text, 16)).isEqualTo(new DurabilityRule.Parsed(true, Prices.UNLIMITED));
        }

        /**
         * When the field holds zero, a negative, letters, one more than the largest valid value or more digits than a
         * whole number has, parse should say it is not valid.
         *
         * <p>Method under test: {@link DurabilityRule#parse(String, int)}
         */
        @ParameterizedTest
        @ValueSource(strings = {"0", "-5", "abc", "12a", "525", "99999999999", "1.5"})
        void refusesEverythingElse(String text) {
            assertThat(DurabilityRule.parse(text, 16).valid()).isFalse();
        }
    }
}
