package io.github.willrieske.spellcraft.morph;

import io.github.willrieske.spellcraft.Spellcraft;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * The display copies a shell wears and holds so that its rider's gear can be seen, and the rules that keep a copy from
 * ever becoming a real item. Each tick the shell's slots are compared with the copies they should hold; a copy loses
 * what could be eaten, drunk, opened, taken or sheared off, and gains a marker ({@link MorphComponents#DISPLAY_COPY}).
 * What else keeps a copy in the shell: the shell drops nothing ({@code Shells.onDrops}), never converts
 * ({@code Shells.onConversion}), refuses clicks ({@code ShellClicks}), a dispenser does not dress it
 * ({@code ShellDispenserMixin}), a mount screen stays shut ({@code ShellInventoryPacketsMixin}), and last of all an
 * item entity that carries the marker never joins a level ({@link #onItemJoins}). Morph Part 4 spec §5, D6, D7, D9.
 */
@EventBusSubscriber(modid = Spellcraft.MODID)
public final class ShellDisplay {
    /** The slots that show the rider's same slot. */
    private static final List<EquipmentSlot> MIRRORED = List.of(
            EquipmentSlot.MAINHAND,
            EquipmentSlot.OFFHAND,
            EquipmentSlot.HEAD,
            EquipmentSlot.CHEST,
            EquipmentSlot.LEGS,
            EquipmentSlot.FEET);

    private ShellDisplay() {}

    /**
     * Refreshes a shell's display at the end of its tick, on the server. Low priority, after {@code Morphing}'s check,
     * which may have let the rider out.
     *
     * @param event the end of any entity's tick
     */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onShellTick(EntityTickEvent.Post event) {
        if (event.getEntity().level().isClientSide()) {
            return;
        }
        if (event.getEntity() instanceof Mob shell
                && !shell.isRemoved()
                && Shells.riderOf(shell) instanceof ServerPlayer rider) {
            refresh(shell, rider);
        }
    }

    /**
     * Makes the shell's slots hold the copies they should: the rider's six slots, and the body (and on a wither the
     * saddle) slot as the shape has it. A slot that already holds an equal stack is not set again, so an unchanged copy
     * sends no equipment update. A marked copy in a slot that shows nothing now (matching armor taken off, a wither's
     * helmets left behind by another shape) is taken out. In the body and saddle slots a stack that is no copy is left
     * alone, whether there is something to show or not; the six mirrored slots are the display's own. Morph Part 4
     * spec §5, D6.
     *
     * @param shell the shell
     * @param rider the player inside it
     */
    public static void refresh(Mob shell, ServerPlayer rider) {
        sweepInventory(shell);
        for (EquipmentSlot slot : MIRRORED) {
            if (slot == EquipmentSlot.MAINHAND && shell instanceof Witch witch && witch.isDrinkingPotion()) {
                continue; // the witch drinks what is in its hand and applies it at the end
            }
            show(shell, slot, copyOf(rider.getItemBySlot(slot), true));
        }
        if (shell instanceof WitherBoss) {
            showExtra(shell, EquipmentSlot.BODY, copyOf(shown(rider, ExtraGear.RIGHT_HELMET), true));
            showExtra(shell, EquipmentSlot.SADDLE, copyOf(shown(rider, ExtraGear.LEFT_HELMET), true));
        } else {
            if (ExtraSlots.has(rider, ExtraGear.MATCHING)) {
                showExtra(shell, EquipmentSlot.BODY, copyOf(shown(rider, ExtraGear.MATCHING), false));
            } else {
                clearCopy(shell, EquipmentSlot.BODY);
            }
            clearCopy(shell, EquipmentSlot.SADDLE);
        }
    }

    /** The extra stack, or nothing when the present shape does not take it (settle gives it back at the next tick). */
    private static ItemStack shown(ServerPlayer rider, int slot) {
        ItemStack stack = ExtraGear.of(rider, slot);
        return ExtraSlots.takes(rider, slot, stack) ? stack : ItemStack.EMPTY;
    }

    /**
     * Takes marked copies out of a piglin's inventory. A hit makes a piglin put its off-hand stack away
     * ({@code PiglinAi.stopHoldingOffHandItem}); what it cannot wear (its main hand is taken by the rider's own item
     * copy) goes into that inventory, where the copy would stay and be saved, though nothing in a shell reads it. Only
     * marked stacks go. A piglin has the one inventory of the kinds with a hand; an allay's and a villager's are filled
     * by pick-up, which a shell does not do ({@code ShellPickupMixin}).
     */
    private static void sweepInventory(Mob shell) {
        if (shell instanceof Piglin piglin) {
            SimpleContainer inventory = piglin.getInventory();
            for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                if (inventory.getItem(slot).has(MorphComponents.DISPLAY_COPY.get())) {
                    inventory.setItem(slot, ItemStack.EMPTY);
                }
            }
        }
    }

    private static void show(Mob shell, EquipmentSlot slot, ItemStack copy) {
        if (!ItemStack.matches(shell.getItemBySlot(slot), copy)) {
            shell.setItemSlot(slot, copy, true); // no sound, and a skeleton does not change its weapon goals
        }
    }

    /** Like {@link #show}, for the body and saddle slots: a stack there that is no copy stays untouched (spec §5). */
    private static void showExtra(Mob shell, EquipmentSlot slot, ItemStack copy) {
        ItemStack held = shell.getItemBySlot(slot);
        if (held.isEmpty() || held.has(MorphComponents.DISPLAY_COPY.get())) {
            show(shell, slot, copy);
        }
    }

    private static void clearCopy(Mob shell, EquipmentSlot slot) {
        if (shell.getItemBySlot(slot).has(MorphComponents.DISPLAY_COPY.get())) {
            shell.setItemSlot(slot, ItemStack.EMPTY, true);
        }
    }

    /**
     * The copy of one of the rider's items that a shell shows: one item, with no food, consumable or death-protection
     * data, no contents of a shulker box or bundle, and no "can be sheared off" flag, marked as a display copy. An
     * {@code unbreakable} copy takes no wear and shows damage 0 (so wear sends no new copy); matching armor stays
     * breakable, because Minecraft shows a wolf armor's cracks only then. Everything else stays, so trims, dyes,
     * enchantments and glint look and work right. Morph Part 4 spec §5, D7.
     *
     * @param real the rider's stack, not changed
     * @param unbreakable whether the copy takes no wear
     * @return the copy, or nothing for an empty stack
     */
    public static ItemStack copyOf(ItemStack real, boolean unbreakable) {
        if (real.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack copy = real.copyWithCount(1);
        copy.remove(DataComponents.FOOD);
        copy.remove(DataComponents.CONSUMABLE);
        copy.remove(DataComponents.DEATH_PROTECTION);
        copy.remove(DataComponents.CONTAINER); // nobody else may read what the rider carries
        copy.remove(DataComponents.BUNDLE_CONTENTS);
        copy.remove(DataComponents.BLOCK_ENTITY_DATA); // what a held block carries; no item model reads it
        Equippable worn = copy.get(DataComponents.EQUIPPABLE);
        if (worn != null && worn.canBeSheared()) {
            copy.set(DataComponents.EQUIPPABLE, unshearable(worn));
        }
        copy.set(MorphComponents.DISPLAY_COPY.get(), Unit.INSTANCE);
        if (unbreakable) {
            if (copy.has(DataComponents.DAMAGE)) {
                copy.set(DataComponents.DAMAGE, 0);
            }
            copy.set(DataComponents.UNBREAKABLE, Unit.INSTANCE);
        }
        return copy;
    }

    /** The same record with the "can be sheared off" flag cleared. */
    private static Equippable unshearable(Equippable worn) {
        return new Equippable(
                worn.slot(),
                worn.equipSound(),
                worn.assetId(),
                worn.cameraOverlay(),
                worn.allowedEntities(),
                worn.dispensable(),
                worn.swappable(),
                worn.damageOnHurt(),
                worn.equipOnInteract(),
                false,
                worn.shearingSound());
    }

    /**
     * The last guard: whatever made the item, a display copy never lies in the world. Death drops, shears, a mod's own
     * conversion and every other way out end here.
     *
     * @param event any entity joining a level
     */
    @SubscribeEvent
    public static void onItemJoins(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof ItemEntity item && item.getItem().has(MorphComponents.DISPLAY_COPY.get())) {
            event.setCanceled(true);
        }
    }
}
