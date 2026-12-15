package io.github.willrieske.spellcraft.inventing;

import com.google.gson.JsonObject;
import io.github.willrieske.spellcraft.inventing.rules.PageCover;

/**
 * One page of the book as a store keeps it: its cover, and its body as the JSON it was read as. A store never looks
 * inside a body, so a body this world cannot understand is kept as it is.
 *
 * <p>The body is the live JSON object the store keeps and writes back. Callers must never change it. A page the
 * file holds may carry page-level members this build does not know (beside {@code body}); they ride along in
 * {@code extra} so an untouched page is written back whole.
 *
 * <p>Inventing spec §8.1.
 *
 * @param cover the plain-text part
 * @param body the rest of the description, as JSON
 * @param extra the page's members this build does not know, written back after the known ones; empty for a page
 *     this build made
 */
public record StoredPage(PageCover cover, JsonObject body, JsonObject extra) {
    /** A page with no unknown members. */
    public StoredPage(PageCover cover, JsonObject body) {
        this(cover, body, new JsonObject());
    }
}
