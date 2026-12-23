package io.github.willrieske.spellcraft.client.evoking;

import io.github.willrieske.spellcraft.Spellcraft;
import io.github.willrieske.spellcraft.evoking.ModEntities;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.registries.DependentDeferredRegister;

/**
 * Registers the entity renderers of Evoking II: the Bound Vex (a copy of vanilla's vex renderer and the armor layer,
 * Evoking II spec §3.1, Part 3 spec §6), the Mirror image and the villager ghost (Parts 6-7 spec §7.2, §9).
 *
 * <p>Functional spec §8.11, §13.2, §16.3.
 */
public final class BoundVexRenderers {
    /** Renderers are entries of a client registry, each under its entity type's own id (docs/api-notes.md §33). */
    private static final DependentDeferredRegister.EntityRenderers RENDERERS =
            DependentDeferredRegister.createEntityRenderers(Spellcraft.MODID);

    static {
        // BoundVexRenderer repeats vanilla's VexRenderer (a Bound Vex is no Vex), charging texture included
        // (docs/api-notes.md §21), plus the armor layer.
        RENDERERS.registerRenderer(ModEntities.BOUND_VEX, BoundVexRenderer::new);
        RENDERERS.registerRenderer(ModEntities.MIRROR_IMAGE, MirrorImageRenderer::new);
        RENDERERS.registerRenderer(ModEntities.VILLAGER_GHOST, VillagerGhostRenderer::new);
    }

    private BoundVexRenderers() {}

    /**
     * Adds the renderers' register to the mod event bus.
     *
     * @param modEventBus the mod event bus
     */
    public static void register(IEventBus modEventBus) {
        RENDERERS.register(modEventBus);
    }
}
