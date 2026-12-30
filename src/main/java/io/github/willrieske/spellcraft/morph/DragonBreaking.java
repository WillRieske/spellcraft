package io.github.willrieske.spellcraft.morph;

import io.github.willrieske.spellcraft.spell.rules.MorphMotion;
import io.github.willrieske.spellcraft.spell.rules.MorphMotion.Keys;
import io.github.willrieske.spellcraft.spell.rules.MorphMotion.Velocity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.event.EventHooks;

/**
 * Breaks the blocks a dragon shell is about to fly into, on the server. The rider's own game moves the dragon and stops it
 * at blocks it still sees, so the blocks must go some ticks before the dragon arrives. Morph Movement spec §4, §12.
 */
public final class DragonBreaking {
    /** How far beyond its body the dragon breaks blocks: about six ticks of flight. */
    private static final double REACH = 4.0;

    /** A block whose top is less than this above the feet is below them; it also keeps a touched block out of the scan. */
    private static final double EDGE = 1.0E-3;

    /** Vanilla's level event for a dragon breaking blocks: a cloud and a sound. */
    private static final int BROKE_BLOCKS = 2008;

    private DragonBreaking() {}

    /**
     * Breaks, without drops, what lies in the dragon's way: its box, stretched toward where the rider's keys push it.
     * Never a block whose top is at or below its feet. Nothing while a change runs ({@code MorphRoom} rules there), with
     * no key held, or with mob griefing off.
     *
     * @param level the dragon's level
     * @param dragon the dragon shell
     * @param rider its rider
     */
    @SuppressWarnings(
            "deprecation") // vanilla marks hasChunksAt deprecated; no other call says "all loaded" and the scan must
    // not load chunks
    public static void breakAhead(ServerLevel level, EnderDragon dragon, ServerPlayer rider) {
        Velocity reach = MorphMotion.reach(keys(rider.getLastClientInput()), rider.getYRot(), rider.getXRot(), REACH);
        if (reach.equals(Velocity.ZERO) || isChanging(rider) || !EventHooks.canEntityGrief(level, dragon)) {
            return;
        }
        AABB body = dragon.getBoundingBox();
        AABB way = body.expandTowards(reach.x(), reach.y(), reach.z()).deflate(EDGE);
        BlockPos from = BlockPos.containing(way.minX, body.minY, way.minZ);
        BlockPos to = BlockPos.containing(way.maxX, way.maxY, way.maxZ);
        if (!level.hasChunksAt(from, to)) {
            return;
        }
        BlockPos broken = null;
        for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
            BlockState state = level.getBlockState(pos);
            if (!state.isAir()
                    && top(level, pos, state) > body.minY + EDGE
                    && breaks(level, dragon, rider, pos, state)
                    && level.removeBlock(pos, false)) {
                broken = pos.immutable();
            }
        }
        if (broken != null) {
            level.levelEvent(BROKE_BLOCKS, broken, 0);
        }
    }

    /** Whether the rider's change runs; {@code MorphRoom} rules the blocks then. */
    private static boolean isChanging(ServerPlayer rider) {
        return rider.getExistingData(MorphAttachments.MORPH_STATE)
                .filter(state -> state.change().isPresent())
                .isPresent();
    }

    private static Keys keys(Input input) {
        float strafe = (input.left() ? 1.0F : 0.0F) - (input.right() ? 1.0F : 0.0F);
        float forward = (input.forward() ? 1.0F : 0.0F) - (input.backward() ? 1.0F : 0.0F);
        return new Keys(strafe, forward, input.jump(), input.shift());
    }

    /** The height of a block's top; a block with no shape (grass) counts as a full one. */
    private static double top(ServerLevel level, BlockPos pos, BlockState state) {
        VoxelShape shape = state.getCollisionShape(level, pos);
        return pos.getY() + (shape.isEmpty() ? 1.0 : shape.max(Direction.Axis.Y));
    }

    /**
     * Vanilla's rules for a dragon, then the rider's: spawn protection and adventure mode. A liquid stays (the dragon has
     * no collision with a fluid), and so does a block that cannot be broken ({@code getDestroySpeed} below 0).
     *
     * <p>{@code CommonHooks.canEntityDestroy} is taken apart: it asks mob griefing again (done once a tick in
     * {@link #breakAhead}) and loaded chunks (the scan checks them first), and what is left, the block's own answer and
     * the {@code LivingDestroyBlockEvent}, runs last. The scan touches up to about 4,800 positions a tick, and a block
     * that stays (a protected one) is asked about every tick, so the cheap rules go first and the event, which a claim
     * mod listens to, goes after all of them.
     */
    private static boolean breaks(
            ServerLevel level, EnderDragon dragon, ServerPlayer rider, BlockPos pos, BlockState state) {
        return !(state.getBlock() instanceof LiquidBlock)
                && !state.is(BlockTags.DRAGON_TRANSPARENT)
                && !state.is(BlockTags.DRAGON_IMMUNE)
                && state.getDestroySpeed(level, pos) >= 0.0F
                && MorphRoom.mayBreak(level, rider, pos)
                && state.canEntityDestroy(level, pos, dragon)
                && EventHooks.onEntityDestroyBlock(dragon, pos, state);
    }
}
