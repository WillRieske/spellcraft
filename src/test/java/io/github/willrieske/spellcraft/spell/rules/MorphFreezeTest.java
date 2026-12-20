package io.github.willrieske.spellcraft.spell.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Optional;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Morph spec §2.5, §14 (Freeze). */
class MorphFreezeTest {
    /** Tests for {@link MorphFreeze#freeze}. */
    @Nested
    class Freeze {
        /**
         * When a mob with no flag and no marker is frozen, should it get a marker ending {@code ticks} from now that
         * says Morph set the flag.
         *
         * <p>Method under test: {@link MorphFreeze#freeze}
         */
        @Test
        void aFreeMobGetsAMarkerThatSaysMorphSetTheFlag() {
            // Arrange & Act
            Optional<MorphFreeze.State> state = MorphFreeze.freeze(false, Optional.empty(), 100L, 200);

            // Assert
            assertThat(state).contains(new MorphFreeze.State(300L, true));
        }

        /**
         * When a mob that some other system froze for good (flag on, no marker) is frozen, should nothing be frozen.
         *
         * <p>Method under test: {@link MorphFreeze#freeze}
         */
        @Test
        void aMobFrozenForGoodByOthersIsLeftAlone() {
            // Arrange & Act
            Optional<MorphFreeze.State> state = MorphFreeze.freeze(true, Optional.empty(), 100L, 200);

            // Assert
            assertThat(state).isEmpty();
        }

        /**
         * When a frozen mob is frozen again, should only the end time move, and the marker keep saying Morph set the
         * flag.
         *
         * <p>Method under test: {@link MorphFreeze#freeze}
         */
        @Test
        void aSecondFreezeMovesOnlyTheEndTime() {
            // Arrange
            Optional<MorphFreeze.State> first = Optional.of(new MorphFreeze.State(300L, true));

            // Act
            Optional<MorphFreeze.State> second = MorphFreeze.freeze(true, first, 250L, 200);

            // Assert
            assertThat(second).contains(new MorphFreeze.State(450L, true));
        }

        /**
         * When a mob whose marker says Morph did not set the flag is frozen again with the flag now off, should the
         * marker say Morph set it (Morph sets it again).
         *
         * <p>Method under test: {@link MorphFreeze#freeze}
         */
        @Test
        void aMarkedMobWhoseFlagWasClearedIsSetAgainByMorph() {
            // Arrange
            Optional<MorphFreeze.State> marked = Optional.of(new MorphFreeze.State(300L, false));

            // Act
            Optional<MorphFreeze.State> again = MorphFreeze.freeze(false, marked, 250L, 200);

            // Assert
            assertThat(again).contains(new MorphFreeze.State(450L, true));
        }

        /**
         * When a freeze is asked for zero ticks, should it be refused with an exception naming the ticks.
         *
         * <p>Method under test: {@link MorphFreeze#freeze}
         */
        @Test
        void refusesZeroTicks() {
            // Arrange
            Optional<MorphFreeze.State> none = Optional.empty();

            // Act & Assert
            assertThatThrownBy(() -> MorphFreeze.freeze(false, none, 0L, 0))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("ticks");
        }

        /**
         * When a freeze is asked for a negative number of ticks, should it be refused with an exception naming the
         * ticks.
         *
         * <p>Method under test: {@link MorphFreeze#freeze}
         */
        @Test
        void refusesNegativeTicks() {
            // Arrange
            Optional<MorphFreeze.State> none = Optional.empty();

            // Act & Assert
            assertThatThrownBy(() -> MorphFreeze.freeze(false, none, 0L, -5))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("ticks");
        }

        /**
         * When a mob whose marker says Morph did not set the flag (a Bound Vex cure holds it) is frozen again with the
         * flag still on, should the marker keep saying Morph did not set it.
         *
         * <p>Method under test: {@link MorphFreeze#freeze}
         */
        @Test
        void aMarkedMobWhoseFlagIsStillOnKeepsMorphNotHavingSetIt() {
            // Arrange
            Optional<MorphFreeze.State> marked = Optional.of(new MorphFreeze.State(300L, false));

            // Act
            Optional<MorphFreeze.State> again = MorphFreeze.freeze(true, marked, 250L, 200);

            // Assert
            assertThat(again).contains(new MorphFreeze.State(450L, false));
        }

