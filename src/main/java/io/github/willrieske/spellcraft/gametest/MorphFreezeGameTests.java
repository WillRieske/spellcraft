package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.MorphTestSupport.awake;
import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.morph.Freezes;
import io.github.willrieske.spellcraft.morph.MorphAttachments;
import io.github.willrieske.spellcraft.spell.AllyAttachments;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.zombie.ZombifiedPiglin;
import net.minecraft.world.phys.Vec3;

/** The freeze of a collected mob (Morph spec §2.5, §14 Freeze). */
final class MorphFreezeGameTests {
    /** The freeze these tests use: short, so the thaw comes inside the test. */
    private static final int FREEZE = 20;

    private MorphFreezeGameTests() {}

    static void registerAll() {
        add(
                "a_walking_a_flying_and_a_boss_mob_freeze_and_thaw",
                MorphFreezeGameTests::aWalkingAFlyingAndABossMobFreezeAndThaw);
        add("a_freeze_outlives_a_save_and_load", MorphFreezeGameTests::aFreezeOutlivesASaveAndLoad);
        add(
                "a_mob_loaded_after_its_freeze_ended_thaws_at_once",
                MorphFreezeGameTests::aMobLoadedAfterItsFreezeEndedThawsAtOnce);
        add("a_second_freeze_starts_the_time_again", MorphFreezeGameTests::aSecondFreezeStartsTheTimeAgain);
        add("a_mob_frozen_for_good_is_never_thawed", MorphFreezeGameTests::aMobFrozenForGoodIsNeverThawed);
        add(
                "a_frozen_pig_struck_by_lightning_stays_frozen_to_the_same_time",
                MorphFreezeGameTests::aFrozenPigStruckByLightningStaysFrozenToTheSameTime);
        add("a_cure_hold_keeps_the_flag_after_the_thaw", MorphFreezeGameTests::aCureHoldKeepsTheFlagAfterTheThaw);
        add("a_hissing_creeper_stops_hissing", MorphFreezeGameTests::aHissingCreeperStopsHissing);
        add("a_lit_creeper_stays_lit", MorphFreezeGameTests::aLitCreeperStaysLit);
        add("a_frozen_mob_in_the_air_stays_put", MorphFreezeGameTests::aFrozenMobInTheAirStaysPut);
    }

    /** Registers {@code body} as the padded test {@code morph_freeze_<name>}, in the shared batch. */
    private static void add(String name, Consumer<GameTestHelper> body) {
        FangGameTests.addPadded(SHARED, "morph_freeze_" + name, body);
    }

    /**
     * When a husk, a bat and a wither are frozen for 20 ticks, should each have the no-AI flag and a marker, and 5
     * ticks after the end have neither.
     *
     * <p>Method under test: {@link Freezes#freeze} and the level-tick thaw
     *
     * <p>Morph spec §2.5.
     */
    static void aWalkingAFlyingAndABossMobFreezeAndThaw(GameTestHelper helper) {
        // Arrange
        List<Mob> mobs = List.of(
                awake(helper, EntityTypes.HUSK), awake(helper, EntityTypes.BAT), awake(helper, EntityTypes.WITHER));

        // Act
        mobs.forEach(mob -> Freezes.freeze(mob, FREEZE));

        // Assert
        for (Mob mob : mobs) {
            helper.assertTrue(mob.isNoAi() && Freezes.isFrozen(mob), "frozen: " + mob.getType());
        }
        helper.runAfterDelay(FREEZE + 5, () -> {
            for (Mob mob : mobs) {
                helper.assertFalse(mob.isNoAi(), "the flag is off again: " + mob.getType());
                helper.assertFalse(Freezes.isFrozen(mob), "the marker is gone: " + mob.getType());
            }
            helper.succeed();
        });
    }

