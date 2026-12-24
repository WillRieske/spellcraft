package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.ExtraSlotGameTests.countInMenu;
import static io.github.willrieske.spellcraft.gametest.ExtraSlotGameTests.extra;
import static io.github.willrieske.spellcraft.gametest.ExtraSlotGameTests.held;
import static io.github.willrieske.spellcraft.gametest.ExtraSlotGameTests.morphedInto;
import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.morph.ExtraGear;
import io.github.willrieske.spellcraft.morph.MorphAttachments;
import io.github.willrieske.spellcraft.morph.Morphing;
import io.github.willrieske.spellcraft.morph.ShellGear;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Every kind of click the menu takes, on the extra slots: nothing is lost and nothing doubled, counted over the menu,
 * the cursor and the dropped items (Morph Part 4 spec §4, The menu).
 */
final class ExtraSlotClickGameTests {
    private static final int RIGHT = MorphTestSupport.FIRST_EXTRA_SLOT + ExtraGear.RIGHT_HELMET;
    private static final int LEFT = MorphTestSupport.FIRST_EXTRA_SLOT + ExtraGear.LEFT_HELMET;
    private static final int OUTSIDE = -999;

    private ExtraSlotClickGameTests() {}

    /** Registers every test of this class; {@code SpellcraftGameTests} calls it once. */
    static void registerAll() {
        add("pickup_both_ways", ExtraSlotClickGameTests::pickupBothWays);
        add("swap_with_the_hotbar_and_the_offhand", ExtraSlotClickGameTests::swapWithTheHotbarAndTheOffhand);
        add("throw", ExtraSlotClickGameTests::throwOut);
        add("a_drag_over_two_slots", ExtraSlotClickGameTests::aDragOverTwoSlots);
        add("pickup_all", ExtraSlotClickGameTests::pickupAll);
        add("quick_move_on_a_binding_helmet", ExtraSlotClickGameTests::quickMoveOnABindingHelmet);
        add("taking_from_an_inactive_slot", ExtraSlotClickGameTests::takingFromAnInactiveSlot);
    }

    private static void add(String name, Consumer<GameTestHelper> body) {
        FangGameTests.addPadded(SHARED, "extra_click_" + name, body);
    }

    private static void click(
            AbstractContainerMenu menu, ServerPlayer player, int slot, int button, ContainerInput input) {
        menu.clicked(slot, button, input, player);
    }

    /**
     * When a stack is picked up from an extra slot and put down in another, should end in the other slot with the
     * cursor empty.
     *
     * <p>Method under test: {@code ExtraSlot} (PICKUP)
     *
     * <p>Morph Part 4 spec §4 (The menu).
     */
    static void pickupBothWays(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = morphedInto(helper, EntityTypes.WITHER);
        InventoryMenu menu = player.inventoryMenu;
        player.getData(MorphAttachments.EXTRA_GEAR).set(ExtraGear.RIGHT_HELMET, new ItemStack(Items.IRON_HELMET));

        // Act
        click(menu, player, RIGHT, 0, ContainerInput.PICKUP);
        int whileCarried = held(helper, player, Items.IRON_HELMET);
        boolean carriedIt = menu.getCarried().is(Items.IRON_HELMET);
        boolean sourceEmpty = extra(player, ExtraGear.RIGHT_HELMET).getItem().isEmpty();
        click(menu, player, LEFT, 0, ContainerInput.PICKUP);

        // Assert
        helper.assertTrue(carriedIt, "the cursor carries it");
        helper.assertTrue(sourceEmpty, "the source slot is empty while it is carried");
        helper.assertValueEqual(whileCarried, 1, "one helmet while carried");
        helper.assertTrue(
                extra(player, ExtraGear.LEFT_HELMET).getItem().is(Items.IRON_HELMET), "it is in the left slot");
        helper.assertTrue(menu.getCarried().isEmpty(), "the cursor is empty");
        helper.assertValueEqual(held(helper, player, Items.IRON_HELMET), 1, "one helmet at the end");
        helper.succeed();
    }

