package io.github.willrieske.spellcraft.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/**
 * Morphation, the Scroll of Morph's effect: a marker (collecting and the library test for it), beneficial, never
 * running out, and immune to milk and totems. A death removes it, and {@code MorphationDeath} gives it back on
 * respawn. Morph spec §1.3, §1.4, §1.5.
 */
public class MorphationEffect extends MobEffect implements CureImmune {
    /** Yellow, clearly apart from Infinity's gold ({@code 0xD69614}). Morph spec §12. */
    public static final int COLOR = 0xF2D52B;

    public MorphationEffect() {
        super(MobEffectCategory.BENEFICIAL, COLOR);
    }
}
