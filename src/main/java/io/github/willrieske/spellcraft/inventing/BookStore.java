package io.github.willrieske.spellcraft.inventing;

import io.github.willrieske.spellcraft.inventing.rules.BookRules;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Where the pages of the book of inventions are kept. Tests never touch the real file: a GameTest server gets the
 * in-memory store, and a test that needs a book to itself makes its own.
 *
 * <p>Inventing spec §8.1.
 */
public interface BookStore {
    /** How a read or a change went. */
    enum Outcome {
        /** It worked. */
        DONE,
        /** Another page already has this name. */
        NAME_TAKEN,
        /** The book already holds as many pages as it may. */
        BOOK_FULL,
        /** The player already has as many pages as one player may. */
        PLAYER_FULL,
        /** The book could not be written. */
        NOT_SAVED,
        /** The book could not be opened just now. */
        NOT_READ,
        /** The book was made by a newer Spellcraft; this store will not write it. */
        NEWER_BOOK;

        /**
         * The outcome for a verdict of the room rules.
         *
         * @param room the verdict
         * @return the matching outcome
         */
        static Outcome of(BookRules.Room room) {
            return switch (room) {
                case OK -> DONE;
                case NAME_TAKEN -> NAME_TAKEN;
                case BOOK_FULL -> BOOK_FULL;
                case PLAYER_FULL -> PLAYER_FULL;
            };
        }
    }

    /**
     * The book as the store last read it. The pages' bodies are the store's own JSON: never change one.
     *
     * @param pages every page, in the order of the book
     * @param state {@link Outcome#DONE}, or {@link Outcome#NOT_READ} or {@link Outcome#NEWER_BOOK}
     */
    record Snapshot(List<StoredPage> pages, Outcome state) {}

    /**
     * The book as it is now, read again if it changed.
     *
     * @return the pages and how the read went
     */
    Snapshot read();

    /**
     * Adds one page at the end, after checking its name and the room for it against the book as it is at that
     * instant (checks 7, 8 and 9 of the result check). Nothing is written unless the outcome is {@link Outcome#DONE}.
     *
     * @param page the page to add
     * @param maxInventions how many pages the book may hold
     * @param maxPerPlayer how many pages one player may have
     * @param freeInventor whether the inventor is exempt from {@code maxPerPlayer}
     * @return how it went
     */
    Outcome add(StoredPage page, int maxInventions, int maxPerPlayer, boolean freeInventor);

    /**
     * Removes the pages with these ids. An id no page has is ignored.
     *
     * @param ids the page ids to remove
     * @return how it went
     */
    Outcome remove(Set<UUID> ids);
}
