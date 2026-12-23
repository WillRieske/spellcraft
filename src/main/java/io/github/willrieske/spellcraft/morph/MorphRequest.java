package io.github.willrieske.spellcraft.morph;

import io.github.willrieske.spellcraft.Spellcraft;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * The client's "I would like to be this shape": Morph's one serverbound payload. A request, never a command:
 * {@link Morphing#request} checks everything. Morph spec §4.10; Morph Part 3 spec §9.
 *
 * @param kind the kind's registry id, or empty for "Yourself"
 */
public record MorphRequest(Optional<Identifier> kind) implements CustomPacketPayload {
    /** The payload id, {@code spellcraft:morph_request}. */
    public static final Type<MorphRequest> TYPE = new Type<>(Spellcraft.id("morph_request"));

    /** Writes the id as an optional string. */
    public static final StreamCodec<ByteBuf, MorphRequest> STREAM_CODEC =
            Identifier.STREAM_CODEC.apply(ByteBufCodecs::optional).map(MorphRequest::new, MorphRequest::kind);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
