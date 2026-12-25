package io.github.willrieske.spellcraft.mixin;

import io.github.willrieske.spellcraft.morph.Shells;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * An allay shell shows a change to a stack of the same item. {@code Allay.equipmentHasChanged} answers "unchanged" for
 * two stacks of one item with one potion, so {@code LivingEntity.collectEquipmentChanges} would send no packet and
 * would keep the old look for every player who already tracks the shell (an enchanted, renamed or trimmed copy of the
 * same item). For a shell the answer is the plain stack comparison. The method has no event. {@code require = 1}.
 *
 * <p>Morph Part 4 spec §5.
 */
@Mixin(Allay.class)
abstract class ShellAllayEquipmentMixin {
    /**
     * A shell has changed equipment whenever the two stacks are not equal.
     *
     * @param previous the stack the last tick sent
     * @param current the stack in the slot now
     * @param cir the answer, set for a shell
     */
    @Inject(method = "equipmentHasChanged", at = @At("HEAD"), cancellable = true, require = 1)
    @SuppressWarnings("UnusedMethod") // invoked by Mixin at runtime, not by Java code
    private void spellcraft$aShellShowsEverySlotChange(
            ItemStack previous, ItemStack current, CallbackInfoReturnable<Boolean> cir) {
        if (Shells.isShell((Allay) (Object) this)) {
            cir.setReturnValue(!ItemStack.matches(previous, current));
        }
    }
}
