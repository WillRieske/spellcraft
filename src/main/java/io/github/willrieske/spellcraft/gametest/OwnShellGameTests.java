package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.morph.Collecting;
import io.github.willrieske.spellcraft.morph.Shells;
import java.util.List;
import java.util.Objects;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.AttackRange;
import net.minecraft.world.item.component.PiercingWeapon;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A player's own shell is never in their way: their crosshair looks through it, and a blow they land on it does
 * nothing (Morph spec §6.22). The live crosshair is client code: {@code runData} proves that its Mixin applies, and the
 * tests here run vanilla's own searches with the filter the Mixin puts in.
 */
final class OwnShellGameTests {
    /** Ticks after which a dragon shell's parts sit where its tick puts them. */
    private static final int PARTS_PLACED = 3;

    /** A survival player's reach for blocks, the distance {@code LocalPlayer.pick} searches for entities too. */
    private static final double REACH = 4.5;

    private OwnShellGameTests() {}

    /** Registers every test of this class; {@code SpellcraftGameTests} calls it once. */
    static void registerAll() {
        add("the_riders_own_blow_does_nothing", OwnShellGameTests::theRidersOwnBlowDoesNothing);
        add(
                "the_riders_own_blow_on_its_dragon_does_nothing",
                OwnShellGameTests::theRidersOwnBlowOnItsDragonDoesNothing);
        add("the_riders_spear_spares_its_own_dragon", OwnShellGameTests::theRidersSpearSparesItsOwnDragon);
        add(
                "the_riders_own_arrow_still_hurts",
                helper -> theRidersOwnMissileStillHurts(
                        helper,
                        (level, rider) -> level.damageSources()
                                .arrow(new Arrow(level, rider, new ItemStack(Items.ARROW), null), rider)));
        add(
                "the_riders_own_potion_still_hurts",
                helper -> theRidersOwnMissileStillHurts(
                        helper,
                        (level, rider) -> level.damageSources()
                                .indirectMagic(
                                        new ThrownSplashPotion(level, rider, new ItemStack(Items.SPLASH_POTION)),
                                        rider)));
        add(
                "the_riders_own_tnt_still_hurts",
                helper -> theRidersOwnMissileStillHurts(
                        helper,
                        (level, rider) -> level.damageSources()
                                .explosion(
                                        new PrimedTnt(level, rider.getX(), rider.getY(), rider.getZ(), rider), rider)));
        looksThrough("iron_golem", EntityTypes.IRON_GOLEM);
        looksThrough("wolf", EntityTypes.WOLF);
        looksThrough("sulfur_cube", EntityTypes.SULFUR_CUBE);
        looksThrough("ender_dragon", EntityTypes.ENDER_DRAGON);
        add("the_rider_sees_the_cow_ahead", OwnShellGameTests::theRiderSeesTheCowAhead);
        add("a_spears_reach_looks_through_the_dragon", OwnShellGameTests::aSpearsReachLooksThroughTheDragon);
        add("another_player_still_sees_the_shell", OwnShellGameTests::anotherPlayerStillSeesTheShell);
        add("a_viewer_in_no_shell_keeps_the_filter", OwnShellGameTests::aViewerInNoShellKeepsTheFilter);
        add("the_rider_places_a_boat", OwnShellGameTests::theRiderPlacesABoat);
    }

    /** Registers {@code body} as the padded test {@code own_shell_<name>}, in the shared batch. */
    private static void add(String name, Consumer<GameTestHelper> body) {
        FangGameTests.addPadded(SHARED, "own_shell_" + name, body);
    }

    /**
     * When the rider of an iron golem shell attacks that shell, should cost the rider no health, and the shell should
     * neither flinch nor move.
     *
     * <p>Method under test: {@link Shells#onShellHurt}
     *
     * <p>Morph spec §6.22.
     */
    static void theRidersOwnBlowDoesNothing(GameTestHelper helper) {
        // Arrange
        IronGolem shell = MorphTestSupport.shell(helper, EntityTypes.IRON_GOLEM);
        ServerPlayer rider = ridden(helper, shell);

        // Act
        rider.attack(shell);

        // Assert
        helper.assertValueEqual(rider.getHealth(), 20.0F, "the rider's health");
        helper.assertValueEqual(shell.hurtTime, 0, "the shell's flinch");
        helper.assertTrue(shell.getDeltaMovement().equals(Vec3.ZERO), "the shell is not knocked back");
        helper.succeed();
    }

