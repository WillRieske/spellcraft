package io.github.willrieske.spellcraft.client.morph;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.pip.GuiEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3fc;

/**
 * Draws a mob into its picture texture exactly as vanilla's {@code GuiEntityRenderer} does, then blits the texture
 * tinted black: the premultiplied-alpha pipeline multiplies each texel by the vertex color, so black keeps the mob's
 * outline (its alpha) and loses every color. One mob shape, no new shader. Morph spec §4.5, §15.
 */
final class SilhouetteRenderer extends PictureInPictureRenderer<SilhouetteRenderState> {
    /** Opaque black, ARGB. */
    private static final int BLACK = 0xFF000000;

    @Override
    public Class<SilhouetteRenderState> getRenderStateClass() {
        return SilhouetteRenderState.class;
    }

    /** As {@code GuiEntityRenderer.renderToTexture} (build/mc-src/net/minecraft/client/gui/render/pip/GuiEntityRenderer.java). */
    @Override
    protected void renderToTexture(SilhouetteRenderState state, PoseStack poseStack, SubmitNodeCollector collector) {
        GuiEntityRenderState picture = state.picture();
        Minecraft.getInstance().gameRenderer.lighting().setupFor(Lighting.Entry.ENTITY_IN_UI);
        Vector3fc translation = picture.translation();
        poseStack.translate(translation.x(), translation.y(), translation.z());
        poseStack.rotate(picture.rotation());
        Quaternionfc cameraAngle = picture.overrideCameraAngle();
        CameraRenderState camera = new CameraRenderState();
        if (cameraAngle != null) {
            camera.orientation = cameraAngle.conjugate(new Quaternionf()).rotateY((float) Math.PI);
        }
        Minecraft.getInstance()
                .getEntityRenderDispatcher()
                .submit(picture.renderState(), camera, 0.0, 0.0, 0.0, poseStack, collector);
    }

    /** As vanilla's blit, with the black tint instead of white. */
    @Override
    protected void blitTexture(SilhouetteRenderState state, GuiRenderState guiRenderState) {
        guiRenderState.addBlitToCurrentLayer(new BlitRenderState(
                RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA,
                TextureSetup.singleTexture(
                        this.textureView, RenderSystem.getSamplerCache().getRepeat(FilterMode.NEAREST)),
                state.pose(),
                state.x0(),
                state.y0(),
                state.x1(),
                state.y1(),
                0.0F,
                1.0F,
                1.0F,
                0.0F,
                BLACK,
                state.scissorArea(),
                null));
    }

    @Override
    protected float getTranslateY(int height, int guiScale) {
        return height / 2.0F;
    }

    @Override
    protected String getTextureLabel() {
        return "spellcraft silhouette";
    }
}
