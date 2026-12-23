package io.github.willrieske.spellcraft.morph;

import io.github.willrieske.spellcraft.Spellcraft;
import io.github.willrieske.spellcraft.spell.rules.MorphRules;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.dolphin.Dolphin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingBreatheEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * What a rider shares of its shell's body: the breath it shows (the shell's own air, as a share of the player's), the
 * speed at which it mines, and its bed (the shell lies down when the rider does and gets up with it). Morph spec §6.17,
 * §6.18, §6.8; Morph Part 3 spec D9, D10.
 */
@EventBusSubscriber(modid = Spellcraft.MODID)
public final class ShellLife {
    /** Vanilla's full moisture of a dolphin ({@code Dolphin.TOTAL_MOISTNESS_LEVEL}, private). */
    private static final int DOLPHIN_MOISTURE = 2400;

    /**
     * The shells this class has put to bed, by id. Server side only, and never saved: a shell saved asleep is got up by
     * the same rule at login. It tells "got up by itself" (a hit, a broken bed) from "never lay down".
     */
    private static final Set<UUID> LYING = ConcurrentHashMap.newKeySet();

    private ShellLife() {}

    /**
     * Forgets the shells put to bed when the server stops, so a single-player world opened again starts clean.
     *
     * @param event the stopped server
     */
    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        LYING.clear();
    }

    /**
     * Whether this class has put {@code shell} to bed and not yet got it up. For tests: the set is otherwise private.
     *
     * @param shell any mob
     * @return true if the shell lies in its rider's bed by this class's doing
     */
    public static boolean isLying(Mob shell) {
        return LYING.contains(shell.getUUID());
    }

    /**
     * Forgets a rider's shell when the rider logs out: the shell is let go with it.
     *
     * @param event a player's logout
     */
    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        Mob shell = Shells.shellOf(event.getEntity());
        if (shell != null) {
            LYING.remove(shell.getUUID());
        }
    }

    /**
     * Forgets a shell that leaves the world (its morph ends, it dies, its chunk unloads): its id must not stay in
     * {@link #LYING}, or the set would grow and a new body with that id would be taken for one put to bed.
     *
     * @param event any entity leaving a level
     */
    @SubscribeEvent
    public static void onShellLeaves(EntityLeaveLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof Mob) {
            LYING.remove(event.getEntity().getUUID());
        }
    }

    /**
     * Leaves the air of a rider to {@link #breathe}: the rider is always told it can breathe and refills nothing, so
     * vanilla neither drowns it nor fills its air by itself. The shell breathes (or drowns) for it. Morph spec §6.18.
     *
     * @param event any living entity's breath, each tick
     */
    @SubscribeEvent
    public static void onBreathe(LivingBreatheEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && Shells.shellOf(player) != null) {
            event.setCanBreathe(true); // the shell's breath decides; see breathe
            event.setRefillAirAmount(0);
        }
    }

    /**
     * Shows a rider the breath of its shell and lays the shell in the rider's bed (or gets it up), at the end of the
     * rider's tick (the shell has ticked before it).
     *
     * @param event the end of any entity's tick
     */
    @SubscribeEvent
    public static void onRiderTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer rider) {
            Mob shell = Shells.shellOf(rider);
            if (shell != null) {
                breathe(rider, shell);
                sleepTogether(rider, shell);
            }
        }
    }

    /**
     * Sets the rider's air to the shell's share of its full air. A dolphin dries out by moisture, not by air, so the
     * lower of the two is shown. Morph spec §6.18.
     */
    private static void breathe(ServerPlayer rider, Mob shell) {
        int air = MorphRules.breath(shell.getAirSupply(), shell.getMaxAirSupply(), rider.getMaxAirSupply());
        if (shell instanceof Dolphin dolphin) { // 2400 is Dolphin.TOTAL_MOISTNESS_LEVEL (private)
            air = Math.min(
                    air, MorphRules.breath(dolphin.getMoistnessLevel(), DOLPHIN_MOISTURE, rider.getMaxAirSupply()));
        }
        rider.setAirSupply(air);
    }

    /**
     * Takes back the fifth that vanilla takes off a player's mining speed for not standing on the ground, which a
     * passenger never does. Player.java:244, :626 (the division happens before this event). Morph spec §6.8.
     *
     * @param event a player's mining speed for a block
     */
    @SubscribeEvent
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        if (Shells.shellOf(event.getEntity()) != null) {
            event.setNewSpeed(event.getNewSpeed() * 5.0F);
        }
    }

    /**
     * The rider decides: the shell's bed is the rider's bed. A shell that is not in the rider's bed lies down in it
     * (and leaves another bed first); a shell in a bed while the rider is awake gets up. A shell that got up by itself
     * (a hit, a broken bed) is put back at the next tick while the rider still sleeps, and is not put back once the
     * rider is awake. When it got up by itself, or lies down, its rider's client is told where it stands. Morph spec
     * §6.17.
     */
    private static void sleepTogether(ServerPlayer rider, Mob shell) {
        // Not shell.isSleeping(): a fox answers that from a flag of its own that a bed never sets.
        Optional<BlockPos> riderBed = rider.getSleepingPos();
        Optional<BlockPos> shellBed = shell.getSleepingPos();
        if (riderBed.equals(shellBed)) {
            if (shellBed.isEmpty() && LYING.remove(shell.getUUID())) {
                Shells.tellRider(shell); // it got up by itself and moved
            }
            return;
        }
        if (shellBed.isPresent()) {
            getUp(shell, rider);
        }
        if (riderBed.isPresent()) {
            if (!shell.startSleeping(riderBed.get())) {
                return; // the bed gives no height: try again at the next tick, tell nobody, keep nothing
            }
            LYING.add(shell.getUUID());
        } else {
            LYING.remove(shell.getUUID());
        }
        Shells.tellRider(shell);
    }

    /**
     * Gets the shell up from its bed without leaving the bed free when somebody else still sleeps in it: vanilla's
     * {@code stopSleeping} clears the bed's OCCUPIED flag whatever the state, which a shell saved asleep and got up at
     * login would do to a bed another sleeper uses. Morph Part 3 spec D10.
     */
    private static void getUp(Mob shell, ServerPlayer rider) {
        BlockPos bed = shell.getSleepingPos().orElseThrow();
        boolean otherSleeper = hasOtherSleeper(shell, rider, bed);
        shell.stopSleeping();
        if (otherSleeper) {
            BlockState state = shell.level().getBlockState(bed);
            if (state.getBlock() instanceof AbstractBedBlock && state.hasProperty(BedBlock.OCCUPIED)) {
                shell.level().setBlockAndUpdate(bed, state.setValue(BedBlock.OCCUPIED, true));
            }
        }
    }

    private static boolean hasOtherSleeper(Mob shell, ServerPlayer rider, BlockPos bed) {
        BlockState state = shell.level().getBlockState(bed);
        BlockPos other =
                state.getBlock() instanceof BedBlock ? bed.relative(BedBlock.getConnectedDirection(state)) : bed;
        return !shell.level()
                .getEntitiesOfClass(
                        LivingEntity.class,
                        new AABB(bed).inflate(2.0),
                        sleeper -> !sleeper.equals(shell)
                                && !sleeper.equals(rider)
                                && (sleeper.getSleepingPos().filter(bed::equals).isPresent()
                                        || sleeper.getSleepingPos()
                                                .filter(other::equals)
                                                .isPresent()))
                .isEmpty();
    }

    /**
     * Refuses a bed to the rider of a shell wider than a block at its true size, with "You are too big to sleep in a
     * bed." Both sides, so the client does not guess. A zombified piglin has its own answer for whether it keeps a
     * player from resting (only when angry at that player), which {@code ShellRestMixin} does not reach; a wide rider
     * in the Nether is told "too big" and the bed does not explode; a baby horse is narrow enough. A sneaking rider
     * with something in a hand is not refused: vanilla places a block then and never uses the bed. Morph spec §6.17.
     *
     * @param event a right click on a block
     */
    @SubscribeEvent
    public static void onUseBed(PlayerInteractEvent.RightClickBlock event) {
        Mob shell = Shells.shellOf(event.getEntity());
        Player rider = event.getEntity();
        // As ServerPlayerGameMode:440, with its doesSneakBypassUse clause: an item that bypasses a sneaking use does so
        // in both hands.
        boolean placesABlock = rider.isSecondaryUseActive()
                && (!rider.getMainHandItem().isEmpty()
                        || !rider.getOffhandItem().isEmpty())
                && !(rider.getMainHandItem().doesSneakBypassUse(event.getLevel(), event.getPos(), rider)
                        && rider.getOffhandItem().doesSneakBypassUse(event.getLevel(), event.getPos(), rider));
        if (shell == null
                || placesABlock
                || !(event.getLevel().getBlockState(event.getPos()).getBlock() instanceof AbstractBedBlock)
                || shell.getBbWidth() / shell.getScale() <= 1.0F) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
        if (event.getEntity() instanceof ServerPlayer player && event.getHand() == InteractionHand.MAIN_HAND) {
            player.sendOverlayMessage(Component.translatable("message.spellcraft.morph.too_big"));
        }
    }

    /**
     * Vanilla's test for a bed block within reach ({@code ServerPlayer.isReachableBedBlock}: 3 blocks east or west and
     * north or south, 2 up or down, from the bottom center of the block), taken from the shell's feet. A rider's own
     * position is its shell's eyes: an enderman's are over 2 blocks up, which vanilla calls too far away. Morph spec
     * §6.17.
     *
     * @param feet the shell's feet
     * @param bed a bed block
     * @return whether the bed is within reach
     */
    public static boolean reachesBed(Vec3 feet, BlockPos bed) {
        Vec3 center = Vec3.atBottomCenterOf(bed);
        return Math.abs(feet.x() - center.x()) <= 3.0
                && Math.abs(feet.y() - center.y()) <= 2.0
                && Math.abs(feet.z() - center.z()) <= 3.0;
    }
}
