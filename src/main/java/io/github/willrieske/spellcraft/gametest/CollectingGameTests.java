package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.MorphTestSupport.awake;
import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.config.ServerConfig;
import io.github.willrieske.spellcraft.evoking.ModEntities;
import io.github.willrieske.spellcraft.morph.Celebrations;
import io.github.willrieske.spellcraft.morph.Collecting;
import io.github.willrieske.spellcraft.morph.Freezes;
import io.github.willrieske.spellcraft.morph.MorphAttachments;
import io.github.willrieske.spellcraft.morph.MorphEntry;
import io.github.willrieske.spellcraft.morph.MorphLibrary;
import io.github.willrieske.spellcraft.morph.Shells;
import io.github.willrieske.spellcraft.spell.Spell;
import io.github.willrieske.spellcraft.spell.Spells;
import io.github.willrieske.spellcraft.spell.rules.Rainbow;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** Collecting and swapping by right-click (Morph spec §2, §14 Collecting). */
final class CollectingGameTests {
    private CollectingGameTests() {}

    static void registerAll() {
        add("a_click_collects_a_mob", CollectingGameTests::aClickCollectsAMob);
        add("nothing_without_morphation", CollectingGameTests::nothingWithoutMorphation);
        add("nothing_with_an_item_in_hand", CollectingGameTests::nothingWithAnItemInHand);
        add("nothing_with_the_off_hand", CollectingGameTests::nothingWithTheOffHand);
        add("nothing_for_a_spectator", CollectingGameTests::nothingForASpectator);
        add("sneaking_still_collects_a_new_kind", CollectingGameTests::sneakingStillCollectsANewKind);
        add("excluded_entities_are_never_collected", CollectingGameTests::excludedEntitiesAreNeverCollected);
        add("a_dragon_part_collects_the_dragon", CollectingGameTests::aDragonPartCollectsTheDragon);
        add("a_collect_skips_the_normal_action", CollectingGameTests::aCollectSkipsTheNormalAction);
        add("an_owned_kind_does_the_normal_action", CollectingGameTests::anOwnedKindDoesTheNormalAction);
        add("a_swap_replaces_the_entry_quietly", CollectingGameTests::aSwapReplacesTheEntryQuietly);
        add(
                "a_second_collect_of_a_frozen_mob_starts_its_freeze_again",
                CollectingGameTests::aSecondCollectOfAFrozenMobStartsItsFreezeAgain);
        add("the_celebration_runs_for_a_second", CollectingGameTests::theCelebrationRunsForASecond);
        add(
                "a_collected_named_mob_is_labeled_with_its_name",
                CollectingGameTests::aCollectedNamedMobIsLabeledWithItsName);
        add("a_swap_with_an_unnamed_mob_says_this_one", CollectingGameTests::aSwapWithAnUnnamedMobSaysThisOne);
        add("a_removed_player_leaves_the_celebration", CollectingGameTests::aRemovedPlayerLeavesTheCelebration);
        add("a_respawned_player_gets_a_fresh_celebration", CollectingGameTests::aRespawnedPlayerGetsAFreshCelebration);
        add(
                "a_click_without_morphation_attaches_no_library",
                CollectingGameTests::aClickWithoutMorphationAttachesNoLibrary);
    }

    /** Registers {@code body} as the padded test {@code morph_collect_<name>}, in the shared batch. */
    private static void add(String name, Consumer<GameTestHelper> body) {
        FangGameTests.addPadded(SHARED, "morph_collect_" + name, body);
    }

    /** A player of {@code mode} in the test with Morphation and an empty main hand. */
    private static ServerPlayer collector(GameTestHelper helper, GameType mode) {
        ServerPlayer player = MockPlayers.inLevel(helper, mode);
        MockPlayers.moveIntoTest(helper, player);
        Spells.cast(player, Spells.MORPH, Spell.INFINITE.getAsInt());
        return player;
    }

    private static InteractionResult click(ServerPlayer player, Entity target) {
        return player.interactOn(target, InteractionHand.MAIN_HAND, Vec3.ZERO);
    }

    private static MorphLibrary library(ServerPlayer player) {
        return player.getData(MorphAttachments.LIBRARY);
    }

