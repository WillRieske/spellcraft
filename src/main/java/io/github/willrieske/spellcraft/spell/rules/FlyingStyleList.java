package io.github.willrieske.spellcraft.spell.rules;

import java.util.List;
import java.util.stream.Stream;

/** The list of kinds that fly where their rider looks, as the client config keeps it. Pure. Morph Movement spec §3.1. */
public final class FlyingStyleList {
    private FlyingStyleList() {}

    /**
     * Whether some key presses switch the style. Presses queued in one tick count together: an odd number switches the
     * style once, an even number leaves it as it was.
     *
     * @param presses how many presses the tick held
     * @return whether the style switches
     */
    public static boolean switches(int presses) {
        return presses % 2 != 0;
    }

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
