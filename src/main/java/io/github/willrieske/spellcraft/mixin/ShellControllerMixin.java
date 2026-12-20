package io.github.willrieske.spellcraft.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.willrieske.spellcraft.morph.Shells;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Makes the player inside a shell its controlling passenger. {@code Mob.getControllingPassenger} only ever answers a
 * mob passenger, and nobody at all for a mob with the no-AI flag (Mob.java:227). Five vanilla classes override it,
 * and each returns its own rider only when its extra condition holds, else falls back to {@code super}: a saddle for
 * {@code AbstractHorse} (AbstractHorse.java:961) and {@code AbstractNautilus} (AbstractNautilus.java:166), a saddle and
 * a carrot on a stick for {@code Pig} (Pig.java:97), a saddle and a warped fungus on a stick for {@code Strider}
 * (Strider.java:203), body armor (the harness) for {@code HappyGhast} (HappyGhast.java:343). So the {@code Mob}
 * method's return is reached for every shell, and no event reaches that answer: this changes the return value of the
 * method in {@code Mob} only. The spec asked for a target list with the five overrides too; see row 12 of "What the
 * sources already changed". {@code require = 1}: a renamed method fails startup loudly. A modded or future class that
 * overrides the method without calling {@code super} is not covered; the sweep GameTest lists kinds that are not
 * steered. The handler is thin: {@link Shells#controller}.
 *
 * <p>Morph spec §6.2, §14 (Steering 1).
 */
@Mixin(Mob.class)
abstract class ShellControllerMixin {
    /**
     * Swaps the answer of {@code getControllingPassenger} for the rider when this mob is a shell.
     *
     * @param original vanilla's answer
     * @return the rider of a shell, else vanilla's answer
     */
    @ModifyReturnValue(method = "getControllingPassenger", at = @At("RETURN"), require = 1)
    @SuppressWarnings("UnusedMethod") // invoked by Mixin at runtime, not by Java code
    private @Nullable LivingEntity spellcraft$riderControlsShell(@Nullable LivingEntity original) {
        return Shells.controller((Mob) (Object) this, original);
    }
}
