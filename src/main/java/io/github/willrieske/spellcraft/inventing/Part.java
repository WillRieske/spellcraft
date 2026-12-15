package io.github.willrieske.spellcraft.inventing;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;

/**
 * One part of an invention, recorded as its item type plus the potion it holds when it holds a named one. Nothing
 * else of the stack is kept: not its name, enchantments, wear or made-up potion effects.
 *
 * <p>Inventing spec §3.2.
 *
 * @param item the item's id
 * @param potion the id of the named potion the item holds, if any
 */
public record Part(Identifier item, Optional<Identifier> potion) {
    /** Reads and writes a part. */
    public static final Codec<Part> CODEC = RecordCodecBuilder.create(i -> i.group(
                    Identifier.CODEC.fieldOf("item").forGetter(Part::item),
                    Identifier.CODEC.optionalFieldOf("potion").forGetter(Part::potion))
            .apply(i, Part::new));

    /**
     * The part a stack is recorded as.
     *
     * @param stack the stack
     * @return its item id and the named potion it holds, if any
     */
    public static Part of(ItemStack stack) {
        Optional<Identifier> potion = Optional.ofNullable(stack.get(DataComponents.POTION_CONTENTS))
                .flatMap(PotionContents::potion)
                .flatMap(Holder::unwrapKey)
                .map(ResourceKey::identifier);
        return new Part(BuiltInRegistries.ITEM.getKey(stack.getItem()), potion);
    }

    /**
     * One new item of this part.
     *
     * @return the item, or nothing when its item or its potion does not exist in this game
     */
    public Optional<ItemStack> stack() {
        Optional<Item> known = BuiltInRegistries.ITEM.getOptional(item);
        if (known.isEmpty()) {
            return Optional.empty();
        }
        ItemStack stack = new ItemStack(known.get());
        if (potion.isPresent()) {
            Optional<Holder.Reference<Potion>> brew = BuiltInRegistries.POTION.get(potion.get());
            if (brew.isEmpty()) {
                return Optional.empty();
            }
            stack.set(DataComponents.POTION_CONTENTS, new PotionContents(brew.get()));
        }
        return Optional.of(stack);
    }
}
