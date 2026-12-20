package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.GameTestSupport.heldCount;
import static io.github.willrieske.spellcraft.gametest.GameTestSupport.hold;
import static io.github.willrieske.spellcraft.gametest.GameTestSupport.requireEffect;
import static io.github.willrieske.spellcraft.gametest.GameTestSupport.useHeld;
import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.effect.Cures;
import io.github.willrieske.spellcraft.effect.ModEffects;
import io.github.willrieske.spellcraft.morph.MorphAttachments;
import io.github.willrieske.spellcraft.spell.ModItems;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DeathProtection;
import net.minecraft.world.level.GameType;

/** The Scroll of Morph and Morphation (Morph spec §1, §12). */
final class MorphScrollGameTests {
    private MorphScrollGameTests() {}

    static void registerAll() {
        add("a_cast_gives_morphation_for_good", MorphScrollGameTests::aCastGivesMorphationForGood);
        add("a_creative_player_can_cast", MorphScrollGameTests::aCreativePlayerCanCast);
        add("a_recast_is_refused_and_the_scroll_kept", MorphScrollGameTests::aRecastIsRefusedAndTheScrollKept);
        add("sneak_and_use_keeps_morphation", MorphScrollGameTests::sneakAndUseKeepsMorphation);
        add("milk_keeps_morphation", MorphScrollGameTests::milkKeepsMorphation);
        add("a_totem_keeps_morphation", MorphScrollGameTests::aTotemKeepsMorphation);
        add("morphation_is_beneficial", MorphScrollGameTests::morphationIsBeneficial);
        add("morphation_comes_back_after_a_death", MorphScrollGameTests::morphationComesBackAfterADeath);
        add("a_death_without_morphation_gives_none", MorphScrollGameTests::aDeathWithoutMorphationGivesNone);
        add("a_death_after_losing_morphation_gives_none", MorphScrollGameTests::aDeathAfterLosingMorphationGivesNone);
    }

    /** Registers {@code body} as the padded test {@code morph_scroll_<name>}, in the shared batch. */
    private static void add(String name, Consumer<GameTestHelper> body) {
        FangGameTests.addPadded(SHARED, "morph_scroll_" + name, body);
    }

    /**
     * When a survival player reads the scroll, should one scroll be used up and Morphation be on with no end.
     *
     * <p>Method under test: {@code SpellScrollItem.use} with {@code Spells.MORPH}
     *
     * <p>Morph spec §1.3.
     */
    static void aCastGivesMorphationForGood(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        hold(player, new ItemStack(ModItems.MORPH_SCROLL.get(), 2));

        // Act
        InteractionResult result = useHeld(helper, player);

        // Assert
        helper.assertValueEqual(result, InteractionResult.SUCCESS, "use result");
        helper.assertValueEqual(heldCount(player), 1, "one scroll used up");
        helper.assertTrue(
                requireEffect(helper, player, ModEffects.MORPHATION).isInfiniteDuration(), "Morphation never ends");
        helper.succeed();
    }

    /**
     * When a creative player reads the scroll, should Morphation be on.
     *
     * <p>Method under test: {@code SpellScrollItem.use}
     *
     * <p>Morph spec §1.8.
     */
    static void aCreativePlayerCanCast(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.CREATIVE);
        hold(player, new ItemStack(ModItems.MORPH_SCROLL.get(), 2));

        // Act
        useHeld(helper, player);

