package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.MorphTestSupport.morphed;
import static io.github.willrieske.spellcraft.gametest.MorphTestSupport.morpher;
import static io.github.willrieske.spellcraft.gametest.MorphTestSupport.plain;
import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import com.mojang.serialization.DataResult;
import io.github.willrieske.spellcraft.Spellcraft;
import io.github.willrieske.spellcraft.effect.ModEffects;
import io.github.willrieske.spellcraft.evoking.FreeSpots;
import io.github.willrieske.spellcraft.evoking.ModEntities;
import io.github.willrieske.spellcraft.morph.MorphAttachments;
import io.github.willrieske.spellcraft.morph.MorphBody;
import io.github.willrieske.spellcraft.morph.MorphEntry;
import io.github.willrieske.spellcraft.morph.MorphNetwork;
import io.github.willrieske.spellcraft.morph.MorphRequest;
import io.github.willrieske.spellcraft.morph.MorphState;
import io.github.willrieske.spellcraft.morph.Morphing;
import io.github.willrieske.spellcraft.morph.Shells;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.cubemob.Slime;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * Turning a player into a library mob and back: the request, the way in and out, death and the per-tick check (Morph
 * Part 3 spec §5, §7).
 */
final class MorphingGameTests {
    private static final Identifier WOLF = EntityType.getKey(EntityTypes.WOLF);

    private static final Identifier COW = EntityType.getKey(EntityTypes.COW);

    /** How close to the test's players a mob must join for a test's listener to act on it. */
    private static final double NEAR = 8.0;

    private MorphingGameTests() {}

    /** Registers every test of this class; {@code SpellcraftGameTests} calls it once. */
    static void registerAll() {
        add("a_request_for_an_owned_kind_makes_a_shell", MorphingGameTests::aRequestForAnOwnedKindMakesAShell);
        add("requests_that_must_be_ignored", MorphingGameTests::requestsThatMustBeIgnored);
        add("a_forged_request_changes_nothing", MorphingGameTests::aForgedRequestChangesNothing);
        add("health_keeps_its_share", MorphingGameTests::healthKeepsItsShare);
        add("a_size_one_slime_and_back_does_not_heal", MorphingGameTests::aSizeOneSlimeAndBackDoesNotHeal);
        add("a_lift_survives_a_change_of_kind", MorphingGameTests::aLiftSurvivesAChangeOfKind);
        add("healing_between_counts_after_a_lift", MorphingGameTests::healingBetweenCountsAfterALift);
        add("a_state_saved_before_the_lift_loads", MorphingGameTests::aStateSavedBeforeTheLiftLoads);
        add("a_saved_lift_and_removed_effects_survive", MorphingGameTests::aSavedLiftAndRemovedEffectsSurvive);
        add("a_saved_kind_that_is_gone_is_repaired", MorphingGameTests::aSavedKindThatIsGoneIsRepaired);
        add(
                "a_saved_change_with_a_field_missing_is_repaired",
                MorphingGameTests::aSavedChangeWithAFieldMissingIsRepaired);
        add("a_bad_saved_lift_reads_as_zero", MorphingGameTests::aBadSavedLiftReadsAsZero);
        add(
                "a_saved_change_that_was_lost_beside_a_scaled_shell_changes_back",
                MorphingGameTests::aLostChangeBesideAScaledShellChangesBack);
        add("a_player_on_a_horse_morphs", MorphingGameTests::aPlayerOnAHorseMorphs);
        add("a_mount_that_will_not_let_go_refuses_the_morph", MorphingGameTests::aMountThatWillNotLetGoRefusesTheMorph);
        add("a_shell_gives_its_natural_armor", MorphingGameTests::aShellGivesItsNaturalArmor);
        add("an_immune_effect_goes", MorphingGameTests::anImmuneEffectGoes);
        add("mob_to_mob_replaces_the_shell", MorphingGameTests::mobToMobReplacesTheShell);
        add("a_swap_while_morphed_changes_the_entry_only", MorphingGameTests::aSwapWhileMorphedChangesTheEntryOnly);
        add("changing_back_leaves_smoke", MorphingGameTests::changingBackLeavesSmoke);
        add("changing_back_in_a_gap_finds_a_free_spot", MorphingGameTests::changingBackInAGapFindsAFreeSpot);
        add("losing_morphation_changes_back", MorphingGameTests::losingMorphationChangesBack);
        add("a_lost_shell_changes_back", MorphingGameTests::aLostShellChangesBack);
        add("a_spectator_is_let_out", MorphingGameTests::aSpectatorIsLetOut);
        add("a_rider_without_a_state_is_let_out", MorphingGameTests::aRiderWithoutAStateIsLetOut);
        add("a_shell_of_another_kind_changes_back", MorphingGameTests::aShellOfAnotherKindChangesBack);
        add("a_refused_shell_after_a_mob_changes_back", MorphingGameTests::aRefusedShellAfterAMobChangesBack);
        add("an_unreadable_old_shape_is_dropped", MorphingGameTests::anUnreadableOldShapeIsDropped);
        add("a_modifier_without_a_state_goes", MorphingGameTests::aModifierWithoutAStateGoes);
        add("a_save_and_load_keeps_health_above_twenty", MorphingGameTests::aSaveAndLoadKeepsHealthAboveTwenty);
        add(
                "a_player_is_not_alive_when_the_death_event_comes",
                MorphingGameTests::aPlayerIsNotAliveWhenTheDeathEventComes);
        add("a_death_stays_a_death", MorphingGameTests::aDeathStaysADeath);
        add("kill_and_starvation_kill_too", MorphingGameTests::killAndStarvationKillToo);
        add(
                "a_killed_shell_leaves_the_dead_player_at_its_feet",
                MorphingGameTests::aKilledShellLeavesTheDeadPlayerAtItsFeet);
        add("a_morph_ended_by_the_check_keeps_the_fall", MorphingGameTests::aMorphEndedByTheCheckKeepsTheFall);
        FangGameTests.addPadded(
                "peaceful_morphing",
                "morphing_a_monster_on_peaceful_is_refused",
                MorphingGameTests::aMonsterOnPeacefulIsRefused);
    }

    /** Registers {@code body} as the padded test {@code morphing_<name>}, in the shared batch. */
    private static void add(String name, Consumer<GameTestHelper> body) {
        FangGameTests.addPadded(SHARED, "morphing_" + name, body);
    }

    /** An entry of a mob of {@code type} with {@code name} as its name tag (none when null). */
    private static MorphEntry entry(GameTestHelper helper, EntityType<? extends Mob> type, String name) {
        Mob mob = plain(helper, type);
        if (name != null) {
            mob.setCustomName(Component.literal(name));
        }
        return MorphEntry.of(mob);
    }

    /** Puts {@code entry} in the library of {@code player}. */
    private static void own(ServerPlayer player, MorphEntry entry) {
        player.getData(MorphAttachments.LIBRARY).put(entry);
    }

    /** The smoke clouds in the test's area. */
    private static List<AreaEffectCloud> clouds(GameTestHelper helper) {
        AABB area = AABB.ofSize(helper.absoluteVec(MorphTestSupport.HANG), 24.0, 24.0, 24.0);
        return helper.getLevel().getEntitiesOfClass(AreaEffectCloud.class, area);
    }

    /** Makes sure every smoke cloud the test leaves is gone when it ends. */
    private static void sweepClouds(GameTestHelper helper) {
        GameTestSupport.whenDone(helper, () -> clouds(helper).forEach(Entity::discard));
    }