    /**
     * When a player with Morphation and an empty hand clicks a cow, should the click succeed, the library hold a cow,
     * the cow be frozen for the configured time (10 seconds by default) and the just-acquired value name the cow at
     * this tick.
     *
     * <p>Method under test: {@code Collecting.onClick}
     *
     * <p>Morph spec §2.1, §2.3, §2.5, §2.7.
     */
    static void aClickCollectsAMob(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = collector(helper, GameType.SURVIVAL);
        Mob cow = awake(helper, EntityTypes.COW);

        // Act
        InteractionResult result = click(player, cow);

        // Assert
        helper.assertValueEqual(result, InteractionResult.SUCCESS, "the click succeeds");
        helper.assertTrue(library(player).has(EntityTypes.COW), "the library has a cow");
        helper.assertTrue(Freezes.isFrozen(cow), "the cow is frozen");
        helper.assertValueEqual(
                cow.getData(MorphAttachments.FROZEN).endsAt(),
                helper.getLevel().getGameTime() + ServerConfig.morphFreezeTicks(),
                "the freeze is the configured length");
        helper.assertValueEqual(ServerConfig.MORPH_FREEZE_SECONDS.getDefault(), 10, "the default is 10 seconds");
        helper.assertValueEqual(
                player.getData(MorphAttachments.JUST_ACQUIRED).gameTime(),
                helper.getLevel().getGameTime(),
                "the collect's time");
        helper.assertValueEqual(
                player.getData(MorphAttachments.JUST_ACQUIRED).label().getString(), "Cow", "the words under");
        helper.succeed();
    }

    /**
     * When a player without Morphation clicks a cow, should nothing be collected.
     *
     * <p>Method under test: {@link Collecting#decide}
     *
     * <p>Morph spec §2.1.
     */
    static void nothingWithoutMorphation(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        MockPlayers.moveIntoTest(helper, player);
        Mob cow = awake(helper, EntityTypes.COW);

        // Act
        click(player, cow);

        // Assert
        helper.assertFalse(library(player).has(EntityTypes.COW), "nothing collected");
        helper.assertFalse(Freezes.isFrozen(cow), "nothing frozen");
        helper.succeed();
    }

    /**
     * When a player with Morphation holds a stick and clicks a cow, should nothing be collected.
     *
     * <p>Method under test: {@link Collecting#decide}
     *
     * <p>Morph spec §2.1.
     */
    static void nothingWithAnItemInHand(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = collector(helper, GameType.SURVIVAL);
        GameTestSupport.hold(player, new ItemStack(Items.STICK));
        Mob cow = awake(helper, EntityTypes.COW);

        // Act
        click(player, cow);

        // Assert
        helper.assertFalse(library(player).has(EntityTypes.COW), "nothing collected");
        helper.succeed();
    }

    /**
     * When the off hand's click reaches a cow, should nothing be collected.
     *
     * <p>Method under test: {@link Collecting#decide}
     *
     * <p>Morph spec §14 (Collecting).
     */
    static void nothingWithTheOffHand(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = collector(helper, GameType.SURVIVAL);
        Mob cow = awake(helper, EntityTypes.COW);

        // Act
        player.interactOn(cow, InteractionHand.OFF_HAND, Vec3.ZERO);

        // Assert
        helper.assertFalse(library(player).has(EntityTypes.COW), "nothing collected");
        helper.succeed();
    }

    /**
     * When a spectator with Morphation is asked whether a click on a cow collects, should the answer be no.
     *
     * <p>Method under test: {@link Collecting#decide}
     *
     * <p>Morph spec §1.8.
     */
    static void nothingForASpectator(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = collector(helper, GameType.SPECTATOR);
        Mob cow = awake(helper, EntityTypes.COW);

        // Act
        Collecting.Action action = Collecting.decide(player, InteractionHand.MAIN_HAND, cow, kind -> false);

        // Assert
        helper.assertValueEqual(action, Collecting.Action.NONE, "a spectator does not collect");
        helper.succeed();
    }

