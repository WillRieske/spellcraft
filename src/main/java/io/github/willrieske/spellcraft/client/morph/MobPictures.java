package io.github.willrieske.spellcraft.client.morph;

import com.mojang.logging.LogUtils;
import io.github.willrieske.spellcraft.morph.MorphEntry;
import io.github.willrieske.spellcraft.spell.rules.MorphGrid;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.gui.pip.GuiEntityRenderState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.Level;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/**
 * The grid's mob pictures: each kind's mob built once from the local player's entry (or the kind's default look, for
 * a black shape), never added to the level, and drawn with vanilla's GUI entity drawing. Rebuilt when a new library
 * copy arrives. Morph spec §4.4, §4.5, §15.
 */
final class MobPictures {
    /** The angle the mobs are turned to, so they show a little of their side. */
    private static final float TURN = -0.4F;

    private static final Logger LOGGER = LogUtils.getLogger();

    /**
     * What the picture tool reads: one line for each kind that could not be built or drawn in this run, so that it can
     * fail a run in which a mob fell back to its spawn egg. Nothing else reads it.
     */
    private static final Queue<String> PROBLEMS = new ConcurrentLinkedQueue<>();

    /**
     * The id of every built picture mob: any id but 0, which an entity reads as not yet assigned. All picture mobs share
     * it, so they equal each other ({@code Entity.equals} and {@code hashCode} compare ids): none may be a map key or a
     * set member (the caches here hold them only as values).
     */
    private static final int PICTURE_ID = -1;

    private final Map<EntityType<?>, Optional<LivingEntity>> owned = new HashMap<>();
    private final Map<EntityType<?>, Optional<LivingEntity>> plain = new HashMap<>();
    private final Set<EntityType<?>> undrawable = new HashSet<>();
    /** The kinds and looks whose submit was tried once, so the try is never repeated (cleared with the other caches). */
    private final Set<LookKey> probed = new HashSet<>();
    /** What each picture is sized by, worked out once; empty when nothing could be measured. */
    private final Map<FitKey, Optional<MorphGrid.TurnedFit>> fits = new HashMap<>();

    private int version = -1;

    /**
     * The kinds that could not be built or drawn since the game started, for the picture tool. Morph Part 5 spec §2.3.
     *
     * @return one line for each, in the order they failed
     */
    static List<String> problems() {
        return List.copyOf(PROBLEMS);
    }

    /**
     * The mob to draw for {@code kind}: the entry's exact mob when {@code ownedLook}, else the kind's default look.
     * Null when it cannot be built here (the square then shows the spawn egg, Morph spec §4.4).
     *
     * @param level the client level
     * @param kind the kind
     * @param ownedLook whether to build it from the player's entry
     * @return the mob, or null
     */
    @Nullable
    LivingEntity mob(Level level, EntityType<?> kind, boolean ownedLook) {
        if (version != ClientMorphLibrary.version()) {
            owned.clear();
            plain.clear();
            undrawable.clear();
            probed.clear();
            fits.clear();
            version = ClientMorphLibrary.version();
        }
        Map<EntityType<?>, Optional<LivingEntity>> cache = ownedLook ? owned : plain;
        return cache.computeIfAbsent(kind, key -> Optional.ofNullable(build(level, key, ownedLook)))
                .orElse(null);
    }

    private static @Nullable LivingEntity build(Level level, EntityType<?> kind, boolean ownedLook) {
        MorphEntry entry = ownedLook
                ? ClientMorphLibrary.get(kind).orElse(new MorphEntry(kind, new CompoundTag()))
                : new MorphEntry(kind, new CompoundTag());
        try {
            Mob mob = entry.create(level);
            if (mob != null) {
                // A client level hands out id 0 (real ids come from the spawn packet), and Entity.getId() throws on 0:
                // every living renderer reads it for its item models, so no mob would draw. Morph Part 5 spec §2.3.
                mob.setId(PICTURE_ID);
            }
            if (mob == null) {
                PROBLEMS.add("cannot build a picture of " + kind + ": the entry made no mob");
                LOGGER.warn("Morph Library: cannot build a picture of {}; showing its spawn egg", kind);
            }
            return mob;
        } catch (RuntimeException e) {
            PROBLEMS.add("cannot build a picture of " + kind + ": " + e);
            // A mob that cannot be built on this client shows its spawn egg. The cache holds this null, so this is
            // logged once per kind and library version (both caches are cleared when the version changes).
            LOGGER.warn("Morph Library: cannot build a picture of {}; showing its spawn egg", kind, e);
            return null;
        }
    }

