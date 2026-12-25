package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.morph.ShellTargets;
import io.github.willrieske.spellcraft.morph.Shells;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Hits on a shell pass to its rider; the rider itself cannot be hit (Morph spec §6.15, §14 Health and damage). The
 * shells here come from {@code MorphTestSupport.shell}, which sets the no-AI and no-gravity flags that a production
 * shell does not have, so nothing in these tests sees what a shell's own AI does with a hit.
 */
final class ShellDamageGameTests {
    private ShellDamageGameTests() {}

    /** Registers every test of this class; {@code SpellcraftGameTests} calls it once. */
    static void registerAll() {
        add(
                "a_hit_on_the_shell_hurts_the_rider_not_the_shell",
                ShellDamageGameTests::aHitOnTheShellHurtsTheRiderNotTheShell);
        add("the_riders_armor_takes_the_hit", ShellDamageGameTests::theRidersArmorTakesTheHit);
        add(
                "a_hit_the_rider_refuses_does_not_touch_the_shell",
                ShellDamageGameTests::aHitTheRiderRefusesDoesNotTouchTheShell);
        add("the_shells_own_immunity_comes_first", ShellDamageGameTests::theShellsOwnImmunityComesFirst);
        add("a_hit_aimed_at_the_rider_is_refused", ShellDamageGameTests::aHitAimedAtTheRiderIsRefused);
        add("kill_on_the_rider_kills_it", ShellDamageGameTests::killOnTheRiderKillsIt);
        add("a_starving_rider_is_hurt", ShellDamageGameTests::aStarvingRiderIsHurt);
        add("a_poisoned_rider_is_hurt", ShellDamageGameTests::aPoisonedRiderIsHurt);
        add("a_withered_rider_is_hurt", ShellDamageGameTests::aWitheredRiderIsHurt);
        add("a_rider_refuses_its_own_freeze_hit", ShellDamageGameTests::aRiderRefusesItsOwnFreezeHit);
        add("leather_keeps_the_cold_from_a_rider", ShellDamageGameTests::leatherKeepsTheColdFromARider);
        add(
                "the_riders_own_drowning_and_suffocation_are_refused",
                ShellDamageGameTests::theRidersOwnDrowningAndSuffocationAreRefused);
        add("effect_damage_with_an_attacker_is_refused", ShellDamageGameTests::effectDamageWithAnAttackerIsRefused);
        add("kill_on_the_shell_kills_the_rider", ShellDamageGameTests::killOnTheShellKillsTheRider);
        add(
                "a_totem_in_the_main_hand_saves_the_rider",
                helper -> aTotemSavesTheRider(helper, InteractionHand.MAIN_HAND));
        add("a_totem_in_the_off_hand_saves_the_rider", helper -> aTotemSavesTheRider(helper, InteractionHand.OFF_HAND));
        add("a_mob_targets_the_shell_never_the_rider", ShellDamageGameTests::aMobTargetsTheShellNeverTheRider);
        add("a_second_hit_in_the_window_still_counts", ShellDamageGameTests::aSecondHitInTheWindowStillCounts);
        add("a_refused_hit_drops_the_attackers_target", ShellDamageGameTests::aRefusedHitDropsTheAttackersTarget);
        add(
                "a_smaller_second_hit_in_the_window_is_refused",
                ShellDamageGameTests::aSmallerSecondHitInTheWindowIsRefused);
        add(
                "one_explosion_on_shell_and_rider_costs_the_rider_once",
                ShellDamageGameTests::oneExplosionCostsTheRiderOnce);
        add(
                "a_hit_on_another_rider_inside_a_passed_hit_is_refused",
                ShellDamageGameTests::aHitOnAnotherRiderInsideAPassedHitIsRefused);
        add("thorns_reaches_a_morphed_attacker", ShellDamageGameTests::thornsReachesAMorphedAttacker);
    }

    /** Registers {@code body} as the padded test {@code shell_damage_<name>}, in the shared batch. */
    private static void add(String name, Consumer<GameTestHelper> body) {
        FangGameTests.addPadded(SHARED, "shell_damage_" + name, body);
    }

