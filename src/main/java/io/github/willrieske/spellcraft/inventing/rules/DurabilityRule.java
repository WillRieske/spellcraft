package io.github.willrieske.spellcraft.inventing.rules;

/**
 * The durability field: what may be typed and what it means.
 *
 * <p>Inventing spec §3.4.
 */
public final class DurabilityRule {
    /** The most characters the field may hold. */
    public static final int MAX_TEXT = 10;

    /** How many quarters above the start may be typed; one more would cost as much as unlimited. */
    private static final long QUARTERS = Prices.NETHERITE_FOR_UNLIMITED - 1;

    /** Not instantiable: every member is static. */
    private DurabilityRule() {}

    /**
     * What the field's text means.
     *
     * @param valid whether the text is a durability
     * @param durability the durability, or {@link Prices#UNLIMITED}; meaningless when not valid
     */
    public record Parsed(boolean valid, int durability) {}

    /**
     * The largest durability that may be typed for a starting durability, never past what Minecraft can store.
     *
     * @param start the starting durability
     * @return the largest durability that may be typed
     */
    public static long bound(int start) {
        return Math.min(Integer.MAX_VALUE, start + QUARTERS * Prices.quarter(start));
    }

    /**
     * Reads the field. Empty text means the field was never typed in, and follows {@code start}. {@code oo} or the
     * infinity sign is unlimited. Digits are a durability from 1 to {@link #bound}.
     *
     * @param text what the field holds
     * @param start the starting durability
     * @return what the text means
     */
    public static Parsed parse(String text, int start) {
        String typed = text.strip();
        if (typed.isEmpty()) {
            return new Parsed(true, start);
        }
        if (typed.equalsIgnoreCase("oo") || typed.equals("\u221e")) {
            return new Parsed(true, Prices.UNLIMITED);
        }
        if (typed.length() > MAX_TEXT || !typed.chars().allMatch(c -> c >= '0' && c <= '9')) {
            return new Parsed(false, 0);
        }
        long value = Long.parseLong(typed);
        return value >= 1 && value <= bound(start) ? new Parsed(true, (int) value) : new Parsed(false, 0);
    }
}
