package io.github.willrieske.spellcraft.client.morph;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.willrieske.spellcraft.spell.rules.ArmorFit;
import io.github.willrieske.spellcraft.spell.rules.ArmorFit.Box;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.model.animal.wolf.AdultWolfModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.WolfRenderState;
import org.joml.Vector3f;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Tests for {@link GearAnchors}, on the real vanilla models baked without a graphics device. Morph Part 4 spec §6. */
class GearAnchorsTest {
    private static final float PIXEL_TOLERANCE = 0.001F;

    private static void assertBox(Box actual, float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
        assertThat(new float[] {actual.minX(), actual.minY(), actual.minZ(), actual.maxX(), actual.maxY(), actual.maxZ()
                })
                .containsExactly(new float[] {minX, minY, minZ, maxX, maxY, maxZ}, within(PIXEL_TOLERANCE));
    }

    private static boolean finite(ArmorFit.Placement p) {
        return Float.isFinite(p.scaleX())
                && Float.isFinite(p.scaleY())
                && Float.isFinite(p.scaleZ())
                && Float.isFinite(p.shiftX())
                && Float.isFinite(p.shiftY())
                && Float.isFinite(p.shiftZ());
    }

    /** Every part's pose, as numbers, in the order of {@code getAllParts}. */
    private static List<float[]> poses(ModelPart root) {
        List<float[]> poses = new ArrayList<>();
        for (ModelPart part : root.getAllParts()) {
            poses.add(new float[] {
                part.x, part.y, part.z, part.xRot, part.yRot, part.zRot, part.xScale, part.yScale, part.zScale
            });
        }
        return poses;
    }

    @Nested
    class Of {
        /**
         * When every model Minecraft bakes is measured, should none throw and each fit of its head and body give
         * finite numbers for every piece; the failures are listed by layer name.
         *
         * <p>Method under test: {@link GearAnchors#of}
         */
        @Test
        void everyModelMinecraftBakesIsMeasuredAndFitsFinitely() {
            // Arrange
            List<String> failures = new ArrayList<>();

            // Act
            for (Map.Entry<ModelLayerLocation, ?> entry : BakedModels.ROOTS.entrySet()) {
                try {
                    GearAnchors anchors = GearAnchors.of(BakedModels.bake(entry.getKey()));
                    if (anchors != null) {
                        for (GearAnchors.Anchor anchor : List.of(
                                anchors.head() == null ? anchors.whole() : anchors.head(),
                                anchors.body() == null ? anchors.whole() : anchors.body())) {
                            for (ArmorFit.Piece piece : ArmorFit.Piece.values()) {
                                ArmorFit.Placement fit = ArmorFit.fit(anchor.box(), piece, 0.7F, anchor.mayLie());
                                if (!finite(fit)) {
                                    failures.add(entry.getKey() + " " + piece + " not finite: " + fit);
                                }
                            }
                        }
                    }
                } catch (RuntimeException e) {
                    failures.add(entry.getKey() + " threw " + e);
                }
            }

            // Assert
            assertThat(failures).as("layers that failed").isEmpty();
            assertThat(BakedModels.ROOTS).as("layers Minecraft bakes").hasSizeGreaterThan(200);
        }

        /**
         * When a cow is measured, should its head hold the horns and nose and its body the udder, and the body not be
         * turned again because the part is already on its side.
         *
         * <p>Method under test: {@link GearAnchors#of}
         */
        @Test
        void aCowHasItsHeadAndItsBodyWithTheUdder() {
            // Arrange & Act
            GearAnchors anchors = BakedModels.anchors(ModelLayers.COW);

            // Assert
            assertBox(anchors.head().box(), -5, -5, -7, 5, 4, 0);
            assertBox(anchors.body().box(), -6, -10, -8, 6, 8, 3);
            assertThat(anchors.body().mayLie()).isFalse();
        }

