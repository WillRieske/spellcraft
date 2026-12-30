# Morph mouse buttons Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Spec:** `2026-12-30-morph-mouse-buttons-design.md`

**Goal:** Left-click morphs and right-click opens the page in the Morph Library, as the spec of Morph says.

**Architecture:** A static `MorphLibraryScreen.clickOf` turns a button number into what the click asks for, with Minecraft's
named constants. The info page changes in one comparison. A test over the source files refuses raw numbers.

**Tech Stack:** Java 25, NeoForge 26.4.1.5-beta, JUnit 5, AssertJ.

## Global Constraints

- Left is `InputConstants.MOUSE_BUTTON_LEFT` (1), right is `InputConstants.MOUSE_BUTTON_RIGHT` (3); class
  `com.mojang.blaze3d.platform.InputConstants`.
- Change nothing in `MorphInfoScreen` but that comparison and its import: the branch `feat/morph-movement` edits it too.
- Error Prone runs with `-Werror`; American spelling; the unit test style of `~/.claude/development-methodology.md`.
- Commit messages are conventional; no version bump.

### Task 1: The buttons, their tests and the documents

**Files:**

- Modify: `src/main/java/io/github/willrieske/spellcraft/client/morph/MorphLibraryScreen.java` (`mouseClicked`)
- Modify: `src/main/java/io/github/willrieske/spellcraft/client/morph/MorphInfoScreen.java` (`mouseClicked`)
- Create: `src/test/java/io/github/willrieske/spellcraft/client/morph/MorphLibraryScreenTest.java`
- Create: `src/test/java/io/github/willrieske/spellcraft/client/InputNumbersTest.java`
- Modify: `docs/api-notes.md` (§28), `docs/playtest-checklist.md` (Morph Part 2)

**Interfaces:**

- Produces: `enum MorphLibraryScreen.Click { DRAG, MORPH, PAGE, NONE }` and
  `static Click MorphLibraryScreen.clickOf(int button, boolean onTrack)`, both package-private.

- [x] **Step 1: Extract the decision with the old numbers.** In `MorphLibraryScreen`, above `mouseClicked`, add:

```java
    /** What a click on the library asks for. */
    enum Click {
        /** Move the scroll bar. */
        DRAG,
        /** Ask "Are You Sure?". Morph spec §4.10. */
        MORPH,
        /** Open the kind's page. Morph spec §4.11. */
        PAGE,
        /** Nothing of the library's own. */
        NONE
    }

    /**
     * What a click with a mouse button asks for.
     *
     * @param button the button, one of {@link InputConstants}' {@code MOUSE_BUTTON_} numbers (not a container button)
     * @param onTrack whether the click is on the scroll track and the grid can scroll
     * @return what to do
     */
    static Click clickOf(int button, boolean onTrack) {
        return switch (button) {
            case 0 -> onTrack ? Click.DRAG : Click.MORPH;
            case 1 -> Click.PAGE;
            default -> Click.NONE;
        };
    }
```

  In `mouseClicked`, start with the line below and replace the three button conditions; the bodies stay:

```java
        Click click = clickOf(
                event.button(), insideTrack(event.x(), event.y()) && rows() > MorphGrid.VISIBLE_ROWS);
        if (click == Click.DRAG) {
        // ...
        if (click == Click.MORPH) {
        // ...
        if (click == Click.PAGE && minecraft != null) {
```

  Import `com.mojang.blaze3d.platform.InputConstants` (the Javadoc names it).

- [x] **Step 2: Write `MorphLibraryScreenTest`.**

```java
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
```

- [x] **Step 3: Write `InputNumbersTest`.**

```java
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
            + "|\\bType\\.(?:KEYBOARD|MOUSE)\\s*,\\s*-?\\d");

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
                for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                    searched++;
                    String text = Files.readString(file, StandardCharsets.UTF_8);
                    RAW_NUMBER.matcher(text).results().forEach(hit -> {
                        long line = text.substring(0, hit.start()).lines().count();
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
                "InputConstants.Type.KEYBOARD,\n        89,");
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
```

- [x] **Step 4: See them fail.** Run `./gradlew test --tests "*MorphLibraryScreenTest" --tests "*InputNumbersTest"`.
  Expected: all three tests of `ClickOf` fail, and `noSourceUsesARawInputNumber` fails with
  `MorphInfoScreen.java:396 button() == 0`. `theSearchFindsRawNumbersOnly` passes. Before Step 1 the same search names the
  three lines of `MorphLibraryScreen` as well.

- [x] **Step 5: Use the names.** In `clickOf`: `case InputConstants.MOUSE_BUTTON_LEFT` and
  `case InputConstants.MOUSE_BUTTON_RIGHT`. In `MorphInfoScreen.mouseClicked`:
  `if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {`, with the import.

- [x] **Step 6: The documents.** In `docs/api-notes.md` §28, at the end of the bullet "The left mouse button is `1`", add:

```markdown
  Middle is 2 and right is 3 (`:149-150`), the same on 26.4.1 (`:149-151`). A **container button** is another number: the
  `button` of `slotClicked` and of `AbstractContainerMenu.clicked` is 0 for left and 1 for right
  (`AbstractContainerScreen.getContainerClickButton`, 26.4.1 `:330-336`). The Morph Library and the info page compared with 0 and
  1 until 2026-12-30, so a left-click opened the page and nobody could morph; `InputNumbersTest` now refuses raw numbers.
```

  In `docs/playtest-checklist.md`, after the item that begins "(Review 2026-12-20) Type text in the search box", add:

```markdown
- [ ] (Fix 2026-12-30; also redo the two items above) Left-click on a mob you have, and on Yourself while you are a mob, opens "Are You Sure?", and Yes morphs you. Right-click on a mob opens its page. With the left button you can drag the scroll bar, and a left-click on a related mob's square opens that mob's page. A middle-click does nothing.
```

- [x] **Step 7: Check and commit.** Run `./gradlew spotlessApply`, the tests of Step 4 (all pass), then `./gradlew build` and
  `./gradlew runData`. Stage, then commit: `fix(morph): use Minecraft's mouse button numbers in the library`.

> **As built (`b0b7214`):** diverged — the review's fixes to `InputNumbersTest` (exact line numbers, `getOrCreate`, its limits in the Javadoc) and one reworded sentence in the api-notes came in the next commit; reason: the review's Minor findings.

### Task 2: One look at the real screens

**Files:** none kept. A temporary edit of `src/pictures/java/io/github/willrieske/spellcraft/pictures/PictureSession.java`.

- [x] **Step 1: Drive the clicks.** For the picture run only, make the library scene call the open screen's
  `mouseClicked(new MouseButtonEvent(x, y, new MouseButtonInfo(button, 0)), false)` and log the screen that is then on top:
  left on an owned mob (expect `ConfirmMorphScreen`), left on Yourself while in a shell (`ConfirmMorphScreen`), right on a mob
  (`MorphInfoScreen`), left on the scroll track (the scroll value changes), left on a related mob's square of the page (the
  heading changes).
- [x] **Step 2: Undo it.** `git checkout -- src/pictures`, and write the logged results in the pull request.

> **As built (`b0b7214`):** matches plan.

## Divergence index

<!-- generated by plan_map.py --write-index; do not edit -->

| Task | SHA | Divergence |
|---|---|---|
| 1 | `b0b7214` | the review's fixes to `InputNumbersTest` (exact line numbers, `getOrCreate`, its limits in the Javadoc) and one reworded sentence in the api-notes came in the next commit; reason: the review's Minor findings. |
