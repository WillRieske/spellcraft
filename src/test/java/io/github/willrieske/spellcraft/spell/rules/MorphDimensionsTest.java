package io.github.willrieske.spellcraft.spell.rules;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Morph Part 5 spec §4.3. */
class MorphDimensionsTest {
    /** Tests for {@link MorphDimensions#ordered}. */
    @Nested
    class Ordered {
        /**
         * When dimensions are listed, should the Overworld, the Nether and the End come first, then the others by id.
         *
         * <p>Method under test: {@link MorphDimensions#ordered}
         *
         * <p>Morph Part 5 spec §4.3.
         */
        @Test
        void theThreeVanillaDimensionsComeFirst() {
            // Arrange
            List<String> ids =
                    List.of("zoo:a", "minecraft:the_end", "aether:sky", "minecraft:the_nether", "minecraft:overworld");

            // Act
            List<String> ordered = MorphDimensions.ordered(ids);

            // Assert
            assertThat(ordered)
                    .containsExactly(
                            "minecraft:overworld", "minecraft:the_nether", "minecraft:the_end", "aether:sky", "zoo:a");
        }
    }

    /** Tests for {@link MorphDimensions#plainName}. */
    @Nested
    class PlainName {
        /**
         * When an id has no translation, should its path be written in words.
         *
         * <p>Method under test: {@link MorphDimensions#plainName}
         *
         * <p>Morph Part 5 spec §4.3.
         */
        @Test
        void aPlainNameIsThePathInWords() {
            // Arrange, Act & Assert
            assertThat(MorphDimensions.plainName("mod:deep_dark")).isEqualTo("Deep Dark");
            assertThat(MorphDimensions.plainName("mod:caves/ice__hall")).isEqualTo("Caves Ice Hall");
            assertThat(MorphDimensions.plainName("sky")).isEqualTo("Sky");
        }

        /**
         * When a path starts or ends with a separator, should no empty word be left in the name.
         *
         * <p>Method under test: {@link MorphDimensions#plainName}
         *
         * <p>Morph Part 5 spec §4.3.
         */
        @Test
        void separatorsAtTheEdgesLeaveNoEmptyWord() {
            // Arrange, Act & Assert
            assertThat(MorphDimensions.plainName("mod:_deep_")).isEqualTo("Deep");
        }

        /**
         * When a path joins its words with a hyphen or a dot, should each word still start with a capital.
         *
         * <p>Method under test: {@link MorphDimensions#plainName}
         *
         * <p>Morph Part 5 spec §4.3.
         */
        @Test
        void hyphensAndDotsSeparateWordsToo() {
            // Arrange, Act & Assert
            assertThat(MorphDimensions.plainName("mod:deep-dark")).isEqualTo("Deep Dark");
            assertThat(MorphDimensions.plainName("mod:deep.dark_hall")).isEqualTo("Deep Dark Hall");
        }
    }
}
