package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.config.ServerConfig;
import io.github.willrieske.spellcraft.inventing.Book;
import io.github.willrieske.spellcraft.inventing.Books;
import io.github.willrieske.spellcraft.inventing.Description;
import io.github.willrieske.spellcraft.inventing.InventingMenu;
import io.github.willrieske.spellcraft.inventing.InventingTableBlock;
import io.github.willrieske.spellcraft.inventing.InventionStacks;
import io.github.willrieske.spellcraft.inventing.MemoryBookStore;
import io.github.willrieske.spellcraft.inventing.ModInventing;
import io.github.willrieske.spellcraft.inventing.PartReader;
import io.github.willrieske.spellcraft.inventing.rules.ButtonIds;
import io.github.willrieske.spellcraft.inventing.rules.DurabilityRule;
import io.github.willrieske.spellcraft.inventing.rules.InventionNumber;
import io.github.willrieske.spellcraft.inventing.rules.Kind;
import io.github.willrieske.spellcraft.inventing.rules.Prices;
import io.github.willrieske.spellcraft.inventing.rules.Reason;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * GameTests for the Inventing Table's menu: opening, the draft, the reasons and what the screen is told. Inventing spec
 * §2.4 to §2.7, §10.1.
 *
 * <p>The menu's data values and button arguments are enum positions on the wire; the tests build and read them the same
 * way.
 */
@SuppressWarnings("EnumOrdinal")
public final class InventingMenuGameTests {
    /** The durability of a netherite sword. */
    private static final int SWORD_DURABILITY = 2031;

    /** The menu slot of the player's first hotbar slot: the three menu slots, then 27 main-inventory slots. */
    private static final int FIRST_HOTBAR_SLOT = 30;

    /** Not instantiable: every member is static. */
    private InventingMenuGameTests() {}

    /** Registers every test of this class. */
    static void registerAll() {
        SpellcraftGameTests.add(
                SHARED, "inventing_menu_opens_from_the_block", InventingMenuGameTests::opensFromTheBlock);
        SpellcraftGameTests.add(SHARED, "inventing_menu_opens_on_use", InventingMenuGameTests::opensOnUse);
        SpellcraftGameTests.add(
                SHARED, "inventing_menu_parts_return_on_close", InventingMenuGameTests::partsReturnOnClose);
        SpellcraftGameTests.add(
                SHARED, "inventing_menu_parts_drop_after_log_out", InventingMenuGameTests::partsDropAfterLogOut);
        SpellcraftGameTests.add(
                SHARED, "inventing_menu_parts_drop_after_death", InventingMenuGameTests::partsDropAfterDeath);
        SpellcraftGameTests.add(
                SHARED,
                "inventing_menu_each_reason_empties_the_result",
                InventingMenuGameTests::eachReasonEmptiesTheResult);
        SpellcraftGameTests.add("config_mutation", "inventing_menu_limits", InventingMenuGameTests::limits);
        SpellcraftGameTests.add(
                SHARED, "inventing_menu_draft_keeps_and_resets", InventingMenuGameTests::draftKeepsAndResets);
        SpellcraftGameTests.add(
                SHARED, "inventing_menu_clicks_that_do_nothing", InventingMenuGameTests::clicksThatDoNothing);
        SpellcraftGameTests.add(
                SHARED, "inventing_menu_tells_the_screen_the_costs", InventingMenuGameTests::tellsTheScreenTheCosts);
        SpellcraftGameTests.add(
                SHARED,
                "inventing_menu_empties_when_the_name_is_taken",
                InventingMenuGameTests::emptiesWhenTheNameIsTaken);
        SpellcraftGameTests.add(
                SHARED, "inventing_menu_server_book_is_in_memory", InventingMenuGameTests::serverBookIsInMemory);
        SpellcraftGameTests.add(
                SHARED,
                "inventing_menu_preview_is_stable_between_ticks",
                InventingMenuGameTests::previewIsStableBetweenTicks);
        SpellcraftGameTests.add(
                SHARED, "inventing_menu_shift_click_routes_parts", InventingMenuGameTests::shiftClickRoutesParts);
        SpellcraftGameTests.add(SHARED, "inventing_menu_config_defaults", InventingMenuGameTests::configDefaults);
        SpellcraftGameTests.add(
                SHARED, "inventing_menu_first_frame_is_worked_out", InventingMenuGameTests::firstFrameIsWorkedOut);
    }

