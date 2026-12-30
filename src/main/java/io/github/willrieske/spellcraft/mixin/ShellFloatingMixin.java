package io.github.willrieske.spellcraft.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.willrieske.spellcraft.morph.ShellMotion;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Keeps a server that forbids flying from kicking the rider of a shell that can fly. {@code handleMoveVehicle} counts the
 * ticks a vehicle floats unless the vehicle says it is a flying one, which only a grown happy ghast does; no event sits
 * between that check and the kick. The no-gravity flag would serve too, but a bee or a blaze needs gravity when it walks.
 * {@code require = 1}. Morph Movement spec §2.8, §11.5.
 */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class ShellFloatingMixin {
    /**
     * A shell of a kind that flies, or a Ghast, Phantom or Allay by class, is a flying vehicle.
     *
     * @param vehicle the vehicle that moved
     * @param original vanilla's answer
     * @return whether it may float
     */
    @WrapOperation(
            method = "handleMoveVehicle",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;isFlyingVehicle()Z"),
            require = 1)
    @SuppressWarnings("UnusedMethod") // invoked by Mixin at runtime, not by Java code
    private boolean spellcraft$shellsMayFloat(Entity vehicle, Operation<Boolean> original) {
        return ShellMotion.mayFloat(vehicle) || original.call(vehicle);
    }
}