    /**
     * When a shell takes four points of generic damage, its rider should lose four health from that same damage
     * source, and the shell should keep its health but flinch.
     *
     * <p>Method under test: {@link Shells#onShellHurt}
     *
     * <p>Morph spec §6.15.
     */
    static void aHitOnTheShellHurtsTheRiderNotTheShell(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        float shellHealth = shell.getHealth();
        DamageSource source = helper.getLevel().damageSources().generic();

        // Act
        boolean hurt = shell.hurtServer(helper.getLevel(), source, 4.0F);

        // Assert
        helper.assertTrue(hurt, "the hit on the shell counts as a hit");
        helper.assertValueEqual(rider.getHealth(), 16.0F, "the rider's health");
        helper.assertTrue(source.equals(rider.getLastDamageSource()), "the rider was hurt by the same damage source");
        helper.assertValueEqual(shell.getHealth(), shellHealth, "the shell's health");
        helper.assertTrue(shell.hurtTime > 0, "the shell flinches");
        helper.succeed();
    }

    /**
     * When a shell is hit by another player for eight and its rider wears an iron chestplate, the rider should lose
     * less than eight health and the chestplate should be worn by the hit: the player's own armor protects and wears.
     * The mock rider's equipment attributes only update in {@code aiStep}, which nothing runs for it, so the iron
     * chestplate's armor points (6) are set on the attribute directly; the worn chestplate is still the real item.
     *
     * <p>Method under test: {@link Shells#onShellHurt}
     *
     * <p>Morph spec §6.15, §8.2.
     */
    static void theRidersArmorTakesTheHit(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        ItemStack chestplate = new ItemStack(Items.IRON_CHESTPLATE);
        rider.setItemSlot(EquipmentSlot.CHEST, chestplate);
        ServerPlayer attacker = MockPlayers.inLevel(helper, GameType.SURVIVAL);

        rider.getAttribute(Attributes.ARMOR).setBaseValue(6.0);

        // Act
        shell.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(attacker), 8.0F);

