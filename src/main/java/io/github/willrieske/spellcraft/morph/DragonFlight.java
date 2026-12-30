package io.github.willrieske.spellcraft.morph;

import io.github.willrieske.spellcraft.Spellcraft;
import io.github.willrieske.spellcraft.spell.rules.MorphMotion;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.boss.enderdragon.DragonFlightHistory;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * The ender dragon shell's flight: its own movement with collision, the places of its eight parts, its wing beat on a
 * client, and (through {@link DragonBreaking}) the blocks it breaks on the server. Morph spec §14 (Special kinds); Morph
 * Movement spec §4, §12.
 */
@EventBusSubscriber(modid = Spellcraft.MODID)
public final class DragonFlight {
    /** How far ahead of a dragon's position its head sits ({@code EnderDragon.aiStep}). */
    private static final float DRAGON_HEAD = 6.5F;

    /** How far ahead of a dragon's position its neck sits. */
    private static final float DRAGON_NECK = 5.5F;

    /** How far ahead of a dragon's position its body part sits. */
    private static final float DRAGON_BODY = 0.5F;

    /** How far behind a dragon's position its tail starts; each tail part sits {@link #DRAGON_TAIL_STEP} further. */
    private static final float DRAGON_TAIL_ROOT = 1.5F;

    /** The distance from one tail part to the next. */
    private static final float DRAGON_TAIL_STEP = 2.0F;

    /** How far to each side of a dragon's position a wing sits. */
    private static final float DRAGON_WING = 4.5F;

    private DragonFlight() {}

    /**
     * Gives a dragon shell the flags that keep its own phases from running and its rider from being kicked for
     * floating.
     *
     * @param dragon the dragon shell
     */
    static void applyFlags(EnderDragon dragon) {
        dragon.setNoAi(true);
        dragon.setNoGravity(true);
    }

