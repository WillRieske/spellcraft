package io.github.willrieske.spellcraft.client.inventing;

import com.mojang.serialization.MapCodec;
import io.github.willrieske.spellcraft.Spellcraft;
import io.github.willrieske.spellcraft.inventing.ModInventing;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.item.ItemModel;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.registries.DependentDeferredRegister;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The Inventing Table's client registrations: its screen and the invention's item model type. */
public final class InventingClient {
    /** The screens, each under its menu type's own id. */
    private static final DependentDeferredRegister.MenuScreen SCREENS =
            DependentDeferredRegister.createMenuScreens(Spellcraft.MODID);

    /** The item model types. */
    private static final DeferredRegister<MapCodec<? extends ItemModel.Unbaked>> ITEM_MODELS =
            DeferredRegister.create(ClientRegistries.ITEM_MODEL_TYPE, Spellcraft.MODID);

    static {
        SCREENS.registerScreen(ModInventing.INVENTING_MENU, InventingScreen::new);
        ITEM_MODELS.register("invention", () -> InventionItemModel.Unbaked.MAP_CODEC);
    }

    /** Not instantiable: every member is static. */
    private InventingClient() {}

    /**
     * Adds the registers to the mod event bus.
     *
     * @param modEventBus the mod event bus
     */
    public static void register(IEventBus modEventBus) {
        SCREENS.register(modEventBus);
        ITEM_MODELS.register(modEventBus);
    }
}
