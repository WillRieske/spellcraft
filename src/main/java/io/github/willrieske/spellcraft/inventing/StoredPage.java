package io.github.willrieske.spellcraft.inventing;

import com.google.gson.JsonObject;
import io.github.willrieske.spellcraft.inventing.rules.PageCover;

/**
 * One page of the book as a store keeps it: its cover, and its body as the JSON it was read as. A store never looks
 * inside a body, so a body this world cannot understand is kept as it is.
 *
 * <p>Inventing spec §8.1.
 *
 * @param cover the plain-text part
 * @param body the rest of the description, as JSON
 */
public record StoredPage(PageCover cover, JsonObject body) {}
