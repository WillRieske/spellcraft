package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.morph.MorphFacts;
import io.github.willrieske.spellcraft.morph.MorphKinds;
import io.github.willrieske.spellcraft.morph.MorphNetwork;
import io.github.willrieske.spellcraft.morph.MorphSpawns;
import io.github.willrieske.spellcraft.morph.MorphSpawnsPayload;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.attribute.EnvironmentAttributeMap;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeSpecialEffects;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.network.registration.ChannelAttributes;

/** Where each kind spawns: the server's computation, its payload and its sending (Morph Part 5 spec §4, §8). */
final class MorphSpawnsGameTests {
    private MorphSpawnsGameTests() {}

    static void registerAll() {
        add("an_ordinary_worlds_places", MorphSpawnsGameTests::anOrdinaryWorldsPlaces);
        add("a_biome_changes_its_dimensions_list", MorphSpawnsGameTests::aBiomeChangesItsDimensionsList);
        add("the_live_servers_places", MorphSpawnsGameTests::theLiveServersPlaces);
        add("every_vanilla_kind_has_a_place_or_a_note", MorphSpawnsGameTests::everyVanillaKindHasAPlaceOrANote);
        add("a_dimension_that_throws_is_left_out", MorphSpawnsGameTests::aDimensionThatThrowsIsLeftOut);
        add("the_payload_survives_the_wire", MorphSpawnsGameTests::thePayloadSurvivesTheWire);
        add("a_dimension_over_the_budget_is_left_out", MorphSpawnsGameTests::aDimensionOverTheBudgetIsLeftOut);
        add("nothing_is_sent_without_the_channel", MorphSpawnsGameTests::nothingIsSentWithoutTheChannel);
        add("the_places_are_sent_at_login", MorphSpawnsGameTests::thePlacesAreSentAtLogin);
    }

    private static void add(String name, Consumer<GameTestHelper> body) {
        FangGameTests.addPadded(SHARED, "morph_spawns_" + name, body);
    }

    /** The spawn places of an ordinary world. The test world is flat: one biome in each dimension. */
    private static Map<Identifier, Set<EntityType<?>>> ordinaryWorld(GameTestHelper helper) {
        RegistryAccess registries = helper.getLevel().registryAccess();
        Map<Identifier, Set<EntityType<?>>> places = new LinkedHashMap<>();
        WorldPresets.createNormalWorldDimensions(registries)
                .dimensions()
                .forEach((key, stem) -> places.put(
                        key.identifier(),
                        MorphSpawns.kinds(
                                stem.type().value().attributes(),
                                stem.generator().getBiomeSource().possibleBiomes(),
                                registries
                                        .lookupOrThrow(Registries.STRUCTURE_SET)
                                        .listElements())));
        return places;
    }

    /**
     * When the places of the normal preset's dimensions are worked out, should each dimension hold the mobs of its
     * biomes and structures.
     *
     * <p>Method under test: {@link MorphSpawns#kinds}
     *
     * <p>Morph Part 5 spec §4.2.
     */
    static void anOrdinaryWorldsPlaces(GameTestHelper helper) {
        // Arrange
        Identifier overworld = Identifier.withDefaultNamespace("overworld");
        Identifier nether = Identifier.withDefaultNamespace("the_nether");
        Identifier end = Identifier.withDefaultNamespace("the_end");

        // Act
        Map<Identifier, Set<EntityType<?>>> places = ordinaryWorld(helper);

        // Assert
        helper.assertTrue(places.get(overworld).contains(EntityTypes.COW), "a cow in the Overworld");
        helper.assertFalse(places.get(nether).contains(EntityTypes.COW), "no cow in the Nether");
        helper.assertTrue(places.get(nether).contains(EntityTypes.GHAST), "a ghast in the Nether");
        helper.assertTrue(
                places.get(nether).contains(EntityTypes.WITHER_SKELETON), "a wither skeleton, by the fortress");
        helper.assertFalse(places.get(overworld).contains(EntityTypes.WITHER_SKELETON), "none in the Overworld");
        for (Identifier dimension : List.of(overworld, nether, end)) {
            helper.assertTrue(places.get(dimension).contains(EntityTypes.ENDERMAN), "an enderman in " + dimension);
        }
        helper.succeed();
    }

    /**
     * When a Minecraft update adds a kind that spawns nowhere and has no note, should this test fail. That is its
     * purpose.
     *
     * <p>Method under test: {@link MorphSpawns#kinds}, {@link MorphFacts#spawnNote}
     *
     * <p>Morph Part 5 spec §4.1, §4.4.
     */
    static void everyVanillaKindHasAPlaceOrANote(GameTestHelper helper) {
        // Arrange
        Set<EntityType<?>> placed = new HashSet<>();
        ordinaryWorld(helper).values().forEach(placed::addAll);

        // Act & Assert
        for (EntityType<?> kind : MorphKinds.all()) {
            if (BuiltInRegistries.ENTITY_TYPE.getKey(kind).getNamespace().equals("minecraft")) {
                boolean note = MorphFacts.of(kind).spawnNote().isPresent();
                helper.assertTrue(
                        placed.contains(kind) || note, kind + " spawns nowhere: give it a note in morph_facts.json");
                helper.assertFalse(placed.contains(kind) && note, kind + " spawns in a dimension: remove its note");
            }
        }
        helper.succeed();
    }

