package io.github.willrieske.spellcraft.morph;

import io.github.willrieske.spellcraft.spell.rules.MorphMotion;
import io.github.willrieske.spellcraft.spell.rules.MorphMotion.Keys;
import io.github.willrieske.spellcraft.spell.rules.MorphMotion.Velocity;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;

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

    /** How long a position that a listener refused is not asked about again, in ticks. */
    private static final long REFUSED_TICKS = 20L;

    private DragonBreaking() {}

    /**
     * Breaks, without drops, what lies in the dragon's way: its box, stretched toward where the rider's keys push it.
     * Never a block whose top is at or below its feet. Nothing while a change runs ({@code MorphRoom} rules there), with
     * no key held, or with mob griefing off.
     *
     * <p>A broken block drops no item, but its contents do not vanish: what a chest held is spilled (by the block itself),
     * and so is what a shulker box held, which spills nothing by itself because it carries its contents in the item it
     * drops. The rule is general: a container block entity that still holds items after the removal gets them spilled. A
     * block that hung on a broken one (a torch, half a door, a bed half, a sign) is not removed here but updated by
     * vanilla, and it can drop as an item; no flag of {@code removeBlock} stops that. Morph Movement spec §4.2.
     *
     * @param level the dragon's level
     * @param dragon the dragon shell
     * @param rider its rider
     */
    @SuppressWarnings(
            "deprecation") // vanilla marks hasChunksAt deprecated; no other call says "all loaded" and the scan must
    // not load chunks
    public static void breakAhead(ServerLevel level, EnderDragon dragon, ServerPlayer rider) {
        ShellMotion.State state = ShellMotion.stateOf(dragon);
        // A rise of more than the glance reach is a climb; a slower one (a tap of jump in the style Level, or a shallow
        // look) is covered by the glance reach itself. False while seenY is NaN. Morph Movement spec §12.2.
        boolean rose = dragon.getY() > state.seenY + MorphMotion.GLANCE_REACH;
        state.seenY = dragon.getY();
        Velocity reach =
                MorphMotion.reach(keys(rider.getLastClientInput()), rider.getYRot(), rider.getXRot(), rose, REACH);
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
        long now = level.getGameTime();
        state.refused.long2LongEntrySet().removeIf(entry -> entry.getLongValue() <= now);
        BlockPos broken = null;
        for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
            BlockState block = level.getBlockState(pos);
            if (!block.isAir()
                    && top(level, pos, block) > body.minY + EDGE
                    && breaks(level, dragon, rider, pos, block, state.refused, now)
                    && remove(level, pos, block)) {
                broken = pos.immutable();
            }
        }
        if (broken != null) {
            level.levelEvent(BROKE_BLOCKS, broken, 0);
        }
    }

    /**
     * Removes a block without drops, then spills what a container block entity still holds. A chest has spilled by then
     * and holds nothing; a shulker box holds all its stacks. Nothing is spilled twice, because spilling empties the stacks.
     */
    private static boolean remove(ServerLevel level, BlockPos pos, BlockState state) {
        BlockEntity entity = state.hasBlockEntity() ? level.getBlockEntity(pos) : null;
        if (!level.removeBlock(pos, false)) {
            return false;
        }
        if (entity instanceof Container container && !container.isEmpty()) {
            Containers.dropContents(level, pos, container);
        }
        return true;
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
     * the {@code LivingDestroyBlockEvent}, runs late. The scan touches up to about 4,800 positions a tick, so the cheap
     * rules go first and the events, which a claim mod listens to, go after all of them. Last comes
     * {@code BreakBlockEvent} for the rider, the event that a claim mod watches for a player who mines; a canceled one
     * keeps the block. {@code CommonHooks.fireBlockBreak} is not used: it also asks the item in the rider's hand and
     * sends a packet for each refused block. A position that a listener refused is remembered for {@link #REFUSED_TICKS}
     * ticks and not asked again in that time.
     */
    private static boolean breaks(
            ServerLevel level,
            EnderDragon dragon,
            ServerPlayer rider,
            BlockPos pos,
            BlockState state,
            Long2LongOpenHashMap refused,
            long now) {
        if (state.getBlock() instanceof LiquidBlock
                || state.is(BlockTags.DRAGON_TRANSPARENT)
                || state.is(BlockTags.DRAGON_IMMUNE)
                || state.getDestroySpeed(level, pos) < 0.0F
                || !MorphRoom.mayBreak(level, rider, pos)
                || !state.canEntityDestroy(level, pos, dragon)
                || refused.get(pos.asLong()) > now) {
            return false;
        }
        boolean allowed = EventHooks.onEntityDestroyBlock(dragon, pos, state)
                && !NeoForge.EVENT_BUS
                        .post(new BreakBlockEvent(level, pos, state, rider))
                        .isCanceled();
        if (!allowed) {
            refused.put(pos.asLong(), now + REFUSED_TICKS);
        }
        return allowed;
    }
}
