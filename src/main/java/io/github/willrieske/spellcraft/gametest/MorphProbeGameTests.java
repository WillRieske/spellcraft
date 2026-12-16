package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import com.mojang.brigadier.tree.CommandNode;
import io.github.willrieske.spellcraft.morph.MorphProbe;
import io.github.willrieske.spellcraft.morph.Shells;
import io.github.willrieske.spellcraft.spell.rules.MorphRules;
import java.util.function.Consumer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.animal.wolf.Wolf;

/** The dev-only /morphprobe command (Morph Part 1; Part 3 deletes it with its command). */
final class MorphProbeGameTests {
    private MorphProbeGameTests() {}

    /** Registers every probe test; {@code SpellcraftGameTests} calls it once. */
    static void registerAll() {
        add("the_command_puts_its_sender_in_a_shell", MorphProbeGameTests::theCommandPutsItsSenderInAShell);
        add("a_second_command_releases_the_first_shell", MorphProbeGameTests::aSecondCommandReleasesTheFirstShell);
        add("off_lets_the_sender_out", MorphProbeGameTests::offLetsTheSenderOut);
        add("slide_grows_the_shell_to_full_size", MorphProbeGameTests::slideGrowsTheShellToFullSize);
        add("a_player_without_permission_cannot_run_it", MorphProbeGameTests::aPlayerWithoutPermissionCannotRunIt);
        add("a_kind_that_is_not_a_mob_builds_no_shell", MorphProbeGameTests::aKindThatIsNotAMobBuildsNoShell);
    }

    private static void add(String name, Consumer<GameTestHelper> body) {
        FangGameTests.addPadded(SHARED, "morph_probe_" + name, body);
    }

    /**
     * A survival mock player at the hang spot. When the test ends, the shell it is in (if any) is discarded, and then
     * the player.
     *
     * @param helper the test's helper
     * @return the player
     */
    private static ServerPlayer sender(GameTestHelper helper) {
        ServerPlayer player = MorphTestSupport.player(helper);
        GameTestSupport.whenDone(helper, () -> {
            Mob shell = Shells.shellOf(player);
            if (shell != null) {
                shell.discard();
            }
        });
        GameTestSupport.whenDone(helper, player::discard);
        return player;
    }

    /**
     * Runs {@code command} through the real dispatcher as {@code player}, with a game master's permission.
     *
     * @param helper the test's helper
     * @param player who runs it
     * @param command the command line, without the slash
     */
    private static void run(GameTestHelper helper, ServerPlayer player, String command) {
        helper.getLevel()
                .getServer()
                .getCommands()
                .performPrefixedCommand(
                        player.createCommandSourceStack().withPermission(LevelBasedPermissionSet.GAMEMASTER), command);
    }

    /**
     * When a game master runs {@code /morphprobe minecraft:wolf}, the sender should be inside a wolf that is a shell,
     * at full size (no slide was asked for).
     *
     * <p>Method under test: {@link MorphProbe#onRegisterCommands}
     *
     * <p>Morph spec §16 (step 1).
     */
    static void theCommandPutsItsSenderInAShell(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = sender(helper);

        // Act
        run(helper, player, "morphprobe minecraft:wolf");

        // Assert
        Mob shell = Shells.shellOf(player);
        helper.assertTrue(shell instanceof Wolf, "the sender is inside a wolf shell, got " + shell);
        helper.assertValueEqual(shell.getScale(), 1.0F, "the shell's scale without slide");
        helper.succeed();
    }

    /**
     * When the command is run for a wolf and then for a pig, the wolf shell should be gone and the sender should be
     * inside a pig shell.
     *
     * <p>Method under test: {@link MorphProbe#onRegisterCommands}
     *
     * <p>Morph spec §6.4.
     */
    static void aSecondCommandReleasesTheFirstShell(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = sender(helper);
        run(helper, player, "morphprobe minecraft:wolf");
        Mob first = Shells.shellOf(player);
        if (first == null) {
            throw helper.assertionException("setup: the first command built a shell");
        }

        // Act
        run(helper, player, "morphprobe minecraft:pig");

        // Assert
        helper.assertTrue(first.isRemoved(), "the wolf shell is gone");
        helper.assertTrue(Shells.shellOf(player) instanceof Pig, "the sender is inside a pig shell");
        helper.succeed();
    }

