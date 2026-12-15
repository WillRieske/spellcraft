package io.github.willrieske.spellcraft.gametest;

import io.github.willrieske.spellcraft.inventing.Description;
import io.github.willrieske.spellcraft.inventing.InventionStacks;
import io.github.willrieske.spellcraft.inventing.rules.InventionNumber;
import io.github.willrieske.spellcraft.inventing.rules.Kind;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Shared helpers of the Inventing Table's GameTests. */
public final class InventingTestSupport {
    /** A fixed inventor for descriptions made in tests. */
    public static final UUID LIAM = new UUID(0, 1);

    /** Not instantiable: every member is static. */
    private InventingTestSupport() {}

    /**
     * A description made from new items of {@code shape} and {@code power}, on a fresh page, by {@link #LIAM}.
     *
     * @param kind the kind
     * @param shape the shape part's item
     * @param power the power part's item
     * @param steps the steps taken for each number
     * @param durability the invention's uses, or the unlimited marker
     * @param name the invention's name
     * @return the description
     */
    public static Description describe(
            Kind kind, Item shape, Item power, Map<InventionNumber, Integer> steps, int durability, String name) {
        return InventionStacks.describe(
                kind,
                new ItemStack(shape),
                new ItemStack(power),
                steps,
                durability,
                name,
                "Liam",
                LIAM,
                UUID.randomUUID());
    }

    /**
     * A copy named "Test" made from new items of {@code shape} and {@code power}.
     *
     * @param kind the kind
     * @param shape the shape part's item
     * @param power the power part's item
     * @param steps the steps taken for each number
     * @param durability the invention's uses, or the unlimited marker
     * @return the copy
     */
    public static ItemStack copy(
            Kind kind, Item shape, Item power, Map<InventionNumber, Integer> steps, int durability) {
        return InventionStacks.copy(describe(kind, shape, power, steps, durability, "Test"));
    }
}