        /**
         * When an adult wolf is measured, should its head be the {@code real_head} below the empty {@code head}, and
         * its {@code upper_body} be the box measured in the part's own, turned, space.
         *
         * <p>Method under test: {@link GearAnchors#of}
         */
        @Test
        void anAdultWolfHeadIsTheRealHeadAndItsUpperBodyIsFound() {
            // Arrange & Act
            GearAnchors anchors = BakedModels.anchors(ModelLayers.WOLF);

            // Assert
            assertThat(anchors.head().path()).containsExactly("head", "real_head");
            assertThat(anchors.part("upper_body")).isNotNull();
            assertBox(anchors.part("upper_body").box(), -3, -3, -3, 5, 3, 4);
            assertThat(anchors.part("upper_body").mayLie()).isFalse();
        }

        /**
         * When an ender dragon and a horse are measured, should the body of each be allowed to lie: it stands in the
         * model as it is drawn.
         *
         * <p>Method under test: {@link GearAnchors#of}
         */
        @Test
        void aDragonAndAHorseBodyMayLie() {
            // Arrange & Act
            GearAnchors dragon = BakedModels.anchors(ModelLayers.ENDER_DRAGON);
            GearAnchors horse = BakedModels.anchors(ModelLayers.HORSE);

            // Assert
            assertThat(dragon.body().mayLie()).isTrue();
            assertThat(horse.body().mayLie()).isTrue();
        }

        /**
         * When a phantom is measured, should its head be found below its body, by path.
         *
         * <p>Method under test: {@link GearAnchors#of}
         */
        @Test
        void aPhantomHeadIsBelowItsBody() {
            // Arrange & Act
            GearAnchors anchors = BakedModels.anchors(ModelLayers.PHANTOM);

            // Assert
            assertThat(anchors.head().path()).containsExactly("body", "head");
        }

        /**
         * When a bee is measured, should it have a body and no head.
         *
         * <p>Method under test: {@link GearAnchors#of}
         */
        @Test
        void aBeeHasABodyAndNoHead() {
            // Arrange & Act
            GearAnchors anchors = BakedModels.anchors(ModelLayers.BEE);

            // Assert
            assertThat(anchors.body()).isNotNull();
            assertThat(anchors.head()).isNull();
        }

        /**
         * When a silverfish is measured, should it have neither a head nor a body, only its whole box.
         *
         * <p>Method under test: {@link GearAnchors#of}
         */
        @Test
        void aSilverfishHasNeitherHeadNorBody() {
            // Arrange & Act
            GearAnchors anchors = BakedModels.anchors(ModelLayers.SILVERFISH);

            // Assert
            assertThat(anchors.head()).isNull();
            assertThat(anchors.body()).isNull();
            assertThat(anchors.whole().path()).isEmpty();
        }

        /**
         * When a vindicator is measured, should its body include the grown robe: at least half a pixel past the
         * plain -4 to 4 on each side.
         *
         * <p>Method under test: {@link GearAnchors#of}
         */
        @Test
        void aVindicatorBodyIncludesTheGrownRobe() {
            // Arrange & Act
            Box body = BakedModels.anchors(ModelLayers.VINDICATOR).body().box();

            // Assert
            assertThat(body.minX()).isLessThanOrEqualTo(-4.5F);
            assertThat(body.maxX()).isGreaterThanOrEqualTo(4.5F);
        }

        /**
         * When a villager is measured, should its body hold its {@code jacket}, which hangs lower and wider than the
         * body's own cube.
         *
         * <p>Method under test: {@link GearAnchors#of}
         */
        @Test
        void aVillagerBodyHoldsItsJacket() {
            // Arrange & Act
            Box body = BakedModels.anchors(ModelLayers.VILLAGER).body().box();

            // Assert
            assertBox(body, -4.5F, -0.5F, -3.5F, 4.5F, 20.5F, 3.5F);
        }

