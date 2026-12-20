package io.github.willrieske.spellcraft.spell.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Morph spec §2.6, §2.7, §13 (Just acquired). */
class RainbowTest {
    private static final float EPSILON = 1.0e-6F;

    /**
     * When the colors are read, should they be the seven opaque ones, red to violet, in order (spec §2.7).
     *
     * <p>Method under test: {@link Rainbow#COLORS}
     */
    @Test
    void sevenOpaqueColorsRedToViolet() {
        // Arrange & Act
        var colors = Rainbow.COLORS;

        // Assert
        assertThat(colors)
                .containsExactly(
                        0xFFE53935, // red
                        0xFFFB8C00, // orange
                        0xFFFDD835, // yellow
                        0xFF43A047, // green
                        0xFF1E88E5, // blue
                        0xFF3949AB, // indigo
                        0xFF8E24AA); // violet
    }

    /** Tests for {@link Rainbow#bandTop}. */
    @Nested
    class BandTop {
        /**
         * When a 9-pixel line is cut into seven bands, should the bands start at 0 and end at 9 with no gap.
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
         * When a line is exactly seven pixels tall, should every band be one pixel.
         *
         * <p>Method under test: {@link Rainbow#bandTop}
         */
        @Test
        void aSevenPixelLineHasSevenOnePixelBands() {
            // Arrange
            int height = 7;

            // Act & Assert
            for (int band = 0; band <= 7; band++) {
                assertThat(Rainbow.bandTop(band, height)).isEqualTo(band);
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
         * When a band above 7 is asked for, should it be refused.
         *
         * <p>Method under test: {@link Rainbow#bandTop}
         */
        @Test
        void refusesABandAboveSeven() {
            // Arrange & Act & Assert
            assertThatThrownBy(() -> Rainbow.bandTop(8, 9)).isInstanceOf(IllegalArgumentException.class);
        }

        /**
         * When a negative band is asked for, should it be refused.
         *
         * <p>Method under test: {@link Rainbow#bandTop}
         */
        @Test
        void refusesANegativeBand() {
            // Arrange & Act & Assert
            assertThatThrownBy(() -> Rainbow.bandTop(-1, 9)).isInstanceOf(IllegalArgumentException.class);
        }

        /**
         * When a negative height is given, should it be refused.
         *
         * <p>Method under test: {@link Rainbow#bandTop}
         */
        @Test
        void refusesANegativeHeight() {
            // Arrange & Act & Assert
            assertThatThrownBy(() -> Rainbow.bandTop(0, -1)).isInstanceOf(IllegalArgumentException.class);
        }
    }

    /** Tests for {@link Rainbow#alpha}. */
    @Nested
    class Alpha {
        /**
         * When the words have shown for less than 60 ticks, should they be fully opaque.
         *
         * <p>Method under test: {@link Rainbow#alpha}
         */
        @Test
        void opaqueForSixtyTicks() {
            // Arrange & Act & Assert
            assertThat(Rainbow.alpha(0)).isEqualTo(1.0F);
            assertThat(Rainbow.alpha(59)).isEqualTo(1.0F);
        }

        /**
         * When the words have shown for 61 to 69 ticks, should they fade in a straight line, a tenth a tick.
         *
         * <p>Method under test: {@link Rainbow#alpha}
         */
        @Test
        void fadesInAStraightLineOverTenTicks() {
            // Arrange & Act & Assert
            assertThat(Rainbow.alpha(61)).isCloseTo(0.9F, within(EPSILON));
            assertThat(Rainbow.alpha(65)).isCloseTo(0.5F, within(EPSILON));
            assertThat(Rainbow.alpha(69)).isCloseTo(0.1F, within(EPSILON));
        }

        /**
         * When the words have shown for 70 ticks or more, should they be gone.
         *
         * <p>Method under test: {@link Rainbow#alpha}
         */
        @Test
        void goneAfterTheFade() {
            // Arrange & Act & Assert
            assertThat(Rainbow.alpha(70)).isZero();
            assertThat(Rainbow.alpha(500)).isZero();
        }

        /**
         * When the ticks shown are negative, should the words count as fully opaque.
         *
         * <p>Method under test: {@link Rainbow#alpha}
         */
        @Test
        void aNegativeTimeIsOpaque() {
            // Arrange & Act & Assert
            assertThat(Rainbow.alpha(-3)).isEqualTo(1.0F);
        }
    }

    /** Tests for {@link Rainbow#isFresh}. */
    @Nested
    class IsFresh {
        /**
         * When a collect is stamped at the client's level time or up to 5 ticks before it, should it be fresh.
         *
         * <p>Method under test: {@link Rainbow#isFresh}
         */
        @Test
        void freshFromTheLevelTimeBackFiveTicks() {
            // Arrange & Act & Assert
            assertThat(Rainbow.isFresh(100, 100)).isTrue();
            assertThat(Rainbow.isFresh(105, 100)).isTrue();
        }

        /**
         * When a collect is more than 5 ticks older than the level time, should it not be fresh.
         *
         * <p>Method under test: {@link Rainbow#isFresh}
         */
        @Test
        void notFreshWhenOlderThanFiveTicks() {
            // Arrange & Act & Assert
            assertThat(Rainbow.isFresh(106, 100)).isFalse();
        }

        /**
         * When a collect is stamped up to 5 ticks ahead of the client's level time (the client clock lags), should it
         * be fresh.
         *
         * <p>Method under test: {@link Rainbow#isFresh}
         */
        @Test
        void freshWhenUpToFiveTicksAhead() {
            // Arrange & Act & Assert
            assertThat(Rainbow.isFresh(99, 100)).isTrue();
            assertThat(Rainbow.isFresh(95, 100)).isTrue();
        }

        /**
         * When a collect is stamped more than 5 ticks ahead of the client's level time, should it not be fresh.
         *
         * <p>Method under test: {@link Rainbow#isFresh}
         */
        @Test
        void notFreshWhenMoreThanFiveTicksAhead() {
            // Arrange & Act & Assert
            assertThat(Rainbow.isFresh(94, 100)).isFalse();
        }

        /**
         * When there is no collect, should it not be fresh at any level time, including one near the no-collect value.
         *
         * <p>Method under test: {@link Rainbow#isFresh}
         */
        @Test
        void noCollectIsNeverFresh() {
            // Arrange & Act & Assert
            assertThat(Rainbow.isFresh(100, Rainbow.NO_COLLECT)).isFalse();
            assertThat(Rainbow.isFresh(Rainbow.NO_COLLECT, Rainbow.NO_COLLECT)).isFalse();
        }
    }

    /** Tests for {@link Rainbow#starts}. */
    @Nested
    class Starts {
        /**
         * When the synced value is new and fresh, should the words start.
         *
         * <p>Method under test: {@link Rainbow#starts}
         */
        @Test
        void aNewFreshValueStartsTheWords() {
            // Arrange & Act
            boolean starts = Rainbow.starts(true, 100, 98);

            // Assert
            assertThat(starts).isTrue();
        }

        /**
         * When the synced value is new but stale (it came with a login or a world change), should nothing start.
         *
         * <p>Method under test: {@link Rainbow#starts}
         */
        @Test
        void aNewStaleValueStartsNothing() {
            // Arrange & Act
            boolean starts = Rainbow.starts(true, 5000, 100);

            // Assert
            assertThat(starts).isFalse();
        }

        /**
         * When the synced value is fresh but the same as the last look, should nothing restart.
         *
         * <p>Method under test: {@link Rainbow#starts}
         */
        @Test
        void anUnchangedValueStartsNothing() {
            // Arrange & Act
            boolean starts = Rainbow.starts(false, 100, 100);

            // Assert
            assertThat(starts).isFalse();
        }

        /**
         * When the value is the empty one (no collect), should nothing start.
         *
         * <p>Method under test: {@link Rainbow#starts}
         */
        @Test
        void theEmptyValueStartsNothing() {
            // Arrange & Act
            boolean starts = Rainbow.starts(true, 100, Rainbow.NO_COLLECT);

            // Assert
            assertThat(starts).isFalse();
        }
    }

    /** Tests for {@link Rainbow#phase}. */
    @Nested
    class PhaseOf {
        /**
         * When no words have started, should the phase be idle.
         *
         * <p>Method under test: {@link Rainbow#phase}
         */
        @Test
        void idleWhenNothingStarted() {
            // Arrange & Act
            Rainbow.Phase phase = Rainbow.phase(100, Rainbow.NO_COLLECT);

            // Assert
            assertThat(phase).isEqualTo(Rainbow.Phase.IDLE);
        }

        /**
         * When the level time is before the words' start, should the phase be waiting.
         *
         * <p>Method under test: {@link Rainbow#phase}
         */
        @Test
        void waitingBeforeTheStart() {
            // Arrange & Act
            Rainbow.Phase phase = Rainbow.phase(99, 100);

            // Assert
            assertThat(phase).isEqualTo(Rainbow.Phase.WAITING);
        }

        /**
         * When the words started this tick or are fading, should the phase be showing, up to the last tick before the
         * fade ends.
         *
         * <p>Method under test: {@link Rainbow#phase}
         */
        @Test
        void showingFromTheStartThroughTheFade() {
            // Arrange & Act & Assert
            assertThat(Rainbow.phase(100, 100)).isEqualTo(Rainbow.Phase.SHOWING);
            assertThat(Rainbow.phase(169, 100)).isEqualTo(Rainbow.Phase.SHOWING);
        }

        /**
         * When the fade is over, should the phase be finished.
         *
         * <p>Method under test: {@link Rainbow#phase}
         */
        @Test
        void finishedWhenTheFadeIsOver() {
            // Arrange & Act & Assert
            assertThat(Rainbow.phase(170, 100)).isEqualTo(Rainbow.Phase.FINISHED);
            assertThat(Rainbow.phase(9999, 100)).isEqualTo(Rainbow.Phase.FINISHED);
        }
    }
}
