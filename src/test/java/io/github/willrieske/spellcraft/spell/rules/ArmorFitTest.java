package io.github.willrieske.spellcraft.spell.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import io.github.willrieske.spellcraft.spell.rules.ArmorFit.Box;
import io.github.willrieske.spellcraft.spell.rules.ArmorFit.Piece;
import io.github.willrieske.spellcraft.spell.rules.ArmorFit.Placement;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Morph Part 4 spec D5 (armor fitted to a measured box). */
class ArmorFitTest {
    private static final float TOLERANCE = 1.0e-4F;

    /**
     * Maps the eight corners of the piece's drawn cube through scale, then the turn (when lying), then the shift, and
     * returns the box they span.
     */
    static Box placed(Placement p, Piece piece) {
        Box cube = piece.cube();
        float[] xs = {cube.minX(), cube.maxX()};
        float[] ys = {cube.minY(), cube.maxY()};
        float[] zs = {cube.minZ(), cube.maxZ()};
        float minX = Float.POSITIVE_INFINITY;
        float minY = Float.POSITIVE_INFINITY;
        float minZ = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY;
        float maxY = Float.NEGATIVE_INFINITY;
        float maxZ = Float.NEGATIVE_INFINITY;
        for (float x : xs) {
            for (float y : ys) {
                for (float z : zs) {
                    float sx = x * p.scaleX();
                    float sy = y * p.scaleY();
                    float sz = z * p.scaleZ();
                    float tx = sx;
                    float ty = p.lying() ? -sz : sy;
                    float tz = p.lying() ? sy : sz;
                    tx += p.shiftX();
                    ty += p.shiftY();
                    tz += p.shiftZ();
                    minX = Math.min(minX, tx);
                    maxX = Math.max(maxX, tx);
                    minY = Math.min(minY, ty);
                    maxY = Math.max(maxY, ty);
                    minZ = Math.min(minZ, tz);
                    maxZ = Math.max(maxZ, tz);
                }
            }
        }
        return new Box(minX, minY, minZ, maxX, maxY, maxZ);
    }

    @Nested
    class Fit {
        /**
         * When a piece is fitted to a standing part, fit should scale the piece's cube to the part grown by the
         * piece's padding and shift it to that center.
         *
         * <p>Method under test: {@link ArmorFit#fit(Box, Piece, float, boolean)}
         */
        @Test
        void aPlayersHeadTakesAHelmet() {
            // Arrange
            Box head = new Box(-4, -8, -4, 4, 0, 4);
            // Act
            Placement p = ArmorFit.fit(head, Piece.HELMET, 1.0F, true);
            // Assert
            assertThat(p.lying()).isFalse();
            assertThat(p.scaleX()).isCloseTo(0.95F, within(TOLERANCE));
            assertThat(p.scaleY()).isCloseTo(0.95F, within(TOLERANCE));
            assertThat(p.scaleZ()).isCloseTo(0.95F, within(TOLERANCE));
            assertThat(p.shiftX()).isCloseTo(0.0F, within(TOLERANCE));
            assertThat(p.shiftY()).isCloseTo(-0.2F, within(TOLERANCE));
            assertThat(p.shiftZ()).isCloseTo(0.0F, within(TOLERANCE));
        }

        /**
         * When a chestplate is fitted to a player's whole body, fit should not lay it down and should stretch each
         * axis to the body grown by 0.5.
         *
         * <p>Method under test: {@link ArmorFit#fit(Box, Piece, float, boolean)}
         */
        @Test
        void aPlayersBodyTakesAChestplate() {
            // Arrange
            Box body = new Box(-4, 0, -2, 4, 12, 2);
            // Act
            Placement p = ArmorFit.fit(body, Piece.CHESTPLATE, 1.0F, true);
            // Assert
            assertThat(p.lying()).isFalse();
            assertThat(p.scaleX()).isCloseTo(0.9F, within(TOLERANCE));
            assertThat(p.scaleY()).isCloseTo(13.0F / 14.0F, within(TOLERANCE));
            assertThat(p.scaleZ()).isCloseTo(5.0F / 6.0F, within(TOLERANCE));
            assertThat(p.shiftX()).isCloseTo(0.0F, within(TOLERANCE));
            assertThat(p.shiftY()).isCloseTo(6.0F - 6.0F * 13.0F / 14.0F, within(TOLERANCE));
            assertThat(p.shiftZ()).isCloseTo(0.0F, within(TOLERANCE));
        }

