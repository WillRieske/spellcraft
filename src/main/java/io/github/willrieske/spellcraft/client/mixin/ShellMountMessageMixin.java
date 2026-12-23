package io.github.willrieske.spellcraft.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.willrieske.spellcraft.client.morph.MountMessage;
import net.minecraft.client.GameNarrator;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Holds back the mount line and its narration when the vehicle is a mob, so {@link MountMessage} can drop them if the
 * mob turns out to be a shell (its marker arrives after its passengers). No event covers the line. Both calls
 * {@code require = 1}, so a Minecraft update that moves one fails at the first world joined, not silently.
 *
 * <p>Morph Part 3 spec §9 (HUD).
 */
@Mixin(ClientPacketListener.class)
abstract class ShellMountMessageMixin {
    /**
     * Keeps the on-screen line for a mob vehicle.
     *
     * @param hud the hud
     * @param message the line
     * @param animate whether it animates
     * @param original the call
     * @param vehicle the entity the packet says the player now rides
     */
    @WrapOperation(
            method = "handleSetEntityPassengersPacket",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/gui/Hud;setOverlayMessage(Lnet/minecraft/network/chat/Component;Z)V"),
            require = 1)
    @SuppressWarnings("UnusedMethod") // invoked by Mixin at runtime, not by Java code
    private void spellcraft$holdTheLine(
            Hud hud, Component message, boolean animate, Operation<Void> original, @Local(ordinal = 0) Entity vehicle) {
        if (vehicle instanceof Mob) {
            MountMessage.hold(vehicle, () -> hud.setOverlayMessage(message, animate));
        } else {
            original.call(hud, message, animate);
        }
    }

    /**
     * Keeps the narration for a mob vehicle.
     *
     * @param narrator the narrator
     * @param message the line
     * @param original the call
     * @param vehicle the entity the packet says the player now rides
     */
    @WrapOperation(
            method = "handleSetEntityPassengersPacket",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/GameNarrator;saySystemNow(Lnet/minecraft/network/chat/Component;)V"),
            require = 1)
    @SuppressWarnings("UnusedMethod") // invoked by Mixin at runtime, not by Java code
    private void spellcraft$holdTheNarration(
            GameNarrator narrator, Component message, Operation<Void> original, @Local(ordinal = 0) Entity vehicle) {
        if (vehicle instanceof Mob) {
            MountMessage.hold(vehicle, () -> narrator.saySystemNow(message));
        } else {
            original.call(narrator, message);
        }
    }
}
