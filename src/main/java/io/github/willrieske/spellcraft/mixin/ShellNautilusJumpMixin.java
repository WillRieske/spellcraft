package io.github.willrieske.spellcraft.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.willrieske.spellcraft.morph.ShellMotion;
import net.minecraft.world.entity.animal.nautilus.AbstractNautilus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Lets the rider of a nautilus shell charge a dash without a saddle, as {@code ShellHorseJumpMixin} does for a horse: this
 * class has its own {@code canJump} and {@code onPlayerJump}. {@code require = 1} for each method. Morph Movement spec §6.1,
 * §13.2.
 */
@Mixin(AbstractNautilus.class)
abstract class ShellNautilusJumpMixin {
    /**
     * A shell with a jump bar counts as saddled when it asks whether it may jump.
     *
     * @param nautilus the nautilus
     * @param original whether it wears a saddle
     * @return whether it may jump
     */
    @WrapOperation(
            method = "canJump",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/world/entity/animal/nautilus/AbstractNautilus;isSaddled()Z"),
            require = 1)
    @SuppressWarnings("UnusedMethod") // invoked by Mixin at runtime, not by Java code
    private boolean spellcraft$shellCanDash(AbstractNautilus nautilus, Operation<Boolean> original) {
        return ShellMotion.hasJumpBar(nautilus) || original.call(nautilus);
    }

    /**
     * The same when the rider lets go of the key.
     *
     * @param nautilus the nautilus
     * @param original whether it wears a saddle
     * @return whether the jump counts
     */
    @WrapOperation(
            method = "onPlayerJump",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/world/entity/animal/nautilus/AbstractNautilus;isSaddled()Z"),
            require = 1)
    @SuppressWarnings("UnusedMethod") // invoked by Mixin at runtime, not by Java code
    private boolean spellcraft$shellDashes(AbstractNautilus nautilus, Operation<Boolean> original) {
        return ShellMotion.hasJumpBar(nautilus) || original.call(nautilus);
    }
}
