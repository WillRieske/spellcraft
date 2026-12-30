package io.github.willrieske.spellcraft.spell.rules;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Morph Movement spec §3.1. */
class FlyingStyleListTest {
    /** Tests for {@link FlyingStyleList#toggled}. */
    @Nested
    class Toggled {
        /**
         * When a kind is switched twice, should be added at the end and then be gone, with the others kept in order.
         *
         * <p>Method under test: {@link FlyingStyleList#toggled}
         */
        @Test
        void addsThenRemoves() {
            // Arrange
            List<String> before = List.of("minecraft:bat", "minecraft:bee");

            // Act
            List<String> added = FlyingStyleList.toggled(before, "minecraft:phantom");
            List<String> removed = FlyingStyleList.toggled(added, "minecraft:bat");

            // Assert
            assertThat(added).containsExactly("minecraft:bat", "minecraft:bee", "minecraft:phantom");
            assertThat(removed).containsExactly("minecraft:bee", "minecraft:phantom");
        }
    }
}
