package io.github.willrieske.spellcraft.client.morph;

import static org.assertj.core.api.Assertions.assertThat;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.willrieske.spellcraft.client.morph.MorphLibraryScreen.Click;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Tests for the decisions of {@link MorphLibraryScreen} that need no running game. */
class MorphLibraryScreenTest {
    /** Tests for {@link MorphLibraryScreen#clickOf}. */
    @Nested
    class ClickOf {
        /**
         * When the left button is clicked, should the scroll track be dragged and any other place ask to morph.
         *
         * <p>Method under test: {@link MorphLibraryScreen#clickOf}
         *
         * <p>Morph spec §4.10.
         */
        @Test
        void leftDragsTheTrackAndMorphsElsewhere() {
            // Arrange, Act & Assert
            assertThat(MorphLibraryScreen.clickOf(InputConstants.MOUSE_BUTTON_LEFT, true))
                    .isEqualTo(Click.DRAG);
            assertThat(MorphLibraryScreen.clickOf(InputConstants.MOUSE_BUTTON_LEFT, false))
                    .isEqualTo(Click.MORPH);
        }

        /**
         * When the right button is clicked, should the page be asked for, and the track never dragged.
         *
         * <p>Method under test: {@link MorphLibraryScreen#clickOf}
         *
         * <p>Morph spec §4.11.
         */
        @Test
        void rightOpensThePage() {
            // Arrange, Act & Assert
            assertThat(MorphLibraryScreen.clickOf(InputConstants.MOUSE_BUTTON_RIGHT, false))
                    .isEqualTo(Click.PAGE);
            assertThat(MorphLibraryScreen.clickOf(InputConstants.MOUSE_BUTTON_RIGHT, true))
                    .isEqualTo(Click.PAGE);
        }

        /**
         * When another button is clicked, or a container button's 0 is passed by mistake, should nothing be asked for.
         *
         * <p>Method under test: {@link MorphLibraryScreen#clickOf}
         */
        @Test
        void otherButtonsDoNothing() {
            // Arrange
            int[] others = {0, InputConstants.MOUSE_BUTTON_MIDDLE, InputConstants.MOUSE_BUTTON_4};

            // Act & Assert
            for (int button : others) {
                assertThat(MorphLibraryScreen.clickOf(button, true))
                        .as("button %d on the track", button)
                        .isEqualTo(Click.NONE);
                assertThat(MorphLibraryScreen.clickOf(button, false))
                        .as("button %d", button)
                        .isEqualTo(Click.NONE);
            }
        }
    }
}
