package io.github.willrieske.spellcraft.morph;

import io.github.willrieske.spellcraft.Spellcraft;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Potion effects between a shell and its rider, both ways: an effect given to the shell lands on the rider, the rider
 * refuses what the shell's kind is immune to, healing and harming follow the shell's kind, and the effects that change
 * what only the shell does (speed, breathing, being seen) are copied to the shell. Morph spec §6.19; Morph Part 3 spec
 * D3, D9.
 */
@EventBusSubscriber(modid = Spellcraft.MODID)
public final class ShellEffects {
    /**
     * The effects copied from a rider to its shell, because only the shell moves, breathes and is seen
     * ({@code data/spellcraft/tags/mob_effect/shared_with_shell.json}). Morph Part 3 spec D9.
     */
    private static final TagKey<MobEffect> SHARED =
            TagKey.create(Registries.MOB_EFFECT, Spellcraft.id("shared_with_shell"));

    /**
     * True while {@link #share} writes a copy onto a shell, so {@link #onApplicable} lets that copy land. Server thread
     * only, like {@code Shells.releasing}: the static is shared by every level and is safe because both the writing and
     * the event run on the server thread.
     */
    private static boolean sharing;

    /**
     * The shell that is ticking right now, else null: the heal a mob gives itself in its own tick (an allay's, every
     * half second) is dropped, and a heal from outside is passed to the rider. Set in {@link #onShellTickStart}, cleared
     * in {@link #onShellTickEnd}. Server thread only: both handlers return on the client side, or an integrated
     * server's client thread would clear it in the middle of the server's tick.
     */
    private static @Nullable LivingEntity ticking;

    private ShellEffects() {}

    /**
     * Whether a potion effect may land on {@code entity}. An effect given to a shell is given to its rider instead (and
     * refused for the shell); the rider refuses an effect the shell's kind is immune to. The copy {@link #share} writes
     * is let through. Server only: the rider's client posts the event too, when it is sent the copies. Morph spec
     * §6.19.
     *
     * @param event an effect about to be applied to any living entity
     */
    @SubscribeEvent
    @SuppressWarnings(
            "deprecation") // CommonHooks.canMobEffectBeApplied would post Applicable for the shell, which ShellEffects
    // hands to the rider
    public static void onApplicable(MobEffectEvent.Applicable event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide() || sharing) {
            return;
        }
        if (Shells.riderOf(entity) instanceof ServerPlayer rider) {
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
            rider.addEffect(new MobEffectInstance(event.getEffectInstance()), event.getEffectSource());
        } else if (entity instanceof Player player) {
            Mob shell = Shells.shellOf(player);
            if (shell != null && !shell.canBeAffected(event.getEffectInstance())) {
                event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
            }
        }
    }

    /**
     * Keeps the shared effects of a rider on its shell, at the end of the rider's tick (which comes right after its
     * shell's, so a copy is at most a tick late). Morph Part 3 spec D9.
     *
     * @param event the end of any entity's tick
     */
    @SubscribeEvent
    public static void onRiderTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer rider) {
            Mob shell = Shells.shellOf(rider);
            if (shell != null) {
                share(rider, shell);
            }
        }
    }

    /**
     * Copies the shared effects of a rider to its shell and takes back the ones that ended. A copy is written only when
     * the shell lacks the effect or has another strength, lasts for ever and shows no particles. It is written with
     * {@code forceAddEffect}, since a wither's and a dragon's {@code addEffect} refuse everything.
     */
    private static void share(ServerPlayer rider, Mob shell) {
        for (Holder<MobEffect> effect : BuiltInRegistries.MOB_EFFECT.getTagOrEmpty(SHARED)) {
            MobEffectInstance own = rider.getEffect(effect);
            MobEffectInstance copy = shell.getEffect(effect);
            if (own == null) {
                if (copy != null) {
                    shell.removeEffect(effect);
                }
            } else if (copy == null || copy.getAmplifier() != own.getAmplifier()) {
                sharing = true;
                try {
                    shell.forceAddEffect(
                            new MobEffectInstance(
                                    effect, MobEffectInstance.INFINITE_DURATION, own.getAmplifier(), false, false),
                            null);
                } finally {
                    sharing = false;
                }
            }
        }
    }

    /**
     * Marks a shell with a rider as ticking, so {@link #onHeal} can tell what the shell heals itself. Runs last and not
     * when the tick is canceled, the case where {@link #onShellTickEnd} would never follow. Server only.
     *
     * @param event the start of any entity's tick
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onShellTickStart(EntityTickEvent.Pre event) {
        if (!event.getEntity().level().isClientSide()
                && event.getEntity() instanceof LivingEntity shell
                && Shells.riderOf(shell) != null) {
            ticking = shell;
        }
    }

    /**
     * Ends {@link #onShellTickStart}. Server only.
     *
     * @param event the end of any entity's tick
     */
    @SubscribeEvent
    public static void onShellTickEnd(EntityTickEvent.Post event) {
        if (!event.getEntity().level().isClientSide() && event.getEntity().equals(ticking)) {
            ticking = null;
        }
    }

    /**
     * Healing given to a shell goes to its rider, except what the shell gives itself in its own tick (an allay heals
     * every half second), which is dropped: it would make an allay shell close to unkillable, and the player heals as a
     * player does. Morph spec §6.19.
     *
     * @param event a heal about to happen to any living entity
     */
    @SubscribeEvent
    public static void onHeal(LivingHealEvent event) {
        if (!event.getEntity().level().isClientSide()
                && Shells.riderOf(event.getEntity()) instanceof ServerPlayer rider) {
            event.setCanceled(true);
            if (!event.getEntity().equals(ticking)) {
                rider.heal(event.getAmount());
            }
        }
    }

    /**
     * Whether healing and harming are turned round for {@code entity}: a player in a shell answers as its shell does
     * (undead are healed by harming and hurt by healing). Called by {@code ShellPotionsMixin}.
     *
     * @param entity any living entity
     * @param original vanilla's answer
     * @return the shell's answer for a rider, else {@code original}
     */
    public static boolean inverted(LivingEntity entity, boolean original) {
        if (entity instanceof Player player) {
            Mob shell = Shells.shellOf(player);
            if (shell != null) {
                return shell.isInvertedHealAndHarm();
            }
        }
        return original;
    }

    /**
     * Whether {@code entity} is a player in a shell: a splash or a lingering cloud reaches only the shell, never both, so
     * nothing counts twice. Called by {@code ShellPotionsMixin}.
     *
     * @param entity any living entity
     * @return true for a rider
     */
    public static boolean isRider(LivingEntity entity) {
        return entity instanceof Player player && Shells.shellOf(player) != null;
    }
}