        /**
         * When the jacket of a villager and of a witch is looked at, should it have no turn: the measuring moves its
         * box by its offset only. A guard on vanilla's data: it fails only if Minecraft turns or scales a jacket.
         *
         * <p>Method under test: {@link GearAnchors#of}
         */
        @Test
        void aJacketIsNeverTurned() {
            // Arrange
            List<ModelPart> jackets = List.of(
                    BakedModels.bake(ModelLayers.VILLAGER).getChild("body").getChild("jacket"),
                    BakedModels.bake(ModelLayers.WITCH).getChild("body").getChild("jacket"));

            // Act & Assert
            for (ModelPart jacket : jackets) {
                assertThat(new float[] {
                            jacket.xRot, jacket.yRot, jacket.zRot, jacket.xScale, jacket.yScale, jacket.zScale
                        })
                        .containsExactly(new float[] {0, 0, 0, 1, 1, 1});
            }
        }

        /**
         * When a wolf is measured after it was posed sitting, should the boxes be the ones of the unposed wolf and the
         * pose be as it was before the measuring.
         *
         * <p>Method under test: {@link GearAnchors#of}
         */
        @Test
        void thePoseDoesNotMatterAndIsLeftAsItWas() {
            // Arrange
            GearAnchors unposed = BakedModels.anchors(ModelLayers.WOLF);
            ModelPart root = BakedModels.bake(ModelLayers.WOLF);
            WolfRenderState sitting = new WolfRenderState();
            sitting.isSitting = true;
            new AdultWolfModel(root).setupAnim(sitting);
            List<float[]> before = poses(root);
            List<float[]> initial = poses(BakedModels.bake(ModelLayers.WOLF));

            // Act
            GearAnchors posed = GearAnchors.of(root);

            // Assert
            assertThat(before)
                    .as("the sitting pose differs from the initial one")
                    .isNotEqualTo(initial);
            assertThat(posed.head()).isEqualTo(unposed.head());
            assertThat(posed.body()).isEqualTo(unposed.body());
            assertThat(posed.part("upper_body")).isEqualTo(unposed.part("upper_body"));
            assertThat(posed.whole()).isEqualTo(unposed.whole());
            assertThat(poses(root)).usingRecursiveComparison().isEqualTo(before);
        }

        /**
         * When two models have the same parts with the children added in opposite orders (equal boxes at equal depth,
         * for the head, the body and a part handing over), should both give the same anchors, whatever order vanilla
         * keeps the children in.
         *
         * <p>Method under test: {@link GearAnchors#of}
         */
        @Test
        void childrenAddedInOppositeOrdersGiveTheSameAnchors() {
            // Arrange
            List<String> forward = List.of("p", "q", "r");
            List<String> backward = List.of("r", "q", "p");

            // Act
            GearAnchors first = GearAnchors.of(tiedModel(forward));
            GearAnchors second = GearAnchors.of(tiedModel(backward));

            // Assert
            assertThat(first.head().path()).containsExactly("p", "head");
            assertThat(first.body().path()).containsExactly("p", "body");
            assertThat(first.part("holder").path()).containsExactly("holder", "p");
            assertThat(second.head()).isEqualTo(first.head());
            assertThat(second.body()).isEqualTo(first.body());
            assertThat(second.part("holder")).isEqualTo(first.part("holder"));
            assertThat(second.whole()).isEqualTo(first.whole());
        }

        /** A baked part with one cube, to be put in a map whose order the test chooses. */
        private static ModelPart leaf(float size) {
            return Search.model(r -> r.addOrReplaceChild("leaf", Search.cube(size, size, size), PartPose.ZERO))
                    .getChild("leaf");
        }

        /**
         * Each group holds a head and a body of the same size, and "holder" holds equal cubes. The maps are linked, so
         * their order is the one of {@code order}: vanilla's own map would hide the order.
         */
        private ModelPart tiedModel(List<String> order) {
            Map<String, ModelPart> root = new LinkedHashMap<>();
            Map<String, ModelPart> holder = new LinkedHashMap<>();
            for (String group : order) {
                Map<String, ModelPart> children = new LinkedHashMap<>();
                children.put("body", leaf(3));
                children.put("head", leaf(2));
                root.put(group, new ModelPart(List.of(), children));
                holder.put(group, leaf(4));
            }
            root.put("holder", new ModelPart(List.of(), holder));
            return new ModelPart(List.of(), root);
        }

