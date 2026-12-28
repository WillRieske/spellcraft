package io.github.willrieske.spellcraft.spell.rules;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** The five grades of a kind, lowest first, and the score that picks one. Pure. Morph spec §5.3, §5.4. */
public enum MorphRank {
    BASIC,
    NONBASIC,
    GOOD,
    GREAT,
    CRAZY;

    /** The scores at which Nonbasic, Good, Great and CRAZY start. */
    public static final List<Integer> DEFAULT_LIMITS = List.of(20, 40, 80, 200);

    private static final double ATTACK_WEIGHT = 4.0;

    /**
     * The name of this rank in the facts file and in translation keys.
     *
     * @return the id, in lower case
     */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * The rank with an id.
     *
     * @param id the id
     * @return the rank, or empty
     */
    public static Optional<MorphRank> byId(String id) {
        return Arrays.stream(values()).filter(rank -> rank.id().equals(id)).findFirst();
    }

    /**
     * Whether {@code limits} can be used: four numbers, each larger than the one before.
     *
     * @param limits the limits
     * @return whether they are four rising numbers
     */
    public static boolean rising(List<? extends Integer> limits) {
        if (limits.size() != DEFAULT_LIMITS.size()) {
            return false;
        }
        for (int i = 1; i < limits.size(); i++) {
            if (limits.get(i) <= limits.get(i - 1)) {
                return false;
            }
        }
        return true;
    }

    /**
     * The rank of a kind: the one set by hand, or else the one its score reaches. The score is the full health plus four
     * times the attack damage. Morph Part 5 spec §3.1.
     *
     * @param byHand the rank set by hand, or empty
     * @param health the kind's default full health, in points
     * @param attack the kind's default attack damage, 0 for none
     * @param limits four rising limits ({@link #rising})
     * @return the rank
     */
    public static MorphRank of(
            Optional<MorphRank> byHand, double health, double attack, List<? extends Integer> limits) {
        if (byHand.isPresent()) {
            return byHand.get();
        }
        double score = health + ATTACK_WEIGHT * attack;
        int reached = 0;
        for (int limit : limits) {
            if (score >= limit) {
                reached++;
            }
        }
        return values()[reached];
    }
}
