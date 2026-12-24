package io.github.willrieske.spellcraft.client.morph;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.willrieske.spellcraft.client.morph.GearAnchors.Anchor;
import io.github.willrieske.spellcraft.spell.rules.ArmorFit;
import io.github.willrieske.spellcraft.spell.rules.ArmorFit.Box;
import io.github.willrieske.spellcraft.spell.rules.ArmorFit.Piece;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import org.joml.Vector3f;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Tests for {@link ShellGearDrawing}'s guard and pose arithmetic, which need no game. Morph Part 4 spec §6. */
class ShellGearDrawingTest {
    private static final float TOLERANCE = 0.0005F;

    /**
     * A model with a head and a long body, each part offset and turned, so that a pose applied in the wrong order or
     * the wrong unit lands somewhere else.
     */
    private static ModelPart model() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot()
                .addOrReplaceChild(
                        "head",
                        CubeListBuilder.create().addBox(-4, -8, -4, 8, 8, 8),
                        PartPose.offsetAndRotation(1, 6, -9, 0.3F, 0.5F, 0.0F));
        mesh.getRoot()
                .addOrReplaceChild(
                        "body",
                        CubeListBuilder.create().addBox(-3, -2, -8, 6, 4, 16),
                        PartPose.offsetAndRotation(0, 12, 2, 0.1F, 0.0F, 0.0F));
        return LayerDefinition.create(mesh, 64, 64).bakeRoot();
    }

    private static GearAnchors measure(ModelPart root) {
        GearAnchors anchors = GearAnchors.of(root);
        assertThat(anchors).isNotNull();
        return anchors;
    }

    /** A point in the part's own pixels, as the world sees it after entering the part: the expected answer. */
    private static Vector3f world(ModelPart root, Anchor anchor, float x, float y, float z) {
        PoseStack reference = new PoseStack();
        anchor.enter(root, reference);
        return reference.last().pose().transformPosition(x / 16.0F, y / 16.0F, z / 16.0F, new Vector3f());
    }

    /** A point of the armor cube (pixels, as the armor model draws it) after the fit was applied to the stack. */
    private static Vector3f drawn(PoseStack stack, float x, float y, float z) {
        return stack.last().pose().transformPosition(x / 16.0F, y / 16.0F, z / 16.0F, new Vector3f());
    }

    private static void assertSame(Vector3f actual, Vector3f expected) {
        assertThat(new float[] {actual.x(), actual.y(), actual.z()})
                .containsExactly(new float[] {expected.x(), expected.y(), expected.z()}, within(TOLERANCE));
    }

    /**
     * The guard is driven with strings, not entity types, and the production path ({@code ShellGearDrawing.guarded}
     * with its {@code LOGGER.error} of the registry name, and {@code create}'s replacement of the guard on a reload) is
     * not tested: an entity type needs the game's bootstrap, which fails in a plain unit test ("There is no current FML
     * Loader", tried). {@code runData} loads the class; the replacement on reload is one line, read, not run.
     */
    @Nested
    class Guarded {
        /**
         * When a kind's drawing threw once, should it not be run again and the failure be logged once, however often
         * it is asked.
         *
         * <p>Method under test: {@link ShellGearDrawing.Guard#run}
         */
        @Test
        void aKindThatThrewIsNotDrawnAgainAndLoggedOnce() {
            // Arrange
            List<String> logged = new ArrayList<>();
            ShellGearDrawing.Guard<String> guard = new ShellGearDrawing.Guard<>((kind, e) -> logged.add(kind));
            int[] runs = {0};

            // Act
            guard.run("pig", () -> {
                runs[0]++;
                throw new IllegalStateException("boom");
            });
            guard.run("pig", () -> runs[0]++);
            guard.run("pig", () -> runs[0]++);

            // Assert
            assertThat(runs[0]).isEqualTo(1);
            assertThat(logged).containsExactly("pig");
            assertThat(guard.isOff("pig")).isTrue();
        }

        /**
         * When one kind's drawing threw, should another kind still be drawn, and a kind that never threw be drawn
         * every time.
         *
         * <p>Method under test: {@link ShellGearDrawing.Guard#run}
         */
        @Test
        void otherKindsAreStillDrawn() {
            // Arrange
            ShellGearDrawing.Guard<String> guard = new ShellGearDrawing.Guard<>((kind, e) -> {});
            int[] runs = {0};

            // Act
            guard.run("pig", () -> {
                throw new IllegalStateException("boom");
            });
            guard.run("cow", () -> runs[0]++);
            guard.run("cow", () -> runs[0]++);

            // Assert
            assertThat(runs[0]).isEqualTo(2);
            assertThat(guard.isOff("cow")).isFalse();
        }

        /**
         * When the drawing fails with a linkage error (a method that moved in a Minecraft update), should it be
         * handled like any other failure: no throw out of the frame.
         *
         * <p>Method under test: {@link ShellGearDrawing.Guard#run}
         */
        @Test
        void aLinkageErrorIsHandledToo() {
            // Arrange
            ShellGearDrawing.Guard<String> guard = new ShellGearDrawing.Guard<>((kind, e) -> {});

            // Act
            guard.run("pig", () -> {
                throw new NoSuchMethodError("gone");
            });

            // Assert
            assertThat(guard.isOff("pig")).isTrue();
        }
    }

    @Nested
    class PlaceArmor {
        /**
         * When a helmet is placed on a head that the model has moved and turned, should the helmet cube's corners land
         * on the corners of the head's box grown by the helmet's padding, in the world the part is drawn in.
         *
         * <p>Method under test: {@link ShellGearDrawing#placeArmor}
         */
        @Test
        void aStandingPiecesCornersLandOnTheGrownBox() {
            // Arrange
            ModelPart root = model();
            GearAnchors anchors = measure(root);
            Anchor head = anchors.head();
            assertThat(head).isNotNull();
            PoseStack stack = new PoseStack();
            Box cube = Piece.HELMET.cube();
            Box target = head.box().grown(Piece.HELMET.padding());

            // Act
            ShellGearDrawing.placeArmor(stack, root, head, Piece.HELMET, 1.0F);

            // Assert
            assertSame(
                    drawn(stack, cube.minX(), cube.minY(), cube.minZ()),
                    world(root, head, target.minX(), target.minY(), target.minZ()));
            assertSame(
                    drawn(stack, cube.maxX(), cube.maxY(), cube.maxZ()),
                    world(root, head, target.maxX(), target.maxY(), target.maxZ()));
        }

        /**
         * When a chestplate is placed on a body that is longer than tall, should it lie along it: the collar at the
         * front, the cut at 70% of the length, every corner on the grown and cut box.
         *
         * <p>Method under test: {@link ShellGearDrawing#placeArmor}
         */
        @Test
        void aLyingPiecesCornersLandOnTheGrownCutBox() {
            // Arrange
            ModelPart root = model();
            GearAnchors anchors = measure(root);
            Anchor body = anchors.body();
            assertThat(body).isNotNull();
            assertThat(body.mayLie()).isTrue();
            PoseStack stack = new PoseStack();
            Box cube = Piece.CHESTPLATE.cube();
            float cutZ = body.box().minZ() + (body.box().maxZ() - body.box().minZ()) * 0.7F;
            Box target = new Box(
                            body.box().minX(),
                            body.box().minY(),
                            body.box().minZ(),
                            body.box().maxX(),
                            body.box().maxY(),
                            cutZ)
                    .grown(Piece.CHESTPLATE.padding());

            // Act
            ShellGearDrawing.placeArmor(stack, root, body, Piece.CHESTPLATE, 0.7F);

            // Assert: the cube's collar edge (minY) goes to the front (minZ), its back (maxZ) goes up (minY)
            assertSame(
                    drawn(stack, cube.minX(), cube.minY(), cube.maxZ()),
                    world(root, body, target.minX(), target.minY(), target.minZ()));
            assertSame(
                    drawn(stack, cube.maxX(), cube.maxY(), cube.minZ()),
                    world(root, body, target.maxX(), target.maxY(), target.maxZ()));
        }
    }

    @Nested
    class PlaceMouth {
        /**
         * When a held item is placed at a head, should the stack's origin be the middle of the box's bottom front edge
         * (middle x, largest y, smallest z), in the world the part is drawn in.
         *
         * <p>Method under test: {@link ShellGearDrawing#placeMouth}
         */
        @Test
        void theOriginIsTheMiddleOfTheBottomFrontEdge() {
            // Arrange
            ModelPart root = model();
            Anchor head = measure(root).head();
            assertThat(head).isNotNull();
            PoseStack stack = new PoseStack();
            Box box = head.box();

            // Act
            ShellGearDrawing.placeMouth(stack, root, head);

            // Assert
            assertSame(
                    drawn(stack, 0, 0, 0), world(root, head, (box.minX() + box.maxX()) / 2.0F, box.maxY(), box.minZ()));
        }

        /**
         * When a held item is placed at a head, should it be scaled by {@link ArmorFit#itemScale} and lie as a fox
         * carries its item: its +y axis points along the head's +z (a turn of +90 degrees about x).
         *
         * <p>Method under test: {@link ShellGearDrawing#placeMouth}
         */
        @Test
        void theItemIsScaledByTheHeadsWidthAndLies() {
            // Arrange
            ModelPart root = model();
            Anchor head = measure(root).head();
            assertThat(head).isNotNull();
            PoseStack stack = new PoseStack();
            float scale = ArmorFit.itemScale(head.box());
            PoseStack reference = new PoseStack();
            head.enter(root, reference);

            // Act
            ShellGearDrawing.placeMouth(stack, root, head);

            // Assert: +90 degrees about x takes y to z
            Vector3f itemUp = stack.last().pose().transformDirection(0.0F, 1.0F, 0.0F, new Vector3f());
            Vector3f itemUpExpected = reference.last().pose().transformDirection(0.0F, 0.0F, 1.0F, new Vector3f());
            assertSame(itemUp.normalize(), itemUpExpected.normalize());
            assertThat(stack.last()
                            .pose()
                            .transformDirection(1.0F, 0.0F, 0.0F, new Vector3f())
                            .length())
                    .isCloseTo(
                            scale
                                    * reference
                                            .last()
                                            .pose()
                                            .transformDirection(1.0F, 0.0F, 0.0F, new Vector3f())
                                            .length(),
                            within(TOLERANCE));
        }
    }
}
