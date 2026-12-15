package io.github.willrieske.spellcraft.gametest;

import io.github.willrieske.spellcraft.inventing.Book;
import io.github.willrieske.spellcraft.inventing.Description;
import io.github.willrieske.spellcraft.inventing.InventingMenu;
import io.github.willrieske.spellcraft.inventing.InventionStacks;
import io.github.willrieske.spellcraft.inventing.MemoryBookStore;
import io.github.willrieske.spellcraft.inventing.rules.ButtonIds;
import io.github.willrieske.spellcraft.inventing.rules.InventionNumber;
import io.github.willrieske.spellcraft.inventing.rules.Kind;
import io.github.willrieske.spellcraft.inventing.rules.Reason;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Shared helpers of the Inventing Table's GameTests. */
public final class InventingTestSupport {
    /** A fixed inventor for descriptions made in tests. */
    public static final UUID LIAM = new UUID(0, 1);

    /** Not instantiable: every member is static. */
    private InventingTestSupport() {}

    /**
     * A description made from new items of {@code shape} and {@code power}, on a fresh page, by {@link #LIAM}.
     *
     * @param kind the kind
     * @param shape the shape part's item
     * @param power the power part's item
     * @param steps the steps taken for each number
     * @param durability the invention's uses, or the unlimited marker
     * @param name the invention's name
     * @return the description
     */
    public static Description describe(
            Kind kind, Item shape, Item power, Map<InventionNumber, Integer> steps, int durability, String name) {
        return InventionStacks.describe(
                kind,
                new ItemStack(shape),
                new ItemStack(power),
                steps,
                durability,
                name,
                "Liam",
                LIAM,
                UUID.randomUUID());
    }

    /**
     * A copy named "Test" made from new items of {@code shape} and {@code power}.
     *
     * @param kind the kind
     * @param shape the shape part's item
     * @param power the power part's item
     * @param steps the steps taken for each number
     * @param durability the invention's uses, or the unlimited marker
     * @return the copy
     */
    public static ItemStack copy(
            Kind kind, Item shape, Item power, Map<InventionNumber, Integer> steps, int durability) {
        return InventionStacks.copy(describe(kind, shape, power, steps, durability, "Test"));
    }

    /**
     * One player at one Inventing Table menu with a book of its own. A mock player is never ticked, so every change
     * here ends by calling {@code broadcastChanges()}, as the server does each tick.
     *
     * @param player the player
     * @param menu the server's menu
     * @param book the menu's book, in memory
     */
    public record Table(ServerPlayer player, InventingMenu menu, Book book) {
        /**
         * Clicks a menu button, then lets the menu work everything out.
         *
         * @param action the button's action
         * @param argument the button's argument
         */
        public void click(ButtonIds.Action action, int argument) {
            menu.clickMenuButton(player, ButtonIds.encode(action, argument));
            menu.broadcastChanges();
        }

        /**
         * Types both fields, then lets the menu work everything out.
         *
         * @param name the typed name
         * @param durability the typed durability
         */
        public void type(String name, String durability) {
            menu.setText(name, durability);
            menu.broadcastChanges();
        }

        /**
         * Puts stacks in the two part slots, then lets the menu work everything out.
         *
         * @param shape the shape part
         * @param power the power part
         */
        public void parts(ItemStack shape, ItemStack power) {
            menu.getSlot(InventingMenu.SHAPE_SLOT).set(shape);
            menu.getSlot(InventingMenu.POWER_SLOT).set(power);
            menu.broadcastChanges();
        }

        /**
         * The reason the menu shows.
         *
         * @return the reason
         */
        public Reason reason() {
            return Reason.byIndex(menu.data(InventingMenu.DATA_REASON)).orElseThrow();
        }

        /**
         * What the result slot holds.
         *
         * @return the preview, or empty
         */
        public ItemStack preview() {
            return menu.getSlot(InventingMenu.RESULT_SLOT).getItem();
        }

        /**
         * One of the menu's data values.
         *
         * @param index the data index
         * @return the value
         */
        public int data(int index) {
            return menu.data(index);
        }
    }

    /**
     * A new menu for {@code player}, with an empty inventory and an empty book of its own.
     *
     * @param player the player
     * @return the table
     */
    public static Table table(ServerPlayer player) {
        player.getInventory().clearContent();
        Book book = new Book(new MemoryBookStore());
        InventingMenu menu = new InventingMenu(1, player.getInventory(), ContainerLevelAccess.NULL, book);
        Table table = new Table(player, menu, book);
        menu.broadcastChanges();
        return table;
    }

    /**
     * A table whose draft can be taken: a melee invention of a stick and a netherite sword, named {@code name}.
     *
     * @param player the player
     * @param name the typed name
     * @return the table
     */
    public static Table ready(ServerPlayer player, String name) {
        Table table = table(player);
        table.parts(new ItemStack(Items.STICK, 2), new ItemStack(Items.NETHERITE_SWORD));
        table.type(name, "");
        return table;
    }
}
