package io.github.willrieske.spellcraft.spell.rules;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.constraints.IntRange;
import net.jqwik.api.constraints.LongRange;

/** Invariants of the freeze marker. Morph spec §2.5, §14 (Freeze). */
class MorphFreezePropertiesTest {
    /**
     * For any flag, marker, time and length, should an answer that is present end exactly {@code ticks} from now, and
     * be absent only for a flag held with no marker.
     *
     * <p>Method under test: {@link MorphFreeze#freeze}
     */
    @Property
    void aPresentAnswerAlwaysEndsTicksFromNow(
            @ForAll boolean hasNoAi,
            @ForAll boolean hasMarker,
            @ForAll boolean markerSetFlag,
            @ForAll @LongRange(min = 0, max = 1_000_000) long now,
            @ForAll @LongRange(min = 0, max = 1_000_000) long oldEnd,
            @ForAll @IntRange(min = 1, max = 100_000) int ticks) {
        // Arrange
        Optional<MorphFreeze.State> current =
                hasMarker ? Optional.of(new MorphFreeze.State(oldEnd, markerSetFlag)) : Optional.empty();

        // Act
        Optional<MorphFreeze.State> answer = MorphFreeze.freeze(hasNoAi, current, now, ticks);

        // Assert
        assertThat(answer.isEmpty()).isEqualTo(hasNoAi && !hasMarker);
        answer.ifPresent(state -> assertThat(state.endsAt()).isEqualTo(now + ticks));
    }
}
