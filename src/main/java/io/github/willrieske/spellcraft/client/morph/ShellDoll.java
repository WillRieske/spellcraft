package io.github.willrieske.spellcraft.client.morph;

import com.mojang.logging.LogUtils;
import io.github.willrieske.spellcraft.client.morph.ShellGearDrawing.Guard;
import io.github.willrieske.spellcraft.morph.ExtraGearContainer;
import io.github.willrieske.spellcraft.morph.Shells;
import io.github.willrieske.spellcraft.spell.rules.MorphGrid;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.social.EntityPortraitWidget;
import net.minecraft.client.renderer.entity.state.EnderDragonRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.DragonFlightHistory;
import net.minecraft.world.inventory.Slot;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/**
 * What the survival and creative inventory screens draw for a player inside a shell: the shell in place of the player
 * doll, and a frame behind each extra gear slot the shape has. The doll is a drawing state of the shell made for this
 * picture alone ({@code createRenderState} builds a new one every call), so neither the shell nor a state the world
 * draws in the same frame is touched; the gear shows on it because the gear's render-state modifier runs for it as for
 * any state of a shell. The world's hiding of the shell in first person works on the world's list of states and does
 * not reach this picture. A failure while the picture is built and handed to the GUI falls back to vanilla's doll; a
 * throw while the picture is rendered into its texture later, after {@link #draw} has returned, is not caught (vanilla's
 * own doll has the same gap). No tester has judged the numbers in play yet. Morph
 * Part 4 spec §7.
 */
public final class ShellDoll {
    private static final Logger LOGGER = LogUtils.getLogger();

    /** Vanilla's slot frame, as {@code HorseInventoryScreen} names it. */
    private static final Identifier SLOT_SPRITE = Identifier.withDefaultNamespace("container/slot");

    /** Vanilla's follow-the-mouse offset, used when nothing could be measured, and the turning rate of a doll. */
    private static final float OFFSET_Y = 0.0625F;

    private static final float ROTATION_SCALE = 0.025F;

    /** The kinds whose picture threw; replaced when the client reloads, which gives a failed kind a fresh chance. */
    private static Guard<EntityType<?>> guard = newGuard();

    /** What each shape's picture is sized and placed by, for a box; worked out once, so it is the same in every frame. */
    private static final DollFits<EntityType<?>> FITS = new DollFits<>();

    /** The gear drawing of the reload the guard and the sizes belong to. */
    private static @Nullable ShellGearDrawing reload;

    private ShellDoll() {}

    private static Guard<EntityType<?>> newGuard() {
        return new Guard<>((kind, e) -> LOGGER.error(
                "Morph: drawing the {} shell in the inventory failed; vanilla's doll is drawn from now on",
                BuiltInRegistries.ENTITY_TYPE.getKey(kind),
                e));
    }

    /** A resource reload makes a new {@link ShellGearDrawing}; that is the cue to forget failures and sizes. */
    private static void forgetOnReload() {
        ShellGearDrawing now = ShellGearDrawing.current();
        if (now != reload) {
            reload = now;
            guard = newGuard();
            FITS.clear();
        }
    }

    /**
     * Draws the shell the local player sits in, as the doll, as vanilla's {@code extractRenderState} in
     * {@code EntityPortraitWidget} draws an entity, with the same turning to the mouse.
     *
     * @param graphics the GUI
     * @param x0 the doll box's left
     * @param y0 the doll box's top
     * @param x1 the doll box's right
     * @param y1 the doll box's bottom
     * @return false when nothing was drawn (the player is in no shell, or drawing the shell failed), so the caller draws
     *     vanilla's doll
     */
    public static boolean draw(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1) {
        Minecraft minecraft = Minecraft.getInstance();
        Mob shell = minecraft.player == null ? null : Shells.shellOf(minecraft.player);
        if (shell == null) {
            return false;
        }
        forgetOnReload();
        boolean[] drawn = {false};
        guard.run(shell.getType(), () -> {
            EntityRenderState state =
                    minecraft.getEntityRenderDispatcher().getRenderer(shell).createRenderState(shell, 1.0F);
            state.shadowPieces.clear();
            state.outlineColor = 0;
            state.lightCoords = LightCoordsUtil.FULL_BRIGHT;
            state.nameTag = null;
            state.scoreText = null;
            float rawWidth = state.boundingBoxWidth;
            float rawHeight = state.boundingBoxHeight;
            if (state instanceof LivingEntityRenderState living) {
                // As vanilla's extractRenderState: the doll is drawn at scale 1, so the box and eye are scaled down
                living.boundingBoxWidth = living.boundingBoxWidth / living.scale;
                living.boundingBoxHeight = living.boundingBoxHeight / living.scale;
                living.eyeHeight = living.eyeHeight / living.scale;
                living.scale = 1.0F;
            }
            if (state instanceof EnderDragonRenderState dragon) {
                faceViewer(dragon, graphics.mouseX(), (x0 + x1) / 2.0F);
            }
            DollFits.Fit fit = fit(shell.getType(), state, rawWidth, rawHeight, x1 - x0, y1 - y0);
            EntityPortraitWidget.extractEntityInInventoryFollowsMouse(
                    graphics, x0, y0, x1, y1, fit.size(), fit.offsetY(), ROTATION_SCALE, state);
            drawn[0] = true;
        });
        return drawn[0];
    }

