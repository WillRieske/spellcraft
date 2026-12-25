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
 * @param baby whether the shape is a baby
 * @param extra the gear in the extra slots, by {@link ExtraGear} slot
 * @param angle degrees from straight ahead of the mob to the camera
 * @param height how far the camera is above the mob's middle, in lengths of the mob's longest side
 * @param distance the camera's distance, in the same lengths
 * @param inventory whether to show the inventory screen instead of the world
 * @param walking whether to walk and nod, and take several frames a few ticks apart, all in the one file
 */
record Scene(
        String name,
        EntityType<?> kind,
        boolean baby,
        Map<Integer, Item> extra,
        float angle,
        float height,
        float distance,
        boolean inventory,
        boolean walking) {
    /** What a choice starts with for a baby. */
    private static final String BABY = "baby_";

    /** What a choice starts with for a walk; it comes before {@link #BABY}. */
    private static final String WALKING = "walking_";

    /** The ordinary gear of every scene, in colors that can be told apart on a gray or a brown mob. */
    static final Map<EquipmentSlot, Item> GEAR = Map.of(
            EquipmentSlot.HEAD, Items.GOLDEN_HELMET,
            EquipmentSlot.CHEST, Items.DIAMOND_CHESTPLATE,
            EquipmentSlot.LEGS, Items.GOLDEN_LEGGINGS,
            EquipmentSlot.MAINHAND, Items.DIAMOND_SWORD);

    private static final Map<Integer, Item> WOLF_ARMOR = Map.of(ExtraGear.MATCHING, Items.WOLF_ARMOR);

    /** The documentation's pictures; the names are also in {@code build.gradle}. */
    private static final List<Scene> DOCUMENTATION = List.of(
            new Scene("wolf", EntityTypes.WOLF, false, WOLF_ARMOR, 40, 0.35F, 2.4F, false, false),
            new Scene(
                    "horse",
                    EntityTypes.HORSE,
                    false,
                    Map.of(ExtraGear.MATCHING, Items.IRON_HORSE_ARMOR),
                    40,
                    0.35F,
                    2.6F,
                    false,
                    false),
            new Scene("zombie", EntityTypes.ZOMBIE, false, Map.of(), 30, 0.35F, 1.7F, false, false),
            new Scene("wolf-walking", EntityTypes.WOLF, false, WOLF_ARMOR, 80, 0.1F, 2.2F, false, true),
            new Scene(
                    "wither",
                    EntityTypes.WITHER,
                    false,
                    Map.of(ExtraGear.RIGHT_HELMET, Items.IRON_HELMET, ExtraGear.LEFT_HELMET, Items.DIAMOND_HELMET),
                    25,
                    0.35F,
                    1.6F,
                    false,
                    false),
            // From below its middle: the item hangs under the jaw.
            new Scene("ender-dragon", EntityTypes.ENDER_DRAGON, false, Map.of(), 40, -0.1F, 1.1F, false, false),
            new Scene("inventory", EntityTypes.WOLF, false, WOLF_ARMOR, 0, 0.35F, 3, true, false));

    /**
     * The scenes of this run: one of each kind that {@code -PpictureKinds} names ({@code nautilus@150@-0.2} puts the camera
     * 150 degrees from the front and 0.2 lengths of the mob below its middle; {@code baby_cow} is a calf;
     * {@code walking_cow} is nine frames of a walk), or else the documentation's.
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
        boolean walking = parts[0].startsWith(WALKING);
        String path = walking ? parts[0].substring(WALKING.length()) : parts[0];
        float angle = parts.length > 1 ? Float.parseFloat(parts[1]) : 40;
        float height = parts.length > 2 ? Float.parseFloat(parts[2]) : 0.35F;
        boolean baby = path.startsWith(BABY);
        EntityType<?> kind = BuiltInRegistries.ENTITY_TYPE
                .getOptional(Identifier.withDefaultNamespace(baby ? path.substring(BABY.length()) : path))
                .orElseThrow(() -> new IllegalArgumentException("No such kind: " + path));
        // A dragon fills far less than its box: nearer, or it is a speck. A baby's head reaches above its box.
        float distance = kind.equals(EntityTypes.ENDER_DRAGON) ? 1.1F : baby ? 3.4F : 2.2F;
        return new Scene(choice.replace('@', '_'), kind, baby, Map.of(), angle, height, distance, false, walking);
    }
}
