package io.github.willrieske.spellcraft.client;

import io.github.willrieske.spellcraft.Spellcraft;
import io.github.willrieske.spellcraft.client.evoking.BoundVexRenderers;
import io.github.willrieske.spellcraft.client.evoking.CastingParticles;
import io.github.willrieske.spellcraft.client.inventing.InventingClient;
import io.github.willrieske.spellcraft.client.morph.FlyingStyleSetting;
import io.github.willrieske.spellcraft.morph.FlyingStyles;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/** Client-only entry point. Never loaded on a dedicated server. */
@Mod(value = Spellcraft.MODID, dist = Dist.CLIENT)
public final class SpellcraftClient {
    public SpellcraftClient(IEventBus modEventBus, ModContainer container) {
        BoundVexRenderers.register(modEventBus);
        CastingParticles.register(modEventBus);
        InventingClient.register(modEventBus);
        container.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
        FlyingStyles.useSource(FlyingStyleSetting::of);
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }
}
