package io.github.willrieske.spellcraft.client.morph;

import static org.assertj.core.api.Assertions.assertThat;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.willrieske.spellcraft.spell.rules.MorphGrid;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.animal.dolphin.DolphinModel;
import net.minecraft.client.model.animal.wolf.AdultWolfModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.monster.ghast.GhastModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.DolphinRenderState;
import net.minecraft.client.renderer.entity.state.GhastRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.WolfRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.UvMapping;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.resources.Identifier;
import org.joml.Vector3f;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Tests for {@link ModelExtents}, on real vanilla models baked without a graphics device. */
class ModelExtentsTest {
    private static final int BOX = 72;

    /** The pose a living-entity renderer submits its model with: flipped, and lowered by its feet offset. */
    private static PoseStack rendererPose() {
        PoseStack stack = new PoseStack();
        stack.scale(-1.0F, -1.0F, 1.0F);
        stack.translate(0.0F, -1.501F, 0.0F);
        return stack;
    }

    private static AdultWolfModel wolfModel() {
        return new AdultWolfModel(LayerDefinition.create(AdultWolfModel.createBodyLayer(CubeDeformation.NONE), 64, 32)
                .bakeRoot());
    }

    private static <S extends LivingEntityRenderState> void assertFitsAtEveryAngle(EntityModel<S> model, S state) {
        // Arrange
        ModelExtents extents = new ModelExtents();
        extents.addModel(model, state, rendererPose());
        ModelExtents.Reach reach = extents.result();
        assertThat(reach).isNotNull();
        model.setupAnim(state);
        List<Vector3f> points = new ArrayList<>();
        model.root().getExtentsForGui(rendererPose(), point -> points.add(new Vector3f(point)));

        // Act
        MorphGrid.TurnedFit fit = MorphGrid.turnedFit(reach.radius(), reach.lowest(), reach.highest(), BOX);

        // Assert
        float half = BOX / 2.0F;
        for (int degrees = 0; degrees < 360; degrees += 5) {
            for (Vector3f point : points) {
                Vector3f turned = point.rotateY((float) Math.toRadians(degrees), new Vector3f());
                assertThat(Math.abs(turned.x()) * fit.scale()).isLessThanOrEqualTo(half);
                assertThat(Math.abs((turned.y() - fit.centerY()) * fit.scale())).isLessThanOrEqualTo(half);
            }
        }
    }

    @Nested
    class AddModel {
        /**
         * When a wolf is measured, should it fit a 72 pixel box at every angle of a turn (it is longer than wide).
         *
         * <p>Method under test: {@link ModelExtents#addModel}
         */
        @Test
        void aWolfFitsAtEveryAngle() {
            assertFitsAtEveryAngle(wolfModel(), new WolfRenderState());
        }

        /**
         * When a dolphin is measured, should it fit a 72 pixel box at every angle (it is long and off its axis).
         *
         * <p>Method under test: {@link ModelExtents#addModel}
         */
        @Test
        void aDolphinFitsAtEveryAngle() {
            assertFitsAtEveryAngle(
                    new DolphinModel(DolphinModel.createBodyLayer().bakeRoot()), new DolphinRenderState());
        }

        /**
         * When a ghast is measured, should it fit a 72 pixel box at every angle, tentacles below its feet included.
         *
         * <p>Method under test: {@link ModelExtents#addModel}
         */
        @Test
        void aGhastFitsAtEveryAngle() {
            assertFitsAtEveryAngle(new GhastModel(GhastModel.createBodyLayer().bakeRoot()), new GhastRenderState());
        }
    }

    @Nested
    class Result {
        /**
         * When nothing was submitted, should there be no result, so the caller falls back to the box.
         *
         * <p>Method under test: {@link ModelExtents#result}
         */
        @Test
        void nothingSubmittedMeansNothingMeasured() {
            // Arrange, Act & Assert
            assertThat(new ModelExtents().result()).isNull();
        }
    }

    /**
     * The measuring proxy of {@link ModelExtents#collector}. Every unused argument (render type, sprite, sprite getter,
     * uv mapping, texture) is null: the proxy reads only the model or part and the pose.
     */
    @Nested
    class Collector {
        private static final int LIGHT = 0;
        private static final int OVERLAY = 0;
        private static final int OUTLINE = 0;

        /** What adding {@code model} directly gives: the proxy must agree with it. */
        private ModelExtents.Reach measuredDirectly() {
            ModelExtents direct = new ModelExtents();
            direct.addModel(wolfModel(), new WolfRenderState(), rendererPose());
            return direct.result();
        }

        private ModelExtents.Reach measuredDirectlyAsPart() {
            ModelExtents direct = new ModelExtents();
            direct.addPart(wolfModel().root(), rendererPose());
            return direct.result();
        }

        /**
         * When a model is submitted with the nine-argument overload, should its extents be recorded as if it had been
         * added directly.
         *
         * <p>Method under test: {@link ModelExtents#collector}
         */
        @Test
        void theFullSubmitModelRecordsTheModel() {
            // Arrange
            ModelExtents extents = new ModelExtents();
            SubmitNodeCollector collector = extents.collector();

            // Act
            collector.submitModel(
                    wolfModel(),
                    new WolfRenderState(),
                    rendererPose(),
                    (RenderType) null,
                    LIGHT,
                    OVERLAY,
                    -1,
                    (UvMapping) null,
                    OUTLINE);

            // Assert
            assertThat(extents.result()).isEqualTo(measuredDirectly());
        }

