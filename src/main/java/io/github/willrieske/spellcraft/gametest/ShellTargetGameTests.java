package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.evoking.Dice;
import io.github.willrieske.spellcraft.evoking.MirrorImage;
import io.github.willrieske.spellcraft.morph.ShellTargets;
import io.github.willrieske.spellcraft.spell.Spells;
import io.github.willrieske.spellcraft.spell.rules.MirrorRule;
import io.github.willrieske.spellcraft.trailing.TrailFires;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Who hunts whom around a shell (Morph spec §6.11, §6.15; Morph Part 3 spec D8), and a shell as its rider for the ally
 * rule (Functional spec §4.9).
 */
final class ShellTargetGameTests {
    /** How far from the shell a hunter stands: far enough that a warden's hit cannot kill the rider first. */
    private static final double AWAY = 9.0;

    /** Ticks a hunter ages before it is hit: a hit in the mob's tick 0 is ignored by {@code HurtByTargetGoal}. */
    private static final int SETTLE = 2;

    private ShellTargetGameTests() {}

    /** Registers every test of this class; {@code SpellcraftGameTests} calls it once. */
    static void registerAll() {
        add("a_hit_wolf_hunts_the_shell", ShellTargetGameTests::aHitWolfHuntsTheShell);
        add(
                "an_unprovoked_zombie_never_targets_the_rider",
                ShellTargetGameTests::anUnprovokedZombieNeverTargetsTheRider);
        add("a_hit_hoglin_hunts_the_shell", ShellTargetGameTests::aHitHoglinHuntsTheShell);
        add("a_hit_piglin_hunts_the_shell", ShellTargetGameTests::aHitPiglinHuntsTheShell);
        add("a_hit_warden_hunts_the_shell", ShellTargetGameTests::aHitWardenHuntsTheShell);
        add("an_unprovoked_brain_mob_drops_the_rider", ShellTargetGameTests::anUnprovokedBrainMobDropsTheRider);
        add("an_unprovoked_creaking_drops_the_rider", ShellTargetGameTests::anUnprovokedCreakingDropsTheRider);
        FangGameTests.addPadded(
                MirrorConfusionGameTests.DICE,
                "shell_targets_mirror_images_still_draw_attackers",
                ShellTargetGameTests::mirrorImagesStillDrawAttackers);
        FangGameTests.addPadded(
                MirrorConfusionGameTests.DICE,
                "shell_targets_a_mirror_miss_still_goes_to_the_shell",
                ShellTargetGameTests::aMirrorMissStillGoesToTheShell);
        SpellcraftGameTests.add(
                SHARED,
                "shell_targets_own_shell_is_spared_by_the_flame",
                ShellTargetGameTests::ownShellIsSparedByTheFlame);
        SpellcraftGameTests.add(
                SHARED, "shell_targets_a_strangers_golem_shell_burns", ShellTargetGameTests::aStrangersGolemShellBurns);
    }

    /** Registers {@code body} as the padded test {@code shell_targets_<name>}, in the shared batch. */
    private static void add(String name, Consumer<GameTestHelper> body) {
        FangGameTests.addPadded(SHARED, "shell_targets_" + name, body);
    }

    /** A cow shell with its rider, hanging at the spot every test uses. */
    private static ServerPlayer riderInCow(GameTestHelper helper, Cow[] shellOut) {
        Cow shell = MorphTestSupport.shell(helper, EntityTypes.COW);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        shellOut[0] = shell;
        return rider;
    }

    /** A mob of {@code type} with its AI on, {@link #AWAY} blocks from the shell, no gravity. */
    private static <T extends Mob> T hunter(GameTestHelper helper, EntityType<T> type) {
        T mob = MorphTestSupport.awake(helper, type);
        Vec3 spot = helper.absoluteVec(MorphTestSupport.HANG.add(AWAY, 0.0, 0.0));
        mob.setPos(spot.x, spot.y, spot.z);
        return mob;
    }

