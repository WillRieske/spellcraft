package io.github.willrieske.spellcraft.client.morph;

import io.github.willrieske.spellcraft.Spellcraft;
import io.github.willrieske.spellcraft.morph.FlyingStyles;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.data.event.GatherDataEvent;

/**
 * Proves during {@code ./gradlew runData} that the client's entry point told {@link FlyingStyles} where the player's
 * style setting is. Without that line every kind would fly level, with no error and no log line, and no unit test can
 * see the entry point. Morph Movement spec §3.1, §11.4.
 */
@EventBusSubscriber(modid = Spellcraft.MODID, value = Dist.CLIENT)
public final class FlyingStyleSourceCheck {
    private FlyingStyleSourceCheck() {}

    /**
     * Runs the check and fails the datagen run if the source is missing.
     *
     * @param event the client datagen event (unused: the event only schedules the check)
     * @throws IllegalStateException if {@code SpellcraftClient} did not call {@code FlyingStyles.useSource}
     */
    @SubscribeEvent
    @SuppressWarnings("UnusedVariable") // the handler needs the event parameter to be subscribed
    public static void onGatherData(GatherDataEvent.Client event) {
        check(FlyingStyles.hasSource());
    }

    /**
     * The check itself, apart from the event.
     *
     * @param hasSource whether {@link FlyingStyles#hasSource} answers true
     * @throws IllegalStateException if there is no source
     */
    static void check(boolean hasSource) {
        if (!hasSource) {
            throw new IllegalStateException(
                    "FlyingStyles has no source: SpellcraftClient must call"
                            + " FlyingStyles.useSource(FlyingStyleSetting::of), or every mob flies level (Morph Movement spec §3.1)");
        }
    }
}
