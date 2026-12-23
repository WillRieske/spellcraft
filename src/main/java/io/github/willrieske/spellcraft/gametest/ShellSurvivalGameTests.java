package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import com.mojang.logging.LogUtils;
import io.github.willrieske.spellcraft.morph.MorphEntry;
import io.github.willrieske.spellcraft.morph.ShellClicks;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.zombie.ZombifiedPiglin;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingConversionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.slf4j.Logger;

/**
 * Checks that need no code of ours: what vanilla's no-AI flag freezes, how big a full library is, a click on a
 * dragon's part, and what a respawn does to an effect (Morph spec §16, step 1).
 */
final class ShellSurvivalGameTests {
    /** The batch of the wither test: a thawed wither targets every living mob in reach, so it runs alone. */
    private static final String BOSS = "morph_freeze_boss";

    /** The ticks a mob is watched for while it has the no-AI flag. */
    private static final int FROZEN_TICKS = 20;

    /** The ticks a mob gets to move after the flag is cleared; short, so a thawed wither has no time to shoot. */
    private static final int THAW_TICKS = 5;

    /** The least distance a thawed mob must cover to count as moving again. */
    private static final double MOVED = 0.02;

    /** How far a frozen mob may be off its spot and still count as not moved. */
    private static final double NEAR = 0.001;

    /** The entries a full library holds in this check (Morph spec §16, step 1). */
    private static final int ENTRIES = 80;

    /**
     * The smaller of the two limits docs/api-notes.md §29 (Attachment sync) records for a clientbound custom payload:
     * the 1 048 576 bytes vanilla accepts for a payload it does not know. A registered payload, as Part 2's will be,
     * is only held by the packet frame (2 097 151 bytes); the check uses the smaller number on purpose.
     */
    private static final int PAYLOAD_LIMIT = 1_048_576;

    /** The longest name an anvil gives a name tag. */
    private static final int NAME_LENGTH = 50;

    /** Logs the measured sizes, which is copied into docs/api-notes.md §29. */
    private static final Logger LOGGER = LogUtils.getLogger();

    private ShellSurvivalGameTests() {}

    /** Registers every check; {@code SpellcraftGameTests} calls it once. */
    static void registerAll() {
        add("a_frozen_husk_hangs_and_thaws", helper -> aFrozenMobHangsAndThaws(helper, EntityTypes.HUSK, true));
        add("a_frozen_bat_hangs_and_thaws", helper -> aFrozenMobHangsAndThaws(helper, EntityTypes.BAT, false));
        FangGameTests.addPadded(
                BOSS,
                "shell_survival_a_frozen_wither_hangs_and_thaws",
                helper -> aFrozenMobHangsAndThaws(helper, EntityTypes.WITHER, false));
        add(
                "a_frozen_pig_struck_by_lightning_becomes_a_frozen_piglin",
                ShellSurvivalGameTests::aFrozenPigStruckByLightningBecomesAFrozenPiglin);
        add(
                "a_hissing_creeper_keeps_swelling_while_frozen",
                ShellSurvivalGameTests::aHissingCreeperKeepsSwellingWhileFrozen);
        add("eighty_full_entries_fit_a_payload", ShellSurvivalGameTests::eightyFullEntriesFitAPayload);
        add("a_click_on_a_dragon_shells_part_is_refused", ShellSurvivalGameTests::aClickOnADragonShellsPartIsRefused);
        add("a_death_respawn_drops_a_vanilla_effect", ShellSurvivalGameTests::aDeathRespawnDropsAVanillaEffect);
        add("an_end_exit_respawn_keeps_a_vanilla_effect", ShellSurvivalGameTests::anEndExitRespawnKeepsAVanillaEffect);
        add(
                "a_clone_handler_gives_back_an_effect_it_remembered_before_the_death",
                ShellSurvivalGameTests::aCloneHandlerGivesBackAnEffectItRememberedBeforeTheDeath);
    }

    /** Registers {@code body} as the padded test {@code shell_survival_<name>}, in the shared batch. */
    private static void add(String name, Consumer<GameTestHelper> body) {
        FangGameTests.addPadded(SHARED, "shell_survival_" + name, body);
    }

