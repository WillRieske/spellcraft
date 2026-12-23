package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.MorphTestSupport.plain;
import static io.github.willrieske.spellcraft.gametest.MorphTestSupport.player;
import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.evoking.BoundVex;
import io.github.willrieske.spellcraft.evoking.ModEntities;
import io.github.willrieske.spellcraft.morph.MorphEntry;
import io.github.willrieske.spellcraft.morph.Shells;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.SharedConstants;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.equine.Donkey;
import net.minecraft.world.entity.animal.fish.Pufferfish;
import net.minecraft.world.entity.animal.rabbit.Rabbit;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.cubemob.Slime;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.Vec3;

/** What a mob's entry keeps of its appearance, and that a mob built from it is a calm one (Morph spec §2.3, §2.4). */
final class MorphEntryGameTests {
    private MorphEntryGameTests() {}

    /** Registers every test of this class; {@code SpellcraftGameTests} calls it once. */
    static void registerAll() {
        add(
                "an_entry_keeps_the_appearance_and_drops_the_rest",
                MorphEntryGameTests::anEntryKeepsTheAppearanceAndDropsTheRest);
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
        add("every_appearance_detail_is_kept", MorphEntryGameTests::everyAppearanceDetailIsKept);
        add(
                "a_slime_a_rabbit_and_a_pufferfish_keep_their_appearance",
                MorphEntryGameTests::aSlimeARabbitAndAPufferfishKeepTheirAppearance);
        add(
                "an_entry_of_a_kind_that_is_not_a_mob_builds_nothing",
                MorphEntryGameTests::anEntryOfAKindThatIsNotAMobBuildsNothing);
        add("an_entry_remembers_the_owners_name", MorphEntryGameTests::anEntryRemembersTheOwnersName);
        add("an_entry_of_an_unowned_mob_has_no_owner", MorphEntryGameTests::anEntryOfAnUnownedMobHasNoOwner);
        add("a_saved_entry_loads_the_same", MorphEntryGameTests::aSavedEntryLoadsTheSame);
        add("an_entry_of_an_unknown_kind_does_not_load", MorphEntryGameTests::anEntryOfAnUnknownKindDoesNotLoad);
        add("an_entry_saved_at_an_older_version_loads", MorphEntryGameTests::anEntrySavedAtAnOlderVersionLoads);
        add(
                "a_modded_kind_keeps_its_data_but_not_the_denied_keys",
                MorphEntryGameTests::aModdedKindKeepsItsDataButNotTheDeniedKeys);
        add(
                "a_modded_shell_is_set_up_as_a_calm_healthy_mob",
                MorphEntryGameTests::aModdedShellIsSetUpAsACalmHealthyMob);
        add("an_entry_reads_its_name_tag", MorphEntryGameTests::anEntryReadsItsNameTag);
        add(
                "a_chested_donkey_and_an_enderman_leave_their_loads_behind",
                MorphEntryGameTests::aChestedDonkeyAndAnEndermanLeaveTheirLoadsBehind);
        add(
                "an_entry_remembers_the_name_of_an_owner_who_is_not_in_the_level",
                MorphEntryGameTests::anEntryRemembersTheNameOfAnOwnerWhoIsNotInTheLevel);
        add(
                "a_saved_entry_with_a_part_of_the_wrong_type_does_not_load",
                MorphEntryGameTests::aSavedEntryWithAPartOfTheWrongTypeDoesNotLoad);
        add(
                "a_modded_kind_saves_loads_and_builds_the_same",
                MorphEntryGameTests::aModdedKindSavesLoadsAndBuildsTheSame);
        add("a_modded_kinds_own_id_key_survives_a_load", MorphEntryGameTests::aModdedKindsOwnIdKeySurvivesALoad);
        add("a_load_filters_what_an_entry_should_not_hold", MorphEntryGameTests::aLoadFiltersWhatAnEntryShouldNotHold);
        add(
                "the_deny_list_holds_the_state_keys_of_the_base_classes",
                MorphEntryGameTests::theDenyListHoldsTheStateKeysOfTheBaseClasses);
    }