        /**
         * When measuring throws halfway (a cube with a NaN side), should every part still be in the pose it had.
         *
         * <p>Method under test: {@link GearAnchors#of}
         */
        @Test
        void thePoseIsRestoredWhenMeasuringThrows() {
            // Arrange
            ModelPart root = Search.model(r -> r.addOrReplaceChild(
                    "body", Search.cube(Float.NaN, 1, 1), PartPose.offsetAndRotation(1, 2, 3, 0.5F, 0.25F, 0.125F)));
            ModelPart body = root.getChild("body");
            body.setPos(7, 8, 9);
            body.xScale = 2.0F;
            root.setPos(4, 5, 6);
            List<float[]> before = poses(root);

            // Act
            Throwable thrown = org.assertj.core.api.Assertions.catchThrowable(() -> GearAnchors.of(root));

            // Assert
            assertThat(thrown).as("measuring a NaN cube throws").isInstanceOf(IllegalArgumentException.class);
            assertThat(poses(root)).usingRecursiveComparison().isEqualTo(before);
        }
    }

    /** Models built by hand, to test the rules of the search on their own. */
    @Nested
    class Search {
        private static ModelPart model(Consumer<PartDefinition> build) {
            MeshDefinition mesh = new MeshDefinition();
            build.accept(mesh.getRoot());
            return LayerDefinition.create(mesh, 64, 64).bakeRoot();
        }

        private static CubeListBuilder cube(float width, float height, float depth) {
            return CubeListBuilder.create().texOffs(0, 0).addBox(0, 0, 0, width, height, depth);
        }

        /**
         * When a body is deeper than a part with a later name, should the name earlier in the list win, whatever the
         * depth.
         *
         * <p>Method under test: {@link GearAnchors#of}
         */
        @Test
        void aNameEarlierInTheListBeatsAShorterPath() {
            // Arrange
            ModelPart root = model(r -> {
                r.addOrReplaceChild("ribcage", cube(1, 1, 1), PartPose.ZERO);
                r.addOrReplaceChild("a", CubeListBuilder.create(), PartPose.ZERO)
                        .addOrReplaceChild("body", cube(2, 2, 2), PartPose.ZERO);
            });

            // Act
            GearAnchors anchors = GearAnchors.of(root);

            // Assert
            assertThat(anchors.body().path()).containsExactly("a", "body");
        }

        /**
         * When two parts have the same name, should the one with fewer names above it win, and of two at the same
         * depth the one whose path sorts first, however the children were added.
         *
         * <p>Method under test: {@link GearAnchors#of}
         */
        @Test
        void theShortestPathWinsThenThePathText() {
            // Arrange
            ModelPart nested = model(r -> {
                r.addOrReplaceChild("a", CubeListBuilder.create(), PartPose.ZERO)
                        .addOrReplaceChild("head", cube(1, 1, 1), PartPose.ZERO);
                r.addOrReplaceChild("head", cube(2, 2, 2), PartPose.ZERO);
            });
            ModelPart abOrder = model(r -> {
                r.addOrReplaceChild("a", CubeListBuilder.create(), PartPose.ZERO)
                        .addOrReplaceChild("head", cube(1, 1, 1), PartPose.ZERO);
                r.addOrReplaceChild("b", CubeListBuilder.create(), PartPose.ZERO)
                        .addOrReplaceChild("head", cube(3, 3, 3), PartPose.ZERO);
            });
            ModelPart baOrder = model(r -> {
                r.addOrReplaceChild("b", CubeListBuilder.create(), PartPose.ZERO)
                        .addOrReplaceChild("head", cube(3, 3, 3), PartPose.ZERO);
                r.addOrReplaceChild("a", CubeListBuilder.create(), PartPose.ZERO)
                        .addOrReplaceChild("head", cube(1, 1, 1), PartPose.ZERO);
            });

            // Act
            GearAnchors shortest = GearAnchors.of(nested);
            GearAnchors first = GearAnchors.of(abOrder);
            GearAnchors second = GearAnchors.of(baOrder);

            // Assert
            assertThat(shortest.head().path()).containsExactly("head");
            assertThat(first.head().path()).containsExactly("a", "head");
            assertThat(second.head()).isEqualTo(first.head());
        }

