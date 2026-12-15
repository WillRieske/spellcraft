package io.github.willrieske.spellcraft.inventing;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.willrieske.spellcraft.inventing.rules.InventionNumber;
import io.github.willrieske.spellcraft.inventing.rules.Kind;
import io.github.willrieske.spellcraft.inventing.rules.Prices;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.Identifier;

/**
 * What an invention is, without who made it or what it is called: the part of a description that is also the body of
 * its page in the book. Everything is a plain id or a number.
 *
 * <p>Inventing spec §4.1, §8.1.
 *
 * <p>Format policy: the codec reads the current field shapes and never fails on an unknown id (an item or potion id is
 * only a name, never looked up). A later format may add optional fields, but must not change the shape of an
 * existing field: a body that fails to decode is dropped from the stack on load.
 *
 * @param format the format version this was written in
 * @param kind the kind's id
 * @param shape the part that decides the look
 * @param power the part that decides how it acts
 * @param steps how many steps each number was raised, by the number's id
 * @param values the value each number came to when the invention was made, by the number's id
 * @param startDurability the durability the power part gave when the invention was made
 * @param durability the invention's uses, or {@link Prices#UNLIMITED}
 * @param enchantments each enchantment's level, by its id; empty until step 1b
 */
public record Body(
        int format,
        String kind,
        Part shape,
        Part power,
        Map<String, Integer> steps,
        Map<String, Double> values,
        int startDurability,
        int durability,
        Map<Identifier, Integer> enchantments) {
    /** The format this build writes and the newest it reads. */
    public static final int FORMAT = 1;

    /** Reads and writes a body as the fields of its parent (a description or a page). */
    public static final MapCodec<Body> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                    Codec.INT.fieldOf("format").forGetter(Body::format),
                    Codec.STRING.fieldOf("kind").forGetter(Body::kind),
                    Part.CODEC.fieldOf("shape").forGetter(Body::shape),
                    Part.CODEC.fieldOf("power").forGetter(Body::power),
                    Codec.unboundedMap(Codec.STRING, Codec.INT).fieldOf("steps").forGetter(Body::steps),
                    Codec.unboundedMap(Codec.STRING, Codec.DOUBLE)
                            .fieldOf("values")
                            .forGetter(Body::values),
                    Codec.INT.fieldOf("start_durability").forGetter(Body::startDurability),
                    Codec.INT.fieldOf("durability").forGetter(Body::durability),
                    Codec.unboundedMap(Identifier.CODEC, Codec.INT)
                            .optionalFieldOf("enchantments", Map.of())
                            .forGetter(Body::enchantments))
            .apply(i, Body::new));

    /** Reads and writes a body as an object of its own (a page's body). */
    public static final Codec<Body> CODEC = MAP_CODEC.codec();

    /**
     * The kind this body names.
     *
     * @return the kind, or nothing when this build does not know it
     */
    public Optional<Kind> kindOf() {
        return Kind.byId(kind);
    }

    /**
     * The value a number came to.
     *
     * @param number the number
     * @return its recorded value, or 0 when none was recorded
     */
    public double value(InventionNumber number) {
        return values.getOrDefault(number.id(), 0.0);
    }

    /**
     * Whether the invention never wears out.
     *
     * @return true when the durability is {@link Prices#UNLIMITED}
     */
    public boolean unlimited() {
        return durability == Prices.UNLIMITED;
    }

    /**
     * Whether {@code other} is the same invention: the same kind, parts, steps, durability and enchantments. The
     * recorded values are left out, because a rebalanced part must not make a player's own invention a stranger.
     *
     * @param other the body to compare with
     * @return true when they are the same invention
     */
    public boolean sameInvention(Body other) {
        return kind.equals(other.kind)
                && shape.equals(other.shape)
                && power.equals(other.power)
                && steps.equals(other.steps)
                && durability == other.durability
                && enchantments.equals(other.enchantments);
    }
}
