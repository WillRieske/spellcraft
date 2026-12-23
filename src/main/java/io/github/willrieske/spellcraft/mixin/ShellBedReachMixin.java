package io.github.willrieske.spellcraft.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.willrieske.spellcraft.morph.ShellLife;
import io.github.willrieske.spellcraft.morph.Shells;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Whether a bed block is within a player's reach, measured from the shell's feet for a rider: the rider's own position
 * is its shell's eyes, which an enderman's puts over 2 blocks up. {@code require = 1}. The handler is thin:
 * {@link ShellLife#reachesBed}.
 *
 * <p>Morph spec §6.17.
 */
@Mixin(ServerPlayer.class)
abstract class ShellBedReachMixin {
    /**
     * A rider reaches a bed from where its shell stands.
     *
     * @param original vanilla's answer
     * @param bedBlockPos the bed block
     * @return the test from the shell's feet for a rider, else vanilla's answer
     */
    @ModifyReturnValue(method = "isReachableBedBlock", at = @At("RETURN"), require = 1)
    @SuppressWarnings("UnusedMethod") // invoked by Mixin at runtime, not by Java code
    private boolean spellcraft$aRiderReachesFromItsShell(boolean original, BlockPos bedBlockPos) {
        Mob shell = Shells.shellOf((ServerPlayer) (Object) this);
        return shell != null ? ShellLife.reachesBed(shell.position(), bedBlockPos) : original;
    }
}
