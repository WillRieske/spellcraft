package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.FangGameTests.NORTH;
import static io.github.willrieske.spellcraft.gametest.GameTestSupport.drainSounds;
import static io.github.willrieske.spellcraft.gametest.GameTestSupport.isSummonedBy;
import static io.github.willrieske.spellcraft.gametest.GameTestSupport.requireEffect;
import static io.github.willrieske.spellcraft.gametest.GameTestSupport.summonedVex;
import static io.github.willrieske.spellcraft.gametest.GameTestSupport.whenDone;
import static io.github.willrieske.spellcraft.gametest.GameTestSupport.withTeam;
import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.effect.ModEffects;
import io.github.willrieske.spellcraft.evoking.BoundVex;
import io.github.willrieske.spellcraft.evoking.EvokingCaster;
import io.github.willrieske.spellcraft.evoking.EvokingCaster.Request;
import io.github.willrieske.spellcraft.evoking.VexSummons;
import io.github.willrieske.spellcraft.spell.AllyAttachments;
import io.github.willrieske.spellcraft.spell.rules.EvokerSpell;
import io.github.willrieske.spellcraft.spell.rules.GuardArea;
import io.github.willrieske.spellcraft.spell.rules.VexRing;
import io.github.willrieske.spellcraft.trailing.TrailFires;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.scores.Scoreboard;

/**
 * Vex GameTests for Strength of Evoking (spec §9, table E8, E9, E12, E16 and the prey rule) as Evoking II Part 2 left
 * them: the vexes are Bound Vexes ({@code BoundVexCapGameTests}, {@code BoundVexFollowGameTests},
 * {@code BoundVexTargetGameTests} and {@code BoundVexJobGameTests} cover their goals). The summoning tests register
 * through {@code FangGameTests.addPadded} (padding 13), so a vex flying about its origin reaches no
 * other test. The two tests that add a scoreboard team run in the {@code team_mutation} batch, as the Trail tests do.
 *
 * <p>Functional spec §2.2, §2.4, §4.1, §4.2, §5.1, §5.2, §5.4, §5.5, §7.4.
 */
public final class VexGameTests {
    private static final BlockPos FEET = FangGameTests.FEET;
    private static final int WARMUP = EvokerSpell.WARMUP_TICKS;

    private VexGameTests() {}

    static void registerAll() {
        FangGameTests.addPadded(SHARED, "vexes_e8_three_beside_the_caster", VexGameTests::e8ThreeBesideTheCaster);
        FangGameTests.addPadded(SHARED, "vexes_summon_sounds", VexGameTests::summonSounds);
        SpellcraftGameTests.add("team_mutation", "vexes_e9_join_the_team", VexGameTests::e9JoinTheTeam);
        SpellcraftGameTests.add(SHARED, "vexes_e12_trail_spares_summons", VexGameTests::e12TrailSparesSummons);
        FangGameTests.addPadded(SHARED, "vexes_e16_summoned_in_the_nether", VexGameTests::e16SummonedInTheNether);
        SpellcraftGameTests.add("team_mutation", "vexes_prey_rule", VexGameTests::preyRule);
        // Sets the server difficulty, which is global, so it runs alone in its own batch.
        FangGameTests.addPadded("peaceful", "vexes_work_on_peaceful", VexGameTests::vexesWorkOnPeaceful);
    }

    /** Every Bound Vex within 14 blocks of {@code center} in {@code level}. */
    static List<BoundVex> vexesAround(ServerLevel level, BlockPos center) {
        return level.getEntitiesOfClass(BoundVex.class, new AABB(center).inflate(14.0, 14.0, 14.0));
    }

    static int chebyshev(BlockPos a, BlockPos b) {
        return Math.max(Math.abs(a.getX() - b.getX()), Math.abs(a.getZ() - b.getZ()));
    }

    /**
     * Discards every vex around the caster's block when the test ends, whether it passes, fails or times out, so no
     * summoned vex flies on into the next batch.
     */
    static void discardLeftoverVexes(GameTestHelper helper) {
        whenDone(
                helper,
                () -> vexesAround(helper.getLevel(), helper.absolutePos(FEET)).forEach(BoundVex::discard));
    }

