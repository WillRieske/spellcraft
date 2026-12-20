package io.github.willrieske.spellcraft.morph;

import io.github.willrieske.spellcraft.spell.rules.Rainbow;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * The last collect of a player: the words under "You acquired a mob!" and the game time it happened. The client
 * shows the words only when that time is a few ticks from its own level time, so a value that arrives later with a
 * login or a dimension change shows nothing. It holds nothing private. Morph spec §2.7, §13 (Just acquired).
 *
 * @param label the mob's name, with its name tag in brackets if it has one
 * @param gameTime the level time of the collect, or {@link Rainbow#NO_COLLECT} for none
 */
public record JustAcquired(Component label, long gameTime) {
    /** No collect yet. */
    public static final JustAcquired NONE = new JustAcquired(Component.empty(), Rainbow.NO_COLLECT);

    /** The label as a component (styled names included) and the time. */
    public static final StreamCodec<RegistryFriendlyByteBuf, JustAcquired> STREAM_CODEC = StreamCodec.composite(
            ComponentSerialization.TRUSTED_STREAM_CODEC,
            JustAcquired::label,
            ByteBufCodecs.VAR_LONG,
            JustAcquired::gameTime,
            JustAcquired::new);
}
