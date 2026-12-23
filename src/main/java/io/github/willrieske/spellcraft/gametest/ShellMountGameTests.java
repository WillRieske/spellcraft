package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.morph.Shells;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.vehicle.boat.Boat;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.Vec3;

/** What keeps a rider in its shell and what lets it out (Morph spec §6.14, §14 Dismount and mount rules). */
final class ShellMountGameTests {
    private ShellMountGameTests() {}

    /** Registers every test of this class; {@code SpellcraftGameTests} calls it once. */
    static void registerAll() {
        add(
                "sneaking_rider_stays_on_and_follows_its_shell",
                ShellMountGameTests::sneakingRiderStaysOnAndFollowsItsShell);
        add("stop_riding_is_refused", ShellMountGameTests::stopRidingIsRefused);
        add("a_rider_cannot_board_a_boat", ShellMountGameTests::aRiderCannotBoardABoat);
        add("nobody_else_can_mount_a_shell", ShellMountGameTests::nobodyElseCanMountAShell);
        add("a_shell_cannot_ride_a_boat", ShellMountGameTests::aShellCannotRideABoat);
        add("spectator_mode_lets_the_rider_out", ShellMountGameTests::spectatorModeLetsTheRiderOut);
        add("a_removed_shell_lets_its_rider_go", ShellMountGameTests::aRemovedShellLetsItsRiderGo);
        add("a_disconnected_rider_is_let_out", ShellMountGameTests::aDisconnectedRiderIsLetOut);
        add(
                "a_rider_that_starts_sleeping_stays_in_its_shell",
                ShellMountGameTests::aRiderThatStartsSleepingStaysInItsShell);
        add("release_dismounts_and_discards", ShellMountGameTests::releaseDismountsAndDiscards);
        add("release_leaves_a_player_in_no_shell_alone", ShellMountGameTests::releaseLeavesAPlayerInNoShellAlone);
        add("a_shell_with_no_rider_is_discarded", ShellMountGameTests::aShellWithNoRiderIsDiscarded);
        add("water_does_not_put_a_rider_off_a_pig_shell", ShellMountGameTests::waterDoesNotPutARiderOffAPigShell);
        add("a_plain_mount_is_untouched", ShellMountGameTests::aPlainMountIsUntouched);
        add("a_removed_rider_leaves_its_shell", ShellMountGameTests::aRemovedRiderLeavesItsShell);
    }

    /** Registers {@code body} as the padded test {@code shell_mount_<name>}, in the shared batch. */
    private static void add(String name, Consumer<GameTestHelper> body) {
        FangGameTests.addPadded(SHARED, "shell_mount_" + name, body);
    }

