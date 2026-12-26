package io.github.willrieske.spellcraft.client.morph;

import io.github.willrieske.spellcraft.spell.rules.MorphRank;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** The item that stands for each rank. Morph spec §5.3. */
final class RankItems {
    private RankItems() {}

    /**
     * The item of a rank.
     *
     * @param rank the rank
     * @return a new stack of its item
     */
    static ItemStack of(MorphRank rank) {
        return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(itemIdOf(rank))));
    }

    /**
     * The path of a rank's item id. A text, so that a unit test can check it without starting Minecraft.
     *
     * @param rank the rank
     * @return the item's path in the {@code minecraft} namespace
     */
    static String itemIdOf(MorphRank rank) {
        return switch (rank) {
            case BASIC -> "leather";
            case NONBASIC -> "gold_ingot";
            case GOOD -> "emerald";
            case GREAT -> "diamond";
            case CRAZY -> "netherite_ingot";
        };
    }
}
