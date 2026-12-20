package io.github.willrieske.spellcraft.spell.rules;

import java.util.Optional;

/**
 * The bookkeeping of a collected mob's freeze: when it starts and ends, and whether its end may clear the mob's no-AI
 * flag. Pure: the caller reads and sets the flag and stores the state. Morph spec §2.5, §14 (Freeze).
 */
public final class MorphFreeze {
    /**
     * A mob's frozen marker.
     *
     * @param endsAt the game time the freeze ends
     * @param setNoAi whether Morph turned the no-AI flag on (and so may turn it off at the end)
     */
    public record State(long endsAt, boolean setNoAi) {}

    private MorphFreeze() {}

    /**
     * The marker after a collect freezes the mob. Empty when the mob is frozen for good by someone else (the flag is
     * on and there is no marker): it is not frozen and never thawed. A mob with a marker keeps it with a new end
     * time; Morph has set the flag if it did before or if the flag is off now. A free mob gets a marker that says
     * Morph set the flag. The caller turns the flag on whenever the answer is present and the flag is off.
     *
     * @param hasNoAi whether the mob has the no-AI flag now
     * @param current the mob's marker, if it has one
     * @param now the game time
     * @param ticks how long the freeze lasts
     * @return the new marker, or empty to leave the mob alone
     * @throws IllegalArgumentException if {@code ticks} is below 1
     */
    public static Optional<State> freeze(boolean hasNoAi, Optional<State> current, long now, int ticks) {
        if (ticks < 1) {
            throw new IllegalArgumentException("ticks must be at least 1, got " + ticks);
        }
        if (current.isPresent()) {
            return Optional.of(new State(now + ticks, current.get().setNoAi() || !hasNoAi));
        }
        if (hasNoAi) {
            return Optional.empty();
        }
        return Optional.of(new State(now + ticks, true));
    }

    /**
     * Whether the freeze has ended by {@code now}.
     *
     * @param state the marker
     * @param now the game time
     * @return true from the end time on
     */
    public static boolean isDue(State state, long now) {
        return now >= state.endsAt();
    }

    /**
     * Whether the thaw turns the no-AI flag off: only when Morph turned it on and no other system holds it (the
     * Bound Vex cure's mark).
     *
     * @param state the marker
     * @param heldByOther whether another system holds the flag
     * @return true to turn the flag off
     */
    public static boolean clearsNoAi(State state, boolean heldByOther) {
        return state.setNoAi() && !heldByOther;
    }
}
