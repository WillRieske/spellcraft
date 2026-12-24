package io.github.willrieske.spellcraft.client.morph;

import com.google.common.reflect.TypeToken;
import com.mojang.logging.LogUtils;
import io.github.willrieske.spellcraft.Spellcraft;
import io.github.willrieske.spellcraft.morph.Shells;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import org.slf4j.Logger;

/**
 * Wires the shell gear into the client: the render-state modifier that fills {@link ShellGearState}, and the layer
 * added to every living renderer. Morph Part 4 spec §6.
 */
@EventBusSubscriber(modid = Spellcraft.MODID, value = Dist.CLIENT)
public final class ShellGearEvents {
    private static final Logger LOGGER = LogUtils.getLogger();

    private ShellGearEvents() {}

    /**
     * Registers the modifier. It first clears the gear, so a drawing state that served a shell can never show gear on
     * a plain mob (NeoForge resets the state's data too; this does not rely on it), then fills it for a shell only. A
     * throw is caught per kind: that kind is drawn without gear from then on.
     *
     * @param event the mod-bus registration event
     */
    @SubscribeEvent
    public static void onRegisterModifiers(RegisterRenderStateModifiersEvent event) {
        event.registerEntityModifier(new TypeToken<EntityRenderer<Entity, EntityRenderState>>() {}, (entity, state) -> {
            state.setRenderData(ShellGearState.KEY, null);
            if (Shells.isShell(entity) && entity instanceof LivingEntity shell) {
                ShellGearDrawing.guarded(
                        shell.getType(),
                        () -> state.setRenderData(
                                ShellGearState.KEY,
                                ShellGearState.of(shell, Minecraft.getInstance().getItemModelResolver())));
            }
        });
    }

    /**
     * Builds the drawing again and adds the layer to every living renderer but the players'. A client reload makes
     * new renderers and fires this again, so the layers are not doubled; the old drawing, its models and the measured
     * anchors are dropped. A renderer that already has the layer is left alone. A failure while the drawing is built
     * (another mod changed the zombie armor definition, say) is logged once and adds no layer, so the game starts with
     * no gear drawing; it does not stop the reload.
     *
     * @param event the mod-bus event that fires once the renderers exist
     */
    @SubscribeEvent
    public static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        ShellGearDrawing drawing;
        try {
            drawing = ShellGearDrawing.create(event.getContext());
        } catch (RuntimeException | LinkageError e) {
            LOGGER.error("Morph: building the gear drawing failed; shells are drawn without gear", e);
            return;
        }
        for (EntityType<?> type : event.getEntityTypes()) {
            EntityRenderer<?, ?> renderer = event.getRenderer(type);
            if (renderer instanceof LivingEntityRenderer<?, ?, ?> living && !(living instanceof AvatarRenderer<?>)) {
                add(living, drawing);
            }
        }
    }

    private static <S extends LivingEntityRenderState, M extends EntityModel<? super S>> void add(
            LivingEntityRenderer<?, S, M> renderer, ShellGearDrawing drawing) {
        if (renderer.layers.stream().noneMatch(layer -> layer instanceof ShellGearLayer)) {
            renderer.addLayer(new ShellGearLayer<>(renderer, drawing));
        }
    }
}
