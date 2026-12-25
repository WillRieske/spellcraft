package io.github.willrieske.spellcraft.pictures;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Tests for {@link Choice}: the entries of {@code -PpictureKinds} that {@code docs/pictures.md} describes. */
class ChoiceTest {
    @Nested
    class ParseAll {
        /**
         * When the entries of the guide are read, should each part be found, and the usual camera be used where an
         * entry names none.
         *
         * <p>Method under test: {@link Choice#parseAll}
         */
        @Test
        void readsEveryFormOfTheGuide() {
            assertThat(Choice.parseAll("cow,cow@90,cow@90@-0.2,baby_cow,walking_cow,walking_baby_cow@80@0.1"))
                    .containsExactly(
                            new Choice("cow", "cow", false, false, 40, 0.35F),
                            new Choice("cow_90", "cow", false, false, 90, 0.35F),
                            new Choice("cow_90_-0.2", "cow", false, false, 90, -0.2F),
                            new Choice("baby_cow", "cow", true, false, 40, 0.35F),
                            new Choice("walking_cow", "cow", false, true, 40, 0.35F),
                            new Choice("walking_baby_cow_80_0.1", "cow", true, true, 80, 0.1F));
        }

        /**
         * When an entry is empty, has a space, a bad number or too many parts, should it be refused with a message
         * that quotes it.
         *
         * <p>Method under test: {@link Choice#parseAll}
         */
        @ParameterizedTest
        @ValueSource(
                strings = {
                    "cow,",
                    ",cow",
                    "cow,,pig",
                    "cow, pig",
                    "cow@",
                    "cow@side",
                    "cow@1@2@3",
                    "Cow",
                    "baby_",
                    "a:b"
                })
        void refusesAnEntryItCannotRead(String entries) {
            assertThatThrownBy(() -> Choice.parseAll(entries))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("cannot be read");
        }

        /**
         * When the same entry stands there twice, should the list be refused: the second file would replace the first.
         *
         * <p>Method under test: {@link Choice#parseAll}
         */
        @Test
        void refusesTheSamePictureTwice() {
            assertThatThrownBy(() -> Choice.parseAll("cow,pig,cow"))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("cow twice");
        }
    }
}
