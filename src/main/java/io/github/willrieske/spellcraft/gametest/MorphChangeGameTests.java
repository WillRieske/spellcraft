package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.MorphTestSupport.morphed;
import static io.github.willrieske.spellcraft.gametest.MorphTestSupport.morpher;
import static io.github.willrieske.spellcraft.gametest.MorphTestSupport.plain;
import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.config.ServerConfig;
import io.github.willrieske.spellcraft.effect.ModEffects;
import io.github.willrieske.spellcraft.morph.MorphAttachments;
import io.github.willrieske.spellcraft.morph.MorphBody;
import io.github.willrieske.spellcraft.morph.MorphChange;
import io.github.willrieske.spellcraft.morph.MorphEntry;
import io.github.willrieske.spellcraft.morph.MorphState;
import io.github.willrieske.spellcraft.morph.Morphing;
import io.github.willrieske.spellcraft.morph.Shells;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.cubemob.Slime;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.consume_effects.ClearAllStatusEffectsConsumeEffect;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDestroyBlockEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * The three seconds of a change: the slide to the true size, the shift into open space, the blocks that break, and the
 * reversal when there is no room (Morph Part 3 spec §6). Every test registers with room for the whole change: the wait
 * is {@code ServerConfig.morphChangeTicks()} plus 2.
 */
final class MorphChangeGameTests {
    /** The test that turns mob griefing off runs alone: a game rule is global to the level. */
    private static final String GRIEFING_OFF = "morph_change_griefing_off";

    /** The test that shrinks the world border runs alone: the border is global to the level. */
    private static final String BORDER = "morph_change_border";

    /** Ticks the body of a test may run after the padding wait. */
    private static final int BODY_TICKS = 200;

    /** Float ratios: sizes are compared to this. */
    private static final float SIZE_EPSILON = 1.0E-4F;

    /** How close to the test's player a block or mob must be for a test's listener to act on it. */
    private static final double NEAR = 8.0;

    /** The block the player stands in, relative to the test's structure. */
    private static final BlockPos CELL = new BlockPos(1, 8, 1);

    private MorphChangeGameTests() {}

    /** Registers every test of this class; {@code SpellcraftGameTests} calls it once. */
    static void registerAll() {
        add("the_shell_slides_to_full_size", MorphChangeGameTests::theShellSlidesToFullSize);
        add("a_crawling_player_starts_small", MorphChangeGameTests::aCrawlingPlayerStartsSmall);
        add("a_shrinking_change_breaks_nothing", MorphChangeGameTests::aShrinkingChangeBreaksNothing);
        add("blocks_in_the_way_drop", MorphChangeGameTests::blocksInTheWayDrop);
        add("a_slime_is_shifted", MorphChangeGameTests::aSlimeIsShifted);
        add("a_vex_is_shifted", MorphChangeGameTests::aVexIsShifted);
        add("reverses_at_bedrock", MorphChangeGameTests::reversesAtBedrock);
        FangGameTests.addPadded(
                GRIEFING_OFF,
                "morph_change_reverses_when_griefing_is_off",
                BODY_TICKS,
                MorphChangeGameTests::reversesWhenGriefingIsOff);
        add("reverses_when_a_mod_forbids_it", MorphChangeGameTests::reversesWhenAModForbidsIt);
        FangGameTests.addPadded(
                BORDER, "morph_change_reverses_at_the_border", BODY_TICKS, MorphChangeGameTests::reversesAtTheBorder);
        add("reverses_at_the_top_of_the_world", MorphChangeGameTests::reversesAtTheTopOfTheWorld);
        add("reverses_at_the_bottom_of_the_world", MorphChangeGameTests::reversesAtTheBottomOfTheWorld);
        add("reverses_for_an_adventure_mode_rider", MorphChangeGameTests::reversesForAnAdventureModeRider);
        add("a_reversal_returns_to_the_old_mob", MorphChangeGameTests::aReversalReturnsToTheOldMob);
        add(
                "a_reversal_to_yourself_gives_back_the_effects",
                MorphChangeGameTests::aReversalToYourselfGivesBackTheEffects);
        add(
                "a_reversal_to_the_old_mob_gives_back_the_effects",
                MorphChangeGameTests::aReversalToTheOldMobGivesBackTheEffects);
        add("a_finished_change_does_not_give_the_effects_back", MorphChangeGameTests::aFinishedChangeDoesNotGiveBack);
        add(
                "a_reversal_in_a_low_gap_finds_room_for_the_old_mob",
                MorphChangeGameTests::aReversalInALowGapFindsRoomForTheOldMob);
        add("a_reversal_with_no_room_ends_as_yourself", MorphChangeGameTests::aReversalWithNoRoomEndsAsYourself);
        add(
                "a_reversal_that_cannot_be_built_ends_as_yourself",
                MorphChangeGameTests::aReversalThatCannotBeBuiltEndsAsYourself);
        add("the_dragon_is_full_size_at_once", MorphChangeGameTests::theDragonIsFullSizeAtOnce);
        add("a_change_survives_a_save", MorphChangeGameTests::aChangeSurvivesASave);
        add(
                "a_logout_in_the_middle_of_a_change_resumes_it",
                MorphChangeGameTests::aLogoutInTheMiddleOfAChangeResumesIt);
        add("a_death_during_the_change", MorphChangeGameTests::aDeathDuringTheChange);
        add("losing_morphation_mid_change_stops_it", MorphChangeGameTests::losingMorphationMidChangeStopsIt);
        add("a_death_during_a_reversal", MorphChangeGameTests::aDeathDuringAReversal);
        add(
                "a_reversal_keeps_a_weaker_effect_hidden_under_a_stronger_one",
                MorphChangeGameTests::aReversalKeepsAWeakerEffectHiddenUnderAStrongerOne);
        add("milk_during_a_change_cures_the_effects_it_removed", MorphChangeGameTests::milkCuresTheRemovedEffects);
        add(
                "changing_back_during_a_reversal_gives_back_the_effects",
                MorphChangeGameTests::changingBackDuringAReversalGivesBackTheEffects);
        add(
                "changing_back_during_a_change_gives_back_the_effects",
                MorphChangeGameTests::changingBackDuringAChangeGivesBackTheEffects);
        add(
                "a_reversal_that_cannot_be_built_gives_back_the_effects",
                MorphChangeGameTests::aReversalThatCannotBeBuiltGivesBackTheEffects);
        add("a_death_during_a_change_gives_nothing_back", MorphChangeGameTests::aDeathDuringAChangeGivesNothingBack);
    }

    /** Registers {@code body} as the padded test {@code morph_change_<name>}, in the shared batch. */
    private static void add(String name, Consumer<GameTestHelper> body) {
        FangGameTests.addPadded(SHARED, "morph_change_" + name, BODY_TICKS, body);
    }

    /** How long a test waits for a whole change: its length plus 2 ticks. */
    private static int wait(int extra) {
        return ServerConfig.morphChangeTicks() + 2 + extra;
    }

    /**
     * The blocks a test builds, restored when it ends (passed or failed), and the items and smoke clouds it leaves
     * removed. Every position is recorded the first time it is set, so setting a cell twice restores the original.
     */
    private static final class Scene {
        private final GameTestHelper helper;
        private final ServerLevel level;
        private final Map<BlockPos, BlockState> original = new HashMap<>();

        Scene(GameTestHelper helper) {
            this.helper = helper;
            this.level = helper.getLevel();
            GameTestSupport.whenDone(helper, this::restore);
        }

        /** The absolute position of a position relative to the test's structure. */
        BlockPos at(int x, int y, int z) {
            return helper.absolutePos(new BlockPos(x, y, z));
        }

        /** Sets one block (absolute position), remembering what was there. */
        void set(BlockPos pos, Block block) {
            original.putIfAbsent(pos, level.getBlockState(pos));
            level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS);
        }

