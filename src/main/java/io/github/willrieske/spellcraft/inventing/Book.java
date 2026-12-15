package io.github.willrieske.spellcraft.inventing;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import io.github.willrieske.spellcraft.inventing.rules.BookRules;
import io.github.willrieske.spellcraft.inventing.rules.PageCover;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The book of inventions as the rest of the mod uses it: pages by name, descriptions in and out. The store beneath
 * decides where the pages are kept.
 *
 * <p>Each method reads the store once per call. A caller that needs two answers from the same book takes
 * {@link #snapshot()} once and uses the static {@link #covers(BookStore.Snapshot)} and
 * {@link #byName(BookStore.Snapshot, String)}.
 *
 * <p>Inventing spec §8.1, §8.2.
 */
public final class Book {
    /** Where the pages are kept. */
    private final BookStore store;

    /** A book kept in {@code store}. */
    public Book(BookStore store) {
        this.store = store;
    }

    /** The store beneath this book. */
    public BookStore store() {
        return store;
    }

    /** The book as it is now. */
    public BookStore.Snapshot snapshot() {
        return store.read();
    }

    /** Every page's cover, in the order of the book. */
    public List<PageCover> covers() {
        return covers(snapshot());
    }

    /** Every page's cover in {@code snapshot}, in the order of the book. */
    public static List<PageCover> covers(BookStore.Snapshot snapshot) {
        return snapshot.pages().stream().map(StoredPage::cover).toList();
    }

    /** The page whose name is the same as {@code name} by the name rule, if any. */
    public Optional<StoredPage> byName(String name) {
        return byName(snapshot(), name);
    }

    /** The page of {@code snapshot} whose name is the same as {@code name} by the name rule, if any. */
    public static Optional<StoredPage> byName(BookStore.Snapshot snapshot, String name) {
        return BookRules.byName(covers(snapshot), name)
                .flatMap(cover -> snapshot.pages().stream()
                        .filter(page -> page.cover().id().equals(cover.id()))
                        .findFirst());
    }

    /** The description on a page, or nothing when its body is not one this build can decode. */
    public Optional<Description> description(StoredPage page) {
        PageCover cover = page.cover();
        return Body.CODEC
                .parse(JsonOps.INSTANCE, page.body())
                .result()
                .map(body -> new Description(body, cover.name(), cover.inventorName(), cover.inventorId(), cover.id()));
    }

    /** Adds the page of {@code description}; see {@link BookStore#add}. */
    public BookStore.Outcome add(Description description, int maxInventions, int maxPerPlayer, boolean freeInventor) {
        JsonObject body = Body.CODEC
                .encodeStart(JsonOps.INSTANCE, description.body())
                .getOrThrow()
                .getAsJsonObject();
        return store.add(new StoredPage(description.cover(), body), maxInventions, maxPerPlayer, freeInventor);
    }

    /** Removes the page named {@code name}. With no such page, nothing changes and the outcome is still DONE. */
    public BookStore.Outcome remove(String name) {
        return byName(name).map(page -> store.remove(Set.of(page.cover().id()))).orElse(BookStore.Outcome.DONE);
    }
}