        /**
         * When leggings are fitted to a part that is longer front to back than tall, fit should lay them down, with
         * the cube's height along the part's length.
         *
         * <p>Method under test: {@link ArmorFit#fit(Box, Piece, float, boolean)}
         */
        @Test
        void aDragonsBodyLiesDown() {
            // Arrange
            Box body = new Box(-12, -16, -16, 12, 8, 48);
            // Act
            Placement p = ArmorFit.fit(body, Piece.LEGGINGS, 1.0F, true);
            // Assert
            assertThat(p.lying()).isTrue();
            assertThat(p.scaleX()).isCloseTo(24.5F / 9.0F, within(TOLERANCE));
            assertThat(p.scaleY()).isCloseTo(64.5F / 13.0F, within(TOLERANCE));
            assertThat(p.scaleZ()).isCloseTo(24.5F / 5.0F, within(TOLERANCE));
            assertThat(p.shiftX()).isCloseTo(0.0F, within(TOLERANCE));
            assertThat(p.shiftY()).isCloseTo(-4.0F, within(TOLERANCE));
            assertThat(p.shiftZ()).isCloseTo(16.0F - 6.0F * 64.5F / 13.0F, within(TOLERANCE));
        }

        /**
         * When a share below 1 is given, fit should cover only the first part of the length, from the front end of a
         * lying part.
         *
         * <p>Method under test: {@link ArmorFit#fit(Box, Piece, float, boolean)}
         */
        @Test
        void aShareCoversTheFrontOfALyingPart() {
            // Arrange
            Box body = new Box(-12, -16, -16, 12, 8, 48);
            // Act
            Placement p = ArmorFit.fit(body, Piece.CHESTPLATE, 0.7F, true);
            // Assert
            Box cube = placed(p, Piece.CHESTPLATE);
            assertThat(p.lying()).isTrue();
            assertThat(cube.minZ()).isCloseTo(-16.5F, within(TOLERANCE));
            assertThat(cube.maxZ()).isCloseTo(29.3F, within(TOLERANCE));
        }

        /**
         * When a share below 1 is given for a standing part, fit should cover only the top of it.
         *
         * <p>Method under test: {@link ArmorFit#fit(Box, Piece, float, boolean)}
         */
        @Test
        void aShareCoversTheTopOfAStandingPart() {
            // Arrange
            Box body = new Box(-4, 0, -2, 4, 12, 2);
            // Act
            Placement p = ArmorFit.fit(body, Piece.CHESTPLATE, 0.5F, true);
            // Assert
            Box cube = placed(p, Piece.CHESTPLATE);
            assertThat(cube.minY()).isCloseTo(-0.5F, within(TOLERANCE));
            assertThat(cube.maxY()).isCloseTo(6.5F, within(TOLERANCE));
        }

        /**
         * When a helmet is fitted to a long thin part, fit should not lay it down: only chestplates and leggings
         * lie.
         *
         * <p>Method under test: {@link ArmorFit#fit(Box, Piece, float, boolean)}
         */
        @Test
        void aHelmetNeverLiesDown() {
            // Arrange
            Box snout = new Box(-1, -1, -8, 1, 1, 8);
            // Act
            Placement p = ArmorFit.fit(snout, Piece.HELMET, 1.0F, true);
            // Assert
            assertThat(p.lying()).isFalse();
        }

        /**
         * When {@code mayLie} is false, fit should not lay a piece down even on a part that is longer than tall.
         *
         * <p>Method under test: {@link ArmorFit#fit(Box, Piece, float, boolean)}
         */
        @Test
        void aPartAlreadyOnItsSideStaysStanding() {
            // Arrange
            Box part = new Box(-3, -3, -3, 5, 3, 4);
            // Act
            Placement p = ArmorFit.fit(part, Piece.CHESTPLATE, 1.0F, false);
            // Assert
            assertThat(p.lying()).isFalse();
        }

