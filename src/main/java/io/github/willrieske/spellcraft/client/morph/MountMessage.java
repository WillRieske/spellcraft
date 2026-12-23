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
 * Holds back the "Press Shift to dismount" line (and its narration) for two client ticks, because at a login a shell's
 * marker arrives after its passengers. The client drains its packet queue and then ticks in the same pass, so one tick
 * would end microseconds after the call and cover only packets already queued; two ticks give a marker that arrives
 * just after the drain a whole tick to come. The class counts the ticks itself: a held call runs at the end of the
 * second client tick after it was held, and only if the vehicle turns out to be no shell, is not removed and still
 * carries the player.
 *
 * <p>Morph Part 3 spec §9 (HUD).
 */
@EventBusSubscriber(modid = Spellcraft.MODID, value = Dist.CLIENT)
public final class MountMessage {
    /** How many client ticks a message is held: the call runs at the end of the last of them. */
    static final int HOLD_TICKS = 2;

    /**
     * One held message: the vehicle it was for, the call that shows it and the client ticks that have ended since it
     * was held.
     */
    record Held(Entity vehicle, Runnable show, int ticks) {}

    private static final List<Held> HELD = new ArrayList<>();

    private MountMessage() {}

    /**
     * Keeps {@code show} for {@value #HOLD_TICKS} client ticks instead of running it now.
     *
     * @param vehicle the entity the player just mounted
     * @param show the call that shows the line or narrates it (it calls the hud or the narrator directly)
     */
    public static void hold(Entity vehicle, Runnable show) {
        HELD.add(new Held(vehicle, show, 0));
    }

    /**
     * Counts one ended client tick for every held call. Those that have waited {@link #HOLD_TICKS} ticks leave
     * {@code held} and come back, in the order they were held; the others stay in it.
     *
     * @param held the held calls, which this changes
     * @return the calls that are due
     */
    static List<Held> advance(List<Held> held) {
        List<Held> due = new ArrayList<>();
        List<Held> waiting = new ArrayList<>();
        for (Held call : held) {
            Held aged = new Held(call.vehicle(), call.show(), call.ticks() + 1);
            (aged.ticks() >= HOLD_TICKS ? due : waiting).add(aged);
        }
        held.clear();
        held.addAll(waiting);
        return due;
    }

    /**
     * Runs the held calls that are due, whose vehicle is no shell, is not removed and still carries the player, and
     * counts the tick for the others.
     *
     * @param event the end of a client tick
     */
    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (HELD.isEmpty()) {
            return;
        }
        Player player = Minecraft.getInstance().player;
        for (Held held : advance(HELD)) {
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
