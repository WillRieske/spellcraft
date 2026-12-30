package io.github.willrieske.spellcraft.gametest;

import io.github.willrieske.spellcraft.config.ServerConfig;
import io.github.willrieske.spellcraft.morph.MorphAttachments;
import io.github.willrieske.spellcraft.morph.MorphEntry;
import io.github.willrieske.spellcraft.morph.MorphState;
import io.github.willrieske.spellcraft.morph.Morphing;
import io.github.willrieske.spellcraft.morph.Shells;
import io.github.willrieske.spellcraft.spell.Spell;
import io.github.willrieske.spellcraft.spell.Spells;
import io.github.willrieske.spellcraft.spell.rules.MorphRules;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerRespawnPositionEvent;
import org.jspecify.annotations.Nullable;

/** Shells and riders for the Morph GameTests. */
final class MorphTestSupport {
    /**
     * Where a test shell hangs, relative to the test's structure: above the barrier box the framework puts around the
     * 3x3x3 structure, so a shell that moves is not stopped by it. Tests that use it register through
     * {@code FangGameTests.addPadded}, which clears the air around it.
     */
    static final Vec3 HANG = new Vec3(1.5, 8.0, 1.5);

    /** The menu index of the first extra slot, after vanilla's 46 (the player's inventory and armor slots). */
    static final int FIRST_EXTRA_SLOT = 46;

    private MorphTestSupport() {}

    /**
     * A marked shell of {@code type} at {@link #HANG}: a {@link #plain} mob with no motion, then marked. No AI (so
     * nothing it would do on its own can reach another test), no gravity (so it hangs), discarded when the test ends.
     *
     * <p>It marks the mob after it joined the level, which a GameTest cannot tell apart (no client); production code
     * marks first.
     *
     * @param helper the test's helper
     * @param type the kind of mob
     * @param <T> the mob's class
     * @return the shell, in the level, with no rider yet
     */
    static <T extends Mob> T shell(GameTestHelper helper, EntityType<T> type) {
        T mob = plain(helper, type);
        mob.setDeltaMovement(Vec3.ZERO);
        Shells.mark(mob);
        return mob;
    }

    /**
     * An unmarked mob of {@code type} at {@link #HANG}, like {@link #shell} but no shell: no AI, no gravity,
     * discarded when the test ends.
     *
     * @param helper the test's helper
     * @param type the kind of mob
     * @param <T> the mob's class
     * @return the mob, in the level
     */
    static <T extends Mob> T plain(GameTestHelper helper, EntityType<T> type) {
        T mob = helper.spawn(type, HANG);
        mob.setNoAi(true);
        mob.setNoGravity(true);
        GameTestSupport.whenDone(helper, mob::discard);
        return mob;
    }

    /**
     * Like {@link #plain}, but with its AI on, as a mob in the world is: for the freeze and collect tests, where the
     * no-AI flag means "frozen for good by someone else" (Morph spec §2.5). No gravity, so it stays near {@link #HANG}
     * while its AI runs; discarded when the test ends.
     *
     * @param helper the test's helper
     * @param type the kind of mob
     * @param <T> the mob's class
     * @return the mob, in the level
     */
    static <T extends Mob> T awake(GameTestHelper helper, EntityType<T> type) {
        T mob = plain(helper, type);
        mob.setNoAi(false);
        return mob;
    }

    /**
     * Builds a shell from {@code entry} and puts {@code rider} in it, at the feet of the shell the rider is in or else
     * of the rider ({@link Shells#feetOf}), with no scale: the unscaled way in that tests use, where production
     * goes through {@link Shells#enter} after {@code Morphing} has sized the shell. If the kind cannot be created here,
     * the answer is null and nothing else changes: a rider already in a shell keeps it. Otherwise it is
     * {@link Shells#enter}: null, with no new shell left in the level, if the level or the mount refuses.
     *
     * @param level the rider's level
     * @param entry the appearance to build
     * @param rider the player who will be inside
     * @return the shell with the rider in it, or null
     */
    static @Nullable Mob spawn(ServerLevel level, MorphEntry entry, ServerPlayer rider) {
        Mob shell = entry.create(level);
        return shell != null && Shells.enter(level, shell, rider, Shells.feetOf(rider)) ? shell : null;
    }

