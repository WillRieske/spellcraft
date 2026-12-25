package io.github.willrieske.spellcraft.morph;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Dynamic;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.players.NameAndId;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/**
 * What the library remembers of one collected mob: its kind, its appearance details (the name tag among them) and its
 * owner's name. The appearance is the part of the mob's saved data that sets how it looks: for a vanilla kind the keys
 * of {@link #APPEARANCE_DETAILS}; for another mod's kind every key but {@link #NOT_APPEARANCE}. Nothing else comes
 * along: not its UUID (every shell built from the entry would share it), its health, items, timers or flags. A mob
 * built from the entry is therefore a calm, healthy mob with that appearance.
 *
 * <p>Morph spec §2.3, §2.4, §13.
 *
 * @param kind the mob's kind
 * @param appearance the remembered part of the mob's saved data, plus the {@link #BABY} flag
 * @param owner the owner's name when the mob was collected, or empty for nobody (shown on the info page only)
 */
public record MorphEntry(EntityType<?> kind, CompoundTag appearance, String owner) {
    /**
     * The saved keys that set a vanilla mob's appearance details (docs/api-notes.md §29, Appearance details): the name
     * and its visibility, variants, colors, sizes, a villager's job and clothes, a copper golem's oxidation, a goat's
     * scream, and the single flags. Each is copied only when the kind writes it. Not {@code Age}: a baby is remembered
     * as the {@link #BABY} flag, never as a growing age. Public so the tests can check every key. Morph spec §13.
     */
    public static final Set<String> APPEARANCE_DETAILS = Set.of(
            "CustomName",
            "CustomNameVisible",
            "variant",
            "Variant",
            "sound_variant",
            "Type",
            "RabbitType",
            "MainGene",
            "HiddenGene",
            "Color",
            "CollarColor",
            "Size",
            "size",
            "PuffState",
            "VillagerData",
            "LeftHanded",
            "powered",
            "Sheared",
            "HasLeftHorn",
            "HasRightHorn",
            "Pumpkin",
            "weather_state",
            "IsScreamingGoat");

    /**
     * The saved keys never copied from another mod's kind: everything vanilla's {@code Entity}, {@code LivingEntity},
     * {@code Mob}, {@code AgeableMob}, {@code Animal} and {@code NeutralMob} write that is not appearance (position,
     * motion, health, effects, attributes, brain, equipment, flags, timers, UUIDs and references to other entities,
     * attachments), and the vanilla keys of Morph spec §13 that such a kind may copy (owners, stores, trades,
     * conversion and fuse timers), and the state keys of {@code TamableAnimal} ({@code Sitting}), {@code Zombie}
     * ({@code CanBreakDoors}, its water timers) and {@code AbstractHorse} ({@code Tame}, {@code Bred}, {@code Temper}).
     * Read from the save methods of those classes in {@code build/mc-src}. Another mod's own keys are not known here;
     * that is the cost of a deny-list. Morph spec §13.
     */
    public static final Set<String> NOT_APPEARANCE = Set.of(
            // Entity
            "UUID",
            "Pos",
            "Motion",
            "Rotation",
            "fall_distance",
            "Fire",
            "Air",
            "OnGround",
            "Invulnerable",
            "PortalCooldown",
            "Silent",
            "NoGravity",
            "Glowing",
            "TicksFrozen",
            "HasVisualFire",
            "invulnerable_time",
            "Tags",
            "data",
            "Passengers",
            "NeoForgeData",
            "neoforge:attachments",
            // LivingEntity
            "Health",
            "AbsorptionAmount",
            "HurtTime",
            "DeathTime",
            "FallFlying",
            "sleeping_pos",
            "Brain",
            "active_effects",
            "attributes",
            "equipment",
            "last_hurt_by_mob",
            "last_hurt_by_player",
            "last_hurt_by_player_memory_time",
            "ticks_since_last_hurt_by_mob",
            "current_impulse_context_reset_grace_time",
            "current_explosion_impact_pos",
            "locator_bar_icon",
            // Mob, leashes
            "CanPickUpLoot",
            "NoAI",
            "PersistenceRequired",
            "home_pos",
            "home_radius",
            "DeathLootTable",
            "DeathLootTableSeed",
            "drop_chances",
            "neoforge:spawn_type",
            "leash",
            // AgeableMob (a baby is the BABY flag), Animal, NeutralMob
            "Age",
            "ForcedAge",
            "AgeLocked",
            "InLove",
            "LoveCause",
            "anger_end_time",
            "angry_at",
            // Morph spec §13's named keys
            "Owner",
            "owner",
            "Trusted",
            "Items",
            "Inventory",
            "life_ticks",
            "Invul",
            "Fuse",
            "ignited",
            "DespawnDelay",
            "ConversionTime",
            "ConversionPlayer",
            "Offers",
            "Gossips",
            // TamableAnimal, Zombie, AbstractHorse: what the mob was doing and how far a timer had run
            "Sitting",
            "CanBreakDoors",
            "InWaterTime",
            "DrownedConversionTime",
            "FreezingTime",
            "FrostbiteConversionTime",
            "StrayConversionTime",
            "Tame",
            "Bred",
            "Temper");