        // Assert
        helper.assertTrue(player.hasEffect(ModEffects.MORPHATION), "a creative player has Morphation");
        helper.succeed();
    }

    /**
     * When a player with Morphation reads another scroll, should the use fail and the scroll be kept.
     *
     * <p>Method under test: {@code SpellScrollItem.use}
     *
     * <p>Morph spec §1.6.
     */
    static void aRecastIsRefusedAndTheScrollKept(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        hold(player, new ItemStack(ModItems.MORPH_SCROLL.get(), 2));
        useHeld(helper, player);

        // Act
        InteractionResult again = useHeld(helper, player);

        // Assert
        helper.assertValueEqual(again, InteractionResult.FAIL, "the recast is refused");
        helper.assertValueEqual(heldCount(player), 1, "the refused scroll is kept");
        helper.succeed();
    }

    /**
     * When a player with Morphation sneaks and reads a scroll, should Morphation stay and the scroll be kept.
     *
     * <p>Method under test: {@code SpellScrollItem.use}
     *
     * <p>Morph spec §1.6.
     */
    static void sneakAndUseKeepsMorphation(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        hold(player, new ItemStack(ModItems.MORPH_SCROLL.get(), 2));
        useHeld(helper, player);
        player.setShiftKeyDown(true);

        // Act
        useHeld(helper, player);

        // Assert
        helper.assertTrue(player.hasEffect(ModEffects.MORPHATION), "Morphation stays");
        helper.assertValueEqual(heldCount(player), 1, "the scroll is kept");
        helper.succeed();
    }

    /**
     * When a player with Morphation drinks milk, should Morphation stay.
     *
     * <p>Method under test: {@code Cures} through the milk bucket
     *
     * <p>Morph spec §1.4.
     */
    static void milkKeepsMorphation(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        hold(player, new ItemStack(ModItems.MORPH_SCROLL.get(), 1));
        useHeld(helper, player);
        player.addEffect(new MobEffectInstance(ModEffects.UPSIDE_DOWN, 200));
        ItemStack milk = new ItemStack(Items.MILK_BUCKET);

        // Act
        milk.getItem().finishUsingItem(milk, helper.getLevel(), player);

        // Assert
        helper.assertTrue(Cures.hasCureImmune(player), "Morphation is cure-immune");
        helper.assertTrue(player.hasEffect(ModEffects.MORPHATION), "milk leaves Morphation on");
        helper.assertFalse(player.hasEffect(ModEffects.UPSIDE_DOWN), "milk still cures everything else");
        helper.succeed();
    }

    /**
     * When a player with Morphation is saved by a totem of undying, should Morphation stay.
     *
     * <p>Method under test: {@code Cures} through {@code DeathProtection.TOTEM_OF_UNDYING}
     *
     * <p>Morph spec §1.4.
     */
    static void aTotemKeepsMorphation(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        hold(player, new ItemStack(ModItems.MORPH_SCROLL.get(), 1));
        useHeld(helper, player);
        player.addEffect(new MobEffectInstance(ModEffects.UPSIDE_DOWN, 200));

        // Act
        DeathProtection.TOTEM_OF_UNDYING.applyEffects(new ItemStack(Items.TOTEM_OF_UNDYING), player);

        // Assert
        helper.assertTrue(player.hasEffect(ModEffects.MORPHATION), "a totem leaves Morphation on");
        helper.assertFalse(player.hasEffect(ModEffects.UPSIDE_DOWN), "a totem still cures everything else");
        helper.succeed();
    }

    /**
     * When Morphation's category is read, should it be beneficial.
     *
     * <p>Method under test: {@code ModEffects.MORPHATION}
     *
     * <p>Morph spec §1.3.
     */
    static void morphationIsBeneficial(GameTestHelper helper) {
        helper.assertValueEqual(
                ModEffects.MORPHATION.value().getCategory(), MobEffectCategory.BENEFICIAL, "the effect's category");
        helper.succeed();
    }

    /**
     * When a player with Morphation is killed and respawns, should the new player have Morphation with no end.
     *
     * <p>Method under test: {@code MorphationDeath.onDeath} and {@code onClone}
     *
     * <p>Morph spec §1.5.
     */
    static void morphationComesBackAfterADeath(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        MockPlayers.moveIntoTest(helper, player);
        hold(player, new ItemStack(ModItems.MORPH_SCROLL.get(), 1));
        useHeld(helper, player);

        // Act
        ServerPlayer respawned = MorphTestSupport.killAndRespawn(helper, player);

        // Assert
        helper.assertTrue(
                requireEffect(helper, respawned, ModEffects.MORPHATION).isInfiniteDuration(),
                "the respawned player has Morphation for good");
        helper.assertFalse(
                respawned.getData(MorphAttachments.MORPHATION_AT_DEATH),
                "the death flag is not copied to the new player");
        helper.succeed();
    }

    /**
     * When a player without Morphation is killed and respawns, should the new player not have it.
     *
     * <p>Method under test: {@code MorphationDeath.onClone}
     *
     * <p>Morph spec §1.5.
     */
    static void aDeathWithoutMorphationGivesNone(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        MockPlayers.moveIntoTest(helper, player);

        // Act
        ServerPlayer respawned = MorphTestSupport.killAndRespawn(helper, player);

        // Assert
        helper.assertFalse(respawned.hasEffect(ModEffects.MORPHATION), "no Morphation from nowhere");
        helper.succeed();
    }

    /**
     * When a player dies with Morphation, loses it, and dies again, should the second respawn not have it.
     *
     * <p>Method under test: {@code MorphationDeath.onDeath} writing the current state
     *
     * <p>Morph spec §1.5, §1.7.
     */
    static void aDeathAfterLosingMorphationGivesNone(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        MockPlayers.moveIntoTest(helper, player);
        hold(player, new ItemStack(ModItems.MORPH_SCROLL.get(), 1));
        useHeld(helper, player);
        ServerPlayer first = MorphTestSupport.killAndRespawn(helper, player);
        helper.assertTrue(first.hasEffect(ModEffects.MORPHATION), "the first respawn has Morphation");
        first.removeEffect(ModEffects.MORPHATION);

        // Act
        ServerPlayer second = MorphTestSupport.killAndRespawn(helper, first);

        // Assert
        helper.assertFalse(second.hasEffect(ModEffects.MORPHATION), "a flag from the first death must not linger");
        helper.succeed();
    }
}
