package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.inventing.Book;
import io.github.willrieske.spellcraft.inventing.BookStore;
import io.github.willrieske.spellcraft.inventing.InventingMenu;
import io.github.willrieske.spellcraft.inventing.InventionStacks;
import io.github.willrieske.spellcraft.inventing.MemoryBookStore;
import io.github.willrieske.spellcraft.inventing.ModInventing;
import io.github.willrieske.spellcraft.inventing.StoredPage;
import io.github.willrieske.spellcraft.inventing.rules.ButtonIds;
import io.github.willrieske.spellcraft.inventing.rules.InventionNumber;
import io.github.willrieske.spellcraft.inventing.rules.Reason;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

/** GameTests for taking an invention: what is charged, where the copy goes, and what the book and players see. */
// The menu's button arguments are enum positions on the wire; the tests build them the same way.
@SuppressWarnings("EnumOrdinal")
public final class InventingTakeGameTests {
    /** The wire position of the damage number, the argument of its step buttons. */
    private static final int DAMAGE = InventionNumber.DAMAGE.ordinal();

    /** Not instantiable: every member is static. */
    private InventingTakeGameTests() {}

    /** Registers every test of this class. */
    static void registerAll() {
        SpellcraftGameTests.add(
                SHARED,
                "inventing_take_a_name_taken_at_the_save_charges_nothing",
                InventingTakeGameTests::aNameTakenAtTheSaveChargesNothing);
        SpellcraftGameTests.add(
                SHARED, "inventing_take_charges_and_gives_change", InventingTakeGameTests::chargesAndGivesChange);
        SpellcraftGameTests.add(
                SHARED, "inventing_take_a_second_click_buys_nothing", InventingTakeGameTests::aSecondClickBuysNothing);
        SpellcraftGameTests.add(SHARED, "inventing_take_where_the_copy_goes", InventingTakeGameTests::whereTheCopyGoes);
        SpellcraftGameTests.add(
                SHARED,
                "inventing_take_a_creative_player_pays_nothing",
                InventingTakeGameTests::aCreativePlayerPaysNothing);
        SpellcraftGameTests.add(
                SHARED, "inventing_take_rechecks_at_the_click", InventingTakeGameTests::rechecksAtTheClick);
        SpellcraftGameTests.add(
                SHARED,
                "inventing_take_a_failed_save_charges_nothing",
                InventingTakeGameTests::aFailedSaveChargesNothing);
        SpellcraftGameTests.add(
                SHARED,
                "inventing_take_page_kept_but_save_reported_failed",
                InventingTakeGameTests::pageKeptButSaveReportedFailed);
        SpellcraftGameTests.add(SHARED, "inventing_take_sends_the_notice", InventingTakeGameTests::sendsTheNotice);
        SpellcraftGameTests.add(
                SHARED, "inventing_take_making_your_own_again", InventingTakeGameTests::makingYourOwnAgain);
        SpellcraftGameTests.add(
                SHARED, "inventing_take_change_drops_when_full", InventingTakeGameTests::changeDropsWhenFull);
        SpellcraftGameTests.add(
                SHARED,
                "inventing_take_the_next_preview_has_a_new_page_id",
                InventingTakeGameTests::theNextPreviewHasANewPageId);
    }

    /** Puts {@code count} of {@code item} in the player's inventory. */
    private static void give(ServerPlayer player, Item item, int count) {
        player.getInventory().add(new ItemStack(item, count));
    }

    /** How many of {@code item} the player holds in the inventory. */
    private static int count(ServerPlayer player, Item item) {
        return player.getInventory().countItem(item);
    }

    /** The page id an invention stack carries. */
    private static UUID pageIdOf(ItemStack invention) {
        return Objects.requireNonNull(invention.get(ModInventing.DESCRIPTION)).pageId();
    }