    /**
     * When the rider of a dragon shell attacks the dragon's body, should cost the rider no health. This is its own case
     * because {@code EnderDragon.hurt} takes a path of its own for a hit on a part, and answers "hit" even for a
     * canceled hit.
     *
     * <p>Method under test: {@link Shells#onShellHurt}
     *
     * <p>Morph spec §6.22.
     */
    static void theRidersOwnBlowOnItsDragonDoesNothing(GameTestHelper helper) {
        // Arrange
        EnderDragon shell = MorphTestSupport.shell(helper, EntityTypes.ENDER_DRAGON);
        ServerPlayer rider = ridden(helper, shell);
        EnderDragonPart body = shell.getSubEntities()[2];

        helper.startSequence()
                .thenExecuteAfter(PARTS_PLACED, () -> {
                    // Act
                    rider.attack(body);

                    // Assert
                    helper.assertValueEqual(rider.getHealth(), 20.0F, "the rider's health");
                })
                .thenSucceed();
    }

    /**
     * When the rider of a dragon shell looks straight down and stabs with a spear, should cost the rider no health. On
     * 26.4 vanilla already spares it ({@code PiercingWeapon.canHitEntity} asks {@code isPartOfSameEntityGraph}, and a
     * dragon part's graph root is its dragon's); the test guards that, and the refusal in {@code onShellHurt} backs it.
     *
     * <p>Method under test: {@link Shells#onShellHurt}, reached from {@code PiercingWeapon.attack}
     *
     * <p>Morph spec §6.22.
     */
    static void theRidersSpearSparesItsOwnDragon(GameTestHelper helper) {
        // Arrange
        EnderDragon shell = MorphTestSupport.shell(helper, EntityTypes.ENDER_DRAGON);
        ServerPlayer rider = ridden(helper, shell);
        ItemStack spear = new ItemStack(Items.IRON_SPEAR);
        PiercingWeapon weapon = Objects.requireNonNull(spear.get(DataComponents.PIERCING_WEAPON));
        GameTestSupport.hold(rider, spear);

        helper.startSequence()
                .thenExecuteAfter(PARTS_PLACED, () -> {
                    rider.setXRot(90.0F);
                    helper.assertTrue(
                            spearReach().getClosesetHit(rider, 1.0F, EntitySelector.CAN_BE_PICKED)
                                    instanceof EntityHitResult,
                            "setup: the spear's line meets the dragon");

                    // Act
                    weapon.attack(rider, EquipmentSlot.MAINHAND);

                    // Assert
                    helper.assertValueEqual(rider.getHealth(), 20.0F, "the rider's health");
                })
                .thenSucceed();
    }

    /**
     * When something the rider shot, threw or lit hits its shell for four, should cost the rider four health: it is not
     * a blow, and any player is hurt by their own.
     *
     * <p>Method under test: {@link Shells#onShellHurt}
     *
     * <p>Morph spec §6.15, §6.22.
     */
    private static void theRidersOwnMissileStillHurts(
            GameTestHelper helper, BiFunction<ServerLevel, ServerPlayer, DamageSource> source) {
        // Arrange
        IronGolem shell = MorphTestSupport.shell(helper, EntityTypes.IRON_GOLEM);
        ServerPlayer rider = ridden(helper, shell);

        // Act
        shell.hurtServer(helper.getLevel(), source.apply(helper.getLevel(), rider), 4.0F);

        // Assert
        helper.assertValueEqual(rider.getHealth(), 16.0F, "the rider's health: 20 - 4");
        helper.succeed();
    }

    /** Registers {@link #theRiderLooksThroughItsShell} for one kind, as {@code the_rider_looks_through_<name>}. */
    private static void looksThrough(String name, EntityType<? extends Mob> type) {
        add("the_rider_looks_through_" + name, helper -> theRiderLooksThroughItsShell(helper, type));
    }

    /** The iron spear's own reach, which the client's search uses in place of the player's. */
    private static AttackRange spearReach() {
        return Objects.requireNonNull(new ItemStack(Items.IRON_SPEAR).get(DataComponents.ATTACK_RANGE));
    }