    /**
     * When a player presses V, should summon three marked Bound Vexes with no life limit in the ring one block up
     * once the warmup has passed, and none before.
     *
     * <p>Method under test: {@link EvokingCaster#request}, then {@link EvokingCaster#tick} and {@link
     * VexSummons#summon}
     *
     * <p>Functional spec §2.2, §5.1, §5.2.
     */
    static void e8ThreeBesideTheCaster(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = FangGameTests.caster(helper, NORTH);
        discardLeftoverVexes(helper);

        // Act
        Request request = EvokingCaster.request(player, EvokerSpell.VEXES);

        // Assert
        helper.assertValueEqual(request, Request.STARTED, "request");
        MobEffectInstance casting = requireEffect(helper, player, ModEffects.CASTING_VEXES);
        helper.assertValueEqual(casting.getDuration(), EvokerSpell.VEXES.castingTicks(), "casting ticks");
        FangGameTests.step(player);
        helper.assertTrue(
                vexesAround(helper.getLevel(), helper.absolutePos(FEET)).isEmpty(), "none before the warmup");
        helper.runAfterDelay(WARMUP, () -> {
            FangGameTests.step(player);
            BlockPos feet = helper.absolutePos(FEET);
            List<BoundVex> vexes = vexesAround(helper.getLevel(), feet);
            helper.assertValueEqual(vexes.size(), VexRing.SUMMON_COUNT, "three vexes");
            for (BoundVex vex : vexes) {
                BlockPos origin = vex.getBoundOrigin();
                if (origin == null) {
                    throw helper.assertionException("a summoned vex has a bound origin");
                }
                helper.assertValueEqual(origin.getY(), feet.getY() + 1, "spawned one block up");
                int distance = chebyshev(origin, feet);
                helper.assertTrue(
                        distance >= VexRing.MIN_DISTANCE && distance <= VexRing.MAX_DISTANCE,
                        "spawned 2-3 blocks away, got " + distance);
                helper.assertTrue(isSummonedBy(vex, player), "marked with the summoner");
                helper.assertValueEqual(
                        vex.getAttributeValue(Attributes.FOLLOW_RANGE), GuardArea.FOLLOW_RANGE, "range");
                helper.assertTrue(vex.getMainHandItem().is(Items.IRON_SWORD), "the evoker's iron sword");
                helper.assertValueEqual(FangGameTests.savedInt(vex, "life_ticks"), Integer.MIN_VALUE, "no life limit");
            }
            helper.succeed();
        });
    }

    /**
     * When a player presses V, should hear none of the evoker's prepare sounds at the press (vanilla's summon sound is
     * a long rush of water-like noise), and the cast sound (a magic poof) once the warmup has passed.
     *
     * <p>Method under test: {@link EvokingCaster#request}, then {@link EvokingCaster#tick}
     *
     * <p>Functional spec §2.2.
     */
    static void summonSounds(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = FangGameTests.caster(helper, NORTH);
        discardLeftoverVexes(helper);
        drainSounds(player);

        // Act
        Request request = EvokingCaster.request(player, EvokerSpell.VEXES);

        // Assert
        helper.assertValueEqual(request, Request.STARTED, "setup: the press starts");
        List<SoundEvent> atPress = drainSounds(player);
        helper.assertFalse(atPress.contains(SoundEvents.EVOKER_PREPARE_SUMMON), "no prepare-summon sound");
        helper.assertFalse(atPress.contains(SoundEvents.EVOKER_PREPARE_ATTACK), "no prepare-attack sound");
        helper.assertFalse(atPress.contains(SoundEvents.EVOKER_CAST_SPELL), "no cast sound yet");
        helper.runAfterDelay(WARMUP, () -> {
            FangGameTests.step(player);
            List<SoundEvent> atCast = drainSounds(player);
            helper.assertTrue(atCast.contains(SoundEvents.EVOKER_CAST_SPELL), "the cast sound");
            helper.assertFalse(atCast.contains(SoundEvents.EVOKER_PREPARE_SUMMON), "still no prepare-summon");
            helper.succeed();
        });
    }

