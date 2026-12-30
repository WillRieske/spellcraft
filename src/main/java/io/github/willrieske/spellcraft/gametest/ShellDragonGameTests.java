package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.morph.DragonFlight;
import io.github.willrieske.spellcraft.morph.MorphEntry;
import io.github.willrieske.spellcraft.morph.Shells;
import io.github.willrieske.spellcraft.spell.rules.MorphMotion.Style;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageSources;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.DragonFlightHistory;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** The ender dragon as a shell: flying it, its parts, and hitting it (Morph spec §14, Special kinds). */
final class ShellDragonGameTests {
    /** The ticks a flight test flies for: short, so the 16-block-wide dragon stays near its test's cleared air. */
    private static final int FLY_TICKS = 5;

    /**
     * The least distance a dragon must cover in {@link #FLY_TICKS} to count as flown. It flies 0.7 blocks a tick, so
     * two of its ticks are enough: the test does not depend on how many of the five ticks the dragon got.
     */
    private static final double FLOWN = 1.0;

    /** How far a position may be off and still count as the expected one. */
    private static final double NEAR = 0.01;

    private ShellDragonGameTests() {}

    /** Registers every dragon test; {@code SpellcraftGameTests} calls it once. */
    static void registerAll() {
        add("flies_where_its_rider_looks", ShellDragonGameTests::fliesWhereItsRiderLooks);
        add("climbs_when_its_rider_looks_up", ShellDragonGameTests::climbsWhenItsRiderLooksUp);
        add("stays_level_in_the_first_style", ShellDragonGameTests::staysLevelInTheFirstStyle);
        add("strafes_level", ShellDragonGameTests::strafesLevel);
        add("flies_at_one_speed_in_any_direction", ShellDragonGameTests::fliesAtOneSpeedInAnyDirection);
        add("hangs_still_without_input", ShellDragonGameTests::hangsStillWithoutInput);
        parts("south", 0.0F, 0.0, -1.0);
        parts("west", 90.0F, -1.0, 0.0);
        add(
                "the_server_places_the_parts_of_a_real_riders_dragon",
                ShellDragonGameTests::theServerPlacesThePartsOfARealRidersDragon);
        add("records_its_flight_so_it_is_drawn_turned", ShellDragonGameTests::recordsItsFlightSoItIsDrawnTurned);
        add(
                "spawn_builds_a_dragon_shell_that_does_nothing_on_its_own",
                ShellDragonGameTests::spawnBuildsADragonShellThatDoesNothingOnItsOwn);
        add(
                "a_players_hit_on_the_head_reaches_the_rider_in_full",
                ShellDragonGameTests::aPlayersHitOnTheHeadReachesTheRiderInFull);
        add(
                "a_players_hit_on_the_body_reaches_the_rider_quartered",
                ShellDragonGameTests::aPlayersHitOnTheBodyReachesTheRiderQuartered);
        add("a_mobs_hit_never_reaches_the_rider", ShellDragonGameTests::aMobsHitNeverReachesTheRider);
        add("an_explosion_reaches_the_rider", ShellDragonGameTests::anExplosionReachesTheRider);
        add(
                "a_cleared_no_ai_flag_is_set_again_on_the_next_tick",
                ShellDragonGameTests::aClearedNoAiFlagIsSetAgainOnTheNextTick);
        add(
                "a_cleared_no_gravity_flag_is_set_again_on_the_next_tick",
                ShellDragonGameTests::aClearedNoGravityFlagIsSetAgainOnTheNextTick);
        add(
                "kill_removes_a_dragon_shell_and_kills_its_rider",
                ShellDragonGameTests::killRemovesADragonShellAndKillsItsRider);
    }

    /** Registers {@code body} as the padded test {@code shell_dragon_<name>}, in the shared batch. */
    private static void add(String name, Consumer<GameTestHelper> body) {
        FangGameTests.addPadded(SHARED, "shell_dragon_" + name, body);
    }

