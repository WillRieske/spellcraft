package io.github.willrieske.spellcraft.morph;

import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * What the library remembers of one collected mob: its kind and its look. The look is the part of the mob's saved data
 * that sets how it looks, copied key by key through an allow-list, so nothing else can come along: not its UUID (every
 * shell built from the entry would share it), not its owner, health, items, timers or flags. A mob built from the entry
 * is therefore a calm, healthy mob of that look.
 *
 * <p>Part 1 keeps one list of keys for every kind; Part 2 makes it per kind and adds the rest of the entry (Morph spec
 * §13).
 *
 * <p>Morph spec §2.3, §2.4.
 *
 * @param kind the mob's kind
 * @param look the allow-listed part of the mob's saved data, plus the {@link #BABY} flag
 */
public record MorphEntry(EntityType<?> kind, CompoundTag look) {
    /**
     * The saved keys that set a mob's look (docs/api-notes.md §29, Look keys): the name and its visibility, variants,
     * colors, sizes, a villager's job and clothes, and the single flags. Not {@code Age}: a baby is remembered as the
     * {@link #BABY} flag, never as a growing age. Public so the tests can check every key.
     * The spec's list has no {@code weather_state} (a copper golem loses its oxidation) and {@code IsScreamingGoat} is
     * a sound-only key; both are left out until Will decides.
     */
    public static final Set<String> LOOK_KEYS = Set.of(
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
            "Pumpkin");

    /** The look's own key for "this mob is a baby". Not a vanilla save key. */
    static final String BABY = "Baby";

    /** Vanilla's save key that stops a baby from growing up (docs/api-notes.md §29). */
    private static final String AGE_LOCKED = "AgeLocked";

    /**
     * The entry for {@code mob} as it is now. Reads the mob's save; changes nothing on the mob.
     *
     * @param mob the mob to remember
     * @return its kind and look
     */
    public static MorphEntry of(Mob mob) {
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, mob.registryAccess());
        mob.saveWithoutId(output);
        CompoundTag saved = output.buildResult();
        CompoundTag look = new CompoundTag();
        for (String key : LOOK_KEYS) {
            Tag value = saved.get(key);
            if (value != null) {
                look.put(key, value.copy());
            }
        }
        if (mob.isBaby()) {
            look.putBoolean(BABY, true);
        }
        return new MorphEntry(mob.getType(), look);
    }

    /**
     * A new mob of this kind with this look: its own UUID, full health, at (0, 0, 0), not yet in a level. A baby is
     * made a baby that does not grow up. Null when the kind cannot be created here (a monster on Peaceful, a kind
     * switched off) or is not a mob.
     *
     * @param level the level to create it for
     * @return the mob, or null
     */
    public @Nullable Mob create(ServerLevel level) {
        if (!(kind.create(level, EntitySpawnReason.MOB_SUMMONED) instanceof Mob mob)) {
            return null;
        }
        boolean baby = look.getBooleanOr(BABY, false);
        CompoundTag data = look.copy();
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
}
