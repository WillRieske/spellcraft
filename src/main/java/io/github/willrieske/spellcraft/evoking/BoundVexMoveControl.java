package io.github.willrieske.spellcraft.evoking;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.phys.Vec3;

/**
 * A Bound Vex's flight: vanilla's {@code Vex.VexMoveControl}, copied because it is private and a Bound Vex is no
 * {@code Vex} (Evoking corrections spec §2.2). Each tick it adds a push toward the wanted point; inside the vex's own
 * size of the point it halves the speed and stops steering.
 *
 * <p>Functional spec §5.7.
 */
final class BoundVexMoveControl extends MoveControl<BoundVex> {
    BoundVexMoveControl(BoundVex vex) {
        super(vex);
    }

    @Override
    public void tick() {
        if (operation != Operation.MOVE_TO) {
            return;
        }
        Vec3 delta = new Vec3(wantedX - mob.getX(), wantedY - mob.getY(), wantedZ - mob.getZ());
        double length = delta.length();
        if (length < mob.getBoundingBox().getSize()) {
            operation = Operation.WAIT;
            mob.setDeltaMovement(mob.getDeltaMovement().scale(0.5));
            return;
        }
        mob.setDeltaMovement(mob.getDeltaMovement().add(delta.scale(speedModifier * 0.05 / length)));
        LivingEntity target = mob.getTarget();
        Vec3 facing =
                target == null ? mob.getDeltaMovement() : target.position().subtract(mob.position());
        mob.setYRot(-((float) Mth.atan2(facing.x, facing.z)) * Mth.RAD_TO_DEG);
        mob.yBodyRot = mob.getYRot();
    }
}
