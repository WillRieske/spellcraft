package io.github.willrieske.spellcraft.morph;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.Dynamic;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.attachment.IAttachmentCopyHandler;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.attachment.IAttachmentSerializer;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/**
 * One player's collected mobs: at most one entry per kind, in the order collected, plus the saved entries it cannot
 * read now (a removed mod's kind, bad data), kept raw: not shown, not counted, written back unchanged, so a mod's kinds
 * return with the mod and one bad entry never costs the others. A saved {@code entries} value that is not a list at all
 * is kept raw too (and, if the file also has an {@code entries_unreadable} value, which only a hand edit can do, that one
 * is kept beside it under {@code entries_unreadable_extra}, so neither is lost). Only the server thread touches it. Morph spec §1.9, §13, §17.
 */
public final class MorphLibrary {
    /** The saved list's key. */
    private static final String ENTRIES = "entries";

    /**
     * Where a saved {@code entries} value that is not a list waits when the library also has entries to save: the
     * list needs the {@link #ENTRIES} key then.
     */
    private static final String UNREADABLE = "entries_unreadable";

    /**
     * Where a second kept value waits: only a hand-edited file holds both a non-list {@code entries} and an
     * {@link #UNREADABLE} value, and the two must each come back, so the earlier one is written here.
     */
    private static final String UNREADABLE_EXTRA = "entries_unreadable_extra";

    /** Any saved value, as it is: so one odd element cannot fail the whole list's decode. */
    private static final Codec<List<Dynamic<?>>> RAW_LIST = Codec.PASSTHROUGH.listOf();

    private static final Logger LOGGER = LogUtils.getLogger();

    /**
     * Reads entry by entry; writes the readable entries, then the unread ones as they were read. Never throws for bad
     * data: a value that is not a list is an empty library that writes the value back as it was. Logs one warning per
     * read with how many entries it kept raw as corrupt or duplicate (not for an unknown kind, which is normal while a
     * mod is missing). Morph spec §13, §17.
     */
    public static final IAttachmentSerializer<MorphLibrary> SERIALIZER = new IAttachmentSerializer<>() {
        @Override
        public MorphLibrary read(IAttachmentHolder holder, ValueInput input) {
            MorphLibrary library = new MorphLibrary();
            input.read(UNREADABLE, Codec.PASSTHROUGH)
                    .ifPresent(raw -> library.unreadableList =
                            raw.convert(NbtOps.INSTANCE).getValue());
            input.read(UNREADABLE_EXTRA, Codec.PASSTHROUGH)
                    .ifPresent(raw -> library.unreadableExtra =
                            raw.convert(NbtOps.INSTANCE).getValue());
            Optional<Dynamic<?>> saved = input.read(ENTRIES, Codec.PASSTHROUGH);
            if (saved.isPresent()) {
                Tag value = saved.get().convert(NbtOps.INSTANCE).getValue();
                if (value instanceof ListTag list) {
                    for (Tag element : list) {
                        library.readOne(element);
                    }
                } else {
                    if (library.unreadableList != null) {
                        library.unreadableExtra = library.unreadableList;
                    }
                    library.unreadableList = value;
                    LOGGER.warn("Keeping a morph library's entries raw: the saved value is not a list");
                }
            }
            if (library.suspect > 0) {
                LOGGER.warn(
                        "Kept {} morph library entries raw: they are corrupt or a repeat of a kind already read",
                        library.suspect);
            }
            return library;
        }

        @Override
        public boolean write(MorphLibrary library, ValueOutput output) {
            List<Dynamic<?>> saved = new ArrayList<>();
            for (MorphEntry entry : library.entries.values()) {
                saved.add(new Dynamic<>(NbtOps.INSTANCE, entry.save()));
            }
            for (Tag raw : library.unread) {
                saved.add(new Dynamic<>(NbtOps.INSTANCE, raw.copy()));
            }
            Tag unreadable = library.unreadableList;
            Tag extra = library.unreadableExtra;
            if (unreadable != null && saved.isEmpty()) {
                output.store(ENTRIES, Codec.PASSTHROUGH, new Dynamic<>(NbtOps.INSTANCE, unreadable.copy()));
            } else {
                output.store(ENTRIES, RAW_LIST, saved);
                if (unreadable != null) {
                    output.store(UNREADABLE, Codec.PASSTHROUGH, new Dynamic<>(NbtOps.INSTANCE, unreadable.copy()));
                }
            }
            if (extra != null) {
                output.store(UNREADABLE_EXTRA, Codec.PASSTHROUGH, new Dynamic<>(NbtOps.INSTANCE, extra.copy()));
            }
            return true;
        }
    };

