package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.MorphTestSupport.plain;
import static io.github.willrieske.spellcraft.gametest.MorphTestSupport.player;
import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import com.mojang.logging.LogUtils;
import io.github.willrieske.spellcraft.morph.MorphEntry;
import io.github.willrieske.spellcraft.morph.ShellClicks;
import io.github.willrieske.spellcraft.morph.Shells;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundMoveVehiclePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.golem.CopperGolem;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import org.slf4j.Logger;

/**
 * Building a shell from a mob's appearance, setting it up, and saving it with its rider (Morph spec §2.3, §6.2, §14).
 * The shells here come from {@code MorphTestSupport.shell} or {@code MorphTestSupport.spawn} of a mob made with {@code
 * MorphTestSupport.plain}, which have the no-AI and no-gravity flags that a production shell does not have, so nothing
 * in these tests sees what a shell's own AI does.
 */
final class ShellSetupGameTests {
    /**
     * The registered kinds with attributes that build no shell, by id: the ones that are not mobs, so
     * {@code MorphEntry.create} answers null. Predicted from the sources: the kinds with attributes that are not mobs;
     * set to the measured set. Every change goes into docs/api-notes.md §29, "Kinds that build no shell".
     */
    private static final Set<String> NOT_BUILT = Set.of(
            "minecraft:armor_stand", "minecraft:mannequin", "spellcraft:mirror_image", "spellcraft:villager_ghost");

    /** Logs the every-kind report, which is copied into docs/api-notes.md §29, "Kinds that build no shell". */
    private static final Logger LOGGER = LogUtils.getLogger();

    /**
     * The ticks the copper golem test runs. A fully oxidized golem standing in air turns into a statue on a tick with
     * chance 0.0058 ({@code CopperGolem.canTurnToStatue}), and its first tick only schedules the weathering. So a golem
     * with no rule against it survives {@value #STATUE_TICKS} ticks with chance 0.9942^2499, about 4.8e-7: under one
     * in a million, for the shell staying (a false pass if the rule were missing) and for the control turning (a
     * false failure).
     */
    private static final int STATUE_TICKS = 2500;

    private ShellSetupGameTests() {}

    /** Registers every test of this class; {@code SpellcraftGameTests} calls it once. */
    static void registerAll() {
        add(
                "spawn_builds_a_shell_its_rider_owns_and_steers",
                ShellSetupGameTests::spawnBuildsAShellItsRiderOwnsAndSteers);
        add("apply_clears_what_the_kind_would_do", ShellSetupGameTests::applyClearsWhatTheKindWouldDo);
        add("a_loaded_shell_is_set_up_again", ShellSetupGameTests::aLoadedShellIsSetUpAgain);
        add("logout_saves_the_shell_and_login_rebuilds_it", ShellSetupGameTests::logoutSavesTheShellAndLoginRebuildsIt);
        add(
                "a_shell_already_in_the_level_is_not_loaded_twice",
                ShellSetupGameTests::aShellAlreadyInTheLevelIsNotLoadedTwice);
        add("two_shells_of_one_kind_have_their_own_ids", ShellSetupGameTests::twoShellsOfOneKindHaveTheirOwnIds);
        add(
                "a_shell_drops_nothing_and_gives_no_experience",
                ShellSetupGameTests::aShellDropsNothingAndGivesNoExperience);
        // These two set the server difficulty, which is global, so each runs alone in a batch of its own (tests of
        // one batch run side by side), as VexGameTests.vexesWorkOnPeaceful does.
        addAlone("peaceful_shell_despawn", "a_shell_never_despawns", ShellSetupGameTests::aShellNeverDespawns);
        addAlone(
                "peaceful_shell_spawn",
                "spawn_builds_nothing_for_a_monster_on_peaceful",
                ShellSetupGameTests::spawnBuildsNothingForAMonsterOnPeaceful);
        addAlone(
                "peaceful_shell_swap",
                "spawn_keeps_the_current_shell_when_the_new_kind_cannot_be_built",
                ShellSetupGameTests::spawnKeepsTheCurrentShellWhenTheNewKindCannotBeBuilt);
        add(
                "spawn_builds_nothing_when_the_level_refuses_the_mob",
                ShellSetupGameTests::spawnBuildsNothingWhenTheLevelRefusesTheMob);
        add(
                "spawn_discards_the_shell_when_the_mount_is_refused",
                ShellSetupGameTests::spawnDiscardsTheShellWhenTheMountIsRefused);
        add("clicking_a_shell_does_nothing", ShellSetupGameTests::clickingAShellDoesNothing);
        add("a_shell_does_not_convert", ShellSetupGameTests::aShellDoesNotConvert);
        add("spawn_makes_a_horse_shell_tame_to_its_rider", ShellSetupGameTests::spawnMakesAHorseShellTameToItsRider);
        add("every_kind_builds_a_shell", ShellSetupGameTests::everyKindBuildsAShell);
        add(
                "spawn_drops_the_target_of_a_mob_hunting_the_rider",
                ShellSetupGameTests::spawnDropsTheTargetOfAMobHuntingTheRider);
        add("a_ghast_shell_has_no_gravity", helper -> aFloatingShellHasNoGravity(helper, EntityTypes.GHAST));
        add("a_phantom_shell_has_no_gravity", helper -> aFloatingShellHasNoGravity(helper, EntityTypes.PHANTOM));
        add("an_allay_shell_has_no_gravity", helper -> aFloatingShellHasNoGravity(helper, EntityTypes.ALLAY));
        add(
                "a_copper_golem_shell_never_turns_into_a_statue",
                ShellSetupGameTests::aCopperGolemShellNeverTurnsIntoAStatue);
        add("a_copper_golem_shell_still_tarnishes", ShellSetupGameTests::aCopperGolemShellStillTarnishes);
        add("a_released_rider_stands_at_the_shells_feet", ShellSetupGameTests::aReleasedRiderStandsAtTheShellsFeet);
        add("a_second_shell_stands_where_the_first_stood", ShellSetupGameTests::aSecondShellStandsWhereTheFirstStood);
        add("the_fall_so_far_goes_along", ShellSetupGameTests::theFallSoFarGoesAlong);
        add("a_scaled_shell_loads_at_its_scale", ShellSetupGameTests::aScaledShellLoadsAtItsScale);
        add("tell_rider_sends_the_shells_position", ShellSetupGameTests::tellRiderSendsTheShellsPosition);
        add("a_release_during_a_removal_is_harmless", ShellSetupGameTests::aReleaseDuringARemovalIsHarmless);
        add("a_shell_shows_no_mount_hearts", ShellSetupGameTests::aShellShowsNoMountHearts);
    }

