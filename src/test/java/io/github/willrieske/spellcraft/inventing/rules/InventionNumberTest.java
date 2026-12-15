package io.github.willrieske.spellcraft.inventing.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.data.Offset.offset;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Unit tests for {@link InventionNumber}: the step rule and the ceilings. Inventing spec §3.3. */
class InventionNumberTest {
    /** The step rule. */
    @Nested
    class Value {
        /**
         * When a number is raised by steps, value should add a quarter of the start per step, or the smallest step
         * when that is larger.
         *
         * <p>Method under test: {@link InventionNumber#value(double, int)}
         */
        @ParameterizedTest(name = "[{index}] {0} from {1}, {2} steps -> {3}")
        @CsvSource({
            "DAMAGE, 8, 0, 8",
            "DAMAGE, 8, 1, 10",
            "DAMAGE, 8, 3, 14",
            "DAMAGE, 1, 1, 2",
            "DAMAGE, 1, 3, 4",
            "ATTACK_SPEED, 1.6, 1, 2.0",
            "ATTACK_SPEED, 0.2, 2, 0.4",
            "MINING_SPEED, 1, 4, 2",
            "HUNGER, 4, 2, 6",
            "SATURATION, 1, 1, 1.5",
            "SHOT_SPEED, 2.5, 2, 3.75"
        })
        void addsAQuarterOrTheSmallestStep(InventionNumber number, double start, int steps, double expected) {
            assertThat(number.value(start, steps)).isCloseTo(expected, offset(1e-9));
        }

        /**
         * When a step would pass the ceiling, value should land on the ceiling.
         *
         * <p>Method under test: {@link InventionNumber#value(double, int)}
         */
        @ParameterizedTest(name = "[{index}] {0} from {1}, {2} steps -> {3}")
        @CsvSource({
            "DAMAGE, 8, 2000, 2048",
            "ATTACK_SPEED, 4, 100000, 1024",
            "SHOT_SPEED, 2.5, 13, 10",
            "MINING_SPEED, 1, 1000, 100",
            "HUNGER, 4, 20, 20",
            "SATURATION, 1, 100, 20"
        })
        void stopsAtTheCeiling(InventionNumber number, double start, int steps, double expected) {
            assertThat(number.value(start, steps)).isEqualTo(expected);
        }

        /**
         * When a number starts past its ceiling, value should leave it as it is.
         *
         * <p>Method under test: {@link InventionNumber#value(double, int)}
         */
        @ParameterizedTest(name = "[{index}] {0} from {1}, {2} steps -> {3}")
        @CsvSource({"SHOT_SPEED, 12, 3, 12", "SHOT_SPEED, 10, 3, 10"})
        void leavesAStartPastTheCeilingAlone(InventionNumber number, double start, int steps, double expected) {
            assertThat(number.value(start, steps)).isEqualTo(expected);
        }

        /**
         * When the step count is negative, value should throw instead of going below the start.
         *
         * <p>Method under test: {@link InventionNumber#value(double, int)}
         */
        @Test
        void refusesANegativeStepCount() {
            assertThatThrownBy(() -> InventionNumber.DAMAGE.value(8, -1)).isInstanceOf(IllegalArgumentException.class);
        }
    }

    /** The ceiling check. */
    @Nested
    class AtCeiling {
        /**
         * When a number is below, at and past the steps that reach its ceiling, atCeiling should be false, true and
         * true.
         *
         * <p>Method under test: {@link InventionNumber#atCeiling(double, int)}
         */
        @ParameterizedTest(name = "[{index}] hunger from 4, {0} steps -> {1}")
        @CsvSource({"15, false", "16, true", "17, true"})
        void isTrueFromTheStepThatReachesIt(int steps, boolean expected) {
            assertThat(InventionNumber.HUNGER.atCeiling(4, steps)).isEqualTo(expected);
        }
    }

    /** The lookup by wire position. */
    @Nested
    class ByIndex {
        /**
         * When a wire index is looked up, byIndex should find the number at that position and nothing outside the
         * range.
         *
         * <p>Method under test: {@link InventionNumber#byIndex(int)}
         */
        @Test
        void findsANumberByItsPosition() {
            assertThat(InventionNumber.byIndex(0)).contains(InventionNumber.DAMAGE);
            assertThat(InventionNumber.byIndex(-1)).isEmpty();
            assertThat(InventionNumber.byIndex(6)).isEmpty();
        }
    }

    /** The least one step adds. */
    @Nested
    class SmallestStep {
        /**
         * When a number is asked for its smallest step, smallestStep should be the one its constant was made with.
         *
         * <p>Method under test: {@link InventionNumber#smallestStep()}
         */
        @Test
        void isTheOneTheConstantWasMadeWith() {
            assertThat(InventionNumber.DAMAGE.smallestStep()).isEqualTo(1.0);
            assertThat(InventionNumber.ATTACK_SPEED.smallestStep()).isEqualTo(0.1);
        }
    }

    /** The stored name. */
    @Nested
    class Id {
        /**
         * When a number is asked for its stored name, id should be its constant name in lower case.
         *
         * <p>Method under test: {@link InventionNumber#id()}
         */
        @Test
        void isTheConstantNameInLowerCase() {
            assertThat(InventionNumber.DAMAGE.id()).isEqualTo("damage");
            assertThat(InventionNumber.ATTACK_SPEED.id()).isEqualTo("attack_speed");
        }
    }
}
