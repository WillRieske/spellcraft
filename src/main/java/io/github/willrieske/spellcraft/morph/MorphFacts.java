package io.github.willrieske.spellcraft.morph;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.willrieske.spellcraft.Spellcraft;
import io.github.willrieske.spellcraft.config.ServerConfig;
import io.github.willrieske.spellcraft.spell.rules.MorphRank;
import io.github.willrieske.spellcraft.spell.rules.MorphType;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.registries.datamaps.AdvancedDataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/**
 * What is set by hand for a kind: some ranks and types, where it comes from when no spawn list names it, and its
 * relatives. A NeoForge data map, {@code data/spellcraft/data_maps/entity_type/morph_facts.json}: datapacks change it
 * field by field, and NeoForge sends the result to the players. Morph Part 5 spec §5.
 *
 * @param rank the rank, or empty for the score's
 * @param type the type, or empty for the rules'
 * @param spawnNote the text shown in place of the dimensions
 * @param family the family's id; the others of the family are the cousins
 * @param summons the kinds it summons
 * @param turnsInto the kinds it can turn into
 * @param rides the kinds it rides
 */
@EventBusSubscriber(modid = Spellcraft.MODID)
public record MorphFacts(
        Optional<MorphRank> rank,
        Optional<MorphType> type,
        Optional<Component> spawnNote,
        Optional<Identifier> family,
        Optional<List<Identifier>> summons,
        Optional<List<Identifier>> turnsInto,
        Optional<List<Identifier>> rides) {
    /** Nothing set by hand. */
    public static final MorphFacts EMPTY = new MorphFacts(
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty());

    private static final Codec<List<Identifier>> KINDS = Identifier.CODEC.listOf();

    /** One kind's facts, every field optional. */
    public static final Codec<MorphFacts> CODEC = RecordCodecBuilder.create(i -> i.group(
                    byId("rank", MorphRank::byId, MorphRank::id, MorphRank.values())
                            .optionalFieldOf("rank")
                            .forGetter(MorphFacts::rank),
                    byId("type", MorphType::byId, MorphType::id, MorphType.values())
                            .optionalFieldOf("type")
                            .forGetter(MorphFacts::type),
                    ComponentSerialization.CODEC.optionalFieldOf("spawn_note").forGetter(MorphFacts::spawnNote),
                    Identifier.CODEC.optionalFieldOf("family").forGetter(MorphFacts::family),
                    KINDS.optionalFieldOf("summons").forGetter(MorphFacts::summons),
                    KINDS.optionalFieldOf("turns_into").forGetter(MorphFacts::turnsInto),
                    KINDS.optionalFieldOf("rides").forGetter(MorphFacts::rides))
            .apply(i, MorphFacts::new));

    /** The data map, synced to clients that have it and required of none. */
    public static final AdvancedDataMapType<EntityType<?>, MorphFacts, ?> TYPE = AdvancedDataMapType.builder(
                    Spellcraft.id("morph_facts"), Registries.ENTITY_TYPE, CODEC)
            .synced(CODEC, false)
            .merger((registry, first, older, second, newer) -> older.mergedWith(newer))
            .build();

    private static final Logger LOGGER = LogUtils.getLogger();

    /**
     * The ids already warned about; it lasts for the game's run, not for one world, so a second world that names the
     * same bad id logs nothing. The client and the server thread both look relatives up.
     */
    private static final Set<Identifier> WARNED = ConcurrentHashMap.newKeySet();

    /** The rows of the family tree, in the page's order. */
    public enum Row {
        SUMMONS,
        TURNS_INTO,
        COUSINS,
        RIDES;

        /**
         * The row's name in translation keys.
         *
         * @return the id, in lower case
         */
        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /**
     * Registers the data map.
     *
     * @param event the registration
     */
    @SubscribeEvent
    public static void register(RegisterDataMapTypesEvent event) {
        event.register(TYPE);
    }

    /**
     * The facts of a kind.
     *
     * @param kind the kind
     * @return its facts, or {@link #EMPTY}
     */
    public static MorphFacts of(EntityType<?> kind) {
        MorphFacts facts = BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(kind).getData(TYPE);
        return facts == null ? EMPTY : facts;
    }

    /**
     * These facts with every field that {@code newer} gives replaced by its value. An empty list is a value: it clears a
     * row. Morph Part 5 spec §5.2.
     *
     * @param newer the facts of a pack loaded later
     * @return the merged facts
     */
    public MorphFacts mergedWith(MorphFacts newer) {
        return new MorphFacts(
                newer.rank.or(() -> rank),
                newer.type.or(() -> type),
                newer.spawnNote.or(() -> spawnNote),
                newer.family.or(() -> family),
                newer.summons.or(() -> summons),
                newer.turnsInto.or(() -> turnsInto),
                newer.rides.or(() -> rides));
    }

    /**
     * The relatives of a kind in one row. Morph Part 5 spec §5.3, §5.4.
     *
     * @param kind the kind
     * @param row the row
     * @return the kinds: cousins A to Z, the other rows in the file's order
     */
    public static List<EntityType<?>> relatives(EntityType<?> kind, Row row) {
        return relatives(kind, row, MorphFacts::of);
    }

    /**
     * {@link #relatives(EntityType, Row)} with the facts from {@code facts}, for tests.
     *
     * @param kind the kind
     * @param row the row
     * @param facts the facts of each kind
     * @return the kinds
     */
    public static List<EntityType<?>> relatives(
            EntityType<?> kind, Row row, Function<EntityType<?>, MorphFacts> facts) {
        MorphFacts own = facts.apply(kind);
        return switch (row) {
            case SUMMONS -> usable(own.summons);
            case TURNS_INTO -> usable(own.turnsInto);
            case RIDES -> usable(own.rides);
            case COUSINS ->
                own.family.isEmpty()
                        ? List.of()
                        : MorphKinds.all().stream()
                                .filter(other -> !other.equals(kind)
                                        && facts.apply(other).family.equals(own.family))
                                .sorted(Comparator.comparing((EntityType<?> other) ->
                                        other.getDescription().getString().toLowerCase(Locale.ROOT)))
                                .toList();
        };
    }

    /** The collectable kinds among {@code ids}, in order; each other id is logged once. */
    private static List<EntityType<?>> usable(Optional<List<Identifier>> ids) {
        List<EntityType<?>> kinds = new ArrayList<>();
        for (Identifier id : ids.orElse(List.of())) {
            Optional<EntityType<?>> kind =
                    BuiltInRegistries.ENTITY_TYPE.getOptional(id).filter(MorphKinds::isCollectable);
            if (kind.isPresent()) {
                kinds.add(kind.get());
            } else if (WARNED.add(id)) {
                LOGGER.warn("The morph facts name {}, which is not a kind that can be collected; skipping it", id);
            }
        }
        return List.copyOf(kinds);
    }

    /**
     * The rank of a kind, from its facts or its default health and attack. Morph Part 5 spec §3.1.
     *
     * @param kind a collectable kind
     * @return the rank
     */
    public static MorphRank rankOf(EntityType<?> kind) {
        AttributeSupplier defaults = defaults(kind);
        double attack =
                defaults.hasAttribute(Attributes.ATTACK_DAMAGE) ? defaults.getValue(Attributes.ATTACK_DAMAGE) : 0;
        return MorphRank.of(
                of(kind).rank, defaults.getValue(Attributes.MAX_HEALTH), attack, ServerConfig.morphRankLimits());
    }

    /**
     * The default full health of a kind, for a page whose mob cannot be built. Morph Part 5 spec §2.3.
     *
     * @param kind a collectable kind
     * @return the health in points
     */
    public static double defaultHealth(EntityType<?> kind) {
        return defaults(kind).getValue(Attributes.MAX_HEALTH);
    }

    /**
     * The type of a kind. Morph Part 5 spec §3.2.
     *
     * @param kind the kind
     * @param mob a mob of the kind, or null when none can be built (a monster on Peaceful)
     * @return the type
     */
    public static MorphType typeOf(EntityType<?> kind, @Nullable LivingEntity mob) {
        return MorphType.of(
                of(kind).type,
                BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(kind).is(Tags.EntityTypes.BOSSES),
                mob == null
                        ? Optional.empty()
                        : Optional.of(new MorphType.Body(mob instanceof NeutralMob, mob instanceof Enemy)),
                kind.getCategory() == MobCategory.MONSTER);
    }

    /** The default attributes of a collectable kind; {@link MorphKinds#isCollectable} asks for them. */
    @SuppressWarnings("unchecked") // only living kinds have default attributes
    private static AttributeSupplier defaults(EntityType<?> kind) {
        return DefaultAttributes.getSupplier((EntityType<? extends LivingEntity>) kind);
    }

    /**
     * A codec for a constant with an id; another text is an error that names the field and the ids that are allowed
     * (the match stays case-sensitive).
     */
    private static <T> Codec<T> byId(
            String field, Function<String, Optional<T>> find, Function<T, String> id, T[] all) {
        String allowed = Arrays.stream(all).map(id).collect(Collectors.joining(", "));
        return Codec.STRING.comapFlatMap(
                text -> find.apply(text)
                        .map(DataResult::success)
                        .orElseGet(() ->
                                DataResult.error(() -> "Unknown " + field + " '" + text + "'; use one of " + allowed)),
                id);
    }
}
