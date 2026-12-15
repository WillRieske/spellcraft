package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.morph.Shells;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.consume_effects.TeleportRandomlyConsumeEffect;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;

/** Travel takes a rider out of its shell first (Morph spec §6.16). */
final class ShellTravelGameTests {
    private ShellTravelGameTests() {}

    static void registerAll() {
        add("a_teleport_of_the_rider_releases_first", ShellTravelGameTests::aTeleportOfTheRiderReleasesFirst);
        add("the_tp_command_releases", ShellTravelGameTests::theTpCommandReleases);
        add(
                "the_teleport_command_event_handler_releases",
                ShellTravelGameTests::theTeleportCommandEventHandlerReleases);
        add("the_chorus_fruit_effect_releases", ShellTravelGameTests::theChorusFruitEffectReleases);
        add("the_chorus_fruit_event_handler_releases", ShellTravelGameTests::theChorusFruitEventHandlerReleases);
        add("the_ender_pearl_event_handler_releases", ShellTravelGameTests::theEnderPearlEventHandlerReleases);
        add(
                "a_shell_that_would_travel_stays_and_releases",
                ShellTravelGameTests::aShellThatWouldTravelStaysAndReleases);
        add("a_cancelled_teleport_keeps_the_rider_in", ShellTravelGameTests::aCancelledTeleportKeepsTheRiderIn);
        add(
                "an_enderman_shells_own_teleport_keeps_the_rider_in",
                ShellTravelGameTests::anEndermanShellsOwnTeleportKeepsTheRiderIn);
    }

    private static void add(String name, Consumer<GameTestHelper> body) {
        FangGameTests.addPadded(SHARED, "shell_travel_" + name, body);
    }

    /**
     * When a rider is teleported the way {@code /tp}, an ender pearl and a portal all end up teleporting a player
     * ({@code ServerPlayer.teleport}), should first be out of the shell, with the shell gone, and then stand at the
     * target.
     *
     * <p>Method under test: {@link Shells#onTravel}
     *
     * <p>Morph spec §6.16.
     */
    static void aTeleportOfTheRiderReleasesFirst(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        Vec3 target = target(helper);

        // Act
        rider.teleport(new TeleportTransition(
                helper.getLevel(), target, Vec3.ZERO, 0.0F, 0.0F, TeleportTransition.DO_NOTHING));

        // Assert
        helper.assertTrue(rider.getVehicle() == null, "the rider is out of the shell");
        helper.assertTrue(shell.isRemoved(), "the shell is gone");
        helper.assertTrue(rider.position().distanceTo(target) < 0.01, "the player is at the target");
        helper.succeed();
    }

    /**
     * When the rider runs the real {@code /tp} command (through the command dispatcher, with a game master's
     * permission), should be out of the shell, with the shell gone, and then stand at the target. This shows vanilla
     * posts the command's event for a riding player, which the handler tests below cannot.
     *
     * <p>Method under test: {@link Shells#onTeleport}, reached from {@code TeleportCommand}
     *
     * <p>Morph spec §6.16.
     */
    static void theTpCommandReleases(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        Vec3 target = target(helper);

        // Act: the real command, as the rider
        helper.getLevel()
                .getServer()
                .getCommands()
                .performPrefixedCommand(
                        rider.createCommandSourceStack().withPermission(LevelBasedPermissionSet.GAMEMASTER),
                        String.format(Locale.ROOT, "tp @s %f %f %f", target.x, target.y, target.z));

        // Assert
        helper.assertTrue(rider.getVehicle() == null, "the rider is out of the shell");
        helper.assertTrue(shell.isRemoved(), "the shell is gone");
        helper.assertTrue(rider.position().distanceTo(target) < 0.01, "the player is at the target");
        helper.succeed();
    }