    /** Registers {@code body} as the padded test {@code morph_entry_<name>}, in the shared batch. */
    private static void add(String name, Consumer<GameTestHelper> body) {
        FangGameTests.addPadded(SHARED, "morph_entry_" + name, body);
    }

    /**
     * When an entry is made from a named, tamed wolf and from a dyed, sheared sheep, the appearance should hold the name,
     * the collar color, the wool color and the sheared flag, and should hold no UUID, owner, health or position.
     *
     * <p>Method under test: {@link MorphEntry#of}
     *
     * <p>Morph spec §2.3, §2.4.
     */
    static void anEntryKeepsTheAppearanceAndDropsTheRest(GameTestHelper helper) {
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
        CompoundTag sheepAppearance = MorphEntry.of(sheep).appearance();

        // Assert
        helper.assertValueEqual(wolfEntry.kind(), EntityTypes.WOLF, "the entry's kind");
        for (String kept : List.of("CustomName", "CollarColor", "variant")) {
            helper.assertTrue(wolfEntry.appearance().contains(kept), "the wolf's appearance keeps " + kept);
        }
        for (String dropped : List.of("UUID", "Owner", "Health", "Pos", "Sitting", "NoAI", "attributes")) {
            helper.assertFalse(wolfEntry.appearance().contains(dropped), "the wolf's appearance drops " + dropped);
        }
        helper.assertTrue(
                sheepAppearance.contains("Color") && sheepAppearance.contains("Sheared"),
                "the sheep's appearance keeps its wool");
        helper.succeed();
    }

    /**
     * When an entry is made from a villager with a job, the appearance should hold its job and clothes and should not hold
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
        CompoundTag appearance = MorphEntry.of(villager).appearance();
        Mob built = MorphEntry.of(villager).create(helper.getLevel());

        // Assert
        helper.assertTrue(appearance.contains("VillagerData"), "the appearance keeps the job and clothes");
        for (String dropped : List.of("Offers", "Gossips", "Inventory", "Xp", "FoodLevel")) {
            helper.assertFalse(appearance.contains(dropped), "the appearance drops " + dropped);
        }
        helper.assertTrue(
                built instanceof Villager copy && copy.getVillagerData().equals(villager.getVillagerData()),
                "a mob built from the entry has the same job and clothes");
        helper.succeed();
    }

    /**
     * When two mobs are built from one wolf's entry and added beside the wolf, all three should be in the level with
     * three different UUIDs: the entry never carries the collected mob's UUID. (The same with two real shells and two
     * riders is {@code ShellSetupGameTests.twoShellsOfOneKindHaveTheirOwnIds}.)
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

    /** One row of {@link #everyAppearanceDetailIsKept}: the kind that saves {@code key}, and what to do to a new one first. */
    private record AppearanceRow(String key, EntityType<? extends Mob> type, Consumer<Mob> prepare) {}

    private static AppearanceRow row(String key, EntityType<? extends Mob> type) {
        return new AppearanceRow(key, type, mob -> {});
    }

