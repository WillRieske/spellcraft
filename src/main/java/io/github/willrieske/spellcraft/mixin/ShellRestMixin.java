package io.github.willrieske.spellcraft.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.willrieske.spellcraft.morph.Shells;
import net.minecraft.world.entity.monster.Monster;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A shell never keeps a player from resting: vanilla refuses a bed with a monster nearby, so without this a zombie
 * shell could never sleep, nor its neighbors. Mixin because 26.3 never posts the sleep event for it. A zombified
 * piglin has its own answer (only when angry at the player), which this does not reach. {@code require = 1}.
 *
 * <p>Morph Part 3 spec D10.
 */
@Mixin(Monster.class)
abstract class ShellRestMixin {
    /**
     * A shell does not prevent rest.
     *
     * @param original vanilla's answer
     * @return false for a shell, else vanilla's answer
     */
    @ModifyReturnValue(method = "isPreventingPlayerRest", at = @At("RETURN"), require = 1)
    @SuppressWarnings("UnusedMethod") // invoked by Mixin at runtime, not by Java code
    private boolean spellcraft$aShellKeepsNobodyAwake(boolean original) {
        return original && !Shells.isShell((Monster) (Object) this);
    }
}
