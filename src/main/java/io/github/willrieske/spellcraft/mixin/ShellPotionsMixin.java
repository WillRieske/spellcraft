package io.github.willrieske.spellcraft.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.willrieske.spellcraft.morph.ShellEffects;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Two answers of {@code LivingEntity} that no event reaches: whether healing and harming are turned round
 * ({@code isInvertedHealAndHarm}, which {@code HealOrHarmMobEffect} asks) and whether a splash or a lingering cloud
 * affects it at all ({@code isAffectedByPotions}). A rider answers as its shell for the first and is left out of the
 * second, so a splash lands on the shell once. {@code require = 1}. The handlers are thin: {@link ShellEffects}.
 *
 * <p>Morph spec §6.19.
 */
@Mixin(LivingEntity.class)
abstract class ShellPotionsMixin {
    /**
     * A player in a shell is turned round as its shell is.
     *
     * @param original vanilla's answer
     * @return the shell's answer for a rider, else vanilla's
     */
    @ModifyReturnValue(method = "isInvertedHealAndHarm", at = @At("RETURN"), require = 1)
    @SuppressWarnings("UnusedMethod") // invoked by Mixin at runtime, not by Java code
    private boolean spellcraft$riderIsTurnedLikeItsShell(boolean original) {
        return ShellEffects.inverted((LivingEntity) (Object) this, original);
    }

    /**
     * A player in a shell is not hit by a splash or a cloud: its shell is.
     *
     * @param original vanilla's answer
     * @return false for a rider, else vanilla's answer
     */
    @ModifyReturnValue(method = "isAffectedByPotions", at = @At("RETURN"), require = 1)
    @SuppressWarnings("UnusedMethod") // invoked by Mixin at runtime, not by Java code
    private boolean spellcraft$riderIsNotSplashed(boolean original) {
        return original && !ShellEffects.isRider((LivingEntity) (Object) this);
    }
}
