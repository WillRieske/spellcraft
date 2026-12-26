package io.github.willrieske.spellcraft.spell.rules;

import static org.assertj.core.api.Assertions.assertThat;

import net.jqwik.api.ForAll;
import net.jqwik.api.Property;

/** Invariants of a hint. Morph Part 5 spec §3.3. */
class MorphHintsPropertiesTest {
    /**
     * For any text, should the hint have as many code points, change only letters, keep the first letter, hide half of
     * the letters rounded down, and be the same a second time.
     *
     * <p>Method under test: {@link MorphHints#hint}
     */
    @Property
    void aHintHidesHalfTheLettersAndNothingElse(@ForAll String kind, @ForAll String text) {
        // Arrange
        int[] before = text.codePoints().toArray();

        // Act
        int[] after = MorphHints.hint(kind, "type", text).codePoints().toArray();

        // Assert
        assertThat(after).hasSameSizeAs(before);
        int letters = 0;
        int hidden = 0;
        for (int i = 0; i < before.length; i++) {
            if (Character.isLetter(before[i])) {
                letters++;
                if (after[i] != before[i]) {
                    assertThat(after[i]).isEqualTo('?');
                    assertThat(letters).as("the first letter stays").isGreaterThan(1);
                    hidden++;
                }
            } else {
                assertThat(after[i]).isEqualTo(before[i]);
            }
        }
        assertThat(hidden).isEqualTo(letters / 2);
        assertThat(MorphHints.hint(kind, "type", text).codePoints().toArray()).isEqualTo(after);
    }
}