    /**
     * When a frozen cow is saved and loaded as a new copy, should the copy be frozen and thaw on the same time.
     *
     * <p>Method under test: {@link Freezes} join handling
     *
     * <p>Morph spec §2.5.
     */
    static void aFreezeOutlivesASaveAndLoad(GameTestHelper helper) {
        // Arrange
        ServerLevel level = helper.getLevel();
        Mob cow = awake(helper, EntityTypes.COW);
        Freezes.freeze(cow, FREEZE);
        long endsAt = cow.getData(MorphAttachments.FROZEN).endsAt();

        // Act
        Mob copy = (Mob) GameTestSupport.reloaded(level, cow);
        cow.discard();
        level.addFreshEntity(copy);
        GameTestSupport.whenDone(helper, copy::discard);

        // Assert
        helper.assertTrue(copy.isNoAi() && Freezes.isFrozen(copy), "the copy is frozen");
        helper.assertValueEqual(copy.getData(MorphAttachments.FROZEN).endsAt(), endsAt, "the same end time");
        helper.runAfterDelay(FREEZE + 5, () -> {
            helper.assertFalse(copy.isNoAi(), "the copy thawed on time");
            helper.succeed();
        });
    }

    /**
     * When a frozen cow is saved, its freeze ends while it is away, and it is loaded, should it thaw as it joins.
     *
     * <p>Method under test: {@link Freezes} join handling
     *
     * <p>Morph spec §14 (Freeze).
     */
    static void aMobLoadedAfterItsFreezeEndedThawsAtOnce(GameTestHelper helper) {
        // Arrange
        ServerLevel level = helper.getLevel();
        Mob cow = awake(helper, EntityTypes.COW);
        Freezes.freeze(cow, 1);
        Mob copy = (Mob) GameTestSupport.reloaded(level, cow);
        cow.discard();
        GameTestSupport.whenDone(helper, copy::discard);

        // Act
        helper.runAfterDelay(5, () -> {
            level.addFreshEntity(copy);

            // Assert
            helper.assertFalse(copy.isNoAi(), "thawed as it joined");
            helper.assertFalse(Freezes.isFrozen(copy), "no marker left");
            helper.succeed();
        });
    }

    /**
     * When a frozen cow is frozen again 15 ticks in, should it still be frozen 25 ticks after the first freeze and
     * thawed 5 ticks after the second one ends.
     *
     * <p>Method under test: {@link Freezes#freeze}
     *
     * <p>Morph spec §2.5.
     */
    static void aSecondFreezeStartsTheTimeAgain(GameTestHelper helper) {
        // Arrange
        Mob cow = awake(helper, EntityTypes.COW);
        Freezes.freeze(cow, FREEZE);

        // Act
        helper.runAfterDelay(15, () -> Freezes.freeze(cow, FREEZE));

        // Assert
        helper.runAfterDelay(25, () -> helper.assertTrue(cow.isNoAi(), "still frozen after the first end"));
        helper.runAfterDelay(15 + FREEZE + 5, () -> {
            helper.assertFalse(cow.isNoAi(), "thawed after the second end");
            helper.succeed();
        });
    }

    /**
     * When a cow that already has the no-AI flag (set by a command) is frozen, should it get no marker and keep the
     * flag after the freeze would have ended.
     *
     * <p>Method under test: {@link Freezes#freeze}
     *
     * <p>Morph spec §2.5.
     */
    static void aMobFrozenForGoodIsNeverThawed(GameTestHelper helper) {
        // Arrange
        Mob cow = awake(helper, EntityTypes.COW);
        cow.setNoAi(true);

        // Act
        Freezes.freeze(cow, FREEZE);

        // Assert
        helper.assertFalse(Freezes.isFrozen(cow), "no marker");
        helper.runAfterDelay(FREEZE + 5, () -> {
            helper.assertTrue(cow.isNoAi(), "still frozen for good");
            helper.succeed();
        });
    }

