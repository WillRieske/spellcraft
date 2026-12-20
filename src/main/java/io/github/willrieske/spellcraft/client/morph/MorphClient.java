package io.github.willrieske.spellcraft.client.morph;

import io.github.willrieske.spellcraft.Spellcraft;
import io.github.willrieske.spellcraft.morph.Collecting;
import io.github.willrieske.spellcraft.morph.MorphLibraryPayload;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Morph's client events: the library payload's handler (later tasks add the key, the click and the drawing). */
@EventBusSubscriber(modid = Spellcraft.MODID, value = Dist.CLIENT)
public final class MorphClient {
    private MorphClient() {}

    /**
     * Keeps each library payload as the client's copy. Morph spec §13.
     *
     * @param event the client payload handler registration
     */
    @SubscribeEvent
    public static void onRegisterPayloadHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(MorphLibraryPayload.TYPE, (payload, context) -> ClientMorphLibrary.replace(payload));
    }

    /**
     * Forgets the copy when the player leaves a world or server, so the next one starts empty.
     *
     * @param event the logout
     */
    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientMorphLibrary.clear();
    }

    /**
     * Keeps the client from guessing the vanilla click (a wolf sitting, a saddle screen) when the server will collect
     * or swap instead: the same rule on the client's copy of the library. The server still decides; the client only
     * holds back its own guess. Morph spec §2.8, §2.10, §15.
     *
     * @param event a click on an entity, on either side
     */
    @SubscribeEvent
    public static void onClick(PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClientSide()
                && event.getEntity() instanceof LocalPlayer player
                && Collecting.decide(player, event.getHand(), event.getTarget(), ClientMorphLibrary::has)
                        != Collecting.Action.NONE) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }
}
