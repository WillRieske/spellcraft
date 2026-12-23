package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.BoundVexTestSupport.VEX_SPOT;
import static io.github.willrieske.spellcraft.gametest.BoundVexTestSupport.arrowsOf;
import static io.github.willrieske.spellcraft.gametest.BoundVexTestSupport.calmCreeper;
import static io.github.willrieske.spellcraft.gametest.BoundVexTestSupport.huskAt;
import static io.github.willrieske.spellcraft.gametest.BoundVexTestSupport.noTargets;
import static io.github.willrieske.spellcraft.gametest.BoundVexTestSupport.parked;
import static io.github.willrieske.spellcraft.gametest.BoundVexTestSupport.rockets;
import static io.github.willrieske.spellcraft.gametest.BoundVexTestSupport.stayingVex;
import static io.github.willrieske.spellcraft.gametest.BoundVexTestSupport.summoner;
import static io.github.willrieske.spellcraft.gametest.BoundVexTestSupport.toughen;
import static io.github.willrieske.spellcraft.gametest.FangGameTests.NORTH;
import static io.github.willrieske.spellcraft.gametest.GameTestSupport.whenDone;
import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;
import static io.github.willrieske.spellcraft.gametest.TeamMoveTestSupport.bigHusk;
import static io.github.willrieske.spellcraft.gametest.TeamMoveTestSupport.flyingVexes;
import static io.github.willrieske.spellcraft.gametest.TeamMoveTestSupport.hangPoint;

import io.github.willrieske.spellcraft.evoking.BoundVex;
import io.github.willrieske.spellcraft.evoking.TeamMoves;
import io.github.willrieske.spellcraft.spell.rules.TeamMove;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Bound Vex GameTests of the firework rocket in the left hand: giving one, swapping it with a shield, saving and
 * dropping it, and what a vex with a crossbow, a bow, a caster's hands or a volley does with it. Shared constants and
 * helpers live in {@link BoundVexTestSupport}.
 *
 * <p>Functional spec §8.1, §8.2, §8.4, §8.6, §8.11, §8.12, §8.13, §8.14, §11.11.
 */
public final class BoundVexFireworkGameTests {
    private BoundVexFireworkGameTests() {}

    /** A rocket with two stars and flight time 1: it hurts, and it hurts more than one with a single star. */
    private static ItemStack twoStarRocket() {
        return twoStarRocket(1);
    }

    /** A rocket with two stars and the flight time {@code flight}. */
    private static ItemStack twoStarRocket(int flight) {
        ItemStack rocket = new ItemStack(Items.FIREWORK_ROCKET);
        rocket.set(
                DataComponents.FIREWORKS,
                new Fireworks(flight, List.of(FireworkExplosion.DEFAULT, FireworkExplosion.DEFAULT)));
        return rocket;
    }

    /** The flight time {@code rocket} carries. */
    private static int flightOf(ItemStack rocket) {
        Fireworks fireworks = rocket.get(DataComponents.FIREWORKS);
        return fireworks == null ? 0 : fireworks.flightDuration();
    }

    /** A rocket with no star: it does no damage. */
    private static ItemStack plainRocket() {
        ItemStack rocket = new ItemStack(Items.FIREWORK_ROCKET);
        rocket.set(DataComponents.FIREWORKS, new Fireworks(1, List.of()));
        return rocket;
    }

    /** How many stars {@code rocket} carries. */
    private static int starsOf(ItemStack rocket) {
        Fireworks fireworks = rocket.get(DataComponents.FIREWORKS);
        return fireworks == null ? 0 : fireworks.explosions().size();
    }

    /** A click of the main hand on {@code vex}, holding {@code stack}. */
    private static void click(BoundVex vex, ServerPlayer player, ItemStack stack) {
        GameTestSupport.hold(player, stack);
        vex.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
    }

