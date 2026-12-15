package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.MorphTestSupport.plain;
import static io.github.willrieske.spellcraft.gametest.MorphTestSupport.player;
import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.morph.MorphEntry;
import java.util.HashSet;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.phys.Vec3;

/** What a mob's entry keeps of its look, and that a mob built from it is a calm one (Morph spec §2.3, §2.4). */
final class MorphEntryGameTests {
    private MorphEntryGameTests() {}

    static void registerAll() {
        add("an_entry_keeps_the_look_and_drops_the_rest", MorphEntryGameTests::anEntryKeepsTheLookAndDropsTheRest);
        add(
                "a_villagers_entry_keeps_its_job_not_its_trades",
                MorphEntryGameTests::aVillagersEntryKeepsItsJobNotItsTrades);
        add(
                "two_mobs_built_from_one_entry_have_their_own_ids",
                MorphEntryGameTests::twoMobsBuiltFromOneEntryHaveTheirOwnIds);
        add("a_mob_built_from_a_lit_creeper_is_calm", MorphEntryGameTests::aMobBuiltFromALitCreeperIsCalm);
        add("a_mob_built_from_a_vex_has_no_life_limit", MorphEntryGameTests::aMobBuiltFromAVexHasNoLifeLimit);
        add(
                "a_mob_built_from_a_charging_wither_does_not_charge",
                MorphEntryGameTests::aMobBuiltFromAChargingWitherDoesNotCharge);
        add(
                "a_mob_built_from_a_curing_zombie_villager_is_not_curing",
                MorphEntryGameTests::aMobBuiltFromACuringZombieVillagerIsNotCuring);
        add("a_baby_stays_a_baby", MorphEntryGameTests::aBabyStaysABaby);
    }

    private static void add(String name, Consumer<GameTestHelper> body) {
        FangGameTests.addPadded(SHARED, "morph_entry_" + name, body);
    }

    /**
     * When an entry is made from a named, tamed wolf and from a dyed, sheared sheep, the look should hold the name,
     * the collar color, the wool color and the sheared flag, and should hold no UUID, owner, health or position.
     *
     * <p>Method under test: {@link MorphEntry#of}
     *
     * <p>Morph spec §2.3, §2.4.
     */
    static void anEntryKeepsTheLookAndDropsTheRest(GameTestHelper helper) {
        // Arrange
        ServerPlayer owner = player(helper);
        Wolf wolf = plain(helper, EntityTypes.WOLF);
        wolf.setCustomName(Component.literal("Rex"));
        wolf.tame(owner);
        Sheep sheep = plain(helper, EntityTypes.SHEEP);
        sheep.setColor(DyeColor.RED);
        sheep.setSheared(true);

        // Act
        MorphEntry wolfEntry = MorphEntry.of(wolf);
        CompoundTag sheepLook = MorphEntry.of(sheep).look();

        // Assert
        helper.assertValueEqual(wolfEntry.kind(), EntityTypes.WOLF, "the entry's kind");
        for (String kept : List.of("CustomName", "CollarColor", "variant")) {
            helper.assertTrue(wolfEntry.look().contains(kept), "the wolf's look keeps " + kept);
        }
        for (String dropped : List.of("UUID", "Owner", "Health", "Pos", "Sitting", "NoAI", "attributes")) {
            helper.assertFalse(wolfEntry.look().contains(dropped), "the wolf's look drops " + dropped);
        }
        helper.assertTrue(
                sheepLook.contains("Color") && sheepLook.contains("Sheared"), "the sheep's look keeps its wool");
        helper.succeed();
    }