    /**
     * When an entry is made from a mob of each kind that saves one of the appearance details, the appearance should hold that key:
     * one row for each of {@link MorphEntry#APPEARANCE_DETAILS}, so a misspelt key (the allow-list silently drops what it does
     * not match) fails here. The first check of each row is that the mob's own save holds the key, so a wrong kind or
     * a missing preparation shows as a setup failure and not as a drop.
     *
     * <p>Method under test: {@link MorphEntry#of}
     *
     * <p>Morph spec §2.3.
     */
    static void everyAppearanceDetailIsKept(GameTestHelper helper) {
        // Arrange
        List<AppearanceRow> rows = List.of(
                new AppearanceRow("CustomName", EntityTypes.ZOMBIE, mob -> mob.setCustomName(Component.literal("Rex"))),
                new AppearanceRow("CustomNameVisible", EntityTypes.ZOMBIE, mob -> mob.setCustomNameVisible(true)),
                row("variant", EntityTypes.WOLF),
                row("Variant", EntityTypes.PARROT),
                row("sound_variant", EntityTypes.WOLF),
                row("Type", EntityTypes.FOX),
                row("RabbitType", EntityTypes.RABBIT),
                row("MainGene", EntityTypes.PANDA),
                row("HiddenGene", EntityTypes.PANDA),
                row("Color", EntityTypes.SHEEP),
                new AppearanceRow("CollarColor", EntityTypes.WOLF, mob -> ((Wolf) mob).setTame(true, false)),
                row("Size", EntityTypes.SLIME),
                row("size", EntityTypes.PHANTOM),
                row("PuffState", EntityTypes.PUFFERFISH),
                row("VillagerData", EntityTypes.VILLAGER),
                row("LeftHanded", EntityTypes.ZOMBIE),
                row("powered", EntityTypes.CREEPER),
                row("Sheared", EntityTypes.SHEEP),
                row("HasLeftHorn", EntityTypes.GOAT),
                row("HasRightHorn", EntityTypes.GOAT),
                row("Pumpkin", EntityTypes.SNOW_GOLEM),
                row("weather_state", EntityTypes.COPPER_GOLEM),
                row("IsScreamingGoat", EntityTypes.GOAT));
        Set<String> covered = new HashSet<>();
        for (AppearanceRow row : rows) {
            covered.add(row.key());
        }
        helper.assertTrue(
                covered.equals(MorphEntry.APPEARANCE_DETAILS),
                "setup: a row for every appearance detail, rows hold " + covered);

        // Act and Assert
        for (AppearanceRow row : rows) {
            Mob mob = plain(helper, row.type());
            row.prepare().accept(mob);
            helper.assertTrue(
                    GameTestSupport.saved(mob).contains(row.key()),
                    "setup: a " + row.type().getDescriptionId() + "'s save holds " + row.key());
            helper.assertTrue(MorphEntry.of(mob).appearance().contains(row.key()), "the appearance keeps " + row.key());
        }
        helper.succeed();
    }

    /**
     * When entries are made from a size-5 slime, a gold rabbit and a fully puffed pufferfish, the mobs built from them
     * should report the same size, rabbit type and puff state: the value goes through, not only the key. (A slime
     * spawns at size 1, 2 or 4, so size 5 cannot come from the spawn.)
     *
     * <p>Method under test: {@link MorphEntry#of} and {@link MorphEntry#create}
     *
     * <p>Morph spec §2.3.
     */
    static void aSlimeARabbitAndAPufferfishKeepTheirAppearance(GameTestHelper helper) {
        // Arrange
        Slime slime = plain(helper, EntityTypes.SLIME);
        slime.setSize(5, true);
        Rabbit rabbit = plain(helper, EntityTypes.RABBIT);
        CompoundTag gold = new CompoundTag();
        gold.putInt("RabbitType", Rabbit.Variant.GOLD.id()); // vanilla's setter is private; its save key is not
        rabbit.load(TagValueInput.create(
                ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), gold));
        Pufferfish fish = plain(helper, EntityTypes.PUFFERFISH);
        fish.setPuffState(2);

        // Act
        Mob builtSlime = MorphEntry.of(slime).create(helper.getLevel());
        Mob builtRabbit = MorphEntry.of(rabbit).create(helper.getLevel());
        Mob builtFish = MorphEntry.of(fish).create(helper.getLevel());

