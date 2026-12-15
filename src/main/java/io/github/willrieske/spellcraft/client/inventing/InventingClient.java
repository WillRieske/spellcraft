package io.github.willrieske.spellcraft.client.inventing;

import io.github.willrieske.spellcraft.Spellcraft;
import io.github.willrieske.spellcraft.inventing.ModInventing;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterItemModelsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** The Inventing Table's client registrations: its screen and the invention's item model type. */
@EventBusSubscriber(modid = Spellcraft.MODID, value = Dist.CLIENT)
public final class InventingClient {
    /** Not instantiable: every member is static. */
    private InventingClient() {}

    /**
     * Registers the Inventing Table's screen.
     *
     * @param event the registration event
     */
    @SubscribeEvent
    public static void onRegisterScreens(RegisterMenuScreensEvent event) {
        event.register(ModInventing.INVENTING_MENU.get(), InventingScreen::new);
    }

    /**
     * Registers the item model type {@code spellcraft:invention}.
     *
     * @param event the registration event
     */
    @SubscribeEvent
    public static void onRegisterItemModels(RegisterItemModelsEvent event) {
        event.register(Spellcraft.id("invention"), InventionItemModel.Unbaked.MAP_CODEC);
    }
}
