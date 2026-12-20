package io.github.willrieske.spellcraft.spell.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Morph spec §4.2, §4.3, §4.4, §4.8, §4.9. */
class MorphGridTest {
    private static final MorphGrid.Kind WOLF = new MorphGrid.Kind("minecraft:wolf", "Wolf", true);
    private static final MorphGrid.Kind COW = new MorphGrid.Kind("minecraft:cow", "Cow", false);
    private static final MorphGrid.Kind WITHER = new MorphGrid.Kind("minecraft:wither", "Wither", true);
    private static final MorphGrid.Kind CAVE = new MorphGrid.Kind("minecraft:cave_spider", "cave Spider", true);

    /** Tests for {@link MorphGrid#squares}. */
    @Nested
    class Squares {
        /**
         * When the query is blank, should every kind be listed A to Z by name, ignoring case, owned or not.
         *
         * <p>Method under test: {@link MorphGrid#squares}
         */
        @Test
        void blankQueryListsEveryKindAToZ() {
            // Arrange & Act
            List<MorphGrid.Kind> squares = MorphGrid.squares(List.of(WOLF, COW, WITHER, CAVE), "  ");

            // Assert
            assertThat(squares).containsExactly(CAVE, COW, WITHER, WOLF);
        }

        /**
         * When two kinds have the same name, should the one with the smaller id come first.
         *
         * <p>Method under test: {@link MorphGrid#squares}
         */
        @Test
        void sameNamesAreOrderedById() {
            // Arrange
            MorphGrid.Kind modded = new MorphGrid.Kind("othermod:wolf", "Wolf", false);

            // Act
            List<MorphGrid.Kind> squares = MorphGrid.squares(List.of(modded, WOLF), "");

            // Assert
            assertThat(squares).containsExactly(WOLF, modded);
        }

        /**
         * When the query is not blank, should only owned kinds whose name holds it (ignoring case and the query's
         * outer spaces) be listed.
         *
         * <p>Method under test: {@link MorphGrid#squares}
         */
        @Test
        void queryKeepsOnlyOwnedKindsWhoseNameHoldsIt() {
            // Arrange & Act
            List<MorphGrid.Kind> squares = MorphGrid.squares(List.of(WOLF, COW, WITHER, CAVE), " W ");

            // Assert
            assertThat(squares).containsExactly(WITHER, WOLF);
        }
    }

    /** Tests for {@link MorphGrid#rows}. */
    @Nested
    class Rows {
        /**
         * When squares are counted, should the rows be the squares over 9, rounded up, and at least 1.
         *
         * <p>Method under test: {@link MorphGrid#rows}
         */
        @Test
        void roundsUpAndIsAtLeastOne() {
            // Arrange & Act & Assert
            assertThat(MorphGrid.rows(0)).isEqualTo(1);
            assertThat(MorphGrid.rows(1)).isEqualTo(1);
            assertThat(MorphGrid.rows(9)).isEqualTo(1);
            assertThat(MorphGrid.rows(10)).isEqualTo(2);
            assertThat(MorphGrid.rows(82)).isEqualTo(10);
        }

        /**
         * When a negative count is given, should it be refused.
         *
         * <p>Method under test: {@link MorphGrid#rows}
         */
        @Test
        void refusesANegativeCount() {
            // Act & Assert
            assertThatThrownBy(() -> MorphGrid.rows(-1)).isInstanceOf(IllegalArgumentException.class);
        }
    }

    /** Tests for {@link MorphGrid#firstRow}. */
    @Nested
    class FirstRow {
        /**
         * When there are 10 rows, should scroll 0 show row 0, scroll 1 show row 5, and scroll 0.5 the nearest row to
         * the middle.
         *
         * <p>Method under test: {@link MorphGrid#firstRow}
         */
        @Test
        void mapsTheScrollOntoTheHiddenRows() {
            // Arrange & Act & Assert
            assertThat(MorphGrid.firstRow(0.0F, 10)).isZero();
            assertThat(MorphGrid.firstRow(1.0F, 10)).isEqualTo(5);
            assertThat(MorphGrid.firstRow(0.5F, 10)).isEqualTo(3);
        }

        /**
         * When all rows fit, or the scroll is out of range, should the first row be 0 or held inside the range.
         *
         * <p>Method under test: {@link MorphGrid#firstRow}
         */
        @Test
        void holdsTheRowInRange() {
            // Arrange & Act & Assert
            assertThat(MorphGrid.firstRow(1.0F, 3)).isZero();
            assertThat(MorphGrid.firstRow(-2.0F, 10)).isZero();
            assertThat(MorphGrid.firstRow(7.0F, 10)).isEqualTo(5);
        }
    }

    /** Tests for {@link MorphGrid#scrollBy}. */
    @Nested
    class ScrollBy {
        /**
         * When the wheel moves one notch down with 10 rows, should the scroll move by one hidden row (1/5), held
         * from 0 to 1; with every row shown it should stay 0.
         *
         * <p>Method under test: {@link MorphGrid#scrollBy}
         */
        @Test
        void movesOneRowPerNotch() {
            // Arrange & Act & Assert
            assertThat(MorphGrid.scrollBy(0.0F, -1.0, 10)).isEqualTo(0.2F);
            assertThat(MorphGrid.scrollBy(0.0F, 1.0, 10)).isZero();
            assertThat(MorphGrid.scrollBy(0.9F, -1.0, 10)).isEqualTo(1.0F);
            assertThat(MorphGrid.scrollBy(0.0F, -1.0, 5)).isZero();
        }
    }

    /** Tests for {@link MorphGrid#fitScale}. */
    @Nested
    class FitScale {
        /**
         * When a mob's box is fitted into a 16-pixel square, should the larger side decide the scale.
         *
         * <p>Method under test: {@link MorphGrid#fitScale}
         */
        @Test
        void theLargerSideDecides() {
            // Arrange & Act & Assert
            assertThat(MorphGrid.fitScale(0.6F, 1.8F, 16)).isEqualTo(16.0F / 1.8F);
            assertThat(MorphGrid.fitScale(16.0F, 8.0F, 16)).isEqualTo(1.0F);
        }

        /**
         * When a side is zero, negative or not finite, should the scale be refused.
         *
         * <p>Method under test: {@link MorphGrid#fitScale}
         */
        @Test
        void refusesSidesThatAreNotPositive() {
            // Act & Assert
            assertThatThrownBy(() -> MorphGrid.fitScale(0.0F, 1.0F, 16)).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> MorphGrid.fitScale(1.0F, 0.0F, 16)).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> MorphGrid.fitScale(1.0F, Float.NaN, 16))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    /** Tests for {@link MorphGrid#hearts}. */
    @Nested
    class Hearts {
        /**
         * When a kind's full health is shown in hearts, should it be half the health, to a half heart, with no ".0".
         *
         * <p>Method under test: {@link MorphGrid#hearts}
         */
        @Test
        void halvesTheHealthToAHalfHeart() {
            // Arrange & Act & Assert
            assertThat(MorphGrid.hearts(8.0)).isEqualTo("4");
            assertThat(MorphGrid.hearts(9.0)).isEqualTo("4.5");
            assertThat(MorphGrid.hearts(1.0)).isEqualTo("0.5");
            assertThat(MorphGrid.hearts(9.9)).isEqualTo("4.5");
            assertThat(MorphGrid.hearts(300.0)).isEqualTo("150");
        }
    }
}
