package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.morph.MorphEntry;
import io.github.willrieske.spellcraft.morph.ShellTravel;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.consume_effects.TeleportRandomlyConsumeEffect;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;

/** Travel takes a rider out of its shell first (Morph spec §6.16). */
final class ShellTravelGameTests {
    private ShellTravelGameTests() {}

    /** Registers every test of this class; {@code SpellcraftGameTests} calls it once. */
    static void registerAll() {
        add("leaves_smoke_and_keeps_the_share", ShellTravelGameTests::leavesSmokeAndKeepsTheShare);
        add("a_teleport_of_the_rider_releases_first", ShellTravelGameTests::aTeleportOfTheRiderReleasesFirst);
        add("the_tp_command_releases", ShellTravelGameTests::theTpCommandReleases);
        add(
                "the_teleport_command_event_handler_releases",
                ShellTravelGameTests::theTeleportCommandEventHandlerReleases);
        add("the_chorus_fruit_effect_releases", ShellTravelGameTests::theChorusFruitEffectReleases);
        add(
                "a_rider_is_full_size_when_chorus_fruit_tests_the_spot",
                ShellTravelGameTests::aRiderIsFullSizeWhenChorusFruitTestsTheSpot);
        add("a_half_eaten_chorus_fruit_keeps_the_rider_in", ShellTravelGameTests::aHalfEatenChorusFruitKeepsTheRiderIn);
        add("the_chorus_fruit_event_handler_releases", ShellTravelGameTests::theChorusFruitEventHandlerReleases);
        add("the_ender_pearl_event_handler_releases", ShellTravelGameTests::theEnderPearlEventHandlerReleases);
        add(
                "a_shell_that_would_travel_stays_and_releases",
                ShellTravelGameTests::aShellThatWouldTravelStaysAndReleases);
        add("a_cancelled_teleport_keeps_the_rider_in", ShellTravelGameTests::aCancelledTeleportKeepsTheRiderIn);
        add("the_end_exit_changes_a_rider_back", ShellTravelGameTests::theEndExitChangesARiderBack);
        add(
                "the_end_exit_spares_a_rider_who_saw_the_credits",
                ShellTravelGameTests::theEndExitSparesARiderWhoSawTheCredits);
        add("away_from_the_end_exit_the_rider_stays_in", ShellTravelGameTests::awayFromTheEndExitTheRiderStaysIn);
        add(
                "a_wide_shell_beside_the_end_exit_keeps_the_rider_in",
                ShellTravelGameTests::aWideShellBesideTheEndExitKeepsTheRiderIn);
        add(
                "a_shell_that_cannot_use_a_portal_keeps_the_rider_in",
                ShellTravelGameTests::aShellThatCannotUseAPortalKeepsTheRiderIn);
        add(
                "an_enderman_shells_own_teleport_keeps_the_rider_in",
                ShellTravelGameTests::anEndermanShellsOwnTeleportKeepsTheRiderIn);
    }

    /** Registers {@code body} as the padded test {@code shell_travel_<name>}, in the shared batch. */
    private static void add(String name, Consumer<GameTestHelper> body) {
        FangGameTests.addPadded(SHARED, "shell_travel_" + name, body);
    }

