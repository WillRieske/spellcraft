package io.github.willrieske.spellcraft.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.willrieske.spellcraft.morph.Shells;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A shell shows no mount hearts: the rider's food bar asks the vehicle whether to show its health, and answering no
 * brings the food bar back. Mixin because canceling the hearts layer would not bring the food bar back. {@code require
 * = 1}.
 *
 * <p>Morph Part 3 spec §9 (HUD).
 */
@Mixin(Entity.class)
abstract class ShellHealthBarMixin {
    /**
     * A shell does not show its health as a mount's hearts.
     *
     * @param original vanilla's answer
     * @return false for a shell, else vanilla's answer
     */
    @ModifyReturnValue(method = "showVehicleHealth", at = @At("RETURN"), require = 1)
    @SuppressWarnings("UnusedMethod") // invoked by Mixin at runtime, not by Java code
    private boolean spellcraft$aShellShowsNoHearts(boolean original) {
        return original && !Shells.isShell((Entity) (Object) this);
    }
}
