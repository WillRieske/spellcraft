package io.github.willrieske.spellcraft.morph;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * The places of the three extra slots against vanilla's other slots and widgets, in both inventory screens. The vanilla
 * numbers are read from {@code InventoryMenu}, {@code CreativeModeInventoryScreen.showTab} and the screens' background
 * drawing (build/mc-src); a slot is 16 pixels wide and high. Morph Part 4 spec §4 ("Where they are drawn").
 */
class ExtraSlotLayoutTest {
    private static final int SLOT = 16;

    /** A rectangle: left, top, width, height. */
    private record Box(String name, int x, int y, int width, int height) {
        boolean overlaps(Box other) {
            return x < other.x + other.width
                    && other.x < x + width
                    && y < other.y + other.height
                    && other.y < y + height;
        }
    }

    private static Box slot(String name, int x, int y) {
        return new Box(name, x, y, SLOT, SLOT);
    }

    private static Box frame(String name, int x, int y) {
        return new Box(name, x - 1, y - 1, SLOT + 2, SLOT + 2);
    }

    private static ExtraSlot extra(int gear) {
        return new ExtraSlot(new ExtraGearContainer(null), null, gear);
    }

    /** Vanilla's survival screen: slots (x, y) and the doll box, the recipe book button. */
    private static List<Box> survivalVanilla() {
        List<Box> boxes = new ArrayList<>();
        boxes.add(slot("result", 154, 28));
        for (int i = 0; i < 4; i++) {
            boxes.add(slot("crafting " + i, 98 + (i % 2) * 18, 18 + (i / 2) * 18));
            boxes.add(slot("armor " + i, 8, 8 + i * 18));
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                boxes.add(slot("inventory " + row + "," + col, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            boxes.add(slot("hotbar " + col, 8 + col * 18, 142));
        }
        boxes.add(slot("offhand", 77, 62));
        boxes.add(new Box("doll", 26, 8, 49, 70));
        // The recipe book button sits at leftPos + 104, height / 2 - 22; the panel's top is (height - 166) / 2.
        boxes.add(new Box("recipe book button", 104, 61, 20, 18));
        return boxes;
    }

    /** Vanilla's creative inventory tab: slots (x, y) and the doll box. */
    private static List<Box> creativeVanilla() {
        List<Box> boxes = new ArrayList<>();
        for (int pos = 0; pos < 4; pos++) {
            boxes.add(slot("armor " + pos, 54 + (pos / 2) * 54, 6 + (pos % 2) * 27));
        }
        boxes.add(slot("offhand", 35, 20));
        for (int pos = 0; pos < 27; pos++) {
            boxes.add(slot("inventory " + pos, 9 + (pos % 9) * 18, 54 + (pos / 9) * 18));
        }
        for (int col = 0; col < 9; col++) {
            boxes.add(slot("hotbar " + col, 9 + col * 18, 112));
        }
        boxes.add(slot("destroy", 173, 112));
        boxes.add(new Box("doll", 73, 6, 32, 43));
        return boxes;
    }

    private static List<Box> extras(boolean creative, boolean asFrames) {
        List<Box> boxes = new ArrayList<>();
        for (int gear = 0; gear < ExtraGear.SIZE; gear++) {
            ExtraSlot extra = extra(gear);
            int x = creative ? extra.creativeX() : extra.x;
            int y = creative ? extra.creativeY() : extra.y;
            boxes.add(asFrames ? frame("extra " + gear, x, y) : slot("extra " + gear, x, y));
        }
        return boxes;
    }

    /** Tests for the survival screen. */
    @Nested
    class Survival {
        /**
         * When the survival screen draws the three extra slots with their frames, should no frame touch a vanilla slot,
         * the doll's box or the recipe book button (the frame is the slot grown by a pixel on every side).
         *
         * <p>Method under test: {@link ExtraSlot}
         *
         * <p>Morph Part 4 spec §4 ("Where they are drawn").
         */
        @Test
        void noFrameOverlapsAVanillaSlotOrWidget() {
            // Arrange
            List<Box> vanilla = survivalVanilla();

            // Act & Assert
            for (Box frame : extras(false, true)) {
                for (Box other : vanilla) {
                    assertThat(frame.overlaps(other))
                            .as(frame + " against " + other)
                            .isFalse();
                }
            }
        }

        /**
         * When two extra slots are drawn together, should their frames not overlap (the matching slot never comes with
         * the helmets, but the two helmets do).
         *
         * <p>Method under test: {@link ExtraSlot}
         *
         * <p>Morph Part 4 spec §4 ("Where they are drawn").
         */
        @Test
        void theTwoHelmetFramesDoNotOverlap() {
            // Arrange
            List<Box> frames = extras(false, true);

            // Act & Assert
            assertThat(frames.get(ExtraGear.RIGHT_HELMET).overlaps(frames.get(ExtraGear.LEFT_HELMET)))
                    .isFalse();
        }
    }

    /** Tests for the creative inventory tab. */
    @Nested
    class Creative {
        /**
         * When the creative inventory tab draws the extra slots with their frames, should no frame touch a vanilla
         * slot or the doll's box.
         *
         * <p>Method under test: {@link ExtraSlot#creativeX}
         *
         * <p>Morph Part 4 spec §4 ("Creative").
         */
        @Test
        void noFrameOverlapsAVanillaSlotOrTheDoll() {
            // Arrange
            List<Box> vanilla = creativeVanilla();

            // Act & Assert
            for (Box frame : extras(true, true)) {
                for (Box other : vanilla) {
                    assertThat(frame.overlaps(other))
                            .as(frame + " against " + other)
                            .isFalse();
                }
            }
        }

        /**
         * When a wither's two helmet slots are drawn together, should their frames not overlap.
         *
         * <p>Method under test: {@link ExtraSlot#creativeX}
         *
         * <p>Morph Part 4 spec §4 ("Creative").
         */
        @Test
        void theTwoHelmetFramesDoNotOverlap() {
            // Arrange
            List<Box> frames = extras(true, true);

            // Act & Assert
            assertThat(frames.get(ExtraGear.RIGHT_HELMET).overlaps(frames.get(ExtraGear.LEFT_HELMET)))
                    .isFalse();
        }

        /**
         * When the creative tab lays out the matching slot, should it overlap both helmet slots: they share a column.
         * That is allowed only because a shape never has both groups ({@code ExtraSlots.has}: a wither has the
         * helmets and never the matching slot; the game test {@code extra_slot_a_shape_has_one_group_of_slots} and
         * {@code extra_slot_a_wither_has_no_matching_slot_for_modded_armor} hold that). If this fails because the
         * places moved apart, the rule may be relaxed; if it passes, the rule must stay.
         *
         * <p>Method under test: {@link ExtraSlot#creativeX}
         *
         * <p>Morph Part 4 spec §4 ("Creative").
         */
        @Test
        void theMatchingSlotSharesAColumnWithTheHelmets() {
            // Arrange
            List<Box> slots = extras(true, false);

            // Act & Assert
            assertThat(slots.get(ExtraGear.MATCHING).overlaps(slots.get(ExtraGear.RIGHT_HELMET)))
                    .isTrue();
            assertThat(slots.get(ExtraGear.MATCHING).overlaps(slots.get(ExtraGear.LEFT_HELMET)))
                    .isTrue();
        }
    }
}
