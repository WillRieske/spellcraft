package io.github.willrieske.spellcraft.spell.rules;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * The numbers of the Morph Library grid: which squares come after Yourself and in what order, the search, the rows
 * and the scroll, how a mob picture fits its square, and how its hearts read. Pure: no Minecraft types. Morph spec
 * §4.2, §4.3, §4.4, §4.6, §4.8, §4.9, §4.10.
 */
public final class MorphGrid {
    /** Squares across (Morph spec §4.2). */
    public static final int COLUMNS = 9;

    /** Rows shown at once (Morph spec §4.2). */
    public static final int VISIBLE_ROWS = 5;

    /** By name ignoring case, then by name, then by id: a total order, so the grid never shuffles. */
    private static final Comparator<Kind> ORDER = Comparator.comparing(
                    (Kind kind) -> kind.name().toLowerCase(Locale.ROOT))
            .thenComparing(Kind::name)
            .thenComparing(Kind::id);

    /** Pixels left empty on each side of a turning picture, so a tail or a wing that moves stays inside. */
    private static final int TURN_MARGIN = 1;

    private MorphGrid() {}

    /**
     * One collectable kind as the grid sees it.
     *
     * @param id the kind's registry id, such as {@code minecraft:wolf}
     * @param name the kind's name as the player reads it
     * @param owned whether the player's library has it
     */
    public record Kind(String id, String name, boolean owned) {
        public Kind {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(name, "name");
        }
    }

    /**
     * The squares after Yourself: every kind A to Z by name when the query is blank; otherwise only the owned kinds
     * whose name holds the query, ignoring case and the query's outer spaces. The caller shows Yourself first, always.
     * Morph spec §4.3, §4.8.
     *
     * @param kinds every collectable kind
     * @param query the search box's text
     * @return the squares, in order
     */
    public static List<Kind> squares(Collection<Kind> kinds, String query) {
        String wanted = query.strip().toLowerCase(Locale.ROOT);
        return kinds.stream()
                .filter(kind -> wanted.isEmpty()
                        || (kind.owned() && kind.name().toLowerCase(Locale.ROOT).contains(wanted)))
                .sorted(ORDER)
                .toList();
    }

    /**
     * The rows that {@code squares} squares fill, at least one.
     *
     * @param squares the number of squares, Yourself included
     * @return the rows
     * @throws IllegalArgumentException if {@code squares} is negative
     */
    public static int rows(int squares) {
        if (squares < 0) {
            throw new IllegalArgumentException("squares must not be negative, got " + squares);
        }
        return Math.max(1, (squares + COLUMNS - 1) / COLUMNS);
    }

    /**
     * The first row shown for a scroll position: 0 at the top, the last full page at 1, rounded to the nearest row.
     * A position outside 0 to 1 is held inside it.
     *
     * @param scroll the scroll bar's position, 0 to 1
     * @param rows the rows in all
     * @return the first row shown
     */
    public static int firstRow(float scroll, int rows) {
        int hidden = Math.max(0, rows - VISIBLE_ROWS);
        float held = Math.max(0.0F, Math.min(1.0F, scroll));
        return Math.round(held * hidden);
    }

    /**
     * The index of the square at a grid cell, counting Yourself as 0 and the {@code count} squares after it as 1 to
     * {@code count}.
     *
     * @param column the cell's column, 0 at the left
     * @param row the cell's row on screen, 0 at the top of the rows shown
     * @param firstRow the first row shown (see {@link #firstRow})
     * @param count the number of squares after Yourself
     * @return the index, or -1 when the cell is outside the grid or past the last square
     */
    public static int squareIndex(int column, int row, int firstRow, int count) {
        if (column < 0 || column >= COLUMNS || row < 0 || row >= VISIBLE_ROWS) {
            return -1;
        }
        int index = (firstRow + row) * COLUMNS + column;
        return index <= count ? index : -1;
    }

    /**
     * The index of the square under a point, as {@link #squareIndex} gives it. Morph spec §4.2.
     *
     * @param dx the point's distance right of the grid's left edge, in pixels
     * @param dy the point's distance below the grid's top edge, in pixels
     * @param cell the pixels from one square to the next
     * @param firstRow the first row shown
     * @param count the number of squares after Yourself
     * @return the index, or -1 when the point is in no square
     */
    public static int squareAt(double dx, double dy, int cell, int firstRow, int count) {
        return squareIndex((int) Math.floor(dx / cell), (int) Math.floor(dy / cell), firstRow, count);
    }

