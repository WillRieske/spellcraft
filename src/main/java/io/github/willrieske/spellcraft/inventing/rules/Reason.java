package io.github.willrieske.spellcraft.inventing.rules;

import java.util.Optional;

/**
 * Why the result slot is empty, or that it is not. The order is the wire order; the checks of spec §2.6 are
 * {@link #NO_SHAPE} to {@link #CANNOT_PAY}, in that order.
 *
 * <p>Inventing spec §2.6, §2.7, §8.1.
 */
public enum Reason {
    /** Nothing is wrong: the result can be taken. */
    NONE("message.spellcraft.inventing.none", true),
    /** The player's own invention, set up the same way: taking it makes another copy. */
    MAKE_AGAIN("message.spellcraft.inventing.make_again", true),
    /** The shape slot is empty. */
    NO_SHAPE("message.spellcraft.inventing.no_shape", false),
    /** The power slot is empty. */
    NO_POWER("message.spellcraft.inventing.no_power", false),
    /** One of the parts is itself an invention. */
    PART_IS_INVENTION("message.spellcraft.inventing.part_is_invention", false),
    /** The kind is tool and the power part has no tool data. */
    POWER_NOT_TOOL("message.spellcraft.inventing.power_not_tool", false),
    /** The kind is food and the power part has no food data. */
    POWER_NOT_FOOD("message.spellcraft.inventing.power_not_food", false),
    /** Its lang line takes one argument: the largest durability that may be typed. */
    BAD_DURABILITY("message.spellcraft.inventing.bad_durability", false),
    /** The name field is empty. */
    NO_NAME("message.spellcraft.inventing.no_name", false),
    /** The typed name is not allowed. */
    BAD_NAME("message.spellcraft.inventing.bad_name", false),
    /** Another page already has this name. */
    NAME_TAKEN("message.spellcraft.inventing.name_taken", false),
    /** The book holds as many pages as it may. */
    BOOK_FULL("message.spellcraft.inventing.book_full", false),
    /** The player has as many pages as one player may. */
    PLAYER_FULL("message.spellcraft.inventing.player_full", false),
    /** The player lacks something the invention costs. */
    CANNOT_PAY("message.spellcraft.inventing.cannot_pay", false),
    /** The book could not be written. */
    NOT_SAVED("message.spellcraft.inventing.not_saved", false),
    /** The book could not be opened just now. */
    NOT_READ("message.spellcraft.inventing.not_read", false),
    /** The book was made by a newer Spellcraft. */
    NEWER_BOOK("message.spellcraft.inventing.newer_book", false);

    /** The lang key of the line the screen shows. */
    private final String key;

    /** Whether the result can be taken. */
    private final boolean ok;

    /** Makes a reason with its lang key and whether it lets the result be taken. */
    Reason(String key, boolean ok) {
        this.key = key;
        this.ok = ok;
    }

    /** The lang key of the line the screen shows. */
    public String key() {
        return key;
    }

    /** Whether the result can be taken. */
    public boolean ok() {
        return ok;
    }

    /** The reason at wire position {@code index}, if any. */
    public static Optional<Reason> byIndex(int index) {
        return index >= 0 && index < values().length ? Optional.of(values()[index]) : Optional.empty();
    }
}
