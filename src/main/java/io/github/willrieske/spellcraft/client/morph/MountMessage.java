package io.github.willrieske.spellcraft.client.morph;

import io.github.willrieske.spellcraft.Spellcraft;
import io.github.willrieske.spellcraft.morph.Shells;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Holds back the "Press Shift to dismount" line (and its narration) for one tick, because at a login a shell's marker
 * arrives after its passengers. The held calls run on the next client tick only if the vehicle turns out to be no
 * shell, is not removed and still carries the player.
 *
 * <p>Morph Part 3 spec §9 (HUD).
 */
@EventBusSubscriber(modid = Spellcraft.MODID, value = Dist.CLIENT)
public final class MountMessage {
    /** One held message: the vehicle it was for and the call that shows it. */
    private record Held(Entity vehicle, Runnable show) {}

    private static final List<Held> HELD = new ArrayList<>();

    private MountMessage() {}

    /**
     * Keeps {@code show} for the next tick instead of running it now.
     *
     * @param vehicle the entity the player just mounted
     * @param show the call that shows the line or narrates it (it calls the hud or the narrator directly)
     */
    public static void hold(Entity vehicle, Runnable show) {
        HELD.add(new Held(vehicle, show));
    }

    /**
     * Runs the held calls whose vehicle is no shell, is not removed and still carries the player, then forgets them
     * all.
     *
     * @param event the end of a client tick
     */
    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (HELD.isEmpty()) {
            return;
        }
        List<Held> due = List.copyOf(HELD);
        HELD.clear();
        Player player = Minecraft.getInstance().player;
        for (Held held : due) {
            Entity vehicle = held.vehicle();
            if (player != null && !Shells.isShell(vehicle) && !vehicle.isRemoved() && vehicle.hasPassenger(player)) {
                held.show().run();
            }
        }
    }

    /**
     * Forgets the held calls when the player leaves a world.
     *
     * @param event the logout
     */
    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        HELD.clear();
    }
}
