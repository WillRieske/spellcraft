package io.github.willrieske.spellcraft.spell.rules;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Morph Movement spec §5.1, §6.1, §7. */
class MorphMovementTest {
    /** Tests for {@link MorphMovement#of}. */
    @Nested
    class Of {
        /**
         * When a kind of each type is looked up, should have its type and its speeds.
         *
         * <p>Method under test: {@link MorphMovement#of}
         */
        @Test
        void findsAKindOfEachType() {
            // Arrange & Act & Assert
            assertThat(MorphMovement.of("minecraft:bee"))
                    .contains(new MorphMovement(MorphMovement.Type.WALKER_FLYER, 8.0, 0.0, 0.0, false));
            assertThat(MorphMovement.of("spellcraft:bound_vex"))
                    .contains(new MorphMovement(MorphMovement.Type.ALWAYS_FLYER, 10.0, 0.0, 0.0, false));
            assertThat(MorphMovement.of("minecraft:dolphin"))
                    .contains(new MorphMovement(MorphMovement.Type.SWIMMER, 0.0, 11.0, 0.0, true));
            assertThat(MorphMovement.of("minecraft:frog"))
                    .contains(new MorphMovement(MorphMovement.Type.SWIMMER, 0.0, 5.0, 3.0, false));
        }

        /**
         * When a kind that only walks is looked up, should be absent.
         *
         * <p>Method under test: {@link MorphMovement#of}
         */
        @Test
        void aWolfIsNotInTheTable() {
            assertThat(MorphMovement.of("minecraft:wolf")).isEmpty();
        }
    }

    /** Tests for {@link MorphMovement#ids}. */
    @Nested
    class Ids {
        /**
         * When every kind of the table is read, should have a speed for what it does and none for what it does not.
         *
         * <p>Method under test: {@link MorphMovement#ids}
         */
        @Test
        void everyRowFitsItsType() {
            // Arrange & Act & Assert
            assertThat(MorphMovement.ids()).hasSize(28).allSatisfy(id -> {
                MorphMovement kind = MorphMovement.of(id).orElseThrow();
                boolean swims = kind.type() == MorphMovement.Type.SWIMMER;
                assertThat(kind.water() > 0.0).isEqualTo(swims);
                assertThat(kind.air() > 0.0).isEqualTo(!swims);
                assertThat(kind.flops() && !swims).isFalse();
                assertThat(kind.flies()).isEqualTo(!swims);
            });
        }
    }

    /** Tests for {@link MorphMovement#hasJumpBar}. */
    @Nested
    class HasJumpBar {
        /**
         * When the kinds of spec section 6.1 are asked, should all have the jump bar; the llamas should not.
         *
         * <p>Method under test: {@link MorphMovement#hasJumpBar}
         */
        @Test
        void theJumpBarKinds() {
            // Arrange
            List<String> withBar = List.of(
                    "minecraft:horse",
                    "minecraft:donkey",
                    "minecraft:mule",
                    "minecraft:skeleton_horse",
                    "minecraft:zombie_horse",
                    "minecraft:camel",
                    "minecraft:camel_husk",
                    "minecraft:nautilus",
                    "minecraft:zombie_nautilus");

            // Act & Assert
            assertThat(withBar)
                    .hasSize(9)
                    .allSatisfy(id ->
                            assertThat(MorphMovement.hasJumpBar(id)).as(id).isTrue());
            assertThat(MorphMovement.hasJumpBar("minecraft:llama")).isFalse();
            assertThat(MorphMovement.hasJumpBar("minecraft:trader_llama")).isFalse();
        }
    }
}
