package io.github.willrieske.spellcraft.morph;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import io.github.willrieske.spellcraft.Spellcraft;
import io.github.willrieske.spellcraft.spell.rules.MorphRules;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ResourceArgument;
import net.minecraft.commands.synchronization.SuggestionProviders;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * The dev-only {@code /morphprobe} command of Morph Part 1: it puts its sender inside a shell, so Will can check in
 * the dev client what a GameTest cannot reach (the client moving the shell, the camera, the inventory key).
 * {@code /morphprobe <kind>} builds a shell of that kind at full size, {@code /morphprobe <kind> slide} starts it at
 * the player's size and slides it to full size (a kind that pins its own scale, the ender dragon, shows no slide),
 * {@code /morphprobe off} lets the sender out.
 *
 * <p>Registered only when FML says the game is not a production run. Part 3 builds real morphing and deletes this
 * class and its tests.
 *
 * <p>Morph spec §16 (step 1).
 */
@EventBusSubscriber(modid = Spellcraft.MODID)
public final class MorphProbe {
    /**
     * Thrown when no shell was built: the kind is not a mob, it is a monster on Peaceful, or the mount was refused.
     * The sender is then in no shell, the one it was in included.
     */
    private static final SimpleCommandExceptionType NO_SHELL =
            new SimpleCommandExceptionType(Component.literal("That kind cannot be a shell here."));

    /**
     * The shells that are sliding: each shell's UUID with its slide. Only the server thread touches it. The entry of a
     * shell that is removed in mid-slide by something other than this command stays until the server stops; a shell
     * saved in mid-slide with its rider goes on sliding after the login.
     */
    private static final Map<UUID, Slide> SLIDES = new HashMap<>();

    /**
     * A shell's slide so far.
     *
     * @param start the scale the slide started at
     * @param tick the ticks done
     */
    private record Slide(float start, int tick) {}

    private MorphProbe() {}

    /**
     * Registers {@code /morphprobe} for game masters, unless FML says the game is a production run.
     *
     * @param event the server's command registration
     */
    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        if (FMLEnvironment.isProduction()) {
            return;
        }
        event.getDispatcher()
                .register(Commands.literal("morphprobe")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("off").executes(context -> off(context.getSource())))
                        .then(Commands.argument(
                                        "kind",
                                        ResourceArgument.resource(event.getBuildContext(), Registries.ENTITY_TYPE))
                                .suggests(SuggestionProviders.cast(SuggestionProviders.SUMMONABLE_ENTITIES))
                                .executes(context -> probe(context, false))
                                .then(Commands.literal("slide").executes(context -> probe(context, true)))));
    }

    /**
     * Puts the sender inside a new shell of the kind the command names; a shell the sender was in is released first.
     *
     * @param context the command being run
     * @param slide whether the shell starts at the player's size and slides to its own
     * @return 1, the command's success count
     * @throws CommandSyntaxException if the sender is not a player or the kind cannot be a shell here
     */
    private static int probe(CommandContext<CommandSourceStack> context, boolean slide) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();
        EntityType<?> kind =
                ResourceArgument.getSummonableEntityType(context, "kind").value();
        forget(player);
        Mob shell = Shells.spawn(player.level(), new MorphEntry(kind, new CompoundTag()), player);
        if (shell == null) {
            throw NO_SHELL.create();
        }
        if (slide) {
            EntityDimensions own = EntityTypes.PLAYER.getDimensions();
            EntityDimensions full = kind.getDimensions();
            float start = MorphRules.slideStartScale(own.width(), own.height(), full.width(), full.height());
            Shells.setScale(shell, start);
            SLIDES.put(shell.getUUID(), new Slide(start, 0));
        }
        source.sendSuccess(() -> Component.literal("Now inside a " + EntityType.getKey(kind) + " shell."), false);
        return 1;
    }

    /**
     * Lets the sender out of its shell, or says that it is in none.
     *
     * @param source who ran the command
     * @return 1, the command's success count
     * @throws CommandSyntaxException if the sender is not a player
     */
    private static int off(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        boolean inShell = Shells.shellOf(player) != null;
        forget(player);
        Shells.release(player);
        source.sendSuccess(() -> Component.literal(inShell ? "Out of the shell." : "You are in no shell."), false);
        return 1;
    }

    /** Drops the slide of the shell {@code player} is in, if any, before that shell is released. */
    private static void forget(ServerPlayer player) {
        Mob shell = Shells.shellOf(player);
        if (shell != null) {
            SLIDES.remove(shell.getUUID());
        }
    }

    /**
     * Moves each sliding shell one tick along its slide, on the server, and removes the scale modifier at the end so
     * the shell is exactly full size.
     *
     * @param event the tick about to run for any entity
     */
    @SubscribeEvent
    public static void onShellTick(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof Mob shell) || shell.level().isClientSide() || SLIDES.isEmpty()) {
            return;
        }
        Slide slide = SLIDES.get(shell.getUUID());
        if (slide == null) {
            return;
        }
        int tick = slide.tick() + 1;
        if (tick >= MorphRules.SLIDE_TICKS) {
            Shells.clearScale(shell);
            SLIDES.remove(shell.getUUID());
        } else {
            Shells.setScale(shell, MorphRules.slideScale(slide.start(), tick, MorphRules.SLIDE_TICKS));
            SLIDES.put(shell.getUUID(), new Slide(slide.start(), tick));
        }
    }
}
