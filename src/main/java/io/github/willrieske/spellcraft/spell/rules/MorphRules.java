package io.github.willrieske.spellcraft.spell.rules;

/**
 * The numbers of a morph: how small a shell starts, how it grows to its true size, where its hidden rider sits, the
 * health a player keeps across a change and the breath a rider shows. Pure: no Minecraft types.
 *
 * <p>Morph spec §6.3, §6.7, §6.9, §6.18, §14 (Rider, The change).
 */
public final class MorphRules {
    /** The smallest value Minecraft's scale attribute takes (Morph spec §10). */
    public static final float MIN_SCALE = 0.0625F;

    /** The largest value Minecraft's scale attribute takes (Morph spec §10). */
    public static final float MAX_SCALE = 16.0F;

    /** The ticks a shell takes to slide from its start size to its true size in a default change. Morph spec §6.3. */
    public static final int SLIDE_TICKS = 40;

    /**
     * The float error of a saved lift (under 1, so under 6e-8), per point of the ratio of the new full health to the old:
     * it is multiplied by that ratio when a lift is taken off, and stays far below the 1/1024 gap between real shares.
     */
    private static final double LIFT_ALLOWANCE = 1.0E-7;

    private MorphRules() {}

    /**
     * The scale a shell starts at so that it is no taller and no wider than the shape the player was in: the smaller
     * of old height over new height and old width over new width, held inside Minecraft's scale range. Above 1 when
     * the new shape is the smaller one (the shell then shrinks to its true size). Morph spec §6.3.
     *
     * @param oldWidth the width of the shape the player is leaving
     * @param oldHeight the height of the shape the player is leaving
     * @param newWidth the true width of the new shape
     * @param newHeight the true height of the new shape
     * @return the start scale, from {@link #MIN_SCALE} to {@link #MAX_SCALE}
     * @throws IllegalArgumentException if a size is zero, negative, NaN or infinite
     */
    public static float slideStartScale(float oldWidth, float oldHeight, float newWidth, float newHeight) {
        if (!isPositiveAndFinite(oldWidth)
                || !isPositiveAndFinite(oldHeight)
                || !isPositiveAndFinite(newWidth)
                || !isPositiveAndFinite(newHeight)) {
            throw new IllegalArgumentException(
                    "sizes must be positive, got " + oldWidth + "x" + oldHeight + " to " + newWidth + "x" + newHeight);
        }
        float ratio = Math.min(oldHeight / newHeight, oldWidth / newWidth);
        return Math.max(MIN_SCALE, Math.min(MAX_SCALE, ratio));
    }

    /**
     * The scale of a sliding shell at {@code tick}: a straight line from {@code start} to 1 over {@code slideTicks},
     * {@code start} before the slide and exactly 1 from its last tick on. Morph spec §6.3.
     *
     * @param start the start scale
     * @param tick the ticks done
     * @param slideTicks the length of the slide
     * @return the scale at that tick
     * @throws IllegalArgumentException if {@code slideTicks} is zero or negative, or {@code start} is NaN or infinite
     */
    public static float slideScale(float start, int tick, int slideTicks) {
        if (slideTicks <= 0) {
            throw new IllegalArgumentException("slideTicks must be positive, got " + slideTicks);
        }
        if (!Float.isFinite(start)) {
            throw new IllegalArgumentException("start must be finite, got " + start);
        }
        if (tick <= 0) {
            return start;
        }
        if (tick >= slideTicks) {
            return 1.0F;
        }
        return start + (1.0F - start) * tick / slideTicks;
    }

    /**
     * The height of the rider's vehicle attachment point that puts the rider's eyes at the shell's eyes. A passenger
     * stands at the vehicle's seat height minus its own attachment height, so its eyes are at seat minus attachment
     * plus its eye height; setting that to the shell's eye height gives this. May be negative. Morph spec §6.9.
     *
     * @param shellEyeHeight the shell's eye height above its feet
     * @param shellSeatY the height of the shell's passenger attachment point above its feet
     * @param riderEyeHeight the rider's eye height above its feet
     * @return the rider's vehicle attachment height above its feet
     */
    public static float riderSeatY(float shellEyeHeight, float shellSeatY, float riderEyeHeight) {
        return shellSeatY + riderEyeHeight - shellEyeHeight;
    }