    /**
     * When an extra slot is swapped with a hotbar number and with the offhand, should exchange or move the stacks and
     * lose or double none.
     *
     * <p>Method under test: {@code ExtraSlot} (SWAP)
     *
     * <p>Morph Part 4 spec §4 (The menu).
     */
    static void swapWithTheHotbarAndTheOffhand(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = morphedInto(helper, EntityTypes.WITHER);
        InventoryMenu menu = player.inventoryMenu;
        ExtraGear gear = player.getData(MorphAttachments.EXTRA_GEAR);
        gear.set(ExtraGear.RIGHT_HELMET, new ItemStack(Items.IRON_HELMET));
        gear.set(ExtraGear.LEFT_HELMET, new ItemStack(Items.CHAINMAIL_HELMET));
        player.getInventory().setItem(0, new ItemStack(Items.GOLDEN_HELMET));

        // Act
        click(menu, player, RIGHT, 0, ContainerInput.SWAP);
        click(menu, player, LEFT, 40, ContainerInput.SWAP);

        // Assert
        helper.assertTrue(ExtraGear.of(player, ExtraGear.RIGHT_HELMET).is(Items.GOLDEN_HELMET), "the hotbar swap: in");
        helper.assertTrue(player.getInventory().getItem(0).is(Items.IRON_HELMET), "the hotbar swap: out");
        helper.assertTrue(ExtraGear.of(player, ExtraGear.LEFT_HELMET).isEmpty(), "the offhand swap: slot empty");
        helper.assertTrue(player.getInventory().getItem(40).is(Items.CHAINMAIL_HELMET), "the offhand swap: moved");
        helper.assertValueEqual(held(helper, player, Items.IRON_HELMET), 1, "one iron helmet");
        helper.assertValueEqual(held(helper, player, Items.GOLDEN_HELMET), 1, "one golden helmet");
        helper.assertValueEqual(held(helper, player, Items.CHAINMAIL_HELMET), 1, "one chainmail helmet");
        helper.succeed();
    }

    /**
     * When an extra slot's stack is thrown, should leave the slot empty and exist once, as a dropped item.
     *
     * <p>Method under test: {@code ExtraSlot} (THROW)
     *
     * <p>Morph Part 4 spec §4 (The menu).
     */
    static void throwOut(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = morphedInto(helper, EntityTypes.WITHER);
        InventoryMenu menu = player.inventoryMenu;
        player.getData(MorphAttachments.EXTRA_GEAR).set(ExtraGear.RIGHT_HELMET, new ItemStack(Items.LEATHER_HELMET));

        // Act
        click(menu, player, RIGHT, 0, ContainerInput.THROW);

        // Assert
        helper.assertTrue(ExtraGear.of(player, ExtraGear.RIGHT_HELMET).isEmpty(), "the slot is empty");
        helper.assertValueEqual(countInMenu(menu, Items.LEATHER_HELMET), 0, "none in the menu");
        helper.assertValueEqual(held(helper, player, Items.LEATHER_HELMET), 1, "one dropped item");
        helper.succeed();
    }

    /**
     * When two pumpkins on the cursor are dragged over both helmet slots, should put one in each (a slot holds one)
     * and leave nothing on the cursor.
     *
     * <p>Method under test: {@code ExtraSlot} (QUICK_CRAFT)
     *
     * <p>Morph Part 4 spec §4 (The menu).
     */
    static void aDragOverTwoSlots(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = morphedInto(helper, EntityTypes.WITHER);
        InventoryMenu menu = player.inventoryMenu;
        menu.setCarried(new ItemStack(Items.CARVED_PUMPKIN, 2));
        int start = AbstractContainerMenu.getQuickcraftMask(0, 0);
        int add = AbstractContainerMenu.getQuickcraftMask(1, 0);
        int end = AbstractContainerMenu.getQuickcraftMask(2, 0);

        // Act
        click(menu, player, OUTSIDE, start, ContainerInput.QUICK_CRAFT);
        click(menu, player, RIGHT, add, ContainerInput.QUICK_CRAFT);
        click(menu, player, LEFT, add, ContainerInput.QUICK_CRAFT);
        click(menu, player, OUTSIDE, end, ContainerInput.QUICK_CRAFT);

        // Assert
        helper.assertValueEqual(ExtraGear.of(player, ExtraGear.RIGHT_HELMET).getCount(), 1, "one in the right slot");
        helper.assertValueEqual(ExtraGear.of(player, ExtraGear.LEFT_HELMET).getCount(), 1, "one in the left slot");
        helper.assertTrue(menu.getCarried().isEmpty(), "the cursor is empty");
        helper.assertValueEqual(held(helper, player, Items.CARVED_PUMPKIN), 2, "two pumpkins in all");
        helper.succeed();
    }

