package io.github.willrieske.spellcraft.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.willrieske.spellcraft.morph.ShellGear;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Adds the protection enchantments of a morphed player's extra stacks to what vanilla counts for the worn ones: the
 * count walks the equipment slots, and the extra slots are not equipment. {@code require = 1}. The handler is thin:
 * {@link ShellGear#protection}.
 *
 * <p>Morph Part 4 spec §4 (Protection).
 */
@Mixin(EnchantmentHelper.class)
abstract class ExtraProtectionMixin {
    /**
     * Adds the extra stacks' protection.
     *
     * @param original vanilla's total
     * @param level the level
     * @param victim the one hit
     * @param source the hit
     * @return the total with the extra stacks'
     */
    @ModifyReturnValue(method = "getDamageProtection", at = @At("RETURN"), require = 1)
    @SuppressWarnings("UnusedMethod") // invoked by Mixin at runtime, not by Java code
    private static float spellcraft$addTheExtraStacks(
            float original, ServerLevel level, LivingEntity victim, DamageSource source) {
        return original + ShellGear.protection(level, victim, source);
    }
}