    /**
     * When a sneaking player clicks a kind they do not have, should it be collected (sneaking makes no difference).
     *
     * <p>Method under test: {@code Collecting.onClick}
     *
     * <p>Morph spec §2.1.
     */
    static void sneakingStillCollectsANewKind(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = collector(helper, GameType.SURVIVAL);
        player.setShiftKeyDown(true);
        Mob cow = awake(helper, EntityTypes.COW);

        // Act
        click(player, cow);

        // Assert
        helper.assertTrue(library(player).has(EntityTypes.COW), "collected while sneaking");
        helper.assertTrue(Freezes.isFrozen(cow), "frozen as for any collect");
        helper.succeed();
    }

    /**
     * When a click reaches a mirror image, a villager ghost, a bound vex, an armor stand, a mannequin, a boat, another
     * player, a shell or a mob at 0 health, should the answer be no for each.
     *
     * <p>Method under test: {@link Collecting#decide}
     *
     * <p>Morph spec §2.2.
     */
    static void excludedEntitiesAreNeverCollected(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = collector(helper, GameType.SURVIVAL);
        Mob shell = awake(helper, EntityTypes.COW);
        Shells.mark(shell);
        Mob dying = awake(helper, EntityTypes.COW);
        dying.setHealth(0.0F);
        List<Entity> excluded = List.of(
                ModEntities.MIRROR_IMAGE.get().create(helper.getLevel(), EntitySpawnReason.MOB_SUMMONED),
                ModEntities.VILLAGER_GHOST.get().create(helper.getLevel(), EntitySpawnReason.MOB_SUMMONED),
                ModEntities.BOUND_VEX.get().create(helper.getLevel(), EntitySpawnReason.MOB_SUMMONED),
                EntityTypes.ARMOR_STAND.create(helper.getLevel(), EntitySpawnReason.MOB_SUMMONED),
                EntityTypes.MANNEQUIN.create(helper.getLevel(), EntitySpawnReason.MOB_SUMMONED),
                EntityTypes.OAK_BOAT.create(helper.getLevel(), EntitySpawnReason.MOB_SUMMONED),
                MockPlayers.inLevel(helper, GameType.SURVIVAL),
                dying,
                shell);

        // Act & Assert
        for (Entity entity : excluded) {
            helper.assertValueEqual(
                    Collecting.decide(player, InteractionHand.MAIN_HAND, entity, kind -> false),
                    Collecting.Action.NONE,
                    "never collected: " + entity.getType());
        }
        helper.succeed();
    }

    /**
     * When a player clicks the ender dragon's wing, should the library hold an ender dragon.
     *
     * <p>Method under test: {@code Collecting.onClick}, {@link Collecting#resolve}
     *
     * <p>Morph spec §2.2.
     */
    static void aDragonPartCollectsTheDragon(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = collector(helper, GameType.SURVIVAL);
        EnderDragon dragon = awake(helper, EntityTypes.ENDER_DRAGON);
        Entity wing = dragon.getSubEntities()[6];

        // Act
        click(player, wing);

        // Assert
        helper.assertValueEqual(Collecting.resolve(wing), dragon, "the part resolves to its dragon");
        helper.assertTrue(library(player).has(EntityTypes.ENDER_DRAGON), "the dragon is collected");
        helper.succeed();
    }

    /**
     * When a player collects a wolf they own, should the wolf not sit down (the normal click is skipped).
     *
     * <p>Method under test: {@code Collecting.onClick}
     *
     * <p>Morph spec §2.8.
     */
    static void aCollectSkipsTheNormalAction(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = collector(helper, GameType.SURVIVAL);
        Wolf wolf = awake(helper, EntityTypes.WOLF);
        wolf.tame(player);
        wolf.setOrderedToSit(false);

        // Act
        click(player, wolf);

        // Assert
        helper.assertTrue(library(player).has(EntityTypes.WOLF), "collected");
        helper.assertFalse(wolf.isOrderedToSit(), "the wolf did not sit");
        helper.succeed();
    }

