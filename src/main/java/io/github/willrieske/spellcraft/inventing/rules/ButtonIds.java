package io.github.willrieske.spellcraft.inventing.rules;

import java.util.Optional;

/**
 * The whole number a menu button click carries: an action in its high half and an argument in its low half.
 *
 * <p>Inventing spec §10.1. Codes 4 to 7 are kept for step 1b's enchantment arrows.
 */
public final class ButtonIds {
    /** How far the action is shifted; the argument is the 16 bits below it. */
    private static final int SHIFT = 16;

    /** The largest argument. */
    private static final int ARGUMENT_MASK = 0xFFFF;

    /** Not instantiable: every member is static. */
    private ButtonIds() {}

    /** What a click asks for. */
    public enum Action {
        /** The argument is the kind's wire position. */
        SET_KIND(1),
        /** The argument is the number's wire position. */
        STEP_UP(2),
        /** The argument is the number's wire position. */
        STEP_DOWN(3),
        /** A click on the result slot. */
        INVENT(8),
        /** A shift-click on the result slot. */
        INVENT_SHIFT(9);

        /** The action's number in the high half of an id. */
        private final int code;

        /** Makes an action with its code. */
        Action(int code) {
            this.code = code;
        }
    }

    /**
     * A decoded click.
     *
     * @param action what it asks for
     * @param argument which kind or number, by wire position; 0 when the action has none
     */
    public record Click(Action action, int argument) {}

    /** The button id for {@code action} with {@code argument}, which must fit in 16 bits. */
    public static int encode(Action action, int argument) {
        if (argument < 0 || argument > ARGUMENT_MASK) {
            throw new IllegalArgumentException("argument out of range: " + argument);
        }
        return action.code << SHIFT | argument;
    }

    /** The click an id stands for, or nothing when this build does not know its action. */
    public static Optional<Click> decode(int id) {
        if (id < 0) {
            return Optional.empty();
        }
        int code = id >>> SHIFT;
        for (Action action : Action.values()) {
            if (action.code == code) {
                return Optional.of(new Click(action, id & ARGUMENT_MASK));
            }
        }
        return Optional.empty();
    }
}
