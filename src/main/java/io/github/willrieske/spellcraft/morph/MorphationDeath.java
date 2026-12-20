package io.github.willrieske.spellcraft.morph;

import io.github.willrieske.spellcraft.Spellcraft;
import io.github.willrieske.spellcraft.effect.ModEffects;
import io.github.willrieske.spellcraft.spell.Spells;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Morphation outlives a death. The effect is gone by the time {@code PlayerEvent.Clone} is posted (the old player is
 * removed first, which clears its effects: docs/api-notes.md §29, Effects through a respawn), so the death remembers it
 * and the respawn gives it back. Morph spec §1.5, §12.
 */
@EventBusSubscriber(modid = Spellcraft.MODID)
public final class MorphationDeath {
    private MorphationDeath() {}

    /**
     * Writes whether a dying player has Morphation right now (set or cleared, never only set). Lowest priority and not
     * for canceled events; a death another mod cancels after this handler leaves a flag that the next death overwrites.
     *
     * @param event any living entity's death
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            player.setData(MorphAttachments.MORPHATION_AT_DEATH, player.hasEffect(ModEffects.MORPHATION));
        }
    }

    /**
     * Gives Morphation to the respawned player when the dead one had it.
     *
     * @param event a player copied into a new one
     */
    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        if (event.isWasDeath()
                && event.getOriginal()
                        .getExistingData(MorphAttachments.MORPHATION_AT_DEATH)
                        .orElse(false)) {
            Spells.cast(
                    event.getEntity(),
                    Spells.MORPH,
                    Spells.MORPH.durationTicks().getAsInt());
        }
    }
}