    /**
     * When a player who has a wolf clicks their own wolf without sneaking, should the wolf sit (vanilla's click) and
     * not freeze.
     *
     * <p>Method under test: {@code Collecting.onClick}
     *
     * <p>Morph spec §2.9.
     */
    static void anOwnedKindDoesTheNormalAction(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = collector(helper, GameType.SURVIVAL);
        library(player).put(new MorphEntry(EntityTypes.WOLF, new CompoundTag()));
        Wolf wolf = awake(helper, EntityTypes.WOLF);
        wolf.tame(player);
        wolf.setOrderedToSit(false);

        // Act
        click(player, wolf);

        // Assert
        helper.assertTrue(wolf.isOrderedToSit(), "vanilla's click made the wolf sit");
        helper.assertFalse(Freezes.isFrozen(wolf), "no freeze");
        helper.succeed();
    }

    /**
     * When a sneaking player who has a plain wolf clicks a wolf named Rex, should the entry become Rex, the wolf not
     * freeze, no words start, and one chat line say "Your Wolf is now Rex.".
     *
     * <p>Method under test: {@code Collecting.onClick}
     *
     * <p>Morph spec §2.10.
     */
    static void aSwapReplacesTheEntryQuietly(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = collector(helper, GameType.SURVIVAL);
        library(player).put(new MorphEntry(EntityTypes.WOLF, new CompoundTag()));
        Wolf rex = awake(helper, EntityTypes.WOLF);
        rex.setCustomName(Component.literal("Rex"));
        player.setShiftKeyDown(true);
        GameTestSupport.drainChat(player);

        // Act
        InteractionResult result = click(player, rex);

        // Assert
        helper.assertValueEqual(result, InteractionResult.SUCCESS, "the click succeeds");
        helper.assertValueEqual(
                library(player)
                        .get(EntityTypes.WOLF)
                        .orElseThrow()
                        .nameTag(helper.getLevel().registryAccess())
                        .map(Component::getString),
                Optional.of("Rex"),
                "the entry is Rex now");
        helper.assertFalse(Freezes.isFrozen(rex), "no freeze");
        helper.assertValueEqual(
                player.getData(MorphAttachments.JUST_ACQUIRED).gameTime(), Rainbow.NO_COLLECT, "no words");
        helper.assertFalse(Celebrations.isRunning(player), "no stars");
        List<Component> chat = GameTestSupport.drainChat(player);
        helper.assertValueEqual(chat.size(), 1, "one chat line");
        helper.assertTrue(
                chat.getFirst().getContents() instanceof TranslatableContents contents
                        && contents.getKey().equals(Collecting.SWAPPED_KEY),
                "the swap line");
        // The text itself ("Your Wolf is now Rex.") lives in the mod's lang file, which a server does not load; the
        // key and its arguments are what the server sends.
        helper.succeed();
    }

    /**
     * When a player collects a wolf named Rex, should the words under the hearts be the "Wolf (Rex)" form.
     *
     * <p>Method under test: {@code Collecting.onClick}, {@link Collecting#label}
     *
     * <p>Morph spec §2.7.
     */
    static void aCollectedNamedMobIsLabeledWithItsName(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = collector(helper, GameType.SURVIVAL);
        Wolf rex = awake(helper, EntityTypes.WOLF);
        rex.setCustomName(Component.literal("Rex"));

        // Act
        click(player, rex);

        // Assert
        helper.assertTrue(
                player.getData(MorphAttachments.JUST_ACQUIRED).label().getContents() instanceof TranslatableContents c
                        && c.getKey().equals(Collecting.NAMED_KEY),
                "the label is the named form");
        helper.succeed();
    }

    /**
     * When a sneaking player who has a wolf clicks a wolf with no name tag, should the one chat line be the "this one"
     * form.
     *
     * <p>Method under test: {@code Collecting.onClick}
     *
     * <p>Morph spec §2.10.
     */
    static void aSwapWithAnUnnamedMobSaysThisOne(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = collector(helper, GameType.SURVIVAL);
        library(player).put(new MorphEntry(EntityTypes.WOLF, new CompoundTag()));
        Wolf wolf = awake(helper, EntityTypes.WOLF);
        player.setShiftKeyDown(true);
        GameTestSupport.drainChat(player);

        // Act
        click(player, wolf);

        // Assert
        List<Component> chat = GameTestSupport.drainChat(player);
        helper.assertValueEqual(chat.size(), 1, "one chat line");
        helper.assertTrue(
                chat.getFirst().getContents() instanceof TranslatableContents contents
                        && contents.getKey().equals(Collecting.SWAPPED_UNNAMED_KEY),
                "the unnamed swap line");
        helper.succeed();
    }

