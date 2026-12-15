package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.inventing.Wallet;
import java.util.List;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

/** GameTests for the wallet: what it counts, what it takes and where the change goes. Inventing spec §7.4. */
public final class InventingWalletGameTests {
    /** Not instantiable: every member is static. */
    private InventingWalletGameTests() {}

    /** Registers every test of this class. */
    static void registerAll() {
        SpellcraftGameTests.add(
                SHARED,
                "inventing_wallet_covers_loose_items_and_blocks",
                InventingWalletGameTests::coversLooseItemsAndBlocks);
        SpellcraftGameTests.add(SHARED, "inventing_wallet_pays_loose_first", InventingWalletGameTests::paysLooseFirst);
        SpellcraftGameTests.add(
                SHARED, "inventing_wallet_pays_a_block_with_change", InventingWalletGameTests::paysABlockWithChange);
        SpellcraftGameTests.add(
                SHARED, "inventing_wallet_change_drops_when_full", InventingWalletGameTests::changeDropsWhenFull);
        SpellcraftGameTests.add(
                SHARED, "inventing_wallet_cannot_pay_takes_nothing", InventingWalletGameTests::cannotPayTakesNothing);
    }

    /** A survival player with an empty inventory. */
    private static ServerPlayer payer(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        player.getInventory().clearContent();
        return player;
    }

    /** Puts {@code count} of {@code item} in the player's inventory. */
    private static void give(ServerPlayer player, Item item, int count) {
        player.getInventory().add(new ItemStack(item, count));
    }

    /** How many of {@code item} the player's inventory holds. */
    private static int count(ServerPlayer player, Item item) {
        return player.getInventory().countItem(item);
    }

    /**
     * When the inventory holds loose items and blocks, covers should count a block as nine loose items, and say no
     * when the total is short.
     *
     * <p>Method under test: {@link Wallet#covers}
     */
    static void coversLooseItemsAndBlocks(GameTestHelper helper) {
        // Arrange: 3 loose and 2 blocks are worth 3 + 18 = 21
        ServerPlayer player = payer(helper);
        give(player, Items.EMERALD, 3);
        give(player, Items.EMERALD_BLOCK, 2);
        Inventory inventory = player.getInventory();

        // Act & Assert
        helper.assertTrue(Wallet.covers(inventory, Items.EMERALD, Items.EMERALD_BLOCK, 21), "21 is covered");
        helper.assertFalse(Wallet.covers(inventory, Items.EMERALD, Items.EMERALD_BLOCK, 22), "22 is not");
        helper.assertTrue(Wallet.covers(inventory, Items.EMERALD, Items.EMERALD_BLOCK, 0), "nothing owed is covered");
        helper.succeed();
    }

    /**
     * When the player holds enough loose items, pay should take only loose items and leave the blocks.
     *
     * <p>Method under test: {@link Wallet#pay}
     */
    static void paysLooseFirst(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = payer(helper);
        give(player, Items.EMERALD, 5);
        give(player, Items.EMERALD_BLOCK, 1);

        // Act
        boolean paid = Wallet.pay(player, Items.EMERALD, Items.EMERALD_BLOCK, 4);

        // Assert
        helper.assertTrue(paid, "paid");
        helper.assertValueEqual(count(player, Items.EMERALD), 1, "four loose emeralds taken");
        helper.assertValueEqual(count(player, Items.EMERALD_BLOCK), 1, "the block stays");
        helper.succeed();
    }

    /**
     * When the player holds only blocks, pay should take one block and give the change back as loose items.
     *
     * <p>Method under test: {@link Wallet#pay}
     */
    static void paysABlockWithChange(GameTestHelper helper) {
        // Arrange: 5 owed from two blocks is one block (9) and 4 change
        ServerPlayer player = payer(helper);
        give(player, Items.EMERALD_BLOCK, 2);

        // Act
        boolean paid = Wallet.pay(player, Items.EMERALD, Items.EMERALD_BLOCK, 5);

        // Assert
        helper.assertTrue(paid, "paid");
        helper.assertValueEqual(count(player, Items.EMERALD_BLOCK), 1, "one block taken");
        helper.assertValueEqual(count(player, Items.EMERALD), 4, "the change is back as loose emeralds");
        helper.succeed();
    }

    /**
     * When the change does not fit in the inventory, pay should drop it at the player's feet.
     *
     * <p>Method under test: {@link Wallet#pay}
     */
    static void changeDropsWhenFull(GameTestHelper helper) {
        // Arrange: two blocks in the first slot and dirt in every other slot; the single block left after paying keeps
        // its slot, so the change has no room
        ServerPlayer player = payer(helper);
        MockPlayers.moveIntoTest(helper, player);
        Inventory inventory = player.getInventory();
        inventory.setItem(0, new ItemStack(Items.EMERALD_BLOCK, 2));
        for (int slot = 1; slot < Inventory.INVENTORY_SIZE; slot++) {
            inventory.setItem(slot, new ItemStack(Items.DIRT, 64));
        }

        // Act: 7 owed is one block and 2 change
        boolean paid = Wallet.pay(player, Items.EMERALD, Items.EMERALD_BLOCK, 7);

        // Assert
        List<ItemEntity> dropped = helper.getLevel()
                .getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(3.0));
        helper.assertTrue(paid, "paid");
        helper.assertValueEqual(count(player, Items.EMERALD_BLOCK), 1, "one block taken");
        helper.assertValueEqual(count(player, Items.EMERALD), 0, "the change is not in the inventory");
        helper.assertTrue(
                dropped.stream()
                        .map(ItemEntity::getItem)
                        .anyMatch(stack -> stack.is(Items.EMERALD) && stack.getCount() == 2),
                "the change of 2 dropped at the player's feet");
        dropped.forEach(ItemEntity::discard);
        helper.succeed();
    }

    /**
     * When the player cannot pay, pay should say so and take nothing: not with loose items alone, and not with loose
     * items and blocks that are together still short.
     *
     * <p>Method under test: {@link Wallet#pay}
     */
    static void cannotPayTakesNothing(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = payer(helper);
        give(player, Items.EMERALD, 3);

        // Act
        boolean paid = Wallet.pay(player, Items.EMERALD, Items.EMERALD_BLOCK, 4);

        // Assert
        helper.assertFalse(paid, "not paid");
        helper.assertValueEqual(count(player, Items.EMERALD), 3, "nothing taken");

        // Arrange: 3 loose and 1 block are worth 12, against 13 owed
        give(player, Items.EMERALD_BLOCK, 1);

        // Act
        boolean paidWithBlocks = Wallet.pay(player, Items.EMERALD, Items.EMERALD_BLOCK, 13);

        // Assert
        helper.assertFalse(paidWithBlocks, "not paid when loose items and blocks are still short");
        helper.assertValueEqual(count(player, Items.EMERALD), 3, "no loose item taken");
        helper.assertValueEqual(count(player, Items.EMERALD_BLOCK), 1, "no block taken");
        helper.succeed();
    }
}
