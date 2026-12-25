package io.github.willrieske.spellcraft.mixin;

import io.github.willrieske.spellcraft.morph.ExtraSlot;
import io.github.willrieske.spellcraft.morph.ExtraSlots;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Appends the three extra slots to the player's own menu and adds the shift-click rules for them. Mixin because no event
 * reaches the construction of the menu or its quick move. {@code require = 1}.
 *
 * <p>Morph Part 4 spec §4.
 */
@Mixin(InventoryMenu.class)
abstract class ShellInventoryMenuMixin extends AbstractContainerMenu {
    protected ShellInventoryMenuMixin() { // never run: a Mixin's constructor only lets it compile
        super(null, 0);
    }

    @Inject(method = "<init>", at = @At("RETURN"), require = 1)
    @SuppressWarnings({"UnusedMethod", "UnusedVariable"}) // invoked by Mixin at runtime, not by Java code
    private void spellcraft$appendExtraSlots(Inventory inventory, boolean active, Player owner, CallbackInfo ci) {
        ExtraSlots.create(owner).forEach(this::addSlot);
    }

    @Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true, require = 1)
    @SuppressWarnings("UnusedMethod") // invoked by Mixin at runtime, not by Java code
    private void spellcraft$quickMove(Player player, int clicked, CallbackInfoReturnable<ItemStack> cir) {
        Slot from = this.slots.get(clicked);
        int target = ExtraSlots.target((InventoryMenu) (Object) this, player, clicked);
        if (!from.hasItem() || (target < 0 && !(from instanceof ExtraSlot))) {
            return; // vanilla's own rules
        }
        ItemStack stack = from.getItem();
        ItemStack before = stack.copy();
        boolean moved =
                target < 0 ? moveItemStackTo(stack, 9, 45, false) : moveItemStackTo(stack, target, target + 1, false);
        if (!moved) {
            cir.setReturnValue(ItemStack.EMPTY);
            return;
        }
        if (stack.isEmpty()) {
            from.setByPlayer(ItemStack.EMPTY, before);
        } else {
            from.setChanged();
        }
        from.onTake(player, stack);
        cir.setReturnValue(before);
    }
}