    /**
     * When a frozen pig is struck by lightning, should the zombified piglin it turns into be frozen to the same end
     * time and thaw then.
     *
     * <p>Method under test: {@code Freezes.onConversion}
     *
     * <p>Morph spec §2.5.
     */
    static void aFrozenPigStruckByLightningStaysFrozenToTheSameTime(GameTestHelper helper) {
        // Arrange
        Mob pig = awake(helper, EntityTypes.PIG);
        Freezes.freeze(pig, FREEZE);
        long endsAt = pig.getData(MorphAttachments.FROZEN).endsAt();
        LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(helper.getLevel(), EntitySpawnReason.TRIGGERED);
        if (bolt == null) {
            throw helper.assertionException("setup: a lightning bolt");
        }

        // Act
        pig.thunderHit(helper.getLevel(), bolt);

        // Assert
        List<ZombifiedPiglin> piglins = List.copyOf(helper.getLevel()
                .getEntitiesOfClass(ZombifiedPiglin.class, pig.getBoundingBox().inflate(2.0)));
        piglins.forEach(piglin -> GameTestSupport.whenDone(helper, piglin::discard));
        helper.assertValueEqual(piglins.size(), 1, "one zombified piglin");
        ZombifiedPiglin piglin = piglins.getFirst();
        helper.assertTrue(Freezes.isFrozen(piglin), "the piglin is frozen");
        helper.assertValueEqual(piglin.getData(MorphAttachments.FROZEN).endsAt(), endsAt, "to the same time");
        helper.runAfterDelay(FREEZE + 5, () -> {
            helper.assertFalse(piglin.isNoAi(), "the piglin thawed on time");
            helper.succeed();
        });
    }

    /**
     * When a frozen zombie villager gets the Bound Vex cure's hold before its freeze ends, should the thaw remove the
     * marker but leave the no-AI flag (the cure holds it).
     *
     * <p>Method under test: the thaw in {@link Freezes}
     *
     * <p>Morph spec §14 (Freeze).
     */
    static void aCureHoldKeepsTheFlagAfterTheThaw(GameTestHelper helper) {
        // Arrange
        Mob zombieVillager = awake(helper, EntityTypes.ZOMBIE_VILLAGER);
        Freezes.freeze(zombieVillager, FREEZE);

        // Act
        zombieVillager.setData(AllyAttachments.CURE, helper.getLevel().getGameTime());

        // Assert
        helper.runAfterDelay(FREEZE + 5, () -> {
            helper.assertFalse(Freezes.isFrozen(zombieVillager), "the marker is gone");
            helper.assertTrue(zombieVillager.isNoAi(), "the cure still holds the flag");
            helper.succeed();
        });
    }

    /**
     * When a hissing creeper (swell direction 1, not lit) is frozen, should its swell direction turn to -1.
     *
     * <p>Method under test: {@link Freezes#freeze}
     *
     * <p>Morph spec §2.5; this plan's decision 2.
     */
    static void aHissingCreeperStopsHissing(GameTestHelper helper) {
        // Arrange
        Creeper creeper = awake(helper, EntityTypes.CREEPER);
        creeper.setSwellDir(1);

        // Act
        Freezes.freeze(creeper, FREEZE);

        // Assert
        helper.assertValueEqual(creeper.getSwellDir(), -1, "the fuse runs back down");
        helper.succeed();
    }

    /**
     * When a creeper lit with flint and steel (swell direction 1) is frozen, should its swell direction stay 1.
     *
     * <p>Method under test: {@link Freezes#freeze}
     *
     * <p>Morph spec §2.5; this plan's decision 2.
     */
    static void aLitCreeperStaysLit(GameTestHelper helper) {
        // Arrange
        Creeper creeper = awake(helper, EntityTypes.CREEPER);
        creeper.ignite();
        creeper.setSwellDir(1);

        // Act
        Freezes.freeze(creeper, FREEZE);

        // Assert
        helper.assertValueEqual(creeper.getSwellDir(), 1, "the fuse keeps burning");
        helper.succeed();
    }

    /**
     * When a cow with gravity on, in the air, is frozen, should its position be the same 10 ticks later.
     *
     * <p>Method under test: {@link Freezes#freeze}
     *
     * <p>Morph spec §2.5.
     */
    static void aFrozenMobInTheAirStaysPut(GameTestHelper helper) {
        // Arrange
        Mob cow = awake(helper, EntityTypes.COW);
        cow.setNoGravity(false);
        Freezes.freeze(cow, FREEZE);
        Vec3 before = cow.position();

        // Act & Assert
        helper.runAfterDelay(10, () -> {
            helper.assertValueEqual(cow.position(), before, "the frozen cow did not move");
            helper.succeed();
        });
    }
}
