package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.Spellcraft;
import io.github.willrieske.spellcraft.morph.ExtraGear;
import io.github.willrieske.spellcraft.morph.MorphAttachments;
import io.github.willrieske.spellcraft.morph.MorphEntry;
import io.github.willrieske.spellcraft.morph.Morphing;
import io.github.willrieske.spellcraft.morph.ShellGear;
import io.github.willrieske.spellcraft.spell.Spell;
import io.github.willrieske.spellcraft.spell.Spells;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.gamerules.GameRules;

/**
 * What the three extra stacks do for a morphed player: their armor values, enchantments and wear (Morph Part 4 spec
 * D3, D4). A hit on a shell reaches the rider's own {@code hurtServer} ({@code Shells.onShellHurt}), so the rider's
 * {@code doHurtEquipment} and {@code getDamageProtection} are the ones that run.
 */
final class ExtraArmorGameTests {
    private static final String KEEP_INVENTORY = "keep_inventory";

    private ExtraArmorGameTests() {}

    /** Registers every test of this class; {@code SpellcraftGameTests} calls it once. */
    static void registerAll() {
        add("three_helmets_add_up", ExtraArmorGameTests::threeHelmetsAddUp);
        add("wolf_armor_protects", ExtraArmorGameTests::wolfArmorProtects);
        add("modifiers_go_with_the_stack", ExtraArmorGameTests::modifiersGoWithTheStack);
        add("modifiers_come_back_after_a_login", ExtraArmorGameTests::modifiersComeBackAfterALogin);
        FangGameTests.addPadded(
                KEEP_INVENTORY,
                "extra_armor_modifiers_come_back_after_a_respawn",
                ExtraArmorGameTests::modifiersComeBackAfterARespawn);
        add("changed_modifiers_on_the_same_item_refresh", ExtraArmorGameTests::changedModifiersOnTheSameItemRefresh);
        add("a_damage_only_change_does_not_refresh", ExtraArmorGameTests::aDamageOnlyChangeDoesNotRefresh);
        add("an_empty_slot_is_left_alone", ExtraArmorGameTests::anEmptySlotIsLeftAlone);
        add("a_fresh_object_sweeps_leftovers", ExtraArmorGameTests::aFreshObjectSweepsLeftovers);
        add("modifiers_are_put_on_by_the_tick", ExtraArmorGameTests::modifiersArePutOnByTheTick);
        add("aqua_affinity_does_not_stack", ExtraArmorGameTests::aquaAffinityDoesNotStack);
        add("protection_counts", ExtraArmorGameTests::protectionCounts);
        add("an_ordinary_hit_wears_all", ExtraArmorGameTests::anOrdinaryHitWearsAll);
        add("no_ordinary_armor_still_wears", ExtraArmorGameTests::noOrdinaryArmorStillWears);
        add("a_hit_past_armor_wears_none", ExtraArmorGameTests::aHitPastArmorWearsNone);
        add("an_anvil_wears_helmets_only", ExtraArmorGameTests::anAnvilWearsHelmetsOnly);
        add("an_anvil_wears_wolf_armor_once", ExtraArmorGameTests::anAnvilWearsWolfArmorOnce);
        add("horse_armor_never_wears", ExtraArmorGameTests::horseArmorNeverWears);
        add("a_break_leaves_the_real_helmet", ExtraArmorGameTests::aBreakLeavesTheRealHelmet);
    }

    /** Registers {@code body} as the padded test {@code extra_armor_<name>}, in the shared batch. */
    private static void add(String name, Consumer<GameTestHelper> body) {
        FangGameTests.addPadded(SHARED, "extra_armor_" + name, body);
    }

    private static ServerPlayer morphedInto(GameTestHelper helper, EntityType<?> type) {
        ServerPlayer player = MorphTestSupport.morpher(helper);
        MorphTestSupport.morphed(helper, player, new MorphEntry(type, new CompoundTag()));
        return player;
    }