        /** Fills the box between two relative corners, both included. */
        void fill(BlockPos relativeFrom, BlockPos relativeTo, Block block) {
            for (BlockPos pos :
                    BlockPos.betweenClosed(helper.absolutePos(relativeFrom), helper.absolutePos(relativeTo))) {
                set(pos.immutable(), block);
            }
        }

        /**
         * A solid 3-wide room of {@code wall} around the player's block with {@code height} blocks of air in it: from
         * the floor under the player's block to the lid above the air.
         */
        void shaft(Block wall, int height) {
            fill(new BlockPos(0, 7, 0), new BlockPos(2, 8 + height, 2), wall);
            for (int i = 0; i < height; i++) {
                set(at(CELL.getX(), CELL.getY() + i, CELL.getZ()), Blocks.AIR);
            }
        }

        /** How many blocks of {@code block} are in the box between two relative corners. */
        int count(BlockPos relativeFrom, BlockPos relativeTo, Block block) {
            int found = 0;
            for (BlockPos pos :
                    BlockPos.betweenClosed(helper.absolutePos(relativeFrom), helper.absolutePos(relativeTo))) {
                if (level.getBlockState(pos).is(block)) {
                    found++;
                }
            }
            return found;
        }

        private void restore() {
            original.forEach((pos, state) -> level.setBlock(pos, state, Block.UPDATE_CLIENTS));
            area().forEach(Entity::discard);
        }

