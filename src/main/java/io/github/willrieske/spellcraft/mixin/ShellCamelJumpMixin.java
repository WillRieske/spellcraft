package io.github.willrieske.spellcraft.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.willrieske.spellcraft.morph.ShellMotion;
import net.minecraft.world.entity.animal.camel.Camel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Lets the rider of a camel shell charge a dash without a saddle: {@code Camel.onPlayerJump} asks for the saddle before
 * {@code AbstractHorse} does. Its {@code canJump} asks only {@code AbstractHorse}'s, which {@code ShellHorseJumpMixin}
 * answers. {@code require = 1}. Morph Movement spec §6.1, §13.2.
 */
@Mixin(Camel.class)
abstract class ShellCamelJumpMixin {
    /**
     * A shell with a jump bar counts as saddled when the rider lets go of the key.
     *
     * @param camel the camel
     * @param original whether it wears a saddle
     * @return whether the dash counts
     */
    @WrapOperation(
            method = "onPlayerJump",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/animal/camel/Camel;isSaddled()Z"),
            require = 1)
    @SuppressWarnings("UnusedMethod") // invoked by Mixin at runtime, not by Java code
    private boolean spellcraft$shellCamelDashes(Camel camel, Operation<Boolean> original) {
        return ShellMotion.hasJumpBar(camel) || original.call(camel);
    }
}
