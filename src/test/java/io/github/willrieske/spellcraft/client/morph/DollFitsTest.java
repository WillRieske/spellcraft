package io.github.willrieske.spellcraft.client.morph;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Tests for {@link DollFits}. Morph Part 4 spec D5, §7. */
class DollFitsTest {
    private static DollFits.Key<String> slime(float rawWidth, float width) {
        return new DollFits.Key<>("slime", false, rawWidth, rawWidth, width, width, 49, 70);
    }

    /** Tests for {@link DollFits#fit}. */
    @Nested
    class Fit {
        /**
         * When the same shape and box are asked for again, should the measure run once and the first answer be given
         * again, so the picture keeps its size from frame to frame.
         *
         * <p>Method under test: {@link DollFits#fit}
         *
         * <p>Morph Part 4 spec D5.
         */
        @Test
        void measuresTheSameShapeOnce() {
            // Arrange
            DollFits<String> fits = new DollFits<>();
            AtomicInteger measures = new AtomicInteger();

            // Act
            DollFits.Fit first =
                    fits.fit(slime(0.5F, 0.5F), () -> new DollFits.Fit(10.0F + measures.incrementAndGet(), 0.0F));
            DollFits.Fit second =
                    fits.fit(slime(0.5F, 0.5F), () -> new DollFits.Fit(10.0F + measures.incrementAndGet(), 0.0F));

            // Assert
            assertThat(measures).hasValue(1);
            assertThat(second).isEqualTo(first);
            assertThat(fits.size()).isEqualTo(1);
        }

        /**
         * When a kind comes in two sizes (a slime of size 1 and one of size 5), should each be measured and kept: the
         * first size must not decide the second's picture.
         *
         * <p>Method under test: {@link DollFits#fit}
         *
         * <p>Morph Part 4 spec D5.
         */
        @Test
        void measuresTwoSizesOfOneKindApart() {
            // Arrange
            DollFits<String> fits = new DollFits<>();
            AtomicInteger measures = new AtomicInteger();

            // Act
            fits.fit(slime(0.52F, 0.52F), () -> new DollFits.Fit(measures.incrementAndGet(), 0.0F));
            DollFits.Fit large = fits.fit(slime(2.6F, 2.6F), () -> new DollFits.Fit(measures.incrementAndGet(), 0.0F));

            // Assert
            assertThat(measures).hasValue(2);
            assertThat(large.size()).isEqualTo(2.0F);
            assertThat(fits.size()).isEqualTo(2);
        }

        /**
         * When only the box before the division by scale differs (the size is in the scale, as for a shell that Morph
         * grows), should that count as another shape too.
         *
         * <p>Method under test: {@link DollFits#fit}
         *
         * <p>Morph Part 4 spec D5.
         */
        @Test
        void tellsShapesApartByTheBoxBeforeTheDivisionToo() {
            // Arrange
            DollFits<String> fits = new DollFits<>();

            // Act
            fits.fit(slime(0.5F, 0.5F), () -> new DollFits.Fit(1.0F, 0.0F));
            fits.fit(slime(1.0F, 0.5F), () -> new DollFits.Fit(2.0F, 0.0F));

            // Assert
            assertThat(fits.size()).isEqualTo(2);
        }

        /**
         * When more shapes arrive than the limit (a shell growing a little every tick), should the cache not grow
         * without bound.
         *
         * <p>Method under test: {@link DollFits#fit}
         *
         * <p>Morph Part 4 spec D5.
         */
        @Test
        void staysUnderTheLimit() {
            // Arrange
            DollFits<String> fits = new DollFits<>();

            // Act
            for (int i = 0; i < DollFits.LIMIT * 3; i++) {
                fits.fit(slime(1.0F + i, 1.0F + i), () -> new DollFits.Fit(1.0F, 0.0F));
            }

            // Assert
            assertThat(fits.size()).isLessThanOrEqualTo(DollFits.LIMIT);
        }

        /**
         * When the cache is cleared (a reload), should the next ask measure again.
         *
         * <p>Method under test: {@link DollFits#clear}
         *
         * <p>Morph Part 4 spec D5.
         */
        @Test
        void clearForgetsEverything() {
            // Arrange
            DollFits<String> fits = new DollFits<>();
            AtomicInteger measures = new AtomicInteger();
            fits.fit(slime(0.5F, 0.5F), () -> new DollFits.Fit(measures.incrementAndGet(), 0.0F));

            // Act
            fits.clear();
            fits.fit(slime(0.5F, 0.5F), () -> new DollFits.Fit(measures.incrementAndGet(), 0.0F));

            // Assert
            assertThat(measures).hasValue(2);
        }
    }
}
