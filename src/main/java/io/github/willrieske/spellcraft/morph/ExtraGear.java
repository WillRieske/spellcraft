package io.github.willrieske.spellcraft.morph;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Arrays;
import java.util.Objects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/**
 * The three extra stacks a shape can take: a right helmet, a left helmet and matching armor. Held in a player attachment
 * ({@link MorphAttachments#EXTRA_GEAR}); never keep a reference to the object, because loading and a respawn put another
 * one in its place. Morph Part 4 spec D1.
 */
public final class ExtraGear {
    /** The right helmet slot (a wither's). */
    public static final int RIGHT_HELMET = 0;

    /** The left helmet slot (a wither's). */
    public static final int LEFT_HELMET = 1;

    /** The matching armor slot (wolf armor and its like). */
    public static final int MATCHING = 2;

    /** How many slots there are. */
    public static final int SIZE = 3;

    private static final Logger LOGGER = LogUtils.getLogger();

    /** One stack: a stack that cannot be read is logged and becomes empty, so one bad item never loses the other two. */
    private static final Codec<ItemStack> STACK = ItemStack.OPTIONAL_CODEC.orElse(
            (String error) -> {
                LOGGER.warn("Dropping an extra-slot item that cannot be read: {}", error);
            },
            ItemStack.EMPTY);

    /** How the three stacks are saved: the fields {@code right_helmet}, {@code left_helmet} and {@code matching}. */
    public static final MapCodec<ExtraGear> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                    STACK.optionalFieldOf("right_helmet", ItemStack.EMPTY).forGetter(gear -> gear.get(RIGHT_HELMET)),
                    STACK.optionalFieldOf("left_helmet", ItemStack.EMPTY).forGetter(gear -> gear.get(LEFT_HELMET)),
                    STACK.optionalFieldOf("matching", ItemStack.EMPTY).forGetter(gear -> gear.get(MATCHING)))
            .apply(instance, ExtraGear::new));

    private final ItemStack[] stacks = new ItemStack[SIZE];

    /**
     * Copies of the stacks whose attribute modifiers are on the player now: not saved and not copied, because the
     * modifiers are transient and a new player object has none. Null until the first refresh.
     */
    private @Nullable ItemStack @Nullable [] applied;

    /** An empty set. */
    public ExtraGear() {
        this(ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY);
    }

    private ExtraGear(ItemStack right, ItemStack left, ItemStack matching) {
        stacks[RIGHT_HELMET] = right;
        stacks[LEFT_HELMET] = left;
        stacks[MATCHING] = matching;
    }

    /**
     * The stack in a slot (the live one, not a copy).
     *
     * @param slot {@link #RIGHT_HELMET}, {@link #LEFT_HELMET} or {@link #MATCHING}
     * @return the stack, empty if none
     */
    public ItemStack get(int slot) {
        return stacks[Objects.checkIndex(slot, SIZE)];
    }

    /**
     * Puts a stack in a slot.
     *
     * @param slot the slot
     * @param stack the stack; null is not allowed (use {@link ItemStack#EMPTY})
     */
    public void set(int slot, ItemStack stack) {
        stacks[Objects.checkIndex(slot, SIZE)] = Objects.requireNonNull(stack);
    }

    /**
     * Whether every slot is empty.
     *
     * @return true when nothing is held
     */
    public boolean isEmpty() {
        return Arrays.stream(stacks).allMatch(ItemStack::isEmpty);
    }

    /**
     * Whether the modifiers of the stack now in a slot are the ones on the player: the same item and components, damage
     * aside. Before the first refresh nothing counts as applied, an empty slot included: the first refresh of a new object
     * sweeps all three slots once, so leftovers of ours on the player are taken off.
     *
     * @param slot the slot
     * @param worn the stack that should be on
     * @return true when the refresh has nothing to change
     */
    public boolean isApplied(int slot, ItemStack worn) {
        ItemStack on = applied == null ? null : applied[Objects.checkIndex(slot, SIZE)];
        if (on == null) {
            return false;
        }
        if (on.isEmpty() || worn.isEmpty()) {
            return on.isEmpty() && worn.isEmpty();
        }
        if (ItemStack.isSameItemSameComponents(on, worn)) {
            return true;
        }
        if (!on.is(worn.getItem()) || on.getDamageValue() == worn.getDamageValue()) {
            return false;
        }
        ItemStack plain = worn.copy();
        plain.setDamageValue(on.getDamageValue());
        return ItemStack.isSameItemSameComponents(on, plain);
    }

    /**
     * Records which stack's modifiers are on the player now.
     *
     * @param slot the slot
     * @param worn the stack whose modifiers were put on (it is copied)
     */
    public void markApplied(int slot, ItemStack worn) {
        if (applied == null) {
            applied = new ItemStack[SIZE]; // a slot not yet refreshed stays null, so its first refresh sweeps
        }
        applied[Objects.checkIndex(slot, SIZE)] = worn.copy();
    }

    /**
     * A player's stack in a slot, read without creating the attachment.
     *
     * @param player the player
     * @param slot the slot
     * @return the stack, empty when the player has none
     */
    public static ItemStack of(Player player, int slot) {
        return player.getExistingData(MorphAttachments.EXTRA_GEAR)
                .map(gear -> gear.get(slot))
                .orElse(ItemStack.EMPTY);
    }
}