    private static void put(ServerPlayer player, int slot, ItemStack stack) {
        player.getData(MorphAttachments.EXTRA_GEAR).set(slot, stack);
    }

    private static double armor(ServerPlayer player) {
        return player.getAttributeValue(Attributes.ARMOR);
    }

    /** What the item itself says its modifier for {@code attribute} in {@code slot} is, summed. */
    private static double declared(ItemStack stack, EquipmentSlot slot, Holder<Attribute> attribute) {
        double[] sum = {0.0};
        stack.forEachModifier(slot, (held, modifier) -> {
            if (held.equals(attribute)) {
                sum[0] += modifier.amount();
            }
        });
        return sum[0];
    }

    /** Puts on, by hand, the modifiers a real worn stack would give: a mock player never gets vanilla's. */
    private static void wearForReal(ServerPlayer player, EquipmentSlot slot, ItemStack stack) {
        player.setItemSlot(slot, stack);
        stack.forEachModifier(slot, (attribute, modifier) -> {
            AttributeInstance instance = player.getAttribute(attribute);
            if (instance != null) {
                instance.addOrUpdateTransientModifier(modifier);
            }
        });
    }

    private static ItemStack enchanted(
            GameTestHelper helper, ItemStack stack, ResourceKey<Enchantment> key, int level) {
        stack.enchant(
                helper.getLevel()
                        .registryAccess()
                        .lookupOrThrow(Registries.ENCHANTMENT)
                        .getOrThrow(key),
                level);
        return stack;
    }

    /** A spider that is nobody's shell, to be the one who hits (a wither refuses its undead friends' hits). */
    private static DamageSource mobHit(GameTestHelper helper) {
        Spider spider = MorphTestSupport.plain(helper, EntityTypes.SPIDER);
        return helper.getLevel().damageSources().mobAttack(spider);
    }

    /** What a hit of {@code amount} from a mob comes to on the server's difficulty (Player.hurtServer scales it). */
    private static float scaled(GameTestHelper helper, float amount) {
        return switch (helper.getLevel().getDifficulty()) {
            case PEACEFUL -> 0.0F;
            case EASY -> Math.min(amount / 2.0F + 1.0F, amount);
            case NORMAL -> amount;
            case HARD -> amount * 3.0F / 2.0F;
        };
    }

    /** The durability a pass of the armor code takes off for {@code damage}. */
    private static int wornBy(float damage) {
        return (int) Math.max(1.0F, damage / 4.0F);
    }

    /**
     * When an iron helmet is worn and also lies in both extra slots of a wither rider, should have the wither's base
     * armor plus three times the helmet's own value after a refresh.
     *
     * <p>Method under test: {@link ShellGear#refreshModifiers}
     *
     * <p>Morph Part 4 spec §4 (Protection).
     */
    static void threeHelmetsAddUp(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = morphedInto(helper, EntityTypes.WITHER);
        double base = armor(player);
        ItemStack iron = new ItemStack(Items.IRON_HELMET);
        double each = declared(iron, EquipmentSlot.HEAD, Attributes.ARMOR);
        helper.assertTrue(each > 0.0, "setup: an iron helmet gives armor");
        wearForReal(player, EquipmentSlot.HEAD, iron.copy());
        put(player, ExtraGear.RIGHT_HELMET, iron.copy());
        put(player, ExtraGear.LEFT_HELMET, iron.copy());

        // Act
        ShellGear.refreshModifiers(player);

        // Assert
        helper.assertValueEqual(armor(player), base + 3 * each, "the armor is the base plus three helmets");
        helper.succeed();
    }

    /**
     * When a wolf rider has wolf armor in the matching slot, should have its armor raised by the wolf armor's own body
     * value.
     *
     * <p>Method under test: {@link ShellGear#refreshModifiers}
     *
     * <p>Morph Part 4 spec §4 (Protection).
     */
    static void wolfArmorProtects(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = morphedInto(helper, EntityTypes.WOLF);
        double base = armor(player);
        ItemStack wolfArmor = new ItemStack(Items.WOLF_ARMOR);
        double body = declared(wolfArmor, EquipmentSlot.BODY, Attributes.ARMOR);
        helper.assertTrue(body > 0.0, "setup: wolf armor gives armor in the body slot");
        put(player, ExtraGear.MATCHING, wolfArmor);

        // Act
        ShellGear.refreshModifiers(player);

        // Assert
        helper.assertValueEqual(armor(player), base + body, "the armor rises by the wolf armor's body value");
        helper.succeed();
    }

