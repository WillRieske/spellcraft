package io.github.willrieske.spellcraft.morph;

import io.github.willrieske.spellcraft.Spellcraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceArgument;
import net.minecraft.commands.synchronization.SuggestionProviders;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * {@code /givemorph <player> <kind>}: adds a plain entry of a kind to a player's library, for operators. Morph spec §3.
 */
@EventBusSubscriber(modid = Spellcraft.MODID)
public final class GiveMorphCommand {
    /** The target's line: "Added Wolf to your morph library." */
    public static final String ADDED_KEY = "commands.spellcraft.givemorph.added";

    /** The source's line: "Added Wolf to Alex's morph library." */
    public static final String SUCCESS_KEY = "commands.spellcraft.givemorph.success";

    /** The refusal for an owned kind: "Alex already has Wolf." */
    public static final String ALREADY_KEY = "commands.spellcraft.givemorph.already";

    /** The refusal for a kind that cannot be collected: "Armor Stand cannot be collected." */
    public static final String REFUSED_KEY = "commands.spellcraft.givemorph.refused";

    private GiveMorphCommand() {}

    /**
     * Registers the command at the {@code /give} level, with the summonable kinds as suggestions. Morph spec §3.1,
     * §3.2.
     *
     * @param event the registration event
     */
    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher()
                .register(Commands.literal("givemorph")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument(
                                                "kind",
                                                ResourceArgument.resource(
                                                        event.getBuildContext(), Registries.ENTITY_TYPE))
                                        .suggests(SuggestionProviders.cast(SuggestionProviders.SUMMONABLE_ENTITIES))
                                        .executes(context -> give(
                                                context.getSource(),
                                                EntityArgument.getPlayer(context, "player"),
                                                ResourceArgument.getResource(context, "kind", Registries.ENTITY_TYPE)
                                                        .value())))));
    }

    /**
     * Adds a plain entry of {@code kind} to {@code target}'s library: no name tag, no owner, the default look. Morph
     * spec §3.3 to §3.6.
     *
     * @param source who ran the command
     * @param target whose library
     * @param kind the kind
     * @return 1 when added, else 0
     */
    public static int give(CommandSourceStack source, ServerPlayer target, EntityType<?> kind) {
        Component name = kind.getDescription();
        if (!MorphKinds.isCollectable(kind)) {
            source.sendFailure(Component.translatable(REFUSED_KEY, name));
            return 0;
        }
        // A kind whose create returns null is allowed on purpose (a kind that cannot be built in this level still
        // gets its plain entry); only a built instance that is not a Mob is refused.
        Entity instance = kind.create(source.getLevel(), EntitySpawnReason.COMMAND);
        if (instance != null && !(instance instanceof Mob)) {
            source.sendFailure(Component.translatable(REFUSED_KEY, name));
            return 0;
        }
        MorphLibrary library = target.getData(MorphAttachments.LIBRARY);
        if (library.has(kind)) {
            source.sendFailure(Component.translatable(ALREADY_KEY, target.getDisplayName(), name));
            return 0;
        }
        library.put(new MorphEntry(kind, new CompoundTag(), ""));
        MorphNetwork.sendLibrary(target);
        target.sendSystemMessage(Component.translatable(ADDED_KEY, name));
        source.sendSuccess(() -> Component.translatable(SUCCESS_KEY, name, target.getDisplayName()), true);
        return 1;
    }
}
