package io.github.willrieske.spellcraft.morph;

import io.github.willrieske.spellcraft.Spellcraft;
import io.github.willrieske.spellcraft.spell.rules.Rainbow;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The show of a collect: a happy sound, a burst of confetti at once, and rainbow stars that rise above the player's
 * head for a second. Vanilla particles sent from the server (as {@code ScrollFx} does), so every player nearby sees
 * them; no new particle type. Server thread only. Morph spec §2.6, §15 (Drawing).
 */
@EventBusSubscriber(modid = Spellcraft.MODID)
public final class Celebrations {
    /** How long the stars rise, in ticks. */
    public static final int STAR_TICKS = 20;

    private static final double STAR_RING = 0.5;
    private static final double STAR_START = 0.4;
    private static final double STAR_RISE = 0.05;
    private static final float STAR_SIZE = 1.2F;
    private static final int CONFETTI_EACH = 8;
    private static final int SPARKS = 20;

    /**
     * Each celebrating player's id, with the player and the ticks its stars have risen. Keyed by id and not by the
     * player: a respawned player is a new object with the old one's id, and {@code put} on a map keyed by the player
     * would keep the old, removed key.
     */
    private static final Map<UUID, Show> RUNNING = new HashMap<>();

    /** One running show. */
    private record Show(ServerPlayer player, int tick) {}

    private Celebrations() {}

    /**
     * Starts the show for {@code player}: the sound and the confetti now, the stars over the next {@link #STAR_TICKS}.
     *
     * @param player the collector
     */
    public static void start(ServerPlayer player) {
        ServerLevel level = player.level();
        level.playSound(
                null,
                player.getX(),
                player.getY(),
                player.getZ(),
                SoundEvents.PLAYER_LEVELUP,
                SoundSource.PLAYERS,
                1.0F,
                1.2F);
        double y = player.getEyeY() + STAR_START;
        for (int color : Rainbow.COLORS) {
            level.sendParticles(
                    new DustParticleOptions(color, 1.0F),
                    player.getX(),
                    y,
                    player.getZ(),
                    CONFETTI_EACH,
                    0.6,
                    0.4,
                    0.6,
                    0.0);
        }
        level.sendParticles(ParticleTypes.FIREWORK, player.getX(), y, player.getZ(), SPARKS, 0.3, 0.3, 0.3, 0.15);
        RUNNING.put(player.getUUID(), new Show(player, 0));
    }

    /**
     * Whether {@code player}'s stars are still rising.
     *
     * @param player any player
     * @return true during the show
     */
    public static boolean isRunning(ServerPlayer player) {
        return RUNNING.containsKey(player.getUUID());
    }

    /**
     * Sends one ring of seven stars per celebrating player, a little higher each tick, and ends finished shows.
     *
     * @param event the server's end of tick
     */
    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (RUNNING.isEmpty()) {
            return;
        }
        for (Show show : new ArrayList<>(RUNNING.values())) {
            ServerPlayer player = show.player();
            int tick = show.tick();
            if (player.isRemoved() || tick >= STAR_TICKS) {
                RUNNING.remove(player.getUUID());
                continue;
            }
            ServerLevel level = player.level();
            double y = player.getEyeY() + STAR_START + tick * STAR_RISE;
            for (int i = 0; i < Rainbow.COLORS.size(); i++) {
                double angle = tick * 0.6 + i * (2 * Math.PI / Rainbow.COLORS.size());
                level.sendParticles(
                        new DustParticleOptions(Rainbow.COLORS.get(i), STAR_SIZE),
                        player.getX() + STAR_RING * Math.cos(angle),
                        y,
                        player.getZ() + STAR_RING * Math.sin(angle),
                        1,
                        0.0,
                        0.0,
                        0.0,
                        0.0);
            }
            RUNNING.put(player.getUUID(), new Show(player, tick + 1));
        }
    }

    /**
     * Forgets every show when the server stops.
     *
     * @param event the server stop
     */
    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        RUNNING.clear();
    }
}
