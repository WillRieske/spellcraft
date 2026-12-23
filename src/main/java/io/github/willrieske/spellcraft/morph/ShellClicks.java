package io.github.willrieske.spellcraft.morph;

import io.github.willrieske.spellcraft.Spellcraft;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.armadillo.Armadillo;
import net.minecraft.world.entity.animal.cow.AbstractCow;
import net.minecraft.world.entity.animal.cow.MushroomCow;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.animal.golem.CopperGolem;
import net.minecraft.world.entity.animal.golem.SnowGolem;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.monster.skeleton.Bogged;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.IShearable;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * What another player can do to a shell by clicking it: shear, milk, dye, brush and wax, and nothing else. Morph spec
 * §14 (Shell).
 */
@EventBusSubscriber(modid = Spellcraft.MODID)
public final class ShellClicks {
    private ShellClicks() {}

    /**
     * Whether {@code stack} may be used on {@code shell} by a player other than its rider.
     *
     * @param shell a shell
     * @param stack the item in the clicker's hand
     * @return true for the pairs that leave the shell as it is but for what the item does to it. A modded shearable
     *     that is not ready to shear passes the click to its own click code, which this class does not know and may do
     *     more than shear
     */
    public static boolean allows(Mob shell, ItemStack stack) {
        if (stack.canPerformAction(ItemAbilities.SHEARS_HARVEST)) {
            // Not a mooshroom (shears turn it into a cow), a copper golem or a sulfur cube (they give up an item they
            // hold).
            return shell instanceof Sheep
                    || shell instanceof SnowGolem
                    || shell instanceof Bogged
                    || (shell instanceof IShearable && !MorphEntry.isVanilla(shell.getType()));
        }
        if (stack.getItem() instanceof DyeItem) {
            return shell instanceof Sheep;
        }
        if (stack.is(Items.BUCKET)) {
            return shell instanceof AbstractCow || shell instanceof Goat;
        }
        if (stack.is(Items.BOWL)) {
            return shell instanceof MushroomCow;
        }
        if (stack.canPerformAction(ItemAbilities.BRUSH_BRUSH)) {
            return shell instanceof Armadillo;
        }
        return shell instanceof CopperGolem && (stack.is(Items.HONEYCOMB) || stack.is(ItemTags.AXES));
    }

    /**
     * Refuses a click on a shell (or on a part of it) unless it is one of the {@link #allows allowed} pairs from a
     * player who is not the rider and is not sneaking: a refused click does nothing and passes, on both sides, so the
     * shell cannot be leashed, fed, mounted, named or traded with. A sneaking player is refused whatever it holds:
     * vanilla would tie the animals the player leads to the shell first. Morph spec §14 (Shell).
     *
     * @param event a player's click on any entity
     */
    @SubscribeEvent
    public static void onClick(PlayerInteractEvent.EntityInteract event) {
        Entity target = event.getTarget() instanceof PartEntity<?> part ? part.getParent() : event.getTarget();
        if (!Shells.isShell(target)) {
            return;
        }
        Player clicker = event.getEntity();
        boolean allowed = target instanceof Mob shell
                && !clicker.isSecondaryUseActive()
                && !clicker.equals(Shells.riderOf(shell))
                && allows(shell, clicker.getItemInHand(event.getHand()));
        if (!allowed) {
            event.setCanceled(true);
        }
    }
}
