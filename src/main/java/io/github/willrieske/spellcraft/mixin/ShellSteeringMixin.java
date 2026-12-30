package io.github.willrieske.spellcraft.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.willrieske.spellcraft.morph.ShellMotion;
import io.github.willrieske.spellcraft.morph.Shells;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Steers a shell by its rider. {@code LivingEntity.travelRidden} (private) asks the vehicle three things:
 * {@code getRiddenInput}, {@code tickRidden} and {@code getRiddenSpeed}, and then moves it with {@code travel}. The
 * defaults of the three questions pass the mob's own input through, turn nothing and use the mob's own speed, so a wolf
 * with a player on it does not move by the player's keys, and only the rideable kinds override them. No event reaches
 * them, so this wraps those three calls and the call of {@code travel} inside {@code travelRidden}: wrapping the call
 * sites, not the methods, covers every subclass override at once. A shell of a rideable kind therefore does not use its
 * own ridden code, but for the kinds with a jump bar, whose {@code tickRidden} runs the charged jump (Morph Movement spec
 * §13). {@code require = 1} on each.
 * The handlers are thin: {@link Shells} and {@link ShellMotion}.
 *
 * <p>Morph spec §6.12, §14 (Steering 2).
 */
@Mixin(LivingEntity.class)
abstract class ShellSteeringMixin {
    /**
     * A shell moves by its rider's input.
     *
     * @param vehicle the ridden mob
     * @param controller the player who controls it
     * @param selfInput the mob's own input
     * @param original the original call
     * @return the input to travel by
     */
    @WrapOperation(
            method = "travelRidden",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/LivingEntity;getRiddenInput(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;"),
            require = 1)
    @SuppressWarnings("UnusedMethod") // invoked by Mixin at runtime, not by Java code
    private Vec3 spellcraft$shellInput(
            LivingEntity vehicle, Player controller, Vec3 selfInput, Operation<Vec3> original) {
        return Shells.isShell(vehicle)
                ? Shells.riddenInput(vehicle, controller)
                : original.call(vehicle, controller, selfInput);
    }

    /**
     * A shell turns to its rider. It takes the jump key only if the kind has no jump bar.
     *
     * @param vehicle the ridden mob
     * @param controller the player who controls it
     * @param riddenInput the input chosen above
     * @param original the original call
     */
    @WrapOperation(
            method = "travelRidden",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/LivingEntity;tickRidden(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/phys/Vec3;)V"),
            require = 1)
    @SuppressWarnings("UnusedMethod") // invoked by Mixin at runtime, not by Java code
    private void spellcraft$shellTurn(
            LivingEntity vehicle, Player controller, Vec3 riddenInput, Operation<Void> original) {
        if (ShellMotion.hasJumpBar(vehicle)) {
            // The kind's own code runs the charged jump; the turn after it is the shell's.
            Vec3 before = vehicle.getDeltaMovement();
            original.call(vehicle, controller, riddenInput);
            ShellMotion.addPush(vehicle, vehicle.getDeltaMovement().subtract(before));
            Shells.turnToRider(vehicle, controller);
        } else if (Shells.isShell(vehicle)) {
            Shells.turnToRider(vehicle, controller);
        } else {
            original.call(vehicle, controller, riddenInput);
        }
    }

    /**
     * A shell moves at its kind's movement speed.
     *
     * @param vehicle the ridden mob
     * @param controller the player who controls it
     * @param original the original call
     * @return the speed to travel at
     */
    @WrapOperation(
            method = "travelRidden",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/LivingEntity;getRiddenSpeed(Lnet/minecraft/world/entity/player/Player;)F"),
            require = 1)
    @SuppressWarnings("UnusedMethod") // invoked by Mixin at runtime, not by Java code
    private float spellcraft$shellSpeed(LivingEntity vehicle, Player controller, Operation<Float> original) {
        return Shells.isShell(vehicle) ? Shells.riddenSpeed(vehicle) : original.call(vehicle, controller);
    }

    /**
     * A shell that flies or swims is moved by {@link ShellMotion}, not by its kind's {@code travel}. Morph Movement spec
     * §11.1.
     *
     * @param vehicle the ridden mob
     * @param riddenInput the input chosen above
     * @param original the original call
     */
    @WrapOperation(
            method = "travelRidden",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/LivingEntity;travel(Lnet/minecraft/world/phys/Vec3;)V"),
            require = 1)
    @SuppressWarnings("UnusedMethod") // invoked by Mixin at runtime, not by Java code
    private void spellcraft$shellTravel(LivingEntity vehicle, Vec3 riddenInput, Operation<Void> original) {
        if (!ShellMotion.travel(vehicle)) {
            original.call(vehicle, riddenInput);
        }
    }
}
