package io.github.willrieske.spellcraft.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.willrieske.spellcraft.morph.Shells;
import java.util.function.Predicate;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The crosshair looks through the player's own shell, so a click reaches the block or mob behind it. A morphed player's
 * eyes are inside their shell, and vanilla's searches then answer the shell, before any block. No event sits between
 * the search and the click that could name another target. Two searches read the filter: {@code raycastHitResult} for
 * an item with its own reach (a spear), and {@code pick} for the rest. Both {@code require = 1}.
 *
 * <p>Morph spec §6.22.
 */
@Mixin(LocalPlayer.class)
abstract class OwnShellCrosshairMixin {
    /**
     * Takes the viewer's own shell out of the search for an item with its own reach.
     *
     * @param pickable vanilla's filter
     * @param partialTicks the frame's part of a tick
     * @param cameraEntity whose eyes the search starts at
     * @return the filter to search with
     */
    @ModifyExpressionValue(
            method = "raycastHitResult",
            at =
                    @At(
                            value = "FIELD",
                            target =
                                    "Lnet/minecraft/world/entity/EntitySelector;CAN_BE_PICKED:Ljava/util/function/Predicate;"),
            require = 1)
    // Invoked by Mixin at runtime, not by Java code. The unused partialTicks must stay: Mixin captures the
    // method's parameters in order, and cameraEntity comes after it.
    @SuppressWarnings({"UnusedMethod", "UnusedVariable"})
    private Predicate<Entity> spellcraft$itemReachLooksThroughOwnShell(
            Predicate<Entity> pickable, float partialTicks, Entity cameraEntity) {
        return Shells.lookingThroughOwnShell(cameraEntity, pickable);
    }

    /**
     * Takes the viewer's own shell out of the normal search. Static, as {@code pick} is.
     *
     * @param pickable vanilla's filter
     * @param cameraEntity whose eyes the search starts at
     * @return the filter to search with
     */
    @ModifyExpressionValue(
            method = "pick",
            at =
                    @At(
                            value = "FIELD",
                            target =
                                    "Lnet/minecraft/world/entity/EntitySelector;CAN_BE_PICKED:Ljava/util/function/Predicate;"),
            require = 1)
    // Invoked by Mixin at runtime, not by Java code.
    @SuppressWarnings("UnusedMethod")
    private static Predicate<Entity> spellcraft$crosshairLooksThroughOwnShell(
            Predicate<Entity> pickable, Entity cameraEntity) {
        return Shells.lookingThroughOwnShell(cameraEntity, pickable);
    }
}
