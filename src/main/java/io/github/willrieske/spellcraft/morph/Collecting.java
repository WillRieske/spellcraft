package io.github.willrieske.spellcraft.morph;

import io.github.willrieske.spellcraft.Spellcraft;
import io.github.willrieske.spellcraft.config.ServerConfig;
import io.github.willrieske.spellcraft.effect.ModEffects;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Collecting and swapping by right-click. The rule ({@link #decide}) is common: the server applies it to the
 * player's library, and the client applies it to its copy only to skip its own guess of the vanilla click. Morph spec
 * §2, §14 (Collecting).
 */
@EventBusSubscriber(modid = Spellcraft.MODID)
public final class Collecting {
    /** The swap's chat line: "Your Wolf is now Rex." */
    public static final String SWAPPED_KEY = "message.spellcraft.morph.swapped";

    /** The swap's chat line for a mob with no name tag: "Your Wolf is now this one." */
    public static final String SWAPPED_UNNAMED_KEY = "message.spellcraft.morph.swapped_unnamed";

    /** A mob's name with its name tag: "Wolf (Rex)". */
    public static final String NAMED_KEY = "gui.spellcraft.morph.named";

    /** What a click does. */
    public enum Action {
        /** Nothing of Morph's: the vanilla click happens. */
        NONE,
        /** Add the kind to the library. */
        COLLECT,
        /** Replace the kind's entry. */
        SWAP
    }

    private Collecting() {}

    /**
     * A clicked part of a multipart mob (the ender dragon's wing) is the mob itself.
     *
     * @param clicked what the click hit
     * @return the mob the part belongs to, or {@code clicked}
     */
    public static Entity resolve(Entity clicked) {
        return clicked instanceof PartEntity<?> part ? part.getParent() : clicked;
    }

    /**
     * What a click does: a collect or swap needs Morphation, a non-spectator, the main hand, an empty main hand, and a
     * living collectable mob that is nobody's shell. A kind not owned is collected (sneaking or not); an owned kind is
     * swapped when sneaking and otherwise left to vanilla. Morph spec §1.8, §2.1, §2.2, §2.9, §2.10.
     *
     * @param player the player who clicked
     * @param hand the hand of this click
     * @param clicked what the click hit
     * @param owned whether the player's library has a kind
     * @return the action
     */
    public static Action decide(Player player, InteractionHand hand, Entity clicked, Predicate<EntityType<?>> owned) {
        if (hand != InteractionHand.MAIN_HAND
                || player.isSpectator()
                || !player.hasEffect(ModEffects.MORPHATION)
                || !player.getMainHandItem().isEmpty()) {
            return Action.NONE;
        }
        if (!(resolve(clicked) instanceof Mob mob)
                || !mob.isAlive()
                || Shells.isShell(mob)
                || !MorphKinds.isCollectable(mob.getType())) {
            return Action.NONE;
        }
        if (!owned.test(mob.getType())) {
            return Action.COLLECT;
        }
        return player.isShiftKeyDown() ? Action.SWAP : Action.NONE;
    }

    /**
     * A mob's name as the words and the swap line show it: "Wolf", or "Wolf (Rex)" with a name tag.
     *
     * @param mob the mob
     * @return the label
     */
    public static Component label(Mob mob) {
        Component kind = kindName(mob);
        Component name = mob.getCustomName();
        return name == null ? kind : Component.translatable(NAMED_KEY, kind, name);
    }

    /** The mob's kind name, the first part of {@link #label} and of the swap line. */
    private static Component kindName(Mob mob) {
        return mob.getType().getDescription();
    }

    /**
     * Collects or swaps on a server click, and then cancels the click with a success result so the vanilla action
     * does not happen. Morph spec §2.8, §2.10, §14 (Collecting).
     *
     * @param event a player's click on an entity
     */
    @SubscribeEvent
    public static void onClick(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        // getExistingData, not getData: a click on any entity must not attach and save a library for a player who
        // never collects.
        Action action = decide(
                player,
                event.getHand(),
                event.getTarget(),
                kind -> player.getExistingData(MorphAttachments.LIBRARY)
                        .map(l -> l.has(kind))
                        .orElse(false));
        if (action == Action.NONE) {
            return;
        }
        Mob mob = (Mob) resolve(event.getTarget());
        MorphLibrary library = player.getData(MorphAttachments.LIBRARY);
        if (action == Action.COLLECT) {
            collect(player, mob, library);
        } else {
            swap(player, mob, library);
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    /**
     * Adds the mob's kind: the entry first (before the freeze touches the mob), then the freeze, the show, the words
     * and the client's copy. Morph spec §2.3, §2.5, §2.6, §2.7, §13.
     */
    private static void collect(ServerPlayer player, Mob mob, MorphLibrary library) {
        library.put(MorphEntry.of(mob));
        Freezes.freeze(mob, ServerConfig.morphFreezeTicks());
        Celebrations.start(player);
        player.setData(
                MorphAttachments.JUST_ACQUIRED,
                new JustAcquired(label(mob), player.level().getGameTime()));
        MorphNetwork.sendLibrary(player);
    }

    /** Replaces the kind's entry quietly, with one chat line. Morph spec §2.10. */
    private static void swap(ServerPlayer player, Mob mob, MorphLibrary library) {
        library.put(MorphEntry.of(mob));
        Component kind = kindName(mob);
        Component name = mob.getCustomName();
        player.sendSystemMessage(
                name == null
                        ? Component.translatable(SWAPPED_UNNAMED_KEY, kind)
                        : Component.translatable(SWAPPED_KEY, kind, name));
        MorphNetwork.sendLibrary(player);
    }
}
