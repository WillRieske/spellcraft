package io.github.willrieske.spellcraft.inventing.rules;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Which names an invention may have, and when two names are the same.
 *
 * <p>Length is counted in UTF-16 units, as the edit box and the packet count it.
 *
 * <p>Inventing spec §8.2.
 */
public final class NameRule {
    /** The most characters a name may have. */
    public static final int MAX_LENGTH = 32;

    /** The section sign: Minecraft's formatting-code marker. */
    private static final int SECTION_SIGN = 0x00A7;

    /** Not instantiable: every member is static. */
    private NameRule() {}

    /** What {@link #check} found. */
    public enum Verdict {
        /** The name may be used. */
        OK,
        /** Nothing was typed. */
        EMPTY,
        /** Too long, or it holds a character that is not allowed. */
        NOT_ALLOWED
    }

    /**
     * The name as it is stored: trimmed, with each run of spaces made one space.
     *
     * @param typed the text as typed
     * @return the cleaned name
     */
    public static String clean(String typed) {
        return typed.strip().replaceAll(" {2,}", " ");
    }

    /**
     * Whether {@code typed}, once cleaned, may be a name: 1 to {@link #MAX_LENGTH} characters of letters, marks,
     * digits, punctuation, symbols and plain spaces.
     *
     * @param typed the text as typed
     * @return what was found
     */
    public static Verdict check(String typed) {
        String name = clean(typed);
        if (name.isEmpty()) {
            return Verdict.EMPTY;
        }
        if (name.length() > MAX_LENGTH || !name.codePoints().allMatch(NameRule::allowed)) {
            return Verdict.NOT_ALLOWED;
        }
        return Verdict.OK;
    }

    /**
     * The text two names are compared by: put in one standard Unicode form (NFKC) and case-folded with the root
     * locale, so look-alikes are one name.
     *
     * @param name a name
     * @return its key; two names are the same when their keys are equal
     */
    public static String key(String name) {
        String normal = Normalizer.normalize(clean(name), Normalizer.Form.NFKC);
        String folded = normal.toUpperCase(Locale.ROOT).toLowerCase(Locale.ROOT);
        return Normalizer.normalize(folded, Normalizer.Form.NFKC);
    }

    /** Whether one character may appear in a name. */
    private static boolean allowed(int codePoint) {
        if (codePoint == SECTION_SIGN) {
            return false;
        }
        return switch (Character.getType(codePoint)) {
            case Character.CONTROL,
                    Character.FORMAT,
                    Character.PRIVATE_USE,
                    Character.UNASSIGNED,
                    Character.SURROGATE,
                    Character.LINE_SEPARATOR,
                    Character.PARAGRAPH_SEPARATOR -> false;
            case Character.SPACE_SEPARATOR -> codePoint == ' ';
            default -> true;
        };
    }
}
