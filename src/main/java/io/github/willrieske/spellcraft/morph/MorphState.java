package io.github.willrieske.spellcraft.morph;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;

/**
 * What a morphed player is: the kind of mob, and the change that is running, if any. A player with no state is
 * themself. Saved with the player, never synced and never copied on death. Morph Part 3 spec §4.
 *
 * @param kind the kind the player is
 * @param change the change in progress, or empty when the player has finished changing
 * @param lift the health that the half-heart floor added when the player took this shape, in points of this shape, or 0
 *     (Morph spec §6.7). The next change of shape takes it off before it scales the health. A state saved before the
 *     field existed loads with 0, and so does a saved value that is negative, not a number or infinite.
 */
public record MorphState(EntityType<?> kind, Optional<Change> change, float lift) {
    /** Reads a lift that is negative, not a number or infinite as 0. */
    public MorphState {
        if (!(lift > 0.0F) || !Float.isFinite(lift)) {
            lift = 0.0F;
        }
    }

    /**
     * A state whose health the floor did not lift.
     *
     * @param kind the kind the player is
     * @param change the change in progress, or empty
     */
    public MorphState(EntityType<?> kind, Optional<Change> change) {
        this(kind, change, 0.0F);
    }

    /**
     * A change in progress.
     *
     * @param ticks the ticks done so far
     * @param startScale the shell's scale when the change began
     * @param reversing whether the change is running back (no room to grow)
     * @param from the entry of the shape being left, or empty when that was the player themself (or could not be read)
     * @param removed the effects the change took from the player because the new kind is immune to them; a reversal
     *     that ends in the old shape gives them back (Morph spec §6.7). A change saved before the field existed has
     *     none.
     */
    public record Change(
            int ticks,
            float startScale,
            boolean reversing,
            Optional<MorphEntry> from,
            List<MobEffectInstance> removed) {
        /**
         * A change that removed no effects.
         *
         * @param ticks the ticks done so far
         * @param startScale the shell's scale when the change began
         * @param reversing whether the change is running back
         * @param from the entry of the shape being left, or empty
         */
        public Change(int ticks, float startScale, boolean reversing, Optional<MorphEntry> from) {
            this(ticks, startScale, reversing, from, List.of());
        }

        /**
         * The same change with other removed effects.
         *
         * @param kept the effects the change removed and that a reversal still gives back
         * @return the change, with the same start, ticks, direction and old shape
         */
        Change withRemoved(List<MobEffectInstance> kept) {
            return new Change(ticks, startScale, reversing, from, kept);
        }

        /**
         * The same change at another tick and direction.
         *
         * @param newTicks the ticks done
         * @param nowReversing whether it now runs back
         * @return the change, with the same start, old shape and removed effects
         */
        Change at(int newTicks, boolean nowReversing) {
            return new Change(newTicks, startScale, nowReversing, from, removed);
        }

        /** How a change is saved. {@code from} that cannot be read becomes empty instead of losing the state. */
        static final Codec<Change> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                        Codec.INT.fieldOf("ticks").forGetter(Change::ticks),
                        Codec.FLOAT.fieldOf("start_scale").forGetter(Change::startScale),
                        Codec.BOOL.fieldOf("reversing").forGetter(Change::reversing),
                        MorphEntryCodec.FROM.forGetter(Change::from),
                        MobEffectInstance.CODEC
                                .listOf()
                                .lenientOptionalFieldOf("removed", List.of())
                                .forGetter(Change::removed))
                .apply(instance, Change::new));
    }

    /** How a state is saved. */
    public static final MapCodec<MorphState> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                    BuiltInRegistries.ENTITY_TYPE.byNameCodec().fieldOf("kind").forGetter(MorphState::kind),
                    Change.CODEC.optionalFieldOf("change").forGetter(MorphState::change),
                    Codec.FLOAT.optionalFieldOf("lift", 0.0F).forGetter(MorphState::lift))
            .apply(instance, MorphState::new));
}