    /** A new netherite sword, the power part of most tests. */
    private static ItemStack sword() {
        return new ItemStack(Items.NETHERITE_SWORD);
    }

    /** A new stick, the shape part of most tests. */
    private static ItemStack stick() {
        return new ItemStack(Items.STICK);
    }

    /** One of the four data values of one number, {@code offset} places after the number's first. */
    private static int numberData(InventingTestSupport.Table table, InventionNumber number, int offset) {
        return table.data(InventingMenu.DATA_NUMBERS + number.ordinal() * InventingMenu.PER_NUMBER + offset);
    }

    /**
     * When an Inventing Table is asked for its menu, it should give an Inventing Table menu that is valid while the
     * block stands and the player is near, and not after the block is gone or the player has walked away.
     *
     * <p>Method under test: {@link InventingTableBlock#getMenuProvider} and {@link InventingMenu#stillValid}
     */
    static void opensFromTheBlock(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        MockPlayers.moveIntoTest(helper, player);
        BlockPos pos = new BlockPos(1, 1, 2);
        helper.setBlock(pos, ModInventing.INVENTING_TABLE.get());
        MenuProvider provider = helper.getBlockState(pos).getMenuProvider(helper.getLevel(), helper.absolutePos(pos));

        // Act
        AbstractContainerMenu menu = provider.createMenu(1, player.getInventory(), player);

        // Assert
        helper.assertTrue(menu instanceof InventingMenu, "an Inventing Table menu");
        helper.assertTrue(menu.stillValid(player), "valid beside the table");
        MockPlayers.moveTo(helper, player, new Vec3(1.5, 1, 30.5));
        helper.assertFalse(menu.stillValid(player), "not valid from far away");
        MockPlayers.moveIntoTest(helper, player);
        helper.setBlock(pos, Blocks.AIR);
        helper.assertFalse(menu.stillValid(player), "not valid once the block is gone");
        helper.succeed();
    }

    /**
     * When a player uses an Inventing Table on the server, the player's open menu should be an Inventing Table menu and
     * the use should succeed.
     *
     * <p>Method under test: {@link InventingTableBlock#useWithoutItem}
     */
    static void opensOnUse(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        MockPlayers.moveIntoTest(helper, player);
        BlockPos pos = new BlockPos(1, 1, 2);
        helper.setBlock(pos, ModInventing.INVENTING_TABLE.get());
        BlockHitResult hit = new BlockHitResult(
                Vec3.atCenterOf(helper.absolutePos(pos)), Direction.UP, helper.absolutePos(pos), false);

        // Act
        InteractionResult result = helper.getBlockState(pos).useWithoutItem(helper.getLevel(), player, hit);

        // Assert
        helper.assertTrue(player.containerMenu instanceof InventingMenu, "the player's open menu is an Inventing menu");
        helper.assertValueEqual(result, InteractionResult.SUCCESS, "the use succeeds");
        player.closeContainer();
        helper.succeed();
    }

    /**
     * When the menu closes, both parts should go back to the player's inventory, and the preview should not.
     *
     * <p>Method under test: {@link InventingMenu#removed}
     */
    static void partsReturnOnClose(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        InventingTestSupport.Table table = InventingTestSupport.ready(player, "Sunblade");
        helper.assertFalse(table.preview().isEmpty(), "a preview is showing");

        // Act
        table.menu().removed(player);

        // Assert
        Inventory inventory = player.getInventory();
        helper.assertValueEqual(inventory.countItem(Items.STICK), 2, "the sticks are back");
        helper.assertValueEqual(inventory.countItem(Items.NETHERITE_SWORD), 1, "the sword is back");
        helper.assertValueEqual(inventory.countItem(ModInventing.INVENTION.get()), 0, "the preview is not");
        helper.succeed();
    }

