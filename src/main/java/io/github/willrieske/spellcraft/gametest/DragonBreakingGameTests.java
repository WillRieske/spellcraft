package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.morph.DragonBreaking;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.PositionAndRotation;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ServerboundMoveVehiclePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.DecoratedPotBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDestroyBlockEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;

/** What a dragon shell breaks and what it leaves (Morph Movement spec §4, §12). */
final class DragonBreakingGameTests {
    /** The batch of the test that turns mob griefing off: a game rule is global. */
    private static final String NO_GRIEFING = "dragon_no_griefing";

    /** The batch of the test that shrinks the world border: the border is global to the level. */
    private static final String WORLD_BORDER = "dragon_world_border";

    /** How long a position that a listener refused is not asked about again, in ticks (Morph Movement spec §12.3). */
    private static final int REFUSED_TICKS = 20;

    /** The nearest whole block south of the dragon's box (8 wide on each side of x and z 1.5). */
    private static final int AHEAD = 10;

    private static final int FEET = (int) MorphTestSupport.HANG.y;

    private static final Input FORWARD = new Input(true, false, false, false, false, false, false);
    private static final Input BACK = new Input(false, true, false, false, false, false, false);
    private static final Input FORWARD_LEFT = new Input(true, false, true, false, false, false, false);
    private static final Input JUMP = new Input(false, false, false, false, true, false, false);

    private DragonBreakingGameTests() {}

    /** Registers every breaking test; {@code SpellcraftGameTests} calls it once. */
    static void registerAll() {
        add(SHARED, "flies_through_a_wall", DragonBreakingGameTests::fliesThroughAWall);
        add(SHARED, "stops_at_obsidian", DragonBreakingGameTests::stopsAtObsidian);
        add(
                SHARED,
                "the_server_accepts_a_real_riders_moves_through_a_wall",
                DragonBreakingGameTests::theServerAcceptsARealRidersMovesThroughAWall);
        add(SHARED, "breaks_nothing_without_a_key", DragonBreakingGameTests::breaksNothingWithoutAKey);
        add(SHARED, "breaks_nothing_in_adventure_mode", DragonBreakingGameTests::breaksNothingInAdventureMode);
        add(SHARED, "breaks_nothing_during_a_change", DragonBreakingGameTests::breaksNothingDuringAChange);
        add(SHARED, "leaves_a_liquid", DragonBreakingGameTests::leavesALiquid);
        add(SHARED, "leaves_what_is_below_its_feet", DragonBreakingGameTests::leavesWhatIsBelowItsFeet);
        add(SHARED, "breaks_the_ceiling_when_it_rises", DragonBreakingGameTests::breaksTheCeilingWhenItRises);
        add(SHARED, "breaks_the_edge_on_a_climb", h -> breaksTheEdge(h, FORWARD, -30.0F, 1));
        add(SHARED, "breaks_the_edge_on_a_climb_backward", h -> breaksTheEdge(h, BACK, 30.0F, -1));
        add(SHARED, "drops_nothing", DragonBreakingGameTests::dropsNothing);
        add(SHARED, "leaves_what_a_listener_vetoes", DragonBreakingGameTests::leavesWhatAListenerVetoes);
        add(SHARED, "breaks_the_outer_corner_of_a_diagonal", DragonBreakingGameTests::breaksTheOuterCornerOfADiagonal);
        add(SHARED, "flies_out_of_an_immune_block", DragonBreakingGameTests::fliesOutOfAnImmuneBlock);
        add(NO_GRIEFING, "breaks_nothing_with_griefing_off", DragonBreakingGameTests::breaksNothingWithGriefingOff);
        add(SHARED, "spills_a_chest_once", DragonBreakingGameTests::spillsAChestOnce);
        add(SHARED, "spills_a_shulker_box_and_drops_no_box", DragonBreakingGameTests::spillsAShulkerBoxAndDropsNoBox);
        add(
                SHARED,
                "spills_a_barrel_once",
                h -> spillsOnce(h, DragonBreakingGameTests::barrel, Items.DIAMOND, Items.BARREL, 5));
        add(
                SHARED,
                "spills_a_hopper_once",
                h -> spillsOnce(h, DragonBreakingGameTests::hopper, Items.DIAMOND, Items.HOPPER, 5));
        add(
                SHARED,
                "spills_a_double_chest_once",
                h -> spillsOnce(h, DragonBreakingGameTests::doubleChest, Items.DIAMOND, Items.CHEST, 8));
        add(
                SHARED,
                "spills_a_decorated_pot_once",
                h -> spillsOnce(h, DragonBreakingGameTests::decoratedPot, Items.DIAMOND, Items.DECORATED_POT, 5));
        add(
                SHARED,
                "spills_a_jukebox_once",
                h -> spillsOnce(h, DragonBreakingGameTests::jukebox, Items.MUSIC_DISC_13, Items.JUKEBOX, 1));
        add(SHARED, "a_glance_up_breaks_only_what_touches", DragonBreakingGameTests::aGlanceUpBreaksOnlyWhatTouches);
        add(SHARED, "a_look_after_a_rise_reaches_four_up", DragonBreakingGameTests::aLookAfterARiseReachesFourUp);
        add(SHARED, "a_slow_rise_still_reaches_a_quarter_up", h -> aLookAfterARiseOf(h, 0.1, false));
        add(SHARED, "a_fast_rise_reaches_four_up", h -> aLookAfterARiseOf(h, 0.5, true));
        add(
                SHARED,
                "a_dragon_that_looks_up_a_little_climbs_through_a_thick_ceiling",
                DragonBreakingGameTests::aDragonThatLooksUpALittleClimbsThroughAThickCeiling);
        add(
                SHARED,
                "a_dragon_that_looks_up_climbs_through_a_thick_ceiling",
                DragonBreakingGameTests::aDragonThatLooksUpClimbsThroughAThickCeiling);
        add(SHARED, "leaves_what_a_break_listener_refuses", DragonBreakingGameTests::leavesWhatABreakListenerRefuses);
        add(SHARED, "asks_a_destroy_listener_once_in_twenty_ticks", h -> asksAListenerOnceInTwentyTicks(h, false));
        add(SHARED, "asks_a_break_listener_once_in_twenty_ticks", h -> asksAListenerOnceInTwentyTicks(h, true));
        add(SHARED, "a_hanging_block_can_drop_as_an_item", DragonBreakingGameTests::aHangingBlockCanDropAsAnItem);
        add(
                WORLD_BORDER,
                "breaks_nothing_outside_the_world_border",
                DragonBreakingGameTests::breaksNothingOutsideTheWorldBorder);
        add(SHARED, "breaks_nothing_in_an_unloaded_chunk", DragonBreakingGameTests::breaksNothingInAnUnloadedChunk);
        add(SHARED, "breaks_nothing_while_dying", DragonBreakingGameTests::breaksNothingWhileDying);
        add(SHARED, "breaks_nothing_for_a_dragon_that_is_no_shell", DragonBreakingGameTests::breaksNothingForANonShell);
    }

