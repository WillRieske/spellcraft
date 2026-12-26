package io.github.willrieske.spellcraft.spell.rules;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Morph Part 5 spec §3.1. */
class MorphRankTest {
    /** Tests for {@link MorphRank#of}. */
    @Nested
    class Of {
        /**
         * When a kind has no rank by hand, should its health plus four times its attack pick the rank, each limit
         * belonging to the rank above it.
         *
         * <p>Method under test: {@link MorphRank#of}
         *
         * <p>Morph spec §5.4.
         */
        @ParameterizedTest
        @CsvSource({
            "19, 0, BASIC",
            "20, 0, NONBASIC",
            "39, 0, NONBASIC",
            "40, 0, GOOD",
            "79, 0, GOOD",
            "80, 0, GREAT",
            "199, 0, GREAT",
            "200, 0, CRAZY",
            "20, 3, NONBASIC",
            "20, 4, NONBASIC",
            "20, 5, GOOD"
        })
        void theScorePicksTheRank(double health, double attack, MorphRank expected) {
            // Arrange & Act
            MorphRank rank = MorphRank.of(Optional.empty(), health, attack, MorphRank.DEFAULT_LIMITS);

            // Assert
            assertThat(rank).isEqualTo(expected);
        }

        /**
         * When a rank is set by hand, should it win over the score.
         *
         * <p>Method under test: {@link MorphRank#of}
         *
         * <p>Morph spec §5.4.
         */
        @Test
        void aRankByHandWins() {
            // Arrange & Act
            MorphRank rank = MorphRank.of(Optional.of(MorphRank.GOOD), 10, 0, MorphRank.DEFAULT_LIMITS);

            // Assert
            assertThat(rank).isEqualTo(MorphRank.GOOD);
        }

        /**
         * When other limits are given, should the rank use them and not the defaults.
         *
         * <p>Method under test: {@link MorphRank#of}
         *
         * <p>Morph Part 5 spec §3.1.
         */
        @Test
        void theGivenLimitsDecide() {
            // Arrange & Act
            MorphRank rank = MorphRank.of(Optional.empty(), 10, 0, List.of(5, 6, 7, 8));

            // Assert
            assertThat(rank).isEqualTo(MorphRank.CRAZY);
        }
    }

    /** Tests for {@link MorphRank#rising}. */
    @Nested
    class Rising {
        /**
         * When limits are not four rising numbers, should they be refused.
         *
         * <p>Method under test: {@link MorphRank#rising}
         *
         * <p>Morph Part 5 spec §3.1.
         */
        @Test
        void onlyFourRisingNumbersPass() {
            // Arrange, Act & Assert
            assertThat(MorphRank.rising(List.of(20, 40, 80, 200))).isTrue();
            assertThat(MorphRank.rising(List.of(20, 40, 80))).isFalse();
            assertThat(MorphRank.rising(List.of(20, 40, 40, 200))).isFalse();
            assertThat(MorphRank.rising(List.of(20, 80, 40, 200))).isFalse();
            assertThat(MorphRank.rising(List.of(1, 20, 40, 80, 200))).isFalse();
        }
    }

    /** Tests for {@link MorphRank#byId}. */
    @Nested
    class ById {
        /**
         * When an id is a rank's, should that rank be found, and nothing for any other text.
         *
         * <p>Method under test: {@link MorphRank#byId}
         *
         * <p>Morph Part 5 spec §3.1.
         */
        @Test
        void findsEachRankAndNothingElse() {
            // Arrange, Act & Assert
            for (MorphRank rank : MorphRank.values()) {
                assertThat(MorphRank.byId(rank.id())).contains(rank);
            }
            assertThat(MorphRank.byId("Good")).isEmpty();
            assertThat(MorphRank.byId("best")).isEmpty();
        }
    }
}
