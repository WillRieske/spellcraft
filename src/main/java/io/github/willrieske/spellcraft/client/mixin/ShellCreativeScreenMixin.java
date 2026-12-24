package io.github.willrieske.spellcraft.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.willrieske.spellcraft.client.morph.ShellDoll;
import io.github.willrieske.spellcraft.morph.ExtraSlot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The creative inventory tab: draws the shell in place of the player doll and a frame behind each extra gear slot the
 * shape has (as {@link ShellInventoryScreenMixin} does), and puts the extra slots at their own places, because the tab
 * lays out every menu slot from index 5 on by a rule that would put them on the hotbar. The slots appear on the
 * inventory tab only: the other tabs show the item picker's own slots. All calls {@code require = 1}.
 *
 * <p>Morph Part 4 spec §4 (Creative), §7, §10.
 */
@Mixin(CreativeModeInventoryScreen.class)
abstract class ShellCreativeScreenMixin {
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

    /**
     * Gives an extra slot its creative place; every other slot is laid out as vanilla does.
     *
     * @param target the menu slot the wrapper stands for
     * @param index the menu index
     * @param x vanilla's x
     * @param y vanilla's y
     * @param original vanilla's constructor call
     * @return the wrapper
     */
    @WrapOperation(
            method = "showTab",
            at =
                    @At(
                            value = "NEW",
                            target =
                                    "(Lnet/minecraft/world/inventory/Slot;III)Lnet/minecraft/client/gui/screens/inventory/CreativeModeInventoryScreen$SlotWrapper;"),
            require = 1)
    @SuppressWarnings("UnusedMethod") // invoked by Mixin at runtime, not by Java code
    private CreativeModeInventoryScreen.SlotWrapper spellcraft$placeExtra(
            Slot target, int index, int x, int y, Operation<CreativeModeInventoryScreen.SlotWrapper> original) {
        return target instanceof ExtraSlot extra
                ? original.call(target, index, extra.creativeX(), extra.creativeY())
                : original.call(target, index, x, y);
    }
}
