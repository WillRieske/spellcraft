package io.github.willrieske.spellcraft.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.willrieske.spellcraft.client.morph.ShellDoll;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Draws the shell in place of the player doll in the survival inventory screen, and a frame behind each extra gear slot
 * the shape has, right after the panel's background. Both are {@link ShellDoll}'s work; vanilla's call is made when it
 * returns false. The one call {@code require = 1}.
 *
 * <p>Morph Part 4 spec §7, §10.
 */
@Mixin(InventoryScreen.class)
abstract class ShellInventoryScreenMixin {
    /**
     * Draws the frames, then the shell, or vanilla's doll.
     *
     * @param graphics the GUI
     * @param x0 the doll box's left
     * @param y0 the doll box's top
     * @param x1 the doll box's right
     * @param y1 the doll box's bottom
     * @param size vanilla's size for the player
     * @param offsetY vanilla's offset
     * @param entity the player
     * @param original vanilla's call
     */
    @WrapOperation(
            method = "extractBackground",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/gui/screens/social/EntityPortraitWidget;extractEntityInInventoryFollowsMouse(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIIIFFLnet/minecraft/world/entity/Entity;)V"),
            require = 1)
    @SuppressWarnings("UnusedMethod") // invoked by Mixin at runtime, not by Java code
    private void spellcraft$drawShell(
            GuiGraphicsExtractor graphics,
            int x0,
            int y0,
            int x1,
            int y1,
            float size,
            float offsetY,
            Entity entity,
            Operation<Void> original) {
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) (Object) this;
        ShellDoll.drawFrames(graphics, screen.getMenu().slots, screen.leftPos, screen.topPos);
        if (!ShellDoll.draw(graphics, x0, y0, x1, y1)) {
            original.call(graphics, x0, y0, x1, y1, size, offsetY, entity);
        }
    }
}
