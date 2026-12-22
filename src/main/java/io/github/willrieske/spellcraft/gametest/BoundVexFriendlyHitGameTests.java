package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.BoundVexTestSupport.PREY_SPOT;
import static io.github.willrieske.spellcraft.gametest.BoundVexTestSupport.VEX_SPOT;
import static io.github.willrieske.spellcraft.gametest.BoundVexTestSupport.husk;
import static io.github.willrieske.spellcraft.gametest.BoundVexTestSupport.parked;
import static io.github.willrieske.spellcraft.gametest.BoundVexTestSupport.summoner;
import static io.github.willrieske.spellcraft.gametest.GameTestSupport.drainSounds;
import static io.github.willrieske.spellcraft.gametest.GameTestSupport.withTeam;
import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.evoking.BoundVex;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.Scoreboard;

/**
 * GameTests of the rule that a player's own hits do nothing to the player's Bound Vexes (Evoking corrections spec §1).
 * Registered in {@link SpellcraftGameTests}.
 *
 * <p>Functional spec §4.8.
 */
public final class BoundVexFriendlyHitGameTests {
    private BoundVexFriendlyHitGameTests() {}

    /** Registers this class's tests. */
    static void registerAll() {
        SpellcraftGameTests.add(
                SHARED, "bound_vex_friendly_hit_melee_does_nothing", BoundVexFriendlyHitGameTests::meleeDoesNothing);
        SpellcraftGameTests.add(
                SHARED,
                "bound_vex_friendly_hit_arrow_and_harming_do_nothing",
                BoundVexFriendlyHitGameTests::arrowAndHarmingDoNothing);
        SpellcraftGameTests.add(
                SHARED,
                "bound_vex_friendly_hit_tnt_neither_hurts_nor_pushes",
                BoundVexFriendlyHitGameTests::tntNeitherHurtsNorPushes);
        SpellcraftGameTests.add(
                SHARED, "bound_vex_friendly_hit_spear_does_not_push", BoundVexFriendlyHitGameTests::spearDoesNotPush);
        SpellcraftGameTests.add(
                SHARED,
                "bound_vex_friendly_hit_lasting_effects_are_refused",
                BoundVexFriendlyHitGameTests::lastingEffectsAreRefused);
        SpellcraftGameTests.add(
                "team_mutation",
                "bound_vex_friendly_hit_a_teammates_hit_does_nothing",
                BoundVexFriendlyHitGameTests::aTeammatesHitDoesNothing);
        SpellcraftGameTests.add(
                SHARED, "bound_vex_friendly_hit_others_still_hurt_it", BoundVexFriendlyHitGameTests::othersStillHurtIt);
    }

    /**
     * When the summoner hits a Bound Vex with an iron sword (in survival, again with the vex holding a shield, and in
     * creative), should the vex keep full health, get no push and no grudge, the sword stay unworn, and no
     * shield block sound be heard.
     *
     * <p>Method under test: {@code BoundVex#hurtServer}
     *
     * <p>Functional spec §4.8.
     */
    static void meleeDoesNothing(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = summoner(helper);
        BoundVex vex = parked(helper, VEX_SPOT, player);
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        player.setItemSlot(EquipmentSlot.MAINHAND, sword);
        float health = vex.getHealth();
        drainSounds(player);

        // Act
        vex.damageCooldownTime = 0;
        player.attack(vex);
        vex.damageCooldownTime = 0;
        vex.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        player.attack(vex);
        vex.damageCooldownTime = 0;
        player.setGameMode(GameType.CREATIVE);
        player.attack(vex);

        // Assert
        helper.assertValueEqual(vex.getHealth(), health, "full health");
        helper.assertValueEqual(vex.getDeltaMovement(), Vec3.ZERO, "no push");
        helper.assertValueEqual(sword.getDamageValue(), 0, "the sword is not worn");
        helper.assertTrue(vex.getLastHurtByMob() == null, "no grudge ");
        helper.assertFalse(drainSounds(player).contains(SoundEvents.SHIELD_BLOCK.value()), "no shield block");
        helper.succeed();
    }

