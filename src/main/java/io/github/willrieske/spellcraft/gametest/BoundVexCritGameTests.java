package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.BoundVexWorldTestSupport.CRIT_HEALTH;
import static io.github.willrieske.spellcraft.gametest.BoundVexWorldTestSupport.critHusk;
import static io.github.willrieske.spellcraft.gametest.BoundVexWorldTestSupport.padded;
import static io.github.willrieske.spellcraft.gametest.BoundVexWorldTestSupport.plainVictim;
import static io.github.willrieske.spellcraft.gametest.BoundVexWorldTestSupport.vexIn;
import static io.github.willrieske.spellcraft.gametest.FangGameTests.FEET;
import static io.github.willrieske.spellcraft.gametest.GameTestSupport.whenDone;

import io.github.willrieske.spellcraft.evoking.BoundVex;
import io.github.willrieske.spellcraft.morph.Shells;
import java.util.Set;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * GameTests of the Bound Vex's critical hits in the End: the tripled melee hit, what it does not apply to
 * (arrows, spared allies, the Nether) and how it keeps golem mercy and the player-versus-player rule.
 *
 * <p>Functional spec §4.4, §7.9, §10.10.
 */
public final class BoundVexCritGameTests {
    /** How many ticks a husk must hold up its shield before it blocks (the shield's block delay is 5 ticks). */
    private static final int RAISE_TICKS = 8;

    /** The yaw that faces east: the husk of the blocked-hit test faces the vex, which stands east of it. */
    private static final float FACING_EAST = -90.0F;

    /** How close a measured tripled loss must be to three times the plain one. */
    private static final float CRIT_TOLERANCE = 0.01F;

    private BoundVexCritGameTests() {}

    static void registerAll() {
        padded("bound_vex_world_crit_in_the_end", BoundVexCritGameTests::critInTheEnd);
        padded("bound_vex_world_crit_not_for_arrows", BoundVexCritGameTests::critNotForArrows);
        padded("bound_vex_world_crit_not_when_spared", BoundVexCritGameTests::critNotWhenSpared);
        padded("bound_vex_world_crit_keeps_golem_mercy", BoundVexCritGameTests::critKeepsGolemMercy);
        padded(
                "bound_vex_world_crit_on_a_player_under_the_pvp_rule",
                BoundVexCritGameTests::critOnAPlayerUnderThePvpRule);
        padded("bound_vex_world_crit_on_a_shell_is_tripled_once", BoundVexCritGameTests::critOnAShellIsTripledOnce);
        padded("bound_vex_world_no_crit_in_the_nether", BoundVexCritGameTests::noCritInTheNether);
        padded("bound_vex_world_crit_is_shown_on_a_landed_hit", BoundVexCritGameTests::critShownOnALandedHit);
        padded(
                "bound_vex_world_crit_is_not_shown_inside_the_invulnerability_frames",
                BoundVexCritGameTests::critNotShownInsideTheFrames);
        padded("bound_vex_world_crit_is_not_shown_on_a_spared_ally", BoundVexCritGameTests::critNotShownOnASparedAlly);
        padded(
                "bound_vex_world_crit_is_not_shown_on_a_fully_blocked_hit",
                BoundVexCritGameTests::critNotShownOnAFullyBlockedHit);
    }

    /** The health {@code victim} loses to one melee hit by {@code vex}. */
    private static float meleeLoss(BoundVex vex, LivingEntity victim) {
        float before = victim.getHealth();
        vex.doHurtTarget((ServerLevel) vex.level(), victim);
        return before - victim.getHealth();
    }

    /**
     * What one melee hit by a parked vex of {@code player} costs a plain husk in the Overworld test level, checked
     * against the vex's attack damage so that a crit leaking into the baseline cannot hide. Call it
     * while {@code player} is still in that level (a vex whose summoner is in another level has no backstop to pass).
     */
    private static float overworldHuskLoss(GameTestHelper helper, ServerPlayer player) {
        BoundVex vex = BoundVexTestSupport.parked(helper, FEET.offset(0, 3, 4), player);
        Husk husk =
                critHusk(helper, helper.getLevel(), helper.absoluteVec(Vec3.atBottomCenterOf(FEET.offset(2, 1, 0))));
        float loss = meleeLoss(vex, husk);
        helper.assertTrue(
                Math.abs(loss - vex.getAttributeValue(Attributes.ATTACK_DAMAGE)) < CRIT_TOLERANCE,
                "setup: the Overworld hit is the vex's plain attack damage, not " + loss);
        return loss;
    }