    /**
     * When an entry is made from a villager with a job, the look should hold its job and clothes and should not hold
     * its trades, gossip or pockets.
     *
     * <p>Method under test: {@link MorphEntry#of}
     *
     * <p>Morph spec §2.3, §2.4.
     */
    static void aVillagersEntryKeepsItsJobNotItsTrades(GameTestHelper helper) {
        // Arrange
        Villager villager = plain(helper, EntityTypes.VILLAGER);
        villager.setVillagerData(ScrollTestSupport.sampleVillagerData(helper));
        villager.getOffers(); // trades are generated on first use; until then the save has no Offers key
        CompoundTag source = GameTestSupport.saved(villager);
        for (String present : List.of("Offers", "Gossips", "Inventory", "Xp", "FoodLevel")) {
            helper.assertTrue(source.contains(present), "setup: the villager's save holds " + present);
        }

        // Act
        CompoundTag look = MorphEntry.of(villager).look();
        Mob built = MorphEntry.of(villager).create(helper.getLevel());

        // Assert
        helper.assertTrue(look.contains("VillagerData"), "the look keeps the job and clothes");
        for (String dropped : List.of("Offers", "Gossips", "Inventory", "Xp", "FoodLevel")) {
            helper.assertFalse(look.contains(dropped), "the look drops " + dropped);
        }
        helper.assertTrue(
                built instanceof Villager copy && copy.getVillagerData().equals(villager.getVillagerData()),
                "a mob built from the entry has the same job and clothes");
        helper.succeed();
    }

    /**
     * When two mobs are built from one wolf's entry and added beside the wolf, all three should be in the level with
     * three different UUIDs: the entry never carries the collected mob's UUID. (The same with two real shells and two
     * riders is Task 7b's {@code twoShellsOfOneKindHaveTheirOwnIds}.)
     *
     * <p>Method under test: {@link MorphEntry#create}
     *
     * <p>Morph spec §10 ("mob data copied into an entry must never carry it"), §16.
     */
    static void twoMobsBuiltFromOneEntryHaveTheirOwnIds(GameTestHelper helper) {
        // Arrange
        ServerLevel level = helper.getLevel();
        Wolf wolf = plain(helper, EntityTypes.WOLF);
        MorphEntry entry = MorphEntry.of(wolf);

        // Act
        Mob first = added(helper, entry);
        Mob second = added(helper, entry);

        // Assert
        helper.assertValueEqual(
                new HashSet<>(List.of(wolf.getUUID(), first.getUUID(), second.getUUID())).size(),
                3,
                "different UUIDs among the three");
        for (Mob mob : List.of(wolf, first, second)) {
            helper.assertTrue(mob.equals(level.getEntity(mob.getUUID())), "each one is in the level under its own id");
        }
        helper.succeed();
    }

    /** A mob built from {@code entry}, frozen and hanging in the level, discarded when the test ends. */
    private static Mob added(GameTestHelper helper, MorphEntry entry) {
        Mob mob = entry.create(helper.getLevel());
        if (mob == null) {
            throw helper.assertionException("setup: the entry builds a mob");
        }
        Vec3 at = helper.absoluteVec(MorphTestSupport.HANG);
        mob.snapTo(at.x, at.y, at.z, 0.0F, 0.0F);
        mob.setNoAi(true);
        mob.setNoGravity(true);
        helper.assertTrue(helper.getLevel().addFreshEntity(mob), "setup: the built mob joins the level");
        GameTestSupport.whenDone(helper, mob::discard);
        return mob;
    }

    /**
     * When a mob is built from a lit creeper's entry, it should not be lit.
     *
     * <p>Method under test: {@link MorphEntry#of} and {@link MorphEntry#create}
     *
     * <p>Morph spec §2.4.
     */
    static void aMobBuiltFromALitCreeperIsCalm(GameTestHelper helper) {
        // Arrange
        Creeper creeper = plain(helper, EntityTypes.CREEPER);
        creeper.ignite();
        helper.assertTrue(creeper.isIgnited(), "setup: the creeper is lit");

        // Act
        Mob built = MorphEntry.of(creeper).create(helper.getLevel());

        // Assert
        helper.assertTrue(built instanceof Creeper calm && !calm.isIgnited(), "the built creeper is not lit");
        helper.succeed();
    }

