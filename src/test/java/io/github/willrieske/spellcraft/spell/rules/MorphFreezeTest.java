package io.github.willrieske.spellcraft.spell.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Optional;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Morph spec §2.5, §14 (Freeze). */
class MorphFreezeTest {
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
         * When a freeze is asked for zero or fewer ticks, should it be refused with an exception naming the ticks.
         *
         * <p>Method under test: {@link MorphFreeze#freeze}
         */
        @Test
        void refusesTicksBelowOne() {
            assertThatThrownBy(() -> MorphFreeze.freeze(false, Optional.empty(), 0L, 0))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("ticks");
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

    @Nested
    class IsDue {
        /**
         * When the time reaches the end time, should the freeze be due, and not one tick before.
         *
         * <p>Method under test: {@link MorphFreeze#isDue}
         */
        @Test
        void isDueFromTheEndTimeOn() {
            // Arrange
            MorphFreeze.State state = new MorphFreeze.State(300L, true);

            // Act & Assert
            assertThat(MorphFreeze.isDue(state, 299L)).isFalse();
            assertThat(MorphFreeze.isDue(state, 300L)).isTrue();
            assertThat(MorphFreeze.isDue(state, 301L)).isTrue();
        }
    }

    @Nested
    class ClearsNoAi {
        /**
         * When a freeze ends, should the flag be cleared only if Morph set it and nothing else holds it.
         *
         * <p>Method under test: {@link MorphFreeze#clearsNoAi}
         */
        @Test
        void clearsOnlyWhatMorphSetAndNobodyElseHolds() {
            // Arrange
            MorphFreeze.State morphSet = new MorphFreeze.State(1L, true);
            MorphFreeze.State notMorphs = new MorphFreeze.State(1L, false);

            // Act & Assert
            assertThat(MorphFreeze.clearsNoAi(morphSet, false)).isTrue();
            assertThat(MorphFreeze.clearsNoAi(morphSet, true)).isFalse();
            assertThat(MorphFreeze.clearsNoAi(notMorphs, false)).isFalse();
            assertThat(MorphFreeze.clearsNoAi(notMorphs, true)).isFalse();
        }
    }
}
