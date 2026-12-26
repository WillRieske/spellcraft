package io.github.willrieske.spellcraft.spell.rules;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * The info page's history: the pages walked through, the shown one last. Pure. Morph Part 5 spec §2.2, §7.
 *
 * @param <T> what a page is about
 */
public final class MorphPages<T> {
    /** The most pictures in one row of the family tree. Morph Part 5 spec §2.5. */
    public static final int ROW = 5;

    private final Deque<T> pages = new ArrayDeque<>();

    /**
     * Starts at a page.
     *
     * @param first the first page
     */
    public MorphPages(T first) {
        pages.push(first);
    }

    /**
     * The page shown.
     *
     * @return the page
     */
    public T current() {
        return pages.element();
    }

    /**
     * Goes to a page; the one already shown stays as it is.
     *
     * @param page the page
     * @return whether the page changed
     */
    public boolean open(T page) {
        if (page.equals(current())) {
            return false;
        }
        pages.push(page);
        return true;
    }

    /**
     * Goes back one page.
     *
     * @return false when the first page is shown, which then stays: the caller leaves the screen
     */
    public boolean back() {
        if (pages.size() == 1) {
            return false;
        }
        pages.pop();
        return true;
    }

    /**
     * The part of a row that is shown.
     *
     * @param row the relatives
     * @param <E> the relatives' type
     * @return the first {@link #ROW}
     */
    public static <E> List<E> shown(List<E> row) {
        return List.copyOf(row.subList(0, Math.min(ROW, row.size())));
    }
}
