package io.github.willrieske.spellcraft.gametest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** CI-first GameTests design §2. */
class GameTestClassesTest {
    /** Stands for a GameTest class: asks from inside a registerAll method, through a helper as many classes do. */
    private static final class TrailGameTests {
        static boolean registerAll(GameTestClasses selection) {
            return throughAHelper(selection);
        }
    }

    /** Stands for another GameTest class. */
    private static final class MirrorGameTests {
        static boolean registerAll(GameTestClasses selection) {
            return throughAHelper(selection);
        }
    }

    /** Stands for a GameTest class whose registerAll calls that of another class. */
    private static final class OuterGameTests {
        static boolean registerAll(GameTestClasses selection) {
            return TrailGameTests.registerAll(selection);
        }
    }

    private static boolean throughAHelper(GameTestClasses selection) {
        return selection.keepsRegisteringClass();
    }

    @Nested
    class Of {
        /**
         * When the property is not set, of should select nothing, so that every test runs.
         *
         * <p>Method under test: {@link GameTestClasses#of(String)}
         */
        @Test
        void noPropertyMeansNoSelection() {
            assertThat(GameTestClasses.of(null)).isEmpty();
        }

        /**
         * When the list has no name in it, of should fail: an empty selection must not look like a pass.
         *
         * <p>Method under test: {@link GameTestClasses#of(String)}
         */
        @ParameterizedTest
        @ValueSource(strings = {"", " ", ",", " , "})
        void aListWithoutNamesFails(String list) {
            assertThatThrownBy(() -> GameTestClasses.of(list))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageStartingWith("GameTest selection:");
        }
    }

    @Nested
    class KeepsRegisteringClass {
        /**
         * When a class on the list registers a test, keepsRegisteringClass should be true, and false for a class that is
         * not, with or without spaces around the names.
         *
         * <p>Method under test: {@link GameTestClasses#keepsRegisteringClass()}
         */
        @ParameterizedTest
        @ValueSource(strings = {"TrailGameTests", " TrailGameTests , VexGameTests", "VexGameTests,TrailGameTests,"})
        void onlyListedClassesAreKept(String list) {
            // Arrange
            GameTestClasses selection = GameTestClasses.of(list).orElseThrow();
            // Act & Assert
            assertThat(TrailGameTests.registerAll(selection)).isTrue();
            assertThat(MirrorGameTests.registerAll(selection)).isFalse();
        }

        /**
         * When a registerAll calls the registerAll of another class, keepsRegisteringClass should go by the inner class:
         * the tests are written there.
         *
         * <p>Method under test: {@link GameTestClasses#keepsRegisteringClass()}
         */
        @Test
        void theInnermostRegisterAllCounts() {
            // Arrange
            GameTestClasses inner = GameTestClasses.of("TrailGameTests").orElseThrow();
            GameTestClasses outer = GameTestClasses.of("OuterGameTests").orElseThrow();
            // Act & Assert
            assertThat(OuterGameTests.registerAll(inner)).isTrue();
            assertThat(OuterGameTests.registerAll(outer)).isFalse();
        }

        /**
         * When a test is registered outside any registerAll method, keepsRegisteringClass should fail, so that the test
         * is not dropped in silence.
         *
         * <p>Method under test: {@link GameTestClasses#keepsRegisteringClass()}
         */
        @Test
        void outsideRegisterAllFails() {
            // Arrange
            GameTestClasses selection = GameTestClasses.of("TrailGameTests").orElseThrow();
            // Act & Assert
            assertThatThrownBy(selection::keepsRegisteringClass)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageStartingWith("GameTest selection:");
        }
    }

    @Nested
    class RequireAllSeen {
        /**
         * When some listed names registered no test, requireAllSeen should fail and name each of them, and no other.
         *
         * <p>Method under test: {@link GameTestClasses#requireAllSeen()}
         */
        @Test
        void unknownNamesFail() {
            // Arrange
            GameTestClasses selection =
                    GameTestClasses.of("TrialGameTests,TrailGameTests,Nope").orElseThrow();
            TrailGameTests.registerAll(selection);
            // Act & Assert
            assertThatThrownBy(selection::requireAllSeen)
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageStartingWith("GameTest selection:")
                    .hasMessageContaining("Nope, TrialGameTests")
                    .hasMessageNotContaining("TrailGameTests");
        }

        /**
         * When every listed class registered a test, requireAllSeen should pass.
         *
         * <p>Method under test: {@link GameTestClasses#requireAllSeen()}
         */
        @Test
        void knownNamesPass() {
            // Arrange
            GameTestClasses selection = GameTestClasses.of("TrailGameTests").orElseThrow();
            TrailGameTests.registerAll(selection);
            // Act
            selection.requireAllSeen();
        }
    }
}
