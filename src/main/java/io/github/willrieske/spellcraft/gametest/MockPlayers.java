package io.github.willrieske.spellcraft.gametest;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.Set;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * GameTest players. Vanilla's {@code makeMockServerPlayerInLevel()} hard-codes {@code gameMode()} to CREATIVE
 * (docs/api-notes.md §14), and the cast rules depend on the game mode, so this copies its connection setup
 * without that override.
 */
public final class MockPlayers {
    private MockPlayers() {}

    /** A connected player (effects and abilities send packets) in the test level, in {@code mode}. */
    public static ServerPlayer inLevel(GameTestHelper helper, GameType mode) {
        return place(helper, mode, ServerPlayer::new);
    }

    /**
     * A mock player like {@link #inLevel}, except that the server simulates what it controls: its
     * {@code isClientAuthoritative()} is false, so a mob it rides and controls is moved by the server's own
     * {@code travelRidden}, as a real player's client would move it. A real player is always client authoritative
     * (docs/api-notes.md §29), and a GameTest has no client, so this is the only way to run the steering code in a
     * test. Use it only for that: with it the ridden mob's server AI is on again unless the mob has the no-AI flag.
     *
     * @param helper the test's helper
     * @param mode the game mode
     * @return the player
     */
    public static ServerPlayer serverSimulated(GameTestHelper helper, GameType mode) {
        return place(
                helper,
                mode,
                (server, level, profile, information) -> new ServerPlayer(server, level, profile, information) {
                    @Override
                    public boolean isClientAuthoritative() {
                        return false;
                    }
                });
    }

    /** Builds a {@code ServerPlayer}; both mock kinds share {@link #place}. */
    @FunctionalInterface
    private interface PlayerFactory {
        /**
         * Builds the player; {@link #place} then connects and places it.
         *
         * @param server the server
         * @param level the level the player is placed in
         * @param profile the player's profile
         * @param information the client settings the connection cookie carries
         * @return the new, unconnected player
         */
        ServerPlayer create(
                MinecraftServer server, ServerLevel level, GameProfile profile, ClientInformation information);
    }

    /** Builds, connects and places a mock player in the test level, in {@code mode}; the body {@code inLevel} had. */
    private static ServerPlayer place(GameTestHelper helper, GameType mode, PlayerFactory factory) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "spellcraft-mock"), false);
        ServerPlayer player =
                factory.create(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        // The channel installs the connection as its handler; packets sent to the mock queue in its outbound buffer
        // (read by GameTestSupport.drainActionBar).
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        // Until the client reports it has loaded, ServerPlayer#isInvulnerableTo is true: damage and kill() do nothing.
        player.connection.markClientLoaded();
        player.setGameMode(mode);
        return player;
    }

    /** Moves {@code player} into this test's area, so its drops don't mix with other tests' drops. */
    public static void moveIntoTest(GameTestHelper helper, ServerPlayer player) {
        moveTo(helper, player, new Vec3(1.5, 1, 1.5));
    }

    /** Teleports {@code player} to a position relative to this test's structure, facing south (yaw 0). */
    public static void moveTo(GameTestHelper helper, ServerPlayer player, Vec3 relative) {
        moveTo(helper, player, relative, 0.0F);
    }

    /** Teleports {@code player} to a relative position facing {@code yaw} (0 south, 90 west, 180 north, −90 east). */
    public static void moveTo(GameTestHelper helper, ServerPlayer player, Vec3 relative, float yaw) {
        Vec3 pos = helper.absoluteVec(relative);
        player.teleportTo(helper.getLevel(), pos.x, pos.y, pos.z, Set.of(), yaw, 0.0F, false);
    }
}
