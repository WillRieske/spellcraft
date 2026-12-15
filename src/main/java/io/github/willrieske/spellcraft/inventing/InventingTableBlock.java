package io.github.willrieske.spellcraft.inventing;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

/**
 * The Inventing Table: a full, solid block with no block entity and no state. Right-clicking it opens the inventing
 * screen (added with the menu).
 *
 * <p>Inventing spec §2.1, §2.2.
 */
public final class InventingTableBlock extends Block {
    /**
     * Creates the block.
     *
     * @param properties the block's properties, as registered
     */
    public InventingTableBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }
}
