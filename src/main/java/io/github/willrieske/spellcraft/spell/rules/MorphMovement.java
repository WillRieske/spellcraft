package io.github.willrieske.spellcraft.spell.rules;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The kinds with their own movement, and their speeds in blocks a second. All speeds are first guesses for the playtest.
 * Pure: kinds are registry ids. Morph Movement spec §5.1, §6.1, §7.
 *
 * @param type how it moves
 * @param air the flying speed, 0 for a kind that does not fly
 * @param water the swimming speed, 0 for a kind that does not swim
 * @param land the walking speed, or 0 to keep Minecraft's
 * @param flops whether it flops on land instead of walking
 */
public record MorphMovement(Type type, double air, double water, double land, boolean flops) {
    /** How a kind moves. */
    public enum Type {
        /** Walks, and takes off with a double-jump. */
        WALKER_FLYER,
        /** Is always in the air. */
        ALWAYS_FLYER,
        /** Swims, and flops or walks on land. */
        SWIMMER
    }

    private static final Map<String, MorphMovement> KINDS = Map.ofEntries(
            Map.entry("minecraft:ender_dragon", hovers(14.0)),
            Map.entry("minecraft:phantom", hovers(14.0)),
            Map.entry("minecraft:vex", hovers(10.0)),
            Map.entry("spellcraft:bound_vex", hovers(10.0)),
            Map.entry("minecraft:bat", hovers(8.0)),
            Map.entry("minecraft:allay", hovers(8.0)),
            Map.entry("minecraft:ghast", hovers(5.0)),
            Map.entry("minecraft:happy_ghast", hovers(5.0)),
            Map.entry("minecraft:wither", takesOff(10.0)),
            Map.entry("minecraft:bee", takesOff(8.0)),
            Map.entry("minecraft:parrot", takesOff(8.0)),
            Map.entry("minecraft:blaze", takesOff(5.0)),
            Map.entry("minecraft:dolphin", flops(11.0)),
            Map.entry("minecraft:guardian", flops(7.0)),
            Map.entry("minecraft:salmon", flops(6.0)),
            Map.entry("minecraft:cod", flops(5.0)),
            Map.entry("minecraft:tropical_fish", flops(5.0)),
            Map.entry("minecraft:squid", flops(5.0)),
            Map.entry("minecraft:glow_squid", flops(5.0)),
            Map.entry("minecraft:elder_guardian", flops(4.0)),
            Map.entry("minecraft:tadpole", flops(4.0)),
            Map.entry("minecraft:pufferfish", flops(3.0)),
            Map.entry("minecraft:nautilus", swims(8.0, 1.0)),
            Map.entry("minecraft:zombie_nautilus", swims(8.0, 1.0)),
            Map.entry("minecraft:axolotl", swims(5.0, 2.0)),
            Map.entry("minecraft:frog", swims(5.0, 3.0)),
            Map.entry("minecraft:turtle", swims(5.0, 0.0)),
            Map.entry("minecraft:drowned", swims(5.0, 0.0)));

    /** The kinds with Minecraft's jump strength bar. A llama has none. */
    private static final Set<String> JUMP_BAR = Set.of(
            "minecraft:horse",
            "minecraft:donkey",
            "minecraft:mule",
            "minecraft:skeleton_horse",
            "minecraft:zombie_horse",
            "minecraft:camel",
            "minecraft:camel_husk",
            "minecraft:nautilus",
            "minecraft:zombie_nautilus");

    private static MorphMovement hovers(double air) {
        return new MorphMovement(Type.ALWAYS_FLYER, air, 0.0, 0.0, false);
    }

    private static MorphMovement takesOff(double air) {
        return new MorphMovement(Type.WALKER_FLYER, air, 0.0, 0.0, false);
    }

    private static MorphMovement flops(double water) {
        return new MorphMovement(Type.SWIMMER, 0.0, water, 0.0, true);
    }

    private static MorphMovement swims(double water, double land) {
        return new MorphMovement(Type.SWIMMER, 0.0, water, land, false);
    }

    /**
     * The movement of a kind.
     *
     * @param id its registry id, such as {@code minecraft:bat}
     * @return its movement, or empty for a kind that only walks
     */
    public static Optional<MorphMovement> of(String id) {
        return Optional.ofNullable(KINDS.get(id));
    }

    /**
     * The kinds in the table.
     *
     * @return their registry ids
     */
    public static Set<String> ids() {
        return KINDS.keySet();
    }

    /**
     * Whether a kind has Minecraft's jump strength bar.
     *
     * @param id its registry id
     * @return whether it has one
     */
    public static boolean hasJumpBar(String id) {
        return JUMP_BAR.contains(id);
    }

    /**
     * Whether this kind flies.
     *
     * @return whether it can be in the air by itself
     */
    public boolean flies() {
        return type != Type.SWIMMER;
    }
}
