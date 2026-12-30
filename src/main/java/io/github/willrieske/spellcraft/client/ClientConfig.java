package io.github.willrieske.spellcraft.client;

import com.mojang.logging.LogUtils;
import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.slf4j.Logger;

/** Per-player settings. */
public final class ClientConfig {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int TICKS_PER_SECOND = 20;

    public static final ModConfigSpec.DoubleValue UPSIDE_DOWN_TRANSITION_SECONDS;
    private static final ModConfigSpec.ConfigValue<List<? extends String>> FLY_WHERE_YOU_LOOK;
    public static final ModConfigSpec SPEC;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.push("upsideDown");
        UPSIDE_DOWN_TRANSITION_SECONDS = builder.comment(
                        "How long the camera takes to roll over, in seconds. 0 = snap.")
                .defineInRange("transitionSeconds", 1.0, 0.0, 10.0);
        builder.pop();
        builder.push("morph");
        FLY_WHERE_YOU_LOOK = builder.comment(
                        "The flying mobs that fly where you look instead of level, as ids such as minecraft:phantom."
                                + " The X key and the button on a mob's page change this list.")
                .defineListAllowEmpty(
                        "flyWhereYouLook", List::of, () -> "minecraft:phantom", value -> value instanceof String);
        builder.pop();
        SPEC = builder.build();
    }

    private ClientConfig() {}

    public static int transitionTicks() {
        return (int) Math.round(UPSIDE_DOWN_TRANSITION_SECONDS.getAsDouble() * TICKS_PER_SECOND);
    }

    /**
     * The kinds that fly where their rider looks. Morph Movement spec §3.1.
     *
     * @return their registry ids. Text that is no kind's id is harmless. An entry that is not text is dropped when NeoForge
     *     corrects the file, and if no text entry is left the whole list resets to empty
     */
    public static List<? extends String> flyWhereYouLook() {
        return FLY_WHERE_YOU_LOOK.get();
    }

    /**
     * Changes the kinds that fly where their rider looks, and saves the file. The new list stays in memory even if the
     * write fails (a full disk, a read-only file): the write code of the mod loader throws unchecked, and a throw would
     * leave the client's tick handler on a key press.
     *
     * @param kinds their registry ids
     */
    public static void setFlyWhereYouLook(List<String> kinds) {
        FLY_WHERE_YOU_LOOK.set(kinds);
        try {
            FLY_WHERE_YOU_LOOK.save();
        } catch (RuntimeException e) {
            LOGGER.warn(
                    "Morph: cannot save the flying styles to the client config; they last until the game closes", e);
        }
    }
}
