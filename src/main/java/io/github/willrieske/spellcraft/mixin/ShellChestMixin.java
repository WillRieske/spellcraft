package io.github.willrieske.spellcraft.mixin;

import io.github.willrieske.spellcraft.morph.Shells;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.animal.equine.AbstractChestedHorse;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A donkey, mule or llama shell takes no chest from a dispenser. {@code EquipChestBehavior} puts the chest in through
 * the entity's slot 499, past {@code canEquipWithDispenser}; the chest would be lost with the morph. The dispenser then
 * drops it. The same slot answers the {@code /item} command, which a shell then refuses too. {@code require = 1}.
 *
 * <p>Morph Part 4 spec §5 (No copy may become an item).
 */
@Mixin(AbstractChestedHorse.class)
abstract class ShellChestMixin {
    /**
     * A shell has no chest slot.
     *
     * @param slot the slot number asked for
     * @param cir the answer, set to none for a shell and slot 499
     */
    @Inject(method = "getSlot", at = @At("HEAD"), cancellable = true, require = 1)
    @SuppressWarnings("UnusedMethod") // invoked by Mixin at runtime, not by Java code
    private void spellcraft$aShellHasNoChestSlot(int slot, CallbackInfoReturnable<@Nullable SlotAccess> cir) {
        if (slot == 499 && Shells.isShell((AbstractChestedHorse) (Object) this)) {
            cir.setReturnValue(null);
        }
    }
}
