package io.github.willrieske.spellcraft.inventing;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import io.github.willrieske.spellcraft.inventing.rules.BookRules;
import io.github.willrieske.spellcraft.inventing.rules.PageCover;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.LongSupplier;
import org.slf4j.Logger;

/**
 * The book of inventions as one JSON file in the game folder, shared by every world a host opens.
 *
 * <p>Every change is made under an exclusive operating-system lock on a lock file beside the book: the store reads
 * the file fresh, checks the change against what it just read, writes the result to a temporary file and renames
 * that over the book. So two games on one folder cannot erase each other's pages or both take a name, and a crash
 * cannot leave half a book. A file that cannot be opened or read for a moment is not a broken book: only content
 * that cannot be understood is set aside, whether it is not UTF-8 text, not JSON, or not shaped like a book.
 *
 * <p>Pages are written back as they were read: a page-level member this build does not know stays on its page (see
 * {@link StoredPage#extra()}). A page whose cover (id, name, inventor name or inventor id) cannot be read makes the
 * whole file "not a book", and it is set aside whole; the store never keeps a book with a hole in it.
 *
 * <p>Inventing spec §8.1.
 */
public final class FileBookStore implements BookStore {
    /** The file format this build writes and the newest it will change. */
    public static final int FORMAT = 1;

    /** The log. */
    private static final Logger LOGGER = LogUtils.getLogger();

    /** How many times an open or a rename is tried before giving up. */
    private static final int TRIES = 5;

    /** The wait between tries, in milliseconds. */
    private static final long WAIT_MILLIS = 40;

    /** One monitor per book file in this JVM: the operating system's lock cannot be taken twice by one process. */
    private static final Map<Path, Object> MONITORS = new ConcurrentHashMap<>();

    /** After a busy read, how long reads give the last book without trying the file again. */
    private static final long BUSY_BACKOFF_NANOS = 1_000_000_000L;

    /** The page members this build reads; any other member of a page is kept in {@link StoredPage#extra()}. */
    private static final Set<String> KNOWN_MEMBERS = Set.of("id", "name", "inventor_name", "inventor_id", "body");

    /** Nulls are kept, so a page this world cannot understand is written back as it was read. */
    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .disableHtmlEscaping()
            .serializeNulls()
            .create();

    /** Reads a whole file as text. Tests pass one that fails, to stand in for a file another program holds. */
    public interface TextReader {
        /** The text of {@code file}. */
        String read(Path file) throws IOException;
    }

    /** What a fresh read of the file found. */
    private enum Loaded {
        /** The file was read, or is not there yet. */
        OK,
        /** The file could not be opened. */
        BUSY,
        /** The file was made by a newer Spellcraft. */
        NEWER,
        /** The file's content is not a book. */
        BROKEN
    }

    /**
     * What the file looked like at one moment: its modified time and size, or a marker for missing or unknown.
     *
     * @param time the modified time in milliseconds
     * @param size the size in bytes, or a negative marker
     */
    private record Stamp(long time, long size) {
        /** The file is not there. */
        static final Stamp MISSING = new Stamp(0, -1);
        /** The file's attributes could not be read. */
        static final Stamp UNKNOWN = new Stamp(0, -2);
    }

    /** The book's file, absolute and normalized. */
    private final Path file;

    /** The file whose operating-system lock guards every change. */
    private final Path lockFile;

    /** How the file's text is read. */
    private final TextReader reader;

    /** The monitor shared by every store on this file in this JVM. */
    private final Object monitor;

    /** The pages as last read or written. */
    private List<StoredPage> pages = List.of();

    /** How the last read went. */
    private Outcome state = Outcome.DONE;

    /** Whether the file has been read at least once. */
    private boolean everRead;

    /** What the file looked like at the last read or write. */
    private Stamp seen = Stamp.MISSING;

    /** Whether the last read could not open the file. */
    private boolean busy;

    /** When the last busy read gave up, in nanoseconds on {@link #clock}. */
    private long busyAtNanos;

