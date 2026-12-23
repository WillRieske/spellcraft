package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.inventing.ModInventing;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/** GameTests for the Inventing Table block's data: its recipe, its drop and its tool. Inventing spec §2.1. */
public final class InventingBlockGameTests {
    /** Not instantiable: every member is static. */
    private InventingBlockGameTests() {}

    /** Registers every GameTest in this class. */
    static void registerAll() {
        SpellcraftGameTests.add(SHARED, "inventing_block_recipe", InventingBlockGameTests::recipe);
        SpellcraftGameTests.add(SHARED, "inventing_block_drops_itself", InventingBlockGameTests::dropsItself);
        SpellcraftGameTests.add(SHARED, "inventing_block_axe_mines_it", InventingBlockGameTests::axeMinesIt);
    }

    /**
     * When a crafting table, an anvil and an enchanting table are in the crafting grid, in either of two orders, the
     * grid should offer one Inventing Table; without the anvil it should offer nothing.
     *
     * <p>Method under test: the recipe {@code spellcraft:inventing_table}
     *
     * @param helper the test helper
     */
    static void recipe(GameTestHelper helper) {
        // Arrange
        CraftingInput full = CraftingInput.of(
                3,
                1,
                List.of(
                        new ItemStack(Items.ENCHANTING_TABLE),
                        new ItemStack(Items.CRAFTING_TABLE),
                        new ItemStack(Items.ANVIL)));
        CraftingInput reversed = CraftingInput.of(
                3,
                1,
                List.of(
                        new ItemStack(Items.ANVIL),
                        new ItemStack(Items.CRAFTING_TABLE),
                        new ItemStack(Items.ENCHANTING_TABLE)));
        CraftingInput short1 = CraftingInput.of(
                2, 1, List.of(new ItemStack(Items.ENCHANTING_TABLE), new ItemStack(Items.CRAFTING_TABLE)));

        // Act
        Optional<ItemStack> made = helper.getLevel()
                .recipeAccess()
                .getRecipeFor(RecipeType.CRAFTING, full, helper.getLevel())
                .map(recipe -> recipe.value().assemble(full));
        boolean reversedOffers = helper.getLevel()
                .recipeAccess()
                .getRecipeFor(RecipeType.CRAFTING, reversed, helper.getLevel())
                .isPresent();
        boolean without = helper.getLevel()
                .recipeAccess()
                .getRecipeFor(RecipeType.CRAFTING, short1, helper.getLevel())
                .isPresent();

        // Assert
        helper.assertTrue(
                made.isPresent() && made.get().is(ModInventing.INVENTING_TABLE_ITEM.get()), "the grid offers a table");
        helper.assertValueEqual(made.orElseThrow().getCount(), 1, "one table");
        helper.assertTrue(reversedOffers, "the grid offers a table in the other order");
        helper.assertFalse(without, "nothing without the anvil");
        helper.succeed();
    }

    /**
     * When an Inventing Table is broken, it should drop itself. In an explosion of radius 1 it should still drop
     * itself every time, and in one of radius 1000 (each roll survives with chance 1 in 1000) it should drop nothing
     * on at least one of 200 rolls, which shows the loot table's {@code survives_explosion} condition is there; the
     * chance that 200 rolls all survive is 1 in 10 to the 600th.
     *
     * <p>Method under test: the loot table {@code spellcraft:blocks/inventing_table}
     *
     * @param helper the test helper
     */
    static void dropsItself(GameTestHelper helper) {
        // Arrange
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, ModInventing.INVENTING_TABLE.get());

        // Act
        List<ItemStack> drops = Block.getDrops(
                helper.getBlockState(pos), helper.getLevel(), helper.absolutePos(pos), null, null, ItemStack.EMPTY);

        // Assert
        helper.assertValueEqual(drops.size(), 1, "one stack");
        helper.assertTrue(drops.getFirst().is(ModInventing.INVENTING_TABLE_ITEM.get()), "the table itself");

        // Act & Assert: explosions
        int gentleEmpty = 0;
        int violentEmpty = 0;
        for (int roll = 0; roll < 200; roll++) {
            gentleEmpty += explosionDrops(helper, pos, 1.0F).isEmpty() ? 1 : 0;
            violentEmpty += explosionDrops(helper, pos, 1000.0F).isEmpty() ? 1 : 0;
        }
        helper.assertValueEqual(gentleEmpty, 0, "a radius of 1 always lets the table drop");
        helper.assertTrue(violentEmpty > 0, "a radius of 1000 destroys the drop on some roll");
        helper.succeed();
    }

    /** What the table at {@code pos} drops when an explosion of {@code radius} destroys it. */
    private static List<ItemStack> explosionDrops(GameTestHelper helper, BlockPos pos, float radius) {
        LootParams.Builder params = new LootParams.Builder(helper.getLevel())
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(helper.absolutePos(pos)))
                .withParameter(LootContextParams.TOOL, ItemStack.EMPTY)
                .withParameter(LootContextParams.EXPLOSION_RADIUS, radius);
        return helper.getBlockState(pos).getDrops(params);
    }

    /**
     * When the Inventing Table's block state is asked for its tags, it should be mineable with an axe.
     *
     * <p>Method under test: the tag {@code minecraft:mineable/axe}
     *
     * @param helper the test helper
     */
    static void axeMinesIt(GameTestHelper helper) {
        helper.assertTrue(
                ModInventing.INVENTING_TABLE.get().defaultBlockState().is(BlockTags.MINEABLE_WITH_AXE),
                "mineable with an axe");
        helper.succeed();
    }
}
