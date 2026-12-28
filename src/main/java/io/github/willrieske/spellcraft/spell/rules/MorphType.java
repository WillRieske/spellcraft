package io.github.willrieske.spellcraft.spell.rules;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/** Whether a kind is a friend or an enemy, and the rules that say so. Pure. Morph Part 5 spec §3.2. */
public enum MorphType {
    FRIENDLY,
    NEUTRAL,
    HOSTILE,
    BOSS;

    /**
     * What the class of a kind's mob says.
     *
     * @param neutral whether it is one of Minecraft's neutral mobs
     * @param enemy whether it is one of Minecraft's enemies
     */
    public record Body(boolean neutral, boolean enemy) {}

    /**
     * The name of this type in the facts file and in translation keys.
     *
     * @return the id, in lower case
     */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * The type with an id.
     *
     * @param id the id
     * @return the type, or empty
     */
    public static Optional<MorphType> byId(String id) {
        return Arrays.stream(values()).filter(type -> type.id().equals(id)).findFirst();
    }

    /**
     * The type of a kind; the first rule that fits decides.
     *
     * @param byHand the type set by hand, or empty
     * @param boss whether the kind is tagged as a boss
     * @param body what its mob's class says, or empty when no mob can be built (a monster on Peaceful)
     * @param monsterCategory whether its spawn category is monster, used only without a body
     * @return the type
     */
    public static MorphType of(Optional<MorphType> byHand, boolean boss, Optional<Body> body, boolean monsterCategory) {
        if (byHand.isPresent()) {
            return byHand.get();
        }
        if (boss) {
            return BOSS;
        }
        if (body.isEmpty()) {
            return monsterCategory ? HOSTILE : FRIENDLY;
        }
        if (body.get().neutral()) {
            return NEUTRAL;
        }
        return body.get().enemy() ? HOSTILE : FRIENDLY;
    }
}
