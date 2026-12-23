package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.inventing.InventingMenu;
import io.github.willrieske.spellcraft.inventing.ShowOnlySlot;
import io.github.willrieske.spellcraft.inventing.rules.Kind;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.level.GameType;

/**
 * GameTests that a slot that only shows gives nothing to any kind of click. Inventing spec §2.7. Every test has a
 * control that shows vanilla doing the thing when nothing stops it, so a pass means the refusal is real.
 */
public final class InventingSlotGameTests {
    /** Blank space around the test structure, so dropped items stay inside the test's search box. */
    private static final int PADDING = 8;

    /** How many ticks a test may run before it fails. */
    private static final int TICKS = 20;

    /** The slot number a click uses to mean "outside the window". */
    private static final int CLICKED_AWAY = AbstractContainerMenu.SLOT_CLICKED_OUTSIDE;

    /**
     * The slot under test in {@link SlotMenu} and the real menu's result slot; every scenario clicks it.
     */
    private static final int RESULT = InventingMenu.RESULT_SLOT;

    /** The first main-inventory slot in {@link SlotMenu} and in the real menu; empty in every scenario. */
    private static final int EMPTY_INVENTORY_SLOT = 3;

    /** Not instantiable: every member is static. */
    private InventingSlotGameTests() {}

    /** Registers every test of this class. */
    static void registerAll() {
        SpellcraftGameTests.add(
                SHARED,
                "inventing_slot_show_only_gives_nothing",
                TICKS,
                PADDING,
                InventingSlotGameTests::showOnlySlotGivesNothing);
        SpellcraftGameTests.add(
                SHARED,
                "inventing_slot_plain_gives_to_every_click",
                TICKS,
                PADDING,
                InventingSlotGameTests::plainSlotGivesToEveryClick);
        SpellcraftGameTests.add(
                SHARED,
                "inventing_slot_preview_gives_nothing",
                TICKS,
                PADDING,
                InventingSlotGameTests::previewGivesNothing);
    }

    /**
     * One player at one menu: a {@link SlotMenu} or the real {@link InventingMenu}.
     *
     * @param player the player who clicks
     * @param menu the menu they click in
     */
    private record Rig(ServerPlayer player, AbstractContainerMenu menu) {
        /** Sends one click to the menu as the player. */
        void click(int slot, int button, ContainerInput input) {
            menu.clicked(slot, button, input, player);
        }
    }

    /** Two filler slots (0 and 1), the slot under test (2, where the real result slot is), then the inventory. */
    private static final class SlotMenu extends AbstractContainerMenu {
        /** The container behind the slot under test. */
        final Container shown = new SimpleContainer(1);

        /** Builds the menu; {@code showOnly} picks the slot under test: a {@link ShowOnlySlot} or an ordinary one. */
        SlotMenu(Inventory inventory, boolean showOnly) {
            super(null, 1);
            addSlot(new Slot(new SimpleContainer(2), 0, 0, 0, Slot.Section.INPUT));
            addSlot(new Slot(new SimpleContainer(2), 1, 0, 0, Slot.Section.INPUT));
            addSlot(showOnly ? new ShowOnlySlot(shown, 0, 0, 0) : new Slot(shown, 0, 0, 0, Slot.Section.RESULT));
            addStandardInventorySlots(inventory, 0, 0);
        }