    private static void add(String environment, String name, Consumer<GameTestHelper> body) {
        FangGameTests.addPadded(environment, "dragon_breaking_" + name, body);
    }

    /** One block, at a place relative to the test's structure. */
    private static BlockPos put(GameTestHelper helper, int x, int y, int z, Block block) {
        BlockPos pos = new BlockPos(x, y, z);
        helper.setBlock(pos, block);
        return pos;
    }

    private static EnderDragon dragon(GameTestHelper helper) {
        return MorphTestSupport.shell(helper, EntityTypes.ENDER_DRAGON);
    }

    /** A real (client authoritative) rider: the server moves nothing, so only the breaking is seen. */
    private static ServerPlayer rider(GameTestHelper helper, EnderDragon dragon, Input input, float pitch) {
        ServerPlayer rider = MorphTestSupport.rider(helper, dragon);
        rider.setYRot(0.0F);
        rider.setXRot(pitch);
        rider.setLastClientInput(input);
        return rider;
    }

    /**
     * When a dragon shell flies south at a stone wall three blocks thick, should be at least one block into the wall's
     * place, with the blocks in its way gone.
     *
     * <p>Method under test: {@link DragonBreaking#breakAhead}, with the collision of {@code DragonFlight}
     *
     * <p>Morph Movement spec §4.2, §12.4.
     */
    static void fliesThroughAWall(GameTestHelper helper) {
        // Arrange
        for (int x = -2; x <= 5; x++) {
            for (int y = FEET; y <= FEET + 3; y++) {
                for (int z = AHEAD; z <= AHEAD + 2; z++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
                }
            }
        }
        double wall = helper.absoluteVec(new Vec3(0.0, 0.0, AHEAD)).z;
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = MorphTestSupport.simRider(helper, dragon);
        rider.setYRot(0.0F);
        rider.setLastClientInput(FORWARD);

        // Act: until the box is a block into the wall's place, then the keys are let go
        boolean[] go = {true};
        BoundVexTestSupport.everyTick(helper, () -> rider.zza = go[0] ? 1.0F : 0.0F);

        // Assert
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        dragon.getBoundingBox().maxZ > wall + 1.0,
                        "the dragon is in the wall's place, got " + (dragon.getBoundingBox().maxZ - wall)))
                .thenExecute(() -> {
                    go[0] = false;
                    rider.setLastClientInput(Input.EMPTY);
                    helper.assertBlockPresent(Blocks.AIR, new BlockPos(1, FEET + 1, AHEAD));
                    helper.assertBlockPresent(Blocks.AIR, new BlockPos(1, FEET + 1, AHEAD + 2));
                })
                .thenSucceed();
    }

    /**
     * Confirms the teleport that placing a mock player queued, as a client does with an accept-teleportation packet: the
     * server ignores a vehicle's move while a teleport of the player is unconfirmed. The last position packet in the
     * outbound buffer holds the id of the pending one; a packet with another id does nothing.
     */
    private static void confirmTeleport(ServerPlayer rider) {
        List<Object> sent = GameTestSupport.drainOutbound(rider);
        for (int i = sent.size() - 1; i >= 0; i--) {
            if (sent.get(i) instanceof ClientboundPlayerPositionPacket position) {
                Vec3 at = rider.position();
                rider.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(
                        position.id(), at.x, at.y, at.z, rider.getYRot(), rider.getXRot()));
                return;
            }
        }
    }

    /**
     * When a real rider's client sends a vehicle-move packet each tick that moves the dragon 0.7 blocks south, at a stone
     * wall three blocks thick, should the server accept all nine moves (the dragon is where each packet said), and the
     * dragon end at least 5 blocks south of its start, with the middle of the wall gone. This is the proof of Morph
     * Movement spec §12.4: the server's check of a vehicle's move refuses a move into a block that was not there before,
     * so the blocks must go before the dragon arrives. How it feels is for the playtest.
     *
     * <p>Method under test: {@link DragonBreaking#breakAhead}, with {@code ServerGamePacketListenerImpl.handleMoveVehicle}
     *
     * <p>Morph Movement spec §12.4.
     */
    static void theServerAcceptsARealRidersMovesThroughAWall(GameTestHelper helper) {
        // Arrange: handleMoveVehicle reads a mock player's packet only when (1) the client is loaded (MockPlayers does
        // that), (2) no teleport of the player is unconfirmed (confirmTeleport), and (3) the connection has ticked,
        // which
        // makes it remember the vehicle and where it stood (no network tick does that for a mock: the test plays it).
        for (int x = -2; x <= 5; x++) {
            for (int y = FEET; y <= FEET + 3; y++) {
                for (int z = AHEAD; z <= AHEAD + 2; z++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
                }
            }
        }
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = rider(helper, dragon, FORWARD, 0.0F);
        confirmTeleport(rider);
        Vec3[] start = new Vec3[1];

        // Act: each tick the test plays the client
        // Assert: the dragon is where the packet said
        helper.startSequence()
                .thenExecuteAfter(3, () -> start[0] = dragon.position())
                .thenExecuteFor(9, () -> {
                    rider.connection.tick();
                    Vec3 target = dragon.position().add(0.0, 0.0, 0.7);
                    rider.connection.handleMoveVehicle(new ServerboundMoveVehiclePacket(
                            PositionAndRotation.of(target, dragon.getYRot(), dragon.getXRot()), false));
                    helper.assertTrue(
                            dragon.position().distanceTo(target) < 0.01,
                            "the server accepted the move to " + target + ", the dragon is at " + dragon.position());
                })
                .thenExecute(() -> {
                    helper.assertTrue(
                            dragon.getZ() >= start[0].z + 5.0, "it is at least 5 blocks south, got " + dragon.getZ());
                    helper.assertBlockPresent(Blocks.AIR, new BlockPos(1, FEET + 1, AHEAD + 1));
                    helper.assertBlockPresent(Blocks.AIR, new BlockPos(1, FEET + 2, AHEAD + 2));
                })
                .thenSucceed();
    }

    /**
     * When a dragon shell flies at a wall of obsidian, should stop in front of it and leave it.
     *
     * <p>Method under test: {@link DragonBreaking#breakAhead}
     *
     * <p>Morph Movement spec §4.4, §4.5.
     */
    static void stopsAtObsidian(GameTestHelper helper) {
        // Arrange
        BlockPos block = put(helper, 1, FEET + 4, AHEAD + 1, Blocks.OBSIDIAN);
        double wall = helper.absoluteVec(new Vec3(0.0, 0.0, AHEAD + 1)).z;
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = MorphTestSupport.simRider(helper, dragon);
        rider.setYRot(0.0F);
        rider.setLastClientInput(FORWARD);

        // Act
        BoundVexTestSupport.everyTick(helper, () -> rider.zza = 1.0F);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(20, () -> {
                    helper.assertBlockPresent(Blocks.OBSIDIAN, block);
                    double front = dragon.getBoundingBox().maxZ;
                    helper.assertTrue(front <= wall + 0.01, "the dragon is in front of it, got " + (front - wall));
                    helper.assertTrue(front > wall - 0.5, "and flew up to it, got " + (front - wall));
                })
                .thenSucceed();
    }

    /**
     * When the rider holds no key, should the dragon leave the stone inside its box and the stone in its reach.
     *
     * <p>Method under test: {@link DragonBreaking#breakAhead}
     *
     * <p>Morph Movement spec §4.2.
     */
    static void breaksNothingWithoutAKey(GameTestHelper helper) {
        // Arrange
        BlockPos inside = put(helper, 1, FEET + 1, 1, Blocks.STONE);
        BlockPos block = put(helper, 1, FEET + 1, AHEAD, Blocks.STONE);
        rider(helper, dragon(helper), Input.EMPTY, 0.0F);

        // Act: no key is held

        // Assert
        helper.startSequence()
                .thenExecuteAfter(5, () -> {
                    helper.assertBlockPresent(Blocks.STONE, inside);
                    helper.assertBlockPresent(Blocks.STONE, block);
                })
                .thenSucceed();
    }

    /**
     * When the rider is in adventure mode and holds forward, should the dragon break nothing.
     *
     * <p>Method under test: {@link DragonBreaking#breakAhead}
     *
     * <p>Morph Movement spec §4.4.
     */
    static void breaksNothingInAdventureMode(GameTestHelper helper) {
        // Arrange
        BlockPos block = put(helper, 1, FEET + 1, AHEAD, Blocks.STONE);
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = rider(helper, dragon, FORWARD, 0.0F);
        rider.setGameMode(GameType.ADVENTURE);

        // Act
        DragonBreaking.breakAhead(helper.getLevel(), dragon, rider);

        // Assert
        helper.assertBlockPresent(Blocks.STONE, block);
        helper.succeed();
    }

    /**
     * When the rider's change runs and it holds forward, should the dragon break nothing.
     *
     * <p>Method under test: {@link DragonBreaking#breakAhead}
     *
     * <p>Morph Movement spec §4.6.
     */
    static void breaksNothingDuringAChange(GameTestHelper helper) {
        // Arrange
        BlockPos block = put(helper, 1, FEET + 1, AHEAD, Blocks.STONE);
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = rider(helper, dragon, FORWARD, 0.0F);
        MorphTestSupport.adoptChanging(rider, dragon);

        // Act
        DragonBreaking.breakAhead(helper.getLevel(), dragon, rider);

        // Assert
        helper.assertBlockPresent(Blocks.STONE, block);
        helper.succeed();
    }

    /**
     * When a block of water lies in the dragon's reach, should the dragon leave it: the dragon has no collision with a
     * fluid.
     *
     * <p>Method under test: {@link DragonBreaking#breakAhead}
     *
     * <p>Morph Movement spec §12.3.
     */
    static void leavesALiquid(GameTestHelper helper) {
        // Arrange
        BlockPos water = put(helper, 1, FEET + 1, AHEAD, Blocks.WATER);
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = rider(helper, dragon, FORWARD, 0.0F);

        // Act
        DragonBreaking.breakAhead(helper.getLevel(), dragon, rider);

        // Assert
        helper.assertBlockPresent(Blocks.WATER, water);
        helper.succeed();
    }

    /**
     * When a dragon whose feet are at the top of a slab holds forward, should leave the slab it stands on and the slab
     * ahead, and break the full block beside the slab ahead, which is higher than its feet.
     *
     * <p>Method under test: {@link DragonBreaking#breakAhead}
     *
     * <p>Morph Movement spec §4.3, §12.2.
     */
    static void leavesWhatIsBelowItsFeet(GameTestHelper helper) {
        // Arrange
        BlockPos under = new BlockPos(1, FEET, 1);
        BlockPos ahead = new BlockPos(1, FEET, AHEAD);
        for (BlockPos pos : new BlockPos[] {under, ahead}) {
            helper.setBlock(pos, Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
        }
        BlockPos full = put(helper, 2, FEET, AHEAD, Blocks.STONE);
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = rider(helper, dragon, FORWARD, 0.0F);
        dragon.setPos(helper.absoluteVec(MorphTestSupport.HANG.add(0.0, 0.5, 0.0)));

        // Act
        DragonBreaking.breakAhead(helper.getLevel(), dragon, rider);

        // Assert
        helper.assertBlockPresent(Blocks.STONE_SLAB, under);
        helper.assertBlockPresent(Blocks.STONE_SLAB, ahead);
        helper.assertBlockPresent(Blocks.AIR, full);
        helper.succeed();
    }

    /**
     * When the rider holds jump, should the dragon break stone above it and leave stone beside it.
     *
     * <p>Method under test: {@link DragonBreaking#breakAhead}
     *
     * <p>Morph Movement spec §4.2.
     */
    static void breaksTheCeilingWhenItRises(GameTestHelper helper) {
        // Arrange
        BlockPos above = put(helper, 1, FEET + 9, 1, Blocks.STONE);
        BlockPos beside = put(helper, 1, FEET + 1, AHEAD, Blocks.STONE);
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = rider(helper, dragon, JUMP, 0.0F);

        // Act
        DragonBreaking.breakAhead(helper.getLevel(), dragon, rider);

        // Assert
        helper.assertBlockPresent(Blocks.AIR, above);
        helper.assertBlockPresent(Blocks.STONE, beside);
        helper.succeed();
    }

    /**
     * When the dragon climbs forward (looking up) or backward (looking down), as the server saw it rise since its last
     * tick, should break the block that is both above its box and beyond its side.
     *
     * <p>Method under test: {@link DragonBreaking#breakAhead}
     *
     * <p>Morph Movement spec §12.2.
     */
    static void breaksTheEdge(GameTestHelper helper, Input input, float pitch, int side) {
        // Arrange
        BlockPos edge = put(helper, 1, FEET + 9, side > 0 ? AHEAD : -8, Blocks.STONE);
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = rider(helper, dragon, input, pitch);

        // Act: a first tick at rest, a rise of half a block, a tick at the new height
        DragonBreaking.breakAhead(helper.getLevel(), dragon, rider);
        dragon.setPos(dragon.position().add(0.0, 0.5, 0.0));
        DragonBreaking.breakAhead(helper.getLevel(), dragon, rider);

        // Assert
        helper.assertBlockPresent(Blocks.AIR, edge);
        helper.succeed();
    }

    /**
     * When the dragon breaks a diamond block, should drop nothing.
     *
     * <p>Method under test: {@link DragonBreaking#breakAhead}
     *
     * <p>Morph Movement spec §4.2.
     */
    static void dropsNothing(GameTestHelper helper) {
        // Arrange
        BlockPos block = put(helper, 1, FEET + 1, AHEAD, Blocks.DIAMOND_BLOCK);
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = rider(helper, dragon, FORWARD, 0.0F);

        // Act
        DragonBreaking.breakAhead(helper.getLevel(), dragon, rider);

        // Assert
        helper.assertBlockPresent(Blocks.AIR, block);
        helper.assertTrue(
                helper.getLevel()
                        .getEntitiesOfClass(
                                ItemEntity.class, dragon.getBoundingBox().inflate(6.0))
                        .isEmpty(),
                "nothing dropped");
        helper.succeed();
    }

    /**
     * When a listener of {@code LivingDestroyBlockEvent} cancels the dragon's breaking (a claim mod's veto), should the
     * stone ahead stay.
     *
     * <p>Method under test: {@link DragonBreaking#breakAhead}
     *
     * <p>Morph Movement spec §4.4.
     */
    static void leavesWhatAListenerVetoes(GameTestHelper helper) {
        // Arrange
        BlockPos block = put(helper, 1, FEET + 1, AHEAD, Blocks.STONE);
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = rider(helper, dragon, FORWARD, 0.0F);
        Consumer<LivingDestroyBlockEvent> veto = event -> {
            if (event.getEntity().equals(dragon)) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, LivingDestroyBlockEvent.class, veto);
        GameTestSupport.whenDone(helper, () -> NeoForge.EVENT_BUS.unregister(veto));

        // Act
        DragonBreaking.breakAhead(helper.getLevel(), dragon, rider);

        // Assert
        helper.assertBlockPresent(Blocks.STONE, block);
        helper.succeed();
    }

    /**
     * When the rider holds forward and strafe left at yaw 0, should the dragon break a stone at the corner beyond its box
     * on both axes, which lies in the stretched region only because the reach is diagonal.
     *
     * <p>Method under test: {@link DragonBreaking#breakAhead}
     *
     * <p>Morph Movement spec §4.2, §12.2.
     */
    static void breaksTheOuterCornerOfADiagonal(GameTestHelper helper) {
        // Arrange: the box ends at x 9.5 and z 9.5 (relative), so block 10 is beyond it on both axes
        BlockPos corner = put(helper, AHEAD, FEET + 1, AHEAD, Blocks.STONE);
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = rider(helper, dragon, FORWARD_LEFT, 0.0F);

        // Act
        DragonBreaking.breakAhead(helper.getLevel(), dragon, rider);

        // Assert
        helper.assertBlockPresent(Blocks.AIR, corner);
        helper.succeed();
    }

    /**
     * When a dragon starts with obsidian, which it cannot break, inside its box and its rider holds forward, should the
     * dragon still fly out: the stone that stays must not hold it.
     *
     * <p>Method under test: {@link DragonBreaking#breakAhead}, with the collision of {@code DragonFlight}
     *
     * <p>Morph Movement spec §4.5, §12.4.
     */
    static void fliesOutOfAnImmuneBlock(GameTestHelper helper) {
        // Arrange
        BlockPos block = put(helper, 1, FEET + 1, 1, Blocks.OBSIDIAN);
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = MorphTestSupport.simRider(helper, dragon);
        rider.setYRot(0.0F);
        rider.setLastClientInput(FORWARD);
        Vec3 start = dragon.position();

        // Act
        BoundVexTestSupport.everyTick(helper, () -> rider.zza = 1.0F);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(5, () -> {
                    helper.assertBlockPresent(Blocks.OBSIDIAN, block);
                    helper.assertTrue(
                            dragon.position().subtract(start).z > 1.0,
                            "it flew out south, got " + dragon.position().subtract(start));
                })
                .thenSucceed();
    }

    /**
     * When mob griefing is off, should the dragon break nothing.
     *
     * <p>Method under test: {@link DragonBreaking#breakAhead}
     *
     * <p>Morph Movement spec §4.4.
     */
    static void breaksNothingWithGriefingOff(GameTestHelper helper) {
        // Arrange
        MorphTestSupport.griefingOff(helper);
        BlockPos block = put(helper, 1, FEET + 1, AHEAD, Blocks.STONE);
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = rider(helper, dragon, FORWARD, 0.0F);

        // Act
        DragonBreaking.breakAhead(helper.getLevel(), dragon, rider);

        // Assert
        helper.assertBlockPresent(Blocks.STONE, block);
        helper.succeed();
    }

    /** How many of {@code item} lie on the ground within the dragon's reach, over all stacks. */
    private static int dropped(GameTestHelper helper, EnderDragon dragon, Item item) {
        return helper
                .getLevel()
                .getEntitiesOfClass(ItemEntity.class, dragon.getBoundingBox().inflate(8.0))
                .stream()
                .filter(entity -> entity.getItem().is(item))
                .mapToInt(entity -> entity.getItem().getCount())
                .sum();
    }

    /**
     * When the dragon breaks a chest with five diamonds in it, should the five diamonds lie on the ground, and not ten:
     * a chest spills by itself as it goes, and nothing may spill it a second time. The chest itself drops nothing.
     *
     * <p>Method under test: {@link DragonBreaking#breakAhead}
     *
     * <p>Morph Movement spec §4.2.
     */
    static void spillsAChestOnce(GameTestHelper helper) {
        // Arrange
        BlockPos pos = put(helper, 1, FEET + 1, AHEAD, Blocks.CHEST);
        helper.getBlockEntity(pos, ChestBlockEntity.class).setItem(0, new ItemStack(Items.DIAMOND, 5));
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = rider(helper, dragon, FORWARD, 0.0F);

        // Act
        DragonBreaking.breakAhead(helper.getLevel(), dragon, rider);

        // Assert
        helper.assertBlockPresent(Blocks.AIR, pos);
        helper.assertTrue(dropped(helper, dragon, Items.DIAMOND) == 5, "five diamonds, once");
        helper.assertTrue(dropped(helper, dragon, Items.CHEST) == 0, "no chest");
        helper.succeed();
    }

    /**
     * When the dragon breaks a shulker box with five diamonds in it, should the five diamonds lie on the ground and no
     * shulker box item with them: the box itself drops nothing, but what is in it is not lost. A shulker box spills
     * nothing by itself, because it keeps its contents in the item it drops.
     *
     * <p>Method under test: {@link DragonBreaking#breakAhead}
     *
     * <p>Morph Movement spec §4.2.
     */
    static void spillsAShulkerBoxAndDropsNoBox(GameTestHelper helper) {
        // Arrange
        BlockPos pos = put(helper, 1, FEET + 1, AHEAD, Blocks.SHULKER_BOX);
        helper.getBlockEntity(pos, ShulkerBoxBlockEntity.class).setItem(0, new ItemStack(Items.DIAMOND, 5));
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = rider(helper, dragon, FORWARD, 0.0F);

        // Act
        DragonBreaking.breakAhead(helper.getLevel(), dragon, rider);

        // Assert
        helper.assertBlockPresent(Blocks.AIR, pos);
        helper.assertTrue(dropped(helper, dragon, Items.DIAMOND) == 5, "five diamonds, once");
        helper.assertTrue(dropped(helper, dragon, Items.SHULKER_BOX) == 0, "no shulker box");
        helper.succeed();
    }

    /**
     * When the rider holds forward and looks up and the server saw no rise, should the dragon break a block that touches
     * the top of its body, and leave a roof two blocks above it: in the style Level a glance up does not lift the
     * dragon, so it must not clear a roof it never reaches.
     *
     * <p>Method under test: {@link DragonBreaking#breakAhead}
     *
     * <p>Morph Movement spec §4.2, §12.2.
     */
    static void aGlanceUpBreaksOnlyWhatTouches(GameTestHelper helper) {
        // Arrange
        BlockPos touching = put(helper, 1, FEET + 8, 1, Blocks.STONE);
        BlockPos roof = put(helper, 1, FEET + 10, 1, Blocks.STONE);
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = rider(helper, dragon, FORWARD, -30.0F);

        // Act
        DragonBreaking.breakAhead(helper.getLevel(), dragon, rider);

        // Assert
        helper.assertBlockPresent(Blocks.AIR, touching);
        helper.assertBlockPresent(Blocks.STONE, roof);
        helper.succeed();
    }

    /**
     * When the same look comes after the server saw the dragon rise since its last tick, should the dragon break the roof
     * two blocks above it, and when the next tick shows no rise, go back to the quarter block.
     *
     * <p>Method under test: {@link DragonBreaking#breakAhead}
     *
     * <p>Morph Movement spec §12.2.
     */
    static void aLookAfterARiseReachesFourUp(GameTestHelper helper) {
        // Arrange
        BlockPos roof = put(helper, 1, FEET + 10, 1, Blocks.STONE);
        BlockPos second = put(helper, 3, FEET + 11, 1, Blocks.STONE);
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = rider(helper, dragon, FORWARD, -30.0F);

        // Act: a first tick at rest, a rise of half a block, a tick at the new height
        DragonBreaking.breakAhead(helper.getLevel(), dragon, rider);
        helper.assertBlockPresent(Blocks.STONE, roof);
        dragon.setPos(dragon.position().add(0.0, 0.5, 0.0));
        DragonBreaking.breakAhead(helper.getLevel(), dragon, rider);

        // Assert
        helper.assertBlockPresent(Blocks.AIR, roof);
        helper.assertBlockPresent(Blocks.AIR, second);
        helper.succeed();
    }

    /** Places a container block at the dragon's way and fills it; returns every position the block takes. */
    private static BlockPos[] barrel(GameTestHelper helper) {
        BlockPos pos = put(helper, 1, FEET + 1, AHEAD, Blocks.BARREL);
        helper.getBlockEntity(pos, BarrelBlockEntity.class).setItem(0, new ItemStack(Items.DIAMOND, 5));
        return new BlockPos[] {pos};
    }

    private static BlockPos[] hopper(GameTestHelper helper) {
        BlockPos pos = put(helper, 1, FEET + 1, AHEAD, Blocks.HOPPER);
        helper.getBlockEntity(pos, HopperBlockEntity.class).setItem(0, new ItemStack(Items.DIAMOND, 5));
        return new BlockPos[] {pos};
    }

    /** Two halves facing north: the right half joins the one clockwise of it (east), so x 1 and 2 are one chest. */
    private static BlockPos[] doubleChest(GameTestHelper helper) {
        BlockPos right = new BlockPos(1, FEET + 1, AHEAD);
        BlockPos left = new BlockPos(2, FEET + 1, AHEAD);
        BlockState base = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH);
        helper.setBlock(right, base.setValue(ChestBlock.TYPE, ChestType.RIGHT));
        helper.setBlock(left, base.setValue(ChestBlock.TYPE, ChestType.LEFT));
        helper.getBlockEntity(right, ChestBlockEntity.class).setItem(0, new ItemStack(Items.DIAMOND, 5));
        helper.getBlockEntity(left, ChestBlockEntity.class).setItem(0, new ItemStack(Items.DIAMOND, 3));
        return new BlockPos[] {right, left};
    }

    private static BlockPos[] decoratedPot(GameTestHelper helper) {
        BlockPos pos = put(helper, 1, FEET + 1, AHEAD, Blocks.DECORATED_POT);
        helper.getBlockEntity(pos, DecoratedPotBlockEntity.class).setTheItem(new ItemStack(Items.DIAMOND, 5));
        return new BlockPos[] {pos};
    }

    /** A jukebox holds one disc, so what it spills is a disc and not a diamond. */
    private static BlockPos[] jukebox(GameTestHelper helper) {
        BlockPos pos = put(helper, 1, FEET + 1, AHEAD, Blocks.JUKEBOX);
        helper.getBlockEntity(pos, JukeboxBlockEntity.class)
                .setSongItemWithoutPlaying(new ItemStack(Items.MUSIC_DISC_13));
        return new BlockPos[] {pos};
    }

    /**
     * When the dragon breaks a container block that holds items (a barrel, a hopper, a double chest, a decorated pot or a
     * jukebox), should every item it held lie on the ground exactly once, and no item of the block itself with them.
     *
     * <p>Method under test: {@link DragonBreaking#breakAhead}
     *
     * <p>Morph Movement spec §4.2.
     *
     * @param place puts the block and its contents in the dragon's way; gives the positions the block fills
     * @param held the item the block holds
     * @param blockItem the item the block itself would drop
     * @param expected how many items of the contents should lie on the ground
     */
    static void spillsOnce(
            GameTestHelper helper,
            Function<GameTestHelper, BlockPos[]> place,
            Item held,
            Item blockItem,
            int expected) {
        // Arrange
        BlockPos[] positions = place.apply(helper);
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = rider(helper, dragon, FORWARD, 0.0F);

        // Act
        DragonBreaking.breakAhead(helper.getLevel(), dragon, rider);

        // Assert
        for (BlockPos pos : positions) {
            helper.assertBlockPresent(Blocks.AIR, pos);
        }
        helper.assertTrue(dropped(helper, dragon, held) == expected, "the contents, once: " + expected);
        helper.assertTrue(dropped(helper, dragon, blockItem) == 0, "no item of the block itself");
        helper.succeed();
    }

    /**
     * When the rider holds forward and looks up and the dragon rose by a given step since its last tick, should the dragon
     * break the roof two blocks above it only if the step is more than a quarter block; a slower climb is covered by the
     * quarter block of reach that a glance always has.
     *
     * <p>Method under test: {@link DragonBreaking#breakAhead}
     *
     * <p>Morph Movement spec §12.2.
     *
     * @param rise how far the dragon rose in the tick, in blocks
     * @param breaks whether the roof should go
     */
    static void aLookAfterARiseOf(GameTestHelper helper, double rise, boolean breaks) {
        // Arrange
        BlockPos roof = put(helper, 1, FEET + 10, 1, Blocks.STONE);
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = rider(helper, dragon, FORWARD, -30.0F);

        // Act: a first tick at rest, a rise, a tick at the new height
        DragonBreaking.breakAhead(helper.getLevel(), dragon, rider);
        dragon.setPos(dragon.position().add(0.0, rise, 0.0));
        DragonBreaking.breakAhead(helper.getLevel(), dragon, rider);

        // Assert
        helper.assertBlockPresent(breaks ? Blocks.AIR : Blocks.STONE, roof);
        helper.succeed();
    }

    /**
     * When a real rider's client sends a vehicle-move packet each tick that moves the dragon 0.7 blocks along a line 10
     * degrees above level (the style Look), as long as the client sees no block in the way, at a stone ceiling six blocks
     * thick that touches the dragon, should the server accept every move that was sent, the dragon climb through the
     * ceiling (the layer that touched it gone), and the climb stall for no more than a few ticks at the start. A rise of 0.12 a tick is under the quarter
     * block, so the glance reach alone must keep the way clear.
     *
     * <p>Method under test: {@link DragonBreaking#breakAhead}, with {@code ServerGamePacketListenerImpl.handleMoveVehicle}
     *
     * <p>Morph Movement spec §12.2, §12.4.
     */
    static void aDragonThatLooksUpALittleClimbsThroughAThickCeiling(GameTestHelper helper) {
        // Arrange
        for (int x = -2; x <= 5; x++) {
            for (int y = FEET + 8; y <= FEET + 13; y++) {
                for (int z = -2; z <= 20; z++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
                }
            }
        }
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = rider(helper, dragon, FORWARD, -10.0F);
        confirmTeleport(rider);
        double up = 0.7 * Math.sin(Math.toRadians(10.0));
        double along = 0.7 * Math.cos(Math.toRadians(10.0));
        Vec3[] start = new Vec3[1];
        int[] stalled = new int[1];

        // Act: each tick the test plays the client, which moves only where it sees no block
        // Assert: the dragon is where the packet said
        helper.startSequence()
                .thenExecuteAfter(3, () -> start[0] = dragon.position())
                .thenExecuteFor(20, () -> {
                    rider.connection.tick();
                    if (!dragon.isFree(0.0, up, along)) {
                        stalled[0]++;
                        return;
                    }
                    Vec3 target = dragon.position().add(0.0, up, along);
                    rider.connection.handleMoveVehicle(new ServerboundMoveVehiclePacket(
                            PositionAndRotation.of(target, dragon.getYRot(), dragon.getXRot()), false));
                    helper.assertTrue(
                            dragon.position().distanceTo(target) < 0.01,
                            "the server accepted the move to " + target + ", the dragon is at " + dragon.position());
                })
                .thenExecute(() -> {
                    helper.assertTrue(
                            dragon.getY() >= start[0].y + 2.0,
                            "it climbed at least 2 blocks, got " + (dragon.getY() - start[0].y));
                    helper.assertTrue(stalled[0] <= 3, "it stalled for at most 3 ticks, got " + stalled[0]);
                    helper.assertBlockPresent(Blocks.AIR, new BlockPos(1, FEET + 8, 1));
                })
                .thenSucceed();
    }

    /**
     * When a real rider's client sends a vehicle-move packet each tick that lifts the dragon 0.7 blocks, as long as the
     * client sees no block in the way, with the rider looking straight up and forward held (the style Look), at a stone
     * ceiling six blocks thick that touches the dragon, should the server accept every move that was sent, the dragon
     * climb through the ceiling, and the climb stall for no more than a few ticks at the start. The look alone breaks
     * the touching layer, the dragon rises, and the full reach follows.
     *
     * <p>Method under test: {@link DragonBreaking#breakAhead}, with {@code ServerGamePacketListenerImpl.handleMoveVehicle}
     *
     * <p>Morph Movement spec §12.2, §12.4.
     */
    static void aDragonThatLooksUpClimbsThroughAThickCeiling(GameTestHelper helper) {
        // Arrange
        for (int x = -2; x <= 5; x++) {
            for (int y = FEET + 8; y <= FEET + 13; y++) {
                for (int z = -2; z <= 5; z++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
                }
            }
        }
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = rider(helper, dragon, FORWARD, -90.0F);
        confirmTeleport(rider);
        Vec3[] start = new Vec3[1];
        int[] stalled = new int[1];

        // Act: each tick the test plays the client, which moves up only where it sees no block
        // Assert: the dragon is where the packet said
        helper.startSequence()
                .thenExecuteAfter(3, () -> start[0] = dragon.position())
                .thenExecuteFor(14, () -> {
                    rider.connection.tick();
                    if (!dragon.isFree(0.0, 0.7, 0.0)) {
                        stalled[0]++;
                        return;
                    }
                    Vec3 target = dragon.position().add(0.0, 0.7, 0.0);
                    rider.connection.handleMoveVehicle(new ServerboundMoveVehiclePacket(
                            PositionAndRotation.of(target, dragon.getYRot(), dragon.getXRot()), false));
                    helper.assertTrue(
                            dragon.position().distanceTo(target) < 0.01,
                            "the server accepted the move to " + target + ", the dragon is at " + dragon.position());
                })
                .thenExecute(() -> {
                    helper.assertTrue(
                            dragon.getY() >= start[0].y + 5.0,
                            "it climbed at least 5 blocks, got " + (dragon.getY() - start[0].y));
                    helper.assertTrue(stalled[0] <= 3, "it stalled for at most 3 ticks, got " + stalled[0]);
                    helper.assertBlockPresent(Blocks.AIR, new BlockPos(1, FEET + 12, 1));
                })
                .thenSucceed();
    }

    /**
     * When a listener of {@code BreakBlockEvent} cancels the break of one of two stones ahead, should that stone stay and
     * the other go, and the event name the rider, the level, the position and the state.
     *
     * <p>Method under test: {@link DragonBreaking#breakAhead}
     *
     * <p>Morph Movement spec §4.4, §12.3.
     */
    static void leavesWhatABreakListenerRefuses(GameTestHelper helper) {
        // Arrange
        BlockPos kept = put(helper, 1, FEET + 1, AHEAD, Blocks.STONE);
        BlockPos gone = put(helper, 2, FEET + 1, AHEAD, Blocks.STONE);
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = rider(helper, dragon, FORWARD, 0.0F);
        BlockPos keptAbsolute = helper.absolutePos(kept);
        BlockPos goneAbsolute = helper.absolutePos(gone);
        boolean[] named = {false};
        Consumer<BreakBlockEvent> refuse = event -> {
            if (event.getPos().equals(goneAbsolute)) {
                named[0] = event.getPlayer().equals(rider)
                        && event.getLevel().equals(helper.getLevel())
                        && event.getState().is(Blocks.STONE);
            }
            if (event.getPos().equals(keptAbsolute)) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, BreakBlockEvent.class, refuse);
        GameTestSupport.whenDone(helper, () -> NeoForge.EVENT_BUS.unregister(refuse));

        // Act
        DragonBreaking.breakAhead(helper.getLevel(), dragon, rider);

        // Assert
        helper.assertBlockPresent(Blocks.STONE, kept);
        helper.assertBlockPresent(Blocks.AIR, gone);
        helper.assertTrue(named[0], "the event names the rider, the level, the position and the state");
        helper.succeed();
    }

    /**
     * When a listener of {@code LivingDestroyBlockEvent} or of {@code BreakBlockEvent} refuses a stone ahead and the
     * rider keeps holding forward, should the listener be asked about that position at most once in 20 ticks, and again
     * after that time.
     *
     * <p>Method under test: {@link DragonBreaking#breakAhead}, through the dragon's own ticks
     *
     * <p>Morph Movement spec §12.3.
     */
    static void asksAListenerOnceInTwentyTicks(GameTestHelper helper, boolean breakEvent) {
        // Arrange
        BlockPos block = put(helper, 1, FEET + 1, AHEAD, Blocks.STONE);
        BlockPos absolute = helper.absolutePos(block);
        EnderDragon dragon = dragon(helper);
        rider(helper, dragon, FORWARD, 0.0F);
        List<Long> asked = new ArrayList<>();
        Consumer<LivingDestroyBlockEvent> destroy = event -> {
            if (event.getPos().equals(absolute)) {
                asked.add(helper.getLevel().getGameTime());
                event.setCanceled(true);
            }
        };
        Consumer<BreakBlockEvent> breaks = event -> {
            if (event.getPos().equals(absolute)) {
                asked.add(helper.getLevel().getGameTime());
                event.setCanceled(true);
            }
        };
        if (breakEvent) {
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, BreakBlockEvent.class, breaks);
            GameTestSupport.whenDone(helper, () -> NeoForge.EVENT_BUS.unregister(breaks));
        } else {
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, LivingDestroyBlockEvent.class, destroy);
            GameTestSupport.whenDone(helper, () -> NeoForge.EVENT_BUS.unregister(destroy));
        }

        // Act: the dragon's own ticks ask each tick it may
        // Assert
        helper.startSequence()
                .thenExecuteAfter(2 * REFUSED_TICKS + 10, () -> {
                    helper.assertBlockPresent(Blocks.STONE, block);
                    helper.assertTrue(asked.size() >= 2, "it is asked again later, got " + asked);
                    for (int i = 1; i < asked.size(); i++) {
                        helper.assertTrue(
                                asked.get(i) - asked.get(i - 1) >= REFUSED_TICKS,
                                "at most once in " + REFUSED_TICKS + " ticks, got " + asked);
                    }
                })
                .thenSucceed();
    }

    /**
     * When the dragon breaks the stone that a wall torch hangs on, and the torch lies outside its reach, should the torch
     * come off as a torch item: the block that hung on the broken one cannot stay, and no flag of {@code removeBlock}
     * stops its drop. The broken stone itself drops nothing.
     *
     * <p>Method under test: {@link DragonBreaking#breakAhead}
     *
     * <p>Morph Movement spec §4.2.
     */
    static void aHangingBlockCanDropAsAnItem(GameTestHelper helper) {
        // Arrange: the box ends at x 9.5, so the stone at x 9 is in reach and the torch east of it is not
        BlockPos stone = put(helper, 9, FEET + 1, 1, Blocks.STONE);
        BlockPos torch = new BlockPos(10, FEET + 1, 1);
        helper.setBlock(torch, Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, Direction.EAST));
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = rider(helper, dragon, FORWARD, 0.0F);

        // Act
        DragonBreaking.breakAhead(helper.getLevel(), dragon, rider);

        // Assert
        helper.assertBlockPresent(Blocks.AIR, stone);
        helper.assertBlockPresent(Blocks.AIR, torch);
        helper.assertTrue(dropped(helper, dragon, Items.TORCH) == 1, "the hanging torch came off as one item");
        helper.assertTrue(dropped(helper, dragon, Items.STONE) == 0, "the stone dropped nothing");
        helper.succeed();
    }

    /**
     * When the world border ends between two stones in the dragon's reach, should the dragon break the stone inside the
     * border and leave the one outside it: a player could not break a block outside the border either.
     *
     * <p>Method under test: {@link DragonBreaking#breakAhead}, with {@code MorphRoom#mayBreak}
     *
     * <p>Morph Movement spec §4.4.
     */
    static void breaksNothingOutsideTheWorldBorder(GameTestHelper helper) {
        // Arrange: the border ends 12 blocks south of the dragon's center, so block 11 is in and block 12 is out
        BlockPos inside = put(helper, 1, FEET + 1, 11, Blocks.STONE);
        BlockPos outside = put(helper, 1, FEET + 1, 12, Blocks.STONE);
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = rider(helper, dragon, FORWARD, 0.0F);
        WorldBorder border = helper.getLevel().getWorldBorder();
        double size = border.getSize();
        double centerX = border.getCenterX();
        double centerZ = border.getCenterZ();
        GameTestSupport.whenDone(helper, () -> {
            border.setCenter(centerX, centerZ);
            border.setSize(size);
        });
        border.setCenter(dragon.getX(), dragon.getZ());
        border.setSize(21.0);

        // Act
        DragonBreaking.breakAhead(helper.getLevel(), dragon, rider);

        // Assert
        helper.assertBlockPresent(Blocks.AIR, inside);
        helper.assertBlockPresent(Blocks.STONE, outside);
        helper.succeed();
    }

    /**
     * When the dragon's box lies in a chunk that is not loaded, should the dragon break nothing and load no chunk: the
     * scan must not wake a chunk to look at it.
     *
     * <p>Method under test: {@link DragonBreaking#breakAhead}
     *
     * <p>Morph Movement spec §12.3.
     */
    static void breaksNothingInAnUnloadedChunk(GameTestHelper helper) {
        // Arrange: the box alone moves, 20,000 blocks east, and goes back after the call
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = rider(helper, dragon, FORWARD, 0.0F);
        AABB home = dragon.getBoundingBox();
        AABB far = home.move(20000.0, 0.0, 0.0);
        ChunkPos chunk = ChunkPos.containing(BlockPos.containing(far.getCenter()));
        helper.assertTrue(
                helper.getLevel().getChunkSource().getChunkNow(chunk.x(), chunk.z()) == null,
                "setup: the chunk is not loaded");
        dragon.setBoundingBox(far);

        // Act
        try {
            DragonBreaking.breakAhead(helper.getLevel(), dragon, rider);
        } finally {
            dragon.setBoundingBox(home);
        }

        // Assert
        helper.assertTrue(
                helper.getLevel().getChunkSource().getChunkNow(chunk.x(), chunk.z()) == null,
                "the chunk is still not loaded");
        helper.succeed();
    }

    /**
     * When the dragon shell is dying and its rider holds forward, should it break nothing.
     *
     * <p>Method under test: {@code DragonFlight#onTick}, which calls {@link DragonBreaking#breakAhead}
     *
     * <p>Morph Movement spec §4.2.
     */
    static void breaksNothingWhileDying(GameTestHelper helper) {
        // Arrange
        BlockPos block = put(helper, 1, FEET + 1, AHEAD, Blocks.STONE);
        EnderDragon dragon = dragon(helper);
        rider(helper, dragon, FORWARD, 0.0F);
        dragon.setHealth(0.0F);

        // Act: the dragon's own ticks
        // Assert
        helper.startSequence()
                .thenExecuteAfter(5, () -> {
                    helper.assertTrue(dragon.isDeadOrDying(), "setup: the dragon is dying");
                    helper.assertBlockPresent(Blocks.STONE, block);
                })
                .thenSucceed();
    }

    /**
     * When a player rides an ender dragon that is no shell and holds forward, should the dragon break nothing.
     *
     * <p>Method under test: {@code DragonFlight#onTick}
     *
     * <p>Morph Movement spec §4.2.
     */
    static void breaksNothingForANonShell(GameTestHelper helper) {
        // Arrange
        BlockPos block = put(helper, 1, FEET + 1, AHEAD, Blocks.STONE);
        EnderDragon plain = MorphTestSupport.plain(helper, EntityTypes.ENDER_DRAGON);
        ServerPlayer rider = MorphTestSupport.rider(helper, plain);
        rider.setYRot(0.0F);
        rider.setLastClientInput(FORWARD);

        // Act: the dragon's own ticks
        // Assert
        helper.startSequence()
                .thenExecuteAfter(5, () -> {
                    helper.assertTrue(rider.equals(plain.getFirstPassenger()), "setup: the player rides it");
                    helper.assertBlockPresent(Blocks.STONE, block);
                })
                .thenSucceed();
    }
}