    /**
     * What both inventory screens do in place of vanilla's doll: the frames behind the extra slots, then the shell, and
     * vanilla's own doll when the shell cannot be drawn.
     *
     * @param graphics the GUI
     * @param screen the open inventory screen
     * @param x0 the doll box's left
     * @param y0 the doll box's top
     * @param x1 the doll box's right
     * @param y1 the doll box's bottom
     * @param vanilla draws vanilla's doll
     */
    public static void drawPicture(
            GuiGraphicsExtractor graphics,
            AbstractContainerScreen<?> screen,
            int x0,
            int y0,
            int x1,
            int y1,
            Runnable vanilla) {
        drawFrames(graphics, screen.getMenu().slots, screen.leftPos, screen.topPos);
        if (!draw(graphics, x0, y0, x1, y1)) {
            vanilla.run();
        }
    }

    /**
     * Turns a dragon's drawing state to face the viewer and follow the mouse. Vanilla turns only living states, and
     * a dragon's facing comes from its flight history, so every sample of the history gets the yaw and the healing
     * beam is left out. The state is the picture's own.
     */
    private static void faceViewer(EnderDragonRenderState dragon, int mouseX, float center) {
        DragonFlightHistory facing = new DragonFlightHistory();
        facing.record(0.0, MorphGrid.dragonYaw(center, mouseX));
        dragon.flightHistory.copyFrom(facing);
        dragon.beamOffset = null;
    }

    /**
     * The doll's size, in pixels a block, and its vertical offset: what the model measures, turned about its upright
     * axis, fits the box and has its middle at the box's middle, else the mob's own box does and vanilla's offset
     * stays. Kept per shape and box, so the picture does not change from frame to frame.
     */
    private static DollFits.Fit fit(
            EntityType<?> kind, EntityRenderState state, float rawWidth, float rawHeight, int width, int height) {
        boolean baby = state instanceof LivingEntityRenderState living && living.isBaby;
        DollFits.Key<EntityType<?>> key = new DollFits.Key<>(
                kind, baby, rawWidth, rawHeight, state.boundingBoxWidth, state.boundingBoxHeight, width, height);
        return FITS.fit(
                key,
                () -> measured(kind, state, width, height)
                        .orElseGet(() -> new DollFits.Fit(
                                MorphGrid.dollBoxScale(state.boundingBoxWidth, state.boundingBoxHeight, width, height),
                                OFFSET_Y)));
    }

    private static Optional<DollFits.Fit> measured(EntityType<?> kind, EntityRenderState state, int width, int height) {
        if (state instanceof LivingEntityRenderState living) {
            // A neutral look, as the picture is drawn: the mouse sets these when it is drawn, and a phantom that looks
            // down must not be measured differently from how it is drawn.
            living.xRot = 0.0F;
            living.yRot = 0.0F;
            living.bodyRot = 180.0F;
        }
        return Optional.ofNullable(ModelExtents.measureAndFit(
                Minecraft.getInstance().getEntityRenderDispatcher(),
                state,
                kind,
                "the inventory",
                reach -> new DollFits.Fit(
                        MorphGrid.dollMeasuredScale(reach.radius(), reach.lowest(), reach.highest(), width, height),
                        MorphGrid.dollOffsetY(reach.lowest(), reach.highest(), state.boundingBoxHeight))));
    }

    /**
     * Whether a slot gets a frame: it is one of the player's extra gear slots and the shape has it now. An inactive
     * slot has no frame, and the slot widget shows no highlight, tooltip or empty-slot icon for it either (it checks
     * {@code isActive} first). The creative screen's wrapper passes its target's container on, so it counts too.
     *
     * @param slot a slot of the open menu
     * @return true if a frame is drawn behind it
     */
    public static boolean framed(Slot slot) {
        return slot.container instanceof ExtraGearContainer && slot.isActive();
    }

    /**
     * Draws a frame behind every slot that {@link #framed} says. The frame is vanilla's own, one pixel larger than the
     * slot on every side.
     *
     * @param graphics the GUI
     * @param slots the open menu's slots
     * @param left the panel's left edge
     * @param top the panel's top edge
     */
    public static void drawFrames(GuiGraphicsExtractor graphics, List<Slot> slots, int left, int top) {
        for (Slot slot : slots) {
            if (framed(slot)) {
                graphics.blitSprite(GuiPipeline.TEXTURED, SLOT_SPRITE, left + slot.x - 1, top + slot.y - 1, 18, 18);
            }
        }
    }
}
