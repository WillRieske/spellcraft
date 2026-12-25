package io.github.willrieske.spellcraft.client.morph;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import com.mojang.math.Axis;
import io.github.willrieske.spellcraft.client.morph.GearAnchors.Anchor;
import io.github.willrieske.spellcraft.client.morph.KindFits.Outfit;
import io.github.willrieske.spellcraft.spell.rules.ArmorFit;
import io.github.willrieske.spellcraft.spell.rules.ArmorFit.Box;
import io.github.willrieske.spellcraft.spell.rules.ArmorFit.Piece;
import io.github.willrieske.spellcraft.spell.rules.ArmorFit.Placement;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.state.EnderDragonRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.IllagerRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.PandaRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.monster.illager.AbstractIllager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Draws a shell's armor and held items, for {@link ShellGearLayer} and for the ender dragon's Mixin. One instance per
 * client reload ({@link #create}); it owns the armor models and the measured anchors of every model it has drawn.
 *
 * <p>Everything is drawn into a pose stack of its own, copied from the one it is given, so a throw cannot leave
 * vanilla's stack unbalanced; and every draw runs inside {@link #guarded}: a kind whose drawing threw is drawn
 * without gear from then on, with one log line. No tester has judged the numbers in play yet. Morph Part 4
 * spec §6.
 */
public final class ShellGearDrawing {
    private static final Logger LOGGER = LogUtils.getLogger();

    /**
     * The kinds whose drawing threw. The modifier, the layer and the dragon Mixin all go through the static methods
     * below, so they share this one. {@link #create} replaces it: a client reload gives a failed kind a fresh chance.
     */
    private static Guard<EntityType<?>> guard = newGuard();

    /** The drawing of the current reload; written and read on the render thread. */
    private static @Nullable ShellGearDrawing current;

    /** Hand and held-item turns of {@code ItemInHandLayer}, in pixels: a baby's and an adult's. */
    private static final float[] HAND_ADULT = {1.0F, 2.0F, -10.0F};

    private static final float[] HAND_BABY = {0.0F, 1.0F, -4.5F};

    private static final float PIXEL = 1.0F / 16.0F;

    private final ArmorModelSet<HumanoidModel<HumanoidRenderState>> armorModels;
    private final EquipmentLayerRenderer equipmentRenderer;

    /** The state every armor model is set up with: the armor is posed by the mob's part, not by a humanoid state. */
    private final HumanoidRenderState neutralState = new HumanoidRenderState();

    /** The measured anchors by model root; the adult and the baby model are different roots. */
    private final Map<ModelPart, Optional<GearAnchors>> anchors = new WeakHashMap<>();

    /** The kinds a model of which could not be measured, so that the log says so once for each; render thread only. */
    private final Set<EntityType<?>> unmeasured = new HashSet<>();

    /**
     * Remembers the kinds whose drawing failed, and says so once for each.
     *
     * @param <K> the kind
     */
    static final class Guard<K> {
        private final Set<K> off = ConcurrentHashMap.newKeySet();
        private final BiConsumer<K, Throwable> onFirstFailure;

        /**
         * Builds a guard.
         *
         * @param onFirstFailure told once for each kind, with what was thrown
         */
        Guard(BiConsumer<K, Throwable> onFirstFailure) {
            this.onFirstFailure = onFirstFailure;
        }

        /**
         * Runs the drawing unless the kind has failed before; a failure (a runtime exception, or a linkage error from
         * a Minecraft method that moved) turns the kind off and is logged the first time only.
         *
         * @param kind the kind
         * @param drawing the drawing
         */
        void run(K kind, Runnable drawing) {
            if (off.contains(kind)) {
                return;
            }
            try {
                drawing.run();
            } catch (RuntimeException | LinkageError e) {
                if (off.add(kind)) {
                    onFirstFailure.accept(kind, e);
                }
            }
        }

        /**
         * Whether the kind has failed.
         *
         * @param kind the kind
         * @return true if it is drawn without gear now
         */
        boolean isOff(K kind) {
            return off.contains(kind);
        }
    }

    private static Guard<EntityType<?>> newGuard() {
        return new Guard<>((kind, e) -> LOGGER.error(
                "Morph: drawing the gear of a {} shell failed; it is drawn without gear from now on",
                BuiltInRegistries.ENTITY_TYPE.getKey(kind),
                e));
    }

    /**
     * Builds the drawing from the renderers' context (the zombie's armor models, as {@code ZombieRenderer} and
     * {@link io.github.willrieske.spellcraft.client.evoking.BoundVexArmorLayer} bake them; the sleeves and trouser
     * legs have nothing to follow, so they are hidden), makes it the current one, and clears the kinds that failed.
     *
     * @param context the renderer provider's context
     * @return the new drawing
     */
    public static ShellGearDrawing create(EntityRendererProvider.Context context) {
        current = null; // a failure below leaves no drawing, not the last reload's
        ArmorModelSet<HumanoidModel<HumanoidRenderState>> models = ArmorModelSet.bake(
                ModelLayers.ZOMBIE_ARMOR, context.getModelSet(), part -> new HumanoidModel<HumanoidRenderState>(part));
        models.chest().leftArm.visible = false;
        models.chest().rightArm.visible = false;
        models.legs().leftLeg.visible = false;
        models.legs().rightLeg.visible = false;
        ShellGearDrawing drawing = new ShellGearDrawing(models, context.getEquipmentRenderer());
        current = drawing;
        guard = newGuard(); // a reload gives a failed kind a fresh chance
        return drawing;
    }

    /**
     * Builds a drawing.
     *
     * @param armorModels the humanoid armor models, one per slot
     * @param equipmentRenderer vanilla's renderer of armor layers (trims, dye and glint are its work)
     */
    public ShellGearDrawing(
            ArmorModelSet<HumanoidModel<HumanoidRenderState>> armorModels, EquipmentLayerRenderer equipmentRenderer) {
        this.armorModels = armorModels;
        this.equipmentRenderer = equipmentRenderer;
    }

    /**
     * The drawing of this reload, for the ender dragon's Mixin.
     *
     * @return the drawing, or null before the layers were added
     */
    public static @Nullable ShellGearDrawing current() {
        return current;
    }

    /**
     * Runs a drawing or an extraction for a kind, unless that kind failed before.
     *
     * @param kind the shell's kind
     * @param drawing what to do
     */
    public static void guarded(EntityType<?> kind, Runnable drawing) {
        guard.run(kind, drawing);
    }

    /**
     * Whether a kind failed and is drawn without gear now.
     *
     * @param kind the shell's kind
     * @return true if it failed
     */
    public static boolean isOff(EntityType<?> kind) {
        return guard.isOff(kind);
    }

    /**
     * Draws a living shell's gear. Call it from a layer, with the model posed.
     *
     * @param gear the shell's gear
     * @param state the shell's drawing state
     * @param model the model drawn at this moment (a baby has another)
     * @param armor whether to draw armor: false when the renderer has vanilla's armor layer
     * @param rule how the held item is shown
     * @param at the layer's pose stack, which is only read
     * @param collector the collector the layer was given
     */
    public void draw(
            ShellGearState gear,
            EntityRenderState state,
            Model<?> model,
            boolean armor,
            HeldRule rule,
            PoseStack at,
            SubmitNodeCollector collector) {
        guarded(gear.kind(), () -> {
            PoseStack own = copyOf(at);
            drawOn(gear, state, model, armor, rule, own, collector);
        });
    }

    /**
     * Draws the ender dragon's gear, from its Mixin: it poses the model itself first, because the dragon's model is
     * posed at draw time, not before.
     *
     * @param state the dragon's drawing state
     * @param model the dragon's model
     * @param at the renderer's pose stack inside the model's pose, which is only read
     * @param collector the collector the renderer was given
     */
    public static void drawDragon(
            EnderDragonRenderState state,
            net.minecraft.client.model.monster.dragon.EnderDragonModel model,
            PoseStack at,
            SubmitNodeCollector collector) {
        ShellGearState gear = state.getRenderData(ShellGearState.KEY);
        ShellGearDrawing drawing = current;
        if (gear == null || drawing == null || !gear.kind().equals(state.entityType)) {
            return;
        }
        guarded(gear.kind(), () -> {
            model.setupAnim(state);
            drawing.drawOn(gear, state, model, true, HeldRule.MOUTH, copyOf(at), collector);
        });
    }

    private static PoseStack copyOf(PoseStack at) {
        PoseStack own = new PoseStack();
        own.last().set(at.last());
        return own;
    }

    private void drawOn(
            ShellGearState gear,
            EntityRenderState state,
            Model<?> model,
            boolean armor,
            HeldRule rule,
            PoseStack own,
            SubmitNodeCollector collector) {
        ModelPart root = model.root();
        GearAnchors measured =
                anchors.computeIfAbsent(root, ShellGearDrawing::measure).orElse(null);
        if (measured == null) {
            if (unmeasured.add(gear.kind())) {
                LOGGER.warn(
                        "Morph: the model of a {} shell has no cube to measure; it is drawn without gear",
                        BuiltInRegistries.ENTITY_TYPE.getKey(gear.kind()));
            }
            return;
        }
        Outfit outfit = KindFits.outfit(gear.kind(), measured, gear.woolly());
        if (armor) {
            drawArmor(gear, outfit, root, state, own, collector);
        }
        drawHeld(gear, outfit, model, state, rule, own, collector);
    }

    private static Optional<GearAnchors> measure(ModelPart root) {
        return Optional.ofNullable(GearAnchors.of(root));
    }

    // ---- armor -------------------------------------------------------------------------------------------------

    private void drawArmor(
            ShellGearState gear,
            Outfit outfit,
            ModelPart root,
            EntityRenderState state,
            PoseStack own,
            SubmitNodeCollector collector) {
        // The order of HumanoidArmorLayer.submit: chest, legs, (feet are not drawn), head.
        piece(
                gear.chest(),
                EquipmentSlot.CHEST,
                Piece.CHESTPLATE,
                outfit.chest(),
                outfit.chestShare(),
                root,
                state,
                own,
                collector);
        piece(gear.legs(), EquipmentSlot.LEGS, Piece.LEGGINGS, outfit.legs(), 1.0F, root, state, own, collector);
        piece(gear.head(), EquipmentSlot.HEAD, Piece.HELMET, outfit.head(), 1.0F, root, state, own, collector);
        if (outfit.rightHead() != null) {
            piece(
                    gear.rightHelmet(),
                    EquipmentSlot.HEAD,
                    Piece.HELMET,
                    outfit.rightHead(),
                    1.0F,
                    root,
                    state,
                    own,
                    collector);
        }
        if (outfit.leftHead() != null) {
            piece(
                    gear.leftHelmet(),
                    EquipmentSlot.HEAD,
                    Piece.HELMET,
                    outfit.leftHead(),
                    1.0F,
                    root,
                    state,
                    own,
                    collector);
        }
    }

    /** One piece: only when it is armor for that slot, as {@code HumanoidArmorLayer.shouldRender} says. */
    private void piece(
            ItemStack stack,
            EquipmentSlot slot,
            Piece piece,
            Anchor anchor,
            float share,
            ModelPart root,
            EntityRenderState state,
            PoseStack own,
            SubmitNodeCollector collector) {
        if (!HumanoidArmorLayer.shouldRender(stack, slot)) {
            return;
        }
        Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
        if (equippable == null) {
            return;
        }
        // Babies wear the adult armor models and the adult armor texture, fitted (spec §6).
        EquipmentClientInfo.LayerType layerType = slot == EquipmentSlot.LEGS
                ? EquipmentClientInfo.LayerType.HUMANOID_LEGGINGS
                : EquipmentClientInfo.LayerType.HUMANOID;
        own.pushPose();
        placeArmor(own, root, anchor, piece, share);
        equipmentRenderer.renderLayers(
                layerType,
                equippable.assetId().orElseThrow(),
                armorModels.get(slot),
                neutralState,
                stack,
                own,
                collector,
                state.lightCoords,
                state.outlineColor);
        own.popPose();
    }

    /**
     * Moves a pose stack to where an armor piece is drawn: into the part, then the fit's shift (pixels), its turn when
     * it lies, and its scale, in that order, so that each corner of the piece's cube lands on the matching corner of the
     * part's box grown by the piece's padding. It pushes nothing: the caller pushes and pops.
     *
     * @param stack the pose stack
     * @param root the root of the model the anchor was measured on
     * @param anchor the part the piece covers
     * @param piece the piece
     * @param share the part of the part's length covered, above 0 and at most 1
     */
    public static void placeArmor(PoseStack stack, ModelPart root, Anchor anchor, Piece piece, float share) {
        anchor.enter(root, stack);
        Placement at = ArmorFit.fit(anchor.box(), piece, share, anchor.mayLie());
        stack.translate(at.shiftX() * PIXEL, at.shiftY() * PIXEL, at.shiftZ() * PIXEL);
        if (at.lying()) {
            stack.rotateDegrees(Axis.XP, 90.0F);
        }
        stack.scale(at.scaleX(), at.scaleY(), at.scaleZ());
    }

    // ---- held items --------------------------------------------------------------------------------------------

    private void drawHeld(
            ShellGearState gear,
            Outfit outfit,
            Model<?> model,
            EntityRenderState state,
            HeldRule rule,
            PoseStack own,
            SubmitNodeCollector collector) {
        switch (rule) {
            case VANILLA -> {}
            case ARMS -> {
                drawInHand(gear.right(), HumanoidArm.RIGHT, model, state, own, collector);
                drawInHand(gear.left(), HumanoidArm.LEFT, model, state, own, collector);
            }
            case MOUTH -> atMouth(gear.mouth(), outfit, model.root(), state, own, collector);
            case HIDDEN_AT_TIMES -> {
                if (state instanceof LivingEntityRenderState living && HeldRule.hiddenNow(living)) {
                    if (state instanceof PandaRenderState) {
                        atMouth(gear.mouth(), outfit, model.root(), state, own, collector);
                    } else if (state instanceof IllagerRenderState illager
                            && illager.armPose == AbstractIllager.IllagerArmPose.CROSSED) {
                        // Only while the arms are crossed: an illager in another pose (spellcasting, celebrating,
                        // attacking) has its arms up or out, and an item at the crossed-arms spot would float.
                        atCrossedArms(gear.mouth(), model.root(), state, own, collector);
                    }
                }
            }
        }
    }

    /**
     * An item in a hand, as {@code ItemInHandLayer.submitArmWithItem} places it: to the hand by the model, then its
     * turns and shift (without the spear and use-item animations, which a shell never shows).
     */
    @SuppressWarnings({"unchecked", "rawtypes"}) // the model's own state type is the one the layer was given
    private static void drawInHand(
            ItemStackRenderState item,
            HumanoidArm arm,
            Model<?> model,
            EntityRenderState state,
            PoseStack own,
            SubmitNodeCollector collector) {
        // The rule was chosen from the first model drawn; a kind whose baby model has no arms draws nothing here.
        if (item.isEmpty() || !(model instanceof ArmedModel armed)) {
            return;
        }
        own.pushPose();
        armed.translateToHand(state, arm, own);
        own.rotateDegrees(Axis.XP, -90.0F);
        own.rotateDegrees(Axis.YP, 180.0F);
        boolean baby = state instanceof LivingEntityRenderState living && living.isBaby;
        float[] offset = baby ? HAND_BABY : HAND_ADULT;
        own.translate((arm == HumanoidArm.LEFT ? -1 : 1) * offset[0] * PIXEL, offset[1] * PIXEL, offset[2] * PIXEL);
        item.submit(own, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        own.popPose();
    }

    /** The main-hand item at the mouth anchor ({@link #placeMouth}). */
    private static void atMouth(
            ItemStackRenderState item,
            Outfit outfit,
            ModelPart root,
            EntityRenderState state,
            PoseStack own,
            SubmitNodeCollector collector) {
        if (item.isEmpty()) {
            return;
        }
        own.pushPose();
        placeMouth(own, root, outfit.mouth());
        item.submit(own, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        own.popPose();
    }

    /**
     * Moves a pose stack to a held item's place at a part: into the part, to the middle of the box's bottom front edge
     * (middle x, largest y, smallest z), turned +90 degrees about x as {@code FoxHeldItemLayer} turns its item, and
     * scaled by {@link ArmorFit#itemScale}. It pushes nothing.
     *
     * @param stack the pose stack
     * @param root the root of the model the anchor was measured on
     * @param mouth the part and its box
     */
    public static void placeMouth(PoseStack stack, ModelPart root, Anchor mouth) {
        mouth.enter(root, stack);
        Box box = mouth.box();
        stack.translate((box.minX() + box.maxX()) / 2.0F * PIXEL, box.maxY() * PIXEL, box.minZ() * PIXEL);
        stack.rotateDegrees(Axis.XP, 90.0F);
        float scale = ArmorFit.itemScale(box);
        stack.scale(scale, scale, scale);
    }

    /**
     * An illager's item at its crossed arms: the root and the {@code arms} part as {@code translateToArms} does, then
     * the four steps of {@code CrossedArmsItemLayer.applyTranslation} (that method is protected and made for villager
     * models, which an illager's is not), and the item as that layer draws it.
     */
    private static void atCrossedArms(
            ItemStackRenderState item,
            ModelPart root,
            EntityRenderState state,
            PoseStack own,
            SubmitNodeCollector collector) {
        if (item.isEmpty() || !root.hasChild("arms")) { // a modded illager may lay its parts out otherwise
            return;
        }
        own.pushPose();
        root.translateAndRotate(own);
        root.getChild("arms").translateAndRotate(own);
        own.rotate(Axis.XP, 0.75F);
        own.scale(1.07F, 1.07F, 1.07F);
        own.translate(0.0F, 0.13F, -0.34F);
        own.rotate(Axis.XP, (float) Math.PI);
        item.submit(own, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        own.popPose();
    }
}
