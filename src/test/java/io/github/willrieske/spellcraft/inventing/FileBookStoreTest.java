package io.github.willrieske.spellcraft.inventing;

import static io.github.willrieske.spellcraft.inventing.MemoryBookStoreTest.LIAM;
import static io.github.willrieske.spellcraft.inventing.MemoryBookStoreTest.page;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.FileInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

/** Unit tests for {@link FileBookStore}, against a temporary folder. Inventing spec §8.1, §13.2. */
class FileBookStoreTest {
    /** A second sample inventor. */
    private static final UUID WILL = new UUID(0, 2);

    /** A fresh folder for each test. */
    @TempDir
    Path folder;

    /** The book's file inside {@link #folder}, in a folder that does not exist yet. */
    private Path file;

    /** Points {@link #file} at this test's folder. */
    @BeforeEach
    void setUp() {
        file = folder.resolve("spellcraft").resolve("book-of-inventions.json");
    }

    /** The names of the pages {@code store} reads, in order. */
    private List<String> names(BookStore store) {
        return store.read().pages().stream().map(p -> p.cover().name()).toList();
    }

    /** Every file in the book's folder. */
    private List<Path> files() throws IOException {
        try (Stream<Path> listed = Files.list(file.getParent())) {
            return listed.toList();
        }
    }

    /** Tests for the Read behavior of {@link FileBookStore}. */
    @Nested
    class Read {
        /**
         * When there is no file yet, read should give an empty book and make no file.
         *
         * <p>Method under test: {@link FileBookStore#read()}
         */
        @Test
        void givesAnEmptyBookWhenThereIsNoFile() {
            // Act
            BookStore.Snapshot snapshot = new FileBookStore(file).read();

            // Assert
            assertThat(snapshot.pages()).isEmpty();
            assertThat(snapshot.state()).isEqualTo(BookStore.Outcome.DONE);
            assertThat(file).doesNotExist();
        }

        /**
         * When pages were added by one store, a new store on the same file should read them back in order, covers
         * and bodies alike.
         *
         * <p>Method under test: {@link FileBookStore#read()}
         */
        @Test
        void readsBackWhatAnotherStoreWrote() {
            // Arrange
            FileBookStore writer = new FileBookStore(file);
            writer.add(page(1, "Sunblade", LIAM), 1000, 50, false);
            writer.add(page(2, "Pie", WILL), 1000, 50, false);

            // Act
            List<StoredPage> pages = new FileBookStore(file).read().pages();

            // Assert
            assertThat(pages).containsExactly(page(1, "Sunblade", LIAM), page(2, "Pie", WILL));
        }

        /**
         * When another store changes the file after this one read it, the next read should see the change.
         *
         * <p>Method under test: {@link FileBookStore#read()}
         */
        @Test
        void noticesAChangeOnDisk() {
            // Arrange
            FileBookStore first = new FileBookStore(file);
            first.add(page(1, "Sunblade", LIAM), 1000, 50, false);
            first.read();
            new FileBookStore(file).add(page(2, "Pie", WILL), 1000, 50, false);

            // Act & Assert
            assertThat(names(first)).containsExactly("Sunblade", "Pie");
        }

        /**
         * When the file changes in size but keeps its modified time, read should still see the change.
         *
         * <p>Method under test: {@link FileBookStore#read()}
         */
        @Test
        void noticesAChangeOfSizeWithTheSameModifiedTime() throws IOException {
            // Arrange
            FileBookStore first = new FileBookStore(file);
            first.add(page(1, "Sunblade", LIAM), 1000, 50, false);
            first.read();
            FileTime time = Files.getLastModifiedTime(file);
            new FileBookStore(file).add(page(2, "Pie", WILL), 1000, 50, false);
            Files.setLastModifiedTime(file, time);

            // Act & Assert
            assertThat(names(first)).containsExactly("Sunblade", "Pie");
        }