        /**
         * When a long part sits high above the origin, fit should still lay the piece down: the sizes decide, not the
         * positions.
         *
         * <p>Method under test: {@link ArmorFit#fit(Box, Piece, float, boolean)}
         */
        @Test
        void aLongPartHighUpLiesDown() {
            // Arrange
            Box part = new Box(-3, 10, 0, 3, 12, 5);
            // Act
            Placement p = ArmorFit.fit(part, Piece.CHESTPLATE, 1.0F, true);
            // Assert
            assertThat(p.lying()).isTrue();
        }

        /**
         * When a tall part sits far along z, fit should keep the piece standing: the sizes decide, not the positions.
         *
         * <p>Method under test: {@link ArmorFit#fit(Box, Piece, float, boolean)}
         */
        @Test
        void aTallPartFarBackStaysStanding() {
            // Arrange
            Box part = new Box(-3, 0, 10, 3, 8, 12);
            // Act
            Placement p = ArmorFit.fit(part, Piece.CHESTPLATE, 1.0F, true);
            // Assert
            assertThat(p.lying()).isFalse();
        }

        /**
         * When a part is as long as it is tall, fit should keep the piece standing (lying needs strictly longer).
         *
         * <p>Method under test: {@link ArmorFit#fit(Box, Piece, float, boolean)}
         */
        @Test
        void aPartAsLongAsTallStaysStanding() {
            // Arrange
            Box part = new Box(-3, -3, -3, 3, 3, 3);
            // Act
            Placement p = ArmorFit.fit(part, Piece.CHESTPLATE, 1.0F, true);
            // Assert
            assertThat(p.lying()).isFalse();
        }

        /**
         * When a part has no depth, fit should widen it to one pixel about its middle before adding the padding.
         *
         * <p>Method under test: {@link ArmorFit#fit(Box, Piece, float, boolean)}
         */
        @Test
        void aFlatPartIsWidenedToOnePixel() {
            // Arrange
            Box flat = new Box(0, 0, 0, 4, 4, 0);
            // Act
            Placement p = ArmorFit.fit(flat, Piece.HELMET, 1.0F, true);
            // Assert
            Box cube = placed(p, Piece.HELMET);
            assertThat(cube.maxZ() - cube.minZ()).isCloseTo(1.0F + 2.0F * 0.75F, within(TOLERANCE));
            assertThat((cube.maxZ() + cube.minZ()) / 2.0F).isCloseTo(0.0F, within(TOLERANCE));
        }

        /**
         * When a part is thinner than a pixel but not flat, fit should widen it to one pixel as well.
         *
         * <p>Method under test: {@link ArmorFit#fit(Box, Piece, float, boolean)}
         */
        @Test
        void aThinPartIsWidenedToOnePixel() {
            // Arrange
            Box thin = new Box(0, 0, 0, 4, 4, 0.5F);
            // Act
            Placement p = ArmorFit.fit(thin, Piece.HELMET, 1.0F, true);
            // Assert
            Box cube = placed(p, Piece.HELMET);
            assertThat(cube.maxZ() - cube.minZ()).isCloseTo(2.5F, within(TOLERANCE));
            assertThat((cube.maxZ() + cube.minZ()) / 2.0F).isCloseTo(0.25F, within(TOLERANCE));
        }

        /**
         * When a part is exactly one pixel on a side, fit should leave that side alone.
         *
         * <p>Method under test: {@link ArmorFit#fit(Box, Piece, float, boolean)}
         */
        @Test
        void aOnePixelPartIsNotWidened() {
            // Arrange
            Box one = new Box(0, 0, 0, 4, 4, 1);
            // Act
            Placement p = ArmorFit.fit(one, Piece.HELMET, 1.0F, true);
            // Assert
            Box cube = placed(p, Piece.HELMET);
            assertThat(cube.maxZ() - cube.minZ()).isCloseTo(2.5F, within(TOLERANCE));
            assertThat((cube.maxZ() + cube.minZ()) / 2.0F).isCloseTo(0.5F, within(TOLERANCE));
        }

