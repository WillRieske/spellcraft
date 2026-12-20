package io.github.willrieske.spellcraft.client.morph;

import io.github.willrieske.spellcraft.Spellcraft;
import io.github.willrieske.spellcraft.morph.MorphLibraryPayload;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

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
}