    /** Registers {@code body} as the padded test {@code shell_setup_<name>}, in the shared batch. */
    private static void add(String name, Consumer<GameTestHelper> body) {
        FangGameTests.addPadded(SHARED, "shell_setup_" + name, body);
    }

    /** Registers {@code body} as the padded test {@code shell_setup_<name>}, alone in the batch {@code environment}. */
    private static void addAlone(String environment, String name, Consumer<GameTestHelper> body) {
        FangGameTests.addPadded(environment, "shell_setup_" + name, body);
    }

    /**
     * A shell built by {@link MorphTestSupport#spawn} from {@code entry} with {@code rider} in it, discarded when the
     * test ends.
     */
    private static Mob shellFrom(GameTestHelper helper, MorphEntry entry, ServerPlayer rider) {
        Mob shell = MorphTestSupport.spawn(helper.getLevel(), entry, rider);
        if (shell == null) {
            throw helper.assertionException("setup: the shell was built");
        }
        MorphTestSupport.adopt(rider, shell);
        GameTestSupport.whenDone(helper, shell::discard);
        return shell;
    }

    /** A wolf shell built by {@link MorphTestSupport#spawn} with {@code rider} in it, discarded when the test ends. */
    private static Mob wolfShell(GameTestHelper helper, ServerPlayer rider) {
        return shellFrom(helper, MorphEntry.of(plain(helper, EntityTypes.WOLF)), rider);
    }

    /** Sets the server to Peaceful until the test ends. The difficulty is global: only a test alone in its batch. */
    private static void peaceful(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        Difficulty saved = helper.getLevel().getDifficulty();
        GameTestSupport.whenDone(helper, () -> server.setDifficulty(saved, true));
        server.setDifficulty(Difficulty.PEACEFUL, true);
    }

    /**
     * When a shell is spawned for a player from a wolf's entry, the player should be in it and steer it, and the shell
     * should be marked, persistent, without goals, tame to that player and facing the way the player faced.
     *
     * <p>Method under test: {@link MorphTestSupport#spawn} and {@link Shells#apply}
     *
     * <p>Morph spec §2.3, §6.2, §14 (Shell).
     */
    static void spawnBuildsAShellItsRiderOwnsAndSteers(GameTestHelper helper) {
        // Arrange
        ServerPlayer rider = player(helper);
        MockPlayers.moveTo(helper, rider, MorphTestSupport.HANG, 90.0F);

        // Act
        Mob shell = wolfShell(helper, rider);

        // Assert
        helper.assertValueEqual(shell.getYRot(), 90.0F, "it faces where the player faced");
        helper.assertTrue(Shells.isShell(shell), "the mob is marked as a shell");
        helper.assertTrue(shell.equals(rider.getVehicle()), "the player is in it");
        helper.assertTrue(rider.equals(shell.getControllingPassenger()), "and steers it");
        helper.assertTrue(shell.isPersistenceRequired(), "it is persistent");
        helper.assertTrue(shell.goalSelector.getAvailableGoals().isEmpty(), "it has no goals");
        helper.assertTrue(shell.targetSelector.getAvailableGoals().isEmpty(), "and no target goals");
        helper.assertTrue(
                shell instanceof Wolf wolf
                        && wolf.isTame()
                        && wolf.getOwnerReference() != null
                        && rider.getUUID().equals(wolf.getOwnerReference().getUUID()),
                "a wolf shell is tame to its rider");
        helper.assertTrue(
                rider.position().distanceTo(helper.absoluteVec(MorphTestSupport.HANG)) < 2.0,
                "it is where the player stood");
        helper.succeed();
    }

    /**
     * When a zombie that can pick up items and has a target is set up as a shell, it should no longer pick up items
     * and should have no target and no goals, and should be persistent although it was built without persistence. A
     * second call is safe but not observable here.
     *
     * <p>Method under test: {@link Shells#apply}
     *
     * <p>Morph spec §14 (Shell).
     */
    static void applyClearsWhatTheKindWouldDo(GameTestHelper helper) {
        // Arrange
        Zombie zombie = helper.spawnEntity(EntityTypes.ZOMBIE, MorphTestSupport.HANG)
                .requirePersistence(false)
                .spawn();
        zombie.setNoAi(true);
        zombie.setNoGravity(true);
        GameTestSupport.whenDone(helper, zombie::discard);
        helper.assertFalse(zombie.isPersistenceRequired(), "setup: the zombie is not persistent");
        zombie.setCanPickUpLoot(true);
        zombie.setTarget(player(helper));
        helper.assertTrue(zombie.canPickUpLoot(), "setup: the zombie can pick up items");
        helper.assertTrue(zombie.getTarget() != null, "setup: the zombie has a target");
        helper.assertFalse(zombie.goalSelector.getAvailableGoals().isEmpty(), "setup: the zombie has goals");

        // Act
        Shells.apply(zombie);
        Shells.apply(zombie);

        // Assert
        helper.assertFalse(zombie.canPickUpLoot(), "it cannot pick up items");
        helper.assertTrue(zombie.getTarget() == null, "it has no target");
        helper.assertTrue(zombie.isPersistenceRequired(), "it is persistent");
        helper.assertTrue(zombie.goalSelector.getAvailableGoals().isEmpty(), "it has no goals");
        helper.succeed();
    }

