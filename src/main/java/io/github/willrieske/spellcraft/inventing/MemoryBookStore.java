package io.github.willrieske.spellcraft.inventing;

import io.github.willrieske.spellcraft.inventing.rules.BookRules;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** A book kept in memory: the store of every GameTest server and of any test that wants a book to itself. */
public final class MemoryBookStore implements BookStore {
    /** The pages, in the order of the book. */
    private final List<StoredPage> pages = new ArrayList<>();

    /** Gives a copy of the pages. */
    @Override
    public synchronized Snapshot read() {
        return new Snapshot(List.copyOf(pages), Outcome.DONE);
    }

    /** Adds the page at the end if the room rules allow it. */
    @Override
    public synchronized Outcome add(StoredPage page, int maxInventions, int maxPerPlayer, boolean freeInventor) {
        Outcome outcome = Outcome.of(BookRules.room(
                pages.stream().map(StoredPage::cover).toList(),
                page.cover().name(),
                page.cover().inventorId(),
                maxInventions,
                maxPerPlayer,
                freeInventor));
        if (outcome == Outcome.DONE) {
            pages.add(page);
        }
        return outcome;
    }

    /** Removes the pages with these ids. */
    @Override
    public synchronized Outcome remove(Set<UUID> ids) {
        pages.removeIf(page -> ids.contains(page.cover().id()));
        return Outcome.DONE;
    }
}
