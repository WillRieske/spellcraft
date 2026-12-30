package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.spell.rules.MorphMovement;
import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation;
import net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation;

/** That no mob that flies or swims is missing from the movement table (Morph Movement spec §16). */
final class ShellMovementTableGameTests {
    /**
     * Every vanilla mob of 26.4.1. A new one fails the test until somebody sorts it: does it fly or swim? Then it needs a
     * row in {@link MorphMovement}; add it here in either case.
     */
    private static final Set<String> SORTED =
            Arrays.stream("""
            allay armadillo axolotl bat bee blaze bogged breeze camel camel_husk cat cave_spider chicken cod copper_golem
            cow creaking creeper dolphin donkey drowned elder_guardian ender_dragon enderman endermite evoker fox frog
            frostbite ghast giant glow_squid goat guardian happy_ghast hoglin horse husk illusioner iron_golem llama
            magma_cube mooshroom mule nautilus ocelot panda parched parrot phantom pig piglin piglin_brute pillager
            polar_bear pufferfish rabbit ravager salmon sheep shulker silverfish skeleton skeleton_horse slime sniffer
            snow_golem spider squid stray strider sulfur_cube tadpole trader_llama tropical_fish turtle vex villager
            vindicator wandering_trader warden witch wither wither_skeleton wolf zoglin zombie zombie_horse
            zombie_nautilus zombie_villager zombified_piglin
            """.strip().split("\\s+")).collect(Collectors.toUnmodifiableSet());

    private ShellMovementTableGameTests() {}

    /** Registers the test; {@code SpellcraftGameTests} calls it once. */
    static void registerAll() {
        SpellcraftGameTests.add(
                SHARED, "shell_movement_table_is_complete", ShellMovementTableGameTests::theTableIsComplete);
    }

    /**
     * When every vanilla mob is built, should each be known, and each that steers through the air, has a flying speed or
     * finds its way through water be in the table.
     *
     * <p>Method under test: {@link MorphMovement#of}
     *
     * <p>Morph Movement spec §16.
     */
    static void theTableIsComplete(GameTestHelper helper) {
        // Arrange
        Set<String> found = new TreeSet<>();
        Set<String> missing = new TreeSet<>();

        // Act
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            String id = EntityType.getKey(type).toString();
            if (id.startsWith("minecraft:")
                    && DefaultAttributes.hasSupplier(type)
                    && type.create(helper.getLevel(), EntitySpawnReason.MOB_SUMMONED) instanceof Mob mob) {
                found.add(EntityType.getKey(type).getPath());
                boolean flies = mob.getMoveControl() instanceof FlyingMoveControl
                        || mob.getAttributes().hasAttribute(Attributes.FLYING_SPEED);
                boolean swims = mob.getNavigation() instanceof WaterBoundPathNavigation
                        || mob.getNavigation() instanceof AmphibiousPathNavigation;
                if ((flies || swims) && MorphMovement.of(id).isEmpty()) {
                    missing.add(id);
                }
            }
        }

        // Assert
        helper.assertValueEqual(found, new TreeSet<>(SORTED), "the vanilla mobs");
        helper.assertTrue(missing.isEmpty(), "flies or swims and has no row: " + missing);
        helper.succeed();
    }
}
