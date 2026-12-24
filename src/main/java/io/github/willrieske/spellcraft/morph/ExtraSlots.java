package io.github.willrieske.spellcraft.morph;

import java.util.List;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Which extra slots the shape a player is in has, and what each takes. Morph Part 4 spec §4. */
public final class ExtraSlots {
    /** The menu index of the player's own helmet slot (vanilla's layout; the extra slots are found by class). */
    private static final int HELMET_MENU_INDEX = 5;

    private ExtraSlots() {}

    /**
     * Whether the player's present shape has a slot: a wither has the two helmet slots; an adult kind with matching
     * armor has the matching slot; nothing else has any. A wither never has the matching slot, even if a mod makes
     * armor for it: its body slot shows the right helmet, so a shape has one group of slots or the other, never both
     * (the creative screen puts the two groups in the same column).
     *
     * @param player the player
     * @param slot {@link ExtraGear#RIGHT_HELMET}, {@link ExtraGear#LEFT_HELMET} or {@link ExtraGear#MATCHING}
     * @return true if the slot exists now
     */
    public static boolean has(Player player, int slot) {
        Mob shell = Shells.shellOf(player);
        if (shell == null) {
            return false;
        }
        return slot == ExtraGear.MATCHING
                ? !(shell instanceof WitherBoss) && !shell.isBaby() && MatchingArmor.existsFor(shell.getType())
                : shell instanceof WitherBoss;
    }

    /**
     * Whether the slot exists now and takes the stack: a helmet slot takes what the player's own helmet slot takes;
     * the matching slot takes armor made for the shell's kind.
     *
     * @param player the player
     * @param slot the slot
     * @param stack the stack
     * @return true if it may stay there
     */
    public static boolean takes(Player player, int slot, ItemStack stack) {
        if (!has(player, slot)) {
            return false;
        }
        return slot == ExtraGear.MATCHING
                ? MatchingArmor.isFor(stack, Shells.shellOf(player).getType())
                : stack.canEquip(EquipmentSlot.HEAD, player);
    }

    /**
     * The three slots to append to a player's own menu, in {@link ExtraGear} order.
     *
     * @param owner the player whose menu it is
     * @return the slots
     */
    public static List<ExtraSlot> create(Player owner) {
        ExtraGearContainer container = new ExtraGearContainer(owner);
        return List.of(
                new ExtraSlot(container, owner, ExtraGear.RIGHT_HELMET),
                new ExtraSlot(container, owner, ExtraGear.LEFT_HELMET),
                new ExtraSlot(container, owner, ExtraGear.MATCHING));
    }

    /**
     * The menu index a shift-click on an inventory slot moves into: the matching slot when it is empty and takes the
     * stack; else a helmet slot (right, then left) when it is empty, takes the stack and the player's own helmet slot is
     * taken (vanilla fills that first). Only for clicked indices 9 to 44.
     *
     * @param menu the player's own menu
     * @param player the player
     * @param clicked the clicked menu index
     * @return the menu index to move into, or -1 for vanilla's rules
     */
    public static int target(InventoryMenu menu, Player player, int clicked) {
        if (clicked < 9 || clicked > 44) {
            return -1;
        }
        ItemStack stack = menu.slots.get(clicked).getItem();
        if (stack.isEmpty()) {
            return -1;
        }
        int matching = open(menu, player, ExtraGear.MATCHING, stack);
        if (matching >= 0) {
            return matching;
        }
        if (menu.slots.get(HELMET_MENU_INDEX).hasItem()) {
            for (int slot : new int[] {ExtraGear.RIGHT_HELMET, ExtraGear.LEFT_HELMET}) {
                int index = open(menu, player, slot, stack);
                if (index >= 0) {
                    return index;
                }
            }
        }
        return -1;
    }

    /** The menu index of the extra slot of that gear index when it is empty and takes the stack, else -1. */
    private static int open(InventoryMenu menu, Player player, int gearIndex, ItemStack stack) {
        for (int index = 0; index < menu.slots.size(); index++) {
            if (menu.slots.get(index) instanceof ExtraSlot extra && extra.gearIndex() == gearIndex) {
                return !extra.hasItem() && takes(player, gearIndex, stack) ? index : -1;
            }
        }
        return -1;
    }

    /**
     * The upper bound of the creative inventory packet's slot numbers: the slot number itself when it is an extra slot of
     * the menu, else vanilla's {@code last}.
     *
     * @param menu the player's own menu
     * @param slotNum the packet's slot number
     * @param last vanilla's bound (45)
     * @return the bound to compare the slot number with
     */
    public static int creativeBound(InventoryMenu menu, int slotNum, int last) {
        Slot slot = slotNum >= 0 && slotNum < menu.slots.size() ? menu.slots.get(slotNum) : null;
        return slot instanceof ExtraSlot ? slotNum : last;
    }
}
