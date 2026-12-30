package io.github.willrieske.spellcraft.client.morph;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.willrieske.spellcraft.Spellcraft;
import io.github.willrieske.spellcraft.client.ClientConfig;
import io.github.willrieske.spellcraft.client.evoking.EvokingKeys;
import io.github.willrieske.spellcraft.morph.Shells;
import io.github.willrieske.spellcraft.spell.rules.FlyingStyleList;
import io.github.willrieske.spellcraft.spell.rules.MorphMotion.Style;
import io.github.willrieske.spellcraft.spell.rules.MorphMovement;
import java.util.Locale;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;

/**
 * The flying style of each kind: a setting of this player's own game, switched by a key or on the kind's page. The game
 * works out its own shell's movement, so the server needs to know nothing. Morph Movement spec §3.
 */
@EventBusSubscriber(modid = Spellcraft.MODID, value = Dist.CLIENT)
public final class FlyingStyleSetting {
    /**
     * Switches the style of the kind the player is in. Default X, which Will chose although it is also Creative's "Load
     * Hotbar Activator" (Morph Movement spec §3.5).
     */
    public static final KeyMapping KEY = new KeyMapping(
            "key.spellcraft.flying_style",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYBOARD,
            InputConstants.KEY_X,
            EvokingKeys.CATEGORY);

    private FlyingStyleSetting() {}

    /**
     * Whether a kind has a style: only the kinds that fly do.
     *
     * @param kind the kind
     * @return whether it flies
     */
    static boolean has(EntityType<?> kind) {
        return MorphMovement.of(id(kind)).filter(MorphMovement::flies).isPresent();
    }

    /**
     * The style of a kind.
     *
     * @param kind the kind
     * @return its style, Level unless the player switched it
     */
    public static Style of(EntityType<?> kind) {
        return ClientConfig.flyWhereYouLook().contains(id(kind)) ? Style.LOOK : Style.LEVEL;
    }

    /**
     * Switches the style of a kind and saves it.
     *
     * @param kind the kind
     * @return the new style
     */
    static Style toggle(EntityType<?> kind) {
        ClientConfig.setFlyWhereYouLook(FlyingStyleList.toggled(ClientConfig.flyWhereYouLook(), id(kind)));
        return of(kind);
    }

    /**
     * The key of a text about a style: the prefix, which ends in a dot, then the style's name. The prefix ends in a dot
     * so that {@code SpellAssetsTest} leaves the literal alone; the keys built from it are checked there by style.
     *
     * @param prefix the first part of the key, ending in a dot
     * @param style the style, whose name ends the key
     * @return the key
     */
    static String key(String prefix, Style style) {
        return prefix + style.name().toLowerCase(Locale.ROOT);
    }

    /**
     * A translated text about a style.
     *
     * @param prefix the first part of the key, ending in a dot
     * @param style the style, whose name ends the key
     * @param args the text's values
     * @return the text
     */
    static Component text(String prefix, Style style, Object... args) {
        return Component.translatable(key(prefix, style), args);
    }

    private static String id(EntityType<?> kind) {
        return EntityType.getKey(kind).toString();
    }

    /**
     * Registers the key.
     *
     * @param event the key registration
     */
    @SubscribeEvent
    public static void onRegisterKeys(RegisterKeyMappingsEvent event) {
        event.register(KEY);
    }

    /**
     * Switches the style on a press, and says so above the hotbar. A press does nothing for a player who is in no flying
     * kind. Several presses queued in one tick count together: an odd number switches the style once, an even number
     * leaves it as it was, and either way the file is saved and the message sent at most once.
     *
     * @param event the client's end of tick
     */
    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        int presses = 0;
        while (KEY.consumeClick()) {
            presses++;
        }
        if (!FlyingStyleList.switches(presses)) {
            return;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        Mob shell = player == null ? null : Shells.shellOf(player);
        if (player != null && shell != null && has(shell.getType())) {
            Style style = toggle(shell.getType());
            player.sendOverlayMessage(text(
                    "message.spellcraft.morph.flying.", style, shell.getType().getDescription()));
        }
    }
}
