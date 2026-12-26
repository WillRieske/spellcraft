package io.github.willrieske.spellcraft.spell.rules;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Morph Part 5 spec §3.3. */
class MorphHintsTest {
    /** Tests for {@link MorphHints#hint}. */
    @Nested
    class Hint {
        /**
         * When a text is hinted, should the hint be the pinned one; the four were computed from the spec's rule outside
         * this code.
         *
         * <p>Method under test: {@link MorphHints#hint}
         *
         * <p>Morph Part 5 spec §3.3.
         */
        @ParameterizedTest
        @CsvSource(
                delimiter = ';',
                value = {
                    "minecraft:zombie; type; Hostile; Ho??il?",
                    "minecraft:cow; type; Friendly; Fri????y",
                    "minecraft:enderman; spawns; Overworld, Nether, The End; Over??r??, Neth??, ?he ???",
                    "minecraft:warden; spawns; The deep dark, if you are too loud; T?e ?eep ?ar?, ?f ??? ??? too ?ou?"
                })
        void theHintsArePinned(String kind, String line, String text, String expected) {
            // Arrange & Act
            String hint = MorphHints.hint(kind, line, text);

            // Assert
            assertThat(hint).isEqualTo(expected);
        }

        /**
         * When a text has no letter, one letter, or two, should the first letter stay and half of the letters, rounded
         * down, be hidden.
         *
         * <p>Method under test: {@link MorphHints#hint}
         *
         * <p>Morph Part 5 spec §3.3.
         */
        @Test
        void shortTexts() {
            // Arrange, Act & Assert
            assertThat(MorphHints.hint("a:b", "type", "")).isEmpty();
            assertThat(MorphHints.hint("a:b", "type", "X")).isEqualTo("X");
            assertThat(MorphHints.hint("a:b", "type", "Xy")).isEqualTo("X?");
            assertThat(MorphHints.hint("a:b", "type", "1, 2!")).isEqualTo("1, 2!");
        }

        /**
         * When letters lie outside the basic plane (U+10400 and U+10401: each one letter, two chars), should each be
         * hidden whole.
         *
         * <p>Method under test: {@link MorphHints#hint}
         *
         * <p>Morph Part 5 spec §3.3.
         */
        @Test
        void aLetterOutsideTheBasicPlaneIsHiddenWhole() {
            // Arrange
            String text = Character.toString(0x10400) + Character.toString(0x10401);

            // Act
            String hint = MorphHints.hint("a:b", "type", text);

            // Assert
            assertThat(hint).isEqualTo(Character.toString(0x10400) + "?");
        }
    }
}
