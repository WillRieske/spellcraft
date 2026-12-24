package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.morph.Shells;
import java.util.Objects;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.PiercingWeapon;
import net.minecraft.world.phys.Vec3;

/**
 * A player's own shell is never in their way: their crosshair looks through it, and a blow they land on it does
 * nothing (Morph spec §6.22). The live crosshair is client code: {@code runData} proves that its Mixin applies, and the
 * tests here run vanilla's own searches with the filter the Mixin puts in.
 */
final class OwnShellGameTests {
    /** Ticks after which a dragon shell's parts sit where its tick puts them. */
    private static final int PARTS_PLACED = 3;

    private OwnShellGameTests() {}

    /** Registers every test of this class; {@code SpellcraftGameTests} calls it once. */
    static void registerAll() {
        add("the_riders_own_blow_does_nothing", OwnShellGameTests::theRidersOwnBlowDoesNothing);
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

    /** A survival player inside {@code shell}, with its eyes already at the shell's eyes (its tick would do that). */
    private static ServerPlayer ridden(GameTestHelper helper, Mob shell) {
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        rider.refreshDimensions();
        shell.positionRider(rider);
        return rider;
    }
}
