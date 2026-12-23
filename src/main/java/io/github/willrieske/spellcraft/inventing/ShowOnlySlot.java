package io.github.willrieske.spellcraft.inventing;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * A slot that only shows. Nothing can be taken from it, put into it or cloned from it by any of vanilla's clicks. All
 * three overrides are needed: every take asks {@code mayPickup} first, except the middle-click clone a creative
 * player has, which asks only {@code safeClone}.
 *
 * <p>Inventing spec §2.7.
 */
public final class ShowOnlySlot extends Slot {
    /**
     * Makes a slot that only shows.
     *
     * @param container the container that holds the shown stack
     * @param index the stack's index in the container
     * @param x the slot's x position in the screen
     * @param y the slot's y position in the screen
     */
    public ShowOnlySlot(Container container, int index, int x, int y) {
        super(container, index, x, y, Section.RESULT);
    }

    /** Refuses every take: nobody may pick the shown stack up. */
    @Override
    public boolean mayPickup(Player player) {
        return false;
    }

    /** Refuses every put: nobody may place a stack here. */
    @Override
    public boolean mayPlace(ItemStack stack) {
        return false;
    }

    /** Refuses the creative middle-click clone: it gives an empty stack. */
    @Override
    public ItemStack safeClone(Player player) {
        return ItemStack.EMPTY;
    }
}
