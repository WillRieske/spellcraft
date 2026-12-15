package io.github.willrieske.spellcraft;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Checks that every GameTest class is registered. Inventing spec §10.3. */
class GameTestRegistrationTest {
    /** The folder that holds the GameTest classes. */
    private static final Path GAMETESTS = Path.of("src/main/java/io/github/willrieske/spellcraft/gametest");

    /**
     * When the gametest package is listed, every class whose name ends in GameTests and that has a registerAll method
     * should be called from the static block of SpellcraftGameTests.
     *
     * <p>Method under test: {@code SpellcraftGameTests}' static initializer
     */
    @Test
    void everyGameTestClassIsRegistered() throws IOException {
        // Arrange
        String registry = Files.readString(GAMETESTS.resolve("SpellcraftGameTests.java"), StandardCharsets.UTF_8);
        List<String> classes = new ArrayList<>();
        try (Stream<Path> files = Files.list(GAMETESTS)) {
            for (Path file : files.toList()) {
                String fileName = file.getFileName().toString();
                if (fileName.endsWith("GameTests.java")
                        && !fileName.equals("SpellcraftGameTests.java")
                        && Files.readString(file, StandardCharsets.UTF_8).contains("static void registerAll()")) {
                    classes.add(fileName.replace(".java", ""));
                }
            }
        }

        // Act & Assert
        assertThat(classes)
                .isNotEmpty()
                .allSatisfy(name -> assertThat(registry)
                        .as("%s.registerAll() in SpellcraftGameTests", name)
                        .containsPattern("(?m)^\\s+" + name + "\\.registerAll\\(\\);"));
    }
}