    /**
     * The scroll position after a wheel move: one notch is one hidden row, down for a negative {@code wheel}, held
     * from 0 to 1; 0 when every row is shown.
     *
     * @param scroll the position now
     * @param wheel the wheel's move (negative is down)
     * @param rows the rows in all
     * @return the new position
     */
    public static float scrollBy(float scroll, double wheel, int rows) {
        int hidden = rows - VISIBLE_ROWS;
        if (hidden <= 0) {
            return 0.0F;
        }
        float moved = scroll - (float) (wheel / hidden);
        return Math.max(0.0F, Math.min(1.0F, moved));
    }

    /**
     * The drawing scale, in pixels a block, that fits a mob's whole box into a square {@code box} pixels wide: the
     * larger of its width and height decides. Morph spec §4.4.
     *
     * @param width the mob's box width in blocks
     * @param height the mob's box height in blocks
     * @param box the square's inner size in pixels
     * @return pixels a block
     * @throws IllegalArgumentException if a side is zero, negative, NaN or infinite
     */
    public static float fitScale(float width, float height, int box) {
        if (!(width > 0.0F) || !(height > 0.0F) || !Float.isFinite(width) || !Float.isFinite(height)) {
            throw new IllegalArgumentException("sides must be positive, got " + width + "x" + height);
        }
        return box / Math.max(width, height);
    }

    /**
     * The drawing scale of a doll, in pixels a block: 0.9 of the smaller of the box's width over the mob's width and
     * its height over the mob's height, at most 60. A box side that is zero or negative is refused, as
     * {@link #turnedFit} refuses a box with no room; callers pass the box's real size (see {@link #dollBoxScale} for
     * a mob with no usable size). Morph Part 4 spec §7.
     *
     * @param width the mob's box width in blocks
     * @param height the mob's box height in blocks
     * @param boxWidth the doll box's width in pixels, above 0
     * @param boxHeight the doll box's height in pixels, above 0
     * @return pixels a block
     * @throws IllegalArgumentException if a mob side is zero, negative, NaN or infinite, or a box side is zero or
     *     negative
     */
    public static float dollScale(float width, float height, int boxWidth, int boxHeight) {
        if (!(width > 0.0F) || !(height > 0.0F) || !Float.isFinite(width) || !Float.isFinite(height)) {
            throw new IllegalArgumentException("sides must be positive, got " + width + "x" + height);
        }
        if (boxWidth <= 0 || boxHeight <= 0) {
            throw new IllegalArgumentException("box must be positive, got " + boxWidth + "x" + boxHeight);
        }
        return Math.min(60.0F, 0.9F * Math.min(boxWidth / width, boxHeight / height));
    }

    /**
     * The yaw, in degrees, that makes an ender dragon's drawing face the viewer and turn to the mouse as a living doll
     * does: {@code atan((center - mouse) * 0.025) * 20}, which is what vanilla's {@code xAngle * 20} gives a living
     * state's yaw. A yaw of 0 faces the viewer. Morph Part 4 spec §7.
     *
     * @param centerX the doll box's horizontal middle in pixels
     * @param mouseX the mouse's horizontal position in pixels
     * @return degrees, between -31.4 and 31.4 (a quarter turn, 90 degrees, is never reached)
     */
    public static float dragonYaw(float centerX, float mouseX) {
        return (float) (Math.atan((centerX - mouseX) * 0.025) * 20.0);
    }

    /**
     * The scale of a doll that is sized by what its model measures, so a wide or tall part (a phantom's wings) stays in
     * the box: {@link #turnedFit} for the smaller side of the box, held to 60. Morph Part 4 spec §7.
     *
     * @param radius the largest horizontal distance of any point from the upright axis, in blocks
     * @param lowest the lowest point, in blocks up from the feet
     * @param highest the highest point, in blocks
     * @param boxWidth the doll box's width in pixels
     * @param boxHeight the doll box's height in pixels
     * @return pixels a block
     * @throws IllegalArgumentException as {@link #turnedFit}
     */
    public static float dollMeasuredScale(float radius, float lowest, float highest, int boxWidth, int boxHeight) {
        return Math.min(
                60.0F,
                turnedFit(radius, lowest, highest, Math.min(boxWidth, boxHeight))
                        .scale());
    }

    /**
     * The vertical offset of a doll sized by its measured model, for vanilla's follow-the-mouse drawing: vanilla puts
     * the entity-frame height {@code boxHeight / 2 + offsetY} (up from the feet, in blocks) at the middle of the doll
     * box, so putting the middle of what the model measures there takes {@code offsetY = middle - boxHeight / 2}.
     * Morph Part 4 spec §7.
     *
     * @param lowest the lowest point of the model, in blocks up from the feet
     * @param highest the highest point, in blocks
     * @param boxHeight the mob's box height in blocks, as the drawing state carries it
     * @return the offset in blocks (negative when the model's middle is below the box's)
     */
    public static float dollOffsetY(float lowest, float highest, float boxHeight) {
        return (lowest + highest) / 2.0F - boxHeight / 2.0F;
    }