    /**
     * When the menu closes after the player logged out, both parts should drop at the player's feet. A mock player has
     * not logged out until {@code disconnect()} says so, and vanilla only drops for a player who has.
     *
     * <p>Method under test: {@link InventingMenu#removed}
     */
    static void partsDropAfterLogOut(GameTestHelper helper) {
        dropsAfter(helper, ServerPlayer::disconnect);
    }

    /**
     * When the menu closes after the player died, both parts should drop at the player's feet. A dead player's old
     * entity is removed with the reason {@code KILLED}, which is the state {@code PlayerList.respawn} leaves it in; a
     * health of 0 alone changes nothing for vanilla's drop-or-return choice.
     *
     * <p>Method under test: {@link InventingMenu#removed}
     */
    static void partsDropAfterDeath(GameTestHelper helper) {
        dropsAfter(helper, player -> player.remove(Entity.RemovalReason.KILLED));
    }

    /** Ends the player's session as {@code end} says, closes their menu, and checks that both parts dropped. */
    private static void dropsAfter(GameTestHelper helper, Consumer<ServerPlayer> end) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        MockPlayers.moveIntoTest(helper, player);
        InventingTestSupport.Table table = InventingTestSupport.ready(player, "Sunblade");
        end.accept(player);

        // Act
        table.menu().removed(player);