    /**
     * When the right helmet slot is emptied and refreshed, and then holds a diamond helmet in place of the iron one,
     * should be back to the first armor, then have exactly the diamond helmet's armor and toughness.
     *
     * <p>Method under test: {@link ShellGear#refreshModifiers}
     *
     * <p>Morph Part 4 spec §4 (Protection).
     */
    static void modifiersGoWithTheStack(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = morphedInto(helper, EntityTypes.WITHER);
        double base = armor(player);
        double baseToughness = player.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
        ItemStack diamond = new ItemStack(Items.DIAMOND_HELMET);
        put(player, ExtraGear.RIGHT_HELMET, new ItemStack(Items.IRON_HELMET));
        ShellGear.refreshModifiers(player);

        // Act and Assert
        put(player, ExtraGear.RIGHT_HELMET, ItemStack.EMPTY);
        ShellGear.refreshModifiers(player);
        helper.assertValueEqual(armor(player), base, "an empty slot: back to before");
        put(player, ExtraGear.RIGHT_HELMET, new ItemStack(Items.IRON_HELMET));
        ShellGear.refreshModifiers(player);
        put(player, ExtraGear.RIGHT_HELMET, diamond);
        ShellGear.refreshModifiers(player);
        helper.assertValueEqual(
                armor(player),
                base + declared(diamond, EquipmentSlot.HEAD, Attributes.ARMOR),
                "iron replaced by diamond: exactly diamond's armor");
        helper.assertValueEqual(
                player.getAttributeValue(Attributes.ARMOR_TOUGHNESS),
                baseToughness + declared(diamond, EquipmentSlot.HEAD, Attributes.ARMOR_TOUGHNESS),
                "exactly diamond's toughness");
        helper.succeed();
    }

    /**
     * When the attachment is replaced by a fresh object that holds the same stack (as a login does) and refreshed, should
     * have the modifiers on once, not twice.
     *
     * <p>Method under test: {@link ShellGear#refreshModifiers}
     *
     * <p>Morph Part 4 spec §4 (Protection).
     */
    static void modifiersComeBackAfterALogin(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = morphedInto(helper, EntityTypes.WITHER);
        double base = armor(player);
        double each = declared(new ItemStack(Items.IRON_HELMET), EquipmentSlot.HEAD, Attributes.ARMOR);
        put(player, ExtraGear.RIGHT_HELMET, new ItemStack(Items.IRON_HELMET));
        ShellGear.refreshModifiers(player);
        ExtraGear fresh = new ExtraGear();
        fresh.set(ExtraGear.RIGHT_HELMET, new ItemStack(Items.IRON_HELMET));
        player.setData(MorphAttachments.EXTRA_GEAR, fresh);

        // Act
        ShellGear.refreshModifiers(player);

        // Assert
        helper.assertValueEqual(armor(player), base + each, "on once, not twice");
        helper.succeed();
    }

    /** An iron helmet whose attribute modifiers say {@code armor} points of armor in the head slot. */
    private static ItemStack helmetGiving(double armor) {
        ItemStack stack = new ItemStack(Items.IRON_HELMET);
        stack.set(
                DataComponents.ATTRIBUTE_MODIFIERS,
                ItemAttributeModifiers.builder()
                        .add(
                                Attributes.ARMOR,
                                new AttributeModifier(
                                        Identifier.withDefaultNamespace("armor.helmet"),
                                        armor,
                                        AttributeModifier.Operation.ADD_VALUE),
                                EquipmentSlotGroup.HEAD)
                        .build());
        return stack;
    }

