package io.github.willrieske.spellcraft.spell.rules;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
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
    /** The test's own statement of the grid's order. */
    private static final Comparator<MorphGrid.Kind> ORACLE = Comparator.comparing(
                    (MorphGrid.Kind kind) -> kind.name().toLowerCase(Locale.ROOT))
            .thenComparing(MorphGrid.Kind::name)
            .thenComparing(MorphGrid.Kind::id);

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
     * For any kinds and any non-blank query, should the squares be exactly the owned kinds whose name holds the query, in
     * the stated order (none missing, none extra).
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

        List<MorphGrid.Kind> expected = new ArrayList<>(kinds.stream()
                .filter(kind ->
                        kind.owned() && kind.name().toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT)))
                .toList());
        expected.sort(ORACLE);

        // Assert
        assertThat(found).containsExactlyElementsOf(expected);
    }

    /**
     * For any kinds, should the squares be sorted by name ignoring case, then name, then id, with none dropped for a
     * blank query.
     *
     * <p>Method under test: {@link MorphGrid#squares}
     */
    @Property
    void squaresAreSortedByTheStatedOrder(
            @ForAll @Size(max = 30) List<@AlphaChars @StringLength(min = 1, max = 6) String> names) {
        // Arrange
        List<MorphGrid.Kind> kinds = new ArrayList<>();
        for (int i = 0; i < names.size(); i++) {
            kinds.add(new MorphGrid.Kind("mod:k" + i, names.get(i), i % 2 == 0));
        }

        // Act
        List<MorphGrid.Kind> found = MorphGrid.squares(kinds, "");

        // Assert
        assertThat(found).hasSize(kinds.size());
        for (int i = 1; i < found.size(); i++) {
            assertThat(ORACLE.compare(found.get(i - 1), found.get(i))).isLessThanOrEqualTo(0);
        }
    }

    /**
     * For any cell, first row and count, should the index found be -1 or a square that exists (0 to count) at that
     * cell's place in the grid.
     *
     * <p>Method under test: {@link MorphGrid#squareIndex}
     */
    @Property
    void squareIndexIsNoneOrARealSquareAtThatCell(
            @ForAll @IntRange(min = -2, max = 12) int column,
            @ForAll @IntRange(min = -2, max = 8) int row,
            @ForAll @IntRange(min = 0, max = 40) int firstRow,
            @ForAll @IntRange(min = 0, max = 400) int count) {
        // Act
        int index = MorphGrid.squareIndex(column, row, firstRow, count);

        // Assert
        if (index >= 0) {
            assertThat(index).isLessThanOrEqualTo(count);
            assertThat(index).isEqualTo((firstRow + row) * MorphGrid.COLUMNS + column);
        }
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
