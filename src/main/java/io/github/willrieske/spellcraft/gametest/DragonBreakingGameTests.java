package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.morph.DragonBreaking;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDestroyBlockEvent;

/** What a dragon shell breaks and what it leaves (Morph Movement spec §4, §12). */
final class DragonBreakingGameTests {
    /** The batch of the test that turns mob griefing off: a game rule is global. */
    private static final String NO_GRIEFING = "dragon_no_griefing";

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
     * When the dragon climbs forward (looking up) or backward (looking down), should break the block that is both above
     * its box and beyond its side.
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

        // Act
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
}