    /**
     * Registers {@link #itsPartsFollowIt} for one direction of flight, as {@code its_parts_follow_it_flying_<name>}:
     * the rider's yaw, and the sine and cosine of the yaw that gives the dragon (the rider's plus 180).
     */
    private static void parts(String name, float riderYaw, double sin, double cos) {
        add("its_parts_follow_it_flying_" + name, helper -> itsPartsFollowIt(helper, riderYaw, sin, cos));
    }

    /** A dragon shell at the hang spot: marked, no AI, no gravity, discarded when the test ends. */
    private static EnderDragon dragon(GameTestHelper helper) {
        return MorphTestSupport.shell(helper, EntityTypes.ENDER_DRAGON);
    }

    /** Fails the test unless {@code part} sits at ({@code x}, {@code y}, {@code z}) from its dragon's position. */
    private static void assertOffset(
            GameTestHelper helper,
            EnderDragon dragon,
            EnderDragonPart part,
            String name,
            double x,
            double y,
            double z) {
        Vec3 offset = part.position().subtract(dragon.position());
        helper.assertTrue(
                offset.distanceTo(new Vec3(x, y, z)) < NEAR,
                "the " + name + " sits at (" + x + ", " + y + ", " + z + ") from the dragon, got " + offset);
    }

    /**
     * When the rider of a dragon shell looks level to the south and holds forward, the dragon should fly south, neither
     * sideways nor up nor down (it has no gravity), with its head leading: its yaw is its rider's plus 180.
     *
     * <p>Method under test: {@link DragonFlight#onTick}
     *
     * <p>Morph spec §14 (Special kinds).
     */
    static void fliesWhereItsRiderLooks(GameTestHelper helper) {
        // Arrange
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = MorphTestSupport.simRider(helper, dragon);
        Vec3 start = dragon.position();
        rider.setYRot(0.0F);
        rider.setXRot(0.0F);

        // Act
        BoundVexTestSupport.everyTick(helper, () -> rider.zza = 1.0F);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(FLY_TICKS, () -> {
                    Vec3 moved = dragon.position().subtract(start);
                    helper.assertTrue(moved.z > FLOWN, "the dragon flew south, got " + moved.z);
                    helper.assertTrue(Math.abs(moved.x) < NEAR, "and not sideways, got " + moved.x);
                    helper.assertTrue(Math.abs(moved.y) < NEAR, "and neither up nor down, got " + moved.y);
                    helper.assertTrue(
                            Math.abs(Mth.wrapDegrees(dragon.getYRot() - 180.0F)) < 1.0F,
                            "its head leads: its yaw is its rider's plus 180, got " + dragon.getYRot());
                })
                .thenSucceed();
    }

    /**
     * When the rider of a dragon shell in the style Look looks 45 degrees up and holds forward, the dragon should climb
     * as well as fly south: it flies along its rider's line of sight. A few ticks later its head part should sit higher than the one
     * block below the dragon it has in level flight: vanilla tilts a climbing dragon, and the tilt comes from the
     * flight history the handler records.
     *
     * <p>Method under test: {@link DragonFlight#onTick}
     *
     * <p>Morph spec §14 (Special kinds).
     */
    static void climbsWhenItsRiderLooksUp(GameTestHelper helper) {
        // Arrange
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = MorphTestSupport.simRider(helper, dragon);
        ShellMotionTestSupport.style(dragon, Style.LOOK);
        Vec3 start = dragon.position();
        rider.setYRot(0.0F);
        rider.setXRot(-45.0F);

        // Act
        BoundVexTestSupport.everyTick(helper, () -> rider.zza = 1.0F);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(FLY_TICKS, () -> {
                    Vec3 moved = dragon.position().subtract(start);
                    helper.assertTrue(moved.y > 0.5, "the dragon climbed, got " + moved.y);
                    helper.assertTrue(moved.z > 0.5, "and flew south, got " + moved.z);
                })
                .thenExecuteAfter(4, () -> {
                    double headY = dragon.head.getY() - dragon.getY();
                    helper.assertTrue(headY > -0.9, "the head rises with the climb, above its level -1, got " + headY);
                })
                .thenSucceed();
    }

