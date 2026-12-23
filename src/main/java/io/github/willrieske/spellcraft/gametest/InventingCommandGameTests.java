package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import com.google.gson.JsonObject;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.willrieske.spellcraft.inventing.Book;
import io.github.willrieske.spellcraft.inventing.BookStore;
import io.github.willrieske.spellcraft.inventing.Books;
import io.github.willrieske.spellcraft.inventing.InventionsCommand;
import io.github.willrieske.spellcraft.inventing.MemoryBookStore;
import io.github.willrieske.spellcraft.inventing.Owners;
import io.github.willrieske.spellcraft.inventing.StoredPage;
import io.github.willrieske.spellcraft.inventing.rules.Kind;
import io.github.willrieske.spellcraft.inventing.rules.PageCover;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.ParseContext;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.rcon.RconConsoleSource;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

/** GameTests for {@code /inventions remove <name> confirm}. Inventing spec §8.6, §8.7. */
public final class InventingCommandGameTests {
    /** Not instantiable: every member is static. */
    private InventingCommandGameTests() {}

    /** Registers every test of this class. */
    static void registerAll() {
        SpellcraftGameTests.add(SHARED, "inventing_command_console_removes", InventingCommandGameTests::consoleRemoves);
        SpellcraftGameTests.add(SHARED, "inventing_command_player_refused", InventingCommandGameTests::playerRefused);
        SpellcraftGameTests.add(
                SHARED, "inventing_command_operator_refused", InventingCommandGameTests::operatorRefused);
        SpellcraftGameTests.add(
                SHARED,
                "inventing_command_offered_to_the_right_people",
                InventingCommandGameTests::offeredToOperatorsAndTheHost);
        SpellcraftGameTests.add(SHARED, "inventing_command_rcon_refused", InventingCommandGameTests::rconRefused);
        SpellcraftGameTests.add(
                SHARED, "inventing_command_function_refused", InventingCommandGameTests::functionRefused);
        SpellcraftGameTests.add(SHARED, "inventing_command_unknown_name", InventingCommandGameTests::unknownName);
        SpellcraftGameTests.add(
                SHARED, "inventing_command_page_not_understood", InventingCommandGameTests::pageNotUnderstood);
        SpellcraftGameTests.add(SHARED, "inventing_command_is_registered", InventingCommandGameTests::isRegistered);
        SpellcraftGameTests.add(
                SHARED, "inventing_command_host_is_the_owner", InventingCommandGameTests::hostIsTheOwner);
    }

    /**
     * A book of its own with one melee page.
     *
     * @param name the page's name
     * @return the book
     */
    private static Book bookWith(String name) {
        Book book = new Book(new MemoryBookStore());
        book.add(
                InventingTestSupport.describe(Kind.MELEE, Items.STICK, Items.NETHERITE_SWORD, Map.of(), 100, name),
                1000,
                50,
                false);
        return book;
    }

    /**
     * When the console removes a page, the page should go and its name should be free again.
     *
     * <p>Method under test: {@link InventionsCommand#remove}
     */
    static void consoleRemoves(GameTestHelper helper) {
        // Arrange
        Book book = bookWith("Sword Slinger");
        CommandSourceStack console = helper.getLevel().getServer().createCommandSourceStack();

        // Act
        int removed = InventionsCommand.remove(console, book, "sword slinger");

        // Assert
        helper.assertValueEqual(removed, 1, "one page removed");
        helper.assertTrue(book.covers().isEmpty(), "the page is gone");
        helper.assertValueEqual(
                book.add(
                        InventingTestSupport.describe(
                                Kind.MELEE, Items.BONE, Items.IRON_SWORD, Map.of(), 250, "Sword Slinger"),
                        1000,
                        50,
                        false),
                BookStore.Outcome.DONE,
                "the name is free");
        helper.succeed();
    }

    /**
     * When a player who is not the host tries to remove a page, as themselves or with the console swapped in as the
     * entity, they should be refused and the page should stay; the console running as that player is still the
     * console.
     *
     * <p>Method under test: {@link Owners#isOwner}
     */
    static void playerRefused(GameTestHelper helper) {
        // Arrange
        Book book = bookWith("Sunblade");
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.CREATIVE);
        CommandSourceStack console = helper.getLevel().getServer().createCommandSourceStack();