    /**
     * When the summoner is on a scoreboard team, should put every summoned vex on that team.
     *
     * <p>Method under test: {@link VexSummons#summon}
     *
     * <p>Puts the summoner on a team, so it runs in the {@code team_mutation} batch. Synchronous on purpose: mock
     * players share one scoreboard name, so the team briefly holds every mock player of the batch and must be gone
     * before the tick ends. Do not add a {@code runAfterDelay}. The body ends in its first tick, so its
     * {@code finally} discards the vexes along with the team.
     *
     * <p>Functional spec §5.1.
     */
    static void e9JoinTheTeam(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        Scoreboard scoreboard = helper.getLevel().getScoreboard();
        withTeam(scoreboard, "spellcraft_vexes_e9", team -> {
            scoreboard.addPlayerToTeam(player.getScoreboardName(), team);

            // Act
            List<BoundVex> vexes = VexSummons.summon(helper.getLevel(), player);
            try {
                // Assert
                helper.assertValueEqual(vexes.size(), VexRing.SUMMON_COUNT, "three vexes");
                for (BoundVex vex : vexes) {
                    helper.assertTrue(team.equals(vex.getTeam()), "on the summoner's team");
                }
            } finally {
                vexes.forEach(Entity::discard);
            }
        });
        helper.succeed();
    }

    /**
     * When the owner's trail flame reaches the owner's summon and a stranger's, should spare the first and not the
     * second. Vexes are fire immune ({@code EntityTypes.VEX} is {@code fireImmune()}), so they could not show a burn;
     * the decision is tested through the exact call {@code TrailFireBlock} makes.
     *
     * <p>Method under test: {@link TrailFires#isSpared}, through {@link AllyAttachments#SUMMONER}
     *
     * <p>Functional spec §4.1, §4.2.
     */
    static void e12TrailSparesSummons(GameTestHelper helper) {
        // Arrange
        TrailGameTests.floors(helper);
        ServerPlayer owner = TrailGameTests.trailingPlayer(helper);
        TrailGameTests.teleport(helper, owner, TrailGameTests.D);
        helper.assertTrue(TrailGameTests.light(helper, owner, TrailGameTests.A), "lit A");
        Vex mine = summonedVex(helper, TrailGameTests.B, owner.getUUID());
        Vex stranger = summonedVex(helper, TrailGameTests.C, UUID.randomUUID());
        whenDone(helper, () -> {
            TrailGameTests.forget(helper, owner);
            mine.discard();
            stranger.discard();
        });

        // Act
        boolean spareMine =
                TrailGameTests.ledger(helper).isSpared(helper.getLevel(), helper.absolutePos(TrailGameTests.A), mine);
        boolean spareStranger = TrailGameTests.ledger(helper)
                .isSpared(helper.getLevel(), helper.absolutePos(TrailGameTests.A), stranger);

        // Assert
        helper.assertTrue(spareMine, "the flame spares the owner's summon");
        helper.assertFalse(spareStranger, "the flame does not spare a stranger's summon");
        helper.succeed();
    }

    /**
     * When the player presses V in the Overworld and moves to the Nether before the perform, should summon the three
     * vexes beside the player in the Nether and none in the Overworld. {@code toNether} carves a safe pocket above the
     * player's own coordinates, so it cannot overlap {@code fangs_e16_dimension_change}'s, and cleans up the pocket
     * and the player.
     *
     * <p>Method under test: {@link EvokingCaster#tick}, then {@link VexSummons#summon}
     *
     * <p>Functional spec §2.4.
     */
    static void e16SummonedInTheNether(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = FangGameTests.caster(helper, NORTH);
        helper.assertValueEqual(EvokingCaster.request(player, EvokerSpell.VEXES), Request.STARTED, "request");

        // Act
        BlockPos netherFeet = FangGameTests.toNether(helper, player);
        ServerLevel nether = player.level();
        helper.assertValueEqual(nether.dimension(), Level.NETHER, "setup: the player is in the Nether");

        // Assert: poll, stepping each time; the step performs once, when due, and is a no-op after that
        helper.succeedWhen(() -> {
            FangGameTests.step(player);
            helper.assertTrue(
                    vexesAround(helper.getLevel(), helper.absolutePos(FEET)).isEmpty(), "none in the Overworld");
            List<BoundVex> vexes = vexesAround(nether, netherFeet);
            helper.assertValueEqual(vexes.size(), VexRing.SUMMON_COUNT, "three vexes in the Nether");
        });
    }