    /**
     * When the handler is given the event {@code /tp} posts before it moves its victim, for a rider, should let the
     * rider out of the shell. (This tests the handler; {@code theTpCommandReleases} shows vanilla posts the event.)
     *
     * <p>Method under test: {@link Shells#onTeleport}
     *
     * <p>Morph spec §6.16.
     */
    static void theTeleportCommandEventHandlerReleases(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        Vec3 target = target(helper);

        // Act
        EventHooks.onEntityTeleportCommand(rider, helper.getLevel(), target.x, target.y, target.z);

        // Assert
        helper.assertTrue(rider.getVehicle() == null, "the rider is out of the shell");
        helper.assertTrue(shell.isRemoved(), "the shell is gone");
        helper.succeed();
    }

    /**
     * When the rider eats the real chorus fruit effect (a small random teleport, with solid ground under the shell so
     * the first try finds a spot), should be out of the shell, with the shell gone. The effect asks the player to
     * stop riding first (the mount rule refuses), then posts its event for the spot it found, which is the only thing
     * that sees chorus fruit ({@code ServerPlayer.teleport} is not called).
     *
     * <p>Method under test: {@link Shells#onTeleport}, reached from {@code TeleportRandomlyConsumeEffect}
     *
     * <p>Morph spec §6.16.
     */
    static void theChorusFruitEffectReleases(GameTestHelper helper) {
        // Arrange: a diameter of half a block keeps every try within a quarter block of the rider, and the stone below
        // is the first solid block the search finds, so the spot is just above the stone (no other block is near)
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        BlockPos ground = BlockPos.containing(MorphTestSupport.HANG).below(2);
        helper.setBlock(ground, Blocks.STONE);
        GameTestSupport.whenDone(helper, () -> helper.setBlock(ground, Blocks.AIR));

        // Act
        boolean teleported = new TeleportRandomlyConsumeEffect(0.5F, false)
                .apply(helper.getLevel(), new ItemStack(Items.CHORUS_FRUIT), rider);

        // Assert
        helper.assertTrue(teleported, "setup: the effect found a spot");
        helper.assertTrue(rider.getVehicle() == null, "the rider is out of the shell");
        helper.assertTrue(shell.isRemoved(), "the shell is gone");
        helper.succeed();
    }

    /**
     * When the handler is given the event chorus fruit posts for a spot it found, for a rider, should let the rider
     * out of the shell. (This tests the handler; {@code theChorusFruitEffectReleases} shows vanilla posts the event.)
     *
     * <p>Method under test: {@link Shells#onTeleport}
     *
     * <p>Morph spec §6.16.
     */
    static void theChorusFruitEventHandlerReleases(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        Vec3 target = target(helper);

        // Act
        EventHooks.onItemConsumptionTeleport(rider, new ItemStack(Items.CHORUS_FRUIT), target.x, target.y, target.z);

        // Assert
        helper.assertTrue(rider.getVehicle() == null, "the rider is out of the shell");
        helper.assertTrue(shell.isRemoved(), "the shell is gone");
        helper.succeed();
    }

    /**
     * When the handler is given the event an ender pearl posts when it lands, for a rider, should let the rider out of
     * the shell. (The pearl lands in {@code ThrownEnderpearl.java:107}, which posts this event and then calls
     * {@code player.teleport}; no pearl is thrown here.)
     *
     * <p>Method under test: {@link Shells#onTeleport}
     *
     * <p>Morph spec §6.16.
     */
    static void theEnderPearlEventHandlerReleases(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        Vec3 target = target(helper);
        ThrownEnderpearl pearl = new ThrownEnderpearl(helper.getLevel(), rider, new ItemStack(Items.ENDER_PEARL));
        BlockHitResult hit = new BlockHitResult(target, Direction.UP, BlockPos.containing(target), false);

        // Act
        EventHooks.onEnderPearlLand(rider, target.x, target.y, target.z, pearl, 5.0F, hit);

        // Assert
        helper.assertTrue(rider.getVehicle() == null, "the rider is out of the shell");
        helper.assertTrue(shell.isRemoved(), "the shell is gone");
        helper.succeed();
    }