    /**
     * When a paying player takes an invention with three damage steps and one quarter more durability, they should
     * pay 7 emeralds (loose ones first, then a block, with change) and 1 netherite ingot, lose one of each part, get
     * the copy on the cursor, and find a page in the book.
     *
     * <p>Method under test: {@link InventingMenu#clickMenuButton}, the invent button
     */
    static void chargesAndGivesChange(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        InventingTestSupport.Table table = InventingTestSupport.ready(player, "Sunblade");
        give(player, Items.EMERALD, 2);
        give(player, Items.EMERALD_BLOCK, 1);
        give(player, Items.NETHERITE_INGOT, 1);
        table.click(ButtonIds.Action.STEP_UP, DAMAGE);
        table.click(ButtonIds.Action.STEP_UP, DAMAGE);
        table.click(ButtonIds.Action.STEP_UP, DAMAGE);
        table.type("Sunblade", Integer.toString(2031 + 508));
        helper.assertValueEqual(table.reason(), Reason.NONE, "the draft can be taken");

        // Act
        table.click(ButtonIds.Action.INVENT, 0);

        // Assert
        ItemStack carried = table.menu().getCarried();
        helper.assertTrue(InventionStacks.isCopy(carried), "the copy is on the cursor");
        helper.assertValueEqual(carried.getHoverName().getString(), "Sunblade", "with its name");
        helper.assertValueEqual(carried.getMaxDamage(), 2539, "and its durability");
        helper.assertValueEqual(count(player, Items.EMERALD), 4, "2 loose and a block taken, 4 back");
        helper.assertValueEqual(count(player, Items.EMERALD_BLOCK), 0, "the block is gone");
        helper.assertValueEqual(count(player, Items.NETHERITE_INGOT), 0, "one ingot taken");
        helper.assertValueEqual(
                table.menu().getSlot(InventingMenu.SHAPE_SLOT).getItem().getCount(), 1, "one stick used");
        helper.assertTrue(
                table.menu().getSlot(InventingMenu.POWER_SLOT).getItem().isEmpty(), "the sword used");
        helper.assertValueEqual(table.book().covers().size(), 1, "one page");
        helper.assertValueEqual(table.book().covers().getFirst().inventorId(), player.getUUID(), "by this player");
        helper.assertValueEqual(
                table.book()
                        .description(table.book().byName("sunblade").orElseThrow())
                        .orElseThrow(),
                carried.get(ModInventing.DESCRIPTION),
                "the copy is the page's invention");
        helper.succeed();
    }

    /**
     * When an invention is taken, the name should be cleared and the take count should rise, so a second click buys
     * nothing.
     *
     * <p>Method under test: {@link InventingMenu#clickMenuButton}, the invent button
     */
    static void aSecondClickBuysNothing(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.CREATIVE);
        InventingTestSupport.Table table = InventingTestSupport.ready(player, "Sunblade");

        // Act
        table.click(ButtonIds.Action.INVENT, 0);
        table.menu().getSlot(InventingMenu.POWER_SLOT).set(new ItemStack(Items.NETHERITE_SWORD));
        table.click(ButtonIds.Action.INVENT, 0);

