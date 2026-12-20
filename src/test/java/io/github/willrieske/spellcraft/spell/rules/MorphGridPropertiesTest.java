package io.github.willrieske.spellcraft.spell.rules;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.constraints.AlphaChars;
import net.jqwik.api.constraints.FloatRange;
import net.jqwik.api.constraints.IntRange;
import net.jqwik.api.constraints.Size;
import net.jqwik.api.constraints.StringLength;

/** Invariants of the grid's order, search and scroll. Morph spec §4.3, §4.8. */
class MorphGridPropertiesTest {
    /**
     * For any kinds given in any order, should the squares come out the same, and a blank query should keep every
     * kind once.
     *
     * <p>Method under test: {@link MorphGrid#squares}
     */
    @Property
    void orderIsTotalAndBlankKeepsAll(
            @ForAll @Size(max = 30) List<@AlphaChars @StringLength(min = 1, max = 6) String> names) {
        // Arrange
        List<MorphGrid.Kind> kinds = new ArrayList<>();
        for (int i = 0; i < names.size(); i++) {
            kinds.add(new MorphGrid.Kind("mod:k" + i, names.get(i), i % 2 == 0));
        }
        List<MorphGrid.Kind> reversed = new ArrayList<>(kinds);
        Collections.reverse(reversed);

        // Act
        List<MorphGrid.Kind> a = MorphGrid.squares(kinds, "");
        List<MorphGrid.Kind> b = MorphGrid.squares(reversed, "");

        // Assert
        assertThat(a).isEqualTo(b).containsExactlyInAnyOrderElementsOf(kinds);
    }

    /**
     * For any kinds and any non-blank query, should every square left be owned and hold the query.
     *
     * <p>Method under test: {@link MorphGrid#squares}
     */
    @Property
    void searchKeepsOnlyOwnedMatches(
            @ForAll @Size(max = 30) List<@AlphaChars @StringLength(min = 1, max = 6) String> names,
            @ForAll @AlphaChars @StringLength(min = 1, max = 2) String query) {
        // Arrange
        List<MorphGrid.Kind> kinds = new ArrayList<>();
        for (int i = 0; i < names.size(); i++) {
            kinds.add(new MorphGrid.Kind("mod:k" + i, names.get(i), i % 3 != 0));
        }

        // Act
        List<MorphGrid.Kind> found = MorphGrid.squares(kinds, query);

        // Assert
        assertThat(found)
                .allSatisfy(kind -> assertThat(kind.owned()).isTrue())
                .allSatisfy(kind ->
                        assertThat(kind.name().toLowerCase(Locale.ROOT)).contains(query.toLowerCase(Locale.ROOT)));
    }

    /**
     * For any scroll position and any row count, should the first row shown never pass the last full page.
     *
     * <p>Method under test: {@link MorphGrid#firstRow}
     */
    @Property
    void firstRowNeverPassesTheLastPage(
            @ForAll @FloatRange(min = -2.0F, max = 3.0F) float scroll, @ForAll @IntRange(min = 1, max = 200) int rows) {
        // Act
        int first = MorphGrid.firstRow(scroll, rows);

        // Assert
        assertThat(first).isBetween(0, Math.max(0, rows - MorphGrid.VISIBLE_ROWS));
    }
}
