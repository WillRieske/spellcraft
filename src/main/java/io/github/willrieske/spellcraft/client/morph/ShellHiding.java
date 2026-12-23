package io.github.willrieske.spellcraft.client.morph;

import com.google.common.reflect.TypeToken;
import io.github.willrieske.spellcraft.Spellcraft;
import io.github.willrieske.spellcraft.morph.Shells;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;

/**
 * Hides what the world must not draw: a player who rides a shell, and, in first person, the shell around the camera's
 * own entity. A render-state modifier marks the entity's drawing state, and the extract event drops the marked states
 * from the world's list, which takes the model, name tag, shadow and flames together. The pictures in the library and
 * inventory never pass through that list, so they ignore the mark.
 *
 * <p>Morph spec §6.2, §6.9; Morph Part 3 spec §9 (Hiding).
 */
@EventBusSubscriber(modid = Spellcraft.MODID, value = Dist.CLIENT)
public final class ShellHiding {
    /** On the drawing state of an entity the world must not draw. Pictures in screens carry it too and ignore it. */
    private static final ContextKey<Boolean> HIDDEN = new ContextKey<>(Spellcraft.id("hidden"));

    private ShellHiding() {}

    /**
     * Marks the drawing state of every entity that {@link #isHidden} says to hide. The {@code TypeToken} form passes
     * NeoForge's bounds check and reaches the players' and the ender dragon's renderers.
     *
     * @param event the mod-bus registration event
     */
    @SubscribeEvent
    public static void onRegisterModifiers(RegisterRenderStateModifiersEvent event) {
        event.registerEntityModifier(new TypeToken<EntityRenderer<Entity, EntityRenderState>>() {}, (entity, state) -> {
            if (isHidden(entity)) {
                state.setRenderData(HIDDEN, true);
            }
        });
    }

    /**
     * Drops the marked states from the list the world is about to draw.
     *
     * @param event the extraction of the level's render state, after its entities
     */
    @SubscribeEvent
    public static void onExtract(ExtractLevelRenderStateEvent event) {
        event.getRenderState().entityRenderStates.removeIf(state -> Boolean.TRUE.equals(state.getRenderData(HIDDEN)));
    }

    /** A rider, always; and in first person the shell around the camera's own entity. Morph spec §6.2, §6.9. */
    private static boolean isHidden(Entity entity) {
        if (entity instanceof Player player && Shells.shellOf(player) != null) {
            return true;
        }
        Minecraft minecraft = Minecraft.getInstance();
        Entity camera = minecraft.getCameraEntity();
        return Shells.isShell(entity)
                && camera != null
                && entity.equals(camera.getVehicle())
                && minecraft.options.getCameraType().isFirstPerson();
    }
}
