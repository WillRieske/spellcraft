package io.github.willrieske.spellcraft.spell.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Morph spec §2.6, §2.7, §13 (Just acquired). */
class RainbowTest {
    /**
     * When the colors are read, should there be seven opaque ones, red first and violet last.
     *
     * <p>Method under test: {@link Rainbow#COLORS}
     */
    @Test
    void sevenOpaqueColorsRedToViolet() {
        // Arrange & Act
        var colors = Rainbow.COLORS;

        // Assert
        assertThat(colors)
                .hasSize(7)
                .allSatisfy(color -> assertThat(color >>> 24).isEqualTo(0xFF));
        assertThat(colors.getFirst()).isEqualTo(0xFFE53935);
        assertThat(colors.getLast()).isEqualTo(0xFF8E24AA);
    }

    /** Method under test: {@link Rainbow#bandTop}. */
    @Nested
    class BandTop {
        /**
         * When a 9-pixel line is cut into seven bands, should the bands start at 0 and end at 9 with no gap, each at
         * least one pixel when the line is at least seven tall.
         *
         * <p>Method under test: {@link Rainbow#bandTop}
         */
        @Test
        void bandsCoverTheLineWithNoGap() {
            // Arrange
            int height = 9;

            // Act & Assert
            assertThat(Rainbow.bandTop(0, height)).isZero();
            assertThat(Rainbow.bandTop(7, height)).isEqualTo(height);
            for (int band = 0; band < 7; band++) {
                assertThat(Rainbow.bandTop(band + 1, height)).isGreaterThan(Rainbow.bandTop(band, height));
            }
        }

        /**
         * When a line has no height, should every band start at row 0 (a zero height is allowed).
         *
         * <p>Method under test: {@link Rainbow#bandTop}
         */
        @Test
        void aLineOfZeroHeightHasEveryBandAtRowZero() {
            // Arrange
            int height = 0;

            // Act & Assert
            for (int band = 0; band <= 7; band++) {
                assertThat(Rainbow.bandTop(band, height)).isZero();
            }
        }

        /**
         * When a band outside 0 to 7 or a negative height is asked for, should it be refused.
         *
         * <p>Method under test: {@link Rainbow#bandTop}
         */
        @Test
        void refusesBadBandsAndHeights() {
            // Arrange & Act & Assert
            assertThatThrownBy(() -> Rainbow.bandTop(8, 9)).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> Rainbow.bandTop(-1, 9)).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> Rainbow.bandTop(0, -1)).isInstanceOf(IllegalArgumentException.class);
        }
    }

    /** Method under test: {@link Rainbow#alpha}. */
    @Nested
    class Alpha {
        /**
         * When the words have shown for some ticks, should they be opaque for 60 ticks, fade over 10, then be gone.
         *
         * <p>Method under test: {@link Rainbow#alpha}
         */
        @Test
        void opaqueThenFadeThenGone() {
            // Arrange & Act & Assert
            assertThat(Rainbow.alpha(0)).isEqualTo(1.0F);
            assertThat(Rainbow.alpha(59)).isEqualTo(1.0F);
            assertThat(Rainbow.alpha(65)).isEqualTo(0.5F);
            assertThat(Rainbow.alpha(70)).isZero();
            assertThat(Rainbow.alpha(500)).isZero();
            assertThat(Rainbow.alpha(-3)).isEqualTo(1.0F);
        }
    }

    /** Method under test: {@link Rainbow#isFresh}. */
    @Nested
    class IsFresh {
        /**
         * When a collect's time is compared with the client's level time, should it be fresh from 5 ticks before to 5
         * ticks after that level time, and not fresh beyond either side or for no collect.
         *
         * <p>Method under test: {@link Rainbow#isFresh}
         */
        @Test
        void freshFromFiveTicksBeforeToFiveAfter() {
            // Arrange: the collect is stamped at 100 on the server; the client's level time is the first argument

            // Act & Assert
            assertThat(Rainbow.isFresh(100, 100)).isTrue();
            assertThat(Rainbow.isFresh(105, 100)).isTrue();
            assertThat(Rainbow.isFresh(106, 100)).isFalse();
            assertThat(Rainbow.isFresh(99, 100)).isTrue();
            assertThat(Rainbow.isFresh(95, 100)).isTrue();
            assertThat(Rainbow.isFresh(94, 100)).isFalse();
            assertThat(Rainbow.isFresh(100, Long.MIN_VALUE)).isFalse();
        }
    }
}