    /**
     * When the rider of a dragon shell looks south and holds strafe left, the dragon should fly east (a player's left
     * when it looks south) and neither south nor up.
     *
     * <p>Method under test: {@link DragonFlight#onTick}
     *
     * <p>Morph spec §14 (Special kinds).
     */
    static void strafesLevel(GameTestHelper helper) {
        // Arrange
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = MorphTestSupport.simRider(helper, dragon);
        Vec3 start = dragon.position();
        rider.setYRot(0.0F);
        rider.setXRot(-45.0F);

        // Act
        BoundVexTestSupport.everyTick(helper, () -> rider.xxa = 1.0F);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(FLY_TICKS, () -> {
                    Vec3 moved = dragon.position().subtract(start);
                    helper.assertTrue(moved.x > FLOWN, "the dragon flew east, got " + moved.x);
                    helper.assertTrue(Math.abs(moved.z) < NEAR, "and not south, got " + moved.z);
                    helper.assertTrue(
                            Math.abs(moved.y) < NEAR, "and level, although its rider looks up, got " + moved.y);
                })
                .thenSucceed();
    }

    /**
     * When the rider of a dragon shell holds forward and strafe together, the dragon should cover in one tick its
     * movement-speed attribute in blocks, not 1.4 times that: the two inputs together count as one full input. This
     * also bounds the speed from above, which the other flight tests do not.
     *
     * <p>Method under test: {@link DragonFlight#onTick}
     *
     * <p>Morph spec §14 (Special kinds).
     */
    static void fliesAtOneSpeedInAnyDirection(GameTestHelper helper) {
        // Arrange
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = MorphTestSupport.simRider(helper, dragon);
        double speed = dragon.getAttributeValue(Attributes.MOVEMENT_SPEED);
        Vec3[] before = new Vec3[1];
        rider.setYRot(0.0F);
        rider.setXRot(0.0F);

        // Act
        BoundVexTestSupport.everyTick(helper, () -> {
            rider.zza = 1.0F;
            rider.xxa = 1.0F;
        });

        // Assert: the distance between two ticks next to each other
        helper.startSequence()
                .thenExecuteAfter(ShellMotionTestSupport.UP_TO_SPEED, () -> before[0] = dragon.position())
                .thenExecuteAfter(1, () -> {
                    double step = dragon.position().distanceTo(before[0]);
                    helper.assertTrue(
                            Math.abs(step - speed) < 0.05, "one tick's flight is the speed " + speed + ", got " + step);
                })
                .thenSucceed();
    }

    /**
     * When the rider of a dragon shell in the first style looks 45 degrees up and holds forward, should the dragon keep
     * its height.
     *
     * <p>Method under test: {@link DragonFlight#onTick}
     *
     * <p>Morph Movement spec §2.4.
     */
    static void staysLevelInTheFirstStyle(GameTestHelper helper) {
        // Arrange
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = MorphTestSupport.simRider(helper, dragon);
        double height = dragon.getY();
        rider.setXRot(-45.0F);

        // Act
        BoundVexTestSupport.everyTick(helper, () -> rider.zza = 1.0F);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(
                        FLY_TICKS,
                        () -> helper.assertTrue(
                                Math.abs(dragon.getY() - height) < NEAR, "the height stays, got " + dragon.getY()))
                .thenSucceed();
    }