    /**
     * When the collector is removed (as on a disconnect) while the stars rise, should the show be gone after one tick.
     *
     * <p>Method under test: {@code Celebrations.onServerTick}
     *
     * <p>Morph spec §2.6.
     */
    static void aRemovedPlayerLeavesTheCelebration(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = collector(helper, GameType.SURVIVAL);
        Mob cow = awake(helper, EntityTypes.COW);
        click(player, cow);
        helper.assertTrue(Celebrations.isRunning(player), "setup: the stars are rising");

        // Act
        player.discard();

        // Assert
        helper.runAfterDelay(2, () -> {
            helper.assertFalse(Celebrations.isRunning(player), "the show ended with the player");
            helper.succeed();
        });
    }

    /**
     * When a player's show is running, they die and respawn (the new player has the old one's id) and a show starts
     * for the new player, should the show run for the new player past the next tick.
     *
     * <p>Method under test: {@link Celebrations#start}, {@code Celebrations.onServerTick}
     *
     * <p>Morph spec §2.6.
     */
    static void aRespawnedPlayerGetsAFreshCelebration(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = collector(helper, GameType.SURVIVAL);
        Celebrations.start(player);
        ServerPlayer respawned = MorphTestSupport.killAndRespawn(helper, player);

        // Act
        Celebrations.start(respawned);

        // Assert
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(Celebrations.isRunning(respawned), "the new player's stars still rise");
            helper.succeed();
        });
    }

    /**
     * When a player clicks a cow without Morphation, should no library be attached to them.
     *
     * <p>Method under test: {@code Collecting.onClick}
     *
     * <p>Morph spec §2.1.
     */
    static void aClickWithoutMorphationAttachesNoLibrary(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        MockPlayers.moveIntoTest(helper, player);
        Mob cow = awake(helper, EntityTypes.COW);

        // Act
        click(player, cow);

        // Assert
        helper.assertFalse(player.hasData(MorphAttachments.LIBRARY), "no library was attached");
        helper.succeed();
    }

    /**
     * When a second player collects a cow the first player froze 10 ticks ago, should the second player have a cow
     * and the freeze end 10 ticks later than before.
     *
     * <p>Method under test: {@code Collecting.onClick}
     *
     * <p>Morph spec §2.5.
     */
    static void aSecondCollectOfAFrozenMobStartsItsFreezeAgain(GameTestHelper helper) {
        // Arrange
        ServerPlayer first = collector(helper, GameType.SURVIVAL);
        ServerPlayer second = collector(helper, GameType.SURVIVAL);
        Mob cow = awake(helper, EntityTypes.COW);
        click(first, cow);
        long firstEnd = cow.getData(MorphAttachments.FROZEN).endsAt();

        // Act
        helper.runAfterDelay(10, () -> {
            click(second, cow);

            // Assert
            helper.assertTrue(library(second).has(EntityTypes.COW), "the second player collects");
            helper.assertValueEqual(
                    cow.getData(MorphAttachments.FROZEN).endsAt(), firstEnd + 10, "the freeze starts again");
            helper.succeed();
        });
    }

    /**
     * When a collect starts the celebration, should it run now and be over 25 ticks later.
     *
     * <p>Method under test: {@link Celebrations#start}, {@link Celebrations#isRunning}
     *
     * <p>Morph spec §2.6.
     */
    static void theCelebrationRunsForASecond(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = collector(helper, GameType.SURVIVAL);
        Mob cow = awake(helper, EntityTypes.COW);

        // Act
        click(player, cow);

        // Assert
        helper.assertTrue(Celebrations.isRunning(player), "the stars are rising");
        helper.runAfterDelay(Celebrations.STAR_TICKS + 5, () -> {
            helper.assertFalse(Celebrations.isRunning(player), "the stars are done");
            helper.succeed();
        });
    }
}
