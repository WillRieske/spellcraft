package io.github.willrieske.spellcraft.morph;

import io.github.willrieske.spellcraft.spell.rules.MorphMotion.Style;
import java.util.function.Function;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;

/**
 * The flying style of each kind. Only the side that simulates a shell asks, which is the rider's own game, so the style is
 * that player's client setting and no packet carries it. Common code cannot name the client's class: the client puts its
 * answer in here. Morph Movement spec §3.1, §11.4.
 */
public final class FlyingStyles {
    private static volatile Function<EntityType<?>, Style> source;

    private FlyingStyles() {}

    /**
     * Sets who answers. Called once, by the client's entry point.
     *
     * @param styles the style of a kind
     */
    public static void useSource(Function<EntityType<?>, Style> styles) {
        source = styles;
    }

    /**
     * Whether the client has put its answer in. Without it every kind flies level, with no sound.
     * {@code FlyingStyleSourceCheck} asks.
     *
     * @return whether {@link #useSource} was called
     */
    public static boolean hasSource() {
        return source != null;
    }

    /**
     * The style a shell flies in.
     *
     * @param shell the shell
     * @param state its motion state, whose own style wins (a test's)
     * @return the style
     */
    static Style of(Mob shell, ShellMotion.State state) {
        return state.style != null ? state.style : (source == null ? Style.LEVEL : source.apply(shell.getType()));
    }
}