        // Assert
        List<ItemEntity> entities = helper.getLevel()
                .getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(3.0));
        helper.assertTrue(entities.stream().anyMatch(entity -> entity.getItem().is(Items.STICK)), "the sticks dropped");
        helper.assertTrue(
                entities.stream().anyMatch(entity -> entity.getItem().is(Items.NETHERITE_SWORD)), "the sword dropped");
        helper.assertValueEqual(player.getInventory().countItem(Items.STICK), 0, "nothing went to the inventory");
        entities.forEach(ItemEntity::discard);
        helper.succeed();
    }

    /**
     * When each check of the result check fails in turn, the result slot should be empty and the reason should be that
     * check's; when all pass, the slot should hold a preview.
     *
     * <p>Method under test: {@link InventingMenu#broadcastChanges}
     */
    static void eachReasonEmptiesTheResult(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        InventingTestSupport.Table table = InventingTestSupport.table(player);
        ItemStack copy = InventingTestSupport.copy(Kind.MELEE, Items.STICK, Items.NETHERITE_SWORD, Map.of(), 100);
        table.book()
                .add(
                        InventingTestSupport.describe(Kind.MELEE, Items.BONE, Items.IRON_SWORD, Map.of(), 250, "Taken"),
                        1000,
                        50,
                        false);
        table.type("Sunblade", "");

        // Act & Assert, one check at a time
        expect(helper, table, Reason.NO_SHAPE);
        table.parts(stick(), ItemStack.EMPTY);
        expect(helper, table, Reason.NO_POWER);
        table.parts(stick(), copy);
        expect(helper, table, Reason.PART_IS_INVENTION);
        table.parts(stick(), stick());
        table.click(ButtonIds.Action.SET_KIND, Kind.TOOL.ordinal());
        expect(helper, table, Reason.POWER_NOT_TOOL);
        table.click(ButtonIds.Action.SET_KIND, Kind.FOOD.ordinal());
        expect(helper, table, Reason.POWER_NOT_FOOD);
        table.click(ButtonIds.Action.SET_KIND, Kind.MELEE.ordinal());
        table.parts(stick(), sword());
        table.type("Sunblade", "0");
        expect(helper, table, Reason.BAD_DURABILITY);
        helper.assertValueEqual(
                table.data(InventingMenu.DATA_REASON_ARGUMENT),
                (int) DurabilityRule.bound(SWORD_DURABILITY),
                "the reason names the largest durability");
        table.type("", "");
        expect(helper, table, Reason.NO_NAME);
        table.type("Sun\tblade", "");
        expect(helper, table, Reason.BAD_NAME);
        table.type("TAKEN", "");
        expect(helper, table, Reason.NAME_TAKEN);
        table.type("Sunblade", "");
        table.click(ButtonIds.Action.STEP_UP, InventionNumber.DAMAGE.ordinal());
        expect(helper, table, Reason.CANNOT_PAY);
        table.click(ButtonIds.Action.STEP_DOWN, InventionNumber.DAMAGE.ordinal());
        helper.assertValueEqual(table.reason(), Reason.NONE, "every check passes");
        helper.assertTrue(InventionStacks.isCopy(table.preview()), "the result slot holds a preview");
        helper.assertValueEqual(table.preview().getHoverName().getString(), "Sunblade", "named as typed");
        helper.succeed();
    }

    /** Checks that the menu shows {@code reason} and an empty result slot. */
    private static void expect(GameTestHelper helper, InventingTestSupport.Table table, Reason reason) {
        helper.assertValueEqual(table.reason(), reason, "the reason");
        helper.assertTrue(table.preview().isEmpty(), "no preview while " + reason);
    }

    /**
     * When the book is full or the player has made all they may, the result should be empty with that reason; a free
     * inventor should not be stopped by the per-player limit.
     *
     * <p>Method under test: {@link InventingMenu#broadcastChanges}
     */
    static void limits(GameTestHelper helper) {
        // Arrange
        ServerPlayer payer = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        ServerPlayer creator = MockPlayers.inLevel(helper, GameType.CREATIVE);
        InventingTestSupport.Table paying = InventingTestSupport.ready(payer, "Sunblade");
        InventingTestSupport.Table free = InventingTestSupport.ready(creator, "Sunblade");
        for (InventingTestSupport.Table table : List.of(paying, free)) {
            Description own = InventionStacks.describe(
                    Kind.MELEE,
                    stick(),
                    sword(),
                    Map.of(),
                    100,
                    "Mine",
                    "x",
                    table.player().getUUID(),
                    UUID.randomUUID());
            table.book().add(own, 1000, 50, true);
        }

        // Act & Assert
        GameTestSupport.withConfig(ServerConfig.MAX_INVENTIONS_PER_PLAYER, 1, () -> {
            paying.menu().broadcastChanges();
            free.menu().broadcastChanges();
            helper.assertValueEqual(paying.reason(), Reason.PLAYER_FULL, "a paying player is stopped");
            helper.assertTrue(paying.preview().isEmpty(), "and gets no preview");
            helper.assertValueEqual(free.reason(), Reason.NONE, "a free inventor is not");
        });
        GameTestSupport.withConfig(ServerConfig.MAX_INVENTIONS, 1, () -> {
            paying.menu().broadcastChanges();
            free.menu().broadcastChanges();
            helper.assertValueEqual(paying.reason(), Reason.BOOK_FULL, "the book is full for a paying player");
            helper.assertValueEqual(free.reason(), Reason.BOOK_FULL, "and for a free inventor");
        });
        helper.succeed();
    }

    /**
     * When the kind changes, every number's steps should go back to 0 and the name and a typed durability should stay;
     * when a part changes, the steps should stay and a durability that was never typed should follow the new part.
     *
     * <p>Method under test: {@link InventingMenu#clickMenuButton}
     */
    static void draftKeepsAndResets(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.CREATIVE);
        InventingTestSupport.Table table = InventingTestSupport.ready(player, "Sunblade");
        table.click(ButtonIds.Action.STEP_UP, InventionNumber.DAMAGE.ordinal());
        table.click(ButtonIds.Action.STEP_UP, InventionNumber.DAMAGE.ordinal());

        // Act & Assert: a new power part keeps the steps and moves the durability
        table.parts(stick(), new ItemStack(Items.IRON_SWORD));
        helper.assertValueEqual(numberData(table, InventionNumber.DAMAGE, 0), 2, "steps stay");
        helper.assertValueEqual(numberData(table, InventionNumber.DAMAGE, 1), 9000, "6 damage plus two steps of 1.5");
        helper.assertValueEqual(table.data(InventingMenu.DATA_DURABILITY), 250, "durability follows the new part");

        // Act & Assert: a new kind resets the steps and keeps the typed durability and the name
        table.parts(stick(), sword());
        table.type("Sunblade", Integer.toString(SWORD_DURABILITY + 508));
        table.click(ButtonIds.Action.SET_KIND, Kind.TOOL.ordinal());
        helper.assertValueEqual(table.data(InventingMenu.DATA_KIND), Kind.TOOL.ordinal(), "the kind changed");
        helper.assertValueEqual(numberData(table, InventionNumber.DAMAGE, 0), 0, "steps reset");
        helper.assertValueEqual(
                table.data(InventingMenu.DATA_DURABILITY), SWORD_DURABILITY + 508, "the typed durability stays");
        helper.assertValueEqual(table.reason(), Reason.NONE, "the name stays, and every check passes");
        helper.succeed();
    }

    /**
     * When {@code <} is clicked at 0 steps, {@code >} at a ceiling, a kind that is not built yet, a number of another
     * kind, or an id that decodes to nothing, the draft should not change.
     *
     * <p>Method under test: {@link InventingMenu#clickMenuButton}
     */
    static void clicksThatDoNothing(GameTestHelper helper) {
        // Arrange: bread starts at 5 hunger; twelve steps of 1.25 reach the ceiling of 20
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.CREATIVE);
        InventingTestSupport.Table table = InventingTestSupport.table(player);
        table.parts(stick(), new ItemStack(Items.BREAD));
        table.click(ButtonIds.Action.SET_KIND, Kind.FOOD.ordinal());

        // Act
        table.click(ButtonIds.Action.STEP_DOWN, InventionNumber.HUNGER.ordinal());
        for (int click = 0; click < 20; click++) {
            table.click(ButtonIds.Action.STEP_UP, InventionNumber.HUNGER.ordinal());
        }
        table.click(ButtonIds.Action.STEP_UP, InventionNumber.DAMAGE.ordinal());
        table.click(ButtonIds.Action.SET_KIND, Kind.THROWN.ordinal());
        table.click(ButtonIds.Action.SET_KIND, 99);
        boolean unknownAction = table.menu().clickMenuButton(player, 7 << 16);
        boolean negativeId = table.menu().clickMenuButton(player, -5);
        table.menu().broadcastChanges();

        // Assert
        helper.assertFalse(unknownAction, "an unknown action is refused, so vanilla sends nothing");
        helper.assertFalse(negativeId, "a negative id is refused too");
        helper.assertValueEqual(numberData(table, InventionNumber.HUNGER, 0), 12, "steps stop at the ceiling");
        helper.assertValueEqual(numberData(table, InventionNumber.HUNGER, 1), 20000, "hunger 20");
        helper.assertValueEqual(numberData(table, InventionNumber.HUNGER, 3), 1, "marked as at its ceiling");
        helper.assertValueEqual(numberData(table, InventionNumber.DAMAGE, 0), 0, "a number of another kind is ignored");
        helper.assertValueEqual(table.data(InventingMenu.DATA_KIND), Kind.FOOD.ordinal(), "the kind is unchanged");
        helper.succeed();
    }

    /**
     * When a paying player sets one damage step and one quarter more durability, the screen should be told 1 emerald, 1
     * netherite, a next step of 2, and that neither can be paid; unlimited should be 128 netherite; a free inventor
     * should be told they are free.
     *
     * <p>Method under test: {@link InventingMenu#broadcastChanges}
     */
    static void tellsTheScreenTheCosts(GameTestHelper helper) {
        // Arrange
        ServerPlayer payer = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        InventingTestSupport.Table table = InventingTestSupport.ready(payer, "Sunblade");

        // Act
        table.click(ButtonIds.Action.STEP_UP, InventionNumber.DAMAGE.ordinal());
        table.type("Sunblade", Integer.toString(SWORD_DURABILITY + 508));

        // Assert
        helper.assertValueEqual(table.data(InventingMenu.DATA_EMERALDS), 1, "emeralds");
        helper.assertValueEqual(table.data(InventingMenu.DATA_NETHERITE), 1, "netherite");
        helper.assertValueEqual(table.data(InventingMenu.DATA_CAN_PAY), 0, "cannot pay either");
        helper.assertValueEqual(table.data(InventingMenu.DATA_FREE), 0, "not free");
        helper.assertValueEqual(numberData(table, InventionNumber.DAMAGE, 1), 10000, "damage 10");
        helper.assertValueEqual(numberData(table, InventionNumber.DAMAGE, 2), 2, "the next step costs 2");
        helper.assertValueEqual(table.data(InventingMenu.DATA_START_DURABILITY), SWORD_DURABILITY, "start");
        table.type("Sunblade", "oo");
        helper.assertValueEqual(table.data(InventingMenu.DATA_NETHERITE), 128, "unlimited costs 128");
        helper.assertValueEqual(table.data(InventingMenu.DATA_DURABILITY), Prices.UNLIMITED, "unlimited");
        ServerPlayer creator = MockPlayers.inLevel(helper, GameType.CREATIVE);
        helper.assertValueEqual(
                InventingTestSupport.ready(creator, "Other").data(InventingMenu.DATA_FREE), 1, "creative is free");
        helper.succeed();
    }

    /**
     * When another player takes the name while the screen is open, the result should empty on the next tick.
     *
     * <p>Method under test: {@link InventingMenu#broadcastChanges}
     */
    static void emptiesWhenTheNameIsTaken(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        InventingTestSupport.Table table = InventingTestSupport.ready(player, "Sunblade");
        helper.assertFalse(table.preview().isEmpty(), "a preview is showing");

        // Act
        table.book()
                .add(
                        InventingTestSupport.describe(
                                Kind.MELEE, Items.BONE, Items.IRON_SWORD, Map.of(), 250, "SUNBLADE"),
                        1000,
                        50,
                        false);
        table.menu().broadcastChanges();

        // Assert
        expect(helper, table, Reason.NAME_TAKEN);
        helper.succeed();
    }

    /**
     * When the GameTest server is asked for its book, the book should be kept in memory, so a test run never writes the
     * game folder's book file.
     *
     * <p>Method under test: {@link Books#of}
     */
    static void serverBookIsInMemory(GameTestHelper helper) {
        helper.assertTrue(Books.of(helper.getLevel().getServer()).store() instanceof MemoryBookStore, "kept in memory");
        helper.succeed();
    }

    /**
     * When the draft is worked out twice with nothing changed, the result slot should hold an equal preview both
     * times, so vanilla sends the slot once and not every tick.
     *
     * <p>Method under test: {@link InventingMenu#broadcastChanges}
     */
    static void previewIsStableBetweenTicks(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        InventingTestSupport.Table table = InventingTestSupport.ready(player, "Sunblade");
        ItemStack first = table.preview().copy();

        // Act
        table.menu().broadcastChanges();

        // Assert
        helper.assertFalse(first.isEmpty(), "a preview is showing");
        helper.assertTrue(ItemStack.matches(first, table.preview()), "the same preview a tick later");
        helper.succeed();
    }

    /**
     * When the player shift-clicks inventory items, a shape and a power part should go to their own slots and a third
     * item should stay; when they shift-click a part, it should go back to the inventory; when they shift-click the
     * preview, nothing should move.
     *
     * <p>Method under test: {@link InventingMenu#quickMoveStack}
     */
    static void shiftClickRoutesParts(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        InventingTestSupport.Table table = InventingTestSupport.table(player);
        InventingMenu menu = table.menu();
        player.getInventory().setItem(0, stick());
        player.getInventory().setItem(1, sword());
        player.getInventory().setItem(2, new ItemStack(Items.DIRT));
        table.type("Sunblade", "");

        // Act: shift-click the three inventory items
        for (int slot = 0; slot < 3; slot++) {
            menu.clicked(FIRST_HOTBAR_SLOT + slot, 0, ContainerInput.QUICK_MOVE, player);
        }
        menu.broadcastChanges();

        // Assert: the parts went to their slots, the third item stayed, and the draft shows a preview
        helper.assertTrue(menu.getSlot(InventingMenu.SHAPE_SLOT).getItem().is(Items.STICK), "the stick is the shape");
        helper.assertTrue(
                menu.getSlot(InventingMenu.POWER_SLOT).getItem().is(Items.NETHERITE_SWORD), "the sword is the power");
        helper.assertValueEqual(player.getInventory().countItem(Items.DIRT), 1, "the third item stays");
        helper.assertFalse(table.preview().isEmpty(), "the draft shows a preview");

        // Act & Assert: the preview does not move
        ItemStack preview = table.preview().copy();
        menu.clicked(InventingMenu.RESULT_SLOT, 0, ContainerInput.QUICK_MOVE, player);
        helper.assertTrue(ItemStack.matches(table.preview(), preview), "the preview stays");
        helper.assertValueEqual(player.getInventory().countItem(ModInventing.INVENTION.get()), 0, "none was moved");

        // Act & Assert: each part goes back to the inventory
        menu.clicked(InventingMenu.SHAPE_SLOT, 0, ContainerInput.QUICK_MOVE, player);
        menu.clicked(InventingMenu.POWER_SLOT, 0, ContainerInput.QUICK_MOVE, player);
        helper.assertValueEqual(player.getInventory().countItem(Items.STICK), 1, "the stick is back");
        helper.assertValueEqual(player.getInventory().countItem(Items.NETHERITE_SWORD), 1, "the sword is back");
        helper.assertTrue(menu.getSlot(InventingMenu.SHAPE_SLOT).getItem().isEmpty(), "the shape slot is empty");
        helper.assertTrue(menu.getSlot(InventingMenu.POWER_SLOT).getItem().isEmpty(), "the power slot is empty");
        helper.succeed();
    }

    /**
     * When the config is read with no change, the book should hold 1000 inventions by default and a player may make
     * 50.
     *
     * <p>Method under test: {@link ServerConfig#MAX_INVENTIONS} and {@link ServerConfig#MAX_INVENTIONS_PER_PLAYER}
     */
    static void configDefaults(GameTestHelper helper) {
        helper.assertValueEqual(ServerConfig.MAX_INVENTIONS.getDefault(), 1000, "the book's default");
        helper.assertValueEqual(ServerConfig.MAX_INVENTIONS_PER_PLAYER.getDefault(), 50, "each player's default");
        helper.succeed();
    }

    /**
     * When a server's menu has just been made and nothing has ticked, it should already have worked out its data, so
     * the first frame the screen gets is not all zeros.
     *
     * <p>Method under test: {@link InventingMenu#InventingMenu(int, Inventory, ContainerLevelAccess, Book)}
     */
    static void firstFrameIsWorkedOut(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);

        // Act: no broadcastChanges call
        InventingMenu menu =
                new InventingMenu(1, player.getInventory(), ContainerLevelAccess.NULL, new Book(new MemoryBookStore()));

        // Assert
        helper.assertValueEqual(
                menu.data(InventingMenu.DATA_REASON), Reason.NO_SHAPE.ordinal(), "the reason is already there");
        helper.assertValueEqual(
                menu.data(InventingMenu.DATA_START_DURABILITY),
                PartReader.DEFAULT_DURABILITY,
                "so is the bare-hand durability");
        helper.succeed();
    }
}
