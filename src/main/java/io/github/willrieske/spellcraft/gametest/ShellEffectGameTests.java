package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.effect.ModEffects;
import io.github.willrieske.spellcraft.morph.MorphEntry;
import io.github.willrieske.spellcraft.morph.Morphing;
import io.github.willrieske.spellcraft.morph.ShellEffects;
import io.github.willrieske.spellcraft.spell.Spells;
import io.github.willrieske.spellcraft.spell.rules.GhostrailDuration;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.projectile.EvokerFangs;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import org.jspecify.annotations.Nullable;

/**
 * Potion effects between a shell and its rider, both ways (Morph spec §6.19, Morph Part 3 spec D9). Tests that need
 * the rider's real health use {@code MorphTestSupport.morphed}; the others a {@code MorphTestSupport.shell} with a
 * {@code rider}. A morphed player's morph ends without Morphation, so no test clears all effects.
 */
final class ShellEffectGameTests {
    private ShellEffectGameTests() {}

    /** Registers every test of this class; {@code SpellcraftGameTests} calls it once. */
    static void registerAll() {
        add("speed_reaches_the_shell_and_leaves_it_in_a_wolf", h -> speedReachesTheShell(h, EntityTypes.WOLF));
        add("speed_reaches_the_shell_and_leaves_it_in_a_wither", h -> speedReachesTheShell(h, EntityTypes.WITHER));
        add(
                "an_effect_given_to_the_shell_goes_to_the_rider",
                ShellEffectGameTests::anEffectGivenToTheShellGoesToTheRider);
        add("an_undead_shell_refuses_poison", ShellEffectGameTests::anUndeadShellRefusesPoison);
        add("a_splash_lands_once", ShellEffectGameTests::aSplashLandsOnce);
        add("a_thrown_splash_lands_once", ShellEffectGameTests::aThrownSplashLandsOnce);
        add("ownerless_fangs_land_once", ShellEffectGameTests::ownerlessFangsLandOnce);
        add("a_lingering_cloud_lands_once", ShellEffectGameTests::aLingeringCloudLandsOnce);
        add("a_wither_shell_takes_no_effect", ShellEffectGameTests::aWitherShellTakesNoEffect);
        add("a_shulker_shell_refuses_levitation", ShellEffectGameTests::aShulkerShellRefusesLevitation);
        add("becoming_a_shulker_ends_levitation", ShellEffectGameTests::becomingAShulkerEndsLevitation);
        add("a_forced_levitation_leaves_a_shulker_shell", ShellEffectGameTests::aForcedLevitationLeavesAShulkerShell);
        add("a_stronger_effect_replaces_the_copy", ShellEffectGameTests::aStrongerEffectReplacesTheCopy);
        add("an_undead_shell_turns_potions_round", ShellEffectGameTests::anUndeadShellTurnsPotionsRound);
        add("drinking_healing_in_a_wolf", h -> drinking(h, EntityTypes.WOLF, Potions.HEALING, 14.0F));
        add("drinking_harming_in_a_wolf", h -> drinking(h, EntityTypes.WOLF, Potions.HARMING, 4.0F));
        add("drinking_healing_in_a_zombie", h -> drinking(h, EntityTypes.ZOMBIE, Potions.HEALING, 4.0F));
        add("drinking_harming_in_a_zombie", h -> drinking(h, EntityTypes.ZOMBIE, Potions.HARMING, 14.0F));
        add("an_allay_heals_nobody", ShellEffectGameTests::anAllayHealsNobody);
        add("freezing_hurts_once_and_slows", ShellEffectGameTests::freezingHurtsOnceAndSlows);
        add("the_kill_order", ShellEffectGameTests::theKillOrder);
        add("ghostrail_protects_a_morphed_player", ShellEffectGameTests::ghostrailProtectsAMorphedPlayer);
    }

    /** Registers {@code body} as the padded test {@code shell_effects_<name>}, in the shared batch. */
    private static void add(String name, Consumer<GameTestHelper> body) {
        FangGameTests.addPadded(SHARED, "shell_effects_" + name, body);
    }

