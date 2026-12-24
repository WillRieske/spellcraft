package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.morph.ExtraGear;
import io.github.willrieske.spellcraft.morph.ExtraSlot;
import io.github.willrieske.spellcraft.morph.ExtraSlots;
import io.github.willrieske.spellcraft.morph.MatchingArmor;
import io.github.willrieske.spellcraft.morph.MorphAttachments;
import io.github.willrieske.spellcraft.morph.MorphEntry;
import io.github.willrieske.spellcraft.spell.Spell;
import io.github.willrieske.spellcraft.spell.Spells;
import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;

/**
 * The three extra slots at the end of a player's own menu: where they are, what they show and take, how a shift-click
 * moves a stack in and out, the creative packet, and the mount's screen (Morph Part 4 spec §4, The menu).
 */
final class ExtraSlotGameTests {
    private static final String KEEP_INVENTORY = "keep_inventory";

    private ExtraSlotGameTests() {}

    /** Registers every test of this class; {@code SpellcraftGameTests} calls it once. */
    static void registerAll() {
        add("the_menu_ends_with_three", ExtraSlotGameTests::theMenuEndsWithThree);
        add("written_through_the_menu_after_a_load", ExtraSlotGameTests::writtenThroughTheMenuAfterALoad);
        FangGameTests.addPadded(
                KEEP_INVENTORY,
                "extra_slot_written_through_the_menu_after_a_respawn",
                ExtraSlotGameTests::writtenThroughTheMenuAfterARespawn);
        add("reading_attaches_nothing", ExtraSlotGameTests::readingAttachesNothing);
        add("closed_to_the_wrong_item", ExtraSlotGameTests::closedToTheWrongItem);
        add("binding_stays_on", ExtraSlotGameTests::bindingStaysOn);
        add("shift_click_in", ExtraSlotGameTests::shiftClickIn);
        add("shift_click_in_wolf_armor", ExtraSlotGameTests::shiftClickInWolfArmor);
        add("shift_click_in_with_a_foreign_slot_ahead", ExtraSlotGameTests::shiftClickInWithAForeignSlotAhead);
        add("shift_click_out", ExtraSlotGameTests::shiftClickOut);
        add("shift_click_out_with_a_full_inventory", ExtraSlotGameTests::shiftClickOutWithAFullInventory);
        add("creative_may_set_an_extra_slot", ExtraSlotGameTests::creativeMaySetAnExtraSlot);
        add("the_mount_screen_stays_shut", ExtraSlotGameTests::theMountScreenStaysShut);
        add("a_shape_has_one_group_of_slots", ExtraSlotGameTests::aShapeHasOneGroupOfSlots);
        add("a_wither_has_no_matching_slot_for_modded_armor", ExtraSlotGameTests::aWitherHasNoMatchingSlot);
    }

    /** Registers {@code body} as the padded test {@code extra_slot_<name>}, in the shared batch. */
    private static void add(String name, Consumer<GameTestHelper> body) {
        FangGameTests.addPadded(SHARED, "extra_slot_" + name, body);
    }

    /** A survival player morphed into a fresh {@code type} mob, with Morphation. */
    static ServerPlayer morphedInto(GameTestHelper helper, EntityType<?> type) {
        ServerPlayer player = MorphTestSupport.morpher(helper);
        MorphTestSupport.morphed(helper, player, new MorphEntry(type, new CompoundTag()));
        return player;
    }

