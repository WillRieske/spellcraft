package io.github.willrieske.spellcraft.gametest;

import io.github.willrieske.spellcraft.morph.MorphAttachments;
import io.github.willrieske.spellcraft.spell.rules.MorphMotion;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Keys, styles, speeds, a floor and names for the movement GameTests. The cleared air around a test ends about 14 blocks
 * from {@code HANG}: a phantom or a dragon flies that far in 20 ticks, into the next test. Stop it or put it back before.
 */
final class ShellMotionTestSupport {
    /** Ticks after which an eased shell is at full speed (it has 63 of 64 parts). */
    static final int UP_TO_SPEED = 6;

    /** How far a measured speed may be off, as a share. */
    static final double SPEED_ERROR = 0.1;

    private static final double TICKS_PER_SECOND = 20.0;

    private ShellMotionTestSupport() {}

    /**
     * Holds keys for the rest of the test. The rider's own tick clears its input, so they are set every tick.
     *
     * @param helper the test's helper
     * @param rider a server-simulated rider
     * @param strafe left is positive
     * @param forward forward is positive
     * @param jump whether jump is held
     * @param sneak whether sneak is held
     */
    static void hold(
            GameTestHelper helper, ServerPlayer rider, float strafe, float forward, boolean jump, boolean sneak) {
        BoundVexTestSupport.everyTick(helper, () -> {
            rider.xxa = strafe;
            rider.zza = forward;
            rider.setJumping(jump);
            rider.setShiftKeyDown(sneak);
        });
    }

    /**
     * Gives one shell a flying style. The common holder is shared by all tests, so a test never changes that.
     *
     * @param shell the shell
     * @param style the style
     */
    static void style(Mob shell, MorphMotion.Style style) {
        shell.getData(MorphAttachments.SHELL_MOTION).style = style;
    }

    /**
     * A stone floor whose top is at {@code HANG}'s height. It is wide enough for a camel, which is the widest shell.
     *
     * @param helper the test's helper
     * @param length how far south it reaches: the floor runs from z -2 to {@code length}, and from x -2 to 4
     */
    static void floor(GameTestHelper helper, int length) {
        int y = (int) MorphTestSupport.HANG.y - 1;
        for (int x = -2; x <= 4; x++) {
            for (int z = -2; z <= length; z++) {
                helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
            }
        }
    }

    /**
     * A glass tank full of water around {@code HANG}: 7 wide, 6 deep, {@code length} long to the south, open at the top.
     *
     * @param helper the test's helper
     * @param length how many blocks of water lie south of the shell
     */
    static void pool(GameTestHelper helper, int length) {
        int y = (int) MorphTestSupport.HANG.y;
        for (int x = -3; x <= 5; x++) {
            for (int dy = -4; dy <= 2; dy++) {
                for (int z = -3; z <= length + 2; z++) {
                    boolean wall = x == -3 || x == 5 || dy == -4 || z == -3 || z == length + 2;
                    helper.setBlock(new BlockPos(x, y + dy, z), wall ? Blocks.GLASS : Blocks.WATER);
                }
            }
        }
    }

    /**
     * The registry name of a vanilla type without its namespace, for the name of a test. It reads the registry, so call
     * it only for a type that is registered when the tests are (a vanilla type, never a type of this mod).
     *
     * @param type the entity type
     * @return its path, such as {@code cod}
     */
    static String kindName(EntityType<?> type) {
        return EntityType.getKey(type).getPath();
    }

    /**
     * Fails the test unless {@code entity} went {@code perSecond} blocks a second between two ticks next to each other.
     *
     * @param helper the test's helper
     * @param entity what moved
     * @param before where it was a tick ago
     * @param direction the way it should go
     * @param perSecond the expected speed
     */
    static void assertSpeed(GameTestHelper helper, Entity entity, Vec3 before, Vec3 direction, double perSecond) {
        Vec3 step = entity.position().subtract(before).scale(TICKS_PER_SECOND);
        helper.assertTrue(
                step.distanceTo(direction.scale(perSecond)) < perSecond * SPEED_ERROR,
                "goes " + perSecond + " blocks a second along " + direction + ", got " + step);
    }
}