    /**
     * When a mob of this kind has the no-AI flag in mid-air and is told every tick to look east, it should neither
     * move (it does not even fall) nor turn its body or head for a second; and when the flag is cleared it should
     * move again within a few ticks, and a kind whose head follows its look target (the husk) should have turned its
     * head. The mob keeps its gravity: that a frozen mob hangs is part of what is pinned. A bat is woken first: a new
     * bat rests, and a resting bat is moved by its own tick, flag or not.
     *
     * <p>Method under test: vanilla's {@code Mob.setNoAi}, for a walking (husk), a flying (bat) and a boss (wither) mob
     *
     * <p>Morph spec §2.5, §14 (Freeze).
     */
    static void aFrozenMobHangsAndThaws(GameTestHelper helper, EntityType<? extends Mob> type, boolean headFollows) {
        // Arrange
        Mob mob = helper.spawn(type, MorphTestSupport.HANG);
        GameTestSupport.whenDone(helper, mob::discard);
        if (mob instanceof Bat bat) {
            // Bat.tick puts a resting bat at floor(y) + 1 - height whatever the flag says (Bat.java:116-121).
            bat.setResting(false);
        }
        // Something to turn to, asked again each tick (a look target lasts two ticks): east, a quarter turn away.
        BoundVexTestSupport.everyTick(
                helper, () -> mob.getLookControl().setLookAt(mob.getX() + 10.0, mob.getEyeY(), mob.getZ()));

        // Act
        mob.setNoAi(true);
        Vec3 frozenAt = mob.position();
        float yaw = mob.getYRot();
        float headYaw = mob.getYHeadRot();

        helper.startSequence()
                .thenExecuteAfter(FROZEN_TICKS, () -> {
                    // Assert
                    double moved = mob.position().distanceTo(frozenAt);
                    helper.assertTrue(moved < NEAR, "a frozen mob does not move or fall, moved " + moved);
                    helper.assertValueEqual(mob.getYRot(), yaw, "a frozen mob's yaw");
                    helper.assertValueEqual(mob.getYHeadRot(), headYaw, "a frozen mob's head yaw");

                    // Act
                    mob.setNoAi(false);
                })
                .thenExecuteAfter(THAW_TICKS, () -> {
                    // Assert
                    double moved = mob.position().distanceTo(frozenAt);
                    float turned = Math.abs(Mth.wrapDegrees(mob.getYHeadRot() - headYaw));
                    mob.discard();
                    helper.assertTrue(moved > MOVED, "a thawed mob moves again, moved " + moved);
                    helper.assertTrue(
                            !headFollows || turned > 5.0F, "a thawed mob turns its head again, turned " + turned);
                })
                .thenSucceed();
    }

    /**
     * When a pig with the no-AI flag is struck by lightning, it should turn into a zombified piglin that has the
     * no-AI flag too, and NeoForge should post one conversion Post event that names the pig and carries the piglin:
     * vanilla copies the flag in a conversion, and that event is where Part 2 hands the frozen marker to the new mob (a
     * conversion copies no attachment).
     *
     * <p>Method under test: vanilla's {@code Pig.thunderHit} and {@code ConversionType}
     *
     * <p>Morph spec §2.5 ("a pig struck by lightning stays frozen"), §14 (Freeze).
     */
    static void aFrozenPigStruckByLightningBecomesAFrozenPiglin(GameTestHelper helper) {
        // Arrange
        Pig pig = MorphTestSupport.plain(helper, EntityTypes.PIG);
        LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(helper.getLevel(), EntitySpawnReason.TRIGGERED);
        if (bolt == null) {
            throw helper.assertionException("setup: a lightning bolt");
        }
        List<LivingConversionEvent.Post> posted = new ArrayList<>();
        Consumer<LivingConversionEvent.Post> record = posted::add;

        // Act: the listener lives only for this call (BoundVexFollowGameTests.respawnAtTheStructure does the same)
        NeoForge.EVENT_BUS.addListener(LivingConversionEvent.Post.class, record);
        try {
            pig.thunderHit(helper.getLevel(), bolt);
        } finally {
            NeoForge.EVENT_BUS.unregister(record);
        }

        // Assert
        List<ZombifiedPiglin> piglins = helper.getLevel()
                .getEntitiesOfClass(ZombifiedPiglin.class, pig.getBoundingBox().inflate(2.0));
        piglins.forEach(piglin -> GameTestSupport.whenDone(helper, piglin::discard));
        helper.assertTrue(pig.isRemoved(), "the pig turned into another mob");
        helper.assertValueEqual(piglins.size(), 1, "zombified piglins where the pig was");
        helper.assertTrue(piglins.get(0).isNoAi(), "the new mob has the no-AI flag too");
        helper.assertValueEqual(posted.size(), 1, "conversion Post events");
        helper.assertTrue(posted.get(0).getEntity().equals(pig), "the event names the old mob");
        helper.assertTrue(posted.get(0).getOutcome().equals(piglins.get(0)), "the event carries the new mob");
        helper.succeed();
    }

