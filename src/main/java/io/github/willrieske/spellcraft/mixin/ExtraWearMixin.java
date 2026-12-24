package io.github.willrieske.spellcraft.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import io.github.willrieske.spellcraft.morph.ShellGear;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Wears a morphed player's extra stacks when vanilla wears the worn ones: right after each call of NeoForge's
 * {@code CommonHooks.onArmorHurt} in {@code doHurtEquipment}, which walks the equipment slots only. {@code require = 1}.
 * The handler is thin: {@link ShellGear#wear}.
 *
 * <p>Morph Part 4 spec §4 (Wear).
 */
@Mixin(LivingEntity.class)
abstract class ExtraWearMixin {
    /**
     * Wears the extra stacks by the same durability damage.
     *
     * @param damageSource the hit
     * @param damage the damage of the pass
     * @param slots the slots the pass names
     * @param ci the callback
     * @param durabilityDamage vanilla's durability damage for the pass
     */
    @Inject(
            method = "doHurtEquipment",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/neoforged/neoforge/common/CommonHooks;onArmorHurt(Lnet/minecraft/world/damagesource/DamageSource;[Lnet/minecraft/world/entity/EquipmentSlot;FLnet/minecraft/world/entity/LivingEntity;)V",
                            shift = At.Shift.AFTER),
            require = 1)
    @SuppressWarnings({"UnusedMethod", "UnusedVariable"
    }) // invoked by Mixin at runtime; vanilla's signature fixes the parameters
    private void spellcraft$wearTheExtraStacks(
            DamageSource damageSource,
            float damage,
            EquipmentSlot[] slots,
            CallbackInfo ci,
            @Local(ordinal = 0) int durabilityDamage) {
        ShellGear.wear((LivingEntity) (Object) this, damageSource, durabilityDamage, slots);
    }
}
