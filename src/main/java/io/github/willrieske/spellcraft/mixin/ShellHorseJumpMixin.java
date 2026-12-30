package io.github.willrieske.spellcraft.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.willrieske.spellcraft.morph.ShellMotion;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Lets the rider of a horse, donkey or mule shell charge a jump without a saddle. The client shows the jump bar, and both
 * sides accept the jump, only if {@code canJump} and {@code onPlayerJump} find a saddle, and no event covers either. A
 * shell has no saddle and cannot be given one. {@code ShellCamelJumpMixin} and {@code ShellNautilusJumpMixin} do the same
 * for the classes with their own code. {@code require = 1} for each method. Morph Movement spec §6.1, §13.2.
 */
@Mixin(AbstractHorse.class)
abstract class ShellHorseJumpMixin {
    /**
     * A shell with a jump bar counts as saddled when it asks whether it may jump.
     *
     * @param horse the horse
     * @param original whether it wears a saddle
     * @return whether it may jump
     */
    @WrapOperation(
            method = "canJump",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/animal/equine/AbstractHorse;isSaddled()Z"),
            require = 1)
    @SuppressWarnings("UnusedMethod") // invoked by Mixin at runtime, not by Java code
    private boolean spellcraft$shellCanJump(AbstractHorse horse, Operation<Boolean> original) {
        return ShellMotion.hasJumpBar(horse) || original.call(horse);
    }

    /**
     * The same when the rider lets go of the key.
     *
     * @param horse the horse
     * @param original whether it wears a saddle
     * @return whether the jump counts
     */
    @WrapOperation(
            method = "onPlayerJump",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/animal/equine/AbstractHorse;isSaddled()Z"),
            require = 1)
    @SuppressWarnings("UnusedMethod") // invoked by Mixin at runtime, not by Java code
    private boolean spellcraft$shellJumps(AbstractHorse horse, Operation<Boolean> original) {
        return ShellMotion.hasJumpBar(horse) || original.call(horse);
    }
}
