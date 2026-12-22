package io.github.willrieske.spellcraft.evoking;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The search for a free spot, shared by Ghostrail (a carrier that ends inside blocks) and Morph (a player who changes
 * back inside blocks): the nearest block whose bottom middle holds a box of a given size, never outside the world
 * border or the build height.
 *
 * <p>Functional spec §14.6.
 */
public final class FreeSpots {
    /** How far from a start block to look for a free spot. Functional spec §14.6. */
    public static final int SEARCH_RADIUS = 8;

    private FreeSpots() {}

    /**
     * The nearest block within {@link #SEARCH_RADIUS} whose bottom middle holds a box of {@code size}: one with a
     * floor first, else one with no liquid and no fire. Ring by ring starting with {@code from} itself (ring 0).
     * Functional spec §14.6.
     *
     * @param level the level
     * @param entity the entity that will stand there (its own box does not block the spot)
     * @param size the size of the box that must fit
     * @param from the block to search around
     * @return the spot, or empty when none within the radius qualifies
     */
    public static Optional<BlockPos> nearest(
            ServerLevel level, LivingEntity entity, EntityDimensions size, BlockPos from) {
        return search(level, entity, size, from, true).or(() -> search(level, entity, size, from, false));
    }

    /**
     * Whether a box of {@code size} with its feet at {@code feet} touches no block or hard entity box and lies inside
     * the world border and between the bottom of the world and the build height. Functional spec §14.6.
     *
     * @param level the level
     * @param entity the entity that will stand there (its own box does not block the spot)
     * @param size the size of the box
     * @param feet the bottom middle of the box
     * @return true when the box fits
     */
    public static boolean fits(ServerLevel level, LivingEntity entity, EntityDimensions size, Vec3 feet) {
        AABB box = size.makeBoundingBox(feet);
        return box.minY >= level.getMinY()
                && box.maxY <= level.getMaxY() + 1
                && level.getWorldBorder().isWithinBounds(box)
                && level.noCollision(entity, box);
    }

    /**
     * The first spot outward from {@code from}, ring by ring starting with {@code from} itself (ring 0, for a carrier
     * that overlaps a wall by a sliver), where the box fits (and, if asked, a floor is below; if not, the spot must
     * also hold no liquid or fire).
     */
    private static Optional<BlockPos> search(
            ServerLevel level, LivingEntity entity, EntityDimensions size, BlockPos from, boolean standable) {
        for (int ring = 0; ring <= SEARCH_RADIUS; ring++) {
            for (int dx = -ring; dx <= ring; dx++) {
                for (int dy = -ring; dy <= ring; dy++) {
                    for (int dz = -ring; dz <= ring; dz++) {
                        if (Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz))) != ring) {
                            continue;
                        }
                        BlockPos pos = from.offset(dx, dy, dz);
                        if (fits(level, entity, size, Vec3.atBottomCenterOf(pos))
                                && (standable ? StandableSpots.standable(level, pos) : safe(level, size, pos))) {
                            return Optional.of(pos);
                        }
                    }
                }
            }
        }
        return Optional.empty();
    }

    /** Whether a box of {@code size} at {@code pos} holds no liquid (lava, water) and no fire. */
    private static boolean safe(ServerLevel level, EntityDimensions size, BlockPos pos) {
        AABB box = size.makeBoundingBox(Vec3.atBottomCenterOf(pos));
        return !level.containsAnyLiquid(box) && level.getBlockStates(box).noneMatch(state -> state.is(BlockTags.FIRE));
    }
}