    /** The modifiers of the extra gear (ids under {@code morph_gear/}) on the player's armor attribute. */
    private static List<AttributeModifier> ours(ServerPlayer player) {
        return player.getAttribute(Attributes.ARMOR).getModifiers().stream()
                .filter(modifier -> modifier.id().getPath().startsWith("morph_gear/"))
                .toList();
    }

    /**
     * When the right slot holds an iron helmet and is then given another iron helmet whose attribute modifiers differ,
     * should have the new amount on and the old one gone: the same item is not the same stack.
     *
     * <p>Method under test: {@link ExtraGear#isApplied}
     *
     * <p>Morph Part 4 spec §4 (Protection).
     */
    static void changedModifiersOnTheSameItemRefresh(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = morphedInto(helper, EntityTypes.WITHER);
        double base = armor(player);
        put(player, ExtraGear.RIGHT_HELMET, helmetGiving(5.0));
        ShellGear.refreshModifiers(player);
        helper.assertValueEqual(armor(player), base + 5.0, "setup: the first helmet counts");

        // Act
        put(player, ExtraGear.RIGHT_HELMET, helmetGiving(9.0));
        ShellGear.refreshModifiers(player);

        // Assert
        helper.assertValueEqual(armor(player), base + 9.0, "the new amount is on and the old one is gone");
        helper.succeed();
    }

    /**
     * When the stack in a slot only takes damage and a refresh follows, should leave the very same modifier object on the
     * player: a re-sweep would have put in a new one.
     *
     * <p>Method under test: {@link ExtraGear#isApplied}
     *
     * <p>Morph Part 4 spec §4 (Protection).
     */
    static void aDamageOnlyChangeDoesNotRefresh(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = morphedInto(helper, EntityTypes.WITHER);
        put(player, ExtraGear.RIGHT_HELMET, new ItemStack(Items.IRON_HELMET));
        ShellGear.refreshModifiers(player);
        List<AttributeModifier> before = ours(player);
        helper.assertValueEqual(before.size(), 1, "setup: one modifier of ours is on");

        // Act
        ExtraGear.of(player, ExtraGear.RIGHT_HELMET).setDamageValue(7);
        ShellGear.refreshModifiers(player);

        // Assert
        List<AttributeModifier> after = ours(player);
        helper.assertValueEqual(after.size(), 1, "still one modifier of ours");
        helper.assertTrue(
                System.identityHashCode(before.get(0)) == System.identityHashCode(after.get(0)),
                "it is the same object: nothing was swept and put back");
        helper.succeed();
    }

    /**
     * When a slot that was emptied has been refreshed and a modifier of that slot's namespace is on the player afterwards,
     * should leave it alone on the next refresh: an empty slot that is applied as empty has nothing to change.
     *
     * <p>Method under test: {@link ExtraGear#isApplied}
     *
     * <p>Morph Part 4 spec §4 (Protection).
     */
    static void anEmptySlotIsLeftAlone(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = morphedInto(helper, EntityTypes.WITHER);
        put(player, ExtraGear.RIGHT_HELMET, new ItemStack(Items.IRON_HELMET));
        ShellGear.refreshModifiers(player);
        put(player, ExtraGear.RIGHT_HELMET, ItemStack.EMPTY);
        ShellGear.refreshModifiers(player);
        double base = armor(player);
        player.getAttribute(Attributes.ARMOR)
                .addOrUpdateTransientModifier(new AttributeModifier(
                        Spellcraft.id("morph_gear/0/test/marker"), 7.0, AttributeModifier.Operation.ADD_VALUE));

        // Act
        ShellGear.refreshModifiers(player);

        // Assert
        helper.assertValueEqual(armor(player), base + 7.0, "the marker was not swept: the empty slot needed no change");
        helper.succeed();
    }

