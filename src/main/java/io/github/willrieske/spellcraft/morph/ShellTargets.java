package io.github.willrieske.spellcraft.morph;

import io.github.willrieske.spellcraft.Spellcraft;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.Zoglin;
import net.minecraft.world.entity.monster.creaking.Creaking;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.monster.warden.AngerLevel;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Who hunts whom around a shell: a mob a morphed player hits fights the shell, never the hidden player; a mob that
 * has no reason to hunt the rider is told to stop. Morph spec §6.11, §6.15; Morph Part 3 spec D8.
 */
@EventBusSubscriber(modid = Spellcraft.MODID)
public final class ShellTargets {
    /**
     * How far from a player a mob can already be hunting it: the largest follow range of any vanilla mob, the Ghast's
     * 100 blocks ({@code Ghast.java:119}). The search box of {@link #dropAll} reaches this far each way.
     */
    private static final double TARGET_SEARCH_RANGE = 100.0;

    /**
     * The mobs whose grudge was moved from a rider to its shell, by shell. The mobs are held by id, the shells weakly,
     * so nothing is kept alive. Server thread only. A mob hunting a shell for its own reasons (an iron golem after a
     * zombie shell) is not here, so it is not handed to the player when the shell goes. Lost with a restart, and with a
     * logout and login of the player (the shell goes with the logout): after either, a shell's grudges are not given
     * back (Morph Part 3 spec D8).
     */
    private static final Map<Mob, Set<UUID>> HANDED = new WeakHashMap<>();

    /**
     * How long a fight counts as going on, in ticks: vanilla's {@code OwnerHurtByTargetGoal} looks back as far (its
     * memory, {@code getLastDamageSource(100)}). {@code OwnerHurtTargetGoal} only asks for a new hit, so the same span
     * for the owner's hit on the rider is this class's own choice.
     */
    private static final int RECENT_FIGHT_TICKS = 100;

    private ShellTargets() {}

    /**
     * A mob about to take a rider as its target gets the shell if the rider provoked it, else is refused. A rider is
     * never a goal-based mob's target, nor the target of a brain mob that goes through {@code StartAttacking}.
     * Canceling keeps the mob's old target (docs/api-notes.md §26), so {@link Shells#enter} and
     * {@link Shells#onRiderHurt} settle a target the rider already had. Not covered: {@code Creaking}, {@code Warden},
     * {@code HoglinAi} and {@code Zoglin} write the {@code ATTACK_TARGET} brain memory themselves and bypass this
     * event ({@link #onHunterTick}). Runs after Mirror's own redirect, so a mirror image still draws an attacker off.
     * Morph spec §6.11, §6.15; Morph Part 3 spec D8.
     *
     * @param event a mob about to change its target
     */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onTarget(LivingChangeTargetEvent event) {
        if (event.getNewAboutToBeSetTarget() instanceof Player player && event.getEntity() instanceof Mob hunter) {
            Mob shell = Shells.shellOf(player);
            if (shell == null) {
                return;
            }
            if (isProvoked(hunter, player) && !hunter.equals(shell)) {
                hand(shell, hunter);
                event.setNewAboutToBeSetTarget(shell);
            } else {
                event.setCanceled(true);
            }
        }
    }

    /**
     * Whether the rider gave {@code hunter} a reason to fight it: the rider was the last to hurt it, it is a neutral
     * mob that is angry at the rider, or it is a pet of another player who is in a fight with the rider (the rider
     * hurt the owner last, or the owner last hurt the rider, within 100 ticks). A pet of the rider itself is never
     * provoked by its own owner. A golem that defends a village is not covered: its {@code DefendVillageTargetGoal}
     * picks the player by village reputation, this method knows nothing of the village, and {@link #onTarget} cancels
     * that target because the rider did not provoke the golem itself. It stays a documented limit. Morph Part 3 spec
     * D8.
     *
     * @param hunter the mob that would hunt
     * @param rider the player in a shell
     * @return true if the rider provoked the mob
     */
    static boolean isProvoked(Mob hunter, Player rider) {
        return rider.equals(hunter.getLastHurtByMob())
                || (hunter instanceof NeutralMob neutral
                        && hunter.level() instanceof ServerLevel level
                        && neutral.isAngryAt(rider, level))
                || (hunter instanceof OwnableEntity pet && fightsOwner(pet.getOwner(), rider));
    }

