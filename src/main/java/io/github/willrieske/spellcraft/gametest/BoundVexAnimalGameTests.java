package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.BoundVexTestSupport.PREY_SPOT;
import static io.github.willrieske.spellcraft.gametest.BoundVexTestSupport.VEX_SPOT;
import static io.github.willrieske.spellcraft.gametest.BoundVexTestSupport.husk;
import static io.github.willrieske.spellcraft.gametest.BoundVexTestSupport.noTargets;
import static io.github.willrieske.spellcraft.gametest.BoundVexTestSupport.parked;
import static io.github.willrieske.spellcraft.gametest.BoundVexTestSupport.summoner;
import static io.github.willrieske.spellcraft.gametest.BoundVexTestSupport.unmarkedVex;
import static io.github.willrieske.spellcraft.gametest.GameTestSupport.whenDone;
import static io.github.willrieske.spellcraft.gametest.GameTestSupport.withTeam;
import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.evoking.BoundVex;
import io.github.willrieske.spellcraft.evoking.ModEntities;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.Scoreboard;

/**
 * GameTests of what a Bound Vex is to the game: its summoner's tamed, neutral animal, not a monster (Evoking
 * corrections spec §2). Registered in {@link SpellcraftGameTests}.
 *
 * <p>Functional spec §5.1, §5.2, §5.7, §8.1.
 */
public final class BoundVexAnimalGameTests {
    /** Ticks a test lets a dying mob run: a mob drops its experience when its death animation ends, at tick 20. */
    private static final int DEATH_TICKS = 40;

    /** How long a test with a death may run. */
    private static final int DEATH_LIMIT = 120;

    /** How long the flight test may run. */
    private static final int FLIGHT_LIMIT = 200;

    private BoundVexAnimalGameTests() {}

    /** Registers this class's tests. */
    static void registerAll() {
        SpellcraftGameTests.add(
                SHARED, "bound_vex_animal_is_a_tame_neutral_animal", BoundVexAnimalGameTests::isATameNeutralAnimal);
        SpellcraftGameTests.add(SHARED, "bound_vex_animal_loads_an_old_save", BoundVexAnimalGameTests::loadsAnOldSave);
        SpellcraftGameTests.add(SHARED, "bound_vex_animal_loads_a_new_save", BoundVexAnimalGameTests::loadsANewSave);
        SpellcraftGameTests.add(
                SHARED, "bound_vex_animal_anger_follows_the_target", BoundVexAnimalGameTests::angerFollowsTheTarget);
        SpellcraftGameTests.add(SHARED, "bound_vex_animal_is_no_farm_animal", BoundVexAnimalGameTests::isNoFarmAnimal);
        SpellcraftGameTests.add(
                SHARED,
                "bound_vex_animal_gives_no_experience",
                DEATH_LIMIT,
                0,
                BoundVexAnimalGameTests::givesNoExperience);
        FangGameTests.addPadded(
                SHARED,
                "bound_vex_animal_flies_through_blocks",
                FLIGHT_LIMIT,
                BoundVexAnimalGameTests::fliesThroughBlocks);
        SpellcraftGameTests.add(
                SHARED,
                "bound_vex_animal_its_kill_counts_as_its_summoners",
                DEATH_LIMIT,
                0,
                BoundVexAnimalGameTests::itsKillCountsAsItsSummoners);
        SpellcraftGameTests.add(
                SHARED,
                "bound_vex_animal_its_death_is_told_to_its_summoner",
                BoundVexAnimalGameTests::itsDeathIsToldToItsSummoner);
        SpellcraftGameTests.add(
                "team_mutation",
                "bound_vex_animal_joins_its_summoners_later_team",
                BoundVexAnimalGameTests::joinsItsSummonersLaterTeam);
        SpellcraftGameTests.add(
                SHARED,
                "bound_vex_animal_strangers_wolf_leaves_it_alone",
                BoundVexAnimalGameTests::strangersWolfLeavesItAlone);
    }