    /**
     * When a fresh, empty attachment object is set on a player that has modifiers of ours left on it and a refresh runs,
     * should sweep them all, in all three slots: before its first refresh an object has applied nothing, not even an empty slot.
     *
     * <p>Method under test: {@link ShellGear#refreshModifiers}
     *
     * <p>Morph Part 4 spec §4 (Protection).
     */
    static void aFreshObjectSweepsLeftovers(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = morphedInto(helper, EntityTypes.WITHER);
        double base = armor(player);
        for (int slot = 0; slot < ExtraGear.SIZE; slot++) {
            player.getAttribute(Attributes.ARMOR)
                    .addOrUpdateTransientModifier(new AttributeModifier(
                            Spellcraft.id("morph_gear/" + slot + "/test/leftover"),
                            7.0,
                            AttributeModifier.Operation.ADD_VALUE));
        }
        player.setData(MorphAttachments.EXTRA_GEAR, new ExtraGear());

        // Act
        ShellGear.refreshModifiers(player);

        // Assert
        helper.assertValueEqual(armor(player), base, "the leftover is gone");
        helper.succeed();
    }

    /**
     * When a player dies with keepInventory and the new player is a wither again, should have the kept helmet's
     * modifiers on the new player: the unsaved record of what was applied is not carried over.
     *
     * <p>Method under test: {@link ShellGear#refreshModifiers}
     *
     * <p>Morph Part 4 spec §4 (Protection).
     */
    static void modifiersComeBackAfterARespawn(GameTestHelper helper) {
        GameRules rules = helper.getLevel().getGameRules();
        boolean saved = rules.get(GameRules.KEEP_INVENTORY);
        rules.set(GameRules.KEEP_INVENTORY, true, helper.getLevel().getServer());
        try {
            // Arrange
            ServerPlayer player = morphedInto(helper, EntityTypes.WITHER);
            put(player, ExtraGear.RIGHT_HELMET, new ItemStack(Items.IRON_HELMET));
            ShellGear.refreshModifiers(player);
            double each = declared(new ItemStack(Items.IRON_HELMET), EquipmentSlot.HEAD, Attributes.ARMOR);
            player.kill(helper.getLevel());

            // Act
            ServerPlayer respawned = MorphTestSupport.respawnAtTheStructure(helper, player);
            Spells.cast(respawned, Spells.MORPH, Spell.INFINITE.getAsInt());
            helper.assertTrue(
                    ExtraGear.of(respawned, ExtraGear.RIGHT_HELMET).is(Items.IRON_HELMET),
                    "setup: the kept helmet is in the copied attachment");
            MorphTestSupport.morphed(helper, respawned, new MorphEntry(EntityTypes.WITHER, new CompoundTag()));
            double base = armor(respawned);
            ExtraGear gear = respawned.getData(MorphAttachments.EXTRA_GEAR);
            helper.assertTrue(
                    gear.get(ExtraGear.RIGHT_HELMET).is(Items.IRON_HELMET), "setup: it stays through the morph");
            ShellGear.refreshModifiers(respawned);

            // Assert
            helper.assertValueEqual(armor(respawned), base + each, "the new player has the helmet's armor");
        } finally {
            rules.set(GameRules.KEEP_INVENTORY, saved, helper.getLevel().getServer());
        }
        helper.succeed();
    }

    /**
     * When a wither rider's slot holds a helmet and a tick passes, should have the helmet's armor without any call to
     * refresh: the player's tick does it after settle.
     *
     * <p>Method under test: {@link ShellGear#onPlayerTick}
     *
     * <p>Morph Part 4 spec §4 (Protection).
     */
    static void modifiersArePutOnByTheTick(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = morphedInto(helper, EntityTypes.WITHER);
        double base = armor(player);
        double each = declared(new ItemStack(Items.IRON_HELMET), EquipmentSlot.HEAD, Attributes.ARMOR);
        put(player, ExtraGear.RIGHT_HELMET, new ItemStack(Items.IRON_HELMET));

        // Act
        helper.runAfterDelay(2, () -> {
            // Assert
            helper.assertValueEqual(armor(player), base + each, "the tick put the modifiers on");
            helper.succeed();
        });
    }