    /**
     * When the difficulty is Peaceful, should leave a Bound Vex already out alive and let a player's V press summon
     * three more: a Bound Vex is a tamed animal, which Peaceful keeps (Evoking corrections spec §2.1).
     *
     * <p>Method under test: {@link EvokingCaster#request}, and {@link net.minecraft.world.entity.Mob#checkDespawn}
     *
     * <p>Sets the server difficulty, which is global, so it runs alone in the {@code peaceful} batch; the difficulty
     * is restored through {@code whenDone}.
     *
     * <p>Functional spec §5.4.
     */
    static void vexesWorkOnPeaceful(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = FangGameTests.caster(helper, NORTH);
        discardLeftoverVexes(helper);
        BoundVex parkedVex = BoundVexTestSupport.parked(helper, BoundVexTestSupport.VEX_SPOT, player);
        MinecraftServer server = helper.getLevel().getServer();
        Difficulty saved = helper.getLevel().getDifficulty();
        whenDone(helper, () -> server.setDifficulty(saved, true));
        server.setDifficulty(Difficulty.PEACEFUL, true);

        // Act
        parkedVex.checkDespawn();
        Request request = EvokingCaster.request(player, EvokerSpell.VEXES);

        // Assert
        helper.assertFalse(parkedVex.isRemoved(), "a Bound Vex already out stays on Peaceful");
        helper.assertValueEqual(request, Request.STARTED, "the press starts on Peaceful");
        helper.runAfterDelay(WARMUP, () -> {
            FangGameTests.step(player);
            List<BoundVex> others = vexesAround(helper.getLevel(), helper.absolutePos(FEET)).stream()
                    .filter(vex -> !vex.equals(parkedVex))
                    .toList();
            helper.assertValueEqual(others.size(), VexRing.SUMMON_COUNT, "three new vexes besides the parked one");
            helper.succeed();
        });
    }

    /**
     * When a summoned vex weighs a candidate, should call a stranger player prey and spare the summoner's teammate,
     * tamed pet and other summon and an armor stand; while the summoner is offline, nothing is prey.
     *
     * <p>Method under test: {@link BoundVex#isPrey(ServerLevel, UUID, LivingEntity)}
     *
     * <p>Puts the summoner on a team, so it runs in the {@code team_mutation} batch. Synchronous on purpose: mock
     * players share one scoreboard name, so the stranger is checked before the team exists.
     *
     * <p>Functional spec §4.1, §5.5, §7.4.
     */
    static void preyRule(GameTestHelper helper) {
        // Arrange
        ServerLevel level = helper.getLevel();
        ServerPlayer summoner = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        UUID id = summoner.getUUID();
        ServerPlayer stranger = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        Wolf pet = helper.spawn(EntityTypes.WOLF, FEET);
        pet.tame(summoner);
        Vex otherSummon = GameTestSupport.vexOwnedBy(level, id);
        ArmorStand stand = helper.spawn(EntityTypes.ARMOR_STAND, FEET);
        Pig pig = FangGameTests.pig(helper, FEET);
        Zombie teammate = helper.spawn(EntityTypes.ZOMBIE, FEET);
        Vex summonedVex = summonedVex(helper, FEET, id);
        Scoreboard scoreboard = level.getScoreboard();

        // Act & Assert
        helper.assertTrue(BoundVex.isPrey(level, id, stranger), "a stranger player is prey");
        helper.assertFalse(BoundVex.isPrey(level, id, pet), "the summoner's tamed pet is not");
        helper.assertFalse(BoundVex.isPrey(level, id, otherSummon), "a vex the summoner owns (vanilla owner) is not");
        helper.assertFalse(
                BoundVex.isPrey(level, id, summonedVex), "a vex carrying the summoner's mark (attachment) is not");
        helper.assertFalse(BoundVex.isPrey(level, id, stand), "an armor stand is not");
        helper.assertTrue(BoundVex.isPrey(level, id, pig), "setup: a pig is prey while the summoner is online");
        helper.assertFalse(
                BoundVex.isPrey(level, UUID.randomUUID(), pig), "nothing is prey while the summoner is offline");
        helper.assertTrue(BoundVex.isPrey(level, id, teammate), "setup: the zombie is prey before the team exists");
        withTeam(scoreboard, "spellcraft_vexes_prey", team -> {
            scoreboard.addPlayerToTeam(summoner.getScoreboardName(), team);
            scoreboard.addPlayerToTeam(teammate.getScoreboardName(), team);
            helper.assertFalse(BoundVex.isPrey(level, id, teammate), "the summoner's teammate is not");
        });
        pet.discard();
        stand.discard();
        pig.discard();
        teammate.discard();
        summonedVex.discard();
        helper.succeed();
    }
}
