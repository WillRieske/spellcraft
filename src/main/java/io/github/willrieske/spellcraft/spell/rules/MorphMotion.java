package io.github.willrieske.spellcraft.spell.rules;

/**
 * How a flying, swimming or flopping shell moves: from the rider's keys and look to a velocity in blocks a tick. Pure.
 * Yaw and pitch are Minecraft's: yaw 0 looks south (+z), a positive pitch looks down. Morph Movement spec §2, §5, §12.2.
 */
public final class MorphMotion {
    /**
     * Creative's timer for a double-jump. A second press up to 6 ticks after the first switches flying, because the
     * timer also drops in the tick of the first press.
     */
    static final int DOUBLE_JUMP_TICKS = 7;

    /** The share of the way to the wanted velocity that a shell goes each tick. */
    private static final double EASE = 0.5;

    /** Nearer than this to the wanted velocity, a shell has it. */
    private static final double SETTLED = 1.0E-3;

    /** What is left of a push after a tick, as in vanilla's air and water. */
    private static final double PUSH_KEPT = 0.9;

    /** A push slower than this has ended. */
    private static final double PUSH_ENDED = 3.0E-3;

    private static final double HOP_UP = 0.4;
    private static final double HOP_ALONG = 0.1;
    private static final double DRIFT_EASE = 0.1;
    private static final double GRAVITY = 0.08;
    private static final double FALL_KEPT = 0.98;

    /** How far the rider must look up or down before the dragon counts as rising, in degrees. */
    private static final float RISING_PITCH = 2.0F;

    /**
     * How far up a dragon reaches when only the look says it rises and the server saw no real rise, in blocks. A rise of
     * more than this in one tick counts as real (see {@link #reach}), so a slower climb is covered by this reach alone.
     */
    public static final double GLANCE_REACH = 0.25;

    /** What W does in the air. */
    public enum Style {
        /** The height stays. */
        LEVEL,
        /** Forward follows the line of sight. */
        LOOK
    }

    /**
     * The keys a rider holds.
     *
     * @param strafe left is positive, -1 to 1
     * @param forward forward is positive, -1 to 1
     * @param jump whether jump is held
     * @param sneak whether sneak is held
     */
    public record Keys(float strafe, float forward, boolean jump, boolean sneak) {}

    /**
     * A velocity in blocks a tick.
     *
     * @param x to the east
     * @param y up
     * @param z to the south
     */
    public record Velocity(double x, double y, double z) {
        /** Standing still. */
        public static final Velocity ZERO = new Velocity(0.0, 0.0, 0.0);

        /**
         * The sum.
         *
         * @param other what to add
         * @return the sum
         */
        public Velocity plus(Velocity other) {
            return new Velocity(x + other.x, y + other.y, z + other.z);
        }

        /**
         * The difference.
         *
         * @param other what to take away
         * @return the difference
         */
        public Velocity minus(Velocity other) {
            return new Velocity(x - other.x, y - other.y, z - other.z);
        }

        /**
         * This velocity, times a factor.
         *
         * @param factor the factor
         * @return the product
         */
        public Velocity times(double factor) {
            return new Velocity(x * factor, y * factor, z * factor);
        }

        /**
         * The speed.
         *
         * @return blocks a tick
         */
        public double length() {
            return Math.sqrt(x * x + y * y + z * z);
        }

        /**
         * What is left after a collision.
         *
         * @param stopX whether the way along x was blocked
         * @param stopY whether the way up or down was blocked
         * @param stopZ whether the way along z was blocked
         * @return this velocity without the blocked parts
         */
        public Velocity blocked(boolean stopX, boolean stopY, boolean stopZ) {
            return new Velocity(stopX ? 0.0 : x, stopY ? 0.0 : y, stopZ ? 0.0 : z);
        }
    }

    /**
     * Whether a kind that walks and flies is flying, and the double-jump's timer. Morph Movement spec §2.1, §2.2.
     *
     * @param flying whether it flies
     * @param window how many ticks are left for a second press
     * @param held whether jump was held on the last tick
     */
    public record Flight(boolean flying, int window, boolean held) {
        /** On its feet, no press yet. */
        public static final Flight GROUNDED = new Flight(false, 0, false);

        /**
         * The next tick.
         *
         * @param jump whether jump is held now
         * @return the new state
         */
        public Flight tick(boolean jump) {
            int left = Math.max(0, window - 1);
            if (!jump || held) {
                return new Flight(flying, left, jump);
            }
            return left > 0 ? new Flight(!flying, 0, true) : new Flight(flying, DOUBLE_JUMP_TICKS, true);
        }

        /**
         * The state after touching the ground.
         *
         * @return this state, not flying
         */
        public Flight landed() {
            return new Flight(false, 0, held);
        }
    }

    private MorphMotion() {}

    /**
     * The velocity the keys ask for. Several keys at once are not faster than one.
     *
     * @param keys the keys
     * @param yaw the rider's yaw in degrees
     * @param pitch the rider's pitch in degrees
     * @param style what forward does
     * @param speed the full speed in blocks a tick
     * @return the wanted velocity
     */
    public static Velocity wanted(Keys keys, float yaw, float pitch, Style style, double speed) {
        double up = style == Style.LOOK ? Math.toRadians(-pitch) : 0.0;
        Velocity along = heading(yaw, keys.forward(), 0.0F).times(Math.cos(up));
        Velocity sideways = heading(yaw, 0.0F, keys.strafe());
        double rise = keys.forward() * Math.sin(up) + (keys.jump() ? 1.0 : 0.0) - (keys.sneak() ? 1.0 : 0.0);
        Velocity wanted = along.plus(sideways).plus(new Velocity(0.0, rise, 0.0));
        double length = wanted.length();
        return wanted.times(length > 1.0 ? speed / length : speed);
    }

