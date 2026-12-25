package io.github.willrieske.spellcraft.pictures;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Path;
import org.slf4j.Logger;

/** Every picture of a run, small, on one sheet, in the order taken: left to right, then down. For a quick look. */
final class ContactSheet {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int COLUMNS = 3;
    private static final int CELL_WIDTH = 480;
    private static final int CELL_HEIGHT = 360;

    private final NativeImage sheet;
    private int next;

    /**
     * An empty sheet.
     *
     * @param pictures how many pictures it will hold
     */
    ContactSheet(int pictures) {
        int rows = (pictures + COLUMNS - 1) / COLUMNS;
        sheet = new NativeImage(COLUMNS * CELL_WIDTH, rows * CELL_HEIGHT, true);
    }

    /**
     * Adds a picture in the next cell, as large as fits with its shape kept.
     *
     * @param picture the picture, not changed
     */
    void add(NativeImage picture) {
        float scale = Math.min((float) CELL_WIDTH / picture.getWidth(), (float) CELL_HEIGHT / picture.getHeight());
        int width = Math.round(picture.getWidth() * scale);
        int height = Math.round(picture.getHeight() * scale);
        int left = next % COLUMNS * CELL_WIDTH + (CELL_WIDTH - width) / 2;
        int top = next / COLUMNS * CELL_HEIGHT + (CELL_HEIGHT - height) / 2;
        try (NativeImage small = new NativeImage(width, height, false)) {
            picture.resizeSubRectTo(0, 0, picture.getWidth(), picture.getHeight(), small);
            small.copyRect(sheet, 0, 0, left, top, width, height, false, false);
        }
        next++;
    }

    /**
     * Writes the sheet and frees it; it cannot be used again.
     *
     * @param file where to write it
     */
    void save(Path file) {
        try (sheet) {
            sheet.writeToFile(file);
        } catch (IOException e) {
            LOGGER.error("Could not save {}", file, e);
        }
    }
}