    /**
     * Draws {@code mob} whole inside the box, shrunk to fit by what its model measures (its bounding box when nothing
     * could be measured), lit or in solid black, facing a little to the side as the grid shows it. A mob whose
     * renderer throws is remembered (until a new library copy arrives) and not drawn again, so the caller can show its
     * spawn egg.
     *
     * @param graphics the GUI
     * @param mob the mob
     * @param x0 the box's left
     * @param y0 the box's top
     * @param x1 the box's right
     * @param y1 the box's bottom
     * @param dark true for a black shape
     * @return false when the mob could not be drawn (nothing was drawn)
     */
    boolean draw(GuiGraphicsExtractor graphics, LivingEntity mob, int x0, int y0, int x1, int y1, boolean dark) {
        return drawBody(graphics, mob, x0, y0, x1, y1, dark, 0.0F);
    }

    /**
     * Like {@link #draw}, for a picture the confirm box and the info page turn. Both are sized by what the mob's model
     * measures, so it stays inside the box at every angle.
     *
     * @param graphics the GUI
     * @param mob the mob
     * @param x0 the box's left
     * @param y0 the box's top
     * @param x1 the box's right
     * @param y1 the box's bottom
     * @param turn degrees the whole picture is turned about its upright axis
     * @param dark true for a black shape
     * @return false when the mob could not be drawn (nothing was drawn)
     */
    boolean drawTurning(
            GuiGraphicsExtractor graphics, LivingEntity mob, int x0, int y0, int x1, int y1, float turn, boolean dark) {
        return drawBody(graphics, mob, x0, y0, x1, y1, dark, turn);
    }

    /**
     * Draws a kind in one square of the grid or of a family row: the entry's mob, a black shape for a kind the player does
     * not have, or an owned kind's spawn egg when no mob can be drawn. An unowned one then stays the plain dark square, so
     * the egg's colors do not show what the player has not collected. Morph spec §4.4, §4.5.
     *
     * @param graphics the GUI
     * @param level the client level
     * @param kind the kind
     * @param owned whether the player has it
     * @param x the square's left
     * @param y the square's top
     */
    void drawSquare(GuiGraphicsExtractor graphics, Level level, EntityType<?> kind, boolean owned, int x, int y) {
        LivingEntity mob = mob(level, kind, owned);
        boolean drawn =
                mob != null && draw(graphics, mob, x + 1, y + 1, x + Panels.SQUARE - 2, y + Panels.SQUARE - 2, !owned);
        if (!drawn && owned) {
            SpawnEggItem.byId(kind).ifPresent(egg -> graphics.item(new ItemStack(egg), x + 1, y + 1));
        }
    }

    /**
     * Draws a kind's spawn egg in the middle of a square box, for a picture whose mob cannot be drawn. A kind the player
     * does not have gets nothing, so the egg's colors do not show what was not collected.
     *
     * @param graphics the GUI
     * @param kind the kind
     * @param owned whether the player has it
     * @param x the box's left
     * @param y the box's top
     * @param size the box's side
     */
    void drawEgg(GuiGraphicsExtractor graphics, EntityType<?> kind, boolean owned, int x, int y, int size) {
        if (owned) {
            SpawnEggItem.byId(kind)
                    .ifPresent(egg -> graphics.item(new ItemStack(egg), x + size / 2 - 8, y + size / 2 - 8));
        }
    }

