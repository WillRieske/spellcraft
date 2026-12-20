package io.github.willrieske.spellcraft.morph;

import com.mojang.logging.LogUtils;
import io.github.willrieske.spellcraft.Spellcraft;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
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
     * An appearance larger than this is sent without its name tag (only a huge command-made name gets there), so a
     * full library stays far below the payload limits (docs/api-notes.md §29, Library size). This plan's decision 3.
     */
    public static final int MAX_APPEARANCE_BYTES = 8192;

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
    }

    /** The list of entries, at most {@link #MAX_ENTRIES}. */
    public static final StreamCodec<ByteBuf, MorphLibraryPayload> STREAM_CODEC = Entry.STREAM_CODEC
            .apply(ByteBufCodecs.list(MAX_ENTRIES))
            .map(MorphLibraryPayload::new, MorphLibraryPayload::entries);

    private static final Logger LOGGER = LogUtils.getLogger();

    /** Keeps an unchangeable copy of the list. */
    public MorphLibraryPayload {
        entries = List.copyOf(entries);
    }

    /**
     * The payload for {@code library}: its readable entries (the unread ones are the server's alone).
     *
     * @param library the library
     * @return the payload
     */
    public static MorphLibraryPayload of(MorphLibrary library) {
        List<Entry> entries = new ArrayList<>();
        for (MorphEntry entry : library.entries()) {
            Identifier kind = BuiltInRegistries.ENTITY_TYPE.getKey(entry.kind());
            CompoundTag appearance = entry.appearance().copy();
            if (appearance.sizeInBytes() > MAX_APPEARANCE_BYTES) {
                LOGGER.warn("Sending the morph entry of {} without its name tag: its appearance is too large", kind);
                appearance.remove("CustomName");
                if (appearance.sizeInBytes() > MAX_APPEARANCE_BYTES) {
                    appearance = new CompoundTag();
                }
            }
            entries.add(new Entry(kind, appearance, entry.owner()));
        }
        return new MorphLibraryPayload(entries);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
