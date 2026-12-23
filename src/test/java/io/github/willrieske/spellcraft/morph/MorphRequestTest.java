package io.github.willrieske.spellcraft.morph;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.willrieske.spellcraft.Spellcraft;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Morph Part 3 spec §9; Morph spec §4.10. */
class MorphRequestTest {
    /**
     * When a request names a kind, should it come back equal from a buffer.
     *
     * <p>Method under test: {@link MorphRequest#STREAM_CODEC}
     */
    @Test
    void aRequestWithAKindSurvivesTheWire() {
        // Arrange
        MorphRequest request = new MorphRequest(Optional.of(Spellcraft.id("wolf")));
        ByteBuf buffer = Unpooled.buffer();

        // Act
        MorphRequest.STREAM_CODEC.encode(buffer, request);
        MorphRequest back = MorphRequest.STREAM_CODEC.decode(buffer);

        // Assert
        assertThat(back).isEqualTo(request);
    }

    /**
     * When a request names no kind (Yourself), should it come back equal from a buffer.
     *
     * <p>Method under test: {@link MorphRequest#STREAM_CODEC}
     */
    @Test
    void aRequestForYourselfSurvivesTheWire() {
        // Arrange
        MorphRequest request = new MorphRequest(Optional.empty());
        ByteBuf buffer = Unpooled.buffer();

        // Act
        MorphRequest.STREAM_CODEC.encode(buffer, request);
        MorphRequest back = MorphRequest.STREAM_CODEC.decode(buffer);

        // Assert
        assertThat(back).isEqualTo(request);
    }
}
