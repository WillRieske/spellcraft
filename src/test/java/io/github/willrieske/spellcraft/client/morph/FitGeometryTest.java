package io.github.willrieske.spellcraft.client.morph;

import static org.assertj.core.api.Assertions.assertThat;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.willrieske.spellcraft.client.morph.GearAnchors.Anchor;
import io.github.willrieske.spellcraft.spell.rules.ArmorFit;
import io.github.willrieske.spellcraft.spell.rules.ArmorFit.Box;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Tests that {@link KindFits} gives no kind a held-item spot inside another part of its model or away from it, and no
 * helmet that is mostly around air. A new kind of a new Minecraft version is tested without a change here. The first pictures of the gear (2026-12-24) showed
 * both mistakes: a horse's item was in its snout, a llama's hung in the air. It is stricter than needed on purpose: a
 * kind that holds things in its arms never uses the spot, but which do is known only to the renderers, which a unit test
 * cannot build. Morph Part 4 spec §6 (Held items, 4).
 */
class FitGeometryTest {
    /** How far from the nearest cube the spot may be, in pixels for an item of scale 1: the item still touches. */
    private static final float FARTHEST = 3.0F;

    /** How far another cube may reach past the spot, in pixels: a villager's nose reaches 2. */
    private static final float DEEPEST = 3.0F;

    /** How far ahead of the spot to look, in pixels. */
    private static final float AHEAD = 14.0F;

    private static final float STEP = 0.5F;

    /** Points on each axis of a helmet's box. */
    private static final int SAMPLES = 8;

    /** A point this near to a cube, in pixels, counts as inside it. */
    private static final float TOUCHING = 0.01F;

    /** The least share of a helmet's box that the model must fill. Horns and ears leave the cows near a half. */
    private static final float LEAST_FILLED = 0.4F;

    /** Kinds with no head part, which wear the helmet over their whole tapering body (Morph Part 4 spec §6). */
    private static final Set<String> HELMET_OVER_ALL = Set.of("silverfish");

    private static final float PIXELS_PER_BLOCK = 16.0F;

    /** Main layers that are no mob's own model: things, projectiles, and models drawn over a mob. */
    private static final Set<String> NO_MOBS = Set.of(
            "armor_stand",
            "armor_stand_small",
            "arrow",
            "copper_golem_running",
            "copper_golem_sitting",
            "copper_golem_star",
            "decorated_pot_sides",
            "bee_stinger",
            "book",
            "decorated_pot_base",
            "elytra",
            "elytra_baby",
            "evoker_fangs",
            "end_crystal",
            "horse_armor",
            "llama_spit",
            "nautilus_armor",
            "shield",
            "standing_banner",
            "trident",
            "undead_horse_armor",
            "zombie_nautilus_coral");

    /** Kinds whose item Minecraft draws itself, elsewhere ({@link HeldRule#VANILLA}). */
    private static final Set<String> VANILLA_DRAWS = Set.of("dolphin", "dolphin_baby");

    /** A blaze's rods circle its body, and so pass in front of its item. */
    private static final Set<String> PARTS_THAT_PASS = Set.of("blaze");

    /** The models to test: every main layer but the exceptions. */
    private static List<ModelLayerLocation> mobs() {
        return BakedModels.ROOTS.keySet().stream()
                .filter(layer -> layer.layer().equals("main"))
                .filter(layer -> !layer.model().getPath().contains("boat/"))
                .filter(layer -> Stream.of(NO_MOBS, VANILLA_DRAWS, PARTS_THAT_PASS)
                        .noneMatch(names -> names.contains(layer.model().getPath())))
                .filter(layer -> GearAnchors.of(BakedModels.bake(layer)) != null)
                .toList();
    }

    private static KindFits.Outfit outfit(ModelLayerLocation layer) {
        String kind = layer.model().getPath().replace("_baby", "");
        KindFits.Row row = KindFits.table().getOrDefault(kind, KindFits.Row.NONE);
        return KindFits.outfit(row, BakedModels.anchors(layer), false);
    }

    /** A point of the root's space: the middle of the box's bottom front edge, moved forward and up in the part. */
    private static Vector3f spot(ModelPart root, Anchor mouth, float forward, float up) {
        PoseStack stack = new PoseStack();
        mouth.enter(root, stack);
        Box box = mouth.box();
        return stack.last()
                .pose()
                .transformPosition(
                        (box.minX() + box.maxX()) / 2.0F / PIXELS_PER_BLOCK,
                        (box.maxY() - up) / PIXELS_PER_BLOCK,
                        (box.minZ() - forward) / PIXELS_PER_BLOCK,
                        new Vector3f());
    }