    /**
     * Whether {@code owner} of a pet is in a fight with {@code rider}: never when the owner is the rider. Otherwise
     * the rider was the last to hurt the owner (vanilla's {@code OwnerHurtByTargetGoal} looks back 100 ticks, and so
     * does this), or the owner last hurt the rider in that time. A pet that joins an owner's attack on the shell
     * ({@code OwnerHurtTargetGoal}) targets the shell itself, so it never asks about the rider.
     */
    private static boolean fightsOwner(@Nullable LivingEntity owner, Player rider) {
        if (owner == null || rider.equals(owner)) {
            return false;
        }
        boolean hurtLately = owner.tickCount - owner.getLastHurtMobTimestamp() <= RECENT_FIGHT_TICKS;
        return rider.equals(owner.getLastHurtByMob()) || (hurtLately && rider.equals(owner.getLastHurtMob()));
    }

    /**
     * Points a mob that hunts the rider at the shell when provoked, else makes it stop. Moves grudges along: a piglin's
     * {@code ANGRY_AT} memory and a warden's anger are handed to the shell, for the same time, because both re-check
     * their grudge and would forget the shell at once. Morph spec §6.15; Morph Part 3 spec D8.
     *
     * @param hunter the mob
     * @param rider the player in a shell
     */
    static void settle(Mob hunter, Player rider) {
        settle(hunter, rider, false);
    }

    /**
     * As {@link #settle(Mob, Player)}, but a mob in {@code provokedAnyway} counts as provoked: it was already fighting
     * the rider's last shell, which a change into another kind replaced.
     */
    private static void settle(Mob hunter, Player rider, boolean provokedAnyway) {
        Mob shell = Shells.shellOf(rider);
        if (shell == null || shell.equals(hunter)) {
            return;
        }
        Brain<?> brain = hunter.getBrain();
        if (hunter instanceof AbstractPiglin
                && brain.hasMemoryValue(MemoryModuleType.ANGRY_AT)
                && brain.isMemoryValue(MemoryModuleType.ANGRY_AT, rider.getUUID())) {
            long left = brain.getTimeUntilExpiry(MemoryModuleType.ANGRY_AT);
            hand(shell, hunter);
            brain.setMemoryWithExpiry(MemoryModuleType.ANGRY_AT, shell.getUUID(), left);
            if (hunts(hunter, rider)) {
                brain.setMemory(MemoryModuleType.ATTACK_TARGET, shell);
            }
            return;
        }
        boolean wardenGrudge = hunter instanceof Warden warden
                && warden.getEntityAngryAt().filter(rider::equals).isPresent();
        if (!hunts(hunter, rider) && !wardenGrudge && !angryAt(hunter, rider)) {
            return;
        }
        boolean provoked = provokedAnyway || isProvoked(hunter, rider);
        if (provoked) {
            hand(shell, hunter);
        }
        if (provoked && hunter instanceof NeutralMob neutral && angryAt(hunter, rider)) {
            // A neutral mob angry at the rider with no target: its anger moves to the shell, as a target would
            neutral.setPersistentAngerTarget(EntityReference.of(shell));
        }
        if (hunter instanceof Warden warden) {
            warden.clearAnger(rider);
            if (provoked) {
                // What Warden.hurtServer adds for a hit.
                warden.increaseAngerAt(shell, AngerLevel.ANGRY.getMinimumAnger() + 20, false);
            }
        }
        if (!provoked) {
            dropTarget(hunter);
        } else if (hunter instanceof Warden warden) {
            warden.setAttackTarget(shell);
        } else if (brain.hasMemoryValue(MemoryModuleType.ATTACK_TARGET)
                && brain.isMemoryValue(MemoryModuleType.ATTACK_TARGET, rider)) {
            // With the time vanilla gave it: a hoglin and a zoglin forget a target after 200 ticks.
            brain.setMemoryWithExpiry(
                    MemoryModuleType.ATTACK_TARGET, shell, brain.getTimeUntilExpiry(MemoryModuleType.ATTACK_TARGET));
        } else {
            hunter.setTarget(shell);
        }
    }

