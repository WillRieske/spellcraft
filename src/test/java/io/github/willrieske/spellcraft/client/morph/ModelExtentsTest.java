package io.github.willrieske.spellcraft.client.morph;

import static org.assertj.core.api.Assertions.assertThat;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.willrieske.spellcraft.spell.rules.MorphGrid;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.animal.dolphin.DolphinModel;
import net.minecraft.client.model.animal.wolf.AdultWolfModel;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.monster.ghast.GhastModel;
import net.minecraft.client.renderer.entity.state.DolphinRenderState;
import net.minecraft.client.renderer.entity.state.GhastRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.WolfRenderState;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** Tests for {@link ModelExtents}, on real vanilla models baked without a graphics device. */
class ModelExtentsTest {
    private static final int BOX = 72;

    /** Every point of the model, in the entity's frame, as a living-entity renderer would pose it. */
    private static <S extends LivingEntityRenderState> List<Vector3f> points(EntityModel<S> model, S state) {
        PoseStack stack = new PoseStack();
        stack.scale(-1.0F, -1.0F, 1.0F);
        stack.translate(0.0F, -1.501F, 0.0F);
        model.setupAnim(state);
        List<Vector3f> points = new ArrayList<>();
        model.root().getExtentsForGui(stack, point -> points.add(new Vector3f(point)));
        return points;
    }

    private static <S extends LivingEntityRenderState> void assertFitsAtEveryAngle(EntityModel<S> model, S state) {
        // Arrange
        ModelExtents extents = new ModelExtents();
        PoseStack stack = new PoseStack();
        stack.scale(-1.0F, -1.0F, 1.0F);
        stack.translate(0.0F, -1.501F, 0.0F);
        extents.addModel(model, state, stack);
        ModelExtents.Reach reach = extents.result();
        assertThat(reach).isNotNull();

        // Act
        MorphGrid.TurnedFit fit = MorphGrid.turnedFit(reach.radius(), reach.lowest(), reach.highest(), BOX);

        // Assert
        float half = BOX / 2.0F;
        for (int degrees = 0; degrees < 360; degrees += 5) {
            for (Vector3f point : points(model, state)) {
                Vector3f turned = point.rotateY((float) Math.toRadians(degrees), new Vector3f());
                assertThat(Math.abs(turned.x()) * fit.scale()).isLessThanOrEqualTo(half);
                assertThat(Math.abs((turned.y() - fit.centerY()) * fit.scale())).isLessThanOrEqualTo(half);
            }
        }
    }

    /**
     * When a wolf is measured, should it fit a 72 pixel box at every angle of a turn (it is longer than wide).
     *
     * <p>Method under test: {@link ModelExtents#addModel}
     */
    @Test
    void aWolfFitsAtEveryAngle() {
        assertFitsAtEveryAngle(
                new AdultWolfModel(LayerDefinition.create(AdultWolfModel.createBodyLayer(CubeDeformation.NONE), 64, 32)
                        .bakeRoot()),
                new WolfRenderState());
    }

    /**
     * When a dolphin is measured, should it fit a 72 pixel box at every angle (it is long and off its axis).
     *
     * <p>Method under test: {@link ModelExtents#addModel}
     */
    @Test
    void aDolphinFitsAtEveryAngle() {
        assertFitsAtEveryAngle(new DolphinModel(DolphinModel.createBodyLayer().bakeRoot()), new DolphinRenderState());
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
