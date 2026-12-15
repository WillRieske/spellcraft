package io.github.willrieske.spellcraft.inventing;

import io.github.willrieske.spellcraft.Spellcraft;
import io.github.willrieske.spellcraft.inventing.rules.DurabilityRule;
import io.github.willrieske.spellcraft.inventing.rules.NameRule;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * The two fields a player types at the Inventing Table, sent to the server as they type. Vanilla cannot carry them:
 * its only packet for typed text in a container is the anvil's rename, which the server accepts only with an anvil
 * open, and a menu button carries one number.
 *
 * <p>Inventing spec §10.2.
 *
 * @param name the name field, at most 32 characters
 * @param durability the durability field, at most 10 characters
 */
public record InventingText(String name, String durability) implements CustomPacketPayload {
    /** The packet's type id. */
    public static final CustomPacketPayload.Type<InventingText> TYPE =
            new CustomPacketPayload.Type<>(Spellcraft.id("inventing_text"));

    /** The codec. Its length limits refuse anything longer, on both sides. */
    public static final StreamCodec<ByteBuf, InventingText> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(NameRule.MAX_LENGTH),
            InventingText::name,
            ByteBufCodecs.stringUtf8(DurabilityRule.MAX_TEXT),
            InventingText::durability,
            InventingText::new);

    /** Says which packet this is. */
    @Override
    public CustomPacketPayload.Type<InventingText> type() {
        return TYPE;
    }
}
