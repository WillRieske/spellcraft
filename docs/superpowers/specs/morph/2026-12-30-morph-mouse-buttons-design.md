# Spellcraft: Morph, the mouse buttons of the library and the info page (design)

**Date:** 2026-12-30
**Status:** implemented 2026-12-30 via `2026-12-30-morph-mouse-buttons.md`
**Target:** Minecraft Java 26.4.1, NeoForge 26.4.1.5-beta, Java 25, ModDevGradle
**Amends:** nothing. It makes the code do what these say: §4.10 and §4.11 of [`2026-11-13-morph-core-design.md`](2026-11-13-morph-core-design.md)
("the core spec") and §2.5 of [`2026-12-25-morph-part-5-design.md`](2026-12-25-morph-part-5-design.md) ("the P5 spec").

## Summary

In the Morph Library, a left-click on a mob should ask "Are You Sure?" and a right-click should open the mob's page. Today a
left-click opens the page and a right-click does nothing, so nobody can morph from the library. The scroll bar cannot be
dragged either, and the squares of related mobs on a page do not open. Two Morph screens compare the mouse button with 0 for
left and 1 for right, but Minecraft uses 1 for left and 3 for right. The fix uses Minecraft's names for the buttons, and a
test refuses raw numbers from now on.

## Key terms

| Term | Meaning |
|---|---|
| **Button number** | The whole number Minecraft puts in a click event to say which mouse button was pressed. |
| **Container button** | A different number, sent to the server for a click on an item slot: 0 for left, 1 for right. |

## 1. What goes wrong

| Button | Minecraft's number (`InputConstants.java:149-151`) | What the screens assume |
|---|---|---|
| Left | 1 | 0 |
| Middle | 2 | not used |
| Right | 3 | 1 |

- `MorphLibraryScreen.mouseClicked` compares `event.button()` with 0 (scroll bar, morph) and with 1 (page).
- `MorphInfoScreen.mouseClicked` compares it with 0 (related-mob squares).

**Not caused by the port.** Minecraft 26.3 had the same numbers (26.3.0.23 `InputConstants.java:148-150`), and the port commit
0ec1caf left these lines alone. The comparisons have been wrong since they were written (8981199, 8bd81d9 and 0bd5926, 20 to 26
December 2026). The first releases with the library, 1.4.0 and 1.5.0, have the fault. `docs/api-notes.md` §28 already said that
left is 1.

The compiler cannot see this: both are plain `int`s.

**The rest of `src/`** was searched on 2026-12-30 for button, key, scancode and modifier numbers. Nothing else is wrong:

- `InventingScreen.mouseClicked` uses `InputConstants.MOUSE_BUTTON_LEFT`, and every `KeyMapping` uses `InputConstants.KEY_*`.
- `InventingScreen.slotClicked` compares with 0, which is right: `AbstractContainerScreen.getContainerClickButton` (`:330-336`)
  turns left into container button 0 and right into 1. The GameTests that click slots send container buttons too.

## 2. The fix

1. **Library.** A package-private static method `MorphLibraryScreen.clickOf(int button, boolean onTrack)` says what a click
   asks for: `DRAG` (left, on a scroll track that can scroll), `MORPH` (left, elsewhere), `PAGE` (right), `NONE` (any other
   button). `onTrack` is true when
   the point is inside the track and the grid has more rows than it shows. `mouseClicked` acts on the answer. `NONE`, and every
   click that finds nothing to do, still goes to `super.mouseClicked` (the search box needs it).
2. **Info page.** The one comparison becomes `InputConstants.MOUSE_BUTTON_LEFT`. Nothing else changes there, because the
   Morph Movement branch edits the same class.

## 3. Decisions

| # | Decision | Why |
|---|---|---|
| D1 | Compare with the `InputConstants` constants, not `event.isLeftMouse()`. | `InventingScreen` does so already, and `clickOf` takes a plain number, so a unit test can call it. |
| D2 | A static method for the library's decision. | A `Screen` cannot be built in a unit test: its constructor asks the running game for its font. |
| D3 | A test over the source files refuses raw numbers. | It covers the info page and any later screen, and it is the info page's only automatic check: CI has no screen. |

## 4. Tests

- `MorphLibraryScreenTest`: left on a track that scrolls drags; left elsewhere asks to morph; right opens the page, on the
  track or off it (no square lies under the track, so nothing opens there); middle and 0 (the old left) do nothing.
- `InputNumbersTest`: no Java file under `src/main` or `src/pictures` compares `button()`, `key()`, `input()`, `scancode()` or
  `modifiers()` with a number (either way round, or as the first case of a `switch`), or gives a `KeyMapping` a number. It names
  the file and line of each hit. The plain `int button` of `InventingScreen.slotClicked` is a container button and is not
  matched. A second test shows that the search finds each of these forms and lets the named constants through.
- Order: first `clickOf` is extracted with 0 and 1 as they are, and both tests are seen to fail; then the numbers change.
- **Not covered by a kept test:** that `mouseClicked` acts on `clickOf`'s answer and passes it the right `onTrack`. Once, by
  hand, the real client clicks the real screens through `Screen.mouseClicked` in a picture run: left on an owned mob and on
  Yourself, right on a mob, a press on the scroll track, and left on a related mob. Done on
  2026-12-30 at b0b7214: each did what §4.10, §4.11 and P5 §2.5 say, and the middle button did nothing.
- Whether the clicks feel right stays with the tester.

## 5. Documents

- `docs/api-notes.md` §28 gets the middle and right numbers and the difference from container buttons.
- `docs/playtest-checklist.md`, "Morph (Part 2: scroll, library, collecting, the grid)", gets one item for all the clicks,
  beside the items on left-click, right-click and the track, which must be done again.
- No picture and no version change: nothing looks different, and a release is a separate branch.