    private static boolean isMorphed(ServerPlayer player) {
        return player.getExistingData(MorphAttachments.MORPH_STATE).isPresent()
                || Shells.shellOf(player) != null
                || MorphBody.isWorn(player);
    }

    /** Asserts the player is entirely themself: no state, no shell, no borrowed body, full player size. */
    private static void assertThemself(GameTestHelper helper, ServerPlayer player, String when) {
        helper.assertTrue(player.getExistingData(MorphAttachments.MORPH_STATE).isEmpty(), when + ": no morph state");
        helper.assertTrue(Shells.shellOf(player) == null, when + ": in no shell");
        helper.assertFalse(MorphBody.isWorn(player), when + ": no borrowed health");
        helper.assertValueEqual(player.getMaxHealth(), 20.0F, when + ": full health");
        helper.assertValueEqual(player.getBbHeight(), 1.8F, when + ": a player's height");
    }

    /**
     * When a player with Morphation asks for a kind that is in the library, should be in a shell of that kind, built
     * from the entry (its name tag kept), owned by the player, with a morph state of that kind and a change at tick 0.
     *
     * <p>Method under test: {@link Morphing#request}
     *
     * <p>Morph spec §6.1; Morph Part 3 spec §5.
     */
    static void aRequestForAnOwnedKindMakesAShell(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = morpher(helper);
        own(player, entry(helper, EntityTypes.WOLF, "Rex"));

        // Act
        Morphing.request(player, Optional.of(WOLF));

        // Assert
        Mob shell = Shells.shellOf(player);
        helper.assertTrue(shell instanceof Wolf, "the player is in a wolf shell");
        GameTestSupport.whenDone(helper, shell::discard);
        helper.assertValueEqual(shell.getCustomName().getString(), "Rex", "the shell has the entry's name");
        helper.assertTrue(((Wolf) shell).isOwnedBy(player), "the player owns the shell");
        MorphState state = player.getExistingData(MorphAttachments.MORPH_STATE).orElse(null);
        helper.assertTrue(state != null, "the player has a morph state");
        helper.assertTrue(state.kind().equals(EntityTypes.WOLF), "of the wolf kind");
        helper.assertTrue(state.change().isPresent() && state.change().get().ticks() == 0, "with a change at tick 0");
        helper.succeed();
    }

    /**
     * When a request names an id that is no kind, or a kind the player does not own, should the player stay
     * themself, and a request that names an owned kind should morph them (the network handler reaches
     * {@code Morphing.request}).
     *
     * <p>Method under test: {@link MorphNetwork#handle}
     *
     * <p>Morph spec §4.10; Morph Part 3 spec §9.
     */
    static void aForgedRequestChangesNothing(GameTestHelper helper) {
        // Arrange
        sweepClouds(helper);
        ServerPlayer player = morpher(helper);
        own(player, entry(helper, EntityTypes.WOLF, null));

        // Act
        MorphNetwork.handle(player, new MorphRequest(Optional.of(Spellcraft.id("no_such_mob"))));
        MorphNetwork.handle(player, new MorphRequest(Optional.of(COW)));

        // Assert
        helper.assertFalse(isMorphed(player), "an unknown id and an unowned kind change nothing");
        MorphNetwork.handle(player, new MorphRequest(Optional.of(WOLF)));
        helper.assertTrue(isMorphed(player), "the same handler morphs for an owned kind");
        helper.succeed();
    }

    /**
     * When a request cannot be honored (no Morphation, a spectator, a kind the library lacks, an unknown id, the shape
     * the player already has, a change that is running, a sleeper, a kind nobody may morph into, or Yourself with no
     * state), should change nothing.
     *
     * <p>Method under test: {@link Morphing#request}
     *
     * <p>Morph spec §6.1; Morph Part 3 spec §5.
     */
    static void requestsThatMustBeIgnored(GameTestHelper helper) {
        // Arrange
        sweepClouds(helper);
        MorphEntry wolf = entry(helper, EntityTypes.WOLF, null);
        ServerPlayer noEffect = MorphTestSupport.player(helper);
        GameTestSupport.whenDone(helper, noEffect::discard);
        own(noEffect, wolf);
        ServerPlayer spectator = morpher(helper);
        own(spectator, wolf);
        spectator.setGameMode(GameType.SPECTATOR);
        ServerPlayer lacking = morpher(helper);
        own(lacking, wolf);
        ServerPlayer unknown = morpher(helper);
        own(unknown, wolf);
        ServerPlayer forbidden = morpher(helper);
        own(forbidden, new MorphEntry(ModEntities.BOUND_VEX.get(), new CompoundTag()));
        ServerPlayer yourself = morpher(helper);
        ServerPlayer sleeper = morpher(helper);
        own(sleeper, wolf);
        BlockPos foot = BlockPos.containing(MorphTestSupport.HANG).offset(2, 0, 0);
        BlockPos head = foot.north();
        helper.setBlock(foot, Blocks.BED.pick(DyeColor.RED).defaultBlockState().setValue(BedBlock.PART, BedPart.FOOT));
        helper.setBlock(head, Blocks.BED.pick(DyeColor.RED).defaultBlockState().setValue(BedBlock.PART, BedPart.HEAD));
        GameTestSupport.whenDone(helper, () -> {
            helper.setBlock(foot, Blocks.AIR);
            helper.setBlock(head, Blocks.AIR);
        });
        helper.assertTrue(sleeper.startSleeping(helper.absolutePos(foot)), "setup: the bed takes a sleeper");
        ServerPlayer same = morpher(helper);
        own(same, wolf);
        own(same, entry(helper, EntityTypes.COW, null));
        Mob sameShell = morphed(helper, same, wolf);
        ServerPlayer changing = morpher(helper);
        own(changing, wolf);
        own(changing, entry(helper, EntityTypes.COW, null));
        helper.assertTrue(Morphing.morph(changing, wolf), "setup: the change starts");
        Mob changingShell = Shells.shellOf(changing);

        // Act
        Morphing.request(noEffect, Optional.of(WOLF));
        Morphing.request(spectator, Optional.of(WOLF));
        Morphing.request(lacking, Optional.of(COW));
        Morphing.request(unknown, Optional.of(Spellcraft.id("no_such_mob")));
        Morphing.request(forbidden, Optional.of(EntityType.getKey(ModEntities.BOUND_VEX.get())));
        Morphing.request(yourself, Optional.empty());
        Morphing.request(sleeper, Optional.of(WOLF));
        Morphing.request(same, Optional.of(WOLF));
        Morphing.request(changing, Optional.of(COW));

        // Assert
        Map<String, ServerPlayer> ignored = new LinkedHashMap<>();
        ignored.put("a player without Morphation", noEffect);
        ignored.put("a spectator", spectator);
        ignored.put("a kind that is not in the library", lacking);
        ignored.put("an id that is no kind", unknown);
        ignored.put("a kind that cannot be collected", forbidden);
        ignored.put("Yourself from no shape", yourself);
        ignored.put("a sleeper", sleeper);
        ignored.forEach(
                (what, player) -> helper.assertFalse(isMorphed(player), what + ": the request changes nothing"));
        helper.assertTrue(sameShell.equals(Shells.shellOf(same)), "the same kind keeps its shell");
        helper.assertTrue(changingShell.equals(Shells.shellOf(changing)), "a running change keeps its shell");
        helper.assertTrue(
                changing.getExistingData(MorphAttachments.MORPH_STATE)
                        .orElseThrow()
                        .kind()
                        .equals(EntityTypes.WOLF),
                "and its kind");
        sleeper.stopSleeping();
        helper.succeed();
    }