    /** The level direction of a forward and a strafe key. */
    private static Velocity heading(float yaw, float forward, float strafe) {
        double angle = Math.toRadians(yaw);
        double sin = Math.sin(angle);
        double cos = Math.cos(angle);
        return new Velocity(strafe * cos - forward * sin, 0.0, forward * cos + strafe * sin);
    }

    /** {@link #heading} for keys, never longer than 1. */
    private static Velocity level(Keys keys, float yaw) {
        Velocity heading = heading(yaw, keys.forward(), keys.strafe());
        return heading.length() > 1.0 ? heading.times(1.0 / heading.length()) : heading;
    }

    /**
     * One tick of speeding up or slowing down.
     *
     * @param now the velocity now
     * @param wanted the wanted velocity
     * @return the next velocity
     */
    public static Velocity ease(Velocity now, Velocity wanted) {
        Velocity gap = wanted.minus(now);
        return gap.length() < SETTLED ? wanted : now.plus(gap.times(EASE));
    }

    /** A shell's velocity in its two parts, the steered one and the push. */
    public record Split(Velocity steered, Velocity push) {}

    /**
     * Shares out a change of velocity that nobody steered (a hit, an explosion). The part of the change that points
     * against the steered velocity takes from it first, and the rest is added to the push. Steering comes back in a few
     * ticks, because it eases by half each tick, while a push fades by a tenth, so a hit from behind must not leave a
     * long push that holds the shell back. The sum of the two parts after is the sum before plus the change, so the
     * velocity right after the hit is exactly the one that was seen. Morph Movement spec §11.7.
     *
     * @param steered the steered part before the change
     * @param push the push before the change
     * @param change the change of velocity: the velocity seen now minus the one recorded
     * @return the two parts after the change
     */
    public static Split absorb(Velocity steered, Velocity push, Velocity change) {
        double speed = steered.length();
        if (speed == 0.0) {
            return new Split(steered, push.plus(change));
        }
        Velocity direction = steered.times(1.0 / speed);
        double along = change.x() * direction.x() + change.y() * direction.y() + change.z() * direction.z();
        if (along >= 0.0) {
            return new Split(steered, push.plus(change));
        }
        double taken = Math.min(-along, speed);
        return new Split(
                steered.minus(direction.times(taken)), push.plus(change).plus(direction.times(taken)));
    }

    /**
     * One tick of a push (a hit, a dash) dying down.
     *
     * @param push the push now
     * @return the push after the tick
     */
    public static Velocity fade(Velocity push) {
        return push.length() < PUSH_ENDED ? Velocity.ZERO : push.times(PUSH_KEPT);
    }

    /**
     * The hop of a flopper on the ground. Morph Movement spec §5.4.
     *
     * @param keys the keys
     * @param yaw the rider's yaw in degrees
     * @return the velocity it leaves the ground with
     */
    public static Velocity hop(Keys keys, float yaw) {
        return level(keys, yaw).times(HOP_ALONG).plus(new Velocity(0.0, HOP_UP, 0.0));
    }

    /**
     * One tick of a flopper in the air: it falls, and drifts toward the keys.
     *
     * @param now the velocity now
     * @param keys the keys
     * @param yaw the rider's yaw in degrees
     * @param falls whether gravity acts on it
     * @return the next velocity
     */
    public static Velocity drift(Velocity now, Keys keys, float yaw, boolean falls) {
        Velocity wanted = level(keys, yaw).times(HOP_ALONG);
        return new Velocity(
                now.x() + (wanted.x() - now.x()) * DRIFT_EASE,
                falls ? (now.y() - GRAVITY) * FALL_KEPT : now.y(),
                now.z() + (wanted.z() - now.z()) * DRIFT_EASE);
    }

    /**
     * How far beyond its body a dragon breaks blocks, along each axis: toward the level push of its keys, and up when it
     * can rise. The jump key without sneak always reaches up the whole distance. A look alone (forward with the pitch up,
     * back with it down) reaches up the whole distance only after the server saw the dragon rise by more than a quarter block since its last tick; until
     * then it reaches up a quarter block, enough for a dragon that touches a ceiling in the style Look to break it and
     * rise, and too little to break a roof that a dragon in the style Level never flies up to. The server does not know
     * the style. Morph Movement spec §12.2.
     *
     * @param keys the keys
     * @param yaw the rider's yaw in degrees
     * @param pitch the rider's pitch in degrees
     * @param rose whether the server saw the dragon rise by more than {@link #GLANCE_REACH} since its last tick
     * @param blocks the reach in blocks
     * @return the reach along x and z, plus the reach up when the dragon can rise; zero when it neither moves nor rises
     */
    public static Velocity reach(Keys keys, float yaw, float pitch, boolean rose, double blocks) {
        boolean looksUp =
                (keys.forward() > 0.0F && pitch <= -RISING_PITCH) || (keys.forward() < 0.0F && pitch >= RISING_PITCH);
        double up;
        if (keys.jump() && !keys.sneak()) {
            up = blocks;
        } else if (looksUp) {
            up = rose ? blocks : Math.min(blocks, GLANCE_REACH);
        } else {
            up = 0.0;
        }
        return level(keys, yaw).times(blocks).plus(new Velocity(0.0, up, 0.0));
    }
}
