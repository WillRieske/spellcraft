package io.github.willrieske.spellcraft.spell.rules;

/**
 * Where an armor piece goes on a part of a mob's model. Pure arithmetic in model pixels (y down, front at -z). Morph
 * Part 4 spec D5.
 */
public final class ArmorFit {
    private ArmorFit() {}

    /**
     * A box in model pixels.
     *
     * @param minX the smallest x
     * @param minY the smallest y
     * @param minZ the smallest z
     * @param maxX the largest x
     * @param maxY the largest y
     * @param maxZ the largest z
     */
    public record Box(float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
        /** Refuses a number that is NaN or infinite, and a maximum below its minimum. */
        public Box {
            if (!Float.isFinite(minX)
                    || !Float.isFinite(minY)
                    || !Float.isFinite(minZ)
                    || !Float.isFinite(maxX)
                    || !Float.isFinite(maxY)
                    || !Float.isFinite(maxZ)) {
                throw new IllegalArgumentException("box numbers must be finite: " + minX + " " + minY + " " + minZ + " "
                        + maxX + " " + maxY + " " + maxZ);
            }
            if (maxX < minX || maxY < minY || maxZ < minZ) {
                throw new IllegalArgumentException(
                        "box is reversed: " + minX + " " + minY + " " + minZ + " " + maxX + " " + maxY + " " + maxZ);
            }
        }

        /**
         * This box with every face moved out.
         *
         * @param by pixels to move each face
         * @return the grown box
         */
        public Box grown(float by) {
            return new Box(minX - by, minY - by, minZ - by, maxX + by, maxY + by, maxZ + by);
        }

        /**
         * The smallest box holding this one and another.
         *
         * @param o the other box
         * @return the union
         */
        public Box union(Box o) {
            return new Box(
                    Math.min(minX, o.minX),
                    Math.min(minY, o.minY),
                    Math.min(minZ, o.minZ),
                    Math.max(maxX, o.maxX),
                    Math.max(maxY, o.maxY),
                    Math.max(maxZ, o.maxZ));
        }
    }

    /** The armor pieces: the cube vanilla draws (its growth included) and how far it stands off the part. */
    public enum Piece {
        /** A helmet. */
        HELMET(-5, -9, -5, 5, 1, 5, 0.75F, false),
        /** A chestplate. */
        CHESTPLATE(-5, -1, -3, 5, 13, 3, 0.5F, true),
        /** Leggings. */
        LEGGINGS(-4.5F, -0.5F, -2.5F, 4.5F, 12.5F, 2.5F, 0.25F, true);

        private final float minX;
        private final float minY;
        private final float minZ;
        private final float maxX;
        private final float maxY;
        private final float maxZ;
        private final float padding;
        private final boolean mayLie;

        // The cube is kept as plain numbers, so the enum holds nothing mutable-looking.
        Piece(float minX, float minY, float minZ, float maxX, float maxY, float maxZ, float padding, boolean mayLie) {
            this.minX = minX;
            this.minY = minY;
            this.minZ = minZ;
            this.maxX = maxX;
            this.maxY = maxY;
            this.maxZ = maxZ;
            this.padding = padding;
            this.mayLie = mayLie;
        }

        /**
         * The cube vanilla draws for this piece on a player.
         *
         * @return the cube
         */
        public Box cube() {
            return new Box(minX, minY, minZ, maxX, maxY, maxZ);
        }

        /**
         * How far the piece stands off the part, in pixels.
         *
         * @return the padding
         */
        public float padding() {
            return padding;
        }

        /**
         * Whether the piece may be laid along a part that is longer than tall.
         *
         * @return true for a chestplate and leggings
         */
        public boolean mayLie() {
            return mayLie;
        }
    }

    /**
     * How to draw a piece (vertices are scaled first, then turned, then shifted): scale, turn +90 degrees about x when
     * lying, then move by the shift.
     *
     * @param lying whether the piece is turned
     * @param scaleX the scale on x
     * @param scaleY the scale on the cube's y
     * @param scaleZ the scale on the cube's z
     * @param shiftX the shift on x
     * @param shiftY the shift on y
     * @param shiftZ the shift on z
     */
    public record Placement(
            boolean lying, float scaleX, float scaleY, float scaleZ, float shiftX, float shiftY, float shiftZ) {}

    /**
     * Fits a piece to the first {@code share} of a part: the cube is stretched to the part grown by the piece's
     * padding. A side of the part shorter than one pixel counts as one.
     *
     * @param part the part's box
     * @param piece the piece
     * @param share the part of the length covered, above 0 and at most 1
     * @param mayLie whether the part may take a piece lying down (false for a part already on its side)
     * @return the placement
     * @throws IllegalArgumentException if {@code share} is not above 0 and at most 1 (a NaN included)
     */
    public static Placement fit(Box part, Piece piece, float share, boolean mayLie) {
        if (!(share > 0.0F) || share > 1.0F) {
            throw new IllegalArgumentException("share must be in (0, 1], got " + share);
        }
        Box box = atLeastOnePixel(part);
        boolean lying = mayLie && piece.mayLie() && box.maxZ() - box.minZ() > box.maxY() - box.minY();
        Box target = cut(box, lying, share).grown(piece.padding());
        Box cube = piece.cube();
        float sx = (target.maxX() - target.minX()) / (cube.maxX() - cube.minX());
        float height = target.maxY() - target.minY();
        float depth = target.maxZ() - target.minZ();
        float sy = (lying ? depth : height) / (cube.maxY() - cube.minY());
        float sz = (lying ? height : depth) / (cube.maxZ() - cube.minZ());
        // The cube's center after scaling; x and z of every cube are centered on 0.
        float cy = (cube.minY() + cube.maxY()) / 2.0F * sy;
        float tx = (target.minX() + target.maxX()) / 2.0F;
        float ty = (target.minY() + target.maxY()) / 2.0F;
        float tz = (target.minZ() + target.maxZ()) / 2.0F;
        // A turn of +90 degrees about x takes (x, y, z) to (x, -z, y): the collar goes to the front, the back up.
        return new Placement(lying, sx, sy, sz, tx, lying ? ty : ty - cy, lying ? tz - cy : tz);
    }

    /** Keeps the first {@code share} of the length: from minZ when lying, from minY when standing. */
    private static Box cut(Box box, boolean lying, float share) {
        if (lying) {
            float maxZ = box.minZ() + (box.maxZ() - box.minZ()) * share;
            return new Box(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), maxZ);
        }
        float maxY = box.minY() + (box.maxY() - box.minY()) * share;
        return new Box(box.minX(), box.minY(), box.minZ(), box.maxX(), maxY, box.maxZ());
    }

    /** Widens each side shorter than one pixel to one, about its middle. */
    private static Box atLeastOnePixel(Box b) {
        Span x = side(b.minX(), b.maxX());
        Span y = side(b.minY(), b.maxY());
        Span z = side(b.minZ(), b.maxZ());
        return new Box(x.min(), y.min(), z.min(), x.max(), y.max(), z.max());
    }

    /** One side of a box: its smallest and largest value. */
    private record Span(float min, float max) {}

    private static Span side(float min, float max) {
        if (max - min >= 1.0F) {
            return new Span(min, max);
        }
        float mid = (min + max) / 2.0F;
        return new Span(mid - 0.5F, mid + 0.5F);
    }

    /**
     * The scale of a held item on a head: the head's width over 8 pixels, held from 0.5 to 3.
     *
     * @param head the head's box
     * @return the scale
     */
    public static float itemScale(Box head) {
        return Math.max(0.5F, Math.min(3.0F, (head.maxX() - head.minX()) / 8.0F));
    }
}
