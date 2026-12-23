package io.github.willrieske.spellcraft.morph;

import io.github.willrieske.spellcraft.Spellcraft;
import io.github.willrieske.spellcraft.spell.rules.MorphRules;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.dolphin.Dolphin;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingBreatheEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * What a rider shares of its shell's body: the breath it shows (the shell's own air, as a share of the player's), and
 * the speed at which it mines. Morph spec §6.18, §6.20; Morph Part 3 spec D9.
 */
@EventBusSubscriber(modid = Spellcraft.MODID)
public final class ShellLife {
    /** Vanilla's full moisture of a dolphin ({@code Dolphin.TOTAL_MOISTNESS_LEVEL}, private). */
    private static final int DOLPHIN_MOISTURE = 2400;

    private ShellLife() {}

    /**
     * Leaves the air of a rider to {@link #breathe}: the rider is always told it can breathe and refills nothing, so
     * vanilla neither drowns it nor fills its air by itself. The shell breathes (or drowns) for it. Morph spec §6.18.
     *
     * @param event any living entity's breath, each tick
     */
    @SubscribeEvent
    public static void onBreathe(LivingBreatheEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && Shells.shellOf(player) != null) {
            event.setCanBreathe(true); // the shell's breath decides; see breathe
            event.setRefillAirAmount(0);
        }
    }

    /**
     * Shows a rider the breath of its shell, at the end of the rider's tick (the shell has ticked before it).
     *
     * @param event the end of any entity's tick
     */
    @SubscribeEvent
    public static void onRiderTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer rider) {
            Mob shell = Shells.shellOf(rider);
            if (shell != null) {
                breathe(rider, shell);
            }
        }
    }

    /**
     * Sets the rider's air to the shell's share of its full air. A dolphin dries out by moisture, not by air, so the
     * lower of the two is shown. Morph spec §6.18.
     */
    private static void breathe(ServerPlayer rider, Mob shell) {
        int air = MorphRules.breath(shell.getAirSupply(), shell.getMaxAirSupply(), rider.getMaxAirSupply());
        if (shell instanceof Dolphin dolphin) { // 2400 is Dolphin.TOTAL_MOISTNESS_LEVEL (private)
            air = Math.min(
                    air, MorphRules.breath(dolphin.getMoistnessLevel(), DOLPHIN_MOISTURE, rider.getMaxAirSupply()));
        }
        rider.setAirSupply(air);
    }

    /**
     * Takes back the fifth that vanilla takes off a player's mining speed for not standing on the ground, which a
     * passenger never does. Player.java:244, :626 (the division happens before this event). Morph spec §6.20.
     *
     * @param event a player's mining speed for a block
     */
    @SubscribeEvent
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        if (Shells.shellOf(event.getEntity()) != null) {
            event.setNewSpeed(event.getNewSpeed() * 5.0F);
        }
    }
}