    /** The entry of a mob of {@code type}, made from a throwaway mob. */
    private static MorphEntry entry(GameTestHelper helper, EntityType<? extends Mob> type) {
        Mob mob = MorphTestSupport.plain(helper, type);
        MorphEntry entry = MorphEntry.of(mob);
        mob.discard();
        return entry;
    }

    /** A player fully turned into a {@code type}, with the kind's real health; the shell hangs in the air. */
    private static Mob morphedInto(GameTestHelper helper, ServerPlayer player, EntityType<? extends Mob> type) {
        Mob shell = MorphTestSupport.morphed(helper, player, entry(helper, type));
        shell.setNoGravity(true);
        return shell;
    }

    /**
     * A splash of {@code effect} (an instant one) on everything in reach, at full strength, as the potion loop does it.
     */
    private static void splash(GameTestHelper helper, Holder<MobEffect> effect, int amplifier, LivingEntity... hit) {
        for (LivingEntity entity : hit) {
            if (entity.isAffectedByPotions()) {
                effect.value().applyInstantaneousEffect(helper.getLevel(), null, null, entity, amplifier, 1.0);
            }
        }
    }

    /**
     * A real splash potion of {@code potion} bursting at {@code at}: the potion's own loop over everything near it,
     * with the potion itself as the damage source's direct entity (and {@code thrower} as its owner, if there is one).
     */
    private static void thrownSplash(
            GameTestHelper helper, Holder<Potion> potion, @Nullable LivingEntity thrower, Mob at) {
        ItemStack stack = PotionContents.createItemStack(Items.SPLASH_POTION, potion);
        ThrownSplashPotion thrown = thrower == null
                ? new ThrownSplashPotion(helper.getLevel(), at.getX(), at.getY(), at.getZ(), stack)
                : new ThrownSplashPotion(helper.getLevel(), thrower, stack);
        thrown.setPos(at.position());
        thrown.onHitAsPotion(
                helper.getLevel(), stack, new BlockHitResult(at.position(), Direction.UP, at.blockPosition(), false));
    }

