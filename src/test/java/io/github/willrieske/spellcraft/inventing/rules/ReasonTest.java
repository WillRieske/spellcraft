package io.github.willrieske.spellcraft.inventing.rules;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Unit tests for {@link Reason}: the wire order and the lang keys. Inventing spec §8.1. */
class ReasonTest {
    /** Tests of {@link Reason#byIndex(int)}. */
    @Nested
    class ByIndex {
        /**
         * When the index is 0, byIndex should give NONE.
         *
         * <p>Method under test: {@link Reason#byIndex(int)}
         */
        @Test
        void givesNoneForZero() {
            assertThat(Reason.byIndex(0)).contains(Reason.NONE);
        }

        /**
         * When the index is a reason's ordinal, byIndex should give that reason: the declaration order is the wire
         * order.
         *
         * <p>Method under test: {@link Reason#byIndex(int)}
         *
         * <p>The ordinal is the wire position under test, so EnumOrdinal does not apply.
         */
        @SuppressWarnings("EnumOrdinal")
        @ParameterizedTest
        @EnumSource(Reason.class)
        void givesTheReasonAtItsOrdinal(Reason reason) {
            assertThat(Reason.byIndex(reason.ordinal())).contains(reason);
        }

        /**
         * When the index is negative or past the last reason, byIndex should give nothing.
         *
         * <p>Method under test: {@link Reason#byIndex(int)}
         */
        @Test
        void givesNothingOutsideTheRange() {
            // Arrange
            int past = Reason.values().length;

            // Act & Assert
            assertThat(Reason.byIndex(-1)).isEmpty();
            assertThat(Reason.byIndex(past)).isEmpty();
        }
    }

    /** Tests of {@link Reason#key()}. */
    @Nested
    class Key {
        /**
         * When two reasons are compared, their lang keys should differ.
         *
         * <p>Method under test: {@link Reason#key()}
         */
        @Test
        void isUniquePerReason() {
            assertThat(Arrays.stream(Reason.values()).map(Reason::key)).doesNotHaveDuplicates();
        }

        /**
         * When a reason gives its lang key, the key should start with the inventing message prefix.
         *
         * <p>Method under test: {@link Reason#key()}
         */
        @ParameterizedTest
        @EnumSource(Reason.class)
        void startsWithTheInventingMessagePrefix(Reason reason) {
            assertThat(reason.key()).startsWith("message.spellcraft.inventing.");
        }
    }
}
