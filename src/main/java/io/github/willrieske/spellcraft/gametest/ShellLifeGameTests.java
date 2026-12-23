package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.morph.MorphEntry;
import io.github.willrieske.spellcraft.morph.ShellLife;
import io.github.willrieske.spellcraft.morph.Shells;
import io.github.willrieske.spellcraft.spell.rules.MorphRules;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.dolphin.Dolphin;
import net.minecraft.world.entity.animal.golem.CopperGolem;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.phys.Vec3;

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
                .thenExecute(() -> air[0] = shell.getAirSupply())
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
     * <p>Morph spec §6.20.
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
        rider.setYRot(shell.getYRot() + 90.0F);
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
                    helper.assertTrue(Math.abs(shell.getYRot() - 0.0F) > 1.0F, "the golem turned");
                    helper.assertTrue(shell.isJumping(), "the golem takes the jump key");
                })
                .thenSucceed();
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
