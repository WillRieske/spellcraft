package io.github.willrieske.spellcraft.inventing.rules;

import java.util.Optional;

/**
 * How a price is paid from loose items and blocks of nine. Loose items go first; blocks are taken only for what the
 * loose items do not cover, and the difference comes back as loose items.
 *
 * <p>Inventing spec §7.4.
 */
public final class Payment {
    /** How many loose items one block is worth. */
    public static final long BLOCK = 9;

    /** Not instantiable: every member is static. */
    private Payment() {}

    /**
     * What to take and what to give back.
     *
     * @param loose loose items to take
     * @param blocks blocks to take
     * @param change loose items to give back
     */
    public record Take(long loose, long blocks, long change) {}

    /**
     * The way to pay {@code owed} from {@code loose} loose items and {@code blocks} blocks, or nothing when they are
     * not worth enough.
     *
     * @throws IllegalArgumentException if {@code owed}, {@code loose} or {@code blocks} is negative
     */
    public static Optional<Take> plan(long owed, long loose, long blocks) {
        if (owed < 0 || loose < 0 || blocks < 0) {
            throw new IllegalArgumentException(
                    "owed, loose and blocks must not be negative: " + owed + ", " + loose + ", " + blocks);
        }
        long looseTaken = Math.min(loose, owed);
        long rest = owed - looseTaken;
        if (rest > Long.MAX_VALUE - BLOCK) {
            return Optional.empty();
        }
        long blocksTaken = (rest + BLOCK - 1) / BLOCK;
        if (blocksTaken > blocks) {
            return Optional.empty();
        }
        return Optional.of(new Take(looseTaken, blocksTaken, blocksTaken * BLOCK - rest));
    }
}
