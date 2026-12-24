package io.github.willrieske.spellcraft.morph;

import io.github.willrieske.spellcraft.Spellcraft;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.DefaultDataComponentsBoundEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;

/**
 * Armor Minecraft makes for one kind of mob, worn in its body slot (wolf armor, horse armor, nautilus armor and what a
 * mod adds by the same rule). Morph Part 4 spec D3.
 */
@EventBusSubscriber(modid = Spellcraft.MODID)
public final class MatchingArmor {
    /** Per kind: whether some registered item is matching armor for it. Both sides of a single-player game ask. */
    private static final Map<EntityType<?>, Boolean> EXISTS = new ConcurrentHashMap<>();

    private MatchingArmor() {}

    /**
     * Whether a stack is matching armor for a kind: equippable in the body slot, naming that kind among its allowed
     * entities, and giving armor there.
     *
     * @param stack the stack
     * @param kind the kind of mob
     * @return true if it is
     */
    public static boolean isFor(ItemStack stack, EntityType<?> kind) {
        Equippable worn = stack.get(DataComponents.EQUIPPABLE);
        return worn != null
                && worn.slot() == EquipmentSlot.BODY
                && worn.allowedEntities().isPresent()
                && worn.canBeEquippedBy(BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(kind))
                && givesArmor(stack);
    }

    private static boolean givesArmor(ItemStack stack) {
        AtomicBoolean gives = new AtomicBoolean();
        stack.getAttributeModifiers().forEach(EquipmentSlot.BODY, (attribute, modifier) -> {
            if (attribute.equals(Attributes.ARMOR) && modifier.amount() > 0) {
                gives.set(true);
            }
        });
        return gives.get();
    }

    /**
     * Whether some registered item is matching armor for a kind. Kept per kind; forgotten when tags reload.
     *
     * @param kind the kind of mob
     * @return true if one exists
     */
    public static boolean existsFor(EntityType<?> kind) {
        return EXISTS.computeIfAbsent(kind, MatchingArmor::search);
    }

    private static boolean search(EntityType<?> kind) {
        for (Item item : BuiltInRegistries.ITEM) {
            if (isFor(item.getDefaultInstance(), kind)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Forgets the answers: tags decide the allowed entities of some armor.
     *
     * @param event the tag reload
     */
    @SubscribeEvent
    public static void onTagsUpdated(TagsUpdatedEvent event) {
        EXISTS.clear();
    }

    /**
     * Forgets the answers: {@link #isFor} reads the items' default components, which are bound after the tags.
     *
     * @param event the binding of the default components
     */
    @SubscribeEvent
    public static void onComponentsBound(DefaultDataComponentsBoundEvent event) {
        EXISTS.clear();
    }
}
