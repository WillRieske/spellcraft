package io.github.willrieske.spellcraft.inventing;

import com.mojang.brigadier.arguments.StringArgumentType;
import io.github.willrieske.spellcraft.Spellcraft;
import java.util.List;
import java.util.Optional;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.permissions.Permissions;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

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
                                .requires(source -> Owners.isOwner(source)
                                        || source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER))
                                .then(Commands.argument("name", StringArgumentType.string())
                                        .suggests((context, builder) ->
                                                SharedSuggestionProvider.suggest(names(context.getSource()), builder))
                                        .then(Commands.literal("confirm")
                                                .executes(context -> remove(
                                                        context.getSource(),
                                                        Books.of(context.getSource()
                                                                .getServer()),
                                                        StringArgumentType.getString(context, "name")))))));
    }

    /** The book's names, quoted where a name needs it. */
    private static List<String> names(CommandSourceStack source) {
        return Books.of(source.getServer()).covers().stream()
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
