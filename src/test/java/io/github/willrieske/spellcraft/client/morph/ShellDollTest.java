package io.github.willrieske.spellcraft.client.morph;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.willrieske.spellcraft.morph.ExtraGearContainer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.Slot;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Tests for {@link ShellDoll}. Morph Part 4 spec §4 ("Where they are drawn"), §7. */
class ShellDollTest {
    /** A slot whose container and activity the test chooses; the real extra slot needs a player. */
    private static final class TestSlot extends Slot {
        private final boolean active;

        TestSlot(Container container, boolean active) {
            super(container, 0, 77, 8, Slot.Section.EQUIPMENT);
            this.active = active;
        }

        @Override
        public boolean isActive() {
            return active;
        }
    }

    /** Tests for {@link ShellDoll#framed}. */
    @Nested
    class Framed {
        /**
         * When an extra gear slot is active (the shape has it), should it get a frame.
         *
         * <p>Method under test: {@link ShellDoll#framed}
         *
         * <p>Morph Part 4 spec §4 ("Where they are drawn").
         */
        @Test
        void anActiveExtraSlotIsFramed() {
            // Arrange
            Slot slot = new TestSlot(new ExtraGearContainer(null), true);

            // Act & Assert
            assertThat(ShellDoll.framed(slot)).isTrue();
        }

        /**
         * When an extra gear slot is inactive (the shape lacks it), should it get no frame: a frame with nothing in
         * it would offer a slot that takes nothing.
         *
         * <p>Method under test: {@link ShellDoll#framed}
         *
         * <p>Morph Part 4 spec §4 ("Where they are drawn").
         */
        @Test
        void anInactiveExtraSlotIsNotFramed() {
            // Arrange
            Slot slot = new TestSlot(new ExtraGearContainer(null), false);

            // Act & Assert
            assertThat(ShellDoll.framed(slot)).isFalse();
        }

        /**
         * When a slot is an ordinary one, active or not, should it get no frame from here: vanilla's background draws
         * its own.
         *
         * <p>Method under test: {@link ShellDoll#framed}
         *
         * <p>Morph Part 4 spec §4 ("Where they are drawn").
         */
        @Test
        void anOrdinarySlotIsNotFramed() {
            // Arrange
            Container ordinary = new SimpleContainer(1);

            // Act & Assert
            assertThat(ShellDoll.framed(new TestSlot(ordinary, true))).isFalse();
            assertThat(ShellDoll.framed(new TestSlot(ordinary, false))).isFalse();
        }
    }
}