    /**
     * When a creeper that has started to hiss gets the no-AI flag, it should keep swelling: its fuse counts in its
     * own tick, not in its AI, so the flag does not stop it. This pins a finding for Part 2's freeze (a creeper
     * collected while it hisses still explodes). The creeper is discarded long before its 30-tick fuse ends.
     *
     * <p>Method under test: vanilla's {@code Creeper.tick}
     *
     * <p>Morph spec §2.5 ("it cannot walk, turn or attack").
     */
    static void aHissingCreeperKeepsSwellingWhileFrozen(GameTestHelper helper) {
        // Arrange
        Creeper creeper = MorphTestSupport.plain(helper, EntityTypes.CREEPER);

        // Act
        creeper.setSwellDir(1);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(5, () -> {
                    float swelling = creeper.getSwelling(1.0F);
                    creeper.discard();
                    helper.assertTrue(swelling > 0.0F, "the frozen creeper kept swelling, got " + swelling);
                })
                .thenSucceed();
    }

    /**
     * When the appearance of the heaviest kind (the most appearance details, a 50-letter name shown) is written 80
     * times as one list, the bytes should be far below the limit of one clientbound custom payload: under a quarter of
     * it, so that Part 2's other entry fields have room. The measured numbers are logged for docs/api-notes.md §29.
     *
     * <p>Method under test: {@link MorphEntry#of}, measured with {@code FriendlyByteBuf.writeNbt}
     *
     * <p>Morph spec §16 (step 1: "its size with 80 full entries").
     */
    static void eightyFullEntriesFitAPayload(GameTestHelper helper) {
        // Arrange
        List<EntityType<? extends Mob>> kinds = List.of(
                EntityTypes.VILLAGER,
                EntityTypes.ZOMBIE_VILLAGER,
                EntityTypes.WOLF,
                EntityTypes.CAT,
                EntityTypes.PANDA,
                EntityTypes.HORSE,
                EntityTypes.SHEEP);
        CompoundTag heaviest = new CompoundTag();
        String heaviestKind = "";
        for (EntityType<? extends Mob> type : kinds) {
            Mob mob = MorphTestSupport.plain(helper, type);
            mob.setCustomName(Component.literal("N".repeat(NAME_LENGTH)));
            mob.setCustomNameVisible(true);
            CompoundTag appearance = MorphEntry.of(mob).appearance();
            if (written(appearance) > written(heaviest)) {
                heaviest = appearance;
                heaviestKind = EntityType.getKey(type).toString();
            }
        }

        // Act
        ListTag library = new ListTag();
        for (int i = 0; i < ENTRIES; i++) {
            library.add(heaviest.copy());
        }
        int one = written(heaviest);
        int all = written(library);

        // Assert
        LOGGER.info(
                "Morph library size: the heaviest appearance is {} bytes ({}); {} of them are {} bytes of the {} a payload"
                        + " may have",
                one,
                heaviestKind,
                ENTRIES,
                all,
                PAYLOAD_LIMIT);
        helper.assertTrue(heaviest.contains("CustomName"), "setup: the heaviest appearance carries its name");
        helper.assertTrue(
                all < PAYLOAD_LIMIT / 4,
                ENTRIES + " full appearances are under a quarter of a payload, got " + all + " bytes");
        helper.succeed();
    }

