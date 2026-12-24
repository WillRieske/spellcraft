package io.github.willrieske.spellcraft.gametest;

import java.lang.StackWalker.StackFrame;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * The GameTest classes a run is limited to ({@code -PgameTestClasses=A,B}). Free of Minecraft types, because a unit test
 * that touches {@link SpellcraftGameTests} would register every GameTest. CI-first GameTests design §2.
 */
final class GameTestClasses {
    /** The system property {@code build.gradle} passes the list in. */
    static final String PROPERTY = "spellcraft.gameTestClasses";

    /** Starts every message, to make it easy to find in the server's crash report. */
    private static final String PREFIX = "GameTest selection: ";

    private static final StackWalker STACK = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);

    private final Set<String> requested;
    private final Set<String> seen = new HashSet<>();

    private GameTestClasses(Set<String> requested) {
        this.requested = requested;
    }

    /**
     * Reads a selection.
     *
     * @param list simple class names, separated by commas; null when the run is not limited
     * @return the selection, or empty when {@code list} is null
     * @throws IllegalArgumentException when the list has no name in it
     */
    static Optional<GameTestClasses> of(String list) {
        if (list == null) {
            return Optional.empty();
        }
        Set<String> names = Arrays.stream(list.split(",", -1))
                .map(String::strip)
                .filter(name -> !name.isEmpty())
                .collect(Collectors.toSet());
        if (names.isEmpty()) {
            throw new IllegalArgumentException(PREFIX + "the list of test classes is empty");
        }
        return Optional.of(new GameTestClasses(names));
    }

    /**
     * Whether the class whose {@code registerAll()} is running now is on the list. The class comes from the call stack,
     * because many classes register through a shared helper.
     *
     * @return true when its tests should run
     * @throws IllegalStateException when no {@code registerAll()} is running
     */
    boolean keepsRegisteringClass() {
        String name = STACK.walk(
                        frames -> frames.filter(frame -> frame.getMethodName().equals("registerAll"))
                                .map(StackFrame::getDeclaringClass)
                                .findFirst())
                .orElseThrow(() -> new IllegalStateException(PREFIX + "a test is registered outside registerAll()"))
                .getSimpleName();
        seen.add(name);
        return requested.contains(name);
    }

    /**
     * Checks the list once every class has registered its tests.
     *
     * @throws IllegalArgumentException naming each class on the list that registered no test
     */
    void requireAllSeen() {
        Set<String> unknown = new TreeSet<>(requested);
        unknown.removeAll(seen);
        if (!unknown.isEmpty()) {
            throw new IllegalArgumentException(
                    PREFIX + "no such test class, or it registers no test: " + String.join(", ", unknown));
        }
    }
}
