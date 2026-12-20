package io.github.willrieske.spellcraft.client.morph;

import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.pip.GuiEntityRenderState;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import org.jspecify.annotations.Nullable;

/**
 * A GUI entity picture to be blitted in solid black: vanilla's picture, carried in a type of our own so that
 * {@link SilhouetteRenderer} draws it. Morph spec §4.5, §15.
 *
 * @param picture the picture as vanilla would draw it
 */
record SilhouetteRenderState(GuiEntityRenderState picture) implements PictureInPictureRenderState {
    @Override
    public int x0() {
        return picture.x0();
    }

    @Override
    public int x1() {
        return picture.x1();
    }

    @Override
    public int y0() {
        return picture.y0();
    }

    @Override
    public int y1() {
        return picture.y1();
    }

    @Override
    public float scale() {
        return picture.scale();
    }

    @Override
    public @Nullable ScreenRectangle scissorArea() {
        return picture.scissorArea();
    }

    @Override
    public @Nullable ScreenRectangle bounds() {
        return picture.bounds();
    }
}