    /**
     * When a Bound Vex is summoned, should the game see a tamed, neutral animal of its summoner: no monster, no
     * {@code Enemy}, no {@code Vex}, a creature on the friendly sound slider, an ally of the summoner. A vex nobody
     * summoned is untamed and has no owner.
     *
     * <p>Method under test: {@link BoundVex#isTame}, {@link BoundVex#getOwnerReference}
     *
     * <p>Functional spec §5.7.
     */
    static void isATameNeutralAnimal(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = summoner(helper);
        Entity entity = parked(helper, VEX_SPOT, player);
        BoundVex unmarked = unmarkedVex(helper, VEX_SPOT);

        // Act
        BoundVex vex = (BoundVex) entity;

        // Assert
        helper.assertTrue(entity instanceof TamableAnimal, "a tamable animal");
        helper.assertTrue(entity instanceof NeutralMob, "a neutral mob");
        helper.assertFalse(entity instanceof Enemy, "no Enemy");
        helper.assertFalse(entity instanceof Monster, "no Monster");
        helper.assertFalse(entity instanceof Vex, "no Vex");
        helper.assertValueEqual(entity.getType().getCategory(), MobCategory.CREATURE, "a creature");
        helper.assertTrue(vex.isTame(), "tame");
        helper.assertValueEqual(vex.getOwner(), player, "its summoner owns it");
        helper.assertTrue(player.isAlliedTo(entity), "the summoner's ally");
        helper.assertValueEqual(entity.getSoundSource(), SoundSource.NEUTRAL, "the friendly sound slider");
        helper.assertFalse(unmarked.isTame(), "a vex nobody summoned is untamed");
        helper.assertTrue(unmarked.getOwnerReference() == null, "and has no owner");
        helper.succeed();
    }

    /**
     * When a save written before the class change (no owner, sitting or love tags, and left-handed) loads, should the
     * vex be tame under the same summoner, staying, a Caster, helmeted, posted where it was and right-handed.
     *
     * <p>Method under test: {@link BoundVex#readAdditionalSaveData}
     *
     * <p>Functional spec §5.1, §5.7.
     */
    static void loadsAnOldSave(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = summoner(helper);
        BoundVex vex = BoundVexTestSupport.stayingVex(helper, player, ItemStack.EMPTY);
        vex.setCaster(true);
        vex.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        CompoundTag tag = GameTestSupport.saved(vex);
        for (String key : List.of("Owner", "Sitting", "InLove", "LoveCause")) {
            tag.remove(key);
        }
        tag.putBoolean("LeftHanded", true);
        BlockPos post = vex.getBoundOrigin();

        // Act
        BoundVex loaded = (BoundVex) GameTestSupport.loaded(helper.getLevel(), ModEntities.BOUND_VEX.get(), tag);

        // Assert
        helper.assertTrue(loaded.isTame(), "tame");
        helper.assertValueEqual(loaded.summonerId(), Optional.of(player.getUUID()), "the same summoner");
        helper.assertTrue(loaded.isStaying(), "staying");
        helper.assertTrue(loaded.isCaster(), "a Caster");
        helper.assertTrue(loaded.getItemBySlot(EquipmentSlot.HEAD).is(Items.IRON_HELMET), "the helmet");
        helper.assertValueEqual(loaded.getBoundOrigin(), post, "the post");
        helper.assertFalse(loaded.isLeftHanded(), "right-handed");
        helper.succeed();
    }

    /**
     * When a vex saved today loads, should a summoned one stay tame under the same summoner and an unmarked one stay
     * untamed.
     *
     * <p>Method under test: {@link BoundVex#isTame}, through {@link GameTestSupport#reloaded}
     *
     * <p>Functional spec §5.7.
     */
    static void loadsANewSave(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = summoner(helper);
        BoundVex vex = parked(helper, VEX_SPOT, player);
        BoundVex unmarked = unmarkedVex(helper, VEX_SPOT);

        // Act
        BoundVex copy = (BoundVex) GameTestSupport.reloaded(helper.getLevel(), vex);
        BoundVex unmarkedCopy = (BoundVex) GameTestSupport.reloaded(helper.getLevel(), unmarked);

        // Assert
        helper.assertTrue(copy.isTame(), "still tame");
        helper.assertTrue(copy.isSummonedBy(player.getUUID()), "the same owner");
        helper.assertFalse(unmarkedCopy.isTame(), "an unmarked vex stays untamed");
        helper.succeed();
    }

    /**
     * When a vex has a target, should it be angry at it; with none, not angry.
     *
     * <p>Method under test: {@link BoundVex#getPersistentAngerTarget}, {@link BoundVex#getPersistentAngerEndTime}
     *
     * <p>Functional spec §5.7.
     */
    static void angerFollowsTheTarget(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = summoner(helper);
        BoundVex vex = noTargets(parked(helper, VEX_SPOT, player));
        Husk husk = husk(helper, PREY_SPOT);
        helper.assertFalse(vex.isAngry(), "setup: calm without a target");

        // Act
        vex.setTarget(husk);

        // Assert
        helper.assertTrue(vex.isAngry(), "angry with a target");
        helper.assertTrue(
                vex.getPersistentAngerTarget() != null
                        && vex.getPersistentAngerTarget().matches(husk),
                "the anger target is the target");
        vex.setTarget(null);
        helper.assertFalse(vex.isAngry(), "calm again once the target is cleared");
        helper.succeed();
    }

