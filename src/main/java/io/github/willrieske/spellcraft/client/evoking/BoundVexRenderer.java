package io.github.willrieske.spellcraft.client.evoking;

import io.github.willrieske.spellcraft.evoking.BoundVex;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.monster.vex.VexModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.VexRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * A Bound Vex's renderer: vanilla's {@code VexRenderer} repeated for a class that is no {@code Vex} (Evoking
 * corrections spec §2.7), plus the armor layer (Evoking II Part 3 spec §6): a Bound Vex wears the helmet, chestplate
 * and leggings it was given. A Caster also wears the robe layer and raises its arms while casting ({@link
 * BoundVexModel}; Parts 6-7 spec §6.3-§6.4). Its two textures, held items and shadow are vanilla's.
 *
 * <p>Functional spec §8.11, §12.1, §12.5.
 */
public final class BoundVexRenderer extends MobRenderer<BoundVex, VexRenderState, VexModel> {
    /** Vanilla's vex texture. */
    private static final Identifier TEXTURE = Identifier.withDefaultNamespace("textures/entity/illager/vex.png");

    /** Vanilla's charging texture. */
    private static final Identifier CHARGING_TEXTURE =
            Identifier.withDefaultNamespace("textures/entity/illager/vex_charging.png");

    /** Vanilla's shadow radius for a vex. */
    private static final float SHADOW_RADIUS = 0.3F;

    /**
     * Builds the renderer with the casting-pose model and adds the robe and armor layers.
     *
     * @param context the renderer provider's context
     */
    public BoundVexRenderer(EntityRendererProvider.Context context) {
        super(context, new BoundVexModel(context.bakeLayer(ModelLayers.VEX)), SHADOW_RADIUS);
        addLayer(new ItemInHandLayer<>(this));
        addLayer(new BoundVexRobeLayer(this));
        addLayer(new BoundVexArmorLayer(this, context));
    }

    /** Full block light, as vanilla's vex. */
    @Override
    protected int getBlockLightLevel(BoundVex entity, BlockPos pos) {
        return 15;
    }

    @Override
    public Identifier getTextureLocation(VexRenderState state) {
        return state.isCharging ? CHARGING_TEXTURE : TEXTURE;
    }

    @Override
    public VexRenderState createRenderState() {
        return new BoundVexRenderState();
    }

    /**
     * Vanilla's vex extraction (the held items and the charging flag), then the Caster flags and the three armor pieces
     * (copies, as vanilla's humanoid extraction makes them).
     */
    @Override
    public void extractRenderState(BoundVex entity, VexRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        ArmedEntityRenderState.extractArmedEntityRenderState(entity, state, itemModelResolver, partialTicks);
        state.isCharging = entity.isCharging();
        // Always true: createRenderState above makes every state this renderer extracts into. The pattern keeps the
        // cast safe without a branch that does anything else.
        if (state instanceof BoundVexRenderState gear) {
            gear.caster = entity.isCaster();
            gear.casting = CastingState.of(entity).isPresent();
            gear.headArmor = renderable(entity, EquipmentSlot.HEAD);
            gear.chestArmor = renderable(entity, EquipmentSlot.CHEST);
            gear.legsArmor = renderable(entity, EquipmentSlot.LEGS);
        }
    }

    /** The piece worn in {@code slot} when it has an armor model for that slot, else empty (as vanilla's humanoids). */
    private static ItemStack renderable(LivingEntity entity, EquipmentSlot slot) {
        ItemStack stack = entity.getItemBySlot(slot);
        return HumanoidArmorLayer.shouldRender(stack, slot) ? stack.copy() : ItemStack.EMPTY;
    }
}
