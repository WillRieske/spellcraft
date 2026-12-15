package io.github.willrieske.spellcraft.inventing;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The Inventing Table: a full, solid block with no block entity and no state. Right-clicking it opens the inventing
 * screen.
 *
 * <p>Inventing spec §2.1, §2.2.
 */
public final class InventingTableBlock extends Block {
    /** The screen's title. */
    private static final Component TITLE = Component.translatable(InventingMenu.TITLE_KEY);

    /**
     * Creates the block.
     *
     * @param properties the block's properties, as registered
     */
    public InventingTableBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    /** Opens the menu on the server; on the client the click only succeeds, and the server opens the screen. */
    @Override
    protected InteractionResult useWithoutItem(
            BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide()) {
            player.openMenu(state.getMenuProvider(level, pos));
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * The provider of this table's menu. It is also built on the client, so the book is fetched inside the lambda,
     * which runs only in {@code createMenu}, on the server.
     */
    @Override
    protected MenuProvider getMenuProvider(BlockState state, Level level, BlockPos pos) {
        return new SimpleMenuProvider(
                (containerId, inventory, player) -> new InventingMenu(
                        containerId, inventory, ContainerLevelAccess.create(level, pos), Books.of(level.getServer())),
                TITLE);
    }
}
