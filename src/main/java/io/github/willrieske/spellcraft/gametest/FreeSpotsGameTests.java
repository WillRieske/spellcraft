package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.ScrollTestSupport.plainPlayer;
import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.evoking.FreeSpots;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * GameTests of the free-spot search Ghostrail and Morph share: the bounds of the world and the size of the box.
 *
 * <p>Functional spec §14.6.
 */
public final class FreeSpotsGameTests {
    /** The search radius: the stone cube reaches this far in every direction. */
    private static final int REACH = 8;

    /** The width of every box the tests ask about. */
    private static final float WIDTH = 0.6F;

    /** The height of a standing player's box. */
    private static final float TALL = 1.8F;

    /** The height of a box that fits a one-block gap. */
    private static final float LOW = 0.6F;

    /** How far east of the feet the one-block gap is. */
    private static final int GAP_DX = 2;

    /** How far east of the feet the three-block pocket is. */
    private static final int POCKET_DX = 6;

    private FreeSpotsGameTests() {}

    static void registerAll() {
        FangGameTests.addPadded(
                SHARED, "free_spots_a_box_below_the_world_does_not_fit", FreeSpotsGameTests::belowTheWorld);
        FangGameTests.addPadded(
                SHARED, "free_spots_a_box_above_the_world_does_not_fit", FreeSpotsGameTests::aboveTheWorld);
        FangGameTests.addPadded(SHARED, "free_spots_a_box_in_the_open_fits", FreeSpotsGameTests::inTheOpen);
        FangGameTests.addPadded(
                SHARED, "free_spots_a_low_box_takes_the_one_block_gap", FreeSpotsGameTests::lowBoxTakesTheGap);
        FangGameTests.addPadded(
                SHARED, "free_spots_a_tall_box_skips_the_gap_for_the_pocket", FreeSpotsGameTests::tallBoxSkipsTheGap);
    }

    /**
     * When the box starts below the world's bottom, should {@code fits} be false.
     *
     * <p>Method under test: {@code FreeSpots#fits}.
     *
     * <p>Functional spec §14.6.
     */
    static void belowTheWorld(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = plainPlayer(helper);
        ServerLevel level = helper.getLevel();
        Vec3 stand = helper.absoluteVec(FangGameTests.STAND);
        Vec3 feet = new Vec3(stand.x, level.getMinY() - 0.5, stand.z);
        // Act
        boolean fits = FreeSpots.fits(level, player, EntityDimensions.fixed(WIDTH, TALL), feet);
        // Assert
        helper.assertFalse(fits, "a box that starts below the bottom of the world does not fit");
        helper.succeed();
    }

    /**
     * When the box ends above the world's top, should {@code fits} be false.
     *
     * <p>Method under test: {@code FreeSpots#fits}.
     *
     * <p>Functional spec §14.6.
     */
    static void aboveTheWorld(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = plainPlayer(helper);
        ServerLevel level = helper.getLevel();
        Vec3 stand = helper.absoluteVec(FangGameTests.STAND);
        // The feet stand on the bottom of the top row of blocks (getMaxY is that row's index), so a TALL box sticks out
        // over the top edge of the world, which is getMaxY() + 1.
        Vec3 feet = new Vec3(stand.x, level.getMaxY(), stand.z);
        // Act
        boolean fits = FreeSpots.fits(level, player, EntityDimensions.fixed(WIDTH, TALL), feet);
        // Assert
        helper.assertFalse(fits, "a box that ends above the top of the world does not fit");
        helper.succeed();
    }

    /**
     * When the box stands in open air inside the world, should {@code fits} be true (so the two tests above fail
     * for the bounds and not for something else).
     *
     * <p>Method under test: {@code FreeSpots#fits}.
     *
     * <p>Functional spec §14.6.
     */
    static void inTheOpen(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = plainPlayer(helper);
        ServerLevel level = helper.getLevel();
        // Act
        boolean fits = FreeSpots.fits(
                level, player, EntityDimensions.fixed(WIDTH, TALL), helper.absoluteVec(FangGameTests.STAND));
        // Assert
        helper.assertTrue(fits, "a box in open air fits");
        helper.succeed();
    }

    /**
     * When a 0.6-tall box is searched for in stone with a one-block gap and a three-block pocket, should the
     * nearest spot be the gap.
     *
     * <p>Method under test: {@code FreeSpots#nearest}.
     *
     * <p>Functional spec §14.6.
     */
    static void lowBoxTakesTheGap(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = plainPlayer(helper);
        BlockPos feet = stoneWithGapAndPocket(helper);
        // Act
        Optional<BlockPos> spot =
                FreeSpots.nearest(helper.getLevel(), player, EntityDimensions.fixed(WIDTH, LOW), feet);
        // Assert
        helper.assertValueEqual(spot, Optional.of(feet.east(GAP_DX)), "the one-block gap");
        helper.succeed();
    }

    /**
     * When a 1.8-tall box is searched for in the same stone, should the nearest spot be the pocket, past the gap that
     * is too low for it.
     *
     * <p>Method under test: {@code FreeSpots#nearest}.
     *
     * <p>Functional spec §14.6.
     */
    static void tallBoxSkipsTheGap(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = plainPlayer(helper);
        BlockPos feet = stoneWithGapAndPocket(helper);
        // Act
        Optional<BlockPos> spot =
                FreeSpots.nearest(helper.getLevel(), player, EntityDimensions.fixed(WIDTH, TALL), feet);
        // Assert
        helper.assertValueEqual(spot, Optional.of(feet.east(POCKET_DX)), "the pocket");
        helper.succeed();
    }

    /**
     * Fills a stone cube around the feet block, then a torch cell (a gap of one block: the torch has no collision and
     * no sturdy top, so nothing standable) {@link #GAP_DX} east and a torch with two air blocks over it
     * {@link #POCKET_DX} east.
     *
     * @return the absolute feet block
     */
    private static BlockPos stoneWithGapAndPocket(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos feet = helper.absolutePos(FangGameTests.FEET);
        List<BlockPos> filled = new ArrayList<>();
        for (BlockPos pos :
                BlockPos.betweenClosed(feet.offset(-REACH, -REACH, -REACH), feet.offset(REACH, REACH + 1, REACH))) {
            BlockPos fixed = pos.immutable();
            level.setBlock(fixed, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            filled.add(fixed);
        }
        GameTestSupport.whenDone(
                helper,
                () -> filled.forEach(pos -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS)));
        level.setBlock(feet.east(GAP_DX), Blocks.TORCH.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(feet.east(POCKET_DX), Blocks.TORCH.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(feet.east(POCKET_DX).above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(feet.east(POCKET_DX).above(2), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        return feet;
    }
}
