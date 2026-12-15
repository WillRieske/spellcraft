package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.inventing.Body;
import io.github.willrieske.spellcraft.inventing.Description;
import io.github.willrieske.spellcraft.inventing.InventionItem;
import io.github.willrieske.spellcraft.inventing.InventionStacks;
import io.github.willrieske.spellcraft.inventing.ModInventing;
import io.github.willrieske.spellcraft.inventing.Part;
import io.github.willrieske.spellcraft.inventing.rules.InventionNumber;
import io.github.willrieske.spellcraft.inventing.rules.Kind;
import io.github.willrieske.spellcraft.inventing.rules.Prices;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** GameTests for a copy of an invention: what it carries and how it acts. Inventing spec §4.1, §5.1 to §5.4. */
public final class InventingCopyGameTests {
    /** The durability a netherite sword has. */
    private static final int SWORD_DURABILITY = 2031;

    /** Recorded numbers that no part gives: what a rebalanced sword might have given when the page was made. */
    private static final Map<String, Double> REBALANCED =
            Map.of(InventionNumber.DAMAGE.id(), 99.0, InventionNumber.ATTACK_SPEED.id(), 3.0);

    /** Not instantiable: every member is static. */
    private InventingCopyGameTests() {}

    /** Registers every test of this class. */
    static void registerAll() {
        SpellcraftGameTests.add(SHARED, "inventing_copy_melee_numbers", InventingCopyGameTests::meleeNumbers);
        SpellcraftGameTests.add(SHARED, "inventing_copy_melee_hit_takes_a_use", InventingCopyGameTests::hitTakesAUse);
        SpellcraftGameTests.add(SHARED, "inventing_copy_last_use_breaks", InventingCopyGameTests::lastUseBreaks);
        SpellcraftGameTests.add(SHARED, "inventing_copy_unlimited_never_wears", InventingCopyGameTests::unlimited);
        SpellcraftGameTests.add(SHARED, "inventing_copy_creative_uses_none", InventingCopyGameTests::creativeUsesNone);
        SpellcraftGameTests.add(
                SHARED, "inventing_copy_melee_breaks_nothing_in_creative", InventingCopyGameTests::meleeInCreative);
        SpellcraftGameTests.add(SHARED, "inventing_copy_tool_mines", InventingCopyGameTests::toolMines);
        SpellcraftGameTests.add(
                SHARED, "inventing_copy_tool_sword_block_rate", InventingCopyGameTests::toolSwordBlockRate);
        SpellcraftGameTests.add(
                SHARED, "inventing_copy_last_use_breaks_tool", InventingCopyGameTests::lastUseBreaksTool);
        SpellcraftGameTests.add(SHARED, "inventing_copy_food_bite", InventingCopyGameTests::foodBite);
        SpellcraftGameTests.add(SHARED, "inventing_copy_food_after_effects", InventingCopyGameTests::foodAfterEffects);
        SpellcraftGameTests.add(
                SHARED, "inventing_copy_last_use_breaks_food", InventingCopyGameTests::lastUseBreaksFood);
        SpellcraftGameTests.add(
                SHARED, "inventing_copy_instant_food_gets_a_bite", InventingCopyGameTests::instantFoodGetsABite);
        SpellcraftGameTests.add(SHARED, "inventing_copy_blank_does_nothing", InventingCopyGameTests::blank);
        SpellcraftGameTests.add(SHARED, "inventing_copy_uses_recorded_numbers", InventingCopyGameTests::recorded);
        SpellcraftGameTests.add(
                SHARED, "inventing_copy_equal_when_part_rebalanced", InventingCopyGameTests::equalWhenPartRebalanced);
        SpellcraftGameTests.add(
                SHARED, "inventing_copy_unreadable_is_blank_here", InventingCopyGameTests::unreadableIsBlankHere);
        SpellcraftGameTests.add(SHARED, "inventing_copy_sync_repairs", InventingCopyGameTests::syncRepairs);
        SpellcraftGameTests.add(
                SHARED, "inventing_copy_sync_writes_only_what_differs", InventingCopyGameTests::syncSkipsWhatMatches);
        SpellcraftGameTests.add(SHARED, "inventing_copy_repaired_in_hand", 60, 0, InventingCopyGameTests::inHand);
        SpellcraftGameTests.add(SHARED, "inventing_part_keeps_type_and_potion", InventingCopyGameTests::partOf);
        SpellcraftGameTests.add(SHARED, "inventing_copy_refuses_enchanting", InventingCopyGameTests::notEnchantable);
        SpellcraftGameTests.add(
                SHARED, "inventing_copy_tooltip_tells_blank_from_unreadable", InventingCopyGameTests::tooltip);
    }