    /**
     * When the summoner's arrow and the summoner's harming potion hit a Bound Vex, should both be refused and the
     * vex keep full health.
     *
     * <p>Method under test: {@code BoundVex#hurtServer}
     *
     * <p>Functional spec §4.8.
     */
    static void arrowAndHarmingDoNothing(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = summoner(helper);
        BoundVex vex = parked(helper, VEX_SPOT, player);
        ServerLevel level = helper.getLevel();
        Arrow arrow = new Arrow(level, player, new ItemStack(Items.ARROW), null);
        ThrownSplashPotion potion = new ThrownSplashPotion(
                level, player, PotionContents.createItemStack(Items.SPLASH_POTION, Potions.HARMING));
        float health = vex.getHealth();

        // Act
        vex.damageCooldownTime = 0;
        boolean shot = vex.hurtServer(level, level.damageSources().arrow(arrow, player), 4.0F);
        vex.damageCooldownTime = 0;
        boolean splashed = vex.hurtServer(level, level.damageSources().indirectMagic(potion, player), 4.0F);

        // Assert
        helper.assertFalse(shot, "the arrow is refused");
        helper.assertFalse(splashed, "the harming potion is refused");
        helper.assertValueEqual(vex.getHealth(), health, "full health");
        helper.succeed();
    }

    /**
     * When the summoner's explosion, or a primed TNT the summoner lit, goes off beside a Bound Vex, should the vex take no damage and no push; a husk's
     * explosion in the same spot hurts and pushes it (the control).
     *
     * <p>Method under test: {@code BoundVexEvents#onExplosionKnockback}
     *
     * <p>Functional spec §4.8.
     */
    static void tntNeitherHurtsNorPushes(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = summoner(helper);
        BoundVex vex = parked(helper, VEX_SPOT, player);
        Husk husk = husk(helper, PREY_SPOT);
        ServerLevel level = helper.getLevel();
        float health = vex.getHealth();

        // Act
        vex.damageCooldownTime = 0;
        level.explode(player, vex.getX() + 1.5, vex.getY(), vex.getZ(), 3.0F, Level.ExplosionInteraction.NONE);
        float ownHealth = vex.getHealth();
        Vec3 ownPush = vex.getDeltaMovement();
        vex.damageCooldownTime = 0;
        PrimedTnt tnt = new PrimedTnt(level, vex.getX() + 1.5, vex.getY(), vex.getZ(), player);
        level.explode(tnt, vex.getX() + 1.5, vex.getY(), vex.getZ(), 3.0F, Level.ExplosionInteraction.NONE);
        float tntHealth = vex.getHealth();
        Vec3 tntPush = vex.getDeltaMovement();
        vex.damageCooldownTime = 0;
        level.explode(husk, vex.getX() + 1.5, vex.getY(), vex.getZ(), 3.0F, Level.ExplosionInteraction.NONE);

        // Assert
        helper.assertValueEqual(ownHealth, health, "no damage from the summoner's blast");
        helper.assertValueEqual(ownPush, Vec3.ZERO, "no push from the summoner's blast");
        helper.assertValueEqual(tntHealth, health, "no damage from the summoner's primed TNT");
        helper.assertValueEqual(tntPush, Vec3.ZERO, "no push from the summoner's primed TNT");
        helper.assertTrue(vex.getHealth() < health, "control: a husk's blast hurts");
        helper.assertFalse(vex.getDeltaMovement().equals(Vec3.ZERO), "control: a husk's blast pushes");
        helper.succeed();
    }

