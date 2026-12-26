package io.github.willrieske.spellcraft.pictures;

import io.github.willrieske.spellcraft.morph.ExtraGear;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * One picture: a shape in the test gear, and where the camera stands.
 *
 * @param name the file name, without its ending
 * @param kind the shape
 * @param baby whether the shape is a baby
 * @param extra the gear in the extra slots, by {@link ExtraGear} slot
 * @param angle degrees from straight ahead of the mob to the camera
 * @param height how far the camera is above the mob's middle, in lengths of the mob's longest side
 * @param distance the camera's distance, in the same lengths
 * @param show what the picture shows
 */
record Scene(
        String name,
        EntityType<?> kind,
        boolean baby,
        Map<Integer, Item> extra,
        float angle,
        float height,
        float distance,
        Show show) {
    /**
     * What a picture shows. A screen has the size of its panel plus a small margin, in scaled pixels: for the page and the
     * library, {@code WIDTH} and {@code HEIGHT} of {@code MorphInfoScreen} and {@code MorphLibraryScreen} plus 4. Change
     * them together.
     */
    enum Show {
        /** The mob, standing still. */
        STILL(0, 0),
        /** The mob, walking and nodding: several frames a few ticks apart, all in the one file. */
        WALK(0, 0),
        /** The inventory screen in place of the world. */
        INVENTORY(180, 172),
        /** The library's page about a zombie, which the player has. */
        PAGE(252, 226),
        /** The library's page about a ghast, which the player does not have. */
        HINTS(252, 226),
        /** The Morph Library. */
        LIBRARY(199, 132);

        final int width;
        final int height;

        Show(int width, int height) {
            this.width = width;
            this.height = height;
        }

        /** Whether a screen is shown in place of the world. */
        boolean isScreen() {
            return width > 0;
        }
    }

    /** The ordinary gear of every scene, in colors that can be told apart on a gray or a brown mob. */
    static final Map<EquipmentSlot, Item> GEAR = Map.of(
            EquipmentSlot.HEAD, Items.GOLDEN_HELMET,
            EquipmentSlot.CHEST, Items.DIAMOND_CHESTPLATE,
            EquipmentSlot.LEGS, Items.GOLDEN_LEGGINGS,
            EquipmentSlot.MAINHAND, Items.DIAMOND_SWORD);

    private static final Map<Integer, Item> WOLF_ARMOR = Map.of(ExtraGear.MATCHING, Items.WOLF_ARMOR);

    /** The documentation's pictures. */
    private static final List<Scene> DOCUMENTATION = List.of(
            adult("wolf", EntityTypes.WOLF, WOLF_ARMOR, 40, 0.35F, 2.4F, Show.STILL),
            adult(
                    "horse",
                    EntityTypes.HORSE,
                    Map.of(ExtraGear.MATCHING, Items.IRON_HORSE_ARMOR),
                    40,
                    0.35F,
                    2.6F,
                    Show.STILL),
            adult("zombie", EntityTypes.ZOMBIE, Map.of(), 30, 0.35F, 1.7F, Show.STILL),
            adult("wolf-walking", EntityTypes.WOLF, WOLF_ARMOR, 80, 0.1F, 2.2F, Show.WALK),
            adult(
                    "wither",
                    EntityTypes.WITHER,
                    Map.of(ExtraGear.RIGHT_HELMET, Items.IRON_HELMET, ExtraGear.LEFT_HELMET, Items.DIAMOND_HELMET),
                    25,
                    0.35F,
                    1.6F,
                    Show.STILL),
            // From below its middle: the item hangs under the jaw.
            adult("ender-dragon", EntityTypes.ENDER_DRAGON, Map.of(), 40, -0.1F, 1.1F, Show.STILL),
            adult("inventory", EntityTypes.WOLF, WOLF_ARMOR, 0, 0.35F, 3, Show.INVENTORY),
            adult("page", EntityTypes.WOLF, WOLF_ARMOR, 0, 0.35F, 3, Show.PAGE),
            adult("page-hints", EntityTypes.WOLF, WOLF_ARMOR, 0, 0.35F, 3, Show.HINTS),
            adult("library", EntityTypes.WOLF, WOLF_ARMOR, 0, 0.35F, 3, Show.LIBRARY));

    /**
     * The scenes of this run: those that {@code -PpictureKinds} names ({@link Choice}), or else the documentation's.
     *
     * @return the scenes, in the order to take them
     * @throws IllegalArgumentException if an entry cannot be read or names no kind to morph into
     */
    static List<Scene> ofThisRun() {
        String entries = System.getProperty("spellcraft.pictures.kinds", "");
        return entries.isEmpty()
                ? DOCUMENTATION
                : Choice.parseAll(entries).stream().map(Scene::of).toList();
    }

    /**
     * How far above the ground the shape hangs. A dragon's head droops below its feet: on the ground the jaw, and the
     * item under it, would be in the sand.
     *
     * @return the height in blocks
     */
    double lift() {
        return kind.equals(EntityTypes.ENDER_DRAGON) ? 5 : 0;
    }

    private static Scene adult(
            String name,
            EntityType<?> kind,
            Map<Integer, Item> extra,
            float angle,
            float height,
            float distance,
            Show show) {
        return new Scene(name, kind, false, extra, angle, height, distance, show);
    }

    private static Scene of(Choice choice) {
        EntityType<?> kind = BuiltInRegistries.ENTITY_TYPE
                .getOptional(Identifier.withDefaultNamespace(choice.kind()))
                .orElseThrow(() -> new IllegalArgumentException("pictureKinds names " + choice.kind()
                        + ", and Minecraft has no such mob. Use the id without minecraft:"));
        // A dragon fills far less than its box: nearer, or it is a speck. A baby's head reaches above its box.
        float distance = kind.equals(EntityTypes.ENDER_DRAGON) ? 1.1F : choice.baby() ? 4.4F : 2.2F;
        return new Scene(
                choice.name(),
                kind,
                choice.baby(),
                Map.of(),
                choice.angle(),
                choice.height(),
                distance,
                choice.walking() ? Show.WALK : Show.STILL);
    }
}
