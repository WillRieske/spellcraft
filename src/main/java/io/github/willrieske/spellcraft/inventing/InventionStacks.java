package io.github.willrieske.spellcraft.inventing;

import com.mojang.logging.LogUtils;
import io.github.willrieske.spellcraft.inventing.rules.InventionNumber;
import io.github.willrieske.spellcraft.inventing.rules.Kind;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.item.component.Weapon;
import org.slf4j.Logger;

/**
 * Turns a description into a copy, and keeps a copy's vanilla data in line with its description. The description is
 * the one source of truth; the vanilla data only makes the game act on it.
 *
 * <p>Inventing spec §4.1.
 */
public final class InventionStacks {
    /** Every vanilla component {@link #sync} owns. A copy's wear ({@code DAMAGE}) is never touched. */
    private static final List<DataComponentType<?>> DERIVED = List.of(
            DataComponents.ITEM_NAME,
            DataComponents.MAX_DAMAGE,
            DataComponents.UNBREAKABLE,
            DataComponents.ATTRIBUTE_MODIFIERS,
            DataComponents.WEAPON,
            DataComponents.TOOL,
            DataComponents.FOOD,
            DataComponents.CONSUMABLE);

    /**
     * The tool data of a melee copy: no mining rules, bare-hand speed, no use taken per block, and no breaking blocks
     * in creative mode, as with a sword. Without it, a creative player's swing breaks whatever block it meets.
     */
    private static final Tool WEAPON_ONLY = new Tool(List.of(), 1.0F, 0, false);

    /** The whole hunger bar. */
    private static final int MAX_HUNGER = 20;

    /** The log of this class. */
    private static final Logger LOGGER = LogUtils.getLogger();

    /** The pages whose copies were already logged as unreadable in this run of the game. */
    private static final Set<UUID> UNREADABLE = ConcurrentHashMap.newKeySet();

    /** Not instantiable: every member is static. */
    private InventionStacks() {}

    /**
     * Whether a stack is an invention item, with or without a description.
     *
     * @param stack the stack
     * @return true when it is an invention item
     */
    public static boolean isCopy(ItemStack stack) {
        return stack.is(ModInventing.INVENTION.get());
    }

    /**
     * The description of an invention made now from these two parts: the numbers each step count comes to today are
     * written down, with the starting durability, so every later copy is built from them and not from the parts.
     *
     * @param kind the kind
     * @param shape the shape part
     * @param power the power part
     * @param steps the steps taken for each number
     * @param durability the invention's uses, or the unlimited marker
     * @param name the name
     * @param inventorName the inventor's name
     * @param inventorId the inventor's UUID
     * @param pageId the page's id
     * @return the description
     */
    public static Description describe(
            Kind kind,
            ItemStack shape,
            ItemStack power,
            Map<InventionNumber, Integer> steps,
            int durability,
            String name,
            String inventorName,
            UUID inventorId,
            UUID pageId) {
        Map<String, Integer> stepsById = new TreeMap<>();
        Map<String, Double> values = new TreeMap<>();
        for (InventionNumber number : kind.numbers()) {
            int taken = steps.getOrDefault(number, 0);
            stepsById.put(number.id(), taken);
            values.put(number.id(), number.value(PartReader.start(power, number), taken));
        }
        Body body = new Body(
                Body.FORMAT,
                kind.id(),
                Part.of(shape),
                Part.of(power),
                stepsById,
                values,
                PartReader.startDurability(power),
                durability,
                Map.of());
        return new Description(body, name, inventorName, inventorId, pageId);
    }

    /**
     * One new copy of the invention {@code description} defines.
     *
     * @param description the description
     * @return the copy, with no wear
     */
    public static ItemStack copy(Description description) {
        ItemStack stack = new ItemStack(ModInventing.INVENTION.get());
        stack.set(ModInventing.DESCRIPTION, description);
        sync(stack);
        return stack;
    }

    /**
     * Makes a copy's vanilla data what its description builds, writing only what differs. A copy with no description
     * is left alone. A copy whose description is unreadable in this world keeps its name and loses everything that
     * acts, so it does nothing here; the description itself stays on the stack untouched, and when it is readable
     * again this puts everything back.
     *
     * @param stack the copy
     */
    public static void sync(ItemStack stack) {
        Description description = stack.get(ModInventing.DESCRIPTION);
        if (description == null) {
            return;
        }
        ItemStack wanted = new ItemStack(stack.getItem());
        wanted.set(DataComponents.ITEM_NAME, Component.literal(description.name()));
        Optional<Description.Readable> readable = description.read();
        if (readable.isPresent()) {
            derive(wanted, description.body(), readable.get());
        } else if (UNREADABLE.add(description.pageId())) {
            // Once for each invention, not once a second for each copy (Inventing spec §11).
            LOGGER.warn(
                    "The invention {} names something this world does not have; its copies do nothing here",
                    description.name());
        }
        for (DataComponentType<?> type : DERIVED) {
            match(type, wanted, stack);
        }
        if (stack.has(DataComponents.MAX_DAMAGE) && !stack.has(DataComponents.DAMAGE)) {
            stack.set(DataComponents.DAMAGE, 0);
        }
    }

