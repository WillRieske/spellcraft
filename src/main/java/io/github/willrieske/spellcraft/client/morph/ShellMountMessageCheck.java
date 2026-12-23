package io.github.willrieske.spellcraft.client.morph;

import io.github.willrieske.spellcraft.Spellcraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.data.event.GatherDataEvent;

/**
 * Proves {@code ShellMountMessageMixin} applies, during {@code ./gradlew runData}: it loads the Mixin's target class,
 * which makes Mixin transform it, and a target that moved ({@code require = 1}) throws while it does. Without this the
 * Mixin is first checked when a world is joined, which only a playtest reaches. Loading the class does not run its
 * initializer.
 *
 * <p>Morph Part 3 spec §9 (HUD), §12.
 */
@EventBusSubscriber(modid = Spellcraft.MODID, value = Dist.CLIENT)
public final class ShellMountMessageCheck {
    private static final String TARGET = "net.minecraft.client.multiplayer.ClientPacketListener";

    private ShellMountMessageCheck() {}

    /**
     * Loads the target class and fails the datagen run if the Mixin does not apply to it.
     *
     * @param event the client datagen event (unused: the event only schedules the check)
     * @throws IllegalStateException if the class cannot be loaded and transformed
     */
    @SubscribeEvent
    @SuppressWarnings("UnusedVariable") // the handler needs the event parameter to be subscribed
    public static void onGatherData(GatherDataEvent.Client event) {
        try {
            Class.forName(TARGET, false, ShellMountMessageCheck.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError e) {
            throw new IllegalStateException("ShellMountMessageMixin does not apply to " + TARGET, e);
        }
    }
}