    /** A biome that says nothing about spawns ({@code the_void} says "none", which replaces every list). */
    private static Biome plainBiome() {
        return new Biome.BiomeBuilder()
                .temperature(0.5F)
                .downfall(0.5F)
                .specialEffects(
                        new BiomeSpecialEffects.Builder().waterColor(4159204).build())
                .generationSettings(BiomeGenerationSettings.EMPTY)
                .build();
    }

    /**
     * When a biome has monsters of its own and another has none, should the first replace the dimension's list and the
     * second keep it, and the void biome, which says "no spawns", empty it.
     *
     * <p>No vanilla dimension type has spawns of its own, so this one is made up: ghasts, among the monsters.
     *
     * <p>Method under test: {@link MorphSpawns#kinds}
     *
     * <p>Morph Part 5 spec §4.2.
     */
    static void aBiomeChangesItsDimensionsList(GameTestHelper helper) {
        // Arrange
        HolderLookup.RegistryLookup<Biome> biomes =
                helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME);
        MobSpawnSettings ghasts = new MobSpawnSettings.Builder()
                .addSpawn(EntityTypes.GHAST, 1, 1, 1)
                .build();
        EnvironmentAttributeMap dimension = EnvironmentAttributeMap.builder()
                .set(EnvironmentAttributes.NATURAL_MOB_SPAWNS, ghasts)
                .build();

        // Act
        Set<EntityType<?>> empty = MorphSpawns.kinds(dimension, Set.of(Holder.direct(plainBiome())), Stream.empty());
        Set<EntityType<?>> voided =
                MorphSpawns.kinds(dimension, Set.of(biomes.getOrThrow(Biomes.THE_VOID)), Stream.empty());
        Set<EntityType<?>> desert =
                MorphSpawns.kinds(dimension, Set.of(biomes.getOrThrow(Biomes.DESERT)), Stream.empty());