    /** How many firework rockets the player's inventory holds. */
    private static int rocketsInInventory(ServerPlayer player) {
        int count = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(Items.FIREWORK_ROCKET)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    /** Discards the arrows and rockets {@code vex} shot when the test ends, so they do not leak into other tests. */
    private static void discardShotsWhenDone(GameTestHelper helper, BoundVex vex) {
        whenDone(helper, () -> {
            arrowsOf(helper, vex).forEach(Entity::discard);
            rockets(helper, vex).forEach(Entity::discard);
        });
    }

    /** The environment of the test that turns the {@code pvp} game rule off (a global rule, so it runs alone). */
    private static final String PVP_OFF = "bound_vex_firework_pvp_off";

    static void registerAll() {
        SpellcraftGameTests.add(
                SHARED,
                "bound_vex_firework_is_given_to_the_left_hand",
                BoundVexFireworkGameTests::isGivenToTheLeftHand);
        SpellcraftGameTests.add(
                SHARED,
                "bound_vex_firework_gliding_click_keeps_the_rocket",
                BoundVexFireworkGameTests::glidingClickKeepsTheRocket);
        SpellcraftGameTests.add(
                SHARED, "bound_vex_firework_swaps_with_a_shield", BoundVexFireworkGameTests::swapsWithAShield);
        SpellcraftGameTests.add(
                SHARED,
                "bound_vex_firework_waits_under_a_conjured_shield",
                BoundVexFireworkGameTests::waitsUnderAConjuredShield);
        SpellcraftGameTests.add(
                SHARED, "bound_vex_firework_is_saved_and_dropped", BoundVexFireworkGameTests::isSavedAndDropped);
        FangGameTests.addPadded(
                SHARED,
                "bound_vex_firework_a_crossbow_shoots_the_held_rocket",
                helper -> aCrossbowShootsTheHeldRocket(helper, 1, 5.0, true));
        FangGameTests.addPadded(
                SHARED,
                "bound_vex_firework_a_crossbow_shoots_the_held_rocket_of_flight_three",
                helper -> aCrossbowShootsTheHeldRocket(helper, 3, 6.0, false));
        FangGameTests.addPadded(
                SHARED,
                "bound_vex_firework_a_plain_rocket_is_not_shot",
                BoundVexFireworkGameTests::aPlainRocketIsNotShot);
        FangGameTests.addPadded(
                SHARED, "bound_vex_firework_a_bow_ignores_the_rocket", BoundVexFireworkGameTests::aBowIgnoresTheRocket);
        FangGameTests.addPadded(
                SHARED, "bound_vex_firework_a_caster_does_not_shoot", BoundVexFireworkGameTests::aCasterDoesNotShoot);
        FangGameTests.addPadded(
                SHARED,
                "bound_vex_firework_a_volley_still_fires_arrows",
                BoundVexFireworkGameTests::aVolleyStillFiresArrows);
        SpellcraftGameTests.add(
                SHARED,
                "bound_vex_firework_the_blast_hurts_the_target_only",
                BoundVexFireworkGameTests::theBlastHurtsTheTargetOnly);
        SpellcraftGameTests.add(
                SHARED,
                "bound_vex_firework_the_blast_hurts_the_rider_of_a_targeted_shell",
                BoundVexFireworkGameTests::theBlastHurtsTheRiderOfATargetedShell);
        SpellcraftGameTests.add(
                PVP_OFF,
                "bound_vex_firework_pvp_off_spares_a_targeted_shell_and_its_rider",
                BoundVexFireworkGameTests::pvpOffSparesATargetedShellAndItsRider);
    }

    /**
     * When the summoner clicks a vex holding its sword with a stack of three firework rockets, should put one in the
     * vex's off hand, leave two in the hand, keep the sword in the main hand and play the vex's ambient sound (a
     * rocket has no equip sound).
     *
     * <p>Method under test: {@code BoundVex#mobInteract} (protected), through {@link BoundVex#interact}
     *
     * <p>Functional spec §8.14, §8.3.
     */
    static void isGivenToTheLeftHand(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = summoner(helper);
        BoundVex vex = parked(helper, VEX_SPOT, player);
        ItemStack stack = twoStarRocket();
        stack.setCount(3);
        GameTestSupport.drainSounds(player);

        // Act
        click(vex, player, stack);

        // Assert
        helper.assertTrue(vex.getOffhandItem().is(Items.FIREWORK_ROCKET), "the rocket is in the off hand");
        helper.assertValueEqual(vex.getOffhandItem().getCount(), 1, "rockets the vex holds");
        helper.assertValueEqual(player.getMainHandItem().getCount(), 2, "rockets left in the hand");
        helper.assertTrue(vex.getMainHandItem().is(Items.IRON_SWORD), "the sword stays in the main hand");
        helper.assertTrue(
                GameTestSupport.drainSounds(player).contains(SoundEvents.VEX_AMBIENT),
                "the vex's ambient sound played");
        helper.succeed();
    }

    /**
     * When the summoner glides with an elytra and clicks the vex with a stack of rockets, should get PASS, keep every
     * rocket and leave the vex's off hand empty, so vanilla's boost goes ahead; the same click on foot gives one.
     *
     * <p>Method under test: {@code BoundVex#mobInteract} (protected), through {@link BoundVex#interact}
     *
     * <p>Functional spec §8.14.
     */
    static void glidingClickKeepsTheRocket(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = summoner(helper);
        BoundVex vex = parked(helper, VEX_SPOT, player);
        ItemStack stack = twoStarRocket();
        stack.setCount(3);
        GameTestSupport.hold(player, stack);
        player.startFallFlying();
        helper.assertTrue(player.isFallFlying(), "setup: the mock player glides");

        // Act
        InteractionResult gliding = vex.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);

        // Assert
        helper.assertTrue(gliding.equals(InteractionResult.PASS), "a gliding click is passed on");
        helper.assertValueEqual(player.getMainHandItem().getCount(), 3, "rockets kept");
        helper.assertTrue(vex.getOffhandItem().isEmpty(), "the vex's off hand stays empty");

        // Act
        player.stopFallFlying();
        InteractionResult onFoot = vex.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);