    /**
     * The scale of a doll whose model could not be measured: {@link #dollScale} from the mob's box, a side that is
     * zero, negative or not a number read as 1 (a mob that reports no box is still drawn). Morph Part 4 spec §7.
     *
     * @param width the mob's box width in blocks
     * @param height the mob's box height in blocks
     * @param boxWidth the doll box's width in pixels
     * @param boxHeight the doll box's height in pixels
     * @return pixels a block
     */
    public static float dollBoxScale(float width, float height, int boxWidth, int boxHeight) {
        return dollScale(sideOrOne(width), sideOrOne(height), boxWidth, boxHeight);
    }

    private static float sideOrOne(float side) {
        return side > 0.0F && Float.isFinite(side) ? side : 1.0F;
    }

    /**
     * Full health as hearts: half the health, rounded down to a half heart, with no ".0". Morph spec §4.9.
     *
     * @param maxHealth the kind's full health points
     * @return such as "4", "4.5" or "0.5"
     */
    public static String hearts(double maxHealth) {
        long halves = (long) Math.floor(maxHealth);
        long whole = halves / 2;
        return halves % 2 == 0 ? Long.toString(whole) : whole + ".5";
    }

    /**
     * The square of the shape a player is in: 0 (Yourself) when in no shell, the index of the shell's kind among
     * {@code squares} plus one, or -1 when the search filtered that kind out (nothing is outlined then). Morph spec
     * §4.6.
     *
     * @param squares the squares after Yourself
     * @param kindId the registry id of the shell's kind, or null when the player is in no shell
     * @return the square, or -1
     */
    public static int shapeSquare(List<Kind> squares, @Nullable String kindId) {
        if (kindId == null) {
            return 0;
        }
        for (int i = 0; i < squares.size(); i++) {
            if (squares.get(i).id().equals(kindId)) {
                return i + 1;
            }
        }
        return -1;
    }

    /**
     * Whether a left-click on a square opens the "Are You Sure?" box: on Yourself or an owned kind, and not on the
     * shape the player is already in. Morph spec §4.10.
     *
     * @param index the clicked square, or -1 for none
     * @param current the square of the current shape (see {@link #shapeSquare}), -1 when not shown
     * @param owned whether the clicked square is Yourself or an owned kind
     * @return true to ask
     */
    public static boolean asksToMorph(int index, int current, boolean owned) {
        return index >= 0 && owned && index != current;
    }

    /**
     * A turning picture's drawing scale and the height of its vertical middle.
     *
     * @param scale pixels a block
     * @param centerY the entity-frame height (up from the feet) that belongs at the middle of the box
     */
    public record TurnedFit(float scale, float centerY) {}

    /**
     * Sizes a picture that turns about its upright axis from what its model measured. Twice the radius must fit the
     * box's width and {@code highest - lowest} its height, less one pixel on each side; the
     * vertical middle of the range, not half the bounding box, goes at the middle of the box. Morph spec §4.10.
     *
     * @param radius the largest horizontal distance of any point from the axis, in blocks
     * @param lowest the lowest point, in blocks up from the feet (negative when the model hangs below them)
     * @param highest the highest point, in blocks
     * @param box the picture's inner size in pixels
     * @return the scale and the middle
     * @throws IllegalArgumentException if a number is NaN or infinite, the radius is negative, {@code highest} is below
     *     {@code lowest}, the mob has no size at all, or the box leaves no room inside the margins
     */
    public static TurnedFit turnedFit(float radius, float lowest, float highest, int box) {
        if (!Float.isFinite(radius) || !Float.isFinite(lowest) || !Float.isFinite(highest)) {
            throw new IllegalArgumentException(
                    "extents must be finite, got " + radius + ", " + lowest + ", " + highest);
        }
        float tall = highest - lowest;
        if (radius < 0.0F || tall < 0.0F) {
            throw new IllegalArgumentException("extents are reversed: " + radius + ", " + lowest + ", " + highest);
        }
        float largest = Math.max(2.0F * radius, tall);
        if (!(largest > 0.0F)) {
            throw new IllegalArgumentException("the mob has no size");
        }
        int room = box - 2 * TURN_MARGIN;
        if (room <= 0) {
            throw new IllegalArgumentException("no room in a box of " + box);
        }
        return new TurnedFit(room / largest, (lowest + highest) / 2.0F);
    }
}
