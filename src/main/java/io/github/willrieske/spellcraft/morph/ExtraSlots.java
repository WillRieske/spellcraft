package io.github.willrieske.spellcraft.morph;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Which extra slots the shape a player is in has, and what each takes. Morph Part 4 spec §4. */
public final class ExtraSlots {
    private ExtraSlots() {}

    /**
     * Whether the player's present shape has a slot: a wither has the two helmet slots; an adult kind with matching
     * armor has the matching slot; nothing else has any.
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
                ? !shell.isBaby() && MatchingArmor.existsFor(shell.getType())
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
}
