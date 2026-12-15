package io.github.willrieske.spellcraft.inventing.rules;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceAccessMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Unit tests for {@link NameRule}. Inventing spec §8.2. */
class NameRuleTest {
    /** Tests for {@link NameRule#check(String)}. */
    @Nested
    class Check {
        /**
         * When a name is empty or only spaces, check should say it is empty.
         *
         * <p>Method under test: {@link NameRule#check(String)}
         */
        @ParameterizedTest
        @ValueSource(strings = {"", "   "})
        void saysEmptyForNothingOrSpaces(String text) {
            assertThat(NameRule.check(text)).isEqualTo(NameRule.Verdict.EMPTY);
        }

        /**
         * When a name is 32 characters it should pass, and 33 should not.
         *
         * <p>Method under test: {@link NameRule#check(String)}
         */
        @ParameterizedTest(name = "[{index}] {0} characters -> {1}")
        @CsvSource({"32, OK", "33, NOT_ALLOWED"})
        void allowsThirtyTwoCharactersAndNoMore(int length, NameRule.Verdict expected) {
            assertThat(NameRule.check("a".repeat(length))).isEqualTo(expected);
        }

        /**
         * When a name is 32 characters followed by spaces, check should allow it: the length is counted after the
         * name is cleaned.
         *
         * <p>Method under test: {@link NameRule#check(String)}
         */
        @Test
        void countsTheLengthAfterCleaning() {
            assertThat(NameRule.check("a".repeat(32) + "  ")).isEqualTo(NameRule.Verdict.OK);
        }

        /**
         * When a name holds letters, marks, digits, punctuation, symbols, an emoji (a valid surrogate pair) and plain
         * spaces, check should allow it.
         *
         * <p>Method under test: {@link NameRule#check(String)}
         */
        @ParameterizedTest
        @ValueSource(strings = {"Sword Slinger 2!", "Caf\u00e9 \u2764", "Cafe\u0301", "\ud83d\ude00"})
        void allowsLettersDigitsPunctuationSymbolsAndSpaces(String text) {
            assertThat(NameRule.check(text)).isEqualTo(NameRule.Verdict.OK);
        }

        /**
         * When a name holds a control character, a text-reversing format character, the section sign, a private-use
         * character, an unassigned character, an unpaired surrogate, a line or paragraph separator or a space that is
         * not the plain one, check should refuse it.
         *
         * <p>Method under test: {@link NameRule#check(String)}
         */
        @ParameterizedTest
        @ValueSource(
                strings = {
                    "a\u0007b",
                    "a\u202eb",
                    "a\u00a7b",
                    "a\ue000b",
                    "a\u0378b",
                    "a\uD800b",
                    "a\u2028b",
                    "a\u2029b",
                    "a\u00a0b"
                })
        void refusesWhatTheSpecLists(String text) {
            assertThat(NameRule.check(text)).isEqualTo(NameRule.Verdict.NOT_ALLOWED);
        }
    }

    /** Tests for the length unit of {@link NameRule#check(String)}. */
    @Nested
    class Length {
        /**
         * When a name is 16 emoji (two UTF-16 units each), check should allow it, and 17 should be refused: length
         * is counted in UTF-16 units, not in characters.
         *
         * <p>Method under test: {@link NameRule#check(String)}
         */
        @Test
        void countsUtf16Units() {
            // Arrange
            String sixteen = "\uD83D\uDE00".repeat(16);
            String seventeen = "\uD83D\uDE00".repeat(17);

            // Act & Assert
            assertThat(NameRule.check(sixteen)).isEqualTo(NameRule.Verdict.OK);
            assertThat(NameRule.check(seventeen)).isEqualTo(NameRule.Verdict.NOT_ALLOWED);
        }
    }

    /** Tests for {@link NameRule#clean(String)}. */
    @Nested
    class Clean {
        /**
         * When a name has spaces at its ends and runs of spaces inside, clean should trim it and make each run one.
         *
         * <p>Method under test: {@link NameRule#clean(String)}
         */
        @Test
        void trimsAndMakesRunsOfSpacesOne() {
            assertThat(NameRule.clean("  A   B  ")).isEqualTo("A B");
        }
    }

    /** Tests for {@link NameRule#key(String)}. */
    @Nested
    class Key {
        /**
         * When two names differ only in case, their keys should be equal.
         *
         * <p>Method under test: {@link NameRule#key(String)}
         */
        @Test
        void ignoresCase() {
            assertThat(NameRule.key("Sunblade")).isEqualTo(NameRule.key("sUNBLADE"));
        }

        /**
         * When a pair lower-cases differently under a Turkish locale than under the root one, their keys should
         * still be equal, whatever the machine's locale.
         *
         * <p>Method under test: {@link NameRule#key(String)}
         */
        // Changes the JVM-wide default locale, and the suite runs tests concurrently: take the locale lock.
        @Test
        @ResourceLock(value = Resources.LOCALE, mode = ResourceAccessMode.READ_WRITE)
        void usesTheRootLocale() {
            // Arrange
            Locale saved = Locale.getDefault();
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            try {
                // Act
                String upper = NameRule.key("TITAN");
                String lower = NameRule.key("titan");

                // Assert
                assertThat(upper).isEqualTo(lower);
            } finally {
                Locale.setDefault(saved);
            }
        }

        /**
         * When a name is typed with one character for an accented letter and with a letter plus an accent, when it
         * is typed with a sharp s and with a double s, and when it has one space and two, each pair should have one
         * key.
         *
         * <p>Method under test: {@link NameRule#key(String)}
         */
        @ParameterizedTest(name = "[{index}] \"{0}\" and \"{1}\"")
        @CsvSource({"Caf\u00e9, Cafe\u0301", "STRASSE, stra\u00dfe", "A B, 'A  B'"})
        void treatsLookAlikesAsOneName(String first, String second) {
            assertThat(NameRule.key(first)).isEqualTo(NameRule.key(second));
        }

        /**
         * When two names are different words, their keys should differ.
         *
         * <p>Method under test: {@link NameRule#key(String)}
         */
        @Test
        void keepsDifferentNamesApart() {
            assertThat(NameRule.key("Sunblade")).isNotEqualTo(NameRule.key("Sunblade 2"));
        }
    }
}