    /**
     * The health a player keeps when their full health changes, and the lift that the one-point floor added. The
     * health the player earned is {@code health - lift}; it keeps its share of full: {@code (health - lift) * newMax /
     * oldMax}, rounded down to a point (half a heart), at least one point and at most the new full health. Rounding
     * down means changing shape back and forth never heals. Only the one-point floor lifts health; the lift it gave
     * is returned, so that the next change takes it off before it scales (a 1 of 20 player who becomes a kind with
     * 1 full health holds 1 of 1 and goes back to 1 of 20, not to 20 of 20). The lift is 0 whenever the share was not lifted. A tiny allowance for float error
     * applies when a lift is taken off, so that the exact value of an earlier floor does not round down to one point
     * less. Only for a living player: a dead one stays at 0. Morph spec §6.7.
     *
     * @param health the player's health now, above 0
     * @param lift the lift the floor added to the health now, 0 or more (0 for a player the floor never lifted)
     * @param oldMax the player's full health now
     * @param newMax the player's full health after the change
     * @return the health to set (from 1 to {@code newMax}) and the lift it holds
     * @throws IllegalArgumentException if a value is zero, negative (a lift of zero is allowed), NaN or infinite
     */
    public static Carried carryHealth(float health, float lift, float oldMax, float newMax) {
        if (!isPositiveAndFinite(health) || !isPositiveAndFinite(oldMax) || !isPositiveAndFinite(newMax)) {
            throw new IllegalArgumentException(
                    "health and full health must be positive, got " + health + " of " + oldMax + " to " + newMax);
        }
        if (!Float.isFinite(lift) || lift < 0.0F) {
            throw new IllegalArgumentException("the lift must be zero or more, got " + lift);
        }
        double exact = Math.max(0.0, (double) health - lift) * newMax / oldMax;
        double allowance = lift > 0.0F ? LIFT_ALLOWANCE * Math.max(1.0, (double) newMax / oldMax) : 0.0;
        double carried = Math.max(1.0, Math.min(newMax, Math.floor(exact + allowance)));
        float newLift = carried > exact + allowance ? (float) (carried - exact) : 0.0F;
        return new Carried((float) carried, newLift);
    }

    /**
     * The health a player holds after a change of shape.
     *
     * @param health the health to set
     * @param lift how much of it the one-point floor added, in points of the new shape; 0 when none
     */
    public record Carried(float health, float lift) {}

    /**
     * The ticks of a change that slide the size: two thirds of it, at least one. The rest is the swirl. Morph spec
     * §6.3.
     *
     * @param changeTicks the ticks the whole change takes, at least 1
     * @return the ticks of the slide, at least 1
     * @throws IllegalArgumentException if {@code changeTicks} is below 1
     */
    public static int slideTicks(int changeTicks) {
        if (changeTicks < 1) {
            throw new IllegalArgumentException("a change takes at least one tick, got " + changeTicks);
        }
        return (int) Math.max(1L, changeTicks * 2L / 3L); // long: twice a huge int overflows an int
    }

    /**
     * The breath a rider shows: the shell's air as a share of its full air, on the player's scale, rounded down. A
     * tiny share shows 0. No air, or a shell with no full air, shows 0. Morph spec §6.18.
     *
     * @param air the shell's air now (may be below 0)
     * @param maxAir the shell's full air
     * @param playerMaxAir the player's full air, at least 1
     * @return the air to show, from 0 to {@code playerMaxAir}
     * @throws IllegalArgumentException if {@code playerMaxAir} is below 1
     */
    public static int breath(int air, int maxAir, int playerMaxAir) {
        if (playerMaxAir < 1) {
            throw new IllegalArgumentException("the player's full air must be at least 1, got " + playerMaxAir);
        }
        if (air <= 0 || maxAir <= 0) {
            return 0;
        }
        return (int) Math.min(playerMaxAir, (long) air * playerMaxAir / maxAir);
    }

    /** True for a number above zero that is not infinite; false for zero, a negative and NaN. */
    private static boolean isPositiveAndFinite(float value) {
        return value > 0.0F && Float.isFinite(value);
    }
}
