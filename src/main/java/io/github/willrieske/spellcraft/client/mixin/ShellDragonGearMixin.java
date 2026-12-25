package io.github.willrieske.spellcraft.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.willrieske.spellcraft.client.morph.ShellGearDrawing;
import net.minecraft.client.model.monster.dragon.EnderDragonModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EnderDragonRenderer;
import net.minecraft.client.renderer.entity.state.EnderDragonRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws a shell dragon's armor and held item at the end of the dragon's model pose. The ender dragon's renderer is not
 * a living renderer: it has no layers and posts no event for this. The handler is named by its full descriptor,
 * because a bridge method of the same name exists, and injects before the second {@code popPose} (the first pops the
 * death rays). Everything is done in {@link ShellGearDrawing}, which draws into a copy of the stack and catches a
 * failure, so a throw here cannot reach the frame.
 *
 * <p>Morph Part 4 spec D8, §10.
 */
@Mixin(EnderDragonRenderer.class)
abstract class ShellDragonGearMixin {
    @Shadow
    @Final
    private EnderDragonModel model;

    /**
     * Draws the gear of a shell dragon.
     *
     * @param state the dragon's drawing state
     * @param poseStack the renderer's pose stack, inside the model's pose
     * @param collector the collector
     * @param camera the camera (unused)
     * @param ci the callback (unused)
     */
    @Inject(
            method =
                    "submit(Lnet/minecraft/client/renderer/entity/state/EnderDragonRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;popPose()V", ordinal = 1),
            require = 1)
    @SuppressWarnings({"UnusedMethod", "UnusedVariable"}) // invoked by Mixin at runtime, not by Java code
    private void spellcraft$drawGear(
            EnderDragonRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState camera,
            CallbackInfo ci) {
        ShellGearDrawing.drawDragon(state, this.model, poseStack, collector);
    }
}
