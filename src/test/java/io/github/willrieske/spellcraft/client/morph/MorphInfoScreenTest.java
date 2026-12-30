package io.github.willrieske.spellcraft.client.morph;

import static org.assertj.core.api.Assertions.assertThat;

import com.mojang.blaze3d.platform.Window;
import io.github.willrieske.spellcraft.morph.MorphFacts;
import io.github.willrieske.spellcraft.spell.rules.MorphPages;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** The page's geometry. Morph Part 5 spec §2.5, §2.8. */
class MorphInfoScreenTest {
    /**
     * When the screen is the smallest Minecraft scales to, should the panel fit.
     *
     * <p>Method under test: {@link MorphInfoScreen#init}
     *
     * <p>Morph Part 5 spec §2.8.
     */
    @Test
    void thePanelFitsTheSmallestScreen() {
        // Arrange, Act & Assert
        assertThat(MorphInfoScreen.WIDTH).isLessThanOrEqualTo(Window.BASE_WIDTH);
        assertThat(MorphInfoScreen.HEIGHT).isLessThanOrEqualTo(Window.BASE_HEIGHT);
    }

    /**
     * When the areas of the page are laid out, should none overlap or leave the panel.
     *
     * <p>Method under test: {@link MorphInfoScreen#init}
     *
     * <p>Morph Part 5 spec §2.8.
     */
    @Test
    void theAreasDoNotOverlap() {
        // Arrange, Act & Assert
        assertThat(4 * MorphInfoScreen.FACT_HEIGHT + MorphInfoScreen.RANK_HEIGHT)
                .as("the facts are as high as the picture")
                .isEqualTo(MorphInfoScreen.PICTURE);
        assertThat(MorphInfoScreen.PICTURE_Y + MorphInfoScreen.PICTURE).isLessThanOrEqualTo(MorphInfoScreen.SPAWNS_Y);
        assertThat(MorphInfoScreen.SPAWNS_Y + MorphInfoScreen.SPAWNS_LINES * MorphInfoScreen.LINE)
                .isLessThanOrEqualTo(MorphInfoScreen.ROWS_Y);
        assertThat(MorphInfoScreen.ROWS_Y + MorphFacts.Row.values().length * MorphInfoScreen.ROW_HEIGHT)
                .isLessThanOrEqualTo(MorphInfoScreen.BACK_Y);
        assertThat(MorphInfoScreen.ROWS_X + MorphInfoScreen.ROW_LABEL + MorphPages.ROW * Panels.SQUARE)
                .isLessThanOrEqualTo(MorphInfoScreen.ABILITIES_X);
        assertThat(MorphInfoScreen.ABILITIES_X + MorphInfoScreen.ABILITIES_WIDTH)
                .isLessThanOrEqualTo(MorphInfoScreen.WIDTH - MorphInfoScreen.MARGIN);
        assertThat(MorphInfoScreen.BACK_Y + MorphInfoScreen.BACK_HEIGHT).isLessThanOrEqualTo(MorphInfoScreen.HEIGHT);
        assertThat(MorphInfoScreen.STYLE_Y + MorphInfoScreen.STYLE_HEIGHT)
                .as("the style button is inside the Abilities window")
                .isLessThanOrEqualTo(MorphInfoScreen.ABILITIES_HEIGHT);
        assertThat(MorphInfoScreen.FLIES_Y + MorphInfoScreen.LINE).isLessThanOrEqualTo(MorphInfoScreen.STYLE_Y);
        assertThat(MorphInfoScreen.STYLE_Y + MorphInfoScreen.STYLE_HEIGHT).isLessThanOrEqualTo(MorphInfoScreen.MORE_Y);
        assertThat(MorphInfoScreen.MORE_Y + 2 * MorphInfoScreen.LINE)
                .as("two lines of More coming soon")
                .isLessThanOrEqualTo(MorphInfoScreen.ABILITIES_HEIGHT);
        assertThat(MorphInfoScreen.FLIES_Y + MorphInfoScreen.LINE).isLessThanOrEqualTo(MorphInfoScreen.PLAIN_Y);
    }

    /** Tests for {@link MorphInfoScreen#relativeAt}. */
    @Nested
    class RelativeAt {
        /**
         * When a point is on a picture, should its row and place be found; the gaps and the places after a row's end
         * hold nothing.
         *
         * <p>Method under test: {@link MorphInfoScreen#relativeAt}
         *
         * <p>Morph Part 5 spec §2.5.
         */
        @Test
        void findsThePictureUnderAPoint() {
            // Arrange
            int[] sizes = {1, 4};
            int x = MorphInfoScreen.ROWS_X + MorphInfoScreen.ROW_LABEL;
            int y = MorphInfoScreen.ROWS_Y;

            // Act & Assert
            assertThat(MorphInfoScreen.relativeAt(x, y, sizes)).isEqualTo(new MorphInfoScreen.Place(0, 0));
            assertThat(MorphInfoScreen.relativeAt(x + Panels.SQUARE * 3 + 5, y + MorphInfoScreen.ROW_HEIGHT + 5, sizes))
                    .isEqualTo(new MorphInfoScreen.Place(1, 3));
            assertThat(MorphInfoScreen.relativeAt(x + Panels.SQUARE, y, sizes))
                    .as("after the row's end")
                    .isNull();
            assertThat(MorphInfoScreen.relativeAt(x - 1, y, sizes))
                    .as("the label")
                    .isNull();
            assertThat(MorphInfoScreen.relativeAt(x, y + Panels.SQUARE - 1, sizes))
                    .isEqualTo(new MorphInfoScreen.Place(0, 0));
            assertThat(MorphInfoScreen.relativeAt(x, y + Panels.SQUARE, sizes))
                    .as("between two rows")
                    .isNull();
            assertThat(MorphInfoScreen.relativeAt(x, y + 2 * MorphInfoScreen.ROW_HEIGHT, sizes))
                    .as("below the rows")
                    .isNull();
            assertThat(MorphInfoScreen.relativeAt(x, y - 1, sizes))
                    .as("above the rows")
                    .isNull();
        }
    }
}