    /**
     * When a rider holds sneak, should stay in its shell and still be carried along when the shell moves: the sneak
     * key neither takes the rider out nor stops the rider's own ride tick.
     *
     * <p>Method under test: {@link Shells#keepsRiding}, through the Mixin on {@code Player.wantsToStopRiding}
     *
     * <p>Morph spec §6.14.
     */
    static void sneakingRiderStaysOnAndFollowsItsShell(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        Vec3 away = helper.absoluteVec(MorphTestSupport.HANG.add(2.0, 0.0, 0.0));

        // Act
        rider.setShiftKeyDown(true);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(shell.equals(rider.getVehicle()), "sneaking does not take the rider out");
                    shell.setPos(away);
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(shell.equals(rider.getVehicle()), "still in the shell after it moved");
                    helper.assertTrue(
                            Math.abs(rider.getX() - shell.getX()) < 0.01,
                            "the sneaking rider was carried along, rider x " + rider.getX() + ", shell x "
                                    + shell.getX());
                })
                .thenSucceed();
    }

    /**
     * When something calls stopRiding on a rider whose shell is alive, the rider should stay in the shell.
     *
     * <p>Method under test: {@link Shells#onMount}
     *
     * <p>Morph spec §6.14.
     */
    static void stopRidingIsRefused(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);

        // Act
        rider.stopRiding();

        // Assert
        helper.assertTrue(shell.equals(rider.getVehicle()), "the rider is still in the shell");
        helper.assertTrue(rider.equals(shell.getControllingPassenger()), "and still controls it");
        helper.succeed();
    }

    /**
     * When a rider clicks a boat, or is put on it by force, should stay in its shell and the boat should stay empty.
     *
     * <p>Method under test: {@link Shells#onMount}
     *
     * <p>Morph spec §6.14.
     */
    static void aRiderCannotBoardABoat(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        Boat boat = boat(helper);

        // Act
        rider.interactOn(boat, InteractionHand.MAIN_HAND, Vec3.ZERO);
        boolean forced = rider.startRiding(boat, true, false);

        // Assert
        helper.assertFalse(forced, "a forced mount is refused too");
        helper.assertTrue(shell.equals(rider.getVehicle()), "the rider is still in the shell");
        helper.assertTrue(boat.getPassengers().isEmpty(), "the boat is empty");
        helper.succeed();
    }

    /**
     * When a second player tries to mount a shell that has its rider, should be refused.
     *
     * <p>Method under test: {@link Shells#onMount}
     *
     * <p>Morph spec §14 (Shell: "ridden by others").
     */
    static void nobodyElseCanMountAShell(GameTestHelper helper) {
        // Arrange
        Camel shell = MorphTestSupport.shell(helper, EntityTypes.CAMEL);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        ServerPlayer other = MockPlayers.inLevel(helper, GameType.SURVIVAL);

        // Act
        boolean mounted = other.startRiding(shell, true, false);

        // Assert
        helper.assertFalse(mounted, "a camel has two seats, but a shell takes only its rider");
        helper.assertValueEqual(shell.getPassengers().size(), 1, "passengers of the shell");
        helper.assertTrue(rider.equals(shell.getFirstPassenger()), "the rider is the one passenger");
        helper.succeed();
    }

    /**
     * When a shell is put on a boat, should be refused: a shell that rode something would carry its rider onto it.
     *
     * <p>Method under test: {@link Shells#onMount}
     *
     * <p>Morph spec §6.14.
     */
    static void aShellCannotRideABoat(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        MorphTestSupport.rider(helper, shell);
        Boat boat = boat(helper);

        // Act
        boolean mounted = shell.startRiding(boat, true, false);

        // Assert
        helper.assertFalse(mounted, "the shell did not board the boat");
        helper.assertTrue(shell.getVehicle() == null, "the shell rides nothing");
        helper.succeed();
    }

    /**
     * When a rider becomes a spectator, should leave the shell (vanilla takes a spectator off its vehicle), and the
     * empty shell should be gone on its next tick.
     *
     * <p>Method under test: {@link Shells#onMount} and {@link Shells#onShellTick}
     *
     * <p>Morph spec §6.14, §17.
     */
    static void spectatorModeLetsTheRiderOut(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);

        MorphTestSupport.forget(rider); // the check would otherwise change the spectator back, with smoke

        // Act
        rider.setGameMode(GameType.SPECTATOR);

        // Assert
        helper.assertTrue(rider.getVehicle() == null, "a spectator is out of the shell");
        helper.startSequence()
                .thenExecuteAfter(2, () -> helper.assertTrue(shell.isRemoved(), "the empty shell is gone"))
                .thenSucceed();
    }

    /**
     * When a shell is removed from the level, its rider should be let go.
     *
     * <p>Method under test: {@link Shells#onMount}
     *
     * <p>Morph spec §14 (Dismount and mount rules: "removal of the shell").
     */
    static void aRemovedShellLetsItsRiderGo(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);

        // Act
        shell.discard();

        // Assert
        helper.assertTrue(rider.getVehicle() == null, "the rider rides nothing");
        helper.succeed();
    }

    /**
     * When a rider has disconnected, the dismount a logout makes should go through (the shell was already saved with
     * the player).
     *
     * <p>Method under test: {@link Shells#onMount}
     *
     * <p>Morph spec §6.16.
     */
    static void aDisconnectedRiderIsLetOut(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);

        // Act: the first two things a logout does (docs/api-notes.md §29, Dismounts that must go through)
        // (the player stays in the player list: disconnect() never removes it, as for every mock player in the suite;
        // do not add a scan of the player list to a test)
        rider.disconnect();
        rider.stopRiding();

        // Assert
        helper.assertTrue(rider.getVehicle() == null, "a disconnected rider is out of the shell");
        helper.succeed();
    }

    /**
     * When a rider starts sleeping (a bed in reach, as {@code LivingEntity.startSleeping} is called by
     * {@code ServerPlayer.startSleepInBed}), vanilla should put the rider to sleep while it is still its shell's
     * passenger: {@code startSleeping} calls {@code stopRiding()} and ignores the refusal
     * ({@code LivingEntity.java:3964-3966}).
     *
     * <p>This pins what vanilla does so a later change is noticed: Part 3 relies on it ({@code ShellLife} lies the
     * shell down in the rider's bed, Morph spec §6.17), and a rider that left its shell here would sleep alone.
     *
     * <p>Method under test: {@link Shells#onMount}, reached from {@code LivingEntity.startSleeping}
     *
     * <p>Morph spec §6.14, §6.17.
     */
    static void aRiderThatStartsSleepingStaysInItsShell(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        BlockPos foot = BlockPos.containing(MorphTestSupport.HANG).offset(2, 0, 0);
        BlockPos head = foot.north();
        helper.setBlock(foot, Blocks.BED.pick(DyeColor.RED).defaultBlockState().setValue(BedBlock.PART, BedPart.FOOT));
        helper.setBlock(head, Blocks.BED.pick(DyeColor.RED).defaultBlockState().setValue(BedBlock.PART, BedPart.HEAD));
        GameTestSupport.whenDone(helper, () -> {
            helper.setBlock(foot, Blocks.AIR);
            helper.setBlock(head, Blocks.AIR);
        });

        // Act
        boolean started = rider.startSleeping(helper.absolutePos(foot));

        // Assert
        helper.assertTrue(started, "setup: the bed takes a sleeper");
        helper.assertTrue(rider.isSleeping(), "the rider is asleep");
        helper.assertTrue(shell.equals(rider.getVehicle()), "and is still the shell's passenger");
        rider.stopSleeping();
        helper.succeed();
    }

    /**
     * When a rider is released, should be out of the shell at once and the shell should be removed.
     *
     * <p>Method under test: {@link Shells#release}
     *
     * <p>Morph spec §7.2.
     */
    static void releaseDismountsAndDiscards(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);

        // Act
        Shells.release(rider);

        // Assert
        helper.assertTrue(rider.getVehicle() == null, "the rider is out");
        helper.assertTrue(shell.isRemoved(), "the shell is gone");
        helper.succeed();
    }

    /**
     * When a player who is in no shell is released (one riding a plain pig, and one riding nothing), should be left
     * alone: the pig ride goes on and nothing is discarded.
     *
     * <p>Method under test: {@link Shells#release}
     *
     * <p>Morph spec §7.2.
     */
    static void releaseLeavesAPlayerInNoShellAlone(GameTestHelper helper) {
        // Arrange
        Pig pig = MorphTestSupport.plain(helper, EntityTypes.PIG);
        ServerPlayer onPig = MorphTestSupport.player(helper);
        MorphTestSupport.mount(helper, onPig, pig);
        ServerPlayer onFoot = MorphTestSupport.player(helper);

        // Act
        Shells.release(onPig);
        Shells.release(onFoot);

        // Assert
        helper.assertTrue(pig.equals(onPig.getVehicle()), "the player is still on the plain pig");
        helper.assertFalse(pig.isRemoved(), "the plain pig was not discarded");
        helper.assertTrue(onFoot.getVehicle() == null, "the player on foot still rides nothing");
        helper.succeed();
    }

    /**
     * When a shell has no player in it, should be discarded on its next tick, before that tick runs (the event is
     * canceled before {@code commonTick} and {@code tick}, {@code ServerLevel.java:861-866}).
     *
     * <p>Method under test: {@link Shells#onShellTick}
     *
     * <p>Morph spec §17.
     */
    static void aShellWithNoRiderIsDiscarded(GameTestHelper helper) {
        // Arrange and Act
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(shell.isRemoved(), "the empty shell is gone");
                    helper.assertValueEqual(shell.tickCount, 0, "the shell never ticked");
                })
                .thenSucceed();
    }

    /**
     * When a rider's eyes are under water in a pig shell (a kind that puts its riders off under water), should stay
     * in the shell: the mount rule refuses that dismount, so no fluid override is needed.
     *
     * <p>A cost Will can weigh: the refused dismount still sends packets. {@code ServerPlayer.removeVehicle} sends the
     * shell's effect removals and a passengers packet after {@code super.removeVehicle()} returns, canceled or not
     * ({@code ServerPlayer.java:2340-2351}), and {@code CommonHooks.onLivingBreathe} asks every tick
     * ({@code CommonHooks.java:1459-1461}). That is one passengers packet per tick per such rider under water. An
     * override of {@code canBeRiddenUnderFluidType} (row 2 of "What the sources already changed") would avoid it.
     *
     * <p>Method under test: {@link Shells#onMount}, reached from {@code CommonHooks.onLivingBreathe}
     *
     * <p>Morph spec §14 (Steering 1).
     */
    static void waterDoesNotPutARiderOffAPigShell(GameTestHelper helper) {
        // Arrange
        Pig shell = MorphTestSupport.shell(helper, EntityTypes.PIG);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        helper.assertTrue(
                shell.is(EntityTypeTags.DISMOUNTS_UNDERWATER), "setup: a pig puts its riders off under water");
        BlockPos column = BlockPos.containing(MorphTestSupport.HANG);
        for (int dy = 0; dy < 5; dy++) {
            BlockPos pos = column.above(dy);
            helper.setBlock(pos, Blocks.WATER);
            GameTestSupport.whenDone(helper, () -> helper.setBlock(pos, Blocks.AIR));
        }
        // Control: the same water, two base ticks, and a rider on a pig that is no shell is put off it
        Pig plainPig = MorphTestSupport.plain(helper, EntityTypes.PIG);
        ServerPlayer onPlain = MorphTestSupport.player(helper);
        GameTestSupport.whenDone(helper, onPlain::discard);
        MorphTestSupport.mount(helper, onPlain, plainPig);
        onPlain.baseTick();
        onPlain.baseTick();
        helper.assertTrue(onPlain.getVehicle() == null, "control: water puts a rider off a plain pig");

        // Act: a mock player's base tick runs only by hand; two fill its fluid state and ask the breathing hook
        rider.baseTick();
        rider.baseTick();

        // Assert
        helper.assertTrue(rider.isUnderWater(), "setup: the rider's eyes are in water");
        helper.assertTrue(shell.equals(rider.getVehicle()), "the rider is still in the shell");
        helper.succeed();
    }

    /**
     * When a player rides a pig that is not a shell, getting off should work as in vanilla, with the sneak key too:
     * the rider's own ride tick asks {@code Player.wantsToStopRiding}, which the sneak Mixin must leave alone for a
     * rider that is in no shell.
     *
     * <p>Method under test: {@link Shells#onMount} and {@link Shells#keepsRiding}, on a mob that is not a shell
     *
     * <p>Morph spec §14 (Dismount and mount rules).
     */
    static void aPlainMountIsUntouched(GameTestHelper helper) {
        // Arrange
        Pig pig = MorphTestSupport.plain(helper, EntityTypes.PIG);
        ServerPlayer player = MorphTestSupport.player(helper);
        MorphTestSupport.mount(helper, player, pig);
        helper.assertTrue(pig.equals(player.getVehicle()), "setup: the player sits on the plain pig");

        // Act
        player.setShiftKeyDown(true);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(
                        2,
                        () -> helper.assertTrue(
                                player.getVehicle() == null, "the sneaking player got off the plain pig"))
                .thenSucceed();
    }

    /**
     * When a rider is removed while its shell is alive (what {@code PlayerList.respawn} does to the old player first,
     * {@code PlayerList.java:404-405}), should leave the shell: the dismount that removal makes must go through, and
     * the shell must not keep a removed passenger.
     *
     * <p>Method under test: {@link Shells#onMount}, through {@code Entity.setRemoved}
     *
     * <p>Morph spec §7.5.
     */
    static void aRemovedRiderLeavesItsShell(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);

        // Act
        rider.setRemoved(Entity.RemovalReason.KILLED);

        // Assert
        helper.assertTrue(shell.isAlive(), "setup: the shell is still alive");
        helper.assertTrue(rider.getVehicle() == null, "the removed rider rides nothing");
        helper.assertTrue(shell.getPassengers().isEmpty(), "the shell has no passenger");
        helper.succeed();
    }

    private static Boat boat(GameTestHelper helper) {
        Boat boat = helper.spawn(EntityTypes.OAK_BOAT, MorphTestSupport.HANG.add(2.0, 0.0, 0.0));
        boat.setNoGravity(true);
        GameTestSupport.whenDone(helper, boat::discard);
        return boat;
    }
}
