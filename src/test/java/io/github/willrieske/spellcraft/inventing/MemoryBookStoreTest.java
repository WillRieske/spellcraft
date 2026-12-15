package io.github.willrieske.spellcraft.inventing;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.gson.JsonObject;
import io.github.willrieske.spellcraft.inventing.rules.PageCover;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Unit tests for {@link MemoryBookStore}. Inventing spec §8.1, §8.2. */
class MemoryBookStoreTest {
    /** A page numbered {@code number}, named {@code name}, by {@code inventor}, with a tiny body. */
    static StoredPage page(int number, String name, UUID inventor) {
        JsonObject body = new JsonObject();
        body.addProperty("kind", "melee");
        body.addProperty("number", number);
        return new StoredPage(new PageCover(new UUID(1, number), name, "someone", inventor), body);
    }

    /** A sample inventor. */
    static final UUID LIAM = new UUID(0, 1);

    /** Tests for {@link MemoryBookStore#add}. */
    @Nested
    class Add {
        /**
         * When pages are added, read should give them in the order they were added.
         *
         * <p>Method under test: {@link MemoryBookStore#add}
         */
        @Test
        void keepsPagesInOrder() {
            // Arrange
            MemoryBookStore store = new MemoryBookStore();

            // Act
            store.add(page(1, "Sunblade", LIAM), 1000, 50, false);
            store.add(page(2, "Pie", LIAM), 1000, 50, false);

            // Assert
            assertThat(store.read().pages()).extracting(p -> p.cover().name()).containsExactly("Sunblade", "Pie");
        }

        /**
         * When a name is taken or a limit is reached, add should say which and add nothing.
         *
         * <p>Method under test: {@link MemoryBookStore#add}
         */
        @Test
        void refusesATakenNameAndAFullBook() {
            // Arrange
            MemoryBookStore store = new MemoryBookStore();
            store.add(page(1, "Sunblade", LIAM), 1000, 50, false);

            // Act & Assert
            assertThat(store.add(page(2, "SUNBLADE", LIAM), 1000, 50, false)).isEqualTo(BookStore.Outcome.NAME_TAKEN);
            assertThat(store.add(page(2, "Pie", LIAM), 1, 50, false)).isEqualTo(BookStore.Outcome.BOOK_FULL);
            assertThat(store.add(page(2, "Pie", LIAM), 1000, 1, false)).isEqualTo(BookStore.Outcome.PLAYER_FULL);
            assertThat(store.add(page(2, "Pie", LIAM), 1000, 1, true)).isEqualTo(BookStore.Outcome.DONE);
        }
    }

    /** Tests for {@link MemoryBookStore#remove}. */
    @Nested
    class Remove {
        /**
         * When a page is removed by its id, read should no longer give it and its name should be free.
         *
         * <p>Method under test: {@link MemoryBookStore#remove}
         */
        @Test
        void takesThePageOutAndFreesItsName() {
            // Arrange
            MemoryBookStore store = new MemoryBookStore();
            store.add(page(1, "Sunblade", LIAM), 1000, 50, false);

            // Act
            BookStore.Outcome outcome = store.remove(Set.of(new UUID(1, 1)));

            // Assert
            assertThat(outcome).isEqualTo(BookStore.Outcome.DONE);
            assertThat(store.read().pages()).isEmpty();
            assertThat(store.add(page(2, "Sunblade", LIAM), 1000, 50, false)).isEqualTo(BookStore.Outcome.DONE);
        }
    }
}
