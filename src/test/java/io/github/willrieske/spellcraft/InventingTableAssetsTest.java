package io.github.willrieske.spellcraft;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The Inventing Table ships its blockstate, model, item definition and English name. Inventing spec §2.1. */
class InventingTableAssetsTest {
    /** The mod's asset folder. */
    private static final Path ASSETS = Path.of("src/main/resources/assets/spellcraft");

    /**
     * When the Inventing Table's asset files are looked up, each should exist.
     *
     * <p>Method under test: the blockstate, block model and item definition files
     *
     * @param folder the asset folder under the mod's assets
     */
    @ParameterizedTest
    @ValueSource(strings = {"blockstates", "models/block", "items"})
    void assetFileExists(String folder) {
        assertThat(ASSETS.resolve(folder + "/inventing_table.json")).exists();
    }

    /**
     * When the blockstate and the item definition are read, each should name the block model
     * {@code spellcraft:block/inventing_table}.
     *
     * <p>Method under test: the blockstate and item definition files
     *
     * @param folder the asset folder under the mod's assets
     * @throws IOException if a file cannot be read
     */
    @ParameterizedTest
    @ValueSource(strings = {"blockstates", "items"})
    void namesTheBlockModel(String folder) throws IOException {
        assertThat(Files.readString(ASSETS.resolve(folder + "/inventing_table.json")))
                .contains("\"spellcraft:block/inventing_table\"");
    }

    /**
     * When the English lang file is read, it should name the block.
     *
     * <p>Method under test: the lang key {@code block.spellcraft.inventing_table}
     *
     * @throws IOException if the lang file cannot be read
     */
    @Test
    void blockHasAnEnglishName() throws IOException {
        assertThat(Files.readString(ASSETS.resolve("lang/en_us.json")))
                .contains("\"block.spellcraft.inventing_table\"");
    }
}