    /**
     * When a mob is built from a vex that has a life limit and an owner, its save should hold no life limit and no
     * owner, and the vex should have no owner.
     *
     * <p>Method under test: {@link MorphEntry#of} and {@link MorphEntry#create}
     *
     * <p>Morph spec §2.4.
     */
    static void aMobBuiltFromAVexHasNoLifeLimit(GameTestHelper helper) {
        // Arrange
        Vex vex = plain(helper, EntityTypes.VEX);
        vex.setLimitedLife(20);
        vex.setOwner(plain(helper, EntityTypes.EVOKER));
        CompoundTag source = GameTestSupport.saved(vex);
        helper.assertTrue(source.contains("life_ticks"), "setup: the vex has a life limit");
        helper.assertTrue(source.contains("owner"), "setup: the vex has an owner");

        // Act
        Mob built = MorphEntry.of(vex).create(helper.getLevel());

        // Assert
        helper.assertTrue(built instanceof Vex, "the entry builds a vex");
        CompoundTag saved = GameTestSupport.saved(built);
        helper.assertFalse(saved.contains("life_ticks"), "the built vex has no life limit");
        helper.assertFalse(saved.contains("owner"), "and no owner in its save");
        helper.assertTrue(((Vex) built).getOwner() == null, "and no owner");
        helper.succeed();
    }

    /**
     * When a mob is built from a wither that is charging up, it should have no charge-up left.
     *
     * <p>Method under test: {@link MorphEntry#of} and {@link MorphEntry#create}
     *
     * <p>Morph spec §2.4, §14 (Special kinds).
     */
    static void aMobBuiltFromAChargingWitherDoesNotCharge(GameTestHelper helper) {
        // Arrange
        WitherBoss wither = plain(helper, EntityTypes.WITHER);
        wither.setInvulnerableTicks(220);

        // Act
        Mob built = MorphEntry.of(wither).create(helper.getLevel());

        // Assert
        helper.assertTrue(
                built instanceof WitherBoss calm && calm.getInvulnerableTicks() == 0,
                "the built wither is not charging");
        helper.succeed();
    }

    /**
     * When a mob is built from a zombie villager that is being cured, it should not be converting, and it should keep
     * the job and clothes.
     *
     * <p>Method under test: {@link MorphEntry#of} and {@link MorphEntry#create}
     *
     * <p>Morph spec §2.4.
     */
    static void aMobBuiltFromACuringZombieVillagerIsNotCuring(GameTestHelper helper) {
        // Arrange
        ZombieVillager zombieVillager = plain(helper, EntityTypes.ZOMBIE_VILLAGER);
        zombieVillager.setVillagerData(ScrollTestSupport.sampleVillagerData(helper));
        zombieVillager.startConverting(null, 600);
        helper.assertTrue(zombieVillager.isConverting(), "setup: the zombie villager is being cured");

        // Act
        Mob built = MorphEntry.of(zombieVillager).create(helper.getLevel());

        // Assert
        helper.assertTrue(
                built instanceof ZombieVillager calm
                        && !calm.isConverting()
                        && calm.getVillagerData().equals(zombieVillager.getVillagerData()),
                "the built zombie villager is not converting and has the same job and clothes");
        helper.succeed();
    }

    /**
     * When mobs are built from a baby cow's and a baby zombie's entries, both should be babies, and the cow should
     * still be a baby of the same age forty ticks later (a baby stays a baby).
     *
     * <p>Method under test: {@link MorphEntry#of} and {@link MorphEntry#create}
     *
     * <p>Morph spec §2.4.
     */
    static void aBabyStaysABaby(GameTestHelper helper) {
        // Arrange
        Cow calf = plain(helper, EntityTypes.COW);
        calf.setBaby(true);
        Zombie child = plain(helper, EntityTypes.ZOMBIE);
        child.setBaby(true);

        // Act
        Mob builtCalf = added(helper, MorphEntry.of(calf));
        Mob builtChild = MorphEntry.of(child).create(helper.getLevel());

        // Assert
        helper.assertTrue(builtChild != null && builtChild.isBaby(), "the built zombie is a baby");
        helper.assertTrue(builtCalf.isBaby(), "the built cow is a baby");
        int age = ((AgeableMob) builtCalf).getAge();
        helper.startSequence()
                .thenExecuteAfter(40, () -> {
                    helper.assertTrue(builtCalf.isBaby(), "still a baby forty ticks later");
                    helper.assertValueEqual(((AgeableMob) builtCalf).getAge(), age, "the calf's age did not move");
                })
                .thenSucceed();
    }
}
