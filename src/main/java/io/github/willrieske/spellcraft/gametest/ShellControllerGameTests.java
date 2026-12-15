package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.morph.Shells;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

/** Who steers a shell (Morph spec §6.2, §14 Steering 1). */
final class ShellControllerGameTests {
    private ShellControllerGameTests() {}

    static void registerAll() {
        kind("wolf", EntityTypes.WOLF);
        kind("slime", EntityTypes.SLIME);
        kind("cod", EntityTypes.COD);
        kind("wither", EntityTypes.WITHER);
        kind("pig", EntityTypes.PIG);
        kind("horse", EntityTypes.HORSE);
        kind("strider", EntityTypes.STRIDER);
        kind("happy_ghast", EntityTypes.HAPPY_GHAST);
        kind("nautilus", EntityTypes.NAUTILUS);
        kind("camel", EntityTypes.CAMEL);
        FangGameTests.addPadded(
                SHARED, "shell_controller_brain_is_off_while_ridden", ShellControllerGameTests::brainIsOffWhileRidden);
        FangGameTests.addPadded(
                SHARED,
                "shell_controller_a_mob_that_is_no_shell_keeps_vanilla_control",
                ShellControllerGameTests::aMobThatIsNoShellKeepsVanillaControl);
        FangGameTests.addPadded(
                SHARED,
                "shell_controller_a_mob_that_is_no_shell_keeps_vanilla_control_when_vanilla_gives_one",
                ShellControllerGameTests::aMobThatIsNoShellKeepsVanillaControlWhenVanillaGivesOne);
        FangGameTests.addPadded(
                SHARED,
                "shell_controller_a_shell_with_no_rider_has_no_controller",
                ShellControllerGameTests::aShellWithNoRiderHasNoController);
        FangGameTests.addPadded(
                SHARED,
                "shell_controller_the_marker_survives_a_save_and_load",
                ShellControllerGameTests::theMarkerSurvivesASaveAndLoad);
    }

    /** Registers {@link #riderControls} for one kind of mob, under the name {@code shell_controller_rider_controls_}. */
    private static void kind(String name, EntityType<? extends Mob> type) {
        FangGameTests.addPadded(
                SHARED, "shell_controller_rider_controls_" + name, helper -> riderControls(helper, type));
    }

    /**
     * When a player rides a shell of this kind, the shell's getControllingPassenger should answer that player, although
     * the shell has no saddle, the player holds nothing and the shell has the no-AI flag (vanilla answers nobody for
     * each of those).
     *
     * <p>Method under test: {@link Shells#controller}, through the Mixin on {@code getControllingPassenger}
     *
     * <p>Morph spec §6.2.
     */
    static void riderControls(GameTestHelper helper, EntityType<? extends Mob> type) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, type);

        // Act
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);

        // Assert
        helper.assertTrue(shell.isNoAi(), "setup: the shell has the no-AI flag");
        helper.assertTrue(rider.equals(shell.getControllingPassenger()), "the rider controls the shell");
        helper.assertTrue(shell.equals(Shells.shellOf(rider)), "shellOf finds the shell");
        helper.assertTrue(rider.equals(Shells.riderOf(shell)), "riderOf finds the rider");
        helper.succeed();
    }

    /**
     * When a player rides a wolf shell that has its AI flag on, the wolf should not have an effective AI on the server:
     * a mob a player controls is client authoritative, so its goals and brain do not run.
     *
     * <p>Method under test: {@link Shells#controller}, through {@code Entity.isEffectiveAi}
     *
     * <p>Morph spec §6.2.
     */
    static void brainIsOffWhileRidden(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        shell.setNoAi(false);
        helper.assertTrue(shell.isEffectiveAi(), "setup: with no rider the wolf's AI runs");

        // Act
        MorphTestSupport.rider(helper, shell);

        // Assert
        helper.assertFalse(shell.isEffectiveAi(), "a ridden shell's AI does not run");
        helper.succeed();
    }

    /**
     * When a player sits on a wolf that is not a shell, the wolf's getControllingPassenger should answer nobody, as
     * in vanilla.
     *
     * <p>Method under test: {@link Shells#controller}
     *
     * <p>Morph spec §6.2.
     */
    static void aMobThatIsNoShellKeepsVanillaControl(GameTestHelper helper) {
        // Arrange
        Wolf wolf = helper.spawn(EntityTypes.WOLF, MorphTestSupport.HANG);
        wolf.setNoAi(true);
        wolf.setNoGravity(true);
        GameTestSupport.whenDone(helper, wolf::discard);
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);

        // Act
        MorphTestSupport.mount(helper, player, wolf);

        // Assert
        helper.assertTrue(wolf.getControllingPassenger() == null, "a plain wolf is not steered by its passenger");
        helper.assertTrue(Shells.shellOf(player) == null, "a plain wolf is no shell");
        helper.assertTrue(Shells.riderOf(wolf) == null, "a plain wolf has no rider in the shell sense");
        helper.succeed();
    }

    /**
     * When a player sits on a saddled horse that is no shell, getControllingPassenger should still answer that player:
     * the Mixin passes vanilla's answer through.
     *
     * <p>Method under test: {@link Shells#controller}
     *
     * <p>Morph spec §6.2.
     */
    static void aMobThatIsNoShellKeepsVanillaControlWhenVanillaGivesOne(GameTestHelper helper) {
        // Arrange
        Horse horse = helper.spawn(EntityTypes.HORSE, MorphTestSupport.HANG);
        horse.setNoAi(true);
        horse.setNoGravity(true);
        GameTestSupport.whenDone(helper, horse::discard);
        horse.setTamed(true); // AbstractHorse.canUseSlot (AbstractHorse.java:226): only a tame horse takes a saddle
        horse.setItemSlot(EquipmentSlot.SADDLE, new ItemStack(Items.SADDLE));
        helper.assertTrue(horse.isSaddled(), "setup: the horse is saddled");
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);

        // Act
        MorphTestSupport.mount(helper, player, horse);

        // Assert
        helper.assertTrue(player.equals(horse.getControllingPassenger()), "a saddled horse is steered by its rider");
        helper.succeed();
    }

    /**
     * When a shell has no passenger, getControllingPassenger should answer nobody.
     *
     * <p>Method under test: {@link Shells#controller}
     *
     * <p>Morph spec §6.2.
     */
    static void aShellWithNoRiderHasNoController(GameTestHelper helper) {
        // Arrange and Act
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);

        // Assert
        helper.assertTrue(Shells.isShell(shell), "setup: the wolf is a shell");
        helper.assertTrue(shell.getControllingPassenger() == null, "nobody controls an empty shell");
        helper.succeed();
    }

    /**
     * When a shell is saved and loaded again, the copy should still be a shell: the marker is saved with the mob.
     *
     * <p>Method under test: {@link Shells#isShell}
     *
     * <p>Morph spec §13 (Shell marker).
     */
    static void theMarkerSurvivesASaveAndLoad(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        Wolf plain = helper.spawn(EntityTypes.WOLF, MorphTestSupport.HANG);
        plain.setNoAi(true);
        plain.setNoGravity(true);
        GameTestSupport.whenDone(helper, plain::discard);

        // Act
        Entity copy = GameTestSupport.reloaded(helper.getLevel(), shell);

        // Assert
        helper.assertTrue(Shells.isShell(copy), "the loaded copy is a shell");
        helper.assertFalse(Shells.isShell(plain), "a wolf nobody marked is not a shell");
        helper.succeed();
    }
}
