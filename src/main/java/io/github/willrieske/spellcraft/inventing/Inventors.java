package io.github.willrieske.spellcraft.inventing;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.level.GameType;

/** Who invents for nothing. Inventing spec §7.5. */
public final class Inventors {
    /** Not instantiable: every member is static. */
    private Inventors() {}

    /**
     * Whether a player pays nothing at the table: an operator, or a player whose game mode is creative. This reads
     * the real game mode and never {@code hasInfiniteMaterials()}, which Strength of Infinity turns on for survival
     * players.
     *
     * @param player the player at the table
     * @return true when the player pays nothing
     */
    public static boolean isFree(ServerPlayer player) {
        return player.gameMode() == GameType.CREATIVE
                || player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }
}
