package io.github.willrieske.spellcraft.morph;

import io.github.willrieske.spellcraft.Spellcraft;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Morph's three payloads: the library, clientbound to its owner only, on login, respawn and dimension change, and after
 * every change ({@link #sendLibrary}); the spawn places, clientbound, once at login ({@link #sendSpawns}); and the
 * player's request for a shape, serverbound, handed to
 * {@link Morphing#request} by {@link #handle}. The client's handler is registered in {@code client.morph.MorphClient},
 * so no client class is named here. Morph spec §4.10, §13, §15.
 */
@EventBusSubscriber(modid = Spellcraft.MODID)
public final class MorphNetwork {
    /**
     * Bumped when the payload's shape changes; a client and server with different versions cannot connect. Bumped to 2
     * when the client's request joined. Bumped to 3 with the spawn places.
     */
    private static final String VERSION = "3";

    private MorphNetwork() {}

    /**
     * Registers the library and the spawn places as clientbound (their handlers are the client's) and the request as
     * serverbound.
     *
     * @param event the payload registration event
     */
    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar(VERSION)
                .playToClient(MorphLibraryPayload.TYPE, MorphLibraryPayload.STREAM_CODEC)
                .playToClient(MorphSpawnsPayload.TYPE, MorphSpawnsPayload.STREAM_CODEC)
                .playToServer(MorphRequest.TYPE, MorphRequest.STREAM_CODEC, (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) {
                        handle(player, payload);
                    }
                });
    }

    /**
     * Hands a request to {@link Morphing#request}, which validates it in full. Public so GameTests can drive it
     * without a connection.
     *
     * @param player the sender
     * @param request the decoded request
     */
    public static void handle(ServerPlayer player, MorphRequest request) {
        Morphing.request(player, request.kind());
    }

    /**
     * Sends {@code player} its library. Nothing is sent over a connection that has not agreed to the payload (a
     * GameTest mock player, a client without the mod): NeoForge would throw for it.
     *
     * @param player the owner
     * @return whether the payload was sent
     */
    public static boolean sendLibrary(ServerPlayer player) {
        if (!player.connection.hasChannel(MorphLibraryPayload.TYPE)) {
            return false;
        }
        PacketDistributor.sendToPlayer(player, MorphLibraryPayload.of(player.getData(MorphAttachments.LIBRARY)));
        return true;
    }

    /**
     * Sends {@code player} where each kind spawns. Like {@link #sendLibrary}, nothing goes over a connection that has not
     * agreed to the payload. Morph Part 5 spec §4.5.
     *
     * @param player the player
     * @return whether the payload was sent
     */
    public static boolean sendSpawns(ServerPlayer player) {
        if (!player.connection.hasChannel(MorphSpawnsPayload.TYPE)) {
            return false;
        }
        PacketDistributor.sendToPlayer(
                player, MorphSpawns.payload(player.level().getServer()));
        return true;
    }

    /**
     * Sends the library and the spawn places when a player logs in.
     *
     * @param event the login
     */
    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        sendLibrary(event.getEntity());
        sendSpawns(event.getEntity());
    }

    /**
     * Sends the library to the respawned player.
     *
     * @param event the respawn
     */
    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        sendLibrary(event.getEntity());
    }

    /**
     * Sends the library after a dimension change.
     *
     * @param event the dimension change
     */
    @SubscribeEvent
    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        sendLibrary(event.getEntity());
    }
}