        private List<Entity> area() {
            AABB box = AABB.ofSize(helper.absoluteVec(MorphTestSupport.HANG), 24.0, 24.0, 24.0);
            List<Entity> found = new ArrayList<>(level.getEntitiesOfClass(AreaEffectCloud.class, box));
            found.addAll(level.getEntitiesOfClass(ItemEntity.class, box));
            return found;
        }
    }

    /** The entry of a mob of {@code type} as it is now, with a mob that is gone again. */
    private static MorphEntry entry(GameTestHelper helper, EntityType<? extends Mob> type) {
        Mob mob = plain(helper, type);
        MorphEntry entry = MorphEntry.of(mob);
        mob.discard();
        return entry;
    }

    /** Morphs {@code player} into {@code entry} (the change at tick 0) and holds the new shell still in the air. */
    private static Mob start(GameTestHelper helper, ServerPlayer player, MorphEntry entry) {
        helper.assertTrue(Morphing.morph(player, entry), "setup: the morph is accepted");
        Mob shell = Shells.shellOf(player);
        helper.assertTrue(shell != null, "setup: the player is in a shell");
        shell.setNoGravity(true);
        return shell;
    }

    private static Optional<MorphState.Change> change(ServerPlayer player) {
        return player.getExistingData(MorphAttachments.MORPH_STATE).flatMap(MorphState::change);
    }

    private static boolean told(ServerPlayer player, EntityType<?> kind) {
        List<Component> messages = GameTestSupport.drainChat(player);
        return messages.stream()
                .anyMatch(message -> message.getContents() instanceof TranslatableContents contents
                        && contents.getKey().equals(MorphChange.NO_ROOM_KEY)
                        && contents.getArgs().length == 1
                        && kind.getDescription().equals(contents.getArgs()[0]));
    }

    private static void assertFullSize(GameTestHelper helper, Mob shell, String when) {
        helper.assertTrue(
                Math.abs(shell.getBbWidth() - shell.getType().getWidth()) < SIZE_EPSILON,
                when + ": the width is the kind's, " + shell.getBbWidth());
        helper.assertTrue(
                Math.abs(shell.getBbHeight() - shell.getType().getHeight()) < SIZE_EPSILON,
                when + ": the height is the kind's, " + shell.getBbHeight());
    }

    /** Asserts the player is themself again: no state, no shell, no borrowed body, no smoke, and a player's size. */
    private static void assertThemself(GameTestHelper helper, ServerPlayer player, String when) {
        helper.assertTrue(player.getExistingData(MorphAttachments.MORPH_STATE).isEmpty(), when + ": no morph state");
        helper.assertTrue(Shells.shellOf(player) == null, when + ": in no shell");
        helper.assertFalse(MorphBody.isWorn(player), when + ": no borrowed health");
        helper.assertValueEqual(player.getMaxHealth(), 20.0F, when + ": full health");
        helper.assertTrue(
                helper.getLevel()
                        .getEntitiesOfClass(
                                AreaEffectCloud.class,
                                AABB.ofSize(helper.absoluteVec(MorphTestSupport.HANG), 24.0, 24.0, 24.0))
                        .isEmpty(),
                when + ": no smoke cloud");
    }

    /**
     * When the player morphs into an iron golem in the open, should the shell start no wider and no taller than the
     * player was, be between the two sizes in the middle of the slide, and end at exactly the golem's size with no
     * scale modifier and no change in the state.
     *
     * <p>Method under test: {@link MorphChange#onShellTick}
     *
     * <p>Morph Part 3 spec §6 (D5).
     */
    static void theShellSlidesToFullSize(GameTestHelper helper) {
        // Arrange
        new Scene(helper);
        ServerPlayer player = morpher(helper);
        float playerWidth = player.getBbWidth();
        float playerHeight = player.getBbHeight();
        MorphEntry golem = entry(helper, EntityTypes.IRON_GOLEM);

        // Act
        Mob shell = start(helper, player, golem);

        // Assert
        helper.assertTrue(shell.getBbWidth() <= playerWidth + SIZE_EPSILON, "tick 0: no wider than the player");
        helper.assertTrue(shell.getBbHeight() <= playerHeight + SIZE_EPSILON, "tick 0: no taller than the player");
        float startWidth = shell.getBbWidth();
        helper.startSequence()
                .thenExecuteAfter(20, () -> {
                    helper.assertTrue(
                            shell.getBbWidth() > startWidth
                                    && shell.getBbWidth() < shell.getType().getWidth(),
                            "tick 20: wider than at the start, narrower than the golem, " + shell.getBbWidth());
                    helper.assertTrue(change(player).isPresent(), "tick 20: the change is running");
                })
                .thenExecuteAfter(wait(0) - 20, () -> {
                    assertFullSize(helper, shell, "after the change");
                    helper.assertTrue(
                            shell.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.SCALE)
                                    .getModifiers()
                                    .isEmpty(),
                            "no scale modifier is left");
                    helper.assertTrue(change(player).isEmpty(), "the state has no change");
                    helper.assertTrue(shell.equals(Shells.shellOf(player)), "the player is still in the shell");
                })
                .thenSucceed();
    }

    /**
     * When a player who is crawling (swimming pose, 0.6 high) morphs into an iron golem, should the shell's first
     * height be at most 0.6: the start size follows the shape the player is in, not a standing player's.
     *
     * <p>Method under test: {@link Morphing#morph}
     *
     * <p>Morph Part 3 spec §5, §6 (D5).
     */
    static void aCrawlingPlayerStartsSmall(GameTestHelper helper) {
        // Arrange
        new Scene(helper);
        ServerPlayer player = morpher(helper);
        player.setPose(Pose.SWIMMING);
        helper.assertTrue(player.getBbHeight() <= 0.6F + SIZE_EPSILON, "setup: the player is 0.6 high");
        MorphEntry golem = entry(helper, EntityTypes.IRON_GOLEM);

        // Act
        Mob shell = start(helper, player, golem);

        // Assert
        helper.assertTrue(shell.getBbHeight() <= 0.6F + SIZE_EPSILON, "the first height, " + shell.getBbHeight());
        helper.succeed();
    }

    /**
     * When a player in a tight stone room becomes a silverfish (a shell that starts bigger than it ends), should no
     * block change: a shrinking change breaks nothing.
     *
     * <p>Method under test: {@link MorphChange#onShellTick}
     *
     * <p>Morph Part 3 spec §6 (D5).
     */
    static void aShrinkingChangeBreaksNothing(GameTestHelper helper) {
        // Arrange
        Scene scene = new Scene(helper);
        ServerPlayer player = morpher(helper);
        scene.shaft(Blocks.STONE, 2);
        BlockPos low = new BlockPos(0, 7, 0);
        BlockPos high = new BlockPos(2, 10, 2);
        helper.assertValueEqual(scene.count(low, high, Blocks.STONE), 34, "setup: the room's stone");
        MorphEntry silverfish = entry(helper, EntityTypes.SILVERFISH);

        // Act
        start(helper, player, silverfish);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(wait(0), () -> {
                    helper.assertValueEqual(scene.count(low, high, Blocks.STONE), 34, "the stone is all there");
                    helper.assertTrue(change(player).isEmpty(), "the change finished");
                    helper.assertTrue(Shells.shellOf(player) != null, "the player is still the silverfish");
                })
                .thenSucceed();
    }

    /**
     * When an iron golem (1.4 by 2.7) grows in a one-block dirt shaft two high with a dirt lid, should every dirt block
     * in its final box be broken, with at least one dirt item dropped there, and the change finish.
     *
     * <p>Method under test: {@code MorphRoom.clear}, through {@link MorphChange#onShellTick}
     *
     * <p>Morph Part 3 spec §6 (D5).
     */
    static void blocksInTheWayDrop(GameTestHelper helper) {
        // Arrange
        Scene scene = new Scene(helper);
        ServerPlayer player = morpher(helper);
        scene.shaft(Blocks.DIRT, 2);
        MorphEntry golem = entry(helper, EntityTypes.IRON_GOLEM);

        // Act
        Mob shell = start(helper, player, golem);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(wait(0), () -> {
                    helper.assertTrue(change(player).isEmpty(), "the change finished");
                    ServerLevel level = helper.getLevel();
                    AABB box = shell.getBoundingBox().deflate(1.0E-3);
                    for (BlockPos pos : BlockPos.betweenClosed(
                            BlockPos.containing(box.getMinPosition()), BlockPos.containing(box.getMaxPosition()))) {
                        helper.assertTrue(
                                !level.getBlockState(pos).is(Blocks.DIRT), "no dirt in the golem's box at " + pos);
                    }
                    List<ItemEntity> drops =
                            level.getEntitiesOfClass(ItemEntity.class, AABB.ofSize(shell.position(), 12.0, 12.0, 12.0));
                    helper.assertTrue(
                            drops.stream().anyMatch(drop -> drop.getItem().is(Items.DIRT)),
                            "at least one dirt item dropped");
                })
                .thenSucceed();
    }

    /**
     * When a slime of size 2 grows beside a wall of bedrock, should the change finish at full size, not in the wall and
     * away from it. Vanilla does not shift a growing cube mob ({@code AbstractCubeMob.refreshDimensions} puts its
     * position back after every size change, so it would stay where it was and end inside the wall); the step calls the
     * shift itself.
     *
     * <p>Method under test: {@link MorphChange#onShellTick}
     *
     * <p>Morph Part 3 spec §6 (D5).
     */
    static void aSlimeIsShifted(GameTestHelper helper) {
        // Arrange
        Scene scene = new Scene(helper);
        ServerPlayer player = morpher(helper);
        scene.fill(new BlockPos(2, 7, 0), new BlockPos(2, 10, 2), Blocks.BEDROCK);
        Slime slime = plain(helper, EntityTypes.SLIME);
        slime.setSize(2, true);
        MorphEntry entry = MorphEntry.of(slime);
        slime.discard();

        // Act
        Mob shell = start(helper, player, entry);
        double startX = shell.getX();

        // Assert
        helper.startSequence()
                .thenExecuteAfter(wait(0), () -> {
                    helper.assertTrue(change(player).isEmpty(), "the change finished, not reversed");
                    helper.assertTrue(shell.equals(Shells.shellOf(player)), "the player is still the slime");
                    helper.assertTrue(
                            Math.abs(shell.getBbWidth() - 1.04F) < SIZE_EPSILON
                                    && Math.abs(shell.getBbHeight() - 1.04F) < SIZE_EPSILON,
                            "a size 2 slime is 1.04 square, " + shell.getBbWidth());
                    helper.assertTrue(helper.getLevel().noCollision(shell), "the slime is not inside the wall");
                    helper.assertTrue(shell.getX() < startX, "it moved away from the wall, x " + shell.getX());
                })
                .thenSucceed();
    }

    /**
     * When a player who is a silverfish turns into a vex beside a wall of bedrock, should the vex be shifted off the
     * wall as any other small mob is (D7): the change finishes at full size and the vex is not in the wall. The
     * silverfish comes first so that the vex's start size is small and it has to grow.
     *
     * <p>Method under test: {@link MorphChange#onShellTick}
     *
     * <p>Morph Part 3 spec §6 (D7).
     */
    static void aVexIsShifted(GameTestHelper helper) {
        // Arrange
        Scene scene = new Scene(helper);
        ServerPlayer player = morpher(helper);
        Mob silverfish = morphed(helper, player, entry(helper, EntityTypes.SILVERFISH));
        MorphEntry vex = entry(helper, EntityTypes.VEX);
        scene.fill(new BlockPos(2, 7, 0), new BlockPos(2, 10, 2), Blocks.BEDROCK);
        silverfish.setNoGravity(true);
        silverfish.setPos(helper.absoluteVec(new Vec3(1.85, CELL.getY(), 1.5)));

        // Act
        Mob shell = start(helper, player, vex);
        double startX = shell.getX();

        // Assert
        helper.startSequence()
                .thenExecuteAfter(wait(0), () -> {
                    helper.assertTrue(change(player).isEmpty(), "the change finished, not reversed");
                    helper.assertTrue(shell.equals(Shells.shellOf(player)), "the player is still the vex");
                    assertFullSize(helper, shell, "after the change");
                    helper.assertTrue(helper.getLevel().noCollision(shell), "the vex is not inside the wall");
                    helper.assertTrue(shell.getX() < startX, "it moved away from the wall, x " + shell.getX());
                })
                .thenSucceed();
    }

    /**
     * Runs a reversal from Yourself and checks what the spec says of every cause: the player is told
     * "Not enough room to morph into Iron Golem.", is themself again with the same share of health and no smoke, and
     * {@code check} finds the world unharmed.
     */
    private static void reversal(GameTestHelper helper, ServerPlayer player, Runnable check) {
        player.setHealth(10.0F);
        GameTestSupport.drainChat(player);
        MorphEntry golem = entry(helper, EntityTypes.IRON_GOLEM);

        // Act
        start(helper, player, golem);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(wait(0), () -> {
                    helper.assertTrue(told(player, EntityTypes.IRON_GOLEM), "the player is told there is no room");
                    assertThemself(helper, player, "after the reversal");
                    helper.assertTrue(
                            Math.abs(player.getHealth() - 10.0F) <= 1.0F, "the share of health, " + player.getHealth());
                    check.run();
                })
                .thenSucceed();
    }

    /**
     * When an iron golem grows in a room of bedrock, should the change run backward: the player is told there is no
     * room and is themself again with the same share, no smoke and no block broken.
     *
     * <p>Method under test: {@code MorphRoom.clear}, through {@link MorphChange#onShellTick}
     *
     * <p>Morph Part 3 spec §6 (The reversal).
     */
    static void reversesAtBedrock(GameTestHelper helper) {
        // Arrange
        Scene scene = new Scene(helper);
        ServerPlayer player = morpher(helper);
        scene.shaft(Blocks.BEDROCK, 2);
        BlockPos low = new BlockPos(0, 7, 0);
        BlockPos high = new BlockPos(2, 10, 2);

        // Act and assert
        reversal(
                helper,
                player,
                () -> helper.assertValueEqual(scene.count(low, high, Blocks.BEDROCK), 34, "no bedrock is gone"));
    }

    /**
     * When mob griefing is off and an iron golem grows in a room of dirt, should the change run backward and break no
     * dirt. The rule is global to the level, so the test runs in a batch of its own and puts the rule back.
     *
     * <p>Method under test: {@code MorphRoom.clear}
     *
     * <p>Morph Part 3 spec §6 (D5).
     */
    static void reversesWhenGriefingIsOff(GameTestHelper helper) {
        // Arrange
        Scene scene = new Scene(helper);
        ServerPlayer player = morpher(helper);
        scene.shaft(Blocks.DIRT, 2);
        ServerLevel level = helper.getLevel();
        boolean saved = level.getGameRules().get(GameRules.MOB_GRIEFING);
        GameTestSupport.whenDone(
                helper, () -> level.getGameRules().set(GameRules.MOB_GRIEFING, saved, level.getServer()));
        level.getGameRules().set(GameRules.MOB_GRIEFING, false, level.getServer());
        BlockPos low = new BlockPos(0, 7, 0);
        BlockPos high = new BlockPos(2, 10, 2);

        // Act and assert
        reversal(
                helper,
                player,
                () -> helper.assertValueEqual(scene.count(low, high, Blocks.DIRT), 34, "no dirt is gone"));
    }

    /**
     * When a mod cancels {@code LivingDestroyBlockEvent} for the blocks near the player and an iron golem grows in a
     * room of dirt, should the change run backward and break no dirt. The listener acts only near this test.
     *
     * <p>Method under test: {@code MorphRoom.clear}
     *
     * <p>Morph Part 3 spec §6 (D5).
     */
    static void reversesWhenAModForbidsIt(GameTestHelper helper) {
        // Arrange
        Scene scene = new Scene(helper);
        ServerPlayer player = morpher(helper);
        scene.shaft(Blocks.DIRT, 2);
        Vec3 here = helper.absoluteVec(MorphTestSupport.HANG);
        Consumer<LivingDestroyBlockEvent> forbid = event -> {
            if (event.getEntity().position().distanceTo(here) < NEAR) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, LivingDestroyBlockEvent.class, forbid);
        GameTestSupport.whenDone(helper, () -> NeoForge.EVENT_BUS.unregister(forbid));
        BlockPos low = new BlockPos(0, 7, 0);
        BlockPos high = new BlockPos(2, 10, 2);

        // Act and assert
        reversal(
                helper,
                player,
                () -> helper.assertValueEqual(scene.count(low, high, Blocks.DIRT), 34, "no dirt is gone"));
    }

    /**
     * When the world border is shrunk to one block around the player and an iron golem grows, should the change run
     * backward before it reaches the dirt lid above it: no dirt is broken. The border is global to the level, so the
     * test runs in a batch of its own and puts the border back.
     *
     * <p>Method under test: {@code MorphRoom.clear}
     *
     * <p>Morph Part 3 spec §6 (D5).
     */
    static void reversesAtTheBorder(GameTestHelper helper) {
        // Arrange
        Scene scene = new Scene(helper);
        ServerPlayer player = morpher(helper);
        scene.set(scene.at(CELL.getX(), CELL.getY() + 2, CELL.getZ()), Blocks.DIRT);
        WorldBorder border = helper.getLevel().getWorldBorder();
        double centerX = border.getCenterX();
        double centerZ = border.getCenterZ();
        double size = border.getSize();
        GameTestSupport.whenDone(helper, () -> {
            border.setCenter(centerX, centerZ);
            border.setSize(size);
        });
        Vec3 here = helper.absoluteVec(MorphTestSupport.HANG);
        border.setCenter(here.x, here.z);
        border.setSize(1.0);

        // Act and assert
        reversal(
                helper,
                player,
                () -> helper.assertTrue(
                        scene.count(CELL.above(2), CELL.above(2), Blocks.DIRT) == 1, "the dirt above is still there"));
    }

    /**
     * When the player stands half a block under the top of the world and an iron golem grows, should the change run
     * backward at the build height and the player be themself again.
     *
     * <p>Method under test: {@code MorphRoom.clear}
     *
     * <p>Morph Part 3 spec §6 (D5).
     */
    static void reversesAtTheTopOfTheWorld(GameTestHelper helper) {
        // Arrange
        Scene scene = new Scene(helper);
        ServerPlayer player = morpher(helper);
        ServerLevel level = helper.getLevel();
        Vec3 here = helper.absoluteVec(MorphTestSupport.HANG);
        double top = level.getMaxY() - 0.5;
        BlockPos plate = BlockPos.containing(here.x, level.getMaxY() - 2, here.z);
        for (BlockPos pos : BlockPos.betweenClosed(plate.offset(-1, 0, -1), plate.offset(1, 0, 1))) {
            scene.set(pos.immutable(), Blocks.BEDROCK);
        }
        player.teleportTo(level, here.x, top, here.z, Set.of(), 0.0F, 0.0F, false);
        player.setHealth(10.0F);
        GameTestSupport.drainChat(player);
        MorphEntry golem = entry(helper, EntityTypes.IRON_GOLEM);

        // Act
        start(helper, player, golem);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(wait(0), () -> {
                    helper.assertTrue(told(player, EntityTypes.IRON_GOLEM), "the player is told there is no room");
                    assertThemself(helper, player, "after the reversal");
                    helper.assertTrue(level.getBlockState(plate).is(Blocks.BEDROCK), "the bedrock is there");
                })
                .thenSucceed();
    }

    /**
     * When the player stands three blocks under the bottom of the world (where no block is, so only the bound can
     * refuse) and an iron golem grows, should the change run backward and the player be themself again.
     *
     * <p>Method under test: {@code MorphRoom.clear}
     *
     * <p>Morph Part 3 spec §6 (D5).
     */
    static void reversesAtTheBottomOfTheWorld(GameTestHelper helper) {
        // Arrange
        new Scene(helper);
        ServerPlayer player = morpher(helper);
        ServerLevel level = helper.getLevel();
        Vec3 here = helper.absoluteVec(MorphTestSupport.HANG);
        player.teleportTo(level, here.x, level.getMinY() - 3.0, here.z, Set.of(), 0.0F, 0.0F, false);
        player.setHealth(10.0F);
        GameTestSupport.drainChat(player);

        // Act
        start(helper, player, entry(helper, EntityTypes.IRON_GOLEM));

        // Assert
        helper.startSequence()
                .thenExecuteAfter(wait(0), () -> {
                    helper.assertTrue(told(player, EntityTypes.IRON_GOLEM), "the player is told there is no room");
                    assertThemself(helper, player, "after the reversal");
                })
                .thenSucceed();
    }

    /**
     * When an adventure mode player with empty hands turns into an iron golem in a room of dirt, should the change run
     * backward and break no dirt: the rider may not break the blocks, so the shell may not either.
     *
     * <p>Method under test: {@code MorphRoom.clear}
     *
     * <p>Morph Part 3 spec §6 (D6).
     */
    static void reversesForAnAdventureModeRider(GameTestHelper helper) {
        // Arrange
        Scene scene = new Scene(helper);
        ServerPlayer player = morpher(helper);
        player.setGameMode(GameType.ADVENTURE);
        scene.shaft(Blocks.DIRT, 2);
        BlockPos low = new BlockPos(0, 7, 0);
        BlockPos high = new BlockPos(2, 10, 2);

        // Act and assert
        reversal(
                helper,
                player,
                () -> helper.assertValueEqual(scene.count(low, high, Blocks.DIRT), 34, "no dirt is gone"));
    }

    /**
     * When a player who is a wolf named Rex turns into a ravager in a room of bedrock, should the change run backward
     * and build the wolf again: two ticks after the end the player still rides a wolf shell named Rex at full size with
     * no change and 8 maximum health. The reversal runs inside the old shell's tick, and the old shell is discarded in
     * it; the release has already emptied its passengers, so the level has nobody to ask to get off the new shell (as
     * {@code Morphing.restore} says).
     *
     * <p>Method under test: {@link Morphing#restore}
     *
     * <p>Morph Part 3 spec §6 (The reversal).
     */
    static void aReversalReturnsToTheOldMob(GameTestHelper helper) {
        // Arrange
        Scene scene = new Scene(helper);
        ServerPlayer player = morpher(helper);
        Mob rex = plain(helper, EntityTypes.WOLF);
        rex.setCustomName(Component.literal("Rex"));
        MorphEntry wolf = MorphEntry.of(rex);
        rex.discard();
        morphed(helper, player, wolf);
        scene.shaft(Blocks.BEDROCK, 2);
        MorphEntry ravager = entry(helper, EntityTypes.RAVAGER);

        // Act
        start(helper, player, ravager);

        // Assert
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        player.getExistingData(MorphAttachments.MORPH_STATE)
                                .filter(state -> state.kind().equals(EntityTypes.WOLF))
                                .isPresent(),
                        "waiting for the reversal to end"))
                .thenExecuteAfter(2, () -> {
                    Mob shell = Shells.shellOf(player);
                    helper.assertTrue(
                            shell != null && shell.getType().equals(EntityTypes.WOLF), "the player rides a wolf");
                    helper.assertValueEqual(shell.getCustomName().getString(), "Rex", "the wolf's name");
                    assertFullSize(helper, shell, "the restored wolf");
                    helper.assertTrue(change(player).isEmpty(), "no change is running");
                    helper.assertValueEqual(player.getMaxHealth(), 8.0F, "the wolf's health");
                })
                .thenSucceed();
    }

    /**
     * When a player with Regeneration turns into a zombie horse (undead: immune) in a room too small for it, should
     * lose the Regeneration at the start, and be themself again with the Regeneration when the change ran backward.
     *
     * <p>Method under test: {@link MorphChange#onShellTick} (the end of a reversal)
     *
     * <p>Morph spec §6.7; Morph Part 3 spec §6 (The reversal).
     */
    static void aReversalToYourselfGivesBackTheEffects(GameTestHelper helper) {
        // Arrange
        Scene scene = new Scene(helper);
        ServerPlayer player = morpher(helper);
        scene.shaft(Blocks.BEDROCK, 2);
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 6000));

        // Act
        start(helper, player, entry(helper, EntityTypes.ZOMBIE_HORSE));

        // Assert
        helper.assertFalse(player.hasEffect(MobEffects.REGENERATION), "the horse is immune: the effect is gone");
        helper.startSequence()
                .thenExecuteAfter(wait(0), () -> {
                    assertThemself(helper, player, "after the reversal");
                    helper.assertTrue(player.hasEffect(MobEffects.REGENERATION), "the Regeneration is back");
                })
                .thenSucceed();
    }

    /**
     * When a wolf with Regeneration turns into a zombie horse in a room too small for it, should be a wolf again and
     * have the Regeneration back.
     *
     * <p>Method under test: {@link Morphing#restore}
     *
     * <p>Morph Part 3 spec §6 (The reversal).
     */
    static void aReversalToTheOldMobGivesBackTheEffects(GameTestHelper helper) {
        // Arrange
        Scene scene = new Scene(helper);
        ServerPlayer player = morpher(helper);
        morphed(helper, player, entry(helper, EntityTypes.WOLF));
        scene.shaft(Blocks.BEDROCK, 2);
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 6000));

        // Act
        start(helper, player, entry(helper, EntityTypes.ZOMBIE_HORSE));

        // Assert
        helper.assertFalse(player.hasEffect(MobEffects.REGENERATION), "the horse is immune: the effect is gone");
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        player.getExistingData(MorphAttachments.MORPH_STATE)
                                .filter(state -> state.kind().equals(EntityTypes.WOLF))
                                .isPresent(),
                        "waiting for the reversal to end"))
                .thenExecuteAfter(2, () -> {
                    Mob shell = Shells.shellOf(player);
                    helper.assertTrue(shell != null && shell.getType().equals(EntityTypes.WOLF), "a wolf again");
                    helper.assertTrue(player.hasEffect(MobEffects.REGENERATION), "the Regeneration is back");
                })
                .thenSucceed();
    }

    /**
     * When a player with Regeneration turns into a zombie horse in the open and the change finishes, should not have
     * the Regeneration back: only a reversal gives effects back.
     *
     * <p>Method under test: {@link MorphChange#onShellTick}
     *
     * <p>Morph Part 3 spec §6.
     */
    static void aFinishedChangeDoesNotGiveBack(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = morpher(helper);
        Scene scene = new Scene(helper);
        scene.fill(new BlockPos(0, 7, 0), new BlockPos(2, 7, 2), Blocks.STONE);
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 6000));

        // Act
        Mob shell = start(helper, player, entry(helper, EntityTypes.ZOMBIE_HORSE));
        GameTestSupport.whenDone(helper, shell::discard);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(wait(0), () -> {
                    helper.assertTrue(change(player).isEmpty(), "the change is done");
                    helper.assertTrue(Shells.shellOf(player) != null, "the player is a horse");
                    helper.assertFalse(player.hasEffect(MobEffects.REGENERATION), "the Regeneration stays gone");
                })
                .thenSucceed();
    }

    /**
     * The room for the reversal tests of a low gap: a one-block gap in a solid 3 by 3 by 3 of bedrock around the
     * player's block, and, when {@code closed}, bedrock on a lattice a block apart in every direction for 9 blocks
     * around it, so that every box of an iron golem (it meets 3 blocks in each direction) within the search radius
     * meets a block.
     */
    private static void lowGap(Scene scene, boolean closed) {
        scene.fill(new BlockPos(0, 7, 0), new BlockPos(2, 9, 2), Blocks.BEDROCK);
        scene.set(scene.at(CELL.getX(), CELL.getY(), CELL.getZ()), Blocks.AIR);
        if (!closed) {
            return;
        }
        for (int dx = -9; dx <= 9; dx++) {
            for (int dy = -8; dy <= 10; dy++) {
                for (int dz = -9; dz <= 9; dz++) {
                    if (Math.floorMod(dx, 3) == 1 && Math.floorMod(dy, 3) == 1 && Math.floorMod(dz, 3) == 1) {
                        scene.set(scene.at(CELL.getX() + dx, CELL.getY() + dy, CELL.getZ() + dz), Blocks.BEDROCK);
                    }
                }
            }
        }
    }

    /**
     * Makes the player a bee in a low gap and writes a reversing change at tick 3 that goes back to an iron golem
     * (the state is written by hand: the golem could never have fit in this gap).
     */
    private static Mob beeBackToGolem(GameTestHelper helper, ServerPlayer player, MorphEntry golem) {
        Mob bee = morphed(helper, player, entry(helper, EntityTypes.BEE));
        bee.setNoGravity(true);
        player.setData(
                MorphAttachments.MORPH_STATE,
                new MorphState(EntityTypes.BEE, Optional.of(new MorphState.Change(3, 0.5F, true, Optional.of(golem)))));
        return bee;
    }

    /**
     * When a player who was an iron golem is a bee in a one-block gap and the change has run backward to its end,
     * should the golem be built at the nearest spot where its whole box is free of blocks, with the player in it.
     *
     * <p>Method under test: {@link Morphing#restore}
     *
     * <p>Morph Part 3 spec §6 (The reversal).
     */
    static void aReversalInALowGapFindsRoomForTheOldMob(GameTestHelper helper) {
        // Arrange
        Scene scene = new Scene(helper);
        ServerPlayer player = morpher(helper);
        MorphEntry golem = entry(helper, EntityTypes.IRON_GOLEM);
        lowGap(scene, false);

        // Act
        beeBackToGolem(helper, player, golem);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(6, () -> {
                    Mob shell = Shells.shellOf(player);
                    helper.assertTrue(
                            shell != null && shell.getType().equals(EntityTypes.IRON_GOLEM),
                            "the player rides an iron golem");
                    helper.assertTrue(helper.getLevel().noCollision(shell), "the golem's box is free of blocks");
                    helper.assertTrue(change(player).isEmpty(), "no change is running");
                    helper.assertTrue(
                            player.getExistingData(MorphAttachments.MORPH_STATE)
                                    .filter(state -> state.kind().equals(EntityTypes.IRON_GOLEM))
                                    .isPresent(),
                            "the state is the golem's");
                })
                .thenSucceed();
    }

    /**
     * When the same reversal finds no spot within 8 blocks where an iron golem's box is free, should the player become
     * themself: no shell, no state and no smoke.
     *
     * <p>Method under test: {@link Morphing#restore}
     *
     * <p>Morph Part 3 spec §6 (The reversal).
     */
    static void aReversalWithNoRoomEndsAsYourself(GameTestHelper helper) {
        // Arrange
        Scene scene = new Scene(helper);
        ServerPlayer player = morpher(helper);
        MorphEntry golem = entry(helper, EntityTypes.IRON_GOLEM);
        lowGap(scene, true);

        // Act
        beeBackToGolem(helper, player, golem);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(6, () -> assertThemself(helper, player, "after the reversal"))
                .thenSucceed();
    }

    /**
     * When the golem of the reversal cannot be built (a mod cancels its {@code EntityJoinLevelEvent}), should the
     * player become themself: no shell, no state and no smoke.
     *
     * <p>Method under test: {@link Morphing#restore}
     *
     * <p>Morph Part 3 spec §6 (The reversal).
     */
    static void aReversalThatCannotBeBuiltEndsAsYourself(GameTestHelper helper) {
        // Arrange
        Scene scene = new Scene(helper);
        ServerPlayer player = morpher(helper);
        MorphEntry golem = entry(helper, EntityTypes.IRON_GOLEM);
        lowGap(scene, false);
        beeBackToGolem(helper, player, golem);
        Vec3 here = helper.absoluteVec(MorphTestSupport.HANG);
        Consumer<EntityJoinLevelEvent> refuse = event -> {
            if (event.getEntity().getType().equals(EntityTypes.IRON_GOLEM)
                    && event.getEntity().position().distanceTo(here) < NEAR) {
                event.setCanceled(true);
            }
        };

        // Act
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, EntityJoinLevelEvent.class, refuse);
        GameTestSupport.whenDone(helper, () -> NeoForge.EVENT_BUS.unregister(refuse));

        // Assert
        helper.startSequence()
                .thenExecuteAfter(6, () -> assertThemself(helper, player, "after the reversal"))
                .thenSucceed();
    }

    /**
     * When a player becomes an ender dragon (a shell that ignores scale) with a block of obsidian four blocks above,
     * should the obsidian break on the first steps (D6: a dragon breaks what a player could break) and the change end.
     *
     * <p>Method under test: {@code MorphRoom.clear}
     *
     * <p>Morph Part 3 spec §6 (D6).
     */
    static void theDragonIsFullSizeAtOnce(GameTestHelper helper) {
        // Arrange
        Scene scene = new Scene(helper);
        ServerPlayer player = morpher(helper);
        BlockPos obsidian = scene.at(CELL.getX(), CELL.getY() + 4, CELL.getZ());
        scene.set(obsidian, Blocks.OBSIDIAN);

        // Act
        Mob dragon =
                start(helper, player, new MorphEntry(EntityTypes.ENDER_DRAGON, new net.minecraft.nbt.CompoundTag()));

        // Assert
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    assertFullSize(helper, dragon, "from the start");
                    helper.assertTrue(helper.getLevel().getBlockState(obsidian).isAir(), "the obsidian broke");
                })
                .thenExecuteAfter(wait(0) - 3, () -> {
                    helper.assertTrue(change(player).isEmpty(), "the change ended");
                    helper.assertTrue(dragon.equals(Shells.shellOf(player)), "the player is still the dragon");
                })
                .thenSucceed();
    }

    /**
     * When a player and the shell are saved and loaded 20 ticks into a change, should both come back with the same tick
     * and the same height: the change resumes where it was.
     *
     * <p>Method under test: {@link MorphState#CODEC} and {@link Shells#setScale}, through a save
     *
     * <p>Morph Part 3 spec §4, §6.
     */
    static void aChangeSurvivesASave(GameTestHelper helper) {
        // Arrange
        new Scene(helper);
        ServerPlayer player = morpher(helper);
        Mob shell = start(helper, player, entry(helper, EntityTypes.IRON_GOLEM));

        helper.startSequence()
                .thenExecuteAfter(20, () -> {
                    MorphState state =
                            player.getExistingData(MorphAttachments.MORPH_STATE).orElseThrow();
                    helper.assertTrue(state.change().isPresent(), "setup: the change is running");
                    TagValueOutput output = TagValueOutput.createWithContext(
                            ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
                    player.saveWithoutId(output);
                    ServerPlayer loaded = MockPlayers.inLevel(helper, GameType.SURVIVAL);
                    GameTestSupport.whenDone(helper, loaded::discard);

                    // Act
                    loaded.load(TagValueInput.create(
                            ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), output.buildResult()));
                    Mob copy = (Mob) GameTestSupport.reloaded(helper.getLevel(), shell);
                    copy.refreshDimensions();

                    // Assert
                    MorphState back =
                            loaded.getExistingData(MorphAttachments.MORPH_STATE).orElseThrow();
                    helper.assertValueEqual(
                            back.change().map(MorphState.Change::ticks),
                            state.change().map(MorphState.Change::ticks),
                            "the tick");
                    helper.assertTrue(back.equals(state), "the whole state");
                    helper.assertTrue(
                            Math.abs(copy.getBbHeight() - shell.getBbHeight()) < SIZE_EPSILON,
                            "the shell's height, " + copy.getBbHeight() + " and " + shell.getBbHeight());
                })
                .thenSucceed();
    }

    /**
     * When a player logs out 20 ticks into a change (the player and the shell it rides are saved, and both are gone
     * from the level) and logs in again (the saved player is loaded, the saved shell joins the level, and the player
     * mounts it), should the change run on from the saved tick: the player is still in a shell of the same kind, the
     * shell has not jumped to full size, the tick count goes on from 20, and the change ends at full size as an
     * uninterrupted one does.
     *
     * <p>Method under test: {@link MorphChange#onShellTick}, through {@link MorphState#CODEC} and a login
     *
     * <p>Morph Part 3 spec §6 (a login during a change), D2.
     */
    static void aLogoutInTheMiddleOfAChangeResumesIt(GameTestHelper helper) {
        // Arrange
        new Scene(helper);
        ServerPlayer player = morpher(helper);
        Mob shell = start(helper, player, entry(helper, EntityTypes.IRON_GOLEM));
        Mob[] back = new Mob[1];
        ServerPlayer[] loaded = new ServerPlayer[1];
        int[] savedTicks = new int[1];

        helper.startSequence()
                .thenExecuteAfter(20, () -> {
                    savedTicks[0] = change(player).orElseThrow().ticks();
                    helper.assertTrue(
                            shell.getBbHeight() < shell.getType().getHeight() - SIZE_EPSILON,
                            "setup: the shell is still small");
                    TagValueOutput output = TagValueOutput.createWithContext(
                            ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
                    player.saveWithoutId(output);
                    back[0] = (Mob) GameTestSupport.reloaded(helper.getLevel(), shell);

                    // Act: the logout, then the login
                    NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(player));
                    player.discard();
                    shell.discard();
                    loaded[0] = MockPlayers.inLevel(helper, GameType.SURVIVAL);
                    GameTestSupport.whenDone(helper, loaded[0]::discard);
                    loaded[0].load(TagValueInput.create(
                            ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), output.buildResult()));
                    GameTestSupport.whenDone(helper, back[0]::discard);
                    helper.getLevel().addFreshEntity(back[0]);
                    helper.assertTrue(
                            loaded[0].startRiding(back[0], true, false), "setup: the player mounts the shell");
                })
                .thenExecuteAfter(3, () -> {
                    // Assert: the change runs on
                    helper.assertTrue(back[0].equals(Shells.shellOf(loaded[0])), "the player is in the saved shell");
                    helper.assertTrue(change(loaded[0]).isPresent(), "the change is still running");
                    helper.assertTrue(
                            change(loaded[0]).orElseThrow().ticks() > savedTicks[0],
                            "the change went on from " + savedTicks[0] + ", at " + change(loaded[0]));
                    helper.assertTrue(
                            back[0].getBbHeight() < back[0].getType().getHeight() - SIZE_EPSILON,
                            "the shell is not at full size yet, height " + back[0].getBbHeight());
                })
                .thenExecuteAfter(wait(0), () -> {
                    helper.assertTrue(change(loaded[0]).isEmpty(), "the change ended");
                    helper.assertTrue(back[0].equals(Shells.shellOf(loaded[0])), "the player is still the iron golem");
                    assertFullSize(helper, back[0], "after the resumed change");
                })
                .thenSucceed();
    }

    /**
     * When a player is killed 20 ticks into a change, should it end as {@code Morphing.onDeath} ends any morph: the
     * state is gone, the shell is gone and the player is dead.
     *
     * <p>Method under test: {@link Morphing#onDeath}
     *
     * <p>Morph Part 3 spec §7 (Death).
     */
    static void aDeathDuringTheChange(GameTestHelper helper) {
        // Arrange
        new Scene(helper);
        ServerPlayer player = morpher(helper);
        Mob shell = start(helper, player, entry(helper, EntityTypes.IRON_GOLEM));

        helper.startSequence()
                .thenExecuteAfter(20, () -> {
                    helper.assertTrue(change(player).isPresent(), "setup: the change is running");

                    // Act
                    ServerPlayer respawned = MorphTestSupport.killAndRespawn(helper, player);

                    // Assert
                    helper.assertTrue(player.isDeadOrDying(), "the player is dead");
                    helper.assertTrue(
                            player.getExistingData(MorphAttachments.MORPH_STATE).isEmpty(), "the state is gone");
                    helper.assertTrue(shell.isRemoved(), "the shell is gone");
                    helper.assertTrue(Shells.shellOf(player) == null, "the player is in no shell");
                    helper.assertFalse(MorphBody.isWorn(player), "the borrowed health is gone");
                    helper.assertTrue(
                            respawned
                                    .getExistingData(MorphAttachments.MORPH_STATE)
                                    .isEmpty(),
                            "the new player is not morphed");
                    helper.assertTrue(respawned.hasEffect(ModEffects.MORPHATION), "Morphation is back");
                })
                .thenSucceed();
    }

    /**
     * When Morphation is removed five ticks into a change in a room of dirt, should the player be out of the shell with
     * no state, the change take no later step (no "no room" message, no dirt broken) even after the time the golem
     * would have reached the walls.
     *
     * <p>Method under test: {@link MorphChange#onShellTick}, after {@code Morphing.onShellTick}
     *
     * <p>Morph Part 3 spec §6, §7.
     */
    static void losingMorphationMidChangeStopsIt(GameTestHelper helper) {
        // Arrange
        Scene scene = new Scene(helper);
        ServerPlayer player = morpher(helper);
        scene.shaft(Blocks.DIRT, 2);
        BlockPos low = new BlockPos(0, 7, 0);
        BlockPos high = new BlockPos(2, 10, 2);
        Mob shell = start(helper, player, entry(helper, EntityTypes.IRON_GOLEM));

        helper.startSequence()
                .thenExecuteAfter(5, () -> {
                    helper.assertTrue(change(player).isPresent(), "setup: the change is running");
                    GameTestSupport.drainChat(player);

                    // Act
                    player.removeEffect(ModEffects.MORPHATION);
                })
                // Assert
                .thenExecuteAfter(wait(0), () -> {
                    helper.assertTrue(Shells.shellOf(player) == null, "the player is out of the shell");
                    helper.assertTrue(shell.isRemoved(), "the shell is gone");
                    helper.assertTrue(
                            player.getExistingData(MorphAttachments.MORPH_STATE).isEmpty(), "the state is gone");
                    helper.assertFalse(told(player, EntityTypes.IRON_GOLEM), "no 'no room' message");
                    helper.assertValueEqual(scene.count(low, high, Blocks.DIRT), 34, "no dirt is broken");
                })
                .thenSucceed();
    }

    /**
     * When a player dies while the change runs backward (no room), should the player stay dead at 0 health with the
     * state and the shell gone, and not be revived by the end of the reversal.
     *
     * <p>Method under test: {@link Morphing#onDeath}, with {@link MorphChange#onShellTick}
     *
     * <p>Morph Part 3 spec §6, §7 (Death).
     */
    static void aDeathDuringAReversal(GameTestHelper helper) {
        // Arrange
        Scene scene = new Scene(helper);
        ServerPlayer player = morpher(helper);
        scene.shaft(Blocks.BEDROCK, 2);
        Mob shell = start(helper, player, entry(helper, EntityTypes.IRON_GOLEM));

        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        change(player).filter(MorphState.Change::reversing).isPresent(),
                        "waiting for the reversal to start"))
                .thenExecute(() -> {
                    // Act
                    ServerPlayer respawned = MorphTestSupport.killAndRespawn(helper, player);

                    // Assert
                    helper.assertTrue(player.isDeadOrDying(), "the player is dead");
                    helper.assertValueEqual(player.getHealth(), 0.0F, "health stays 0");
                    helper.assertTrue(
                            player.getExistingData(MorphAttachments.MORPH_STATE).isEmpty(), "the state is gone");
                    helper.assertTrue(shell.isRemoved(), "the shell is gone");
                    helper.assertTrue(
                            respawned
                                    .getExistingData(MorphAttachments.MORPH_STATE)
                                    .isEmpty(),
                            "the new player is not morphed");
                })
                .thenExecuteAfter(wait(0), () -> {
                    helper.assertTrue(player.isDeadOrDying(), "still dead after the reversal would have ended");
                    helper.assertValueEqual(player.getHealth(), 0.0F, "health is still 0");
                    helper.assertTrue(Shells.shellOf(player) == null, "no shell came back");
                    helper.assertTrue(
                            player.getExistingData(MorphAttachments.MORPH_STATE).isEmpty(), "no state came back");
                })
                .thenSucceed();
    }

    /** Asserts the player is themself again after a change back by hand (which leaves smoke): no state, no shell. */
    private static void assertOutOfTheShell(GameTestHelper helper, ServerPlayer player) {
        helper.assertTrue(player.getExistingData(MorphAttachments.MORPH_STATE).isEmpty(), "no morph state");
        helper.assertTrue(Shells.shellOf(player) == null, "in no shell");
        helper.assertFalse(MorphBody.isWorn(player), "no borrowed health");
    }

    /** Whether the player's Regeneration carries a weaker Regeneration under it, as the save of the effect shows. */
    private static boolean hidesAnEffect(ServerPlayer player) {
        MobEffectInstance regeneration = player.getEffect(MobEffects.REGENERATION);
        Tag saved = MobEffectInstance.CODEC
                .encodeStart(NbtOps.INSTANCE, regeneration)
                .getOrThrow();
        return saved instanceof CompoundTag tag && tag.get("hidden_effect") != null;
    }

    /**
     * When a player with Regeneration I for 90 seconds under Regeneration II for 5 seconds turns into a zombie horse
     * (undead: immune) in a room too small for it, should have both effects back after the reversal: the stronger one
     * with the weaker one still hidden under it.
     *
     * <p>Method under test: {@link Morphing#end}, through {@link MorphChange#onShellTick}
     *
     * <p>Morph spec §6.7; Morph Part 3 spec §6 (The reversal).
     */
    static void aReversalKeepsAWeakerEffectHiddenUnderAStrongerOne(GameTestHelper helper) {
        // Arrange
        Scene scene = new Scene(helper);
        ServerPlayer player = morpher(helper);
        scene.shaft(Blocks.BEDROCK, 2);
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 1800, 0));
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
        helper.assertTrue(hidesAnEffect(player), "setup: the weaker effect is hidden under the stronger");

        // Act
        start(helper, player, entry(helper, EntityTypes.ZOMBIE_HORSE));

        // Assert
        helper.assertFalse(player.hasEffect(MobEffects.REGENERATION), "the horse is immune: the effects are gone");
        helper.startSequence()
                .thenExecuteAfter(wait(0), () -> {
                    assertThemself(helper, player, "after the reversal");
                    helper.assertTrue(player.hasEffect(MobEffects.REGENERATION), "the Regeneration is back");
                    helper.assertValueEqual(
                            player.getEffect(MobEffects.REGENERATION).getAmplifier(), 1, "the stronger one shows");
                    helper.assertTrue(hidesAnEffect(player), "the weaker one is still under it");
                })
                .thenSucceed();
    }

    /**
     * When a player drinks milk while turning into a zombie horse (which took the Regeneration away), should not have
     * the Regeneration back when the change runs backward: milk cured it. Morphation stays.
     *
     * <p>Method under test: {@code Cures.removeAllCurable}, through the milk consume effect
     *
     * <p>Morph spec §6.7; Morph Part 3 spec §6 (The reversal).
     */
    static void milkCuresTheRemovedEffects(GameTestHelper helper) {
        // Arrange
        Scene scene = new Scene(helper);
        ServerPlayer player = morpher(helper);
        scene.shaft(Blocks.BEDROCK, 2);
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 6000));
        start(helper, player, entry(helper, EntityTypes.ZOMBIE_HORSE));
        helper.assertFalse(player.hasEffect(MobEffects.REGENERATION), "setup: the horse took the effect");

        // Act
        ClearAllStatusEffectsConsumeEffect.INSTANCE.apply(helper.getLevel(), new ItemStack(Items.MILK_BUCKET), player);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(wait(0), () -> {
                    assertThemself(helper, player, "after the reversal");
                    helper.assertFalse(player.hasEffect(MobEffects.REGENERATION), "the cured effect stays cured");
                    helper.assertTrue(player.hasEffect(ModEffects.MORPHATION), "Morphation is spared");
                })
                .thenSucceed();
    }

    /**
     * When a player changes back by hand while the change runs backward (no room), should be themself with the
     * Regeneration the change took away.
     *
     * <p>Method under test: {@link Morphing#end}
     *
     * <p>Morph spec §6.7; Morph Part 3 spec §6 (The reversal).
     */
    static void changingBackDuringAReversalGivesBackTheEffects(GameTestHelper helper) {
        // Arrange
        Scene scene = new Scene(helper);
        ServerPlayer player = morpher(helper);
        scene.shaft(Blocks.BEDROCK, 2);
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 6000));
        start(helper, player, entry(helper, EntityTypes.ZOMBIE_HORSE));

        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        change(player).filter(MorphState.Change::reversing).isPresent(),
                        "waiting for the reversal to start"))
                .thenExecute(() -> {
                    helper.assertFalse(player.hasEffect(MobEffects.REGENERATION), "setup: the effect is away");

                    // Act
                    Morphing.changeBack(player);

                    // Assert
                    assertOutOfTheShell(helper, player);
                    helper.assertTrue(player.hasEffect(MobEffects.REGENERATION), "the Regeneration is back");
                })
                .thenSucceed();
    }

    /**
     * When a player changes back five ticks into a change that took the Regeneration away, should be themself with the
     * Regeneration.
     *
     * <p>Method under test: {@link Morphing#end}
     *
     * <p>Morph spec §6.7; Morph Part 3 spec §6.
     */
    static void changingBackDuringAChangeGivesBackTheEffects(GameTestHelper helper) {
        // Arrange
        new Scene(helper);
        ServerPlayer player = morpher(helper);
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 6000));
        start(helper, player, entry(helper, EntityTypes.ZOMBIE_HORSE));

        helper.startSequence()
                .thenExecuteAfter(5, () -> {
                    helper.assertTrue(change(player).isPresent(), "setup: the change is running");
                    helper.assertFalse(player.hasEffect(MobEffects.REGENERATION), "setup: the effect is away");

                    // Act
                    Morphing.changeBack(player);

                    // Assert
                    assertOutOfTheShell(helper, player);
                    helper.assertTrue(player.hasEffect(MobEffects.REGENERATION), "the Regeneration is back");
                })
                .thenSucceed();
    }

    /**
     * When the wolf of a reversal cannot be built (a mod cancels its {@code EntityJoinLevelEvent}) after the wolf
     * turned into a zombie horse and took a Regeneration away, should the player be themself with the Regeneration.
     *
     * <p>Method under test: {@link Morphing#restore}
     *
     * <p>Morph Part 3 spec §6 (The reversal).
     */
    static void aReversalThatCannotBeBuiltGivesBackTheEffects(GameTestHelper helper) {
        // Arrange
        Scene scene = new Scene(helper);
        ServerPlayer player = morpher(helper);
        morphed(helper, player, entry(helper, EntityTypes.WOLF));
        scene.shaft(Blocks.BEDROCK, 2);
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 6000));
        Vec3 here = helper.absoluteVec(MorphTestSupport.HANG);
        Consumer<EntityJoinLevelEvent> refuse = event -> {
            if (event.getEntity().getType().equals(EntityTypes.WOLF)
                    && event.getEntity().position().distanceTo(here) < NEAR) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, EntityJoinLevelEvent.class, refuse);
        GameTestSupport.whenDone(helper, () -> NeoForge.EVENT_BUS.unregister(refuse));

        // Act
        start(helper, player, entry(helper, EntityTypes.ZOMBIE_HORSE));

        // Assert
        helper.assertFalse(player.hasEffect(MobEffects.REGENERATION), "the horse is immune: the effect is gone");
        helper.startSequence()
                .thenExecuteAfter(wait(0), () -> {
                    assertThemself(helper, player, "after the reversal");
                    helper.assertTrue(player.hasEffect(MobEffects.REGENERATION), "the Regeneration is back");
                })
                .thenSucceed();
    }

    /**
     * When a player is killed five ticks into a change that took the Regeneration away, should the dead player not
     * have the Regeneration given back.
     *
     * <p>Method under test: {@link Morphing#onDeath}
     *
     * <p>Morph Part 3 spec §7 (Death).
     */
    static void aDeathDuringAChangeGivesNothingBack(GameTestHelper helper) {
        // Arrange
        new Scene(helper);
        ServerPlayer player = morpher(helper);
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 6000));
        start(helper, player, entry(helper, EntityTypes.ZOMBIE_HORSE));

        helper.startSequence()
                .thenExecuteAfter(5, () -> {
                    // Act
                    MorphTestSupport.killAndRespawn(helper, player);

                    // Assert
                    helper.assertTrue(player.isDeadOrDying(), "the player is dead");
                    helper.assertFalse(player.hasEffect(MobEffects.REGENERATION), "nothing is given back to the dead");
                })
                .thenSucceed();
    }
}
