package io.github.willrieske.spellcraft.inventing.rules;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Whether the book has room for one more page: checks 7, 8 and 9 of the result check. The store runs them again
 * under its lock as it saves.
 *
 * <p>Inventing spec §2.6, §8.1, §8.2.
 */
public final class BookRules {
    /** Not instantiable: every member is static. */
    private BookRules() {}

    /** What {@link #room} found. */
    public enum Room {
        /** There is room. */
        OK,
        /** Another page has this name. */
        NAME_TAKEN,
        /** The book holds as many pages as it may. */
        BOOK_FULL,
        /** The player has as many pages as one player may. */
        PLAYER_FULL
    }

    /** The page whose name is the same as {@code name} by {@link NameRule#key}, if any. */
    public static Optional<PageCover> byName(List<PageCover> covers, String name) {
        String key = NameRule.key(name);
        return covers.stream()
                .filter(cover -> NameRule.key(cover.name()).equals(key))
                .findFirst();
    }

    /**
     * Whether a page named {@code name} by {@code inventor} may be added: the name must be unused, the book must hold
     * fewer than {@code maxInventions} pages, and a player who is not a free inventor must have fewer than
     * {@code maxPerPlayer} pages of their own.
     */
    public static Room room(
            List<PageCover> covers,
            String name,
            UUID inventor,
            int maxInventions,
            int maxPerPlayer,
            boolean freeInventor) {
        if (byName(covers, name).isPresent()) {
            return Room.NAME_TAKEN;
        }
        if (covers.size() >= maxInventions) {
            return Room.BOOK_FULL;
        }
        long own = covers.stream()
                .filter(cover -> cover.inventorId().equals(inventor))
                .count();
        return !freeInventor && own >= maxPerPlayer ? Room.PLAYER_FULL : Room.OK;
    }
}
