package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.evoking.ModEntities;
import io.github.willrieske.spellcraft.morph.MorphEntry;
import io.github.willrieske.spellcraft.morph.ShellMotion;
import io.github.willrieske.spellcraft.morph.Shells;
import io.github.willrieske.spellcraft.spell.rules.MorphMotion.Flight;
import io.github.willrieske.spellcraft.spell.rules.MorphMotion.Style;
import io.github.willrieske.spellcraft.spell.rules.MorphMovement;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Flying shells: speed, hovering, take-off, landing, falls (Morph Movement spec §2). */
final class ShellFlyingGameTests {
    private static final Vec3 SOUTH = new Vec3(0.0, 0.0, 1.0);
    private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);
    private static final Vec3 DOWN = new Vec3(0.0, -1.0, 0.0);

    /** A flying kind: its registry id, and a supplier of its type that the test body calls late. */
    private record Kind(String id, Supplier<EntityType<? extends Mob>> type) {
        String name() {
            return id.substring(id.indexOf(':') + 1);
        }
    }

    /** The flying kinds but the dragon, which has tests of its own. */
    private static final List<Kind> HOVERERS = List.of(
            new Kind("minecraft:phantom", () -> EntityTypes.PHANTOM),
            new Kind("minecraft:vex", () -> EntityTypes.VEX),
            new Kind("spellcraft:bound_vex", ModEntities.BOUND_VEX::get),
            new Kind("minecraft:bat", () -> EntityTypes.BAT),
            new Kind("minecraft:allay", () -> EntityTypes.ALLAY),
            new Kind("minecraft:ghast", () -> EntityTypes.GHAST),
            new Kind("minecraft:happy_ghast", () -> EntityTypes.HAPPY_GHAST));

    private static final List<Kind> TAKERS_OFF = List.of(
            new Kind("minecraft:wither", () -> EntityTypes.WITHER),
            new Kind("minecraft:bee", () -> EntityTypes.BEE),
            new Kind("minecraft:parrot", () -> EntityTypes.PARROT),
            new Kind("minecraft:blaze", () -> EntityTypes.BLAZE));

    /** The flying kinds that Minecraft's tag {@code fall_damage_immune} does not list. */
    private static final List<Kind> NOT_IMMUNE_TO_FALLS = List.of(
            new Kind("minecraft:vex", () -> EntityTypes.VEX),
            new Kind("spellcraft:bound_vex", ModEntities.BOUND_VEX::get),
            new Kind("minecraft:ender_dragon", () -> EntityTypes.ENDER_DRAGON));

    private ShellFlyingGameTests() {}

    /** Registers every flying test; {@code SpellcraftGameTests} calls it once. */
    static void registerAll() {
        for (Kind kind : HOVERERS) {
            speeds(kind, false);
            add("hovers_" + kind.name(), helper -> hovers(helper, kind));
        }
        for (Kind kind : TAKERS_OFF) {
            speeds(kind, true);
        }
        for (Kind kind : NOT_IMMUNE_TO_FALLS) {
            add(
                    "a_flying_kind_takes_no_fall_damage_" + kind.name(),
                    helper -> aFlyingKindTakesNoFallDamage(helper, kind));
        }
        add("look_style_dives", ShellFlyingGameTests::lookStyleDives);
        add("level_style_keeps_the_height", ShellFlyingGameTests::levelStyleKeepsTheHeight);
        add("speed_makes_it_faster", ShellFlyingGameTests::speedMakesItFaster);
        add("a_hit_velocity_wins_and_fades", ShellFlyingGameTests::aHitVelocityWinsAndFades);
        add(
                "a_hit_from_behind_costs_only_the_steered_part",
                ShellFlyingGameTests::aHitFromBehindCostsOnlyTheSteeredPart);
        add("a_zero_velocity_is_no_push", ShellFlyingGameTests::aZeroVelocityIsNoPush);
        add("the_server_copy_of_a_real_riders_shell", ShellFlyingGameTests::theServerCopyOfARealRidersShell);
        add("a_ghast_phantom_or_allay_subclass_may_float", ShellFlyingGameTests::aGhastPhantomOrAllaySubclassMayFloat);
        add("a_flying_bee_does_not_jump", ShellFlyingGameTests::aFlyingBeeDoesNotJump);
        add("a_bee_takes_off_and_lands", ShellFlyingGameTests::aBeeTakesOffAndLands);
        add("a_second_double_jump_drops_it", ShellFlyingGameTests::aSecondDoubleJumpDropsIt);
        add("a_vex_stops_at_a_wall", ShellFlyingGameTests::aVexStopsAtAWall);
        add("a_real_bat_shell_wakes", ShellFlyingGameTests::aRealBatShellWakes);
        add("sinking_is_no_fall", ShellFlyingGameTests::sinkingIsNoFall);
        add("a_push_moves_it_and_fades", ShellFlyingGameTests::aPushMovesItAndFades);
        add("levitation_changes_nothing", helper -> anEffectChangesNothing(helper, MobEffects.LEVITATION));
        add("slow_falling_changes_nothing", helper -> anEffectChangesNothing(helper, MobEffects.SLOW_FALLING));
        add("a_new_bee_shell_in_the_air_is_not_flying", ShellFlyingGameTests::aNewBeeShellInTheAirIsNotFlying);
    }

    private static void add(String name, Consumer<GameTestHelper> body) {
        FangGameTests.addPadded(SHARED, "shell_flying_" + name, body);
    }

    private static double speedOf(String id) {
        return MorphMovement.of(id).orElseThrow().air();
    }

    /** Registers {@link #flies} for one kind, forward, up and down. */
    private static void speeds(Kind kind, boolean takeOff) {
        add("flies_forward_" + kind.name(), helper -> flies(helper, kind, takeOff, 1.0F, false, false, SOUTH));
        add("flies_up_" + kind.name(), helper -> flies(helper, kind, takeOff, 0.0F, true, false, UP));
        add("flies_down_" + kind.name(), helper -> flies(helper, kind, takeOff, 0.0F, false, true, DOWN));
    }

    /** A shell that flies: a walker-flyer is put in the air by hand, as after a double-jump. */
    private static Mob flying(GameTestHelper helper, Kind kind, boolean takeOff) {
        Mob shell = MorphTestSupport.shell(helper, kind.type().get());
        if (takeOff) {
            ShellMotion.State state = ShellMotion.stateOf(shell);
            state.flight = state.flight.tick(true).tick(false).tick(true).tick(false);
        }
        return shell;
    }

    /**
     * When the rider of a flying shell of this kind holds one key, should the shell go that way at the kind's speed of
     * the table.
     *
     * <p>Method under test: {@link ShellMotion#travel}
     *
     * <p>Morph Movement spec §2.3, §7.
     */
    private static void flies(
            GameTestHelper helper,
            Kind kind,
            boolean takeOff,
            float forward,
            boolean jump,
            boolean sneak,
            Vec3 direction) {
        // Arrange
        Mob shell = flying(helper, kind, takeOff);
        if (direction.equals(DOWN)) {
            // The barrier box ends 4 blocks above the structure floor, and a phantom sinks 4.2 blocks in 7 ticks.
            shell.setPos(helper.absoluteVec(MorphTestSupport.HANG.add(0.0, 4.0, 0.0)));
        }
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        rider.setYRot(0.0F);
        rider.setXRot(0.0F);
        Vec3[] before = new Vec3[1];

        // Act
        ShellMotionTestSupport.hold(helper, rider, 0.0F, forward, jump, sneak);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(ShellMotionTestSupport.UP_TO_SPEED, () -> before[0] = shell.position())
                .thenExecuteAfter(
                        1,
                        () -> ShellMotionTestSupport.assertSpeed(
                                helper, shell, before[0], direction, speedOf(kind.id())))
                .thenSucceed();
    }

    /**
     * When the rider of an always-flying shell holds no key for ten ticks, should the shell stay where it is (a
     * regression guard; only the bat fails without {@code ShellMotion}).
     *
     * <p>Method under test: {@link ShellMotion#travel}
     *
     * <p>Morph Movement spec §2.3.
     */
    private static void hovers(GameTestHelper helper, Kind kind) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, kind.type().get());
        shell.setNoGravity(false);
        MorphTestSupport.simRider(helper, shell);
        Vec3 start = shell.position();

        // Act: no key is held

        // Assert
        helper.startSequence()
                .thenExecuteAfter(10, () -> {
                    double moved = shell.position().distanceTo(start);
                    helper.assertTrue(moved < 0.01, "the shell hovers, moved " + moved);
                })
                .thenSucceed();
    }

    /**
     * When a phantom flies in the style Look with its rider's eyes 30 degrees down, should go down by half its speed.
     *
     * <p>Method under test: {@link ShellMotion#travel}
     *
     * <p>Morph Movement spec §2.5.
     */
    static void lookStyleDives(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.PHANTOM);
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        ShellMotionTestSupport.style(shell, Style.LOOK);
        rider.setYRot(0.0F);
        rider.setXRot(30.0F);
        Vec3 direction = new Vec3(0.0, -0.5, Math.cos(Math.toRadians(30.0)));
        Vec3[] before = new Vec3[1];

        // Act
        ShellMotionTestSupport.hold(helper, rider, 0.0F, 1.0F, false, false);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(ShellMotionTestSupport.UP_TO_SPEED, () -> before[0] = shell.position())
                .thenExecuteAfter(
                        1,
                        () -> ShellMotionTestSupport.assertSpeed(
                                helper, shell, before[0], direction, speedOf("minecraft:phantom")))
                .thenSucceed();
    }

    /**
     * When a phantom flies in its first style with its rider's eyes 60 degrees down, should keep its height.
     *
     * <p>Method under test: {@link ShellMotion#travel}
     *
     * <p>Morph Movement spec §2.4.
     */
    static void levelStyleKeepsTheHeight(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.PHANTOM);
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        rider.setXRot(60.0F);
        double height = shell.getY();

        // Act
        ShellMotionTestSupport.hold(helper, rider, 0.0F, 1.0F, false, false);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(
                        5,
                        () -> helper.assertTrue(
                                Math.abs(shell.getY() - height) < 0.01, "the height stays, got " + shell.getY()))
                .thenSucceed();
    }

    /**
     * When an allay's rider has Speed II (40 percent), should the allay fly 40 percent faster.
     *
     * <p>Method under test: {@link ShellMotion#speed}
     *
     * <p>Morph Movement spec §2.6.
     */
    static void speedMakesItFaster(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.ALLAY);
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        rider.setYRot(0.0F);
        Vec3[] before = new Vec3[1];

        // Act
        rider.addEffect(new MobEffectInstance(MobEffects.SPEED, 2000, 1));
        ShellMotionTestSupport.hold(helper, rider, 0.0F, 1.0F, false, false);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(ShellMotionTestSupport.UP_TO_SPEED + 2, () -> before[0] = shell.position())
                .thenExecuteAfter(
                        1,
                        () -> ShellMotionTestSupport.assertSpeed(
                                helper, shell, before[0], SOUTH, speedOf("minecraft:allay") * 1.4))
                .thenSucceed();
    }

    /**
     * When a phantom flies south at full speed and its velocity is set to 0.4 blocks a tick west between two ticks (as a
     * velocity packet does), should it move west at 0.4 on its next tick, with the steered part (cut to nothing by the
     * hit) already half the way back south, and be back within 10 percent of full speed south 60 ticks later.
     *
     * <p>Method under test: {@link ShellMotion#onTickStart}
     *
     * <p>Morph Movement spec §11.2, §11.7.
     */
    static void aHitVelocityWinsAndFades(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.PHANTOM);
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        rider.setYRot(0.0F);
        Vec3[] before = new Vec3[1];
        Vec3[] home = new Vec3[1];
        boolean[] parked = {false};
        ShellMotionTestSupport.hold(helper, rider, 0.0F, 1.0F, false, false);
        // The test's box is short: a phantom that flew on for 60 ticks would be stopped by its wall, so it is put back.
        BoundVexTestSupport.everyTick(helper, () -> {
            if (parked[0]) {
                shell.setPos(home[0]);
            }
        });

        // Act
        helper.startSequence()
                .thenExecuteAfter(ShellMotionTestSupport.UP_TO_SPEED, () -> {
                    shell.setDeltaMovement(new Vec3(-0.4, 0.0, 0.0));
                    home[0] = shell.position();
                    before[0] = home[0];
                })
                // Assert
                .thenExecuteAfter(1, () -> {
                    Vec3 step = shell.position().subtract(before[0]);
                    helper.assertTrue(Math.abs(step.x + 0.4) < 0.04, "moved west by 0.4, got " + step);
                    helper.assertTrue(Math.abs(step.z - 0.35) < 0.04, "and south by half the easing, got " + step);
                    parked[0] = true;
                })
                .thenExecuteAfter(59, () -> {
                    parked[0] = false;
                    before[0] = shell.position();
                })
                .thenExecuteAfter(
                        1,
                        () -> ShellMotionTestSupport.assertSpeed(
                                helper, shell, before[0], SOUTH, speedOf("minecraft:phantom")))
                .thenSucceed();
    }

    /**
     * When a phantom flies south at full speed and its velocity is set to 0.4 blocks a tick south between two ticks (a
     * hit from behind whose packet carries only the hit), should it move 0.55 south on its next tick (the steered part,
     * cut to 0.4, has eased half the way back) and not 0.4, and be within 10 percent of full speed three ticks later: the
     * hit costs the steered part only, which comes back by halves, and leaves no push to hold the shell back.
     *
     * <p>Method under test: {@link ShellMotion#onTickStart}
     *
     * <p>Morph Movement spec §11.7.
     */
    static void aHitFromBehindCostsOnlyTheSteeredPart(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.PHANTOM);
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        rider.setYRot(0.0F);
        Vec3[] before = new Vec3[1];
        ShellMotionTestSupport.hold(helper, rider, 0.0F, 1.0F, false, false);

        // Act
        helper.startSequence()
                .thenExecuteAfter(ShellMotionTestSupport.UP_TO_SPEED, () -> {
                    shell.setDeltaMovement(new Vec3(0.0, 0.0, 0.4));
                    before[0] = shell.position();
                })
                // Assert
                .thenExecuteAfter(
                        1, () -> ShellMotionTestSupport.assertSpeed(helper, shell, before[0], SOUTH, 0.55 * 20.0))
                .thenExecuteAfter(2, () -> before[0] = shell.position())
                .thenExecuteAfter(
                        1,
                        () -> ShellMotionTestSupport.assertSpeed(
                                helper, shell, before[0], SOUTH, speedOf("minecraft:phantom")))
                .thenSucceed();
    }

    /**
     * When a dolphin shell with its AI on stands on the ground and a bee shell has its rider holding jump, and both have a
     * real rider (client authoritative, so the server only mirrors it) with yaw 90, should the server's copy of the dolphin
     * have velocity zero and face the rider after a tick (its own tick adds a hop and a random turn after the ridden
     * move), and the bee have velocity zero: what the jump key would do on a copy that this side does not simulate is
     * cleared. (The bee's {@code isJumping} flag is not cleared: {@code Shells.turnToRider} sets it from the rider's key
     * for a walker-flyer whose flight never advances here, and nothing on the server reads it before {@code travelRidden}
     * clears the velocity.)
     *
     * <p>Method under test: {@link ShellMotion#onTickEnd}, the branch for a shell that this side does not simulate
     *
     * <p>Morph Movement spec §11.
     */
    static void theServerCopyOfARealRidersShell(GameTestHelper helper) {
        // Arrange
        Mob dolphin = MorphTestSupport.shell(helper, EntityTypes.DOLPHIN);
        MorphTestSupport.rider(helper, dolphin).setYRot(90.0F);
        dolphin.setNoAi(false);
        dolphin.setOnGround(true);
        Mob bee = MorphTestSupport.shell(helper, EntityTypes.BEE);
        ServerPlayer beeRider = MorphTestSupport.rider(helper, bee);
        beeRider.setYRot(90.0F);
        beeRider.setJumping(true);

        // Act
        helper.startSequence()
                .thenExecuteAfter(1, () -> {
                    // Assert
                    helper.assertTrue(
                            Math.abs(dolphin.getYRot() - 90.0F) < 0.01F,
                            "the dolphin faces the rider, got " + dolphin.getYRot());
                    helper.assertTrue(
                            dolphin.getDeltaMovement().equals(Vec3.ZERO),
                            "the dolphin's velocity is zero, got " + dolphin.getDeltaMovement());
                    helper.assertTrue(
                            bee.getDeltaMovement().equals(Vec3.ZERO),
                            "the bee's velocity is zero, got " + bee.getDeltaMovement());
                })
                .thenSucceed();
    }

    /**
     * When a shell is an instance of Phantom, Ghast or Allay whose type has no row in the table (as a subclass from
     * another mod has), should {@code mayFloat} answer true for it, so a server that forbids flying does not kick its rider;
     * when it is a pig shell, false.
     *
     * <p>Method under test: {@link ShellMotion#mayFloat}
     *
     * <p>Morph Movement spec §2.8.
     */
    @SuppressWarnings("unchecked") // a Phantom of a type that has no row: the subclass of another mod
    static void aGhastPhantomOrAllaySubclassMayFloat(GameTestHelper helper) {
        // Arrange
        EntityType<? extends Phantom> odd = (EntityType<? extends Phantom>) (EntityType<?>) EntityTypes.PIG;
        Phantom subclass = new Phantom(odd, helper.getLevel());
        Shells.mark(subclass);
        Mob pig = MorphTestSupport.shell(helper, EntityTypes.PIG);

        // Act & Assert
        helper.assertFalse(ShellMotion.flies(subclass), "setup: the table has no row for it");
        helper.assertTrue(ShellMotion.mayFloat(subclass), "a Phantom by class may float");
        helper.assertFalse(ShellMotion.mayFloat(pig), "a pig shell may not");
        helper.succeed();
    }

    /**
     * When a phantom flies south at full speed and its velocity is set to exactly zero between two ticks (the packet of a
     * hit that came before the shell's tick), should it fly on at full speed on its next tick.
     *
     * <p>Method under test: {@link ShellMotion#onTickStart}
     *
     * <p>Morph Movement spec §11.7.
     */
    static void aZeroVelocityIsNoPush(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.PHANTOM);
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        rider.setYRot(0.0F);
        Vec3[] before = new Vec3[1];
        ShellMotionTestSupport.hold(helper, rider, 0.0F, 1.0F, false, false);

        // Act
        helper.startSequence()
                .thenExecuteAfter(ShellMotionTestSupport.UP_TO_SPEED, () -> {
                    shell.setDeltaMovement(Vec3.ZERO);
                    before[0] = shell.position();
                })
                // Assert
                .thenExecuteAfter(
                        1,
                        () -> ShellMotionTestSupport.assertSpeed(
                                helper, shell, before[0], SOUTH, speedOf("minecraft:phantom")))
                .thenSucceed();
    }

    /**
     * When the rider of a flying bee holds jump, should the shell not be jumping (jump means rise); when the bee walks
     * with jump held, should the shell be jumping again.
     *
     * <p>Method under test: {@link ShellMotion#takesJumpKey}
     *
     * <p>Morph Movement spec §11.1.
     */
    static void aFlyingBeeDoesNotJump(GameTestHelper helper) {
        // Arrange
        ShellMotionTestSupport.floor(helper, 3);
        Mob shell = flying(helper, new Kind("minecraft:bee", () -> EntityTypes.BEE), true);
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        ShellMotion.State state = ShellMotion.stateOf(shell);

        // Act
        ShellMotionTestSupport.hold(helper, rider, 0.0F, 0.0F, true, false);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    helper.assertTrue(state.flight.flying(), "setup: the bee flies");
                    helper.assertFalse(shell.isJumping(), "a flying bee does not jump");
                    state.flight = Flight.GROUNDED;
                })
                .thenExecuteAfter(3, () -> {
                    helper.assertFalse(state.flight.flying(), "setup: the bee walks");
                    helper.assertTrue(shell.isJumping(), "a walking bee takes the key");
                })
                .thenSucceed();
    }

    /** Presses jump twice, two ticks apart, then holds the keys that {@code after} sets. */
    private static void doubleJump(ServerPlayer rider, int tick, Runnable after) {
        rider.setJumping(tick == 0 || tick == 2);
        if (tick > 2) {
            after.run();
        }
    }

    /**
     * When a bee on the ground gets a double-jump, should fly and hover above the ground; when its rider then sneaks,
     * should come down, stop flying and stand.
     *
     * <p>Method under test: {@link ShellMotion#travel}
     *
     * <p>Morph Movement spec §2.1, §2.2.
     */
    static void aBeeTakesOffAndLands(GameTestHelper helper) {
        // Arrange
        ShellMotionTestSupport.floor(helper, 3);
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.BEE);
        shell.setNoGravity(false);
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        ShellMotion.State state = ShellMotion.stateOf(shell);
        int[] tick = {-3}; // a few ticks to stand
        boolean[] sneak = {false};
        double[] height = new double[1];

        // Act
        BoundVexTestSupport.everyTick(
                helper, () -> doubleJump(rider, tick[0]++, () -> rider.setShiftKeyDown(sneak[0])));

        // Assert
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(state.flight.flying(), "the bee flies"))
                .thenExecuteAfter(8, () -> height[0] = shell.getY())
                .thenExecuteAfter(5, () -> {
                    helper.assertTrue(state.flight.flying(), "it still flies");
                    helper.assertTrue(Math.abs(shell.getY() - height[0]) < 0.01, "and hovers, got " + shell.getY());
                    sneak[0] = true;
                })
                .thenWaitUntil(() -> helper.assertFalse(state.flight.flying(), "it lands"))
                .thenExecute(() -> helper.assertTrue(shell.onGround(), "on the ground"))
                .thenSucceed();
    }

    /**
     * When a flying bee gets a second double-jump, should stop flying and fall.
     *
     * <p>Method under test: {@link ShellMotion#travel}
     *
     * <p>Morph Movement spec §2.2.
     */
    static void aSecondDoubleJumpDropsIt(GameTestHelper helper) {
        // Arrange
        Mob shell = flying(helper, new Kind("minecraft:bee", () -> EntityTypes.BEE), true);
        shell.setNoGravity(false);
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        double start = shell.getY();
        int[] tick = {-3}; // a few ticks, so that the bee flies first

        // Act
        BoundVexTestSupport.everyTick(helper, () -> doubleJump(rider, tick[0]++, () -> {}));

        // Assert
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertFalse(
                        ShellMotion.stateOf(shell).flight.flying(), "the second double-jump ends the flight"))
                .thenWaitUntil(() -> helper.assertTrue(shell.getY() < start - 1.0, "and the bee falls"))
                .thenSucceed();
    }

    /**
     * When a vex shell flies at a stone wall, should stop in front of it: its own tick turns collision off, and the
     * server would refuse a move into a block.
     *
     * <p>Method under test: {@link ShellMotion#glide}
     *
     * <p>Morph Movement spec §2.9, §11.3.
     */
    static void aVexStopsAtAWall(GameTestHelper helper) {
        // Arrange
        int y = (int) MorphTestSupport.HANG.y;
        for (int x = -1; x <= 3; x++) {
            for (int dy = -1; dy <= 2; dy++) {
                helper.setBlock(new BlockPos(x, y + dy, 5), Blocks.STONE);
            }
        }
        double wall = helper.absoluteVec(new Vec3(0.0, 0.0, 5.0)).z;
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.VEX);
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        rider.setYRot(0.0F);

        // Act
        ShellMotionTestSupport.hold(helper, rider, 0.0F, 1.0F, false, false);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(15, () -> {
                    double front = shell.getBoundingBox().maxZ;
                    helper.assertTrue(front <= wall + 0.01, "the vex is in front of the wall, got " + (front - wall));
                    helper.assertTrue(front > wall - 0.5, "and flew up to it, got " + (front - wall));
                })
                .thenSucceed();
    }

    /**
     * When a player becomes a bat, should the bat shell be awake after a tick: a new bat rests, and a resting bat cannot
     * move.
     *
     * <p>Method under test: {@link Shells#onShellTick}
     *
     * <p>Morph Movement spec §11.3.
     */
    static void aRealBatShellWakes(GameTestHelper helper) {
        // Arrange
        ServerPlayer rider = MorphTestSupport.morpher(helper);

        // Act
        Mob shell = MorphTestSupport.morphed(helper, rider, new MorphEntry(EntityTypes.BAT, new CompoundTag()));

        // Assert
        helper.startSequence()
                .thenExecuteAfter(2, () -> helper.assertFalse(((Bat) shell).isResting(), "the bat shell is awake"))
                .thenSucceed();
    }

    /**
     * When the server has counted a fall of 30 blocks on a wither shell (it adds every way down and no way up) and the
     * player changes back a tick later, should the player have fallen nothing; a cow shell keeps its fall.
     *
     * <p>Method under test: {@link Shells#onShellTick}
     *
     * <p>Morph Movement spec §2.7, §11.5.
     */
    static void sinkingIsNoFall(GameTestHelper helper) {
        // Arrange
        Mob wither = MorphTestSupport.shell(helper, EntityTypes.WITHER);
        ServerPlayer flyer = MorphTestSupport.rider(helper, wither);
        Mob cow = MorphTestSupport.shell(helper, EntityTypes.COW);
        ServerPlayer walker = MorphTestSupport.rider(helper, cow);

        // Act
        wither.fallDistance = 30.0;
        cow.fallDistance = 30.0;

        // Assert
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    MorphTestSupport.forget(flyer);
                    MorphTestSupport.forget(walker);
                    Shells.release(flyer);
                    Shells.release(walker);
                    helper.assertTrue(flyer.fallDistance < 1.0, "no fall for the flyer, got " + flyer.fallDistance);
                    helper.assertTrue(walker.fallDistance > 29.0, "a fall for the cow, got " + walker.fallDistance);
                })
                .thenSucceed();
    }

    /**
     * When a vex, bound vex or dragon shell (Minecraft's list of kinds that take no fall damage leaves these out) lands
     * after 30 blocks, should neither it nor its rider be hurt.
     *
     * <p>Method under test: {@link ShellMotion#onFall}
     *
     * <p>Morph Movement spec §2.7, §11.5.
     */
    private static void aFlyingKindTakesNoFallDamage(GameTestHelper helper, Kind kind) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, kind.type().get());
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        float health = rider.getHealth();

        // Act
        boolean hurt = shell.causeFallDamage(
                30.0, 1.0F, helper.getLevel().damageSources().fall());

        // Assert
        helper.assertFalse(hurt, "the fall hurts nothing");
        helper.assertValueEqual(rider.getHealth(), health, "the rider's health");
        helper.succeed();
    }

    /**
     * When an allay shell is pushed west while its rider holds no key, should move west and then come to rest.
     *
     * <p>Method under test: {@link ShellMotion#onTickStart}
     *
     * <p>Morph Movement spec §11.2, §11.3.
     */
    static void aPushMovesItAndFades(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.ALLAY);
        MorphTestSupport.simRider(helper, shell);
        double start = shell.getX();

        // Act and assert
        helper.startSequence()
                .thenExecuteAfter(3, () -> shell.addDeltaMovement(new Vec3(-0.4, 0.0, 0.0)))
                .thenExecuteAfter(
                        3, () -> helper.assertTrue(shell.getX() < start - 0.8, "pushed west, got " + shell.getX()))
                .thenExecuteAfter(
                        60,
                        () -> helper.assertTrue(
                                shell.getDeltaMovement().length() < 0.01,
                                "and at rest, got " + shell.getDeltaMovement()))
                .thenSucceed();
    }

    /**
     * When a bat shell and its rider have Levitation (or Slow Falling) and the rider holds no key for ten ticks, should
     * the shell stay where it is: neither effect does anything to a flying shell.
     *
     * <p>Method under test: {@link ShellMotion#travel}
     *
     * <p>Morph Movement spec §2.7.
     */
    static void anEffectChangesNothing(GameTestHelper helper, Holder<MobEffect> effect) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.BAT);
        shell.setNoGravity(false);
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        Vec3 start = shell.position();

        // Act
        shell.addEffect(new MobEffectInstance(effect, 200));
        rider.addEffect(new MobEffectInstance(effect, 200));

        // Assert
        helper.startSequence()
                .thenExecuteAfter(10, () -> {
                    double moved = shell.position().distanceTo(start);
                    helper.assertTrue(moved < 0.01, "the shell stays, moved " + moved);
                })
                .thenSucceed();
    }

    /**
     * When a bee shell that has just been made stands in the air, should it not be flying: a player who finishes a
     * change in a walker-flyer in the air falls until the second press of jump.
     *
     * <p>Method under test: {@link ShellMotion#travel}
     *
     * <p>Morph Movement spec §15.
     */
    static void aNewBeeShellInTheAirIsNotFlying(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.BEE);
        shell.setNoGravity(false);
        MorphTestSupport.simRider(helper, shell);
        double start = shell.getY();

        // Act: no key is held

        // Assert
        helper.startSequence()
                .thenExecuteAfter(5, () -> {
                    helper.assertFalse(ShellMotion.stateOf(shell).flight.flying(), "the bee does not fly");
                    helper.assertTrue(shell.getY() < start - 0.1, "and it falls, got " + (start - shell.getY()));
                })
                .thenSucceed();
    }
}
