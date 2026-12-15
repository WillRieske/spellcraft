package io.github.willrieske.spellcraft.inventing.rules;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Unit tests for {@link Kind}. Inventing spec §1.2, §3.1, §3.3. */
class KindTest {
    /** The numbers of each kind. */
    @Nested
    class Numbers {
        /**
         * When each kind is asked for its numbers, it should give the rows of spec §3.3 in screen order.
         *
         * <p>Method under test: {@link Kind#numbers()}
         */
        @Test
        void areTheRowsOfTheSpec() {
            assertThat(Kind.MELEE.numbers()).containsExactly(InventionNumber.DAMAGE, InventionNumber.ATTACK_SPEED);
            assertThat(Kind.TOOL.numbers()).containsExactly(InventionNumber.DAMAGE, InventionNumber.MINING_SPEED);
            assertThat(Kind.FOOD.numbers()).containsExactly(InventionNumber.HUNGER, InventionNumber.SATURATION);
            assertThat(Kind.THROWN.numbers()).containsExactly(InventionNumber.DAMAGE, InventionNumber.SHOT_SPEED);
            assertThat(Kind.RANGED.numbers()).containsExactly(InventionNumber.DAMAGE, InventionNumber.SHOT_SPEED);
        }
    }

    /** The kinds a step offers. */
    @Nested
    class Available {
        /**
         * When step 1a asks which kinds the screen offers, it should be melee, tool and food only.
         *
         * <p>Method under test: {@link Kind#available()}
         */
        @Test
        void isMeleeToolAndFoodInThisStep() {
            assertThat(Kind.values()).filteredOn(Kind::available).containsExactly(Kind.MELEE, Kind.TOOL, Kind.FOOD);
        }
    }

    /** The lookup by stored name. */
    @Nested
    class ById {
        /**
         * When an id is looked up, byId should find the kind whose id it is and nothing for an unknown one.
         *
         * <p>Method under test: {@link Kind#byId(String)}
         */
        @Test
        void findsAKindByItsLowerCaseId() {
            assertThat(Kind.byId("tool")).contains(Kind.TOOL);
            assertThat(Kind.byId("TOOL")).isEmpty();
            assertThat(Kind.byId("sword")).isEmpty();
        }
    }

    /** The lookup by wire position. */
    @Nested
    class ByIndex {
        /**
         * When a wire index is looked up, byIndex should find the kind at that position and nothing outside the range.
         *
         * <p>Method under test: {@link Kind#byIndex(int)}
         */
        @Test
        void findsAKindByItsPosition() {
            assertThat(Kind.byIndex(0)).contains(Kind.MELEE);
            assertThat(Kind.byIndex(-1)).isEmpty();
            assertThat(Kind.byIndex(5)).isEmpty();
        }
    }
}