    /** The copy a death makes: the raw data as it is, with no decode, so a bad entry cannot break a respawn. */
    public static final IAttachmentCopyHandler<MorphLibrary> COPY = (library, holder, registries) -> library.copy();

    private final Map<EntityType<?>, MorphEntry> entries = new LinkedHashMap<>();
    private final List<Tag> unread = new ArrayList<>();

    /** A saved {@code entries} value that was not a list, or null. Written back as it was. */
    private @Nullable Tag unreadableList;

    /** A second kept value (a hand-edited file's {@code entries_unreadable} beside a non-list {@code entries}), or null. */
    private @Nullable Tag unreadableExtra;

    /** How many entries the last read kept raw as corrupt or duplicate (not as an unknown kind). */
    private int suspect;

    /**
     * Whether the library has an entry of {@code kind}.
     *
     * @param kind any kind
     * @return true if it has one
     */
    public boolean has(EntityType<?> kind) {
        return entries.containsKey(kind);
    }

    /**
     * The entry of {@code kind}.
     *
     * @param kind any kind
     * @return the entry, or empty
     */
    public Optional<MorphEntry> get(EntityType<?> kind) {
        return Optional.ofNullable(entries.get(kind));
    }

    /**
     * Adds {@code entry}, or replaces the entry of its kind (a swap keeps the kind's place in the order).
     *
     * @param entry the entry
     */
    public void put(MorphEntry entry) {
        entries.put(entry.kind(), entry);
    }

    /**
     * The readable entries, in the order collected.
     *
     * @return a read-only view
     */
    public Collection<MorphEntry> entries() {
        return Collections.unmodifiableCollection(entries.values());
    }

    /**
     * How many saved entries cannot be read now.
     *
     * @return the count
     */
    public int unreadCount() {
        return unread.size();
    }

    /**
     * Whether the saved {@code entries} value was not a list, and is kept raw.
     *
     * @return true if it is
     */
    public boolean hasUnreadableList() {
        return unreadableList != null;
    }

    /**
     * A deep copy, raw entries included as they are.
     *
     * @return the copy
     */
    public MorphLibrary copy() {
        MorphLibrary copy = new MorphLibrary();
        for (MorphEntry entry : entries.values()) {
            copy.entries.put(entry.kind(), new MorphEntry(entry.kind(), entry.appearance(), entry.owner()));
        }
        for (Tag raw : unread) {
            copy.unread.add(raw.copy());
        }
        if (unreadableList != null) {
            copy.unreadableList = unreadableList.copy();
        }
        if (unreadableExtra != null) {
            copy.unreadableExtra = unreadableExtra.copy();
        }
        return copy;
    }

    /** Reads one saved entry: a readable one of a new kind is added; anything else is kept raw. */
    private void readOne(Tag saved) {
        MorphEntry entry = saved instanceof CompoundTag tag ? MorphEntry.load(tag) : null;
        if (entry == null || entries.containsKey(entry.kind())) {
            boolean unknownKind =
                    entry == null && saved instanceof CompoundTag tag && MorphEntry.hasUnregisteredKind(tag);
            if (!unknownKind) {
                suspect++;
            }
            unread.add(saved.copy());
            return;
        }
        entries.put(entry.kind(), entry);
    }
}
