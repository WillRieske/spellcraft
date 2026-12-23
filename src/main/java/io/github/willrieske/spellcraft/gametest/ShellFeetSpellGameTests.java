package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.evoking.MirrorImage;
import io.github.willrieske.spellcraft.evoking.MirrorImages;
import io.github.willrieske.spellcraft.trailing.TrailLayer;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * The mod's spells that start from a player's feet, for a player in a shell: Mirror's images start from the shell's
 * feet, and Trailing lays its flame from a shell that walks (Morph Part 3 spec §8).
 */
final class ShellFeetSpellGameTests {
    private ShellFeetSpellGameTests() {}

    /** Registers every test of this class; {@code SpellcraftGameTests} calls it once. */
    static void registerAll() {
        SpellcraftGameTests.add(
                SHARED,
                "shell_feet_mirror_images_start_at_the_feet",
                ShellFeetSpellGameTests::mirrorImagesStartAtTheFeet);
        SpellcraftGameTests.add(
                SHARED, "shell_feet_a_walking_shell_lays_a_flame", ShellFeetSpellGameTests::aWalkingShellLaysAFlame);
        SpellcraftGameTests.add(
                SHARED, "shell_feet_a_flying_shell_lays_no_flame", ShellFeetSpellGameTests::aFlyingShellLaysNoFlame);
    }

    /**
     * When a player in an enderman shell (eyes about two and a half blocks up) gets Mirror's images, should every
     * image start at the shell's feet, not at the rider's own position (the shell's eyes).
     *
     * <p>Method under test: {@link MirrorImages#spawn}
     *
     * <p>Functional spec §13.2.
     */
    static void mirrorImagesStartAtTheFeet(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.ENDERMAN);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        helper.assertTrue(rider.getY() > shell.getY() + 1.5, "setup: the rider sits well above the shell's feet");
        GameTestSupport.whenDone(helper, () -> MirrorImages.poofAll(rider));

        // Act
        MirrorImages.spawn(rider);

        // Assert
        List<MirrorImage> images = MirrorImages.of(helper.getLevel(), rider.getUUID());
        helper.assertFalse(images.isEmpty(), "setup: the images were made");
        for (MirrorImage image : images) {
            helper.assertTrue(
                    image.getY() <= shell.getY() + 0.01, "an image starts at the shell's feet, not at " + image.getY());
        }
        helper.succeed();
    }

    /** A rider in a cow shell with Trailing, the shell placed on the structure's floor at {@code spot}. */
    private static ServerPlayer trailingRider(GameTestHelper helper, Mob shell) {
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        rider.addEffect(TrailGameTests.trailing());
        GameTestSupport.whenDone(helper, () -> TrailGameTests.forget(helper, rider));
        return rider;
    }

    /** Puts {@code shell} at the feet of {@code spot}, standing or not as {@code grounded} says, and takes one step. */
    private static void walkTo(GameTestHelper helper, Mob shell, ServerPlayer rider, BlockPos spot, boolean grounded) {
        Vec3 feet = helper.absoluteVec(Vec3.atBottomCenterOf(spot));
        shell.setPos(feet.x, feet.y, feet.z);
        shell.setOnGround(grounded);
        TrailLayer.track(rider);
    }

    /**
     * When a player with Trailing walks in a cow shell from one spot to the next, should the flame light at the spot
     * the shell left: the rider counts as grounded when its shell is, and the flame lies at the shell's feet.
     *
     * <p>Method under test: {@link TrailLayer#track}
     *
     * <p>Functional spec §4.1; Morph Part 3 spec §8.
     */
    static void aWalkingShellLaysAFlame(GameTestHelper helper) {
        // Arrange
        TrailGameTests.floors(helper);
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.COW);
        ServerPlayer rider = trailingRider(helper, shell);
        walkTo(helper, shell, rider, TrailGameTests.A, true);
        helper.assertBlockNotPresent(TrailGameTests.trailFire(), TrailGameTests.A);

        // Act
        walkTo(helper, shell, rider, TrailGameTests.B, true);

        // Assert
        helper.assertBlockPresent(TrailGameTests.trailFire(), TrailGameTests.A);
        helper.succeed();
    }

    /**
     * When a player with Trailing moves in a shell that is not on the ground (a bat hangs in the air), should no flame
     * be laid: a kind that never touches the ground lays none.
     *
     * <p>Method under test: {@link TrailLayer#track}
     *
     * <p>Functional spec §4.1; Morph Part 3 spec §8.
     */
    static void aFlyingShellLaysNoFlame(GameTestHelper helper) {
        // Arrange
        TrailGameTests.floors(helper);
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.BAT);
        ServerPlayer rider = trailingRider(helper, shell);
        walkTo(helper, shell, rider, TrailGameTests.A, false);

        // Act
        walkTo(helper, shell, rider, TrailGameTests.B, false);

        // Assert
        helper.assertBlockNotPresent(TrailGameTests.trailFire(), TrailGameTests.A);
        helper.succeed();
    }
}