        /**
         * When the file cannot be opened, read should try again, then keep the book it last read, say it could not
         * read, never rename the file, and not try the file again at once on the next read.
         *
         * <p>Method under test: {@link FileBookStore#read()}
         */
        @Test
        void keepsTheLastBookWhenTheFileCannotBeOpened() throws IOException {
            // Arrange
            new FileBookStore(file).add(page(1, "Sunblade", LIAM), 1000, 50, false);
            boolean[] busy = {false};
            int[] tries = {0};
            FileBookStore store = new FileBookStore(file, path -> {
                if (busy[0]) {
                    tries[0]++;
                    throw new IOException("in use by another process");
                }
                return Files.readString(path, StandardCharsets.UTF_8);
            });
            store.read();
            new FileBookStore(file).add(page(2, "Pie", WILL), 1000, 50, false);
            busy[0] = true;

            // Act
            BookStore.Snapshot snapshot = store.read();
            int triesByFirstRead = tries[0];
            store.read();

            // Assert
            assertThat(snapshot.state()).isEqualTo(BookStore.Outcome.NOT_READ);
            assertThat(snapshot.pages()).extracting(p -> p.cover().name()).containsExactly("Sunblade");
            assertThat(triesByFirstRead).isGreaterThan(1);
            assertThat(tries[0]).isEqualTo(triesByFirstRead);
            assertThat(files()).noneMatch(f -> f.getFileName().toString().contains("broken"));
            assertThat(store.add(page(3, "Cake", WILL), 1000, 50, false)).isEqualTo(BookStore.Outcome.NOT_READ);
        }

        /**
         * When the file's content is not a book, read should set it aside under a broken name and start empty.
         *
         * <p>Method under test: {@link FileBookStore#read()}
         */
        @Test
        void setsAsideAFileThatIsNotABook() throws IOException {
            // Arrange
            Files.createDirectories(file.getParent());
            Files.writeString(file, "{ this is not json", StandardCharsets.UTF_8);

            // Act
            BookStore.Snapshot snapshot = new FileBookStore(file).read();

            // Assert
            assertThat(snapshot.pages()).isEmpty();
            assertThat(snapshot.state()).isEqualTo(BookStore.Outcome.DONE);
            assertThat(file).doesNotExist();
            assertThat(files()).anyMatch(f -> f.getFileName().toString().startsWith("book-of-inventions.broken-"));
        }

        /**
         * When the file is not a book and cannot be renamed, read should keep the book it last read, say it could
         * not read, and not look at the file again inside the back-off.
         *
         * <p>The rename is made to fail by holding the file open with a legacy {@link FileInputStream}, which
         * blocks a rename on Windows (probed on 2026-12-15).
         *
         * <p>Method under test: {@link FileBookStore#read()}
         */
        @Test
        @EnabledOnOs(OS.WINDOWS)
        void keepsTheLastBookWhenABrokenFileCannotBeSetAside() throws IOException {
            // Arrange
            new FileBookStore(file).add(page(1, "Sunblade", LIAM), 1000, 50, false);
            int[] reads = {0};
            FileBookStore store = new FileBookStore(file, path -> {
                reads[0]++;
                return Files.readString(path, StandardCharsets.UTF_8);
            });
            store.read();
            Files.writeString(file, "{ broken", StandardCharsets.UTF_8);

            try (FileInputStream holder = new FileInputStream(file.toFile())) {
                // Act
                BookStore.Snapshot snapshot = store.read();
                int readsByFirstRead = reads[0];
                store.read();

                // Assert
                assertThat(holder).isNotNull();
                assertThat(snapshot.state()).isEqualTo(BookStore.Outcome.NOT_READ);
                assertThat(snapshot.pages()).extracting(p -> p.cover().name()).containsExactly("Sunblade");
                assertThat(reads[0]).isEqualTo(readsByFirstRead);
                assertThat(files()).noneMatch(f -> f.getFileName().toString().contains("broken-"));
            }
        }

        /**
         * When the file was made by a newer Spellcraft, read should say so, and the store should neither write nor
         * rename it.
         *
         * <p>Method under test: {@link FileBookStore#read()}
         */
        @Test
        void leavesANewerBookAlone() throws IOException {
            // Arrange
            Files.createDirectories(file.getParent());
            String newer = "{\"format\": 99, \"pages\": [], \"something_new\": true}";
            Files.writeString(file, newer, StandardCharsets.UTF_8);
            FileBookStore store = new FileBookStore(file);

            // Act
            BookStore.Snapshot snapshot = store.read();
            BookStore.Outcome added = store.add(page(1, "Sunblade", LIAM), 1000, 50, false);
            BookStore.Outcome removed = store.remove(Set.of(new UUID(1, 1)));

            // Assert
            assertThat(snapshot.state()).isEqualTo(BookStore.Outcome.NEWER_BOOK);
            assertThat(added).isEqualTo(BookStore.Outcome.NEWER_BOOK);
            assertThat(removed).isEqualTo(BookStore.Outcome.NEWER_BOOK);
            assertThat(Files.readString(file, StandardCharsets.UTF_8)).isEqualTo(newer);
            assertThat(files()).noneMatch(f -> f.getFileName().toString().contains("broken"));
        }
    }