        // Assert
        helper.assertTrue(!onFoot.equals(InteractionResult.PASS), "the same click on foot is taken");
        helper.assertTrue(vex.getOffhandItem().is(Items.FIREWORK_ROCKET), "the vex holds the rocket on foot");
        helper.assertValueEqual(player.getMainHandItem().getCount(), 2, "one rocket was given");
        helper.succeed();
    }

    /**
     * When the summoner gives a shield to a vex holding a rocket, should get the rocket back, and the other way
     * round: the two share the off hand.
     *
     * <p>Method under test: {@code BoundVex#mobInteract} (protected), through {@link BoundVex#interact}
     *
     * <p>Functional spec §8.14.
     */
    static void swapsWithAShield(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = summoner(helper);
        BoundVex vex = parked(helper, VEX_SPOT, player);
        click(vex, player, twoStarRocket());
        helper.assertTrue(vex.getOffhandItem().is(Items.FIREWORK_ROCKET), "setup: the vex holds the rocket");

        // Act
        click(vex, player, new ItemStack(Items.SHIELD));

        // Assert
        helper.assertTrue(vex.getOffhandItem().is(Items.SHIELD), "the shield replaced the rocket");
        helper.assertValueEqual(rocketsInInventory(player), 1, "rockets handed back");

        // Act
        click(vex, player, twoStarRocket());

        // Assert
        helper.assertTrue(vex.getOffhandItem().is(Items.FIREWORK_ROCKET), "the rocket replaced the shield");
        helper.assertTrue(player.getInventory().contains(new ItemStack(Items.SHIELD)), "the shield was handed back");
        helper.succeed();
    }

    /**
     * When a vex holding a rocket has a shield conjured into its off hand, then a second rocket is given, then the
     * conjure ends, should keep the first rocket in the stash, hand it back at the gift, hold the gift in the stash,
     * and hold the gift when the shield is dismissed.
     *
     * <p>Method under test: {@link BoundVex#stashGift}, {@link BoundVex#dismiss}
     *
     * <p>Functional spec §8.13, §8.14.
     */
    static void waitsUnderAConjuredShield(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = summoner(helper);
        BoundVex vex = parked(helper, VEX_SPOT, player);
        vex.setItemSlot(EquipmentSlot.OFFHAND, plainRocket());
        vex.conjure(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        helper.assertTrue(vex.stashed(EquipmentSlot.OFFHAND).is(Items.FIREWORK_ROCKET), "setup: the rocket is stashed");

        // Act
        click(vex, player, twoStarRocket());

        // Assert
        helper.assertTrue(vex.getOffhandItem().is(Items.SHIELD), "the conjured shield stays in hand");
        helper.assertValueEqual(starsOf(vex.stashed(EquipmentSlot.OFFHAND)), 2, "the gift waits in the stash");
        helper.assertValueEqual(rocketsInInventory(player), 1, "the stashed rocket came back to the player");

        // Act
        vex.dismiss(EquipmentSlot.OFFHAND);

        // Assert
        helper.assertTrue(vex.getOffhandItem().is(Items.FIREWORK_ROCKET), "the rocket is back in hand");
        helper.assertValueEqual(starsOf(vex.getOffhandItem()), 2, "it is the gift");
        helper.succeed();
    }

    /**
     * When a vex holding a two-star rocket is saved and loaded, should come back holding it; when it dies, should
     * drop it.
     *
     * <p>Method under test: {@code BoundVex#dropCustomDeathLoot}, through {@link GameTestSupport#reloaded}
     *
     * <p>Functional spec §8.12, §8.14.
     */
    static void isSavedAndDropped(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = summoner(helper);
        BoundVex vex = parked(helper, VEX_SPOT, player);
        vex.setItemSlot(EquipmentSlot.OFFHAND, twoStarRocket());
        Vec3 where = vex.position();
        whenDone(
                helper,
                () -> helper.getLevel()
                        .getEntitiesOfClass(ItemEntity.class, new AABB(where, where).inflate(3.0))
                        .forEach(ItemEntity::discard));

        // Act
        BoundVex copy = (BoundVex) GameTestSupport.reloaded(helper.getLevel(), vex);
        whenDone(helper, copy::discard);
        vex.kill(helper.getLevel());

        // Assert
        helper.assertTrue(copy.getOffhandItem().is(Items.FIREWORK_ROCKET), "the copy holds a rocket");
        helper.assertValueEqual(starsOf(copy.getOffhandItem()), 2, "with its two stars");
        helper.runAfterDelay(5, () -> {
            long dropped =
                    helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(where, where).inflate(3.0)).stream()
                            .filter(entity -> entity.getItem().is(Items.FIREWORK_ROCKET))
                            .count();
            helper.assertValueEqual(dropped, 1L, "rockets dropped");
            helper.succeed();
        });
    }

    /**
     * When a staying vex holding a crossbow and a two-star rocket of flight time {@code flight} has a toughened husk
     * {@code distance} blocks away (and, when {@code cowNearby}, a cow two blocks from the husk), should shoot a rocket
     * it owns that carries two stars and the same flight time within a hundred and thirty ticks, shoot no arrow, hurt
     * the husk, leave the cow unhurt, and still hold one two-star rocket (it is never used up).
     *
     * <p>Method under test: {@code VexShots#launch} and {@code VexShots#rocket}, through {@code RangedGearGoal}
     *
     * <p>Functional spec §8.14.
     */
    static void aCrossbowShootsTheHeldRocket(GameTestHelper helper, int flight, double distance, boolean cowNearby) {
        // Arrange
        ServerPlayer player = FangGameTests.caster(helper, NORTH);
        BoundVex vex = stayingVex(helper, player, new ItemStack(Items.CROSSBOW));
        vex.setItemSlot(EquipmentSlot.OFFHAND, twoStarRocket(flight));
        Husk husk = huskAt(helper, vex.position(), distance, 0.0);
        toughen(husk);
        Cow cow = null;
        if (cowNearby) {
            cow = helper.spawn(EntityTypes.COW, BoundVexTestSupport.FEET);
            cow.setNoAi(true);
            cow.setNoGravity(true);
            cow.setPos(husk.position().add(0.0, 0.0, 2.0));
            whenDone(helper, cow::discard);
        }
        Cow bystander = cow;
        discardShotsWhenDone(helper, vex);
        AtomicBoolean flew = new AtomicBoolean();
        AtomicBoolean twoStars = new AtomicBoolean();
        AtomicBoolean sameFlight = new AtomicBoolean();
        AtomicBoolean arrowFlew = new AtomicBoolean();

        // Act & Assert
        helper.startSequence()
                .thenExecuteFor(130, () -> {
                    for (FireworkRocketEntity rocket : rockets(helper, vex)) {
                        flew.set(true);
                        twoStars.set(starsOf(rocket.getItem()) == 2);
                        sameFlight.set(flightOf(rocket.getItem()) == flight);
                    }
                    if (!arrowsOf(helper, vex).isEmpty()) {
                        arrowFlew.set(true);
                    }
                })
                .thenExecute(() -> {
                    helper.assertTrue(flew.get(), "a rocket of the vex flew");
                    helper.assertTrue(twoStars.get(), "the rocket carried two stars");
                    helper.assertTrue(sameFlight.get(), "the rocket kept the held flight time");
                    helper.assertFalse(arrowFlew.get(), "no arrow flew");
                    helper.assertTrue(husk.getHealth() < 1000.0F, "the blast hurt the husk");
                    if (bystander != null) {
                        helper.assertValueEqual(
                                bystander.getHealth(), bystander.getMaxHealth(), "the cow beside the husk is unhurt");
                    }
                    helper.assertTrue(vex.getOffhandItem().is(Items.FIREWORK_ROCKET), "the vex still holds a rocket");
                    helper.assertValueEqual(vex.getOffhandItem().getCount(), 1, "rockets held");
                    helper.assertValueEqual(starsOf(vex.getOffhandItem()), 2, "with its two stars");
                    helper.assertValueEqual(flightOf(vex.getOffhandItem()), flight, "and its flight time");
                })
                .thenSucceed();
    }

    /**
     * When a staying vex holding a crossbow and a rocket with no star has a husk five blocks away, should shoot an
     * arrow within a hundred and thirty ticks and no rocket: a rocket with no star does no damage.
     *
     * <p>Method under test: {@code VexShots#launch}, through {@code RangedGearGoal}
     *
     * <p>Functional spec §8.14.
     */
    static void aPlainRocketIsNotShot(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = FangGameTests.caster(helper, NORTH);
        BoundVex vex = stayingVex(helper, player, new ItemStack(Items.CROSSBOW));
        vex.setItemSlot(EquipmentSlot.OFFHAND, plainRocket());
        toughen(huskAt(helper, vex.position(), 5.0, 0.0));
        discardShotsWhenDone(helper, vex);
        AtomicBoolean arrowFlew = new AtomicBoolean();
        AtomicBoolean rocketFlew = new AtomicBoolean();

        // Act & Assert
        helper.startSequence()
                .thenExecuteFor(130, () -> {
                    if (!arrowsOf(helper, vex).isEmpty()) {
                        arrowFlew.set(true);
                    }
                    if (!rockets(helper, vex).isEmpty()) {
                        rocketFlew.set(true);
                    }
                })
                .thenExecute(() -> {
                    helper.assertTrue(arrowFlew.get(), "an arrow of the vex flew");
                    helper.assertFalse(rocketFlew.get(), "no rocket flew");
                })
                .thenSucceed();
    }

    /**
     * When a staying vex holding a bow and a two-star rocket has a husk five blocks away, should shoot an arrow
     * within a hundred and thirty ticks and no rocket: a bow always shoots arrows.
     *
     * <p>Method under test: {@code VexShots#launch}, through {@code RangedGearGoal}
     *
     * <p>Functional spec §8.14.
     */
    static void aBowIgnoresTheRocket(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = FangGameTests.caster(helper, NORTH);
        BoundVex vex = stayingVex(helper, player, new ItemStack(Items.BOW));
        vex.setItemSlot(EquipmentSlot.OFFHAND, twoStarRocket());
        toughen(huskAt(helper, vex.position(), 5.0, 0.0));
        discardShotsWhenDone(helper, vex);
        AtomicBoolean arrowFlew = new AtomicBoolean();
        AtomicBoolean rocketFlew = new AtomicBoolean();

        // Act & Assert
        helper.startSequence()
                .thenExecuteFor(130, () -> {
                    if (!arrowsOf(helper, vex).isEmpty()) {
                        arrowFlew.set(true);
                    }
                    if (!rockets(helper, vex).isEmpty()) {
                        rocketFlew.set(true);
                    }
                })
                .thenExecute(() -> {
                    helper.assertTrue(arrowFlew.get(), "an arrow of the vex flew");
                    helper.assertFalse(rocketFlew.get(), "no rocket flew");
                })
                .thenSucceed();
    }

    /**
     * When a staying caster vex holding a crossbow and a two-star rocket has a husk five blocks away, should shoot
     * nothing for a hundred ticks: a caster's hands are only for casting.
     *
     * <p>Method under test: {@code RangedGearGoal#canUse}
     *
     * <p>Functional spec §8.14.
     */
    static void aCasterDoesNotShoot(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = FangGameTests.caster(helper, NORTH);
        BoundVex vex = stayingVex(helper, player, new ItemStack(Items.CROSSBOW));
        vex.setItemSlot(EquipmentSlot.OFFHAND, twoStarRocket());
        vex.setCaster(true);
        toughen(huskAt(helper, vex.position(), 5.0, 0.0));
        discardShotsWhenDone(helper, vex);
        AtomicBoolean shot = new AtomicBoolean();

        // Act & Assert
        helper.startSequence()
                .thenExecuteFor(100, () -> {
                    if (!arrowsOf(helper, vex).isEmpty()
                            || !rockets(helper, vex).isEmpty()) {
                        shot.set(true);
                    }
                })
                .thenExecute(() -> helper.assertFalse(shot.get(), "neither an arrow nor a rocket flew"))
                .thenSucceed();
    }

    /**
     * When the three vexes of a Multishot team move each hold a rocket in the off hand, should fire volleys of arrows,
     * shoot no rocket, and still hold the rockets. The team move calls {@code VexShots.volley}, not {@code launch}, so
     * this guards against a rewire that would make a volley shoot the held rocket.
     *
     * <p>Method under test: {@code VexShots#volley}, through {@code MultishotMove.tick}
     *
     * <p>Functional spec §8.14, §11.9.
     */
    static void aVolleyStillFiresArrows(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = FangGameTests.caster(helper, NORTH);
        Vec3 hang = hangPoint(helper);
        Husk husk = bigHusk(helper, hang.add(0.0, 0.0, -4.0));
        List<BoundVex> vexes = flyingVexes(helper, player, 3, hang.add(0.0, 0.0, 3.0));
        vexes.forEach(vex -> discardShotsWhenDone(helper, vex));
        helper.assertTrue(TeamMoves.start(player, TeamMove.MULTISHOT, husk), "setup: the Multishot starts");
        vexes.forEach(vex -> vex.setItemSlot(EquipmentSlot.OFFHAND, twoStarRocket()));
        TeamMoveTestSupport.stepEveryTick(helper, player);
        AtomicBoolean rocketFlew = new AtomicBoolean();

        // Act & Assert
        helper.startSequence()
                .thenWaitUntil(() -> {
                    vexes.forEach(vex -> {
                        if (!rockets(helper, vex).isEmpty()) {
                            rocketFlew.set(true);
                        }
                    });
                    helper.assertTrue(
                            vexes.stream()
                                    .allMatch(vex -> !arrowsOf(helper, vex).isEmpty()),
                            "every vex has fired its volley");
                })
                .thenExecute(() -> {
                    helper.assertFalse(rocketFlew.get(), "no rocket flew");
                    vexes.forEach(vex -> helper.assertTrue(
                            vex.getOffhandItem().is(Items.FIREWORK_ROCKET), "the rocket is still held"));
                })
                .thenSucceed();
    }

    /**
     * When a rocket the vex fired bursts on a calm creeper, a cow, the summoner and a sibling vex, should hurt none of
     * them; when the creeper is the vex's target, should hurt it.
     *
     * <p>Method under test: {@code BoundVexEvents#sparesFromRocket}, through {@code BoundVexEvents#onIncomingDamage}
     *
     * <p>Functional spec §8.14, §11.11.
     */
    static void theBlastHurtsTheTargetOnly(GameTestHelper helper) {
        // Arrange
        ServerLevel level = helper.getLevel();
        ServerPlayer player = summoner(helper);
        BoundVex vex = noTargets(parked(helper, VEX_SPOT, player));
        BoundVex sibling = parked(helper, VEX_SPOT, player);
        Creeper creeper = calmCreeper(helper, BoundVexTestSupport.PREY_SPOT);
        Cow cow = helper.spawn(EntityTypes.COW, BoundVexTestSupport.PREY_SPOT);
        whenDone(helper, cow::discard);
        FireworkRocketEntity rocket =
                new FireworkRocketEntity(level, twoStarRocket(), vex, vex.getX(), vex.getY(), vex.getZ(), true);
        float creeperHealth = creeper.getHealth();
        float cowHealth = cow.getHealth();
        float playerHealth = player.getHealth();
        float siblingHealth = sibling.getHealth();

        // Act
        creeper.hurtServer(level, level.damageSources().fireworks(rocket, vex), 4.0F);
        cow.hurtServer(level, level.damageSources().fireworks(rocket, vex), 4.0F);
        player.hurtServer(level, level.damageSources().fireworks(rocket, vex), 4.0F);
        sibling.hurtServer(level, level.damageSources().fireworks(rocket, vex), 4.0F);

        // Assert
        helper.assertValueEqual(creeper.getHealth(), creeperHealth, "a calm creeper is unhurt");
        helper.assertValueEqual(cow.getHealth(), cowHealth, "a cow is unhurt");
        helper.assertValueEqual(player.getHealth(), playerHealth, "the summoner is unhurt");
        helper.assertValueEqual(sibling.getHealth(), siblingHealth, "a sibling vex is unhurt");

        // Act
        vex.setTarget(creeper);
        helper.assertTrue(creeper.equals(vex.getTarget()), "setup: the creeper is the target");
        creeper.hurtServer(level, level.damageSources().fireworks(rocket, vex), 4.0F);

        // Assert
        helper.assertTrue(creeper.getHealth() < creeperHealth, "the creeper is hurt once it is the target");
        helper.succeed();
    }

    /**
     * When pvp is on and the vex's target is the shell of another player, and a rocket of the vex bursts on the shell
     * (which passes the hit to the rider), should the rider lose health once: the blast hurts the target, and a shell
     * and its rider are one foe.
     *
     * <p>Method under test: {@code BoundVexEvents#sparesFromRocket}, through {@code BoundVexEvents#onIncomingDamage}
     *
     * <p>Functional spec §4.9, §8.14.
     */
    static void theBlastHurtsTheRiderOfATargetedShell(GameTestHelper helper) {
        // Arrange
        ServerLevel level = helper.getLevel();
        ServerPlayer player = summoner(helper);
        BoundVex vex = noTargets(parked(helper, VEX_SPOT, player));
        Zombie shell = MorphTestSupport.shell(helper, EntityTypes.ZOMBIE);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        FireworkRocketEntity rocket =
                new FireworkRocketEntity(level, twoStarRocket(), vex, vex.getX(), vex.getY(), vex.getZ(), true);
        vex.setTarget(shell);
        helper.assertTrue(level.isPvpAllowed(), "setup: pvp is on");
        helper.assertTrue(shell.equals(vex.getTarget()), "setup: the shell is the target");
        float riderHealth = rider.getHealth();

        // Act
        shell.hurtServer(level, level.damageSources().fireworks(rocket, vex), 4.0F);

        // Assert
        helper.assertTrue(rider.getHealth() < riderHealth, "the rider loses health from the blast aimed at its shell");
        helper.assertTrue(rider.getHealth() >= riderHealth - 4.0F, "the rider loses it once, not twice");
        helper.succeed();
    }

    /**
     * When pvp is off and the vex's target is the shell of another player, and a rocket of the vex bursts on the shell,
     * should neither the shell nor its rider lose health; with pvp on, the same hit hurts the rider (proving the
     * setup). The rule is restored when the test ends.
     *
     * <p>Method under test: {@code BoundVexEvents#sparesFromRocket}, through {@code BoundVexEvents#onIncomingDamage}
     *
     * <p>Mutates a global game rule, so it runs alone in the {@code bound_vex_firework_pvp_off} batch.
     *
     * <p>Functional spec §4.9, §8.14.
     */
    static void pvpOffSparesATargetedShellAndItsRider(GameTestHelper helper) {
        // Arrange
        ServerLevel level = helper.getLevel();
        ServerPlayer player = summoner(helper);
        BoundVex vex = noTargets(parked(helper, VEX_SPOT, player));
        Zombie shell = MorphTestSupport.shell(helper, EntityTypes.ZOMBIE);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        FireworkRocketEntity rocket =
                new FireworkRocketEntity(level, twoStarRocket(), vex, vex.getX(), vex.getY(), vex.getZ(), true);
        GameRules rules = level.getGameRules();
        boolean saved = rules.get(GameRules.PVP);
        whenDone(helper, () -> rules.set(GameRules.PVP, saved, level.getServer()));
        vex.setTarget(shell);
        helper.assertTrue(shell.equals(vex.getTarget()), "setup: the shell is the target");
        float shellHealth = shell.getHealth();
        float riderHealth = rider.getHealth();

        // Act
        rules.set(GameRules.PVP, false, level.getServer());
        shell.hurtServer(level, level.damageSources().fireworks(rocket, vex), 4.0F);

        // Assert
        helper.assertValueEqual(shell.getHealth(), shellHealth, "with pvp off, the shell is unhurt");
        helper.assertValueEqual(rider.getHealth(), riderHealth, "with pvp off, the rider is unhurt");

        // Act
        rules.set(GameRules.PVP, true, level.getServer());
        shell.setInvulnerableTime(0);
        rider.setInvulnerableTime(0);
        shell.hurtServer(level, level.damageSources().fireworks(rocket, vex), 4.0F);

        // Assert
        helper.assertTrue(rider.getHealth() < riderHealth, "setup: with pvp on, the same hit hurts the rider");
        helper.succeed();
    }
}