    /**
     * When a player at half health turns into a wolf, then an iron golem, then back, should keep its share of health
     * each time.
     *
     * <p>Method under test: {@link Morphing#morph}, {@link Morphing#changeBack} and {@code MorphBody}
     *
     * <p>Morph spec §6.7.
     */
    static void healthKeepsItsShare(GameTestHelper helper) {
        // Arrange
        sweepClouds(helper);
        ServerPlayer player = morpher(helper);
        player.setHealth(10.0F);

        // Act and assert: a wolf (8)
        morphed(helper, player, entry(helper, EntityTypes.WOLF, null));
        helper.assertValueEqual(player.getMaxHealth(), 8.0F, "a wolf's full health");
        helper.assertValueEqual(player.getHealth(), 4.0F, "half of a wolf's");

        // Act and assert: an iron golem (100)
        morphed(helper, player, entry(helper, EntityTypes.IRON_GOLEM, null));
        helper.assertValueEqual(player.getMaxHealth(), 100.0F, "an iron golem's full health");
        helper.assertValueEqual(player.getHealth(), 50.0F, "half of a golem's");

        // Act and assert: back
        Morphing.request(player, Optional.empty());
        helper.assertValueEqual(player.getMaxHealth(), 20.0F, "a player's full health again");
        helper.assertValueEqual(player.getHealth(), 10.0F, "half of a player's");
        helper.succeed();
    }

    /** An entry of a slime of size 1: full health 1 (Morph Part 3 spec §5; review finding Important 1). */
    private static MorphEntry tinySlime(GameTestHelper helper) {
        Slime slime = plain(helper, EntityTypes.SLIME);
        slime.setSize(1, true);
        return MorphEntry.of(slime);
    }

    /**
     * When a player at 1 of 20 health turns into a size 1 slime (full health 1) and asks for Yourself, should be at 1
     * of 20 again, not healed to 20 of 20.
     *
     * <p>Method under test: {@code MorphBody.wear} and {@code take}, through {@link Morphing#request}
     *
     * <p>Morph spec §6.7; Morph Part 3 spec §12.
     */
    static void aSizeOneSlimeAndBackDoesNotHeal(GameTestHelper helper) {
        // Arrange
        sweepClouds(helper);
        ServerPlayer player = morpher(helper);
        player.setHealth(1.0F);

        // Act and assert: the slime
        morphed(helper, player, tinySlime(helper));
        helper.assertValueEqual(player.getMaxHealth(), 1.0F, "a size 1 slime's full health");
        helper.assertValueEqual(player.getHealth(), 1.0F, "the one point the floor gives");
        helper.assertTrue(
                player.getExistingData(MorphAttachments.MORPH_STATE)
                                .orElseThrow()
                                .lift()
                        > 0.0F,
                "the state remembers what the floor added");

        // Act and assert: back
        Morphing.request(player, Optional.empty());
        helper.assertValueEqual(player.getMaxHealth(), 20.0F, "a player's full health again");
        helper.assertValueEqual(player.getHealth(), 1.0F, "no healing");
        helper.succeed();
    }

    /**
     * When a player at 1 of 20 turns into a size 1 slime, then a wolf (8), then asks for Yourself, should be at 1 of
     * 8 in the wolf and at 1 of 20 at the end: the lift moves from kind to kind and is taken off at the end.
     *
     * <p>Method under test: {@link Morphing#morph}, {@link Morphing#changeBack}
     *
     * <p>Morph spec §6.7; Morph Part 3 spec §12.
     */
    static void aLiftSurvivesAChangeOfKind(GameTestHelper helper) {
        // Arrange
        sweepClouds(helper);
        ServerPlayer player = morpher(helper);
        player.setHealth(1.0F);
        morphed(helper, player, tinySlime(helper));

        // Act and assert: the wolf
        morphed(helper, player, entry(helper, EntityTypes.WOLF, null));
        helper.assertValueEqual(player.getMaxHealth(), 8.0F, "a wolf's full health");
        helper.assertValueEqual(player.getHealth(), 1.0F, "still the one point");

        // Act and assert: back
        Morphing.request(player, Optional.empty());
        helper.assertValueEqual(player.getHealth(), 1.0F, "no healing on the way back");
        helper.succeed();
    }

    /**
     * When a player at 1 of 20 turns into a wolf (8), is healed by 4 there and asks for Yourself, should be at 11 of
     * 20: the heal counts for half a heart bar, and the point the floor gave does not.
     *
     * <p>Method under test: {@code MorphBody.take}
     *
     * <p>Morph spec §6.7; Morph Part 3 spec §12.
     */
    static void healingBetweenCountsAfterALift(GameTestHelper helper) {
        // Arrange
        sweepClouds(helper);
        ServerPlayer player = morpher(helper);
        player.setHealth(1.0F);
        morphed(helper, player, entry(helper, EntityTypes.WOLF, null));
        helper.assertValueEqual(player.getHealth(), 1.0F, "setup: the floor's point");

        // Act
        player.setHealth(5.0F);
        Morphing.request(player, Optional.empty());

        // Assert: (5 - 0.6) of 8 is 55 percent of 20
        helper.assertValueEqual(player.getHealth(), 11.0F, "the heal counts");
        helper.succeed();
    }

    /**
     * When a state saved before the lift and the removed effects existed is loaded, should load with a lift of 0 and
     * no removed effects, everything else kept.
     *
     * <p>Method under test: {@code MorphState.CODEC}
     *
     * <p>Morph Part 3 spec §4.
     */
    static void aStateSavedBeforeTheLiftLoads(GameTestHelper helper) {
        // Arrange
        CompoundTag change = new CompoundTag();
        change.putInt("ticks", 7);
        change.putFloat("start_scale", 0.5F);
        change.putBoolean("reversing", true);
        CompoundTag saved = new CompoundTag();
        saved.putString("kind", "minecraft:wolf");
        saved.put("change", change);

        // Act
        DataResult<MorphState> result = MorphState.CODEC.codec().parse(NbtOps.INSTANCE, (Tag) saved);

        // Assert
        MorphState state = result.result().orElse(null);
        helper.assertTrue(state != null, "the state loads: " + result.error());
        helper.assertValueEqual(state.lift(), 0.0F, "no lift");
        MorphState.Change loaded = state.change().orElseThrow();
        helper.assertTrue(loaded.removed().isEmpty(), "no removed effects");
        helper.assertValueEqual(loaded.ticks(), 7, "its ticks are kept");
        helper.succeed();
    }

    /**
     * When a state with a lift and a change that removed Regeneration is saved and loaded, should come back equal.
     *
     * <p>Method under test: {@code MorphState.CODEC}
     *
     * <p>Morph Part 3 spec §4.
     */
    static void aSavedLiftAndRemovedEffectsSurvive(GameTestHelper helper) {
        // Arrange
        MorphState state = new MorphState(
                EntityTypes.WOLF,
                Optional.of(new MorphState.Change(
                        3, 0.5F, true, Optional.empty(), List.of(new MobEffectInstance(MobEffects.REGENERATION, 600)))),
                0.75F);

        // Act
        Tag saved = MorphState.CODEC.codec().encodeStart(NbtOps.INSTANCE, state).getOrThrow();
        MorphState loaded =
                MorphState.CODEC.codec().parse(NbtOps.INSTANCE, saved).getOrThrow();

        // Assert
        helper.assertValueEqual(loaded, state, "the state");
        helper.succeed();
    }

