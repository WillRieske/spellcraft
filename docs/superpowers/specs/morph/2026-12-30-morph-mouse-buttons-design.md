# Spellcraft: Morph, the mouse buttons of the library and the info page (design)

**Date:** 2026-12-30
**Status:** approved
**Target:** Minecraft Java 26.4.1, NeoForge 26.4.1.5-beta, Java 25, ModDevGradle
**Amends:** nothing. It restores §4.10 and §4.11 of [`2026-11-13-morph-core-design.md`](2026-11-13-morph-core-design.md)
("the core spec") and §2.5 of [`2026-12-25-morph-part-5-design.md`](2026-12-25-morph-part-5-design.md) ("the P5 spec").

## Summary

In the Morph Library, a left-click on a mob should ask "Are You Sure?" and a right-click should open the mob's page. Since
the port to Minecraft 26.4.1, a left-click opens the page and a right-click does nothing, so nobody can morph from the
library. Minecraft changed the numbers it gives the mouse buttons, and two Morph screens still compare with the old
numbers. The fix uses Minecraft's names for the buttons, and a test refuses raw numbers from now on.

## Key terms

| Term | Meaning |
|---|---|
| **Button number** | The whole number Minecraft puts in a click event to say which mouse button was pressed. |
| **Container button** | A different number, sent to the server for a click on an item slot. It did not change. |

## 1. What goes wrong

| Button | Number on 26.3 | Number on 26.4.1 (`InputConstants.java:149-151`) |
|---|---|---|
| Left | 0 | 1 |
| Middle | 2 | 2 |
| Right | 1 | 3 |

- `MorphLibraryScreen.mouseClicked` compares `event.button()` with 0 (scroll bar, morph) and with 1 (page).
- `MorphInfoScreen.mouseClicked` compares it with 0 (related-mob squares).

The compiler cannot see this: both are plain `int`s.

**The rest of `src/`** was searched on 2026-12-30 for button, key, scancode and modifier numbers. Nothing else is wrong:

- `InventingScreen.mouseClicked` uses `InputConstants.MOUSE_BUTTON_LEFT`, and every `KeyMapping` uses `InputConstants.KEY_*`.
- `InventingScreen.slotClicked` compares with 0, which is right: `AbstractContainerScreen.getContainerClickButton` (`:330-336`)
  turns left into container button 0 and right into 1. The GameTests that click slots send container buttons too.

## 2. The fix

1. **Library.** A package-private static method `MorphLibraryScreen.clickOf(int button, boolean onTrack)` says what a click
   asks for: `DRAG` (left, on a scroll track that can scroll), `MORPH` (left, elsewhere), `PAGE` (right), `NONE` (any other
   button). `mouseClicked` acts on its answer; everything after that decision stays as it is.
2. **Info page.** The one comparison becomes `InputConstants.MOUSE_BUTTON_LEFT`. Nothing else changes there, because the
   Morph Movement branch edits the same class.

## 3. Decisions

| # | Decision | Why |
|---|---|---|
| D1 | Compare with the `InputConstants` constants, not `event.isLeftMouse()`. | `InventingScreen` does so already, and `clickOf` takes a plain number, so a unit test can call it. |
| D2 | A static method for the library's decision. | A `Screen` cannot be built in a unit test: its constructor asks the running game for its font. |
| D3 | A test over the source files refuses raw numbers. | It covers the info page and any later screen, and it is the only automatic check: CI has no screen. |

## 4. Tests

- `MorphLibraryScreenTest`: left on a track that scrolls drags; left elsewhere asks to morph; right opens the page, on the
  track or off it (no square lies under the track, so nothing opens there); middle and 0 (the old left) do nothing.
- `InputNumbersTest`: no Java file under `src/main` or `src/pictures` compares a button, key, scancode or modifier of an
  input event with a number, or gives a `KeyMapping` one. It names the file and line of each hit. A second test shows that
  the search finds the old faults and lets the named constants through.
- Both must fail on the old numbers.
- **Once, by hand, not kept:** the real client clicks the real screens through `Screen.mouseClicked` in a picture run.
- Whether the clicks feel right stays with the tester: a new item in `docs/playtest-checklist.md`, section "Port to Minecraft
  26.4.1".

## 5. Documents

- `docs/api-notes.md` §33 gets the numbering and the difference from container buttons.
- `docs/playtest-checklist.md` gets the item above.
- No picture and no version change: nothing looks different, and a release is a separate branch.
