package io.github.willrieske.spellcraft.inventing.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Unit tests for {@link ButtonIds}. Inventing spec §10.1. */
class ButtonIdsTest {
    /** Tests of {@link ButtonIds#decode(int)}. */
    @Nested
    class Decode {
        /**
         * When an id names an action this build does not know, or is negative, decode should give nothing.
         *
         * <p>Method under test: {@link ButtonIds#decode(int)}
         */
        @ParameterizedTest
        @ValueSource(ints = {0, -1, 99 << 16, Integer.MIN_VALUE})
        void givesNothingForAnUnknownAction(int id) {
            assertThat(ButtonIds.decode(id)).isEmpty();
        }

        /**
         * When an id was made by encode, decode should give back the action and the argument.
         *
         * <p>Method under test: {@link ButtonIds#decode(int)}
         */
        @Test
        void readsWhatEncodeWrote() {
            assertThat(ButtonIds.decode(ButtonIds.encode(ButtonIds.Action.STEP_UP, 3)))
                    .contains(new ButtonIds.Click(ButtonIds.Action.STEP_UP, 3));
        }
    }

    /** Tests of {@link ButtonIds#encode(ButtonIds.Action, int)}. */
    @Nested
    class Encode {
        /**
         * When the argument is negative or does not fit in 16 bits, encode should throw.
         *
         * <p>Method under test: {@link ButtonIds#encode(ButtonIds.Action, int)}
         */
        @ParameterizedTest
        @ValueSource(ints = {-1, 65536})
        void refusesAnArgumentThatDoesNotFit(int argument) {
            assertThatThrownBy(() -> ButtonIds.encode(ButtonIds.Action.STEP_UP, argument))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }
}
