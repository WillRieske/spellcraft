package io.github.willrieske.spellcraft.spell.rules;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Morph Part 5 spec §2.2, §2.5. */
class MorphPagesTest {
    /** Tests for {@link MorphPages#back}. */
    @Nested
    class Back {
        /**
         * When back is asked again and again, should it walk through the pages and then say there is none before the
         * first.
         *
         * <p>Method under test: {@link MorphPages#back}
         *
         * <p>Morph Part 5 spec §2.2.
         */
        @Test
        void backWalksThroughThePagesAndThenLeaves() {
            // Arrange
            MorphPages<String> pages = new MorphPages<>("zombie");
            pages.open("drowned");
            pages.open("zombie");

            // Act & Assert
            assertThat(pages.back()).isTrue();
            assertThat(pages.current()).isEqualTo("drowned");
            assertThat(pages.back()).isTrue();
            assertThat(pages.current()).isEqualTo("zombie");
            assertThat(pages.back()).as("the first page has nothing before it").isFalse();
            assertThat(pages.current()).isEqualTo("zombie");
        }
    }

    /** Tests for {@link MorphPages#open}. */
    @Nested
    class Open {
        /**
         * When the shown page is opened, should nothing change.
         *
         * <p>Method under test: {@link MorphPages#open}
         *
         * <p>Morph Part 5 spec §2.2.
         */
        @Test
        void openingTheShownPageDoesNothing() {
            // Arrange
            MorphPages<String> pages = new MorphPages<>("zombie");

            // Act
            boolean opened = pages.open("zombie");

            // Assert
            assertThat(opened).isFalse();
            assertThat(pages.back()).isFalse();
        }
    }

    /** Tests for {@link MorphPages#open}, a page that is not shown. */
    @Nested
    class OpenAnother {
        /**
         * When another page is opened, should it say the page changed and become the shown one.
         *
         * <p>Method under test: {@link MorphPages#open}
         *
         * <p>Morph Part 5 spec §2.2.
         */
        @Test
        void openingAnotherPageChangesIt() {
            // Arrange
            MorphPages<String> pages = new MorphPages<>("zombie");

            // Act
            boolean opened = pages.open("drowned");

            // Assert
            assertThat(opened).isTrue();
            assertThat(pages.current()).isEqualTo("drowned");
        }
    }

    /** Tests for {@link MorphPages#shown}. */
    @Nested
    class Shown {
        /**
         * When a row has more than five relatives, should only the first five show.
         *
         * <p>Method under test: {@link MorphPages#shown}
         *
         * <p>Morph Part 5 spec §2.5.
         */
        @Test
        void aRowShowsItsFirstFive() {
            // Arrange, Act & Assert
            assertThat(MorphPages.shown(List.of())).isEmpty();
            assertThat(MorphPages.shown(List.of(1, 2, 3, 4, 5))).containsExactly(1, 2, 3, 4, 5);
            assertThat(MorphPages.shown(List.of(1, 2, 3, 4, 5, 6))).containsExactly(1, 2, 3, 4, 5);
        }
    }
}
