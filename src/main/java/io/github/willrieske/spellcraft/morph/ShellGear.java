package io.github.willrieske.spellcraft.morph;

import io.github.willrieske.spellcraft.Spellcraft;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.stats.Stats;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.gamerules.GameRules;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.apache.commons.lang3.mutable.MutableFloat;

/** The rules for a player's extra stacks: hand them back when the shape does not take them, and what death does. */
@EventBusSubscriber(modid = Spellcraft.MODID)
public final class ShellGear {
    private ShellGear() {}

    /**
     * Settles a living player at the end of its tick. Low priority, after {@code Morphing}'s check.
     *
     * @param event the end of any entity's tick
     */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onPlayerTick(EntityTickEvent.Post event) {
        // A ServerPlayer is never a client entity, so this test comes before any level() call.
        if (event.getEntity() instanceof ServerPlayer player
                && player.isAlive()
                && player.hasData(MorphAttachments.EXTRA_GEAR)) {
            settle(player);
            refreshModifiers(player);
        }
    }

    /**
     * Puts the attribute modifiers of the three stacks on the player, and takes a slot's off when its stack changed or
     * went (damage aside). The modifiers are transient: a new player object starts with none, and the record of what
     * is on ({@link ExtraGear#isApplied}) is not saved or copied, so a login, a respawn and a return from the End put
     * them on again. Only the item's own modifiers count, not the ones its enchantments give: two Aqua Affinity
     * helmets would otherwise stack. Morph Part 4 spec §4 (Protection).
     *
     * @param player the player
     */
    public static void refreshModifiers(ServerPlayer player) {
        ExtraGear gear = player.getData(MorphAttachments.EXTRA_GEAR);
        for (int slot = 0; slot < ExtraGear.SIZE; slot++) {
            ItemStack worn = worn(player, slot);
            if (gear.isApplied(slot, worn)) {
                continue;
            }
            sweep(player, slot);
            int index = slot;
            worn.getAttributeModifiers().forEach(slotOf(slot), (attribute, modifier) -> {
                AttributeInstance instance = player.getAttribute(attribute);
                if (instance != null) {
                    Identifier id = Spellcraft.id(prefix(index) + modifier.id().getNamespace() + "/"
                            + modifier.id().getPath());
                    instance.addOrUpdateTransientModifier(
                            new AttributeModifier(id, modifier.amount(), modifier.operation()));
                }
            });
            gear.markApplied(slot, worn);
        }
    }

    private static String prefix(int slot) {
        return "morph_gear/" + slot + "/";
    }

    /** Takes off every modifier of ours for a slot, from every attribute the player has. */
    private static void sweep(ServerPlayer player, int slot) {
        String prefix = prefix(slot);
        for (Holder<Attribute> attribute :
                BuiltInRegistries.ATTRIBUTE.listElements().toList()) {
            AttributeInstance instance = player.getAttribute(attribute);
            if (instance == null) {
                continue;
            }
            for (AttributeModifier modifier : List.copyOf(instance.getModifiers())) {
                Identifier id = modifier.id();
                if (id.getNamespace().equals(Spellcraft.MODID) && id.getPath().startsWith(prefix)) {
                    instance.removeModifier(id);
                }
            }
        }
    }

    /**
     * The stack in a slot when the player's present shape takes it, else empty. The live stack, never a copy: hand it
     * only to code that does not keep or change it.
     */
    private static ItemStack worn(Player player, int slot) {
        ItemStack stack = ExtraGear.of(player, slot);
        return !stack.isEmpty() && ExtraSlots.takes(player, slot, stack) ? stack : ItemStack.EMPTY;
    }

    /** The equipment slot whose modifiers a gear slot's stack gives: head for the two helmets, body for matching armor. */
    private static EquipmentSlot slotOf(int slot) {
        return slot == ExtraGear.MATCHING ? EquipmentSlot.BODY : EquipmentSlot.HEAD;
    }