        // Assert
        helper.assertTrue(builtSlime instanceof Slime s && s.getSize() == 5, "the built slime is size 5");
        helper.assertTrue(
                builtRabbit instanceof Rabbit r && r.getVariant() == Rabbit.Variant.GOLD, "the built rabbit is gold");
        helper.assertTrue(builtFish instanceof Pufferfish p && p.getPuffState() == 2, "the built fish is puffed");
        helper.succeed();
    }

    /**
     * When an entry names a kind that is not a mob (an armor stand), {@code create} should answer null, as its
     * Javadoc says: {@link net.minecraft.world.entity.Mob} is the only kind a shell can be.
     *
     * <p>Method under test: {@link MorphEntry#create}
     *
     * <p>Morph spec §6.2.
     */
    static void anEntryOfAKindThatIsNotAMobBuildsNothing(GameTestHelper helper) {
        // Arrange
        MorphEntry entry = new MorphEntry(EntityTypes.ARMOR_STAND, new CompoundTag());

        // Act
        Mob built = entry.create(helper.getLevel());

        // Assert
        helper.assertTrue(built == null, "no mob is built for an armor stand");
        helper.succeed();
    }

    /**
     * When a tamed wolf whose owner is in the level is collected, should the entry hold the owner's name.
     *
     * <p>Method under test: {@link MorphEntry#of}
     *
     * <p>Morph spec §2.3.
     */
    static void anEntryRemembersTheOwnersName(GameTestHelper helper) {
        // Arrange
        ServerPlayer owner = player(helper);
        Wolf wolf = plain(helper, EntityTypes.WOLF);
        wolf.tame(owner);

        // Act
        MorphEntry entry = MorphEntry.of(wolf);

        // Assert
        helper.assertValueEqual(entry.owner(), owner.getName().getString(), "the owner's name");
        helper.succeed();
    }

    /**
     * When a cow is collected, should the entry have no owner.
     *
     * <p>Method under test: {@link MorphEntry#of}
     *
     * <p>Morph spec §2.3.
     */
    static void anEntryOfAnUnownedMobHasNoOwner(GameTestHelper helper) {
        // Arrange
        Cow cow = plain(helper, EntityTypes.COW);

        // Act
        MorphEntry entry = MorphEntry.of(cow);

        // Assert
        helper.assertValueEqual(entry.owner(), "", "no owner");
        helper.succeed();
    }

    /**
     * When an entry of a named, owned wolf is saved and loaded, should the loaded entry have the same kind,
     * appearance and owner, and the save the current data version.
     *
     * <p>Method under test: {@link MorphEntry#save}, {@link MorphEntry#load}
     *
     * <p>Morph spec §13.
     */
    static void aSavedEntryLoadsTheSame(GameTestHelper helper) {
        // Arrange
        ServerPlayer owner = player(helper);
        Wolf wolf = plain(helper, EntityTypes.WOLF);
        wolf.setCustomName(Component.literal("Rex"));
        wolf.tame(owner);
        MorphEntry entry = MorphEntry.of(wolf);

        // Act
        CompoundTag saved = entry.save();
        MorphEntry loaded = MorphEntry.load(saved);

        // Assert
        helper.assertTrue(loaded != null, "the entry loads");
        helper.assertValueEqual(loaded.kind(), EntityTypes.WOLF, "the kind");
        helper.assertValueEqual(loaded.appearance(), entry.appearance(), "the appearance");
        helper.assertValueEqual(loaded.owner(), entry.owner(), "the owner");
        helper.assertValueEqual(
                NbtUtils.getDataVersion(saved),
                SharedConstants.getCurrentVersion().dataVersion().version(),
                "the saved data version");
        helper.succeed();
    }

    /**
     * When an entry names a kind that is not registered, should it not load.
     *
     * <p>Method under test: {@link MorphEntry#load}
     *
     * <p>Morph spec §13, §17.
     */
    static void anEntryOfAnUnknownKindDoesNotLoad(GameTestHelper helper) {
        // Arrange
        CompoundTag saved = MorphEntry.of(plain(helper, EntityTypes.COW)).save();
        saved.putString("id", "removedmod:glorp");

        // Act
        MorphEntry loaded = MorphEntry.load(saved);

        // Assert
        helper.assertTrue(loaded == null, "an unknown kind does not load");
        helper.succeed();
    }

    /**
     * When an entry was saved at an older data version (3465, Minecraft 1.20.1, or 3700, 1.20.4), should it load through
     * the data fixer: the same kind with its collar color, and its name, saved then as a JSON string, read as the text
     * component it is now (the upgrade rewrites it, so the name tag reads "Rex" only if the fixer ran).
     *
     * <p>Method under test: {@link MorphEntry#load}
     *
     * <p>Morph spec §13.
     */
    static void anEntrySavedAtAnOlderVersionLoads(GameTestHelper helper) {
        for (int version : List.of(3465, 3700)) {
            // Arrange
            CompoundTag appearance = new CompoundTag();
            appearance.putByte("CollarColor", (byte) 14);
            appearance.putString("CustomName", "{\"text\":\"Rex\"}");
            CompoundTag saved = new CompoundTag();
            saved.putString("id", "minecraft:wolf");
            saved.put("appearance", appearance);
            NbtUtils.addDataVersion(saved, version);

            // Act
            MorphEntry loaded = MorphEntry.load(saved);

            // Assert
            helper.assertTrue(loaded != null, "the entry of version " + version + " loads");
            helper.assertValueEqual(loaded.kind(), EntityTypes.WOLF, "the kind, from version " + version);
            helper.assertTrue(loaded.appearance().contains("CollarColor"), "the collar color is kept, " + version);
            helper.assertFalse(loaded.appearance().contains("id"), "the kind id is not left in the appearance");
            helper.assertValueEqual(
                    loaded.nameTag(helper.getLevel().registryAccess()).map(Component::getString),
                    Optional.of("Rex"),
                    "the upgraded name tag, from version " + version);
        }
        helper.succeed();
    }

    /**
     * When a mob of this mod's own kind (not a vanilla kind) is remembered, should the appearance keep its own saved
     * keys and drop every key of the deny-list.
     *
     * <p>Method under test: {@link MorphEntry#of}
     *
     * <p>Morph spec §13.
     */
    static void aModdedKindKeepsItsDataButNotTheDeniedKeys(GameTestHelper helper) {
        // Arrange
        BoundVex vex = plain(helper, ModEntities.BOUND_VEX.get());
        vex.setNoAi(true);
        vex.setPermanentlyInvulnerable(true);

        // Act
        CompoundTag appearance = MorphEntry.of(vex).appearance();

        // Assert
        helper.assertTrue(appearance.contains("staying"), "the kind's own key is kept");
        for (String denied : List.of("UUID", "Pos", "NoAI", "Invulnerable", "Health", "attributes", "Brain")) {
            helper.assertFalse(appearance.contains(denied), "the appearance drops " + denied);
        }
        helper.succeed();
    }

    /**
     * When a mob of another mod's kind is set up as a shell with no AI, hurt, burning, out of air, frozen,
     * invulnerable and with absorption, should it come out with AI, full health, no fire, full air, no freeze, not
     * invulnerable and no absorption.
     *
     * <p>Method under test: {@link Shells#apply}
     *
     * <p>Morph spec §14 (Shell).
     */
    static void aModdedShellIsSetUpAsACalmHealthyMob(GameTestHelper helper) {
        // Arrange
        BoundVex vex = plain(helper, ModEntities.BOUND_VEX.get());
        vex.setNoAi(true);
        vex.setHealth(1.0F);
        vex.setRemainingFireTicks(100);
        vex.setAirSupply(0);
        vex.setTicksFrozen(100);
        vex.setPermanentlyInvulnerable(true);
        vex.setAbsorptionAmount(4.0F);

        // Act
        Shells.apply(vex);

        // Assert
        helper.assertFalse(vex.isNoAi(), "no-AI is off");
        helper.assertValueEqual(vex.getHealth(), vex.getMaxHealth(), "health is full");
        helper.assertValueEqual(vex.getRemainingFireTicks(), 0, "no fire");
        helper.assertValueEqual(vex.getAirSupply(), vex.getMaxAirSupply(), "full air");
        helper.assertValueEqual(vex.getTicksFrozen(), 0, "not frozen");
        helper.assertFalse(vex.isPermanentlyInvulnerable(), "not invulnerable");
        helper.assertValueEqual(vex.getAbsorptionAmount(), 0.0F, "no absorption");
        helper.succeed();
    }

    /**
     * When an entry is made from a mob named Rex, should its name tag read "Rex"; from an unnamed mob, empty.
     *
     * <p>Method under test: {@link MorphEntry#nameTag}
     *
     * <p>Morph spec §2.3, §13.
     */
    static void anEntryReadsItsNameTag(GameTestHelper helper) {
        // Arrange
        Cow named = plain(helper, EntityTypes.COW);
        named.setCustomName(Component.literal("Rex"));
        Cow unnamed = plain(helper, EntityTypes.COW);

        // Act
        Optional<Component> tag = MorphEntry.of(named).nameTag(helper.getLevel().registryAccess());
        Optional<Component> none =
                MorphEntry.of(unnamed).nameTag(helper.getLevel().registryAccess());

        // Assert
        helper.assertValueEqual(tag.map(Component::getString), Optional.of("Rex"), "the name tag");
        helper.assertTrue(none.isEmpty(), "no name tag");
        helper.succeed();
    }

    /**
     * When a donkey with a chest full of items and an enderman holding a block are remembered, should neither
     * appearance hold the chest, its items or the block.
     *
     * <p>Method under test: {@link MorphEntry#of}
     *
     * <p>Morph spec §2.4, §18.
     */
    static void aChestedDonkeyAndAnEndermanLeaveTheirLoadsBehind(GameTestHelper helper) {
        // Arrange
        Donkey donkey = plain(helper, EntityTypes.DONKEY);
        // The chest's inventory is sized when the donkey loads its data, so load a chested donkey with a stack in it.
        CompoundTag stack = new CompoundTag();
        stack.putInt("Slot", 1);
        stack.putString("id", "minecraft:diamond");
        stack.putInt("count", 3);
        ListTag items = new ListTag();
        items.add(stack);
        CompoundTag chested = new CompoundTag();
        chested.putBoolean("ChestedHorse", true);
        chested.put("Items", items);
        donkey.load(TagValueInput.create(
                ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), chested));
        CompoundTag source = GameTestSupport.saved(donkey);
        for (String present : List.of("ChestedHorse", "Items")) {
            helper.assertTrue(source.contains(present), "setup: the donkey's save holds " + present);
        }
        Enderman enderman = plain(helper, EntityTypes.ENDERMAN);
        enderman.setCarriedBlock(Blocks.GRASS_BLOCK.defaultBlockState());

        // Act
        CompoundTag donkeyAppearance = MorphEntry.of(donkey).appearance();
        CompoundTag endermanAppearance = MorphEntry.of(enderman).appearance();

        // Assert
        for (String dropped : List.of("ChestedHorse", "Items")) {
            helper.assertFalse(donkeyAppearance.contains(dropped), "the donkey's appearance drops " + dropped);
        }
        helper.assertFalse(endermanAppearance.contains("carriedBlockState"), "the enderman's block is dropped");
        helper.succeed();
    }

    /**
     * When a wolf whose owner is not in the level is collected, and the server's name cache knows the owner, should the
     * entry hold the cached name; when the cache does not know the owner, no name.
     *
     * <p>Method under test: {@link MorphEntry#of}
     *
     * <p>Morph spec §2.3.
     */
    static void anEntryRemembersTheNameOfAnOwnerWhoIsNotInTheLevel(GameTestHelper helper) {
        // Arrange
        UUID known = UUID.randomUUID();
        helper.getLevel().getServer().services().nameToIdCache().add(new NameAndId(known, "spellcraft-offline-owner"));
        Wolf ofKnown = plain(helper, EntityTypes.WOLF);
        ofKnown.setOwnerReference(EntityReference.of(known));
        Wolf ofStranger = plain(helper, EntityTypes.WOLF);
        ofStranger.setOwnerReference(EntityReference.of(UUID.randomUUID()));
        helper.assertTrue(ofKnown.getOwner() == null, "setup: the owner is not in the level");

        // Act
        MorphEntry cached = MorphEntry.of(ofKnown);
        MorphEntry unknown = MorphEntry.of(ofStranger);

        // Assert
        helper.assertValueEqual(cached.owner(), "spellcraft-offline-owner", "the cached name");
        helper.assertValueEqual(unknown.owner(), "", "no name for an owner nobody knows");
        helper.succeed();
    }

    /**
     * When a saved entry has its {@code appearance} as a string, its {@code owner} as a number, or its {@code id} as a
     * number, should it not load (so the library keeps it raw and writes it back), and one with no {@code appearance}
     * or {@code owner} should load as one with none.
     *
     * <p>Method under test: {@link MorphEntry#load}
     *
     * <p>Morph spec §13, §17.
     */
    static void aSavedEntryWithAPartOfTheWrongTypeDoesNotLoad(GameTestHelper helper) {
        // Arrange
        CompoundTag good = new MorphEntry(EntityTypes.WOLF, new CompoundTag(), "Sam").save();
        CompoundTag badAppearance = good.copy();
        badAppearance.putString("appearance", "not a compound");
        CompoundTag badOwner = good.copy();
        badOwner.putInt("owner", 7);
        CompoundTag badId = good.copy();
        badId.putInt("id", 7);
        CompoundTag bare = new CompoundTag();
        bare.putString("id", "minecraft:wolf");
        NbtUtils.addCurrentDataVersion(bare);

        // Act
        MorphEntry loadedBare = MorphEntry.load(bare);

        // Assert
        helper.assertTrue(MorphEntry.load(good) != null, "setup: the unchanged entry loads");
        helper.assertTrue(MorphEntry.load(badAppearance) == null, "an appearance that is a string");
        helper.assertTrue(MorphEntry.load(badOwner) == null, "an owner that is a number");
        helper.assertTrue(MorphEntry.load(badId) == null, "an id that is a number");
        helper.assertTrue(
                loadedBare != null
                        && loadedBare.appearance().isEmpty()
                        && loadedBare.owner().isEmpty(),
                "an entry with neither part loads as one with none");
        helper.succeed();
    }

    /**
     * When an entry of this mod's own kind is saved and loaded, then a mob is built from it, should the loaded entry
     * equal the first, and the mob keep the kind's own key (a staying vex stays).
     *
     * <p>Method under test: {@link MorphEntry#save}, {@link MorphEntry#load}, {@link MorphEntry#create}
     *
     * <p>Morph spec §13.
     */
    static void aModdedKindSavesLoadsAndBuildsTheSame(GameTestHelper helper) {
        // Arrange
        CompoundTag appearance = new CompoundTag();
        appearance.putBoolean("staying", true);
        MorphEntry entry = new MorphEntry(ModEntities.BOUND_VEX.get(), appearance, "Sam");

        // Act
        MorphEntry loaded = MorphEntry.load(entry.save());
        Mob built = loaded == null ? null : loaded.create(helper.getLevel());

        // Assert
        helper.assertTrue(loaded != null, "the entry loads");
        helper.assertValueEqual(loaded, entry, "the loaded entry");
        helper.assertTrue(built instanceof BoundVex vex && vex.isStaying(), "the built vex is a staying vex");
        helper.succeed();
    }

    /**
     * When another mod's kind has an appearance key named {@code id}, should it come back from a save and load, at the
     * current data version and at an older one (the data fixer reads the kind from {@code id}).
     *
     * <p>Method under test: {@link MorphEntry#load}
     *
     * <p>Morph spec §13.
     */
    static void aModdedKindsOwnIdKeySurvivesALoad(GameTestHelper helper) {
        // Arrange
        CompoundTag appearance = new CompoundTag();
        appearance.putString("id", "the kind's own value");
        CompoundTag current = new MorphEntry(ModEntities.BOUND_VEX.get(), appearance).save();
        CompoundTag older = current.copy();
        NbtUtils.addDataVersion(older, 3700);

        // Act
        MorphEntry fromCurrent = MorphEntry.load(current);
        MorphEntry fromOlder = MorphEntry.load(older);

        // Assert
        helper.assertTrue(fromCurrent != null, "the current entry loads");
        helper.assertValueEqual(fromCurrent.appearance(), appearance, "the key survives at the current version");
        helper.assertTrue(fromOlder != null, "the older entry loads");
        helper.assertValueEqual(fromOlder.appearance(), appearance, "the key survives through the fixer");
        helper.succeed();
    }

    /**
     * When an entry whose appearance holds keys it should not (a cow's health, a modded kind's sitting flag) is saved
     * and loaded, should the loaded appearance hold none of them but keep the kind's allowed and own keys and the baby
     * flag.
     *
     * <p>Method under test: {@link MorphEntry#load}
     *
     * <p>Morph spec §13.
     */
    static void aLoadFiltersWhatAnEntryShouldNotHold(GameTestHelper helper) {
        // Arrange
        CompoundTag cow = new CompoundTag();
        cow.putFloat("Health", 3.0F);
        cow.putString("CustomName", "Moo");
        cow.putBoolean("Baby", true);
        CompoundTag vex = new CompoundTag();
        vex.putBoolean("Sitting", true);
        vex.putBoolean("staying", true);

        // Act
        MorphEntry loadedCow = MorphEntry.load(new MorphEntry(EntityTypes.COW, cow).save());
        MorphEntry loadedVex = MorphEntry.load(new MorphEntry(ModEntities.BOUND_VEX.get(), vex).save());

        // Assert
        helper.assertTrue(loadedCow != null && loadedVex != null, "both load");
        helper.assertFalse(loadedCow.appearance().contains("Health"), "the cow's health is dropped");
        helper.assertTrue(
                loadedCow.appearance().contains("CustomName")
                        && loadedCow.appearance().contains("Baby"),
                "the cow keeps its name and the baby flag");
        helper.assertFalse(loadedVex.appearance().contains("Sitting"), "the vex's sitting flag is dropped");
        helper.assertTrue(loadedVex.appearance().contains("staying"), "the vex's own key is kept");
        helper.succeed();
    }

    /**
     * When the deny-list is asked for the state keys of {@code TamableAnimal}, {@code Zombie} and
     * {@code AbstractHorse}, should it hold each, so a modded kind built on one does not keep what its mob was doing.
     *
     * <p>Method under test: {@link MorphEntry#NOT_APPEARANCE}
     *
     * <p>Morph spec §2.4, §13.
     */
    static void theDenyListHoldsTheStateKeysOfTheBaseClasses(GameTestHelper helper) {
        // Arrange
        List<String> keys = List.of(
                "Sitting",
                "CanBreakDoors",
                "InWaterTime",
                "DrownedConversionTime",
                "FreezingTime",
                "FrostbiteConversionTime",
                "StrayConversionTime",
                "Tame",
                "Bred",
                "Temper");

        // Act & Assert
        for (String key : keys) {
            helper.assertTrue(MorphEntry.NOT_APPEARANCE.contains(key), "the deny-list holds " + key);
        }
        helper.succeed();
    }
}