    /**
     * When a real Aqua Affinity helmet is worn and both extra slots hold one too, should have the same submerged mining
     * speed as with the real one alone.
     *
     * <p>Method under test: {@link ShellGear#refreshModifiers}
     *
     * <p>Morph Part 4 spec §4 (Protection).
     */
    static void aquaAffinityDoesNotStack(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = morphedInto(helper, EntityTypes.WITHER);
        double bare = player.getAttributeValue(Attributes.SUBMERGED_MINING_SPEED);
        wearForReal(
                player,
                EquipmentSlot.HEAD,
                enchanted(helper, new ItemStack(Items.IRON_HELMET), Enchantments.AQUA_AFFINITY, 1));
        double real = player.getAttributeValue(Attributes.SUBMERGED_MINING_SPEED);
        helper.assertTrue(real > bare, "setup: the real helmet raises the mining speed");
        put(
                player,
                ExtraGear.RIGHT_HELMET,
                enchanted(helper, new ItemStack(Items.IRON_HELMET), Enchantments.AQUA_AFFINITY, 1));
        put(
                player,
                ExtraGear.LEFT_HELMET,
                enchanted(helper, new ItemStack(Items.IRON_HELMET), Enchantments.AQUA_AFFINITY, 1));

        // Act
        ShellGear.refreshModifiers(player);

        // Assert
        helper.assertValueEqual(
                player.getAttributeValue(Attributes.SUBMERGED_MINING_SPEED), real, "the mining speed is unchanged");
        helper.succeed();
    }

    /**
     * When a Protection IV helmet is in the right slot of a wither rider, should add 4 to the damage protection of an
     * ordinary hit, and add nothing once the rider has changed back.
     *
     * <p>Method under test: {@link ShellGear#protection}
     *
     * <p>Morph Part 4 spec §4 (Protection).
     */
    static void protectionCounts(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = morphedInto(helper, EntityTypes.WITHER);
        DamageSource hit = helper.getLevel().damageSources().generic();
        float before = EnchantmentHelper.getDamageProtection(helper.getLevel(), player, hit);
        put(
                player,
                ExtraGear.RIGHT_HELMET,
                enchanted(helper, new ItemStack(Items.IRON_HELMET), Enchantments.PROTECTION, 4));

        // Act
        float with = EnchantmentHelper.getDamageProtection(helper.getLevel(), player, hit);
        Morphing.changeBack(player);
        float gone = EnchantmentHelper.getDamageProtection(helper.getLevel(), player, hit);

        // Assert
        helper.assertValueEqual(with, before + 4.0F, "Protection IV adds four");
        helper.assertValueEqual(gone, before, "with the shape gone it adds nothing");
        helper.succeed();
    }

    /**
     * When a spider hits a wither shell whose rider wears a real helmet and two extra helmets, should wear all three by
     * the same amount.
     *
     * <p>Method under test: {@link ShellGear#wear}
     *
     * <p>Morph Part 4 spec §4 (Wear). The hit is a mob's because generic damage bypasses armor.
     */
    static void anOrdinaryHitWearsAll(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.WITHER);
        ServerPlayer player = MorphTestSupport.rider(helper, shell);
        wearForReal(player, EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        put(player, ExtraGear.RIGHT_HELMET, new ItemStack(Items.IRON_HELMET));
        put(player, ExtraGear.LEFT_HELMET, new ItemStack(Items.IRON_HELMET));
        int expected = wornBy(scaled(helper, 8.0F));

        // Act
        shell.hurtServer(helper.getLevel(), mobHit(helper), 8.0F);

        // Assert
        helper.assertValueEqual(
                player.getItemBySlot(EquipmentSlot.HEAD).getDamageValue(),
                expected,
                "control: the real helmet is worn");
        helper.assertValueEqual(
                ExtraGear.of(player, ExtraGear.RIGHT_HELMET).getDamageValue(), expected, "the right helmet is worn");
        helper.assertValueEqual(
                ExtraGear.of(player, ExtraGear.LEFT_HELMET).getDamageValue(), expected, "the left helmet is worn");
        helper.succeed();
    }

