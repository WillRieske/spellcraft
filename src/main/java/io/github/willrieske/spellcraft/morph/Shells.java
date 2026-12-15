package io.github.willrieske.spellcraft.morph;

import io.github.willrieske.spellcraft.Spellcraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.common.EventBusSubscriber;
import org.jspecify.annotations.Nullable;

/**
 * What makes a mob a player's shell (Morph spec §11, §14): a real mob the player sits hidden inside and steers. Later
 * tasks of this part add the steering, the mount rules, the set-up, the hit that passes to the rider and the rider's
 * size.
 *
 * <p>Morph spec §6.2.
 */
@EventBusSubscriber(modid = Spellcraft.MODID)
public final class Shells {
    private Shells() {}

    /**
     * Whether {@code entity} is a shell. True on both sides: the marker is synced. Cheap enough for the hot paths that
     * ask it for every mob every tick (a presence test, no allocation).
     *
     * @param entity any entity
     * @return true if it carries the shell marker
     */
    public static boolean isShell(Entity entity) {
        return entity.hasData(MorphAttachments.SHELL);
    }

    /**
     * Marks {@code mob} as a shell. Call it before the mob joins the level, so the marker reaches clients with the mob
     * itself (docs/api-notes.md §29, Attachment sync).
     *
     * @param mob the mob to mark
     */
    public static void mark(Mob mob) {
        mob.setData(MorphAttachments.SHELL, Boolean.TRUE);
    }

    /**
     * The player inside {@code shell}: its first passenger, if the entity is a shell and that passenger is a player.
     * The rider is never stored; it is whoever sits there. Morph spec §13 (Shell marker).
     *
     * @param shell any entity
     * @return the rider, or null
     */
    public static @Nullable Player riderOf(Entity shell) {
        return isShell(shell) && shell.getFirstPassenger() instanceof Player player ? player : null;
    }

    /**
     * The shell {@code player} sits in.
     *
     * @param player any player
     * @return the shell, or null if the player rides nothing or something that is not a shell
     */
    public static @Nullable Mob shellOf(Player player) {
        return player.getVehicle() instanceof Mob mob && isShell(mob) ? mob : null;
    }

    /**
     * Who steers {@code mob}: its rider if it is a shell with a player in it, else vanilla's answer. This ignores what
     * vanilla asks for (a saddle, a carrot on a stick, body armor, a mob passenger) and the no-AI flag, which vanilla
     * lets take the controller away. Called by {@code ShellControllerMixin} on both sides. Morph spec §6.2, §14
     * (Steering 1).
     *
     * @param mob the vehicle
     * @param vanilla what vanilla's {@code getControllingPassenger} answered
     * @return the entity that steers the mob, or null
     */
    public static @Nullable LivingEntity controller(Mob mob, @Nullable LivingEntity vanilla) {
        Player rider = riderOf(mob);
        return rider != null ? rider : vanilla;
    }
}
