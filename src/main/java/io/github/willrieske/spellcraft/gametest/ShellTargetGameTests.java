package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.evoking.Dice;
import io.github.willrieske.spellcraft.evoking.MirrorImage;
import io.github.willrieske.spellcraft.morph.MorphEntry;
import io.github.willrieske.spellcraft.morph.Morphing;
import io.github.willrieske.spellcraft.morph.ShellTargets;
import io.github.willrieske.spellcraft.morph.Shells;
import io.github.willrieske.spellcraft.spell.Spells;
import io.github.willrieske.spellcraft.spell.rules.MirrorRule;
import io.github.willrieske.spellcraft.trailing.TrailFires;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.monster.zombie.ZombifiedPiglin;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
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
        add(
                "a_hit_wolf_hunts_the_player_when_the_shell_goes",
                ShellTargetGameTests::aHitWolfHuntsThePlayerWhenTheShellGoes);
        add(
                "a_hit_piglin_hunts_the_player_when_the_shell_goes",
                ShellTargetGameTests::aHitPiglinHuntsThePlayerWhenTheShellGoes);
        add(
                "a_hit_warden_hunts_the_player_when_the_shell_goes",
                ShellTargetGameTests::aHitWardenHuntsThePlayerWhenTheShellGoes);
        add("a_hit_wolf_hunts_the_next_shell", ShellTargetGameTests::aHitWolfHuntsTheNextShell);
        add("a_hit_piglin_hunts_the_next_shell", ShellTargetGameTests::aHitPiglinHuntsTheNextShell);
        add("a_hit_warden_hunts_the_next_shell", ShellTargetGameTests::aHitWardenHuntsTheNextShell);
        add(
                "a_tamed_wolf_joins_its_owners_fight_with_the_rider",
                ShellTargetGameTests::aTamedWolfAnswersTheRiderWhoHurtItsOwner);
        add("a_tamed_wolf_answers_an_owner_the_rider_hurt", ShellTargetGameTests::aTamedWolfAnswersAnOwnerTheRiderHurt);
        add("a_riders_own_wolf_is_never_provoked", ShellTargetGameTests::aRidersOwnWolfIsNeverProvoked);
        add("a_tamed_wolf_with_no_fight_ignores_the_rider", ShellTargetGameTests::aTamedWolfWithNoFightIgnoresTheRider);
        add("a_dead_rider_gets_no_grudges_back", ShellTargetGameTests::aDeadRiderGetsNoGrudgesBack);
        add(
                "a_mob_that_hunts_the_shell_alone_is_left_alone",
                ShellTargetGameTests::aMobThatHuntsTheShellAloneIsLeftAlone);
        add("a_mob_hit_before_the_morph_hunts_the_shell", ShellTargetGameTests::aMobHitBeforeTheMorphHuntsTheShell);
        add(
                "a_piglin_hit_before_the_morph_hunts_the_shell",
                ShellTargetGameTests::aPiglinHitBeforeTheMorphHuntsTheShell);
        add(
                "an_angry_neutral_mob_with_no_target_is_handed_to_the_shell",
                ShellTargetGameTests::anAngryNeutralMobWithNoTargetIsHandedToTheShell);
        add(
                "an_angry_neutral_mob_with_no_target_is_handed_back",
                ShellTargetGameTests::anAngryNeutralMobWithNoTargetIsHandedBack);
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

    /** A wolf tamed by a new player, no AI, hanging at the spot every test uses; the owner goes with the test. */
    private static Wolf tamedWolf(GameTestHelper helper, ServerPlayer[] ownerOut) {
        ServerPlayer owner = MorphTestSupport.player(helper);
        GameTestSupport.whenDone(helper, owner::discard);
        Wolf wolf = MorphTestSupport.plain(helper, EntityTypes.WOLF);
        wolf.tame(owner);
        ownerOut[0] = owner;
        return wolf;
    }

    /**
     * When the rider was the last to hurt the owner of a tamed wolf and the wolf is told to target the rider, should
     * the wolf end up hunting the shell: the wolf joins its owner's fight, and the owner was provoked.
     *
     * <p>Method under test: {@link ShellTargets#isProvoked}
     *
     * <p>Morph Part 3 spec D8.
     */
    static void aTamedWolfAnswersTheRiderWhoHurtItsOwner(GameTestHelper helper) {
        // Arrange
        Cow[] shell = new Cow[1];
        ServerPlayer rider = riderInCow(helper, shell);
        ServerPlayer[] owner = new ServerPlayer[1];
        Wolf wolf = tamedWolf(helper, owner);
        owner[0].setLastHurtByMob(rider);

        // Act
        wolf.setTarget(rider);

        // Assert
        helper.assertTrue(shell[0].equals(wolf.getTarget()), "the wolf hunts the shell");
        helper.succeed();
    }

    /**
     * When the owner of a tamed wolf last hurt the rider and the wolf is told to target the rider, should the wolf end
     * up hunting the shell: the owner's fight with the rider is the reason.
     *
     * <p>Method under test: {@link ShellTargets#isProvoked}
     *
     * <p>Morph Part 3 spec D8.
     */
    static void aTamedWolfAnswersAnOwnerTheRiderHurt(GameTestHelper helper) {
        // Arrange
        Cow[] shell = new Cow[1];
        ServerPlayer rider = riderInCow(helper, shell);
        ServerPlayer[] owner = new ServerPlayer[1];
        Wolf wolf = tamedWolf(helper, owner);
        owner[0].setLastHurtMob(rider);

        // Act
        wolf.setTarget(rider);

        // Assert
        helper.assertTrue(shell[0].equals(wolf.getTarget()), "the wolf hunts the shell");
        helper.succeed();
    }

    /**
     * When the rider hurt its own shell and a change of target to the rider is posted for the rider's own tamed wolf,
     * should the event end canceled: an owner is never in a fight with itself. (The wolf's own {@code setTarget} never
     * posts it, since a pet cannot attack its owner; the event is posted by hand to reach the rule.)
     *
     * <p>Method under test: {@link ShellTargets#isProvoked}
     *
     * <p>Morph Part 3 spec D8.
     */
    static void aRidersOwnWolfIsNeverProvoked(GameTestHelper helper) {
        // Arrange
        Cow[] shell = new Cow[1];
        ServerPlayer rider = riderInCow(helper, shell);
        Wolf wolf = MorphTestSupport.plain(helper, EntityTypes.WOLF);
        wolf.tame(rider);
        rider.setLastHurtMob(shell[0]);

        // Act
        LivingChangeTargetEvent event =
                CommonHooks.onLivingChangeTarget(wolf, rider, LivingChangeTargetEvent.LivingTargetType.MOB_TARGET);

        // Assert
        helper.assertTrue(event.isCanceled(), "the wolf is not turned on its own rider");
        helper.assertTrue(wolf.getTarget() == null, "the wolf has no target");
        helper.succeed();
    }

    /**
     * When a tamed wolf's owner is in no fight with the rider and the wolf is told to target the rider, should the
     * wolf end up with no target: the rider is still never a target nobody gave a reason for.
     *
     * <p>Method under test: {@link ShellTargets#isProvoked}
     *
     * <p>Morph spec §6.11, §6.15.
     */
    static void aTamedWolfWithNoFightIgnoresTheRider(GameTestHelper helper) {
        // Arrange
        Cow[] shell = new Cow[1];
        ServerPlayer rider = riderInCow(helper, shell);
        ServerPlayer[] owner = new ServerPlayer[1];
        Wolf wolf = tamedWolf(helper, owner);

        // Act
        wolf.setTarget(rider);

        // Assert
        helper.assertTrue(wolf.getTarget() == null, "the wolf has no target");
        helper.succeed();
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
     * <p>Method under test: {@code ShellTargets.settle}, through {@link ShellTargets#onHunterTick}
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
     * <p>Method under test: {@code ShellTargets.settle}, through {@link ShellTargets#onHunterTick}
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

    /** Whether {@code mob} hunts {@code who}: its own target or its brain's attack target. */
    private static boolean hunts(Mob mob, LivingEntity who) {
        return who.equals(mob.getTarget()) || who.equals(brainTarget(mob));
    }

    /**
     * Hits {@code hunter} as the rider of a cow shell, waits until it hunts the shell, changes the rider back, and
     * checks that the mob hunts the rider after 3 more ticks.
     */
    private static void goesBackToThePlayer(GameTestHelper helper, Mob hunter, ServerPlayer rider, Cow shell) {
        hitLater(
                helper,
                hunter,
                rider,
                () -> helper.runAfterDelay(5, () -> {
                    helper.assertTrue(hunts(hunter, shell), "setup: the mob hunts the shell");

                    // Act
                    Morphing.changeBack(rider);

                    // Assert
                    helper.runAfterDelay(3, () -> {
                        helper.assertTrue(hunts(hunter, rider), "the mob hunts the player again");
                        helper.succeed();
                    });
                }));
    }

    /**
     * When the rider hits a wolf and changes back, should the wolf hunt the player: the fight does not end with the
     * shell.
     *
     * <p>Method under test: {@code ShellTargets.returnAll}, through {@link Shells#release}
     *
     * <p>Morph Part 3 spec D8.
     */
    static void aHitWolfHuntsThePlayerWhenTheShellGoes(GameTestHelper helper) {
        // Arrange
        Cow[] shell = new Cow[1];
        ServerPlayer rider = riderInCow(helper, shell);
        Mob wolf = hunter(helper, EntityTypes.WOLF);

        // Act and assert
        goesBackToThePlayer(helper, wolf, rider, shell[0]);
    }

    /**
     * When the rider hits a piglin and changes back, should the piglin's grudge and attack target be the player.
     *
     * <p>Method under test: {@code ShellTargets.returnAll}, through {@link Shells#release}
     *
     * <p>Morph Part 3 spec D8.
     */
    static void aHitPiglinHuntsThePlayerWhenTheShellGoes(GameTestHelper helper) {
        // Arrange
        Cow[] shell = new Cow[1];
        ServerPlayer rider = riderInCow(helper, shell);
        Piglin piglin = hunter(helper, EntityTypes.PIGLIN);
        piglin.setImmuneToZombification(true);

        // Act and assert
        goesBackToThePlayer(helper, piglin, rider, shell[0]);
    }

    /**
     * When the rider hits a warden and changes back, should the warden hunt the player.
     *
     * <p>Method under test: {@code ShellTargets.returnAll}, through {@link Shells#release}
     *
     * <p>Morph Part 3 spec D8.
     */
    static void aHitWardenHuntsThePlayerWhenTheShellGoes(GameTestHelper helper) {
        // Arrange
        Cow[] shell = new Cow[1];
        ServerPlayer rider = riderInCow(helper, shell);
        Mob warden = hunter(helper, EntityTypes.WARDEN);

        // Act and assert
        goesBackToThePlayer(helper, warden, rider, shell[0]);
    }

    /**
     * Hits {@code hunter} as the rider of a cow shell, waits until it hunts the shell, turns the rider into a sheep,
     * and checks that the mob hunts the new shell after 3 more ticks.
     */
    private static void goesToTheNextShell(GameTestHelper helper, Mob hunter, ServerPlayer rider, Cow shell) {
        hitLater(
                helper,
                hunter,
                rider,
                () -> helper.runAfterDelay(5, () -> {
                    helper.assertTrue(hunts(hunter, shell), "setup: the mob hunts the shell");

                    // Act
                    Mob sheep = MorphTestSupport.plain(helper, EntityTypes.SHEEP);
                    MorphEntry entry = MorphEntry.of(sheep);
                    sheep.discard();
                    helper.assertTrue(Morphing.morph(rider, entry), "setup: the rider turns into a sheep");
                    Mob next = Shells.shellOf(rider);
                    GameTestSupport.whenDone(helper, next::discard);

                    // Assert
                    helper.runAfterDelay(3, () -> {
                        helper.assertTrue(hunts(hunter, next), "the mob hunts the new shell");
                        helper.assertFalse(hunts(hunter, rider), "and not the rider");
                        helper.succeed();
                    });
                }));
    }

    /**
     * When the rider hits a wolf and turns into another kind, should the wolf hunt the new shell.
     *
     * <p>Method under test: {@code ShellTargets.returnAll} and {@code ShellTargets.dropAll}, through
     * {@link Shells#enter}
     *
     * <p>Morph Part 3 spec D8.
     */
    static void aHitWolfHuntsTheNextShell(GameTestHelper helper) {
        // Arrange
        Cow[] shell = new Cow[1];
        ServerPlayer rider = riderInCow(helper, shell);
        Mob wolf = hunter(helper, EntityTypes.WOLF);

        // Act and assert
        goesToTheNextShell(helper, wolf, rider, shell[0]);
    }

    /**
     * When the rider hits a piglin and turns into another kind, should the piglin hunt the new shell.
     *
     * <p>Method under test: {@code ShellTargets.returnAll} and {@code ShellTargets.dropAll}, through
     * {@link Shells#enter}
     *
     * <p>Morph Part 3 spec D8.
     */
    static void aHitPiglinHuntsTheNextShell(GameTestHelper helper) {
        // Arrange
        Cow[] shell = new Cow[1];
        ServerPlayer rider = riderInCow(helper, shell);
        Piglin piglin = hunter(helper, EntityTypes.PIGLIN);
        piglin.setImmuneToZombification(true);

        // Act and assert
        goesToTheNextShell(helper, piglin, rider, shell[0]);
    }

    /**
     * When the rider hits a warden and turns into another kind, should the warden hunt the new shell.
     *
     * <p>Method under test: {@code ShellTargets.returnAll} and {@code ShellTargets.dropAll}, through
     * {@link Shells#enter}
     *
     * <p>Morph Part 3 spec D8.
     */
    static void aHitWardenHuntsTheNextShell(GameTestHelper helper) {
        // Arrange
        Cow[] shell = new Cow[1];
        ServerPlayer rider = riderInCow(helper, shell);
        Mob warden = hunter(helper, EntityTypes.WARDEN);

        // Act and assert
        goesToTheNextShell(helper, warden, rider, shell[0]);
    }

    /**
     * When the rider hits a wolf and then dies, should the wolf not hunt the dead player.
     *
     * <p>Method under test: {@code ShellTargets.returnAll}, through {@link Shells#release}
     *
     * <p>Morph Part 3 spec D8, §7.
     */
    static void aDeadRiderGetsNoGrudgesBack(GameTestHelper helper) {
        // Arrange
        Cow[] shell = new Cow[1];
        ServerPlayer rider = riderInCow(helper, shell);
        Mob wolf = hunter(helper, EntityTypes.WOLF);

        // Act
        hitLater(
                helper,
                wolf,
                rider,
                () -> helper.runAfterDelay(5, () -> {
                    helper.assertTrue(hunts(wolf, shell[0]), "setup: the wolf hunts the shell");
                    rider.kill(helper.getLevel());

                    // Assert
                    helper.runAfterDelay(3, () -> {
                        helper.assertFalse(hunts(wolf, rider), "the wolf does not hunt the dead player");
                        helper.succeed();
                    });
                }));
    }

    /**
     * When an iron golem hunts the shell on its own (the rider never hit it) and the rider changes back, should the
     * golem not hunt the player.
     *
     * <p>Method under test: {@code ShellTargets.returnAll}, through {@link Shells#release}
     *
     * <p>Morph Part 3 spec D8.
     */
    static void aMobThatHuntsTheShellAloneIsLeftAlone(GameTestHelper helper) {
        // Arrange
        Cow[] shell = new Cow[1];
        ServerPlayer rider = riderInCow(helper, shell);
        Mob golem = hunter(helper, EntityTypes.IRON_GOLEM);
        golem.setTarget(shell[0]);
        helper.assertTrue(hunts(golem, shell[0]), "setup: the golem hunts the shell");

        // Act
        Morphing.changeBack(rider);

        // Assert
        helper.runAfterDelay(3, () -> {
            helper.assertFalse(hunts(golem, rider), "the golem does not hunt the player");
            helper.succeed();
        });
    }

    /** Turns {@code player} (in no shell) into a cow and checks, after 3 ticks, that {@code hunter} hunts the shell. */
    private static void huntsTheShellAfterTheMorph(GameTestHelper helper, Mob hunter, ServerPlayer player) {
        hitLater(
                helper,
                hunter,
                player,
                () -> helper.runAfterDelay(3, () -> {
                    helper.assertTrue(
                            player.equals(hunter.getTarget()) || player.equals(brainTarget(hunter)),
                            "setup: the mob hunts the player");

                    // Act
                    Mob cow = MorphTestSupport.plain(helper, EntityTypes.COW);
                    MorphEntry entry = MorphEntry.of(cow);
                    cow.discard();
                    helper.assertTrue(Morphing.morph(player, entry), "setup: the player turns into a cow");
                    Mob shell = Shells.shellOf(player);
                    GameTestSupport.whenDone(helper, shell::discard);

                    // Assert
                    helper.runAfterDelay(3, () -> {
                        helper.assertTrue(hunts(hunter, shell), "the mob hunts the shell");
                        helper.assertFalse(hunts(hunter, player), "and not the player");
                        helper.succeed();
                    });
                }));
    }

    /**
     * When a player hits a wolf before morphing, should the wolf hunt the shell after the morph: the mob that is
     * already hunting the player and was provoked is pointed at the shell, not dropped.
     *
     * <p>Method under test: {@code ShellTargets.dropAll}, through {@link Shells#enter}
     *
     * <p>Morph spec §6.15; Morph Part 3 spec D8.
     */
    static void aMobHitBeforeTheMorphHuntsTheShell(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MorphTestSupport.morpher(helper);
        Mob wolf = hunter(helper, EntityTypes.WOLF);

        // Act and assert
        huntsTheShellAfterTheMorph(helper, wolf, player);
    }

    /**
     * When a player hits a piglin before morphing, should the piglin's grudge and attack target be the shell after the
     * morph.
     *
     * <p>Method under test: {@code ShellTargets.settle}, through {@link Shells#enter}
     *
     * <p>Morph spec §6.15; Morph Part 3 spec D8.
     */
    static void aPiglinHitBeforeTheMorphHuntsTheShell(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MorphTestSupport.morpher(helper);
        Piglin piglin = hunter(helper, EntityTypes.PIGLIN);
        piglin.setImmuneToZombification(true);

        // Act and assert
        huntsTheShellAfterTheMorph(helper, piglin, player);
    }

    /**
     * When a zombified piglin is angry at the rider but has no target (its anger is only the persistent anger target),
     * and the player turns into a cow, should its anger be at the shell, not the player, at once.
     *
     * <p>Method under test: {@code ShellTargets.dropAll}, through {@link Shells#enter}
     *
     * <p>Morph spec §6.15; Morph Part 3 spec D8.
     */
    static void anAngryNeutralMobWithNoTargetIsHandedToTheShell(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MorphTestSupport.morpher(helper);
        ZombifiedPiglin piglin = hunter(helper, EntityTypes.ZOMBIFIED_PIGLIN);
        piglin.setPersistentAngerTarget(EntityReference.of(player));
        piglin.startPersistentAngerTimer();
        helper.assertTrue(piglin.getTarget() == null, "setup: the piglin has no target");

        // Act
        Mob cow = MorphTestSupport.plain(helper, EntityTypes.COW);
        MorphEntry entry = MorphEntry.of(cow);
        cow.discard();
        helper.assertTrue(Morphing.morph(player, entry), "setup: the player turns into a cow");
        Mob shell = Shells.shellOf(player);
        GameTestSupport.whenDone(helper, shell::discard);

        // Assert
        EntityReference<LivingEntity> anger = piglin.getPersistentAngerTarget();
        helper.assertTrue(anger != null && anger.matches(shell), "the piglin is angry at the shell");
        helper.succeed();
    }

    /**
     * When the rider hits a zombified piglin, the piglin's target is then cleared (its anger at the shell stays), and
     * the rider changes back, should the piglin be angry at the player: the fight does not end with the shell.
     *
     * <p>Method under test: {@code ShellTargets.returnAll}, through {@link Shells#release}
     *
     * <p>Morph Part 3 spec D8.
     */
    static void anAngryNeutralMobWithNoTargetIsHandedBack(GameTestHelper helper) {
        // Arrange
        Cow[] shell = new Cow[1];
        ServerPlayer rider = riderInCow(helper, shell);
        ZombifiedPiglin piglin = hunter(helper, EntityTypes.ZOMBIFIED_PIGLIN);

        hitLater(
                helper,
                piglin,
                rider,
                () -> helper.runAfterDelay(5, () -> {
                    helper.assertTrue(hunts(piglin, shell[0]), "setup: the piglin hunts the shell");
                    piglin.setTarget(null);
                    piglin.setPersistentAngerTarget(EntityReference.of(shell[0]));
                    piglin.startPersistentAngerTimer();

                    // Act
                    Morphing.changeBack(rider);

                    // Assert
                    EntityReference<LivingEntity> anger = piglin.getPersistentAngerTarget();
                    helper.assertTrue(anger != null && anger.matches(rider), "the piglin is angry at the player again");
                    helper.succeed();
                }));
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
