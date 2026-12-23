package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.NIGHT;
import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.morph.MorphEntry;
import io.github.willrieske.spellcraft.morph.Morphing;
import io.github.willrieske.spellcraft.morph.ShellLife;
import io.github.willrieske.spellcraft.morph.Shells;
import io.github.willrieske.spellcraft.spell.rules.MorphRules;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.game.ClientboundMoveVehiclePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.animal.dolphin.Dolphin;
import net.minecraft.world.entity.animal.golem.CopperGolem;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingBreatheEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** A rider's breath follows its shell, a morphed player mines at full speed, an oxidized golem is not steered. */
final class ShellLifeGameTests {
    /** Vanilla's full moisture of a dolphin ({@code Dolphin.TOTAL_MOISTNESS_LEVEL}, private). */
    private static final int DOLPHIN_MOISTURE = 2400;

    /** The ticks a test waits for the air to follow. */
    private static final int WAIT = 40;

    private ShellLifeGameTests() {}

    /** Registers every test of this class; {@code SpellcraftGameTests} calls it once. */
    static void registerAll() {
        add("a_wolf_shell_runs_out_of_breath_under_water", ShellLifeGameTests::aWolfShellRunsOutOfBreathUnderWater);
        add("a_cod_shell_breathes_water_and_not_air", ShellLifeGameTests::aCodShellBreathesWaterAndNotAir);
        add("a_dolphin_shows_its_moisture", ShellLifeGameTests::aDolphinShowsItsMoisture);
        add("water_breathing_reaches_the_shell", ShellLifeGameTests::waterBreathingReachesTheShell);
        add("a_morphed_player_mines_at_full_speed", ShellLifeGameTests::aMorphedPlayerMinesAtFullSpeed);
        add("an_oxidized_golem_is_not_steered", ShellLifeGameTests::anOxidizedGolemIsNotSteered);
        add("an_unaffected_golem_is_steered", ShellLifeGameTests::anUnaffectedGolemIsSteered);
        add("a_riders_breath_is_left_to_its_shell", ShellLifeGameTests::aRidersBreathIsLeftToItsShell);
        add(
                "a_player_on_an_ordinary_mount_mines_as_vanilla",
                ShellLifeGameTests::aPlayerOnAnOrdinaryMountMinesAsVanilla);
        add("the_underwater_penalty_stays_for_a_rider", ShellLifeGameTests::theUnderwaterPenaltyStaysForARider);
        addNight("a_zombie_shell_sleeps_in_the_bed", ShellLifeGameTests::aZombieShellSleepsInTheBed);
        addNight("an_enderman_shell_reaches_the_bed", ShellLifeGameTests::anEndermanShellReachesTheBed);
        addNight("a_golem_is_too_big", ShellLifeGameTests::aGolemIsTooBig);
        addNight("a_hit_wakes_both", ShellLifeGameTests::aHitWakesBoth);
        addNight("a_fox_shell_gets_up_with_its_rider", ShellLifeGameTests::aFoxShellGetsUpWithItsRider);
        addNight("a_shell_far_from_the_bed_is_refused", ShellLifeGameTests::aShellFarFromTheBedIsRefused);
        addNight("the_shell_gets_up_with_its_rider", ShellLifeGameTests::theShellGetsUpWithItsRider);
        addNight("a_shell_saved_asleep_gets_up", ShellLifeGameTests::aShellSavedAsleepGetsUp);
        addNight("a_shell_moves_to_its_riders_bed", ShellLifeGameTests::aShellMovesToItsRidersBed);
        addNight(
                "a_shell_getting_up_leaves_the_bed_to_another_sleeper",
                ShellLifeGameTests::aShellGettingUpLeavesTheBedToAnotherSleeper);
        addNight("a_removed_shell_is_forgotten", ShellLifeGameTests::aRemovedShellIsForgotten);
        addNight("a_logout_clears_the_shell", ShellLifeGameTests::aLogoutClearsTheShell);
        addNight(
                "a_morph_that_ends_asleep_leaves_the_sleeper",
                ShellLifeGameTests::aMorphThatEndsAsleepLeavesTheSleeper);
        addNight("a_creative_riders_shell_is_hit_asleep", ShellLifeGameTests::aCreativeRidersShellIsHitAsleep);
        addNight(
                "a_sneaking_rider_with_an_item_may_place_a_block",
                ShellLifeGameTests::aSneakingRiderWithAnItemMayPlaceABlock);
        addNight(
                "a_strangers_zombie_shell_does_not_keep_a_player_awake",
                ShellLifeGameTests::aStrangersZombieShellDoesNotKeepAPlayerAwake);
    }

    /** Registers {@code body} as the padded night test {@code shell_life_<name>}: sleep needs night. */
    private static void addNight(String name, Consumer<GameTestHelper> body) {
        FangGameTests.addPadded(NIGHT, "shell_life_" + name, body);
    }

    /** Registers {@code body} as the padded test {@code shell_life_<name>}, in the shared batch. */
    private static void add(String name, Consumer<GameTestHelper> body) {
        FangGameTests.addPadded(SHARED, "shell_life_" + name, body);
    }

