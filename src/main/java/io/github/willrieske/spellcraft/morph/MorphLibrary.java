package io.github.willrieske.spellcraft.morph;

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
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.attachment.IAttachmentCopyHandler;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.attachment.IAttachmentSerializer;

/**
 * One player's collected mobs: at most one entry per kind, in the order collected, plus the saved entries it cannot
 * read now (a removed mod's kind, bad data), kept raw: not shown, not counted, written back unchanged, so a mod's kinds
 * return with the mod and one bad entry never costs the others. Only the server thread touches it. Morph spec §1.9, §13,
 * §17.
 */
public final class MorphLibrary {
    /** The saved list's key. */
    private static final String ENTRIES = "entries";

    /** Any saved value, as it is: so one odd element cannot fail the whole list's decode. */
    private static final Codec<List<Dynamic<?>>> RAW_LIST = Codec.PASSTHROUGH.listOf();

    /**
     * Reads entry by entry; writes the readable entries, then the unread ones as they were read. Never throws for bad
     * data: a list that cannot be read at all is an empty library. Morph spec §13.
     */
    public static final IAttachmentSerializer<MorphLibrary> SERIALIZER = new IAttachmentSerializer<>() {
        @Override
        public MorphLibrary read(IAttachmentHolder holder, ValueInput input) {
            MorphLibrary library = new MorphLibrary();
            for (Dynamic<?> saved : input.read(ENTRIES, RAW_LIST).orElse(List.of())) {
                library.readOne(saved.convert(NbtOps.INSTANCE).getValue());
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
            output.store(ENTRIES, RAW_LIST, saved);
            return true;
        }
    };

    /** The copy a death makes: the raw data as it is, with no decode, so a bad entry cannot break a respawn. */
    public static final IAttachmentCopyHandler<MorphLibrary> COPY = (library, holder, registries) -> library.copy();

    private final Map<EntityType<?>, MorphEntry> entries = new LinkedHashMap<>();
    private final List<Tag> unread = new ArrayList<>();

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
        return copy;
    }

    /** Reads one saved entry: a readable one of a new kind is added; anything else is kept raw. */
    private void readOne(Tag saved) {
        MorphEntry entry = saved instanceof CompoundTag tag ? MorphEntry.load(tag) : null;
        if (entry == null || entries.containsKey(entry.kind())) {
            unread.add(saved.copy());
            return;
        }
        entries.put(entry.kind(), entry);
    }
}
