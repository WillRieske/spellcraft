package io.github.willrieske.spellcraft.morph;

import io.github.willrieske.spellcraft.Spellcraft;
import io.github.willrieske.spellcraft.spell.AllyAttachments;
import io.github.willrieske.spellcraft.spell.rules.MorphFreeze;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingConversionEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * The freeze of a collected mob: the no-AI flag (no goals, no brain, no travel, so no walking, turning, attacking or
 * falling: docs/api-notes.md §29, Freezing with the no-AI flag) plus a frozen marker that says when it ends. Thawing is
 * not a world sweep: each level keeps the set of its frozen mobs, filled at freeze and when a marked mob joins, and
 * checks it each tick. Server thread only. Morph spec §2.5, §14 (Freeze).
 */
@EventBusSubscriber(modid = Spellcraft.MODID)
public final class Freezes {
    /** Each level's frozen mobs. */
    private static final Map<ServerLevel, Set<Mob>> FROZEN = new HashMap<>();

    private Freezes() {}

    /**
     * Freezes {@code mob} for {@code ticks}, or moves the end of its freeze. A mob that already has the no-AI flag and
     * no marker (frozen for good by a command or another mod) is left alone. A hissing creeper stops hissing (its fuse
     * runs back down); a creeper lit with flint and steel stays lit. Morph spec §2.5.
     *
     * @param mob the collected mob, on the server
     * @param ticks how long
     */
    public static void freeze(Mob mob, int ticks) {
        if (!(mob.level() instanceof ServerLevel level)) {
            return;
        }
        Optional<MorphFreeze.State> next = MorphFreeze.freeze(
                mob.isNoAi(), mob.getExistingData(MorphAttachments.FROZEN), level.getGameTime(), ticks);
        if (next.isEmpty()) {
            return;
        }
        if (!mob.isNoAi()) {
            mob.setNoAi(true);
        }
        if (mob instanceof Creeper creeper && !creeper.isIgnited()) {
            creeper.setSwellDir(-1);
        }
        mob.setData(MorphAttachments.FROZEN, next.get());
        FROZEN.computeIfAbsent(level, key -> new HashSet<>()).add(mob);
    }

    /**
     * Whether {@code mob} carries a frozen marker.
     *
     * @param mob any mob
     * @return true while Morph's freeze is on
     */
    public static boolean isFrozen(Mob mob) {
        return mob.hasData(MorphAttachments.FROZEN);
    }

    /** Ends the freeze: the flag goes only if Morph set it and the Bound Vex cure does not hold it. */
    private static void thaw(Mob mob) {
        Optional<MorphFreeze.State> state = mob.getExistingData(MorphAttachments.FROZEN);
        if (state.isPresent() && MorphFreeze.clearsNoAi(state.get(), AllyAttachments.isBeingCured(mob))) {
            mob.setNoAi(false);
        }
        mob.removeData(MorphAttachments.FROZEN);
    }

    /**
     * Thaws each frozen mob of the level whose time has come; forgets mobs that left. Morph spec §14 (Freeze).
     *
     * @param event a level's end of tick
     */
    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        Set<Mob> frozen = FROZEN.get(level);
        if (frozen == null || frozen.isEmpty()) {
            return;
        }
        long now = level.getGameTime();
        for (Mob mob : new ArrayList<>(frozen)) {
            Optional<MorphFreeze.State> state = mob.getExistingData(MorphAttachments.FROZEN);
            if (mob.isRemoved() || state.isEmpty()) {
                frozen.remove(mob);
            } else if (MorphFreeze.isDue(state.get(), now)) {
                thaw(mob);
                frozen.remove(mob);
            }
        }
    }

    /**
     * A marked mob joining a level (a load, a conversion's new mob) is watched again, or thawed at once if its time
     * passed while it was away. Morph spec §2.5, §14 (Freeze).
     *
     * @param event any entity joining a level
     */
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)
                || !(event.getEntity() instanceof Mob mob)
                || !isFrozen(mob)) {
            return;
        }
        if (MorphFreeze.isDue(mob.getData(MorphAttachments.FROZEN), level.getGameTime())) {
            thaw(mob);
        } else {
            FROZEN.computeIfAbsent(level, key -> new HashSet<>()).add(mob);
        }
    }

    /**
     * Forgets a mob that leaves its level (unloaded, removed); its marker stays on it for the next join.
     *
     * @param event any entity leaving a level
     */
    @SubscribeEvent
    public static void onLeave(EntityLeaveLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel level && event.getEntity() instanceof Mob mob) {
            Set<Mob> frozen = FROZEN.get(level);
            if (frozen != null) {
                frozen.remove(mob);
            }
        }
    }

    /**
     * Gives a converting frozen mob's marker to the new mob (a conversion copies the no-AI flag but no attachment:
     * docs/api-notes.md §29, Freezing with the no-AI flag). The new mob is watched once it joins. Morph spec §2.5.
     *
     * @param event a finished conversion
     */
    @SubscribeEvent
    public static void onConversion(LivingConversionEvent.Post event) {
        if (event.getEntity() instanceof Mob old && isFrozen(old) && event.getOutcome() instanceof Mob converted) {
            converted.setData(MorphAttachments.FROZEN, old.getData(MorphAttachments.FROZEN));
        }
    }

    /**
     * Forgets every level's set when the server stops (on an integrated server the sets would otherwise outlive the
     * world).
     *
     * @param event the server stop
     */
    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        FROZEN.clear();
    }
}