    /** Fills the 3x3x3 block of the test's air around {@link MorphTestSupport#HANG} with water. */
    private static void flood(GameTestHelper helper) {
        BlockPos middle = BlockPos.containing(MorphTestSupport.HANG);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    helper.setBlock(middle.offset(dx, dy, dz), Blocks.WATER);
                }
            }
        }
    }

    /**
     * When a wolf shell sits under water for 40 ticks, should show its rider the wolf's share of air (below the
     * player's full 300) and, once the wolf is out of air and drowns, hurt the rider through it by 2.
     *
     * <p>Method under test: {@link ShellLife#onRiderTick}, {@link ShellLife#onBreathe}
     *
     * <p>Morph spec §6.18.
     */
    static void aWolfShellRunsOutOfBreathUnderWater(GameTestHelper helper) {
        // Arrange
        flood(helper);
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        shell.setPos(helper.absoluteVec(MorphTestSupport.HANG));
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);

        // Act
        helper.startSequence()
                .thenIdle(WAIT)
                .thenExecute(() -> {
                    // Assert: the share
                    helper.assertTrue(
                            rider.getAirSupply() < rider.getMaxAirSupply(),
                            "the rider's air fell, got " + rider.getAirSupply());
                    helper.assertValueEqual(
                            rider.getAirSupply(),
                            MorphRules.breath(shell.getAirSupply(), shell.getMaxAirSupply(), rider.getMaxAirSupply()),
                            "the rider's air is the shell's share");
                    // Act: the wolf is down to its last breath
                    shell.setAirSupply(-19);
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    // Assert: the drowning reached the rider
                    helper.assertTrue(rider.getHealth() <= 18.0F, "the rider is hurt, health " + rider.getHealth());
                    helper.assertValueEqual(rider.getHealth(), 18.0F, "the rider took the drowning's 2");
                })
                .thenSucceed();
    }

    /**
     * When a cod shell is under water for 40 ticks, should show its rider full air, and when it is on land for 40
     * ticks, should show less.
     *
     * <p>Method under test: {@link ShellLife#onRiderTick}
     *
     * <p>Morph spec §6.18.
     */
    static void aCodShellBreathesWaterAndNotAir(GameTestHelper helper) {
        // Arrange
        flood(helper);
        Mob wet = MorphTestSupport.shell(helper, EntityTypes.COD);
        wet.setPos(helper.absoluteVec(MorphTestSupport.HANG));
        ServerPlayer wetRider = MorphTestSupport.rider(helper, wet);
        Mob dry = MorphTestSupport.shell(helper, EntityTypes.COD);
        dry.setPos(helper.absoluteVec(MorphTestSupport.HANG.add(0.0, 4.0, 0.0)));
        ServerPlayer dryRider = MorphTestSupport.rider(helper, dry);
        // The dry rider is lifted out of the water by its shell; the mount placed it at HANG, so move it back up.
        dryRider.setPos(dry.position());

        // Act
        helper.startSequence()
                .thenIdle(WAIT)
                .thenExecute(() -> {
                    // Assert
                    helper.assertValueEqual(wetRider.getAirSupply(), 300, "the cod in water shows full air");
                    helper.assertTrue(
                            dryRider.getAirSupply() < 300,
                            "the cod on land shows less, got " + dryRider.getAirSupply());
                })
                .thenSucceed();
    }

    /**
     * When a dolphin shell on land has moisture 1200 of 2400, should show its rider half the player's air (150) with
     * its AI off, and the breath of whatever its moisture is while its AI runs (and dries it).
     *
     * <p>Method under test: {@link ShellLife#onRiderTick}
     *
     * <p>Morph spec §6.18.
     */
    static void aDolphinShowsItsMoisture(GameTestHelper helper) {
        // Arrange
        Dolphin still = MorphTestSupport.shell(helper, EntityTypes.DOLPHIN);
        still.setMoisntessLevel(1200);
        ServerPlayer stillRider = MorphTestSupport.rider(helper, still);
        Dolphin awake = MorphTestSupport.awake(helper, EntityTypes.DOLPHIN);
        awake.setPos(helper.absoluteVec(MorphTestSupport.HANG.add(0.0, 4.0, 0.0)));
        Shells.mark(awake);
        awake.setMoisntessLevel(1200);
        ServerPlayer awakeRider = MorphTestSupport.rider(helper, awake);
        awakeRider.setPos(awake.position());

        // Act
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    // Assert
                    helper.assertValueEqual(stillRider.getAirSupply(), 150, "the still dolphin shows half the air");
                    int expected = MorphRules.breath(awake.getMoistnessLevel(), DOLPHIN_MOISTURE, 300);
                    helper.assertTrue(
                            Math.abs(awakeRider.getAirSupply() - expected) <= 1,
                            "the awake dolphin shows its moisture " + expected + ", got " + awakeRider.getAirSupply());
                    helper.assertTrue(awakeRider.getAirSupply() < 300, "and it is below full");
                })
                .thenSucceed();
    }

    /**
     * When the rider has water breathing and the shell is a wolf under water, should keep the shell's and so the
     * rider's air where it was (the effect reaches the shell, which then does not drown).
     *
     * <p>Method under test: {@link ShellLife#onRiderTick} with {@code ShellEffects}
     *
     * <p>Morph spec §6.18, §6.19.
     */
    static void waterBreathingReachesTheShell(GameTestHelper helper) {
        // Arrange
        flood(helper);
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        shell.setPos(helper.absoluteVec(MorphTestSupport.HANG));
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);

        // Act
        rider.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 2000, 0));

        // Assert: the copy lands in the first tick, after the shell's first breath, so the air is counted from then on
        int[] air = new int[1];
        helper.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    air[0] = shell.getAirSupply();
                    // A shell at full air at this read would also pass if the water or the effect did nothing.
                    helper.assertTrue(shell.isUnderWater(), "setup: the shell is under water");
                    helper.assertTrue(
                            air[0] < shell.getMaxAirSupply(), "setup: the shell has already breathed under water");
                })
                .thenIdle(WAIT)
                .thenExecute(() -> {
                    helper.assertTrue(air[0] >= 298, "setup: the shell lost at most a breath, got " + air[0]);
                    helper.assertValueEqual(shell.getAirSupply(), air[0], "the shell's air did not fall");
                    helper.assertValueEqual(rider.getAirSupply(), air[0], "the rider's air is the shell's");
                })
                .thenSucceed();
    }

    /**
     * When a player morphed into a wolf (so riding, never on the ground) is asked how fast it breaks stone, should
     * answer what a player on the ground gets.
     *
     * <p>Method under test: {@link ShellLife#onBreakSpeed}
     *
     * <p>Morph spec §6.8.
     */
    static void aMorphedPlayerMinesAtFullSpeed(GameTestHelper helper) {
        // Arrange
        ServerPlayer morpher = MorphTestSupport.morpher(helper);
        MorphTestSupport.morphed(helper, morpher, new MorphEntry(EntityTypes.WOLF, new CompoundTag()));
        ServerPlayer walker = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        GameTestSupport.whenDone(helper, walker::discard);
        walker.setOnGround(true);

        // Act
        float riding = morpher.getDestroySpeed(Blocks.STONE.defaultBlockState(), null);
        float walking = walker.getDestroySpeed(Blocks.STONE.defaultBlockState(), null);

        // Assert
        helper.assertTrue(
                Math.abs(riding - walking) < 1.0e-4, "the morphed player mines at " + riding + ", not " + walking);
        helper.succeed();
    }

    /**
     * When the rider of a fully oxidized copper golem shell looks 90 degrees away and holds forward and jump for ten
     * ticks, should leave the golem where it stood, facing as it did, not jumping, and falling (nothing is under it).
     *
     * <p>Method under test: {@link Shells#riddenInput}, {@link Shells#turnToRider}, {@link Shells#isSolid}
     *
     * <p>Morph spec §14 (Special kinds).
     */
    static void anOxidizedGolemIsNotSteered(GameTestHelper helper) {
        // Arrange
        CopperGolem shell = golem(helper, WeatheringCopper.WeatherState.OXIDIZED);
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        Vec3 start = shell.position();
        float yaw = shell.getYRot();
        rider.setYRot(yaw + 90.0F);
        BoundVexTestSupport.everyTick(helper, () -> {
            rider.zza = 1.0F;
            rider.setJumping(true);
        });

        // Act
        helper.startSequence()
                .thenIdle(10)
                .thenExecute(() -> {
                    // Assert
                    helper.assertTrue(Shells.isSolid(shell), "setup: the golem counts as solid");
                    helper.assertTrue(
                            Math.abs(shell.getX() - start.x) < 1.0e-3 && Math.abs(shell.getZ() - start.z) < 1.0e-3,
                            "the golem did not walk, moved by "
                                    + shell.position().subtract(start));
                    helper.assertValueEqual(shell.getYRot(), yaw, "the golem did not turn");
                    helper.assertFalse(shell.isJumping(), "the golem does not jump");
                    helper.assertTrue(shell.getY() < start.y - 0.1, "the golem falls, y " + shell.getY());
                })
                .thenSucceed();
    }

    /**
     * Control for {@link #anOxidizedGolemIsNotSteered}: when the rider of an unaffected copper golem shell does the
     * same, should walk, turn and jump.
     *
     * <p>Method under test: {@link Shells#riddenInput}, {@link Shells#turnToRider}, {@link Shells#isSolid}
     *
     * <p>Morph spec §14 (Special kinds).
     */
    static void anUnaffectedGolemIsSteered(GameTestHelper helper) {
        // Arrange
        CopperGolem shell = golem(helper, WeatheringCopper.WeatherState.UNAFFECTED);
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        Vec3 start = shell.position();
        float yaw = shell.getYRot(); // not assumed to be 0: the turn is measured from where the golem started
        rider.setYRot(yaw + 90.0F);
        BoundVexTestSupport.everyTick(helper, () -> {
            rider.zza = 1.0F;
            rider.setJumping(true);
        });

        // Act
        helper.startSequence()
                .thenIdle(10)
                .thenExecute(() -> {
                    // Assert
                    helper.assertFalse(Shells.isSolid(shell), "setup: the golem is not solid");
                    helper.assertTrue(
                            Math.abs(shell.getX() - start.x) + Math.abs(shell.getZ() - start.z) > 0.05,
                            "the golem walked, moved by " + shell.position().subtract(start));
                    helper.assertTrue(Math.abs(shell.getYRot() - yaw) > 1.0F, "the golem turned");
                    helper.assertTrue(shell.isJumping(), "the golem takes the jump key");
                })
                .thenSucceed();
    }

    /**
     * When the breath of a rider is worked out (an event with the player unable to breathe, as under water, and a
     * refill of 4), should be changed to "can breathe" and a refill of 0, and the same event for a player in no shell
     * be left as it was. Without {@code onBreathe} the rider's air would fall and refill inside a tick before
     * {@code breathe} wrote the shell's share over it, which no reading after the tick can see; the event itself can.
     *
     * <p>Method under test: {@link ShellLife#onBreathe}
     *
     * <p>Morph spec §6.18.
     */
    static void aRidersBreathIsLeftToItsShell(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        ServerPlayer walker = MorphTestSupport.player(helper);
        GameTestSupport.whenDone(helper, walker::discard);
        LivingBreatheEvent riders = new LivingBreatheEvent(rider, false, 1, 4);
        LivingBreatheEvent walkers = new LivingBreatheEvent(walker, false, 1, 4);

        // Act
        NeoForge.EVENT_BUS.post(riders);
        NeoForge.EVENT_BUS.post(walkers);

        // Assert
        helper.assertTrue(riders.canBreathe(), "the rider is told it can breathe");
        helper.assertValueEqual(riders.getRefillAirAmount(), 0, "the rider refills nothing");
        helper.assertFalse(walkers.canBreathe(), "a player in no shell is left as it was");
        helper.assertValueEqual(walkers.getRefillAirAmount(), 4, "and refills as it was");
        helper.succeed();
    }

    /**
     * When a player on an ordinary mount (a pig, no shell) is asked how fast it breaks stone, should answer a fifth of
     * what a player on the ground gets: vanilla's rule for a passenger, which only a shell's rider is freed from.
     *
     * <p>Method under test: {@link ShellLife#onBreakSpeed}
     *
     * <p>Morph spec §6.8.
     */
    static void aPlayerOnAnOrdinaryMountMinesAsVanilla(GameTestHelper helper) {
        // Arrange
        Pig pig = MorphTestSupport.plain(helper, EntityTypes.PIG);
        ServerPlayer rider = MorphTestSupport.player(helper);
        GameTestSupport.whenDone(helper, rider::discard);
        helper.assertTrue(rider.startRiding(pig, true, false), "setup: the player mounts the pig");
        ServerPlayer walker = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        GameTestSupport.whenDone(helper, walker::discard);
        walker.setOnGround(true);

        // Act
        float riding = rider.getDestroySpeed(Blocks.STONE.defaultBlockState(), null);
        float walking = walker.getDestroySpeed(Blocks.STONE.defaultBlockState(), null);

        // Assert
        helper.assertTrue(
                Math.abs(riding - walking / 5.0F) < 1.0e-4,
                "the passenger mines at " + riding + ", a fifth of " + walking);
        helper.succeed();
    }

    /**
     * When the mining speed of a rider arrives at the handler already cut to a fifth for being under water and a fifth
     * for being a passenger (0.04 for a speed of 1), should leave the fifth for the water: the handler gives back 0.2,
     * not the 1 it started from. The same event for a player in no shell is left at 0.04. (A mock rider's tiny box is
     * never found in water by vanilla's fluid check, so the test posts the event the vanilla code would.)
     *
     * <p>Method under test: {@link ShellLife#onBreakSpeed}
     *
     * <p>Morph spec §6.8.
     */
    static void theUnderwaterPenaltyStaysForARider(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        ServerPlayer walker = MorphTestSupport.player(helper);
        GameTestSupport.whenDone(helper, walker::discard);
        PlayerEvent.BreakSpeed riders =
                new PlayerEvent.BreakSpeed(rider, Blocks.STONE.defaultBlockState(), 0.04F, null);
        PlayerEvent.BreakSpeed walkers =
                new PlayerEvent.BreakSpeed(walker, Blocks.STONE.defaultBlockState(), 0.04F, null);

        // Act
        NeoForge.EVENT_BUS.post(riders);
        NeoForge.EVENT_BUS.post(walkers);

        // Assert
        helper.assertTrue(
                Math.abs(riders.getNewSpeed() - 0.2F) < 1.0e-6,
                "the rider's speed is 0.2, got " + riders.getNewSpeed());
        helper.assertTrue(
                Math.abs(walkers.getNewSpeed() - 0.04F) < 1.0e-6,
                "a player in no shell is left at 0.04, got " + walkers.getNewSpeed());
        helper.succeed();
    }

    /**
     * A bed {@code east} blocks east of {@link MorphTestSupport#HANG} (its foot), with its head to the north, removed
     * when the test ends.
     *
     * @return the head, relative to the test's structure
     */
    private static BlockPos bed(GameTestHelper helper, int east) {
        BlockPos foot = BlockPos.containing(MorphTestSupport.HANG).offset(east, 0, 0);
        BlockPos head = foot.north();
        helper.setBlock(foot, Blocks.BED.pick(DyeColor.RED).defaultBlockState().setValue(BedBlock.PART, BedPart.FOOT));
        helper.setBlock(head, Blocks.BED.pick(DyeColor.RED).defaultBlockState().setValue(BedBlock.PART, BedPart.HEAD));
        GameTestSupport.whenDone(helper, () -> {
            helper.setBlock(foot, Blocks.AIR);
            helper.setBlock(head, Blocks.AIR);
        });
        return head;
    }

    /** A click on {@code at} (relative) by {@code player}, as the server's game mode passes it to the block. */
    private static BlockHitResult clickOn(GameTestHelper helper, BlockPos at) {
        BlockPos absolute = helper.absolutePos(at);
        return new BlockHitResult(Vec3.atCenterOf(absolute), Direction.UP, absolute, false);
    }

    /** Fails unless {@code shell} lies in the bed at {@code head} (absolute) and its rider sleeps. */
    private static void assertBothSleep(GameTestHelper helper, Mob shell, ServerPlayer rider, BlockPos head) {
        helper.assertTrue(rider.isSleeping(), "the rider sleeps");
        helper.assertTrue(shell.getSleepingPos().isPresent(), "the shell has a bed");
        helper.assertValueEqual(shell.getPose(), Pose.SLEEPING, "the shell lies down");
        double away = shell.position().distanceTo(Vec3.atBottomCenterOf(head));
        helper.assertTrue(away <= 1.3, "the shell lies within a block of the bed's head, not " + away + " away");
    }

    /**
     * When the rider of a zombie shell goes to sleep in a bed (started with {@code startSleeping}, before any Mixin
     * is involved), should lie the shell down in that bed within two ticks, and both should still sleep 20 ticks
     * later. This proves Morph Part 3 spec §14 item 2.
     *
     * <p>Method under test: {@link ShellLife#onRiderTick}
     *
     * <p>Morph spec §6.17.
     */
    static void aZombieShellSleepsInTheBed(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.ZOMBIE);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        BlockPos head = helper.absolutePos(bed(helper, 2));

        // Act
        helper.assertTrue(rider.startSleeping(head), "setup: the bed takes a sleeper");

        // Assert
        helper.startSequence()
                .thenIdle(2)
                .thenExecute(() -> assertBothSleep(helper, shell, rider, head))
                .thenIdle(20)
                .thenExecute(() -> assertBothSleep(helper, shell, rider, head))
                .thenSucceed();
    }

    /**
     * When the rider of an enderman shell (eyes over two blocks up) clicks a bed two blocks away, should be put to
     * sleep and not told it is too far: vanilla measures from the shell's feet. The shell lies down too.
     *
     * <p>Method under test: {@link ShellLife#reachesBed}, through the Mixin on {@code ServerPlayer}; {@code
     * ShellRestMixin}
     *
     * <p>Morph spec §6.17.
     */
    static void anEndermanShellReachesTheBed(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.ENDERMAN);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        BlockPos head = bed(helper, 2);

        helper.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    GameTestSupport.drainActionBar(rider);

                    // Act
                    helper.getBlockState(head).useWithoutItem(helper.getLevel(), rider, clickOn(helper, head));

                    // Assert
                    List<Component> told = GameTestSupport.drainActionBar(rider);
                    helper.assertTrue(
                            told.stream()
                                    .noneMatch(message -> message.getContents() instanceof TranslatableContents contents
                                            && contents.getKey().startsWith("block.minecraft.bed.")),
                            "the rider is told no problem with the bed, got " + told);
                    helper.assertTrue(rider.isSleeping(), "the rider sleeps");
                })
                .thenIdle(3)
                .thenExecute(() -> assertBothSleep(helper, shell, rider, helper.absolutePos(head)))
                .thenSucceed();
    }

    /**
     * When the rider of an iron golem shell (wider than a block) right-clicks a bed, should have the click canceled
     * and be told "too big".
     *
     * <p>Method under test: {@link ShellLife#onUseBed}
     *
     * <p>Morph spec §6.17.
     */
    static void aGolemIsTooBig(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.IRON_GOLEM);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        BlockPos head = bed(helper, 2);
        GameTestSupport.drainActionBar(rider);
        PlayerInteractEvent.RightClickBlock click = new PlayerInteractEvent.RightClickBlock(
                rider, InteractionHand.MAIN_HAND, helper.absolutePos(head), clickOn(helper, head));

        // Act
        NeoForge.EVENT_BUS.post(click);

        // Assert
        helper.assertTrue(click.isCanceled(), "the click is canceled");
        List<Component> told = GameTestSupport.drainActionBar(rider);
        helper.assertTrue(
                told.size() == 1
                        && told.getFirst().getContents() instanceof TranslatableContents contents
                        && contents.getKey().equals("message.spellcraft.morph.too_big"),
                "the rider is told it is too big, got " + told);
        helper.succeed();
    }

    /**
     * When a sleeping shell is hit, should wake its rider (the hit is passed on) and itself, and the rider's client
     * should be sent where the shell stands ({@code ClientboundMoveVehiclePacket}).
     *
     * <p>Method under test: {@link ShellLife#onRiderTick}
     *
     * <p>Morph spec §6.17.
     */
    static void aHitWakesBoth(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.ZOMBIE);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        BlockPos head = helper.absolutePos(bed(helper, 2));
        helper.assertTrue(rider.startSleeping(head), "setup: the bed takes a sleeper");

        helper.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    helper.assertTrue(shell.getSleepingPos().isPresent(), "setup: the shell lies down");
                    GameTestSupport.drainOutbound(rider);

                    // Act
                    shell.hurtServer(
                            helper.getLevel(), helper.getLevel().damageSources().generic(), 1.0F);
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    // Assert
                    helper.assertFalse(rider.isSleeping(), "the rider is awake");
                    helper.assertFalse(shell.getSleepingPos().isPresent(), "the shell is up");
                    helper.assertTrue(
                            GameTestSupport.drainOutbound(rider).stream()
                                    .anyMatch(ClientboundMoveVehiclePacket.class::isInstance),
                            "the rider's client was told where the shell stands");
                })
                .thenSucceed();
    }

    /**
     * When the rider of a fox shell wakes (a fox answers {@code isSleeping} from a flag of its own that a bed never
     * sets), should have the shell up and standing within three ticks.
     *
     * <p>Method under test: {@link ShellLife#onRiderTick}
     *
     * <p>Morph spec §6.17.
     */
    static void aFoxShellGetsUpWithItsRider(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.FOX);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        BlockPos head = helper.absolutePos(bed(helper, 2));
        helper.assertTrue(rider.startSleeping(head), "setup: the bed takes a sleeper");

        helper.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    helper.assertTrue(shell.getSleepingPos().isPresent(), "setup: the fox lies down");

                    // Act
                    rider.stopSleepInBed(true, true);
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    // Assert
                    helper.assertFalse(shell.getSleepingPos().isPresent(), "the fox is out of the bed");
                    helper.assertTrue(!Pose.SLEEPING.equals(shell.getPose()), "the fox stands");
                })
                .thenSucceed();
    }

    /**
     * When the rider of a pig shell (not a monster) clicks a bed four blocks away, should be told it is too far and
     * sleep nowhere.
     *
     * <p>Method under test: {@link ShellLife#reachesBed}, through the Mixin on {@code ServerPlayer}
     *
     * <p>Morph spec §6.17.
     */
    static void aShellFarFromTheBedIsRefused(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.PIG);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        BlockPos head = bed(helper, 4);

        helper.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    GameTestSupport.drainActionBar(rider);

                    // Act
                    helper.getBlockState(head).useWithoutItem(helper.getLevel(), rider, clickOn(helper, head));

                    // Assert
                    List<Component> told = GameTestSupport.drainActionBar(rider);
                    helper.assertTrue(
                            told.size() == 1
                                    && told.getFirst().getContents() instanceof TranslatableContents contents
                                    && contents.getKey().equals("block.minecraft.bed.too_far_away"),
                            "the rider is told the bed is too far, got " + told);
                    helper.assertFalse(rider.isSleeping(), "the rider does not sleep");
                })
                .thenIdle(3)
                .thenExecute(
                        () -> helper.assertFalse(shell.getSleepingPos().isPresent(), "the shell does not lie down"))
                .thenSucceed();
    }

    /**
     * When both sleep and the rider is woken the way a player wakes ({@code stopSleepInBed(true, true)}), should have
     * the shell standing within two ticks and its box clear of the bed.
     *
     * <p>Method under test: {@link ShellLife#onRiderTick}
     *
     * <p>Morph spec §6.17.
     */
    static void theShellGetsUpWithItsRider(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.ZOMBIE);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        BlockPos headRelative = bed(helper, 2);
        BlockPos head = helper.absolutePos(headRelative);
        helper.assertTrue(rider.startSleeping(head), "setup: the bed takes a sleeper");

        helper.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    assertBothSleep(helper, shell, rider, head);

                    // Act
                    rider.stopSleepInBed(true, true);
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    // Assert
                    helper.assertFalse(shell.getSleepingPos().isPresent(), "the shell is up");
                    helper.assertTrue(!Pose.SLEEPING.equals(shell.getPose()), "the shell stands");
                    // The bed's own shape, not its whole block: a bed with no floor beside it (as here) lets a shell
                    // stand on top of it, which is what vanilla does for anyone.
                    helper.assertTrue(
                            helper
                                    .getLevel()
                                    .getBlockState(head)
                                    .getCollisionShape(helper.getLevel(), head)
                                    .toAabbs()
                                    .stream()
                                    .noneMatch(box -> box.move(head).intersects(shell.getBoundingBox())),
                            "the shell's box is clear of the bed, shell at " + shell.getBoundingBox());
                })
                .thenSucceed();
    }

    /**
     * When a shell is asleep and its rider is awake (as a login leaves them: the player is saved awake, the shell
     * asleep), should have the shell up within two ticks.
     *
     * <p>Method under test: {@link ShellLife#onRiderTick}
     *
     * <p>Morph spec §6.17.
     */
    static void aShellSavedAsleepGetsUp(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.ZOMBIE);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        BlockPos head = helper.absolutePos(bed(helper, 2));
        helper.assertTrue(shell.startSleeping(head), "setup: the shell lies down");
        helper.assertFalse(rider.isSleeping(), "setup: the rider is awake");

        // Act
        helper.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    // Assert
                    helper.assertFalse(shell.getSleepingPos().isPresent(), "the shell is up");
                    helper.assertTrue(!Pose.SLEEPING.equals(shell.getPose()), "the shell stands");
                })
                .thenSucceed();
    }

    /**
     * When the rider gets up from one bed and sleeps in another within a tick (the shell lies in the first), should
     * have the shell up from the first bed, which is free again, and lying in the rider's bed within three ticks.
     *
     * <p>Method under test: {@link ShellLife#onRiderTick}
     *
     * <p>Morph spec §6.17.
     */
    static void aShellMovesToItsRidersBed(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.ZOMBIE);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        BlockPos first = helper.absolutePos(bed(helper, 2));
        BlockPos second = helper.absolutePos(bed(helper, -1));
        helper.assertTrue(rider.startSleeping(first), "setup: the first bed takes a sleeper");

        helper.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    assertBothSleep(helper, shell, rider, first);

                    // Act
                    rider.stopSleepInBed(true, true);
                    helper.assertTrue(rider.startSleeping(second), "setup: the second bed takes a sleeper");
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    // Assert
                    assertBothSleep(helper, shell, rider, second);
                    helper.assertValueEqual(shell.getSleepingPos(), Optional.of(second), "the shell's bed");
                    helper.assertFalse(
                            helper.getLevel().getBlockState(first).getValue(BedBlock.OCCUPIED),
                            "the first bed is free again");
                    helper.assertTrue(
                            helper.getLevel().getBlockState(second).getValue(BedBlock.OCCUPIED),
                            "the second bed is taken");
                })
                .thenSucceed();
    }

    /**
     * When a shell asleep in a bed (saved so, with its rider awake) gets up while another mob sleeps in the same bed,
     * should leave that bed marked as occupied: vanilla's {@code stopSleeping} frees it whatever the state.
     *
     * <p>Method under test: {@link ShellLife#onRiderTick}
     *
     * <p>Morph Part 3 spec D10.
     */
    static void aShellGettingUpLeavesTheBedToAnotherSleeper(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.ZOMBIE);
        MorphTestSupport.rider(helper, shell);
        Pig other = MorphTestSupport.plain(helper, EntityTypes.PIG);
        BlockPos head = helper.absolutePos(bed(helper, 2));
        helper.assertTrue(other.startSleeping(head), "setup: the pig lies in the bed");
        helper.assertTrue(shell.startSleeping(head), "setup: the shell lies in the same bed");

        // Act
        helper.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    // Assert
                    helper.assertFalse(shell.getSleepingPos().isPresent(), "the shell is up");
                    helper.assertTrue(other.getSleepingPos().isPresent(), "the pig still sleeps");
                    helper.assertTrue(
                            helper.getLevel().getBlockState(head).getValue(BedBlock.OCCUPIED),
                            "the bed is still taken");
                })
                .thenSucceed();
    }

    /**
     * When a shell that lies in its rider's bed is removed (here by hand), should no longer be remembered as lying: the
     * set of shells put to bed does not keep the id of a body that is gone.
     *
     * <p>Method under test: {@link ShellLife#onShellLeaves}
     *
     * <p>Morph spec §6.17.
     */
    static void aRemovedShellIsForgotten(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.ZOMBIE);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        BlockPos head = helper.absolutePos(bed(helper, 2));
        helper.assertTrue(rider.startSleeping(head), "setup: the bed takes a sleeper");

        helper.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    helper.assertTrue(ShellLife.isLying(shell), "setup: the shell was put to bed");
                    MorphTestSupport.forget(rider);

                    // Act
                    shell.discard();

                    // Assert
                    helper.assertFalse(ShellLife.isLying(shell), "the removed shell is forgotten");
                })
                .thenSucceed();
    }

    /**
     * When the rider of a shell that lies in a bed logs out, should the shell no longer be remembered as lying.
     *
     * <p>Method under test: {@link ShellLife#onLogout}
     *
     * <p>Morph Part 3 spec §8 (Sleep).
     */
    static void aLogoutClearsTheShell(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.ZOMBIE);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        BlockPos head = helper.absolutePos(bed(helper, 2));
        helper.assertTrue(rider.startSleeping(head), "setup: the bed takes a sleeper");

        helper.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    helper.assertTrue(ShellLife.isLying(shell), "setup: the shell was put to bed");

                    // Act
                    NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(rider));

                    // Assert
                    helper.assertFalse(ShellLife.isLying(shell), "the shell is no longer remembered as lying");
                })
                .thenSucceed();
    }

    /**
     * When a morph ends (the player changes back) while the player sleeps in a bed with the shell beside it in that
     * bed, should leave the player asleep where it lay, in no shell, with its bed still taken, and the removed shell
     * not remembered as lying.
     *
     * <p>Method under test: {@link ShellLife#onShellLeaves}, through {@code Morphing.changeBack}
     *
     * <p>Morph spec §6.17; Morph Part 3 spec §7.
     */
    static void aMorphThatEndsAsleepLeavesTheSleeper(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MorphTestSupport.morpher(helper);
        Mob plain = MorphTestSupport.plain(helper, EntityTypes.ZOMBIE);
        MorphEntry zombie = MorphEntry.of(plain);
        plain.discard();
        Mob shell = MorphTestSupport.morphed(helper, player, zombie);
        shell.setNoGravity(true);
        BlockPos head = helper.absolutePos(bed(helper, 2));
        helper.assertTrue(player.startSleeping(head), "setup: the bed takes a sleeper");

        helper.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    assertBothSleep(helper, shell, player, head);

                    // Act
                    Morphing.changeBack(player);
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    // Assert
                    helper.assertTrue(shell.isRemoved(), "the shell is gone");
                    helper.assertFalse(ShellLife.isLying(shell), "the removed shell is forgotten");
                    helper.assertTrue(Shells.shellOf(player) == null, "the player is in no shell");
                    helper.assertTrue(player.isSleeping(), "the player still sleeps");
                    double away = player.position().distanceTo(Vec3.atBottomCenterOf(head));
                    helper.assertTrue(away <= 1.3, "the player still lies within a block of the bed, not " + away);
                    helper.assertTrue(
                            helper.getLevel().getBlockState(head).getValue(BedBlock.OCCUPIED),
                            "the bed is still taken by the player");
                    player.stopSleepInBed(true, true);
                })
                .thenSucceed();
    }

    /**
     * When the shell of a creative rider who sleeps in a bed is hit, should nothing change: the rider refuses the hit
     * (a creative player takes none), so the hit is refused for the shell too, and both still sleep.
     *
     * <p>Method under test: {@link ShellLife#onRiderTick}, with {@code Shells.onShellHurt}
     *
     * <p>Morph spec §6.17.
     */
    static void aCreativeRidersShellIsHitAsleep(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.ZOMBIE);
        ServerPlayer rider = MockPlayers.inLevel(helper, GameType.CREATIVE);
        GameTestSupport.whenDone(helper, rider::discard);
        MorphTestSupport.mount(helper, rider, shell);
        BlockPos head = helper.absolutePos(bed(helper, 2));
        helper.assertTrue(rider.startSleeping(head), "setup: the bed takes a sleeper");

        helper.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    assertBothSleep(helper, shell, rider, head);

                    // Act
                    shell.hurtServer(
                            helper.getLevel(), helper.getLevel().damageSources().generic(), 1.0F);
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    // Assert
                    assertBothSleep(helper, shell, rider, head);
                    helper.assertValueEqual(rider.getHealth(), 20.0F, "the creative rider is unhurt");
                })
                .thenSucceed();
    }

    /**
     * When a sneaking rider of an iron golem shell (wider than a block) with a block in its hand clicks a bed, should
     * not have the click canceled and not be told it is too big: vanilla places the block then and never uses the bed.
     * The same click with empty hands is canceled.
     *
     * <p>Method under test: {@link ShellLife#onUseBed}
     *
     * <p>Morph spec §6.17.
     */
    static void aSneakingRiderWithAnItemMayPlaceABlock(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.IRON_GOLEM);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        BlockPos head = bed(helper, 2);
        rider.setShiftKeyDown(true);
        GameTestSupport.hold(rider, new ItemStack(Items.STONE));
        GameTestSupport.drainActionBar(rider);
        PlayerInteractEvent.RightClickBlock withBlock = new PlayerInteractEvent.RightClickBlock(
                rider, InteractionHand.MAIN_HAND, helper.absolutePos(head), clickOn(helper, head));

        // Act
        NeoForge.EVENT_BUS.post(withBlock);

        // Assert
        helper.assertFalse(withBlock.isCanceled(), "the click is not canceled");
        helper.assertTrue(GameTestSupport.drainActionBar(rider).isEmpty(), "the rider is told nothing");

        // Arrange
        GameTestSupport.hold(rider, ItemStack.EMPTY);
        PlayerInteractEvent.RightClickBlock empty = new PlayerInteractEvent.RightClickBlock(
                rider, InteractionHand.MAIN_HAND, helper.absolutePos(head), clickOn(helper, head));

        // Act
        NeoForge.EVENT_BUS.post(empty);

        // Assert
        helper.assertTrue(empty.isCanceled(), "with empty hands the click is canceled");
        helper.succeed();
    }

    /**
     * When another player (no shell) clicks a bed with a zombie shell within eight blocks, should go to sleep: a
     * shell is not a monster that keeps players awake.
     *
     * <p>Method under test: {@code ShellRestMixin} on {@code Monster.isPreventingPlayerRest}
     *
     * <p>Morph Part 3 spec D10.
     */
    static void aStrangersZombieShellDoesNotKeepAPlayerAwake(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.ZOMBIE);
        ServerPlayer owner = MorphTestSupport.rider(helper, shell);
        ServerPlayer stranger = MorphTestSupport.player(helper);
        GameTestSupport.whenDone(helper, stranger::discard);
        BlockPos head = bed(helper, 2);
        helper.assertFalse(owner.isSleeping(), "setup: the shell's own rider is awake");

        // Act
        helper.getBlockState(head).useWithoutItem(helper.getLevel(), stranger, clickOn(helper, head));

        // Assert
        helper.assertTrue(stranger.isSleeping(), "the stranger sleeps");
        stranger.stopSleepInBed(true, true);
        helper.succeed();
    }

    /** A copper golem shell of {@code weather} at {@link MorphTestSupport#HANG}, with gravity on. */
    private static CopperGolem golem(GameTestHelper helper, WeatheringCopper.WeatherState weather) {
        CopperGolem shell = MorphTestSupport.shell(helper, EntityTypes.COPPER_GOLEM);
        shell.setWeatherState(weather);
        shell.setNoGravity(false);
        shell.setPos(helper.absoluteVec(MorphTestSupport.HANG));
        return shell;
    }
}
