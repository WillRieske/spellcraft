package io.github.willrieske.spellcraft.mixin;

import io.github.willrieske.spellcraft.morph.Shells;
import net.minecraft.world.entity.monster.cubemob.SulfurCube;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A sulfur cube shell swallows nothing a dispenser offers. {@code EquipSulfurCubeDispenseBehavior} calls
 * {@code SulfurCube.equipItem} directly, past {@code canEquipWithDispenser}; the item would go into the body slot and be
 * lost with the morph. The dispenser then drops it as it does for a cube that cannot swallow. {@code require = 1}.
 *
 * <p>Morph Part 4 spec §5 (No copy may become an item).
 */
@Mixin(SulfurCube.class)
abstract class ShellSulfurCubeMixin {
    /**
     * A shell swallows nothing.
     *
     * @param cir the answer, set to false for a shell
     */
    @Inject(method = "equipItem", at = @At("HEAD"), cancellable = true, require = 1)
    @SuppressWarnings("UnusedMethod") // invoked by Mixin at runtime, not by Java code
    private void spellcraft$aShellSwallowsNothing(CallbackInfoReturnable<Boolean> cir) {
        if (Shells.isShell((SulfurCube) (Object) this)) {
            cir.setReturnValue(false);
        }
    }
}
