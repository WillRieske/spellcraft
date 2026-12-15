package io.github.willrieske.spellcraft.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.willrieske.spellcraft.morph.Shells;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Stops the sneak key from asking a rider to leave its shell. {@code Player.rideTick} calls {@code stopRiding()}
 * instead of {@code super.rideTick()} while {@code wantsToStopRiding()} is true; the mount rule
 * ({@code Shells.onMount}) refuses the dismount, but the skipped {@code super.rideTick()} is what ticks the rider and
 * moves it with its vehicle, so the answer itself has to change (docs/api-notes.md §29, Getting off). No event reaches
 * it. {@code require = 1}. The handler is thin: {@link Shells#keepsRiding}.
 *
 * <p>Morph spec §6.14, §14 (Steering 3).
 */
@Mixin(Player.class)
abstract class RiderSneakMixin {
    /**
     * A player in a shell never wants to stop riding.
     *
     * @param original vanilla's answer (the sneak key)
     * @return false for a rider, else vanilla's answer
     */
    @ModifyReturnValue(method = "wantsToStopRiding", at = @At("RETURN"), require = 1)
    @SuppressWarnings("UnusedMethod") // invoked by Mixin at runtime, not by Java code
    private boolean spellcraft$riderStaysOn(boolean original) {
        return original && !Shells.keepsRiding((Player) (Object) this);
    }
}
