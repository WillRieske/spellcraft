package io.github.willrieske.spellcraft.morph;

import io.github.willrieske.spellcraft.Spellcraft;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.Unit;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The data components Morph adds to item stacks (Morph Part 4 spec §5). */
public final class MorphComponents {
    /** The register of these components; the mod constructor adds it to the mod event bus. */
    public static final DeferredRegister.DataComponents DATA_COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Spellcraft.MODID);

    /**
     * Marks a stack as a display copy: the copy of a rider's item that its shell wears or holds only to be seen. Saved
     * with the stack, so a loaded shell's copies carry it, and sent to clients with it. A stack with this marker never
     * becomes an item entity ({@link ShellDisplay#onItemJoins}). Morph Part 4 spec §5.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Unit>> DISPLAY_COPY =
            DATA_COMPONENTS.registerComponentType(
                    "display_copy", builder -> builder.persistent(Unit.CODEC).networkSynchronized(Unit.STREAM_CODEC));

    private MorphComponents() {}
}
