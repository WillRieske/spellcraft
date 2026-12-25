package io.github.willrieske.spellcraft.pictures;

import io.github.willrieske.spellcraft.morph.ExtraGear;
import java.util.Arrays;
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
 * @param extra the gear in the extra slots, by {@link ExtraGear} slot
 * @param angle degrees from straight ahead of the mob to the camera
 * @param height how far the camera is above the mob's middle, in lengths of the mob's longest side
 * @param distance the camera's distance, in the same lengths
 * @param inventory whether to show the inventory screen instead of the world
 */
record Scene(
        String name,
        EntityType<?> kind,
        Map<Integer, Item> extra,
        float angle,
        float height,
        float distance,
        boolean inventory) {
    /** The ordinary gear of every scene, in colors that can be told apart on a gray or a brown mob. */
    static final Map<EquipmentSlot, Item> GEAR = Map.of(
            EquipmentSlot.HEAD, Items.GOLDEN_HELMET,
            EquipmentSlot.CHEST, Items.DIAMOND_CHESTPLATE,
            EquipmentSlot.LEGS, Items.GOLDEN_LEGGINGS,
            EquipmentSlot.MAINHAND, Items.DIAMOND_SWORD);

    private static final Map<Integer, Item> WOLF_ARMOR = Map.of(ExtraGear.MATCHING, Items.WOLF_ARMOR);

    /** The documentation's pictures; the names are also in {@code build.gradle}. */
    private static final List<Scene> DOCUMENTATION = List.of(
            new Scene("wolf", EntityTypes.WOLF, WOLF_ARMOR, 40, 0.35F, 2.4F, false),
            new Scene(
                    "horse",
                    EntityTypes.HORSE,
                    Map.of(ExtraGear.MATCHING, Items.IRON_HORSE_ARMOR),
                    40,
                    0.35F,
                    2.6F,
                    false),
            new Scene("zombie", EntityTypes.ZOMBIE, Map.of(), 30, 0.35F, 1.7F, false),
            new Scene(
                    "wither",
                    EntityTypes.WITHER,
                    Map.of(ExtraGear.RIGHT_HELMET, Items.IRON_HELMET, ExtraGear.LEFT_HELMET, Items.DIAMOND_HELMET),
                    25,
                    0.35F,
                    1.6F,
                    false),
            // From below its middle: the item hangs under the jaw.
            new Scene("ender-dragon", EntityTypes.ENDER_DRAGON, Map.of(), 40, -0.1F, 1.1F, false),
            new Scene("inventory", EntityTypes.WOLF, WOLF_ARMOR, 0, 0.35F, 3, true));

    /**
     * The scenes of this run: one of each kind that {@code -PpictureKinds} names ({@code nautilus@150@-0.2} puts the camera
     * 150 degrees from the front and 0.2 lengths of the mob below its middle), or else the documentation's.
     *
     * @return the scenes, in the order to take them; two neighbors must not share a kind, because a request for the
     *     present shape is ignored
     */
    static List<Scene> ofThisRun() {
        String kinds = System.getProperty("spellcraft.pictures.kinds", "");
        if (kinds.isEmpty()) {
            return DOCUMENTATION;
        }
        return Arrays.stream(kinds.split(",", -1)).map(Scene::plain).toList();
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

    private static Scene plain(String choice) {
        String[] parts = choice.split("@", -1);
        String path = parts[0];
        float angle = parts.length > 1 ? Float.parseFloat(parts[1]) : 40;
        float height = parts.length > 2 ? Float.parseFloat(parts[2]) : 0.35F;
        EntityType<?> kind = BuiltInRegistries.ENTITY_TYPE
                .getOptional(Identifier.withDefaultNamespace(path))
                .orElseThrow(() -> new IllegalArgumentException("No such kind: " + path));
        // A dragon is far larger than its box is tall: nearer, or it is a speck.
        float distance = kind.equals(EntityTypes.ENDER_DRAGON) ? 1.1F : 2.2F;
        return new Scene(choice.replace('@', '_'), kind, Map.of(), angle, height, distance, false);
    }
}
