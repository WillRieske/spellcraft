package io.github.willrieske.spellcraft.inventing;

import io.github.willrieske.spellcraft.Spellcraft;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AnvilUpdateEvent;
import net.neoforged.neoforge.event.GrindstoneEvent;

/**
 * Keeps a copy from being changed at the anvil and the grindstone. Left alone, an anvil repairs one copy with
 * another, renames it, and lets a creative player put any book on it; a grindstone strips a copy's enchantments and
 * pays their XP back. A copy and its description must always agree, apart from wear.
 *
 * <p>Inventing spec §4.4.
 */
@EventBusSubscriber(modid = Spellcraft.MODID)
public final class CopyGuards {
    /** Not instantiable: every member is static. */
    private CopyGuards() {}

    /**
     * The anvil refuses a copy in either slot.
     *
     * @param event the anvil's update
     */
    @SubscribeEvent
    public static void onAnvil(AnvilUpdateEvent event) {
        if (InventionStacks.isCopy(event.getLeft()) || InventionStacks.isCopy(event.getRight())) {
            event.setCanceled(true);
        }
    }

    /**
     * The grindstone refuses a copy in either slot.
     *
     * @param event the grindstone's update
     */
    @SubscribeEvent
    public static void onGrindstone(GrindstoneEvent.OnPlaceItem event) {
        if (InventionStacks.isCopy(event.getTopItem()) || InventionStacks.isCopy(event.getBottomItem())) {
            event.setCanceled(true);
        }
    }
}
