package io.github.willrieske.spellcraft.morph;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.MapLike;
import com.mojang.serialization.RecordBuilder;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.nbt.CompoundTag;
import org.slf4j.Logger;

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

    private static final Logger LOGGER = LogUtils.getLogger();

    /**
     * The optional field {@code from} of a change: absent, or an entry. An entry that cannot be read becomes empty and
     * is logged once at warn (the state loads without it instead of being lost).
     */
    static final MapCodec<Optional<MorphEntry>> FROM = new MapCodec<>() {
        @Override
        public <T> Stream<T> keys(DynamicOps<T> ops) {
            return Stream.of(ops.createString("from"));
        }

        @Override
        public <T> DataResult<Optional<MorphEntry>> decode(DynamicOps<T> ops, MapLike<T> input) {
            T value = input.get("from");
            if (value == null) {
                return DataResult.success(Optional.empty());
            }
            DataResult<MorphEntry> parsed = ENTRY.parse(ops, value);
            parsed.error()
                    .ifPresent(error ->
                            LOGGER.warn("Dropping the old shape of a saved morph change: {}", error.message()));
            return DataResult.success(parsed.result());
        }

        @Override
        public <T> RecordBuilder<T> encode(Optional<MorphEntry> input, DynamicOps<T> ops, RecordBuilder<T> prefix) {
            return input.map(entry -> prefix.add("from", ENTRY.encodeStart(ops, entry)))
                    .orElse(prefix);
        }
    };

    private MorphEntryCodec() {}
}