        /** Moves the slot under test's stack into the inventory, as a shift-click does. */
        @Override
        public ItemStack quickMoveStack(Player player, int index) {
            Slot slot = slots.get(index);
            if (index != RESULT || !slot.hasItem()) {
                return ItemStack.EMPTY;
            }
            ItemStack stack = slot.getItem();
            ItemStack moved = stack.copy();
            if (!moveItemStackTo(stack, RESULT + 1, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
            if (stack.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
            slot.onTake(player, moved);
            return moved;
        }

        /** The test menu is valid for every player, always. */
        @Override
        public boolean stillValid(Player player) {
            return true;
        }
    }

    /**
     * One way a player can click the slot.
     *
     * @param name what the click is, for the failure message
     * @param shown what the slot under test holds
     * @param carried what the cursor holds
     * @param hotbar what the first hotbar slot holds
     * @param plainSlotGives who vanilla lets take from an ordinary slot this way
     * @param clicks the clicks to send
     */
    private record Scenario(
            String name,
            ItemStack shown,
            ItemStack carried,
            ItemStack hotbar,
            Takers plainSlotGives,
            Consumer<Rig> clicks) {}

    /** Who gets something out of an ordinary slot with a given click. */
    private enum Takers {
        /** Every player does. */
        ANYONE,
        /** Only a player with unlimited materials does (the middle-click clone). */
        CREATIVE_ONLY,
        /** The click only matters on a slot that refuses pickup: vanilla then gathers from the other slots. */
        NO_ONE
    }

    /** A real copy of an invention, the stack every scenario puts in the slot under test. */
    private static ItemStack copy() {
        return InventingTestSupport.copy(Kind.MELEE, Items.STICK, Items.NETHERITE_SWORD, Map.of(), 100);
    }

    /** A stack of dirt. */
    private static ItemStack dirt(int count) {
        return new ItemStack(Items.DIRT, count);
    }

    /** A scenario that clicks the slot under test once, with {@code carried} on the cursor. */
    private static Scenario click(String name, ItemStack carried, int button, ContainerInput input) {
        return new Scenario(
                name, copy(), carried, ItemStack.EMPTY, Takers.ANYONE, rig -> rig.click(RESULT, button, input));
    }

    /** Sends a whole drag (start, add the slot under test, add an empty slot, end) of the given type. */
    private static void drag(Rig rig, int type) {
        rig.click(CLICKED_AWAY, AbstractContainerMenu.getQuickcraftMask(0, type), ContainerInput.QUICK_CRAFT);
        rig.click(RESULT, AbstractContainerMenu.getQuickcraftMask(1, type), ContainerInput.QUICK_CRAFT);
        rig.click(EMPTY_INVENTORY_SLOT, AbstractContainerMenu.getQuickcraftMask(1, type), ContainerInput.QUICK_CRAFT);
        rig.click(CLICKED_AWAY, AbstractContainerMenu.getQuickcraftMask(2, type), ContainerInput.QUICK_CRAFT);
    }

    /** Every vanilla way of clicking a slot (the branches of {@code AbstractContainerMenu.doClick}). */
    private static List<Scenario> scenarios() {
        ItemStack none = ItemStack.EMPTY;
        return List.of(
                click("left click", none, 0, ContainerInput.PICKUP),
                click("right click", none, 1, ContainerInput.PICKUP),
                click("left click holding another item", dirt(1), 0, ContainerInput.PICKUP),
                click("right click holding another item", dirt(1), 1, ContainerInput.PICKUP),
                new Scenario(
                        "left click holding a matching item",
                        dirt(1),
                        dirt(1),
                        none,
                        Takers.ANYONE,
                        rig -> rig.click(RESULT, 0, ContainerInput.PICKUP)),
                click("left click holding a bundle", new ItemStack(Items.BUNDLE), 0, ContainerInput.PICKUP),
                click("right click holding a bundle", new ItemStack(Items.BUNDLE), 1, ContainerInput.PICKUP),
                click("shift click", none, 0, ContainerInput.QUICK_MOVE),
                click("shift right click", none, 1, ContainerInput.QUICK_MOVE),
                click("number key onto an empty hotbar slot", none, 0, ContainerInput.SWAP),
                new Scenario(
                        "number key onto a full hotbar slot",
                        copy(),
                        none,
                        dirt(1),
                        Takers.ANYONE,
                        rig -> rig.click(RESULT, 0, ContainerInput.SWAP)),
                click("offhand key", none, Inventory.SLOT_OFFHAND, ContainerInput.SWAP),
                new Scenario(
                        "middle click",
                        copy(),
                        none,
                        none,
                        Takers.CREATIVE_ONLY,
                        rig -> rig.click(RESULT, 2, ContainerInput.CLONE)),
                click("drop key", none, 0, ContainerInput.THROW),
                click("drop-all key", none, 1, ContainerInput.THROW),
                new Scenario(
                        "double click on an empty slot holding a matching item",
                        dirt(1),
                        dirt(1),
                        none,
                        Takers.ANYONE,
                        rig -> rig.click(EMPTY_INVENTORY_SLOT, 0, ContainerInput.PICKUP_ALL)),
                new Scenario(
                        "double click on the slot holding a matching item",
                        dirt(1),
                        dirt(1),
                        none,
                        Takers.NO_ONE,
                        rig -> rig.click(RESULT, 0, ContainerInput.PICKUP_ALL)),
                new Scenario("left drag across the slot", dirt(1), dirt(2), none, Takers.ANYONE, rig -> drag(rig, 0)),
                new Scenario("right drag across the slot", dirt(1), dirt(2), none, Takers.ANYONE, rig -> drag(rig, 1)),
                new Scenario(
                        "middle drag across the slot",
                        dirt(1),
                        dirt(2),
                        none,
                        Takers.CREATIVE_ONLY,
                        rig -> drag(rig, 2)));
    }

    /** Builds a menu for the player with the scenario's stacks in place. */
    private static Rig rig(ServerPlayer player, Scenario scenario, boolean showOnly) {
        player.getInventory().clearContent();
        SlotMenu menu = new SlotMenu(player.getInventory(), showOnly);
        menu.shown.setItem(0, scenario.shown().copy());
        menu.setCarried(scenario.carried().copy());
        player.getInventory().setItem(0, scenario.hotbar().copy());
        return new Rig(player, menu);
    }

    /** How many of {@code item} a stack holds, counting what is inside a bundle. */
    private static int countIn(ItemStack stack, Item item) {
        int count = stack.is(item) ? stack.getCount() : 0;
        BundleContents inside = stack.get(DataComponents.BUNDLE_CONTENTS);
        if (inside != null) {
            count += inside.itemCopies()
                    .filter(held -> held.is(item))
                    .mapToInt(ItemStack::getCount)
                    .sum();
        }
        return count;
    }

    /** The items lying near the player. */
    private static List<ItemEntity> dropped(Rig rig) {
        return rig.player()
                .level()
                .getEntitiesOfClass(
                        ItemEntity.class, rig.player().getBoundingBox().inflate(PADDING / 2.0));
    }

    /** How many of {@code item} the player has outside the slot under test: cursor, inventory, bundles, the floor. */
    private static int outside(Rig rig, Item item) {
        int count = countIn(rig.menu().getCarried(), item);
        Inventory inventory = rig.player().getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            count += countIn(inventory.getItem(slot), item);
        }
        for (ItemEntity entity : dropped(rig)) {
            count += countIn(entity.getItem(), item);
        }
        return count;
    }

    /** Whether the scenario's clicks moved, copied or changed what the slot under test held. */
    private static boolean gave(Rig rig, Scenario scenario) {
        Item item = scenario.shown().getItem();
        int before = outside(rig, item);
        scenario.clicks().accept(rig);
        boolean slotChanged = !ItemStack.matches(rig.menu().getSlot(RESULT).getItem(), scenario.shown());
        boolean more = outside(rig, item) != before;
        dropped(rig).forEach(ItemEntity::discard);
        return slotChanged || more;
    }

    /** A survival player and a creative player, both inside the test's box. */
    private static List<ServerPlayer> players(GameTestHelper helper) {
        ServerPlayer survivor = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        ServerPlayer creator = MockPlayers.inLevel(helper, GameType.CREATIVE);
        MockPlayers.moveIntoTest(helper, survivor);
        MockPlayers.moveIntoTest(helper, creator);
        return List.of(survivor, creator);
    }

    /**
     * When a slot only shows, no kind of click should move, copy or change what it holds, in any game mode.
     *
     * <p>Method under test: {@link ShowOnlySlot}
     */
    static void showOnlySlotGivesNothing(GameTestHelper helper) {
        for (ServerPlayer player : players(helper)) {
            for (Scenario scenario : scenarios()) {
                helper.assertFalse(
                        gave(rig(player, scenario, true), scenario),
                        scenario.name() + " in " + player.gameMode().getName() + " took from a slot that only shows");
            }
        }
        helper.succeed();
    }

    /**
     * The control: when the same clicks go to an ordinary slot, they should take, copy or change what it holds, so
     * each scenario above really reaches the vanilla code it names.
     *
     * <p>Method under test: {@link ShowOnlySlot}
     */
    static void plainSlotGivesToEveryClick(GameTestHelper helper) {
        for (ServerPlayer player : players(helper)) {
            for (Scenario scenario : scenarios()) {
                boolean expected = switch (scenario.plainSlotGives()) {
                    case ANYONE -> true;
                    case CREATIVE_ONLY -> player.hasInfiniteMaterials();
                    case NO_ONE -> false;
                };
                helper.assertValueEqual(
                        gave(rig(player, scenario, false), scenario),
                        expected,
                        scenario.name() + " in " + player.gameMode().getName() + " on an ordinary slot");
            }
        }
        helper.succeed();
    }

    /**
     * When the real menu shows a preview, clicking the result slot in each of vanilla's ways should take nothing: the
     * preview stays, the book gains no page, and no invention is anywhere else, in survival and in creative.
     *
     * <p>Method under test: {@link AbstractContainerMenu#clicked}, through the result slot of {@link InventingMenu}
     */
    static void previewGivesNothing(GameTestHelper helper) {
        for (ServerPlayer player : players(helper)) {
            for (Scenario scenario : scenarios()) {
                // Arrange
                InventingTestSupport.Table table = InventingTestSupport.ready(player, "Sunblade");
                table.menu().setCarried(scenario.carried().copy());
                player.getInventory().setItem(0, scenario.hotbar().copy());
                ItemStack preview = table.preview().copy();
                helper.assertFalse(preview.isEmpty(), "the draft shows a preview");
                Item invention = preview.getItem();

                // Act: the same clicks, aimed at the real result slot
                Rig rig = new Rig(player, table.menu());
                scenario.clicks().accept(rig);
                table.menu().broadcastChanges();

                // Assert
                String where = scenario.name() + " in " + player.gameMode().getName();
                helper.assertTrue(ItemStack.matches(table.preview(), preview), where + ": the preview stays");
                helper.assertValueEqual(outside(rig, invention), 0, where + ": no invention outside the slot");
                helper.assertValueEqual(table.book().covers().size(), 0, where + ": no page");
                dropped(rig).forEach(ItemEntity::discard);
            }
        }
        helper.succeed();
    }
}