    /** Makes {@code stack}'s {@code type} component equal {@code wanted}'s, writing nothing when they already are. */
    private static <T> void match(DataComponentType<T> type, ItemStack wanted, ItemStack stack) {
        T value = wanted.get(type);
        if (Objects.equals(stack.get(type), value)) {
            return;
        }
        if (value == null) {
            stack.remove(type);
        } else {
            stack.set(type, value);
        }
    }

    /** Writes onto {@code wanted} everything a readable description builds. Inventing spec §4.1's table. */
    private static void derive(ItemStack wanted, Body body, Description.Readable readable) {
        if (body.unlimited()) {
            wanted.set(DataComponents.UNBREAKABLE, Unit.INSTANCE);
        } else {
            wanted.set(DataComponents.MAX_DAMAGE, Math.max(1, body.durability()));
        }
        DataComponentMap power = readable.power().getItem().components();
        switch (readable.kind()) {
            case MELEE -> {
                wanted.set(
                        DataComponents.ATTRIBUTE_MODIFIERS,
                        attack(body.value(InventionNumber.DAMAGE), body.value(InventionNumber.ATTACK_SPEED)));
                wanted.set(DataComponents.WEAPON, weapon(power));
                wanted.set(DataComponents.TOOL, WEAPON_ONLY);
            }
            case TOOL -> {
                wanted.set(
                        DataComponents.ATTRIBUTE_MODIFIERS,
                        attack(
                                body.value(InventionNumber.DAMAGE),
                                PartReader.start(readable.power(), InventionNumber.ATTACK_SPEED)));
                wanted.set(DataComponents.WEAPON, weapon(power));
                Tool own = power.get(DataComponents.TOOL);
                if (own != null) {
                    wanted.set(DataComponents.TOOL, faster(own, (float) body.value(InventionNumber.MINING_SPEED)));
                }
            }
            case FOOD -> {
                FoodProperties own = power.get(DataComponents.FOOD);
                int hunger = Math.clamp(Math.round(body.value(InventionNumber.HUNGER)), 0, MAX_HUNGER);
                wanted.set(
                        DataComponents.FOOD,
                        new FoodProperties(
                                hunger,
                                (float) body.value(InventionNumber.SATURATION),
                                own != null && own.canAlwaysEat()));
                wanted.set(
                        DataComponents.CONSUMABLE,
                        withABite(power.getOrDefault(DataComponents.CONSUMABLE, Consumables.DEFAULT_FOOD)));
            }
            case THROWN, RANGED -> {
                // Built in step 1c.
            }
        }
    }

    /** Main-hand modifiers that make a hit do {@code damage} at {@code speed}. */
    private static ItemAttributeModifiers attack(double damage, double speed) {
        return ItemAttributeModifiers.builder()
                .add(
                        Attributes.ATTACK_DAMAGE,
                        new AttributeModifier(
                                Item.BASE_ATTACK_DAMAGE_ID,
                                damage - PartReader.HAND_DAMAGE,
                                AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(
                        Attributes.ATTACK_SPEED,
                        new AttributeModifier(
                                Item.BASE_ATTACK_SPEED_ID,
                                speed - PartReader.HAND_SPEED,
                                AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .build();
    }

    /** Weapon data that takes 1 durability per hit and keeps the power part's shield-disabling time. */
    private static Weapon weapon(DataComponentMap power) {
        Weapon own = power.get(DataComponents.WEAPON);
        return new Weapon(1, own == null ? 0.0F : own.disableBlockingForSeconds());
    }

    /**
     * The power part's tool data with every speed multiplied, taking 1 durability per block. A speed stops at the
     * largest float, because a sword's cobweb rule is already that large and a multiple of it is infinity, which no
     * JSON dump of the stack can hold.
     */
    private static Tool faster(Tool own, float times) {
        List<Tool.Rule> rules = own.rules().stream()
                .map(rule -> new Tool.Rule(
                        rule.blocks(),
                        rule.speed().map(speed -> Math.min(speed * times, Float.MAX_VALUE)),
                        rule.correctForDrops()))
                .toList();
        return new Tool(
                rules,
                Math.min(own.defaultMiningSpeed() * times, Float.MAX_VALUE),
                1,
                own.canDestroyBlocksInCreative());
    }

    /**
     * The eating data with at least one tick of eating. Vanilla finishes a zero-time meal at once, on the real stack
     * and not through {@link InventionItem#finishUsingItem}, and would shrink the whole invention; a modded power part
     * can have such a meal. Every other time is kept.
     *
     * @param own the power part's own eating data
     * @return {@code own}, or a copy of it that takes one tick when {@code own} takes none
     */
    public static Consumable withABite(Consumable own) {
        if (own.consumeTicks() > 0) {
            return own;
        }
        // 0.05 seconds is one tick.
        return new Consumable(0.05F, own.animation(), own.sound(), own.hasConsumeParticles(), own.onConsumeEffects());
    }
}
