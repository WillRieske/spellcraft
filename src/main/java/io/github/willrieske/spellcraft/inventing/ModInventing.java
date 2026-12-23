package io.github.willrieske.spellcraft.inventing;

import io.github.willrieske.spellcraft.Spellcraft;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Everything the Inventing Table registers. Inventing spec §10.5. */
public final class ModInventing {
    /** The register of the feature's data components. */
    public static final DeferredRegister.DataComponents DATA_COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Spellcraft.MODID);

    /**
     * The description every copy carries. Saved with the stack and sent to clients with it; with no stream codec
     * given, vanilla sends it through {@link Description#CODEC}.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Description>> DESCRIPTION =
            DATA_COMPONENTS.<Description>registerComponentType(
                    "invention",
                    builder -> builder.persistent(Description.CODEC).cacheEncoding());

    /** The register of the feature's items. */
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Spellcraft.MODID);

    /**
     * The invention item. One to a stack; never repaired by combining two in the crafting grid or the grindstone,
     * which would give durability away (Inventing spec §4.4).
     */
    public static final DeferredItem<InventionItem> INVENTION = ITEMS.registerItem(
            "invention",
            InventionItem::new,
            () -> new Item.Properties().stacksTo(1).setNoCombineRepair());

    /** The register of the feature's blocks. */
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Spellcraft.MODID);

    /** The Inventing Table. It is wood, as a crafting table is: the same strength, sound and note. */
    public static final DeferredBlock<InventingTableBlock> INVENTING_TABLE = BLOCKS.registerBlock(
            "inventing_table",
            InventingTableBlock::new,
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .instrument(NoteBlockInstrument.BASS)
                    .strength(2.5F)
                    .sound(BlockSoundSets.WOOD)
                    .ignitedByLava());

    /** The Inventing Table as an item. */
    public static final DeferredItem<BlockItem> INVENTING_TABLE_ITEM = ITEMS.registerSimpleBlockItem(INVENTING_TABLE);

    /** The register of the feature's menu types. */
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, Spellcraft.MODID);

    /** The Inventing Table's menu. */
    public static final DeferredHolder<MenuType<?>, MenuType<InventingMenu>> INVENTING_MENU =
            MENUS.register("inventing_table", () -> new MenuType<>(InventingMenu::new, FeatureFlags.DEFAULT_FLAGS));

    /** Not instantiable: every member is static. */
    private ModInventing() {}

    /**
     * Adds every register of the feature to the mod bus.
     *
     * @param modEventBus the mod event bus
     */
    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        DATA_COMPONENTS.register(modEventBus);
        ITEMS.register(modEventBus);
        MENUS.register(modEventBus);
    }
}