    /** The appearance's own key for "this mob is a baby". Not a vanilla save key. Public for the picture tool. */
    public static final String BABY = "Baby";

    /** Vanilla's save key that stops a baby from growing up (docs/api-notes.md §29). */
    private static final String AGE_LOCKED = "AgeLocked";

    /** The saved entry's keys. {@code id} is the key Minecraft's entity data fixer reads the kind from. */
    private static final String KIND = "id";

    private static final String APPEARANCE = "appearance";
    private static final String OWNER = "owner";
    private static final String CUSTOM_NAME = "CustomName";

    private static final Logger LOGGER = LogUtils.getLogger();

    /** Checks the parts and keeps its own copy of the appearance, so the caller's tag can change freely. */
    public MorphEntry {
        Objects.requireNonNull(kind, "kind");
        appearance = appearance.copy();
        Objects.requireNonNull(owner, "owner");
    }

    /**
     * An entry with no owner: Part 1's form, kept so its callers stay as they are.
     *
     * @param kind the mob's kind
     * @param appearance the appearance
     */
    public MorphEntry(EntityType<?> kind, CompoundTag appearance) {
        this(kind, appearance, "");
    }

    /**
     * Whether {@code kind} is one of Minecraft's own, whose appearance is read through {@link #APPEARANCE_DETAILS}.
     *
     * @param kind any entity kind
     * @return true for the {@code minecraft} namespace
     */
    public static boolean isVanilla(EntityType<?> kind) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(kind).getNamespace().equals(Identifier.DEFAULT_NAMESPACE);
    }

    /**
     * The entry for {@code mob} as it is now. Reads the mob's save; changes nothing on the mob.
     *
     * @param mob the mob to remember
     * @return its kind, appearance and owner's name
     */
    public static MorphEntry of(Mob mob) {
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, mob.registryAccess());
        mob.saveWithoutId(output);
        CompoundTag saved = output.buildResult();
        CompoundTag appearance = new CompoundTag();
        boolean vanilla = isVanilla(mob.getType());
        for (String key : saved.keySet()) {
            Tag value = saved.get(key);
            if (isAppearanceKey(vanilla, key) && value != null) {
                appearance.put(key, value.copy());
            }
        }
        if (mob.isBaby()) {
            appearance.putBoolean(BABY, true);
        }
        return new MorphEntry(mob.getType(), appearance, ownerName(mob));
    }

    /** Whether a mob of a vanilla ({@code vanilla}) or another mod's kind keeps its saved {@code key} in its appearance. */
    private static boolean isAppearanceKey(boolean vanilla, String key) {
        return vanilla ? APPEARANCE_DETAILS.contains(key) : !NOT_APPEARANCE.contains(key);
    }

    /**
     * The name of {@code mob}'s owner: the owner itself if it is in the level, else the server's name cache, else
     * nobody. Morph spec §2.3.
     */
    private static String ownerName(Mob mob) {
        if (!(mob instanceof OwnableEntity ownable)) {
            return "";
        }
        EntityReference<LivingEntity> reference = ownable.getOwnerReference();
        if (reference == null) {
            return "";
        }
        LivingEntity owner = ownable.getOwner();
        if (owner != null) {
            return owner.getName().getString();
        }
        if (mob.level() instanceof ServerLevel level) {
            return level.getServer()
                    .services()
                    .nameToIdCache()
                    .get(reference.getUUID())
                    .map(NameAndId::name)
                    .orElse("");
        }
        return "";
    }

    /**
     * A new mob of this kind with this appearance: its own UUID, full health, at (0, 0, 0), not yet in a level. A baby is
     * made a baby that does not grow up. Null when the kind cannot be created here (a monster on Peaceful, a kind
     * switched off) or is not a mob. Works on the client too (the library grid draws these mobs).
     *
     * @param level the level to create it for
     * @return the mob, or null
     */
    public @Nullable Mob create(Level level) {
        if (!(kind.create(level, EntitySpawnReason.MOB_SUMMONED) instanceof Mob mob)) {
            return null;
        }
        boolean baby = appearance.getBooleanOr(BABY, false);
        CompoundTag data = appearance.copy();
        data.remove(BABY);
        if (baby) {
            data.putBoolean(AGE_LOCKED, true);
        }
        mob.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), data));
        if (baby) {
            mob.setBaby(true);
        }
        return mob;
    }

    /**
     * The entry's name tag, read from its appearance.
     *
     * @param registries the registries a styled name may need
     * @return the name tag, or empty
     */
    public Optional<Component> nameTag(HolderLookup.Provider registries) {
        Tag name = appearance.get(CUSTOM_NAME);
        if (name == null) {
            return Optional.empty();
        }
        return ComponentSerialization.CODEC
                .parse(RegistryOps.create(NbtOps.INSTANCE, registries), name)
                .result();
    }

    /**
     * The entry as saved: its kind's id, its appearance, its owner (when it has one) and the data version it was saved
     * at. Morph spec §13.
     *
     * @return a new tag
     */
    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString(KIND, BuiltInRegistries.ENTITY_TYPE.getKey(kind).toString());
        tag.put(APPEARANCE, appearance.copy());
        if (!owner.isEmpty()) {
            tag.putString(OWNER, owner);
        }
        return NbtUtils.addCurrentDataVersion(tag);
    }

    /**
     * The entry saved as {@code saved}, upgraded through Minecraft's entity data fixer when it was saved at an older
     * data version, and filtered again by the same rules as {@link #of} (so a key the fixer adds, or one the deny-list
     * has learned since, is not kept). Null when it cannot be read now: no kind, a kind that is not registered (a
     * removed mod), a key of the wrong type, or data the fixer cannot handle. Never throws: the library keeps such an
     * entry raw (Morph spec §13, §17). An entry with no {@code appearance} key is an entry with an empty appearance.
     *
     * @param saved the saved entry
     * @return the entry, or null
     */
    public static @Nullable MorphEntry load(CompoundTag saved) {
        try {
            Optional<String> kindId = saved.getString(KIND);
            Optional<CompoundTag> savedAppearance = saved.getCompound(APPEARANCE);
            Optional<String> savedOwner = saved.getString(OWNER);
            if (kindId.isEmpty()
                    || (saved.contains(APPEARANCE) && savedAppearance.isEmpty())
                    || (saved.contains(OWNER) && savedOwner.isEmpty())) {
                return null;
            }
            int current = SharedConstants.getCurrentVersion().dataVersion().version();
            int version = NbtUtils.getDataVersion(saved, current);
            CompoundTag entity = savedAppearance.orElseGet(CompoundTag::new).copy();
            // The fixer reads the kind from "id", so set a modded kind's own "id" appearance key aside meanwhile.
            Tag ownId = entity.remove(KIND);
            entity.putString(KIND, kindId.get());
            if (version < current) {
                Tag fixed = DataFixers.getDataFixer()
                        .update(References.ENTITY, new Dynamic<>(NbtOps.INSTANCE, (Tag) entity), version, current)
                        .getValue();
                if (!(fixed instanceof CompoundTag fixedEntity)) {
                    return null;
                }
                entity = fixedEntity;
            }
            Identifier id = Identifier.tryParse(entity.getStringOr(KIND, ""));
            if (id == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(id)) {
                return null;
            }
            EntityType<?> kind = BuiltInRegistries.ENTITY_TYPE.getValue(id);
            boolean vanilla = isVanilla(kind);
            CompoundTag appearance = new CompoundTag();
            for (String key : entity.keySet()) {
                Tag value = entity.get(key);
                boolean kept = key.equals(BABY) || (!key.equals(KIND) && isAppearanceKey(vanilla, key));
                if (kept && value != null) {
                    appearance.put(key, value);
                }
            }
            if (ownId != null && isAppearanceKey(vanilla, KIND)) {
                appearance.put(KIND, ownId);
            }
            return new MorphEntry(kind, appearance, savedOwner.orElse(""));
        } catch (RuntimeException e) {
            LOGGER.warn("Keeping a morph entry raw: it cannot be read ({})", e.toString());
            return null;
        }
    }

    /**
     * Whether {@code saved} names a kind that is not registered now (a removed mod's): such an entry is kept raw
     * quietly, because it is normal while a mod is missing.
     *
     * @param saved the saved entry
     * @return true when its {@code id} is a well-formed id that no registered kind has
     */
    public static boolean hasUnregisteredKind(CompoundTag saved) {
        Identifier id = Identifier.tryParse(saved.getStringOr(KIND, ""));
        return id != null && !BuiltInRegistries.ENTITY_TYPE.containsKey(id);
    }
}
