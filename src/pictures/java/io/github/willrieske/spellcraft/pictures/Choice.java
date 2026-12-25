package io.github.willrieske.spellcraft.pictures;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * One entry of {@code -PpictureKinds}, such as {@code walking_baby_cow@80@0.1}. Plain Java, so that Gradle can check the
 * entries before the game opens ({@link #main}) and a unit test can load it.
 *
 * @param name the file name, without its ending
 * @param kind the kind's id, without {@code minecraft:}
 * @param baby whether the shape is a baby
 * @param walking whether to take nine frames of a walk
 * @param angle degrees from straight ahead of the mob to the camera
 * @param height how far the camera is above the mob's middle, in lengths of the mob's longest side
 */
record Choice(String name, String kind, boolean baby, boolean walking, float angle, float height) {
    private static final float USUAL_ANGLE = 40;
    private static final float USUAL_HEIGHT = 0.35F;

    private static final String NUMBER = "(-?\\d+(?:\\.\\d+)?)";
    private static final Pattern ENTRY =
            Pattern.compile("(walking_)?(baby_)?([a-z0-9]+(?:_[a-z0-9]+)*)(?:@" + NUMBER + ")?(?:@" + NUMBER + ")?");

    /**
     * Reads a list of entries.
     *
     * @param entries the entries, with commas between them
     * @return the choices, in the same order
     * @throws IllegalArgumentException if an entry cannot be read, or stands there twice: both would be one file
     */
    static List<Choice> parseAll(String entries) {
        Set<String> names = new HashSet<>();
        List<Choice> choices =
                Stream.of(entries.split(",", -1)).map(Choice::parse).toList();
        for (Choice choice : choices) {
            if (!names.add(choice.name())) {
                throw new IllegalArgumentException(
                        "pictureKinds names the picture " + choice.name() + " twice. Take one of them out.");
            }
        }
        return choices;
    }

    private static Choice parse(String entry) {
        Matcher parts = ENTRY.matcher(entry);
        if (!parts.matches()) {
            throw new IllegalArgumentException("pictureKinds has an entry that cannot be read: \"" + entry
                    + "\". Write it like cow, cow@90 or walking_baby_cow@80@0.1, with commas and no spaces between"
                    + " entries (docs/pictures.md).");
        }
        return new Choice(
                entry.replace('@', '_'),
                parts.group(3),
                parts.group(2) != null,
                parts.group(1) != null,
                parts.group(4) == null ? USUAL_ANGLE : Float.parseFloat(parts.group(4)),
                parts.group(5) == null ? USUAL_HEIGHT : Float.parseFloat(parts.group(5)));
    }

    /**
     * Checks the entries, so that a slip of the pen is told before the game opens.
     *
     * @param args the entries as one text, or nothing
     */
    public static void main(String[] args) {
        if (args.length == 0 || args[0].isEmpty()) {
            return;
        }
        try {
            parseAll(args[0]);
        } catch (IllegalArgumentException e) {
            System.err.println(e.getMessage());
            System.exit(1);
        }
    }
}
