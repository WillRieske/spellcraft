package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.morph.ExtraGear;
import io.github.willrieske.spellcraft.morph.ExtraGearContainer;
import io.github.willrieske.spellcraft.morph.ExtraSlots;
import io.github.willrieske.spellcraft.morph.MatchingArmor;
import io.github.willrieske.spellcraft.morph.MorphAttachments;
import io.github.willrieske.spellcraft.morph.MorphEntry;
import io.github.willrieske.spellcraft.morph.MorphState;
import io.github.willrieske.spellcraft.morph.Morphing;
import io.github.willrieske.spellcraft.morph.ShellGear;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

/**
 * The three extra stacks a shape can take: which slots a shape has, what a slot takes, settle (the hand-back rule) and
 * death (Morph Part 4 spec §4).
 */
final class ExtraGearGameTests {
    private static final String KEEP_INVENTORY = "keep_inventory";

    private ExtraGearGameTests() {}

    /** Registers every test of this class; {@code SpellcraftGameTests} calls it once. */
    static void registerAll() {
        add("which_slots_a_shape_has", ExtraGearGameTests::whichSlotsAShapeHas);
        add("what_a_slot_takes", ExtraGearGameTests::whatASlotTakes);
        add("settle_moves_to_the_inventory", ExtraGearGameTests::settleMovesToTheInventory);
        add("settle_drops_when_full", ExtraGearGameTests::settleDropsWhenFull);
        add("settle_in_creative_drops_when_full", ExtraGearGameTests::settleInCreativeDropsWhenFull);
        add("settle_on_wolf_to_wither", ExtraGearGameTests::settleOnWolfToWither);
        add("settle_moves_a_cursed_helmet", ExtraGearGameTests::settleMovesACursedHelmet);
        add("settle_waits_for_the_shell", ExtraGearGameTests::settleWaitsForTheShell);
        add("death_drops_them", ExtraGearGameTests::deathDropsThem);
        FangGameTests.addPadded(
                KEEP_INVENTORY,
                "extra_gear_death_with_keep_inventory_keeps_them",
                ExtraGearGameTests::deathWithKeepInventoryKeepsThem);
        add("vanishing_is_destroyed", ExtraGearGameTests::vanishingIsDestroyed);
        add("infinity_destroys_them", ExtraGearGameTests::infinityDestroysThem);
        add("canceled_drops_keep_them", ExtraGearGameTests::canceledDropsKeepThem);
        add("canceled_drops_still_destroy_a_cursed_helmet", ExtraGearGameTests::canceledDropsStillDestroyACursedHelmet);
        add("a_switch_to_spectator_hands_them_back", ExtraGearGameTests::aSwitchToSpectatorHandsThemBack);
        add("a_dimension_change_hands_them_back", ExtraGearGameTests::aDimensionChangeHandsThemBack);
        add("clearing_the_container_destroys_them", ExtraGearGameTests::clearingTheContainerDestroysThem);
        add("the_end_return_keeps_them", ExtraGearGameTests::theEndReturnKeepsThem);
        add("they_survive_a_save", ExtraGearGameTests::theySurviveASave);
        add("a_save_with_a_missing_field_loads", ExtraGearGameTests::aSaveWithAMissingFieldLoads);
        add("settle_runs_by_itself", ExtraGearGameTests::settleRunsByItself);
        add("settle_ignores_a_canceled_toss", ExtraGearGameTests::settleIgnoresACanceledToss);
        FangGameTests.addPadded(
                KEEP_INVENTORY,
                "extra_gear_a_respawned_player_settles_by_itself",
                ExtraGearGameTests::aRespawnedPlayerSettlesByItself);
        FangGameTests.addPadded(
                KEEP_INVENTORY,
                "extra_gear_infinity_with_keep_inventory_keeps_them",
                ExtraGearGameTests::infinityWithKeepInventoryKeepsThem);
    }

    /** Registers {@code body} as the padded test {@code extra_gear_<name>}, in the shared batch. */
    private static void add(String name, Consumer<GameTestHelper> body) {
        FangGameTests.addPadded(SHARED, "extra_gear_" + name, body);
    }

    /** Helmets of different damage in the two helmet slots of a wither rider. */
    private static ServerPlayer witherWithHelmets(GameTestHelper helper) {
        ServerPlayer player = MorphTestSupport.morphedInto(helper, EntityTypes.WITHER);
        ExtraGear gear = player.getData(MorphAttachments.EXTRA_GEAR);
        ItemStack right = new ItemStack(Items.IRON_HELMET);
        right.setDamageValue(5);
        ItemStack left = new ItemStack(Items.GOLDEN_HELMET);
        left.setDamageValue(9);
        gear.set(ExtraGear.RIGHT_HELMET, right);
        gear.set(ExtraGear.LEFT_HELMET, left);
        return player;
    }

