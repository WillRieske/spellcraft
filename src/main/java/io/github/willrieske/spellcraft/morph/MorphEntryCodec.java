package io.github.willrieske.spellcraft.morph;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.nbt.CompoundTag;

/**
 * The codec of a {@link MorphEntry} inside a {@link MorphState}. Kept in a class of its own so that neither
 * {@code MorphState} nor its {@code Change} record runs the other's static initializer first. Morph Part 3 spec §4.
 */
final class MorphEntryCodec {
    /**
     * An entry through its own save form, so the data fixer and the appearance filter run on it as they do in the
     * library. A tag that does not load is a codec error.
     */
    static final Codec<MorphEntry> ENTRY = CompoundTag.CODEC.comapFlatMap(
            tag -> {
                MorphEntry entry = MorphEntry.load(tag);
                return entry == null ? DataResult.error(() -> "unreadable morph entry") : DataResult.success(entry);
            },
            MorphEntry::save);

    private MorphEntryCodec() {}
}