        /**
         * When a freeze is asked for exactly one tick, should it be accepted and end one tick from now.
         *
         * <p>Method under test: {@link MorphFreeze#freeze}
         */
        @Test
        void acceptsExactlyOneTick() {
            // Arrange
            Optional<MorphFreeze.State> none = Optional.empty();

            // Act
            Optional<MorphFreeze.State> frozen = MorphFreeze.freeze(false, none, 100L, 1);

            // Assert
            assertThat(frozen).contains(new MorphFreeze.State(101L, true));
        }
    }

    /** Tests for {@link MorphFreeze#isDue}. */
    @Nested
    class IsDue {
        /**
         * When the time is one tick before the end time, should the freeze not be due.
         *
         * <p>Method under test: {@link MorphFreeze#isDue}
         */
        @Test
        void isNotDueOneTickBeforeTheEnd() {
            // Arrange
            MorphFreeze.State state = new MorphFreeze.State(300L, true);

            // Act
            boolean due = MorphFreeze.isDue(state, 299L);

            // Assert
            assertThat(due).isFalse();
        }

        /**
         * When the time is exactly the end time, should the freeze be due.
         *
         * <p>Method under test: {@link MorphFreeze#isDue}
         */
        @Test
        void isDueAtTheEndTime() {
            // Arrange
            MorphFreeze.State state = new MorphFreeze.State(300L, true);

            // Act
            boolean due = MorphFreeze.isDue(state, 300L);

            // Assert
            assertThat(due).isTrue();
        }

        /**
         * When the time is past the end time, should the freeze still be due.
         *
         * <p>Method under test: {@link MorphFreeze#isDue}
         */
        @Test
        void isDueAfterTheEndTime() {
            // Arrange
            MorphFreeze.State state = new MorphFreeze.State(300L, true);

            // Act
            boolean due = MorphFreeze.isDue(state, 301L);

            // Assert
            assertThat(due).isTrue();
        }
    }

    /** Tests for {@link MorphFreeze#clearsNoAi}. */
    @Nested
    class ClearsNoAi {
        /**
         * When a freeze ends on a flag Morph set that nothing else holds, should the flag be cleared.
         *
         * <p>Method under test: {@link MorphFreeze#clearsNoAi}
         */
        @Test
        void clearsAFlagMorphSetAndNobodyHolds() {
            // Arrange
            MorphFreeze.State morphSet = new MorphFreeze.State(1L, true);

            // Act
            boolean clears = MorphFreeze.clearsNoAi(morphSet, false);

            // Assert
            assertThat(clears).isTrue();
        }

        /**
         * When a freeze ends on a flag Morph set that another system also holds, should the flag stay.
         *
         * <p>Method under test: {@link MorphFreeze#clearsNoAi}
         */
        @Test
        void keepsAFlagAnotherSystemHolds() {
            // Arrange
            MorphFreeze.State morphSet = new MorphFreeze.State(1L, true);

            // Act
            boolean clears = MorphFreeze.clearsNoAi(morphSet, true);

            // Assert
            assertThat(clears).isFalse();
        }

        /**
         * When a freeze ends on a flag Morph did not set, should the flag stay whether or not another system holds it.
         *
         * <p>Method under test: {@link MorphFreeze#clearsNoAi}
         */
        @Test
        void keepsAFlagMorphDidNotSet() {
            // Arrange
            MorphFreeze.State notMorphs = new MorphFreeze.State(1L, false);

            // Act
            boolean clearsFree = MorphFreeze.clearsNoAi(notMorphs, false);
            boolean clearsHeld = MorphFreeze.clearsNoAi(notMorphs, true);

            // Assert
            assertThat(clearsFree).isFalse();
            assertThat(clearsHeld).isFalse();
        }
    }
}
