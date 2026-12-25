package io.github.willrieske.spellcraft.client;

import io.github.willrieske.spellcraft.Spellcraft;
import java.util.List;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.data.event.GatherDataEvent;

/**
 * Proves the client Mixins apply, during {@code ./gradlew runData}: it loads each Mixin's target class, which makes
 * Mixin transform it, and a target that moved ({@code require = 1}) throws while it does. Without this a Mixin is
 * first checked when its class is first used in a game, which only a playtest reaches. Loading a class does not run
 * its initializer.
 *
 * <p>Morph Part 3 spec §9 (HUD), §12.
 */
@EventBusSubscriber(modid = Spellcraft.MODID, value = Dist.CLIENT)
public final class ClientMixinCheck {
    /** The target of every Mixin in {@code spellcraft.client.mixins.json}; {@code ClientMixinCheckTest} keeps it whole. */
    static final List<String> TARGETS = List.of(
            "net.minecraft.client.MouseHandler",
            "net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen",
            "net.minecraft.client.gui.screens.inventory.EnchantmentScreen",
            "net.minecraft.client.gui.screens.inventory.InventoryScreen",
            "net.minecraft.client.multiplayer.ClientPacketListener",
            "net.minecraft.client.multiplayer.MultiPlayerGameMode",
            "net.minecraft.client.player.LocalPlayer",
            "net.minecraft.client.renderer.entity.EnderDragonRenderer");

    private ClientMixinCheck() {}

    /**
     * Loads the target classes and fails the datagen run if a Mixin does not apply.
     *
     * @param event the client datagen event (unused: the event only schedules the check)
     * @throws IllegalStateException if a class cannot be loaded and transformed
     */
    @SubscribeEvent
    @SuppressWarnings("UnusedVariable") // the handler needs the event parameter to be subscribed
    public static void onGatherData(GatherDataEvent.Client event) {
        for (String target : TARGETS) {
            try {
                Class.forName(target, false, ClientMixinCheck.class.getClassLoader());
            } catch (ClassNotFoundException | LinkageError e) {
                throw new IllegalStateException("a client Mixin does not apply to " + target, e);
            }
        }
    }
}
