package io.github.willrieske.spellcraft.morph;

import io.github.willrieske.spellcraft.Spellcraft;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;

/**
 * Which kinds can be collected: every kind with default attributes (vanilla's and other mods'), except the player and
 * the kinds in {@link #CANNOT_MORPH}. The same set gives the grid's squares and its count. Common code: the client asks
 * it too (the tag reaches clients with the other tags). Morph spec §2.2, §4.3, §4.7, §14 (Collecting).
 */
public final class MorphKinds {
    /** Kinds that cannot be collected: the armor stand, the mannequin and this mod's three helpers. */
    public static final TagKey<EntityType<?>> CANNOT_MORPH =
            TagKey.create(Registries.ENTITY_TYPE, Spellcraft.id("cannot_morph"));

    private MorphKinds() {}

    /**
     * Whether a mob of {@code kind} can be collected.
     *
     * @param kind any entity kind
     * @return true for a living kind with default attributes that is not the player or in {@link #CANNOT_MORPH}
     */
    public static boolean isCollectable(EntityType<?> kind) {
        return !kind.equals(EntityTypes.PLAYER)
                && DefaultAttributes.hasSupplier(kind)
                && !BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(kind).is(CANNOT_MORPH);
    }

    /**
     * Every collectable kind, in registry order.
     *
     * @return the kinds
     */
    public static List<EntityType<?>> all() {
        return BuiltInRegistries.ENTITY_TYPE.stream()
                .filter(MorphKinds::isCollectable)
                .toList();
    }
}
