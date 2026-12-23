package io.github.willrieske.spellcraft.morph;

import io.github.willrieske.spellcraft.Spellcraft;
import io.github.willrieske.spellcraft.spell.rules.MorphRules;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * The health and natural armor a morphed player borrows from its shell. Two saved modifiers with fixed ids (so a
 * login keeps them, and a health above 20 survives the load): Morph Part 3 spec D2, §5.
 */
public final class MorphBody {
    private static final Identifier HEALTH_ID = Spellcraft.id("morph_health");
    private static final Identifier ARMOR_ID = Spellcraft.id("morph_armor");

    private MorphBody() {}

    /**
     * Gives {@code player} the full health and natural armor of {@code shell}'s kind, keeping its share of health. The
     * health modifier adds the shell's full health minus the player's base full health, so a health-boost effect still
     * counts on top. Replaces the modifiers of an earlier shell. For a living player only. Morph Part 3 spec §5.
     *
     * @param player the morphing player
     * @param shell the mob the player is in
     * @param lift the lift of the shape the player leaves ({@link MorphState#lift}), 0 for the player themself
     * @return the lift of the new shape, to save in the morph state
     */
    public static float wear(ServerPlayer player, Mob shell, float lift) {
        float oldMax = player.getMaxHealth();
        set(
                player,
                Attributes.MAX_HEALTH,
                HEALTH_ID,
                shell.getMaxHealth() - player.getAttributeBaseValue(Attributes.MAX_HEALTH));
        set(player, Attributes.ARMOR, ARMOR_ID, shell.getAttributeBaseValue(Attributes.ARMOR));
        set(player, Attributes.ARMOR_TOUGHNESS, ARMOR_ID, shell.getAttributeBaseValue(Attributes.ARMOR_TOUGHNESS));
        return keepShare(player, lift, oldMax);
    }

    /**
     * Takes the borrowed health and armor away again, keeping the player's share of health (and taking off the lift
     * that the half-heart floor added). A dead player's health stays 0. Morph Part 3 spec §7.
     *
     * @param player the player to give back to themself
     * @param lift the lift of the shape the player leaves ({@link MorphState#lift}), 0 when none or not known
     */
    public static void take(ServerPlayer player, float lift) {
        float oldMax = player.getMaxHealth();
        remove(player, Attributes.MAX_HEALTH, HEALTH_ID);
        remove(player, Attributes.ARMOR, ARMOR_ID);
        remove(player, Attributes.ARMOR_TOUGHNESS, ARMOR_ID);
        keepShare(player, lift, oldMax);
    }

    /**
     * Whether {@code player} carries the borrowed health modifier.
     *
     * @param player any player
     * @return true while the modifier is on
     */
    public static boolean isWorn(ServerPlayer player) {
        AttributeInstance health = player.getAttribute(Attributes.MAX_HEALTH);
        return health != null && health.hasModifier(HEALTH_ID);
    }

    private static void set(ServerPlayer player, Holder<Attribute> attribute, Identifier id, double amount) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance != null) {
            instance.addOrReplacePermanentModifier(
                    new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_VALUE));
        }
    }

    private static void remove(ServerPlayer player, Holder<Attribute> attribute, Identifier id) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance != null) {
            instance.removeModifier(id);
        }
    }

    /** Scales the health to the new full health and answers the lift the new health holds (0 for a dead player). */
    private static float keepShare(ServerPlayer player, float lift, float oldMax) {
        // A dead player stays at 0: lifting it would bring it back to life with its items on the ground (P3 spec §7).
        if (player.getHealth() > 0.0F) {
            MorphRules.Carried carried =
                    MorphRules.carryHealth(player.getHealth(), lift, oldMax, player.getMaxHealth());
            player.setHealth(carried.health());
            return carried.lift();
        }
        return 0.0F;
    }
}