    /**
     * Settles every mob that is hunting {@code rider}, so none keeps walking up to hit a player that refuses every
     * hit: a provoked one is pointed at the shell, the rest stop. A canceled change of target keeps the old target
     * ({@link #onTarget}), so a mob that was already hunting would keep it. Morph spec §6.15.
     *
     * @param rider the player who is now in a shell
     * @param handed the ids of the mobs that were fighting the shell the rider just left ({@link #handedOver}); they
     *     count as provoked, so a change into another kind keeps the fight
     */
    static void dropAll(ServerPlayer rider, Set<UUID> handed) {
        AABB reach = rider.getBoundingBox().inflate(TARGET_SEARCH_RANGE);
        for (Mob mob :
                rider.level().getEntitiesOfClass(Mob.class, reach, mob -> hunts(mob, rider) || angryAt(mob, rider))) {
            settle(mob, rider, handed.contains(mob.getUUID()));
        }
    }

    /**
     * The ids of the mobs whose grudge was moved to {@code shell} from its rider and who still carry it, for
     * {@link Shells#enter} to hand to the next shell.
     *
     * @param shell the shell a rider is leaving
     * @return a copy of the ids, empty if none
     */
    static Set<UUID> handedOver(Mob shell) {
        return new HashSet<>(HANDED.getOrDefault(shell, Set.of()));
    }

    /**
     * Gives the rider back the fights its shell was in, as the shell goes: every mob whose grudge was moved to the
     * shell and that still hunts it, is angry at the rider again, so changing back does not end the fight. A
     * neutral mob's persistent anger target, a piglin's {@code ANGRY_AT} and a warden's anger move back, and the target
     * with them. Mobs that hunt the shell for their own reasons are left alone. A dead rider gets nothing. Call it
     * after the rider is out of the shell and before the shell is discarded. Morph Part 3 spec D8.
     *
     * @param shell the shell the rider has left
     * @param rider the player who was inside
     */
    static void returnAll(Mob shell, ServerPlayer rider) {
        Set<UUID> handed = HANDED.remove(shell);
        if (handed == null || !rider.isAlive() || !(shell.level() instanceof ServerLevel level)) {
            return;
        }
        AABB reach = shell.getBoundingBox().inflate(TARGET_SEARCH_RANGE);
        for (Mob mob : level.getEntitiesOfClass(Mob.class, reach, mob -> handed.contains(mob.getUUID()))) {
            if (!mob.equals(shell) && fightsShell(mob, shell)) {
                giveBack(mob, shell, rider);
            }
        }
    }

    /** Whether {@code mob} has {@code shell} as target, neutral anger, piglin grudge or warden anger. */
    private static boolean fightsShell(Mob mob, Mob shell) {
        Brain<?> brain = mob.getBrain();
        return hunts(mob, shell)
                || angryAt(mob, shell)
                || (mob instanceof AbstractPiglin && brain.isMemoryValue(MemoryModuleType.ANGRY_AT, shell.getUUID()))
                || (mob instanceof Warden warden
                        && warden.getEntityAngryAt().filter(shell::equals).isPresent());
    }

