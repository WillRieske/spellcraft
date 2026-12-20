package io.github.willrieske.spellcraft.spell.rules;

import java.util.List;

/**
 * The rainbow of a collect: its seven colors (the stars, the confetti, the words' stripes), how a line of text is cut
 * into seven stripes, how long the words show and fade, and which collect is new enough to show. Pure. Morph spec
 * §2.6, §2.7, §13 (Just acquired).
 */
public final class Rainbow {
    /** Red, orange, yellow, green, blue, indigo, violet, as opaque ARGB. */
    public static final List<Integer> COLORS =
            List.of(0xFFE53935, 0xFFFB8C00, 0xFFFDD835, 0xFF43A047, 0xFF1E88E5, 0xFF3949AB, 0xFF8E24AA);

    /** Ticks the words show at full strength: about 3 seconds (Morph spec §2.7). */
    public static final int SHOW_TICKS = 60;

    /** Ticks the words take to fade after that (Morph spec §2.7). */
    public static final int FADE_TICKS = 10;

    /** The oldest a collect may be, in ticks of the client's level time, for the words to show (Morph spec §13). */
    public static final int FRESH_TICKS = 5;

    private Rainbow() {}

    /**
     * The top pixel row of a stripe in a line {@code height} pixels tall, cut into seven even stripes. Stripe
     * {@code n} runs from {@code bandTop(n, height)} to {@code bandTop(n + 1, height)}; stripe 7 is the bottom edge.
     * Morph spec §2.7.
     *
     * @param band the stripe, 0 (red) to 7 (the bottom edge)
     * @param height the line's height in pixels
     * @return the stripe's top row
     * @throws IllegalArgumentException if {@code band} is outside 0 to 7 or {@code height} is negative
     */
    public static int bandTop(int band, int height) {
        if (band < 0 || band > COLORS.size()) {
            throw new IllegalArgumentException("band must be 0 to " + COLORS.size() + ", got " + band);
        }
        if (height < 0) {
            throw new IllegalArgumentException("height must not be negative, got " + height);
        }
        return Math.round((float) band * height / COLORS.size());
    }

    /**
     * How opaque the words are after showing for {@code ticksShown}: 1 for {@link #SHOW_TICKS}, then falling in a
     * straight line to 0 over {@link #FADE_TICKS}. Morph spec §2.7.
     *
     * @param ticksShown ticks since the words appeared
     * @return 0 to 1
     */
    public static float alpha(long ticksShown) {
        if (ticksShown < SHOW_TICKS) {
            return 1.0F;
        }
        long fading = ticksShown - SHOW_TICKS;
        if (fading >= FADE_TICKS) {
            return 0.0F;
        }
        return 1.0F - (float) fading / FADE_TICKS;
    }

    /**
     * Whether a collect made at {@code acquiredAt} is new enough to show at {@code now}: from {@link #FRESH_TICKS}
     * ticks before to {@link #FRESH_TICKS} ticks after the client's level time. The early side is there because the
     * client's level time is only re-synced from the server about every 20 ticks, so the client's clock can lag the
     * server's by a few ticks and a fresh collect can look slightly in the future. A value that arrives with a login
     * or a dimension change is far older and is ignored. Morph spec §13 (Just acquired).
     *
     * @param now the client's level time
     * @param acquiredAt the collect's level time
     * @return true to show the words
     */
    public static boolean isFresh(long now, long acquiredAt) {
        if (acquiredAt == Long.MIN_VALUE) {
            return false;
        }
        long age = now - acquiredAt;
        return age >= -FRESH_TICKS && age <= FRESH_TICKS;
    }
}
