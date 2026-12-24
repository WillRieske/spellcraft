package io.github.willrieske.spellcraft.client.morph;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.jspecify.annotations.Nullable;

/**
 * The layer that draws a shell's armor and held items on every living renderer except the players'. It draws nothing
 * unless the drawing state carries a {@link ShellGearState}, which only a shell's does. Which layers the renderer has
 * decides what is left to draw ({@link HeldRule}, and whether vanilla's armor layer exists); that is read when the
 * first shell is drawn, so layers other mods add after this one are counted. Morph Part 4 spec §6.
 *
 * @param <S> the renderer's drawing state
 * @param <M> the renderer's model
 */
public final class ShellGearLayer<S extends LivingEntityRenderState, M extends EntityModel<? super S>>
        extends RenderLayer<S, M> {
    private final LivingEntityRenderer<?, S, M> renderer;
    private final ShellGearDrawing drawing;

    /** Null until the first shell is drawn; both are read from the render thread only. */
    private @Nullable HeldRule rule;

    private boolean armor;

    /**
     * Builds the layer.
     *
     * @param renderer the renderer it is added to
     * @param drawing the one drawing of this reload
     */
    public ShellGearLayer(LivingEntityRenderer<?, S, M> renderer, ShellGearDrawing drawing) {
        super(renderer);
        this.renderer = renderer;
        this.drawing = drawing;
    }

    @Override
    public void submit(
            PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, S state, float yRot, float xRot) {
        ShellGearState gear = state.getRenderData(ShellGearState.KEY);
        // A state of another entity type is a stale one: the modifier clears it, and this keeps a leak harmless.
        if (gear == null || !gear.kind().equals(state.entityType) || ShellGearDrawing.isOff(gear.kind())) {
            return;
        }
        HeldRule held = rule;
        if (held == null) {
            List<Class<?>> classes =
                    renderer.layers.stream().<Class<?>>map(Object::getClass).toList();
            held = HeldRule.of(classes, renderer.getModel() instanceof ArmedModel);
            armor = renderer.layers.stream().noneMatch(layer -> layer instanceof HumanoidArmorLayer);
            rule = held;
        }
        drawing.draw(gear, state, getParentModel(), armor, held, poseStack, collector);
    }
}