    /** Points the grudge of one handed-over mob back at {@code rider}, with the time vanilla gave it. */
    private static void giveBack(Mob mob, Mob shell, ServerPlayer rider) {
        Brain<?> brain = mob.getBrain();
        if (mob instanceof AbstractPiglin && brain.isMemoryValue(MemoryModuleType.ANGRY_AT, shell.getUUID())) {
            brain.setMemoryWithExpiry(
                    MemoryModuleType.ANGRY_AT, rider.getUUID(), brain.getTimeUntilExpiry(MemoryModuleType.ANGRY_AT));
        }
        if (mob instanceof Warden warden) {
            warden.clearAnger(shell);
            warden.increaseAngerAt(rider, AngerLevel.ANGRY.getMinimumAnger() + 20, false);
            warden.setAttackTarget(rider);
        } else if (brain.hasMemoryValue(MemoryModuleType.ATTACK_TARGET)
                && brain.isMemoryValue(MemoryModuleType.ATTACK_TARGET, shell)) {
            brain.setMemoryWithExpiry(
                    MemoryModuleType.ATTACK_TARGET, rider, brain.getTimeUntilExpiry(MemoryModuleType.ATTACK_TARGET));
        } else if (hunts(mob, shell)) {
            mob.setTarget(rider);
        }
        if (mob instanceof NeutralMob neutral
                && neutral.getPersistentAngerTarget() != null
                && neutral.getPersistentAngerTarget().matches(shell)) {
            neutral.setPersistentAngerTarget(EntityReference.of(rider));
        }
    }

    /** Remembers that {@code hunter}'s grudge was moved from the rider to {@code shell}. */
    private static void hand(Mob shell, Mob hunter) {
        HANDED.computeIfAbsent(shell, key -> new HashSet<>()).add(hunter.getUUID());
    }

    /**
     * After each of its own ticks, settles a brain mob that has a rider as its target or grudge: {@code Creaking},
     * {@code Warden}, {@code Hoglin}, {@code Zoglin} and the piglins write their targets past
     * {@link LivingChangeTargetEvent}. Morph spec §20; Morph Part 3 spec D8.
     *
     * @param event the end of any entity's tick
     */
    @SubscribeEvent
    public static void onHunterTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof Mob mob
                && mob.level() instanceof ServerLevel level
                && (mob instanceof Creaking
                        || mob instanceof Warden
                        || mob instanceof Hoglin
                        || mob instanceof Zoglin
                        || mob instanceof AbstractPiglin)) {
            Player rider = riderHunted(mob, level);
            if (rider != null) {
                settle(mob, rider);
            }
        }
    }

    /** The rider {@code mob} has as attack target, piglin grudge or warden anger, else null. */
    private static @Nullable Player riderHunted(Mob mob, ServerLevel level) {
        Brain<?> brain = mob.getBrain();
        if (brain.hasMemoryValue(MemoryModuleType.ATTACK_TARGET)
                && brain.getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null) instanceof Player player
                && Shells.shellOf(player) != null) {
            return player;
        }
        if (mob instanceof AbstractPiglin && brain.hasMemoryValue(MemoryModuleType.ANGRY_AT)) {
            Player angryAt = brain.getMemory(MemoryModuleType.ANGRY_AT)
                    .map(level::getPlayerByUUID)
                    .orElse(null);
            if (angryAt != null && Shells.shellOf(angryAt) != null) {
                return angryAt;
            }
        }
        if (mob instanceof Warden warden
                && warden.getEntityAngryAt().orElse(null) instanceof Player player
                && Shells.shellOf(player) != null) {
            return player;
        }
        return null;
    }

    /** Whether {@code mob} is a neutral mob whose persistent anger target is {@code who}, with or without a target. */
    private static boolean angryAt(Mob mob, LivingEntity who) {
        if (!(mob instanceof NeutralMob neutral)) {
            return false;
        }
        EntityReference<LivingEntity> target = neutral.getPersistentAngerTarget();
        return target != null && target.matches(who);
    }

    /** Whether {@code mob} has {@code player} as its target, in its own field or in its brain's attack target. */
    private static boolean hunts(Mob mob, LivingEntity player) {
        // Not getTarget(): a brain mob's override fetches a memory its brain may not have registered; so does
        // getMemory.
        return player.equals(mob.getTargetUnchecked())
                || (mob.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET)
                        && mob.getBrain()
                                .getMemory(MemoryModuleType.ATTACK_TARGET)
                                .filter(player::equals)
                                .isPresent());
    }

    /** Clears {@code mob}'s target, in its own field and in its brain's attack target. */
    private static void dropTarget(Mob mob) {
        mob.setTarget(null);
        mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
    }
}