    /** Tests for the Add behavior of {@link FileBookStore}. */
    @Nested
    class Add {
        /**
         * When two stores on one file each add a page, each should keep the other's page.
         *
         * <p>Method under test: {@link FileBookStore#add}
         */
        @Test
        void keepsAnotherStoresPage() {
            // Arrange
            FileBookStore first = new FileBookStore(file);
            FileBookStore second = new FileBookStore(file);
            first.read();
            second.read();

            // Act
            first.add(page(1, "Sunblade", LIAM), 1000, 50, false);
            second.add(page(2, "Pie", WILL), 1000, 50, false);

            // Assert
            assertThat(names(first)).containsExactly("Sunblade", "Pie");
            assertThat(names(second)).containsExactly("Sunblade", "Pie");
        }

        /**
         * When two stores on one file try the same name, the second should be refused and write nothing, though its
         * own view of the book was old.
         *
         * <p>Method under test: {@link FileBookStore#add}
         */
        @Test
        void refusesANameAnotherStoreJustTook() throws IOException {
            // Arrange
            FileBookStore first = new FileBookStore(file);
            FileBookStore second = new FileBookStore(file);
            second.read();
            first.add(page(1, "Sunblade", LIAM), 1000, 50, false);
            String before = Files.readString(file, StandardCharsets.UTF_8);

            // Act
            BookStore.Outcome outcome = second.add(page(2, "sunblade", WILL), 1000, 50, false);

            // Assert
            assertThat(outcome).isEqualTo(BookStore.Outcome.NAME_TAKEN);
            assertThat(Files.readString(file, StandardCharsets.UTF_8)).isEqualTo(before);
        }

        /**
         * When another store filled the book or a player's room, add should be refused by the limit, though this
         * store's own view was old.
         *
         * <p>Method under test: {@link FileBookStore#add}
         */
        @Test
        void refusesWhenAnotherStoreFilledTheBook() {
            // Arrange
            FileBookStore first = new FileBookStore(file);
            FileBookStore second = new FileBookStore(file);
            second.read();
            first.add(page(1, "Sunblade", LIAM), 1000, 50, false);

            // Act & Assert
            assertThat(second.add(page(2, "Pie", WILL), 1, 50, false)).isEqualTo(BookStore.Outcome.BOOK_FULL);
            assertThat(second.add(page(2, "Pie", LIAM), 1000, 1, false)).isEqualTo(BookStore.Outcome.PLAYER_FULL);
        }

        /**
         * When another program holds the book open for a moment, add should retry the rename, wait for it, and still
         * save. The holder lets go after 60 ms and a try waits 40 ms, so a save that took under 50 ms did not retry.
         *
         * <p>The book is held with a legacy {@link FileInputStream}; on Windows a rename over a file held open by
         * either that or {@link Files#newInputStream} fails with an access-denied error (probed on 2026-12-15).
         *
         * <p>Method under test: {@link FileBookStore#add}
         */
        @Test
        @EnabledOnOs(OS.WINDOWS)
        void waitsAndRetriesTheRenameWhileAnotherProgramHoldsTheBook() throws Exception {
            // Arrange
            FileBookStore store = new FileBookStore(file);
            store.add(page(1, "Sunblade", LIAM), 1000, 50, false);
            FileInputStream holder = new FileInputStream(file.toFile());
            Thread closer = new Thread(() -> {
                try {
                    Thread.sleep(60);
                    holder.close();
                } catch (IOException | InterruptedException e) {
                    throw new IllegalStateException(e);
                }
            });
            closer.start();
            long start = System.nanoTime();

            // Act
            BookStore.Outcome outcome = store.add(page(2, "Pie", WILL), 1000, 50, false);
            long elapsedMillis = (System.nanoTime() - start) / 1_000_000;
            closer.join();

            // Assert
            assertThat(outcome).isEqualTo(BookStore.Outcome.DONE);
            assertThat(elapsedMillis).isGreaterThanOrEqualTo(50);
            assertThat(names(new FileBookStore(file))).containsExactly("Sunblade", "Pie");
        }

