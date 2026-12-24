package io.github.willrieske.spellcraft.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.willrieske.spellcraft.morph.Shells;
import java.util.function.Predicate;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A morphed player can place a boat. {@code BoatItem.use} gives up while the player's eyes are inside any entity, and a
 * morphed player's are always inside their shell. No event reaches that check. Vanilla's later check, that the boat
 * touches nothing, still counts the shell. {@code require = 1}.
 *
 * <p>Morph spec §6.22.
 */
@Mixin(BoatItem.class)
abstract class OwnShellBoatMixin {
    /**
     * Takes the player's own shell out of the check.
     *
     * @param pickable vanilla's filter
     * @param level the level
     * @param player the player who uses the boat
     * @return the filter to check with
     */
    @ModifyExpressionValue(
            method = "use",
            at =
                    @At(
                            value = "FIELD",
                            target =
                                    "Lnet/minecraft/world/entity/EntitySelector;CAN_BE_PICKED:Ljava/util/function/Predicate;"),
            require = 1)
    // Invoked by Mixin at runtime, not by Java code. The unused level must stay: Mixin captures the method's
    // parameters in order, and player comes after it.
    @SuppressWarnings({"UnusedMethod", "UnusedVariable"})
    private Predicate<Entity> spellcraft$boatIgnoresOwnShell(Predicate<Entity> pickable, Level level, Player player) {
        return Shells.lookingThroughOwnShell(player, pickable);
    }
}