    /**
     * When a shell is saved and the save is loaded into the level, the loaded mob should be set up again: a rebuilt
     * mob has its kind's goals back until the set-up runs.
     *
     * <p>Method under test: {@link Shells#onJoin}
     *
     * <p>Morph spec §14 (Shell: "runs at creation and on every EntityJoinLevelEvent").
     */
    static void aLoadedShellIsSetUpAgain(GameTestHelper helper) {
        // Arrange
        ServerPlayer rider = player(helper);
        Mob shell = wolfShell(helper, rider);
        Mob copy = (Mob) GameTestSupport.reloaded(helper.getLevel(), shell);
        helper.assertFalse(copy.goalSelector.getAvailableGoals().isEmpty(), "setup: a rebuilt wolf has its goals back");
        Shells.release(rider);

        // Act
        helper.assertTrue(helper.getLevel().addFreshEntity(copy), "setup: the copy joins the level");
        GameTestSupport.whenDone(helper, copy::discard);

        // Assert
        helper.assertTrue(Shells.isShell(copy), "the copy is a shell");
        helper.assertTrue(copy.goalSelector.getAvailableGoals().isEmpty(), "joining the level set it up again");
        helper.succeed();
    }

    /**
     * When a rider is saved, logs out and its save is loaded again, the shell should be in the save, gone from the
     * level after the logout, and back after the login as the same mob with the player in it and steering it.
     *
     * <p>Method under test: {@link Shells#onMount} and {@link Shells#onJoin}, through vanilla's
     * {@code saveWithoutId} and {@code loadAndSpawnParentVehicle}
     *
     * <p>Morph spec §6.16.
     */
    static void logoutSavesTheShellAndLoginRebuildsIt(GameTestHelper helper) {
        // Arrange
        ServerLevel level = helper.getLevel();
        ServerPlayer rider = player(helper);
        Mob shell = wolfShell(helper, rider);
        UUID id = shell.getUUID();
        CompoundTag saved = savedPlayer(rider);
        helper.assertTrue(saved.contains("RootVehicle"), "the player's save holds the shell");

        // Act: what a logout does to a riding player (docs/api-notes.md §29)
        rider.disconnect();
        rider.stopRiding();
        shell.getPassengersAndSelf().forEach(entity -> entity.setRemoved(Entity.RemovalReason.UNLOADED_WITH_PLAYER));
        helper.assertTrue(rider.getVehicle() == null && shell.isRemoved(), "after the logout the shell is gone");
        // Act: what a login does after placing the player
        rider.loadAndSpawnParentVehicle(
                TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), saved));
        // rider.disconnect() leaves this instance "disconnected"; a real login is a new ServerPlayer, so do not assert
        // dismount rules on it.

        // Assert
        Mob again = Shells.shellOf(rider);
        if (again == null) {
            throw helper.assertionException("after the login the player is in a shell again");
        }
        GameTestSupport.whenDone(helper, again::discard);
        helper.assertValueEqual(again.getUUID(), id, "the same shell");
        helper.assertTrue(rider.equals(again.getControllingPassenger()), "the player steers it");
        helper.assertTrue(again.goalSelector.getAvailableGoals().isEmpty(), "and it was set up again");
        helper.succeed();
    }

    /**
     * When a player's save names a shell whose UUID is already in the level with nobody in it (the crash case: the
     * shell saved twice), loading the save should not add a second shell, the player should not be riding, and the
     * riderless shell should be discarded by its next tick.
     *
     * <p>Method under test: vanilla's {@code loadAndSpawnParentVehicle}, with {@link Shells#onShellTick}
     *
     * <p>Morph spec §16 (step 1: "a crash with the shell saved twice"), §17.
     */
    static void aShellAlreadyInTheLevelIsNotLoadedTwice(GameTestHelper helper) {
        // Arrange
        ServerLevel level = helper.getLevel();
        ServerPlayer rider = player(helper);
        Mob shell = wolfShell(helper, rider);
        UUID id = shell.getUUID();
        CompoundTag saved = savedPlayer(rider);
        rider.disconnect(); // lets the dismount through, as a logout does
        rider.stopRiding(); // the shell stays in the level with nobody in it: the stale chunk copy
        MorphTestSupport.forget(rider);

        // Act
        rider.loadAndSpawnParentVehicle(
                TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), saved));

        // Assert
        helper.assertTrue(rider.getVehicle() == null, "vanilla dropped the saved copy: the player is not riding");
        AABB near = shell.getBoundingBox().inflate(8.0);
        helper.assertValueEqual(
                level.getEntitiesOfClass(
                                Wolf.class, near, wolf -> wolf.getUUID().equals(id))
                        .size(),
                1,
                "wolves with the shell's id");
        helper.startSequence()
                .thenExecuteAfter(2, () -> helper.assertTrue(shell.isRemoved(), "the riderless shell is discarded"))
                .thenSucceed();
    }

    /**
     * When two riders each get a shell from one wolf's entry, next to the collected wolf, all three should be in the
     * level under three different UUIDs, both shells should be marked, and each rider should be in its own shell.
     *
     * <p>Method under test: {@link MorphTestSupport#spawn}
     *
     * <p>Morph spec §16 ("two shells of one kind next to the collected mob").
     */
    static void twoShellsOfOneKindHaveTheirOwnIds(GameTestHelper helper) {
        // Arrange
        ServerLevel level = helper.getLevel();
        Wolf wolf = plain(helper, EntityTypes.WOLF);
        MorphEntry entry = MorphEntry.of(wolf);
        ServerPlayer riderA = player(helper);
        ServerPlayer riderB = player(helper);

        // Act
        Mob first = shellFrom(helper, entry, riderA);
        Mob second = shellFrom(helper, entry, riderB);

        // Assert
        helper.assertValueEqual(
                new HashSet<>(List.of(wolf.getUUID(), first.getUUID(), second.getUUID())).size(),
                3,
                "different UUIDs among the three");
        for (Mob mob : List.of(wolf, first, second)) {
            helper.assertTrue(mob.equals(level.getEntity(mob.getUUID())), "each one is in the level under its own id");
        }
        helper.assertTrue(Shells.isShell(first) && Shells.isShell(second), "both are marked");
        helper.assertFalse(Shells.isShell(wolf), "the collected wolf is not");
        helper.assertTrue(first.equals(Shells.shellOf(riderA)), "the first rider is in the first shell");
        helper.assertTrue(second.equals(Shells.shellOf(riderB)), "the second rider is in the second shell");
        helper.succeed();
    }

    /** {@code player}'s saved data, as written to the player file. */
    private static CompoundTag savedPlayer(ServerPlayer player) {
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, player.registryAccess());
        player.saveWithoutId(output);
        return output.buildResult();
    }

    /**
     * When the server is on Peaceful and the despawn check runs for a zombie shell and for a plain zombie, the shell
     * should be kept (vanilla discards even a persistent monster on Peaceful) and the plain zombie should be removed.
     *
     * <p>Method under test: {@link Shells#onDespawn}, through {@code Mob.checkDespawn}
     *
     * <p>Sets the server difficulty, which is global, so it runs alone in the {@code peaceful_shell_despawn} batch; the
     * difficulty is restored through {@code whenDone}.
     *
     * <p>Morph spec §14 (Shell: "no natural despawn").
     */
    static void aShellNeverDespawns(GameTestHelper helper) {
        // Arrange
        Zombie shell = MorphTestSupport.shell(helper, EntityTypes.ZOMBIE);
        MorphTestSupport.rider(helper, shell);
        Zombie zombie = plain(helper, EntityTypes.ZOMBIE);
        peaceful(helper);

        // Act
        shell.checkDespawn();
        zombie.checkDespawn();

        // Assert
        helper.assertFalse(shell.isRemoved(), "the despawn check keeps a shell on Peaceful");
        helper.assertTrue(zombie.isRemoved(), "a plain zombie is removed on Peaceful, so the check is real");
        helper.succeed();
    }

    /**
     * When the server is on Peaceful and a shell is spawned from a zombie's entry, no shell should be built, nothing
     * should be left in the level near the rider, and the rider should ride nothing.
     *
     * <p>Method under test: {@link MorphTestSupport#spawn}
     *
     * <p>Sets the server difficulty, which is global, so it runs alone in the {@code peaceful_shell_spawn} batch; the
     * difficulty is restored through {@code whenDone}.
     *
     * <p>Morph spec §6.2.
     */
    static void spawnBuildsNothingForAMonsterOnPeaceful(GameTestHelper helper) {
        // Arrange
        ServerLevel level = helper.getLevel();
        ServerPlayer rider = player(helper);
        MorphEntry entry = MorphEntry.of(plain(helper, EntityTypes.ZOMBIE)); // built before Peaceful: create refuses
        peaceful(helper);

        // Act
        Mob shell = MorphTestSupport.spawn(level, entry, rider);

        // Assert
        helper.assertTrue(shell == null, "no shell is built for a monster on Peaceful");
        helper.assertTrue(rider.getVehicle() == null, "the rider rides nothing");
        helper.assertTrue(
                level.getEntitiesOfClass(Zombie.class, rider.getBoundingBox().inflate(8.0), Shells::isShell)
                        .isEmpty(),
                "no zombie shell is left in the level");
        helper.succeed();
    }

    /**
     * When a shell and a plain zombie would drop items and experience, the shell's should be canceled and the plain
     * zombie's should stand. The events are posted through the hooks vanilla calls, not by a real death (a real kill
     * would be passed to the rider, docs/api-notes.md §29, Damage), so this pins the handlers and not the death path.
     *
     * <p>Method under test: {@link Shells#onDrops} and {@link Shells#onExperience}
     *
     * <p>Morph spec §7.2, §14 (Shell).
     */
    static void aShellDropsNothingAndGivesNoExperience(GameTestHelper helper) {
        // Arrange
        Zombie shell = MorphTestSupport.shell(helper, EntityTypes.ZOMBIE);
        MorphTestSupport.rider(helper, shell);
        Zombie zombie = plain(helper, EntityTypes.ZOMBIE);
        DamageSource source = helper.getLevel().damageSources().generic();

        // Act
        boolean shellDropsCanceled = CommonHooks.onLivingDrops(shell, source, List.of(), false);
        boolean zombieDropsCanceled = CommonHooks.onLivingDrops(zombie, source, List.of(), false);
        int shellXp = EventHooks.getExperienceDrop(shell, null, 5);
        int zombieXp = EventHooks.getExperienceDrop(zombie, null, 5);

        // Assert
        helper.assertTrue(shellDropsCanceled, "a shell's drops are canceled");
        helper.assertFalse(zombieDropsCanceled, "a plain zombie's drops stand");
        helper.assertValueEqual(shellXp, 0, "a shell's experience");
        helper.assertValueEqual(zombieXp, 5, "a plain zombie's experience");
        helper.succeed();
    }

    /**
     * When another player clicks a pig shell with shears and then with a lead, nothing should happen and each click
     * should pass; the same clicks shear a plain sheep and leash a plain pig.
     *
     * <p>Method under test: {@link ShellClicks#onClick}
     *
     * <p>Morph spec §14 (Shell: "cannot be leashed, bred, ridden by others").
     */
    static void clickingAShellDoesNothing(GameTestHelper helper) {
        // Arrange
        Pig pigShell = MorphTestSupport.shell(helper, EntityTypes.PIG);
        MorphTestSupport.rider(helper, pigShell);
        Sheep sheep = plain(helper, EntityTypes.SHEEP);
        Pig pig = plain(helper, EntityTypes.PIG);
        ServerPlayer other = player(helper); // within lead range of the plain pig

        // Act
        GameTestSupport.hold(other, new ItemStack(Items.SHEARS));
        InteractionResult shearsOnPigShell = other.interactOn(pigShell, InteractionHand.MAIN_HAND, Vec3.ZERO);
        other.interactOn(sheep, InteractionHand.MAIN_HAND, Vec3.ZERO);
        GameTestSupport.hold(other, new ItemStack(Items.LEAD));
        InteractionResult onPigShell = other.interactOn(pigShell, InteractionHand.MAIN_HAND, Vec3.ZERO);
        other.interactOn(pig, InteractionHand.MAIN_HAND, Vec3.ZERO);

        // Assert
        helper.assertTrue(sheep.isSheared(), "setup: the same click shears a plain sheep");
        helper.assertValueEqual(shearsOnPigShell, InteractionResult.PASS, "the shears on the pig shell");
        helper.assertTrue(pig.isLeashed(), "setup: the same click leashes a plain pig");
        helper.assertFalse(pigShell.isLeashed(), "the pig shell was not leashed");
        helper.assertValueEqual(onPigShell, InteractionResult.PASS, "the click on the pig shell");
        helper.succeed();
    }

    /**
     * When vanilla asks whether a zombie shell may convert to a drowned, the answer should be no; a plain zombie may.
     * The question is asked through the hook vanilla calls, not by a zombie that stays under water, so this pins the
     * handler and not the conversion itself.
     *
     * <p>Method under test: {@link Shells#onConversion}
     *
     * <p>Morph spec §14 (Shell: "or converted").
     */
    static void aShellDoesNotConvert(GameTestHelper helper) {
        // Arrange
        Zombie shell = MorphTestSupport.shell(helper, EntityTypes.ZOMBIE);
        MorphTestSupport.rider(helper, shell);
        Zombie zombie = plain(helper, EntityTypes.ZOMBIE);

        // Act
        boolean shellMay = EventHooks.canLivingConvert(shell, EntityTypes.DROWNED, timer -> {});
        boolean zombieMay = EventHooks.canLivingConvert(zombie, EntityTypes.DROWNED, timer -> {});

        // Assert
        helper.assertFalse(shellMay, "a shell does not convert");
        helper.assertTrue(zombieMay, "a plain zombie may");
        helper.succeed();
    }

    /**
     * When a shell is spawned from a horse's entry, the horse should be tame to its rider.
     *
     * <p>Method under test: {@link MorphTestSupport#spawn}
     *
     * <p>Morph spec §2.3.
     */
    static void spawnMakesAHorseShellTameToItsRider(GameTestHelper helper) {
        // Arrange
        ServerPlayer rider = player(helper);

        // Act
        Mob shell = shellFrom(helper, MorphEntry.of(plain(helper, EntityTypes.HORSE)), rider);

        // Assert
        helper.assertTrue(
                shell instanceof AbstractHorse horse
                        && horse.isTamed()
                        && horse.getOwnerReference() != null
                        && rider.getUUID().equals(horse.getOwnerReference().getUUID()),
                "a horse shell is tame to its rider");
        helper.succeed();
    }

    /**
     * When a shell is spawned through {@link MorphTestSupport#spawn} from an entry of each registered kind that has
     * attributes (the player excluded), each kind should build a shell that is marked and has the rider in it, except
     * the kinds that are not mobs, which should be exactly the recorded list. The report is logged for
     * docs/api-notes.md §29.
     *
     * <p>Method under test: {@link MorphTestSupport#spawn}, for every kind
     *
     * <p>Morph spec §16 (step 1: "every registered living kind builds a shell that steers").
     */
    static void everyKindBuildsAShell(GameTestHelper helper) {
        // Arrange
        ServerPlayer rider = player(helper);
        GameTestSupport.whenDone(helper, () -> Shells.release(rider));
        List<EntityType<?>> kinds = BuiltInRegistries.ENTITY_TYPE.stream()
                .filter(DefaultAttributes::hasSupplier)
                .filter(type -> !EntityTypes.PLAYER.equals(type))
                .sorted(Comparator.comparing(type -> EntityType.getKey(type).toString()))
                .toList();
        Set<String> notBuilt = new TreeSet<>();

        // Act
        for (EntityType<?> type : kinds) {
            String id = EntityType.getKey(type).toString();
            Mob shell = MorphTestSupport.spawn(helper.getLevel(), new MorphEntry(type, new CompoundTag()), rider);
            if (shell == null) {
                notBuilt.add(id);
                continue;
            }
            if (!shell.equals(Shells.shellOf(rider)) || !Shells.isShell(shell)) {
                throw helper.assertionException(id + " builds a shell that is not marked or has no rider in it");
            }
            // Lets the rider out and discards the shell, so the next kind starts clean.
            Shells.release(rider);
        }

        // Assert
        LOGGER.info(
                "Kinds that build a shell: {} of {}; not built: {}",
                kinds.size() - notBuilt.size(),
                kinds.size(),
                notBuilt);
        helper.assertValueEqual(notBuilt, NOT_BUILT, "the kinds that build no shell");
        helper.succeed();
    }

    /**
     * When a player who is hunted by a goal-based mob (a zombie) and by a brain mob (a hoglin) morphs, should leave
     * both with no target: a canceled change of target keeps the old one, so without this they would walk up and hit a
     * rider that refuses every hit. A mob that hunts someone else keeps its target, and the shell is not made their
     * target.
     *
     * <p>Method under test: {@link MorphTestSupport#spawn}
     *
     * <p>Morph spec §6.11, §6.15.
     */
    static void spawnDropsTheTargetOfAMobHuntingTheRider(GameTestHelper helper) {
        // Arrange
        ServerPlayer rider = player(helper);
        ServerPlayer other = player(helper);
        GameTestSupport.whenDone(helper, other::discard);
        Zombie zombie = plain(helper, EntityTypes.ZOMBIE);
        zombie.setTarget(rider);
        Hoglin hoglin = plain(helper, EntityTypes.HOGLIN);
        hoglin.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, rider);
        Zombie bystander = plain(helper, EntityTypes.ZOMBIE);
        bystander.setTarget(other);
        helper.assertTrue(rider.equals(zombie.getTarget()), "setup: the zombie hunts the rider");
        helper.assertTrue(rider.equals(hoglin.getTarget()), "setup: the hoglin hunts the rider");
        helper.assertTrue(other.equals(bystander.getTarget()), "setup: the other zombie hunts the other player");

        // Act
        Mob shell = wolfShell(helper, rider);

        // Assert
        helper.assertTrue(zombie.getTarget() == null, "the zombie no longer hunts the rider, nor the shell");
        helper.assertTrue(hoglin.getTarget() == null, "the hoglin no longer hunts the rider, nor the shell");
        helper.assertTrue(
                !hoglin.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET), "its brain forgot the target too");
        helper.assertTrue(other.equals(bystander.getTarget()), "a mob that hunts someone else keeps its target");
        helper.assertTrue(shell.equals(rider.getVehicle()), "the rider is in the shell");
        helper.succeed();
    }

    /**
     * When a rider in a wolf shell is asked to swap to a kind that cannot be built (a zombie on Peaceful, whose entry
     * was made before the difficulty changed), should keep the wolf shell and stay in it: a refusal that is known
     * before anything is changed changes nothing. Spec §17: such a kind "is refused with a message".
     *
     * <p>Sets the server difficulty, which is global, so it runs alone in the {@code peaceful_shell_swap} batch; the
     * difficulty is restored through {@code whenDone}.
     *
     * <p>Method under test: {@link MorphTestSupport#spawn}
     *
     * <p>Morph spec §6.2, §17.
     */
    static void spawnKeepsTheCurrentShellWhenTheNewKindCannotBeBuilt(GameTestHelper helper) {
        // Arrange
        ServerPlayer rider = player(helper);
        Mob wolf = wolfShell(helper, rider);
        MorphEntry zombie = MorphEntry.of(plain(helper, EntityTypes.ZOMBIE)); // built before Peaceful: create refuses
        peaceful(helper);

        // Act
        Mob refused = MorphTestSupport.spawn(helper.getLevel(), zombie, rider);

        // Assert
        helper.assertTrue(refused == null, "no shell is built for a monster on Peaceful");
        helper.assertTrue(wolf.equals(rider.getVehicle()), "the rider is still in the wolf shell");
        helper.assertFalse(wolf.isRemoved(), "the wolf shell is still there");
        helper.succeed();
    }

    /**
     * When the level refuses the new shell ({@code EntityJoinLevelEvent} canceled for a marked mob), should answer
     * null, leave no shell in the level and leave the rider riding nothing.
     *
     * <p>Method under test: {@link MorphTestSupport#spawn}
     *
     * <p>Morph spec §6.2.
     */
    static void spawnBuildsNothingWhenTheLevelRefusesTheMob(GameTestHelper helper) {
        // Arrange
        ServerPlayer rider = player(helper);
        MorphEntry entry = MorphEntry.of(plain(helper, EntityTypes.WOLF));
        Consumer<EntityJoinLevelEvent> refuse = event -> {
            if (Shells.isShell(event.getEntity())) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, EntityJoinLevelEvent.class, refuse);
        GameTestSupport.whenDone(helper, () -> NeoForge.EVENT_BUS.unregister(refuse));

        // Act
        Mob shell = MorphTestSupport.spawn(helper.getLevel(), entry, rider);

        // Assert
        helper.assertTrue(shell == null, "no shell is answered");
        helper.assertTrue(rider.getVehicle() == null, "the rider rides nothing");
        helper.assertTrue(
                helper.getLevel()
                        .getEntitiesOfClass(Wolf.class, rider.getBoundingBox().inflate(8.0), Shells::isShell)
                        .isEmpty(),
                "no shell is in the level");
        helper.succeed();
    }

    /**
     * When something refuses the rider's mount ({@code EntityMountEvent} canceled for a shell), should answer null,
     * discard the shell it had added and leave the rider riding nothing.
     *
     * <p>Method under test: {@link MorphTestSupport#spawn}
     *
     * <p>Morph spec §6.2.
     */
    static void spawnDiscardsTheShellWhenTheMountIsRefused(GameTestHelper helper) {
        // Arrange
        ServerPlayer rider = player(helper);
        MorphEntry entry = MorphEntry.of(plain(helper, EntityTypes.WOLF));
        Consumer<EntityMountEvent> refuse = event -> {
            if (event.isMounting() && Shells.isShell(event.getEntityBeingMounted())) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, EntityMountEvent.class, refuse);
        GameTestSupport.whenDone(helper, () -> NeoForge.EVENT_BUS.unregister(refuse));

        // Act
        Mob shell = MorphTestSupport.spawn(helper.getLevel(), entry, rider);

        // Assert
        helper.assertTrue(shell == null, "no shell is answered");
        helper.assertTrue(rider.getVehicle() == null, "the rider rides nothing");
        helper.assertTrue(
                helper.getLevel()
                        .getEntitiesOfClass(Wolf.class, rider.getBoundingBox().inflate(8.0), Shells::isShell)
                        .isEmpty(),
                "the shell was discarded");
        helper.succeed();
    }

    /**
     * When a ghast, phantom or allay shell is built, and again when its save is loaded, the shell should have the
     * no-gravity flag. These kinds fly through {@code travelFlying}, which applies no gravity, so the flag changes no
     * steering; it exists because a dedicated server with {@code allow-flight=false} kicks a player whose vehicle
     * floats for 80 ticks unless the vehicle has it.
     *
     * <p>Method under test: {@link Shells#apply}, through {@link MorphTestSupport#spawn} and {@link Shells#onJoin}
     *
     * <p>Morph spec §14 (Special kinds); docs/api-notes.md §29, Floating vehicles.
     */
    static void aFloatingShellHasNoGravity(GameTestHelper helper, EntityType<? extends Mob> type) {
        // Arrange
        ServerPlayer rider = player(helper);
        Mob shell = shellFrom(helper, MorphEntry.of(plain(helper, type)), rider);

        // Act and assert: built
        helper.assertTrue(shell.isNoGravity(), "a new shell has no gravity");

        // Arrange: a rebuilt shell
        shell.setNoGravity(false);
        Mob copy = (Mob) GameTestSupport.reloaded(helper.getLevel(), shell);
        helper.assertFalse(copy.isNoGravity(), "setup: the save has the flag clear, so a rebuilt mob has gravity");
        Shells.release(rider);

        // Act
        helper.assertTrue(helper.getLevel().addFreshEntity(copy), "setup: the copy joins the level");
        GameTestSupport.whenDone(helper, copy::discard);

        // Assert
        helper.assertTrue(copy.isNoGravity(), "a rebuilt shell has no gravity again");
        helper.succeed();
    }

    /**
     * When a fully oxidized copper golem shell stands in air for {@value #STATUE_TICKS} of its own ticks, it should
     * stay a shell with its rider in it, while an oxidized golem beside it (the control, no shell) turns into a statue
     * in the same time: the vanilla roll that makes the statue ({@code CopperGolem.canTurnToStatue}, 0.58 percent a
     * tick) would discard the shell and drop its rider out. With no rule, a golem lasts that long with chance about
     * 4.8e-7, under one in a million, so neither a false pass nor a false failure is likely. The ticks are the mobs'
     * own {@code tick()} calls, made in a loop inside one test tick, not 2500 level ticks: the roll lives in
     * {@code tick()} (docs/api-notes.md §29, Copper golem statue), and 2500 level ticks in the shared batch would hold
     * every other test of the batch up.
     *
     * <p>Method under test: {@code ShellCopperGolemMixin} through {@link Shells#blocksStatue}
     *
     * <p>Morph spec §6.21, §14 (Special kinds).
     */
    static void aCopperGolemShellNeverTurnsIntoAStatue(GameTestHelper helper) {
        // Arrange
        CopperGolem shell = MorphTestSupport.shell(helper, EntityTypes.COPPER_GOLEM);
        shell.setWeatherState(WeatheringCopper.WeatherState.OXIDIZED);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        CopperGolem control = MorphTestSupport.plain(helper, EntityTypes.COPPER_GOLEM);
        control.setWeatherState(WeatheringCopper.WeatherState.OXIDIZED);
        control.setPos(control.getX() + 3.0, control.getY(), control.getZ());
        BlockPos statuePos = control.blockPosition();
        GameTestSupport.whenDone(
                helper, () -> helper.getLevel().setBlockAndUpdate(statuePos, Blocks.AIR.defaultBlockState()));

        // Act
        for (int tick = 0; tick < STATUE_TICKS; tick++) {
            shell.tick();
            if (!control.isRemoved()) {
                control.tick();
            }
        }

        // Assert
        helper.assertTrue(control.isRemoved(), "control: the golem with no shell turned into a statue");
        helper.assertFalse(shell.isRemoved(), "the shell is still there");
        helper.assertTrue(shell.equals(rider.getVehicle()), "the rider is still in it");
        helper.succeed();
    }

    /**
     * When a copper golem shell's next tarnish time has come, the shell should move one stage toward oxidized on its
     * next tick: the rule against statues leaves the weathering alone. (The wait is set to 0 through the save; a real
     * one is about 500 000 ticks.)
     *
     * <p>Method under test: {@code ShellCopperGolemMixin} through {@link Shells#blocksStatue}
     *
     * <p>Morph spec §6.21.
     */
    static void aCopperGolemShellStillTarnishes(GameTestHelper helper) {
        // Arrange
        CopperGolem golem = MorphTestSupport.plain(helper, EntityTypes.COPPER_GOLEM);
        CompoundTag data = GameTestSupport.saved(golem);
        data.putLong("next_weather_age", 0L);
        golem.load(TagValueInput.create(
                ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), data));
        Shells.mark(golem);
        MorphTestSupport.rider(helper, golem);
        helper.assertValueEqual(
                golem.getWeatherState(),
                WeatheringCopper.WeatherState.UNAFFECTED,
                "setup: the shell starts unaffected");

        // Act
        helper.runAfterDelay(2, () -> {
            // Assert
            helper.assertValueEqual(
                    golem.getWeatherState(), WeatheringCopper.WeatherState.EXPOSED, "the shell tarnished one stage");
            helper.succeed();
        });
    }

    /**
     * When a rider is released from a wolf shell, the rider should stand at the wolf's position (not on top of it or
     * at a dismount spot), at a player's width, and the wolf should be removed.
     *
     * <p>Method under test: {@link Shells#release}
     *
     * <p>Morph spec §7.2.
     */
    static void aReleasedRiderStandsAtTheShellsFeet(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        Vec3 feet = shell.position();

        // Act
        Shells.release(rider);

        // Assert
        helper.assertTrue(rider.position().distanceTo(feet) < 0.01, "the rider is at the shell's feet");
        helper.assertValueEqual(rider.getBbWidth(), 0.6F, "the player's width");
        helper.assertTrue(shell.isRemoved(), "the wolf is removed");
        helper.succeed();
    }

    /**
     * When a rider in an iron golem shell is spawned into a wolf, the wolf should stand where the golem stood.
     *
     * <p>Method under test: {@link MorphTestSupport#spawn}
     *
     * <p>Morph spec §6.2, §7.2.
     */
    static void aSecondShellStandsWhereTheFirstStood(GameTestHelper helper) {
        // Arrange
        ServerPlayer rider = player(helper);
        Mob golem = shellFrom(helper, MorphEntry.of(plain(helper, EntityTypes.IRON_GOLEM)), rider);
        Vec3 stood = golem.position();

        // Act
        Mob wolf = shellFrom(helper, MorphEntry.of(plain(helper, EntityTypes.WOLF)), rider);

        // Assert
        helper.assertTrue(wolf.position().distanceTo(stood) < 0.01, "the wolf stands where the golem stood");
        helper.succeed();
    }

    /**
     * When a player who has fallen 5 blocks becomes a wolf shell, the wolf should have fallen 5; when the wolf has
     * fallen 7 and the rider is released, the player should have fallen 7.
     *
     * <p>Method under test: {@link MorphTestSupport#spawn} and {@link Shells#release}
     *
     * <p>Morph spec §7.2.
     */
    static void theFallSoFarGoesAlong(GameTestHelper helper) {
        // Arrange
        ServerPlayer rider = player(helper);
        rider.fallDistance = 5.0;

        // Act
        Mob wolf = wolfShell(helper, rider);
        double inShell = wolf.fallDistance;
        wolf.fallDistance = 7.0;
        Shells.release(rider);

        // Assert
        helper.assertValueEqual(inShell, 5.0, "the shell's fall after the spawn");
        helper.assertValueEqual(rider.fallDistance, 7.0, "the player's fall after the release");
        helper.succeed();
    }

    /**
     * When a cow shell with a scale of a half is saved and loaded, the copy should be full height until it joins the
     * level, half height right after joining, and full height after its scale is cleared, with the saved data no longer
     * holding the scale modifier.
     *
     * <p>Method under test: {@link Shells#setScale}, {@link Shells#clearScale} and {@link Shells#onJoin}
     *
     * <p>Morph spec §6.3, §14 (Shell).
     */
    static void aScaledShellLoadsAtItsScale(GameTestHelper helper) {
        // Arrange
        Cow cow = MorphTestSupport.shell(helper, EntityTypes.COW);
        MorphTestSupport.rider(helper, cow);
        float full = cow.getBbHeight();
        Shells.setScale(cow, 0.5F);
        Cow copy = (Cow) GameTestSupport.reloaded(helper.getLevel(), cow);
        cow.discard();
        helper.assertTrue(
                Math.abs(copy.getBbHeight() - full) < 1.0e-3F, "setup: the copy is full height before it joins");

        // Act
        helper.getLevel().addFreshEntity(copy);
        GameTestSupport.whenDone(helper, copy::discard);

        // Assert
        helper.assertTrue(
                Math.abs(copy.getBbHeight() - full * 0.5F) < 1.0e-3F,
                "half height right after joining, got " + copy.getBbHeight());
        Shells.clearScale(copy);
        helper.assertTrue(Math.abs(copy.getBbHeight() - full) < 1.0e-3F, "full height after the clear");
        helper.assertFalse(
                GameTestSupport.saved(copy).toString().contains("spellcraft:morph_scale"),
                "the save no longer holds the scale modifier");
        helper.succeed();
    }

    /**
     * When a moved shell with a rider is told to its rider, exactly one vehicle-move packet should go out, at the
     * shell's position; a shell with no rider should send nothing and not throw.
     *
     * <p>Method under test: {@link Shells#tellRider}
     *
     * <p>Morph spec §6.3.
     */
    static void tellRiderSendsTheShellsPosition(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        Wolf empty = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        GameTestSupport.drainOutbound(rider);
        shell.setPos(shell.getX() + 0.5, shell.getY(), shell.getZ() + 0.25);

        // Act
        Shells.tellRider(shell);
        Shells.tellRider(empty);

        // Assert
        List<ClientboundMoveVehiclePacket> moves = GameTestSupport.drainOutbound(rider).stream()
                .filter(ClientboundMoveVehiclePacket.class::isInstance)
                .map(ClientboundMoveVehiclePacket.class::cast)
                .toList();
        helper.assertValueEqual(moves.size(), 1, "one move packet");
        helper.assertTrue(
                moves.get(0).movingTo().position().distanceTo(shell.position()) < 1.0e-6, "at the shell's position");
        helper.succeed();
    }

    /**
     * When something calls release for the rider while the shell is being discarded (a listener on the dismount), the
     * release should do nothing and not throw: the removal is already letting the rider go. The rider should end out
     * of the shell at full size, and a player in no shell should have its own position as its feet.
     *
     * <p>Method under test: {@link Shells#release} and {@link Shells#feetOf}
     *
     * <p>Morph spec §7.2.
     */
    static void aReleaseDuringARemovalIsHarmless(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        Consumer<EntityMountEvent> release = event -> {
            if (rider.equals(event.getEntityMounting())) {
                Shells.release(rider);
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, EntityMountEvent.class, release);
        GameTestSupport.whenDone(helper, () -> NeoForge.EVENT_BUS.unregister(release));

        // Act
        shell.discard();

        // Assert
        helper.assertTrue(rider.getVehicle() == null, "the rider is out");
        helper.assertValueEqual(rider.getBbHeight(), 1.8F, "full size, with no refresh by the test");
        helper.assertTrue(Shells.feetOf(rider).equals(rider.position()), "a player in no shell stands at its own feet");
        helper.succeed();
    }

    /**
     * When the mount's hearts are asked for, a wolf shell should answer no and a plain wolf yes: the food bar stays
     * for the rider, and a real mount keeps its hearts.
     *
     * <p>Method under test: {@code ShellHealthBarMixin} on {@code Entity.showVehicleHealth}
     *
     * <p>Morph spec §6.2; Morph Part 3 spec §9 (HUD).
     */
    static void aShellShowsNoMountHearts(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        Wolf plainWolf = plain(helper, EntityTypes.WOLF);

        // Act
        boolean shellShows = shell.showVehicleHealth();
        boolean plainShows = plainWolf.showVehicleHealth();

        // Assert
        helper.assertFalse(shellShows, "a shell shows no hearts");
        helper.assertTrue(plainShows, "a plain wolf does");
        helper.succeed();
    }
}
