package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.evoking.ModEntities;
import io.github.willrieske.spellcraft.morph.Celebrations;
import io.github.willrieske.spellcraft.morph.GiveMorphCommand;
import io.github.willrieske.spellcraft.morph.MorphAttachments;
import io.github.willrieske.spellcraft.morph.MorphEntry;
import io.github.willrieske.spellcraft.spell.Spell;
import io.github.willrieske.spellcraft.spell.Spells;
import io.github.willrieske.spellcraft.spell.rules.Rainbow;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.GameType;

/** {@code /givemorph} (Morph spec §3). */
final class GiveMorphGameTests {
    private GiveMorphGameTests() {}

    static void registerAll() {
        add("adds_a_plain_entry_and_tells_the_player", GiveMorphGameTests::addsAPlainEntryAndTellsThePlayer);
        add("it_works_for_a_player_with_morphation", GiveMorphGameTests::itWorksForAPlayerWithMorphation);
        add("an_owned_kind_is_refused_and_kept", GiveMorphGameTests::anOwnedKindIsRefusedAndKept);
        add("kinds_that_cannot_be_collected_are_refused", GiveMorphGameTests::kindsThatCannotBeCollectedAreRefused);
        add("only_operators_can_run_it", GiveMorphGameTests::onlyOperatorsCanRunIt);
    }

    /** Registers {@code body} as the padded test {@code morph_givemorph_<name>}, in the shared batch. */
    private static void add(String name, Consumer<GameTestHelper> body) {
        FangGameTests.addPadded(SHARED, "morph_givemorph_" + name, body);
    }

    private static CommandSourceStack console(GameTestHelper helper) {
        return helper.getLevel().getServer().createCommandSourceStack();
    }

    /**
     * When the console gives a wolf to a player without Morphation, should the command succeed, the library hold a
     * wolf with an empty appearance and no owner, the player get the "Added" line, and no stars or words show.
     *
     * <p>Method under test: {@link GiveMorphCommand#give}
     *
     * <p>Morph spec §3.3, §3.4.
     */
    static void addsAPlainEntryAndTellsThePlayer(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        GameTestSupport.drainChat(player);

        // Act
        int result = GiveMorphCommand.give(console(helper), player, EntityTypes.WOLF);

        // Assert
        helper.assertValueEqual(result, 1, "the command succeeds");
        MorphEntry entry =
                player.getData(MorphAttachments.LIBRARY).get(EntityTypes.WOLF).orElseThrow();
        helper.assertTrue(entry.appearance().isEmpty(), "the default look");
        helper.assertValueEqual(entry.owner(), "", "no owner");
        helper.assertFalse(Celebrations.isRunning(player), "no stars");
        helper.assertValueEqual(
                player.getData(MorphAttachments.JUST_ACQUIRED).gameTime(), Rainbow.NO_COLLECT, "no words");
        List<Component> chat = GameTestSupport.drainChat(player);
        helper.assertTrue(
                chat.stream()
                        .anyMatch(line -> line.getContents() instanceof TranslatableContents contents
                                && contents.getKey().equals(GiveMorphCommand.ADDED_KEY)),
                "the player is told");
        helper.succeed();
    }

    /**
     * When the console gives a wolf to a player who has Morphation, should the command succeed and the library hold a
     * wolf.
     *
     * <p>Method under test: {@link GiveMorphCommand#give}
     *
     * <p>Morph spec §3.3.
     */
    static void itWorksForAPlayerWithMorphation(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        Spells.cast(player, Spells.MORPH, Spell.INFINITE.getAsInt());

        // Act
        int result = GiveMorphCommand.give(console(helper), player, EntityTypes.WOLF);

        // Assert
        helper.assertValueEqual(result, 1, "the command succeeds");
        helper.assertTrue(player.getData(MorphAttachments.LIBRARY).has(EntityTypes.WOLF), "the wolf is added");
        helper.succeed();
    }

    /**
     * When the console gives a kind the player has, should the command fail and the old entry stay.
     *
     * <p>Method under test: {@link GiveMorphCommand#give}
     *
     * <p>Morph spec §3.5.
     */
    static void anOwnedKindIsRefusedAndKept(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        player.getData(MorphAttachments.LIBRARY).put(new MorphEntry(EntityTypes.WOLF, new CompoundTag(), "Alex"));

        // Act
        int result = GiveMorphCommand.give(console(helper), player, EntityTypes.WOLF);

        // Assert
        helper.assertValueEqual(result, 0, "refused");
        helper.assertValueEqual(
                player.getData(MorphAttachments.LIBRARY)
                        .get(EntityTypes.WOLF)
                        .orElseThrow()
                        .owner(),
                "Alex",
                "the old entry stays");
        helper.succeed();
    }

    /**
     * When the console gives an armor stand, a bound vex or a player, should each be refused and nothing added.
     *
     * <p>Method under test: {@link GiveMorphCommand#give}
     *
     * <p>Morph spec §3.6.
     */
    static void kindsThatCannotBeCollectedAreRefused(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);

        // Act & Assert
        for (EntityType<?> kind : List.of(EntityTypes.ARMOR_STAND, ModEntities.BOUND_VEX.get(), EntityTypes.PLAYER)) {
            helper.assertValueEqual(GiveMorphCommand.give(console(helper), player, kind), 0, "refused: " + kind);
            helper.assertFalse(player.getData(MorphAttachments.LIBRARY).has(kind), "not added: " + kind);
        }
        helper.succeed();
    }

    /**
     * When a player who is not an operator runs {@code /givemorph @s minecraft:wolf}, should nothing be added; when an
     * operator runs it, the wolf should be added.
     *
     * <p>Method under test: the command's permission ({@code GiveMorphCommand.onRegisterCommands})
     *
     * <p>Morph spec §3.2.
     */
    static void onlyOperatorsCanRunIt(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        Commands commands = helper.getLevel().getServer().getCommands();

        // Act
        commands.performPrefixedCommand(player.createCommandSourceStack(), "givemorph @s minecraft:wolf");
        boolean addedForPlayer = player.getData(MorphAttachments.LIBRARY).has(EntityTypes.WOLF);
        commands.performPrefixedCommand(
                player.createCommandSourceStack().withPermission(LevelBasedPermissionSet.GAMEMASTER),
                "givemorph @s minecraft:wolf");

        // Assert
        helper.assertFalse(addedForPlayer, "a plain player cannot run it");
        helper.assertTrue(player.getData(MorphAttachments.LIBRARY).has(EntityTypes.WOLF), "an operator can");
        helper.succeed();
    }
}