    /**
     * When the rider gets speed, should the shell's movement speed rise within two ticks, the shell's copy be
     * infinite and invisible, and when the rider's speed is taken away the shell's movement speed be what it was.
     *
     * <p>Method under test: {@link ShellEffects#onRiderTick}
     *
     * <p>Morph Part 3 spec D9.
     */
    static void speedReachesTheShell(GameTestHelper helper, EntityType<? extends Mob> type) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, type);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        double base = shell.getAttributeValue(Attributes.MOVEMENT_SPEED);

        // Act
        rider.addEffect(new MobEffectInstance(MobEffects.SPEED, 2000, 1));

        // Assert
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(shell.getAttributeValue(Attributes.MOVEMENT_SPEED) > base, "the shell is faster");
                    MobEffectInstance copy = shell.getEffect(MobEffects.SPEED);
                    helper.assertTrue(copy != null, "the shell has a copy");
                    helper.assertTrue(copy.isInfiniteDuration(), "the copy is infinite");
                    helper.assertFalse(copy.isVisible(), "the copy shows no particles");
                    helper.assertValueEqual(copy.getAmplifier(), 1, "the copy's amplifier");
                    rider.removeEffect(MobEffects.SPEED);
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(shell.getEffect(MobEffects.SPEED) == null, "the copy is gone");
                    helper.assertValueEqual(
                            shell.getAttributeValue(Attributes.MOVEMENT_SPEED), base, "the shell's speed is back");
                })
                .thenSucceed();
    }

    /**
     * When an effect is given to a shell, should the rider have it and the shell not.
     *
     * <p>Method under test: {@link ShellEffects#onApplicable}
     *
     * <p>Morph spec §6.19.
     */
    static void anEffectGivenToTheShellGoesToTheRider(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);

        // Act
        shell.addEffect(new MobEffectInstance(MobEffects.POISON, 200));

        // Assert
        helper.assertTrue(rider.hasEffect(MobEffects.POISON), "the rider has it");
        helper.assertFalse(shell.hasEffect(MobEffects.POISON), "the shell does not");
        helper.succeed();
    }

    /**
     * When poison is given to a zombie shell (undead, immune to it), should neither the shell nor its rider get it.
     *
     * <p>Method under test: {@link ShellEffects#onApplicable}
     *
     * <p>Morph spec §6.19.
     */
    static void anUndeadShellRefusesPoison(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.ZOMBIE);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);

        // Act
        shell.addEffect(new MobEffectInstance(MobEffects.POISON, 200));
        rider.addEffect(new MobEffectInstance(MobEffects.POISON, 200));

        // Assert
        helper.assertFalse(rider.hasEffect(MobEffects.POISON), "the rider refuses it");
        helper.assertFalse(shell.hasEffect(MobEffects.POISON), "the shell refuses it");
        helper.succeed();
    }

    /**
     * When a splash reaches both a cow shell and its rider (healing II on a rider at 1 of 10, then harming I on a rider
     * at 10 of 10), should it land once: 9, then 4. Two doses would give 10, then death.
     *
     * <p>Method under test: {@link ShellEffects#onHeal}, and the potion answers of {@code ShellPotionsMixin}
     *
     * <p>Morph spec §6.19.
     */
    static void aSplashLandsOnce(GameTestHelper helper) {
        // Arrange
        ServerPlayer rider = MorphTestSupport.morpher(helper);
        Mob shell = morphedInto(helper, rider, EntityTypes.COW);
        helper.assertValueEqual(rider.getMaxHealth(), 10.0F, "setup: the rider has the cow's health");
        rider.setHealth(1.0F);

        // Act
        splash(helper, MobEffects.INSTANT_HEALTH, 1, rider, shell);

        // Assert
        helper.assertValueEqual(rider.getHealth(), 9.0F, "healing II lands once");

        // Arrange
        rider.setHealth(10.0F);

        // Act
        splash(helper, MobEffects.INSTANT_DAMAGE, 0, rider, shell);

        // Assert
        helper.assertValueEqual(rider.getHealth(), 4.0F, "harming I lands once");
        helper.succeed();
    }

    /**
     * When a real splash potion (with the potion as the damage source's direct entity, which a real splash always has,
     * thrown by a witch and also with no thrower) bursts on a cow shell and its rider (healing II on a rider at
     * 1 of 10, then harming I on a rider at 10 of 10), should land once on the rider: 9, then 4.
     *
     * <p>Method under test: {@code Shells.onShellHurt}, {@code Shells.onRiderHurt}, {@link ShellEffects#onHeal}
     *
     * <p>Morph spec §6.19.
     */
    static void aThrownSplashLandsOnce(GameTestHelper helper) {
        // Arrange
        ServerPlayer rider = MorphTestSupport.morpher(helper);
        Mob shell = morphedInto(helper, rider, EntityTypes.COW);
        Witch thrower = MorphTestSupport.plain(helper, EntityTypes.WITCH);
        helper.assertValueEqual(rider.getMaxHealth(), 10.0F, "setup: the rider has the cow's health");
        rider.setHealth(1.0F);

        // Act
        thrownSplash(helper, Potions.STRONG_HEALING, null, shell);

        // Assert
        helper.assertValueEqual(rider.getHealth(), 9.0F, "healing II lands once");

        // Arrange
        rider.setHealth(10.0F);

        // Act
        thrownSplash(helper, Potions.HARMING, null, shell);

        // Assert
        helper.assertValueEqual(rider.getHealth(), 4.0F, "harming I from a dispenser lands once");

        // Arrange
        rider.setHealth(10.0F);
        rider.damageCooldownTime = 0; // the last hit's cooldown would drop a second hit of the same size
        shell.damageCooldownTime = 0;

        // Act
        thrownSplash(helper, Potions.HARMING, thrower, shell);

        // Assert
        helper.assertValueEqual(rider.getHealth(), 4.0F, "harming I from a witch lands once");
        helper.succeed();
    }

    /**
     * When evoker fangs with no owner bite a cow shell and its rider (they deal plain {@code magic} damage to each,
     * with no entity in the source), should the rider lose the 6 once, not twice.
     *
     * <p>Method under test: {@code Shells.onShellHurt}, {@code Shells.onRiderHurt}
     *
     * <p>Morph spec §6.15, §6.19.
     */
    static void ownerlessFangsLandOnce(GameTestHelper helper) {
        // Arrange
        ServerPlayer rider = MorphTestSupport.morpher(helper);
        Mob shell = morphedInto(helper, rider, EntityTypes.COW);
        helper.assertValueEqual(rider.getMaxHealth(), 10.0F, "setup: the rider has the cow's health");
        EvokerFangs fangs = new EvokerFangs(helper.getLevel(), shell.getX(), shell.getY(), shell.getZ(), 0.0F, 0, null);
        GameTestSupport.whenDone(helper, fangs::discard);

        // Act
        helper.getLevel().addFreshEntity(fangs);

        // Assert
        helper.startSequence()
                .thenIdle(12)
                .thenExecute(
                        () -> helper.assertValueEqual(rider.getHealth(), 4.0F, "the bite landed once on the rider"))
                .thenSucceed();
    }

    /**
     * When a lingering cloud of poison hangs over a shell and its rider, should the rider get the poison once and the
     * shell none.
     *
     * <p>Method under test: {@link ShellEffects#onApplicable}, and the potion answers of {@code ShellPotionsMixin}
     *
     * <p>Morph spec §6.19.
     */
    static void aLingeringCloudLandsOnce(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        AtomicInteger added = new AtomicInteger();
        Consumer<MobEffectEvent.Added> count = event -> {
            if (event.getEntity().equals(rider) && event.getEffectInstance().is(MobEffects.POISON)) {
                added.incrementAndGet();
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, MobEffectEvent.Added.class, count);
        GameTestSupport.whenDone(helper, () -> NeoForge.EVENT_BUS.unregister(count));
        AreaEffectCloud cloud = new AreaEffectCloud(helper.getLevel(), shell.getX(), shell.getY(), shell.getZ());
        cloud.setRadius(3.0F);
        cloud.setWaitTime(0);
        cloud.setDuration(100);
        cloud.setPotionContents(new PotionContents(Potions.POISON));
        GameTestSupport.whenDone(helper, cloud::discard);

        // Act
        helper.getLevel().addFreshEntity(cloud);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(12, () -> {
                    helper.assertTrue(rider.hasEffect(MobEffects.POISON), "the rider has the poison");
                    helper.assertFalse(shell.hasEffect(MobEffects.POISON), "the shell does not");
                    helper.assertValueEqual(added.get(), 1, "the poison was given to the rider once");
                })
                .thenSucceed();
    }

    /**
     * When speed is given to a wither shell (which takes no effect at all), should neither the wither nor its rider
     * have it.
     *
     * <p>Method under test: {@link ShellEffects#onApplicable}
     *
     * <p>Morph spec §6.19.
     */
    static void aWitherShellTakesNoEffect(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.WITHER);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);

        // Act
        boolean added = shell.addEffect(new MobEffectInstance(MobEffects.SPEED, 200));

        // Assert
        helper.assertFalse(added, "the wither takes nothing");
        helper.assertFalse(shell.hasEffect(MobEffects.SPEED), "the wither has no speed");
        helper.assertFalse(rider.hasEffect(MobEffects.SPEED), "the rider has no speed");
        helper.succeed();
    }

    /**
     * When the rider's speed I is followed by speed II, should the shell's copy take the new amplifier.
     *
     * <p>Method under test: {@link ShellEffects#onRiderTick}
     *
     * <p>Morph Part 3 spec D9.
     */
    static void aStrongerEffectReplacesTheCopy(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        rider.addEffect(new MobEffectInstance(MobEffects.SPEED, 2000, 0));

        // Act and assert
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(shell.hasEffect(MobEffects.SPEED), "setup: the shell has a copy");
                    helper.assertValueEqual(shell.getEffect(MobEffects.SPEED).getAmplifier(), 0, "speed I first");
                    rider.addEffect(new MobEffectInstance(MobEffects.SPEED, 2000, 1));
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(shell.hasEffect(MobEffects.SPEED), "the shell still has a copy");
                    helper.assertValueEqual(
                            shell.getEffect(MobEffects.SPEED).getAmplifier(), 1, "the copy follows to speed II");
                })
                .thenSucceed();
    }

    /**
     * When a zombie shell and its rider are splashed, should healing hurt the rider and harming heal it.
     *
     * <p>Method under test: {@link ShellEffects#inverted}
     *
     * <p>Morph spec §6.19.
     */
    static void anUndeadShellTurnsPotionsRound(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.ZOMBIE);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        rider.setHealth(10.0F);

        // Act
        splash(helper, MobEffects.INSTANT_HEALTH, 0, rider, shell);

        // Assert
        helper.assertValueEqual(rider.getHealth(), 4.0F, "healing hurts");

        // Act
        splash(helper, MobEffects.INSTANT_DAMAGE, 0, rider, shell);

        // Assert
        helper.assertValueEqual(rider.getHealth(), 8.0F, "harming heals");
        helper.succeed();
    }

    /**
     * When the rider of a {@code type} shell at 10 of 20 health drinks a potion, should the outcome be {@code health}
     * (a drink of harming is magic from the rider to itself and gets through; healing and harming follow the shell's
     * kind).
     *
     * <p>Method under test: {@code Shells.onRiderHurt}, and {@link ShellEffects#inverted}
     *
     * <p>Morph spec §6.19.
     */
    static void drinking(GameTestHelper helper, EntityType<? extends Mob> type, Holder<Potion> potion, float health) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, type);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        rider.setHealth(10.0F);
        ItemStack drink = PotionContents.createItemStack(Items.POTION, potion);

        // Act
        drink.finishUsingItem(helper.getLevel(), rider);

        // Assert
        helper.assertValueEqual(rider.getHealth(), health, "the rider's health after the drink");
        helper.succeed();
    }

    /**
     * When a hurt allay shell (which heals itself every half second) has a hurt rider and a heal from outside is given
     * to the shell, should the outside heal reach the rider and not the shell, and the allay's own heals reach the shell
     * and not the rider. The hunger bar is set low so that food does not heal.
     *
     * <p>Method under test: {@link ShellEffects#onHeal}
     *
     * <p>Morph spec §6.19.
     */
    static void anAllayHealsNobody(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.ALLAY);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        rider.getFoodData().setFoodLevel(10);
        rider.setHealth(15.0F);
        float hurt = shell.getMaxHealth() - 10.0F;
        shell.setHealth(hurt);

        // Act
        shell.heal(2.0F);

        // Assert
        helper.assertValueEqual(rider.getHealth(), 17.0F, "a heal from outside reaches the rider");
        helper.assertValueEqual(shell.getHealth(), hurt, "a heal from outside does not reach the shell");
        helper.startSequence()
                .thenExecuteAfter(40, () -> {
                    helper.assertTrue(shell.getHealth() > hurt, "setup: the allay healed itself");
                    helper.assertValueEqual(rider.getHealth(), 17.0F, "the allay's own heals did not reach the rider");
                })
                .thenSucceed();
    }

    /**
     * When the rider has Freezing and both it and its shell are frozen through, should the rider lose exactly one hit's
     * health in the 40 ticks between two hits (the shell's, passed on; the rider's own is refused), and should the shell
     * be slower.
     *
     * <p>Method under test: {@link ShellEffects#onRiderTick}
     *
     * <p>Morph spec §6.15, §6.19.
     */
    static void freezingHurtsOnceAndSlows(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.PIG);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        rider.getFoodData().setFoodLevel(10);
        double base = shell.getAttributeValue(Attributes.MOVEMENT_SPEED);

        // Act
        rider.addEffect(new MobEffectInstance(MobEffects.FREEZING, 400));

        // Assert
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(shell.hasEffect(MobEffects.FREEZING), "the shell shares the effect");
                    helper.assertValueEqual(rider.getHealth(), 20.0F, "setup: nothing is frozen through yet");
                    shell.setTicksFrozen(shell.getTicksRequiredToFreeze());
                    rider.setTicksFrozen(rider.getTicksRequiredToFreeze());
                })
                .thenExecuteAfter(40, () -> {
                    helper.assertValueEqual(rider.getHealth(), 18.5F, "one hit in 40 ticks");
                    helper.assertTrue(shell.getAttributeValue(Attributes.MOVEMENT_SPEED) < base, "the shell is slower");
                })
                .thenSucceed();
    }

    /**
     * When {@code /effect give} gives the rider instant damage (an {@code addEffect} of a one-tick effect, which the
     * entity's own tick then applies as {@code magic} damage with no entity; a mock player gets no such tick, so the
     * test applies it by hand as the poison tests do), should the rider be hurt.
     *
     * <p>Method under test: {@code Shells.onRiderHurt}
     *
     * <p>Morph spec §6.19.
     */
    static void theKillOrder(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);

        // Act
        rider.addEffect(new MobEffectInstance(MobEffects.INSTANT_DAMAGE, 1, 0));
        MobEffects.INSTANT_DAMAGE.value().applyEffectTick(helper.getLevel(), rider, 0);

        // Assert
        helper.assertValueEqual(rider.getHealth(), 14.0F, "the rider was hurt");
        helper.succeed();
    }

    /**
     * When a rider has Ghostrail and its shell is hit, should nobody be hurt and the shell's {@code noPhysics} stay
     * false (Morph Part 3 spec D13; passes before the code too).
     *
     * <p>Method under test: {@code Shells.onShellHurt}
     *
     * <p>Morph Part 3 spec D13.
     */
    static void ghostrailProtectsAMorphedPlayer(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        Spells.cast(rider, Spells.GHOSTRAIL, GhostrailDuration.PLAYER_TICKS);
        helper.assertTrue(rider.hasEffect(ModEffects.GHOSTRAIL), "setup: Ghostrail");
        float shellHealth = shell.getHealth();
        DamageSource source = helper.getLevel().damageSources().generic();

        // Act
        shell.hurtServer(helper.getLevel(), source, 4.0F);

        // Assert
        helper.assertValueEqual(rider.getHealth(), 20.0F, "the rider is unhurt");
        helper.assertValueEqual(shell.getHealth(), shellHealth, "the shell is unhurt");
        helper.assertFalse(shell.noPhysics, "the shell's noPhysics stays false");
        helper.succeed();
    }

    /**
     * When Levitation is given to a shulker shell and to its rider, should neither have it; the rider of a cow shell
     * should.
     *
     * <p>Method under test: {@link ShellEffects#onApplicable}
     *
     * <p>Morph Movement spec §6.5.
     */
    static void aShulkerShellRefusesLevitation(GameTestHelper helper) {
        // Arrange
        Mob shulker = MorphTestSupport.shell(helper, EntityTypes.SHULKER);
        ServerPlayer rider = MorphTestSupport.rider(helper, shulker);
        ServerPlayer cowRider = MorphTestSupport.rider(helper, MorphTestSupport.shell(helper, EntityTypes.COW));

        // Act
        shulker.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 200));
        rider.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 200));
        cowRider.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 200));

        // Assert
        helper.assertFalse(rider.hasEffect(MobEffects.LEVITATION), "the rider refuses it");
        helper.assertFalse(shulker.hasEffect(MobEffects.LEVITATION), "the shell refuses it");
        helper.assertTrue(cowRider.hasEffect(MobEffects.LEVITATION), "a cow's rider has it");
        helper.succeed();
    }

    /**
     * When a player with Levitation becomes a shulker, should have lost it at once.
     *
     * <p>Method under test: {@link Morphing#morph}
     *
     * <p>Morph Movement spec §6.5.
     */
    static void becomingAShulkerEndsLevitation(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MorphTestSupport.morpher(helper);
        player.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 200));

        // Act
        morphedInto(helper, player, EntityTypes.SHULKER);

        // Assert
        helper.assertFalse(player.hasEffect(MobEffects.LEVITATION), "the effect is gone");
        helper.succeed();
    }

    /**
     * When Levitation is forced on the rider of a shulker shell (no event asks), should the rider and the shell be
     * without it two ticks later.
     *
     * <p>Method under test: {@link ShellEffects#onRiderTick}
     *
     * <p>Morph Movement spec §6.5.
     */
    static void aForcedLevitationLeavesAShulkerShell(GameTestHelper helper) {
        // Arrange
        Mob shulker = MorphTestSupport.shell(helper, EntityTypes.SHULKER);
        ServerPlayer rider = MorphTestSupport.rider(helper, shulker);

        // Act
        rider.forceAddEffect(new MobEffectInstance(MobEffects.LEVITATION, 200), null);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    helper.assertFalse(rider.hasEffect(MobEffects.LEVITATION), "the rider lost it");
                    helper.assertFalse(shulker.hasEffect(MobEffects.LEVITATION), "and the shell has no copy");
                })
                .thenSucceed();
    }
}
