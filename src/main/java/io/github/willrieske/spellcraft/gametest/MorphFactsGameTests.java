package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.MorphTestSupport.plain;
import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.datafixers.util.Either;
import io.github.willrieske.spellcraft.Spellcraft;
import io.github.willrieske.spellcraft.config.ServerConfig;
import io.github.willrieske.spellcraft.morph.MorphEntry;
import io.github.willrieske.spellcraft.morph.MorphFacts;
import io.github.willrieske.spellcraft.morph.MorphKinds;
import io.github.willrieske.spellcraft.spell.rules.MorphRank;
import io.github.willrieske.spellcraft.spell.rules.MorphType;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;

/** The facts set by hand: the shipped file, the merging and the lookups (Morph Part 5 spec §3, §5, §6). */
final class MorphFactsGameTests {
    private static final String FILE = "/data/spellcraft/data_maps/entity_type/morph_facts.json";
    private static final Set<String> FIELDS =
            Set.of("rank", "type", "spawn_note", "family", "summons", "turns_into", "rides");
    private static final MorphFacts NONE = MorphFacts.EMPTY;

    private MorphFactsGameTests() {}

    static void registerAll() {
        add("the_shipped_file_names_only_real_kinds_and_fields", MorphFactsGameTests::theShippedFileIsSpelledRight);
        add("config_mutation", "ranks_by_hand_and_by_score", MorphFactsGameTests::ranksByHandAndByScore);
        add("config_mutation", "bad_rank_limits_fall_back", MorphFactsGameTests::badRankLimitsFallBack);
        add("types_by_each_rule", MorphFactsGameTests::typesByEachRule);
        add("types_are_the_same_on_peaceful", MorphFactsGameTests::typesAreTheSameOnPeaceful);
        add("a_newer_field_wins_and_the_rest_stay", MorphFactsGameTests::aNewerFieldWinsAndTheRestStay);
        add("the_data_map_merges_and_syncs", MorphFactsGameTests::theDataMapMergesAndSyncs);
        add("relatives_keep_their_order", MorphFactsGameTests::relativesKeepTheirOrder);
        add("unusable_relatives_are_skipped", MorphFactsGameTests::unusableRelativesAreSkipped);
    }

    private static void add(String name, Consumer<GameTestHelper> body) {
        add(SHARED, name, body);
    }

    private static void add(String environment, String name, Consumer<GameTestHelper> body) {
        FangGameTests.addPadded(environment, "morph_facts_" + name, body);
    }