    /** The body of {@link #draw} and {@link #drawTurning}: every picture is sized by the measured model. */
    private boolean drawBody(
            GuiGraphicsExtractor graphics, LivingEntity mob, int x0, int y0, int x1, int y1, boolean dark, float turn) {
        if (undrawable.contains(mob.getType())) {
            return false;
        }
        EntityRenderState state;
        try {
            state = Minecraft.getInstance()
                    .getEntityRenderDispatcher()
                    .getRenderer(mob)
                    .createRenderState(mob, 1.0F);
        } catch (RuntimeException e) {
            undrawable.add(mob.getType());
            PROBLEMS.add("cannot draw " + mob.getType() + ": " + e);
            LOGGER.warn("Morph Library: cannot draw {}; showing its spawn egg", mob.getType(), e);
            return false;
        }
        state.shadowPieces.clear();
        state.outlineColor = 0;
        // A collected mob keeps its visible custom name; its tag would float inside the square, with the identity
        // camera
        // turned to nobody. Morph Part 5 spec §2.3.
        state.nameTag = null;
        state.nameTagAttachment = null;
        state.scoreText = null;
        state.lightCoords = LightCoordsUtil.FULL_BRIGHT;
        if (state instanceof LivingEntityRenderState living) {
            living.bodyRot = 180.0F + TURN * 20.0F;
            living.yRot = TURN * 20.0F;
            living.xRot = 0.0F;
            living.boundingBoxWidth = living.boundingBoxWidth / living.scale;
            living.boundingBoxHeight = living.boundingBoxHeight / living.scale;
            living.scale = 1.0F;
        }
        if (mob instanceof Player && state instanceof HumanoidRenderState humanoid) {
            // A player inside a shell rides it, and a rider is 0.1 wide: draw the standing shape, whatever the
            // player is inside of (Morph Part 3 spec §9).
            EntityDimensions standing = EntityTypes.PLAYER.getDimensions();
            humanoid.boundingBoxWidth = standing.width();
            humanoid.boundingBoxHeight = standing.height();
            humanoid.pose = Pose.STANDING;
            humanoid.isPassenger = false;
            humanoid.isCrouching = false;
            humanoid.isVisuallySwimming = false;
            humanoid.swimAmount = 0.0F;
            humanoid.isFallFlying = false;
            humanoid.isAutoSpinAttack = false;
            humanoid.isUpsideDown = false;
            if (humanoid instanceof AvatarRenderState avatar) {
                avatar.fallFlyingTimeInTicks = 0.0F;
            }
        }
        LookKey look = new LookKey(mob.getType(), isOwnedLook(mob));
        if (probed.add(look) && !submitsWithoutThrowing(mob.getType(), state)) {
            return false;
        }
        float width = state.boundingBoxWidth > 0.0F ? state.boundingBoxWidth : 1.0F;
        float height = state.boundingBoxHeight > 0.0F ? state.boundingBoxHeight : 1.0F;
        float scale = MorphGrid.fitScale(width, height, x1 - x0);
        float centerY = height / 2.0F;
        MorphGrid.TurnedFit fit = turnedFit(look, state, x1 - x0);
        if (fit != null) {
            scale = fit.scale();
            centerY = fit.centerY();
        }
        Quaternionf rotation = new Quaternionf().rotateZ((float) Math.PI).rotateY(turn * Mth.DEG_TO_RAD);
        Vector3f translation = new Vector3f(0.0F, centerY, 0.0F);
        if (dark) {
            graphics.submitPictureInPictureRenderState(new SilhouetteRenderState(new GuiEntityRenderState(
                    state, translation, rotation, null, x0, y0, x1, y1, scale, graphics.peekScissorStack())));
        } else {
            graphics.entity(state, scale, translation, rotation, null, x0, y0, x1, y1);
        }
        return true;
    }

    /** Whether {@code mob} is the one built from the player's entry. Identity, as picture mobs all equal each other. */
    @SuppressWarnings("ReferenceEquality")
    private boolean isOwnedLook(LivingEntity mob) {
        Optional<LivingEntity> entry = owned.get(mob.getType());
        return entry != null && entry.isPresent() && entry.get() == mob;
    }

    /**
     * Tries a kind's renderer once, as the first time the kind is drawn: {@link ModelExtents#measure} submits the state
     * through the same dispatcher call the GUI's entity drawing makes ({@code GuiEntityRenderer.renderToTexture}), with a
     * collector that draws nothing. The real submit runs later in the render pass, where vanilla turns a throw into a
     * crash report, so a renderer that throws must be found here. A throwing kind becomes undrawable (one warning), and
     * the caller shows its spawn egg. Morph Part 5 spec §2.3.
     */
    private boolean submitsWithoutThrowing(EntityType<?> kind, EntityRenderState state) {
        try {
            ModelExtents.measure(Minecraft.getInstance().getEntityRenderDispatcher(), state);
            return true;
        } catch (RuntimeException e) {
            undrawable.add(kind);
            PROBLEMS.add("cannot draw " + kind + ": " + e);
            LOGGER.warn("Morph Library: cannot draw {}; showing its spawn egg", kind, e);
            return false;
        }
    }

    /**
     * The scale and middle that keep the kind's model inside a box at every angle of a turn, from what the model
     * measures (once per look, box size and library version, so the size is the same in every frame, and a kind that
     * cannot be measured costs one log line, not one exception a frame). Null when nothing could be measured, or the
     * measuring threw: the caller then keeps the grid's fit, and the mob is still drawn.
     */
    private MorphGrid.@Nullable TurnedFit turnedFit(LookKey look, EntityRenderState state, int box) {
        return fits.computeIfAbsent(
                        new FitKey(look, box), key -> Optional.ofNullable(measureFit(look.kind(), state, box)))
                .orElse(null);
    }

    /** Measures {@code kind}'s model and sizes it for {@code box}, or logs why it could not and answers null. */
    private static MorphGrid.@Nullable TurnedFit measureFit(EntityType<?> kind, EntityRenderState state, int box) {
        return ModelExtents.measureAndFit(
                Minecraft.getInstance().getEntityRenderDispatcher(),
                state,
                kind,
                "the Morph Library",
                reach -> MorphGrid.turnedFit(reach.radius(), reach.lowest(), reach.highest(), box));
    }

    /** A kind as drawn: from the player's entry ({@code owned}) or in its default look. A baby differs from an adult. */
    private record LookKey(EntityType<?> kind, boolean owned) {}

    /** One cached fit: the look and the box it was sized for. */
    private record FitKey(LookKey look, int box) {}
}