    /**
     * When a player clicks a Bound Vex with a lead, then with a golden dandelion, and the vex's age is made negative,
     * should not leash it, keep both items in hand, take neither wheat nor beef as food, and never be a baby.
     *
     * <p>Method under test: {@link BoundVex#isFood}, {@link BoundVex#canBeLeashed}, {@link BoundVex#canBeABaby}
     *
     * <p>Functional spec §5.2, §5.7, §8.1.
     */
    static void isNoFarmAnimal(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = summoner(helper);
        BoundVex vex = parked(helper, VEX_SPOT, player);

        // Act
        GameTestSupport.hold(player, new ItemStack(Items.LEAD));
        vex.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
        boolean leashed = vex.isLeashed();
        boolean leadKept = player.getMainHandItem().is(Items.LEAD);
        vex.setAge(-24000);
        boolean babyBeforeClick = vex.isBaby();
        GameTestSupport.hold(player, new ItemStack(Items.GOLDEN_DANDELION));
        vex.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
        boolean dandelionKept = player.getMainHandItem().is(Items.GOLDEN_DANDELION);
        vex.setBaby(true);

        // Assert
        helper.assertFalse(vex.isFood(new ItemStack(Items.WHEAT)), "wheat is no food");
        helper.assertFalse(vex.isFood(new ItemStack(Items.BEEF)), "beef is no food");
        helper.assertFalse(leashed, "no lead");
        helper.assertTrue(leadKept, "the lead stays in hand");
        helper.assertFalse(babyBeforeClick, "setup: a negative age makes no baby");
        helper.assertTrue(dandelionKept, "the dandelion stays in hand");
        helper.assertFalse(vex.isBaby(), "never a baby");
        helper.succeed();
    }

    /**
     * When a stranger kills a Bound Vex, should drop no experience orbs.
     *
     * <p>Method under test: {@code BoundVex#getBaseExperienceReward}
     *
     * <p>Functional spec §5.2, §5.7.
     */
    static void givesNoExperience(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = summoner(helper);
        BoundVex vex = parked(helper, VEX_SPOT, player);
        ServerPlayer stranger = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        MockPlayers.moveIntoTest(helper, stranger);

        // Act
        vex.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(stranger), 1000.0F);

