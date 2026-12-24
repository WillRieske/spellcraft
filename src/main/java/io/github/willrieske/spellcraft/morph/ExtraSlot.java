package io.github.willrieske.spellcraft.morph;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.jspecify.annotations.Nullable;

/**
 * One of the three extra slots at the end of a player's own menu. It shows only while the shape has it, takes what the
 * shape takes, and holds one item. Morph Part 4 spec §4.
 */
public final class ExtraSlot extends Slot {
    /** The survival screen's positions (x, y), in {@link ExtraGear} order. */
    private static final int[][] SURVIVAL = {{77, 8}, {77, 26}, {77, 44}};

    /** The creative screen's positions (x, y), in {@link ExtraGear} order. */
    private static final int[][] CREATIVE = {{127, 6}, {127, 33}, {127, 20}};

    private final Player player;
    private final int gearIndex;

    /**
     * An extra slot.
     *
     * @param container the player's extra stacks
     * @param player the player whose menu it is in
     * @param gearIndex {@link ExtraGear#RIGHT_HELMET}, {@link ExtraGear#LEFT_HELMET} or {@link ExtraGear#MATCHING}
     */
    public ExtraSlot(ExtraGearContainer container, Player player, int gearIndex) {
        super(container, gearIndex, SURVIVAL[gearIndex][0], SURVIVAL[gearIndex][1], Slot.Section.EQUIPMENT);
        this.player = player;
        this.gearIndex = gearIndex;
    }

    /**
     * Which extra stack this slot shows.
     *
     * @return the index in {@link ExtraGear}
     */
    public int gearIndex() {
        return gearIndex;
    }

    /**
     * The x position of this slot in the creative inventory screen.
     *
     * @return pixels from the panel's left edge
     */
    public int creativeX() {
        return CREATIVE[gearIndex][0];
    }

    /**
     * The y position of this slot in the creative inventory screen.
     *
     * @return pixels from the panel's top edge
     */
    public int creativeY() {
        return CREATIVE[gearIndex][1];
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return ExtraSlots.takes(player, gearIndex, stack);
    }

    @Override
    public boolean isActive() {
        return ExtraSlots.has(player, gearIndex);
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    @Override
    public boolean mayPickup(Player taker) {
        ItemStack stack = getItem();
        boolean held = !stack.isEmpty()
                && !taker.isCreative()
                && EnchantmentHelper.has(stack, EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE);
        return !held && super.mayPickup(taker);
    }

    @Override
    public @Nullable Identifier getNoItemIcon() {
        return gearIndex == ExtraGear.MATCHING ? null : InventoryMenu.EMPTY_ARMOR_SLOT_HELMET;
    }

    @Override
    public @Nullable Component getNarrationName() {
        return Component.translatable(
                gearIndex == ExtraGear.MATCHING ? "narration.slot.name.body" : "narration.slot.name.head");
    }
}