    /**
     * Hits {@code hunter} for one as {@code rider} (a player's attack), after the hunter has aged {@link #SETTLE}
     * ticks.
     */
    private static void hitLater(GameTestHelper helper, Mob hunter, ServerPlayer rider, Runnable afterHit) {
        helper.runAfterDelay(SETTLE, () -> {
            hunter.hurtServer(
                    helper.getLevel(), helper.getLevel().damageSources().playerAttack(rider), 1.0F);
            afterHit.run();
        });
    }

    /** The mob's brain attack target, or null. */
    private static LivingEntity brainTarget(Mob mob) {
        return mob.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET)
                ? mob.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null)
                : null;
    }

    /**
     * When the rider hits a wolf, should the wolf hunt the shell 5 ticks later and still 20 ticks later: the world
     * fights the shell as the mob it is, never the hidden player.
     *
     * <p>Method under test: {@link ShellTargets#onTarget}
     *
     * <p>Morph spec §6.11; Morph Part 3 spec D8.
     */
    static void aHitWolfHuntsTheShell(GameTestHelper helper) {
        // Arrange
        Cow[] shell = new Cow[1];
        ServerPlayer rider = riderInCow(helper, shell);
        var wolf = hunter(helper, EntityTypes.WOLF);

        // Act
        hitLater(helper, wolf, rider, () -> {
            helper.runAfterDelay(5, () -> {
                // Assert
                helper.assertTrue(shell[0].equals(wolf.getTarget()), "5 ticks after the hit the wolf hunts the shell");
                helper.runAfterDelay(15, () -> {
                    helper.assertTrue(
                            shell[0].equals(wolf.getTarget()), "20 ticks after the hit the wolf still hunts the shell");
                    helper.succeed();
                });
            });
        });
    }

    /**
     * When a zombie nobody provoked is told to target the rider, should it end with no target: the rule that a rider is
     * never a target stays.
     *
     * <p>Method under test: {@link ShellTargets#onTarget}
     *
     * <p>Morph spec §6.11, §6.15.
     */
    static void anUnprovokedZombieNeverTargetsTheRider(GameTestHelper helper) {
        // Arrange
        Cow[] shell = new Cow[1];
        ServerPlayer rider = riderInCow(helper, shell);
        Zombie zombie = MorphTestSupport.plain(helper, EntityTypes.ZOMBIE);

        // Act
        zombie.setTarget(rider);

        // Assert
        helper.assertTrue(zombie.getTarget() == null, "the zombie has no target");
        helper.succeed();
    }

    /** Hits {@code hunter} and checks that its brain's attack target is the shell 5 and 20 ticks later. */
    private static void brainHunterHuntsTheShell(GameTestHelper helper, Mob hunter, ServerPlayer rider, Cow shell) {
        hitLater(
                helper,
                hunter,
                rider,
                () -> helper.runAfterDelay(5, () -> {
                    helper.assertTrue(
                            shell.equals(brainTarget(hunter)), "5 ticks after the hit the attack target is the shell");
                    helper.runAfterDelay(15, () -> {
                        helper.assertTrue(
                                shell.equals(brainTarget(hunter)),
                                "20 ticks after the hit the attack target is still the shell");
                        helper.succeed();
                    });
                }));
    }

    /**
     * When the rider hits a hoglin, should the hoglin's attack target be the shell, 5 and 20 ticks later: a hoglin
     * writes its target into its brain past the target event.
     *
     * <p>Method under test: {@link ShellTargets#onHunterTick}
     *
     * <p>Morph spec §20; Morph Part 3 spec D8.
     */
    static void aHitHoglinHuntsTheShell(GameTestHelper helper) {
        // Arrange
        Cow[] shell = new Cow[1];
        ServerPlayer rider = riderInCow(helper, shell);
        Mob hoglin = hunter(helper, EntityTypes.HOGLIN);

        // Act & Assert
        brainHunterHuntsTheShell(helper, hoglin, rider, shell[0]);
    }

    /**
     * When the rider hits a piglin (one that cannot turn into a zombified piglin in the test level), should the
     * piglin's attack target be the shell, 5 and 20 ticks later.
     *
     * <p>Method under test: {@link ShellTargets#settle}, through {@link ShellTargets#onHunterTick}
     *
     * <p>Morph spec §20; Morph Part 3 spec D8.
     */
    static void aHitPiglinHuntsTheShell(GameTestHelper helper) {
        // Arrange
        Cow[] shell = new Cow[1];
        ServerPlayer rider = riderInCow(helper, shell);
        Piglin piglin = hunter(helper, EntityTypes.PIGLIN);
        piglin.setImmuneToZombification(true);

        // Act & Assert
        brainHunterHuntsTheShell(helper, piglin, rider, shell[0]);
    }

    /**
     * When the rider hits a warden, should the warden's attack target be the shell, 5 and 20 ticks later: its anger
     * moves from the rider to the shell.
     *
     * <p>Method under test: {@link ShellTargets#settle}, through {@link ShellTargets#onHunterTick}
     *
     * <p>Morph spec §20; Morph Part 3 spec D8.
     */
    static void aHitWardenHuntsTheShell(GameTestHelper helper) {
        // Arrange
        Cow[] shell = new Cow[1];
        ServerPlayer rider = riderInCow(helper, shell);
        Mob warden = hunter(helper, EntityTypes.WARDEN);

        // Act & Assert
        brainHunterHuntsTheShell(helper, warden, rider, shell[0]);
    }

    /**
     * When a zoglin nobody provoked has the rider written into its attack target by hand, should the rider be gone from
     * it after the zoglin's next tick.
     *
     * <p>Method under test: {@link ShellTargets#onHunterTick}
     *
     * <p>Morph spec §20; Morph Part 3 spec D8.
     */
    static void anUnprovokedBrainMobDropsTheRider(GameTestHelper helper) {
        // Arrange
        Cow[] shell = new Cow[1];
        ServerPlayer rider = riderInCow(helper, shell);
        Mob zoglin = hunter(helper, EntityTypes.ZOGLIN);

        // Act
        zoglin.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, rider);
        helper.assertTrue(rider.equals(brainTarget(zoglin)), "setup: the rider is written in");

        // Assert
        helper.runAfterDelay(2, () -> {
            helper.assertFalse(rider.equals(brainTarget(zoglin)), "the rider is no longer its target");
            helper.succeed();
        });
    }

    /**
     * When a creaking nobody provoked has the rider written into its attack target by hand and its tick ends, should
     * the rider be gone from the target at once. The creaking's own brain would drop the target within two ticks, so
     * the test posts the event itself and does not wait.
     *
     * <p>Method under test: {@link ShellTargets#onHunterTick}
     *
     * <p>Morph spec §20; Morph Part 3 spec D8.
     */
    static void anUnprovokedCreakingDropsTheRider(GameTestHelper helper) {
        // Arrange
        Cow[] shell = new Cow[1];
        ServerPlayer rider = riderInCow(helper, shell);
        Mob creaking = hunter(helper, EntityTypes.CREAKING);
        creaking.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, rider);
        helper.assertTrue(rider.equals(brainTarget(creaking)), "setup: the rider is written in");

        // Act
        NeoForge.EVENT_BUS.post(new EntityTickEvent.Post(creaking));

        // Assert
        helper.assertFalse(rider.equals(brainTarget(creaking)), "the rider is no longer its target");
        helper.succeed();
    }

    /** Casts Mirror on {@code rider}, then hits a wolf with the roll scripted; checks in the callback. */
    private static void mirrorHit(
            GameTestHelper helper, int roll, java.util.function.BiConsumer<Cow, LivingEntity> check) {
        // Arrange
        Cow[] shell = new Cow[1];
        ServerPlayer rider = riderInCow(helper, shell);
        Spells.cast(rider, Spells.MIRROR, MirrorRule.DURATION_TICKS);
        helper.assertFalse(ScrollTestSupport.images(rider).isEmpty(), "setup: the rider has images");
        var wolf = hunter(helper, EntityTypes.WOLF);
        GameTestSupport.whenDone(helper, Dice::resetAll);

        // Act
        helper.runAfterDelay(SETTLE, () -> {
            Dice.MIRROR_CONFUSION.script(roll);
            wolf.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(rider), 1.0F);
            helper.runAfterDelay(5, () -> {
                try {
                    check.accept(shell[0], wolf.getTarget());
                } finally {
                    Dice.unscriptAll();
                }
                helper.succeed();
            });
        });
    }

    /**
     * When the rider has Mirror and the roll says an image, should a hit wolf end up hunting one of the images: the
     * shell redirect runs after Mirror's, so an image still draws the attacker off.
     *
     * <p>Method under test: {@link ShellTargets#onTarget}
     *
     * <p>Morph Part 3 spec D8.
     */
    static void mirrorImagesStillDrawAttackers(GameTestHelper helper) {
        mirrorHit(
                helper,
                0,
                (shell, target) -> helper.assertTrue(
                        target instanceof MirrorImage, "the wolf hunts an image of the rider, not the shell"));
    }

    /**
     * When the rider has Mirror and the roll says no image, should a hit wolf end up hunting the shell.
     *
     * <p>Method under test: {@link ShellTargets#onTarget}
     *
     * <p>Morph Part 3 spec D8.
     */
    static void aMirrorMissStillGoesToTheShell(GameTestHelper helper) {
        mirrorHit(
                helper,
                MirrorRule.CONFUSION_BOUND - 1,
                (shell, target) -> helper.assertTrue(shell.equals(target), "the wolf hunts the shell"));
    }

    /**
     * When a cow shell stands in its own rider's Trailing flame, should the flame spare it: a shell is its rider.
     *
     * <p>Method under test: {@link TrailFires#isSpared}
     *
     * <p>Functional spec §4.2, §4.9.
     */
    static void ownShellIsSparedByTheFlame(GameTestHelper helper) {
        // Arrange
        TrailGameTests.floors(helper);
        ServerPlayer owner = TrailGameTests.trailingPlayer(helper);
        TrailGameTests.teleport(helper, owner, TrailGameTests.D);
        helper.assertTrue(TrailGameTests.light(helper, owner, TrailGameTests.A), "setup: lit A");
        Cow shell = MorphTestSupport.shell(helper, EntityTypes.COW);
        MorphTestSupport.mount(helper, owner, shell);
        GameTestSupport.whenDone(helper, () -> TrailGameTests.forget(helper, owner));

        // Act
        boolean spared =
                TrailGameTests.ledger(helper).isSpared(helper.getLevel(), helper.absolutePos(TrailGameTests.A), shell);

        // Assert
        helper.assertTrue(spared, "the flame spares its owner's own shell");
        helper.succeed();
    }

    /**
     * When an iron golem shell of a stranger stands in a flame, should the flame not spare it: it is judged by its
     * rider, not as a golem.
     *
     * <p>Method under test: {@link TrailFires#isSpared}
     *
     * <p>Functional spec §4.2, §4.9.
     */
    static void aStrangersGolemShellBurns(GameTestHelper helper) {
        // Arrange
        TrailGameTests.floors(helper);
        ServerPlayer owner = TrailGameTests.trailingPlayer(helper);
        TrailGameTests.teleport(helper, owner, TrailGameTests.D);
        helper.assertTrue(TrailGameTests.light(helper, owner, TrailGameTests.A), "setup: lit A");
        var golem = MorphTestSupport.shell(helper, EntityTypes.IRON_GOLEM);
        MorphTestSupport.rider(helper, golem);
        GameTestSupport.whenDone(helper, () -> TrailGameTests.forget(helper, owner));
        BlockPos at = helper.absolutePos(TrailGameTests.A);

        // Act
        boolean spared = TrailGameTests.ledger(helper).isSpared(helper.getLevel(), at, golem);

        // Assert
        helper.assertFalse(spared, "the flame does not spare a stranger's golem shell");
        helper.succeed();
    }
}
