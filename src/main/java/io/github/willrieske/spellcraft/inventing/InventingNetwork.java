package io.github.willrieske.spellcraft.inventing;

import io.github.willrieske.spellcraft.Spellcraft;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Registers the Inventing Table's one packet, client to server, handled on the main thread. It has its own registrar
 * version; Evoking's packet and its version are untouched.
 *
 * <p>Inventing spec §10.2.
 */
@EventBusSubscriber(modid = Spellcraft.MODID)
public final class InventingNetwork {
    /** This packet's protocol version. */
    private static final String VERSION = "1";

    /** Not instantiable: every member is static. */
    private InventingNetwork() {}

    /**
     * Registers the typed-fields packet.
     *
     * @param event the payload registration event
     */
    @SubscribeEvent
    public static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar(VERSION).playToServer(InventingText.TYPE, InventingText.STREAM_CODEC, InventingNetwork::handle);
    }

    /**
     * Passes a received packet from a server player on to {@link #apply}.
     *
     * @param text the decoded packet
     * @param context the packet's context
     */
    private static void handle(InventingText text, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            apply(player, text);
        }
    }

    /**
     * Hands the typed fields to the sender's open Inventing Table menu; without one that is still valid, does
     * nothing.
     *
     * @param player the sender
     * @param text the typed fields
     */
    public static void apply(ServerPlayer player, InventingText text) {
        if (player.containerMenu instanceof InventingMenu menu && menu.stillValid(player)) {
            menu.setText(text.name(), text.durability());
        }
    }
}