        // Assert
        helper.assertValueEqual(table.data(InventingMenu.DATA_TAKES), 1, "one take counted");
        helper.assertValueEqual(table.reason(), Reason.NO_NAME, "the name was cleared");
        helper.assertValueEqual(table.book().covers().size(), 1, "still one page");
        helper.assertFalse(
                table.menu().getSlot(InventingMenu.POWER_SLOT).getItem().isEmpty(), "the second sword was not used");
        helper.succeed();
    }

    /**
     * When the invent button is clicked with shift, or with something on the cursor, the copy should go to the
     * inventory; when the inventory is full too, it should drop at the player's feet.
     *
     * <p>Method under test: {@link InventingMenu#clickMenuButton}, the invent buttons
     */
    static void whereTheCopyGoes(GameTestHelper helper) {
        // Arrange: a survival player, whose draft has no steps and so costs nothing
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        MockPlayers.moveIntoTest(helper, player);
        Item invention = ModInventing.INVENTION.get();

        // Act & Assert: shift. Each ready() below empties the inventory first, which is why every count starts from 0.
        InventingTestSupport.Table shifted = InventingTestSupport.ready(player, "One");
        shifted.click(ButtonIds.Action.INVENT_SHIFT, 0);
        helper.assertTrue(shifted.menu().getCarried().isEmpty(), "shift leaves the cursor empty");
        helper.assertValueEqual(count(player, invention), 1, "shift sends the copy to the inventory");

        // Act & Assert: a busy cursor
        InventingTestSupport.Table busy = InventingTestSupport.ready(player, "Two");
        helper.assertValueEqual(count(player, invention), 0, "the new table emptied the inventory");
        busy.menu().setCarried(new ItemStack(Items.DIRT));
        busy.click(ButtonIds.Action.INVENT, 0);
        helper.assertTrue(busy.menu().getCarried().is(Items.DIRT), "the cursor keeps what it held");
        helper.assertValueEqual(count(player, invention), 1, "the copy goes to the inventory");

        // Act & Assert: no room anywhere
        InventingTestSupport.Table full = InventingTestSupport.ready(player, "Three");
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
            inventory.setItem(slot, new ItemStack(Items.DIRT, 64));
        }
        full.click(ButtonIds.Action.INVENT_SHIFT, 0);
        List<ItemEntity> entities = helper.getLevel()
                .getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(3.0));
        helper.assertTrue(
                entities.stream().anyMatch(entity -> entity.getItem().is(invention)),
                "with no room the copy drops at the player's feet");
        helper.assertValueEqual(full.book().covers().size(), 1, "and the page is still added");
        entities.forEach(ItemEntity::discard);
        helper.succeed();
    }

    /**
     * When a creative player takes an invention that costs emeralds and netherite, nothing should be charged and both
     * parts should still be used. (That an operator is free, and that Strength of Infinity does not make a player
     * free, are tested on {@link io.github.willrieske.spellcraft.inventing.Inventors#isFree}.)
     *
     * <p>Method under test: {@link InventingMenu#clickMenuButton}, the invent button
     */
    static void aCreativePlayerPaysNothing(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.CREATIVE);
        InventingTestSupport.Table table = InventingTestSupport.ready(player, "Free");
        give(player, Items.EMERALD, 5);
        table.click(ButtonIds.Action.STEP_UP, DAMAGE);
        table.type("Free", "oo");
        helper.assertValueEqual(table.data(InventingMenu.DATA_FREE), 1, "told they are free");

        // Act
        table.click(ButtonIds.Action.INVENT, 0);

        // Assert
        helper.assertTrue(InventionStacks.isCopy(table.menu().getCarried()), "the copy is made");
        helper.assertValueEqual(count(player, Items.EMERALD), 5, "no emeralds taken");
        helper.assertTrue(
                table.menu().getSlot(InventingMenu.POWER_SLOT).getItem().isEmpty(), "the parts are still used");
        helper.succeed();
    }

    /**
     * When a draft is changed after its preview showed, so that it can no longer be paid for, the invent button
     * should do nothing: the checks run again at the click, not on the last tick's answer.
     *
     * <p>Method under test: {@link InventingMenu#clickMenuButton}, the invent button
     */
    static void rechecksAtTheClick(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        InventingTestSupport.Table table = InventingTestSupport.ready(player, "Sunblade");
        give(player, Items.EMERALD, 1);
        table.click(ButtonIds.Action.STEP_UP, DAMAGE);
        helper.assertValueEqual(table.reason(), Reason.NONE, "the preview shows");

        // Act: the emerald leaves, and the click comes before the next tick
        player.getInventory().clearContent();
        table.menu().clickMenuButton(player, ButtonIds.encode(ButtonIds.Action.INVENT, 0));

        // Assert
        helper.assertTrue(table.menu().getCarried().isEmpty(), "nothing was made");
        helper.assertValueEqual(table.book().covers().size(), 0, "no page");
        helper.assertFalse(
                table.menu().getSlot(InventingMenu.POWER_SLOT).getItem().isEmpty(), "the parts stay");
        helper.succeed();
    }

    /** A store whose book cannot be written. */
    private static final class FailingStore implements BookStore {
        /** Reads an empty book. */
        @Override
        public Snapshot read() {
            return new Snapshot(List.of(), Outcome.DONE);
        }

        /** Refuses every page as not saved. */
        @Override
        public Outcome add(StoredPage page, int maxInventions, int maxPerPlayer, boolean freeInventor) {
            return Outcome.NOT_SAVED;
        }

        /** Refuses every removal as not saved. */
        @Override
        public Outcome remove(Set<UUID> ids) {
            return Outcome.NOT_SAVED;
        }
    }

    /**
     * When the book cannot be saved, taking should charge nothing, leave the parts, give no copy, send no notice, and
     * show "could not be saved"; a second click on the same draft should ask the store again and get the same answer,
     * and a changed draft should be allowed again.
     *
     * <p>Method under test: {@link InventingMenu#clickMenuButton}, the invent button
     */
    static void aFailedSaveChargesNothing(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        player.getInventory().clearContent();
        Book failing = new Book(new FailingStore());
        InventingMenu menu = new InventingMenu(1, player.getInventory(), ContainerLevelAccess.NULL, failing);
        InventingTestSupport.Table table = new InventingTestSupport.Table(player, menu, failing);
        table.parts(new ItemStack(Items.STICK), new ItemStack(Items.NETHERITE_SWORD));
        give(player, Items.EMERALD, 1);
        table.type("Sunblade", "");
        table.click(ButtonIds.Action.STEP_UP, DAMAGE);
        GameTestSupport.drainChat(player);

        // Act
        table.click(ButtonIds.Action.INVENT, 0);

        // Assert
        helper.assertValueEqual(table.reason(), Reason.NOT_SAVED, "the reason is the store's");
        helper.assertTrue(table.preview().isEmpty(), "no preview while it shows");
        helper.assertTrue(menu.getCarried().isEmpty(), "no copy");
        helper.assertValueEqual(count(player, Items.EMERALD), 1, "nothing charged");
        helper.assertFalse(menu.getSlot(InventingMenu.POWER_SLOT).getItem().isEmpty(), "the parts stay");
        helper.assertTrue(GameTestSupport.drainChat(player).isEmpty(), "no notice");

        // Act & Assert: the same draft, clicked again, asks the store again
        table.click(ButtonIds.Action.INVENT, 0);
        helper.assertValueEqual(table.reason(), Reason.NOT_SAVED, "refused again by the store, not by a stored line");
        helper.assertValueEqual(count(player, Items.EMERALD), 1, "still nothing charged");
        helper.assertTrue(menu.getCarried().isEmpty(), "still no copy");

        // Act & Assert: a changed draft is allowed again
        table.type("Sunblade II", "");
        helper.assertValueEqual(table.reason(), Reason.NONE, "a changed draft may be tried again");
        helper.succeed();
    }

    /** A store that keeps a page but reports that the save failed, the first time only. */
    private static final class KeepsThenFailsStore implements BookStore {
        /** The store that really keeps the pages. */
        private final MemoryBookStore kept = new MemoryBookStore();

        /** Whether the one failure has been reported. */
        private boolean failed;

        /** Reads the pages. */
        @Override
        public Snapshot read() {
            return kept.read();
        }

        /** Adds the page, and reports a failed save the first time. */
        @Override
        public Outcome add(StoredPage page, int maxInventions, int maxPerPlayer, boolean freeInventor) {
            Outcome outcome = kept.add(page, maxInventions, maxPerPlayer, freeInventor);
            if (failed) {
                return outcome;
            }
            failed = true;
            return Outcome.NOT_SAVED;
        }

        /** Removes the pages. */
        @Override
        public Outcome remove(Set<UUID> ids) {
            return kept.remove(ids);
        }
    }

    /** A store whose book looks empty but whose every add is answered with one fixed outcome. */
    private static final class AnsweringStore implements BookStore {
        /** The outcome every add gets. */
        private final Outcome answer;

        /** Makes a store that answers {@code answer} to every add. */
        AnsweringStore(Outcome answer) {
            this.answer = answer;
        }

        /** Reads an empty book. */
        @Override
        public Snapshot read() {
            return new Snapshot(List.of(), Outcome.DONE);
        }

        /** Answers with the fixed outcome. */
        @Override
        public Outcome add(StoredPage page, int maxInventions, int maxPerPlayer, boolean freeInventor) {
            return answer;
        }

        /** Removes nothing. */
        @Override
        public Outcome remove(Set<UUID> ids) {
            return Outcome.DONE;
        }
    }

    /**
     * When the store refuses the page at the moment of saving (another game took the name after the check), taking
     * should charge nothing, leave the parts, give no copy, send no notice, and show the store's reason; every other
     * refusal the store can give should show its own reason the same way. Inventing spec §2.7.
     *
     * <p>Method under test: {@link InventingMenu#clickMenuButton}, the invent button, and {@link InventingMenu#reasonOf}
     */
    static void aNameTakenAtTheSaveChargesNothing(GameTestHelper helper) {
        // Arrange
        ServerPlayer other = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        Map<BookStore.Outcome, Reason> expected = Map.of(
                BookStore.Outcome.NAME_TAKEN, Reason.NAME_TAKEN,
                BookStore.Outcome.BOOK_FULL, Reason.BOOK_FULL,
                BookStore.Outcome.PLAYER_FULL, Reason.PLAYER_FULL,
                BookStore.Outcome.NOT_READ, Reason.NOT_READ,
                BookStore.Outcome.NEWER_BOOK, Reason.NEWER_BOOK);
        for (Map.Entry<BookStore.Outcome, Reason> entry : expected.entrySet()) {
            ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
            player.getInventory().clearContent();
            Book book = new Book(new AnsweringStore(entry.getKey()));
            InventingMenu menu = new InventingMenu(1, player.getInventory(), ContainerLevelAccess.NULL, book);
            InventingTestSupport.Table table = new InventingTestSupport.Table(player, menu, book);
            table.parts(new ItemStack(Items.STICK), new ItemStack(Items.NETHERITE_SWORD));
            give(player, Items.EMERALD, 1);
            table.type("Sunblade", "");
            table.click(ButtonIds.Action.STEP_UP, DAMAGE);
            GameTestSupport.drainChat(other);

            // Act
            table.click(ButtonIds.Action.INVENT, 0);

            // Assert
            helper.assertValueEqual(table.reason(), entry.getValue(), "the reason for " + entry.getKey());
            helper.assertValueEqual(count(player, Items.EMERALD), 1, "nothing charged for " + entry.getKey());
            helper.assertFalse(menu.getSlot(InventingMenu.POWER_SLOT).getItem().isEmpty(), "the parts stay");
            helper.assertTrue(menu.getCarried().isEmpty(), "no copy");
            helper.assertTrue(GameTestSupport.drainChat(other).isEmpty(), "no notice");
        }
        helper.succeed();
    }

    /**
     * When the store keeps the page but reports that the save failed (a failure after the rename), the first click
     * should charge nothing and report it, and the second click on the same draft should make the player's own
     * invention again: the whole cost, the copy, no second page and no notice. Inventing spec §2.7.
     *
     * <p>Method under test: {@link InventingMenu#clickMenuButton}, the invent button
     */
    static void pageKeptButSaveReportedFailed(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        ServerPlayer other = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        player.getInventory().clearContent();
        Book book = new Book(new KeepsThenFailsStore());
        InventingMenu menu = new InventingMenu(1, player.getInventory(), ContainerLevelAccess.NULL, book);
        InventingTestSupport.Table table = new InventingTestSupport.Table(player, menu, book);
        table.parts(new ItemStack(Items.STICK), new ItemStack(Items.NETHERITE_SWORD));
        give(player, Items.EMERALD, 1);
        table.type("Sunblade", "");
        table.click(ButtonIds.Action.STEP_UP, DAMAGE);
        GameTestSupport.drainChat(other);

        // Act: the first click, whose save is reported as failed after the page was kept
        table.click(ButtonIds.Action.INVENT, 0);

        // Assert
        helper.assertValueEqual(table.reason(), Reason.NOT_SAVED, "the failure is reported");
        helper.assertValueEqual(count(player, Items.EMERALD), 1, "nothing charged");
        helper.assertFalse(menu.getSlot(InventingMenu.POWER_SLOT).getItem().isEmpty(), "the parts stay");
        helper.assertTrue(menu.getCarried().isEmpty(), "no copy");

        // Act: the second click, on the same draft
        table.click(ButtonIds.Action.INVENT, 0);

        // Assert
        helper.assertTrue(InventionStacks.isCopy(menu.getCarried()), "the copy is on the cursor");
        helper.assertValueEqual(count(player, Items.EMERALD), 0, "the whole cost taken");
        helper.assertTrue(menu.getSlot(InventingMenu.POWER_SLOT).getItem().isEmpty(), "the parts used");
        helper.assertValueEqual(book.covers().size(), 1, "still one page");
        helper.assertTrue(GameTestSupport.drainChat(other).isEmpty(), "no notice");
        helper.succeed();
    }

    /**
     * When an invention is taken, every player should get the notice naming the inventor and the invention.
     *
     * <p>Method under test: {@link InventingMenu#clickMenuButton}, the invent button
     */
    static void sendsTheNotice(GameTestHelper helper) {
        // Arrange
        ServerPlayer inventor = MockPlayers.inLevel(helper, GameType.CREATIVE);
        ServerPlayer other = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        String name = "Notice";
        InventingTestSupport.Table table = InventingTestSupport.ready(inventor, name);
        GameTestSupport.drainChat(other);

        // Act
        table.click(ButtonIds.Action.INVENT, 0);

        // Assert
        boolean told = GameTestSupport.drainChat(other).stream()
                .anyMatch(message -> message.getContents() instanceof TranslatableContents contents
                        && contents.getKey().equals(InventingMenu.NOTICE_KEY)
                        && Arrays.asList(contents.getArgs()).contains(name));
        helper.assertTrue(told, "another player is told");
        helper.succeed();
    }

    /**
     * When a player sets the same draft under the name of their own page, taking should charge the whole cost again,
     * add no page, send no notice and give a copy equal to the first; a different draft under that name should be
     * refused as taken, and so should another player's same draft.
     *
     * <p>Method under test: {@link InventingMenu#broadcastChanges} and {@link InventingMenu#clickMenuButton}, making your own
     * invention again
     */
    static void makingYourOwnAgain(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        ServerPlayer other = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        String name = "Again";
        InventingTestSupport.Table table = InventingTestSupport.ready(player, name);
        give(player, Items.EMERALD, 2);
        table.click(ButtonIds.Action.STEP_UP, DAMAGE);
        table.click(ButtonIds.Action.INVENT, 0);
        ItemStack first = table.menu().getCarried().copy();
        helper.assertTrue(InventionStacks.isCopy(first), "the first copy was made");
        table.menu().setCarried(ItemStack.EMPTY);
        table.menu().getSlot(InventingMenu.POWER_SLOT).set(new ItemStack(Items.NETHERITE_SWORD));
        GameTestSupport.drainChat(other);

        // Act
        table.type(name.toUpperCase(Locale.ROOT), "");
        helper.assertValueEqual(table.reason(), Reason.MAKE_AGAIN, "their own invention may be made again");
        helper.assertFalse(table.preview().isEmpty(), "and shows a preview");
        table.click(ButtonIds.Action.INVENT, 0);

        // Assert
        helper.assertTrue(ItemStack.matches(table.menu().getCarried(), first), "an equal copy");
        helper.assertValueEqual(count(player, Items.EMERALD), 0, "the whole cost again");
        helper.assertValueEqual(table.book().covers().size(), 1, "no new page");
        helper.assertTrue(GameTestSupport.drainChat(other).isEmpty(), "no notice");
        helper.assertValueEqual(table.data(InventingMenu.DATA_TAKES), 2, "the take count rose each time");

        // A changed draft, and another player, are strangers to the name
        table.menu().setCarried(ItemStack.EMPTY);
        table.parts(new ItemStack(Items.STICK), new ItemStack(Items.NETHERITE_SWORD));
        table.type(name, "");
        table.click(ButtonIds.Action.STEP_UP, DAMAGE);
        helper.assertValueEqual(table.reason(), Reason.NAME_TAKEN, "a different draft is refused");
        InventingMenu theirs = new InventingMenu(2, other.getInventory(), ContainerLevelAccess.NULL, table.book());
        InventingTestSupport.Table stranger = new InventingTestSupport.Table(other, theirs, table.book());
        stranger.parts(new ItemStack(Items.STICK), new ItemStack(Items.NETHERITE_SWORD));
        stranger.click(ButtonIds.Action.STEP_UP, DAMAGE);
        stranger.type(name, "");
        helper.assertValueEqual(stranger.reason(), Reason.NAME_TAKEN, "another player's same draft is refused");
        helper.succeed();
    }

    /**
     * When the change for a price does not fit in the inventory, it should drop at the player's feet, as the copy
     * does. Inventing spec §2.7.
     *
     * <p>Method under test: {@link InventingMenu#clickMenuButton}, the invent button
     */
    static void changeDropsWhenFull(GameTestHelper helper) {
        // Arrange: two emerald blocks in one slot and dirt in the other 35. Three damage steps owe 7, which is one
        // block and 2 change; the single block left keeps its slot occupied, so the change has no room.
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        MockPlayers.moveIntoTest(helper, player);
        InventingTestSupport.Table table = InventingTestSupport.ready(player, "Sunblade");
        Inventory inventory = player.getInventory();
        inventory.setItem(0, new ItemStack(Items.EMERALD_BLOCK, 2));
        for (int slot = 1; slot < Inventory.INVENTORY_SIZE; slot++) {
            inventory.setItem(slot, new ItemStack(Items.DIRT, 64));
        }
        table.click(ButtonIds.Action.STEP_UP, DAMAGE);
        table.click(ButtonIds.Action.STEP_UP, DAMAGE);
        table.click(ButtonIds.Action.STEP_UP, DAMAGE);
        helper.assertValueEqual(table.reason(), Reason.NONE, "the draft can be taken");

        // Act
        table.click(ButtonIds.Action.INVENT, 0);

        // Assert
        List<ItemEntity> entities = helper.getLevel()
                .getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(3.0));
        helper.assertValueEqual(count(player, Items.EMERALD_BLOCK), 1, "one block taken");
        helper.assertValueEqual(count(player, Items.EMERALD), 0, "the change is not in the inventory");
        helper.assertTrue(
                entities.stream()
                        .map(ItemEntity::getItem)
                        .anyMatch(stack -> stack.is(Items.EMERALD) && stack.getCount() == 2),
                "the change of 2 dropped at the player's feet");
        helper.assertTrue(InventionStacks.isCopy(table.menu().getCarried()), "the copy is on the cursor");
        entities.forEach(ItemEntity::discard);
        helper.succeed();
    }

    /**
     * When one invention has been taken and another is drafted, the second preview should carry a new page id, so
     * two pages never share one (removing by id would remove both).
     *
     * <p>Method under test: {@link InventingMenu#clickMenuButton}, the invent button
     */
    static void theNextPreviewHasANewPageId(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.CREATIVE);
        InventingTestSupport.Table table = InventingTestSupport.ready(player, "Sunblade");
        UUID first = pageIdOf(table.preview());

        // Act
        table.click(ButtonIds.Action.INVENT, 0);
        table.menu().setCarried(ItemStack.EMPTY);
        table.parts(new ItemStack(Items.STICK), new ItemStack(Items.NETHERITE_SWORD));
        table.type("Moonblade", "");

        // Assert
        helper.assertFalse(table.preview().isEmpty(), "the second draft shows a preview");
        helper.assertFalse(first.equals(pageIdOf(table.preview())), "a new page id");
        helper.succeed();
    }
}
