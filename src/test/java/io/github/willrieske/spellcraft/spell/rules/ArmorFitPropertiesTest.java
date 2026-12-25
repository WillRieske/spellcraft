package io.github.willrieske.spellcraft.spell.rules;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.willrieske.spellcraft.spell.rules.ArmorFit.Box;
import io.github.willrieske.spellcraft.spell.rules.ArmorFit.Piece;
import io.github.willrieske.spellcraft.spell.rules.ArmorFit.Placement;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.Combinators;
import net.jqwik.api.ForAll;
import net.jqwik.api.Group;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import net.jqwik.api.constraints.FloatRange;
import net.jqwik.api.constraints.IntRange;

/** Morph Part 4 spec §6 (armor fitted to a measured box). */
class ArmorFitPropertiesTest {
    private static final float TOLERANCE = 1.0e-3F;

    @Group
    @SuppressWarnings("ClassCanBeStatic")
    class Fit {
        @Provide
        Arbitrary<Box> boxes() {
            Arbitrary<Float> corner = Arbitraries.floats().between(-64.0F, 64.0F);
            Arbitrary<Float> side = Arbitraries.floats().between(0.0F, 64.0F);
            return Combinators.combine(corner, corner, corner, side, side, side)
                    .as((x, y, z, w, h, d) -> new Box(x, y, z, x + w, y + h, z + d));
        }

        private static Box widened(Box b) {
            float minX = b.minX();
            float maxX = b.maxX();
            float minY = b.minY();
            float maxY = b.maxY();
            float minZ = b.minZ();
            float maxZ = b.maxZ();
            if (maxX - minX < 1.0F) {
                float mid = (minX + maxX) / 2.0F;
                minX = mid - 0.5F;
                maxX = mid + 0.5F;
            }
            if (maxY - minY < 1.0F) {
                float mid = (minY + maxY) / 2.0F;
                minY = mid - 0.5F;
                maxY = mid + 0.5F;
            }
            if (maxZ - minZ < 1.0F) {
                float mid = (minZ + maxZ) / 2.0F;
                minZ = mid - 0.5F;
                maxZ = mid + 0.5F;
            }
            return new Box(minX, minY, minZ, maxX, maxY, maxZ);
        }

        /**
         * For any part, piece and share, the placed cube should never pass the part's box (flat sides widened to 1)
         * by more than the piece's padding.
         *
         * <p>Method under test: {@link ArmorFit#fit(Box, Piece, float, boolean)}
         */
        @Property
        void neverPassesTheBoxByMoreThanThePadding(
                @ForAll("boxes") Box part,
                @ForAll Piece piece,
                @ForAll @FloatRange(min = 0.01F, max = 1.0F) float share,
                @ForAll boolean mayLie) {
            // Arrange
            Box limit = widened(part).grown(piece.padding() + TOLERANCE);
            // Act
            Box placed = ArmorFitTest.placed(ArmorFit.fit(part, piece, share, mayLie), piece);
            // Assert
            assertThat(placed.minX()).isGreaterThanOrEqualTo(limit.minX());
            assertThat(placed.minY()).isGreaterThanOrEqualTo(limit.minY());
            assertThat(placed.minZ()).isGreaterThanOrEqualTo(limit.minZ());
            assertThat(placed.maxX()).isLessThanOrEqualTo(limit.maxX());
            assertThat(placed.maxY()).isLessThanOrEqualTo(limit.maxY());
            assertThat(placed.maxZ()).isLessThanOrEqualTo(limit.maxZ());
        }

        /**
         * For any part and piece, a share of 1 should cover the whole box (flat sides widened to 1).
         *
         * <p>Method under test: {@link ArmorFit#fit(Box, Piece, float, boolean)}
         */
        @Property
        void aFullShareCoversTheBox(@ForAll("boxes") Box part, @ForAll Piece piece, @ForAll boolean mayLie) {
            // Arrange
            Box need = widened(part);
            // Act
            Box placed = ArmorFitTest.placed(ArmorFit.fit(part, piece, 1.0F, mayLie), piece);
            // Assert
            assertThat(placed.minX()).isLessThanOrEqualTo(need.minX() + TOLERANCE);
            assertThat(placed.minY()).isLessThanOrEqualTo(need.minY() + TOLERANCE);
            assertThat(placed.minZ()).isLessThanOrEqualTo(need.minZ() + TOLERANCE);
            assertThat(placed.maxX()).isGreaterThanOrEqualTo(need.maxX() - TOLERANCE);
            assertThat(placed.maxY()).isGreaterThanOrEqualTo(need.maxY() - TOLERANCE);
            assertThat(placed.maxZ()).isGreaterThanOrEqualTo(need.maxZ() - TOLERANCE);
        }

        /**
         * For any part, piece and share, every number of the placement should be finite and every scale positive.
         *
         * <p>Method under test: {@link ArmorFit#fit(Box, Piece, float, boolean)}
         */
        @Property
        void everyNumberIsFinite(
                @ForAll("boxes") Box part,
                @ForAll Piece piece,
                @ForAll @FloatRange(min = 0.01F, max = 1.0F) float share,
                @ForAll boolean mayLie) {
            // Act
            Placement p = ArmorFit.fit(part, piece, share, mayLie);
            // Assert
            for (float n : new float[] {p.scaleX(), p.scaleY(), p.scaleZ(), p.shiftX(), p.shiftY(), p.shiftZ()}) {
                assertThat(Float.isFinite(n)).isTrue();
            }
            assertThat(p.scaleX()).isPositive();
            assertThat(p.scaleY()).isPositive();
            assertThat(p.scaleZ()).isPositive();
        }
    }

    @Group
    @SuppressWarnings("ClassCanBeStatic")
    class ItemScale {
        /**
         * For any head, itemScale should stay in 0.5 to 3.
         *
         * <p>Method under test: {@link ArmorFit#itemScale(Box)}
         */
        @Property
        void staysInTheRange(@ForAll @FloatRange(min = 0.0F, max = 64.0F) float width) {
            // Arrange
            Box head = new Box(0, 0, 0, width, 1, 1);
            // Act
            float scale = ArmorFit.itemScale(head);
            // Assert
            assertThat(scale).isBetween(0.5F, 3.0F);
        }
    }

    @Group
    @SuppressWarnings("ClassCanBeStatic")
    class DollScale {
        /**
         * For any mob and box, dollScale should be finite, at most 60, and the mob at that scale should fit the box.
         *
         * <p>Method under test: {@link MorphGrid#dollScale(float, float, int, int)}
         */
        @Property
        void fitsTheBoxAndStaysBelowTheCap(
                @ForAll @FloatRange(min = 0.05F, max = 64.0F) float width,
                @ForAll @FloatRange(min = 0.05F, max = 64.0F) float height,
                @ForAll @IntRange(min = 1, max = 400) int boxWidth,
                @ForAll @IntRange(min = 1, max = 400) int boxHeight) {
            // Arrange
            float cap = 60.0F;
            // Act
            float scale = MorphGrid.dollScale(width, height, boxWidth, boxHeight);
            // Assert
            assertThat(Float.isFinite(scale)).isTrue();
            assertThat(scale).isPositive().isLessThanOrEqualTo(cap);
            assertThat(width * scale).isLessThanOrEqualTo(boxWidth * (1.0F + TOLERANCE));
            assertThat(height * scale).isLessThanOrEqualTo(boxHeight * (1.0F + TOLERANCE));
        }
    }
}
