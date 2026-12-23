package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.evoking.BoundVex;
import io.github.willrieske.spellcraft.evoking.Fangs;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.gamerules.GameRules;

/**
 * Bound Vexes and Fangs take a shell for its rider (Functional spec §4.7, §4.9). The pvp rule is global, so the test
 * that turns it off runs alone in its own environment.
 */
final class ShellSpellGameTests {
    /** The environment of the test that turns the {@code pvp} game rule off. */
    private static final String PVP_OFF = "shell_spell_pvp_off";

    private ShellSpellGameTests() {}

    /** Registers every test of this class; {@code SpellcraftGameTests} calls it once. */
    static void registerAll() {
        SpellcraftGameTests.add(
                SHARED,
                "shell_spells_a_vex_judges_a_shell_by_its_rider",
                ShellSpellGameTests::aVexJudgesAShellByItsRider);
        SpellcraftGameTests.add(
                PVP_OFF,
                "shell_spells_pvp_off_spares_a_shell_from_vexes_and_fangs",
                ShellSpellGameTests::pvpOffSparesAShell);
    }

    /**
     * When another player rides a zombie shell and pvp is on, should a Bound Vex of a stranger and a stranger's fangs
     * take the shell for prey and as a target (as they take the player), but should a patrol or an ally's fight not
     * pick it ({@code huntable}): a hostile mob nobody provoked is hunted, a rider is not. A plain zombie is all three.
     *
     * <p>Method under test: {@link BoundVex#isPrey(ServerLevel, java.util.UUID,
     * net.minecraft.world.entity.LivingEntity)}, {@link BoundVex#huntable}, {@link Fangs#isTarget}
     *
     * <p>Functional spec §4.7, §4.9.
     */
    static void aVexJudgesAShellByItsRider(GameTestHelper helper) {
        // Arrange
        ServerLevel level = helper.getLevel();
        ServerPlayer summoner = MorphTestSupport.player(helper);
        GameTestSupport.whenDone(helper, summoner::discard);
        Zombie shell = MorphTestSupport.shell(helper, EntityTypes.ZOMBIE);
        MorphTestSupport.rider(helper, shell);
        Zombie plain = MorphTestSupport.plain(helper, EntityTypes.ZOMBIE);
        helper.assertTrue(level.isPvpAllowed(), "setup: pvp is on");

        // Act & Assert
        helper.assertTrue(BoundVex.huntable(summoner.getUUID(), plain), "control: a plain zombie is huntable");
        helper.assertFalse(BoundVex.huntable(summoner.getUUID(), shell), "a patrol never picks a rider's shell");
        helper.assertTrue(BoundVex.isPrey(level, summoner.getUUID(), shell), "with pvp on, a stranger's shell is prey");
        helper.assertTrue(Fangs.isTarget(summoner, shell), "with pvp on, a stranger's shell is a fang target");
        helper.succeed();
    }

    /**
     * When pvp is off and another player rides a zombie shell, should a Bound Vex not take the shell for prey and
     * fangs not take it as a target, as for the player; a plain zombie stays both. The rule is restored when the test
     * ends.
     *
     * <p>Method under test: {@link BoundVex#isPrey(ServerLevel, java.util.UUID,
     * net.minecraft.world.entity.LivingEntity)}, {@link Fangs#isTarget}
     *
     * <p>Mutates a global game rule, so it runs alone in the {@code shell_spell_pvp_off} batch.
     *
     * <p>Functional spec §4.7, §4.9.
     */
    static void pvpOffSparesAShell(GameTestHelper helper) {
        // Arrange
        ServerLevel level = helper.getLevel();
        ServerPlayer summoner = MorphTestSupport.player(helper);
        GameTestSupport.whenDone(helper, summoner::discard);
        Zombie shell = MorphTestSupport.shell(helper, EntityTypes.ZOMBIE);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        Zombie plain = MorphTestSupport.plain(helper, EntityTypes.ZOMBIE);
        GameRules rules = level.getGameRules();
        boolean saved = rules.get(GameRules.PVP);
        GameTestSupport.whenDone(helper, () -> rules.set(GameRules.PVP, saved, level.getServer()));
        rules.set(GameRules.PVP, true, level.getServer());
        helper.assertTrue(BoundVex.isPrey(level, summoner.getUUID(), shell), "setup: with pvp on, the shell is prey");
        helper.assertTrue(Fangs.isTarget(summoner, shell), "setup: with pvp on, the shell is a target");

        // Act
        rules.set(GameRules.PVP, false, level.getServer());

        // Assert
        helper.assertFalse(BoundVex.isPrey(level, summoner.getUUID(), rider), "setup: the rider alone is no prey");
        helper.assertFalse(BoundVex.isPrey(level, summoner.getUUID(), shell), "with pvp off, the shell is no prey");
        helper.assertFalse(Fangs.isTarget(summoner, shell), "with pvp off, the shell is no fang target");
        helper.assertTrue(BoundVex.isPrey(level, summoner.getUUID(), plain), "control: a plain zombie is still prey");
        helper.assertTrue(Fangs.isTarget(summoner, plain), "control: a plain zombie is still a target");
        helper.succeed();
    }
}
