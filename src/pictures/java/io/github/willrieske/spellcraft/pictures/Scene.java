package io.github.willrieske.spellcraft.pictures;

import io.github.willrieske.spellcraft.client.morph.MorphInfoScreen;
import io.github.willrieske.spellcraft.client.morph.MorphLibraryScreen;
import io.github.willrieske.spellcraft.morph.ExtraGear;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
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
 * @param scrollRows for the library's check scenes, how many rows the grid is scrolled down before the picture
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
        int scrollRows,
        Show show) {
    /** The margin around a screen's panel in its picture, in scaled pixels. */
    static final int MARGIN = 4;

    /** What a picture shows. A screen has the size of its panel plus {@link #MARGIN}, in scaled pixels. */
    enum Show {
        /** The mob, standing still. */
        STILL(0, 0),
        /** The mob, walking and nodding: several frames a few ticks apart, all in the one file. */
        WALK(0, 0),
        /** The inventory screen in place of the world. */
        INVENTORY(180, 172),
        /** The library's page about a zombie, which the player has. */
        PAGE(MorphInfoScreen.WIDTH + MARGIN, MorphInfoScreen.HEIGHT + MARGIN),
        /** The page about a bee, which flies. */
        FLYER_PAGE(MorphInfoScreen.WIDTH + MARGIN, MorphInfoScreen.HEIGHT + MARGIN),
        /** The page about a cod, which swims. */
        SWIMMER_PAGE(MorphInfoScreen.WIDTH + MARGIN, MorphInfoScreen.HEIGHT + MARGIN),
        /** The library's page about a ghast, which the player does not have. */
        HINTS(MorphInfoScreen.WIDTH + MARGIN, MorphInfoScreen.HEIGHT + MARGIN),
        /** The Morph Library. */
        LIBRARY(MorphLibraryScreen.WIDTH + MARGIN, MorphLibraryScreen.HEIGHT + MARGIN),
        /**
         * The Morph Library with every kind owned, scrolled down, to check that every kind draws. A check, not
         * documentation.
         */
        CHECK_LIBRARY(MorphLibraryScreen.WIDTH + MARGIN, MorphLibraryScreen.HEIGHT + MARGIN);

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

        /**
         * Whether the mouse is moved to the corner first, so that no square or button shows a hover tooltip. The
         * inventory keeps the mouse where it was: its doll follows the mouse, and its picture stays as committed.
         */
        boolean parksTheMouse() {
            return isScreen() && this != INVENTORY;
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
            adult("page-flyer", EntityTypes.WOLF, WOLF_ARMOR, 0, 0.35F, 3, Show.FLYER_PAGE),
            adult("page-swimmer", EntityTypes.WOLF, WOLF_ARMOR, 0, 0.35F, 3, Show.SWIMMER_PAGE),
            adult("page-hints", EntityTypes.WOLF, WOLF_ARMOR, 0, 0.35F, 3, Show.HINTS),
            adult("library", EntityTypes.WOLF, WOLF_ARMOR, 0, 0.35F, 3, Show.LIBRARY));

    /** The rows the library shows at once; each check scrolls this many rows further. */
    static final int ROWS_SHOWN = 5;

    /** How many check scenes there are; each shows {@link #ROWS_SHOWN} rows. */
    static final int CHECK_COUNT = 3;

    /**
     * The checks of a documentation run: the library with every kind owned (and a zombie with a visible custom name),
     * scrolled through all its rows, so that every collectable kind is built and drawn once. They are saved as
     * {@code check-library-N.png} and are not documentation.
     */
    private static final List<Scene> CHECKS = List.of(
            check("check-library-1", 0),
            check("check-library-2", ROWS_SHOWN),
            check("check-library-3", 2 * ROWS_SHOWN));

    /**
     * The scenes of this run: those that {@code -PpictureKinds} names ({@link Choice}), or else the documentation's and
     * then the checks.
     *
     * @return the scenes, in the order to take them
     * @throws IllegalArgumentException if an entry cannot be read or names no kind to morph into
     */
    static List<Scene> ofThisRun() {
        String entries = System.getProperty("spellcraft.pictures.kinds", "");
        return entries.isEmpty()
                ? Stream.concat(DOCUMENTATION.stream(), CHECKS.stream()).toList()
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
        return new Scene(name, kind, false, extra, angle, height, distance, 0, show);
    }

    private static Scene check(String name, int scrollRows) {
        return new Scene(name, EntityTypes.WOLF, false, Map.of(), 0, 0.35F, 3, scrollRows, Show.CHECK_LIBRARY);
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
                0,
                choice.walking() ? Show.WALK : Show.STILL);
    }
}