    /**
     * When the shell itself would travel (a riding player cannot use a portal; its vehicle does), should not travel:
     * its rider is let out where it stands and the shell is gone, so the player can then go through as itself.
     *
     * <p>What this shows: the handler, once {@code Entity.teleport} runs for a shell. What it does not show: that a
     * portal gets that far. It calls {@code shell.teleport} directly, which skips {@code canUsePortal} and
     * {@code canTeleport}; for a dragon or wither shell, a heart-bound Creaking, or any shell in the End's exit before
     * the credits, the portal never calls {@code teleport} (see the limits in the task's intro). Reported to Will.
     *
     * <p>Method under test: {@link Shells#onTravel}
     *
     * <p>Morph spec §6.16.
     */
    static void aShellThatWouldTravelStaysAndReleases(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        Vec3 before = rider.position();

        // Act
        Entity moved = shell.teleport(new TeleportTransition(
                helper.getLevel(), target(helper), Vec3.ZERO, 0.0F, 0.0F, TeleportTransition.DO_NOTHING));

        // Assert
        helper.assertTrue(moved == null, "the shell did not travel");
        helper.assertTrue(shell.isRemoved(), "the shell is gone");
        helper.assertTrue(rider.getVehicle() == null, "the rider is out of the shell");
        // the release puts the player at the shell's dismount spot, up to a block from where it sat (not at the target)
        helper.assertTrue(rider.position().distanceTo(before) < 1.0, "the player stayed where it was");
        helper.succeed();
    }

    /**
     * When another handler cancels a rider's teleport, the rider should stay in the shell: nothing happened, so
     * nothing is changed back.
     *
     * <p>Method under test: {@link Shells#onTeleport}
     *
     * <p>Morph spec §6.16.
     */
    static void aCancelledTeleportKeepsTheRiderIn(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        Vec3 target = target(helper);
        Consumer<EntityTeleportEvent.TeleportCommand> refuse = event -> {
            if (rider.equals(event.getEntity())) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, EntityTeleportEvent.TeleportCommand.class, refuse);
        GameTestSupport.whenDone(helper, () -> NeoForge.EVENT_BUS.unregister(refuse));

        // Act
        EventHooks.onEntityTeleportCommand(rider, helper.getLevel(), target.x, target.y, target.z);

        // Assert
        helper.assertTrue(shell.equals(rider.getVehicle()), "the rider is still in the shell");
        helper.succeed();
    }

    /**
     * When a shell makes its own teleport (an Enderman shell hurt by fire, a fall or an arrow does, and so does a
     * shulker), should keep its rider: the event is {@code EntityTeleportEvent.EnderEntity} for the shell, and vanilla
     * would carry the rider along ({@code Entity.teleportTo(x, y, z)} moves passengers). Only a player's own teleport
     * changes it back; a shell travelling on a portal or {@code /tp} reaches {@code onTravel} instead.
     *
     * <p>Method under test: {@link Shells#onTeleport}
     *
     * <p>Morph spec §6.16.
     */
    static void anEndermanShellsOwnTeleportKeepsTheRiderIn(GameTestHelper helper) {
        // Arrange
        Enderman shell = MorphTestSupport.shell(helper, EntityTypes.ENDERMAN);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        Vec3 target = target(helper);

        // Act
        EventHooks.onEnderTeleport(shell, target.x, target.y, target.z);

        // Assert
        helper.assertTrue(shell.equals(rider.getVehicle()), "the rider is still in the shell");
        helper.assertFalse(shell.isRemoved(), "the shell is still there");
        helper.succeed();
    }

    private static Vec3 target(GameTestHelper helper) {
        return helper.absoluteVec(MorphTestSupport.HANG.add(4.0, 0.0, 0.0));
    }
}
