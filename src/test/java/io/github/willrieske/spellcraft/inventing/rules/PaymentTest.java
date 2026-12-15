package io.github.willrieske.spellcraft.inventing.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Unit tests for {@link Payment}. Inventing spec §7.4. */
class PaymentTest {
    /** Tests for {@link Payment#plan(long, long, long)}. */
    @Nested
    class Plan {
        /**
         * When owed, loose or blocks is negative, plan should throw instead of planning a payment.
         *
         * <p>Method under test: {@link Payment#plan(long, long, long)}
         */
        @ParameterizedTest(name = "[{index}] owed {0}, loose {1}, blocks {2}")
        @CsvSource({"-1, 5, 5", "5, -1, 5", "5, 5, -1"})
        void refusesANegativeArgument(long owed, long loose, long blocks) {
            assertThatThrownBy(() -> Payment.plan(owed, loose, blocks)).isInstanceOf(IllegalArgumentException.class);
        }

        /**
         * When loose items cover what is owed, plan should take only loose items.
         *
         * <p>Method under test: {@link Payment#plan(long, long, long)}
         */
        @Test
        void takesLooseItemsOnlyWhenTheyCover() {
            assertThat(Payment.plan(5, 7, 3)).contains(new Payment.Take(5, 0, 0));
        }

        /**
         * When there are no loose items and 5 is owed, plan should take one block and give 4 back.
         *
         * <p>Method under test: {@link Payment#plan(long, long, long)}
         */
        @Test
        void takesOneBlockAndGivesChange() {
            assertThat(Payment.plan(5, 0, 2)).contains(new Payment.Take(0, 1, 4));
        }

        /**
         * When loose items cover part, plan should take them all and blocks for the rest.
         *
         * <p>Method under test: {@link Payment#plan(long, long, long)}
         */
        @Test
        void takesLooseFirstThenBlocks() {
            assertThat(Payment.plan(20, 3, 5)).contains(new Payment.Take(3, 2, 1));
        }

        /**
         * When the amount owed is exactly what the player has, plan should take everything with no change.
         *
         * <p>Method under test: {@link Payment#plan(long, long, long)}
         */
        @Test
        void takesEverythingWhenExact() {
            assertThat(Payment.plan(21, 3, 2)).contains(new Payment.Take(3, 2, 0));
        }

        /**
         * When the player is short by one, plan should find no way to pay.
         *
         * <p>Method under test: {@link Payment#plan(long, long, long)}
         */
        @Test
        void isEmptyWhenShortByOne() {
            assertThat(Payment.plan(22, 3, 2)).isEmpty();
        }

        /**
         * When nothing is owed, plan should take nothing.
         *
         * <p>Method under test: {@link Payment#plan(long, long, long)}
         */
        @Test
        void takesNothingWhenNothingIsOwed() {
            assertThat(Payment.plan(0, 3, 2)).contains(new Payment.Take(0, 0, 0));
        }

        /**
         * When the amount owed is the largest 64-bit value, or within a block of it, with no loose items to take
         * first, plan should find no way to pay and not overflow.
         *
         * <p>Method under test: {@link Payment#plan(long, long, long)}
         */
        @Test
        void isEmptyForAPriceTooLargeToPay() {
            // Arrange
            long inTheWindowOfOverflow = Long.MAX_VALUE - 4;

            // Act & Assert
            assertThat(Payment.plan(Long.MAX_VALUE, 0, 2304)).isEmpty();
            assertThat(Payment.plan(inTheWindowOfOverflow, 0, 2304)).isEmpty();
            assertThat(Payment.plan(Long.MAX_VALUE, 2304, 2304)).isEmpty();
        }

        /**
         * When what is owed is the largest price that still fits, plan should pay it in blocks and not refuse it.
         *
         * <p>Method under test: {@link Payment#plan(long, long, long)}
         */
        @Test
        void paysTheLargestPriceThatFits() {
            // Arrange
            long owed = Long.MAX_VALUE - Payment.BLOCK;

            // Act
            var plan = Payment.plan(owed, 0, Long.MAX_VALUE);

            // Assert (the block count is (Long.MAX_VALUE - 1) / 9)
            assertThat(plan).contains(new Payment.Take(0, 1024819115206086200L, 2));
        }
    }
}