    /** The item entities near the player (a few blocks around its feet and below). */
    private static List<ItemEntity> itemsNear(GameTestHelper helper, ServerPlayer player) {
        List<ItemEntity> items = helper.getLevel()
                .getEntitiesOfClass(ItemEntity.class, new AABB(player.blockPosition()).inflate(4.0, 6.0, 4.0));
        items.forEach(item -> GameTestSupport.whenDone(helper, item::discard));
        return items;
    }

    private static boolean inInventory(ServerPlayer player, ItemStack wanted) {
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (ItemStack.matches(inventory.getItem(i), wanted)) {
                return true;
            }
        }
        return false;
    }

    /** How many stacks of the inventory are exactly {@code wanted}. */
    private static int countInInventory(ServerPlayer player, ItemStack wanted) {
        Inventory inventory = player.getInventory();
        int count = 0;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (ItemStack.matches(inventory.getItem(i), wanted)) {
                count++;
            }
        }
        return count;
    }

    private static void assertGearEmpty(GameTestHelper helper, ServerPlayer player) {
        for (int slot = 0; slot < ExtraGear.SIZE; slot++) {
            helper.assertTrue(ExtraGear.of(player, slot).isEmpty(), "extra slot " + slot + " is empty");
        }
    }

    /**
     * When a player rides a wither, a wolf, a baby wolf, a horse, a nautilus or a cow, or none, should have the two
     * helmet slots as a wither, the matching slot as a wolf, horse or nautilus, and none otherwise.
     *
     * <p>Method under test: {@link ExtraSlots#has}
     *
     * <p>Morph Part 4 spec §4 (Which slots a shape has).
     */
    static void whichSlotsAShapeHas(GameTestHelper helper) {
        // Arrange
        for (EntityType<?> type : List.of(
                EntityTypes.HORSE,
                EntityTypes.NAUTILUS,
                EntityTypes.WOLF,
                EntityTypes.ZOMBIE_HORSE,
                EntityTypes.ZOMBIE_NAUTILUS)) {
            helper.assertTrue(MatchingArmor.existsFor(type), "matching armor exists for " + type.getDescriptionId());
        }
        helper.assertFalse(MatchingArmor.existsFor(EntityTypes.COW), "no matching armor for a cow");
        helper.assertFalse(MatchingArmor.existsFor(EntityTypes.LLAMA), "no matching armor for a llama");
        Mob witherShell = MorphTestSupport.shell(helper, EntityTypes.WITHER);
        Mob wolfShell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        Wolf babyShell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        babyShell.setBaby(true);
        Mob horseShell = MorphTestSupport.shell(helper, EntityTypes.HORSE);
        Mob nautilusShell = MorphTestSupport.shell(helper, EntityTypes.NAUTILUS);
        Mob cowShell = MorphTestSupport.shell(helper, EntityTypes.COW);
        ServerPlayer outside = MorphTestSupport.player(helper);

        // Act
        ServerPlayer wither = MorphTestSupport.rider(helper, witherShell);
        ServerPlayer wolf = MorphTestSupport.rider(helper, wolfShell);
        ServerPlayer baby = MorphTestSupport.rider(helper, babyShell);
        ServerPlayer horse = MorphTestSupport.rider(helper, horseShell);
        ServerPlayer nautilus = MorphTestSupport.rider(helper, nautilusShell);
        ServerPlayer cow = MorphTestSupport.rider(helper, cowShell);

        // Assert
        assertSlots(helper, wither, "wither", true, true, false);
        assertSlots(helper, wolf, "wolf", false, false, true);
        assertSlots(helper, baby, "baby wolf", false, false, false);
        assertSlots(helper, horse, "horse", false, false, true);
        assertSlots(helper, nautilus, "nautilus", false, false, true);
        assertSlots(helper, cow, "cow", false, false, false);
        assertSlots(helper, outside, "no shell", false, false, false);
        helper.succeed();
    }

    private static void assertSlots(
            GameTestHelper helper, ServerPlayer player, String label, boolean right, boolean left, boolean matching) {
        helper.assertValueEqual(ExtraSlots.has(player, ExtraGear.RIGHT_HELMET), right, label + ": right helmet slot");
        helper.assertValueEqual(ExtraSlots.has(player, ExtraGear.LEFT_HELMET), left, label + ": left helmet slot");
        helper.assertValueEqual(ExtraSlots.has(player, ExtraGear.MATCHING), matching, label + ": matching slot");
    }

    /**
     * When a stack is offered to the slots of a wither, a wolf and a llama, should take only helmets in a wither's,
     * only wolf armor in a wolf's, and nothing in a llama's, which has no slot.
     *
     * <p>Method under test: {@link ExtraSlots#takes}
     *
     * <p>Morph Part 4 spec §4 (Which slots a shape has).
     */
    static void whatASlotTakes(GameTestHelper helper) {
        // Arrange
        ServerPlayer wither = MorphTestSupport.rider(helper, MorphTestSupport.shell(helper, EntityTypes.WITHER));
        ServerPlayer wolf = MorphTestSupport.rider(helper, MorphTestSupport.shell(helper, EntityTypes.WOLF));
        ServerPlayer llama = MorphTestSupport.rider(helper, MorphTestSupport.shell(helper, EntityTypes.LLAMA));
        ItemStack helmet = new ItemStack(Items.IRON_HELMET);
        ItemStack chestplate = new ItemStack(Items.IRON_CHESTPLATE);
        ItemStack wolfArmor = new ItemStack(Items.WOLF_ARMOR);
        ItemStack horseArmor = new ItemStack(Items.IRON_HORSE_ARMOR);
        ItemStack carpet = new ItemStack(Items.CARPET.pick(DyeColor.WHITE));

        // Act and Assert
        helper.assertTrue(ExtraSlots.takes(wither, ExtraGear.RIGHT_HELMET, helmet), "wither right takes a helmet");
        helper.assertTrue(ExtraSlots.takes(wither, ExtraGear.LEFT_HELMET, helmet), "wither left takes a helmet");
        helper.assertFalse(ExtraSlots.takes(wither, ExtraGear.RIGHT_HELMET, chestplate), "wither: no chestplate");
        helper.assertFalse(ExtraSlots.takes(wither, ExtraGear.MATCHING, wolfArmor), "wither: no matching slot");
        helper.assertTrue(ExtraSlots.takes(wolf, ExtraGear.MATCHING, wolfArmor), "wolf takes wolf armor");
        helper.assertFalse(ExtraSlots.takes(wolf, ExtraGear.MATCHING, horseArmor), "wolf: no horse armor");
        helper.assertFalse(ExtraSlots.takes(wolf, ExtraGear.MATCHING, helmet), "wolf: no helmet");
        helper.assertFalse(ExtraSlots.takes(wolf, ExtraGear.RIGHT_HELMET, helmet), "wolf: no helmet slot");
        for (int slot = 0; slot < ExtraGear.SIZE; slot++) {
            helper.assertFalse(ExtraSlots.takes(llama, slot, carpet), "llama: no slot " + slot);
        }
        helper.succeed();
    }

    /**
     * When a wither rider with two damaged helmets changes back and settles, should have both helmets in the inventory
     * with their damage and nothing left in the attachment.
     *
     * <p>Method under test: {@link ShellGear#settle}
     *
     * <p>Morph Part 4 spec D2.
     */
    static void settleMovesToTheInventory(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = witherWithHelmets(helper);
        ItemStack right = ExtraGear.of(player, ExtraGear.RIGHT_HELMET).copy();
        ItemStack left = ExtraGear.of(player, ExtraGear.LEFT_HELMET).copy();
        Morphing.changeBack(player);

        // Act
        ShellGear.settle(player);

        // Assert
        helper.assertTrue(inInventory(player, right), "the right helmet is in the inventory with its damage");
        helper.assertTrue(inInventory(player, left), "the left helmet is in the inventory with its damage");
        assertGearEmpty(helper, player);
        helper.succeed();
    }

    /**
     * When the inventory is full and a wither rider changes back and settles, should drop the two helmets at the
     * player's feet and lose none.
     *
     * <p>Method under test: {@link ShellGear#settle}
     *
     * <p>Morph Part 4 spec D2.
     */
    static void settleDropsWhenFull(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = witherWithHelmets(helper);
        fill(player);
        Morphing.changeBack(player);

        // Act
        ShellGear.settle(player);

        // Assert
        helper.assertValueEqual(helmetsDropped(helper, player), 2L, "two helmets dropped");
        assertGearEmpty(helper, player);
        helper.succeed();
    }

    /**
     * When the inventory is full and a creative wither rider changes back and settles, should drop the two helmets and
     * lose none ({@code Inventory.add} would delete them).
     *
     * <p>Method under test: {@link ShellGear#settle}
     *
     * <p>Morph Part 4 spec D2.
     */
    static void settleInCreativeDropsWhenFull(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = witherWithHelmets(helper);
        player.setGameMode(GameType.CREATIVE);
        fill(player);
        Morphing.changeBack(player);

        // Act
        ShellGear.settle(player);

        // Assert
        helper.assertValueEqual(helmetsDropped(helper, player), 2L, "two helmets dropped");
        assertGearEmpty(helper, player);
        helper.succeed();
    }

    /** Dirt in all 36 main slots. */
    private static void fill(ServerPlayer player) {
        for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
            player.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
        }
    }

    private static long helmetsDropped(GameTestHelper helper, ServerPlayer player) {
        return itemsNear(helper, player).stream()
                .filter(item ->
                        item.getItem().is(Items.IRON_HELMET) || item.getItem().is(Items.GOLDEN_HELMET))
                .count();
    }

    /**
     * When a wolf rider with wolf armor becomes a wither and settles, should have the wolf armor in the inventory.
     *
     * <p>Method under test: {@link ShellGear#settle}
     *
     * <p>Morph Part 4 spec D2.
     */
    static void settleOnWolfToWither(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MorphTestSupport.morphedInto(helper, EntityTypes.WOLF);
        MorphTestSupport.put(player, ExtraGear.MATCHING, new ItemStack(Items.WOLF_ARMOR));
        MorphTestSupport.morphed(helper, player, new MorphEntry(EntityTypes.WITHER, new CompoundTag()));

        // Act
        ShellGear.settle(player);

        // Assert
        helper.assertTrue(inInventory(player, new ItemStack(Items.WOLF_ARMOR)), "the wolf armor is in the inventory");
        assertGearEmpty(helper, player);
        helper.succeed();
    }

    /**
     * When a wither rider's helmet has Curse of Binding and the rider changes back and settles, should have it in the
     * inventory: the curse holds the item in a slot, not in the attachment.
     *
     * <p>Method under test: {@link ShellGear#settle}
     *
     * <p>Morph Part 4 spec §4 (The menu).
     */
    static void settleMovesACursedHelmet(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MorphTestSupport.morphedInto(helper, EntityTypes.WITHER);
        ItemStack cursed = new ItemStack(Items.IRON_HELMET);
        MorphTestSupport.enchanted(helper, cursed, Enchantments.BINDING_CURSE, 1);
        MorphTestSupport.put(player, ExtraGear.RIGHT_HELMET, cursed.copy());
        Morphing.changeBack(player);

        // Act
        ShellGear.settle(player);

        // Assert
        helper.assertTrue(inInventory(player, cursed), "the cursed helmet is in the inventory");
        assertGearEmpty(helper, player);
        helper.succeed();
    }

    /**
     * When a player's state names a wither but it sits in no shell yet, should leave the helmet where it is on one
     * settle.
     *
     * <p>Method under test: {@link ShellGear#settle}
     *
     * <p>Morph Part 4 spec D2.
     */
    static void settleWaitsForTheShell(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MorphTestSupport.morpher(helper);
        player.setData(MorphAttachments.MORPH_STATE, new MorphState(EntityTypes.WITHER, Optional.empty()));
        MorphTestSupport.put(player, ExtraGear.RIGHT_HELMET, new ItemStack(Items.IRON_HELMET));

        // Act
        ShellGear.settle(player);

        // Assert
        helper.assertTrue(ExtraGear.of(player, ExtraGear.RIGHT_HELMET).is(Items.IRON_HELMET), "the helmet stays");
        MorphTestSupport.forget(player);
        helper.succeed();
    }

    /**
     * When a wither rider with two helmets dies without keepInventory, should drop both helmets as items.
     *
     * <p>Method under test: {@link ShellGear#onDrops}
     *
     * <p>Morph Part 4 spec §4 (Death).
     */
    static void deathDropsThem(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = witherWithHelmets(helper);

        // Act
        player.kill(helper.getLevel());
        List<ItemEntity> items = itemsNear(helper, player);
        ServerPlayer respawned = MorphTestSupport.respawn(helper, player);
        ShellGear.settle(respawned);

        // Assert
        helper.assertValueEqual(
                items.stream()
                        .filter(item -> item.getItem().is(Items.IRON_HELMET)
                                || item.getItem().is(Items.GOLDEN_HELMET))
                        .count(),
                2L,
                "two helmets dropped");
        helper.assertTrue(
                items.stream()
                        .anyMatch(item -> item.getItem().is(Items.IRON_HELMET)
                                && item.getItem().getDamageValue() == 5),
                "the iron helmet dropped with its damage");
        helper.assertTrue(
                items.stream()
                        .anyMatch(item -> item.getItem().is(Items.GOLDEN_HELMET)
                                && item.getItem().getDamageValue() == 9),
                "the golden helmet dropped with its damage");
        assertGearEmpty(helper, respawned);
        helper.assertFalse(inInventory(respawned, new ItemStack(Items.IRON_HELMET)), "none came back as well");
        helper.succeed();
    }

    /**
     * When a wither rider with two helmets dies with keepInventory and respawns and settles, should have both in the new
     * inventory and no item entity on the ground.
     *
     * <p>Method under test: {@link ShellGear#onDrops}
     *
     * <p>Morph Part 4 spec §4 (Death).
     */
    static void deathWithKeepInventoryKeepsThem(GameTestHelper helper) {
        GameRules rules = helper.getLevel().getGameRules();
        boolean saved = rules.get(GameRules.KEEP_INVENTORY);
        rules.set(GameRules.KEEP_INVENTORY, true, helper.getLevel().getServer());
        try {
            // Arrange
            ServerPlayer player = witherWithHelmets(helper);
            ItemStack right = ExtraGear.of(player, ExtraGear.RIGHT_HELMET).copy();
            ItemStack left = ExtraGear.of(player, ExtraGear.LEFT_HELMET).copy();

            // Act
            player.kill(helper.getLevel());
            long dropped = helmetsDropped(helper, player);
            ServerPlayer respawned = MorphTestSupport.respawn(helper, player);
            ShellGear.settle(respawned);

            // Assert
            helper.assertValueEqual(dropped, 0L, "no helmet dropped");
            helper.assertTrue(inInventory(respawned, right), "the right helmet is in the new inventory");
            helper.assertTrue(inInventory(respawned, left), "the left helmet is in the new inventory");
        } finally {
            rules.set(GameRules.KEEP_INVENTORY, saved, helper.getLevel().getServer());
        }
        helper.succeed();
    }

    /**
     * When a wither rider whose helmet has Curse of Vanishing dies, should have the helmet nowhere: not dropped, not
     * kept.
     *
     * <p>Method under test: {@link ShellGear#onDrops}
     *
     * <p>Morph Part 4 spec §4 (Death).
     */
    static void vanishingIsDestroyed(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MorphTestSupport.morphedInto(helper, EntityTypes.WITHER);
        ItemStack cursed = new ItemStack(Items.IRON_HELMET);
        MorphTestSupport.enchanted(helper, cursed, Enchantments.VANISHING_CURSE, 1);
        MorphTestSupport.put(player, ExtraGear.RIGHT_HELMET, cursed);

        // Act
        player.kill(helper.getLevel());
        long dropped = helmetsDropped(helper, player);
        ServerPlayer respawned = MorphTestSupport.respawn(helper, player);
        ShellGear.settle(respawned);

        // Assert
        helper.assertValueEqual(dropped, 0L, "not dropped");
        helper.assertFalse(inInventory(respawned, new ItemStack(Items.IRON_HELMET)), "not in the new inventory");
        assertGearEmpty(helper, respawned);
        helper.succeed();
    }

    /**
     * When a wither rider with Infinity and a worn iron chestplate dies without keepInventory, should lose the extra
     * helmet as it loses the chestplate: neither dropped nor kept.
     *
     * <p>Method under test: {@link ShellGear#destroy}
     *
     * <p>Morph Part 4 spec D5.
     */
    static void infinityDestroysThem(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MorphTestSupport.morphedInto(helper, EntityTypes.WITHER);
        player.addEffect(InfinityGameTests.infinite());
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        MorphTestSupport.put(player, ExtraGear.RIGHT_HELMET, new ItemStack(Items.IRON_HELMET));

        // Act
        player.kill(helper.getLevel());
        long dropped = helmetsDropped(helper, player);
        ServerPlayer respawned = MorphTestSupport.respawn(helper, player);
        ShellGear.settle(respawned);

        // Assert
        helper.assertValueEqual(dropped, 0L, "nothing dropped");
        helper.assertFalse(inInventory(respawned, new ItemStack(Items.IRON_HELMET)), "the helmet is gone");
        helper.assertTrue(respawned.getItemBySlot(EquipmentSlot.CHEST).isEmpty(), "the chestplate is gone too");
        assertGearEmpty(helper, respawned);
        helper.succeed();
    }

    /**
     * When another mod cancels this player's drops, should keep the stacks: after the respawn and a settle they are in
     * the inventory.
     *
     * <p>Method under test: {@link ShellGear#onDrops}
     *
     * <p>Morph Part 4 spec §4 (Death).
     */
    static void canceledDropsKeepThem(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = witherWithHelmets(helper);
        ItemStack right = ExtraGear.of(player, ExtraGear.RIGHT_HELMET).copy();
        ItemStack left = ExtraGear.of(player, ExtraGear.LEFT_HELMET).copy();
        Consumer<LivingDropsEvent> cancel = event -> {
            if (event.getEntity().getUUID().equals(player.getUUID())) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, LivingDropsEvent.class, cancel);
        GameTestSupport.whenDone(helper, () -> NeoForge.EVENT_BUS.unregister(cancel));

        // Act
        player.kill(helper.getLevel());
        long dropped = helmetsDropped(helper, player);
        ServerPlayer respawned = MorphTestSupport.respawn(helper, player);
        ShellGear.settle(respawned);

        // Assert
        helper.assertValueEqual(dropped, 0L, "nothing lies on the ground");
        helper.assertValueEqual(countInInventory(respawned, right), 1, "exactly one right helmet is in the inventory");
        helper.assertValueEqual(countInInventory(respawned, left), 1, "exactly one left helmet is in the inventory");
        helper.succeed();
    }

    /**
     * When another mod cancels this player's drops while one extra helmet has Curse of Vanishing and the other is
     * ordinary, should destroy the cursed one, as vanilla destroys the cursed items of the inventory before the event,
     * and keep the ordinary one for the respawned player.
     *
     * <p>Method under test: {@link ShellGear#onDrops}
     *
     * <p>Morph Part 4 spec §4 (Death).
     */
    static void canceledDropsStillDestroyACursedHelmet(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MorphTestSupport.morphedInto(helper, EntityTypes.WITHER);
        ItemStack cursed =
                MorphTestSupport.enchanted(helper, new ItemStack(Items.IRON_HELMET), Enchantments.VANISHING_CURSE, 1);
        ItemStack ordinary = new ItemStack(Items.GOLDEN_HELMET);
        MorphTestSupport.put(player, ExtraGear.RIGHT_HELMET, cursed.copy());
        MorphTestSupport.put(player, ExtraGear.LEFT_HELMET, ordinary.copy());
        Consumer<LivingDropsEvent> cancel = event -> {
            if (event.getEntity().getUUID().equals(player.getUUID())) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, LivingDropsEvent.class, cancel);
        GameTestSupport.whenDone(helper, () -> NeoForge.EVENT_BUS.unregister(cancel));

        // Act
        player.kill(helper.getLevel());
        long dropped = helmetsDropped(helper, player);
        ServerPlayer respawned = MorphTestSupport.respawn(helper, player);
        ShellGear.settle(respawned);

        // Assert
        helper.assertValueEqual(dropped, 0L, "nothing lies on the ground");
        helper.assertFalse(inInventory(respawned, cursed), "the cursed helmet is gone");
        helper.assertValueEqual(countInInventory(respawned, ordinary), 1, "the ordinary helmet came back once");
        assertGearEmpty(helper, respawned);
        helper.succeed();
    }

    /**
     * When a wither rider with two helmets in its extra slots switches to spectator mode, should have both helmets in
     * the inventory within a few ticks and the slots empty: the player leaves its shell and the shape takes nothing.
     *
     * <p>Method under test: {@link ShellGear#settle}
     *
     * <p>Morph Part 4 spec D2.
     */
    static void aSwitchToSpectatorHandsThemBack(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = witherWithHelmets(helper);
        ItemStack right = ExtraGear.of(player, ExtraGear.RIGHT_HELMET).copy();
        ItemStack left = ExtraGear.of(player, ExtraGear.LEFT_HELMET).copy();

        // Act
        player.setGameMode(GameType.SPECTATOR);

        // Assert
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(inInventory(player, right), "the right helmet is in the inventory");
            helper.assertTrue(inInventory(player, left), "the left helmet is in the inventory");
            assertGearEmpty(helper, player);
            helper.succeed();
        });
    }

    /**
     * When a wither rider with two helmets in its extra slots is teleported into the End, should have both helmets in
     * the inventory once the player is settled and the slots empty: a travel lets the rider out of its shell first, so
     * the shape no longer takes them. A mock player is never ticked in the End room, so the settle is called by hand.
     *
     * <p>Method under test: {@link ShellGear#settle}
     *
     * <p>Morph Part 4 spec D2.
     */
    static void aDimensionChangeHandsThemBack(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = witherWithHelmets(helper);
        ItemStack right = ExtraGear.of(player, ExtraGear.RIGHT_HELMET).copy();
        ItemStack left = ExtraGear.of(player, ExtraGear.LEFT_HELMET).copy();

        // Act
        BoundVexWorldTestSupport.room(helper, player, Level.END, 3, 4);
        ShellGear.settle(player);

        // Assert
        helper.assertTrue(inInventory(player, right), "the right helmet is in the inventory");
        helper.assertTrue(inInventory(player, left), "the left helmet is in the inventory");
        assertGearEmpty(helper, player);
        helper.succeed();
    }

    /**
     * When the menu's extra-gear container is cleared, should have all three stacks empty and none of them in the
     * inventory or on the ground: clearing destroys.
     *
     * <p>Method under test: {@link ExtraGearContainer#clearContent}
     *
     * <p>Morph Part 4 spec D5.
     */
    static void clearingTheContainerDestroysThem(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = witherWithHelmets(helper);
        MorphTestSupport.put(player, ExtraGear.MATCHING, new ItemStack(Items.WOLF_ARMOR));
        ExtraGearContainer container = new ExtraGearContainer(player);

        // Act
        container.clearContent();

        // Assert
        assertGearEmpty(helper, player);
        helper.assertTrue(container.isEmpty(), "the container reads empty");
        helper.assertValueEqual(helmetsDropped(helper, player), 0L, "nothing dropped");
        helper.assertFalse(inInventory(player, new ItemStack(Items.IRON_HELMET)), "nothing in the inventory");
        helper.succeed();
    }

    /**
     * When a player with a stack comes back from the End ({@code keepAllPlayerData}), should have the stack in the new
     * player's attachment.
     *
     * <p>Method under test: {@link MorphAttachments#EXTRA_GEAR}
     *
     * <p>Morph Part 4 spec D1.
     */
    static void theEndReturnKeepsThem(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MorphTestSupport.morpher(helper);
        MorphTestSupport.put(player, ExtraGear.MATCHING, new ItemStack(Items.WOLF_ARMOR));

        // Act
        ServerPlayer respawned = helper.getLevel()
                .getServer()
                .getPlayerList()
                .respawn(player, true, Entity.RemovalReason.CHANGED_DIMENSION);
        GameTestSupport.whenDone(helper, respawned::discard);

        // Assert
        helper.assertTrue(ExtraGear.of(respawned, ExtraGear.MATCHING).is(Items.WOLF_ARMOR), "the stack came along");
        helper.succeed();
    }

    /**
     * When the three stacks are saved and loaded with one item unreadable, should load the other two equal, the bad one
     * empty, and not throw.
     *
     * <p>Method under test: {@link ExtraGear#MAP_CODEC}
     *
     * <p>Morph Part 4 spec D1.
     */
    static void theySurviveASave(GameTestHelper helper) {
        // Arrange
        ExtraGear gear = new ExtraGear();
        ItemStack right = new ItemStack(Items.IRON_HELMET);
        right.setDamageValue(7);
        gear.set(ExtraGear.RIGHT_HELMET, right);
        gear.set(ExtraGear.LEFT_HELMET, new ItemStack(Items.GOLDEN_HELMET));
        gear.set(ExtraGear.MATCHING, new ItemStack(Items.WOLF_ARMOR));
        RegistryOps<Tag> ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        CompoundTag saved =
                (CompoundTag) ExtraGear.MAP_CODEC.codec().encodeStart(ops, gear).getOrThrow();
        saved.getCompound("left_helmet").orElseThrow().putString("id", "gone:item");

        // Act
        ExtraGear loaded = ExtraGear.MAP_CODEC.codec().parse(ops, saved).getOrThrow();

        // Assert
        helper.assertTrue(ItemStack.matches(loaded.get(ExtraGear.RIGHT_HELMET), right), "the right helmet survives");
        helper.assertTrue(loaded.get(ExtraGear.LEFT_HELMET).isEmpty(), "the unreadable one is empty");
        helper.assertTrue(loaded.get(ExtraGear.MATCHING).is(Items.WOLF_ARMOR), "the matching stack survives");
        helper.succeed();
    }

    /**
     * When a wither rider changes back and a few ticks pass with no call to settle, should have both helmets in the
     * inventory and the attachment empty: the tick event settles by itself.
     *
     * <p>Method under test: {@link ShellGear#onPlayerTick}
     *
     * <p>Morph Part 4 spec D2.
     */
    static void settleRunsByItself(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = witherWithHelmets(helper);
        ItemStack right = ExtraGear.of(player, ExtraGear.RIGHT_HELMET).copy();
        ItemStack left = ExtraGear.of(player, ExtraGear.LEFT_HELMET).copy();

        // Act
        Morphing.changeBack(player);

        // Assert
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(inInventory(player, right), "the right helmet is in the inventory");
            helper.assertTrue(inInventory(player, left), "the left helmet is in the inventory");
            assertGearEmpty(helper, player);
            helper.succeed();
        });
    }

    /**
     * When a stack is handed back with no room and another mod cancels the item toss of this player, should still have
     * both helmets on the ground: they are spawned without the toss event.
     *
     * <p>Method under test: {@link ShellGear#settle}
     *
     * <p>Morph Part 4 spec D2.
     */
    static void settleIgnoresACanceledToss(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = witherWithHelmets(helper);
        fill(player);
        Consumer<ItemTossEvent> cancel = event -> {
            if (event.getPlayer().getUUID().equals(player.getUUID())) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, ItemTossEvent.class, cancel);
        GameTestSupport.whenDone(helper, () -> NeoForge.EVENT_BUS.unregister(cancel));
        Morphing.changeBack(player);

        // Act
        ShellGear.settle(player);

        // Assert
        helper.assertValueEqual(helmetsDropped(helper, player), 2L, "two helmets on the ground");
        assertGearEmpty(helper, player);
        helper.succeed();
    }

    /**
     * When a wither rider dies with keepInventory and the respawned player ticks for a few ticks with no call to
     * settle, should have both helmets in its inventory and the attachment empty.
     *
     * <p>Method under test: {@link ShellGear#onPlayerTick}
     *
     * <p>Morph Part 4 spec §4 (Death).
     */
    static void aRespawnedPlayerSettlesByItself(GameTestHelper helper) {
        GameRules rules = helper.getLevel().getGameRules();
        boolean saved = rules.get(GameRules.KEEP_INVENTORY);
        rules.set(GameRules.KEEP_INVENTORY, true, helper.getLevel().getServer());
        GameTestSupport.whenDone(
                helper,
                () -> rules.set(
                        GameRules.KEEP_INVENTORY, saved, helper.getLevel().getServer()));
        // Arrange
        ServerPlayer player = witherWithHelmets(helper);
        ItemStack right = ExtraGear.of(player, ExtraGear.RIGHT_HELMET).copy();
        ItemStack left = ExtraGear.of(player, ExtraGear.LEFT_HELMET).copy();
        player.kill(helper.getLevel());

        // Act
        ServerPlayer respawned = MorphTestSupport.respawnAtTheStructure(helper, player);

        // Assert
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(inInventory(respawned, right), "the right helmet is in the new inventory");
            helper.assertTrue(inInventory(respawned, left), "the left helmet is in the new inventory");
            assertGearEmpty(helper, respawned);
            helper.succeed();
        });
    }

    /**
     * When a wither rider with Infinity dies with keepInventory, should keep the extra helmet: Infinity's rule does not
     * run, so the helmet is in the respawned player's inventory after a settle.
     *
     * <p>Method under test: {@link ShellGear#destroy}
     *
     * <p>Morph Part 4 spec D5.
     */
    static void infinityWithKeepInventoryKeepsThem(GameTestHelper helper) {
        GameRules rules = helper.getLevel().getGameRules();
        boolean saved = rules.get(GameRules.KEEP_INVENTORY);
        rules.set(GameRules.KEEP_INVENTORY, true, helper.getLevel().getServer());
        try {
            // Arrange
            ServerPlayer player = MorphTestSupport.morphedInto(helper, EntityTypes.WITHER);
            player.addEffect(InfinityGameTests.infinite());
            MorphTestSupport.put(player, ExtraGear.RIGHT_HELMET, new ItemStack(Items.IRON_HELMET));

            // Act
            player.kill(helper.getLevel());
            ServerPlayer respawned = MorphTestSupport.respawn(helper, player);
            ShellGear.settle(respawned);

            // Assert
            helper.assertTrue(inInventory(respawned, new ItemStack(Items.IRON_HELMET)), "the helmet is kept");
        } finally {
            rules.set(GameRules.KEEP_INVENTORY, saved, helper.getLevel().getServer());
        }
        helper.succeed();
    }

    /**
     * When a saved set has no {@code matching} field, should load with that slot empty and the others equal.
     *
     * <p>Method under test: {@link ExtraGear#MAP_CODEC}
     *
     * <p>Morph Part 4 spec D1.
     */
    static void aSaveWithAMissingFieldLoads(GameTestHelper helper) {
        // Arrange
        ExtraGear gear = new ExtraGear();
        gear.set(ExtraGear.RIGHT_HELMET, new ItemStack(Items.IRON_HELMET));
        gear.set(ExtraGear.MATCHING, new ItemStack(Items.WOLF_ARMOR));
        RegistryOps<Tag> ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        CompoundTag saved =
                (CompoundTag) ExtraGear.MAP_CODEC.codec().encodeStart(ops, gear).getOrThrow();
        saved.remove("matching");

        // Act
        ExtraGear loaded = ExtraGear.MAP_CODEC.codec().parse(ops, saved).getOrThrow();

        // Assert
        helper.assertTrue(loaded.get(ExtraGear.RIGHT_HELMET).is(Items.IRON_HELMET), "the helmet survives");
        helper.assertTrue(loaded.get(ExtraGear.MATCHING).isEmpty(), "the missing slot is empty");
        helper.assertTrue(loaded.get(ExtraGear.LEFT_HELMET).isEmpty(), "the absent left slot is empty");
        helper.succeed();
    }
}