        /**
         * When a share is exactly 1, fit should accept it (the whole length).
         *
         * <p>Method under test: {@link ArmorFit#fit(Box, Piece, float, boolean)}
         */
        @Test
        void aShareOfOneIsAccepted() {
            // Arrange
            Box part = new Box(0, 0, 0, 4, 4, 4);
            // Act, Assert
            assertThat(ArmorFit.fit(part, Piece.HELMET, 1.0F, true)).isNotNull();
        }

        /**
         * When a number is NaN or infinite, a box is reversed, or a share is outside 0 (exclusive) to 1, fit and the
         * box should refuse it.
         *
         * <p>Method under test: {@link ArmorFit#fit(Box, Piece, float, boolean)}
         */
        @ParameterizedTest(name = "{0}")
        @CsvSource({"nan side", "infinite side", "max below min", "share 0", "share 1.1", "share nan"})
        void refusesBadInput(String what) {
            // Arrange
            Box good = new Box(0, 0, 0, 1, 1, 1);
            // Act, Assert
            switch (what) {
                case "nan side" ->
                    assertThatThrownBy(() -> new Box(0, 0, 0, Float.NaN, 1, 1))
                            .isInstanceOf(IllegalArgumentException.class);
                case "infinite side" ->
                    assertThatThrownBy(() -> new Box(0, 0, 0, 1, Float.POSITIVE_INFINITY, 1))
                            .isInstanceOf(IllegalArgumentException.class);
                case "max below min" ->
                    assertThatThrownBy(() -> new Box(0, 0, 1, 1, 1, 0.5F)).isInstanceOf(IllegalArgumentException.class);
                case "share 0" ->
                    assertThatThrownBy(() -> ArmorFit.fit(good, Piece.HELMET, 0.0F, true))
                            .isInstanceOf(IllegalArgumentException.class);
                case "share 1.1" ->
                    assertThatThrownBy(() -> ArmorFit.fit(good, Piece.HELMET, 1.1F, true))
                            .isInstanceOf(IllegalArgumentException.class);
                default ->
                    assertThatThrownBy(() -> ArmorFit.fit(good, Piece.HELMET, Float.NaN, true))
                            .isInstanceOf(IllegalArgumentException.class);
            }
        }
    }

    @Nested
    class BoxMethods {
        /**
         * When a box is grown, grown should move every face out by the amount.
         *
         * <p>Method under test: {@link Box#grown(float)}
         */
        @Test
        void growsEveryFace() {
            // Arrange
            Box box = new Box(0, 1, 2, 3, 4, 5);
            // Act
            Box grown = box.grown(0.5F);
            // Assert
            assertThat(grown).isEqualTo(new Box(-0.5F, 0.5F, 1.5F, 3.5F, 4.5F, 5.5F));
        }

        /**
         * When two boxes are joined, union should take the smaller minimums and larger maximums.
         *
         * <p>Method under test: {@link Box#union(Box)}
         */
        @Test
        void unionTakesTheOuterFaces() {
            // Arrange
            Box a = new Box(0, 5, -3, 3, 8, 1);
            Box b = new Box(-1, 6, -2, 2, 9, 4);
            // Act
            Box union = a.union(b);
            // Assert
            assertThat(union).isEqualTo(new Box(-1, 5, -3, 3, 9, 4));
            assertThat(b.union(a)).isEqualTo(union);
        }
    }

    @Nested
    class ItemScale {
        /**
         * When a head's width is given, itemScale should answer width over 8, held from 0.5 to 3.
         *
         * <p>Method under test: {@link ArmorFit#itemScale(Box)}
         */
        @ParameterizedTest(name = "head {0} wide gives {1}")
        @CsvSource({"8, 1", "2, 0.5", "40, 3", "12, 1.5", "5, 0.625"})
        void widthOverEightInsideTheRange(float width, float expected) {
            // Arrange
            Box head = new Box(-width / 2, 0, 0, width / 2, 1, 1);
            // Act, Assert
            assertThat(ArmorFit.itemScale(head)).isCloseTo(expected, within(TOLERANCE));
        }
    }
}
