package io.github.willrieske.spellcraft.inventing.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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
        @ValueSource(ints = {0, -1, 99 << 16, Integer.MIN_VALUE, 4 << 16, 5 << 16, 6 << 16, 7 << 16})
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
         * When an action is encoded with argument 0, the id should be its wire code shifted up 16 bits: the codes
         * are part of the protocol and must not drift.
         *
         * <p>Method under test: {@link ButtonIds#encode(ButtonIds.Action, int)}
         */
        @ParameterizedTest(name = "[{index}] {0} -> code {1}")
        @CsvSource({"SET_KIND, 1", "STEP_UP, 2", "STEP_DOWN, 3", "INVENT, 8", "INVENT_SHIFT, 9"})
        void putsTheWireCodeInTheHighHalf(ButtonIds.Action action, int code) {
            assertThat(ButtonIds.encode(action, 0)).isEqualTo(code << 16);
        }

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