    /** A vex of {@code player} next to them in {@code level}, with no AI. */
    private static BoundVex critVex(GameTestHelper helper, ServerLevel level, ServerPlayer player) {
        BoundVex vex = vexIn(helper, level, player.position().add(1.0, 1.0, 0.0), player);
        vex.setNoAi(true);
        return vex;
    }

    /** A husk 2 blocks west of {@code player} in {@code level}. */
    private static Husk critHuskBeside(GameTestHelper helper, ServerLevel level, ServerPlayer player) {
        return critHusk(helper, level, player.position().add(-2.0, 0.0, 0.0));
    }

    /**
     * When a Bound Vex hits a husk in the End, should the health lost be three times what the same hit costs a husk
     * in the Overworld, within 0.01 (the Overworld cost is measured, not assumed).
     *
     * <p>Method under test: {@code BoundVexEvents.onIncomingDamage}: the End crit
     *
     * <p>Functional spec §10.10.
     */
    static void critInTheEnd(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = FangGameTests.caster(helper, 0.0F);
        float plain = overworldHuskLoss(helper, player);
        ServerLevel end = BoundVexWorldTestSupport.room(helper, player, Level.END, 3, 4);
        BoundVex vex = critVex(helper, end, player);
        Husk husk = critHuskBeside(helper, end, player);

        // Act
        float loss = meleeLoss(vex, husk);

        // Assert
        helper.assertTrue(
                Math.abs(loss - 3.0F * plain) < CRIT_TOLERANCE, "the End hit costs 3 x " + plain + ", not " + loss);
        helper.succeed();
    }

    /**
     * When a Bound Vex's arrow (its direct entity is the arrow) deals 4 to a husk in the End, should the husk lose 4.
     *
     * <p>Method under test: {@code BoundVexEvents.onIncomingDamage}: only the vex's own melee crits
     *
     * <p>Functional spec §10.10.
     */
    static void critNotForArrows(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = FangGameTests.caster(helper, 0.0F);
        ServerLevel end = BoundVexWorldTestSupport.room(helper, player, Level.END, 3, 4);
        BoundVex vex = critVex(helper, end, player);
        Husk husk = critHuskBeside(helper, end, player);
        Arrow arrow = new Arrow(end, vex, new ItemStack(Items.ARROW), null);

        // Act
        husk.hurtServer(end, end.damageSources().arrow(arrow, vex), 4.0F);

        // Assert
        helper.assertValueEqual(CRIT_HEALTH - husk.getHealth(), 4.0F, "the arrow costs its plain 4");
        helper.succeed();
    }

    /**
     * When a Bound Vex in the End hits its summoner's tamed wolf, should the wolf's health not change (the backstop
     * spares it, and a spared hit is not tripled). Whether the crit was skipped is not observable here: a canceled
     * hit does nothing at any size.
     *
     * <p>Method under test: {@code BoundVexEvents.onIncomingDamage}: the backstop comes first
     *
     * <p>Functional spec §7.9, §10.10.
     */
    static void critNotWhenSpared(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = FangGameTests.caster(helper, 0.0F);
        ServerLevel end = BoundVexWorldTestSupport.room(helper, player, Level.END, 3, 4);
        BoundVex vex = critVex(helper, end, player);
        Wolf wolf = EntityTypes.WOLF.create(end, EntitySpawnReason.COMMAND);
        if (wolf == null) {
            throw helper.assertionException("could not create a wolf");
        }
        Vec3 at = player.position().add(-2.0, 0.0, 0.0);
        wolf.snapTo(at.x, at.y, at.z, 0.0F, 0.0F);
        wolf.setNoAi(true);
        wolf.setNoGravity(true);
        wolf.setPersistenceRequired();
        wolf.tame(player);
        end.addFreshEntity(wolf);
        whenDone(helper, wolf::discard);
        float health = wolf.getHealth();

        // Act
        vex.doHurtTarget(end, wolf);

        // Assert
        helper.assertValueEqual(wolf.getHealth(), health, "the wolf is unhurt");
        helper.succeed();
    }

