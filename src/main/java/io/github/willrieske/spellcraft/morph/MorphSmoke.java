package io.github.willrieske.spellcraft.morph;

import io.github.willrieske.spellcraft.config.ServerConfig;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The smoke of changing back and the swirl of changing into a mob: vanilla particles sent from the server, so no new
 * particle type. Morph Part 3 spec §6, §7.
 */
public final class MorphSmoke {
    private static final float CLOUD_RADIUS = 1.5F;
    private static final int BURST = 80;
    private static final double BURST_HEIGHT = 0.9;
    private static final int PORTAL_PER_TICK = 6;
    private static final int ENCHANT_PER_TICK = 4;
    private static final double RING_MARGIN = 0.3;
    private static final double TURN_PER_TICK = 0.35;

    private MorphSmoke() {}

    /**
     * Leaves the smoke of a change back at {@code feet}: an effect cloud with no effects that lays campfire smoke for
     * {@code smokeSeconds}, plus one burst that fills the height of a player at the first moment. Morph Part 3 spec
     * §7.
     *
     * @param level the level
     * @param feet the bottom middle of the place
     */
    public static void cloud(ServerLevel level, Vec3 feet) {
        AreaEffectCloud cloud = new AreaEffectCloud(level, feet.x, feet.y, feet.z);
        cloud.setRadius(CLOUD_RADIUS);
        cloud.setRadiusPerTick(0.0F);
        cloud.setWaitTime(0);
        cloud.setDuration(ServerConfig.morphSmokeTicks());
        cloud.setCustomParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE);
        level.addFreshEntity(cloud);
        level.sendParticles(
                ParticleTypes.CAMPFIRE_COSY_SMOKE, feet.x, feet.y + BURST_HEIGHT, feet.z, BURST, 0.5, 0.6, 0.5, 0.005);
    }

    /**
     * One tick of the swirl around {@code shell}: portal and enchant particles on a turning ring just outside its box,
     * at heights spread over it. Morph Part 3 spec §6.
     *
     * @param level the shell's level
     * @param shell the shell that is changing
     */
    public static void swirl(ServerLevel level, Mob shell) {
        AABB box = shell.getBoundingBox();
        double ring = Math.max(box.getXsize(), box.getZsize()) / 2.0 + RING_MARGIN;
        double turn = shell.tickCount * TURN_PER_TICK;
        for (int i = 0; i < PORTAL_PER_TICK + ENCHANT_PER_TICK; i++) {
            boolean portal = i < PORTAL_PER_TICK;
            double angle = turn + i * (2 * Math.PI / (PORTAL_PER_TICK + ENCHANT_PER_TICK));
            double height = box.minY + box.getYsize() * ((double) i / (PORTAL_PER_TICK + ENCHANT_PER_TICK));
            level.sendParticles(
                    portal ? ParticleTypes.PORTAL : ParticleTypes.ENCHANT,
                    shell.getX() + ring * Math.cos(angle),
                    height,
                    shell.getZ() + ring * Math.sin(angle),
                    1,
                    0.0,
                    0.0,
                    0.0,
                    0.0);
        }
    }
}
