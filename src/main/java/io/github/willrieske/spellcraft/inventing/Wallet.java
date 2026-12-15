package io.github.willrieske.spellcraft.inventing;

import io.github.willrieske.spellcraft.inventing.rules.Payment;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Counts and takes a price from a player's inventory, in loose items and blocks of nine. The rule for what to take
 * is {@link Payment}; this only moves the items.
 *
 * <p>Inventing spec §7.4.
 */
public final class Wallet {
    /** Not instantiable: every member is static. */
    private Wallet() {}

    /** How many of {@code item} the inventory holds, in every slot. */
    private static long count(Inventory inventory, Item item) {
        long count = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.is(item)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    /** Takes {@code amount} of {@code item} from the inventory, from the first slots that hold it. */
    private static void remove(Inventory inventory, Item item, long amount) {
        long left = amount;
        for (int slot = 0; slot < inventory.getContainerSize() && left > 0; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.is(item)) {
                int taken = (int) Math.min(left, stack.getCount());
                stack.shrink(taken);
                left -= taken;
            }
        }
    }

    /**
     * Whether the inventory's loose items and blocks are worth {@code owed}.
     *
     * @param inventory the inventory to count
     * @param loose the loose item (an emerald or a netherite ingot)
     * @param block the block of nine loose items
     * @param owed the price, in loose items
     * @return true when the inventory covers the price
     */
    public static boolean covers(Inventory inventory, Item loose, Item block, long owed) {
        return Payment.plan(owed, count(inventory, loose), count(inventory, block))
                .isPresent();
    }

    /**
     * Takes {@code owed} from the player: loose items first, then blocks, with the change given back as loose items
     * (dropped at the player's feet when they do not fit).
     *
     * @param player the player who pays
     * @param loose the loose item (an emerald or a netherite ingot)
     * @param block the block of nine loose items
     * @param owed the price, in loose items
     * @return true when the price was taken; false, with nothing taken, when the player cannot pay
     */
    public static boolean pay(ServerPlayer player, Item loose, Item block, long owed) {
        Inventory inventory = player.getInventory();
        Optional<Payment.Take> plan = Payment.plan(owed, count(inventory, loose), count(inventory, block));
        if (plan.isEmpty()) {
            return false;
        }
        remove(inventory, loose, plan.get().loose());
        remove(inventory, block, plan.get().blocks());
        long change = plan.get().change();
        while (change > 0) {
            int given = (int) Math.min(change, loose.getDefaultMaxStackSize());
            inventory.placeItemBackInInventory(new ItemStack(loose, given), Prediction.SERVER_ONLY);
            change -= given;
        }
        return true;
    }
}
