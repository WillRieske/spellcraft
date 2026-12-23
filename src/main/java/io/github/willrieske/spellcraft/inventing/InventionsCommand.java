package io.github.willrieske.spellcraft.inventing;

import com.mojang.brigadier.arguments.StringArgumentType;
import io.github.willrieske.spellcraft.Spellcraft;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionSetSupplier;
import net.minecraft.server.permissions.Permissions;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.server.permission.handler.NeoPermissionProviderCheck;

/**
 * The {@code /inventions} command. This step builds {@code remove <name> confirm} only.
 *
 * <p>Inventing spec §8.7.
 */
@EventBusSubscriber(modid = Spellcraft.MODID)
public final class InventionsCommand {
    /** The message for a source that is not the owner. */
    public static final String NOT_OWNER_KEY = "commands.spellcraft.inventions.not_owner";

    /** The message for a name the book does not have. */
    public static final String UNKNOWN_KEY = "commands.spellcraft.inventions.unknown";

    /** The message for a page that was removed. */
    public static final String REMOVED_KEY = "commands.spellcraft.inventions.removed";

    /** Not instantiable: every member is static. */
    private InventionsCommand() {}

    /**
     * Adds the command to the dispatcher.
     *
     * @param event the registration event
     */
    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher()
                .register(Commands.literal("inventions")
                        .then(Commands.literal("remove")
                                // Shown to operators and to the owner, who is often not an operator; the owner test
                                // inside decides.
                                .requires(new NeoPermissionProviderCheck<>(InventionsCommand::isOffered))
                                .then(Commands.argument("name", StringArgument.string())
                                        .suggests(SuggestionProviders.serverOnly((server, context, builder) ->
                                                SuggestionContext.suggest(names(server), builder)))
                                        .then(Commands.literal("confirm")
                                                .executes(context -> remove(
                                                        context.getSource(),
                                                        Books.of(context.getSource()
                                                                .getServer()),
                                                        StringArgument.getString(context, "name")))))));
    }

    /**
     * Whether to offer the command: to operators, and to the host player, who is often not an operator. The game
     * asks while it parses, when only the permissions and the player are known (docs/api-notes.md §33), so this is a
     * wider test than {@link Owners#isOwner}, which decides in {@link #remove}.
     *
     * @param asker who is typing or running a command
     * @return true if the command exists for them
     */
    public static boolean isOffered(PermissionSetSupplier asker) {
        return isOffered(asker, player -> player.level().getServer().isSingleplayerOwner(player.nameAndId()));
    }

    /**
     * The offer test with the host decision passed in, for tests: a GameTest server never has a host.
     *
     * @param asker who is typing or running a command
     * @param isHost whether a player is the host of a single-player or LAN world
     * @return true if the command exists for them
     */
    public static boolean isOffered(PermissionSetSupplier asker, Predicate<ServerPlayer> isHost) {
        ServerPlayer player = asker.player();
        return asker.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)
                || (player != null && isHost.test(player));
    }

    /** The book's names, quoted where a name needs it. */
    private static List<String> names(MinecraftServer server) {
        return Books.of(server).covers().stream()
                .map(cover -> StringArgumentType.escapeIfRequired(cover.name()))
                .toList();
    }

    /**
     * Removes the page named {@code name} from {@code book} and tells the operators.
     *
     * @param source where the command came from; only the owner may remove a page
     * @param book the book to remove from
     * @param name the page's name, by the name rule
     * @return 1 when a page went, else 0
     */
    public static int remove(CommandSourceStack source, Book book, String name) {
        if (!Owners.isOwner(source)) {
            source.sendFailure(Component.translatable(NOT_OWNER_KEY));
            return 0;
        }
        Optional<StoredPage> page = book.byName(name);
        if (page.isEmpty()) {
            source.sendFailure(Component.translatable(UNKNOWN_KEY, name));
            return 0;
        }
        BookStore.Outcome outcome = book.remove(name);
        if (outcome != BookStore.Outcome.DONE) {
            source.sendFailure(
                    Component.translatable(InventingMenu.reasonOf(outcome).key()));
            return 0;
        }
        String removed = page.get().cover().name();
        source.sendSuccess(() -> Component.translatable(REMOVED_KEY, removed), true);
        return 1;
    }
}
