package io.github.willrieske.spellcraft.spell.rules;

import java.nio.charset.StandardCharsets;
import java.util.stream.IntStream;

/**
 * Hides half of a text's letters behind question marks, always the same ones for the same kind, line and number of
 * letters. The hash and the random numbers are written out here because the choice must never change with a Java
 * version. Pure. Morph spec §5.5; Morph Part 5 spec §3.3.
 */
public final class MorphHints {
    private static final long FNV_OFFSET = 0xCBF29CE484222325L;
    private static final long FNV_PRIME = 0x100000001B3L;
    private static final long SPLITMIX_STEP = 0x9E3779B97F4A7C15L;

    private MorphHints() {}

    /**
     * The hint of {@code text}: its first letter, spaces and punctuation stay, and half of its letters, rounded down,
     * become question marks.
     *
     * @param kindId the kind's id
     * @param line the page's line, {@code type} or {@code spawns}
     * @param text the real text
     * @return the hint
     */
    public static String hint(String kindId, String line, String text) {
        int[] points = text.codePoints().toArray();
        int[] letters = IntStream.range(0, points.length)
                .filter(i -> Character.isLetter(points[i]))
                .toArray();
        long state = hash(kindId + "|" + line + "|" + letters.length);
        // A partial Fisher-Yates shuffle over letters[1..]: the first letter is never a candidate.
        for (int i = 0; i < letters.length / 2; i++) {
            state += SPLITMIX_STEP;
            int left = letters.length - 1 - i;
            int from = 1 + i;
            int pick = from + (int) Long.remainderUnsigned(mix(state), left);
            int chosen = letters[pick];
            letters[pick] = letters[from];
            letters[from] = chosen;
            points[chosen] = '?';
        }
        return new String(points, 0, points.length);
    }

    /** The 64-bit FNV-1a hash of a text's UTF-8 bytes. */
    private static long hash(String text) {
        long hash = FNV_OFFSET;
        for (byte b : text.getBytes(StandardCharsets.UTF_8)) {
            hash = (hash ^ (b & 0xFF)) * FNV_PRIME;
        }
        return hash;
    }

    /** SplitMix64's output for a state. */
    private static long mix(long state) {
        long z = (state ^ (state >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}
