package io.github.willrieske.spellcraft.inventing.rules;

import static org.assertj.core.api.Assertions.assertThat;

import net.jqwik.api.ForAll;
import net.jqwik.api.Group;
import net.jqwik.api.Property;
import net.jqwik.api.constraints.DoubleRange;
import net.jqwik.api.constraints.IntRange;

/** Properties of {@link InventionNumber}'s step rule. Inventing spec §3.3. */
class InventionNumberPropertiesTest {
    // jqwik refuses static @Group classes ("@Group classes must not be static"), so ClassCanBeStatic cannot apply.
    /** Properties of the step rule. */
    @Group
    @SuppressWarnings("ClassCanBeStatic")
    class Value {
        /**
         * For any number, start and step count, one more step should never lower the value.
         *
         * <p>Method under test: {@link InventionNumber#value(double, int)}
         */
        @Property
        void neverFallsAsStepsRise(
                @ForAll InventionNumber number,
                @ForAll @DoubleRange(min = 0.0, max = 20.0) double start,
                @ForAll @IntRange(min = 0, max = 100_000) int steps) {
            assertThat(number.value(start, steps + 1)).isGreaterThanOrEqualTo(number.value(start, steps));
        }

        /**
         * For any number, start at most 10 (the smallest ceiling) and step count, the value should never pass the
         * ceiling.
         *
         * <p>Method under test: {@link InventionNumber#value(double, int)}
         */
        @Property
        void neverPassesTheCeiling(
                @ForAll InventionNumber number,
                @ForAll @DoubleRange(min = 0.0, max = 10.0) double start,
                @ForAll @IntRange(min = 0, max = Integer.MAX_VALUE) int steps) {
            assertThat(number.value(start, steps)).isLessThanOrEqualTo(number.ceiling());
        }
    }
}
