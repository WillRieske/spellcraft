package io.github.willrieske.spellcraft.spell.rules;

/**
 * The size numbers of a morph: how small a shell starts, how it grows to its true size, and where its hidden rider
 * sits. Pure: no Minecraft types.
 *
 * <p>Morph spec §6.3, §6.9, §14 (Rider, The change).
 */
public final class MorphRules {
    /** The smallest value Minecraft's scale attribute takes (Morph spec §10). */
    public static final float MIN_SCALE = 0.0625F;

    /** The largest value Minecraft's scale attribute takes (Morph spec §10). */
    public static final float MAX_SCALE = 16.0F;

    /** The ticks a shell takes to slide from its start size to its true size. Morph spec §6.3. */
    public static final int SLIDE_TICKS = 40;

    private MorphRules() {}

    /**
     * The scale a shell starts at so that it is no taller and no wider than the shape the player was in: the smaller
     * of old height over new height and old width over new width, held inside Minecraft's scale range. Above 1 when
     * the new shape is the smaller one (the shell then shrinks to its true size). Morph spec §6.3.
     *
     * @param oldWidth the width of the shape the player is leaving
     * @param oldHeight the height of the shape the player is leaving
     * @param newWidth the true width of the new shape
     * @param newHeight the true height of the new shape
     * @return the start scale, from {@link #MIN_SCALE} to {@link #MAX_SCALE}
     * @throws IllegalArgumentException if a size is zero, negative, NaN or infinite
     */
    public static float slideStartScale(float oldWidth, float oldHeight, float newWidth, float newHeight) {
        if (!isPositiveAndFinite(oldWidth)
                || !isPositiveAndFinite(oldHeight)
                || !isPositiveAndFinite(newWidth)
                || !isPositiveAndFinite(newHeight)) {
            throw new IllegalArgumentException(
                    "sizes must be positive, got " + oldWidth + "x" + oldHeight + " to " + newWidth + "x" + newHeight);
        }
        float ratio = Math.min(oldHeight / newHeight, oldWidth / newWidth);
        return Math.max(MIN_SCALE, Math.min(MAX_SCALE, ratio));
    }

    /**
     * The scale of a sliding shell at {@code tick}: a straight line from {@code start} to 1 over {@code slideTicks},
     * {@code start} before the slide and exactly 1 from its last tick on. Morph spec §6.3.
     *
     * @param start the start scale
     * @param tick the ticks done
     * @param slideTicks the length of the slide
     * @return the scale at that tick
     * @throws IllegalArgumentException if {@code slideTicks} is zero or negative, or {@code start} is NaN or infinite
     */
    public static float slideScale(float start, int tick, int slideTicks) {
        if (slideTicks <= 0) {
            throw new IllegalArgumentException("slideTicks must be positive, got " + slideTicks);
        }
        if (!Float.isFinite(start)) {
            throw new IllegalArgumentException("start must be finite, got " + start);
        }
        if (tick <= 0) {
            return start;
        }
        if (tick >= slideTicks) {
            return 1.0F;
        }
        return start + (1.0F - start) * tick / slideTicks;
    }

    /**
     * The height of the rider's vehicle attachment point that puts the rider's eyes at the shell's eyes. A passenger
     * stands at the vehicle's seat height minus its own attachment height, so its eyes are at seat minus attachment
     * plus its eye height; setting that to the shell's eye height gives this. May be negative. Morph spec §6.9.
     *
     * @param shellEyeHeight the shell's eye height above its feet
     * @param shellSeatY the height of the shell's passenger attachment point above its feet
     * @param riderEyeHeight the rider's eye height above its feet
     * @return the rider's vehicle attachment height above its feet
     */
    public static float riderSeatY(float shellEyeHeight, float shellSeatY, float riderEyeHeight) {
        return shellSeatY + riderEyeHeight - shellEyeHeight;
    }

    /** True for a number above zero that is not infinite; false for zero, a negative and NaN. */
    private static boolean isPositiveAndFinite(float value) {
        return value > 0.0F && Float.isFinite(value);
    }
}