    /** The bytes {@code tag} takes when it is written to a packet buffer. */
    private static int written(Tag tag) {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            buffer.writeNbt(tag);
            return buffer.readableBytes();
        } finally {
            buffer.release();
        }
    }

    /**
     * When another player clicks the head of a dragon shell, the click should be canceled and pass; the same click
     * on a plain dragon's head is not canceled. The click's target is the part, not the dragon: the id a client's
     * click packet carries resolves to the part ({@code ServerGamePacketListenerImpl.handleInteract} asks
     * {@code getEntityOrPart}). So this also shows what Part 2's collecting rule gets ("clicking any part of the ender
     * dragon counts as clicking the dragon").
     *
     * <p>Method under test: {@link ShellClicks#onClick}, its part branch
     *
     * <p>Morph spec §2.2, §16 (step 1: "EntityInteract on dragon parts").
     */
    @SuppressWarnings("deprecation") // ServerLevel.getEntityOrPart is deprecated, and it is what the click packet uses
    static void aClickOnADragonShellsPartIsRefused(GameTestHelper helper) {
        // Arrange
        EnderDragon shell = MorphTestSupport.shell(helper, EntityTypes.ENDER_DRAGON);
        MorphTestSupport.rider(helper, shell);
        EnderDragon dragon = MorphTestSupport.plain(helper, EntityTypes.ENDER_DRAGON);
        ServerPlayer other = MorphTestSupport.player(helper);
        GameTestSupport.whenDone(helper, other::discard);

        // Act: the hook Player.interactOn calls first; it answers null for a click nobody canceled
        InteractionResult onShell =
                CommonHooks.onInteractEntity(other, shell.head, InteractionHand.MAIN_HAND, Vec3.ZERO);
        InteractionResult onDragon =
                CommonHooks.onInteractEntity(other, dragon.head, InteractionHand.MAIN_HAND, Vec3.ZERO);

        // Assert
        helper.assertTrue(
                shell.head.equals(helper.getLevel().getEntityOrPart(shell.head.getId())),
                "setup: the id a click packet carries resolves to the part");
        helper.assertTrue(
                InteractionResult.PASS.equals(onShell), "the click on a dragon shell's head is canceled and passes");
        helper.assertTrue(onDragon == null, "the click on a plain dragon's head is not canceled");
        helper.succeed();
    }

    /** A survival mock player in the test's structure that has the Glowing effect for five minutes. */
    private static ServerPlayer glowing(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        MockPlayers.moveIntoTest(helper, player);
        player.addEffect(new MobEffectInstance(MobEffects.GLOWING, 6000));
        return player;
    }

    /**
     * When a player with a vanilla effect respawns after a death, the new player should not have the effect: vanilla
     * copies effects only on the End's exit. (So Part 2 remembers Morphation before the death and gives it back in
     * a Clone handler, the hook {@code InfinityDeath.onClone} uses for its item stash; Infinity itself ends at death.)
     *
     * <p>Method under test: vanilla's {@code PlayerList.respawn} and {@code ServerPlayer.restoreFrom}
     *
     * <p>Morph spec §16 (step 1: "effect kept through respawn").
     */
    static void aDeathRespawnDropsAVanillaEffect(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = glowing(helper);

        // Act
        ServerPlayer respawned =
                helper.getLevel().getServer().getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED);
        GameTestSupport.whenDone(helper, respawned::discard);

        // Assert
        helper.assertFalse(respawned.hasEffect(MobEffects.GLOWING), "a death respawn drops the effect");
        helper.succeed();
    }

    /**
     * When a player with a vanilla effect is respawned the way the End's exit does it (all data kept), the new player
     * should still have the effect.
     *
     * <p>Method under test: vanilla's {@code PlayerList.respawn} and {@code ServerPlayer.restoreFrom}
     *
     * <p>Morph spec §16 (step 1: "effect kept through respawn").
     */
    static void anEndExitRespawnKeepsAVanillaEffect(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = glowing(helper);

        // Act
        ServerPlayer respawned = helper.getLevel()
                .getServer()
                .getPlayerList()
                .respawn(player, true, Entity.RemovalReason.CHANGED_DIMENSION);
        GameTestSupport.whenDone(helper, respawned::discard);

        // Assert
        helper.assertTrue(respawned.hasEffect(MobEffects.GLOWING), "an End-exit respawn keeps the effect");
        helper.succeed();
    }

    /**
     * When a player with an effect dies and respawns, the dead player's effects should already be gone when
     * {@code PlayerEvent.Clone} is posted ({@code PlayerList.respawn} removes the old player first and
     * {@code LivingEntity.remove} clears a killed mob's effects), and a handler that remembered the effect before the
     * death and adds it to the new player in Clone should leave the respawned player with it. So Part 2 remembers
     * Morphation before the death and gives it back in Clone.
     *
     * <p>Method under test: NeoForge's {@code PlayerEvent.Clone}, posted from {@code ServerPlayer.restoreFrom}
     *
     * <p>Morph spec §16 (step 1: "effect kept through respawn").
     */
    static void aCloneHandlerGivesBackAnEffectItRememberedBeforeTheDeath(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = glowing(helper);
        // The test respawns the player directly and posts no LivingDeathEvent, so it remembers the effect right
        // before the kill; Part 2 would remember it in a LivingDeathEvent handler, which runs before the removal.
        MobEffectInstance remembered = new MobEffectInstance(player.getEffect(MobEffects.GLOWING));
        boolean[] goneAtClone = {false};
        Consumer<PlayerEvent.Clone> giveBack = event -> {
            if (event.isWasDeath() && event.getOriginal().equals(player)) {
                goneAtClone[0] = !event.getOriginal().hasEffect(MobEffects.GLOWING);
                event.getEntity().addEffect(new MobEffectInstance(remembered));
            }
        };

        // Act
        ServerPlayer respawned;
        NeoForge.EVENT_BUS.addListener(PlayerEvent.Clone.class, giveBack);
        try {
            respawned =
                    helper.getLevel().getServer().getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED);
        } finally {
            NeoForge.EVENT_BUS.unregister(giveBack);
        }
        GameTestSupport.whenDone(helper, respawned::discard);

        // Assert
        helper.assertTrue(goneAtClone[0], "the dead player's effects are gone when Clone is posted");
        MobEffectInstance given = respawned.getEffect(MobEffects.GLOWING);
        helper.assertTrue(given != null, "the handler gave the remembered effect to the new player");
        helper.assertValueEqual(given.getDuration(), remembered.getDuration(), "the given effect's duration");
        helper.assertValueEqual(given.getAmplifier(), remembered.getAmplifier(), "the given effect's amplifier");
        helper.succeed();
    }
}