    /**
     * When the summoner stabs a Bound Vex with a spear, should the vex keep full health and not move (vanilla pushes
     * even when the stab did no damage); a stranger's stab moves it (the control).
     *
     * <p>Method under test: {@code BoundVex#knockback}
     *
     * <p>Functional spec §4.8.
     */
    static void spearDoesNotPush(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = summoner(helper);
        ServerPlayer stranger = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        BoundVex vex = parked(helper, VEX_SPOT, player);
        player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SPEAR));
        stranger.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SPEAR));
        float health = vex.getHealth();

        // Act
        vex.damageCooldownTime = 0;
        player.stabAttack(EquipmentSlot.MAINHAND, vex, 4.0F, true, true, false);
        float ownHealth = vex.getHealth();
        Vec3 ownPush = vex.getDeltaMovement();
        vex.damageCooldownTime = 0;
        stranger.stabAttack(EquipmentSlot.MAINHAND, vex, 4.0F, true, true, false);

        // Assert
        helper.assertValueEqual(ownHealth, health, "full health");
        helper.assertValueEqual(ownPush, Vec3.ZERO, "no push from the summoner's stab");
        helper.assertFalse(vex.getDeltaMovement().equals(Vec3.ZERO), "control: a stranger's stab pushes");
        helper.succeed();
    }

    /**
     * When poison comes from the summoner (named directly, by a lingering cloud it owns, or by a splash potion it
     * threw), should a Bound Vex refuse it; regeneration from the summoner, and poison from a husk or with no source,
     * are accepted.
     *
     * <p>Method under test: {@code BoundVex#addEffect}
     *
     * <p>Functional spec §4.8.
     */
    static void lastingEffectsAreRefused(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = summoner(helper);
        BoundVex vex = parked(helper, VEX_SPOT, player);
        Husk husk = husk(helper, PREY_SPOT);
        ServerLevel level = helper.getLevel();
        AreaEffectCloud cloud = new AreaEffectCloud(level, vex.getX(), vex.getY(), vex.getZ());
        cloud.setOwner(player);
        ThrownSplashPotion potion = new ThrownSplashPotion(
                level, player, PotionContents.createItemStack(Items.SPLASH_POTION, Potions.POISON));
        MobEffectInstance poison = new MobEffectInstance(MobEffects.POISON, 200);

        // Act
        boolean direct = vex.addEffect(poison, player);
        boolean throughCloud = vex.addEffect(new MobEffectInstance(poison), cloud);
        boolean throughPotion = vex.addEffect(new MobEffectInstance(poison), potion);
        boolean poisoned = vex.hasEffect(MobEffects.POISON);
        boolean regeneration = vex.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200), player);
        boolean fromHusk = vex.addEffect(new MobEffectInstance(poison), husk);
        vex.removeAllEffects();
        boolean fromNobody = vex.addEffect(new MobEffectInstance(poison), null);

        // Assert
        helper.assertFalse(direct, "poison named to the player is refused");
        helper.assertFalse(throughCloud, "poison from the player's cloud is refused");
        helper.assertFalse(throughPotion, "poison from the player's potion is refused");
        helper.assertFalse(poisoned, "no poison took hold");
        helper.assertTrue(regeneration, "regeneration from the player is accepted");
        helper.assertTrue(fromHusk, "poison from a husk is accepted");
        helper.assertTrue(fromNobody, "poison from nobody is accepted");
        helper.succeed();
    }

    /**
     * When another player on the summoner's team hits a Bound Vex, should the hit be refused.
     *
     * <p>Method under test: {@code BoundVex#hurtServer}
     *
     * <p>Puts players on a team, so it runs in the {@code team_mutation} batch, synchronously.
     *
     * <p>Functional spec §4.8.
     */
    static void aTeammatesHitDoesNothing(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = summoner(helper);
        ServerPlayer mate = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        BoundVex vex = parked(helper, VEX_SPOT, player);
        ServerLevel level = helper.getLevel();
        Scoreboard scoreboard = level.getScoreboard();

        withTeam(scoreboard, "spellcraft_friendly_hit", team -> {
            scoreboard.addPlayerToTeam(player.getScoreboardName(), team);
            scoreboard.addPlayerToTeam(mate.getScoreboardName(), team);

            // Act
            vex.damageCooldownTime = 0;
            boolean hurt = vex.hurtServer(level, level.damageSources().playerAttack(mate), 4.0F);

            // Assert
            helper.assertFalse(hurt, "a teammate's hit is refused");
        });
        helper.assertValueEqual(vex.getHealth(), vex.getMaxHealth(), "full health");
        helper.succeed();
    }

    /**
     * When a stranger (a player on no team of the summoner) and a husk hit a Bound Vex, should both hits land.
     *
     * <p>Method under test: {@code BoundVex#hurtServer}
     *
     * <p>Functional spec §4.8.
     */
    static void othersStillHurtIt(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = summoner(helper);
        ServerPlayer stranger = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        BoundVex vex = parked(helper, VEX_SPOT, player);
        Husk husk = husk(helper, PREY_SPOT);
        ServerLevel level = helper.getLevel();
        float health = vex.getHealth();

        // Act
        vex.damageCooldownTime = 0;
        boolean byStranger = vex.hurtServer(level, level.damageSources().playerAttack(stranger), 1.0F);
        float afterStranger = vex.getHealth();
        vex.damageCooldownTime = 0;
        boolean byHusk = vex.hurtServer(level, level.damageSources().mobAttack(husk), 1.0F);

        // Assert
        helper.assertTrue(byStranger, "the stranger's hit lands");
        helper.assertTrue(afterStranger < health, "and lowers health");
        helper.assertTrue(byHusk, "the husk's hit lands");
        helper.assertTrue(vex.getHealth() < afterStranger, "and lowers health again");
        helper.succeed();
    }
}