    /**
     * When a double click gathers pumpkins on the cursor while one sits in an extra slot, should gather every pumpkin
     * once, none lost and none doubled.
     *
     * <p>Method under test: {@code ExtraSlot} (PICKUP_ALL)
     *
     * <p>Morph Part 4 spec §4 (The menu).
     */
    static void pickupAll(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = morphedInto(helper, EntityTypes.WITHER);
        InventoryMenu menu = player.inventoryMenu;
        player.getData(MorphAttachments.EXTRA_GEAR).set(ExtraGear.RIGHT_HELMET, new ItemStack(Items.CARVED_PUMPKIN));
        player.getInventory().setItem(9, new ItemStack(Items.CARVED_PUMPKIN, 5));
        menu.setCarried(new ItemStack(Items.CARVED_PUMPKIN));

        // Act
        click(menu, player, 10, 0, ContainerInput.PICKUP_ALL);

        // Assert
        helper.assertValueEqual(menu.getCarried().getCount(), 7, "the cursor gathered all seven");
        helper.assertValueEqual(held(helper, player, Items.CARVED_PUMPKIN), 7, "seven pumpkins in all");
        helper.succeed();
    }

    /**
     * When a survival player shift-clicks a Binding helmet in an extra slot, should leave it there.
     *
     * <p>Method under test: {@code ExtraSlot#mayPickup} (QUICK_MOVE)
     *
     * <p>Morph Part 4 spec §4 (The menu).
     */
    static void quickMoveOnABindingHelmet(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = morphedInto(helper, EntityTypes.WITHER);
        InventoryMenu menu = player.inventoryMenu;
        player.getData(MorphAttachments.EXTRA_GEAR)
                .set(ExtraGear.RIGHT_HELMET, ExtraSlotGameTests.cursed(helper, Items.IRON_HELMET));

        // Act
        click(menu, player, RIGHT, 0, ContainerInput.QUICK_MOVE);

        // Assert
        helper.assertTrue(ExtraGear.of(player, ExtraGear.RIGHT_HELMET).is(Items.IRON_HELMET), "it stays");
        helper.assertValueEqual(held(helper, player, Items.IRON_HELMET), 1, "one helmet");
        helper.succeed();
    }

    /**
     * When a wither rider changes back and, in the same tick before the hand-back, takes a helmet out of an extra
     * slot by a click and another by a shift-click, should keep both: none lost and none doubled, also after the
     * hand-back runs.
     *
     * <p>Method under test: {@code ExtraSlot} (PICKUP, QUICK_MOVE on an inactive slot)
     *
     * <p>Morph Part 4 spec §4 (The menu).
     */
    static void takingFromAnInactiveSlot(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = morphedInto(helper, EntityTypes.WITHER);
        InventoryMenu menu = player.inventoryMenu;
        ExtraGear gear = player.getData(MorphAttachments.EXTRA_GEAR);
        gear.set(ExtraGear.RIGHT_HELMET, new ItemStack(Items.IRON_HELMET));
        gear.set(ExtraGear.LEFT_HELMET, new ItemStack(Items.GOLDEN_HELMET));
        Morphing.changeBack(player);
        helper.assertFalse(extra(player, ExtraGear.RIGHT_HELMET).isActive(), "setup: the slot is inactive");

        // Act
        click(menu, player, RIGHT, 0, ContainerInput.PICKUP);
        click(menu, player, LEFT, 0, ContainerInput.QUICK_MOVE);
        ShellGear.settle(player);

        // Assert
        helper.assertTrue(menu.getCarried().is(Items.IRON_HELMET), "the click took the first");
        helper.assertTrue(ExtraGear.of(player, ExtraGear.LEFT_HELMET).isEmpty(), "the shift-click emptied the second");
        helper.assertValueEqual(held(helper, player, Items.IRON_HELMET), 1, "one iron helmet");
        helper.assertValueEqual(held(helper, player, Items.GOLDEN_HELMET), 1, "one golden helmet");
        helper.succeed();
    }
}