        // Assert
        helper.assertTrue(
                empty.contains(EntityTypes.GHAST), "a biome that says nothing about spawns keeps the dimension's");
        helper.assertFalse(voided.contains(EntityTypes.GHAST), "the void says no spawns, which empties the list");
        helper.assertFalse(desert.contains(EntityTypes.GHAST), "a biome with monsters replaces them");
        helper.succeed();
    }

    /**
     * When the places are worked out from the running server, should its Nether hold ghasts. The test world's Nether is
     * all basalt deltas, where ghasts spawn.
     *
     * <p>Method under test: {@link MorphSpawns#ofServer}
     *
     * <p>Morph Part 5 spec §4.2.
     */
    static void theLiveServersPlaces(GameTestHelper helper) {
        // Arrange & Act
        Map<Identifier, Set<EntityType<?>>> places =
                MorphSpawns.ofServer(helper.getLevel().getServer());

        // Assert
        helper.assertTrue(
                places.get(Level.NETHER.identifier()).contains(EntityTypes.GHAST), "a ghast in the live Nether");
        helper.succeed();
    }

    /**
     * When one dimension's computation throws, should that dimension be left out and the others stay.
     *
     * <p>Method under test: {@link MorphSpawns#collect}
     *
     * <p>Morph Part 5 spec §8.
     */
    static void aDimensionThatThrowsIsLeftOut(GameTestHelper helper) {
        // Arrange
        Map<Identifier, Supplier<Set<EntityType<?>>>> dimensions = new LinkedHashMap<>();
        dimensions.put(Identifier.parse("bad:one"), () -> {
            throw new IllegalStateException("a test's broken dimension");
        });
        dimensions.put(Identifier.parse("good:one"), () -> Set.of(EntityTypes.COW));

        // Act
        Map<Identifier, Set<EntityType<?>>> places = MorphSpawns.collect(dimensions);

        // Assert
        helper.assertValueEqual(places.keySet(), Set.of(Identifier.parse("good:one")), "the other dimension stays");
        helper.succeed();
    }

    /**
     * When a payload is written to a buffer and read back, should the copy equal it.
     *
     * <p>Method under test: {@link MorphSpawnsPayload#STREAM_CODEC}
     *
     * <p>Morph Part 5 spec §4.5.
     */
    static void thePayloadSurvivesTheWire(GameTestHelper helper) {
        // Arrange
        MorphSpawnsPayload payload = MorphSpawnsPayload.of(
                Map.of(
                        Identifier.parse("a:b"),
                        new LinkedHashSet<>(List.of(EntityTypes.COW, EntityTypes.PIG, EntityTypes.SHEEP)),
                        Identifier.parse("a:empty"),
                        Set.of()),
                MorphSpawnsPayload.BUDGET_BYTES);
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(
                Unpooled.buffer(), helper.getLevel().registryAccess(), ConnectionType.NEOFORGE);

        // Act
        MorphSpawnsPayload.STREAM_CODEC.encode(buffer, payload);
        MorphSpawnsPayload read = MorphSpawnsPayload.STREAM_CODEC.decode(buffer);
        buffer.release();

        // Assert
        helper.assertValueEqual(read, payload, "the payload");
        helper.succeed();
    }

    /**
     * When one dimension would take the payload past its budget, should that dimension be left out and the later ones
     * that still fit stay.
     *
     * <p>Method under test: {@link MorphSpawnsPayload#of}
     *
     * <p>Morph Part 5 spec §4.5.
     */
    static void aDimensionOverTheBudgetIsLeftOut(GameTestHelper helper) {
        // Arrange
        Map<Identifier, Set<EntityType<?>>> places = new LinkedHashMap<>();
        places.put(Identifier.parse("a:first"), Set.of(EntityTypes.COW));
        places.put(Identifier.parse("a:huge"), new LinkedHashSet<>(MorphKinds.all()));
        places.put(Identifier.parse("a:next"), Set.of(EntityTypes.COW, EntityTypes.PIG));
        places.put(Identifier.parse("a:last"), Set.of(EntityTypes.PIG));

        // Act
        MorphSpawnsPayload payload = MorphSpawnsPayload.of(places, 60);

        // Assert
        helper.assertValueEqual(
                payload.kinds().keySet(),
                Set.of(Identifier.parse("a:first"), Identifier.parse("a:next")),
                "22 and 26 bytes fit in 60; the huge one does not, nor the last one's 21 more");
        helper.succeed();
    }

    /**
     * When a player whose connection has not agreed to the payload logs in, should nothing be sent and the login go
     * on.
     *
     * <p>Method under test: {@link MorphNetwork#sendSpawns}, {@link MorphNetwork#onLogin}
     *
     * <p>Morph Part 5 spec §4.5.
     */
    static void nothingIsSentWithoutTheChannel(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);

        // Act
        MorphNetwork.onLogin(new PlayerEvent.PlayerLoggedInEvent(player));
        boolean sent = MorphNetwork.sendSpawns(player);
        List<MorphSpawnsPayload> payloads = sent(player);

        // Assert
        helper.assertTrue(payloads.isEmpty(), "no spawns payload went out");
        helper.assertFalse(sent, "nothing is sent, and the login goes on");
        helper.succeed();
    }

    /** The spawn payloads sent to {@code player} since the last look. */
    private static List<MorphSpawnsPayload> sent(ServerPlayer player) {
        List<MorphSpawnsPayload> payloads = new ArrayList<>();
        for (Object packet : GameTestSupport.drainOutbound(player)) {
            if (packet instanceof ClientboundCustomPayloadPacket custom
                    && custom.payload() instanceof MorphSpawnsPayload payload) {
                payloads.add(payload);
            }
        }
        return payloads;
    }

    /**
     * When a player with the channel logs in, should one payload go out, the same one go to a second player and the
     * places be worked out again after the server stops. The channel is added to each mock player's connection as
     * {@code MorphLibraryGameTests} does.
     *
     * <p>Method under test: {@link MorphNetwork#sendSpawns}, {@link MorphNetwork#onLogin}
     *
     * <p>Morph Part 5 spec §4.5.
     */
    @SuppressWarnings("ReferenceEquality") // whether the same payload is reused is the question
    static void thePlacesAreSentAtLogin(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        ChannelAttributes.getOrCreateAdHocChannels(player.connection.getConnection())
                .add(MorphSpawnsPayload.TYPE.id());
        ServerPlayer other = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        ChannelAttributes.getOrCreateAdHocChannels(other.connection.getConnection())
                .add(MorphSpawnsPayload.TYPE.id());
        sent(player);
        sent(other);

        // Act
        MorphNetwork.onLogin(new PlayerEvent.PlayerLoggedInEvent(player));
        List<MorphSpawnsPayload> first = sent(player);
        MorphNetwork.sendSpawns(other);
        List<MorphSpawnsPayload> second = sent(other);
        MorphSpawns.onStopped(new ServerStoppedEvent(helper.getLevel().getServer()));
        MorphNetwork.sendSpawns(player);
        List<MorphSpawnsPayload> third = sent(player);

        // Assert
        helper.assertValueEqual(first.size(), 1, "the login sends one");
        helper.assertValueEqual(second.size(), 1, "the second player gets one");
        helper.assertTrue(first.getFirst() == second.getFirst(), "worked out once, shared by both players");
        helper.assertFalse(first.getFirst() == third.getFirst(), "forgotten when the server stops");
        helper.succeed();
    }
}