    /**
     * When a Bound Vex in the End hits an iron golem that is mad at its summoner and stands at 30 health, should the
     * golem stop at 25: mercy clamps the tripled hit as it does a plain one.
     *
     * <p>Method under test: {@code BoundVexEvents.onIncomingDamage} and {@code GolemMercy.onDamagePre}
     *
     * <p>Functional spec §4.4, §10.10.
     */
    static void critKeepsGolemMercy(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = FangGameTests.caster(helper, 0.0F);
        ServerLevel end = BoundVexWorldTestSupport.room(helper, player, Level.END, 3, 4);
        BoundVex vex = critVex(helper, end, player);
        IronGolem golem = EntityTypes.IRON_GOLEM.create(end, EntitySpawnReason.COMMAND);
        if (golem == null) {
            throw helper.assertionException("could not create a golem");
        }
        Vec3 at = player.position().add(-2.0, 0.0, 0.0);
        golem.snapTo(at.x, at.y, at.z, 0.0F, 0.0F);
        golem.setNoAi(true);
        golem.setNoGravity(true);
        golem.setPersistenceRequired();
        golem.setHealth(30.0F);
        end.addFreshEntity(golem);
        whenDone(helper, golem::discard);
        GolemGameTests.anger(golem, player);
        helper.assertTrue(vex.isPrey(golem), "setup: a golem mad at the summoner is prey");

        // Act
        vex.doHurtTarget(end, golem);

        // Assert
        helper.assertValueEqual(golem.getHealth(), 25.0F, "the golem stops at 25");
        helper.succeed();
    }

    /**
     * When a Bound Vex hits a second player, who is prey under the server's PvP rule, in the End, should the health
     * lost be three times what the same hit costs another such player in the Overworld, within 0.01 (both measured,
     * neither wearing armor).
     *
     * <p>Method under test: {@code BoundVexEvents.onIncomingDamage}: the crit on a player victim
     *
     * <p>Functional spec §10.10.
     */
    static void critOnAPlayerUnderThePvpRule(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = FangGameTests.caster(helper, 0.0F);
        ServerPlayer overworldVictim = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        plainVictim(overworldVictim);
        BoundVex overworldVex = BoundVexTestSupport.parked(helper, FEET.offset(0, 3, 4), player);
        helper.assertTrue(helper.getLevel().isPvpAllowed(), "setup: pvp is on");
        helper.assertTrue(overworldVex.isPrey(overworldVictim), "setup: the Overworld victim is prey");
        float plain = meleeLoss(overworldVex, overworldVictim);
        helper.assertTrue(plain > 0.0F, "setup: the Overworld hit hurts (" + plain + ")");
        ServerLevel end = BoundVexWorldTestSupport.room(helper, player, Level.END, 3, 4);
        BoundVex vex = critVex(helper, end, player);
        ServerPlayer victim = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        whenDone(helper, () -> MockPlayers.moveTo(helper, victim, FangGameTests.STAND));
        Vec3 at = player.position().add(-2.0, 0.0, 0.0);
        victim.teleportTo(end, at.x, at.y, at.z, Set.of(), 0.0F, 0.0F, false);
        victim.hasChangedDimension(); // a mock player is never ticked, which would end the dimension change's immunity
        plainVictim(victim);
        helper.assertTrue(vex.isPrey(victim), "setup: the End victim is prey");

        // Act
        float loss = meleeLoss(vex, victim);

        // Assert
        helper.assertTrue(
                Math.abs(loss - 3.0F * plain) < CRIT_TOLERANCE, "the End hit costs 3 x " + plain + ", not " + loss);
        helper.succeed();
    }

