package io.github.willrieske.spellcraft.morph;

import io.github.willrieske.spellcraft.Spellcraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.gamerules.GameRules;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** The rules for a player's extra stacks: hand them back when the shape does not take them, and what death does. */
@EventBusSubscriber(modid = Spellcraft.MODID)
public final class ShellGear {
    private ShellGear() {}

    /**
     * Settles a living player at the end of its tick. Low priority, after {@code Morphing}'s check.
     *
     * @param event the end of any entity's tick
     */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onPlayerTick(EntityTickEvent.Post event) {
        if (event.getEntity().level().isClientSide()) {
            return;
        }
        if (event.getEntity() instanceof ServerPlayer player
                && player.isAlive()
                && player.hasData(MorphAttachments.EXTRA_GEAR)) {
            settle(player);
        }
    }

    /**
     * Hands back every extra stack the present shape does not take: to the inventory, or to the ground at the player's
     * feet when no slot is free. A player whose state names a mob but who sits in no shell yet is left alone:
     * {@code Morphing}'s check settles that first. Morph Part 4 spec D2.
     *
     * @param player the player
     */
    public static void settle(ServerPlayer player) {
        if (player.hasData(MorphAttachments.MORPH_STATE) && Shells.shellOf(player) == null) {
            return;
        }
        ExtraGear gear = player.getData(MorphAttachments.EXTRA_GEAR);
        for (int slot = 0; slot < ExtraGear.SIZE; slot++) {
            ItemStack stack = gear.get(slot);
            if (!stack.isEmpty() && !ExtraSlots.takes(player, slot, stack)) {
                gear.set(slot, ItemStack.EMPTY);
                giveBack(player, stack);
            }
        }
    }

    /** {@code Inventory.add} deletes what does not fit for a creative player, so it is asked only when a slot is free. */
    private static void giveBack(ServerPlayer player, ItemStack stack) {
        if (player.getInventory().getFreeSlot() >= 0) {
            player.getInventory().add(stack);
        }
        if (!stack.isEmpty()) { // add leaves in the stack what did not fit
            // Not Player.drop: a listener that cancels its ItemTossEvent would delete a stack that is no longer in any
            // slot. The item is spawned directly, so nothing can cancel it.
            ItemEntity drop = player.createItemStackToDrop(stack, false, false);
            if (drop != null) {
                player.level().addFreshEntity(drop);
            }
        }
    }

    /**
     * Empties the three stacks without handing them anywhere: they are destroyed. Morph Part 4 spec D5.
     *
     * @param player the player
     */
    public static void destroy(Player player) {
        player.getExistingData(MorphAttachments.EXTRA_GEAR).ifPresent(gear -> {
            for (int slot = 0; slot < ExtraGear.SIZE; slot++) {
                gear.set(slot, ItemStack.EMPTY);
            }
        });
    }

    /**
     * A death without {@code keepInventory}: the stacks join the player's drops, as the inventory does, and one with
     * Curse of Vanishing is destroyed. Lowest priority and not for canceled drops: those stay in the copied attachment
     * and settle returns them to the respawned player. Morph Part 4 spec (Death).
     *
     * @param event the drops of a dying living entity
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || !player.hasData(MorphAttachments.EXTRA_GEAR)
                || player.level().getGameRules().get(GameRules.KEEP_INVENTORY)) {
            return;
        }
        ExtraGear gear = player.getData(MorphAttachments.EXTRA_GEAR);
        for (int slot = 0; slot < ExtraGear.SIZE; slot++) {
            ItemStack stack = gear.get(slot);
            gear.set(slot, ItemStack.EMPTY);
            if (!stack.isEmpty() && !EnchantmentHelper.has(stack, EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP)) {
                // As Inventory.dropAll makes its drops: scattered, no thrower. They join the event's drops, so a
                // listener that cancels the drops does not lose them (they stay in the attachment's copy instead).
                ItemEntity drop = player.createItemStackToDrop(stack, true, false);
                if (drop != null) {
                    event.getDrops().add(drop);
                }
            }
        }
    }
}
