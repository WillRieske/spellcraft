package io.github.willrieske.spellcraft.inventing;

import static io.github.willrieske.spellcraft.inventing.MemoryBookStoreTest.LIAM;
import static io.github.willrieske.spellcraft.inventing.MemoryBookStoreTest.page;
import static org.assertj.core.api.Assertions.assertThat;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

/**
 * Unit tests for {@link FileBookStore}, against a temporary folder. Inventing spec §8.1, §13.2.
 *
 * <p>No test here exercises the operating-system lock between two processes: the stores in these tests share one
 * JVM, so they share a monitor. That check is on the playtest list.
 */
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
         * When the file cannot be opened, read should really wait between its tries, so that a program holding the
         * file has time to let go. The rename that ends a write uses the same wait.
         *
         * <p>Only a least time is checked, which a loaded machine cannot break: three quarters of all the waits, which
         * leaves room for a sleep that ends a little early.
         *
         * <p>Method under test: {@link FileBookStore#read()}
         */
        @Test
        void waitsBetweenItsTries() {
            // Arrange
            new FileBookStore(file).add(page(1, "Sunblade", LIAM), 1000, 50, false);
            FileBookStore store = new FileBookStore(file, path -> {
                throw new IOException("in use by another process");
            });
            long leastMillis = (FileBookStore.TRIES - 1) * FileBookStore.WAIT_MILLIS * 3 / 4;
            long start = System.nanoTime();

            // Act
            BookStore.Snapshot snapshot = store.read();
            long elapsedMillis = (System.nanoTime() - start) / 1_000_000;

            // Assert
            assertThat(snapshot.state()).isEqualTo(BookStore.Outcome.NOT_READ);
            assertThat(elapsedMillis).isGreaterThanOrEqualTo(leastMillis);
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
         * When the file's bytes are not valid UTF-8, read should treat it as a broken book, not a busy one: set it
         * aside under a broken name and start empty.
         *
         * <p>Method under test: {@link FileBookStore#read()}
         */
        @Test
        void setsAsideAFileThatIsNotUtf8() throws IOException {
            // Arrange
            Files.createDirectories(file.getParent());
            Files.write(file, new byte[] {'{', (byte) 0xC3, (byte) 0x28, (byte) 0xFF, '}'});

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
         * When a broken file cannot be renamed, two reads past the back-off should each look at the file again and
         * keep saying the book could not be read, and set nothing aside.
         *
         * <p>The log-once rule (the "not a book" warning and the "could not be set aside" error are written once
         * for each state of the file) is not asserted: the log cannot be read here. It rests on the stamp the store
         * remembers (the {@code warnedFor} and {@code setAsideFailedFor} fields), so this test checks the path.
         *
         * <p>The rename is made to fail by holding the file open with a legacy {@link FileInputStream}.
         *
         * <p>Method under test: {@link FileBookStore#read()}
         */
        @Test
        @EnabledOnOs(OS.WINDOWS)
        void staysBackedOffAcrossReadsWhenABrokenFileCannotBeSetAside() throws IOException {
            // Arrange
            new FileBookStore(file).add(page(1, "Sunblade", LIAM), 1000, 50, false);
            AtomicLong now = new AtomicLong(1_000_000_000_000L);
            int[] reads = {0};
            FileBookStore store = new FileBookStore(
                    file,
                    path -> {
                        reads[0]++;
                        return Files.readString(path, StandardCharsets.UTF_8);
                    },
                    now::get);
            store.read();
            Files.writeString(file, "{ broken", StandardCharsets.UTF_8);

            try (FileInputStream holder = new FileInputStream(file.toFile())) {
                // Act
                store.read();
                int afterFirst = reads[0];
                now.addAndGet(2_000_000_000L);
                store.read();
                int afterSecond = reads[0];
                now.addAndGet(2_000_000_000L);
                BookStore.Snapshot snapshot = store.read();

                // Assert
                assertThat(holder).isNotNull();
                assertThat(afterSecond).isGreaterThan(afterFirst);
                assertThat(reads[0]).isGreaterThan(afterSecond);
                assertThat(snapshot.state()).isEqualTo(BookStore.Outcome.NOT_READ);
                assertThat(snapshot.pages()).extracting(p -> p.cover().name()).containsExactly("Sunblade");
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
         * When another program holds the book open for a moment, add should wait, retry the rename, and still save.
         *
         * <p>The holder lets go inside the store's second wait, not after a time: a holder on a timer could wake after
         * the last try on a loaded machine, and the save then failed (seen on 2026-12-24).
         *
         * <p>The book is held with a legacy {@link FileInputStream}; on Windows a rename over a file held open by
         * either that or {@link Files#newInputStream} fails with an access-denied error (probed on 2026-12-15).
         *
         * <p>The wait closes the holder by hand, and the try closes it if the test fails before that: -Xlint:try would
         * warn about the first.
         *
         * <p>Method under test: {@link FileBookStore#add}
         */
        @Test
        @EnabledOnOs(OS.WINDOWS)
        @SuppressWarnings("try")
        void waitsAndRetriesTheRenameWhileAnotherProgramHoldsTheBook() throws IOException {
            // Arrange
            new FileBookStore(file).add(page(1, "Sunblade", LIAM), 1000, 50, false);
            int[] waits = {0};
            try (FileInputStream holder = new FileInputStream(file.toFile())) {
                FileBookStore store = new FileBookStore(file, Files::readString, System::nanoTime, () -> {
                    waits[0]++;
                    if (waits[0] == 2) {
                        try {
                            holder.close();
                        } catch (IOException e) {
                            throw new UncheckedIOException(e);
                        }
                    }
                });

                // Act
                BookStore.Outcome outcome = store.add(page(2, "Pie", WILL), 1000, 50, false);

                // Assert
                assertThat(outcome).isEqualTo(BookStore.Outcome.DONE);
                assertThat(waits[0]).isEqualTo(2);
                assertThat(names(new FileBookStore(file))).containsExactly("Sunblade", "Pie");
            }
        }

        /**
         * When the rename keeps failing because another program holds the book, add should say the book was not
         * saved and leave no temporary file beside it.
         *
         * <p>The book is held with a legacy {@link FileInputStream}, which blocks a rename on Windows.
         *
         * <p>Method under test: {@link FileBookStore#add}
         */
        @Test
        @EnabledOnOs(OS.WINDOWS)
        void leavesNoTemporaryFileWhenTheRenameFails() throws IOException {
            // Arrange
            FileBookStore store = new FileBookStore(file);
            store.add(page(1, "Sunblade", LIAM), 1000, 50, false);

            try (FileInputStream holder = new FileInputStream(file.toFile())) {
                // Act
                BookStore.Outcome outcome = store.add(page(2, "Pie", WILL), 1000, 50, false);

                // Assert
                assertThat(holder).isNotNull();
                assertThat(outcome).isEqualTo(BookStore.Outcome.NOT_SAVED);
                assertThat(files()).noneMatch(f -> f.getFileName().toString().endsWith(".tmp"));
            }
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

    /** Tests for the UnknownPageMembers behavior of {@link FileBookStore}. */
    @Nested
    class UnknownPageMembers {
        /**
         * When a page carries a member this build does not know beside its body, adding another page should write
         * the first page back with its compact JSON text unchanged.
         *
         * <p>Method under test: {@link FileBookStore#add}
         */
        @Test
        void keepsAPageLevelMemberItDoesNotKnow() throws IOException {
            // Arrange
            Files.createDirectories(file.getParent());
            String page = "{\"id\":\"00000000-0000-0001-0000-000000000009\",\"name\":\"Moonhat\","
                    + "\"inventor_name\":\"Ada\",\"inventor_id\":\"00000000-0000-0000-0000-000000000007\","
                    + "\"body\":{\"format\":1},\"mood\":{\"glow\":[1,2],\"on\":true}}";
            Files.writeString(file, "{\"format\":1,\"pages\":[" + page + "]}", StandardCharsets.UTF_8);
            FileBookStore store = new FileBookStore(file);

            // Act
            store.add(page(1, "Sunblade", LIAM), 1000, 50, false);

            // Assert
            JsonObject written = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8))
                    .getAsJsonObject();
            assertThat(written.getAsJsonArray("pages")).hasSize(2);
            assertThat(written.getAsJsonArray("pages").get(0).toString()).isEqualTo(page);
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
