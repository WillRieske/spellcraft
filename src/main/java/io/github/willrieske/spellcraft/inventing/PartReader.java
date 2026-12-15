package io.github.willrieske.spellcraft.inventing;

import io.github.willrieske.spellcraft.inventing.rules.InventionNumber;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;

/**
 * Where an invention's numbers start: read from the power part's item type, never from the stack in the slot, so a
 * worn or enchanted part gives what a new one does.
 *
 * <p>Inventing spec §3.2, §3.3, §3.4.
 */
public final class PartReader {
    /** The starting durability when the power part has none. */
    public static final int DEFAULT_DURABILITY = 16;

    /** A bare hand's attack damage: what the attribute modifiers are added to. */
    static final double HAND_DAMAGE = 1.0;

    /** A bare hand's attack speed: what the attribute modifiers are added to. */
    static final double HAND_SPEED = 4.0;

    /** A trident's throw: where shot speed starts. */
    private static final double SHOT_SPEED = 2.5;

    /** Not instantiable: every member is static. */
    private PartReader() {}

    /**
     * Whether a part has Minecraft's tool data, as a tool invention's power part must.
     *
     * @param part the part
     * @return true when its item type has tool data
     */
    public static boolean isTool(ItemStack part) {
        return part.getItem().components().has(DataComponents.TOOL);
    }

    /**
     * Whether a part has Minecraft's food data, as a food invention's power part must.
     *
     * @param part the part
     * @return true when its item type has food data
     */
    public static boolean isFood(ItemStack part) {
        return part.getItem().components().has(DataComponents.FOOD);
    }

    /**
     * The value {@code number} starts at for this power part.
     *
     * @param power the power part
     * @param number the number
     * @return its starting value
     */
    public static double start(ItemStack power, InventionNumber number) {
        DataComponentMap prototype = power.getItem().components();
        ItemAttributeModifiers modifiers =
                prototype.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        FoodProperties food = prototype.get(DataComponents.FOOD);
        return switch (number) {
            case DAMAGE -> modifiers.compute(Attributes.ATTACK_DAMAGE, HAND_DAMAGE, EquipmentSlot.MAINHAND);
            case ATTACK_SPEED -> modifiers.compute(Attributes.ATTACK_SPEED, HAND_SPEED, EquipmentSlot.MAINHAND);
            case SHOT_SPEED -> SHOT_SPEED;
            case MINING_SPEED -> 1.0;
            case HUNGER -> food == null ? 0.0 : food.nutrition();
            case SATURATION -> food == null ? 0.0 : food.saturation();
        };
    }

    /**
     * The durability an invention starts at: the power part's own, or {@link #DEFAULT_DURABILITY}.
     *
     * @param power the power part
     * @return the starting durability
     */
    public static int startDurability(ItemStack power) {
        return power.getItem().components().getOrDefault(DataComponents.MAX_DAMAGE, DEFAULT_DURABILITY);
    }
}