        /**
         * When the part named {@code head} has no cube, should it hand over to the part below it with the largest
         * box, a tie going to the path that sorts first.
         *
         * <p>Method under test: {@link GearAnchors#of}
         */
        @Test
        void aPartWithoutCubesHandsOverToItsLargestDescendant() {
            // Arrange
            ModelPart root = model(r -> {
                PartDefinition head = r.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.ZERO);
                head.addOrReplaceChild("small", cube(2, 2, 2), PartPose.ZERO);
                head.addOrReplaceChild("mid", CubeListBuilder.create(), PartPose.ZERO)
                        .addOrReplaceChild("large", cube(4, 4, 4), PartPose.ZERO);
                head.addOrReplaceChild("alsoLarge", cube(4, 4, 4), PartPose.ZERO);
            });

            // Act
            GearAnchors anchors = GearAnchors.of(root);

            // Assert
            assertThat(anchors.head().path()).containsExactly("head", "alsoLarge");
            assertBox(anchors.head().box(), 0, 0, 0, 4, 4, 4);
        }

        /**
         * When a model has no cube, should there be nothing measured.
         *
         * <p>Method under test: {@link GearAnchors#of}
         */
        @Test
        void aModelWithoutCubesHasNoAnchors() {
            // Arrange
            ModelPart root = model(r -> r.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.ZERO));

