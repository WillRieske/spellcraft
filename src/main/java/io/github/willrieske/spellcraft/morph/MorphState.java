package io.github.willrieske.spellcraft.morph;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;

/**
 * What a morphed player is: the kind of mob, and the change that is running, if any. A player with no state is
 * themself. Saved with the player, never synced and never copied on death. Morph Part 3 spec §4.
 *
 * @param kind the kind the player is
 * @param change the change in progress, or empty when the player has finished changing
 */
public record MorphState(EntityType<?> kind, Optional<Change> change) {
    /**
     * A change in progress.
     *
     * @param ticks the ticks done so far
     * @param startScale the shell's scale when the change began
     * @param reversing whether the change is running back (no room to grow)
     * @param from the entry of the shape being left, or empty when that was the player themself (or could not be read)
     */
    public record Change(int ticks, float startScale, boolean reversing, Optional<MorphEntry> from) {
        /** How a change is saved. {@code from} that cannot be read becomes empty instead of losing the state. */
        static final Codec<Change> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                        Codec.INT.fieldOf("ticks").forGetter(Change::ticks),
                        Codec.FLOAT.fieldOf("start_scale").forGetter(Change::startScale),
                        Codec.BOOL.fieldOf("reversing").forGetter(Change::reversing),
                        MorphEntryCodec.ENTRY.lenientOptionalFieldOf("from").forGetter(Change::from))
                .apply(instance, Change::new));
    }

    /** How a state is saved. */
    public static final MapCodec<MorphState> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                    BuiltInRegistries.ENTITY_TYPE.byNameCodec().fieldOf("kind").forGetter(MorphState::kind),
                    Change.CODEC.optionalFieldOf("change").forGetter(MorphState::change))
            .apply(instance, MorphState::new));
}
