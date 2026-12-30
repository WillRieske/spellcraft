package io.github.willrieske.spellcraft.client;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Refuses raw mouse button and key numbers: Minecraft's are its own (left is 1, right is 3, Escape is 41), and the
 * compiler cannot tell a wrong one. {@code docs/api-notes.md} §28.
 *
 * <p>It reads text, so it does not follow a number through a variable or a constant of our own, and it would also refuse
 * another class's {@code key()} compared with a number.
 */
class InputNumbersTest {
    /** The source folders to search; the tests are left out, since this one holds the forms it looks for. */
    private static final List<Path> SOURCES = List.of(Path.of("src/main/java"), Path.of("src/pictures/java"));

    /** The numbers an input event gives. */
    private static final String READ = "\\b(?:button|key|input|scancode|modifiers)\\(\\)";

    /** A comparison either way round, a switch whose first case is a number, and a key binding made with a number. */
    private static final Pattern RAW_NUMBER = Pattern.compile(READ + "\\s*(?:[=!<>]=?|&)\\s*-?\\d"
            + "|\\b\\d+\\s*[=!<>]=?\\s*[\\w.()]*" + READ
            + "|switch\\s*\\([\\w.()]*" + READ + "\\s*\\)\\s*\\{\\s*case\\s+-?\\d"
            + "|\\bType\\.(?:KEYBOARD|MOUSE)(?:\\s*,|\\.getOrCreate\\()\\s*-?\\d");

    /**
     * When every source file is searched, should none compare an input event's number with a raw number; use
     * {@code InputConstants}.
     *
     * <p>Method under test: every mouse and key handler
     */
    @Test
    void noSourceUsesARawInputNumber() throws IOException {
        // Arrange
        List<String> hits = new ArrayList<>();
        int searched = 0;

        // Act
        for (Path source : SOURCES) {
            try (Stream<Path> files = Files.walk(source)) {
                for (Path file :
                        files.filter(path -> path.toString().endsWith(".java")).toList()) {
                    searched++;
                    String text = Files.readString(file, StandardCharsets.UTF_8);
                    RAW_NUMBER.matcher(text).results().forEach(hit -> {
                        long line = 1
                                + text.substring(0, hit.start())
                                        .chars()
                                        .filter(c -> c == '\n')
                                        .count();
                        hits.add(file.getFileName() + ":" + line + " " + hit.group());
                    });
                }
            }
        }

        // Assert
        assertThat(searched).isPositive();
        assertThat(hits).as("raw input numbers").isEmpty();
    }

    /**
     * When the search meets each form of a raw number, should it find it, and let the named constants and a container
     * button through.
     *
     * <p>Method under test: the search itself
     */
    @Test
    void theSearchFindsRawNumbersOnly() {
        // Arrange
        List<String> wrong = List.of(
                "if (event.button() == 0) {",
                "if (event.button()\n        != 1) {",
                "if (0 == event.buttonInfo().button()) {",
                "if (event.key() == 256) {",
                "if ((event.modifiers() & 2) != 0) {",
                "switch (event.button()) {\n    case 0 -> 1;",
                "InputConstants.Type.KEYBOARD,\n        89,",
                "InputConstants.Type.KEYBOARD.getOrCreate(89)");
        List<String> right = List.of(
                "if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {",
                "switch (event.button()) {\n    case InputConstants.MOUSE_BUTTON_LEFT -> 1;",
                "InputConstants.Type.KEYBOARD,\n        InputConstants.KEY_Y,",
                "if (pickUp && button == 0) {");

        // Act & Assert
        assertThat(wrong).allMatch(code -> RAW_NUMBER.matcher(code).find());
        assertThat(right).noneMatch(code -> RAW_NUMBER.matcher(code).find());
    }
}
