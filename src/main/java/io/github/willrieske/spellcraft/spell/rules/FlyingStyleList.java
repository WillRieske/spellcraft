package io.github.willrieske.spellcraft.spell.rules;

import java.util.List;
import java.util.stream.Stream;

/** The list of kinds that fly where their rider looks, as the client config keeps it. Pure. Morph Movement spec §3.1. */
public final class FlyingStyleList {
    private FlyingStyleList() {}

    /**
     * The list with a kind switched.
     *
     * @param kinds the kinds that fly where their rider looks
     * @param id the kind to switch
     * @return the list without it if it was there, else with it at the end
     */
    public static List<String> toggled(List<? extends String> kinds, String id) {
        return kinds.contains(id)
                ? kinds.stream()
                        .filter(kind -> !kind.equals(id))
                        .<String>map(kind -> kind)
                        .toList()
                : Stream.<String>concat(kinds.stream(), Stream.of(id)).toList();
    }
}