    /** The distance in pixels from a point of the root's space to the nearest cube, 0 inside one. */
    private static float distance(ModelPart root, Vector3f point) {
        float[] nearest = {Float.POSITIVE_INFINITY};
        root.visit(new PoseStack(), (pose, path, index, cube) -> {
            Vector3f at = new Matrix4f(pose.pose())
                    .invert()
                    .transformPosition(point, new Vector3f())
                    .mul(PIXELS_PER_BLOCK);
            Vector3f outside = new Vector3f(
                    Math.max(0.0F, Math.max(cube.minX - at.x, at.x - cube.maxX)),
                    Math.max(0.0F, Math.max(cube.minY - at.y, at.y - cube.maxY)),
                    Math.max(0.0F, Math.max(cube.minZ - at.z, at.z - cube.maxZ)));
            nearest[0] = Math.min(nearest[0], outside.length());
        });
        return nearest[0];
    }

    /** The share of the helmet's box that some cube of the model fills, from points spread evenly through it. */
    private static float filled(ModelPart root, Anchor head) {
        PoseStack stack = new PoseStack();
        head.enter(root, stack);
        Box box = head.box();
        int inside = 0;
        for (int point = 0; point < SAMPLES * SAMPLES * SAMPLES; point++) {
            Vector3f at = stack.last()
                    .pose()
                    .transformPosition(
                            between(box.minX(), box.maxX(), point % SAMPLES),
                            between(box.minY(), box.maxY(), point / SAMPLES % SAMPLES),
                            between(box.minZ(), box.maxZ(), point / SAMPLES / SAMPLES),
                            new Vector3f());
            if (distance(root, at) < TOUCHING) {
                inside++;
            }
        }
        return (float) inside / (SAMPLES * SAMPLES * SAMPLES);
    }

    private static float between(float min, float max, int step) {
        return (min + (max - min) * (step + 0.5F) / SAMPLES) / PIXELS_PER_BLOCK;
    }

    @Nested
    class Outfit {
        /**
         * When any mob's model is fitted, should the held item's spot touch the model, and not hang in the air.
         *
         * <p>Method under test: {@link KindFits#outfit}
         */
        @Test
        void noHeldItemHangsInTheAir() {
            // Arrange
            Map<String, Float> hanging = new TreeMap<>();

            // Act
            for (ModelLayerLocation layer : mobs()) {
                ModelPart root = BakedModels.bake(layer);
                Anchor mouth = outfit(layer).mouth();
                float gap = distance(root, spot(root, mouth, 0.0F, 0.0F)) / ArmorFit.itemScale(mouth.box());
                if (gap > FARTHEST) {
                    hanging.put(layer.toString(), gap);
                }
            }

            // Assert
            assertThat(hanging)
                    .as("the models the item hangs away from, and how far")
                    .isEmpty();
        }

        /**
         * When any mob's model is fitted, should no part of it reach far ahead of the held item's spot: the item would
         * be inside that part.
         *
         * <p>Method under test: {@link KindFits#outfit}
         */
        @Test
        void noHeldItemIsBuriedInTheModel() {
            // Arrange
            Map<String, Float> buried = new TreeMap<>();

            // Act
            for (ModelLayerLocation layer : mobs()) {
                ModelPart root = BakedModels.bake(layer);
                Anchor mouth = outfit(layer).mouth();
                // A nautilus swims shell first: past its mouth is backward.
                float outward = layer.model().getPath().contains("nautilus") ? -1.0F : 1.0F;
                for (float forward = STEP; forward <= AHEAD; forward += STEP) {
                    if (forward > DEEPEST && distance(root, spot(root, mouth, forward * outward, STEP)) == 0.0F) {
                        buried.putIfAbsent(layer.toString(), forward);
                    }
                }
            }

            // Assert
            assertThat(buried)
                    .as("the models that reach over the item, and where that begins")
                    .isEmpty();
        }

        /**
         * When any mob's model is fitted, should the helmet's box hold mostly model: a box around horns, a beard, a
         * snout or a lightning rod is mostly air, and a helmet on it hangs beside the head.
         *
         * <p>Method under test: {@link KindFits#outfit}
         */
        @Test
        void noHelmetHangsAroundAir() {
            // Arrange
            Map<String, Float> airy = new TreeMap<>();

            // Act
            for (ModelLayerLocation layer : mobs()) {
                String kind = layer.model().getPath();
                if (HELMET_OVER_ALL.contains(kind)) {
                    continue;
                }
                float share = filled(BakedModels.bake(layer), outfit(layer).head());
                if (share < LEAST_FILLED) {
                    airy.put(kind, share);
                }
            }

            // Assert
            assertThat(airy)
                    .as("the models whose helmet is mostly around air, and the share that is filled")
                    .isEmpty();
        }

        /**
         * When the models to test are listed, should the kinds the pictures showed wrong be among them, so a renamed
         * layer cannot empty the test.
         *
         * <p>Method under test: {@link KindFits#outfit}
         */
        @Test
        void theListHoldsTheKindsThatWereWrong() {
            assertThat(mobs().stream().map(layer -> layer.model().getPath()))
                    .contains(
                            "horse",
                            "llama",
                            "camel",
                            "nautilus",
                            "ender_dragon",
                            "cow",
                            "goat",
                            "creaking",
                            "copper_golem");
        }
    }
}
