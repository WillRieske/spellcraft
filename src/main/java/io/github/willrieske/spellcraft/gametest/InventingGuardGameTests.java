package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.inventing.CopyGuards;
import io.github.willrieske.spellcraft.inventing.rules.Kind;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;

/**
 * GameTests that the anvil, the grindstone and the crafting grid refuse a copy. Each has a control that shows
 * vanilla doing the thing to an iron sword. Inventing spec §4.4.
 */
public final class InventingGuardGameTests {
    /** The wear put on every stack, so that a repair or a merge has something to do. */
    private static final int WORN = 60;

    /** Not instantiable: every member is static. */
    private InventingGuardGameTests() {}

    /** Registers every GameTest in this class. */
    static void registerAll() {
        SpellcraftGameTests.add(SHARED, "inventing_guard_crafting_grid", InventingGuardGameTests::craftingGrid);
        SpellcraftGameTests.add(SHARED, "inventing_guard_anvil", InventingGuardGameTests::anvil);
        SpellcraftGameTests.add(SHARED, "inventing_guard_grindstone", InventingGuardGameTests::grindstone);
    }

    /**
     * Builds a worn copy of a melee invention.
     *
     * @return the copy
     */
    private static ItemStack wornCopy() {
        ItemStack copy = InventingTestSupport.copy(Kind.MELEE, Items.STICK, Items.IRON_SWORD, Map.of(), 250);
        copy.setDamageValue(WORN);
        return copy;
    }

    /**
     * Builds a worn iron sword, the control.
     *
     * @return the sword
     */
    private static ItemStack wornSword() {
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        sword.setDamageValue(WORN);
        return sword;
    }

    /**
     * Puts Sharpness I on a stack.
     *
     * @param helper the test helper
     * @param stack the stack to enchant
     * @return the same stack
     */
    private static ItemStack sharp(GameTestHelper helper, ItemStack stack) {
        stack.enchant(
                helper.getLevel()
                        .registryAccess()
                        .lookupOrThrow(Registries.ENCHANTMENT)
                        .getOrThrow(Enchantments.SHARPNESS),
                1);
        return stack;
    }

    /**
     * Asks the crafting grid whether two stacks side by side make a recipe.
     *
     * @param helper the test helper
     * @param first the first stack
     * @param second the second stack
     * @return whether a recipe matches
     */
    private static boolean crafts(GameTestHelper helper, ItemStack first, ItemStack second) {
        CraftingInput grid = CraftingInput.of(2, 1, List.of(first, second));
        return helper.getLevel()
                .recipeAccess()
                .getRecipeFor(RecipeType.CRAFTING, grid, helper.getLevel())
                .isPresent();
    }

    /**
     * When two worn copies are put in the crafting grid, it should offer nothing; two worn iron swords combine.
     *
     * <p>Method under test: the invention item's {@code setNoCombineRepair()} registration
     *
     * @param helper the test helper
     */
    static void craftingGrid(GameTestHelper helper) {
        // Act & Assert
        helper.assertTrue(crafts(helper, wornSword(), wornSword()), "control: two swords combine");
        helper.assertFalse(crafts(helper, wornCopy(), wornCopy()), "two copies do not combine");
        helper.succeed();
    }

    /**
     * Puts two stacks on an anvil and reads what it offers.
     *
     * @param player the player at the anvil
     * @param left the left slot
     * @param right the right slot
     * @param name the name typed, or empty for none
     * @return the offered result
     */
    private static ItemStack anvilResult(ServerPlayer player, ItemStack left, ItemStack right, String name) {
        AnvilMenu menu = new AnvilMenu(1, player.getInventory());
        menu.getSlot(AnvilMenu.INPUT_SLOT).set(left);
        menu.getSlot(AnvilMenu.ADDITIONAL_SLOT).set(right);
        if (!name.isEmpty()) {
            menu.setItemName(name);
        }
        return menu.getSlot(AnvilMenu.RESULT_SLOT).getItem();
    }

    /**
     * When a copy is on an anvil, to repair with another copy, to rename, or to take a book from a creative player,
     * or when a copy is alone in the right slot, the anvil should offer nothing; an iron sword gets the first three.
     *
     * <p>Method under test: {@link CopyGuards#onAnvil}
     *
     * @param helper the test helper
     */
    static void anvil(GameTestHelper helper) {
        // Arrange
        ServerPlayer survivor = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        ServerPlayer creator = MockPlayers.inLevel(helper, GameType.CREATIVE);
        ItemStack book = sharp(helper, new ItemStack(Items.ENCHANTED_BOOK));

        // Act & Assert
        helper.assertFalse(anvilResult(survivor, wornSword(), wornSword(), "").isEmpty(), "control: repair");
        helper.assertFalse(
                anvilResult(survivor, wornSword(), ItemStack.EMPTY, "Renamed").isEmpty(), "control: rename");
        helper.assertFalse(anvilResult(creator, wornSword(), book.copy(), "").isEmpty(), "control: a book");
        helper.assertTrue(anvilResult(survivor, wornCopy(), wornCopy(), "").isEmpty(), "two copies do not repair");
        helper.assertTrue(
                anvilResult(survivor, wornCopy(), ItemStack.EMPTY, "Renamed").isEmpty(), "no renaming");
        helper.assertTrue(anvilResult(creator, wornCopy(), book.copy(), "").isEmpty(), "no book, even in creative");
        helper.assertTrue(anvilResult(survivor, book.copy(), wornCopy(), "").isEmpty(), "a copy in the right slot");
        helper.succeed();
    }

    /**
     * Puts two stacks on a grindstone and reads what it offers.
     *
     * @param player the player at the grindstone
     * @param top the top slot
     * @param bottom the bottom slot
     * @return the offered result
     */
    private static ItemStack grindstoneResult(ServerPlayer player, ItemStack top, ItemStack bottom) {
        GrindstoneMenu menu = new GrindstoneMenu(1, player.getInventory());
        menu.getSlot(0).set(top);
        menu.getSlot(1).set(bottom);
        return menu.getSlot(2).getItem();
    }

    /**
     * When a copy is on a grindstone, two to merge or one enchanted copy in either slot, the grindstone should offer
     * nothing; iron swords merge and lose their enchantments.
     *
     * <p>Method under test: {@link CopyGuards#onGrindstone}
     *
     * @param helper the test helper
     */
    static void grindstone(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);

        // Act & Assert
        helper.assertFalse(grindstoneResult(player, wornSword(), wornSword()).isEmpty(), "control: two swords merge");
        helper.assertFalse(
                grindstoneResult(player, sharp(helper, wornSword()), ItemStack.EMPTY)
                        .isEmpty(),
                "control: a sword loses its enchantments");
        // Vanilla already refuses to merge two copies (they do not combine for repair), so this line is a regression
        // check; the enchanted-copy cases below are the ones that test CopyGuards.onGrindstone.
        helper.assertTrue(grindstoneResult(player, wornCopy(), wornCopy()).isEmpty(), "two copies do not merge");
        helper.assertTrue(
                grindstoneResult(player, sharp(helper, wornCopy()), ItemStack.EMPTY)
                        .isEmpty(),
                "a copy keeps its enchantments (top slot)");
        helper.assertTrue(
                grindstoneResult(player, ItemStack.EMPTY, sharp(helper, wornCopy()))
                        .isEmpty(),
                "a copy keeps its enchantments (bottom slot)");
        helper.succeed();
    }
}
