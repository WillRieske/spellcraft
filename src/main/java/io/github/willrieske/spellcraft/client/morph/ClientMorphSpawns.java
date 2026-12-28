package io.github.willrieske.spellcraft.client.morph;

import io.github.willrieske.spellcraft.morph.MorphSpawnsPayload;
import io.github.willrieske.spellcraft.spell.rules.MorphDimensions;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import org.jspecify.annotations.Nullable;

/** Where each kind spawns, as the server sent it at login. Morph Part 5 spec §4. Client thread only. */
public final class ClientMorphSpawns {
    private static @Nullable Map<Identifier, List<EntityType<?>>> places;

    private ClientMorphSpawns() {}

    /** Keeps a payload's places. */
    static void replace(MorphSpawnsPayload payload) {
        places = payload.kinds();
    }

    /** Forgets them (leaving a world or server). */
    static void clear() {
        places = null;
    }

    /**
     * Whether the server has sent the places.
     *
     * @return false until it has
     */
    static boolean arrived() {
        return places != null;
    }

    /**
     * The dimensions a kind spawns in, in the order they are shown.
     *
     * @param kind the kind
     * @return the dimensions' ids
     */
    static List<String> dimensionsOf(EntityType<?> kind) {
        Map<Identifier, List<EntityType<?>>> known = places;
        if (known == null) {
            return List.of();
        }
        return MorphDimensions.ordered(known.entrySet().stream()
                .filter(place -> place.getValue().contains(kind))
                .map(place -> place.getKey().toString())
                .toList());
    }
}
