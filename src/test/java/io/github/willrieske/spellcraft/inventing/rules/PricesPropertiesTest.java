package io.github.willrieske.spellcraft.inventing.rules;

import static org.assertj.core.api.Assertions.assertThat;

import net.jqwik.api.ForAll;
import net.jqwik.api.Group;
import net.jqwik.api.Property;
import net.jqwik.api.constraints.IntRange;

/** Properties of {@link Prices}: a price never falls as its input rises and is never negative. Spec §7.1. */
class PricesPropertiesTest {
    /** Properties of {@link Prices#emeralds(int)}. */
    // jqwik refuses static @Group classes ("@Group classes must not be static"), so ClassCanBeStatic cannot apply.
    @Group
    @SuppressWarnings("ClassCanBeStatic")
    class Emeralds {
        /**
         * For any step count, one more step should never cost less in all, and the price should never be negative.
         *
         * <p>Method under test: {@link Prices#emeralds(int)}
         */
        @Property
        void neverFallsAndIsNeverNegative(@ForAll @IntRange(min = 0, max = 1_000_000) int steps) {
            assertThat(Prices.emeralds(steps)).isNotNegative().isLessThanOrEqualTo(Prices.emeralds(steps + 1));
        }
    }

    /** Properties of {@link Prices#netherite(int, int)}. */
    // jqwik refuses static @Group classes ("@Group classes must not be static"), so ClassCanBeStatic cannot apply.
    @Group
    @SuppressWarnings("ClassCanBeStatic")
    class Netherite {
        /**
         * For any start and durability, one more use should never cost less, and the price should never be negative.
         *
         * <p>Method under test: {@link Prices#netherite(int, int)}
         */
        @Property
        void neverFallsAndIsNeverNegative(
                @ForAll @IntRange(min = 1, max = Integer.MAX_VALUE) int start,
                @ForAll @IntRange(min = 1, max = Integer.MAX_VALUE - 1) int durability) {
            assertThat(Prices.netherite(start, durability))
                    .isNotNegative()
                    .isLessThanOrEqualTo(Prices.netherite(start, durability + 1));
        }
    }
}
