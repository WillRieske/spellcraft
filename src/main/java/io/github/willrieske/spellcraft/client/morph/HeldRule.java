package io.github.willrieske.spellcraft.client.morph;

import java.util.List;
import net.minecraft.client.renderer.entity.layers.CrossedArmsItemLayer;
import net.minecraft.client.renderer.entity.layers.DolphinCarryingItemLayer;
import net.minecraft.client.renderer.entity.layers.FoxHeldItemLayer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.PandaHoldsItemLayer;
import net.minecraft.client.renderer.entity.layers.WitchItemLayer;
import net.minecraft.client.renderer.entity.state.EvokerRenderState;
import net.minecraft.client.renderer.entity.state.IllagerRenderState;
import net.minecraft.client.renderer.entity.state.IllusionerRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.PandaRenderState;

/**
 * How a shell's held item is shown: what the renderer's own layers already do, so the shell layer adds only what is
 * missing. Morph Part 4 spec §6 ("Held items", 1 to 4).
 */
public enum HeldRule {
    /** A layer always draws the held item itself (vanilla's hand layer, fox, dolphin, witch, villager): add nothing. */
    VANILLA,
    /** A layer draws it only at times (the illagers, the panda): add it while vanilla hides it. */
    HIDDEN_AT_TIMES,
    /** The model has arms and no layer holds items (the enderman): both items at the hands. */
    ARMS,
    /** Every other kind: the main-hand item at the bottom front edge of the head box, lying as a fox carries it. */
    MOUTH;

    /**
     * The layers, and their subclasses, that always draw the held item (spec §6, Held items, 1). The hand layer is not
     * in the list: only its exact class always draws; the illagers' subclasses hide the item at times.
     */
    private static final List<Class<?>> ALWAYS_DRAWING = List.of(
            FoxHeldItemLayer.class, DolphinCarryingItemLayer.class, WitchItemLayer.class, CrossedArmsItemLayer.class);

    /**
     * The rule for a renderer, from the classes of the layers it already has. A layer of exactly a vanilla class that
     * always draws the item wins; a subclass of the hand layer (the illagers build theirs as one, to hide the item
     * while their arms are crossed) and the panda's layer draw it at times.
     *
     * @param layers the classes of the renderer's layers, as they are when the first shell is drawn
     * @param armedModel whether the renderer's model can place an item at a hand ({@code ArmedModel})
     * @return the rule
     */
    public static HeldRule of(List<Class<?>> layers, boolean armedModel) {
        for (Class<?> layer : layers) {
            if (ItemInHandLayer.class.equals(layer)
                    || ALWAYS_DRAWING.stream().anyMatch(always -> always.isAssignableFrom(layer))) {
                return VANILLA;
            }
        }
        for (Class<?> layer : layers) {
            if (ItemInHandLayer.class.isAssignableFrom(layer) || PandaHoldsItemLayer.class.equals(layer)) {
                return HIDDEN_AT_TIMES;
            }
        }
        return armedModel ? ARMS : MOUTH;
    }

    /**
     * Whether the shell layer must draw the armor: true unless the renderer already has vanilla's armor layer (or a
     * subclass of it), which draws the armor of any shell whose equipment slots hold armor.
     *
     * @param layers the classes of the renderer's layers, as they are when the first shell is drawn
     * @return true if the shell layer draws the armor itself
     */
    public static boolean drawsArmor(List<Class<?>> layers) {
        return layers.stream().noneMatch(HumanoidArmorLayer.class::isAssignableFrom);
    }

    /**
     * Whether vanilla is hiding the held item for this state now, so the shell layer must draw it. False for a state
     * of a renderer that never hides it.
     *
     * @param state the drawing state of a shell whose rule is {@link #HIDDEN_AT_TIMES}
     * @return true while vanilla's layer draws nothing
     */
    public static boolean hiddenNow(LivingEntityRenderState state) {
        if (state instanceof EvokerRenderState evoker) {
            return !evoker.isCastingSpell;
        }
        if (state instanceof IllusionerRenderState illusioner) {
            return !illusioner.isCastingSpell && !illusioner.isAggressive;
        }
        if (state instanceof PandaRenderState panda) {
            return !(panda.isSitting && !panda.isScared);
        }
        if (state instanceof IllagerRenderState illager) {
            return !illager.isAggressive; // the vindicator
        }
        return false;
    }
}
