package io.github.willrieske.spellcraft.client.morph;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.willrieske.spellcraft.spell.rules.MorphRank;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Tests for {@link RankItems}. Morph spec §5.3. */
class RankItemsTest {
    /**
     * When a rank is shown, should its item be leather, gold, emerald, diamond or netherite, lowest first.
     *
     * <p>Method under test: {@link RankItems#itemIdOf}
     *
     * <p>Morph spec §5.3.
     */
    @Test
    void eachRankHasItsItem() {
        // Arrange & Act
        List<String> items =
                Arrays.stream(MorphRank.values()).map(RankItems::itemIdOf).toList();

        // Assert
        assertThat(items).containsExactly("leather", "gold_ingot", "emerald", "diamond", "netherite_ingot");
    }
}