    /**
     * Saves {@code player}, lets {@code edit} change the saved morph state's tag, loads the result into a new player
     * and returns it (discarded when the test ends).
     */
    private static ServerPlayer reloaded(GameTestHelper helper, ServerPlayer player, Consumer<CompoundTag> edit) {
        TagValueOutput output = TagValueOutput.createWithContext(
                ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
        player.saveWithoutId(output);
        CompoundTag tag = output.buildResult();
        edit.accept(tag.getCompoundOrEmpty("neoforge:attachments").getCompoundOrEmpty("spellcraft:morph_state"));
        ServerPlayer loaded = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        GameTestSupport.whenDone(helper, loaded::discard);
        loaded.load(TagValueInput.create(
                ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), tag));
        return loaded;
    }

    /**
     * When a player is saved while an iron golem at 80 of 100 health, and its saved kind names a mob that no longer
     * exists, should load with no state; two ticks later the check should take the borrowed health away and leave the
     * player at 16 of 20, the same share, in no shell.
     *
     * <p>Method under test: {@code MorphState.CODEC} and {@link Morphing#onPlayerTick}
     *
     * <p>Morph Part 3 spec §11 (the kind's mod is removed while morphed).
     */
    static void aSavedKindThatIsGoneIsRepaired(GameTestHelper helper) {
        // Arrange
        sweepClouds(helper);
        ServerPlayer player = morpher(helper);
        morphed(helper, player, entry(helper, EntityTypes.IRON_GOLEM, null));
        player.setHealth(80.0F);

        // Act
        ServerPlayer loaded = reloaded(helper, player, state -> state.putString("kind", "spellcraft:no_such_mob"));

        // Assert
        helper.assertTrue(loaded.getExistingData(MorphAttachments.MORPH_STATE).isEmpty(), "the state did not load");
        helper.assertTrue(MorphBody.isWorn(loaded), "setup: the borrowed health loaded");
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    helper.assertFalse(MorphBody.isWorn(loaded), "the borrowed health is gone");
                    helper.assertValueEqual(loaded.getMaxHealth(), 20.0F, "a player's full health");
                    helper.assertValueEqual(loaded.getHealth(), 16.0F, "the share is kept");
                    helper.assertTrue(Shells.shellOf(loaded) == null, "in no shell");
                })
                .thenSucceed();
    }

    /**
     * When a saved change lacks a required field, should load with the kind and no change (the optional {@code
     * change} field drops an unreadable value, as {@code Optional} fields of this codec library do), and the check
     * should then put a player whose shell is gone right as in {@link #aSavedKindThatIsGoneIsRepaired}.
     *
     * <p>Method under test: {@code MorphState.CODEC} and {@link Morphing#onPlayerTick}
     *
     * <p>Morph Part 3 spec §11.
     */
    static void aSavedChangeWithAFieldMissingIsRepaired(GameTestHelper helper) {
        // Arrange
        sweepClouds(helper);
        ServerPlayer player = morpher(helper);
        helper.assertTrue(Morphing.morph(player, entry(helper, EntityTypes.WOLF, null)), "setup: the change starts");
        GameTestSupport.whenDone(
                helper, () -> Optional.ofNullable(Shells.shellOf(player)).ifPresent(Entity::discard));

        // Act
        ServerPlayer loaded = reloaded(
                helper, player, state -> state.getCompoundOrEmpty("change").remove("start_scale"));

        // Assert
        helper.assertTrue(
                loaded.getExistingData(MorphAttachments.MORPH_STATE)
                        .filter(state -> state.kind().equals(EntityTypes.WOLF)
                                && state.change().isEmpty())
                        .isPresent(),
                "the state loads without its change");
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    helper.assertFalse(MorphBody.isWorn(loaded), "the borrowed health is gone");
                    helper.assertValueEqual(loaded.getMaxHealth(), 20.0F, "a player's full health");
                    helper.assertTrue(Shells.shellOf(loaded) == null, "in no shell");
                })
                .thenSucceed();
    }

    /**
     * When a player who rides a horse morphs into a cow, should get off the horse first, at the horse's dismount spot,
     * and the cow shell should start there, not at the height of the seat.
     *
     * <p>Method under test: {@link Morphing#morph}
     *
     * <p>Morph Part 3 spec §5.
     */
    static void aPlayerOnAHorseMorphs(GameTestHelper helper) {
        // Arrange
        sweepClouds(helper);
        ServerPlayer player = morpher(helper);
        Mob horse = MorphTestSupport.plain(helper, EntityTypes.HORSE);
        helper.assertTrue(player.startRiding(horse, true, false), "setup: the player mounts the horse");
        double seat = player.getY();

        // Act
        boolean accepted = Morphing.morph(player, entry(helper, EntityTypes.COW, null));

        // Assert
        helper.assertTrue(accepted, "the morph is accepted");
        Mob shell = Shells.shellOf(player);
        helper.assertTrue(shell instanceof Cow, "the player is in a cow shell");
        GameTestSupport.whenDone(helper, shell::discard);
        helper.assertTrue(horse.getPassengers().isEmpty(), "the horse has no passenger");
        helper.assertTrue(
                shell.getY() < seat - 0.05,
                "the shell starts below the seat, at " + shell.getY() + " (seat " + seat + ")");
        helper.succeed();
    }

    /**
     * When a player turns into a zombie (armor 2) and back, should wear the zombie's natural armor and lose it again.
     *
     * <p>Method under test: {@code MorphBody.wear} and {@code take}
     *
     * <p>Morph spec §6.8.
     */
    static void aShellGivesItsNaturalArmor(GameTestHelper helper) {
        // Arrange
        sweepClouds(helper);
        ServerPlayer player = morpher(helper);
        helper.assertValueEqual(player.getArmorValue(), 0, "setup: no armor");

        // Act
        morphed(helper, player, entry(helper, EntityTypes.ZOMBIE, null));

        // Assert
        helper.assertValueEqual(player.getArmorValue(), 2, "the zombie's armor");
        Morphing.request(player, Optional.empty());
        helper.assertValueEqual(player.getArmorValue(), 0, "no armor again");
        helper.succeed();
    }

    /**
     * When a player with Poison and Speed turns into a zombie, should lose the poison (a zombie is immune) and keep
     * the speed.
     *
     * <p>Method under test: {@link Morphing#morph}
     *
     * <p>Morph Part 3 spec D3.
     */
    static void anImmuneEffectGoes(GameTestHelper helper) {
        // Arrange
        sweepClouds(helper);
        ServerPlayer player = morpher(helper);
        player.addEffect(new MobEffectInstance(MobEffects.POISON, 600));
        player.addEffect(new MobEffectInstance(MobEffects.SPEED, 600));

        // Act
        morphed(helper, player, entry(helper, EntityTypes.ZOMBIE, null));

        // Assert
        helper.assertFalse(player.hasEffect(MobEffects.POISON), "the poison is gone");
        helper.assertTrue(player.hasEffect(MobEffects.SPEED), "the speed stays");
        helper.succeed();
    }

    /**
     * When a player who is a wolf turns into a cow, should leave the wolf shell, be in a new cow shell at the wolf's
     * feet, and the change should remember a wolf entry as the shape it left.
     *
     * <p>Method under test: {@link Morphing#morph}
     *
     * <p>Morph Part 3 spec §5, D4.
     */
    static void mobToMobReplacesTheShell(GameTestHelper helper) {
        // Arrange
        sweepClouds(helper);
        ServerPlayer player = morpher(helper);
        Mob wolf = morphed(helper, player, entry(helper, EntityTypes.WOLF, null));
        Vec3 feet = wolf.position();

        // Act
        boolean accepted = Morphing.morph(player, entry(helper, EntityTypes.COW, null));

        // Assert
        helper.assertTrue(accepted, "the morph is accepted");
        helper.assertTrue(wolf.isRemoved(), "the wolf shell is gone");
        Mob shell = Shells.shellOf(player);
        helper.assertTrue(shell instanceof Cow, "the player is in a cow shell");
        GameTestSupport.whenDone(helper, shell::discard);
        helper.assertTrue(shell.position().distanceTo(feet) < 0.01, "the cow stands at the wolf's feet");
        MorphState.Change change = player.getExistingData(MorphAttachments.MORPH_STATE)
                .orElseThrow()
                .change()
                .orElseThrow();
        helper.assertTrue(
                change.from().isPresent() && change.from().get().kind().equals(EntityTypes.WOLF),
                "the shape left is a wolf");
        helper.succeed();
    }

    /**
     * When a player who is a library wolf gets another wolf entry in the library (a swap), should keep the shell it
     * has; only the next morph into a wolf should use the new entry.
     *
     * <p>Method under test: {@link Morphing#request}
     *
     * <p>Morph spec §2.11.
     */
    static void aSwapWhileMorphedChangesTheEntryOnly(GameTestHelper helper) {
        // Arrange
        sweepClouds(helper);
        ServerPlayer player = morpher(helper);
        own(player, entry(helper, EntityTypes.WOLF, "Rex"));
        Mob shell = morphed(helper, player, entry(helper, EntityTypes.WOLF, "Rex"));

        // Act
        own(player, entry(helper, EntityTypes.WOLF, "Max"));

        // Assert: the shell is as it was
        helper.assertValueEqual(shell.getCustomName().getString(), "Rex", "the shell keeps its name");

        // Act: out and in again
        Morphing.request(player, Optional.empty());
        Morphing.request(player, Optional.of(WOLF));

        // Assert
        Mob again = Shells.shellOf(player);
        helper.assertTrue(again != null, "the player is a wolf again");
        GameTestSupport.whenDone(helper, again::discard);
        helper.assertValueEqual(again.getCustomName().getString(), "Max", "the new shell has the new entry's name");
        helper.succeed();
    }

    /**
     * When a player who is a wolf asks for Yourself, should be a player again at the wolf's feet: no shell, no state,
     * no borrowed health, full size; and one smoke cloud with no effects and the configured duration should stay
     * there.
     *
     * <p>Method under test: {@link Morphing#changeBack}
     *
     * <p>Morph spec §7.3.
     */
    static void changingBackLeavesSmoke(GameTestHelper helper) {
        // Arrange
        sweepClouds(helper);
        ServerPlayer player = morpher(helper);
        Mob wolf = morphed(helper, player, entry(helper, EntityTypes.WOLF, null));
        Vec3 feet = wolf.position();

        // Act
        Morphing.request(player, Optional.empty());

        // Assert
        assertThemself(helper, player, "after changing back");
        helper.assertTrue(player.position().distanceTo(feet) < 0.01, "the player stands at the wolf's feet");
        List<AreaEffectCloud> clouds = clouds(helper);
        helper.assertValueEqual(clouds.size(), 1, "one smoke cloud");
        AreaEffectCloud cloud = clouds.get(0);
        helper.assertTrue(cloud.position().distanceTo(feet) < 0.01, "at the wolf's feet");
        helper.assertValueEqual(cloud.getDuration(), 300, "for fifteen seconds");
        helper.assertFalse(cloud.get(DataComponents.POTION_CONTENTS).hasEffects(), "with no potion effects");
        helper.succeed();
    }

    /**
     * When a player who is a silverfish in a one-block-high tunnel in stone changes back, should end up where a
     * standing player's box is free of blocks, not inside the stone.
     *
     * <p>Method under test: {@link Morphing#changeBack}
     *
     * <p>Morph spec §7.4.
     */
    static void changingBackInAGapFindsAFreeSpot(GameTestHelper helper) {
        // Arrange
        sweepClouds(helper);
        BlockPos center = BlockPos.containing(MorphTestSupport.HANG);
        List<BlockPos> placed = new ArrayList<>();
        for (int x = 0; x <= 4; x++) {
            for (int y = -1; y <= 1; y++) {
                for (int z = -1; z <= 1; z++) {
                    BlockPos pos = center.offset(x - 1, y, z);
                    helper.setBlock(pos, Blocks.STONE);
                    placed.add(pos);
                }
            }
        }
        GameTestSupport.whenDone(helper, () -> placed.forEach(pos -> helper.setBlock(pos, Blocks.AIR)));
        helper.setBlock(center, Blocks.AIR);
        helper.setBlock(center.east(), Blocks.AIR);
        ServerPlayer player = morpher(helper);
        MockPlayers.moveTo(helper, player, MorphTestSupport.HANG);
        Mob shell = morphed(helper, player, entry(helper, EntityTypes.SILVERFISH, null));
        helper.assertFalse(
                FreeSpots.fits(helper.getLevel(), player, EntityTypes.PLAYER.getDimensions(), shell.position()),
                "setup: a standing player does not fit where the shell is");

        // Act
        Morphing.request(player, Optional.empty());

        // Assert
        assertThemself(helper, player, "after changing back");
        helper.assertTrue(
                helper.getLevel().noCollision(player, player.getBoundingBox()), "the player's box is free of blocks");
        helper.succeed();
    }

    /**
     * When a morphed player loses Morphation (an effect clear), should be changed back within two ticks.
     *
     * <p>Method under test: {@link Morphing#onShellTick}
     *
     * <p>Morph spec §1.7; Morph Part 3 spec §7 (The tick check).
     */
    static void losingMorphationChangesBack(GameTestHelper helper) {
        // Arrange
        sweepClouds(helper);
        ServerPlayer player = morpher(helper);
        morphed(helper, player, entry(helper, EntityTypes.WOLF, null));

        // Act
        player.removeAllEffects();

        // Assert
        helper.startSequence()
                .thenExecuteAfter(2, () -> assertThemself(helper, player, "after losing Morphation"))
                .thenSucceed();
    }

    /**
     * When a morphed player's shell is discarded, should be changed back within two ticks, with the share of health
     * kept.
     *
     * <p>Method under test: {@link Morphing#onPlayerTick}
     *
     * <p>Morph Part 3 spec §7 (The tick check).
     */
    static void aLostShellChangesBack(GameTestHelper helper) {
        // Arrange
        sweepClouds(helper);
        ServerPlayer player = morpher(helper);
        player.setHealth(10.0F);
        Mob shell = morphed(helper, player, entry(helper, EntityTypes.WOLF, null));
        helper.assertValueEqual(player.getHealth(), 4.0F, "setup: the share is 4 of 8");

        // Act
        shell.discard();

        // Assert
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    assertThemself(helper, player, "after losing the shell");
                    helper.assertValueEqual(player.getHealth(), 10.0F, "the share of health is kept");
                })
                .thenSucceed();
    }

    /**
     * When a morphed player becomes a spectator, should be changed back within two ticks.
     *
     * <p>Method under test: {@link Morphing#onPlayerTick}
     *
     * <p>Morph Part 3 spec §7 (The tick check).
     */
    static void aSpectatorIsLetOut(GameTestHelper helper) {
        // Arrange
        sweepClouds(helper);
        ServerPlayer player = morpher(helper);
        morphed(helper, player, entry(helper, EntityTypes.WOLF, null));

        // Act
        player.setGameMode(GameType.SPECTATOR);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(
                            player.getExistingData(MorphAttachments.MORPH_STATE).isEmpty(), "the state is gone");
                    helper.assertTrue(Shells.shellOf(player) == null, "the spectator is out of the shell");
                })
                .thenSucceed();
    }

    /**
     * When a rider in a shell has no morph state, should be let out within two ticks, with no smoke.
     *
     * <p>Method under test: {@link Morphing#onShellTick}
     *
     * <p>Morph Part 3 spec §7 (The tick check).
     */
    static void aRiderWithoutAStateIsLetOut(GameTestHelper helper) {
        // Arrange
        sweepClouds(helper);
        ServerPlayer player = morpher(helper);
        morphed(helper, player, entry(helper, EntityTypes.WOLF, null));

        // Act
        player.removeData(MorphAttachments.MORPH_STATE);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    assertThemself(helper, player, "after losing the state");
                    helper.assertTrue(clouds(helper).isEmpty(), "no smoke is left");
                })
                .thenSucceed();
    }

    /**
     * When a morphed player's state names another kind than the shell it is in, should be changed back within two
     * ticks, leaving smoke.
     *
     * <p>Method under test: {@link Morphing#onShellTick}
     *
     * <p>Morph Part 3 spec §7 (The tick check).
     */
    static void aShellOfAnotherKindChangesBack(GameTestHelper helper) {
        // Arrange
        sweepClouds(helper);
        ServerPlayer player = morpher(helper);
        morphed(helper, player, entry(helper, EntityTypes.WOLF, null));

        // Act
        player.setData(MorphAttachments.MORPH_STATE, new MorphState(EntityTypes.COW, Optional.empty()));

        // Assert
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    assertThemself(helper, player, "after the mismatch");
                    helper.assertValueEqual(clouds(helper).size(), 1, "one smoke cloud");
                })
                .thenSucceed();
    }

    /**
     * When a player who is a wolf asks for a cow and the level refuses the cow, should be changed back to themself
     * within two ticks (the wolf shell is already gone), with the share of health kept.
     *
     * <p>Method under test: {@link Morphing#morph} and {@link Morphing#onPlayerTick}
     *
     * <p>Morph Part 3 spec §11.
     */
    static void aRefusedShellAfterAMobChangesBack(GameTestHelper helper) {
        // Arrange
        sweepClouds(helper);
        ServerPlayer player = morpher(helper);
        player.setHealth(10.0F);
        morphed(helper, player, entry(helper, EntityTypes.WOLF, null));
        own(player, entry(helper, EntityTypes.COW, null));
        Vec3 here = helper.absoluteVec(MorphTestSupport.HANG);
        Consumer<EntityJoinLevelEvent> refuse = event -> {
            if (event.getEntity().getType().equals(EntityTypes.COW)
                    && event.getEntity().position().distanceTo(here) < NEAR) {
                event.setCanceled(true);
            }
        };

        // Act: the refusal is synchronous, so the listener is on for this call only (tests of a batch run together)
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, EntityJoinLevelEvent.class, refuse);
        try {
            Morphing.request(player, Optional.of(COW));
        } finally {
            NeoForge.EVENT_BUS.unregister(refuse);
        }

        // Assert
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    assertThemself(helper, player, "after the refusal");
                    helper.assertValueEqual(player.getHealth(), 10.0F, "the share of health is kept");
                })
                .thenSucceed();
    }

    /**
     * When a saved morph state names an old shape that cannot be read now (a kind that no longer exists), should load
     * with that shape dropped and everything else kept.
     *
     * <p>Method under test: {@code MorphState.CODEC}
     *
     * <p>Morph Part 3 spec §4.
     */
    static void anUnreadableOldShapeIsDropped(GameTestHelper helper) {
        // Arrange
        CompoundTag from = new CompoundTag();
        from.putString("id", "spellcraft:no_such_mob");
        CompoundTag change = new CompoundTag();
        change.putInt("ticks", 7);
        change.putFloat("start_scale", 0.5F);
        change.putBoolean("reversing", true);
        change.put("from", from);
        CompoundTag saved = new CompoundTag();
        saved.putString("kind", "minecraft:wolf");
        saved.put("change", change);

        // Act
        DataResult<MorphState> result = MorphState.CODEC.codec().parse(NbtOps.INSTANCE, (Tag) saved);

        // Assert
        MorphState state = result.result().orElse(null);
        helper.assertTrue(state != null, "the state loads: " + result.error());
        helper.assertTrue(state.kind().equals(EntityTypes.WOLF), "its kind is kept");
        MorphState.Change loaded = state.change().orElseThrow();
        helper.assertValueEqual(loaded.ticks(), 7, "its ticks are kept");
        helper.assertValueEqual(loaded.reversing(), true, "its direction is kept");
        helper.assertTrue(loaded.from().isEmpty(), "the unreadable shape is dropped");
        helper.succeed();
    }

    /**
     * When a player with a borrowed health modifier and no morph state ticks, should lose the modifier within two
     * ticks.
     *
     * <p>Method under test: {@link Morphing#onPlayerTick}
     *
     * <p>Morph Part 3 spec §7 (The tick check).
     */
    static void aModifierWithoutAStateGoes(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MorphTestSupport.player(helper);
        GameTestSupport.whenDone(helper, player::discard);
        player.getAttribute(Attributes.MAX_HEALTH)
                .addPermanentModifier(new AttributeModifier(
                        Spellcraft.id("morph_health"), 10.0, AttributeModifier.Operation.ADD_VALUE));
        helper.assertValueEqual(player.getMaxHealth(), 30.0F, "setup: the modifier is on");
        // A low ceiling a standing player does not fit under, so that a placing would move the player.
        BlockPos ceiling = BlockPos.containing(MorphTestSupport.HANG).above();
        helper.setBlock(ceiling, Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
        GameTestSupport.whenDone(helper, () -> helper.setBlock(ceiling, Blocks.AIR));
        Vec3 before = player.position();

        // Act and assert
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    helper.assertValueEqual(player.getMaxHealth(), 20.0F, "the modifier is gone");
                    helper.assertTrue(player.position().distanceTo(before) < 0.01, "the player was not moved");
                })
                .thenSucceed();
    }

    /**
     * When a player who is an iron golem at 80 health is saved and loaded into a new player, should have 80 of 100
     * health and an equal state.
     *
     * <p>Method under test: {@link MorphBody} with the saved modifiers, {@code MorphAttachments.MORPH_STATE}
     *
     * <p>Morph Part 3 spec D2.
     */
    static void aSaveAndLoadKeepsHealthAboveTwenty(GameTestHelper helper) {
        // Arrange
        sweepClouds(helper);
        ServerPlayer player = morpher(helper);
        morphed(helper, player, entry(helper, EntityTypes.IRON_GOLEM, null));
        player.setHealth(80.0F);
        MorphState state = player.getExistingData(MorphAttachments.MORPH_STATE).orElseThrow();
        TagValueOutput output = TagValueOutput.createWithContext(
                ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
        player.saveWithoutId(output);
        ServerPlayer loaded = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        GameTestSupport.whenDone(helper, loaded::discard);

        // Act
        loaded.load(TagValueInput.create(
                ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), output.buildResult()));

        // Assert
        helper.assertValueEqual(loaded.getMaxHealth(), 100.0F, "the full health");
        helper.assertValueEqual(loaded.getHealth(), 80.0F, "the health");
        helper.assertValueEqual(loaded.getExistingData(MorphAttachments.MORPH_STATE), Optional.of(state), "the state");
        helper.succeed();
    }

    /**
     * When a player is killed, should already be not alive when {@code LivingDeathEvent} is posted: the premise the
     * death handler's "a dead player stays at 0" relies on.
     *
     * <p>Method under test: {@code LivingEntity.die}, as {@link Morphing#onDeath} sees it
     *
     * <p>Morph Part 3 spec §7 (Death).
     */
    static void aPlayerIsNotAliveWhenTheDeathEventComes(GameTestHelper helper) {
        // Arrange
        sweepClouds(helper);
        ServerPlayer player = morpher(helper);
        List<Boolean> alive = new ArrayList<>();
        Consumer<LivingDeathEvent> watch = event -> {
            if (event.getEntity().equals(player)) {
                alive.add(player.isAlive());
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, LivingDeathEvent.class, watch);
        GameTestSupport.whenDone(helper, () -> NeoForge.EVENT_BUS.unregister(watch));

        // Act
        player.kill(helper.getLevel());

        // Assert
        helper.assertValueEqual(alive.size(), 1, "the event was posted once");
        helper.assertFalse(alive.get(0), "the player is not alive in it");
        helper.succeed();
    }

    /**
     * Asserts that {@code player}, who was a wolf in {@code shell} at {@code feet}, is dead and entirely themself
     * again; that nothing but {@code items} (the player's own, each a stick) dropped, at the shell's feet; and that the
     * respawned player has full health, Morphation and the library.
     */
    private static void assertDeathCleared(
            GameTestHelper helper, ServerPlayer player, Mob shell, Vec3 feet, int items) {
        ServerLevel level = helper.getLevel();
        helper.assertValueEqual(player.getHealth(), 0.0F, "a dead player's health stays 0");
        helper.assertTrue(player.isDeadOrDying(), "the player is dead");
        helper.assertTrue(player.getExistingData(MorphAttachments.MORPH_STATE).isEmpty(), "the state is gone");
        helper.assertTrue(shell.isRemoved(), "the shell is gone");
        helper.assertTrue(Shells.shellOf(player) == null, "the player is in no shell");
        helper.assertFalse(MorphBody.isWorn(player), "the borrowed health is gone");
        List<ItemEntity> drops = level.getEntitiesOfClass(
                ItemEntity.class, AABB.ofSize(feet, 6.0, 6.0, 6.0).inflate(0, 4.0, 0));
        drops.forEach(drop -> GameTestSupport.whenDone(helper, drop::discard));
        helper.assertValueEqual(drops.size(), items, "only the player's own items dropped, none from the wolf");
        for (ItemEntity drop : drops) {
            helper.assertTrue(drop.getItem().is(Items.STICK), "a dropped item is the player's stick");
            helper.assertTrue(Math.hypot(drop.getX() - feet.x, drop.getZ() - feet.z) < 1.5, "at the shell's feet");
        }
        ServerPlayer respawned = level.getServer().getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED);
        GameTestSupport.whenDone(helper, respawned::discard);
        helper.assertValueEqual(respawned.getMaxHealth(), 20.0F, "the new player's full health");
        helper.assertValueEqual(respawned.getHealth(), 20.0F, "the new player's health");
        helper.assertTrue(respawned.hasEffect(ModEffects.MORPHATION), "Morphation is back");
        helper.assertTrue(respawned.getData(MorphAttachments.LIBRARY).has(EntityTypes.WOLF), "the library is kept");
        helper.assertTrue(
                respawned.getExistingData(MorphAttachments.MORPH_STATE).isEmpty(), "no morph state");
    }

    /**
     * When the shell of a morphed player is hit for far more than the player's health, should kill the player: health
     * 0 and not lifted, state, shell and modifiers gone, the player's items dropped at the shell's feet, nothing from
     * the wolf; after the respawn, a full-health player with Morphation and the library.
     *
     * <p>Method under test: {@link Morphing#onDeath}
     *
     * <p>Morph spec §7.5; Morph Part 3 spec §7 (Death).
     */
    static void aDeathStaysADeath(GameTestHelper helper) {
        // Arrange
        sweepClouds(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = morpher(helper);
        own(player, entry(helper, EntityTypes.WOLF, null));
        Mob shell = morphed(helper, player, entry(helper, EntityTypes.WOLF, null));
        player.getInventory().setItem(0, new ItemStack(Items.STICK));
        Vec3 feet = shell.position();
        Zombie zombie = plain(helper, EntityTypes.ZOMBIE);
        DamageSource blow = level.damageSources().mobAttack(zombie);

        // Act
        shell.hurtServer(level, blow, 1000.0F);

        // Assert
        assertDeathCleared(helper, player, shell, feet, 1);
        helper.succeed();
    }

    /**
     * When a morphed player is killed by {@code /kill} and another by starvation damage, should both end as in
     * {@link #aDeathStaysADeath}.
     *
     * <p>Method under test: {@link Morphing#onDeath}
     *
     * <p>Morph Part 3 spec §7 (Death).
     */
    static void killAndStarvationKillToo(GameTestHelper helper) {
        // Arrange
        sweepClouds(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer killed = morpher(helper);
        own(killed, entry(helper, EntityTypes.WOLF, null));
        Mob killedShell = morphed(helper, killed, entry(helper, EntityTypes.WOLF, null));
        ServerPlayer starved = morpher(helper);
        own(starved, entry(helper, EntityTypes.WOLF, null));
        Mob starvedShell = morphed(helper, starved, entry(helper, EntityTypes.WOLF, null));
        Vec3 feet = killedShell.position();

        // Act
        killed.kill(level);
        starved.hurtServer(level, level.damageSources().starve(), 1000.0F);

        // Assert
        assertDeathCleared(helper, killed, killedShell, feet, 0);
        assertDeathCleared(helper, starved, starvedShell, feet, 0);
        helper.succeed();
    }

    /**
     * When a player who is an ender dragon is killed by {@code /kill} on the shell (the shell is removed as killed and
     * kills the rider it lets go), should die at the shell's feet, not at seat height, so the items drop there.
     *
     * <p>Method under test: {@link Morphing#end}, from {@link Morphing#onDeath}
     *
     * <p>Morph Part 3 spec §7 (Death).
     */
    static void aKilledShellLeavesTheDeadPlayerAtItsFeet(GameTestHelper helper) {
        // Arrange
        sweepClouds(helper);
        ServerPlayer player = morpher(helper);
        Mob dragon = morphed(helper, player, new MorphEntry(EntityTypes.ENDER_DRAGON, new CompoundTag()));
        Vec3 feet = dragon.position();

        // Act
        dragon.kill(helper.getLevel());

        // Assert
        helper.assertTrue(player.isDeadOrDying(), "setup: the rider died");
        helper.assertTrue(player.getExistingData(MorphAttachments.MORPH_STATE).isEmpty(), "the state is gone");
        helper.assertTrue(player.position().distanceTo(feet) < 0.01, "the dead player is at the shell's feet");
        helper.succeed();
    }

    /**
     * When a morphed player loses Morphation in mid-air, should be checked at the end of the shell's tick and not of
     * its own tick as a rider (vanilla resets a rider's fall right after that event, so the fall would be lost), and
     * then be out of the shell with the fall the shell had. The events are posted by hand: a mock player does not show
     * the reset, so this pins the routing.
     *
     * <p>Method under test: {@link Morphing#onShellTick}
     *
     * <p>Morph Part 3 spec §5 (step 2), §7.
     */
    static void aMorphEndedByTheCheckKeepsTheFall(GameTestHelper helper) {
        // Arrange
        sweepClouds(helper);
        ServerPlayer player = morpher(helper);
        Mob shell = morphed(helper, player, entry(helper, EntityTypes.WOLF, null));
        shell.fallDistance = 7.0;

        player.removeAllEffects();

        // Act and assert: the rider's own end of tick does not check it
        EventHooks.fireEntityTickPost(player);
        helper.assertTrue(shell.equals(Shells.shellOf(player)), "the rider's own tick leaves it in the shell");

        // Act and assert: the shell's does
        EventHooks.fireEntityTickPost(shell);
        helper.assertTrue(Shells.shellOf(player) == null, "the shell's tick lets the player out");
        helper.assertValueEqual(player.fallDistance, 7.0, "the fall is kept");
        helper.succeed();
    }

    /**
     * When a player asks for a zombie on Peaceful, should stay themself and be told "You cannot morph into Zombie
     * here."
     *
     * <p>Method under test: {@link Morphing#morph}
     *
     * <p>Sets the server difficulty, which is global, so it runs alone in the {@code peaceful_morphing} batch; the
     * difficulty is restored through {@code whenDone}.
     *
     * <p>Morph Part 3 spec §5.
     */
    static void aMonsterOnPeacefulIsRefused(GameTestHelper helper) {
        // Arrange
        sweepClouds(helper);
        ServerPlayer player = morpher(helper);
        own(player, entry(helper, EntityTypes.ZOMBIE, null)); // built before Peaceful: create refuses
        MinecraftServer server = helper.getLevel().getServer();
        Difficulty saved = helper.getLevel().getDifficulty();
        GameTestSupport.whenDone(helper, () -> server.setDifficulty(saved, true));
        server.setDifficulty(Difficulty.PEACEFUL, true);
        GameTestSupport.drainChat(player);

        // Act
        Morphing.request(player, Optional.of(EntityType.getKey(EntityTypes.ZOMBIE)));

        // Assert
        helper.assertFalse(isMorphed(player), "nothing changed");
        List<Component> told = GameTestSupport.drainChat(player);
        helper.assertTrue(
                told.stream()
                        .anyMatch(message -> message.getContents() instanceof TranslatableContents contents
                                && contents.getKey().equals(Morphing.CANNOT_KEY)),
                "the player is told it cannot");
        helper.succeed();
    }

    /**
     * When a state is loaded whose saved lift is negative, not a number or infinite, should read the lift as 0, the
     * kind kept.
     *
     * <p>Method under test: {@code MorphState.CODEC}
     *
     * <p>Morph Part 3 spec §4.
     */
    static void aBadSavedLiftReadsAsZero(GameTestHelper helper) {
        // Arrange
        float[] bad = {-3.0F, Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY};

        for (float lift : bad) {
            CompoundTag saved = new CompoundTag();
            saved.putString("kind", "minecraft:wolf");
            saved.putFloat("lift", lift);

            // Act
            DataResult<MorphState> result = MorphState.CODEC.codec().parse(NbtOps.INSTANCE, (Tag) saved);

            // Assert
            MorphState state = result.result().orElse(null);
            helper.assertTrue(state != null, "the state loads with a lift of " + lift + ": " + result.error());
            helper.assertValueEqual(state.lift(), 0.0F, "a lift of " + lift + " reads as 0");
        }
        helper.succeed();
    }

    /**
     * When a player is in the middle of a change, its saved change cannot be read (a field is missing), and the state
     * that loads from it (the kind, no change) is given to the player whose live shell still carries the slide's
     * scale, should the tick check change the player back: the shell is gone, the player is themself, in no shell.
     *
     * <p>Method under test: {@link Morphing#onShellTick}
     *
     * <p>Morph Part 3 spec §11.
     */
    static void aLostChangeBesideAScaledShellChangesBack(GameTestHelper helper) {
        // Arrange
        sweepClouds(helper);
        ServerPlayer player = morpher(helper);
        helper.assertTrue(Morphing.morph(player, entry(helper, EntityTypes.WOLF, null)), "setup: the change starts");
        Mob shell = Shells.shellOf(player);
        GameTestSupport.whenDone(helper, () -> Optional.ofNullable(shell).ifPresent(Entity::discard));
        helper.assertTrue(Shells.hasScale(shell), "setup: the shell carries the slide's scale");
        ServerPlayer loaded = reloaded(
                helper, player, state -> state.getCompoundOrEmpty("change").remove("start_scale"));
        MorphState lost = loaded.getExistingData(MorphAttachments.MORPH_STATE).orElseThrow();

        // Act
        player.setData(MorphAttachments.MORPH_STATE, lost);

        // Assert
        helper.assertTrue(lost.change().isEmpty(), "setup: the state loads without its change");
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(shell.isRemoved(), "the shell is gone");
                    helper.assertTrue(Shells.shellOf(player) == null, "in no shell");
                    helper.assertTrue(
                            player.getExistingData(MorphAttachments.MORPH_STATE).isEmpty(), "no state");
                    helper.assertFalse(MorphBody.isWorn(player), "the borrowed health is gone");
                })
                .thenSucceed();
    }

    /**
     * When a player rides a horse that will not let go (a mod cancels the dismount) and asks to morph into a cow,
     * should be refused: the player is still on the horse, in no shell and with no state, and no cow shell is left.
     *
     * <p>Method under test: {@link Morphing#morph}
     *
     * <p>Morph Part 3 spec §5.
     */
    static void aMountThatWillNotLetGoRefusesTheMorph(GameTestHelper helper) {
        // Arrange
        sweepClouds(helper);
        ServerPlayer player = morpher(helper);
        Mob horse = MorphTestSupport.plain(helper, EntityTypes.HORSE);
        helper.assertTrue(player.startRiding(horse, true, false), "setup: the player mounts the horse");
        AtomicBoolean holding = new AtomicBoolean(true);
        Consumer<EntityMountEvent> hold = event -> {
            if (holding.get()
                    && event.isDismounting()
                    && event.getEntityMounting().equals(player)) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, EntityMountEvent.class, hold);
        GameTestSupport.whenDone(helper, () -> NeoForge.EVENT_BUS.unregister(hold));
        GameTestSupport.whenDone(helper, () -> holding.set(false));
        GameTestSupport.drainChat(player);

        // Act
        boolean accepted = Morphing.morph(player, entry(helper, EntityTypes.COW, null));

        // Assert
        helper.assertFalse(accepted, "the morph is refused");
        helper.assertTrue(horse.equals(player.getVehicle()), "the player is still on the horse");
        helper.assertTrue(Shells.shellOf(player) == null, "in no shell");
        helper.assertFalse(isMorphed(player), "no state");
        helper.assertTrue(
                GameTestSupport.drainChat(player).stream()
                        .anyMatch(message -> message.getContents() instanceof TranslatableContents contents
                                && contents.getKey().equals(Morphing.CANNOT_KEY)),
                "the player is told it cannot");
        helper.assertTrue(
                helper.getLevel()
                        .getEntitiesOfClass(
                                Cow.class, AABB.ofSize(player.position(), 16.0, 16.0, 16.0), Shells::isShell)
                        .isEmpty(),
                "no cow shell is left in the level");
        helper.succeed();
    }
}