        // Act & Assert
        helper.assertTrue(
                helper.getLevel().getServer().getPlayerList().getPlayers().contains(player),
                "the mock player is in the player list, so the refusal comes from the host test");
        helper.assertValueEqual(
                InventionsCommand.remove(player.createCommandSourceStack(), book, "Sunblade"),
                0,
                "a player is refused");
        helper.assertValueEqual(book.covers().size(), 1, "the page stays");
        helper.assertTrue(Owners.isOwner(console.withEntity(player)), "the console as a player is the console");
        helper.assertFalse(Owners.isOwner(player.createCommandSourceStack()), "a player who is not the host");
        helper.succeed();
    }

    /**
     * When an operator who is not the host removes a page, they should be refused and the page should stay.
     *
     * <p>Method under test: {@link Owners#isOwner}
     */
    static void operatorRefused(GameTestHelper helper) {
        // Arrange
        Book book = bookWith("Sunblade");
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.CREATIVE);
        CommandSourceStack operator =
                player.createCommandSourceStack().withPermission(LevelBasedPermissionSet.GAMEMASTER);

        // Act & Assert
        helper.assertTrue(
                helper.getLevel().getServer().getPlayerList().getPlayers().contains(player),
                "the mock player is in the player list, so the refusal comes from the host test");
        helper.assertValueEqual(InventionsCommand.remove(operator, book, "Sunblade"), 0, "an operator is refused");
        helper.assertValueEqual(book.covers().size(), 1, "the page stays");
        helper.succeed();
    }

    /**
     * When the game asks whether to offer the command, an operator, the host without cheats and the console
     * should get it, and an ordinary player who is not the host should not.
     *
     * <p>Method under test: {@link InventionsCommand#isOffered}
     */
    static void offeredToOperatorsAndTheHost(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        CommandSourceStack ordinary = player.createCommandSourceStack();
        CommandSourceStack operator =
                player.createCommandSourceStack().withPermission(LevelBasedPermissionSet.GAMEMASTER);

        // Act & Assert
        helper.assertTrue(InventionsCommand.isOffered(ParseContext.of(operator)), "an operator is offered it");
        helper.assertFalse(InventionsCommand.isOffered(ParseContext.of(ordinary)), "a player is not offered it");
        helper.assertTrue(
                InventionsCommand.isOffered(ParseContext.of(ordinary), candidate -> candidate.equals(player)),
                "the host is offered it without being an operator");
        helper.assertTrue(
                InventionsCommand.isOffered(
                        ParseContext.of(helper.getLevel().getServer().createCommandSourceStack()), candidate -> false),
                "the console is offered it");
        helper.succeed();
    }

    /**
     * When a command comes from a remote console (RCON), it should not be the owner.
     *
     * <p>Method under test: {@link Owners#isOwner}
     */
    static void rconRefused(GameTestHelper helper) {
        // Arrange
        Book book = bookWith("Sunblade");
        MinecraftServer server = helper.getLevel().getServer();
        CommandSourceStack rcon = server.createCommandSourceStack().withSource(new RconConsoleSource(server));

        // Act & Assert
        helper.assertValueEqual(InventionsCommand.remove(rcon, book, "Sunblade"), 0, "RCON is refused");
        helper.assertValueEqual(book.covers().size(), 1, "the page stays");
        helper.succeed();
    }

    /**
     * When the server runs a command with its output suppressed, as a datapack function does, it should not be the
     * owner.
     *
     * <p>Method under test: {@link Owners#isOwner}
     */
    static void functionRefused(GameTestHelper helper) {
        // Arrange
        Book book = bookWith("Sunblade");
        CommandSourceStack function =
                helper.getLevel().getServer().createCommandSourceStack().withSuppressedOutput();

        // Act & Assert
        helper.assertValueEqual(InventionsCommand.remove(function, book, "Sunblade"), 0, "a function is refused");
        helper.assertValueEqual(book.covers().size(), 1, "the page stays");
        helper.succeed();
    }

    /**
     * When the console names an invention the book does not have, nothing should be removed.
     *
     * <p>Method under test: {@link InventionsCommand#remove}
     */
    static void unknownName(GameTestHelper helper) {
        // Arrange
        Book book = bookWith("Sunblade");
        CommandSourceStack console = helper.getLevel().getServer().createCommandSourceStack();

        // Act & Assert
        helper.assertValueEqual(InventionsCommand.remove(console, book, "Moonblade"), 0, "nothing removed");
        helper.assertValueEqual(book.covers().size(), 1, "the page stays");
        helper.succeed();
    }

    /**
     * When the book holds a page this world cannot understand, its description should be empty, the page should still
     * be found by name, and removing it by name should empty the book.
     *
     * <p>Method under test: {@link Book#remove}
     */
    static void pageNotUnderstood(GameTestHelper helper) {
        // Arrange: a page whose body names a kind this mod does not know
        MemoryBookStore store = new MemoryBookStore();
        PageCover cover = new PageCover(new UUID(1, 1), "Odd Hat", "someone", new UUID(2, 2));
        JsonObject body = new JsonObject();
        body.addProperty("kind", "hat");
        StoredPage page = new StoredPage(cover, body);
        store.add(page, 1000, 50, false);
        Book book = new Book(store);

        // Act
        Optional<StoredPage> found = book.byName("odd hat");
        BookStore.Outcome outcome = book.remove("odd hat");

        // Assert
        helper.assertTrue(book.description(page).isEmpty(), "the page is left out of the book's descriptions");
        helper.assertTrue(found.isPresent(), "the page is found by name");
        helper.assertValueEqual(outcome, BookStore.Outcome.DONE, "it is removed by name");
        helper.assertTrue(book.covers().isEmpty(), "the book is empty");
        helper.succeed();
    }

    /**
     * When the console types the command with a quoted name, the server's own book should lose that page.
     *
     * <p>Method under test: the registered command {@code /inventions remove <name> confirm}
     */
    static void isRegistered(GameTestHelper helper) {
        // Arrange: the server's own book, so the name is one no other test uses
        MinecraftServer server = helper.getLevel().getServer();
        Book book = Books.of(server);
        String name = "Typed " + UUID.randomUUID().toString().substring(0, 8);
        book.add(
                InventingTestSupport.describe(Kind.MELEE, Items.STICK, Items.NETHERITE_SWORD, Map.of(), 100, name),
                2000,
                2000,
                true);

        // Act
        int result;
        CommandSourceStack source = server.createCommandSourceStack();
        try {
            result = server.getCommands()
                    .parseBox()
                    .parse("inventions remove \"" + name + "\" confirm", ParseContext.of(source))
                    .unpack()
                    .executeAll(source, (context, success, value) -> {});
        } catch (CommandSyntaxException e) {
            // Do not leave the page behind in the server's book.
            book.remove(name);
            helper.fail("the command did not parse: " + e.getMessage());
            return;
        }

        // Assert
        helper.assertValueEqual(result, 1, "the command ran");
        helper.assertTrue(book.byName(name).isEmpty(), "the page is gone from the server's book");
        helper.succeed();
    }

    /**
     * When the host test says a player in the player list is the host, their own source should be the owner; when it
     * says they are not, it should be refused; and a suppressed-output source of the host should be refused even
     * when the test says host.
     *
     * <p>Method under test: {@link Owners#isOwner(CommandSourceStack, MinecraftServer, Predicate)}
     */
    static void hostIsTheOwner(GameTestHelper helper) {
        // Arrange
        MinecraftServer server = helper.getLevel().getServer();
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        CommandSourceStack own = player.createCommandSourceStack();

        // Act
        boolean asHost = Owners.isOwner(own, server, candidate -> candidate.equals(player));
        boolean notHost = Owners.isOwner(own, server, candidate -> false);
        boolean silentHost = Owners.isOwner(own.withSuppressedOutput(), server, candidate -> true);

        // Assert
        helper.assertTrue(asHost, "the host's own source is the owner");
        helper.assertFalse(notHost, "a player the test says is not the host is refused");
        helper.assertFalse(silentHost, "the host's source with its output suppressed is refused");
        helper.succeed();
    }
}
