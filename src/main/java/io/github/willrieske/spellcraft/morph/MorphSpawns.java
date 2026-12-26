package io.github.willrieske.spellcraft.morph;

import com.mojang.logging.LogUtils;
import io.github.willrieske.spellcraft.Spellcraft;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.attribute.EnvironmentAttributeMap;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Works out in which dimensions each kind spawns by itself, from the spawn lists of the biomes a dimension can place and
 * of the structures it can generate. Only the server has these lists. Morph spec §5.7; Morph Part 5 spec §4.
 */
@EventBusSubscriber(modid = Spellcraft.MODID)
public final class MorphSpawns {
    private static final Logger LOGGER = LogUtils.getLogger();

    /** The running server's payload, worked out at the first login. Server thread only. */
    private static @Nullable MorphSpawnsPayload payload;

    private MorphSpawns() {}

    /**
     * The collectable kinds that one dimension's spawn lists name.
     *
     * @param dimension the attributes of the dimension's type; each biome's are applied on top of them
     * @param biomes every biome the dimension can place
     * @param sets the structure sets; a structure counts only when one of its biomes is among {@code biomes}, because one
     *     set can serve several dimensions
     * @return the kinds
     */
    public static Set<EntityType<?>> kinds(
            EnvironmentAttributeMap dimension, Set<Holder<Biome>> biomes, Stream<? extends Holder<StructureSet>> sets) {
        Set<EntityType<?>> kinds = new LinkedHashSet<>();
        MobSpawnSettings base = dimension.applyModifier(
                EnvironmentAttributes.NATURAL_MOB_SPAWNS, EnvironmentAttributes.NATURAL_MOB_SPAWNS.defaultValue());
        for (Holder<Biome> biome : biomes) {
            MobSpawnSettings spawns = biome.value()
                    .getModifiedEnvironmentAttributes()
                    .applyModifier(EnvironmentAttributes.NATURAL_MOB_SPAWNS, base);
            for (MobCategory category : spawns.definedCategories()) {
                add(kinds, spawns.getMobsToSpawn(category));
            }
        }
        sets.flatMap(set -> set.value().structures().stream())
                .map(entry -> entry.structure().value())
                .filter(structure -> structure.biomes().stream().anyMatch(biomes::contains))
                .forEach(structure ->
                        structure.spawnOverrides().values().forEach(override -> add(kinds, override.spawns())));
        return kinds;
    }

    private static void add(Set<EntityType<?>> kinds, WeightedList<MobSpawnSettings.SpawnerData> spawns) {
        spawns.unwrap().stream()
                .map(weighted -> weighted.value().type())
                .filter(MorphKinds::isCollectable)
                .forEach(kinds::add);
    }

    /**
     * Asks each dimension for its kinds; one that throws is logged and left out, so a login never fails for it.
     *
     * @param dimensions how to work out each dimension's kinds, by id
     * @return the kinds by dimension
     */
    public static Map<Identifier, Set<EntityType<?>>> collect(
            Map<Identifier, Supplier<Set<EntityType<?>>>> dimensions) {
        Map<Identifier, Set<EntityType<?>>> places = new LinkedHashMap<>();
        dimensions.forEach((id, kinds) -> {
            try {
                places.put(id, kinds.get());
            } catch (RuntimeException e) {
                LOGGER.warn("Cannot work out which mobs spawn in {}; the Morph Library will not name it", id, e);
            }
        });
        return places;
    }

    /**
     * The kinds that spawn in each dimension of a running server.
     *
     * @param server the server
     * @return the kinds by dimension
     */
    public static Map<Identifier, Set<EntityType<?>>> ofServer(MinecraftServer server) {
        Map<Identifier, Supplier<Set<EntityType<?>>>> dimensions = new LinkedHashMap<>();
        for (ServerLevel level : server.getAllLevels()) {
            dimensions.put(
                    level.dimension().identifier(),
                    () -> kinds(
                            level.dimensionType().attributes(),
                            level.getChunkSource()
                                    .getGenerator()
                                    .getBiomeSource()
                                    .possibleBiomes(),
                            level.getChunkSource().getGeneratorState().possibleStructureSets().stream()));
        }
        return collect(dimensions);
    }

    /** The payload for every player of {@code server}: biomes, structures and dimensions never change while it runs. */
    static MorphSpawnsPayload payload(MinecraftServer server) {
        MorphSpawnsPayload known = payload;
        if (known == null) {
            known = MorphSpawnsPayload.of(ofServer(server), MorphSpawnsPayload.BUDGET_BYTES);
            payload = known;
        }
        return known;
    }

    /**
     * Forgets the payload, so that the next world in this game works out its own.
     *
     * @param event the server's end
     */
    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent event) {
        payload = null;
    }
}