    /**
     * Flies a dragon shell by its rider, places its parts, beats its wings on a client, and breaks what is ahead on the
     * server, after each of the dragon's ticks. No event or Mixin of the other shells reaches the dragon: its
     * {@code aiStep} never calls {@code travel}, and with the no-AI flag a dragon shell carries it moves nothing and
     * places no part (docs/api-notes.md §29, Ender dragon). Morph spec §14 (Special kinds); Morph Movement spec §4, §12.
     *
     * @param event the end of any entity's tick
     */
    @SubscribeEvent
    public static void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof EnderDragon dragon)) {
            return;
        }
        Player rider = Shells.riderOf(dragon);
        if (rider == null || dragon.isDeadOrDying()) {
            return;
        }
        fly(dragon, rider);
        placeParts(dragon);
        if (dragon.level() instanceof ServerLevel level) {
            if (rider instanceof ServerPlayer player) {
                DragonBreaking.breakAhead(level, dragon, player);
            }
        } else {
            beatWings(dragon);
        }
    }

    /**
     * One tick of a dragon shell's flight. Turns the dragon so that its head leads where its rider looks (a dragon's
     * head points away from its yaw, so the yaw is the rider's plus 180) and, on the side that simulates the dragon,
     * moves it by {@code ShellMotion.glide}, with collision: the rider's client in play, the server for a rider the
     * server simulates. Then records the flight history, which the client draws the dragon's facing and tilt from and
     * which vanilla does not record for a dragon with the no-AI flag. The record comes after the turn (vanilla records
     * first): the first record of a new shell fills the whole history, and with the yaw from before the turn the tail
     * would swing around for half a second after every morph.
     *
     * @param dragon the dragon shell
     * @param rider the player in it
     */
    private static void fly(EnderDragon dragon, Player rider) {
        float yaw = Mth.wrapDegrees(rider.getYRot() + 180.0F);
        dragon.setYRot(yaw);
        dragon.yRotO = yaw;
        dragon.yBodyRot = yaw;
        dragon.yHeadRot = yaw;
        if (dragon.canSimulateMovement()) {
            ShellMotion.State state = ShellMotion.stateOf(dragon);
            double speed = ShellMotion.movementOf(dragon)
                    .map(kind -> ShellMotion.speed(dragon, kind.air()))
                    .orElse(0.0);
            // Collides with blocks, which a dragon does not: the server refuses a vehicle's move into one.
            ShellMotion.glide(
                    dragon,
                    state,
                    MorphMotion.wanted(
                            ShellMotion.keysOf(rider),
                            rider.getYRot(),
                            rider.getXRot(),
                            FlyingStyles.of(dragon, state),
                            speed));
        } else {
            dragon.setDeltaMovement(Vec3.ZERO);
        }
        dragon.flightHistory.record(dragon.getY(), dragon.getYRot());
    }

    /**
     * Beats the wings by vanilla's formula ({@code EnderDragon.aiStep}), with the change of position in place of the
     * velocity (another player's client sees no velocity), and with no sitting or wall rule. A dragon with the no-AI flag
     * does not run vanilla's: it holds {@code flapTime} at 0.5, wings and jaw still. After the move, which can play the
     * flap sound.
     */
    private static void beatWings(EnderDragon dragon) {
        ShellMotion.State state = ShellMotion.stateOf(dragon);
        double dx = dragon.getX() - dragon.xo;
        double dz = dragon.getZ() - dragon.zo;
        double dy = dragon.getY() - dragon.yo;
        float beat = 0.2F / ((float) Math.sqrt(dx * dx + dz * dz) * 10.0F + 1.0F) * (float) Math.pow(2.0, dy);
        dragon.oFlapTime = state.flap;
        state.flap += beat;
        dragon.flapTime = state.flap;
    }

    /**
     * Puts a dragon's eight parts where vanilla puts them for a dragon at this spot, yaw and flight history: the
     * formulas of {@code EnderDragon.aiStep} (EnderDragon.java:283-337) with a turn speed of 0, which is what a no-AI
     * dragon has. The parts are the boxes that take hits and clicks. Each part's old position is set first, as
     * vanilla does, so a part is never seen jumping from where it was built.
     *
     * @param dragon the dragon shell
     */
    private static void placeParts(EnderDragon dragon) {
        // In the order of EnderDragon's constructor: head, neck, body, three tail parts, two wings.
        EnderDragonPart[] parts = dragon.getSubEntities();
        for (EnderDragonPart part : parts) {
            part.setOldPosAndRot();
        }
        DragonFlightHistory history = dragon.flightHistory;
        float tilt = (float) (history.get(5).y() - history.get(10).y()) * 10.0F * Mth.DEG_TO_RAD;
        float tiltCos = Mth.cos(tilt);
        float tiltSin = Mth.sin(tilt);
        float yaw = dragon.getYRot() * Mth.DEG_TO_RAD;
        float sin = Mth.sin(yaw);
        float cos = Mth.cos(yaw);
        // A sitting phase holds the head one block low; a new dragon's hovering phase counts as sitting.
        float headY = dragon.getPhaseManager().getCurrentPhase().isSitting()
                ? -1.0F
                : (float) (history.get(5).y() - history.get(0).y());
        placePart(
                dragon,
                parts[0],
                sin * DRAGON_HEAD * tiltCos,
                headY + tiltSin * DRAGON_HEAD,
                -cos * DRAGON_HEAD * tiltCos);
        placePart(
                dragon,
                parts[1],
                sin * DRAGON_NECK * tiltCos,
                headY + tiltSin * DRAGON_NECK,
                -cos * DRAGON_NECK * tiltCos);
        placePart(dragon, parts[2], sin * DRAGON_BODY, 0.0, -cos * DRAGON_BODY);
        DragonFlightHistory.Sample near = history.get(5);
        for (int i = 0; i < 3; i++) {
            DragonFlightHistory.Sample far = history.get(12 + i * 2);
            float tailYaw = yaw + Mth.wrapDegrees(far.yRot() - near.yRot()) * Mth.DEG_TO_RAD;
            float length = (i + 1) * DRAGON_TAIL_STEP;
            placePart(
                    dragon,
                    parts[3 + i],
                    -(sin * DRAGON_TAIL_ROOT + Mth.sin(tailYaw) * length) * tiltCos,
                    far.y() - near.y() - (length + DRAGON_TAIL_ROOT) * tiltSin + 1.5,
                    (cos * DRAGON_TAIL_ROOT + Mth.cos(tailYaw) * length) * tiltCos);
        }
        placePart(dragon, parts[6], cos * DRAGON_WING, 2.0, sin * DRAGON_WING);
        placePart(dragon, parts[7], -cos * DRAGON_WING, 2.0, -sin * DRAGON_WING);
    }

    /** Puts {@code part} at ({@code x}, {@code y}, {@code z}) from its dragon's position. */
    private static void placePart(EnderDragon dragon, EnderDragonPart part, double x, double y, double z) {
        part.setPos(dragon.getX() + x, dragon.getY() + y, dragon.getZ() + z);
    }
}