    /**
     * When a rider is teleported the way {@code /tp}, an ender pearl and a portal all end up teleporting a player
     * ({@code ServerPlayer.teleport}), should first be out of the shell, with the shell gone, and then stand at the
     * target.
     *
     * <p>Method under test: {@link ShellTravel#onTravel}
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
        assertReleased(helper, rider, shell);
        helper.assertTrue(rider.position().distanceTo(target) < 0.01, "the player is at the target");
        helper.succeed();
    }

    /**
     * When the rider runs the real {@code /tp} command (through the command dispatcher, with a game master's
     * permission), should be out of the shell, with the shell gone, and then stand at the target. This shows vanilla
     * posts the command's event for a riding player, which the handler tests below cannot.
     *
     * <p>Method under test: {@link ShellTravel#onTeleport}, reached from {@code TeleportCommand}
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
        assertReleased(helper, rider, shell);
        helper.assertTrue(rider.position().distanceTo(target) < 0.01, "the player is at the target");
        helper.succeed();
    }

    /**
     * When the handler is given the event {@code /tp} posts before it moves its victim, for a rider, should let the
     * rider out of the shell. (This tests the handler; {@code theTpCommandReleases} shows vanilla posts the event.)
     *
     * <p>Method under test: {@link ShellTravel#onTeleport}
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
        assertReleased(helper, rider, shell);
        helper.succeed();
    }

    /**
     * When the rider eats the real chorus fruit effect (a small random teleport, with solid ground under the shell so
     * the first try finds a spot), should be out of the shell, with the shell gone. The effect asks the player to
     * stop riding first (the mount rule refuses), then posts its event for the spot it found, which is the only thing
     * that sees chorus fruit ({@code ServerPlayer.teleport} is not called).
     *
     * <p>Method under test: {@link ShellTravel#onTeleport}, reached from {@code TeleportRandomlyConsumeEffect}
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
        assertReleased(helper, rider, shell);
        helper.succeed();
    }

    /**
     * A chorus fruit that teleports a spot half a block away, takes two ticks to eat and is eaten in full by the
     * rider: the real way a player eats it, with the real effect.
     */
    private static ItemStack quickChorusFruit() {
        ItemStack fruit = new ItemStack(Items.CHORUS_FRUIT);
        fruit.set(
                DataComponents.CONSUMABLE,
                Consumable.builder()
                        .consumeSeconds(0.1F)
                        .onConsume(new TeleportRandomlyConsumeEffect(0.5F, false))
                        .build());
        return fruit;
    }

