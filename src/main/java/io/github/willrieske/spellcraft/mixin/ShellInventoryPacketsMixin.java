package io.github.willrieske.spellcraft.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import io.github.willrieske.spellcraft.morph.ExtraSlots;
import io.github.willrieske.spellcraft.morph.Shells;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.HasCustomInventoryScreen;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * Two packet rules for a shell's rider: the creative inventory packet may name an extra slot, and the mount's inventory
 * key does not open the shell's own screen. Mixin because no event reaches either. {@code require = 1}.
 *
 * <p>Morph Part 4 spec §4.
 */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class ShellInventoryPacketsMixin {
    @Shadow
    public ServerPlayer player;

    @ModifyConstant(method = "handleSetCreativeModeSlot", constant = @Constant(intValue = 45), require = 1)
    @SuppressWarnings("UnusedMethod") // invoked by Mixin at runtime, not by Java code
    private int spellcraft$creativeBound(int last, ServerboundSetCreativeModeSlotPacket packet) {
        return ExtraSlots.creativeBound(player.inventoryMenu, packet.slotNum(), last);
    }

    @WrapWithCondition(
            method = "handlePlayerCommand",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/HasCustomInventoryScreen;openCustomInventoryScreen(Lnet/minecraft/world/entity/player/Player;)V"),
            require = 1)
    @SuppressWarnings({"UnusedMethod", "UnusedVariable"}) // invoked by Mixin at runtime, not by Java code
    private boolean spellcraft$noScreenForAShell(HasCustomInventoryScreen vehicle, Player rider) {
        return Shells.shellOf(rider) == null;
    }
}
