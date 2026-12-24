package io.github.willrieske.spellcraft.morph;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * The three extra stacks of one player, seen as a {@link Container} for the player's menu. It holds only the player:
 * every read and write goes through the player's attachment as it is now, because loading and a respawn put another
 * {@link ExtraGear} in its place. Morph Part 4 spec D1.
 */
public final class ExtraGearContainer implements Container {
    private final Player player;

    /**
     * A view of a player's extra stacks.
     *
     * @param player the player
     */
    public ExtraGearContainer(Player player) {
        this.player = player;
    }

    @Override
    public int getContainerSize() {
        return ExtraGear.SIZE;
    }

    @Override
    public boolean isEmpty() {
        return player.getExistingData(MorphAttachments.EXTRA_GEAR)
                .map(ExtraGear::isEmpty)
                .orElse(true);
    }

    @Override
    public ItemStack getItem(int slot) {
        return ExtraGear.of(player, slot);
    }

    @Override
    public ItemStack removeItem(int slot, int count) {
        ItemStack live = ExtraGear.of(player, slot);
        return live.isEmpty() ? ItemStack.EMPTY : live.split(count);
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        ItemStack live = ExtraGear.of(player, slot);
        if (live.isEmpty()) {
            return ItemStack.EMPTY;
        }
        player.getData(MorphAttachments.EXTRA_GEAR).set(slot, ItemStack.EMPTY);
        return live;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (stack.isEmpty() && !player.hasData(MorphAttachments.EXTRA_GEAR)) {
            return; // writing nothing to a player with nothing attaches nothing
        }
        player.getData(MorphAttachments.EXTRA_GEAR).set(slot, stack);
    }

    @Override
    public void setChanged() {
        // nothing: the attachment is saved with the player
    }

    @Override
    public boolean stillValid(Player viewer) {
        return true;
    }

    @Override
    public void clearContent() {
        player.getExistingData(MorphAttachments.EXTRA_GEAR).ifPresent(gear -> {
            for (int slot = 0; slot < ExtraGear.SIZE; slot++) {
                gear.set(slot, ItemStack.EMPTY);
            }
        });
    }
}
