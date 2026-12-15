package io.github.willrieske.spellcraft.inventing.rules;

import java.util.Locale;
import java.util.Optional;

/**
 * A value of an invention that can be raised by steps. Each step adds a quarter of the starting value, or the
 * smallest step when that is larger, and a number stops at its ceiling.
 *
 * <p>Inventing spec §3.3.
 */
public enum InventionNumber {
    DAMAGE(1.0, 2048.0),
    ATTACK_SPEED(0.1, 1024.0),
    SHOT_SPEED(0.25, 10.0),
    /** A multiplier on the power part's own mining speeds: it starts at 1. */
    MINING_SPEED(0.25, 100.0),
    HUNGER(1.0, 20.0),
    SATURATION(0.5, 20.0);

    /** The share of the starting value one step adds. */
    private static final double QUARTER = 0.25;

    private final double smallestStep;
    private final double ceiling;

    InventionNumber(double smallestStep, double ceiling) {
        this.smallestStep = smallestStep;
        this.ceiling = ceiling;
    }

    /** The name this number is stored under: its constant name in lower case. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The least one step adds. */
    public double smallestStep() {
        return smallestStep;
    }

    /** The value at which this number stops rising. */
    public double ceiling() {
        return ceiling;
    }

    /**
     * The value after {@code steps} steps from {@code start}: {@code start + steps * max(start / 4, smallestStep)},
     * stopped at the ceiling. A start already at or past the ceiling stays as it is.
     */
    public double value(double start, int steps) {
        if (start >= ceiling) {
            return start;
        }
        double raised = start + steps * Math.max(start * QUARTER, smallestStep);
        return Math.min(raised, ceiling);
    }

    /** Whether {@code steps} steps from {@code start} have reached the ceiling, so that one more adds nothing. */
    public boolean atCeiling(double start, int steps) {
        return value(start, steps) >= ceiling;
    }

    /** The number at wire position {@code index}, if any. */
    public static Optional<InventionNumber> byIndex(int index) {
        return index >= 0 && index < values().length ? Optional.of(values()[index]) : Optional.empty();
    }
}