    /** A creative player morphed into a fresh {@code type} mob, with Morphation. */
    private static ServerPlayer creativeMorphedInto(GameTestHelper helper, EntityType<?> type) {
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.CREATIVE);
        MockPlayers.moveTo(helper, player, MorphTestSupport.HANG);
        GameTestSupport.whenDone(helper, player::discard);
        Spells.cast(player, Spells.MORPH, Spell.INFINITE.getAsInt());
        MorphTestSupport.morphed(helper, player, new MorphEntry(type, new CompoundTag()));
        return player;
    }

    static Slot extra(ServerPlayer player, int gearIndex) {
        return player.inventoryMenu.slots.get(MorphTestSupport.FIRST_EXTRA_SLOT + gearIndex);
    }

    /** How many of {@code item} the whole menu holds, counting each slot once. */
    static int countInMenu(AbstractContainerMenu menu, Item item) {
        int total = 0;
        for (Slot slot : menu.slots) {
            if (slot.getItem().is(item)) {
                total += slot.getItem().getCount();
            }
        }
        return total;
    }

    /**
     * How many of {@code item} exist around the player: in the whole menu, on the cursor and as dropped item entities
     * near the player. A click that loses or doubles a stack changes this number.
     */
    static int held(GameTestHelper helper, ServerPlayer player, Item item) {
        int total = countInMenu(player.inventoryMenu, item);
        ItemStack carried = player.inventoryMenu.getCarried();
        total += carried.is(item) ? carried.getCount() : 0;
        for (ItemEntity entity : helper.getLevel()
                .getEntitiesOfClass(ItemEntity.class, new AABB(player.blockPosition()).inflate(4.0, 6.0, 4.0))) {
            GameTestSupport.whenDone(helper, entity::discard);
            total += entity.getItem().is(item) ? entity.getItem().getCount() : 0;
        }
        return total;
    }

    static ItemStack cursed(GameTestHelper helper, Item item) {
        ItemStack stack = new ItemStack(item);
        stack.enchant(
                helper.getLevel()
                        .registryAccess()
                        .lookupOrThrow(Registries.ENCHANTMENT)
                        .getOrThrow(Enchantments.BINDING_CURSE),
                1);
        return stack;
    }

    /**
     * When a player's own menu is built, should end with three extra slots of gear 0, 1 and 2, after vanilla's 46.
     *
     * <p>Method under test: {@code ShellInventoryMenuMixin} (the constructor)
     *
     * <p>Morph Part 4 spec §4 (The menu).
     */
    static void theMenuEndsWithThree(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MorphTestSupport.player(helper);

        // Act
        var slots = player.inventoryMenu.slots;

        // Assert
        helper.assertValueEqual(
                slots.size(), MorphTestSupport.FIRST_EXTRA_SLOT + ExtraGear.SIZE, "the menu has 49 slots");
        for (int index = 0; index < MorphTestSupport.FIRST_EXTRA_SLOT; index++) {
            helper.assertFalse(slots.get(index) instanceof ExtraSlot, "slot " + index + " is vanilla's");
        }
        for (int gear = 0; gear < ExtraGear.SIZE; gear++) {
            helper.assertTrue(
                    slots.get(MorphTestSupport.FIRST_EXTRA_SLOT + gear) instanceof ExtraSlot,
                    "slot " + (MorphTestSupport.FIRST_EXTRA_SLOT + gear) + " is extra");
            helper.assertValueEqual(
                    ((ExtraSlot) slots.get(MorphTestSupport.FIRST_EXTRA_SLOT + gear)).gearIndex(),
                    gear,
                    "slot " + (MorphTestSupport.FIRST_EXTRA_SLOT + gear) + "'s gear");
        }
        helper.succeed();
    }

    /**
     * When a player's attachment is replaced by another object (as a load does) that holds a helmet, should show the
     * helmet in the slot and hold what is written through the slot in the new object, not the old one.
     *
     * <p>Method under test: {@link ExtraSlot} (through {@code ExtraGearContainer})
     *
     * <p>Morph Part 4 spec D1.
     */
    static void writtenThroughTheMenuAfterALoad(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = morphedInto(helper, EntityTypes.WITHER);
        ExtraGear old = player.getData(MorphAttachments.EXTRA_GEAR);
        ExtraGear loaded = new ExtraGear();
        loaded.set(ExtraGear.RIGHT_HELMET, new ItemStack(Items.IRON_HELMET));

        // Act
        player.setData(MorphAttachments.EXTRA_GEAR, loaded);
        extra(player, ExtraGear.LEFT_HELMET).setByPlayer(new ItemStack(Items.GOLDEN_HELMET));

        // Assert
        helper.assertTrue(extra(player, ExtraGear.RIGHT_HELMET).getItem().is(Items.IRON_HELMET), "the slot shows it");
        helper.assertTrue(loaded.get(ExtraGear.LEFT_HELMET).is(Items.GOLDEN_HELMET), "the new object holds the write");
        helper.assertTrue(old.get(ExtraGear.LEFT_HELMET).isEmpty(), "the old object holds nothing");
        helper.succeed();
    }

    /**
     * When a wither rider with a helmet dies with keepInventory and respawns, should show the helmet in the respawned
     * player's slot and hold a write through the other slot in the respawned player's own attachment.
     *
     * <p>Method under test: {@link ExtraSlot} (through {@code ExtraGearContainer})
     *
     * <p>Morph Part 4 spec D1.
     */
    static void writtenThroughTheMenuAfterARespawn(GameTestHelper helper) {
        GameRules rules = helper.getLevel().getGameRules();
        boolean saved = rules.get(GameRules.KEEP_INVENTORY);
        rules.set(GameRules.KEEP_INVENTORY, true, helper.getLevel().getServer());
        try {
            // Arrange
            ServerPlayer player = morphedInto(helper, EntityTypes.WITHER);
            player.getData(MorphAttachments.EXTRA_GEAR).set(ExtraGear.RIGHT_HELMET, new ItemStack(Items.IRON_HELMET));
            player.kill(helper.getLevel());

            // Act
            ServerPlayer respawned = MorphTestSupport.respawnAtTheStructure(helper, player);
            extra(respawned, ExtraGear.LEFT_HELMET).setByPlayer(new ItemStack(Items.GOLDEN_HELMET));

            // Assert
            helper.assertTrue(
                    extra(respawned, ExtraGear.RIGHT_HELMET).getItem().is(Items.IRON_HELMET), "the slot shows it");
            helper.assertTrue(
                    respawned
                            .getData(MorphAttachments.EXTRA_GEAR)
                            .get(ExtraGear.LEFT_HELMET)
                            .is(Items.GOLDEN_HELMET),
                    "the respawned player's own object holds the write");
        } finally {
            rules.set(GameRules.KEEP_INVENTORY, saved, helper.getLevel().getServer());
        }
        helper.succeed();
    }

    /**
     * When a fresh player's menu is read and broadcast, should attach nothing.
     *
     * <p>Method under test: {@code ExtraGearContainer} (reads)
     *
     * <p>Morph Part 4 spec D1.
     */
    static void readingAttachesNothing(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MorphTestSupport.player(helper);

        // Act
        player.inventoryMenu.broadcastChanges();
        extra(player, ExtraGear.MATCHING).getItem();
        extra(player, ExtraGear.RIGHT_HELMET).hasItem();

        // Assert
        helper.assertFalse(player.hasData(MorphAttachments.EXTRA_GEAR), "nothing is attached");
        helper.succeed();
    }

    /**
     * When a helmet is offered to the slot of a player in no shell, and of a wither rider, should be refused in the
     * first and taken in the second, which holds one item at most.
     *
     * <p>Method under test: {@link ExtraSlot#mayPlace}
     *
     * <p>Morph Part 4 spec §4 (The menu).
     */
    static void closedToTheWrongItem(GameTestHelper helper) {
        // Arrange
        ServerPlayer outside = MorphTestSupport.player(helper);
        ServerPlayer wither = morphedInto(helper, EntityTypes.WITHER);
        ItemStack helmet = new ItemStack(Items.IRON_HELMET);

        // Act and Assert
        helper.assertFalse(extra(outside, ExtraGear.RIGHT_HELMET).mayPlace(helmet), "no shell: refused");
        helper.assertFalse(extra(outside, ExtraGear.RIGHT_HELMET).isActive(), "no shell: not shown");
        helper.assertTrue(extra(wither, ExtraGear.RIGHT_HELMET).mayPlace(helmet), "wither: taken");
        helper.assertTrue(extra(wither, ExtraGear.RIGHT_HELMET).isActive(), "wither: shown");
        helper.assertFalse(extra(wither, ExtraGear.MATCHING).mayPlace(helmet), "wither: no matching slot");
        helper.assertValueEqual(extra(wither, ExtraGear.RIGHT_HELMET).getMaxStackSize(), 1, "one item at most");
        helper.succeed();
    }

    /**
     * When a helmet with Curse of Binding sits in an extra slot, should not be taken out in survival and be taken in
     * creative, as the armor slots do.
     *
     * <p>Method under test: {@link ExtraSlot#mayPickup}
     *
     * <p>Morph Part 4 spec §4 (The menu).
     */
    static void bindingStaysOn(GameTestHelper helper) {
        // Arrange
        ServerPlayer survival = morphedInto(helper, EntityTypes.WITHER);
        ServerPlayer creative = creativeMorphedInto(helper, EntityTypes.WITHER);
        survival.getData(MorphAttachments.EXTRA_GEAR).set(ExtraGear.RIGHT_HELMET, cursed(helper, Items.IRON_HELMET));
        survival.getData(MorphAttachments.EXTRA_GEAR).set(ExtraGear.LEFT_HELMET, new ItemStack(Items.IRON_HELMET));
        creative.getData(MorphAttachments.EXTRA_GEAR).set(ExtraGear.RIGHT_HELMET, cursed(helper, Items.IRON_HELMET));

        // Act and Assert
        helper.assertFalse(
                extra(survival, ExtraGear.RIGHT_HELMET).mayPickup(survival), "survival: the curse holds the helmet");
        helper.assertTrue(
                extra(survival, ExtraGear.LEFT_HELMET).mayPickup(survival), "survival: a plain helmet comes out");
        helper.assertTrue(extra(creative, ExtraGear.RIGHT_HELMET).mayPickup(creative), "creative: it comes out");
        helper.succeed();
    }

    /**
     * When a wither rider shift-clicks four helmets from the inventory one after another, should fill the own helmet
     * slot, then the right slot, then the left slot, and put the fourth in the hotbar; no stack is lost or doubled.
     *
     * <p>Method under test: {@code ShellInventoryMenuMixin} (quickMoveStack)
     *
     * <p>Morph Part 4 spec §4 (The menu).
     */
    static void shiftClickIn(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = morphedInto(helper, EntityTypes.WITHER);
        Inventory inventory = player.getInventory();
        for (int index = 9; index < 13; index++) {
            inventory.setItem(index, new ItemStack(Items.IRON_HELMET));
        }
        InventoryMenu menu = player.inventoryMenu;
        int before = countInMenu(menu, Items.IRON_HELMET);

        // Act
        for (int index = 9; index < 13; index++) {
            menu.quickMoveStack(player, index);
        }

        // Assert
        helper.assertValueEqual(before, 4, "setup: four helmets");
        helper.assertValueEqual(countInMenu(menu, Items.IRON_HELMET), 4, "four helmets afterwards");
        helper.assertTrue(menu.slots.get(5).getItem().is(Items.IRON_HELMET), "the own helmet slot has one");
        helper.assertTrue(extra(player, ExtraGear.RIGHT_HELMET).getItem().is(Items.IRON_HELMET), "the right has one");
        helper.assertTrue(extra(player, ExtraGear.LEFT_HELMET).getItem().is(Items.IRON_HELMET), "the left has one");
        helper.assertTrue(extra(player, ExtraGear.MATCHING).getItem().isEmpty(), "the matching slot is empty");
        for (int index = 9; index < 13; index++) {
            helper.assertTrue(menu.slots.get(index).getItem().isEmpty(), "nothing is left in slot " + index);
        }
        int hotbar = 0;
        for (int index = 36; index < 45; index++) {
            hotbar += menu.slots.get(index).getItem().is(Items.IRON_HELMET) ? 1 : 0;
        }
        helper.assertValueEqual(hotbar, 1, "the fourth is in the hotbar");
        helper.succeed();
    }

    /**
     * When a wolf rider shift-clicks wolf armor from the inventory, should put it in the matching slot; a second one
     * stays in the inventory; no stack is lost or doubled.
     *
     * <p>Method under test: {@code ShellInventoryMenuMixin} (quickMoveStack)
     *
     * <p>Morph Part 4 spec §4 (The menu).
     */
    static void shiftClickInWolfArmor(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = morphedInto(helper, EntityTypes.WOLF);
        player.getInventory().setItem(9, new ItemStack(Items.WOLF_ARMOR));
        player.getInventory().setItem(10, new ItemStack(Items.WOLF_ARMOR));
        InventoryMenu menu = player.inventoryMenu;

        // Act
        menu.quickMoveStack(player, 9);
        menu.quickMoveStack(player, 10);

        // Assert
        helper.assertValueEqual(countInMenu(menu, Items.WOLF_ARMOR), 2, "two armors afterwards");
        helper.assertTrue(
                extra(player, ExtraGear.MATCHING).getItem().is(Items.WOLF_ARMOR), "the matching slot has one");
        helper.assertTrue(menu.slots.get(9).getItem().isEmpty(), "nothing is left in the first source slot");
        helper.assertTrue(
                menu.slots.get(10).getItem().isEmpty(),
                "the second one left slot 10 (to the hotbar), not into the slot");
        helper.assertValueEqual(extra(player, ExtraGear.MATCHING).getItem().getCount(), 1, "one in the slot");
        helper.succeed();
    }

    /**
     * When another mod's slot sits ahead of the extra slots in the menu and a wolf rider shift-clicks wolf armor, should
     * still put it in the matching slot, found by its class, and leave the foreign slot empty.
     *
     * <p>Method under test: {@code ShellInventoryMenuMixin} (quickMoveStack)
     *
     * <p>Morph Part 4 spec §4 (The menu: slots are found by class, never by number).
     */
    static void shiftClickInWithAForeignSlotAhead(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = morphedInto(helper, EntityTypes.WOLF);
        // A second menu of its own: the player's ticking menu keeps lists that a hand-inserted slot would unbalance.
        InventoryMenu menu = new InventoryMenu(player.getInventory(), true, player);
        Slot foreign = new Slot(new SimpleContainer(1), 0, 0, 0, Slot.Section.EQUIPMENT);
        menu.slots.add(MorphTestSupport.FIRST_EXTRA_SLOT, foreign);
        player.getInventory().setItem(9, new ItemStack(Items.WOLF_ARMOR));

        // Act
        menu.quickMoveStack(player, 9);

        // Assert
        helper.assertTrue(foreign.getItem().isEmpty(), "the foreign slot is untouched");
        helper.assertTrue(ExtraGear.of(player, ExtraGear.MATCHING).is(Items.WOLF_ARMOR), "the matching slot has it");
        helper.assertValueEqual(countInMenu(menu, Items.WOLF_ARMOR), 1, "one armor afterwards");
        helper.assertTrue(menu.slots.get(9).getItem().isEmpty(), "nothing is left in the source slot");
        helper.succeed();
    }

    /**
     * When a wither rider shift-clicks a helmet in an extra slot, should move it to the inventory and leave the slot
     * empty; no stack is lost or doubled.
     *
     * <p>Method under test: {@code ShellInventoryMenuMixin} (quickMoveStack)
     *
     * <p>Morph Part 4 spec §4 (The menu).
     */
    static void shiftClickOut(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = morphedInto(helper, EntityTypes.WITHER);
        player.getData(MorphAttachments.EXTRA_GEAR).set(ExtraGear.RIGHT_HELMET, new ItemStack(Items.IRON_HELMET));
        InventoryMenu menu = player.inventoryMenu;
        int before = countInMenu(menu, Items.IRON_HELMET);

        // Act
        menu.quickMoveStack(player, MorphTestSupport.FIRST_EXTRA_SLOT + ExtraGear.RIGHT_HELMET);

        // Assert
        helper.assertValueEqual(before, 1, "setup: one helmet");
        helper.assertValueEqual(countInMenu(menu, Items.IRON_HELMET), 1, "one helmet afterwards");
        helper.assertTrue(ExtraGear.of(player, ExtraGear.RIGHT_HELMET).isEmpty(), "nothing is left in the source slot");
        int inInventory = 0;
        for (int index = 9; index < 45; index++) {
            inInventory += menu.slots.get(index).getItem().is(Items.IRON_HELMET) ? 1 : 0;
        }
        helper.assertValueEqual(inInventory, 1, "it is in the inventory");
        helper.succeed();
    }

    /**
     * When a wither rider with a full inventory shift-clicks a helmet in an extra slot, should leave it there.
     *
     * <p>Method under test: {@code ShellInventoryMenuMixin} (quickMoveStack)
     *
     * <p>Morph Part 4 spec §4 (The menu).
     */
    static void shiftClickOutWithAFullInventory(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = morphedInto(helper, EntityTypes.WITHER);
        for (int index = 0; index < Inventory.INVENTORY_SIZE; index++) {
            player.getInventory().setItem(index, new ItemStack(Items.DIRT, 64));
        }
        player.getData(MorphAttachments.EXTRA_GEAR).set(ExtraGear.RIGHT_HELMET, new ItemStack(Items.IRON_HELMET));
        InventoryMenu menu = player.inventoryMenu;
        int dirt = countInMenu(menu, Items.DIRT);

        // Act
        ItemStack moved = menu.quickMoveStack(player, MorphTestSupport.FIRST_EXTRA_SLOT + ExtraGear.RIGHT_HELMET);

        // Assert
        helper.assertTrue(moved.isEmpty(), "nothing moved");
        helper.assertTrue(ExtraGear.of(player, ExtraGear.RIGHT_HELMET).is(Items.IRON_HELMET), "it stays");
        helper.assertValueEqual(countInMenu(menu, Items.IRON_HELMET), 1, "one helmet");
        helper.assertValueEqual(countInMenu(menu, Items.DIRT), dirt, "the dirt is as it was");
        helper.succeed();
    }

    /**
     * When a creative player's packet names the index of an extra slot, should set it; when it names the index one
     * past the menu, should do nothing and not throw.
     *
     * <p>Method under test: {@code ShellInventoryPacketsMixin} (handleSetCreativeModeSlot)
     *
     * <p>Morph Part 4 spec §4 (The menu).
     */
    static void creativeMaySetAnExtraSlot(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = creativeMorphedInto(helper, EntityTypes.WITHER);
        int past = player.inventoryMenu.slots.size();

        // Act
        player.connection.handleSetCreativeModeSlot(new ServerboundSetCreativeModeSlotPacket(
                MorphTestSupport.FIRST_EXTRA_SLOT + ExtraGear.LEFT_HELMET, new ItemStack(Items.IRON_HELMET)));
        player.connection.handleSetCreativeModeSlot(
                new ServerboundSetCreativeModeSlotPacket(past, new ItemStack(Items.DIAMOND)));
        player.connection.handleSetCreativeModeSlot(
                new ServerboundSetCreativeModeSlotPacket(past + 1000, new ItemStack(Items.EMERALD)));
        player.connection.handleSetCreativeModeSlot(
                new ServerboundSetCreativeModeSlotPacket(-1, new ItemStack(Items.GOLD_INGOT)));
        player.connection.handleSetCreativeModeSlot(
                new ServerboundSetCreativeModeSlotPacket(-50, new ItemStack(Items.COPPER_INGOT)));

        // Assert
        helper.assertTrue(ExtraGear.of(player, ExtraGear.LEFT_HELMET).is(Items.IRON_HELMET), "the extra slot is set");
        helper.assertValueEqual(countInMenu(player.inventoryMenu, Items.DIAMOND), 0, "past the menu: not in it");
        helper.assertValueEqual(held(helper, player, Items.DIAMOND), 0, "past the menu: nothing dropped");
        helper.assertValueEqual(countInMenu(player.inventoryMenu, Items.EMERALD), 0, "a far index: not in the menu");
        helper.assertValueEqual(held(helper, player, Items.EMERALD), 0, "a far index: nothing dropped");
        helper.assertValueEqual(countInMenu(player.inventoryMenu, Items.GOLD_INGOT), 0, "a negative index is no slot");
        helper.assertValueEqual(held(helper, player, Items.GOLD_INGOT), 1, "a negative index drops the item (vanilla)");
        helper.assertValueEqual(held(helper, player, Items.COPPER_INGOT), 1, "so does a far negative one");
        helper.assertTrue(ExtraGear.of(player, ExtraGear.RIGHT_HELMET).isEmpty(), "the right slot is unchanged");
        helper.assertTrue(ExtraGear.of(player, ExtraGear.MATCHING).isEmpty(), "the matching slot is unchanged");
        helper.succeed();
    }

    /**
     * When a tamed horse shell's rider presses the inventory key, should keep the player's own menu open; the rider of
     * a plain tamed horse should still get the horse menu.
     *
     * <p>Method under test: {@code ShellInventoryPacketsMixin} (handlePlayerCommand)
     *
     * <p>Morph Part 4 spec §4 (The menu).
     */
    static void theMountScreenStaysShut(GameTestHelper helper) {
        // Arrange
        Horse shell = MorphTestSupport.shell(helper, EntityTypes.HORSE);
        shell.setTamed(true);
        ServerPlayer shellRider = MorphTestSupport.rider(helper, shell);
        Horse plain = MorphTestSupport.plain(helper, EntityTypes.HORSE);
        plain.setTamed(true);
        ServerPlayer plainRider = MorphTestSupport.rider(helper, plain);
        var open = ServerboundPlayerCommandPacket.Action.OPEN_INVENTORY;

        // Act
        shellRider.connection.handlePlayerCommand(new ServerboundPlayerCommandPacket(shellRider, open));
        plainRider.connection.handlePlayerCommand(new ServerboundPlayerCommandPacket(plainRider, open));

        // Assert
        helper.assertTrue(
                shellRider.containerMenu.equals(shellRider.inventoryMenu), "the shell's rider keeps the player's menu");
        helper.assertTrue(
                !plainRider.containerMenu.equals(plainRider.inventoryMenu),
                "the rider of a plain horse gets the horse menu");
        helper.succeed();
    }

    /**
     * When a player is inside a wither, a wolf, a horse or a cow, should the shape have the two helmet slots or the
     * matching slot, never both: the creative screen draws them in one column.
     *
     * <p>Method under test: {@code ExtraSlots.has}
     *
     * <p>Morph Part 4 spec §4.
     */
    static void aShapeHasOneGroupOfSlots(GameTestHelper helper) {
        // Arrange
        java.util.List<EntityType<? extends net.minecraft.world.entity.Mob>> kinds =
                java.util.List.of(EntityTypes.WITHER, EntityTypes.WOLF, EntityTypes.HORSE, EntityTypes.COW);

        for (EntityType<? extends net.minecraft.world.entity.Mob> kind : kinds) {
            // Act
            net.minecraft.world.entity.Mob shell = MorphTestSupport.shell(helper, kind);
            ServerPlayer rider = MorphTestSupport.rider(helper, shell);
            boolean helmets =
                    ExtraSlots.has(rider, ExtraGear.RIGHT_HELMET) || ExtraSlots.has(rider, ExtraGear.LEFT_HELMET);
            boolean matching = ExtraSlots.has(rider, ExtraGear.MATCHING);

            // Assert
            helper.assertFalse(helmets && matching, kind + " has both groups of extra slots");
        }
        helper.succeed();
    }

    /**
     * When armor for a wither exists (a mod made it: here the kind is told so), should a player inside a wither still
     * have no matching slot, and that slot take nothing.
     *
     * <p>Method under test: {@code ExtraSlots.has}
     *
     * <p>Morph Part 4 spec §4.
     */
    static void aWitherHasNoMatchingSlot(GameTestHelper helper) {
        // Arrange: matching armor "exists" for the wither, as it would with a modded item
        java.util.Map<EntityType<?>, Boolean> known = knownMatchingArmor();
        known.put(EntityTypes.WITHER, true);
        try {
            net.minecraft.world.entity.Mob shell = MorphTestSupport.shell(helper, EntityTypes.WITHER);
            ServerPlayer rider = MorphTestSupport.rider(helper, shell);
            ItemStack armor = new ItemStack(Items.WOLF_ARMOR);

            // Act & Assert
            helper.assertTrue(
                    MatchingArmor.existsFor(EntityTypes.WITHER), "the setup makes matching armor exist for a wither");
            helper.assertFalse(ExtraSlots.has(rider, ExtraGear.MATCHING), "a wither has no matching slot");
            helper.assertFalse(ExtraSlots.takes(rider, ExtraGear.MATCHING, armor), "and it takes nothing");
            helper.assertTrue(ExtraSlots.has(rider, ExtraGear.RIGHT_HELMET), "the helmet slots stay");
        } finally {
            known.remove(EntityTypes.WITHER);
        }
        helper.succeed();
    }

    /** The private per-kind answers of {@code MatchingArmor.existsFor}, which a test fills to stand for a mod's armor. */
    @SuppressWarnings("unchecked") // the field is declared as exactly this map
    private static java.util.Map<EntityType<?>, Boolean> knownMatchingArmor() {
        try {
            java.lang.reflect.Field exists = MatchingArmor.class.getDeclaredField("EXISTS");
            exists.setAccessible(true);
            return (java.util.Map<EntityType<?>, Boolean>) exists.get(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("MatchingArmor.EXISTS moved", e);
        }
    }
}