    /** A resource of the mod's own jar, read as JSON. */
    private static JsonObject read(GameTestHelper helper, String path) {
        try (InputStream in = MorphFacts.class.getResourceAsStream(path)) {
            if (in == null) {
                throw helper.assertionException("no " + path);
            }
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                    .getAsJsonObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static EntityType<?> kind(GameTestHelper helper, String id) {
        return BuiltInRegistries.ENTITY_TYPE
                .getOptional(Identifier.parse(id))
                .filter(MorphKinds::isCollectable)
                .orElseThrow(() -> helper.assertionException("not a collectable kind: " + id));
    }

    /**
     * When the shipped facts file is read, should it name only real collectable kinds, known fields, existing note texts and families of more than one kind.
     *
     * <p>Method under test: the file `morph_facts.json`
     *
     * <p>Morph Part 5 spec §5.1, §6.
     */
    static void theShippedFileIsSpelledRight(GameTestHelper helper) {
        // Arrange
        JsonObject values = read(helper, FILE).getAsJsonObject("values");
        JsonObject lang = read(helper, "/assets/spellcraft/lang/en_us.json");
        Map<String, Integer> familySizes = new HashMap<>();

        // Act & Assert
        for (String id : values.keySet()) {
            kind(helper, id);
            JsonObject facts = values.getAsJsonObject(id);
            helper.assertTrue(FIELDS.containsAll(facts.keySet()), id + " has only known fields: " + facts.keySet());
            for (String row : List.of("summons", "turns_into", "rides")) {
                if (facts.has(row)) {
                    facts.getAsJsonArray(row).forEach(relative -> kind(helper, relative.getAsString()));
                }
            }
            if (facts.has("spawn_note")) {
                String key =
                        facts.getAsJsonObject("spawn_note").get("translate").getAsString();
                helper.assertTrue(lang.has(key), id + " has the note text " + key);
            }
            if (facts.has("family")) {
                familySizes.merge(facts.get("family").getAsString(), 1, Integer::sum);
            }
            helper.assertFalse(MorphFacts.of(kind(helper, id)).equals(NONE), id + " is loaded");
        }
        familySizes.forEach((family, size) -> helper.assertTrue(size > 1, family + " has more than one kind"));
        helper.succeed();
    }

    /**
     * When the default limits are set, should a rank set by hand win and the others come from the score.
     *
     * <p>Method under test: {@link MorphFacts#rankOf}
     *
     * <p>Morph Part 5 spec §3.1.
     *
     * <p>Changes global server config, so it runs alone in the `config_mutation` batch.
     */
    static void ranksByHandAndByScore(GameTestHelper helper) {
        // Arrange, Act & Assert
        GameTestSupport.withConfig(ServerConfig.MORPH_RANK_LIMITS, MorphRank.DEFAULT_LIMITS, () -> {
            helper.assertValueEqual(MorphFacts.rankOf(EntityTypes.GHAST), MorphRank.GOOD, "the ghast, by hand");
            helper.assertValueEqual(MorphFacts.rankOf(EntityTypes.FROG), MorphRank.BASIC, "the frog, by hand");
            helper.assertValueEqual(MorphFacts.rankOf(EntityTypes.COW), MorphRank.BASIC, "the cow, by score");
            helper.assertValueEqual(MorphFacts.rankOf(EntityTypes.ZOMBIE), MorphRank.NONBASIC, "the zombie, by score");
            helper.assertValueEqual(MorphFacts.rankOf(EntityTypes.WARDEN), MorphRank.CRAZY, "the warden, by score");
        });
        helper.succeed();
    }

    /**
     * When the configured rank limits do not rise or are not four, should the defaults be used, and rising ones be used as given.
     *
     * <p>Method under test: {@link ServerConfig#morphRankLimits}
     *
     * <p>Morph Part 5 spec §3.1.
     *
     * <p>Changes global server config, so it runs alone in the `config_mutation` batch.
     */
    static void badRankLimitsFallBack(GameTestHelper helper) {
        // Arrange, Act & Assert
        GameTestSupport.withConfig(
                ServerConfig.MORPH_RANK_LIMITS,
                List.of(11, 12, 13, 14),
                () -> helper.assertValueEqual(
                        ServerConfig.morphRankLimits(), List.of(11, 12, 13, 14), "rising limits are used"));
        GameTestSupport.withConfig(
                ServerConfig.MORPH_RANK_LIMITS,
                List.of(40, 20, 80, 200),
                () -> helper.assertValueEqual(
                        ServerConfig.morphRankLimits(), MorphRank.DEFAULT_LIMITS, "others are not"));
        GameTestSupport.withConfig(
                ServerConfig.MORPH_RANK_LIMITS,
                List.of(20, 40, 80),
                () -> helper.assertValueEqual(
                        ServerConfig.morphRankLimits(), MorphRank.DEFAULT_LIMITS, "three are not"));
        GameTestSupport.withConfig(
                ServerConfig.MORPH_RANK_LIMITS,
                List.of(1, 20, 40, 80, 200),
                () -> helper.assertValueEqual(
                        ServerConfig.morphRankLimits(), MorphRank.DEFAULT_LIMITS, "five are not"));
        helper.succeed();
    }

    /**
     * When types are asked of kinds that each fit one rule, should each get its type: by hand, by tag, by class or by category.
     *
     * <p>Method under test: {@link MorphFacts#typeOf}
     *
     * <p>Morph Part 5 spec §3.2.
     */
    static void typesByEachRule(GameTestHelper helper) {
        // Arrange
        Map<EntityType<? extends Mob>, MorphType> expected = Map.of(
                EntityTypes.SPIDER, MorphType.NEUTRAL, // by hand
                EntityTypes.WITHER, MorphType.BOSS, // by tag
                EntityTypes.WOLF, MorphType.NEUTRAL, // by class
                EntityTypes.CREEPER, MorphType.HOSTILE, // by class
                EntityTypes.SULFUR_CUBE, MorphType.FRIENDLY, // a monster by category only
                EntityTypes.COW, MorphType.FRIENDLY);

        // Act & Assert
        expected.forEach((kind, type) ->
                helper.assertValueEqual(MorphFacts.typeOf(kind, plain(helper, kind)), type, kind.toString()));
        helper.succeed();
    }

    /**
     * When a type is asked with and without a built mob, should every vanilla kind that cannot spawn on Peaceful give the same answer.
     *
     * <p>Method under test: {@link MorphFacts#typeOf}
     *
     * <p>Morph Part 5 spec §3.2.
     */
    static void typesAreTheSameOnPeaceful(GameTestHelper helper) {
        // Arrange, Act & Assert
        for (EntityType<?> kind : MorphKinds.all()) {
            if (kind.isAllowedInPeaceful()
                    || !BuiltInRegistries.ENTITY_TYPE
                            .getKey(kind)
                            .getNamespace()
                            .equals("minecraft")) {
                continue;
            }
            Mob mob = new MorphEntry(kind, new CompoundTag()).create(helper.getLevel());
            helper.assertTrue(mob != null, kind + " can be built here");
            helper.assertValueEqual(
                    MorphFacts.typeOf(kind, null), MorphFacts.typeOf(kind, mob), kind + " without and with its mob");
        }
        helper.succeed();
    }

    /** The mod's facts of a kind, for the merging tests. */
    private static MorphFacts shipped() {
        return new MorphFacts(
                Optional.of(MorphRank.GOOD),
                Optional.empty(),
                Optional.empty(),
                Optional.of(Spellcraft.id("ghasts")),
                Optional.empty(),
                Optional.of(List.of(Identifier.withDefaultNamespace("cow"))),
                Optional.empty());
    }

    /** A pack's facts of the same kind: a new rank, and an empty row. */
    private static MorphFacts pack() {
        return new MorphFacts(
                Optional.of(MorphRank.CRAZY),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.of(List.of()),
                Optional.empty());
    }

    /**
     * When facts are merged with a pack's, should the pack's fields win, the others stay and an empty list clear a row.
     *
     * <p>Method under test: {@link MorphFacts#mergedWith}
     *
     * <p>Morph Part 5 spec §5.1, §5.2.
     */
    static void aNewerFieldWinsAndTheRestStay(GameTestHelper helper) {
        // Arrange
        MorphFacts shipped = shipped();
        MorphFacts pack = pack();

        // Act
        MorphFacts merged = shipped.mergedWith(pack);

        // Assert
        helper.assertValueEqual(merged.rank(), Optional.of(MorphRank.CRAZY), "the pack's rank");
        helper.assertValueEqual(merged.family(), shipped.family(), "the mod's family");
        helper.assertValueEqual(merged.turnsInto(), Optional.of(List.<Identifier>of()), "an empty list clears the row");
        helper.succeed();
    }

    /**
     * When the data map's own merger runs, should it merge field by field, and should the map be synced but not mandatory.
     *
     * <p>Method under test: {@link MorphFacts#TYPE}
     *
     * <p>Morph Part 5 spec §5.1, §5.2.
     */
    static void theDataMapMergesAndSyncs(GameTestHelper helper) {
        // Arrange
        ResourceKey<EntityType<?>> key =
                BuiltInRegistries.ENTITY_TYPE.getResourceKey(EntityTypes.GHAST).orElseThrow();

        // Act
        MorphFacts merged = MorphFacts.TYPE
                .merger()
                .merge(BuiltInRegistries.ENTITY_TYPE, Either.right(key), shipped(), Either.right(key), pack());

        // Assert
        helper.assertValueEqual(merged, shipped().mergedWith(pack()), "the map's own merger works field by field");
        helper.assertTrue(MorphFacts.TYPE.networkCodec() != null, "the map is synced");
        helper.assertFalse(MorphFacts.TYPE.mandatorySync(), "no client is refused for lacking it");
        helper.succeed();
    }

    /**
     * When the relatives of a kind are listed, should rows keep the file's order and cousins come A to Z without the kind itself.
     *
     * <p>Method under test: {@link MorphFacts#relatives(EntityType, MorphFacts.Row)}
     *
     * <p>Morph Part 5 spec §5.3, §5.4.
     */
    static void relativesKeepTheirOrder(GameTestHelper helper) {
        // Arrange, Act & Assert
        helper.assertValueEqual(
                MorphFacts.relatives(EntityTypes.ZOMBIE, MorphFacts.Row.TURNS_INTO),
                List.<EntityType<?>>of(EntityTypes.DROWNED, EntityTypes.FROSTBITE),
                "the file's order");
        helper.assertValueEqual(
                MorphFacts.relatives(EntityTypes.ZOMBIE, MorphFacts.Row.COUSINS),
                List.<EntityType<?>>of(
                        EntityTypes.DROWNED, EntityTypes.FROSTBITE, EntityTypes.HUSK, EntityTypes.ZOMBIE_VILLAGER),
                "the cousins A to Z, without the zombie");
        helper.assertValueEqual(
                MorphFacts.relatives(EntityTypes.CREEPER, MorphFacts.Row.COUSINS),
                List.<EntityType<?>>of(),
                "no family");
        helper.succeed();
    }

    /**
     * When a row names a removed kind and a kind that cannot be collected, should only the usable kind be listed.
     *
     * <p>Method under test: {@link MorphFacts#relatives(EntityType, MorphFacts.Row, java.util.function.Function)}
     *
     * <p>Morph Part 5 spec §5.3, §5.4.
     */
    static void unusableRelativesAreSkipped(GameTestHelper helper) {
        // Arrange
        MorphFacts facts = new MorphFacts(
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.of(List.of(
                        Identifier.parse("removedmod:glorp"),
                        Identifier.withDefaultNamespace("armor_stand"),
                        Identifier.withDefaultNamespace("cow"))),
                Optional.empty(),
                Optional.empty());

        // Act
        List<EntityType<?>> row = MorphFacts.relatives(EntityTypes.PIG, MorphFacts.Row.SUMMONS, kind -> facts);

        // Assert
        helper.assertValueEqual(row, List.<EntityType<?>>of(EntityTypes.COW), "only the usable one");
        helper.succeed();
    }
}
