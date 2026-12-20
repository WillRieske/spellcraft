package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import com.mojang.brigadier.tree.CommandNode;
import io.github.willrieske.spellcraft.morph.MorphProbe;
import io.github.willrieske.spellcraft.morph.Shells;
import io.github.willrieske.spellcraft.spell.rules.MorphRules;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/** The dev-only /morphprobe command (Morph Part 1; Part 3 deletes it with its command). */
final class MorphProbeGameTests {
    private MorphProbeGameTests() {}

    /** Registers every probe test; {@code SpellcraftGameTests} calls it once. */
    static void registerAll() {
        add("the_command_puts_its_sender_in_a_shell", MorphProbeGameTests::theCommandPutsItsSenderInAShell);
        add("a_second_command_releases_the_first_shell", MorphProbeGameTests::aSecondCommandReleasesTheFirstShell);
        add("off_lets_the_sender_out", MorphProbeGameTests::offLetsTheSenderOut);
        add("at_s_lets_the_sender_out", MorphProbeGameTests::atSLetsTheSenderOut);
        add("slide_grows_the_shell_to_full_size", MorphProbeGameTests::slideGrowsTheShellToFullSize);
        add("a_player_without_permission_cannot_run_it", MorphProbeGameTests::aPlayerWithoutPermissionCannotRunIt);
        add("a_kind_that_is_not_a_mob_builds_no_shell", MorphProbeGameTests::aKindThatIsNotAMobBuildsNoShell);
        add("a_dragon_shows_no_slide", MorphProbeGameTests::aDragonShowsNoSlide);
        add("off_during_a_slide_forgets_the_slide", MorphProbeGameTests::offDuringASlideForgetsTheSlide);
        add("a_refused_new_shell_forgets_the_old_slide", MorphProbeGameTests::aRefusedNewShellForgetsTheOldSlide);
        add("off_without_a_shell_says_so", MorphProbeGameTests::offWithoutAShellSaysSo);
        add("at_s_without_a_shell_says_so", MorphProbeGameTests::atSWithoutAShellSaysSo);
        add("a_source_that_is_not_a_player_builds_no_shell", MorphProbeGameTests::aSourceThatIsNotAPlayerBuildsNoShell);
    }

    /** Registers {@code body} as the padded test {@code morph_probe_<name>}, in the shared batch. */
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
     * Runs {@code command} through the real dispatcher as {@code player}, with a game master's permission, and
     * returns what the command said back (its successes and its failure).
     *
     * @param helper the test's helper
     * @param player who runs it
     * @param command the command line, without the slash
     * @return the messages the command sent, in order
     */
    private static List<String> run(GameTestHelper helper, ServerPlayer player, String command) {
        return runAs(helper, player.createCommandSourceStack(), command);
    }

    /**
     * Runs {@code command} as {@code source}, with a game master's permission, and returns what the command said.
     *
     * @param helper the test's helper
     * @param source who runs it
     * @param command the command line, without the slash
     * @return the messages the command sent, in order
     */
    private static List<String> runAs(GameTestHelper helper, CommandSourceStack source, String command) {
        List<String> said = new ArrayList<>();
        CommandSource recorder = new CommandSource() {
            @Override
            public void sendSystemMessage(Component message) {
                said.add(message.getString());
            }

            @Override
            public boolean acceptsSuccess() {
                return true;
            }

            @Override
            public boolean acceptsFailure() {
                return true;
            }

            @Override
            public boolean shouldInformAdmins() {
                return false;
            }
        };
        helper.getLevel()
                .getServer()
                .getCommands()
                .performPrefixedCommand(
                        source.withSource(recorder).withPermission(LevelBasedPermissionSet.GAMEMASTER), command);
        return said;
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
        changeBackLetsTheSenderOut(helper, "morphprobe off");
    }

    /**
     * When {@code /morphprobe @s} is run by a sender in a shell, the sender should be out and the shell gone, as with
     * {@code off}: the sender changes back into itself.
     *
     * <p>Method under test: {@link MorphProbe#onRegisterCommands}
     *
     * <p>Morph spec §7.2.
     */
    static void atSLetsTheSenderOut(GameTestHelper helper) {
        changeBackLetsTheSenderOut(helper, "morphprobe @s");
    }

