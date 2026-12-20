package io.github.willrieske.spellcraft.client.morph;

import io.github.willrieske.spellcraft.morph.MorphEntry;
import io.github.willrieske.spellcraft.morph.MorphLibraryPayload;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;

/**
 * The local player's library as the server last sent it. Read by the grid and the click prediction; it decides
 * nothing (Morph spec §15). Client thread only.
 */
public final class ClientMorphLibrary {
    private static Map<EntityType<?>, MorphEntry> entries = Map.of();
    private static int version;

    private ClientMorphLibrary() {}

    /** Replaces the copy with a payload's entries; an entry of a kind this client does not know is skipped. */
    static void replace(MorphLibraryPayload payload) {
        Map<EntityType<?>, MorphEntry> next = new LinkedHashMap<>();
        for (MorphLibraryPayload.Entry entry : payload.entries()) {
            BuiltInRegistries.ENTITY_TYPE
                    .getOptional(entry.kind())
                    .ifPresent(kind -> next.put(kind, new MorphEntry(kind, entry.appearance(), entry.owner())));
        }
        entries = Collections.unmodifiableMap(next);
        version++;
    }

    /** Forgets the copy (leaving a world or server). */
    static void clear() {
        entries = Map.of();
        version++;
    }

    /**
     * Whether the local player has {@code kind}.
     *
     * @param kind the kind
     * @return whether the library holds it
     */
    public static boolean has(EntityType<?> kind) {
        return entries.containsKey(kind);
    }

    /**
     * The local player's entry of {@code kind}.
     *
     * @param kind the kind
     * @return the entry, or empty
     */
    public static Optional<MorphEntry> get(EntityType<?> kind) {
        return Optional.ofNullable(entries.get(kind));
    }

    /**
     * Every entry, in the order collected.
     *
     * @return the entries
     */
    public static Collection<MorphEntry> entries() {
        return entries.values();
    }

    /**
     * A number that changes with each new copy, so a screen knows when to rebuild.
     *
     * @return the version
     */
    public static int version() {
        return version;
    }
}