    /** The time source for the back-off, in nanoseconds. Tests pass one they can move. */
    private final LongSupplier clock;

    /** The wait between two tries of an open or a rename. Tests pass one that lets go of the file. */
    private final Runnable pause;

    /** The file stamp whose "not a book" warning was already logged, so one broken file is logged once. */
    private Stamp warnedFor = Stamp.MISSING;

    /** The file stamp whose "could not be set aside" error was already logged. */
    private Stamp setAsideFailedFor = Stamp.MISSING;

    /** A store on {@code file}, which need not exist yet. */
    public FileBookStore(Path file) {
        this(file, path -> Files.readString(path, StandardCharsets.UTF_8));
    }

    /** A store on {@code file} that reads through {@code reader}. */
    public FileBookStore(Path file, TextReader reader) {
        this(file, reader, System::nanoTime);
    }

    /** A store on {@code file} that reads through {@code reader} and times its back-off on {@code clock}. */
    FileBookStore(Path file, TextReader reader, LongSupplier clock) {
        this(file, reader, clock, FileBookStore::sleepBetweenTries);
    }

    /** As above, and runs {@code pause} between two tries of an open or a rename. */
    FileBookStore(Path file, TextReader reader, LongSupplier clock, Runnable pause) {
        this.clock = clock;
        this.pause = pause;
        this.file = file.toAbsolutePath().normalize();
        this.lockFile = this.file.resolveSibling(this.file.getFileName() + ".lock");
        this.reader = reader;
        this.monitor = MONITORS.computeIfAbsent(this.file, path -> new Object());
    }

    /**
     * Gives the book as last read, reading the file again if it changed on disk, unless the file was busy a moment
     * ago.
     */
    @Override
    public Snapshot read() {
        synchronized (monitor) {
            if (busy && clock.getAsLong() - busyAtNanos < BUSY_BACKOFF_NANOS) {
                return new Snapshot(pages, state);
            }
            if (!everRead || changedOnDisk()) {
                Loaded loaded = load(true);
                if (loaded == Loaded.BROKEN) {
                    setAsideUnderLock();
                }
            }
            return new Snapshot(pages, state);
        }
    }

    /** Adds the page under the file lock, checked against the file as it is at that instant, and saves it. */
    @Override
    public Outcome add(StoredPage page, int maxInventions, int maxPerPlayer, boolean freeInventor) {
        return change(fresh -> {
            Outcome outcome = Outcome.of(BookRules.room(
                    fresh.stream().map(StoredPage::cover).toList(),
                    page.cover().name(),
                    page.cover().inventorId(),
                    maxInventions,
                    maxPerPlayer,
                    freeInventor));
            if (outcome == Outcome.DONE) {
                fresh.add(page);
            }
            return outcome;
        });
    }

    /** Removes the pages with these ids under the file lock and saves the rest. */
    @Override
    public Outcome remove(Set<UUID> ids) {
        return change(fresh -> {
            fresh.removeIf(page -> ids.contains(page.cover().id()));
            return Outcome.DONE;
        });
    }

