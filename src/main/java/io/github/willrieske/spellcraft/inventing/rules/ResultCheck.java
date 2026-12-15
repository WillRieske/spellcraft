package io.github.willrieske.spellcraft.inventing.rules;

/**
 * The ten checks that decide whether the result slot holds a preview, in order; the first that fails is the reason
 * the screen shows.
 *
 * <p>Inventing spec §2.6.
 */
public final class ResultCheck {
    /** Not instantiable: every member is static. */
    private ResultCheck() {}

    /**
     * Everything the checks look at, as plain values.
     *
     * @param hasShape the shape slot holds an item
     * @param hasPower the power slot holds an item
     * @param partIsInvention either part is an invention
     * @param kind the draft's kind
     * @param powerIsTool the power part has Minecraft's tool data
     * @param powerIsFood the power part has Minecraft's food data
     * @param durabilityValid the durability field holds a durability
     * @param name what the name rule says of the typed name
     * @param makingAgain a page has this name, and it is this player's own page for this same invention
     * @param room what the book's room rules say of adding this page
     * @param canPay the player has enough of everything, or pays nothing
     */
    public record Inputs(
            boolean hasShape,
            boolean hasPower,
            boolean partIsInvention,
            Kind kind,
            boolean powerIsTool,
            boolean powerIsFood,
            boolean durabilityValid,
            NameRule.Verdict name,
            boolean makingAgain,
            BookRules.Room room,
            boolean canPay) {}

    /** The first check that fails, or {@link Reason#NONE} or {@link Reason#MAKE_AGAIN} when none does. */
    public static Reason first(Inputs inputs) {
        if (!inputs.hasShape()) {
            return Reason.NO_SHAPE;
        }
        if (!inputs.hasPower()) {
            return Reason.NO_POWER;
        }
        if (inputs.partIsInvention()) {
            return Reason.PART_IS_INVENTION;
        }
        if (inputs.kind() == Kind.TOOL && !inputs.powerIsTool()) {
            return Reason.POWER_NOT_TOOL;
        }
        if (inputs.kind() == Kind.FOOD && !inputs.powerIsFood()) {
            return Reason.POWER_NOT_FOOD;
        }
        if (!inputs.durabilityValid()) {
            return Reason.BAD_DURABILITY;
        }
        if (inputs.name() == NameRule.Verdict.EMPTY) {
            return Reason.NO_NAME;
        }
        if (inputs.name() == NameRule.Verdict.NOT_ALLOWED) {
            return Reason.BAD_NAME;
        }
        if (!inputs.makingAgain()) {
            switch (inputs.room()) {
                case NAME_TAKEN -> {
                    return Reason.NAME_TAKEN;
                }
                case BOOK_FULL -> {
                    return Reason.BOOK_FULL;
                }
                case PLAYER_FULL -> {
                    return Reason.PLAYER_FULL;
                }
                case OK -> {}
            }
        }
        if (!inputs.canPay()) {
            return Reason.CANNOT_PAY;
        }
        return inputs.makingAgain() ? Reason.MAKE_AGAIN : Reason.NONE;
    }
}