    /**
     * When {@code /morphprobe off} is run by a sender in a shell, the sender should be out and the shell gone.
     *
     * <p>Method under test: {@link MorphProbe#onRegisterCommands}
     *
     * <p>Morph spec §7.2.
     */
    static void offLetsTheSenderOut(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = sender(helper);
        run(helper, player, "morphprobe minecraft:wolf");
        Mob shell = Shells.shellOf(player);
        if (shell == null) {
            throw helper.assertionException("setup: the command built a shell");
        }

        // Act
        run(helper, player, "morphprobe off");

        // Assert
        helper.assertTrue(player.getVehicle() == null, "the sender is out");
        helper.assertTrue(shell.isRemoved(), "the shell is gone");
        helper.succeed();
    }

    /**
     * When the command is run for a ravager with {@code slide}, the shell should start smaller than full size, be
     * larger halfway than at the start and still under full size, and be exactly full size once the spec's forty ticks
     * are over.
     *
     * <p>Method under test: {@link MorphProbe#onShellTick}
     *
     * <p>Morph spec §6.3.
     */
    static void slideGrowsTheShellToFullSize(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = sender(helper);

        // Act
        run(helper, player, "morphprobe minecraft:ravager slide");

        // Assert
        Mob shell = Shells.shellOf(player);
        if (shell == null) {
            throw helper.assertionException("the command built a shell");
        }
        float[] early = new float[1];
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    early[0] = shell.getScale();
                    helper.assertTrue(early[0] < 1.0F, "the shell starts small, scale " + early[0]);
                })
                .thenExecuteAfter(MorphRules.SLIDE_TICKS / 2 - 2, () -> {
                    float halfway = shell.getScale();
                    helper.assertTrue(
                            halfway > early[0] && halfway < 1.0F,
                            "halfway the shell is partly grown, scale " + halfway);
                })
                .thenExecuteAfter(
                        MorphRules.SLIDE_TICKS / 2 + 6,
                        () -> helper.assertValueEqual(shell.getScale(), 1.0F, "the scale after the slide"))
                .thenSucceed();
    }

    /**
     * When a player without a game master's permission runs the command, the command should refuse that player and
     * build no shell. The command is first shown to exist and to accept a game master, so the test cannot pass because
     * the command is missing.
     *
     * <p>Method under test: {@link MorphProbe#onRegisterCommands}
     *
     * <p>Morph spec §16 (step 1).
     */
    static void aPlayerWithoutPermissionCannotRunIt(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = sender(helper);
        Commands commands = helper.getLevel().getServer().getCommands();
        CommandNode<CommandSourceStack> node =
                commands.getDispatcher().getRoot().getChild("morphprobe");
        if (node == null) {
            throw helper.assertionException("setup: the command is registered");
        }
        CommandSourceStack plain = player.createCommandSourceStack();
        helper.assertTrue(
                node.canUse(plain.withPermission(LevelBasedPermissionSet.GAMEMASTER)),
                "setup: a game master may use it");

        // Act
        commands.performPrefixedCommand(plain, "morphprobe minecraft:wolf");

        // Assert
        helper.assertFalse(node.canUse(plain), "a player without permission may not use the command");
        helper.assertTrue(Shells.shellOf(player) == null, "and is in no shell after trying");
        helper.succeed();
    }

    /**
     * When a sender in a wolf shell runs the command for a kind that is not a mob (an armor stand), the wolf shell
     * should be gone and the sender should be in no shell and ride nothing: the old shell is released before the new
     * one is built, and nothing is left behind when the new one cannot be.
     *
     * <p>Method under test: {@link MorphProbe#onRegisterCommands}
     *
     * <p>Morph spec §16 (step 1).
     */
    static void aKindThatIsNotAMobBuildsNoShell(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = sender(helper);
        run(helper, player, "morphprobe minecraft:wolf");
        Mob first = Shells.shellOf(player);
        if (first == null) {
            throw helper.assertionException("setup: the first command built a shell");
        }

        // Act
        run(helper, player, "morphprobe minecraft:armor_stand");

        // Assert
        helper.assertTrue(first.isRemoved(), "the wolf shell is gone");
        helper.assertTrue(Shells.shellOf(player) == null, "the sender is in no shell");
        helper.assertTrue(player.getVehicle() == null, "and rides nothing");
        helper.succeed();
    }
}
