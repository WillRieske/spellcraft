package io.github.willrieske.spellcraft.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.willrieske.spellcraft.morph.Shells;
import net.minecraft.world.entity.animal.golem.CopperGolem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Keeps a copper golem shell from turning into a statue. A fully oxidized golem rolls for it on every tick through
 * {@code updateWeathering}, called from {@code tick()} whether or not its brain runs, and {@code turnToStatue}
 * discards the mob, which drops its rider out (CopperGolem.java:263-282, :288). No event reaches the roll, so this
 * changes the answer of the private {@code canTurnToStatue} for a shell; its tarnishing is left alone. {@code
 * require = 1}. The handler is thin: {@link Shells#blocksStatue}.
 *
 * <p>Morph spec §6.21, §14 (Special kinds).
 */
@Mixin(CopperGolem.class)
abstract class ShellCopperGolemMixin {
    /**
     * A shell never turns into a statue.
     *
     * @param original vanilla's answer (a roll of 0.58 percent in air)
     * @return false for a shell, else vanilla's answer
     */
    @ModifyReturnValue(method = "canTurnToStatue", at = @At("RETURN"), require = 1)
    @SuppressWarnings("UnusedMethod") // invoked by Mixin at runtime, not by Java code
    private boolean spellcraft$shellStaysAGolem(boolean original) {
        return original && !Shells.blocksStatue((CopperGolem) (Object) this);
    }
}
