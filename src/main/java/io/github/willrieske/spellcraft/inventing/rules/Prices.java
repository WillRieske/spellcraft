package io.github.willrieske.spellcraft.inventing.rules;

/**
 * What an invention costs in emeralds and netherite. Every price is a 64-bit whole number that stops at the largest
 * value instead of wrapping: a price can be too large to pay, never small or negative by mistake.
 *
 * <p>Inventing spec §7.1, §7.3. The XP price of enchantments comes with step 1b.
 */
public final class Prices {
    /** The durability value that means "unlimited". */
    public static final int UNLIMITED = -1;

    /** Ingots for unlimited durability. */
    public static final long NETHERITE_FOR_UNLIMITED = 128;

    /** From this many steps on, two to the steps no longer fits in 64 bits. */
    private static final int STEPS_THAT_OVERFLOW = 63;

    /** Not instantiable: every member is static. */
    private Prices() {}

    /**
     * Emeralds for all of a number's {@code steps} steps: two to the steps, less one.
     *
     * @throws IllegalArgumentException if {@code steps} is negative
     */
    public static long emeralds(int steps) {
        requireNotNegative(steps);
        return steps >= STEPS_THAT_OVERFLOW ? Long.MAX_VALUE : (1L << steps) - 1;
    }

    /**
     * Emeralds for the one step after {@code steps}: 1, 2, 4, 8.
     *
     * @throws IllegalArgumentException if {@code steps} is negative
     */
    public static long nextStep(int steps) {
        requireNotNegative(steps);
        return steps >= STEPS_THAT_OVERFLOW ? Long.MAX_VALUE : 1L << steps;
    }

    /** Fails closed on a negative step count, which would wrap a shift into a small or negative price. */
    private static void requireNotNegative(int steps) {
        if (steps < 0) {
            throw new IllegalArgumentException("steps must not be negative: " + steps);
        }
    }

    /** The sum of two prices, stopped at the largest value. */
    public static long add(long a, long b) {
        long sum = a + b;
        return sum < 0 ? Long.MAX_VALUE : sum;
    }

    /** A quarter of a starting durability, rounded up, and at least 1: what one netherite ingot adds. */
    public static int quarter(int start) {
        return Math.max(1, (int) ((start + 3L) / 4));
    }

    /**
     * Ingots for {@code durability} on an invention whose durability starts at {@code start}: nothing at or below the
     * start, one per quarter above it rounded up, and {@link #NETHERITE_FOR_UNLIMITED} for {@link #UNLIMITED}.
     */
    public static long netherite(int start, int durability) {
        if (durability == UNLIMITED) {
            return NETHERITE_FOR_UNLIMITED;
        }
        if (durability <= start) {
            return 0;
        }
        long above = (long) durability - start;
        int quarter = quarter(start);
        return (above + quarter - 1) / quarter;
    }
}
