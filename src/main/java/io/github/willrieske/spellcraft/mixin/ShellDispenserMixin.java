package io.github.willrieske.spellcraft.mixin;

import io.github.willrieske.spellcraft.morph.Shells;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A dispenser may not dress a shell: the dispenser then treats it as a mob that cannot wear the item. Without this the
 * item would go into a slot that the next refresh empties, and be lost. Mixin because no event is posted for a
 * dispenser's choice of who to dress. {@code require = 1}.
 *
 * <p>Morph Part 4 spec §5 (No copy may become an item).
 */
@Mixin(LivingEntity.class)
abstract class ShellDispenserMixin {
    /**
     * A shell takes nothing from a dispenser.
     *
     * @param cir the answer, set to false for a shell
     */
    @Inject(method = "canEquipWithDispenser", at = @At("HEAD"), cancellable = true, require = 1)
    @SuppressWarnings("UnusedMethod") // invoked by Mixin at runtime, not by Java code
    private void spellcraft$aShellIsNotDressed(CallbackInfoReturnable<Boolean> cir) {
        if (Shells.isShell((LivingEntity) (Object) this)) {
            cir.setReturnValue(false);
        }
    }
}
