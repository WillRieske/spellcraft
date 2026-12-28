package io.github.willrieske.spellcraft.client.morph;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The gray panel of Morph's screens, in the creative inventory's style. Morph spec §4.1. */
final class Panels {
    /** The color of the text on a panel. */
    static final int LABEL = 0xFF404040;

    /** The side of one square of the library's grid and of a page's family rows, in pixels. */
    static final int SQUARE = 18;

    /** The color of a square that holds a kind the player has. */
    static final int OWNED = 0xFF4A7FD6;

    /** The color of a square that holds a kind the player has not. */
    static final int UNOWNED = 0xFF4A4A4A;

    private static final int PANEL = 0xFFC6C6C6;
    private static final int LIGHT_EDGE = 0xFFFFFFFF;
    private static final int DARK_EDGE = 0xFF555555;

    private Panels() {}

    /**
     * Draws a gray panel with a light top and left edge and a dark bottom and right edge.
     *
     * @param graphics the GUI
     * @param x the panel's left
     * @param y the panel's top
     * @param width the panel's width
     * @param height the panel's height
     */
    static void draw(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
        graphics.fill(x, y, x + width, y + height, PANEL);
        graphics.fill(x, y, x + width - 1, y + 1, LIGHT_EDGE);
        graphics.fill(x, y, x + 1, y + height - 1, LIGHT_EDGE);
        graphics.fill(x + 1, y + height - 1, x + width, y + height, DARK_EDGE);
        graphics.fill(x + width - 1, y + 1, x + width, y + height, DARK_EDGE);
    }
}
