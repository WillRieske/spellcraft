package io.github.willrieske.spellcraft.client.morph;

import io.github.willrieske.spellcraft.Spellcraft;
import io.github.willrieske.spellcraft.client.morph.KindFits.Row;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.data.event.GatherDataEvent;

/**
 * Proves during {@code ./gradlew runData} that {@link KindFits}' table gives the right row to each kind. A unit test
 * cannot load the entity types, so this is the one automated check of which mob gets which row: a misspelled or
 * forgotten key would otherwise fall back to the measured anchors without a sound. Morph Part 4 spec §6.
 */
@EventBusSubscriber(modid = Spellcraft.MODID, value = Dist.CLIENT)
public final class KindFitsCheck {
    private KindFitsCheck() {}

    /**
     * Runs the check and fails the datagen run if anything is off.
     *
     * @param event the client datagen event (unused: the event only schedules the check)
     * @throws IllegalStateException if a key names no entity type, a kind has the wrong row, or the table has an
     *     entry the check does not expect
     */
    @SubscribeEvent
    @SuppressWarnings("UnusedVariable") // the handler needs the event parameter to be subscribed
    public static void onGatherData(GatherDataEvent.Client event) {
        check();
    }

    /** The check itself, apart from the event. */
    static void check() {
        Map<EntityType<?>, Row> expected = Map.ofEntries(
                Map.entry(EntityTypes.ENDER_DRAGON, Row.ENDER_DRAGON),
                Map.entry(EntityTypes.WITHER, Row.WITHER),
                Map.entry(EntityTypes.WOLF, Row.WOLF),
                Map.entry(EntityTypes.SHEEP, Row.SHEEP),
                Map.entry(EntityTypes.SLIME, Row.SLIME),
                Map.entry(EntityTypes.SHULKER, Row.SHULKER),
                Map.entry(EntityTypes.GUARDIAN, Row.GUARDIAN),
                Map.entry(EntityTypes.ELDER_GUARDIAN, Row.GUARDIAN),
                Map.entry(EntityTypes.COW, Row.NONE),
                Map.entry(EntityTypes.HORSE, Row.HORSE),
                Map.entry(EntityTypes.DONKEY, Row.HORSE),
                Map.entry(EntityTypes.MULE, Row.HORSE),
                Map.entry(EntityTypes.SKELETON_HORSE, Row.HORSE),
                Map.entry(EntityTypes.ZOMBIE_HORSE, Row.HORSE),
                Map.entry(EntityTypes.CAMEL, Row.LONG_NECK),
                Map.entry(EntityTypes.CAMEL_HUSK, Row.LONG_NECK),
                Map.entry(EntityTypes.LLAMA, Row.LONG_NECK),
                Map.entry(EntityTypes.TRADER_LLAMA, Row.LONG_NECK),
                Map.entry(EntityTypes.NAUTILUS, Row.NAUTILUS),
                Map.entry(EntityTypes.ZOMBIE_NAUTILUS, Row.NAUTILUS),
                Map.entry(EntityTypes.GOAT, Row.GOAT),
                Map.entry(EntityTypes.CREAKING, Row.CREAKING),
                Map.entry(EntityTypes.COPPER_GOLEM, Row.COPPER_GOLEM),
                Map.entry(EntityTypes.PHANTOM, Row.NONE));
        for (String key : KindFits.table().keySet()) {
            if (!BuiltInRegistries.ENTITY_TYPE.containsKey(Identifier.withDefaultNamespace(key))) {
                throw new IllegalStateException("KindFits.table() key names no entity type: " + key);
            }
        }
        long withRow = expected.values().stream().filter(row -> row != Row.NONE).count();
        if (KindFits.table().size() != withRow) {
            throw new IllegalStateException(
                    "KindFits.table() has " + KindFits.table().size() + " entries, expected " + withRow);
        }
        expected.forEach((kind, row) -> {
            Row actual = KindFits.rowOf(kind);
            if (actual != row) {
                throw new IllegalStateException(BuiltInRegistries.ENTITY_TYPE.getKey(kind) + " should have row " + row
                        + " but has " + actual + ": check KindFits.table()");
            }
        });
    }
}
