package io.github.willrieske.spellcraft.inventing;

import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * The one item every invention is. Almost everything a copy does is vanilla acting on the data
 * {@link InventionStacks#sync} wrote; this class only finishes a bite without eating the whole copy, keeps a held
 * copy in line with its description, and writes the tooltip.
 *
 * <p>Inventing spec §4.1, §4.2, §5.4.
 */
public final class InventionItem extends Item {
    /** Tooltip line for a copy with no description. */
    public static final String BLANK_KEY = "tooltip.spellcraft.invention.blank";

    /** Tooltip line for a copy whose description names something this world lacks. */
    public static final String MISSING_KEY = "tooltip.spellcraft.invention.missing";

    /** Tooltip line "Invented by %s". */
    public static final String INVENTOR_KEY = "tooltip.spellcraft.invention.inventor";

    /** Tooltip line "%s with %s", naming the two parts. */
    public static final String PARTS_KEY = "tooltip.spellcraft.invention.parts";

    /** Prefix of the tooltip line naming the kind; the kind's id follows. */
    public static final String KIND_KEY = "tooltip.spellcraft.invention.kind.";

    /** How often, in ticks, a held copy is checked against its description: once a second. */
    private static final int SYNC_EVERY = 20;

    /**
     * Creates the item.
     *
     * @param properties the item's properties
     */
    public InventionItem(Item.Properties properties) {
        super(properties);
    }

    /**
     * Finishes a bite. Vanilla ends every bite by shrinking the stack, which would eat a whole invention at once. So
     * the food, the sounds and the after-effects are given through a throwaway twin of the stack, and the real one
     * stays whole and loses one use.
     */
    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        Consumable consumable = stack.get(DataComponents.CONSUMABLE);
        if (consumable == null) {
            return stack;
        }
        consumable.onConsume(level, entity, stack.copyWithCount(1));
        stack.hurtAndBreak(1, entity, entity.getUsedItemHand());
        return stack;
    }

    /** Once a second, puts a held copy's vanilla data back in line with its description. */
    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
        boolean held = slot == EquipmentSlot.MAINHAND || slot == EquipmentSlot.OFFHAND;
        if (held && level.getGameTime() % SYNC_EVERY == 0) {
            InventionStacks.sync(stack);
        }
    }

    /**
     * Writes the inventor, the kind and the two parts, or says why there is nothing to show.
     *
     * <p>{@code appendHoverText} is deprecated in favor of data-component tooltips, but it is still the hook vanilla
     * calls for an item's own lines, and these lines are read from a mod component.
     */
    @SuppressWarnings("deprecation")
    @Override
    public void appendHoverText(
            ItemStack stack,
            Item.TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> builder,
            TooltipFlag flag) {
        Description description = stack.get(ModInventing.DESCRIPTION);
        if (description == null) {
            builder.accept(Component.translatable(BLANK_KEY).withStyle(ChatFormatting.GRAY));
            return;
        }
        builder.accept(
                Component.translatable(INVENTOR_KEY, description.inventorName()).withStyle(ChatFormatting.GRAY));
        Optional<Description.Readable> readable = description.read();
        if (readable.isEmpty()) {
            builder.accept(Component.translatable(MISSING_KEY).withStyle(ChatFormatting.RED));
            return;
        }
        builder.accept(
                Component.translatable(KIND_KEY + readable.get().kind().id()).withStyle(ChatFormatting.GRAY));
        builder.accept(Component.translatable(
                        PARTS_KEY,
                        readable.get().shape().getItemName(),
                        readable.get().power().getItemName())
                .withStyle(ChatFormatting.GRAY));
    }
}
