package io.github.willrieske.spellcraft.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.willrieske.spellcraft.client.ScribingTooltip;
import io.github.willrieske.spellcraft.scribing.Scribing;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.EnchantmentScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.EnchantmentMenu;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Replaces the name and tooltip of the enchanting table's option buttons while paper is being scribed
 * (docs/api-notes.md §33). Vanilla asks for both every tick, for each button. {@code require = 1}.
 */
@Mixin(EnchantmentScreen.class)
abstract class EnchantmentScreenMixin {
    /** The button's name, which the narrator reads: vanilla's would be the enchantment our placeholder clue names. */
    @ModifyReturnValue(method = "getClue", at = @At("RETURN"), require = 1)
    @SuppressWarnings("UnusedMethod") // invoked by Mixin at runtime, not by Java code
    private @Nullable Component spellcraft$scribingName(@Nullable Component original) {
        return original != null && spellcraft$isScribing() ? ScribingTooltip.title() : original;
    }

    @ModifyReturnValue(method = "getTooltip", at = @At("RETURN"), require = 1)
    @SuppressWarnings("UnusedMethod") // invoked by Mixin at runtime, not by Java code
    private Tooltip spellcraft$scribingTooltip(Tooltip original, int option) {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && spellcraft$isScribing()
                ? ScribingTooltip.tooltip(spellcraft$menu(), option, player)
                : original;
    }

    private boolean spellcraft$isScribing() {
        return Scribing.isScribable(spellcraft$menu().getSlot(0).getItem());
    }

    private EnchantmentMenu spellcraft$menu() {
        return ((EnchantmentScreen) (Object) this).getMenu();
    }
}
