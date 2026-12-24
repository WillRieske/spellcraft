package io.github.willrieske.spellcraft;

import io.github.willrieske.spellcraft.config.ServerConfig;
import io.github.willrieske.spellcraft.effect.ModEffects;
import io.github.willrieske.spellcraft.evoking.EvokingAttachments;
import io.github.willrieske.spellcraft.evoking.ModEntities;
import io.github.willrieske.spellcraft.gametest.SpellcraftGameTests;
import io.github.willrieske.spellcraft.infinity.InfinityAttachments;
import io.github.willrieske.spellcraft.inventing.ModInventing;
import io.github.willrieske.spellcraft.morph.MorphAttachments;
import io.github.willrieske.spellcraft.morph.MorphComponents;
import io.github.willrieske.spellcraft.particle.ModParticles;
import io.github.willrieske.spellcraft.scribing.Scribing;
import io.github.willrieske.spellcraft.spell.AllyAttachments;
import io.github.willrieske.spellcraft.spell.ModItems;
import io.github.willrieske.spellcraft.spell.SpellScrollItem;
import io.github.willrieske.spellcraft.spell.rules.ScrollDraw;
import io.github.willrieske.spellcraft.trailing.ModBlocks;
import io.github.willrieske.spellcraft.trailing.TrailingAttachments;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;

/** Common (both-sides) entry point. Registers everything the server needs. */
@Mod(Spellcraft.MODID)
public final class Spellcraft {
    public static final String MODID = "spellcraft";

    public Spellcraft(IEventBus modEventBus, ModContainer modContainer) {
        ModEffects.MOB_EFFECTS.register(modEventBus);
        ModParticles.PARTICLE_TYPES.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModEntities.ENTITIES.register(modEventBus);
        InfinityAttachments.ATTACHMENT_TYPES.register(modEventBus);
        ModBlocks.BLOCKS.register(modEventBus);
        TrailingAttachments.ATTACHMENT_TYPES.register(modEventBus);
        AllyAttachments.ATTACHMENT_TYPES.register(modEventBus);
        EvokingAttachments.ATTACHMENT_TYPES.register(modEventBus);
        MorphAttachments.ATTACHMENT_TYPES.register(modEventBus);
        MorphComponents.DATA_COMPONENTS.register(modEventBus);
        ModInventing.register(modEventBus);
        SpellcraftGameTests.TEST_FUNCTIONS.register(modEventBus);
        SpellcraftGameTests.ENVIRONMENT_TYPES.register(modEventBus);
        modEventBus.addListener(Spellcraft::addToCreativeTabs);
        modContainer.registerConfig(ModConfig.Type.SYNCED, ServerConfig.SPEC);
        ScrollDraw.requireCandidates(Scribing.candidates());
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }

    private static void addToCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (CreativeModeTabs.TOOLS_AND_UTILITIES.equals(event.getTabKey())) {
            for (DeferredItem<SpellScrollItem> scroll : ModItems.scrolls()) {
                event.accept(scroll);
            }
        }
        if (CreativeModeTabs.FUNCTIONAL_BLOCKS.equals(event.getTabKey())) {
            event.accept(ModInventing.INVENTING_TABLE_ITEM);
        }
    }
}
