package io.github.willrieske.spellcraft.inventing;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import io.github.willrieske.spellcraft.inventing.rules.InventionNumber;
import io.github.willrieske.spellcraft.inventing.rules.Kind;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** Unit tests for {@link Description} and {@link Body}: what is stored, and that unknown ids never fail to load. */
class DescriptionTest {
    /**
     * Builds a melee body with the given shape item, damage steps and durability.
     *
     * @param shape the shape item's id
     * @param damageSteps the steps the damage was raised
     * @param durability the invention's durability
     * @return the body
     */
    private static Body body(String shape, int damageSteps, int durability) {
        return new Body(
                Body.FORMAT,
                Kind.MELEE.id(),
                new Part(Identifier.parse(shape), Optional.empty()),
                new Part(Identifier.parse("minecraft:netherite_sword"), Optional.empty()),
                Map.of(InventionNumber.DAMAGE.id(), damageSteps),
                Map.of(InventionNumber.DAMAGE.id(), 10.0, InventionNumber.ATTACK_SPEED.id(), 1.6),
                2031,
                durability,
                Map.of());
    }

    /**
     * Wraps a body in a description with fixed names and ids.
     *
     * @param body the body
     * @return the description
     */
    private static Description described(Body body) {
        return new Description(body, "Sunblade", "Liam", new UUID(0, 1), new UUID(0, 2));
    }

    /** Tests for the codecs. */
    @Nested
    class Codec {
        /**
         * When a description is written to JSON and read back, it should be equal to the one written.
         *
         * <p>Method under test: {@link Description#CODEC}
         */
        @Test
        void readsBackWhatItWrote() {
            // Arrange
            Description description = described(body("minecraft:stick", 1, 2031));

            // Act
            JsonElement json =
                    Description.CODEC.encodeStart(JsonOps.INSTANCE, description).getOrThrow();
            Description back = Description.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();

            // Assert
            assertThat(back).isEqualTo(description);
            assertThat(json.getAsJsonObject().has("format")).isTrue();
        }

        /**
         * When a stored body has no enchantments field, the codec should read it with no enchantments, so a page
         * written by step 1a can be read by step 1b.
         *
         * <p>Method under test: {@link Body#CODEC}
         */
        @Test
        void readsABodyWithoutEnchantments() {
            // Arrange
            JsonElement json = Body.CODEC
                    .encodeStart(JsonOps.INSTANCE, body("minecraft:stick", 1, 2031))
                    .getOrThrow();
            json.getAsJsonObject().remove("enchantments");

            // Act
            Body back = Body.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();

            // Assert
            assertThat(back.enchantments()).isEmpty();
        }

        /**
         * When a description names an item and a kind that do not exist, the codec should still read it whole, so
         * vanilla never drops it from a stack.
         *
         * <p>Method under test: {@link Description#CODEC}
         */
        @Test
        void acceptsIdsNobodyKnows() {
            // Arrange
            Body unknown = new Body(
                    7,
                    "hat",
                    new Part(Identifier.parse("gone:thing"), Optional.of(Identifier.parse("gone:brew"))),
                    new Part(Identifier.parse("gone:other"), Optional.empty()),
                    Map.of("sparkle", 3),
                    Map.of("sparkle", 9.5),
                    16,
                    -1,
                    Map.of(Identifier.parse("gone:shiny"), 255));
            JsonElement json = Description.CODEC
                    .encodeStart(JsonOps.INSTANCE, described(unknown))
                    .getOrThrow();

            // Act
            Description back = Description.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();

            // Assert
            assertThat(back.body()).isEqualTo(unknown);
            assertThat(back.body().kindOf()).isEmpty();
        }
    }

    /** Tests for {@link Body#sameInvention(Body)}. */
    @Nested
    class SameInvention {
        /**
         * When two bodies have the same kind, parts, steps, durability and enchantments, sameInvention should be
         * true whatever values they recorded.
         *
         * <p>Method under test: {@link Body#sameInvention(Body)}
         */
        @Test
        void ignoresTheRecordedValues() {
            // Arrange
            Body first = body("minecraft:stick", 1, 2031);
            Body rebalanced = new Body(
                    Body.FORMAT,
                    first.kind(),
                    first.shape(),
                    first.power(),
                    first.steps(),
                    Map.of(InventionNumber.DAMAGE.id(), 12.5),
                    1561,
                    first.durability(),
                    first.enchantments());

            // Act & Assert
            assertThat(first.sameInvention(rebalanced)).isTrue();
        }

        /**
         * When one of kind, shape, power, steps, durability or enchantments differs, sameInvention should be false.
         *
         * <p>Method under test: {@link Body#sameInvention(Body)}
         *
         * @param changed a body that differs from the first in one field
         */
        @ParameterizedTest
        @MethodSource("bodiesWithOneFieldChanged")
        void seesEachFieldThePlayerChose(Body changed) {
            assertThat(body("minecraft:stick", 1, 2031).sameInvention(changed)).isFalse();
        }

        /**
         * Builds bodies that each differ from the first one in exactly one field.
         *
         * @return the changed bodies
         */
        static Stream<Body> bodiesWithOneFieldChanged() {
            Body first = body("minecraft:stick", 1, 2031);
            Part sword = new Part(Identifier.parse("minecraft:diamond_sword"), Optional.empty());
            return Stream.of(
                    new Body(
                            Body.FORMAT,
                            Kind.TOOL.id(),
                            first.shape(),
                            first.power(),
                            first.steps(),
                            first.values(),
                            first.startDurability(),
                            first.durability(),
                            first.enchantments()),
                    body("minecraft:bone", 1, 2031),
                    new Body(
                            Body.FORMAT,
                            first.kind(),
                            first.shape(),
                            sword,
                            first.steps(),
                            first.values(),
                            first.startDurability(),
                            first.durability(),
                            first.enchantments()),
                    body("minecraft:stick", 2, 2031),
                    body("minecraft:stick", 1, 2032),
                    new Body(
                            Body.FORMAT,
                            first.kind(),
                            first.shape(),
                            first.power(),
                            first.steps(),
                            first.values(),
                            first.startDurability(),
                            first.durability(),
                            Map.of(Identifier.parse("minecraft:sharpness"), 1)));
        }
    }
}
