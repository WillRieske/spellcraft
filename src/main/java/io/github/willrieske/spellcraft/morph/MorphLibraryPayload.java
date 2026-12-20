package io.github.willrieske.spellcraft.morph;

import com.mojang.logging.LogUtils;
import io.github.willrieske.spellcraft.Spellcraft;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;

/**
 * The library, sent from the server to its own player only: vanilla syncs no per-player collection, and NeoForge's
 * attachment sync would send a player's attachment to every player who sees them (docs/api-notes.md §29, Attachment
 * sync). It carries what the screens need and nothing else: each entry's kind, appearance (the name tag inside it) and
 * owner's name. The client keeps it and decides nothing with it. Morph spec §13, §15.
 *
 * @param entries the library's readable entries, in order
 */
public record MorphLibraryPayload(List<Entry> entries) implements CustomPacketPayload {
    /** More entries than any registry holds kinds; the decoder refuses a longer list. */
    public static final int MAX_ENTRIES = 4096;

    /**
     * An appearance larger than this is sent without its name tag, and one still larger with an empty appearance (only
     * a huge command-made name, or a mod's large data, gets there). Morph spec §21, Decided in the plan, item 3.
     */
    public static final int MAX_APPEARANCE_BYTES = 8192;

    /**
     * What the entries' encoded bytes may add up to before the rest are sent with an empty appearance and owner, so
     * the whole payload stays far below the 1 048 576 bytes a clientbound payload may hold (docs/api-notes.md §30,
     * The library payload's size). Morph spec §13, §21.
     */
    public static final int BUDGET_BYTES = 512 * 1024;

    /** The longest owner name sent, in characters; a longer one is cut. */
    public static final int MAX_OWNER_CHARS = 64;

    /** The payload id, {@code spellcraft:morph_library}. */
    public static final Type<MorphLibraryPayload> TYPE = new Type<>(Spellcraft.id("morph_library"));

    /**
     * One entry as sent.
     *
     * @param kind the kind's id
     * @param appearance the appearance details, name tag included
     * @param owner the owner's name, or empty
     */
    public record Entry(Identifier kind, CompoundTag appearance, String owner) {
        private static final StreamCodec<ByteBuf, Entry> STREAM_CODEC = StreamCodec.composite(
                Identifier.STREAM_CODEC,
                Entry::kind,
                ByteBufCodecs.COMPOUND_TAG,
                Entry::appearance,
                ByteBufCodecs.STRING_UTF8,
                Entry::owner,
                Entry::new);

        /**
         * How many bytes this entry takes on the wire.
         *
         * @return the encoded size
         */
        public int encodedSize() {
            ByteBuf scratch = Unpooled.buffer();
            try {
                STREAM_CODEC.encode(scratch, this);
                return scratch.readableBytes();
            } finally {
                scratch.release();
            }
        }
    }

    /** The list of entries, at most {@link #MAX_ENTRIES}. */
    public static final StreamCodec<ByteBuf, MorphLibraryPayload> STREAM_CODEC = Entry.STREAM_CODEC
            .apply(ByteBufCodecs.list(MAX_ENTRIES))
            .map(MorphLibraryPayload::new, MorphLibraryPayload::entries);

    private static final Logger LOGGER = LogUtils.getLogger();

    /** What was already warned about in this run, so each is logged once and not on every send. */
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();

    /** Keeps an unchangeable copy of the list. */
    public MorphLibraryPayload {
        entries = List.copyOf(entries);
    }

    /**
     * The payload for {@code library}: its readable entries (the unread ones are the server's alone). An appearance
     * over {@link #MAX_APPEARANCE_BYTES} loses its name tag, and then everything if it is still over; an owner's name
     * is cut to {@link #MAX_OWNER_CHARS}; and once the entries' encoded sizes add up to {@link #BUDGET_BYTES}, every
     * entry after that is sent with an empty appearance and owner. So the payload cannot reach the packet limit, and a
     * big library never costs its owner the connection. Each degraded send is logged once per run. Morph spec §13, §21.
     *
     * @param library the library
     * @return the payload
     */
    public static MorphLibraryPayload of(MorphLibrary library) {
        List<Entry> entries = new ArrayList<>();
        long total = 0;
        for (MorphEntry entry : library.entries()) {
            Identifier kind = BuiltInRegistries.ENTITY_TYPE.getKey(entry.kind());
            CompoundTag appearance = entry.appearance().copy();
            if (appearance.sizeInBytes() > MAX_APPEARANCE_BYTES) {
                warnOnce(
                        kind + " name",
                        "Sending the morph entry of {} without its name tag: its appearance is too large",
                        kind);
                appearance.remove("CustomName");
                if (appearance.sizeInBytes() > MAX_APPEARANCE_BYTES) {
                    warnOnce(
                            kind + " all",
                            "Sending the morph entry of {} with an empty appearance: it is still too large",
                            kind);
                    appearance = new CompoundTag();
                }
            }
            Entry sent = new Entry(kind, appearance, cut(entry.owner()));
            int size = sent.encodedSize();
            if (total + size > BUDGET_BYTES) {
                warnOnce(
                        "budget",
                        "Sending morph entries with an empty appearance and owner: the library is too large for one packet");
                sent = new Entry(kind, new CompoundTag(), "");
                size = sent.encodedSize();
            }
            total += size;
            entries.add(sent);
        }
        return new MorphLibraryPayload(entries);
    }

    /** {@code owner} cut to {@link #MAX_OWNER_CHARS} characters, never in the middle of a surrogate pair. */
    private static String cut(String owner) {
        if (owner.length() <= MAX_OWNER_CHARS) {
            return owner;
        }
        int end = MAX_OWNER_CHARS;
        if (Character.isHighSurrogate(owner.charAt(end - 1))) {
            end--;
        }
        return owner.substring(0, end);
    }

    /** Logs {@code message} the first time {@code key} is seen in this run. */
    private static void warnOnce(String key, String message, Object... arguments) {
        if (WARNED.add(key)) {
            LOGGER.warn(message, arguments);
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