    /**
     * The damage protection the three stacks' enchantments add to a hit, as vanilla adds up a worn piece's. Asked by
     * {@code EnchantmentHelper.getDamageProtection} (a Mixin, {@code ExtraProtectionMixin}). Morph Part 4 spec §4 (Protection).
     *
     * @param level the level
     * @param victim the one hit
     * @param source the hit
     * @return the points to add, 0 for anyone but a player with the attachment
     */
    public static float protection(ServerLevel level, LivingEntity victim, DamageSource source) {
        if (!(victim instanceof Player player) || !player.hasData(MorphAttachments.EXTRA_GEAR)) {
            return 0.0F;
        }
        MutableFloat points = new MutableFloat();
        for (int slot = 0; slot < ExtraGear.SIZE; slot++) {
            ItemStack stack = worn(player, slot);
            if (stack.isEmpty()) {
                continue;
            }
            EquipmentSlot equipmentSlot = slotOf(slot);
            ItemEnchantments enchantments =
                    stack.getAllEnchantments(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT));
            for (Object2IntMap.Entry<Holder<Enchantment>> entry : enchantments.entrySet()) {
                Enchantment enchantment = entry.getKey().value();
                if (enchantment.matchingSlot(equipmentSlot)) {
                    enchantment.modifyDamageProtection(level, entry.getIntValue(), stack, victim, source, points);
                }
            }
        }
        return points.floatValue();
    }

    /**
     * Wears the extra stacks as vanilla wears the worn ones: a helmet when the pass names the head, matching armor when
     * it names the chest, and only a piece that wears out on a hit and can be hurt by the source. Asked after each
     * armor pass of {@code LivingEntity.doHurtEquipment} (a Mixin, {@code ExtraWearMixin}), where the victim is the rider:
     * a hit on the shell reaches the rider's own {@code hurtServer}. A listener that cancels {@code ArmorHurtEvent} stops
     * vanilla's wear of the worn pieces only; the extras still wear (the design spec accepts that). Morph Part 4 spec §4 (Wear).
     *
     * @param victim the one hit
     * @param source the hit
     * @param durability the durability damage of the pass
     * @param slots the slots the pass names
     */
    public static void wear(LivingEntity victim, DamageSource source, float durability, EquipmentSlot[] slots) {
        if (!(victim instanceof ServerPlayer player) || !player.hasData(MorphAttachments.EXTRA_GEAR)) {
            return;
        }
        // Vanilla's falling-block pass over the helmet runs only when a real helmet is worn, so with extra helmets
        // alone only the armor pass reaches them.
        List<EquipmentSlot> hit = List.of(slots);
        ExtraGear gear = player.getData(MorphAttachments.EXTRA_GEAR);
        boolean broke = false;
        for (int slot = 0; slot < ExtraGear.SIZE; slot++) {
            ItemStack stack = worn(player, slot);
            if (stack.isEmpty()
                    || !hit.contains(slot == ExtraGear.MATCHING ? EquipmentSlot.CHEST : EquipmentSlot.HEAD)) {
                continue;
            }
            Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
            if (equippable != null
                    && equippable.damageOnHurt()
                    && stack.isDamageableItem()
                    && stack.canBeHurtBy(source)) {
                // Not the overload with a slot: its break handling takes off the modifiers of the real helmet.
                stack.hurtAndBreak((int) durability, player.level(), player, broken -> onBreak(player, broken));
                if (stack.isEmpty()) {
                    gear.set(slot, ItemStack.EMPTY);
                    broke = true;
                }
            }
        }
        if (broke) {
            refreshModifiers(player);
        }
    }

    /**
     * What vanilla does for a worn piece that breaks, minus its slot's side effects: the sound, the item particles and
     * the statistic. Vanilla sends an entity event per slot and each client draws the particles from the item it holds in
     * that slot at the rider's eyes; the extras are in no slot and the rider is hidden in its shell, so the particles are
     * sent as an ordinary particle packet at the shell's eyes instead (no new packet).
     */
    private static void onBreak(ServerPlayer player, ItemStack broken) {
        Holder<SoundEvent> sound = broken.get(DataComponents.BREAK_SOUND);
        if (sound != null && !player.isSilent()) {
            player.level()
                    .playSound(
                            null,
                            player.getX(),
                            player.getY(),
                            player.getZ(),
                            sound.value(),
                            player.getSoundSource(),
                            0.8F,
                            0.8F + player.getRandom().nextFloat() * 0.4F);
        }
        Mob shell = Shells.shellOf(player);
        Entity at = shell != null ? shell : player;
        if (!broken.isEmpty()) {
            player.level()
                    .sendParticles(
                            new ItemParticleOption(ParticleTypes.ITEM, ItemStackTemplate.fromNonEmptyStack(broken)),
                            at.getX(),
                            at.getEyeY(),
                            at.getZ(),
                            5,
                            0.2,
                            0.1,
                            0.2,
                            0.05);
        }
        player.awardStat(Stats.ITEM_BROKEN.get(broken.getItem()));
    }

    /**
     * Hands back every extra stack the present shape does not take: to the inventory, or to the ground at the player's
     * feet when no slot is free. A player whose state names a mob but who sits in no shell yet is left alone:
     * {@code Morphing}'s check settles that first. Morph Part 4 spec D2.
     *
     * @param player the player
     */
    public static void settle(ServerPlayer player) {
        if (player.hasData(MorphAttachments.MORPH_STATE) && Shells.shellOf(player) == null) {
            return;
        }
        ExtraGear gear = player.getData(MorphAttachments.EXTRA_GEAR);
        for (int slot = 0; slot < ExtraGear.SIZE; slot++) {
            ItemStack stack = gear.get(slot);
            if (!stack.isEmpty() && !ExtraSlots.takes(player, slot, stack)) {
                gear.set(slot, ItemStack.EMPTY);
                giveBack(player, stack);
            }
        }
    }

    /** {@code Inventory.add} deletes what does not fit for a creative player, so it is asked only when a slot is free. */
    private static void giveBack(ServerPlayer player, ItemStack stack) {
        if (player.getInventory().getFreeSlot() >= 0) {
            player.getInventory().add(stack);
        }
        if (!stack.isEmpty()) { // add leaves in the stack what did not fit
            // Not Player.drop: a listener that cancels its ItemTossEvent would delete a stack that is no longer in any
            // slot. The item is spawned directly, so nothing can cancel it.
            ItemEntity drop = player.createItemStackToDrop(stack, false, false);
            if (drop != null) {
                player.level().addFreshEntity(drop);
            }
        }
    }

    /**
     * Empties the three stacks without handing them anywhere: they are destroyed. Morph Part 4 spec D5.
     *
     * @param player the player
     */
    public static void destroy(Player player) {
        player.getExistingData(MorphAttachments.EXTRA_GEAR).ifPresent(gear -> {
            for (int slot = 0; slot < ExtraGear.SIZE; slot++) {
                gear.set(slot, ItemStack.EMPTY);
            }
        });
    }

    /**
     * A death without {@code keepInventory}: the stacks join the player's drops, as the inventory does, and one with
     * Curse of Vanishing is destroyed. Lowest priority, and it also hears a canceled event: vanilla destroys the cursed
     * inventory items before it posts the drops, so a cursed extra stack must go even when another mod cancels them. A
     * canceled event adds nothing and clears nothing else: the saved attachment keeps the stacks, which settle returns
     * to the respawned player. A listener that cancels after ours, at the same priority, finds our stacks among the
     * drops like every other item. Morph Part 4 spec §4 (Death).
     *
     * @param event the drops of a dying living entity
     */
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void onDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || !player.hasData(MorphAttachments.EXTRA_GEAR)
                || player.level().getGameRules().get(GameRules.KEEP_INVENTORY)) {
            return;
        }
        ExtraGear gear = player.getData(MorphAttachments.EXTRA_GEAR);
        for (int slot = 0; slot < ExtraGear.SIZE; slot++) {
            ItemStack stack = gear.get(slot);
            if (stack.isEmpty()) {
                continue;
            }
            if (EnchantmentHelper.has(stack, EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP)) {
                gear.set(slot, ItemStack.EMPTY);
            } else if (!event.isCanceled()) {
                gear.set(slot, ItemStack.EMPTY);
                // As Inventory.dropAll makes its drops: scattered, no thrower. They join the event's drops.
                ItemEntity drop = player.createItemStackToDrop(stack, true, false);
                if (drop != null) {
                    event.getDrops().add(drop);
                }
            }
        }
    }
}