    /** The value {@code attribute} comes to on {@code stack} in the main hand, added to {@code base}. */
    private static double attribute(ItemStack stack, Holder<Attribute> attribute, double base) {
        return stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY)
                .compute(attribute, base, EquipmentSlot.MAINHAND);
    }

    /**
     * When a melee copy is made from a netherite sword with one damage step and two attack speed steps, it should hit
     * for 10 at an attack speed of 2.4, carry the name, and have the sword's durability.
     *
     * <p>Method under test: {@link InventionStacks#copy(Description)}
     */
    static void meleeNumbers(GameTestHelper helper) {
        // Arrange & Act
        ItemStack copy = InventingTestSupport.copy(
                Kind.MELEE,
                Items.STICK,
                Items.NETHERITE_SWORD,
                Map.of(InventionNumber.DAMAGE, 1, InventionNumber.ATTACK_SPEED, 2),
                SWORD_DURABILITY);

        // Assert
        helper.assertValueEqual(attribute(copy, Attributes.ATTACK_DAMAGE, 1.0), 10.0, "damage");
        // The sword's modifier is the float -2.4F, so the sum is 2.39999986 in double: 1e-6 is the right width.
        helper.assertTrue(Math.abs(attribute(copy, Attributes.ATTACK_SPEED, 4.0) - 2.4) < 1e-6, "attack speed 2.4");
        helper.assertValueEqual(copy.getHoverName().getString(), "Test", "name");
        helper.assertValueEqual(copy.getMaxDamage(), SWORD_DURABILITY, "durability");
        helper.assertValueEqual(copy.getDamageValue(), 0, "starts with every use left");
        helper.assertValueEqual(copy.getMaxStackSize(), 1, "one to a stack");
        helper.succeed();
    }

    /**
     * When a creative player swings a melee copy at a block, it should not break, as with a sword; a survival player
     * should still break it, at bare-hand speed and with no use taken.
     *
     * <p>Method under test: {@link InventionStacks#copy(Description)}
     */
    static void meleeInCreative(GameTestHelper helper) {
        // Arrange
        ServerPlayer creative = MockPlayers.inLevel(helper, GameType.CREATIVE);
        ServerPlayer survival = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        ItemStack copy = InventingTestSupport.copy(Kind.MELEE, Items.STICK, Items.NETHERITE_SWORD, Map.of(), 100);
        BlockState stone = Blocks.STONE.defaultBlockState();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.STONE);

        // Act
        boolean creativeBreaks = copy.getItem().canDestroyBlock(copy, stone, helper.getLevel(), pos, creative);
        boolean survivalBreaks = copy.getItem().canDestroyBlock(copy, stone, helper.getLevel(), pos, survival);
        copy.mineBlock(helper.getLevel(), stone, pos, survival);

        // Assert
        helper.assertFalse(creativeBreaks, "a creative player breaks nothing with it");
        helper.assertTrue(survivalBreaks, "a survival player still breaks blocks");
        helper.assertValueEqual(copy.getDestroySpeed(stone), 1.0F, "bare-hand speed");
        helper.assertFalse(copy.isCorrectToolForDrops(stone), "no tool's drops");
        helper.assertValueEqual(copy.getDamageValue(), 0, "no use for the block");
        helper.succeed();
    }

    /**
     * When a survival player hits a mob with a melee copy, the copy should lose exactly one use.
     *
     * <p>Method under test: {@link ItemStack#postHurtEnemy}, through the copy's weapon data
     */
    static void hitTakesAUse(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        ItemStack copy = InventingTestSupport.copy(Kind.MELEE, Items.STICK, Items.NETHERITE_SWORD, Map.of(), 100);
        GameTestSupport.hold(player, copy);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(1, 1, 1));

        // Act
        copy.postHurtEnemy(zombie, player);

        // Assert
        helper.assertValueEqual(copy.getDamageValue(), 1, "one use taken");
        helper.succeed();
    }

    /**
     * When a copy with one use left is used, it should break.
     *
     * <p>Method under test: {@link ItemStack#postHurtEnemy}, through the copy's weapon data
     */
    static void lastUseBreaks(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        ItemStack copy = InventingTestSupport.copy(Kind.MELEE, Items.STICK, Items.NETHERITE_SWORD, Map.of(), 1);
        GameTestSupport.hold(player, copy);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(1, 1, 1));

        // Act
        copy.postHurtEnemy(zombie, player);

        // Assert
        helper.assertTrue(copy.isEmpty(), "the copy broke");
        helper.succeed();
    }

    /**
     * When an unlimited copy is used, it should be unbreakable, have no durability bar and lose nothing.
     *
     * <p>Method under test: {@link InventionStacks#copy(Description)}
     */
    static void unlimited(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        ItemStack copy =
                InventingTestSupport.copy(Kind.MELEE, Items.STICK, Items.NETHERITE_SWORD, Map.of(), Prices.UNLIMITED);
        GameTestSupport.hold(player, copy);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(1, 1, 1));

        // Act
        copy.postHurtEnemy(zombie, player);

        // Assert
        helper.assertTrue(copy.has(DataComponents.UNBREAKABLE), "unbreakable");
        helper.assertFalse(copy.has(DataComponents.MAX_DAMAGE), "no durability bar");
        helper.assertFalse(copy.isDamageableItem(), "never wears");
        helper.assertFalse(copy.isEmpty(), "still there");
        helper.succeed();
    }

    /**
     * When a creative player uses a copy, it should lose no use.
     *
     * <p>Method under test: {@link ItemStack#postHurtEnemy}, through the copy's weapon data
     */
    static void creativeUsesNone(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.CREATIVE);
        ItemStack copy = InventingTestSupport.copy(Kind.MELEE, Items.STICK, Items.NETHERITE_SWORD, Map.of(), 100);
        GameTestSupport.hold(player, copy);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(1, 1, 1));

        // Act
        copy.postHurtEnemy(zombie, player);

        // Assert
        helper.assertValueEqual(copy.getDamageValue(), 0, "no use taken");
        helper.succeed();
    }

    /**
     * When a tool copy is made from an iron pickaxe with four mining speed steps, it should mine stone twice as fast
     * as the pickaxe, drop what stone drops, keep the pickaxe's damage and attack speed, and lose one use for a block
     * and one for a hit (the pickaxe's own hit takes 2).
     *
     * <p>Method under test: {@link InventionStacks#copy(Description)}
     */
    static void toolMines(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        ItemStack pickaxe = new ItemStack(Items.IRON_PICKAXE);
        ItemStack copy = InventingTestSupport.copy(
                Kind.TOOL, Items.STICK, Items.IRON_PICKAXE, Map.of(InventionNumber.MINING_SPEED, 4), 250);
        GameTestSupport.hold(player, copy);
        BlockState stone = Blocks.STONE.defaultBlockState();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.STONE);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(2, 1, 1));

        // Act
        copy.mineBlock(helper.getLevel(), stone, pos, player);
        copy.postHurtEnemy(zombie, player);

        // Assert
        helper.assertValueEqual(copy.getDestroySpeed(stone), pickaxe.getDestroySpeed(stone) * 2.0F, "mining speed");
        helper.assertTrue(copy.isCorrectToolForDrops(stone), "drops what stone drops");
        helper.assertFalse(copy.isCorrectToolForDrops(Blocks.OBSIDIAN.defaultBlockState()), "not obsidian");
        helper.assertValueEqual(
                attribute(copy, Attributes.ATTACK_DAMAGE, 1.0),
                attribute(pickaxe, Attributes.ATTACK_DAMAGE, 1.0),
                "the pickaxe's damage");
        helper.assertValueEqual(
                attribute(copy, Attributes.ATTACK_SPEED, 4.0),
                attribute(pickaxe, Attributes.ATTACK_SPEED, 4.0),
                "the pickaxe's attack speed");
        helper.assertValueEqual(copy.getDamageValue(), 2, "one use for the block, one for the hit");
        helper.succeed();
    }

    /**
     * When a tool copy is made from a netherite sword with a mining speed step and mines cobweb, it should lose one
     * use (a sword's own rate is 2) and have a finite mining speed, though the sword's cobweb rule is the largest
     * float.
     *
     * <p>Method under test: {@link InventionStacks#copy(Description)}
     */
    static void toolSwordBlockRate(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        ItemStack copy = InventingTestSupport.copy(
                Kind.TOOL, Items.STICK, Items.NETHERITE_SWORD, Map.of(InventionNumber.MINING_SPEED, 4), 100);
        GameTestSupport.hold(player, copy);
        BlockState cobweb = Blocks.COBWEB.defaultBlockState();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.COBWEB);

        // Act
        copy.mineBlock(helper.getLevel(), cobweb, pos, player);

        // Assert
        helper.assertValueEqual(copy.getDamageValue(), 1, "one use per block, not the sword's own 2");
        helper.assertTrue(Float.isFinite(copy.getDestroySpeed(cobweb)), "a finite mining speed");
        helper.succeed();
    }

    /**
     * When a tool copy with one use left mines a block, it should break.
     *
     * <p>Method under test: {@link ItemStack#mineBlock}, through the copy's tool data
     */
    static void lastUseBreaksTool(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        ItemStack copy = InventingTestSupport.copy(Kind.TOOL, Items.STICK, Items.IRON_PICKAXE, Map.of(), 1);
        GameTestSupport.hold(player, copy);
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.STONE);

        // Act
        copy.mineBlock(helper.getLevel(), Blocks.STONE.defaultBlockState(), pos, player);

        // Assert
        helper.assertTrue(copy.isEmpty(), "the copy broke");
        helper.succeed();
    }

    /**
     * When a hungry survival player finishes a bite of a food copy made from bread with one hunger step, the copy
     * should feed 6 (5 plus a quarter, rounded), stay in the hand whole and lose one use.
     *
     * <p>Method under test: {@link InventionItem#finishUsingItem}
     */
    static void foodBite(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        player.getFoodData().setFoodLevel(10);
        ItemStack copy =
                InventingTestSupport.copy(Kind.FOOD, Items.STICK, Items.BREAD, Map.of(InventionNumber.HUNGER, 1), 16);
        GameTestSupport.hold(player, copy);

        // Act
        ItemStack after = copy.finishUsingItem(helper.getLevel(), player);

        // Assert
        helper.assertValueEqual(copy.get(DataComponents.FOOD).nutrition(), 6, "hunger rounded");
        helper.assertValueEqual(
                copy.get(DataComponents.FOOD).saturation(),
                Items.BREAD.components().get(DataComponents.FOOD).saturation(),
                "saturation kept at 0 steps");
        helper.assertValueEqual(player.getFoodData().getFoodLevel(), 16, "fed 6");
        helper.assertTrue(after == copy, "the same stack comes back");
        helper.assertValueEqual(copy.getCount(), 1, "still whole");
        helper.assertValueEqual(copy.getDamageValue(), 1, "one use per bite");
        helper.succeed();
    }

    /**
     * When a food copy made from a golden apple is eaten, the eater should get the apple's after-effects, and the
     * copy should stay always-edible.
     *
     * <p>Method under test: {@link InventionItem#finishUsingItem}
     */
    static void foodAfterEffects(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        ItemStack copy = InventingTestSupport.copy(Kind.FOOD, Items.STICK, Items.GOLDEN_APPLE, Map.of(), 16);
        GameTestSupport.hold(player, copy);

        // Act
        copy.finishUsingItem(helper.getLevel(), player);

        // Assert
        helper.assertTrue(player.hasEffect(MobEffects.REGENERATION), "regeneration");
        helper.assertTrue(player.hasEffect(MobEffects.ABSORPTION), "absorption");
        helper.assertTrue(copy.get(DataComponents.FOOD).canAlwaysEat(), "a golden apple stays always-edible");
        helper.succeed();
    }

    /**
     * When a food copy with one use left is eaten, the bite should empty the copy and still feed.
     *
     * <p>Method under test: {@link InventionItem#finishUsingItem}
     */
    static void lastUseBreaksFood(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        player.getFoodData().setFoodLevel(10);
        ItemStack copy = InventingTestSupport.copy(Kind.FOOD, Items.STICK, Items.BREAD, Map.of(), 1);
        GameTestSupport.hold(player, copy);

        // Act
        copy.finishUsingItem(helper.getLevel(), player);

        // Assert
        helper.assertTrue(copy.isEmpty(), "the copy broke");
        helper.assertTrue(player.getFoodData().getFoodLevel() > 10, "the last bite still fed");
        helper.succeed();
    }

    /**
     * When a power part's eating time is zero, the copy's should be one tick, so that eating goes through the
     * item's own bite and not through the shrinking vanilla uses for an instant meal; any other time stays as it is.
     *
     * <p>Method under test: {@link InventionStacks#withABite(Consumable)}
     */
    static void instantFoodGetsABite(GameTestHelper helper) {
        // Arrange
        Consumable usual = Consumables.DEFAULT_FOOD;
        Consumable instant = new Consumable(
                0.0F, usual.animation(), usual.sound(), usual.hasConsumeParticles(), usual.onConsumeEffects());

        // Act & Assert
        helper.assertValueEqual(InventionStacks.withABite(instant).consumeTicks(), 1, "one tick, not none");
        helper.assertValueEqual(InventionStacks.withABite(usual), usual, "a usual time is kept");
        helper.succeed();
    }

    /**
     * When an invention item has no description, it should be named by the blank invention's key and carry nothing
     * that acts.
     *
     * <p>Method under test: {@link InventionStacks#sync(ItemStack)}
     */
    static void blank(GameTestHelper helper) {
        // Arrange
        ItemStack blank = new ItemStack(ModInventing.INVENTION.get());

        // Act
        InventionStacks.sync(blank);

        // Assert
        helper.assertTrue(
                blank.getItemName().getContents() instanceof TranslatableContents c
                        && c.getKey().equals("item.spellcraft.invention"),
                "named by the blank key");
        helper.assertFalse(blank.has(DataComponents.WEAPON), "no weapon data");
        helper.assertFalse(blank.has(DataComponents.TOOL), "no tool data");
        helper.assertFalse(blank.has(DataComponents.FOOD), "no food data");
        helper.assertFalse(blank.isDamageableItem(), "no durability");
        helper.succeed();
    }

    /**
     * When a description records a damage of 99, a copy should hit for 99 whatever its power part gives today, so
     * every copy of one invention is the same.
     *
     * <p>Method under test: {@link InventionStacks#copy(Description)}
     */
    static void recorded(GameTestHelper helper) {
        // Arrange
        Description made = InventingTestSupport.describe(
                Kind.MELEE, Items.STICK, Items.NETHERITE_SWORD, Map.of(), SWORD_DURABILITY, "Old");

        // Act
        ItemStack copy = InventionStacks.copy(withValues(made, REBALANCED));

        // Assert
        helper.assertValueEqual(attribute(copy, Attributes.ATTACK_DAMAGE, 1.0), 99.0, "recorded damage");
        helper.assertValueEqual(attribute(copy, Attributes.ATTACK_SPEED, 4.0), 3.0, "recorded attack speed");
        helper.succeed();
    }

    /**
     * When two copies are made from one description, they should be the same item with the same components, whatever
     * the power part gives today; a description that records other numbers gives a copy that differs, so the numbers
     * a copy carries come from the description alone. This is Inventing spec §4.1 ("every copy of it is built from
     * the recorded values") and §13.2 ("two copies of one page are equal"); a copy is a pure function of its
     * description.
     *
     * <p>Method under test: {@link InventionStacks#copy(Description)}
     */
    static void equalWhenPartRebalanced(GameTestHelper helper) {
        // Arrange
        Description made = InventingTestSupport.describe(
                Kind.MELEE, Items.STICK, Items.NETHERITE_SWORD, Map.of(), SWORD_DURABILITY, "Twin");

        // Act
        ItemStack first = InventionStacks.copy(made);
        ItemStack second = InventionStacks.copy(made);
        ItemStack rebalanced = InventionStacks.copy(withValues(made, REBALANCED));

        // Assert
        helper.assertTrue(ItemStack.isSameItemSameComponents(first, second), "copies of one description are equal");
        helper.assertFalse(ItemStack.isSameItemSameComponents(first, rebalanced), "other recorded numbers differ");
        helper.assertValueEqual(attribute(rebalanced, Attributes.ATTACK_DAMAGE, 1.0), 99.0, "the recorded damage");
        helper.succeed();
    }

    /**
     * When a readable copy's description becomes unreadable here (an unknown shape item, power item or potion, an
     * unknown kind, a newer format, or an enchantment, which step 1a knows none of), sync should leave only the name,
     * the wear and the description, which should survive a save and a load; when the good description is back, sync
     * should put the weapon data back. This is Inventing spec §4.1.
     *
     * <p>Method under test: {@link InventionStacks#sync(ItemStack)}
     */
    static void unreadableIsBlankHere(GameTestHelper helper) {
        // Arrange
        Description good = InventingTestSupport.describe(
                Kind.MELEE, Items.STICK, Items.NETHERITE_SWORD, Map.of(), SWORD_DURABILITY, "Moonhat");
        Body body = good.body();
        Part gonePart = new Part(Identifier.parse("gone:thing"), Optional.empty());
        Map<String, Body> variants = new LinkedHashMap<>();
        variants.put("unknown shape item", brokenBody(body, body.format(), body.kind(), gonePart, body.power()));
        variants.put("unknown power item", brokenBody(body, body.format(), body.kind(), body.shape(), gonePart));
        variants.put(
                "unknown potion",
                brokenBody(
                        body,
                        body.format(),
                        body.kind(),
                        body.shape(),
                        new Part(body.power().item(), Optional.of(Identifier.parse("gone:brew")))));
        variants.put("unknown kind", brokenBody(body, body.format(), "hat", body.shape(), body.power()));
        variants.put("newer format", brokenBody(body, body.format() + 1, body.kind(), body.shape(), body.power()));
        variants.put(
                "enchantments",
                new Body(
                        body.format(),
                        body.kind(),
                        body.shape(),
                        body.power(),
                        body.steps(),
                        body.values(),
                        body.startDurability(),
                        body.durability(),
                        Map.of(Identifier.withDefaultNamespace("sharpness"), 1)));

        variants.forEach((label, broken) -> {
            ItemStack copy = InventionStacks.copy(good);
            copy.setDamageValue(3);
            Description unreadable =
                    new Description(broken, good.name(), good.inventorName(), good.inventorId(), good.pageId());

            // Act
            copy.set(ModInventing.DESCRIPTION, unreadable);
            InventionStacks.sync(copy);
            ItemStack loaded = saveAndLoad(helper, copy);

            // Assert
            helper.assertFalse(copy.has(DataComponents.WEAPON), label + ": no weapon data");
            // Every item type starts with an empty modifier list, so "none" is an empty list, not an absent one.
            helper.assertValueEqual(
                    copy.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY),
                    ItemAttributeModifiers.EMPTY,
                    label + ": no attribute modifiers");
            helper.assertFalse(copy.has(DataComponents.MAX_DAMAGE), label + ": no durability");
            helper.assertValueEqual(copy.getOrDefault(DataComponents.DAMAGE, 0), 3, label + ": wear kept");
            helper.assertValueEqual(copy.getHoverName().getString(), "Moonhat", label + ": name kept");
            helper.assertValueEqual(loaded.get(ModInventing.DESCRIPTION), unreadable, label + ": description kept");
            helper.assertFalse(loaded.has(DataComponents.WEAPON), label + ": still no weapon data after a load");

            // Act again: the world knows everything again
            copy.set(ModInventing.DESCRIPTION, good);
            InventionStacks.sync(copy);

            // Assert again
            helper.assertTrue(copy.has(DataComponents.WEAPON), label + ": weapon data back");
            helper.assertValueEqual(copy.getMaxDamage(), SWORD_DURABILITY, label + ": durability back");
            helper.assertValueEqual(copy.getDamageValue(), 3, label + ": wear kept through both");
        });
        helper.succeed();
    }

    /**
     * When a melee copy, a tool copy, a sword's tool copy and a food copy are saved and loaded, then synced, sync
     * should change nothing: a held copy that is in line with its description is not rewritten every second. The sword's cobweb rule
     * holds its blocks in a direct set, which is the likeliest to compare unequal after a load.
     *
     * <p>Method under test: {@link InventionStacks#sync(ItemStack)}
     */
    static void syncSkipsWhatMatches(GameTestHelper helper) {
        // Arrange
        List<ItemStack> copies = List.of(
                InventingTestSupport.copy(
                        Kind.MELEE, Items.STICK, Items.NETHERITE_SWORD, Map.of(InventionNumber.DAMAGE, 1), 100),
                InventingTestSupport.copy(Kind.TOOL, Items.STICK, Items.IRON_PICKAXE, Map.of(), 250),
                InventingTestSupport.copy(
                        Kind.TOOL, Items.STICK, Items.NETHERITE_SWORD, Map.of(InventionNumber.MINING_SPEED, 2), 100),
                InventingTestSupport.copy(Kind.FOOD, Items.STICK, Items.BREAD, Map.of(), 16));

        for (ItemStack copy : copies) {
            ItemStack loaded = saveAndLoad(helper, copy);
            DataComponentPatch before = loaded.getComponentsPatch();

            // Act
            InventionStacks.sync(loaded);

            // Assert
            helper.assertValueEqual(loaded.getComponentsPatch(), before, "sync wrote nothing to a copy in line");
        }
        helper.succeed();
    }

    /** {@code body} with its format, kind, shape and power replaced: a description this world cannot read. */
    private static Body brokenBody(Body body, int format, String kind, Part shape, Part power) {
        return new Body(
                format,
                kind,
                shape,
                power,
                body.steps(),
                body.values(),
                body.startDurability(),
                body.durability(),
                body.enchantments());
    }

    /** {@code description} with other recorded numbers. */
    private static Description withValues(Description description, Map<String, Double> values) {
        Body body = description.body();
        Body changed = new Body(
                body.format(),
                body.kind(),
                body.shape(),
                body.power(),
                body.steps(),
                values,
                body.startDurability(),
                body.durability(),
                body.enchantments());
        return new Description(
                changed,
                description.name(),
                description.inventorName(),
                description.inventorId(),
                description.pageId());
    }

    /** {@code stack} saved to NBT and loaded back, as a world save and load does. */
    private static ItemStack saveAndLoad(GameTestHelper helper, ItemStack stack) {
        RegistryOps<Tag> ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        Tag saved = ItemStack.CODEC.encodeStart(ops, stack).getOrThrow();
        return ItemStack.CODEC.parse(ops, saved).getOrThrow();
    }

    /**
     * When a tool copy has lost its tool data and has been used three times, sync should put the tool data back and
     * leave the wear as it was.
     *
     * <p>Method under test: {@link InventionStacks#sync(ItemStack)}
     */
    static void syncRepairs(GameTestHelper helper) {
        // Arrange
        ItemStack copy = InventingTestSupport.copy(Kind.TOOL, Items.STICK, Items.IRON_PICKAXE, Map.of(), 250);
        Tool tool = copy.get(DataComponents.TOOL);
        copy.remove(DataComponents.TOOL);
        copy.setDamageValue(3);

        // Act
        InventionStacks.sync(copy);

        // Assert
        helper.assertValueEqual(copy.get(DataComponents.TOOL), tool, "tool data back");
        helper.assertValueEqual(copy.getDamageValue(), 3, "wear untouched");
        helper.succeed();
    }

    /**
     * When a tool copy that lost its tool data and a food copy that lost its food data are in a player's hand, the
     * item should put the data back within a second and leave the wear (3 uses) as it was. It should write nothing
     * off its once-a-second schedule, and nothing to a copy that is not in a hand (an armor slot, or a plain
     * inventory slot, which vanilla gives as no slot at all).
     *
     * <p>Method under test: {@link InventionItem#inventoryTick}
     */
    static void inHand(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        ItemStack tool = InventingTestSupport.copy(Kind.TOOL, Items.STICK, Items.IRON_PICKAXE, Map.of(), 250);
        ItemStack food = InventingTestSupport.copy(Kind.FOOD, Items.STICK, Items.BREAD, Map.of(), 16);
        tool.remove(DataComponents.TOOL);
        food.remove(DataComponents.FOOD);
        tool.setDamageValue(3);
        food.setDamageValue(3);
        GameTestSupport.hold(player, tool);
        ItemStack offSchedule = InventingTestSupport.copy(Kind.TOOL, Items.STICK, Items.IRON_PICKAXE, Map.of(), 250);
        ItemStack inArmorSlot = InventingTestSupport.copy(Kind.TOOL, Items.STICK, Items.IRON_PICKAXE, Map.of(), 250);
        ItemStack inInventory = InventingTestSupport.copy(Kind.TOOL, Items.STICK, Items.IRON_PICKAXE, Map.of(), 250);
        offSchedule.remove(DataComponents.TOOL);
        inArmorSlot.remove(DataComponents.TOOL);
        inInventory.remove(DataComponents.TOOL);
        boolean[] sawOffSchedule = {false};

        // Act & Assert: a mock player is never ticked, so the item's tick is called by hand each game tick
        helper.succeedWhen(() -> {
            tool.getItem().inventoryTick(tool, helper.getLevel(), player, EquipmentSlot.MAINHAND);
            food.getItem().inventoryTick(food, helper.getLevel(), player, EquipmentSlot.OFFHAND);
            // a held copy ticked only on game ticks that are not on the schedule stays as it is
            if (helper.getLevel().getGameTime() % 20 != 0) {
                offSchedule.getItem().inventoryTick(offSchedule, helper.getLevel(), player, EquipmentSlot.MAINHAND);
                sawOffSchedule[0] = true;
            }
            helper.assertFalse(offSchedule.has(DataComponents.TOOL), "nothing written off schedule");
            // copies that are not held are ticked on every game tick, the scheduled ones too, and stay as they are
            inArmorSlot.getItem().inventoryTick(inArmorSlot, helper.getLevel(), player, EquipmentSlot.HEAD);
            inInventory.getItem().inventoryTick(inInventory, helper.getLevel(), player, null);
            helper.assertFalse(inArmorSlot.has(DataComponents.TOOL), "nothing written in an armor slot");
            helper.assertFalse(inInventory.has(DataComponents.TOOL), "nothing written in an inventory slot");
            helper.assertTrue(sawOffSchedule[0], "a tick off the schedule was seen");
            helper.assertTrue(tool.has(DataComponents.TOOL), "tool data back");
            helper.assertTrue(food.has(DataComponents.FOOD), "food data back");
            helper.assertValueEqual(tool.getDamageValue(), 3, "tool wear unchanged");
            helper.assertValueEqual(food.getDamageValue(), 3, "food wear unchanged");
        });
    }

    /**
     * When a worn, renamed, enchanted sword and a new one are recorded as parts, they should be the same part; a
     * potion should keep its named potion.
     *
     * <p>Method under test: {@link Part#of(ItemStack)}
     */
    static void partOf(GameTestHelper helper) {
        // Arrange
        ItemStack used = new ItemStack(Items.NETHERITE_SWORD);
        used.setDamageValue(500);
        used.set(DataComponents.CUSTOM_NAME, Component.literal("Old Faithful"));
        used.enchant(
                helper.getLevel()
                        .registryAccess()
                        .lookupOrThrow(Registries.ENCHANTMENT)
                        .getOrThrow(Enchantments.SHARPNESS),
                5);
        ItemStack potion = new ItemStack(Items.POTION);
        potion.set(DataComponents.POTION_CONTENTS, new PotionContents(Potions.HEALING));

        // Act & Assert
        helper.assertValueEqual(Part.of(used), Part.of(new ItemStack(Items.NETHERITE_SWORD)), "only the type");
        helper.assertValueEqual(
                Part.of(potion).potion(), Optional.of(Identifier.withDefaultNamespace("healing")), "the potion");
        helper.assertTrue(
                Part.of(potion)
                        .stack()
                        .orElseThrow()
                        .get(DataComponents.POTION_CONTENTS)
                        .is(Potions.HEALING),
                "and back");
        helper.succeed();
    }

    /**
     * When the tooltip of a blank copy, of a copy whose description this world cannot read, and of a readable copy is
     * collected, each should name its own lines: the blank key alone; the inventor then the "missing" key; and the
     * inventor, the kind and the two parts.
     *
     * <p>Method under test: {@link InventionItem#appendHoverText}
     */
    static void tooltip(GameTestHelper helper) {
        // Arrange
        ItemStack blank = new ItemStack(ModInventing.INVENTION.get());
        Description good = InventingTestSupport.describe(
                Kind.MELEE, Items.STICK, Items.NETHERITE_SWORD, Map.of(), SWORD_DURABILITY, "Moonhat");
        ItemStack readable = InventionStacks.copy(good);
        ItemStack unreadable = InventionStacks.copy(good);
        Body body = good.body();
        unreadable.set(
                ModInventing.DESCRIPTION,
                new Description(
                        brokenBody(body, body.format(), "hat", body.shape(), body.power()),
                        good.name(),
                        good.inventorName(),
                        good.inventorId(),
                        good.pageId()));

        // Act & Assert
        helper.assertValueEqual(tooltipKeys(helper, blank), List.of(InventionItem.BLANK_KEY), "blank");
        helper.assertValueEqual(
                tooltipKeys(helper, unreadable),
                List.of(InventionItem.INVENTOR_KEY, InventionItem.MISSING_KEY),
                "unreadable");
        helper.assertValueEqual(
                tooltipKeys(helper, readable),
                List.of(InventionItem.INVENTOR_KEY, InventionItem.KIND_KEY + Kind.MELEE.id(), InventionItem.PARTS_KEY),
                "readable");
        helper.succeed();
    }

    /** The translation key of each line {@code stack}'s item writes in its tooltip, in order. */
    @SuppressWarnings("deprecation") // appendHoverText is the hook under test (see InventionItem)
    private static List<String> tooltipKeys(GameTestHelper helper, ItemStack stack) {
        List<Component> lines = new ArrayList<>();
        stack.getItem()
                .appendHoverText(
                        stack,
                        Item.TooltipContext.of(helper.getLevel()),
                        TooltipDisplay.DEFAULT,
                        lines::add,
                        TooltipFlag.NORMAL);
        return lines.stream()
                .map(line -> line.getContents() instanceof TranslatableContents c ? c.getKey() : "not a translation")
                .toList();
    }

    /**
     * When a copy is offered to the enchanting table's test and to an enchantment's own, both should refuse it.
     *
     * <p>Method under test: {@link ItemStack#isEnchantable()} and {@code supportsEnchantment}, on a copy
     */
    static void notEnchantable(GameTestHelper helper) {
        // Arrange
        ItemStack copy = InventingTestSupport.copy(Kind.MELEE, Items.STICK, Items.NETHERITE_SWORD, Map.of(), 100);
        Holder<Enchantment> sharpness = helper.getLevel()
                .registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.SHARPNESS);

        // Act & Assert
        helper.assertTrue(new ItemStack(Items.IRON_SWORD).isEnchantable(), "control: an iron sword can be enchanted");
        helper.assertTrue(
                new ItemStack(Items.IRON_SWORD).supportsEnchantment(sharpness),
                "control: Sharpness fits an iron sword");
        helper.assertFalse(copy.isEnchantable(), "the enchanting table refuses it");
        helper.assertFalse(copy.supportsEnchantment(sharpness), "/enchant refuses it");
        helper.succeed();
    }
}
