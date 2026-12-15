package io.github.willrieske.spellcraft.inventing;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Who may remove a page from the book of inventions. The book is shared by every world on the host, so only the host
 * may: the server console, or the host player of a single-player or LAN world. The test looks at where a command
 * came from, not at who it runs as.
 *
 * <p>Inventing spec §8.6. The config's {@code bookOwner} comes with step 1f.
 */
public final class Owners {
    /** Not instantiable: every member is static. */
    private Owners() {}

    /**
     * Whether a command source is the owner. A source with its output suppressed never is: vanilla runs a datapack
     * function (an advancement reward, {@code /function}) with the origin of whoever started it, the console or the
     * host player, and suppresses its output.
     *
     * @param source where the command came from
     * @return true for the console and the host player, false for everything else
     */
    public static boolean isOwner(CommandSourceStack source) {
        if (source.isSilent()) {
            return false;
        }
        MinecraftServer server = source.getServer();
        // The console's origin is the server itself.
        if (source.source.equals(server)) {
            return true;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (source.source.equals(player.commandSource())) {
                return server.isSingleplayerOwner(player.nameAndId());
            }
        }
        return false;
    }
}
