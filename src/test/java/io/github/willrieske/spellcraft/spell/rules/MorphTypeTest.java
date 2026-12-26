package io.github.willrieske.spellcraft.spell.rules;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Morph Part 5 spec §3.2. */
class MorphTypeTest {
    private static final Optional<MorphType> NONE = Optional.empty();

    /** Tests for {@link MorphType#of}. */
    @Nested
    class Of {
        /**
         * When a type is set by hand, should it win over everything.
         *
         * <p>Method under test: {@link MorphType#of}
         *
         * <p>Morph Part 5 spec §3.2.
         */
        @Test
        void aTypeByHandWinsOverEverything() {
            // Arrange & Act
            MorphType type = MorphType.of(
                    Optional.of(MorphType.FRIENDLY), true, Optional.of(new MorphType.Body(true, true)), true);

            // Assert
            assertThat(type).isEqualTo(MorphType.FRIENDLY);
        }

        /**
         * When several rules fit, should the first in the order decide: boss, neutral, enemy, friendly.
         *
         * <p>Method under test: {@link MorphType#of}
         *
         * <p>Morph Part 5 spec §3.2.
         */
        @Test
        void theRulesApplyInOrder() {
            // Arrange, Act & Assert
            assertThat(MorphType.of(NONE, true, Optional.of(new MorphType.Body(true, true)), true))
                    .isEqualTo(MorphType.BOSS);
            assertThat(MorphType.of(NONE, true, Optional.empty(), false)).isEqualTo(MorphType.BOSS);
            assertThat(MorphType.of(NONE, false, Optional.of(new MorphType.Body(true, false)), false))
                    .isEqualTo(MorphType.NEUTRAL);
            assertThat(MorphType.of(NONE, false, Optional.of(new MorphType.Body(true, true)), true))
                    .isEqualTo(MorphType.NEUTRAL);
            assertThat(MorphType.of(NONE, false, Optional.of(new MorphType.Body(false, true)), false))
                    .isEqualTo(MorphType.HOSTILE);
            assertThat(MorphType.of(NONE, false, Optional.of(new MorphType.Body(false, false)), true))
                    .isEqualTo(MorphType.FRIENDLY);
        }

        /**
         * When no body can be built, should the spawn category decide.
         *
         * <p>Method under test: {@link MorphType#of}
         *
         * <p>Morph Part 5 spec §3.2.
         */
        @Test
        void withoutABodyTheCategoryDecides() {
            // Arrange, Act & Assert
            assertThat(MorphType.of(NONE, false, Optional.empty(), true)).isEqualTo(MorphType.HOSTILE);
            assertThat(MorphType.of(NONE, false, Optional.empty(), false)).isEqualTo(MorphType.FRIENDLY);
        }
    }

    /** Tests for {@link MorphType#byId}. */
    @Nested
    class ById {
        /**
         * When an id is a type's, should that type be found, and nothing for any other text.
         *
         * <p>Method under test: {@link MorphType#byId}
         *
         * <p>Morph Part 5 spec §3.2.
         */
        @Test
        void findsEachTypeAndNothingElse() {
            // Arrange, Act & Assert
            for (MorphType type : MorphType.values()) {
                assertThat(MorphType.byId(type.id())).contains(type);
            }
            assertThat(MorphType.byId("Boss")).isEmpty();
            assertThat(MorphType.byId("evil")).isEmpty();
        }
    }
}
