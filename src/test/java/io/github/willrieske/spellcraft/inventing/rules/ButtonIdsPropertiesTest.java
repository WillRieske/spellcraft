package io.github.willrieske.spellcraft.inventing.rules;

import static org.assertj.core.api.Assertions.assertThat;

import net.jqwik.api.ForAll;
import net.jqwik.api.Group;
import net.jqwik.api.Property;
import net.jqwik.api.constraints.IntRange;

/** Properties of {@link ButtonIds}. Inventing spec §10.1. */
class ButtonIdsPropertiesTest {
    /** Properties of {@link ButtonIds#decode(int)}. */
    // jqwik refuses static @Group classes ("@Group classes must not be static"), so ClassCanBeStatic cannot apply.
    @Group
    @SuppressWarnings("ClassCanBeStatic")
    class Decode {
        /**
         * For any action and any argument that fits in 16 bits, decode should undo encode.
         *
         * <p>Method under test: {@link ButtonIds#decode(int)}
         */
        @Property
        void undoesEncode(@ForAll ButtonIds.Action action, @ForAll @IntRange(min = 0, max = 0xFFFF) int argument) {
            assertThat(ButtonIds.decode(ButtonIds.encode(action, argument)))
                    .contains(new ButtonIds.Click(action, argument));
        }

        /**
         * For any whole number at all, decode should never throw.
         *
         * <p>Method under test: {@link ButtonIds#decode(int)}
         */
        @Property
        void neverThrows(@ForAll int id) {
            assertThat(ButtonIds.decode(id)).isNotNull();
        }
    }
}
