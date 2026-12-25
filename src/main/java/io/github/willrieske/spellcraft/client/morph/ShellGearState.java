package io.github.willrieske.spellcraft.client.morph;

import io.github.willrieske.spellcraft.Spellcraft;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * What a shell wears and holds, as the drawing needs it: put on the drawing state of a shell, and of nothing else, by
 * {@link ShellGearEvents}. Morph Part 4 spec §6 ("Data").
 *
 * @param kind the shell's entity type (the guard's key, and a check that the state is not another entity's)
 * @param head the helmet copy
 * @param chest the chestplate copy
 * @param legs the leggings copy
 * @param rightHelmet a wither's right helmet (its body slot), else empty
 * @param leftHelmet a wither's left helmet (its saddle slot), else empty
 * @param right the item the right hand holds, ready to draw
 * @param left the item the left hand holds, ready to draw
 * @param mouth the main-hand item as a ground item, ready to draw (the mouth, the crossed arms)
 * @param woolly whether a layer of wool grown over the model is drawn: a sheep that is neither sheared nor a baby
 */
public record ShellGearState(
        EntityType<?> kind,
        ItemStack head,
        ItemStack chest,
        ItemStack legs,
        ItemStack rightHelmet,
        ItemStack leftHelmet,
        ItemStackRenderState right,
        ItemStackRenderState left,
        ItemStackRenderState mouth,
        boolean woolly) {
    /** The key under which the gear sits on a drawing state. */
    public static final ContextKey<ShellGearState> KEY = new ContextKey<>(Spellcraft.id("shell_gear"));

    /**
     * Reads a shell's gear. The item states are new for each call, so no shell's state is ever shared.
     *
     * @param shell the shell (a living entity that carries the shell marker)
     * @param items the client's item model resolver
     * @return the gear
     */
    public static ShellGearState of(LivingEntity shell, ItemModelResolver items) {
        boolean wither = shell instanceof WitherBoss;
        return new ShellGearState(
                shell.getType(),
                shell.getItemBySlot(EquipmentSlot.HEAD),
                shell.getItemBySlot(EquipmentSlot.CHEST),
                shell.getItemBySlot(EquipmentSlot.LEGS),
                wither ? shell.getItemBySlot(EquipmentSlot.BODY) : ItemStack.EMPTY,
                wither ? shell.getItemBySlot(EquipmentSlot.SADDLE) : ItemStack.EMPTY,
                hand(shell, items, HumanoidArm.RIGHT, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND),
                hand(shell, items, HumanoidArm.LEFT, ItemDisplayContext.THIRD_PERSON_LEFT_HAND),
                state(shell, items, shell.getMainHandItem(), ItemDisplayContext.GROUND),
                shell instanceof Sheep sheep && !sheep.isSheared() && !sheep.isBaby());
    }

    private static ItemStackRenderState hand(
            LivingEntity shell, ItemModelResolver items, HumanoidArm arm, ItemDisplayContext context) {
        return state(shell, items, shell.getItemHeldByArm(arm), context);
    }

    private static ItemStackRenderState state(
            LivingEntity shell, ItemModelResolver items, ItemStack stack, ItemDisplayContext context) {
        ItemStackRenderState out = new ItemStackRenderState();
        items.updateForLiving(out, stack, context, shell);
        return out;
    }
}
