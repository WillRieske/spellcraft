package io.github.willrieske.spellcraft.morph;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.willrieske.spellcraft.Spellcraft;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.Optional;
import net.minecraft.network.codec.ByteBufCodecs;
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

    /**
     * When the buffer holds an id that is not well formed, should decoding throw (vanilla then drops the sender's
     * connection), so a forged packet never reaches {@link Morphing#request}.
     *
     * <p>Method under test: {@link MorphRequest#STREAM_CODEC}
     */
    @Test
    void aMalformedIdFailsToDecode() {
        // Arrange: present flag, then a string that is no identifier
        ByteBuf buffer = Unpooled.buffer();
        ByteBufCodecs.BOOL.encode(buffer, true);
        ByteBufCodecs.STRING_UTF8.encode(buffer, "Not An:Id!!");

        // Act & Assert
        assertThatThrownBy(() -> MorphRequest.STREAM_CODEC.decode(buffer)).isInstanceOf(RuntimeException.class);
    }
}
