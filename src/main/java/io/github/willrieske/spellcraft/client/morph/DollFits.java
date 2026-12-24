package io.github.willrieske.spellcraft.client.morph;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * What the inventory doll of each shell is sized and placed by, worked out once for each shape and box, so the picture
 * does not change size from frame to frame (an animated wing would make a measure every frame wobble). A shape is the
 * kind, whether it is a baby, and the mob's box as the drawing state carries it before and after vanilla's division by
 * scale: a slime of another size, a puffed pufferfish or a shell that Morph grows has a different box and gets a new
 * entry. Holds no Minecraft class. Morph Part 4 spec D5, §7.
 *
 * @param <K> the kind (an entity type in the game)
 */
final class DollFits<K> {
    /** The most shapes kept; a shell that grows a little every tick would otherwise add one for each tick. */
    static final int LIMIT = 64;

    /**
     * One shape and box.
     *
     * @param kind the kind
     * @param baby whether the shell is a baby (it has another model)
     * @param rawWidth the box's width before the division by scale
     * @param rawHeight the box's height before the division by scale
     * @param width the box's width after it
     * @param height the box's height after it
     * @param boxWidth the doll box's width in pixels
     * @param boxHeight the doll box's height in pixels
     * @param <K> the kind
     */
    record Key<K>(
            K kind,
            boolean baby,
            float rawWidth,
            float rawHeight,
            float width,
            float height,
            int boxWidth,
            int boxHeight) {}

    /**
     * The size and the vertical offset of a doll.
     *
     * @param size pixels a block
     * @param offsetY the offset for vanilla's follow-the-mouse drawing, in blocks
     */
    record Fit(float size, float offsetY) {}

    private final Map<Key<K>, Fit> fits = new HashMap<>();

    /**
     * The fit of a shape, measured by {@code measure} the first time only.
     *
     * @param key the shape and box
     * @param measure works the fit out; called only when the shape has none yet
     * @return the fit
     */
    Fit fit(Key<K> key, Supplier<Fit> measure) {
        Fit known = fits.get(key);
        if (known != null) {
            return known;
        }
        if (fits.size() >= LIMIT) {
            fits.clear();
        }
        Fit measured = measure.get();
        fits.put(key, measured);
        return measured;
    }

    /** Forgets every fit (a client reload makes new models). */
    void clear() {
        fits.clear();
    }

    /**
     * How many shapes are kept.
     *
     * @return the count
     */
    int size() {
        return fits.size();
    }
}