        /**
         * When the folder cannot be written, add should say the book was not saved and keep the book as it was.
         *
         * <p>Method under test: {@link FileBookStore#add}
         */
        @Test
        void saysNotSavedWhenTheFolderCannotBeMade() throws IOException {
            // Arrange: a plain file where the book's folder should be
            Files.writeString(folder.resolve("spellcraft"), "in the way", StandardCharsets.UTF_8);
            FileBookStore store = new FileBookStore(file);

            // Act
            BookStore.Outcome outcome = store.add(page(1, "Sunblade", LIAM), 1000, 50, false);

            // Assert
            assertThat(outcome).isEqualTo(BookStore.Outcome.NOT_SAVED);
            assertThat(store.read().pages()).isEmpty();
        }
    }

    /** Tests for the StrangePages behavior of {@link FileBookStore}. */
    @Nested
    class StrangePages {
        /**
         * When a page whose body this world cannot understand is in the file, adding and removing other pages should
         * leave that page's content, number text and member order as they were, keep its name taken, and still let it
         * be removed.
         *
         * <p>Method under test: {@link FileBookStore#add}, {@link FileBookStore#remove}
         */
        @Test
        void leavesAPageItCannotUnderstandUntouched() throws IOException {
            // Arrange
            Files.createDirectories(file.getParent());
            String strange = "{\"id\":\"00000000-0000-0001-0000-000000000009\",\"name\":\"Moonhat\","
                    + "\"inventor_name\":\"Ada\",\"inventor_id\":\"00000000-0000-0000-0000-000000000007\","
                    + "\"body\":{\"format\":1,\"kind\":\"hat\",\"shape\":{\"item\":\"gone:thing\"},"
                    + "\"extra\":[1,2,3],\"nothing\":null,\"f\":1.50,\"e\":1E3}}";
            Files.writeString(file, "{\"format\":1,\"pages\":[" + strange + "]}", StandardCharsets.UTF_8);
            FileBookStore store = new FileBookStore(file);
            StoredPage before = store.read().pages().getFirst();

            // Act
            store.add(page(1, "Sunblade", LIAM), 1000, 50, false);
            store.add(page(2, "Pie", WILL), 1000, 50, false);
            store.remove(Set.of(new UUID(1, 1)));
            BookStore.Outcome sameName = store.add(page(3, "MOONHAT", WILL), 1000, 50, false);

            // Assert
            assertThat(new FileBookStore(file).read().pages()).containsExactly(before, page(2, "Pie", WILL));
            assertThat(new FileBookStore(file).read().pages().getFirst().body().toString())
                    .isEqualTo(before.body().toString());
            assertThat(sameName).isEqualTo(BookStore.Outcome.NAME_TAKEN);
            assertThat(store.remove(Set.of(before.cover().id()))).isEqualTo(BookStore.Outcome.DONE);
            assertThat(names(store)).containsExactly("Pie");
        }
    }

    /** Tests for the Remove behavior of {@link FileBookStore}. */
    @Nested
    class Remove {
        /**
         * When pages are removed by id, the file should keep the others in order, and an id nobody has should change
         * nothing.
         *
         * <p>Method under test: {@link FileBookStore#remove}
         */
        @Test
        void takesOutOnlyTheNamedPages() {
            // Arrange
            FileBookStore store = new FileBookStore(file);
            store.add(page(1, "Sunblade", LIAM), 1000, 50, false);
            store.add(page(2, "Pie", WILL), 1000, 50, false);
            store.add(page(3, "Cake", WILL), 1000, 50, false);

            // Act
            store.remove(Set.of(new UUID(1, 2), new UUID(9, 9)));

            // Assert
            assertThat(names(new FileBookStore(file))).containsExactly("Sunblade", "Cake");
        }

        /**
         * When no page has the ids asked for, remove should say it is done and not write the file.
         *
         * <p>Method under test: {@link FileBookStore#remove}
         */
        @Test
        void writesNothingWhenNoPageHasTheIds() throws IOException {
            // Arrange
            FileBookStore store = new FileBookStore(file);
            store.add(page(1, "Sunblade", LIAM), 1000, 50, false);
            FileTime old = FileTime.fromMillis(1_000_000_000L);
            Files.setLastModifiedTime(file, old);

            // Act
            BookStore.Outcome outcome = store.remove(Set.of(new UUID(9, 9)));

            // Assert
            assertThat(outcome).isEqualTo(BookStore.Outcome.DONE);
            assertThat(Files.getLastModifiedTime(file)).isEqualTo(old);
        }
    }
}