    /**
     * When a Bound Vex hits, in the End, a zombie shell with a player in it, should the rider lose three times what
     * the same hit costs another such player in the Overworld, within 0.01 (not nine times: the shell's event passes
     * the hit on and the rider's own event runs every handler again), and should the crit's sound and particles be
     * shown once.
     *
     * <p>Method under test: {@code BoundVexEvents.onIncomingDamage}: no crit on a shell with a rider
     *
     * <p>Functional spec §10.10, §4.9.
     */
    static void critOnAShellIsTripledOnce(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = FangGameTests.caster(helper, 0.0F);
        ServerPlayer overworldVictim = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        plainVictim(overworldVictim);
        BoundVex overworldVex = BoundVexTestSupport.parked(helper, FEET.offset(0, 3, 4), player);
        helper.assertTrue(helper.getLevel().isPvpAllowed(), "setup: pvp is on");
        float plain = meleeLoss(overworldVex, overworldVictim);
        helper.assertTrue(plain > 0.0F, "setup: the Overworld hit hurts (" + plain + ")");
        ServerLevel end = BoundVexWorldTestSupport.room(helper, player, Level.END, 3, 4);
        BoundVex vex = critVex(helper, end, player);
        ServerPlayer rider = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        whenDone(helper, () -> MockPlayers.moveTo(helper, rider, FangGameTests.STAND));
        Vec3 at = player.position().add(-2.0, 0.0, 0.0);
        rider.teleportTo(end, at.x, at.y, at.z, Set.of(), 0.0F, 0.0F, false);
        rider.hasChangedDimension(); // a mock player is never ticked, which would end the dimension change's immunity
        plainVictim(rider);
        Zombie shell = EntityTypes.ZOMBIE.create(end, EntitySpawnReason.COMMAND);
        if (shell == null) {
            throw helper.assertionException("could not create a zombie");
        }
        shell.snapTo(at.x, at.y, at.z, 0.0F, 0.0F);
        shell.setNoAi(true);
        shell.setNoGravity(true);
        shell.setPersistenceRequired();
        Shells.mark(shell);
        end.addFreshEntity(shell);
        whenDone(helper, shell::discard);
        helper.assertTrue(rider.startRiding(shell, true, false), "setup: the player mounts the shell");
        helper.assertTrue(rider.equals(Shells.riderOf(shell)), "setup: the shell has its rider");
        helper.assertTrue(vex.isPrey(shell), "setup: the shell is prey (pvp is on)");
        GameTestSupport.drainShown(player); // discard what arriving sent

        // Act
        float before = rider.getHealth();
        vex.doHurtTarget(end, shell);
        float loss = before - rider.getHealth();
        GameTestSupport.Shown shown = GameTestSupport.drainShown(player);

        // Assert
        helper.assertTrue(
                Math.abs(loss - 3.0F * plain) < CRIT_TOLERANCE, "the End hit costs 3 x " + plain + ", not " + loss);
        helper.assertValueEqual(
                shown.sounds().stream()
                        .filter(SoundEvents.PLAYER_ATTACK_CRIT::equals)
                        .count(),
                1L,
                "the crit sound is shown once");
        helper.assertValueEqual(
                shown.particles().stream().filter(ParticleTypes.CRIT::equals).count(),
                1L,
                "the crit particles are shown once");
        helper.succeed();
    }

    /**
     * When a Bound Vex hits a husk in a Nether room, should the health lost equal what the same hit costs a husk in
     * the Overworld.
     *
     * <p>Method under test: {@code BoundVexEvents.onIncomingDamage}: the crit is for the End only
     *
     * <p>Functional spec §10.10.
     */
    static void noCritInTheNether(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = FangGameTests.caster(helper, 0.0F);
        float plain = overworldHuskLoss(helper, player);
        ServerLevel nether = BoundVexWorldTestSupport.room(helper, player, Level.NETHER, 3, 4);
        BoundVex vex = critVex(helper, nether, player);
        Husk husk = critHuskBeside(helper, nether, player);

        // Act
        float loss = meleeLoss(vex, husk);

        // Assert
        helper.assertTrue(Math.abs(loss - plain) < CRIT_TOLERANCE, "the Nether hit costs " + plain + ", not " + loss);
        helper.succeed();
    }

    /** Whether a drain of what a player was sent holds the crit's sound or its particles. */
    private static boolean showsCrit(GameTestSupport.Shown shown) {
        return shown.sounds().contains(SoundEvents.PLAYER_ATTACK_CRIT)
                || shown.particles().contains(ParticleTypes.CRIT);
    }

    /**
     * When a Bound Vex's End melee hit lands on a husk, should the summoner standing nearby be sent the critical-hit
     * sound and the critical-hit particles.
     *
     * <p>Method under test: {@code BoundVexEvents.onDamagePost}: the show for a hit that landed
     *
     * <p>Functional spec §10.10.
     */
    static void critShownOnALandedHit(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = FangGameTests.caster(helper, 0.0F);
        ServerLevel end = BoundVexWorldTestSupport.room(helper, player, Level.END, 3, 4);
        BoundVex vex = critVex(helper, end, player);
        Husk husk = critHuskBeside(helper, end, player);
        GameTestSupport.drainShown(player); // discard what arriving sent

        // Act
        float loss = meleeLoss(vex, husk);
        GameTestSupport.Shown shown = GameTestSupport.drainShown(player);

        // Assert
        helper.assertTrue(loss > 0.0F, "setup: the hit landed");
        helper.assertTrue(shown.sounds().contains(SoundEvents.PLAYER_ATTACK_CRIT), "the crit sound is sent");
        helper.assertTrue(shown.particles().contains(ParticleTypes.CRIT), "the crit particles are sent");
        helper.succeed();
    }

