package io.github.willrieske.spellcraft.inventing.rules;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Unit tests for {@link BookRules}. Inventing spec §8.2. */
class BookRulesTest {
    /** One inventor of the sample book. */
    private static final UUID LIAM = new UUID(0, 1);

    /** The other inventor of the sample book. */
    private static final UUID WILL = new UUID(0, 2);

    /** A page cover with the given number, name and inventor. */
    private static PageCover page(int number, String name, UUID inventor) {
        return new PageCover(new UUID(1, number), name, "someone", inventor);
    }

    /** A book of three pages: two by Liam and one by Will. */
    private static final List<PageCover> BOOK =
            List.of(page(1, "Sunblade", LIAM), page(2, "Mooncleaver", LIAM), page(3, "Pie", WILL));

    /** Tests of {@link BookRules#room}. */
    @Nested
    class RoomFor {
        /**
         * When no page has the name and both limits have room, room should be OK.
         *
         * <p>Method under test: {@link BookRules#room}
         */
        @Test
        void isOkWhenTheNameIsFreeAndThereIsRoom() {
            assertThat(BookRules.room(BOOK, "Starhammer", LIAM, 1000, 50, false))
                    .isEqualTo(BookRules.Room.OK);
        }

        /**
         * When a page has the same name by the name rule's key, room should say the name is taken, before it looks
         * at the limits.
         *
         * <p>Method under test: {@link BookRules#room}
         */
        @Test
        void saysTakenForTheSameNameInAnotherCase() {
            assertThat(BookRules.room(BOOK, "sunBLADE", WILL, 3, 1, false)).isEqualTo(BookRules.Room.NAME_TAKEN);
        }

        /**
         * When the book holds as many pages as it may, room should say the book is full, before the player's limit.
         *
         * <p>Method under test: {@link BookRules#room}
         */
        @Test
        void saysTheBookIsFull() {
            assertThat(BookRules.room(BOOK, "Starhammer", LIAM, 3, 2, false)).isEqualTo(BookRules.Room.BOOK_FULL);
        }

        /**
         * When a paying player has as many pages as one player may, room should say so; a free inventor is exempt
         * from that limit only.
         *
         * <p>Method under test: {@link BookRules#room}
         */
        @ParameterizedTest(name = "[{index}] book limit {0}, free inventor {1} -> {2}")
        @CsvSource({"1000, false, PLAYER_FULL", "1000, true, OK", "3, true, BOOK_FULL"})
        void stopsAPayingPlayerAtTheirLimitAndNotAFreeInventor(
                int maxInventions, boolean freeInventor, BookRules.Room expected) {
            assertThat(BookRules.room(BOOK, "Starhammer", LIAM, maxInventions, 2, freeInventor))
                    .isEqualTo(expected);
        }

        /**
         * When the book is not full and another player has as many pages as one player may but this player has fewer,
         * room should be OK: only the player's own pages count toward their limit.
         *
         * <p>Method under test: {@link BookRules#room}
         */
        @Test
        void countsOnlyThePlayersOwnPages() {
            assertThat(BookRules.room(BOOK, "Starhammer", WILL, 1000, 2, false)).isEqualTo(BookRules.Room.OK);
        }
    }

    /** Tests of {@link BookRules#byName}. */
    @Nested
    class ByName {
        /**
         * When a name is looked up, byName should find the page with the same key and nothing for an unused name.
         *
         * <p>Method under test: {@link BookRules#byName}
         */
        @Test
        void findsAPageByItsNameKey() {
            // Act
            Optional<PageCover> found = BookRules.byName(BOOK, "PIE");
            Optional<PageCover> missing = BookRules.byName(BOOK, "Cake");

            // Assert
            assertThat(found).map(PageCover::id).contains(new UUID(1, 3));
            assertThat(missing).isEmpty();
        }
    }
}
