package io.github.willrieske.spellcraft.spell.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Morph spec §4.2, §4.3, §4.4, §4.6, §4.8, §4.9, §4.10. */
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

    /** Tests for {@link MorphGrid#squareIndex}. */
    @Nested
    class SquareIndex {
        /**
         * When the cell is the top-left one of the first page, should it be Yourself (0).
         *
         * <p>Method under test: {@link MorphGrid#squareIndex}
         */
        @Test
        void theTopLeftCellIsYourself() {
            // Arrange & Act
            int index = MorphGrid.squareIndex(0, 0, 0, 20);

            // Assert
            assertThat(index).isZero();
        }

        /**
         * When the grid is scrolled down two rows, should a cell's index count the hidden rows.
         *
         * <p>Method under test: {@link MorphGrid#squareIndex}
         */
        @Test
        void scrolledRowsCountTowardTheIndex() {
            // Arrange & Act
            int index = MorphGrid.squareIndex(3, 1, 2, 100);

            // Assert
            assertThat(index).isEqualTo(3 * MorphGrid.COLUMNS + 3);
        }

        /**
         * When the cell holds the last square (index equal to the count), should it be found, and the next cell not.
         *
         * <p>Method under test: {@link MorphGrid#squareIndex}
         */
        @Test
        void theLastSquareIsFoundAndTheNextCellIsNot() {
            // Arrange: Yourself plus 11 squares fills row 0 and ends row 1 at column 2
            int count = 11;

            // Act & Assert
            assertThat(MorphGrid.squareIndex(2, 1, 0, count)).isEqualTo(11);
            assertThat(MorphGrid.squareIndex(3, 1, 0, count)).isEqualTo(-1);
        }

        /**
         * When the cell is the last column or row shown, should it be inside; one past either, outside.
         *
         * <p>Method under test: {@link MorphGrid#squareIndex}
         */
        @Test
        void cellsOutsideTheNineByFiveWindowAreNotSquares() {
            // Arrange
            int count = 500;

            // Act & Assert
            assertThat(MorphGrid.squareIndex(MorphGrid.COLUMNS - 1, MorphGrid.VISIBLE_ROWS - 1, 0, count))
                    .isEqualTo(MorphGrid.VISIBLE_ROWS * MorphGrid.COLUMNS - 1);
            assertThat(MorphGrid.squareIndex(MorphGrid.COLUMNS, 0, 0, count)).isEqualTo(-1);
            assertThat(MorphGrid.squareIndex(0, MorphGrid.VISIBLE_ROWS, 0, count))
                    .isEqualTo(-1);
            assertThat(MorphGrid.squareIndex(-1, 0, 0, count)).isEqualTo(-1);
            assertThat(MorphGrid.squareIndex(0, -1, 0, count)).isEqualTo(-1);
        }
    }

    /** Tests for {@link MorphGrid#squareAt}. */
    @Nested
    class SquareAt {
        /**
         * When a point is inside a square (anywhere from its first to its last pixel), should that square be found.
         *
         * <p>Method under test: {@link MorphGrid#squareAt}
         */
        @Test
        void aPointInsideASquareFindsIt() {
            // Arrange & Act
            int first = MorphGrid.squareAt(18.0, 0.0, 18, 0, 100);
            int last = MorphGrid.squareAt(35.9, 17.9, 18, 0, 100);

            // Assert
            assertThat(first).isEqualTo(1);
            assertThat(last).isEqualTo(1);
        }

        /**
         * When a point is left of or above the grid by less than a square, should no square be found (not Yourself).
         *
         * <p>Method under test: {@link MorphGrid#squareAt}
         */
        @Test
        void aPointJustLeftOfOrAboveTheGridFindsNothing() {
            // Arrange & Act
            int left = MorphGrid.squareAt(-0.5, 5.0, 18, 0, 100);
            int above = MorphGrid.squareAt(5.0, -0.5, 18, 0, 100);

            // Assert
            assertThat(left).isEqualTo(-1);
            assertThat(above).isEqualTo(-1);
        }

        /**
         * When a point is on the row after the last visible one, should no square be found.
         *
         * <p>Method under test: {@link MorphGrid#squareAt}
         */
        @Test
        void aPointBelowTheFifthRowFindsNothing() {
            // Arrange & Act
            int index = MorphGrid.squareAt(5.0, 5 * 18.0, 18, 0, 100);

            // Assert
            assertThat(index).isEqualTo(-1);
        }
    }

    /** Tests for {@link MorphGrid#shapeSquare}. */
    @Nested
    class ShapeSquare {
        /**
         * When the player is in no shell, should the current shape be Yourself, square 0.
         *
         * <p>Method under test: {@link MorphGrid#shapeSquare}
         */
        @Test
        void noShellIsYourself() {
            // Arrange & Act
            int square = MorphGrid.shapeSquare(List.of(CAVE, WOLF), null);

            // Assert
            assertThat(square).isEqualTo(0);
        }

        /**
         * When the shell's kind is among the squares, should its square be its index plus one.
         *
         * <p>Method under test: {@link MorphGrid#shapeSquare}
         */
        @Test
        void aKindInTheSquaresIsItsIndexPlusOne() {
            // Arrange & Act
            int first = MorphGrid.shapeSquare(List.of(CAVE, WOLF), "minecraft:cave_spider");
            int second = MorphGrid.shapeSquare(List.of(CAVE, WOLF), "minecraft:wolf");

            // Assert
            assertThat(first).isEqualTo(1);
            assertThat(second).isEqualTo(2);
        }

        /**
         * When the search filtered the shell's kind out, should the answer be -1, so nothing is outlined.
         *
         * <p>Method under test: {@link MorphGrid#shapeSquare}
         */
        @Test
        void aFilteredOutKindIsMinusOne() {
            // Arrange & Act
            int square = MorphGrid.shapeSquare(List.of(CAVE), "minecraft:wolf");

            // Assert
            assertThat(square).isEqualTo(-1);
        }
    }

    /** Tests for {@link MorphGrid#asksToMorph}. */
    @Nested
    class AsksToMorph {
        /**
         * When the square is Yourself and the player is in a shape, should a click ask.
         *
         * <p>Method under test: {@link MorphGrid#asksToMorph}
         */
        @Test
        void yourselfAsksWhenInAShape() {
            // Arrange & Act
            boolean asks = MorphGrid.asksToMorph(0, 3, true);

            // Assert
            assertThat(asks).isTrue();
        }

        /**
         * When the square is the shape the player is in, should a click not ask.
         *
         * <p>Method under test: {@link MorphGrid#asksToMorph}
         */
        @Test
        void theCurrentShapeDoesNotAsk() {
            // Arrange & Act
            boolean asksYourself = MorphGrid.asksToMorph(0, 0, true);
            boolean asksKind = MorphGrid.asksToMorph(3, 3, true);

            // Assert
            assertThat(asksYourself).isFalse();
            assertThat(asksKind).isFalse();
        }

        /**
         * When the square is a dark one the player does not own, should a click not ask.
         *
         * <p>Method under test: {@link MorphGrid#asksToMorph}
         */
        @Test
        void anUnownedSquareDoesNotAsk() {
            // Arrange & Act
            boolean asks = MorphGrid.asksToMorph(2, 0, false);

            // Assert
            assertThat(asks).isFalse();
        }

        /**
         * When the click found no square (-1), should it not ask, even if the current shape is also -1 or owned is
         * true.
         *
         * <p>Method under test: {@link MorphGrid#asksToMorph}
         */
        @Test
        void noSquareDoesNotAsk() {
            // Arrange & Act
            boolean asks = MorphGrid.asksToMorph(-1, 0, true);

            // Assert
            assertThat(asks).isFalse();
        }

        /**
         * When the search filtered the current shape out (-1), should an owned square still ask.
         *
         * <p>Method under test: {@link MorphGrid#asksToMorph}
         */
        @Test
        void anOwnedSquareAsksWhenTheShapeIsFilteredOut() {
            // Arrange & Act
            boolean asks = MorphGrid.asksToMorph(2, -1, true);

            // Assert
            assertThat(asks).isTrue();
        }
    }

    /** Tests for {@link MorphGrid#turnedScale}. */
    @Nested
    class TurnedScale {
        /**
         * When a mob is a long, low quadruped (a wolf), should the scale leave room for its length: smaller than the
         * grid's fit, and the farthest corner of its footprint inside the box.
         *
         * <p>Method under test: {@link MorphGrid#turnedScale}
         */
        @Test
        void aWolfLeavesRoomForItsLength() {
            // Arrange & Act
            float scale = MorphGrid.turnedScale(0.6F, 0.85F, 72);

            // Assert: length min(1.275, 1.2) = 1.2, across sqrt(0.36 + 1.44)
            assertThat(scale).isCloseTo(72 / (float) Math.sqrt(0.36 + 1.2 * 1.2), within(0.001F));
            assertThat(scale).isLessThan(MorphGrid.fitScale(0.6F, 0.85F, 72));
        }

        /**
         * When a mob is tall and thin (a zombie), should its height decide, exactly as in the grid, so it does not
         * shrink for a length it does not have.
         *
         * <p>Method under test: {@link MorphGrid#turnedScale}
         */
        @Test
        void aTallMobKeepsTheGridFit() {
            // Arrange & Act
            float scale = MorphGrid.turnedScale(0.6F, 1.95F, 72);

            // Assert
            assertThat(scale).isEqualTo(MorphGrid.fitScale(0.6F, 1.95F, 72));
        }

        /**
         * When a mob is wide and low (a turtle), should its length be at least its width, so the scale is not larger
         * than the width alone allows.
         *
         * <p>Method under test: {@link MorphGrid#turnedScale}
         */
        @Test
        void aLowWideMobIsAtLeastAsLongAsItIsWide() {
            // Arrange & Act
            float scale = MorphGrid.turnedScale(1.2F, 0.4F, 72);

            // Assert: length 1.2 (0.6 is below the width), across sqrt(2 * 1.44)
            assertThat(scale).isCloseTo(72 / (float) Math.sqrt(2 * 1.44), within(0.001F));
        }

        /**
         * When a mob is very tall compared with its width, should the length stop at twice the width.
         *
         * <p>Method under test: {@link MorphGrid#turnedScale}
         */
        @Test
        void theLengthStopsAtTwiceTheWidth() {
            // Arrange & Act
            float scale = MorphGrid.turnedScale(1.0F, 1.9F, 72);

            // Assert: 1.5 * 1.9 = 2.85 is capped at 2.0; across sqrt(1 + 4) = 2.236 beats the height 1.9
            assertThat(scale).isCloseTo(72 / (float) Math.sqrt(5), within(0.001F));
        }

        /**
         * When a mob is as large as the ender dragon (16 by 8), should the footprint's corner, about 22.6 blocks,
         * decide.
         *
         * <p>Method under test: {@link MorphGrid#turnedScale}
         */
        @Test
        void theDragonFitsItsFootprintCorner() {
            // Arrange & Act
            float scale = MorphGrid.turnedScale(16.0F, 8.0F, 72);

            // Assert: length max(16, min(12, 32)) = 16; across sqrt(256 + 256)
            assertThat(scale).isCloseTo(72 / (float) Math.sqrt(512), within(0.001F));
        }

        /**
         * When a side is zero, negative, NaN or infinite, should the call be refused.
         *
         * <p>Method under test: {@link MorphGrid#turnedScale}
         */
        @Test
        void badSidesAreRefused() {
            // Arrange, Act & Assert
            assertThatThrownBy(() -> MorphGrid.turnedScale(0.0F, 1.0F, 72))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> MorphGrid.turnedScale(1.0F, 0.0F, 72))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> MorphGrid.turnedScale(1.0F, -1.0F, 72))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> MorphGrid.turnedScale(Float.NaN, 1.0F, 72))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> MorphGrid.turnedScale(1.0F, Float.POSITIVE_INFINITY, 72))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }
}
