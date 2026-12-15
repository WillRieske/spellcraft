package io.github.willrieske.spellcraft.inventing;

import io.github.willrieske.spellcraft.Spellcraft;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Each running server's book. A store is made when its server starts (or at the first {@link #of} for it, if that
 * comes first), and the start reads the file, so a broken file is set aside, and a warning logged, then. A GameTest
 * server always gets a book in memory, because every Gradle run shares the {@code run/} folder and a test run must
 * never write into the dev game's book.
 *
 * <p>Inventing spec §8.1.
 */
@EventBusSubscriber(modid = Spellcraft.MODID)
public final class Books {
    /** The book's path under the game folder. */
    private static final String FILE = "spellcraft/book-of-inventions.json";

    /** Each running server's book. */
    private static final Map<MinecraftServer, Book> BOOKS = new ConcurrentHashMap<>();

    /** Not instantiable: every member is static. */
    private Books() {}

    /** The book of {@code server}. */
    public static Book of(MinecraftServer server) {
        return BOOKS.computeIfAbsent(server, Books::open);
    }

    /** Makes the book of a server that has none yet. */
    private static Book open(MinecraftServer server) {
        if (server instanceof GameTestServer) {
            return new Book(new MemoryBookStore());
        }
        return new Book(new FileBookStore(FMLPaths.GAMEDIR.get().resolve(FILE)));
    }

    /** Opens the book as the server starts, so a file that is not a book is set aside then, not at first use. */
    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        of(event.getServer()).snapshot();
    }

    /** Forgets a stopped server's book, so the next server reads the file anew. */
    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        BOOKS.remove(event.getServer());
    }
}