    /**
     * When a Bound Vex hits a husk in the End twice in a row (the second hit is inside the invulnerability frames and
     * no harder), should the second hit cost no health and show no crit sound or particles.
     *
     * <p>Method under test: {@code BoundVexEvents.onDamagePost}: a hit the frames absorbed shows nothing
     *
     * <p>Functional spec §10.10.
     */
    static void critNotShownInsideTheFrames(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = FangGameTests.caster(helper, 0.0F);
        ServerLevel end = BoundVexWorldTestSupport.room(helper, player, Level.END, 3, 4);
        BoundVex vex = critVex(helper, end, player);
        Husk husk = critHuskBeside(helper, end, player);
        helper.assertTrue(meleeLoss(vex, husk) > 0.0F, "setup: the first hit landed");
        GameTestSupport.drainShown(player); // discard what the first hit sent

        // Act
        float second = meleeLoss(vex, husk);
        GameTestSupport.Shown shown = GameTestSupport.drainShown(player);

        // Assert
        helper.assertValueEqual(second, 0.0F, "setup: the frames absorbed the second hit");
        helper.assertFalse(showsCrit(shown), "the absorbed hit shows no crit");
        helper.succeed();
    }

    /**
     * When a Bound Vex in the End hits its summoner's tamed wolf (the backstop spares it), should no crit sound or
     * particles be sent.
     *
     * <p>Method under test: {@code BoundVexEvents.onDamagePost}: a canceled hit shows nothing
     *
     * <p>Functional spec §7.9, §10.10.
     */
    static void critNotShownOnASparedAlly(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = FangGameTests.caster(helper, 0.0F);
        ServerLevel end = BoundVexWorldTestSupport.room(helper, player, Level.END, 3, 4);
        BoundVex vex = critVex(helper, end, player);
        Wolf wolf = EntityTypes.WOLF.create(end, EntitySpawnReason.COMMAND);
        if (wolf == null) {
            throw helper.assertionException("could not create a wolf");
        }
        Vec3 at = player.position().add(-2.0, 0.0, 0.0);
        wolf.snapTo(at.x, at.y, at.z, 0.0F, 0.0F);
        wolf.setNoAi(true);
        wolf.setNoGravity(true);
        wolf.setPersistenceRequired();
        wolf.tame(player);
        end.addFreshEntity(wolf);
        whenDone(helper, wolf::discard);
        float health = wolf.getHealth();
        GameTestSupport.drainShown(player); // discard what arriving sent

        // Act
        vex.doHurtTarget(end, wolf);
        GameTestSupport.Shown shown = GameTestSupport.drainShown(player);

        // Assert
        helper.assertFalse(showsCrit(shown), "the spared hit shows no crit");
        helper.assertValueEqual(wolf.getHealth(), health, "the wolf is unhurt");
        helper.succeed();
    }

    /**
     * When a Bound Vex in the End hits a husk that holds up a shield facing it, and the shield blocks the whole hit
     * (the husk loses no health), should no crit sound or particles be sent.
     *
     * <p>Method under test: {@code BoundVexEvents.onDamagePost}: a hit a shield blocked fully shows nothing
     *
     * <p>Functional spec §10.10.
     */
    static void critNotShownOnAFullyBlockedHit(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = FangGameTests.caster(helper, 0.0F);
        ServerLevel end = BoundVexWorldTestSupport.room(helper, player, Level.END, 3, 4);
        BoundVex vex = critVex(helper, end, player);
        Husk husk = critHuskBeside(helper, end, player);
        husk.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        husk.setYRot(FACING_EAST);
        husk.setYHeadRot(FACING_EAST);
        husk.startUsingItem(InteractionHand.OFF_HAND);

        // Act & Assert
        helper.startSequence()
                .thenExecuteAfter(RAISE_TICKS, () -> {
                    helper.assertTrue(husk.isBlocking(), "setup: the husk blocks with its shield");
                    GameTestSupport.drainShown(player); // discard what arriving sent
                    float loss = meleeLoss(vex, husk);
                    GameTestSupport.Shown shown = GameTestSupport.drainShown(player);
                    helper.assertValueEqual(loss, 0.0F, "setup: the shield blocked the whole hit");
                    helper.assertFalse(showsCrit(shown), "the blocked hit shows no crit");
                })
                .thenSucceed();
    }
}