    /**
     * When the rider of a dragon shell holds no key for ten ticks, the dragon should stay exactly where it is: it does
     * not drift and does not fall.
     *
     * <p>Method under test: {@link DragonFlight#onTick}
     *
     * <p>Morph spec §14 (Special kinds).
     */
    static void hangsStillWithoutInput(GameTestHelper helper) {
        // Arrange
        EnderDragon dragon = dragon(helper);
        MorphTestSupport.simRider(helper, dragon);
        Vec3 start = dragon.position();

        // Act: the rider holds no key, so there is nothing to do but wait

        // Assert
        helper.startSequence()
                .thenExecuteAfter(10, () -> {
                    double moved = dragon.position().distanceTo(start);
                    helper.assertTrue(moved < NEAR, "the dragon stayed put, moved " + moved);
                })
                .thenSucceed();
    }

    /**
     * When a dragon shell flies level in this direction, each of its eight parts should sit where vanilla puts it for
     * a dragon of that yaw: head and neck ahead (one block low, because a new dragon's hovering phase counts as
     * sitting), the body just ahead of the middle, the three tail parts behind and the wings to the sides. The expected
     * offsets are vanilla's, from docs/api-notes.md §29 (Ender dragon), for the sine and cosine of the dragon's yaw.
     * Two directions, so that neither the sine terms nor the cosine terms are zero in both.
     *
     * <p>Method under test: {@link DragonFlight#onTick}
     *
     * <p>Morph spec §14 (Special kinds: "a tick handler positions its parts from the steered body").
     */
    static void itsPartsFollowIt(GameTestHelper helper, float riderYaw, double sin, double cos) {
        // Arrange
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = MorphTestSupport.simRider(helper, dragon);
        rider.setYRot(riderYaw);
        rider.setXRot(0.0F);

        // Act
        BoundVexTestSupport.everyTick(helper, () -> rider.zza = 1.0F);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(FLY_TICKS, () -> {
                    EnderDragonPart[] parts = dragon.getSubEntities();
                    helper.assertTrue(parts[0].equals(dragon.head), "setup: the first part is the head");
                    assertOffset(helper, dragon, parts[0], "head", 6.5 * sin, -1.0, -6.5 * cos);
                    assertOffset(helper, dragon, parts[1], "neck", 5.5 * sin, -1.0, -5.5 * cos);
                    assertOffset(helper, dragon, parts[2], "body", 0.5 * sin, 0.0, -0.5 * cos);
                    assertOffset(helper, dragon, parts[3], "first tail part", -3.5 * sin, 1.5, 3.5 * cos);
                    assertOffset(helper, dragon, parts[4], "second tail part", -5.5 * sin, 1.5, 5.5 * cos);
                    assertOffset(helper, dragon, parts[5], "third tail part", -7.5 * sin, 1.5, 7.5 * cos);
                    assertOffset(helper, dragon, parts[6], "first wing", 4.5 * cos, 2.0, 4.5 * sin);
                    assertOffset(helper, dragon, parts[7], "second wing", -4.5 * cos, 2.0, -4.5 * sin);
                })
                .thenSucceed();
    }

    /**
     * When a real (client authoritative) player rides a dragon shell and holds forward, the server should not move the
     * dragon; and when the dragon is then moved the way the server applies that player's vehicle-move packet, its
     * head should follow on the next ticks: hits land where the client flew the dragon.
     *
     * <p>Method under test: {@link DragonFlight#onTick}
     *
     * <p>Morph spec §14 (Special kinds).
     */
    static void theServerPlacesThePartsOfARealRidersDragon(GameTestHelper helper) {
        // Arrange
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = MorphTestSupport.rider(helper, dragon);
        Vec3 start = dragon.position();
        rider.setYRot(0.0F);
        BoundVexTestSupport.everyTick(helper, () -> rider.zza = 1.0F);

        helper.startSequence()
                .thenExecuteAfter(FLY_TICKS, () -> {
                    // Assert: the server leaves the moving to the rider's client
                    double moved = dragon.position().distanceTo(start);
                    helper.assertTrue(moved < NEAR, "the server did not move a real rider's dragon, moved " + moved);
                    helper.assertTrue(
                            dragon.getDeltaMovement().equals(Vec3.ZERO),
                            "and gave it no velocity (the server's too-fast check for vehicle moves reads it)");

                    // Act: what handleMoveVehicle does with the client's packet. The shell is moved, never the rider.
                    dragon.setPos(start.add(0.0, 0.0, 3.0));
                })
                // Assert
                .thenExecuteAfter(2, () -> assertOffset(helper, dragon, dragon.head, "head", 0.0, -1.0, 6.5))
                .thenSucceed();
    }

