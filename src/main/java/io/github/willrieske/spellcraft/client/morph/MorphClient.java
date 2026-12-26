package io.github.willrieske.spellcraft.client.morph;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.willrieske.spellcraft.Spellcraft;
import io.github.willrieske.spellcraft.client.evoking.EvokingKeys;
import io.github.willrieske.spellcraft.effect.ModEffects;
import io.github.willrieske.spellcraft.morph.Collecting;
import io.github.willrieske.spellcraft.morph.MorphLibraryPayload;
import io.github.willrieske.spellcraft.morph.MorphSpawnsPayload;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterHudLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterPictureInPictureRenderersEvent;
import net.neoforged.neoforge.client.gui.VanillaHudLayers;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Morph's client events: the library payload, the click guard, the key, the rainbow layer and the silhouette renderer. */
@EventBusSubscriber(modid = Spellcraft.MODID, value = Dist.CLIENT)
public final class MorphClient {
    private MorphClient() {}

    /**
     * Keeps each library payload as the client's copy. Morph spec §13.
     *
     * @param event the client payload handler registration
     */
    @SubscribeEvent
    public static void onRegisterPayloadHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(MorphLibraryPayload.TYPE, (payload, context) -> ClientMorphLibrary.replace(payload));
        event.register(MorphSpawnsPayload.TYPE, (payload, context) -> ClientMorphSpawns.replace(payload));
    }

    /**
     * Forgets the copy when the player leaves a world or server, so the next one starts empty.
     *
     * @param event the logout
     */
    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientMorphLibrary.clear();
        ClientMorphSpawns.clear();
    }

    /**
     * Keeps the client from guessing the vanilla click (a wolf sitting, a saddle screen) when the server will collect
     * or swap instead: the same rule on the client's copy of the library. The server still decides; the client only
     * holds back its own guess. Morph spec §2.8, §2.10, §15.
     *
     * @param event a click on an entity, on either side
     */
    @SubscribeEvent
    public static void onClick(PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClientSide()
                && event.getEntity() instanceof LocalPlayer player
                && Collecting.decide(player, event.getHand(), event.getTarget(), ClientMorphLibrary::has)
                        != Collecting.Action.NONE) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    /**
     * Opens the Morph Library. Default M (no vanilla binding uses it: {@code Options} binds no {@code KEY_M}); listed
     * under Spellcraft's spell keys and rebindable in Controls. Morph spec §4.1.
     */
    public static final KeyMapping MORPH_LIBRARY = new KeyMapping(
            "key.spellcraft.morph_library",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYBOARD,
            InputConstants.KEY_M,
            EvokingKeys.CATEGORY);

    /**
     * Registers the library key (its category is registered by {@code EvokingKeys}).
     *
     * @param event the key registration
     */
    @SubscribeEvent
    public static void onRegisterKeys(RegisterKeyMappingsEvent event) {
        event.register(MORPH_LIBRARY);
    }

    /**
     * Opens the library on M when no screen is open, the player has Morphation and is not a spectator; otherwise a
     * press does nothing. Morph spec §1.8, §4.1.
     *
     * @param event the client's end of tick
     */
    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        while (MORPH_LIBRARY.consumeClick()) {
            LocalPlayer player = minecraft.player;
            if (minecraft.gui.screen() == null
                    && player != null
                    && !player.isSpectator()
                    && player.hasEffect(ModEffects.MORPHATION)) {
                minecraft.gui.setScreen(new MorphLibraryScreen());
            }
        }
        AcquiredOverlay.tick();
    }

    /**
     * Draws the rainbow words above the crosshair layer. Morph spec §2.7.
     *
     * @param event the GUI layer registration
     */
    @SubscribeEvent
    public static void onRegisterHudLayers(RegisterHudLayersEvent event) {
        event.registerAbove(VanillaHudLayers.CROSSHAIR, AcquiredOverlay.ID, AcquiredOverlay::render);
    }

    /**
     * Registers the black-shape renderer for the grid's unowned kinds. Morph spec §4.5.
     *
     * @param event the picture-in-picture renderer registration
     */
    @SubscribeEvent
    public static void onRegisterPictureRenderers(RegisterPictureInPictureRenderersEvent event) {
        event.register(SilhouetteRenderState.class, SilhouetteRenderer::new);
    }
}
