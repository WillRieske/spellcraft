package io.github.willrieske.spellcraft.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.willrieske.spellcraft.morph.Shells;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A shell picks up no item lying on the ground. {@code Shells.apply} clears the pick-up flag, but some kinds answer
 * {@code canPickUpLoot} from their own state and ignore it (an allay: "its hand is not empty", which a display copy
 * makes true; a sulfur cube: "it holds nothing"), and they would put a real item into an inventory or slot that is lost
 * with the morph. The pick-up is {@code Mob.aiStep}'s own loop, with no event, so this asks the question there.
 * {@code require = 1}.
 *
 * <p>Morph Part 4 spec §5 (No copy may become an item).
 */
@Mixin(Mob.class)
abstract class ShellPickupMixin {
    /**
     * A shell may not pick up loot, whatever its kind says.
     *
     * @param original the kind's answer
     * @return false for a shell, else the kind's answer
     */
    @ModifyExpressionValue(
            method = "aiStep",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Mob;canPickUpLoot()Z"),
            require = 1)
    @SuppressWarnings("UnusedMethod") // invoked by Mixin at runtime, not by Java code
    private boolean spellcraft$aShellPicksUpNothing(boolean original) {
        return original && !Shells.isShell((Mob) (Object) this);
    }
}