    /**
     * When the rider of a dragon shell looks west (yaw 90), the dragon should turn to yaw 270 and its flight history
     * should hold that yaw and its height, in its newest sample and in an old one: the client draws the dragon's
     * facing from that history, and vanilla does not record it for a dragon with the no-AI flag. The old sample shows
     * that the first record was made after the turn; recorded before it, the history would hold the yaw the dragon
     * was built with, and the tail would swing around after every morph.
     *
     * <p>Method under test: {@link DragonFlight#onTick}
     *
     * <p>Morph spec §14 (Special kinds).
     */
    static void recordsItsFlightSoItIsDrawnTurned(GameTestHelper helper) {
        // Arrange
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = MorphTestSupport.simRider(helper, dragon);

        // Act
        rider.setYRot(90.0F);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    DragonFlightHistory.Sample newest = dragon.flightHistory.get(0);
                    helper.assertTrue(
                            Math.abs(Mth.wrapDegrees(dragon.getYRot() - 270.0F)) < 1.0F,
                            "the dragon turned to its rider's yaw plus 180, got " + dragon.getYRot());
                    helper.assertTrue(
                            Math.abs(Mth.wrapDegrees(newest.yRot() - dragon.getYRot())) < 1.0F,
                            "the flight history holds that yaw, got " + newest.yRot());
                    helper.assertTrue(
                            Math.abs(newest.y() - dragon.getY()) < NEAR, "and the dragon's height, got " + newest.y());
                    float oldYaw = dragon.flightHistory.get(16).yRot();
                    helper.assertTrue(
                            Math.abs(Mth.wrapDegrees(oldYaw - dragon.getYRot())) < 1.0F,
                            "the first record filled the history with the turned yaw, got " + oldYaw);
                })
                .thenSucceed();
    }

    /**
     * When a dragon shell is built by MorphTestSupport.spawn for a real (client authoritative) player, it should have
     * the no-AI flag and the no-gravity flag, its rider should control it, and it should stay where it was built: its
     * phases never run.
     *
     * <p>Method under test: {@link Shells#apply}, through {@link MorphTestSupport#spawn}
     *
     * <p>Morph spec §14 (Special kinds: "its shell gets the no-AI flag").
     */
    static void spawnBuildsADragonShellThatDoesNothingOnItsOwn(GameTestHelper helper) {
        // Arrange
        ServerPlayer rider = MorphTestSupport.player(helper);

        // Act
        Mob shell = MorphTestSupport.spawn(
                helper.getLevel(), new MorphEntry(EntityTypes.ENDER_DRAGON, new CompoundTag()), rider);
        if (shell == null) {
            throw helper.assertionException("setup: the dragon shell was built");
        }
        MorphTestSupport.adopt(rider, shell);
        GameTestSupport.whenDone(helper, shell::discard);
        GameTestSupport.whenDone(helper, rider::discard);
        Vec3 start = shell.position();

        // Assert
        helper.assertTrue(shell.isNoAi(), "a dragon shell has the no-AI flag, so its phases never run");
        helper.assertTrue(
                shell.isNoGravity(), "and the no-gravity flag, so a server that forbids flight lets it hover");
        helper.assertTrue(rider.equals(shell.getControllingPassenger()), "its rider controls it all the same");
        helper.startSequence()
                .thenExecuteAfter(20, () -> {
                    double moved = shell.position().distanceTo(start);
                    helper.assertTrue(moved < NEAR, "it did not fly off by itself, moved " + moved);
                })
                .thenSucceed();
    }

    /**
     * When another player hits the head of a dragon shell for eight, the rider should lose eight health and the dragon
     * none: a dragon takes a hit on its head in full.
     *
     * <p>Method under test: {@link Shells#onShellHurt}, reached from {@code EnderDragon.hurt}
     *
     * <p>Morph spec §6.15, §14 (Special kinds).
     */
    static void aPlayersHitOnTheHeadReachesTheRiderInFull(GameTestHelper helper) {
        // Arrange
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = MorphTestSupport.rider(helper, dragon);
        ServerPlayer attacker = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        GameTestSupport.whenDone(helper, attacker::discard);
        float dragonHealth = dragon.getHealth();
        DamageSource source = helper.getLevel().damageSources().playerAttack(attacker);

        // Act
        boolean hurt = dragon.head.hurtServer(helper.getLevel(), source, 8.0F);

        // Assert
        helper.assertTrue(hurt, "the hit on the head counts");
        helper.assertValueEqual(rider.getHealth(), 12.0F, "the rider's health after a hit of 8 on the head");
        helper.assertValueEqual(dragon.getHealth(), dragonHealth, "the dragon's health");
        helper.succeed();
    }

    /**
     * When another player hits the body of a dragon shell for eight, the rider should lose three health: a dragon
     * quarters a hit that is not on its head or neck and adds at most one (8 / 4 + 1), before the hit is passed on.
     *
     * <p>Method under test: {@link Shells#onShellHurt}, reached from {@code EnderDragon.hurt}
     *
     * <p>Morph spec §14 (Health and damage: "passes the kind's own immunities first").
     */
    static void aPlayersHitOnTheBodyReachesTheRiderQuartered(GameTestHelper helper) {
        // Arrange
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = MorphTestSupport.rider(helper, dragon);
        ServerPlayer attacker = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        GameTestSupport.whenDone(helper, attacker::discard);

        // Act
        dragon.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(attacker), 8.0F);

        // Assert
        helper.assertValueEqual(rider.getHealth(), 17.0F, "the rider's health after a hit of 8 on the body");
        helper.succeed();
    }

    /**
     * When a mob hits the head of a dragon shell, and when the dragon takes generic damage, the rider should lose no
     * health: a dragon only takes damage from players and explosions, and that immunity of the kind comes first. The
     * refused hits land first, on a rider that has not been hurt, because a rider that was just hurt drops a second
     * hit of the same size by its own cooldown, whatever the dragon does. A player's hit afterwards proves the handler
     * is live, so the test cannot pass by the handler doing nothing.
     *
     * <p>Method under test: vanilla's {@code EnderDragon.hurt}, which keeps a refused hit from {@link
     * Shells#onShellHurt}
     *
     * <p>Morph spec §14 (Health and damage: "passes the kind's own immunities first").
     */
    static void aMobsHitNeverReachesTheRider(GameTestHelper helper) {
        // Arrange
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = MorphTestSupport.rider(helper, dragon);
        ServerPlayer attacker = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        GameTestSupport.whenDone(helper, attacker::discard);
        Husk husk = MorphTestSupport.plain(helper, EntityTypes.HUSK);
        DamageSources sources = helper.getLevel().damageSources();

        // Act
        dragon.head.hurtServer(helper.getLevel(), sources.mobAttack(husk), 8.0F);
        dragon.hurtServer(helper.getLevel(), sources.generic(), 8.0F);
        float afterRefused = rider.getHealth();
        dragon.head.hurtServer(helper.getLevel(), sources.playerAttack(attacker), 8.0F);

        // Assert
        helper.assertValueEqual(afterRefused, 20.0F, "the rider's health after a mob's hit and generic damage");
        helper.assertValueEqual(rider.getHealth(), 12.0F, "control: a player's hit still reaches the rider");
        helper.succeed();
    }

    /**
     * When an explosion hits the head of a dragon shell, the rider should lose health: explosions are the one kind of
     * damage, besides a player's, that a dragon takes. (How much depends on the difficulty, and on Peaceful nothing
     * would be lost; the GameTest world is on Normal, so the test only asks for a loss.)
     *
     * <p>Method under test: {@link Shells#onShellHurt}, reached from {@code EnderDragon.hurt}
     *
     * <p>Morph spec §14 (Health and damage).
     */
    static void anExplosionReachesTheRider(GameTestHelper helper) {
        // Arrange
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = MorphTestSupport.rider(helper, dragon);

        // Act
        dragon.head.hurtServer(
                helper.getLevel(), helper.getLevel().damageSources().explosion(null, null), 8.0F);

        // Assert
        helper.assertTrue(rider.getHealth() < 20.0F, "the explosion hurt the rider, health " + rider.getHealth());
        helper.succeed();
    }

    /**
     * When {@code /kill} hits a dragon shell, the dragon should be removed and its rider should die: a dragon's kill
     * is a removal with no hit to pass on, unlike every other shell's (see
     * {@code ShellDamageGameTests.killOnTheShellKillsTheRider}), so the shell's removal as killed kills the rider.
     *
     * <p>Method under test: {@link Shells#onMount}, which kills the rider that a killed shell lets go
     *
     * <p>Morph spec §7.6.
     */
    static void killRemovesADragonShellAndKillsItsRider(GameTestHelper helper) {
        // Arrange
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = MorphTestSupport.rider(helper, dragon);

        // Act
        dragon.kill(helper.getLevel());

        // Assert
        helper.assertTrue(dragon.isRemoved(), "the dragon is gone");
        helper.assertTrue(rider.isDeadOrDying(), "its rider died");
        helper.assertTrue(rider.getVehicle() == null, "and is out of the shell");
        helper.succeed();
    }

    /**
     * When the no-AI flag of a ridden dragon shell is cleared (a {@code /data merge} or another mod), the shell's next
     * tick should set it again, and the server should keep ticking: with the flag clear, the dragon's own {@code
     * aiStep} runs its phases and moves it on a side that may not simulate it, which throws.
     *
     * <p>Method under test: {@link Shells#onShellTick}
     *
     * <p>Morph spec §14 (Special kinds); docs/api-notes.md §29, Ender dragon shell.
     */
    static void aClearedNoAiFlagIsSetAgainOnTheNextTick(GameTestHelper helper) {
        // Arrange
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = MorphTestSupport.rider(helper, dragon);

        dragon.setNoGravity(false);

        // Act
        dragon.setNoAi(false);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    helper.assertTrue(dragon.isNoAi(), "the no-AI flag is set again");
                    helper.assertTrue(dragon.isNoGravity(), "and so is the no-gravity flag");
                    helper.assertTrue(dragon.equals(rider.getVehicle()), "the rider is still in the shell");
                })
                .thenSucceed();
    }

    /**
     * When only the no-gravity flag of a ridden dragon shell is cleared, the shell's next tick should set it again:
     * a dedicated server with flight forbidden kicks a rider whose vehicle has gravity and floats, and the dragon's
     * no-gravity flag is its exemption (docs/api-notes.md §29, Floating vehicles).
     *
     * <p>Method under test: {@link Shells#onShellTick}
     *
     * <p>Morph spec §14 (Special kinds); docs/api-notes.md §29, Ender dragon shell.
     */
    static void aClearedNoGravityFlagIsSetAgainOnTheNextTick(GameTestHelper helper) {
        // Arrange
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = MorphTestSupport.rider(helper, dragon);
        dragon.setNoGravity(false);
        helper.assertTrue(dragon.isNoAi(), "setup: the no-AI flag is still set");

        // Act and Assert
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    helper.assertTrue(dragon.isNoGravity(), "the no-gravity flag is set again");
                    helper.assertTrue(dragon.equals(rider.getVehicle()), "the rider is still in the shell");
                })
                .thenSucceed();
    }
}