    /**
     * The body of the tests that a change-back command lets a sender in a wolf shell out: the sender rides nothing,
     * the shell is gone, and the command says "Out of the shell.".
     *
     * @param helper the running test
     * @param command the change-back command, without its slash
     */
    private static void changeBackLetsTheSenderOut(GameTestHelper helper, String command) {
        // Arrange
        ServerPlayer player = sender(helper);
        run(helper, player, "morphprobe minecraft:wolf");
        Mob shell = Shells.shellOf(player);
        if (shell == null) {
            throw helper.assertionException("setup: the command built a shell");
        }

        // Act
        List<String> said = run(helper, player, command);

        // Assert
        helper.assertTrue(player.getVehicle() == null, "the sender is out");
        helper.assertTrue(shell.isRemoved(), "the shell is gone");
        helper.assertTrue(said.contains("Out of the shell."), "the command says so, got " + said);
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
     * When a sender in a wolf shell runs the command for a kind that is not a mob (an armor stand), the command should
     * fail with its message, build no armor stand, and leave the sender in the wolf shell: a kind that cannot be built
     * changes nothing.
     *
     * <p>Method under test: {@link MorphProbe#onRegisterCommands}
     *
     * <p>Morph spec §16 (step 1), §17.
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
        List<String> said = run(helper, player, "morphprobe minecraft:armor_stand");

        // Assert
        helper.assertTrue(said.contains("That kind cannot be a shell here."), "the command failed, it said " + said);
        helper.assertTrue(first.equals(Shells.shellOf(player)), "the sender is still in the wolf shell");
        helper.assertFalse(first.isRemoved(), "the wolf shell is still there");
        helper.assertTrue(
                helper.getLevel()
                        .getEntitiesOfClass(
                                ArmorStand.class, player.getBoundingBox().inflate(8.0))
                        .isEmpty(),
                "no armor stand was built");
        helper.succeed();
    }

    /**
     * When the command is run for the ender dragon with {@code slide}, the command should succeed and the dragon should
     * stay at scale 1 throughout: a kind that pins its own scale shows no slide.
     *
     * <p>Method under test: {@link MorphProbe#onShellTick}
     *
     * <p>Morph spec §6.3.
     */
    static void aDragonShowsNoSlide(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = sender(helper);

        // Act
        List<String> said = run(helper, player, "morphprobe minecraft:ender_dragon slide");

        // Assert
        Mob shell = Shells.shellOf(player);
        helper.assertTrue(shell instanceof EnderDragon, "the command built a dragon shell, it said " + said);
        helper.assertFalse(said.contains("That kind cannot be a shell here."), "the command did not fail");
        helper.startSequence()
                .thenExecuteAfter(2, () -> helper.assertValueEqual(shell.getScale(), 1.0F, "the scale at the start"))
                .thenExecuteAfter(
                        MorphRules.SLIDE_TICKS / 2,
                        () -> helper.assertValueEqual(shell.getScale(), 1.0F, "the scale halfway"))
                .thenExecuteAfter(
                        MorphRules.SLIDE_TICKS / 2 + 6,
                        () -> helper.assertValueEqual(shell.getScale(), 1.0F, "the scale at the end"))
                .thenSucceed();
    }

    /**
     * When {@code /morphprobe off} is run while a shell slides, the shell should be gone, the sender out, and the
     * probe should no longer track the slide: the entry of a shell this command releases is forgotten.
     *
     * <p>Method under test: {@link MorphProbe#onRegisterCommands}, {@code off}
     *
     * <p>Morph spec §7.2.
     */
    static void offDuringASlideForgetsTheSlide(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = sender(helper);
        run(helper, player, "morphprobe minecraft:ravager slide");
        Mob shell = Shells.shellOf(player);
        if (shell == null) {
            throw helper.assertionException("setup: the command built a shell");
        }
        helper.assertTrue(MorphProbe.isSliding(shell), "setup: the slide is tracked");

        // Act
        run(helper, player, "morphprobe off");

        // Assert
        helper.assertTrue(player.getVehicle() == null, "the sender is out");
        helper.assertTrue(shell.isRemoved(), "the shell is gone");
        helper.assertFalse(MorphProbe.isSliding(shell), "the probe forgot the slide");
        helper.succeed();
    }

    /**
     * When {@code /morphprobe off} is run by a sender who is in no shell, should say so and change nothing.
     *
     * <p>Method under test: {@link MorphProbe#onRegisterCommands}, {@code off}
     *
     * <p>Morph spec §7.2.
     */
    static void offWithoutAShellSaysSo(GameTestHelper helper) {
        changeBackWithoutAShellSaysSo(helper, "morphprobe off");
    }

    /**
     * When {@code /morphprobe @s} is run by a sender who is in no shell, should say so and change nothing, as with
     * {@code off}.
     *
     * <p>Method under test: {@link MorphProbe#onRegisterCommands}, {@code off}
     *
     * <p>Morph spec §7.2.
     */
    static void atSWithoutAShellSaysSo(GameTestHelper helper) {
        changeBackWithoutAShellSaysSo(helper, "morphprobe @s");
    }

    /**
     * The body of the tests that a change-back command run by a sender in no shell says "You are in no shell." and
     * leaves the sender riding nothing.
     *
     * @param helper the running test
     * @param command the change-back command, without its slash
     */
    private static void changeBackWithoutAShellSaysSo(GameTestHelper helper, String command) {
        // Arrange
        ServerPlayer player = sender(helper);

        // Act
        List<String> said = run(helper, player, command);

        // Assert
        helper.assertTrue(said.contains("You are in no shell."), "the command said " + said);
        helper.assertTrue(player.getVehicle() == null, "the sender rides nothing");
        helper.succeed();
    }

    /**
     * When a source that is no player (the server console) runs the command, should fail and build no shell.
     *
     * <p>Method under test: {@link MorphProbe#onRegisterCommands}
     *
     * <p>Morph spec §16 (step 1).
     */
    static void aSourceThatIsNotAPlayerBuildsNoShell(GameTestHelper helper) {
        // Arrange
        ServerPlayer bystander = sender(helper);
        CommandSourceStack console = helper.getLevel().getServer().createCommandSourceStack();

        // Act
        List<String> said = runAs(helper, console, "morphprobe minecraft:wolf");

        // Assert
        helper.assertFalse(said.isEmpty(), "the command failed with a message");
        helper.assertTrue(
                said.stream().anyMatch(line -> line.contains("player")), "the message names a player: " + said);
        helper.assertTrue(Shells.shellOf(bystander) == null, "nobody is in a shell");
        helper.succeed();
    }

    /**
     * When a sender in a sliding shell runs the command for a kind whose shell the level then refuses, the old shell
     * is already released, so the probe should no longer track its slide.
     *
     * <p>Method under test: {@link MorphProbe#onRegisterCommands}
     *
     * <p>Morph spec §16 (step 1).
     */
    static void aRefusedNewShellForgetsTheOldSlide(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = sender(helper);
        run(helper, player, "morphprobe minecraft:ravager slide");
        Mob old = Shells.shellOf(player);
        if (old == null) {
            throw helper.assertionException("setup: the command built a shell");
        }
        helper.assertTrue(MorphProbe.isSliding(old), "setup: the slide is tracked");
        Consumer<EntityJoinLevelEvent> refuse = event -> {
            if (Shells.isShell(event.getEntity())) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, EntityJoinLevelEvent.class, refuse);
        GameTestSupport.whenDone(helper, () -> NeoForge.EVENT_BUS.unregister(refuse));

        // Act
        run(helper, player, "morphprobe minecraft:wolf");

        // Assert
        helper.assertTrue(old.isRemoved(), "the old shell was released");
        helper.assertFalse(MorphProbe.isSliding(old), "the probe forgot the old slide");
        helper.succeed();
    }
}