        // Assert
        helper.assertTrue(
                rider.getHealth() < 20.0F && rider.getHealth() > 12.0F,
                "armor took part of the hit, health is " + rider.getHealth());
        helper.assertTrue(
                rider.getItemBySlot(EquipmentSlot.CHEST).getDamageValue() > 0, "the chestplate was worn by the hit");
        helper.succeed();
    }

    /**
     * When the rider cannot be hurt (a creative player), a hit on its shell should not count, and the shell should
     * neither lose health nor flinch: a shell can be hurt exactly when its rider can.
     *
     * <p>Method under test: {@link Shells#onShellHurt}
     *
     * <p>Morph spec §6.11.
     */
    static void aHitTheRiderRefusesDoesNotTouchTheShell(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MockPlayers.inLevel(helper, GameType.CREATIVE);
        MorphTestSupport.mount(helper, rider, shell);
        float shellHealth = shell.getHealth();

        // Act
        boolean hurt = shell.hurtServer(
                helper.getLevel(), helper.getLevel().damageSources().generic(), 4.0F);

        // Assert
        helper.assertFalse(hurt, "the hit does not count");
        helper.assertValueEqual(shell.getHealth(), shellHealth, "the shell's health");
        helper.assertValueEqual(shell.hurtTime, 0, "the shell's flinch timer");
        helper.succeed();
    }

    /**
     * When a blaze shell is set on fire, its rider should not be hurt: the kind's own immunity is asked before the hit
     * is passed on. A control hit that is not fire first proves the handler is live, so the test cannot pass by the
     * handler doing nothing.
     *
     * <p>Method under test: {@link Shells#onShellHurt}
     *
     * <p>Morph spec §14 (Health and damage: "a blaze shell is fire proof").
     */
    static void theShellsOwnImmunityComesFirst(GameTestHelper helper) {
        // Arrange
        Blaze shell = MorphTestSupport.shell(helper, EntityTypes.BLAZE);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        shell.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 2.0F);
        helper.assertValueEqual(rider.getHealth(), 18.0F, "control: a hit that is not fire reaches the rider");

        // Act
        boolean hurt = shell.hurtServer(
                helper.getLevel(), helper.getLevel().damageSources().onFire(), 4.0F);

        // Assert
        helper.assertFalse(hurt, "fire does not hurt a blaze");
        helper.assertValueEqual(rider.getHealth(), 18.0F, "the rider's health is still the control hit's");
        helper.succeed();
    }

    /**
     * When damage is aimed at the rider itself and not passed from its shell, the hit should be refused, and the same
     * hit on a player in no shell should land. (Generic damage: {@code magic} reaches a rider since Task 8, Morph spec
     * §6.19.)
     *
     * <p>Method under test: {@link Shells#onRiderHurt}
     *
     * <p>Morph spec §6.15. This pins the §14 rule as written; spec §6.7 expects starvation to hurt (row 21), so a
     * decision of Will's may turn this test around.
     */
    static void aHitAimedAtTheRiderIsRefused(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        ServerPlayer walker = MorphTestSupport.player(helper);
        GameTestSupport.whenDone(helper, walker::discard);

        // Act
        boolean hurt = rider.hurtServer(
                helper.getLevel(), helper.getLevel().damageSources().generic(), 5.0F);
        boolean walkerHurt = walker.hurtServer(
                helper.getLevel(), helper.getLevel().damageSources().generic(), 5.0F);

        // Assert
        helper.assertFalse(hurt, "the rider cannot be hit directly");
        helper.assertValueEqual(rider.getHealth(), 20.0F, "the rider's health");
        helper.assertTrue(walkerHurt, "control: the same hit lands on a player in no shell");
        helper.assertValueEqual(walker.getHealth(), 15.0F, "the walker's health");
        helper.succeed();
    }

    /**
     * When {@code /kill} hits the rider itself, the rider should die: damage that bypasses invulnerability is never
     * refused.
     *
     * <p>Method under test: {@link Shells#onRiderHurt}
     *
     * <p>Morph spec §7.5, §14 (Health and damage).
     */
    static void killOnTheRiderKillsIt(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);

        // Act
        rider.kill(helper.getLevel());

        // Assert
        helper.assertTrue(rider.isDeadOrDying(), "the rider died");
        helper.succeed();
    }

    /**
     * When the rider starves (a starve hit, as {@code FoodData.tick} deals it), the rider should lose the health: the
     * type is in the {@code spellcraft:reaches_a_rider} tag and the hit has no attacker.
     *
     * <p>Method under test: {@link Shells#onRiderHurt}
     *
     * <p>Morph spec §6.15, §14 (Health and damage).
     */
    static void aStarvingRiderIsHurt(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);

        // Act
        boolean hurt = rider.hurtServer(
                helper.getLevel(), helper.getLevel().damageSources().starve(), 1.0F);

        // Assert
        helper.assertTrue(hurt, "the starve hit landed");
        helper.assertValueEqual(rider.getHealth(), 19.0F, "the rider's health");
        helper.succeed();
    }

    /**
     * When the poison effect ticks on the rider, the rider should lose the health: poison deals its own damage type
     * with no attacker, and the type is in the {@code spellcraft:reaches_a_rider} tag.
     *
     * <p>Method under test: {@link Shells#onRiderHurt}
     *
     * <p>Morph spec §6.15, §14 (Health and damage).
     */
    static void aPoisonedRiderIsHurt(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);

        // Act
        MobEffects.POISON.value().applyEffectTick(helper.getLevel(), rider, 0);

        // Assert
        helper.assertValueEqual(rider.getHealth(), 19.0F, "the rider's health");
        helper.succeed();
    }

    /**
     * When the wither effect ticks on the rider, the rider should lose the health.
     *
     * <p>Method under test: {@link Shells#onRiderHurt}
     *
     * <p>Morph spec §6.15, §14 (Health and damage).
     */
    static void aWitheredRiderIsHurt(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);

        // Act
        MobEffects.WITHER.value().applyEffectTick(helper.getLevel(), rider, 0);

        // Assert
        helper.assertValueEqual(rider.getHealth(), 19.0F, "the rider's health");
        helper.succeed();
    }

    /**
     * When freezing damage hits the rider itself while it has the Freezing effect, should be refused: the shell shares
     * the effect and stands in the same snow, and passes its own hit on, so the rider would otherwise be hurt twice.
     *
     * <p>Method under test: {@link Shells#onRiderHurt}
     *
     * <p>Morph spec §6.15, §14 (Health and damage).
     */
    static void aRiderRefusesItsOwnFreezeHit(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        rider.addEffect(new MobEffectInstance(MobEffects.FREEZING, 200));

        // Act
        boolean hurt = rider.hurtServer(
                helper.getLevel(), helper.getLevel().damageSources().freeze(), 1.5F);

        // Assert
        helper.assertFalse(hurt, "the freezing hit is refused");
        helper.assertValueEqual(rider.getHealth(), 20.0F, "the rider's health");
        helper.succeed();
    }

    /**
     * When freezing damage hits a shell, should hurt the rider, and should hurt nobody while the rider wears leather
     * boots, which keep any player from freezing.
     *
     * <p>Method under test: {@link Shells#onShellHurt}
     *
     * <p>Morph spec §6.15, §14 (Health and damage).
     */
    static void leatherKeepsTheColdFromARider(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        DamageSource freeze = helper.getLevel().damageSources().freeze();

        // Act
        rider.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.LEATHER_BOOTS));
        boolean hurtInLeather = shell.hurtServer(helper.getLevel(), freeze, 1.0F);
        float healthInLeather = rider.getHealth();
        rider.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
        shell.hurtServer(helper.getLevel(), freeze, 1.0F);

        // Assert
        helper.assertFalse(hurtInLeather, "the hit is refused in leather boots");
        helper.assertValueEqual(healthInLeather, 20.0F, "the rider's health in leather boots");
        helper.assertValueEqual(rider.getHealth(), 19.0F, "the rider's health without them");
        helper.succeed();
    }

    /**
     * When the rider's own drowning or wall damage hits it, both should be refused: its small box would otherwise
     * suffocate in any block its shell stands in, and its breath is the player's, not the shell's.
     *
     * <p>Method under test: {@link Shells#onRiderHurt}
     *
     * <p>Morph spec §6.15, §6.18.
     */
    static void theRidersOwnDrowningAndSuffocationAreRefused(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);

        // Act
        boolean drowned = rider.hurtServer(
                helper.getLevel(), helper.getLevel().damageSources().drown(), 2.0F);
        boolean suffocated = rider.hurtServer(
                helper.getLevel(), helper.getLevel().damageSources().inWall(), 1.0F);

        // Assert
        helper.assertFalse(drowned, "drowning is refused");
        helper.assertFalse(suffocated, "suffocation is refused");
        helper.assertValueEqual(rider.getHealth(), 20.0F, "the rider's health");
        helper.succeed();
    }

    /**
     * When damage of a tagged type has an attacker (a wither hit with a causing and direct entity, as a harming
     * effect from a mob would), the rider should refuse it: such a hit also reaches the shell, which passes it on, so
     * letting it through directly would hit the rider twice.
     *
     * <p>Method under test: {@link Shells#onRiderHurt}
     *
     * <p>Morph spec §6.15, §14 (Health and damage).
     */
    static void effectDamageWithAnAttackerIsRefused(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        Zombie attacker = MorphTestSupport.plain(helper, EntityTypes.ZOMBIE);
        Holder<DamageType> wither = helper.getLevel()
                .registryAccess()
                .lookupOrThrow(Registries.DAMAGE_TYPE)
                .getOrThrow(DamageTypes.WITHER);

        // Act
        boolean causedHurt = rider.hurtServer(helper.getLevel(), new DamageSource(wither, null, attacker), 3.0F);
        boolean directHurt = rider.hurtServer(helper.getLevel(), new DamageSource(wither, attacker, null), 3.0F);

        // Assert
        helper.assertFalse(causedHurt, "a hit with a causing entity is refused");
        helper.assertFalse(directHurt, "a hit with a direct entity is refused");
        helper.assertValueEqual(rider.getHealth(), 20.0F, "the rider's health");
        helper.succeed();
    }

    /**
     * When {@code /kill} hits the shell, the hit should pass like any other: the rider dies, and the shell itself
     * loses no health (Part 3 discards the shell of a dead rider).
     *
     * <p>Method under test: {@link Shells#onShellHurt}
     *
     * <p>Morph spec §7.5, §16 (step 1: "a shell removed by /kill").
     */
    static void killOnTheShellKillsTheRider(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        float shellHealth = shell.getHealth();

        // Act
        shell.kill(helper.getLevel());

        // Assert
        helper.assertTrue(rider.isDeadOrDying(), "the rider died");
        helper.assertValueEqual(shell.getHealth(), shellHealth, "the shell's health");
        helper.succeed();
    }

    /**
     * When a hit on the shell would kill the rider and the rider holds a totem in this hand, the rider should live with
     * the totem used up, as a player's totem works.
     *
     * <p>Method under test: {@link Shells#onShellHurt}
     *
     * <p>Morph spec §6.15.
     */
    static void aTotemSavesTheRider(GameTestHelper helper, InteractionHand hand) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        rider.setItemInHand(hand, new ItemStack(Items.TOTEM_OF_UNDYING));

        // Act
        shell.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 1000.0F);

        // Assert
        helper.assertTrue(rider.isAlive(), "the totem saved the rider");
        helper.assertValueEqual(rider.getHealth(), 1.0F, "the rider's health after the totem");
        helper.assertTrue(rider.getItemInHand(hand).isEmpty(), "the totem was used up");
        helper.succeed();
    }

    /**
     * When a goal-based mob is told to target a rider, it should refuse and keep no target; told to target the shell,
     * it should take it: the world hunts the shell as the mob it is, never the hidden player.
     *
     * <p>Method under test: {@link ShellTargets#onTarget}
     *
     * <p>Morph spec §6.11, §6.15.
     */
    static void aMobTargetsTheShellNeverTheRider(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        Husk husk = helper.spawn(EntityTypes.HUSK, MorphTestSupport.HANG.add(3.0, 0.0, 0.0));
        husk.setNoAi(true);
        husk.setNoGravity(true);
        GameTestSupport.whenDone(helper, husk::discard);
        ServerPlayer walker = MorphTestSupport.player(helper);
        GameTestSupport.whenDone(helper, walker::discard);

        // Act
        husk.setTarget(rider);
        LivingEntity afterRider = husk.getTarget();
        husk.setTarget(walker);
        LivingEntity afterWalker = husk.getTarget();
        husk.setTarget(shell);

        // Assert
        helper.assertTrue(afterRider == null, "the rider is never a target");
        helper.assertTrue(walker.equals(afterWalker), "control: a player in no shell is still a target");
        helper.assertTrue(shell.equals(husk.getTarget()), "the shell can be one");
        helper.succeed();
    }

    /**
     * When a shell is hit for two and at once for five, both hits should count, the rider should lose five health in
     * all (the second hit costs the difference, as it would for a player), and the shell should flinch: the shell opens
     * no hit window of its own, so only the rider's cooldown decides.
     *
     * <p>Method under test: {@link Shells#onShellHurt}
     *
     * <p>Morph spec §6.15.
     */
    static void aSecondHitInTheWindowStillCounts(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        DamageSource source = helper.getLevel().damageSources().generic();

        // Act: both hits land in one tick, so the rider's window (20 ticks after the first hit) is still open for the
        // second: the rule is "a larger hit costs the difference"
        boolean first = shell.hurtServer(helper.getLevel(), source, 2.0F);
        shell.hurtTime = 0; // the first hit's flinch is over, so a flinch below can only be the second hit's
        boolean second = shell.hurtServer(helper.getLevel(), source, 5.0F);

        // Assert
        helper.assertTrue(first, "the first hit counts");
        helper.assertTrue(second, "the second hit counts although the rider took it inside its window");
        helper.assertValueEqual(rider.getHealth(), 15.0F, "the rider's health: 20 - 2 - (5 - 2)");
        helper.assertTrue(shell.hurtTime > 0, "the shell flinches after the second hit");
        helper.succeed();
    }

    /**
     * When a zombie that already hunts a player is still hunting it after the player is in a shell (a target set
     * before the morph, which a canceled change of target never drops), and its hit on the rider is refused, should
     * drop its target at once: the rider cannot be a target, and the shell is left to vanilla's choice. A zombie that
     * hunts another player is left alone.
     *
     * <p>Method under test: {@link Shells#onRiderHurt}
     *
     * <p>Morph spec §6.11, §6.15.
     */
    static void aRefusedHitDropsTheAttackersTarget(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.player(helper);
        GameTestSupport.whenDone(helper, rider::discard);
        Zombie zombie = MorphTestSupport.plain(helper, EntityTypes.ZOMBIE);
        zombie.setTarget(rider);
        MorphTestSupport.mount(helper, rider, shell);
        helper.assertTrue(rider.equals(zombie.getTarget()), "setup: the zombie still hunts the rider");
        DamageSource bite = helper.getLevel().damageSources().mobAttack(zombie);

        // Act
        boolean hurt = rider.hurtServer(helper.getLevel(), bite, 3.0F);

        // Assert
        helper.assertFalse(hurt, "the hit on the rider is refused");
        helper.assertValueEqual(rider.getHealth(), 20.0F, "the rider's health");
        helper.assertTrue(zombie.getTarget() == null, "the zombie dropped its target");
        helper.succeed();
    }

    /**
     * When a shell is hit for five and then, inside the rider's invulnerability window, for two, the second hit should
     * be refused, the rider should lose only the five, and the shell should not flinch from the second hit: a hit of at
     * most the last one inside the window is dropped, as it is for a player.
     *
     * <p>Method under test: {@link Shells#onShellHurt}
     *
     * <p>Morph spec §6.15.
     */
    static void aSmallerSecondHitInTheWindowIsRefused(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        DamageSource source = helper.getLevel().damageSources().generic();
        shell.hurtServer(helper.getLevel(), source, 5.0F);
        shell.hurtTime = 0; // the first hit's flinch is over, so a flinch below can only be the second hit's

        // Act
        boolean second = shell.hurtServer(helper.getLevel(), source, 2.0F);

        // Assert
        helper.assertFalse(second, "the smaller second hit is refused");
        helper.assertValueEqual(rider.getHealth(), 15.0F, "the rider's health: 20 - 5");
        helper.assertValueEqual(shell.hurtTime, 0, "the shell does not flinch");
        helper.succeed();
    }

    /**
     * When one explosion hurts both the shell and its rider (the shell with its hit passed to the rider, and the rider
     * itself, which refuses a hit aimed at it), the rider should lose the damage once. The hit aimed at the rider is
     * the larger of the two (an explosion hurts each entity by its own distance and exposure), so only the refusal, not
     * the rider's own cooldown, keeps the difference from counting.
     *
     * <p>Method under test: {@link Shells#onShellHurt} and {@link Shells#onRiderHurt}
     *
     * <p>Morph spec §6.15.
     */
    static void oneExplosionCostsTheRiderOnce(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        DamageSource explosion = helper.getLevel().damageSources().explosion(null, null);

        // Act: what an explosion does to each entity it reaches, shell first and then rider
        boolean shellHurt = shell.hurtServer(helper.getLevel(), explosion, 4.0F);
        boolean riderHurt = rider.hurtServer(helper.getLevel(), explosion, 6.0F);

        // Assert
        helper.assertTrue(shellHurt, "the hit on the shell counts");
        helper.assertFalse(riderHurt, "the hit aimed at the rider is refused");
        helper.assertValueEqual(rider.getHealth(), 16.0F, "the rider's health: 20 - 4, once");
        helper.succeed();
    }

    /**
     * When another rider is hit directly while a passed hit is being given to its rider (a listener of the first
     * rider's damage event hurts it), the other rider's hit should be refused: the exemption of a passed hit names
     * the one rider it is for.
     *
     * <p>Method under test: {@link Shells#onRiderHurt}
     *
     * <p>Morph spec §6.15.
     */
    static void aHitOnAnotherRiderInsideAPassedHitIsRefused(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        Wolf otherShell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer other = MorphTestSupport.rider(helper, otherShell);
        DamageSource source = helper.getLevel().damageSources().generic();
        Consumer<LivingIncomingDamageEvent> hurtTheOther = event -> {
            if (rider.equals(event.getEntity())) {
                other.hurtServer(helper.getLevel(), source, 3.0F);
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, LivingIncomingDamageEvent.class, hurtTheOther);
        GameTestSupport.whenDone(helper, () -> NeoForge.EVENT_BUS.unregister(hurtTheOther));

        // Act
        shell.hurtServer(helper.getLevel(), source, 4.0F);

        // Assert
        helper.assertValueEqual(rider.getHealth(), 16.0F, "setup: the first rider took its hit");
        helper.assertValueEqual(other.getHealth(), 20.0F, "the other rider took no hit");
        helper.succeed();
    }

    /**
     * When thorns damage from a zombie that wears the Thorns is aimed at a rider, should the rider lose the whole
     * amount once and its shell stay unhurt: thorns damage is aimed at the attacker and never also hits the shell.
     *
     * <p>Method under test: {@link Shells#onRiderHurt}
     *
     * <p>Morph Part 4 spec D7.
     */
    static void thornsReachesAMorphedAttacker(GameTestHelper helper) {
        // Arrange
        Wolf shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        Zombie wearer = MorphTestSupport.plain(helper, EntityTypes.ZOMBIE);
        float shellHealth = shell.getHealth();

        // Act
        boolean hurt = rider.hurtServer(
                helper.getLevel(), helper.getLevel().damageSources().thorns(wearer), 3.0F);

        // Assert
        helper.assertTrue(hurt, "the rider takes the thorns");
        helper.assertValueEqual(rider.getHealth(), 17.0F, "the rider's health");
        helper.assertValueEqual(shell.getHealth(), shellHealth, "the shell's health");
        helper.succeed();
    }
}
