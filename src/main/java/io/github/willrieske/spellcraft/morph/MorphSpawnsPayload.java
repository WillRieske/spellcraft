package io.github.willrieske.spellcraft.morph;

import com.mojang.logging.LogUtils;
import io.github.willrieske.spellcraft.Spellcraft;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import org.slf4j.Logger;

/**
 * Which kinds spawn in which dimension, sent to each player once, at login: spawn lists live only on the server. The
 * kinds go as registry numbers. Morph spec §15; Morph Part 5 spec §4.5.
 *
 * @param kinds the kinds by the dimension's id
 */
public record MorphSpawnsPayload(Map<Identifier, List<EntityType<?>>> kinds) implements CustomPacketPayload {
    /** Far below the 1 048 576 bytes a clientbound payload may hold, as {@link MorphLibraryPayload#BUDGET_BYTES}. */
    public static final int BUDGET_BYTES = 512 * 1024;

    /** The most bytes a registry number takes on the wire. */
    private static final int KIND_BYTES = 5;

    /** The most bytes the length of an id and the length of a list take. */
    private static final int LENGTH_BYTES = 10;

    /** The payload id, {@code spellcraft:morph_spawns}. */
    public static final Type<MorphSpawnsPayload> TYPE = new Type<>(Spellcraft.id("morph_spawns"));

    /** The payload on the wire. */
    public static final StreamCodec<RegistryFriendlyByteBuf, MorphSpawnsPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs
                    .<RegistryFriendlyByteBuf, Identifier, List<EntityType<?>>, Map<Identifier, List<EntityType<?>>>>
                            map(
                                    LinkedHashMap::new,
                                    Identifier.STREAM_CODEC,
                                    ByteBufCodecs.registry(Registries.ENTITY_TYPE)
                                            .apply(ByteBufCodecs.list())),
            MorphSpawnsPayload::kinds,
            MorphSpawnsPayload::new);

    private static final Logger LOGGER = LogUtils.getLogger();

    /**
     * The payload for {@code places}. A dimension that would take it past {@code budget} bytes is logged and left out.
     *
     * @param places the kinds by dimension
     * @param budget the most bytes, counted generously
     * @return the payload
     */
    public static MorphSpawnsPayload of(Map<Identifier, Set<EntityType<?>>> places, int budget) {
        Map<Identifier, List<EntityType<?>>> sent = new LinkedHashMap<>();
        int total = 0;
        for (Map.Entry<Identifier, Set<EntityType<?>>> place : places.entrySet()) {
            int size = place.getKey().toString().length()
                    + LENGTH_BYTES
                    + KIND_BYTES * place.getValue().size();
            if (total + size > budget) {
                LOGGER.warn("The spawn places of {} do not fit in one packet; leaving them out", place.getKey());
                continue;
            }
            total += size;
            sent.put(place.getKey(), List.copyOf(place.getValue()));
        }
        return new MorphSpawnsPayload(sent);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
