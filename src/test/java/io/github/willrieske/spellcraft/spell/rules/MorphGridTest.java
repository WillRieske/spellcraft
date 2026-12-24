package io.github.willrieske.spellcraft.spell.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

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

    /** Tests for {@link MorphGrid#dollScale}. */
    @Nested
    class DollScale {
        /**
         * When a mob is fitted into a box, should 0.9 of the smaller of the two ratios decide the scale, held to 60.
         *
         * <p>Method under test: {@link MorphGrid#dollScale}
         */
        @ParameterizedTest(name = "{0}x{1} in {2}x{3} gives {4}")
        @CsvSource({"0.6, 1.8, 49, 70, 35", "16, 8, 49, 70, 2.75625", "0.4, 0.3, 49, 70, 60", "1, 1, 60, 30, 27"})
        void nineTenthsOfTheSmallerRatioUpToSixty(
                float width, float height, int boxWidth, int boxHeight, float expected) {
            // Arrange & Act & Assert
            assertThat(MorphGrid.dollScale(width, height, boxWidth, boxHeight)).isCloseTo(expected, within(1.0e-4F));
        }

        /**
         * When a side is zero, negative or not finite, should the scale be refused.
         *
         * <p>Method under test: {@link MorphGrid#dollScale}
         */
        @Test
        void refusesSidesThatAreNotPositive() {
            // Act & Assert
            assertThatThrownBy(() -> MorphGrid.dollScale(0.0F, 1.0F, 49, 70))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> MorphGrid.dollScale(1.0F, 0.0F, 49, 70))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> MorphGrid.dollScale(1.0F, Float.NaN, 49, 70))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> MorphGrid.dollScale(Float.POSITIVE_INFINITY, 1.0F, 49, 70))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        /**
         * When a box side is zero or negative, should the scale be refused.
         *
         * <p>Method under test: {@link MorphGrid#dollScale}
         */
        @Test
        void refusesBoxSidesThatAreNotPositive() {
            // Act & Assert
            assertThatThrownBy(() -> MorphGrid.dollScale(1.0F, 1.0F, 0, 70))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> MorphGrid.dollScale(1.0F, 1.0F, 49, 0))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> MorphGrid.dollScale(1.0F, 1.0F, -49, 70))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> MorphGrid.dollScale(1.0F, 1.0F, 49, -70))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    /** Tests for {@link MorphGrid#dragonYaw}. */
    @Nested
    class DragonYaw {
        /**
         * When the mouse is straight in front of the doll, should the yaw be 0, which faces the viewer.
         *
         * <p>Method under test: {@link MorphGrid#dragonYaw}
         *
         * <p>Morph Part 4 spec §7.
         */
        @Test
        void isZeroWhenTheMouseIsAtTheMiddle() {
            // Arrange & Act & Assert
            assertThat(MorphGrid.dragonYaw(50.0F, 50.0F)).isZero();
        }

        /**
         * When the mouse is a known distance from the middle, should the yaw be vanilla's {@code atan(d * 0.025) * 20}
         * degrees, positive to the mouse's left (as the living state's {@code yRot} is).
         *
         * <p>Method under test: {@link MorphGrid#dragonYaw}
         *
         * <p>Morph Part 4 spec §7.
         */
        @Test
        void followsVanillasAngleOfTheMouse() {
            // Arrange: 40 pixels left of the middle; atan(1.0) = pi / 4, so 20 * pi / 4 degrees
            float expected = (float) (Math.PI / 4.0 * 20.0);

            // Act & Assert
            assertThat(MorphGrid.dragonYaw(100.0F, 60.0F)).isCloseTo(expected, within(1.0e-4F));
            assertThat(MorphGrid.dragonYaw(60.0F, 100.0F)).isCloseTo(-expected, within(1.0e-4F));
        }

        /**
         * When the mouse is very far away, should the yaw stay below a quarter of the way to a side turn: a living
         * doll never turns more than 31.4 degrees either.
         *
         * <p>Method under test: {@link MorphGrid#dragonYaw}
         *
         * <p>Morph Part 4 spec §7.
         */
        @Test
        void neverTurnsPastThirtyOneDegrees() {
            // Arrange & Act & Assert
            assertThat(MorphGrid.dragonYaw(0.0F, 1.0e9F)).isBetween(-31.5F, -31.0F);
            assertThat(MorphGrid.dragonYaw(1.0e9F, 0.0F)).isBetween(31.0F, 31.5F);
        }
    }

    /** Tests for {@link MorphGrid#dollMeasuredScale}. */
    @Nested
    class DollMeasuredScale {
        /**
         * When the measured model is taller than it is wide, should the height decide, inside the smaller side of the
         * box less one pixel on each side.
         *
         * <p>Method under test: {@link MorphGrid#dollMeasuredScale}
         *
         * <p>Morph Part 4 spec §7.
         */
        @Test
        void fitsTheHeightIntoTheSmallerSide() {
            // Arrange: radius 0.3 (width 0.6), 2 blocks tall, box 49 x 70: room is 47 pixels

            // Act & Assert
            assertThat(MorphGrid.dollMeasuredScale(0.3F, 0.0F, 2.0F, 49, 70)).isCloseTo(23.5F, within(1.0e-4F));
        }

        /**
         * When wings reach far from the axis, should the width decide, so the turned model stays inside the box (the
         * box's own width and height would not tell).
         *
         * <p>Method under test: {@link MorphGrid#dollMeasuredScale}
         *
         * <p>Morph Part 4 spec §7.
         */
        @Test
        void fitsAWideModelByItsReach() {
            // Arrange: radius 2 (4 blocks across), 0.5 tall, box 70 x 49: room is 47 pixels

            // Act & Assert
            assertThat(MorphGrid.dollMeasuredScale(2.0F, 0.0F, 0.5F, 70, 49)).isCloseTo(11.75F, within(1.0e-4F));
        }

        /**
         * When the model is tiny, should the scale be held to 60 as vanilla's own sizes are.
         *
         * <p>Method under test: {@link MorphGrid#dollMeasuredScale}
         *
         * <p>Morph Part 4 spec §7.
         */
        @Test
        void holdsTheScaleToSixty() {
            // Arrange & Act & Assert
            assertThat(MorphGrid.dollMeasuredScale(0.1F, 0.0F, 0.2F, 49, 70)).isEqualTo(60.0F);
        }

        /**
         * When nothing sensible was measured, should the fit refuse it rather than draw at a made-up size.
         *
         * <p>Method under test: {@link MorphGrid#dollMeasuredScale}
         *
         * <p>Morph Part 4 spec §7.
         */
        @Test
        void refusesWhatTurnedFitRefuses() {
            // Act & Assert
            assertThatThrownBy(() -> MorphGrid.dollMeasuredScale(0.0F, 0.0F, 0.0F, 49, 70))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> MorphGrid.dollMeasuredScale(0.3F, 0.0F, 2.0F, 2, 70))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    /** Tests for {@link MorphGrid#dollOffsetY}. */
    @Nested
    class DollOffsetY {
        /**
         * When a model's middle is above the box's middle (a dragon's wings and head over a low box), should the
         * offset be positive by the difference, so that vanilla's {@code boxHeight / 2 + offsetY} is the model's middle.
         *
         * <p>Method under test: {@link MorphGrid#dollOffsetY}
         *
         * <p>Morph Part 4 spec §7.
         */
        @Test
        void putsTheModelsMiddleWhereVanillaCentersTheBox() {
            // Arrange: model from -1 to 5 (middle 2), box 3 high (middle 1.5)

            // Act
            float offset = MorphGrid.dollOffsetY(-1.0F, 5.0F, 3.0F);

            // Assert
            assertThat(offset).isCloseTo(0.5F, within(1.0e-6F));
            assertThat(3.0F / 2.0F + offset).isCloseTo(2.0F, within(1.0e-6F));
        }

        /**
         * When a model's middle is below the box's middle (a ghast's tentacles hang under its box), should the offset
         * be negative.
         *
         * <p>Method under test: {@link MorphGrid#dollOffsetY}
         *
         * <p>Morph Part 4 spec §7.
         */
        @Test
        void isNegativeForAModelThatHangsLow() {
            // Arrange & Act & Assert: model from -2 to 2.5 (middle 0.25), box 4 high (middle 2)
            assertThat(MorphGrid.dollOffsetY(-2.0F, 2.5F, 4.0F)).isCloseTo(-1.75F, within(1.0e-6F));
        }
    }

    /** Tests for {@link MorphGrid#dollBoxScale}. */
    @Nested
    class DollBoxScale {
        /**
         * When the mob reports a box, should the scale be {@link MorphGrid#dollScale}'s.
         *
         * <p>Method under test: {@link MorphGrid#dollBoxScale}
         *
         * <p>Morph Part 4 spec §7.
         */
        @Test
        void isTheBoxScaleForARealBox() {
            // Arrange & Act & Assert
            assertThat(MorphGrid.dollBoxScale(0.6F, 1.8F, 49, 70)).isCloseTo(35.0F, within(1.0e-4F));
        }

        /**
         * When a side of the box is zero, negative or not a number, should that side be read as 1, not refused.
         *
         * <p>Method under test: {@link MorphGrid#dollBoxScale}
         *
         * <p>Morph Part 4 spec §7.
         */
        @Test
        void readsAnEmptySideAsOne() {
            // Arrange: 1 x 1 in 49 x 70 gives 0.9 * 49
            float expected = MorphGrid.dollScale(1.0F, 1.0F, 49, 70);

            // Act & Assert
            assertThat(MorphGrid.dollBoxScale(0.0F, 1.0F, 49, 70)).isEqualTo(expected);
            assertThat(MorphGrid.dollBoxScale(1.0F, -2.0F, 49, 70)).isEqualTo(expected);
            assertThat(MorphGrid.dollBoxScale(Float.NaN, Float.NaN, 49, 70)).isEqualTo(expected);
            assertThat(MorphGrid.dollBoxScale(0.0F, 0.0F, 49, 70)).isEqualTo(expected);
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
         * When the click found no square (-1), should it not ask, even if the square would be owned (true).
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

    /** Tests for {@link MorphGrid#turnedFit}. */
    @Nested
    class TurnedFit {
        /**
         * When a mob is wider than it is tall, should the width decide the scale: twice the radius fills the box less
         * the one-pixel margin on each side.
         *
         * <p>Method under test: {@link MorphGrid#turnedFit}
         */
        @Test
        void aWideMobIsFitByItsWidth() {
            // Arrange & Act
            MorphGrid.TurnedFit fit = MorphGrid.turnedFit(2.0F, 0.0F, 1.0F, 72);

            // Assert
            assertThat(fit.scale()).isCloseTo(70.0F / 4.0F, within(1e-4F));
        }

        /**
         * When a mob is taller than it is wide, should the height decide the scale.
         *
         * <p>Method under test: {@link MorphGrid#turnedFit}
         */
        @Test
        void aTallMobIsFitByItsHeight() {
            // Arrange & Act
            MorphGrid.TurnedFit fit = MorphGrid.turnedFit(0.3F, 0.0F, 1.95F, 72);

            // Assert
            assertThat(fit.scale()).isCloseTo(70.0F / 1.95F, within(1e-4F));
        }

        /**
         * When a mob hangs below its feet (a ghast's tentacles) or floats above them, should the middle of the range
         * be centered, not half the bounding box.
         *
         * <p>Method under test: {@link MorphGrid#turnedFit}
         */
        @Test
        void aMobBelowItsFeetIsCenteredOnItsRange() {
            // Arrange & Act
            MorphGrid.TurnedFit fit = MorphGrid.turnedFit(2.0F, -1.0F, 3.0F, 72);

            // Assert
            assertThat(fit.centerY()).isCloseTo(1.0F, within(1e-6F));
            assertThat(fit.scale()).isCloseTo(70.0F / 4.0F, within(1e-4F));
        }

        /**
         * When a flat mob has no height, should the width alone decide and the middle be its one height.
         *
         * <p>Method under test: {@link MorphGrid#turnedFit}
         */
        @Test
        void aFlatMobIsFitByItsWidth() {
            // Arrange & Act
            MorphGrid.TurnedFit fit = MorphGrid.turnedFit(1.0F, 0.5F, 0.5F, 72);

            // Assert
            assertThat(fit.scale()).isCloseTo(35.0F, within(1e-4F));
            assertThat(fit.centerY()).isCloseTo(0.5F, within(1e-6F));
        }

        /**
         * When a mob has no width (a column), should the height alone decide.
         *
         * <p>Method under test: {@link MorphGrid#turnedFit}
         */
        @Test
        void aColumnIsFitByItsHeight() {
            // Arrange & Act
            MorphGrid.TurnedFit fit = MorphGrid.turnedFit(0.0F, 0.0F, 2.0F, 72);

            // Assert
            assertThat(fit.scale()).isCloseTo(35.0F, within(1e-4F));
        }

        /** The extents {@link MorphGrid#turnedFit} refuses, with the box each is asked with. */
        static Stream<Arguments> badExtents() {
            return Stream.of(
                    Arguments.of(0.0F, 1.0F, 1.0F, 72),
                    Arguments.of(-1.0F, 0.0F, 1.0F, 72),
                    Arguments.of(1.0F, 2.0F, 1.0F, 72),
                    Arguments.of(Float.NaN, 0.0F, 1.0F, 72),
                    Arguments.of(1.0F, 0.0F, Float.POSITIVE_INFINITY, 72),
                    Arguments.of(1.0F, Float.NEGATIVE_INFINITY, 1.0F, 72),
                    Arguments.of(1.0F, 0.0F, 1.0F, 2));
        }

        /**
         * When a mob's extents are all zero, negative, reversed, NaN or infinite, or the box leaves no room for the
         * margin, should the call be refused.
         *
         * <p>Method under test: {@link MorphGrid#turnedFit}
         */
        @ParameterizedTest
        @MethodSource("badExtents")
        void badExtentsAreRefused(float radius, float lowest, float highest, int box) {
            // Arrange, Act & Assert
            assertThatThrownBy(() -> MorphGrid.turnedFit(radius, lowest, highest, box))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }
}
