package io.github.willrieske.spellcraft.morph;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.BlockCollisions;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.EventHooks;

/**
 * Making room for a growing shell: the blocks its box meets are broken, with drops, if every one of them may be broken
 * (by the shell and by the rider) and the box stays inside the world; otherwise nothing is broken. Server thread only.
 * Morph Part 3 spec §6 (D5, D6).
 */
final class MorphRoom {
    /** Touching a wall is not being in it: the box is made this much smaller on every side before it is tested. */
    private static final double EDGE = 1.0E-3;

    private MorphRoom() {}

    /**
     * Makes room for {@code shell}'s box: breaks every block in it, with drops, or breaks none and answers false. It
     * answers false when the box leaves the world border or the build height, when mob griefing is off for the shell,
     * when a block cannot be broken (a negative destroy speed) and when a mod cancels {@code LivingDestroyBlockEvent}
     * for one of them. It also answers false when a block is one the rider may not break: spawn protection or the
     * world border ({@code ServerLevel.mayInteract}) or the rider's game mode ({@code Player.blockActionRestricted}:
     * adventure and spectator). Vanilla's answers come first and the event last, so a mod is not asked about blocks
     * that would stay anyway. Morph Part 3 spec §6 (D5, D6).
     *
     * @param level the shell's level
     * @param shell the shell, at the size and place it now has
     * @param rider the player in the shell, whose right to break each block is asked as vanilla asks it of a player
     * @return true if the box is free now, false if the shell has no room
     */
    static boolean clear(ServerLevel level, Mob shell, ServerPlayer rider) {
        AABB box = shell.getBoundingBox().deflate(EDGE);
        if (!level.getWorldBorder().isWithinBounds(box)
                || box.minY < level.getMinY()
                || box.maxY > level.getMaxY() + 1) {
            return false;
        }
        List<BlockPos> blocks = new ArrayList<>();
        new BlockCollisions<>(level, shell, box, false, (pos, shape) -> pos.immutable()).forEachRemaining(blocks::add);
        if (blocks.isEmpty()) {
            return true;
        }
        if (!EventHooks.canEntityGrief(level, shell)
                || blocks.stream().anyMatch(pos -> level.getBlockState(pos).getDestroySpeed(level, pos) < 0.0F)
                || blocks.stream().anyMatch(pos -> !mayBreak(level, rider, pos))) {
            return false;
        }
        for (BlockPos pos : blocks) {
            if (!EventHooks.onEntityDestroyBlock(shell, pos, level.getBlockState(pos))) {
                return false;
            }
        }
        blocks.forEach(pos -> level.destroyBlock(pos, true, shell));
        return true;
    }

    /**
     * Whether the rider may break the block at {@code pos}, as vanilla asks it of a player who mines. Also asked by
     * {@link DragonBreaking}.
     */
    static boolean mayBreak(ServerLevel level, ServerPlayer rider, BlockPos pos) {
        return level.mayInteract(rider, pos)
                && !rider.blockActionRestricted(level, pos, rider.gameMode.getGameModeForPlayer());
    }
}