    /**
     * Makes one change under the lock: a fresh read, then {@code edit} on a copy of the pages, then a write if
     * {@code edit} said {@link Outcome#DONE} and changed something.
     *
     * <p>The lock is held by the open resource and never read: -Xlint:try would warn about it.
     */
    @SuppressWarnings("try")
    private Outcome change(Function<List<StoredPage>, Outcome> edit) {
        synchronized (monitor) {
            try {
                Files.createDirectories(file.getParent());
            } catch (IOException e) {
                LOGGER.error("The book of inventions' folder could not be made: {}", file.getParent(), e);
                return Outcome.NOT_SAVED;
            }
            try (FileChannel channel = FileChannel.open(lockFile, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
                    FileLock ignored = channel.lock()) {
                Loaded loaded = load(true);
                if (loaded == Loaded.BROKEN) {
                    setAside();
                } else if (loaded == Loaded.BUSY) {
                    return Outcome.NOT_READ;
                } else if (loaded == Loaded.NEWER) {
                    return Outcome.NEWER_BOOK;
                }
                List<StoredPage> fresh = new ArrayList<>(pages);
                Outcome outcome = edit.apply(fresh);
                if (outcome != Outcome.DONE) {
                    return outcome;
                }
                if (fresh.equals(pages)) {
                    return Outcome.DONE;
                }
                write(fresh);
                pages = List.copyOf(fresh);
                remember(stamp());
                return Outcome.DONE;
            } catch (IOException e) {
                LOGGER.error("The book of inventions could not be saved: {}", file, e);
                return Outcome.NOT_SAVED;
            }
        }
    }

    /** The file's modified time and size now, from one attribute read. */
    private Stamp stamp() {
        try {
            BasicFileAttributes attributes = Files.readAttributes(file, BasicFileAttributes.class);
            return new Stamp(attributes.lastModifiedTime().toMillis(), attributes.size());
        } catch (NoSuchFileException e) {
            return Stamp.MISSING;
        } catch (IOException e) {
            return Stamp.UNKNOWN;
        }
    }

    /** Whether the file's modified time or size differs from what this store last saw. */
    private boolean changedOnDisk() {
        Stamp now = stamp();
        return now.equals(Stamp.UNKNOWN) || !now.equals(seen);
    }

    /** Notes {@code stamp} as the file this store has seen, and that the last read was not busy. */
    private void remember(Stamp stamp) {
        everRead = true;
        busy = false;
        seen = stamp;
    }

    /**
     * Reads the file fresh into {@link #pages} and {@link #state}. On {@link Loaded#BUSY} and {@link Loaded#BROKEN}
     * the old pages stay.
     *
     * @param logBroken whether to log a file that is not a book (false for the re-read that follows a logged one)
     */
    private Loaded load(boolean logBroken) {
        // The stamp is taken before the read, so a rewrite that lands during the read is noticed by the next one.
        Stamp before = stamp();
        if (before.equals(Stamp.MISSING)) {
            pages = List.of();
            state = Outcome.DONE;
            remember(before);
            return Loaded.OK;
        }
        String text = null;
        for (int attempt = 0; attempt < TRIES && text == null; attempt++) {
            try {
                text = reader.read(file);
            } catch (CharacterCodingException e) {
                // The bytes were read but are not UTF-8 text: unreadable content, not a busy file (Inventing spec
                // §8.1).
                logNotABook(logBroken, before, e);
                return Loaded.BROKEN;
            } catch (IOException e) {
                if (attempt < TRIES - 1) {
                    pause.run();
                }
            }
        }
        if (text == null) {
            LOGGER.warn("The book of inventions could not be opened; keeping the last one read: {}", file);
            state = Outcome.NOT_READ;
            busy = true;
            busyAtNanos = clock.getAsLong();
            return Loaded.BUSY;
        }
        try {
            JsonObject root = JsonParser.parseString(text).getAsJsonObject();
            if (root.get("format").getAsInt() > FORMAT) {
                pages = List.of();
                state = Outcome.NEWER_BOOK;
                remember(before);
                return Loaded.NEWER;
            }
            List<StoredPage> read = new ArrayList<>();
            for (JsonElement element : root.getAsJsonArray("pages")) {
                JsonObject page = element.getAsJsonObject();
                JsonObject extra = new JsonObject();
                page.entrySet().stream()
                        .filter(member -> !KNOWN_MEMBERS.contains(member.getKey()))
                        .forEach(member -> extra.add(member.getKey(), member.getValue()));
                read.add(new StoredPage(
                        new PageCover(
                                UUID.fromString(page.get("id").getAsString()),
                                page.get("name").getAsString(),
                                page.get("inventor_name").getAsString(),
                                UUID.fromString(page.get("inventor_id").getAsString())),
                        page.get("body").getAsJsonObject(),
                        extra));
            }
            pages = List.copyOf(read);
            state = Outcome.DONE;
            remember(before);
            return Loaded.OK;
        } catch (RuntimeException e) {
            // Gson reports every malformed shape with an unchecked exception of one kind or another.
            logNotABook(logBroken, before, e);
            return Loaded.BROKEN;
        }
    }

    /** Logs that the file is not a book, once for each state of the file, and only if {@code logBroken}. */
    private void logNotABook(boolean logBroken, Stamp stamp, Exception cause) {
        if (logBroken && !stamp.equals(warnedFor)) {
            warnedFor = stamp;
            LOGGER.warn("The book of inventions is not a book: {}", file, cause);
        }
    }

    /**
     * Takes the lock, reads once more, and sets the file aside if it is still not a book.
     *
     * <p>The lock is held by the open resource and never read: -Xlint:try would warn about it.
     */
    @SuppressWarnings("try")
    private void setAsideUnderLock() {
        try {
            Files.createDirectories(file.getParent());
            try (FileChannel channel = FileChannel.open(lockFile, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
                    FileLock ignored = channel.lock()) {
                if (load(false) == Loaded.BROKEN) {
                    setAside();
                }
            }
        } catch (IOException e) {
            Stamp now = stamp();
            if (!now.equals(setAsideFailedFor)) {
                setAsideFailedFor = now;
                LOGGER.error("The broken book of inventions could not be set aside: {}", file, e);
            }
            // keep the last good book and back off, as for a file that cannot be opened (Inventing spec §8.1)
            state = Outcome.NOT_READ;
            busy = true;
            busyAtNanos = clock.getAsLong();
        }
    }

    /** Renames the file to {@code book-of-inventions.broken-<time>.json} and starts an empty book. */
    private void setAside() throws IOException {
        Path broken = file.resolveSibling("book-of-inventions.broken-" + System.currentTimeMillis() + ".json");
        move(file, broken);
        LOGGER.warn("The book of inventions was set aside as {} and a new one started", broken);
        pages = List.of();
        state = Outcome.DONE;
        remember(Stamp.MISSING);
    }

    /** Writes {@code fresh} to a temporary file and renames it over the book. */
    private void write(List<StoredPage> fresh) throws IOException {
        JsonObject root = new JsonObject();
        root.addProperty("format", FORMAT);
        JsonArray array = new JsonArray();
        for (StoredPage page : fresh) {
            JsonObject json = new JsonObject();
            json.addProperty("id", page.cover().id().toString());
            json.addProperty("name", page.cover().name());
            json.addProperty("inventor_name", page.cover().inventorName());
            json.addProperty("inventor_id", page.cover().inventorId().toString());
            json.add("body", page.body());
            page.extra().entrySet().forEach(member -> json.add(member.getKey(), member.getValue()));
            array.add(json);
        }
        root.add("pages", array);
        Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
        ByteBuffer bytes = StandardCharsets.UTF_8.encode(GSON.toJson(root));
        try (FileChannel out = FileChannel.open(
                temporary, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE)) {
            while (bytes.hasRemaining()) {
                out.write(bytes);
            }
            // The data must be on disk before the rename, or a power cut could leave the new name with an empty file.
            out.force(true);
        }
        try {
            move(temporary, file);
        } catch (IOException e) {
            // The rename never happened, so the temporary file is garbage; do not leave it beside the book.
            try {
                Files.deleteIfExists(temporary);
            } catch (IOException cleanup) {
                e.addSuppressed(cleanup);
            }
            throw e;
        }
    }

    /** Renames {@code from} over {@code to}, trying again while another program holds either. */
    private void move(Path from, Path to) throws IOException {
        IOException last = null;
        for (int attempt = 0; attempt < TRIES; attempt++) {
            try {
                Files.move(from, to, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                return;
            } catch (IOException e) {
                last = e;
                if (attempt < TRIES - 1) {
                    pause.run();
                }
            }
        }
        throw last;
    }

    /** Waits a moment before the next try. */
    private static void sleepBetweenTries() {
        try {
            Thread.sleep(WAIT_MILLIS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