            // Act & Assert
            assertThat(GearAnchors.of(root)).isNull();
        }

        /**
         * When a body has a child named {@code jacket} that is moved, should the body's box also hold the jacket's box
         * moved by that offset.
         *
         * <p>Method under test: {@link GearAnchors#of}
         */
        @Test
        void aJacketIsMovedByItsOffset() {
            // Arrange
            ModelPart root = model(r -> {
                PartDefinition body = r.addOrReplaceChild("body", cube(2, 2, 2), PartPose.ZERO);
                body.addOrReplaceChild("jacket", cube(2, 2, 2), PartPose.offset(0, 5, 1));
            });

            // Act
            GearAnchors anchors = GearAnchors.of(root);

            // Assert
            assertBox(anchors.body().box(), 0, 0, 0, 2, 7, 3);
        }

        /**
         * When a part is turned onto its side, should its own box stay in its own pixels, the whole box be in the
         * root's pixels, and the part not be allowed to lie again.
         *
         * <p>Method under test: {@link GearAnchors#of}
         */
        @Test
        void aTurnedPartKeepsItsOwnBoxAndTheWholeBoxIsInTheRootsSpace() {
            // Arrange
            ModelPart root = model(r -> r.addOrReplaceChild(
                    "body", cube(2, 4, 6), PartPose.offsetAndRotation(0, 0, 0, (float) (Math.PI / 2), 0, 0)));

            // Act
            GearAnchors anchors = GearAnchors.of(root);

            // Assert
            assertBox(anchors.body().box(), 0, 0, 0, 2, 4, 6);
            assertThat(anchors.body().mayLie()).isFalse();
            Box whole = anchors.whole().box();
            assertThat(whole.maxY() - whole.minY()).isCloseTo(6.0F, within(PIXEL_TOLERANCE));
            assertThat(whole.maxZ() - whole.minZ()).isCloseTo(4.0F, within(PIXEL_TOLERANCE));
            assertThat(anchors.whole().mayLie()).isTrue();
        }

        /**
         * When the root itself is offset, turned and scaled, should it not matter: the root is given no pose while
         * measuring, and gets its own pose back.
         *
         * <p>Method under test: {@link GearAnchors#of}
         */
        @Test
        void theRootsOwnPoseDoesNotMatter() {
            // Arrange
            ModelPart plain = model(r -> r.addOrReplaceChild("body", cube(2, 4, 6), PartPose.ZERO));
            ModelPart moved = model(r -> r.addOrReplaceChild("body", cube(2, 4, 6), PartPose.ZERO));
            moved.setPos(5, 6, 7);
            moved.setRotation(1, 2, 3);
            moved.xScale = 2.0F;

            // Act
            GearAnchors expected = GearAnchors.of(plain);
            GearAnchors actual = GearAnchors.of(moved);

            // Assert
            assertThat(actual.body()).isEqualTo(expected.body());
            assertThat(actual.whole()).isEqualTo(expected.whole());
            assertThat(moved.x).isEqualTo(5.0F);
            assertThat(moved.yRot).isEqualTo(2.0F);
            assertThat(moved.xScale).isEqualTo(2.0F);
        }
    }

    @Nested
    class HeadFront {
        /**
         * When a camel is measured, should the front of its head be the snout and not the neck, which is the same part.
         *
         * <p>Method under test: {@link GearAnchors#headFront}
         */
        @Test
        void aCamelsHeadFrontIsItsSnout() {
            assertBox(BakedModels.anchors(ModelLayers.CAMEL).headFront(), -2.5F, -21, -21, 2.5F, -16, -15);
        }

        /**
         * When a mob has no head, should there be no front.
         *
         * <p>Method under test: {@link GearAnchors#headFront}
         */
        @Test
        void aBeeHasNoHeadFront() {
            assertThat(BakedModels.anchors(ModelLayers.BEE).headFront()).isNull();
        }

        /**
         * When the head's cube is in a part below the head (a baby donkey's), should the front be found there.
         *
         * <p>Method under test: {@link GearAnchors#headFront}
         */
        @Test
        void aHeadThatHandsOverStillHasItsFront() {
            GearAnchors anchors = BakedModels.anchors(ModelLayers.DONKEY_BABY);

            assertThat(anchors.head().path()).endsWith("head_r1");
            assertThat(anchors.headFront()).isEqualTo(anchors.head().box());
        }

        /**
         * When two cubes reach equally far forward, should the first one of the model win, each time it is measured.
         *
         * <p>Method under test: {@link GearAnchors#headFront}
         */
        @Test
        void theFirstOfTwoEqualFrontsWins() {
            // Arrange
            MeshDefinition mesh = new MeshDefinition();
            mesh.getRoot()
                    .addOrReplaceChild(
                            "head",
                            CubeListBuilder.create().addBox(0, 0, -4, 1, 1, 1).addBox(5, 0, -4, 1, 1, 1),
                            PartPose.ZERO);
            ModelPart root = LayerDefinition.create(mesh, 64, 64).bakeRoot();

            // Act
            Box first = GearAnchors.of(root).headFront();
            Box second = GearAnchors.of(root).headFront();

            // Assert
            assertBox(first, 0, 0, -4, 1, 1, -3);
            assertThat(second).isEqualTo(first);
        }
    }

    @Nested
    class Enter {
        /**
         * When an anchor is entered, should the pose stack hold the root's offset and then each named child's, in
         * blocks.
         *
         * <p>Method under test: {@link GearAnchors.Anchor#enter}
         */
        @Test
        void entersTheRootAndEachNamedChild() {
            // Arrange
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition a =
                    mesh.getRoot().addOrReplaceChild("a", CubeListBuilder.create(), PartPose.offset(16, 0, 0));
            a.addOrReplaceChild(
                    "b", CubeListBuilder.create().texOffs(0, 0).addBox(0, 0, 0, 1, 1, 1), PartPose.offset(0, 32, 0));
            ModelPart root = LayerDefinition.create(mesh, 16, 16).bakeRoot();
            root.setPos(0, 0, 16);
            GearAnchors.Anchor anchor = GearAnchors.of(root).part("b");
            PoseStack stack = new PoseStack();

            // Act
            anchor.enter(root, stack);

            // Assert
            Vector3f origin = stack.last().pose().transformPosition(0, 0, 0, new Vector3f());
            assertThat(anchor.path()).containsExactly("a", "b");
            assertThat(new float[] {origin.x(), origin.y(), origin.z()})
                    .containsExactly(new float[] {1, 2, 1}, within(PIXEL_TOLERANCE));
        }
    }
}