    /**
     * A survival mock player standing at {@link #HANG}.
     *
     * @param helper the test's helper
     * @return the player
     */
    static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        MockPlayers.moveTo(helper, player, HANG);
        return player;
    }

    /**
     * A survival mock player riding {@code shell}. Like a real player it is client authoritative, so the server leaves
     * the shell's brain off and never moves the shell. The rider is discarded when the test ends, after its shell (the
     * shell's own cleanup was registered first and listeners run in registration order), so the shell's removal ejects
     * the rider before the rider goes.
     *
     * @param helper the test's helper
     * @param shell the shell to ride
     * @return the rider
     */
    static ServerPlayer rider(GameTestHelper helper, Mob shell) {
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        GameTestSupport.whenDone(helper, player::discard);
        mount(helper, player, shell);
        return player;
    }

    /**
     * A survival mock player riding {@code shell} whose moves the server simulates
     * ({@link MockPlayers#serverSimulated}), for tests of the steering code. Like {@link #rider}, the player is
     * discarded when the test ends, after its shell.
     *
     * @param helper the test's helper
     * @param shell the shell to ride
     * @return the rider
     */
    static ServerPlayer simRider(GameTestHelper helper, Mob shell) {
        ServerPlayer player = MockPlayers.serverSimulated(helper, GameType.SURVIVAL);
        GameTestSupport.whenDone(helper, player::discard);
        mount(helper, player, shell);
        return player;
    }

    /**
     * Puts {@code player} on {@code shell} the way a morph does (forced, no advancement trigger) and fails the test if
     * the mount is refused.
     *
     * @param helper the test's helper
     * @param player the rider
     * @param shell the shell
     */
    static void mount(GameTestHelper helper, ServerPlayer player, Mob shell) {
        MockPlayers.moveTo(helper, player, HANG);
        helper.assertTrue(player.startRiding(shell, true, false), "setup: the player mounts the shell");
        if (Shells.isShell(shell)) {
            adopt(player, shell);
        }
    }

    /**
     * Gives a raw rider the state of a morphed player: Morphation, and a morph state of {@code shell}'s kind with no
     * change running, so {@code Morphing.onPlayerTick} leaves it alone. For tests that put a player in a shell without
     * {@link Morphing#morph}.
     *
     * @param player the rider
     * @param shell the shell it rides
     */
    static void adopt(ServerPlayer player, Mob shell) {
        Spells.cast(player, Spells.MORPH, Spell.INFINITE.getAsInt());
        player.setData(MorphAttachments.MORPH_STATE, new MorphState(shell.getType(), Optional.empty()));
    }

    /**
     * Like {@link #adopt}, but the state has a change running that is already past its slide: a tick check that wants
     * a change finds one, and {@code MorphChange} does not touch the shell's scale. For a test that sets a scale by
     * hand on a shell whose rider is in the room; without a change in the state the check changes such a rider back.
     *
     * @param player the rider
     * @param shell the shell it rides
     */
    static void adoptChanging(ServerPlayer player, Mob shell) {
        adopt(player, shell);
        int slide = MorphRules.slideTicks(ServerConfig.morphChangeTicks());
        player.setData(
                MorphAttachments.MORPH_STATE,
                new MorphState(
                        shell.getType(), Optional.of(new MorphState.Change(slide, 1.0F, false, Optional.empty()))));
    }

    /**
     * The counterpart of {@link #adopt}: removes the morph state, for tests that release or discard a shell by hand and
     * then wait a tick (otherwise the tick check would change the player back, with smoke).
     *
     * @param player the player to forget
     */
    static void forget(ServerPlayer player) {
        player.removeData(MorphAttachments.MORPH_STATE);
    }

    /**
     * A survival mock player at {@link #HANG} with Morphation, discarded when the test ends.
     *
     * @param helper the test's helper
     * @return the player, in no shell
     */
    static ServerPlayer morpher(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        GameTestSupport.whenDone(helper, player::discard);
        Spells.cast(player, Spells.MORPH, Spell.INFINITE.getAsInt());
        return player;
    }

    /**
     * Morphs {@code player} through {@link Morphing#morph} and ends the change at once ({@link #finishChange}), so the
     * shell is at full size and the player has the real health and armor. Fails the test if the morph is refused.
     *
     * @param helper the test's helper
     * @param player the player, with Morphation
     * @param entry the mob to become
     * @return the shell
     */
    static Mob morphed(GameTestHelper helper, ServerPlayer player, MorphEntry entry) {
        helper.assertTrue(Morphing.morph(player, entry), "setup: the morph is accepted");
        finishChange(player);
        Mob shell = Shells.shellOf(player);
        helper.assertTrue(shell != null, "setup: the player is in a shell");
        return shell;
    }

    /**
     * A survival player with Morphation, morphed into a fresh {@code type} mob ({@link #morpher}, {@link #morphed}).
     *
     * @param helper the test's helper
     * @param type the kind of mob
     * @return the player, in its shell
     */
    static ServerPlayer morphedInto(GameTestHelper helper, EntityType<?> type) {
        ServerPlayer player = morpher(helper);
        morphed(helper, player, new MorphEntry(type, new CompoundTag()));
        return player;
    }

    /**
     * Sets one of the player's three extra stacks.
     *
     * @param player the player, with the extra gear attachment
     * @param slot the gear index ({@code ExtraGear.RIGHT_HELMET} and the like)
     * @param stack the stack to hold
     */
    static void put(ServerPlayer player, int slot, ItemStack stack) {
        player.getData(MorphAttachments.EXTRA_GEAR).set(slot, stack);
    }

    /**
     * Adds an enchantment to a stack.
     *
     * @param helper the test's helper
     * @param stack the stack, changed
     * @param key the enchantment
     * @param level its level
     * @return {@code stack}
     */
    static ItemStack enchanted(GameTestHelper helper, ItemStack stack, ResourceKey<Enchantment> key, int level) {
        stack.enchant(
                helper.getLevel()
                        .registryAccess()
                        .lookupOrThrow(Registries.ENCHANTMENT)
                        .getOrThrow(key),
                level);
        return stack;
    }

    /**
     * A hit from a spider that is nobody's shell (a wither refuses its undead friends' hits).
     *
     * @param helper the test's helper
     * @return the damage source
     */
    static DamageSource mobHit(GameTestHelper helper) {
        Spider spider = plain(helper, EntityTypes.SPIDER);
        return helper.getLevel().damageSources().mobAttack(spider);
    }

    /**
     * What a hit of {@code amount} from a mob comes to on the server's difficulty ({@code Player.hurtServer} scales
     * it).
     *
     * @param helper the test's helper
     * @param amount the hit
     * @return the scaled hit
     */
    static float scaled(GameTestHelper helper, float amount) {
        return switch (helper.getLevel().getDifficulty()) {
            case PEACEFUL -> 0.0F;
            case EASY -> Math.min(amount / 2.0F + 1.0F, amount);
            case NORMAL -> amount;
            case HARD -> amount * 3.0F / 2.0F;
        };
    }

    /**
     * Ends a running change as it would end on its own: the shell's scale cleared, the state without a change.
     *
     * @param player a morphed player
     */
    static void finishChange(ServerPlayer player) {
        Mob shell = Shells.shellOf(player);
        if (shell != null) {
            Shells.clearScale(shell);
        }
        player.getExistingData(MorphAttachments.MORPH_STATE)
                .ifPresent(state -> player.setData(
                        MorphAttachments.MORPH_STATE, new MorphState(state.kind(), Optional.empty(), state.lift())));
    }

    /**
     * Kills {@code player} (a real death: {@code LivingDeathEvent} is posted) and respawns it as the server does after
     * the death screen; the new player is discarded when the test ends.
     *
     * @param helper the test's helper
     * @param player the player to kill
     * @return the respawned player
     */
    static ServerPlayer killAndRespawn(GameTestHelper helper, ServerPlayer player) {
        player.kill(helper.getLevel());
        return respawn(helper, player);
    }

    /** Respawns a dead player as a death does, at the middle of this test's structure (the default spawn is far). */
    static ServerPlayer respawnAtTheStructure(GameTestHelper helper, ServerPlayer dead) {
        Vec3 home = helper.absoluteVec(Vec3.atBottomCenterOf(new BlockPos(1, 1, 1)));
        Consumer<PlayerRespawnPositionEvent> toTheStructure = event -> {
            if (event.getEntity().getUUID().equals(dead.getUUID())) {
                event.setTeleportTransition(new TeleportTransition(
                        helper.getLevel(), home, Vec3.ZERO, 0.0F, 0.0F, TeleportTransition.DO_NOTHING));
            }
        };
        NeoForge.EVENT_BUS.addListener(PlayerRespawnPositionEvent.class, toTheStructure);
        try {
            return respawn(helper, dead);
        } finally {
            NeoForge.EVENT_BUS.unregister(toTheStructure);
        }
    }

    /** Respawns a dead player as the server does after the death screen. */
    static ServerPlayer respawn(GameTestHelper helper, ServerPlayer dead) {
        ServerPlayer respawned =
                helper.getLevel().getServer().getPlayerList().respawn(dead, false, Entity.RemovalReason.KILLED);
        GameTestSupport.whenDone(helper, respawned::discard);
        return respawned;
    }

    /**
     * Turns mob griefing off and puts the rule back when the test ends. The rule is global to the level, so a test
     * that calls this registers in a batch of its own.
     *
     * @param helper the test's helper
     */
    static void griefingOff(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        boolean saved = level.getGameRules().get(GameRules.MOB_GRIEFING);
        GameTestSupport.whenDone(
                helper, () -> level.getGameRules().set(GameRules.MOB_GRIEFING, saved, level.getServer()));
        level.getGameRules().set(GameRules.MOB_GRIEFING, false, level.getServer());
    }
}