    /**
     * When a rider eats chorus fruit, should be out of the shell and at its full size before vanilla tests the spot it
     * lands on: that test ({@code LivingEntity.checkPositionAndTeleport}) uses the player's current box, so a rider
     * still 0.1 wide would be moved to a spot only a 0.1 box fits and then grow there. The test reads the rider when
     * the event that comes right after the spot test is posted, ahead of {@link ShellTravel#onTeleport}, which is too
     * late. The destination is random, so the test checks the order, not a particular spot: the rider must already be
     * out and full size when the event comes.
     *
     * <p>Method under test: {@link ShellTravel#onItemUseTick}
     *
     * <p>Morph spec §6.16.
     */
    static void aRiderIsFullSizeWhenChorusFruitTestsTheSpot(GameTestHelper helper) {
        // Arrange: the same ground as theChorusFruitEffectReleases, so the first try finds a spot
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        BlockPos ground = BlockPos.containing(MorphTestSupport.HANG).below(2);
        helper.setBlock(ground, Blocks.STONE);
        GameTestSupport.whenDone(helper, () -> helper.setBlock(ground, Blocks.AIR));
        float[] widthAtTheEvent = {-1.0F};
        boolean[] stillRidingAtTheEvent = {true};
        Consumer<EntityTeleportEvent.ItemConsumption> probe = event -> {
            if (rider.equals(event.getEntity())) {
                widthAtTheEvent[0] = rider.getBbWidth();
                stillRidingAtTheEvent[0] = rider.getVehicle() != null;
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, EntityTeleportEvent.ItemConsumption.class, probe);
        GameTestSupport.whenDone(helper, () -> NeoForge.EVENT_BUS.unregister(probe));
        rider.setItemInHand(InteractionHand.MAIN_HAND, quickChorusFruit());

        // Act: a mock player is never ticked by the server, so tick it by hand until it has eaten the fruit
        rider.startUsingItem(InteractionHand.MAIN_HAND);
        for (int tick = 0; tick < 6 && rider.isUsingItem(); tick++) {
            rider.doTick();
        }

        // Assert
        helper.assertFalse(rider.isUsingItem(), "setup: the rider ate the fruit");
        helper.assertTrue(widthAtTheEvent[0] >= 0.0F, "setup: the teleport event was posted");
        helper.assertFalse(stillRidingAtTheEvent[0], "the rider was out of the shell when the event came");
        helper.assertValueEqual(
                widthAtTheEvent[0],
                rider.getDimensions(rider.getPose()).width(),
                "the rider's width when the event came");
        assertReleased(helper, rider, shell);
        helper.succeed();
    }

    /**
     * When a rider has eaten only part of a chorus fruit, should still be in the shell: the release comes on the tick
     * that finishes the fruit, not when the rider starts to eat or while it chews.
     *
     * <p>Method under test: {@link ShellTravel#onItemUseTick}
     *
     * <p>Morph spec §6.16.
     */
    static void aHalfEatenChorusFruitKeepsTheRiderIn(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        ItemStack fruit = new ItemStack(Items.CHORUS_FRUIT); // vanilla's: 32 ticks to eat, we stop after one
        rider.setItemInHand(InteractionHand.MAIN_HAND, fruit);

        // Act
        rider.startUsingItem(InteractionHand.MAIN_HAND);
        rider.doTick();
        rider.doTick();

        // Assert
        helper.assertTrue(rider.isUsingItem(), "setup: the rider is still eating");
        helper.assertTrue(shell.equals(rider.getVehicle()), "the rider is still in the shell");
        rider.stopUsingItem();
        helper.succeed();
    }

    /**
     * When the handler is given the event chorus fruit posts for a spot it found, for a rider, should let the rider
     * out of the shell. (This tests the handler; {@code theChorusFruitEffectReleases} shows vanilla posts the event.)
     *
     * <p>Method under test: {@link ShellTravel#onTeleport}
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
        assertReleased(helper, rider, shell);
        helper.succeed();
    }

    /**
     * When the handler is given the event an ender pearl posts when it lands, for a rider, should let the rider out of
     * the shell. (The pearl lands in {@code ThrownEnderpearl.java:107}, which posts this event and then calls
     * {@code player.teleport}; no pearl is thrown here.)
     *
     * <p>Method under test: {@link ShellTravel#onTeleport}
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
        assertReleased(helper, rider, shell);
        helper.succeed();
    }

    /**
     * When the shell itself would travel (a riding player cannot use a portal; its vehicle does), should not travel:
     * its rider is let out (at the shell's dismount spot, near where it sat) and the shell is gone, so the player can
     * then go through as itself.
     *
     * <p>What this shows: the handler, once {@code Entity.teleport} runs for a shell. What it does not show: that a
     * portal gets that far. It calls {@code shell.teleport} directly, which skips {@code canUsePortal} and
     * {@code canTeleport}; for a dragon or wither shell, a heart-bound Creaking, or any shell in the End's exit before
     * the credits, the portal never calls {@code teleport} (see the limits in the task's intro). Reported to Will.
     *
     * <p>Method under test: {@link ShellTravel#onTravel}
     *
     * <p>Morph spec §6.16.
     */
    static void aShellThatWouldTravelStaysAndReleases(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        Vec3 before = shell.position(); // the rider lands at the shell's feet, not at its seat

        // Act
        Entity moved = shell.teleport(new TeleportTransition(
                helper.getLevel(), target(helper), Vec3.ZERO, 0.0F, 0.0F, TeleportTransition.DO_NOTHING));

        // Assert
        helper.assertTrue(moved == null, "the shell did not travel");
        assertReleased(helper, rider, shell);
        // the release puts the player at the shell's feet (not at the target)
        helper.assertTrue(rider.position().distanceTo(before) < 0.01, "the player stayed where it was");
        helper.succeed();
    }

    /**
     * When another handler cancels a rider's teleport, the rider should stay in the shell: nothing happened, so
     * nothing is changed back.
     *
     * <p>Method under test: {@link ShellTravel#onTeleport}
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
     * <p>Method under test: {@link ShellTravel#onTeleport}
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

    /**
     * When a player morphed into an iron golem, at 50 of 100 health, is teleported 20 blocks away, should change back
     * where they stood, leaving one smoke cloud there and none at the target, and arrive at the target with the same
     * share of health: 10 of 20.
     *
     * <p>Method under test: {@link ShellTravel#onTeleport}
     *
     * <p>Morph Part 3 spec §7.
     */
    static void leavesSmokeAndKeepsTheShare(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MorphTestSupport.morpher(helper);
        Mob plain = MorphTestSupport.plain(helper, EntityTypes.IRON_GOLEM);
        MorphEntry golem = MorphEntry.of(plain);
        plain.discard();
        MorphTestSupport.morphed(helper, player, golem);
        player.setHealth(player.getMaxHealth() / 2.0F);
        helper.assertValueEqual(player.getMaxHealth(), 100.0F, "setup: the golem's health");
        Vec3 from = player.position();
        Vec3 target = helper.absoluteVec(MorphTestSupport.HANG.add(20.0, 0.0, 0.0));

        // Act
        player.teleport(new TeleportTransition(
                helper.getLevel(), target, Vec3.ZERO, 0.0F, 0.0F, TeleportTransition.DO_NOTHING));

        // Assert
        helper.assertValueEqual(clouds(helper, from).size(), 1, "one smoke cloud at the place the player left");
        helper.assertTrue(clouds(helper, target).isEmpty(), "no smoke at the target");
        helper.assertTrue(player.position().distanceTo(target) < 0.01, "the player is at the target");
        helper.assertValueEqual(player.getMaxHealth(), 20.0F, "the player's own health is back");
        helper.assertValueEqual(player.getHealth(), 10.0F, "the share of health");
        helper.succeed();
    }

    /**
     * The smoke clouds (effect clouds that lay campfire smoke, as a change back leaves) within 4 blocks of {@code at}.
     */
    private static List<AreaEffectCloud> clouds(GameTestHelper helper, Vec3 at) {
        return helper.getLevel()
                .getEntitiesOfClass(
                        AreaEffectCloud.class,
                        AABB.ofSize(at, 8.0, 8.0, 8.0),
                        cloud -> ParticleTypes.CAMPFIRE_COSY_SMOKE.equals(cloud.getParticle()));
    }

    private static Vec3 target(GameTestHelper helper) {
        return helper.absoluteVec(MorphTestSupport.HANG.add(4.0, 0.0, 0.0));
    }

    /**
     * When a rider who has not seen the credits has a shell standing in an End portal block, should be changed back,
     * with the shell gone: vanilla never lets that shell through the portal, and the player must stand in the portal
     * themself for the credits. The test runs in the overworld and calls the check the End's tick handler calls.
     *
     * <p>Method under test: {@link ShellTravel#leaveAtTheEndExit}
     *
     * <p>Morph spec §6.16; Morph Part 3 spec §7.
     */
    static void theEndExitChangesARiderBack(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        BlockPos portal = BlockPos.containing(MorphTestSupport.HANG);
        helper.setBlock(portal, Blocks.END_PORTAL);
        GameTestSupport.whenDone(helper, () -> helper.setBlock(portal, Blocks.AIR));
        GameTestSupport.whenDone(
                helper,
                () -> helper.getLevel()
                        .getEntitiesOfClass(AreaEffectCloud.class, AABB.ofSize(shell.position(), 24.0, 24.0, 24.0))
                        .forEach(Entity::discard));
        helper.assertFalse(rider.seenCredits, "setup: the credits are unseen");

        // Act
        boolean left = ShellTravel.leaveAtTheEndExit(shell, rider);

        // Assert
        helper.assertTrue(left, "the rider is changed back");
        assertReleased(helper, rider, shell);
        helper.succeed();
    }

    /**
     * When a rider who has seen the credits has a shell in an End portal block, should stay in: vanilla takes the
     * shell through the portal, and the travel handlers change the rider back then.
     *
     * <p>Method under test: {@link ShellTravel#leaveAtTheEndExit}
     *
     * <p>Morph Part 3 spec §7.
     */
    static void theEndExitSparesARiderWhoSawTheCredits(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        BlockPos portal = BlockPos.containing(MorphTestSupport.HANG);
        helper.setBlock(portal, Blocks.END_PORTAL);
        GameTestSupport.whenDone(helper, () -> helper.setBlock(portal, Blocks.AIR));
        rider.seenCredits = true;

        // Act
        boolean left = ShellTravel.leaveAtTheEndExit(shell, rider);

        // Assert
        helper.assertFalse(left, "the rider stays in");
        helper.assertTrue(rider.getVehicle() != null && !shell.isRemoved(), "the shell is still there");
        helper.succeed();
    }

    /**
     * When a rider who has not seen the credits has a shell that touches no End portal block, should stay in.
     *
     * <p>Method under test: {@link ShellTravel#leaveAtTheEndExit}
     *
     * <p>Morph Part 3 spec §7.
     */
    static void awayFromTheEndExitTheRiderStaysIn(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        BlockPos beside = BlockPos.containing(MorphTestSupport.HANG).east(3);
        helper.setBlock(beside, Blocks.END_PORTAL);
        GameTestSupport.whenDone(helper, () -> helper.setBlock(beside, Blocks.AIR));

        // Act
        boolean left = ShellTravel.leaveAtTheEndExit(shell, rider);

        // Assert
        helper.assertFalse(left, "the rider stays in");
        helper.assertTrue(rider.getVehicle() != null && !shell.isRemoved(), "the shell is still there");
        helper.succeed();
    }

    /**
     * When a rider who has not seen the credits has a ravager shell whose box reaches into an End portal block that the
     * standing player's box at the shell's feet does not reach, should stay in: the player would not be in the portal.
     *
     * <p>Method under test: {@link ShellTravel#leaveAtTheEndExit}
     *
     * <p>Morph Part 3 spec §7.
     */
    static void aWideShellBesideTheEndExitKeepsTheRiderIn(GameTestHelper helper) {
        // Arrange
        Ravager shell = MorphTestSupport.shell(helper, EntityTypes.RAVAGER);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        BlockPos beside = BlockPos.containing(MorphTestSupport.HANG).east();
        helper.setBlock(beside, Blocks.END_PORTAL);
        GameTestSupport.whenDone(helper, () -> helper.setBlock(beside, Blocks.AIR));
        AABB playerBox = rider.getDimensions(Pose.STANDING).makeBoundingBox(shell.position());
        AABB portalBox = new AABB(helper.absolutePos(beside));
        helper.assertTrue(shell.getBoundingBox().intersects(portalBox), "setup: the shell's box reaches the portal");
        helper.assertFalse(playerBox.intersects(portalBox), "setup: a standing player's box does not");

        // Act
        boolean left = ShellTravel.leaveAtTheEndExit(shell, rider);

        // Assert
        helper.assertFalse(left, "the rider stays in");
        helper.assertTrue(rider.getVehicle() != null && !shell.isRemoved(), "the shell is still there");
        helper.succeed();
    }

    /**
     * When a rider who has not seen the credits has a wither shell (vanilla never lets a wither use a portal) in an End
     * portal block, should stay in.
     *
     * <p>Method under test: {@link ShellTravel#leaveAtTheEndExit}
     *
     * <p>Morph Part 3 spec §7.
     */
    static void aShellThatCannotUseAPortalKeepsTheRiderIn(GameTestHelper helper) {
        // Arrange
        WitherBoss shell = MorphTestSupport.shell(helper, EntityTypes.WITHER);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        BlockPos portal = BlockPos.containing(MorphTestSupport.HANG);
        helper.setBlock(portal, Blocks.END_PORTAL);
        GameTestSupport.whenDone(helper, () -> helper.setBlock(portal, Blocks.AIR));
        helper.assertFalse(shell.canUsePortal(false), "setup: a wither cannot use a portal");

        // Act
        boolean left = ShellTravel.leaveAtTheEndExit(shell, rider);

        // Assert
        helper.assertFalse(left, "the rider stays in");
        helper.assertTrue(rider.getVehicle() != null && !shell.isRemoved(), "the shell is still there");
        helper.succeed();
    }

    /**
     * Fails the test unless {@code rider} has been let out of {@code shell} and the shell is gone.
     *
     * @param helper the test's helper
     * @param rider the player who was in the shell
     * @param shell the shell
     */
    private static void assertReleased(GameTestHelper helper, ServerPlayer rider, Mob shell) {
        helper.assertTrue(rider.getVehicle() == null, "the rider is out of the shell");
        helper.assertTrue(shell.isRemoved(), "the shell is gone");
    }
}
