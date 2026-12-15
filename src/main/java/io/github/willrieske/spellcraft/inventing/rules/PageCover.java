package io.github.willrieske.spellcraft.inventing.rules;

import java.util.UUID;

/**
 * The plain-text part of a page of the book of inventions. It can always be read, even when the rest of the page
 * names something this world lacks.
 *
 * <p>Inventing spec §8.1.
 *
 * @param id what the mod means by "this page"; it never changes and is never used again
 * @param name the invention's name, as typed
 * @param inventorName the inventor's name when it was invented
 * @param inventorId the inventor's UUID
 */
public record PageCover(UUID id, String name, String inventorName, UUID inventorId) {}