    /**
     * When the rider of a shell looks in any direction with nothing else near, should find nothing, where vanilla's own
     * filter finds the shell (looking straight down, which meets a dragon's body too).
     *
     * <p>Method under test: {@link Shells#lookingThroughOwnShell}
     *
     * <p>Morph spec §6.22.
     */
    private static void theRiderLooksThroughItsShell(GameTestHelper helper, EntityType<? extends Mob> type) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, type);
        ServerPlayer rider = ridden(helper, shell);

        helper.startSequence()
                .thenExecuteAfter(PARTS_PLACED, () -> {
                    Entity control = picked(rider, EntitySelector.CAN_BE_PICKED, 90.0F, 0.0F);
                    helper.assertTrue(
                            control != null && shell.equals(Collecting.resolve(control)),
                            "setup: vanilla's filter finds the shell, got " + control);

                    // Act
                    Predicate<Entity> filter = Shells.lookingThroughOwnShell(rider, EntitySelector.CAN_BE_PICKED);

                    // Assert
                    for (int yaw = -180; yaw < 180; yaw += 30) {
                        for (int pitch = -90; pitch <= 90; pitch += 30) {
                            Entity found = picked(rider, filter, pitch, yaw);
                            helper.assertTrue(
                                    found == null, "nothing at pitch " + pitch + ", yaw " + yaw + ", got " + found);
                        }
                    }
                })
                .thenSucceed();
    }

    /**
     * When a cow stands in front of an iron golem shell, should find the cow.
     *
     * <p>Method under test: {@link Shells#lookingThroughOwnShell}
     *
     * <p>Morph spec §6.22.
     */
    static void theRiderSeesTheCowAhead(GameTestHelper helper) {
        // Arrange
        ServerPlayer rider = ridden(helper, MorphTestSupport.shell(helper, EntityTypes.IRON_GOLEM));
        Cow cow = MorphTestSupport.plain(helper, EntityTypes.COW);
        cow.setPos(rider.getEyePosition().add(0.0, -0.7, 2.0)); // its middle is level with the rider's eyes

        // Act
        Entity found = picked(rider, Shells.lookingThroughOwnShell(rider, EntitySelector.CAN_BE_PICKED), 0.0F, 0.0F);

        // Assert
        helper.assertTrue(cow.equals(found), "the rider points at the cow, got " + found);
        helper.succeed();
    }

    /**
     * When the rider of a dragon shell looks straight down with a spear's reach, should find no part of the dragon,
     * where vanilla's own filter finds one. This is the search {@code LocalPlayer} runs for an item with its own reach.
     *
     * <p>Method under test: {@link Shells#lookingThroughOwnShell}
     *
     * <p>Morph spec §6.22.
     */
    static void aSpearsReachLooksThroughTheDragon(GameTestHelper helper) {
        // Arrange
        ServerPlayer rider = ridden(helper, MorphTestSupport.shell(helper, EntityTypes.ENDER_DRAGON));
        AttackRange reach = spearReach();

        helper.startSequence()
                .thenExecuteAfter(PARTS_PLACED, () -> {
                    rider.setXRot(90.0F);
                    helper.assertTrue(
                            reach.getClosesetHit(rider, 1.0F, EntitySelector.CAN_BE_PICKED) instanceof EntityHitResult,
                            "setup: vanilla's filter finds the dragon");

                    // Act
                    Predicate<Entity> filter = Shells.lookingThroughOwnShell(rider, EntitySelector.CAN_BE_PICKED);

                    // Assert
                    helper.assertFalse(
                            reach.getClosesetHit(rider, 1.0F, filter) instanceof EntityHitResult,
                            "the spear's search finds no entity");
                })
                .thenSucceed();
    }

    /**
     * When another player looks at a shell, should find the shell: only its rider looks through it.
     *
     * <p>Method under test: {@link Shells#lookingThroughOwnShell}
     *
     * <p>Morph spec §6.22.
     */
    static void anotherPlayerStillSeesTheShell(GameTestHelper helper) {
        // Arrange
        IronGolem shell = MorphTestSupport.shell(helper, EntityTypes.IRON_GOLEM);
        ridden(helper, shell);
        ServerPlayer other = MorphTestSupport.player(helper);
        GameTestSupport.whenDone(helper, other::discard);
        MockPlayers.moveTo(helper, other, MorphTestSupport.HANG.add(0.0, 0.0, 3.0));

        // Act
        Entity found = picked(other, Shells.lookingThroughOwnShell(other, EntitySelector.CAN_BE_PICKED), 0.0F, 180.0F);

        // Assert
        helper.assertTrue(shell.equals(found), "the other player points at the shell, got " + found);
        helper.succeed();
    }

    /**
     * When the viewer is missing, or rides an ordinary mount, should give vanilla's filter back.
     *
     * <p>Method under test: {@link Shells#lookingThroughOwnShell}
     *
     * <p>Morph spec §6.22.
     */
    static void aViewerInNoShellKeepsTheFilter(GameTestHelper helper) {
        // Arrange
        Pig pig = MorphTestSupport.plain(helper, EntityTypes.PIG);
        ServerPlayer rider = MorphTestSupport.rider(helper, pig);
        Predicate<Entity> vanilla = EntitySelector.CAN_BE_PICKED;

        // Act & Assert
        helper.assertTrue(vanilla.equals(Shells.lookingThroughOwnShell(null, vanilla)), "no viewer");
        helper.assertTrue(vanilla.equals(Shells.lookingThroughOwnShell(rider, vanilla)), "a pig's rider");
        helper.succeed();
    }

    /**
     * When the rider of an iron golem shell uses a boat on a floor three blocks ahead, should place the boat: vanilla
     * places none while the player's eyes are inside an entity.
     *
     * <p>Method under test: {@code OwnShellBoatMixin}
     *
     * <p>Morph spec §6.22.
     */
    static void theRiderPlacesABoat(GameTestHelper helper) {
        // Arrange: the floor's top is level with the shell's feet
        ServerPlayer rider = ridden(helper, MorphTestSupport.shell(helper, EntityTypes.IRON_GOLEM));
        BlockPos below = BlockPos.containing(MorphTestSupport.HANG).below();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = 2; dz <= 4; dz++) {
                helper.setBlock(below.offset(dx, 0, dz), Blocks.STONE);
            }
        }
        Vec3 spot = helper.absoluteVec(MorphTestSupport.HANG.add(0.0, 0.0, 3.0));
        Vec3 look = spot.subtract(rider.getEyePosition());
        rider.setYRot(0.0F);
        rider.setXRot((float) Math.toDegrees(Math.atan2(-look.y, look.z)));
        GameTestSupport.hold(rider, new ItemStack(Items.OAK_BOAT));

        // Act
        GameTestSupport.useHeldViaServer(rider);

        // Assert
        List<AbstractBoat> boats =
                helper.getLevel().getEntitiesOfClass(AbstractBoat.class, new AABB(spot, spot).inflate(1.0));
        GameTestSupport.whenDone(helper, () -> boats.forEach(Entity::discard));
        helper.assertValueEqual(boats.size(), 1, "the number of boats placed");
        helper.succeed();
    }

    /**
     * What {@code viewer} points at, by the search {@code LocalPlayer.pick} runs when no block is near.
     *
     * @param viewer whose eyes the search starts at
     * @param filter what can be picked
     * @param pitch the look's pitch (90 is straight down)
     * @param yaw the look's yaw (0 is south)
     * @return the entity, or null
     */
    private static @Nullable Entity picked(ServerPlayer viewer, Predicate<Entity> filter, float pitch, float yaw) {
        Vec3 eyes = viewer.getEyePosition();
        Vec3 reach = Vec3.directionFromRotation(pitch, yaw).scale(REACH);
        AABB box = viewer.getBoundingBox().expandTowards(reach).inflate(1.0);
        EntityHitResult hit =
                ProjectileUtil.getEntityHitResult(viewer, eyes, eyes.add(reach), box, filter, REACH * REACH);
        return hit == null ? null : hit.getEntity();
    }

    /** A survival player inside {@code shell}, with its eyes already at the shell's eyes (its tick would do that). */
    private static ServerPlayer ridden(GameTestHelper helper, Mob shell) {
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        rider.refreshDimensions();
        shell.positionRider(rider);
        return rider;
    }
}
