package io.github.willrieske.spellcraft.inventing.rules;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * What an invention does. The order is the wire order of the kind buttons.
 *
 * <p>Inventing spec §3.1; §1.2 for which kinds a build step offers.
 */
public enum Kind {
    MELEE(true, InventionNumber.DAMAGE, InventionNumber.ATTACK_SPEED),
    TOOL(true, InventionNumber.DAMAGE, InventionNumber.MINING_SPEED),
    FOOD(true, InventionNumber.HUNGER, InventionNumber.SATURATION),
    /** Built in step 1c. */
    THROWN(false, InventionNumber.DAMAGE, InventionNumber.SHOT_SPEED),
    /** Built in step 1c. */
    RANGED(false, InventionNumber.DAMAGE, InventionNumber.SHOT_SPEED);

    // Two fields, not a List field: Error Prone's ImmutableEnumChecker rejects java.util.List in an enum.
    private final boolean available;
    private final InventionNumber first;
    private final InventionNumber second;

    Kind(boolean available, InventionNumber first, InventionNumber second) {
        this.available = available;
        this.first = first;
        this.second = second;
    }

    /** The name this kind is stored under: its constant name in lower case. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The numbers an invention of this kind has, in the order the screen lists them. */
    public List<InventionNumber> numbers() {
        return List.of(first, second);
    }

    /** Whether the table offers this kind yet. */
    public boolean available() {
        return available;
    }

    /** The kind stored under {@code id}, if any. */
    public static Optional<Kind> byId(String id) {
        return Arrays.stream(values()).filter(kind -> kind.id().equals(id)).findFirst();
    }

    /** The kind at wire position {@code index}, if any. */
    public static Optional<Kind> byIndex(int index) {
        return index >= 0 && index < values().length ? Optional.of(values()[index]) : Optional.empty();
    }
}