        // Assert
        helper.assertTrue(vex.isDeadOrDying(), "setup: the stranger's hit killed it");
        helper.startSequence()
                .thenIdle(DEATH_TICKS)
                .thenExecute(() -> helper.assertTrue(
                        orbsNear(helper.getLevel(), vex.position()).isEmpty(), "a vex gives no experience"))
                .thenSucceed();
    }

    /**
     * When a Bound Vex with no goals has a wanted point beyond a wall of stone, should reach the far side, and
     * {@code noPhysics} should be off between its ticks.
     *
     * <p>Method under test: {@link BoundVex#tick}, {@code BoundVexMoveControl#tick}
     *
     * <p>Functional spec §5.7.
     */
    static void fliesThroughBlocks(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = summoner(helper);
        BoundVex vex = parked(helper, BoundVexTestSupport.AIR_SPOT, player);
        ServerLevel level = helper.getLevel();
        Vec3 start = vex.position();
        BlockPos wall = BlockPos.containing(start.x + 3.0, start.y, start.z);
        for (BlockPos pos : BlockPos.betweenClosed(wall.offset(0, -1, -1), wall.offset(0, 1, 1))) {
            level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
            BlockPos at = pos.immutable();
            whenDone(helper, () -> level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState()));
        }
        double farSide = wall.getX() + 2.0;

        // Act
        vex.getMoveControl().setWantedPosition(farSide + 1.0, start.y, start.z, 1.0);

        // Assert
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(vex.getX() > farSide, "on the far side of the wall"))
                .thenExecute(() -> helper.assertFalse(vex.noPhysics, "noPhysics is off between ticks"))
                .thenSucceed();
    }

    /**
     * When a Bound Vex kills a mob, should the mob drop experience as if the summoner had killed it; a mob that dies
     * of anything else drops none.
     *
     * <p>Method under test: {@code LivingEntity#resolvePlayerResponsibleForDamage}, through {@link BoundVex}
     *
     * <p>Functional spec §5.7.
     */
    static void itsKillCountsAsItsSummoners(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = summoner(helper);
        BoundVex vex = parked(helper, VEX_SPOT, player);
        ServerLevel level = helper.getLevel();
        Husk other = husk(helper, BoundVexTestSupport.FEET.north());
        Husk victim = husk(helper, PREY_SPOT);
        Vec3 victimAt = victim.position();
        Vec3 otherAt = other.position();

        // Act
        other.hurtServer(level, level.damageSources().generic(), 1000.0F);
        helper.startSequence()
                .thenIdle(DEATH_TICKS)
                .thenExecute(() -> {
                    helper.assertTrue(other.isDeadOrDying(), "setup: the other husk died");
                    helper.assertTrue(orbsNear(level, otherAt).isEmpty(), "no experience without the vex");
                    victim.hurtServer(level, level.damageSources().mobAttack(vex), 1000.0F);
                    helper.assertTrue(victim.isDeadOrDying(), "setup: the vex's hit killed the husk");
                })
                .thenWaitUntil(
                        () -> helper.assertFalse(orbsNear(level, victimAt).isEmpty(), "experience dropped"))
                .thenSucceed();
    }

    /**
     * When a Bound Vex dies, should its summoner get exactly one chat message, as for a pet.
     *
     * <p>Method under test: {@code TamableAnimal#die}, through {@link BoundVex}
     *
     * <p>Functional spec §5.7.
     */
    static void itsDeathIsToldToItsSummoner(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = summoner(helper);
        BoundVex vex = parked(helper, VEX_SPOT, player);
        Husk killer = husk(helper, PREY_SPOT);
        ServerLevel level = helper.getLevel();
        GameTestSupport.drainChat(player);

        // Act
        vex.hurtServer(level, level.damageSources().mobAttack(killer), 1000.0F);

        // Assert
        List<Component> chat = GameTestSupport.drainChat(player);
        helper.assertTrue(vex.isDeadOrDying(), "setup: the vex died");
        helper.assertValueEqual(chat.size(), 1, "one chat line to the summoner");
        helper.succeed();
    }

    /**
     * When a vex's summoner joins a team after the vex was made, should the vex be on that team.
     *
     * <p>Method under test: {@code TamableAnimal#getTeam}, through {@link BoundVex}
     *
     * <p>Puts the summoner on a team, so it runs in the {@code team_mutation} batch, synchronously.
     *
     * <p>Functional spec §5.7.
     */
    static void joinsItsSummonersLaterTeam(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = summoner(helper);
        BoundVex vex = parked(helper, VEX_SPOT, player);
        Scoreboard scoreboard = helper.getLevel().getScoreboard();
        helper.assertTrue(vex.getTeam() == null, "setup: no team yet");

        withTeam(scoreboard, "spellcraft_bound_vex_animal", team -> {
            // Act
            scoreboard.addPlayerToTeam(player.getScoreboardName(), team);

            // Assert
            helper.assertTrue(team.equals(vex.getTeam()), "the summoner's team");
        });
        helper.succeed();
    }

    /**
     * When a wolf tamed by another player is asked whether it wants to attack a Bound Vex, should say no; for a vex
     * nobody summoned it says yes, as for any untamed animal.
     *
     * <p>Method under test: {@code Wolf#wantsToAttack}, through {@link BoundVex#isTame}
     *
     * <p>Functional spec §5.7.
     */
    static void strangersWolfLeavesItAlone(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = summoner(helper);
        ServerPlayer stranger = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        BoundVex vex = parked(helper, VEX_SPOT, player);
        BoundVex unmarked = unmarkedVex(helper, VEX_SPOT);
        Wolf wolf = helper.spawn(EntityTypes.WOLF, PREY_SPOT);
        wolf.setNoAi(true);
        wolf.tame(stranger);
        whenDone(helper, wolf::discard);

        // Act
        boolean attacksSummoned = wolf.wantsToAttack(vex, stranger);
        boolean attacksUnmarked = wolf.wantsToAttack(unmarked, stranger);

        // Assert
        helper.assertFalse(attacksSummoned, "a tamed vex is left alone");
        helper.assertTrue(attacksUnmarked, "an untamed one is not");
        helper.succeed();
    }

    /** The experience orbs within 3 blocks of {@code where}. */
    private static List<ExperienceOrb> orbsNear(ServerLevel level, Vec3 where) {
        return level.getEntitiesOfClass(ExperienceOrb.class, new AABB(where, where).inflate(3.0));
    }
}
