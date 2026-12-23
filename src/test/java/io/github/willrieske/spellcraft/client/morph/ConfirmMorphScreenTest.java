package io.github.willrieske.spellcraft.client.morph;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Tests for the geometry that {@link ConfirmMorphScreen} and {@link MorphLibraryScreen} share. */
class ConfirmMorphScreenTest {
    @Nested
    class ButtonsTop {
        /**
         * When the box opens over the library at any screen height, should Yes and No start below the library's last
         * row of squares: a second click at the spot of a click on a bottom-row square must not press a button.
         *
         * <p>Method under test: {@link ConfirmMorphScreen#buttonsTop}
         *
         * <p>Morph spec §4.10.
         */
        @Test
        void theButtonsLieBelowTheLastRowOfSquares() {
            // Arrange, Act & Assert
            for (int screenHeight = 0; screenHeight <= 4320; screenHeight++) {
                assertThat(ConfirmMorphScreen.buttonsTop(screenHeight))
                        .as("screen height %d", screenHeight)
                        .isGreaterThanOrEqualTo(MorphLibraryScreen.gridBottom(screenHeight));
            }
        }
    }
}
