package io.github.willrieske.spellcraft.inventing.rules;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import net.jqwik.api.ForAll;
import net.jqwik.api.Group;
import net.jqwik.api.Property;
import net.jqwik.api.constraints.LongRange;

/** Properties of {@link Payment}. Inventing spec §7.4. */
class PaymentPropertiesTest {
    /** Properties of {@link Payment#plan(long, long, long)}. */
    // jqwik refuses static @Group classes ("@Group classes must not be static"), so ClassCanBeStatic cannot apply.
    @Group
    @SuppressWarnings("ClassCanBeStatic")
    class Plan {
        /**
         * For any amount owed and any holdings, a plan should exist exactly when the holdings are worth enough; then
         * the value taken less the change should equal what was owed, nothing more than is held should be taken, the
         * change should be less than one block, and no block should be taken when the loose items cover it.
         *
         * <p>Method under test: {@link Payment#plan(long, long, long)}
         */
        @Property
        void paysExactlyWhatIsOwed(
                @ForAll @LongRange(min = 0, max = 30_000) long owed,
                @ForAll @LongRange(min = 0, max = 2304) long loose,
                @ForAll @LongRange(min = 0, max = 2304) long blocks) {
            // Act
            Optional<Payment.Take> plan = Payment.plan(owed, loose, blocks);

            // Assert
            assertThat(plan.isPresent()).isEqualTo(loose + blocks * Payment.BLOCK >= owed);
            plan.ifPresent(take -> {
                assertThat(take.loose() + take.blocks() * Payment.BLOCK - take.change())
                        .isEqualTo(owed);
                assertThat(take.loose()).isBetween(0L, loose);
                assertThat(take.blocks()).isBetween(0L, blocks);
                assertThat(take.change()).isBetween(0L, Payment.BLOCK - 1);
                if (loose >= owed) {
                    assertThat(take.blocks()).isZero();
                }
            });
        }
    }
}
