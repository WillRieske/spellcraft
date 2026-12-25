package io.github.willrieske.spellcraft.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.willrieske.spellcraft.morph.Shells;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Makes the inventory key open the player's own screen when the vehicle is a shell. Vanilla asks the vehicle's own
 * screen for a horse-like mount, which a shell is not; its answer is true there. The only caller is
 * {@code Minecraft.handleKeybinds}: it sends the open-inventory request when this is true, and opens the player's
 * screen itself when it is false. {@code require = 1}.
 *
 * <p>Morph Part 4 spec §7 ("The key").
 */
@Mixin(MultiPlayerGameMode.class)
abstract class ShellInventoryKeyMixin {
    @Shadow
    @Final
    private Minecraft minecraft;

    /**
     * Answers false for a player inside a shell.
     *
     * @param original vanilla's answer
     * @return vanilla's answer, unless the player sits in a shell
     */
    @ModifyReturnValue(method = "isServerControlledInventory", at = @At("RETURN"), require = 1)
    @SuppressWarnings("UnusedMethod") // invoked by Mixin at runtime, not by Java code
    private boolean spellcraft$shellOpensTheOwnScreen(boolean original) {
        return original && Shells.shellOf(this.minecraft.player) == null;
    }
}
