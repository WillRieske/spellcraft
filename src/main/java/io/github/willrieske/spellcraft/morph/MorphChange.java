package io.github.willrieske.spellcraft.morph;

import io.github.willrieske.spellcraft.Spellcraft;
import io.github.willrieske.spellcraft.config.ServerConfig;
import io.github.willrieske.spellcraft.spell.rules.MorphRules;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * The change of shape that takes {@code changeSeconds}: the shell slides from its start size to its true size, is
 * shifted into open space, breaks the blocks in its way, or runs the change backward when there is no room. One step
 * per tick, after the shell's own tick. Server thread only. Morph Part 3 spec §6.
 */
@EventBusSubscriber(modid = Spellcraft.MODID)
public final class MorphChange {
    /** The chat line for a change that ran out of room: "Not enough room to morph into %s." */
    public static final String NO_ROOM_KEY = "message.spellcraft.morph.no_room";

    private MorphChange() {}

    /**
     * Takes one step of the change of the player riding this shell, if it has one. Runs after {@code
     * Morphing.onShellTick} (normal priority; this one is low) on purpose: that check may end the morph, and
     * discarding a shell inside its own {@code Post} is what {@code Morphing.restore} and {@code Morphing.end} do
     * ({@code ServerLevel.tickNonPassenger} then only reads the shell's passengers, and a released shell has none). A
     * step is taken only if the player is still in this live shell and its state still names this kind.
     *
     * @param event the end of any entity's tick
     */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onShellTick(EntityTickEvent.Post event) {
        if (event.getEntity().level().isClientSide()) {
            return;
        }
        if (event.getEntity() instanceof Mob shell
                && !shell.isRemoved()
                && Shells.isShell(shell)
                && Shells.riderOf(shell) instanceof ServerPlayer rider
                && rider.isAlive()) {
            rider.getExistingData(MorphAttachments.MORPH_STATE)
                    .filter(state -> state.kind().equals(shell.getType()))
                    .ifPresent(state -> state.change().ifPresent(change -> step(rider, shell, state, change)));
        }
    }

    /** One tick of the change: slide and make room, run backward, or finish. Morph Part 3 spec §6. */
    private static void step(ServerPlayer rider, Mob shell, MorphState state, MorphState.Change change) {
        ServerLevel level = rider.level();
        int total = ServerConfig.morphChangeTicks();
        int slide = MorphRules.slideTicks(total);
        if (change.reversing()) {
            int tick = change.ticks() - 1;
            if (tick <= 0) {
                change.from()
                        .ifPresentOrElse(entry -> Morphing.restore(rider, entry), () -> Morphing.end(rider, false));
                return;
            }
            resize(shell, MorphRules.slideScale(change.startScale(), tick, slide));
            put(rider, state, new MorphState.Change(tick, change.startScale(), true, change.from()));
            return;
        }
        int tick = change.ticks() + 1;
        if (tick <= slide) {
            resize(shell, MorphRules.slideScale(change.startScale(), tick, slide));
            if (!MorphRoom.clear(level, shell)) {
                rider.sendSystemMessage(
                        Component.translatable(NO_ROOM_KEY, shell.getType().getDescription()));
                put(rider, state, new MorphState.Change(tick, change.startScale(), true, change.from()));
                return;
            }
        } else {
            MorphSmoke.swirl(level, shell);
        }
        if (tick >= total) {
            Shells.clearScale(shell);
            rider.setData(MorphAttachments.MORPH_STATE, new MorphState(state.kind(), Optional.empty()));
        } else {
            put(rider, state, new MorphState.Change(tick, change.startScale(), false, change.from()));
        }
    }

    private static void put(ServerPlayer rider, MorphState state, MorphState.Change change) {
        rider.setData(MorphAttachments.MORPH_STATE, new MorphState(state.kind(), Optional.of(change)));
    }

    /**
     * Sets the shell's scale and, if its position moved, tells the rider. Vanilla shifts every small mob that grows,
     * then puts a cube mob back where it was ({@code AbstractCubeMob.refreshDimensions}), so for a cube mob the shift
     * is called again under vanilla's own conditions. Morph Part 3 spec §6 (D5, D7).
     */
    private static void resize(Mob shell, float scale) {
        EntityDimensions before = shell.getDimensions(shell.getPose());
        Vec3 at = shell.position();
        Shells.setScale(shell, scale);
        EntityDimensions after = shell.getDimensions(shell.getPose());
        boolean grew = after.width() > before.width() || after.height() > before.height();
        if (shell instanceof AbstractCubeMob && grew && after.width() <= 4.0F && after.height() <= 4.0F) {
            shell.fudgePositionAfterSizeChange(before);
        }
        if (!shell.position().equals(at)) {
            Shells.tellRider(shell);
        }
    }
}