        /**
         * When a model is submitted with the render type and outline overload, should its extents be recorded.
         *
         * <p>Method under test: {@link ModelExtents#collector}
         */
        @Test
        void theRenderTypeSubmitModelRecordsTheModel() {
            // Arrange
            ModelExtents extents = new ModelExtents();

            // Act
            extents.collector()
                    .submitModel(
                            wolfModel(),
                            new WolfRenderState(),
                            rendererPose(),
                            (RenderType) null,
                            LIGHT,
                            OVERLAY,
                            OUTLINE);

            // Assert
            assertThat(extents.result()).isEqualTo(measuredDirectly());
        }

        /**
         * When a model is submitted with the texture overload, should its extents be recorded.
         *
         * <p>Method under test: {@link ModelExtents#collector}
         */
        @Test
        void theTextureSubmitModelRecordsTheModel() {
            // Arrange
            ModelExtents extents = new ModelExtents();

            // Act
            extents.collector()
                    .submitModel(
                            wolfModel(),
                            new WolfRenderState(),
                            rendererPose(),
                            (Identifier) null,
                            LIGHT,
                            OVERLAY,
                            OUTLINE);

            // Assert
            assertThat(extents.result()).isEqualTo(measuredDirectly());
        }

        /**
         * When a model is submitted with the sprite overload, should its extents be recorded.
         *
         * <p>Method under test: {@link ModelExtents#collector}
         */
        @Test
        void theSpriteSubmitModelRecordsTheModel() {
            // Arrange
            ModelExtents extents = new ModelExtents();

            // Act
            extents.collector()
                    .submitModel(
                            wolfModel(),
                            new WolfRenderState(),
                            rendererPose(),
                            LIGHT,
                            OVERLAY,
                            -1,
                            (SpriteId) null,
                            (SpriteGetter) null,
                            OUTLINE);

            // Assert
            assertThat(extents.result()).isEqualTo(measuredDirectly());
        }

        /**
         * When a model part is submitted with the full overload, should its extents be recorded as if it had been
         * added directly.
         *
         * <p>Method under test: {@link ModelExtents#collector}
         */
        @Test
        void theFullSubmitModelPartRecordsThePart() {
            // Arrange
            ModelExtents extents = new ModelExtents();
            ModelPart part = wolfModel().root();

            // Act
            extents.collector()
                    .submitModelPart(part, rendererPose(), (RenderType) null, LIGHT, OVERLAY, null, -1, OUTLINE);

            // Assert
            assertThat(extents.result()).isEqualTo(measuredDirectlyAsPart());
        }

        /**
         * When a model part is submitted with the tint overload, should its extents be recorded.
         *
         * <p>Method under test: {@link ModelExtents#collector}
         */
        @Test
        void theTintedSubmitModelPartRecordsThePart() {
            // Arrange
            ModelExtents extents = new ModelExtents();
            ModelPart part = wolfModel().root();

            // Act
            extents.collector().submitModelPart(part, rendererPose(), (RenderType) null, LIGHT, OVERLAY, null, -1);

            // Assert
            assertThat(extents.result()).isEqualTo(measuredDirectlyAsPart());
        }

        /**
         * When a model part is submitted with the shortest overload, should its extents be recorded.
         *
         * <p>Method under test: {@link ModelExtents#collector}
         */
        @Test
        void theShortSubmitModelPartRecordsThePart() {
            // Arrange
            ModelExtents extents = new ModelExtents();
            ModelPart part = wolfModel().root();

            // Act
            extents.collector().submitModelPart(part, rendererPose(), (RenderType) null, LIGHT, OVERLAY, null);

            // Assert
            assertThat(extents.result()).isEqualTo(measuredDirectlyAsPart());
        }

        /**
         * When something else is submitted (a flame, a leash, a shadow), should nothing be recorded: only models and
         * model parts are measured.
         *
         * <p>Method under test: {@link ModelExtents#collector}
         */
        @Test
        void otherSubmitsAreIgnored() {
            // Arrange
            ModelExtents extents = new ModelExtents();
            SubmitNodeCollector collector = extents.collector();

            // Act
            collector.submitFlame(rendererPose(), null, null);
            collector.submitLeash(rendererPose(), null);
            collector.submitShadow(rendererPose(), 1.0F, List.of());

            // Assert
            assertThat(extents.result()).isNull();
        }

        /**
         * When the collector is asked for an ordered collector, should it answer itself, so models submitted through
         * it are recorded too.
         *
         * <p>Method under test: {@link ModelExtents#collector}
         */
        @Test
        void orderAnswersTheCollectorItself() {
            // Arrange
            ModelExtents extents = new ModelExtents();
            SubmitNodeCollector collector = extents.collector();

            // Act
            Object ordered = collector.order(3);

            // Assert
            assertThat(ordered).isSameAs(collector);
        }

        /**
         * When {@code equals}, {@code hashCode} and {@code toString} are called on the collector, should it answer by
         * identity and name itself, without recording anything.
         *
         * <p>Method under test: {@link ModelExtents#collector}
         */
        @Test
        void theObjectMethodsAnswerByIdentity() {
            // Arrange
            ModelExtents extents = new ModelExtents();
            SubmitNodeCollector collector = extents.collector();
            SubmitNodeCollector other = new ModelExtents().collector();

            // Act & Assert
            assertThat(collector.equals(collector)).isTrue();
            assertThat(collector.equals(other)).isFalse();
            assertThat(collector.hashCode()).isEqualTo(System.identityHashCode(collector));
            assertThat(collector.toString()).isEqualTo("ModelExtents collector");
            assertThat(extents.result()).isNull();
        }
    }
}