    /**
     * When a spider hits a wither shell whose rider wears no armor of its own, should still wear both extra helmets.
     *
     * <p>Method under test: {@link ShellGear#wear}
     *
     * <p>Morph Part 4 spec §4 (Wear).
     */
    static void noOrdinaryArmorStillWears(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.WITHER);
        ServerPlayer player = MorphTestSupport.rider(helper, shell);
        put(player, ExtraGear.RIGHT_HELMET, new ItemStack(Items.IRON_HELMET));
        put(player, ExtraGear.LEFT_HELMET, new ItemStack(Items.IRON_HELMET));
        int expected = wornBy(scaled(helper, 8.0F));

        // Act
        shell.hurtServer(helper.getLevel(), mobHit(helper), 8.0F);

        // Assert
        helper.assertValueEqual(
                ExtraGear.of(player, ExtraGear.RIGHT_HELMET).getDamageValue(), expected, "the right helmet is worn");
        helper.assertValueEqual(
                ExtraGear.of(player, ExtraGear.LEFT_HELMET).getDamageValue(), expected, "the left helmet is worn");
        helper.succeed();
    }

    /**
     * When magic damage hits a wither shell, should wear nothing: armor does not take part in it.
     *
     * <p>Method under test: {@link ShellGear#wear}
     *
     * <p>Morph Part 4 spec §4 (Wear).
     */
    static void aHitPastArmorWearsNone(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.WITHER);
        ServerPlayer player = MorphTestSupport.rider(helper, shell);
        wearForReal(player, EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        put(player, ExtraGear.RIGHT_HELMET, new ItemStack(Items.IRON_HELMET));
        float health = player.getHealth();

        // Act
        shell.hurtServer(helper.getLevel(), helper.getLevel().damageSources().magic(), 8.0F);

        // Assert
        helper.assertTrue(player.getHealth() < health, "control: the hit landed");
        helper.assertValueEqual(
                player.getItemBySlot(EquipmentSlot.HEAD).getDamageValue(), 0, "the real helmet is not worn");
        helper.assertValueEqual(
                ExtraGear.of(player, ExtraGear.RIGHT_HELMET).getDamageValue(), 0, "the extra helmet is not worn");
        helper.succeed();
    }

    /**
     * When a falling anvil of 8 hits a wither shell whose rider wears a real helmet, should wear each extra helmet by 3:
     * 2 from the helmet pass and 1 from the armor pass, which gets three quarters.
     *
     * <p>Method under test: {@link ShellGear#wear}
     *
     * <p>Morph Part 4 spec §4 (Wear).
     */
    static void anAnvilWearsHelmetsOnly(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.WITHER);
        ServerPlayer player = MorphTestSupport.rider(helper, shell);
        wearForReal(player, EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        put(player, ExtraGear.RIGHT_HELMET, new ItemStack(Items.IRON_HELMET));
        put(player, ExtraGear.LEFT_HELMET, new ItemStack(Items.IRON_HELMET));

        // Act
        shell.hurtServer(helper.getLevel(), helper.getLevel().damageSources().anvil(null), 8.0F);

        // Assert
        helper.assertValueEqual(
                ExtraGear.of(player, ExtraGear.RIGHT_HELMET).getDamageValue(), 3, "the right helmet lost three");
        helper.assertValueEqual(
                ExtraGear.of(player, ExtraGear.LEFT_HELMET).getDamageValue(), 3, "the left helmet lost three");
        helper.succeed();
    }

    /**
     * When a falling anvil of 8 hits a wolf shell whose rider wears a real helmet, should wear the wolf armor by 1 only:
     * the helmet pass is for helmets, and the armor pass gets three quarters.
     *
     * <p>Method under test: {@link ShellGear#wear}
     *
     * <p>Morph Part 4 spec §4 (Wear).
     */
    static void anAnvilWearsWolfArmorOnce(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer player = MorphTestSupport.rider(helper, shell);
        wearForReal(player, EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        put(player, ExtraGear.MATCHING, new ItemStack(Items.WOLF_ARMOR));

        // Act
        shell.hurtServer(helper.getLevel(), helper.getLevel().damageSources().anvil(null), 8.0F);

        // Assert
        helper.assertValueEqual(
                ExtraGear.of(player, ExtraGear.MATCHING).getDamageValue(), 1, "the wolf armor lost one");
        helper.succeed();
    }

    /**
     * When a spider hits a horse shell whose rider has iron horse armor in the matching slot, should leave the armor's
     * damage as it was: horse armor has no durability. This is a guard on vanilla's own rule (the armor is not damageable
     * and its {@code damageOnHurt} is false): it fails only if our code were to use the armor up or remove it.
     *
     * <p>Method under test: {@link ShellGear#wear}
     *
     * <p>Morph Part 4 spec D4.
     */
    static void horseArmorNeverWears(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.HORSE);
        ServerPlayer player = MorphTestSupport.rider(helper, shell);
        ItemStack armor = new ItemStack(Items.IRON_HORSE_ARMOR);
        put(player, ExtraGear.MATCHING, armor);
        int before = armor.getDamageValue();

        // Act
        shell.hurtServer(helper.getLevel(), mobHit(helper), 8.0F);

        // Assert
        helper.assertTrue(
                ExtraGear.of(player, ExtraGear.MATCHING).is(Items.IRON_HORSE_ARMOR), "the armor is still there");
        helper.assertValueEqual(
                ExtraGear.of(player, ExtraGear.MATCHING).getDamageValue(), before, "the damage is as it was");
        helper.succeed();
    }

    /**
     * When the right helmet is one point from breaking and a spider hits the shell, should leave the slot empty (in the
     * attachment and in the open menu), count one broken iron helmet, and keep the real helmet's modifier on the player
     * while the broken one's armor goes.
     *
     * <p>Method under test: {@link ShellGear#wear}
     *
     * <p>Morph Part 4 spec §4 (Wear).
     */
    static void aBreakLeavesTheRealHelmet(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.WITHER);
        ServerPlayer player = MorphTestSupport.rider(helper, shell);
        double base = armor(player);
        ItemStack real = new ItemStack(Items.IRON_HELMET);
        wearForReal(player, EquipmentSlot.HEAD, real);
        double each = declared(real, EquipmentSlot.HEAD, Attributes.ARMOR);
        ItemStack fragile = new ItemStack(Items.IRON_HELMET);
        fragile.setDamageValue(fragile.getMaxDamage() - 1);
        put(player, ExtraGear.RIGHT_HELMET, fragile);
        ShellGear.refreshModifiers(player);
        helper.assertValueEqual(armor(player), base + 2 * each, "setup: both helmets count");
        int[] ids = {0};
        real.forEachModifier(EquipmentSlot.HEAD, (attribute, modifier) -> ids[0]++);

        // Act
        shell.hurtServer(helper.getLevel(), mobHit(helper), 8.0F);

        // Assert
        helper.assertTrue(ExtraGear.of(player, ExtraGear.RIGHT_HELMET).isEmpty(), "the slot is empty");
        helper.assertTrue(
                ExtraSlotGameTests.extra(player, ExtraGear.RIGHT_HELMET)
                        .getItem()
                        .isEmpty(),
                "the open menu shows it");
        helper.assertValueEqual(
                player.getStats().getValue(Stats.ITEM_BROKEN.get(Items.IRON_HELMET)), 1, "one iron helmet is broken");
        helper.assertTrue(ids[0] > 0, "setup: the real helmet has modifiers");
        real.forEachModifier(
                EquipmentSlot.HEAD,
                (attribute, modifier) -> helper.assertTrue(
                        player.getAttribute(attribute).hasModifier(modifier.id()),
                        "the real helmet's modifier is still on"));
        helper.assertValueEqual(armor(player), base + each, "right after the hit only the real helmet's armor is left");
        helper.succeed();
    }
}
