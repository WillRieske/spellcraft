package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.infinity.AbilitySync;
import io.github.willrieske.spellcraft.inventing.Inventors;
import java.util.Optional;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.level.GameType;

/** GameTests for who invents for nothing. Inventing spec §7.5. */
public final class InventingInventorsGameTests {
    /** Not instantiable: every member is static. */
    private InventingInventorsGameTests() {}

    /** Registers every test of this class. */
    static void registerAll() {
        SpellcraftGameTests.add(
                SHARED, "inventing_inventors_creative_is_free", InventingInventorsGameTests::creativeIsFree);
        SpellcraftGameTests.add(
                SHARED, "inventing_inventors_operator_is_free", InventingInventorsGameTests::operatorIsFree);
        SpellcraftGameTests.add(
                SHARED, "inventing_inventors_survival_is_not_free", InventingInventorsGameTests::survivalIsNotFree);
        SpellcraftGameTests.add(
                SHARED, "inventing_inventors_infinity_is_not_free", InventingInventorsGameTests::infinityIsNotFree);
    }

    /**
     * When a player's game mode is creative, they should invent for nothing.
     *
     * <p>Method under test: {@link Inventors#isFree}
     */
    static void creativeIsFree(GameTestHelper helper) {
        helper.assertTrue(Inventors.isFree(MockPlayers.inLevel(helper, GameType.CREATIVE)), "creative is free");
        helper.succeed();
    }

    /**
     * When a survival player is an operator with the game master permission (a GameTest server gives {@code op}
     * with no level only level 0, so the test asks for {@code LevelBasedPermissionSet.GAMEMASTER}), they should invent
     * for nothing. The call writes {@code ops.json} in the run folder, and {@code deop} leaves it empty.
     *
     * <p>Method under test: {@link Inventors#isFree}
     */
    static void operatorIsFree(GameTestHelper helper) {
        // Arrange
        ServerPlayer operator = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        PlayerList players = helper.getLevel().getServer().getPlayerList();
        players.op(operator.nameAndId(), Optional.of(LevelBasedPermissionSet.GAMEMASTER), Optional.empty());
        try {
            helper.assertTrue(
                    operator.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER),
                    "premise: op gives game master");

            // Act & Assert
            helper.assertTrue(Inventors.isFree(operator), "an operator is free");
        } finally {
            players.deop(operator.nameAndId());
        }
        helper.succeed();
    }

    /**
     * When a player is in survival and is not an operator, they should pay.
     *
     * <p>Method under test: {@link Inventors#isFree}
     */
    static void survivalIsNotFree(GameTestHelper helper) {
        helper.assertFalse(Inventors.isFree(MockPlayers.inLevel(helper, GameType.SURVIVAL)), "survival pays");
        helper.succeed();
    }

    /**
     * When a survival player has Strength of Infinity, they should still pay: the table reads the real game mode, not
     * "unlimited materials". A mock player is never ticked, so the test applies the abilities itself.
     *
     * <p>Method under test: {@link Inventors#isFree}
     */
    static void infinityIsNotFree(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        player.addEffect(InfinityGameTests.infinite());
        AbilitySync.sync(player);
        helper.assertTrue(player.hasInfiniteMaterials(), "premise: Infinity gives unlimited materials");

        // Act & Assert
        helper.assertFalse(Inventors.isFree(player), "Infinity does not make the table free");
        helper.succeed();
    }
}
