package io.github.willrieske.spellcraft.spell.rules;

import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/** The order dimensions are listed in, and a name for one that nobody translated. Pure. Morph Part 5 spec §4.3. */
public final class MorphDimensions {
    private static final List<String> FIRST =
            List.of("minecraft:overworld", "minecraft:the_nether", "minecraft:the_end");

    private MorphDimensions() {}

    /**
     * The Overworld, the Nether and the End first, then the others by id.
     *
     * @param ids the dimensions' ids
     * @return the ids in order
     */
    public static List<String> ordered(Collection<String> ids) {
        return ids.stream()
                .sorted(Comparator.comparingInt((String id) -> FIRST.contains(id) ? FIRST.indexOf(id) : FIRST.size())
                        .thenComparing(Comparator.naturalOrder()))
                .toList();
    }

    /**
     * An id's path in plain words: {@code mod:deep_dark} is "Deep Dark".
     *
     * @param id the dimension's id
     * @return the name
     */
    public static String plainName(String id) {
        return Arrays.stream(id.substring(id.indexOf(':') + 1).split("[_/.\\-]+", -1))
                .filter(word -> !word.isEmpty())
                .map(word -> word.substring(0, 1).toUpperCase(Locale.ROOT) + word.substring(1))
                .collect(Collectors.joining(" "));
    }
}
