package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.morph.ExtraGear;
import io.github.willrieske.spellcraft.morph.MorphComponents;
import io.github.willrieske.spellcraft.morph.MorphEntry;
import io.github.willrieske.spellcraft.morph.Morphing;
import io.github.willrieske.spellcraft.morph.ShellDisplay;
import io.github.willrieske.spellcraft.morph.Shells;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.animal.equine.Donkey;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.monster.cubemob.SulfurCube;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.entity.BlockEntityTypes;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * What a shell wears and holds to be seen, and that none of it can ever become a real item (Morph Part 4 spec §5, D6,
 * D7, D9).
 */
final class ShellDisplayGameTests {
    /** The ticks a zombie shell is watched for by day: its chance to catch fire is about 4 in 100 each tick. */
    private static final int SUN_TICKS = 190;

    private ShellDisplayGameTests() {}

    /** Registers every test of this class; {@code SpellcraftGameTests} calls it once. */
    static void registerAll() {
        add("the_shell_wears_what_the_rider_wears", ShellDisplayGameTests::theShellWearsWhatTheRiderWears);
        add("a_copy_is_harmless", ShellDisplayGameTests::aCopyIsHarmless);
        add("matching_armor_goes_on_the_body", ShellDisplayGameTests::matchingArmorGoesOnTheBody);
        add("a_wither_wears_three", ShellDisplayGameTests::aWitherWearsThree);
        add("other_bodies_are_left_alone", ShellDisplayGameTests::otherBodiesAreLeftAlone);
        add("a_copy_never_lands_on_the_ground", ShellDisplayGameTests::aCopyNeverLandsOnTheGround);
        add("a_dying_shell_drops_no_copy", ShellDisplayGameTests::aDyingShellDropsNoCopy);
        add("a_dispenser_does_not_dress_a_shell", ShellDisplayGameTests::aDispenserDoesNotDressAShell);
        add("a_witch_keeps_its_potion", ShellDisplayGameTests::aWitchKeepsItsPotion);
        add("a_witch_does_not_drink_a_riders_potion", ShellDisplayGameTests::aWitchDoesNotDrinkARidersPotion);
        add("a_helmet_keeps_the_sun_off", ShellDisplayGameTests::aHelmetKeepsTheSunOff);
        add("a_new_shell_is_dressed_before_its_first_tick", ShellDisplayGameTests::aNewShellIsDressedAtOnce);
        add("a_new_shell_shows_its_extra_gear_at_once", ShellDisplayGameTests::aNewShellShowsItsExtraGearAtOnce);
        add("a_shell_that_comes_back_is_dressed_at_once", ShellDisplayGameTests::aShellThatComesBackIsDressedAtOnce);
        add("armor_magic_works_on_the_shell", ShellDisplayGameTests::armorMagicWorksOnTheShell);
        add("thorns_hurts_the_attacker", ShellDisplayGameTests::thornsHurtsTheAttacker);
        add("a_loaded_shell_keeps_marked_copies", ShellDisplayGameTests::aLoadedShellKeepsMarkedCopies);
        add("a_wolf_shell_hit_wears_only_the_real_armor", ShellDisplayGameTests::aWolfShellHitWearsOnlyTheRealArmor);
        add("an_unchanged_copy_is_not_set_again", ShellDisplayGameTests::anUnchangedCopyIsNotSetAgain);
        add(
                "a_copy_goes_when_the_slot_has_nothing_to_show",
                ShellDisplayGameTests::aCopyGoesWhenTheSlotHasNothingToShow);
        add("an_allay_shell_picks_up_nothing", ShellDisplayGameTests::anAllayShellPicksUpNothing);
        add("a_sulfur_cube_shell_swallows_nothing", ShellDisplayGameTests::aSulfurCubeShellSwallowsNothing);
        add("a_dispenser_does_not_feed_a_sulfur_cube_shell", ShellDisplayGameTests::aDispenserDoesNotFeedASulfurCube);
        add("a_dispenser_does_not_chest_a_donkey_shell", ShellDisplayGameTests::aDispenserDoesNotChestADonkey);
        add("a_hurt_piglin_shell_keeps_one_copy", ShellDisplayGameTests::aHurtPiglinShellKeepsOneCopy);
        add("two_riders_with_thorns_hurt_each_other_once", ShellDisplayGameTests::twoRidersWithThornsHurtEachOtherOnce);
        add("dressing_the_shell_adds_no_protection", ShellDisplayGameTests::dressingTheShellAddsNoProtection);
        add("a_tick_refreshes_the_display_by_itself", ShellDisplayGameTests::aTickRefreshesTheDisplayByItself);
        add("a_stack_that_is_no_copy_stays_in_body_and_saddle", ShellDisplayGameTests::aStackThatIsNoCopyStays);
        add("a_fresh_shell_holds_nothing_to_get_stuck", ShellDisplayGameTests::aFreshShellHoldsNothing);
        add("an_allay_shell_shows_a_change_to_the_same_item", ShellDisplayGameTests::anAllayShellShowsASameItemChange);
    }

    /** Registers {@code body} as the padded test {@code shell_display_<name>}, in the shared batch. */
    private static void add(String name, Consumer<GameTestHelper> body) {
        FangGameTests.addPadded(SHARED, "shell_display_" + name, body);
    }

    private static boolean marked(ItemStack stack) {
        return stack.has(MorphComponents.DISPLAY_COPY.get());
    }

    /**
     * When a cow shell's rider holds a sword and a shield and wears four iron pieces, should the shell's six slots hold
     * marked copies of them, and should an empty slot of the rider empty the shell's slot at the next refresh.
     *
     * <p>Method under test: {@link ShellDisplay#refresh}
     *
     * <p>Morph Part 4 spec §5.
     */
    static void theShellWearsWhatTheRiderWears(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.COW);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        EquipmentSlot[] slots = {
            EquipmentSlot.MAINHAND,
            EquipmentSlot.OFFHAND,
            EquipmentSlot.HEAD,
            EquipmentSlot.CHEST,
            EquipmentSlot.LEGS,
            EquipmentSlot.FEET
        };
        ItemStack[] items = {
            new ItemStack(Items.IRON_SWORD),
            new ItemStack(Items.SHIELD),
            new ItemStack(Items.IRON_HELMET),
            new ItemStack(Items.IRON_CHESTPLATE),
            new ItemStack(Items.IRON_LEGGINGS),
            new ItemStack(Items.IRON_BOOTS)
        };
        for (int i = 0; i < slots.length; i++) {
            rider.setItemSlot(slots[i], items[i]);
        }

        // Act
        ShellDisplay.refresh(shell, rider);

        // Assert
        for (int i = 0; i < slots.length; i++) {
            ItemStack shown = shell.getItemBySlot(slots[i]);
            helper.assertTrue(ItemStack.isSameItem(shown, items[i]), slots[i] + " shows " + items[i]);
            helper.assertTrue(marked(shown), slots[i] + " holds a marked copy");
        }

        // Act
        rider.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        ShellDisplay.refresh(shell, rider);

        // Assert
        helper.assertTrue(shell.getItemBySlot(EquipmentSlot.HEAD).isEmpty(), "a helmet taken off leaves the head bare");
        helper.assertTrue(!shell.getItemBySlot(EquipmentSlot.CHEST).isEmpty(), "the other pieces are still shown");
        helper.succeed();
    }

    /**
     * When a rider holds a golden apple and a totem of undying and carries a full shulker box on its head and a full
     * bundle on its chest, should each copy have no food, no consumable, no death protection and no contents, be marked
     * and unbreakable, and should the rider's own stacks be untouched.
     *
     * <p>Method under test: {@link ShellDisplay#copyOf}
     *
     * <p>Morph Part 4 spec §5 (What a copy loses).
     */
    static void aCopyIsHarmless(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.COW);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        ItemStack apple = new ItemStack(Items.GOLDEN_APPLE);
        ItemStack totem = new ItemStack(Items.TOTEM_OF_UNDYING);
        ItemStack box = new ItemStack(Items.SHULKER_BOX);
        box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIAMOND))));
        ItemStack bundle = new ItemStack(Items.BUNDLE);
        bundle.set(
                DataComponents.BUNDLE_CONTENTS,
                new BundleContents(List.of(ItemStackTemplate.fromNonEmptyStack(new ItemStack(Items.DIAMOND)))));
        ItemStack chest = new ItemStack(Items.CHEST);
        chest.set(DataComponents.BLOCK_ENTITY_DATA, TypedEntityData.of(BlockEntityTypes.CHEST, new CompoundTag()));
        helper.assertTrue(apple.has(DataComponents.FOOD), "control: the apple is food");
        helper.assertTrue(apple.has(DataComponents.CONSUMABLE), "control: the apple is consumable");
        helper.assertTrue(totem.has(DataComponents.DEATH_PROTECTION), "control: the totem protects from death");
        helper.assertTrue(box.has(DataComponents.CONTAINER), "control: the box holds something");
        helper.assertTrue(bundle.has(DataComponents.BUNDLE_CONTENTS), "control: the bundle holds something");
        helper.assertTrue(chest.has(DataComponents.BLOCK_ENTITY_DATA), "control: the chest carries block data");
        rider.setItemSlot(EquipmentSlot.MAINHAND, apple);
        rider.setItemSlot(EquipmentSlot.OFFHAND, totem);
        rider.setItemSlot(EquipmentSlot.HEAD, box);
        rider.setItemSlot(EquipmentSlot.CHEST, bundle);
        rider.setItemSlot(EquipmentSlot.LEGS, chest);
        ItemStack appleBefore = apple.copy();
        ItemStack totemBefore = totem.copy();
        ItemStack boxBefore = box.copy();
        ItemStack bundleBefore = bundle.copy();
        ItemStack chestBefore = chest.copy();

        // Act
        ShellDisplay.refresh(shell, rider);

        // Assert: every failure is listed, so one run shows which strips are missing
        List<String> bad = new ArrayList<>();
        ItemStack shownApple = shell.getItemBySlot(EquipmentSlot.MAINHAND);
        ItemStack shownTotem = shell.getItemBySlot(EquipmentSlot.OFFHAND);
        ItemStack shownBox = shell.getItemBySlot(EquipmentSlot.HEAD);
        ItemStack shownBundle = shell.getItemBySlot(EquipmentSlot.CHEST);
        ItemStack shownChest = shell.getItemBySlot(EquipmentSlot.LEGS);
        if (shownApple.has(DataComponents.FOOD)) {
            bad.add("the apple copy is food");
        }
        if (shownApple.has(DataComponents.CONSUMABLE)) {
            bad.add("the apple copy is consumable");
        }
        if (shownTotem.has(DataComponents.DEATH_PROTECTION)) {
            bad.add("the totem copy protects from death");
        }
        if (shownBox.has(DataComponents.CONTAINER)) {
            bad.add("the box copy holds something");
        }
        if (shownBundle.has(DataComponents.BUNDLE_CONTENTS)) {
            bad.add("the bundle copy holds something");
        }
        if (shownChest.has(DataComponents.BLOCK_ENTITY_DATA)) {
            bad.add("the chest copy carries block data");
        }
        for (ItemStack shown : List.of(shownApple, shownTotem, shownBox, shownBundle, shownChest)) {
            if (!marked(shown)) {
                bad.add(shown + " is not marked");
            }
            if (!shown.has(DataComponents.UNBREAKABLE)) {
                bad.add(shown + " is breakable");
            }
        }
        helper.assertTrue(bad.isEmpty(), "a copy that is not harmless: " + bad);
        helper.assertTrue(ItemStack.matches(apple, appleBefore), "the rider's apple is untouched");
        helper.assertTrue(ItemStack.matches(totem, totemBefore), "the rider's totem is untouched");
        helper.assertTrue(ItemStack.matches(box, boxBefore), "the rider's box is untouched");
        helper.assertTrue(ItemStack.matches(bundle, bundleBefore), "the rider's bundle is untouched");
        helper.assertTrue(ItemStack.matches(chest, chestBefore), "the rider's chest is untouched");
        helper.succeed();
    }

    /**
     * When a wolf shell's rider has damaged wolf armor in the matching slot, should the body slot hold a marked copy
     * with the same damage that is not unbreakable and cannot be sheared off.
     *
     * <p>Method under test: {@link ShellDisplay#refresh}
     *
     * <p>Morph Part 4 spec §5.
     */
    static void matchingArmorGoesOnTheBody(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        ItemStack armor = new ItemStack(Items.WOLF_ARMOR);
        armor.setDamageValue(5);
        MorphTestSupport.put(rider, ExtraGear.MATCHING, armor);
        Equippable real = armor.get(DataComponents.EQUIPPABLE);
        helper.assertTrue(real != null && real.canBeSheared(), "control: shears take wolf armor off a wolf");

        // Act
        ShellDisplay.refresh(shell, rider);

        // Assert
        ItemStack shown = shell.getItemBySlot(EquipmentSlot.BODY);
        helper.assertTrue(ItemStack.isSameItem(shown, armor), "the body shows wolf armor");
        helper.assertValueEqual(shown.getDamageValue(), 5, "the copy's damage");
        helper.assertTrue(marked(shown), "the copy is marked");
        helper.assertTrue(!shown.has(DataComponents.UNBREAKABLE), "matching armor stays breakable");
        Equippable worn = shown.get(DataComponents.EQUIPPABLE);
        helper.assertTrue(worn != null && !worn.canBeSheared(), "the copy cannot be sheared off");
        helper.succeed();
    }

    /**
     * When a wither shell's rider has a real helmet and an extra helmet in each of the two helmet slots, should the
     * wither wear the real helmet on its head, the right helmet in its body slot and the left in its saddle slot.
     *
     * <p>Method under test: {@link ShellDisplay#refresh}
     *
     * <p>Morph Part 4 spec D6.
     */
    static void aWitherWearsThree(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.WITHER);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        rider.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        MorphTestSupport.put(rider, ExtraGear.RIGHT_HELMET, new ItemStack(Items.GOLDEN_HELMET));
        MorphTestSupport.put(rider, ExtraGear.LEFT_HELMET, new ItemStack(Items.DIAMOND_HELMET));

        // Act
        ShellDisplay.refresh(shell, rider);

        // Assert
        helper.assertTrue(
                shell.getItemBySlot(EquipmentSlot.HEAD).is(Items.IRON_HELMET), "the real helmet is on the head");
        helper.assertTrue(
                shell.getItemBySlot(EquipmentSlot.BODY).is(Items.GOLDEN_HELMET), "the right helmet is on the body");
        helper.assertTrue(
                shell.getItemBySlot(EquipmentSlot.SADDLE).is(Items.DIAMOND_HELMET), "the left helmet is on the saddle");
        for (EquipmentSlot slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.BODY, EquipmentSlot.SADDLE)) {
            helper.assertTrue(marked(shell.getItemBySlot(slot)), slot + " holds a marked copy");
        }
        helper.succeed();
    }

    /**
     * When a stack that is no copy lies in a copper golem shell's saddle slot and in a cow shell's body slot, should a
     * refresh leave both alone: those kinds show nothing there.
     *
     * <p>Method under test: {@link ShellDisplay#refresh}
     *
     * <p>Morph Part 4 spec §5.
     */
    static void otherBodiesAreLeftAlone(GameTestHelper helper) {
        // Arrange
        Mob golem = MorphTestSupport.shell(helper, EntityTypes.COPPER_GOLEM);
        ServerPlayer golemRider = MorphTestSupport.rider(helper, golem);
        ItemStack flower = new ItemStack(Items.POPPY);
        golem.setItemSlot(EquipmentSlot.SADDLE, flower.copy());
        Mob cow = MorphTestSupport.shell(helper, EntityTypes.COW);
        ServerPlayer cowRider = MorphTestSupport.rider(helper, cow);
        ItemStack blanket = new ItemStack(Items.LEATHER_HORSE_ARMOR);
        cow.setItemSlot(EquipmentSlot.BODY, blanket.copy());

        // Act
        ShellDisplay.refresh(golem, golemRider);
        ShellDisplay.refresh(cow, cowRider);

        // Assert
        helper.assertTrue(
                ItemStack.matches(golem.getItemBySlot(EquipmentSlot.SADDLE), flower),
                "the golem keeps what is in its saddle slot");
        helper.assertTrue(
                ItemStack.matches(cow.getItemBySlot(EquipmentSlot.BODY), blanket),
                "the cow keeps what is in its body slot");
        helper.succeed();
    }

    /**
     * When the shell wears a copy and {@code spawnAtLocation} is asked to drop it, should no item entity appear: the
     * last guard.
     *
     * <p>Method under test: {@link ShellDisplay#onItemJoins}
     *
     * <p>Morph Part 4 spec §5 (No copy may become an item).
     */
    static void aCopyNeverLandsOnTheGround(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.COW);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        rider.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        ShellDisplay.refresh(shell, rider);
        ItemStack copy = shell.getItemBySlot(EquipmentSlot.MAINHAND);
        ServerLevel level = helper.getLevel();
        ItemEntity control = shell.spawnAtLocation(level, new ItemStack(Items.STICK));
        helper.assertTrue(control != null && !control.isRemoved(), "control: an ordinary stack lands");
        control.discard();

        // Act
        shell.spawnAtLocation(level, copy);

        // Assert
        List<ItemEntity> items = level.getEntitiesOfClass(
                ItemEntity.class, shell.getBoundingBox().inflate(4.0), item -> !item.isRemoved());
        helper.assertValueEqual(items.size(), 0, "item entities near the shell");
        helper.succeed();
    }

    /**
     * When a shell dies with a drop chance of 2 in every slot (it keeps what it wears and drops it for sure) and the
     * rider's gear is shown on it, should no item entity appear: a shell drops nothing and no copy joins a level.
     *
     * <p>Method under test: {@link ShellDisplay#onItemJoins}, {@code Shells.onDrops}
     *
     * <p>Morph Part 4 spec §5 (No copy may become an item); Morph spec §7.2.
     */
    static void aDyingShellDropsNoCopy(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.COW);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        rider.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        rider.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        ShellDisplay.refresh(shell, rider);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            shell.setDropChance(slot, 2.0F);
        }
        ServerLevel level = helper.getLevel();

        // Act
        shell.die(level.damageSources().generic());

        // Assert
        List<ItemEntity> items = level.getEntitiesOfClass(
                ItemEntity.class, shell.getBoundingBox().inflate(4.0), item -> !item.isRemoved());
        helper.assertValueEqual(items.size(), 0, "item entities near the dead shell");
        helper.succeed();
    }

    /**
     * When a dispenser asks whether it can put a helmet on a zombie shell and on a plain zombie, should the answer be
     * no for the shell and yes for the zombie.
     *
     * <p>Method under test: {@code ShellDispenserMixin}
     *
     * <p>Morph Part 4 spec §5 (No copy may become an item).
     */
    static void aDispenserDoesNotDressAShell(GameTestHelper helper) {
        // Arrange: a mob takes from a dispenser only while it picks up loot, and a shell's setup turns that off, so the
        // test turns it on to leave the answer to the Mixin; a pig takes a saddle whatever it picks up.
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.ZOMBIE);
        Mob plain = MorphTestSupport.plain(helper, EntityTypes.ZOMBIE);
        for (Mob zombie : List.of(shell, plain)) {
            zombie.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            zombie.setCanPickUpLoot(true);
        }
        Mob pigShell = MorphTestSupport.shell(helper, EntityTypes.PIG);
        Mob pig = MorphTestSupport.plain(helper, EntityTypes.PIG);
        ItemStack helmet = new ItemStack(Items.IRON_HELMET);
        ItemStack saddle = new ItemStack(Items.SADDLE);

        // Act
        boolean shellTakes = shell.canEquipWithDispenser(helmet);
        boolean plainTakes = plain.canEquipWithDispenser(helmet);
        boolean pigShellTakes = pigShell.canEquipWithDispenser(saddle);
        boolean pigTakes = pig.canEquipWithDispenser(saddle);

        // Assert
        helper.assertTrue(plainTakes, "control: a plain zombie takes a helmet from a dispenser");
        helper.assertTrue(!shellTakes, "a zombie shell does not");
        helper.assertTrue(pigTakes, "control: a plain pig takes a saddle from a dispenser");
        helper.assertTrue(!pigShellTakes, "a pig shell does not");
        helper.succeed();
    }

    /**
     * When a witch shell is drinking a fire resistance potion and its rider holds a sword, should a refresh leave the
     * potion in its hand, and should the rider have fire resistance once the drink ends.
     *
     * <p>Method under test: {@link ShellDisplay#refresh}
     *
     * <p>Morph Part 4 spec §5 (the witch).
     */
    static void aWitchKeepsItsPotion(GameTestHelper helper) {
        // Arrange
        Witch shell = MorphTestSupport.shell(helper, EntityTypes.WITCH);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        rider.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        shell.setItemSlot(
                EquipmentSlot.MAINHAND, PotionContents.createItemStack(Items.POTION, Potions.FIRE_RESISTANCE));
        shell.setUsingItem(true);

        // Act
        ShellDisplay.refresh(shell, rider);

        // Assert
        helper.assertTrue(
                shell.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.POTION), "the witch still holds its potion");
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(
                    rider.hasEffect(MobEffects.FIRE_RESISTANCE), "the rider got the effect of the witch's potion");
            helper.succeed();
        });
    }

    /**
     * When a witch shell drinks its own fire resistance potion while its rider holds a potion of strength, should the
     * rider get fire resistance and never strength: the rider's potion is not the witch's to drink.
     *
     * <p>Method under test: {@link ShellDisplay#refresh}
     *
     * <p>Morph Part 4 spec §5 (the witch).
     */
    static void aWitchDoesNotDrinkARidersPotion(GameTestHelper helper) {
        // Arrange
        Witch shell = MorphTestSupport.shell(helper, EntityTypes.WITCH);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        rider.setItemSlot(EquipmentSlot.MAINHAND, PotionContents.createItemStack(Items.POTION, Potions.STRENGTH));
        shell.setItemSlot(
                EquipmentSlot.MAINHAND, PotionContents.createItemStack(Items.POTION, Potions.FIRE_RESISTANCE));
        shell.setUsingItem(true);

        // Act
        ShellDisplay.refresh(shell, rider);

        // Assert
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(rider.hasEffect(MobEffects.FIRE_RESISTANCE), "the rider got the witch's own potion");
            helper.assertTrue(!rider.hasEffect(MobEffects.STRENGTH), "the rider's potion of strength is not drunk");
            helper.succeed();
        });
    }

    /**
     * When two zombie shells stand in the open by day for 190 ticks, one whose rider wears an iron helmet and one whose
     * rider is bare-headed, should the bare-headed one catch fire and the helmeted one not, with its helmet copy's
     * damage still 0. A zombie catches fire by chance, about 4 in 100 each tick: 190 ticks make a miss of the control
     * a 0.04 in 100 case.
     *
     * <p>Method under test: {@link ShellDisplay#refresh}
     *
     * <p>Morph Part 4 spec D9.
     */
    static void aHelmetKeepsTheSunOff(GameTestHelper helper) {
        // Arrange
        Mob capped = MorphTestSupport.shell(helper, EntityTypes.ZOMBIE);
        ServerPlayer cappedRider = MorphTestSupport.rider(helper, capped);
        cappedRider.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        Mob bare = MorphTestSupport.shell(helper, EntityTypes.ZOMBIE);
        bare.setPos(helper.absoluteVec(MorphTestSupport.HANG.add(3.0, 0.0, 0.0)));
        ServerPlayer bareRider = MorphTestSupport.rider(helper, bare);
        ShellDisplay.refresh(capped, cappedRider);
        ShellDisplay.refresh(bare, bareRider);
        boolean[] burned = {false, false};
        BoundVexTestSupport.everyTick(helper, () -> {
            burned[0] |= capped.getRemainingFireTicks() > 0;
            burned[1] |= bare.getRemainingFireTicks() > 0;
        });

        // Act
        helper.runAfterDelay(SUN_TICKS, () -> {
            // Assert
            helper.assertTrue(burned[1], "control: the bare-headed zombie shell catches fire by day");
            helper.assertTrue(!burned[0], "the helmeted zombie shell never does");
            helper.assertValueEqual(
                    capped.getItemBySlot(EquipmentSlot.HEAD).getDamageValue(), 0, "the helmet copy's damage");
            helper.assertTrue(
                    capped.getItemBySlot(EquipmentSlot.HEAD).has(DataComponents.UNBREAKABLE),
                    "the helmet copy takes no wear from the sun");
            helper.succeed();
        });
    }

    /**
     * When a player who wears a helmet and holds a sword becomes a zombie, and then a cow, should each new shell show
     * the copies before it has ticked once: a zombie with no helmet can catch fire in the sun in its first tick.
     *
     * <p>Method under test: {@link Morphing#morph}
     *
     * <p>Morph Part 4 spec §5, D9.
     */
    static void aNewShellIsDressedAtOnce(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MorphTestSupport.morpher(helper);
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        for (EntityType<?> kind : List.of(EntityTypes.ZOMBIE, EntityTypes.COW)) {
            // Act
            Mob shell = MorphTestSupport.morphed(helper, player, new MorphEntry(kind, new CompoundTag()));

            // Assert
            ItemStack helmet = shell.getItemBySlot(EquipmentSlot.HEAD);
            helper.assertValueEqual(shell.tickCount, 0, "the ticks the new " + kind + " shell has had");
            helper.assertTrue(helmet.is(Items.IRON_HELMET), "the new " + kind + " shell wears the helmet");
            helper.assertTrue(helmet.has(MorphComponents.DISPLAY_COPY.get()), "the helmet is a marked copy");
            helper.assertTrue(
                    shell.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.IRON_SWORD),
                    "the new " + kind + " shell holds the sword");
        }
        helper.succeed();
    }

    /**
     * When a player with two extra helmets becomes a wither, should the new shell show both before it has ticked once:
     * the display must read the new shape's slots, not the old one's.
     *
     * <p>Method under test: {@link Morphing#morph}
     *
     * <p>Morph Part 4 spec §5, D6.
     */
    static void aNewShellShowsItsExtraGearAtOnce(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MorphTestSupport.morphedInto(helper, EntityTypes.COW);
        MorphTestSupport.put(player, ExtraGear.RIGHT_HELMET, new ItemStack(Items.GOLDEN_HELMET));
        MorphTestSupport.put(player, ExtraGear.LEFT_HELMET, new ItemStack(Items.DIAMOND_HELMET));

        // Act
        Mob shell = MorphTestSupport.morphed(helper, player, new MorphEntry(EntityTypes.WITHER, new CompoundTag()));

        // Assert
        helper.assertValueEqual(shell.tickCount, 0, "the ticks the new shell has had");
        helper.assertTrue(
                shell.getItemBySlot(EquipmentSlot.BODY).is(Items.GOLDEN_HELMET), "the right helmet is on the body");
        helper.assertTrue(
                shell.getItemBySlot(EquipmentSlot.SADDLE).is(Items.DIAMOND_HELMET), "the left helmet is on the saddle");
        helper.succeed();
    }

    /**
     * When a change is reversed and the old shape, a wolf, comes back, should its new shell show the player's helmet
     * and the wolf armor before it has ticked once.
     *
     * <p>Method under test: {@link Morphing#restore}
     *
     * <p>Morph Part 4 spec §5.
     */
    static void aShellThatComesBackIsDressedAtOnce(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MorphTestSupport.morphedInto(helper, EntityTypes.COW);
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        MorphTestSupport.put(player, ExtraGear.MATCHING, new ItemStack(Items.WOLF_ARMOR));

        // Act
        Morphing.restore(player, new MorphEntry(EntityTypes.WOLF, new CompoundTag()));

        // Assert
        Mob shell = Shells.shellOf(player);
        helper.assertTrue(shell instanceof Wolf, "the player is a wolf again");
        helper.assertValueEqual(shell.tickCount, 0, "the ticks the wolf shell has had");
        helper.assertTrue(shell.getItemBySlot(EquipmentSlot.HEAD).is(Items.IRON_HELMET), "it wears the helmet");
        helper.assertTrue(shell.getItemBySlot(EquipmentSlot.BODY).is(Items.WOLF_ARMOR), "it wears the wolf armor");
        helper.succeed();
    }

    /**
     * When a cow shell's rider wears boots with Depth Strider III and a helmet with Respiration III, should the shell,
     * two ticks later, have a water movement efficiency above 0 and an oxygen bonus of 3: the copies keep their
     * enchantments.
     *
     * <p>Method under test: {@link ShellDisplay#refresh}
     *
     * <p>Morph Part 4 spec D7.
     */
    static void armorMagicWorksOnTheShell(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.COW);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        rider.setItemSlot(
                EquipmentSlot.FEET,
                MorphTestSupport.enchanted(helper, new ItemStack(Items.IRON_BOOTS), Enchantments.DEPTH_STRIDER, 3));
        rider.setItemSlot(
                EquipmentSlot.HEAD,
                MorphTestSupport.enchanted(helper, new ItemStack(Items.IRON_HELMET), Enchantments.RESPIRATION, 3));
        helper.assertValueEqual(
                shell.getAttributeValue(Attributes.OXYGEN_BONUS), 0.0, "control: the bare shell has no oxygen bonus");

        // Act
        ShellDisplay.refresh(shell, rider);

        // Assert
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(
                    shell.getAttributeValue(Attributes.WATER_MOVEMENT_EFFICIENCY) > 0.0,
                    "the shell moves better in water");
            helper.assertValueEqual(shell.getAttributeValue(Attributes.OXYGEN_BONUS), 3.0, "the shell's oxygen bonus");
            helper.succeed();
        });
    }

    /**
     * When a spider hits a cow shell whose rider wears a Thorns III chestplate, up to 60 times, should the spider
     * lose health, the real chestplate wear only as an ordinary hit wears it (thorns post-attack effects read the
     * shell's copy, which cannot break) and the shell's copy stay at damage 0.
     *
     * <p>Method under test: {@link ShellDisplay#refresh}
     *
     * <p>Morph Part 4 spec D7.
     */
    static void thornsHurtsTheAttacker(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.COW);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        ItemStack chestplate =
                MorphTestSupport.enchanted(helper, new ItemStack(Items.IRON_CHESTPLATE), Enchantments.THORNS, 3);
        rider.setItemSlot(EquipmentSlot.CHEST, chestplate);
        ShellDisplay.refresh(shell, rider);
        Spider spider = MorphTestSupport.plain(helper, EntityTypes.SPIDER);
        float health = spider.getHealth();

        // Act
        int hits = 0;
        while (hits < 60 && spider.getHealth() >= health) {
            rider.damageCooldownTime = 0;
            rider.setHealth(rider.getMaxHealth());
            spider.doHurtTarget(helper.getLevel(), shell);
            hits++;
        }

        // Assert
        helper.assertTrue(spider.getHealth() < health, "thorns hurt the spider within " + hits + " hits");
        helper.assertValueEqual(
                shell.getItemBySlot(EquipmentSlot.CHEST).getDamageValue(), 0, "the shell's copy is not worn");
        helper.assertValueEqual(
                chestplate.getDamageValue(),
                hits * wornPerHit(helper, spider),
                "the real chestplate wears by armor wear only");
        helper.succeed();
    }

    /** The durability the armor pass takes off one chestplate by one hit of {@code spider} (damage / 4, at least 1). */
    private static int wornPerHit(GameTestHelper helper, Spider spider) {
        float damage = MorphTestSupport.scaled(helper, (float) spider.getAttributeValue(Attributes.ATTACK_DAMAGE));
        return damage <= 0.0F ? 0 : (int) Math.max(1.0F, damage / 4.0F);
    }

    /**
     * When a shell wearing copies is saved and a mob loaded from that tag, should the loaded mob's copies still carry
     * the marker.
     *
     * <p>Method under test: {@link MorphComponents#DISPLAY_COPY}
     *
     * <p>Morph Part 4 spec §5.
     */
    static void aLoadedShellKeepsMarkedCopies(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.COW);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        rider.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        rider.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        ShellDisplay.refresh(shell, rider);
        ServerLevel level = helper.getLevel();
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        shell.saveWithoutId(output);
        CompoundTag saved = output.buildResult();
        Mob loaded = EntityTypes.COW.create(level, EntitySpawnReason.LOAD);
        helper.assertTrue(loaded != null, "setup: a cow to load into");

        // Act
        loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), saved));

        // Assert
        helper.assertTrue(
                loaded.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.IRON_SWORD), "the loaded mob holds the sword");
        helper.assertTrue(marked(loaded.getItemBySlot(EquipmentSlot.MAINHAND)), "the sword copy is still marked");
        helper.assertTrue(marked(loaded.getItemBySlot(EquipmentSlot.HEAD)), "the helmet copy is still marked");
        helper.succeed();
    }

    /**
     * When a spider hits a wolf shell for 8 whose rider has wolf armor in the matching slot, should the copy still
     * have the damage of the real armor after a refresh: the hit wears the real armor once and the copy takes none.
     *
     * <p>Method under test: {@link ShellDisplay#refresh}
     *
     * <p>Morph Part 4 spec §5.
     */
    static void aWolfShellHitWearsOnlyTheRealArmor(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        MorphTestSupport.put(rider, ExtraGear.MATCHING, new ItemStack(Items.WOLF_ARMOR));
        ShellDisplay.refresh(shell, rider);
        ItemStack real = ExtraGear.of(rider, ExtraGear.MATCHING);

        // Act
        shell.hurtServer(helper.getLevel(), MorphTestSupport.mobHit(helper), 8.0F);
        ItemStack hurtCopy = shell.getItemBySlot(EquipmentSlot.BODY).copy();
        ShellDisplay.refresh(shell, rider);

        // Assert
        helper.assertTrue(real.getDamageValue() > 0, "control: the hit wore the real armor");
        helper.assertValueEqual(hurtCopy.getDamageValue(), 0, "the hit wore no copy: it was still new right after it");
        helper.assertValueEqual(
                shell.getItemBySlot(EquipmentSlot.BODY).getDamageValue(),
                real.getDamageValue(),
                "after a refresh the copy shows the real armor's damage");
        helper.succeed();
    }

    /**
     * When a refresh finds a shell already wearing the right copies of a damaged, an enchanted and a named piece, should
     * it leave the very same stacks in the slots: setting an equal stack again would send an equipment update every
     * tick.
     *
     * <p>Method under test: {@link ShellDisplay#refresh}
     *
     * <p>Morph Part 4 spec §5.
     */
    static void anUnchangedCopyIsNotSetAgain(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        ItemStack damaged = new ItemStack(Items.IRON_SWORD);
        damaged.setDamageValue(40);
        ItemStack sharp =
                MorphTestSupport.enchanted(helper, new ItemStack(Items.DIAMOND_SWORD), Enchantments.SHARPNESS, 5);
        ItemStack named = new ItemStack(Items.IRON_HELMET);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Crown"));
        named.setDamageValue(7);
        ItemStack armor = new ItemStack(Items.WOLF_ARMOR);
        armor.setDamageValue(9);
        rider.setItemSlot(EquipmentSlot.MAINHAND, damaged);
        rider.setItemSlot(EquipmentSlot.OFFHAND, sharp);
        rider.setItemSlot(EquipmentSlot.HEAD, named);
        MorphTestSupport.put(rider, ExtraGear.MATCHING, armor);
        ShellDisplay.refresh(shell, rider);
        EquipmentSlot[] slots = {EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND, EquipmentSlot.HEAD, EquipmentSlot.BODY};
        int[] first = new int[slots.length];
        for (int i = 0; i < slots.length; i++) {
            first[i] = System.identityHashCode(shell.getItemBySlot(slots[i]));
            helper.assertTrue(!shell.getItemBySlot(slots[i]).isEmpty(), "setup: " + slots[i] + " shows a copy");
        }

        // Act
        ShellDisplay.refresh(shell, rider);

        // Assert
        for (int i = 0; i < slots.length; i++) {
            helper.assertValueEqual(
                    System.identityHashCode(shell.getItemBySlot(slots[i])),
                    first[i],
                    slots[i] + " keeps the stack it had");
        }
        helper.succeed();
    }

    /**
     * When a wolf shell's matching armor is taken off, and when a wither's helmets are in a shell that then changes to a
     * cow's, should the marked copies in the body and saddle slots go, while a stack that is no copy stays.
     *
     * <p>Method under test: {@link ShellDisplay#refresh}
     *
     * <p>Morph Part 4 spec §5.
     */
    static void aCopyGoesWhenTheSlotHasNothingToShow(GameTestHelper helper) {
        // Arrange
        Mob wolf = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer wolfRider = MorphTestSupport.rider(helper, wolf);
        MorphTestSupport.put(wolfRider, ExtraGear.MATCHING, new ItemStack(Items.WOLF_ARMOR));
        ShellDisplay.refresh(wolf, wolfRider);
        helper.assertTrue(marked(wolf.getItemBySlot(EquipmentSlot.BODY)), "setup: the wolf wears a copy");
        Mob cow = MorphTestSupport.shell(helper, EntityTypes.COW);
        ServerPlayer cowRider = MorphTestSupport.rider(helper, cow);
        ItemStack copy = ShellDisplay.copyOf(new ItemStack(Items.GOLDEN_HELMET), true);
        cow.setItemSlot(EquipmentSlot.BODY, copy);
        cow.setItemSlot(EquipmentSlot.SADDLE, ShellDisplay.copyOf(new ItemStack(Items.GOLDEN_HELMET), true));
        ItemStack handPlaced = new ItemStack(Items.POPPY);
        Mob golem = MorphTestSupport.shell(helper, EntityTypes.COPPER_GOLEM);
        ServerPlayer golemRider = MorphTestSupport.rider(helper, golem);
        golem.setItemSlot(EquipmentSlot.SADDLE, handPlaced.copy());

        // Act
        MorphTestSupport.put(wolfRider, ExtraGear.MATCHING, ItemStack.EMPTY);
        ShellDisplay.refresh(wolf, wolfRider);
        ShellDisplay.refresh(cow, cowRider);
        ShellDisplay.refresh(golem, golemRider);

        // Assert
        helper.assertTrue(wolf.getItemBySlot(EquipmentSlot.BODY).isEmpty(), "the wolf's body copy is gone");
        helper.assertTrue(cow.getItemBySlot(EquipmentSlot.BODY).isEmpty(), "the cow's leftover body copy is gone");
        helper.assertTrue(cow.getItemBySlot(EquipmentSlot.SADDLE).isEmpty(), "the cow's leftover saddle copy is gone");
        helper.assertTrue(
                ItemStack.matches(golem.getItemBySlot(EquipmentSlot.SADDLE), handPlaced),
                "a stack that is no copy stays");
        helper.succeed();
    }

    /** Sets a block at the absolute position and puts it back to air when the test ends. */
    private static void place(GameTestHelper helper, BlockPos pos, BlockState state) {
        helper.getLevel().setBlock(pos, state, 3);
        GameTestSupport.whenDone(helper, () -> helper.getLevel().setBlock(pos, Blocks.AIR.defaultBlockState(), 3));
    }

    /**
     * Fires a real dispenser that stands north of {@code target} and faces it, holding {@code item}.
     *
     * @return what the dispenser still holds
     */
    private static ItemStack dispense(GameTestHelper helper, Mob target, ItemStack item) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = target.blockPosition().north();
        place(helper, pos, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.SOUTH));
        DispenserBlockEntity dispenser = (DispenserBlockEntity) level.getBlockEntity(pos);
        helper.assertTrue(dispenser != null, "setup: the dispenser has a block entity");
        dispenser.setItem(0, item);
        level.getBlockState(pos).tick(level, pos, level.getRandom());
        return dispenser.getItem(0);
    }

    private static int groundCount(GameTestHelper helper, Mob near, ItemStack of) {
        int total = 0;
        for (ItemEntity item : helper.getLevel()
                .getEntitiesOfClass(ItemEntity.class, near.getBoundingBox().inflate(3.0), e -> !e.isRemoved())) {
            if (ItemStack.isSameItem(item.getItem(), of)) {
                total += item.getItem().getCount();
            }
        }
        return total;
    }

    private static ItemEntity dropAt(GameTestHelper helper, Mob at, ItemStack stack) {
        ItemEntity item = new ItemEntity(helper.getLevel(), at.getX(), at.getY(), at.getZ(), stack);
        item.setNoPickUpDelay();
        item.setDeltaMovement(Vec3.ZERO);
        helper.getLevel().addFreshEntity(item);
        GameTestSupport.whenDone(helper, item::discard);
        return item;
    }

    /**
     * When a rider holds cobblestone in an allay shell, and cobblestone with no pick-up delay lies beside the shell,
     * should the shell's inventory stay empty and the stack stay where it is, with its count; and should a plain allay
     * holding cobblestone take its stack, as the control.
     *
     * <p>Method under test: {@code ShellPickupMixin}
     *
     * <p>Morph Part 4 spec §5 (No copy may become an item).
     */
    static void anAllayShellPicksUpNothing(GameTestHelper helper) {
        // Arrange
        Allay shell = MorphTestSupport.shell(helper, EntityTypes.ALLAY);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        rider.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.COBBLESTONE, 3));
        ShellDisplay.refresh(shell, rider);
        Allay plain = MorphTestSupport.plain(helper, EntityTypes.ALLAY);
        plain.setPos(helper.absoluteVec(MorphTestSupport.HANG.add(0.0, 0.0, 4.0)));
        plain.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.COBBLESTONE));
        ItemEntity beside = dropAt(helper, shell, new ItemStack(Items.COBBLESTONE, 5));
        ItemEntity besidePlain = dropAt(helper, plain, new ItemStack(Items.COBBLESTONE, 5));

        // Act
        helper.runAfterDelay(4, () -> {
            // Assert
            helper.assertTrue(
                    plain.getInventory().getItem(0).is(Items.COBBLESTONE) || besidePlain.isRemoved(),
                    "control: a plain allay takes the stack");
            helper.assertTrue(shell.getInventory().isEmpty(), "the shell's inventory stays empty");
            helper.assertTrue(!beside.isRemoved(), "the stack on the ground is still there");
            helper.assertValueEqual(beside.getItem().getCount(), 5, "its count");
            helper.assertValueEqual(rider.getMainHandItem().getCount(), 3, "the rider's stack");
            helper.succeed();
        });
    }

    /**
     * When dirt lies beside a sulfur cube shell and beside a plain sulfur cube, should the plain one swallow it (the
     * control) and the shell keep its body slot empty and the dirt stay on the ground.
     *
     * <p>Method under test: {@code ShellPickupMixin}
     *
     * <p>Morph Part 4 spec §5 (No copy may become an item).
     */
    static void aSulfurCubeShellSwallowsNothing(GameTestHelper helper) {
        // Arrange
        SulfurCube shell = MorphTestSupport.shell(helper, EntityTypes.SULFUR_CUBE);
        shell.setBaby(false);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        SulfurCube plain = MorphTestSupport.plain(helper, EntityTypes.SULFUR_CUBE);
        plain.setBaby(false);
        plain.setPos(helper.absoluteVec(MorphTestSupport.HANG.add(0.0, 0.0, 4.0)));
        ItemEntity beside = dropAt(helper, shell, new ItemStack(Items.DIRT, 5));
        dropAt(helper, plain, new ItemStack(Items.DIRT, 5));

        // Act
        helper.runAfterDelay(4, () -> {
            // Assert
            helper.assertTrue(
                    plain.getItemBySlot(EquipmentSlot.BODY).is(Items.DIRT), "control: a plain cube swallows the dirt");
            helper.assertTrue(shell.getItemBySlot(EquipmentSlot.BODY).isEmpty(), "the shell's body slot stays empty");
            helper.assertTrue(!beside.isRemoved(), "the dirt on the ground is still there");
            helper.assertValueEqual(beside.getItem().getCount(), 5, "its count");
            helper.assertTrue(rider.isAlive(), "setup: the rider is still in");
            helper.succeed();
        });
    }

    /**
     * When a dispenser holding dirt fires at a sulfur cube shell and at a plain cube, should the plain cube swallow it
     * (the control) and the shell not: the dispenser then drops the dirt, as it does for a cube that cannot take it.
     *
     * <p>Method under test: {@code ShellSulfurCubeMixin}
     *
     * <p>Morph Part 4 spec §5 (No copy may become an item).
     */
    static void aDispenserDoesNotFeedASulfurCube(GameTestHelper helper) {
        // Arrange
        SulfurCube shell = MorphTestSupport.shell(helper, EntityTypes.SULFUR_CUBE);
        shell.setBaby(false);
        SulfurCube plain = MorphTestSupport.plain(helper, EntityTypes.SULFUR_CUBE);
        plain.setBaby(false);
        plain.setPos(helper.absoluteVec(MorphTestSupport.HANG.add(0.0, 0.0, 4.0)));

        // Act
        ItemStack leftOverPlain = dispense(helper, plain, new ItemStack(Items.DIRT));
        ItemStack leftOverShell = dispense(helper, shell, new ItemStack(Items.DIRT));

        // Assert
        helper.assertTrue(plain.getItemBySlot(EquipmentSlot.BODY).is(Items.DIRT), "control: a plain cube swallows");
        helper.assertTrue(leftOverPlain.isEmpty(), "control: the dispenser gave the dirt away");
        helper.assertTrue(shell.getItemBySlot(EquipmentSlot.BODY).isEmpty(), "the shell swallows nothing");
        helper.assertTrue(
                leftOverShell.isEmpty() && groundCount(helper, shell, new ItemStack(Items.DIRT)) == 1,
                "the dispenser dropped the dirt for the world: one on the ground, none left in it");
        helper.succeed();
    }

    /**
     * When a dispenser holding a chest fires at a tamed donkey shell and at a tamed plain donkey, should the plain one
     * take the chest (the control) and the shell not.
     *
     * <p>Method under test: {@code ShellChestMixin}
     *
     * <p>Morph Part 4 spec §5 (No copy may become an item).
     */
    static void aDispenserDoesNotChestADonkey(GameTestHelper helper) {
        // Arrange
        Donkey shell = MorphTestSupport.shell(helper, EntityTypes.DONKEY);
        shell.setTamed(true);
        Donkey plain = MorphTestSupport.plain(helper, EntityTypes.DONKEY);
        plain.setTamed(true);
        plain.setPos(helper.absoluteVec(MorphTestSupport.HANG.add(0.0, 0.0, 4.0)));

        // Act
        ItemStack leftOverPlain = dispense(helper, plain, new ItemStack(Items.CHEST));
        ItemStack leftOverShell = dispense(helper, shell, new ItemStack(Items.CHEST));

        // Assert
        helper.assertTrue(plain.hasChest(), "control: a plain donkey takes the chest");
        helper.assertTrue(leftOverPlain.isEmpty(), "control: the dispenser gave the chest away");
        helper.assertTrue(!shell.hasChest(), "the shell takes no chest");
        helper.assertTrue(
                leftOverShell.isEmpty() && groundCount(helper, shell, new ItemStack(Items.CHEST)) == 1,
                "the dispenser dropped the chest for the world: one on the ground, none left in it");
        helper.succeed();
    }

    /**
     * When a spider hits a piglin shell whose rider holds three cobblestone in the off hand, should no item entity
     * appear, the rider keep all three, and, after a refresh, the shell carry exactly its two marked copies (main hand and off
     * hand) and no other stack anywhere, its inventory included (the piglin's own reaction to a hit stops holding its off-hand
     * item and puts it away).
     *
     * <p>Method under test: {@link ShellDisplay#refresh}
     *
     * <p>Morph Part 4 spec §5 (No copy may become an item).
     */
    static void aHurtPiglinShellKeepsOneCopy(GameTestHelper helper) {
        // Arrange
        Piglin shell = MorphTestSupport.shell(helper, EntityTypes.PIGLIN);
        shell.setBaby(false);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        rider.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD)); // takes the piglin's free hand
        List<String> bad = new ArrayList<>();
        int reactions = 0;

        // One item the piglin wears, one it throws or keeps, a barter item, a weapon and a helmet
        for (ItemStack held : List.of(
                new ItemStack(Items.COBBLESTONE, 3),
                new ItemStack(Items.DIAMOND, 3),
                new ItemStack(Items.GOLD_INGOT, 3),
                new ItemStack(Items.GOLDEN_SWORD),
                new ItemStack(Items.GOLDEN_HELMET))) {
            rider.setItemSlot(EquipmentSlot.OFFHAND, held);
            ShellDisplay.refresh(shell, rider);
            helper.assertTrue(!shell.getOffhandItem().isEmpty(), "setup: the piglin shows the off-hand copy");
            int count = held.getCount();

            // Act
            rider.damageCooldownTime = 0;
            shell.hurtServer(helper.getLevel(), MorphTestSupport.mobHit(helper), 2.0F);
            if (shell.getOffhandItem().isEmpty()) {
                reactions++;
            }
            boolean stored = !shell.getInventory().isEmpty();
            ShellDisplay.refresh(shell, rider);

            // Assert
            String name = held.getItem().toString();
            if (groundCount(helper, shell, held) != 0) {
                bad.add(name + ": a stack on the ground");
            }
            if (rider.getOffhandItem().getCount() != count) {
                bad.add(name + ": the rider's stack changed");
            }
            int copies = 0;
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                ItemStack stack = shell.getItemBySlot(slot);
                if (!stack.isEmpty()) {
                    copies++;
                    if (!marked(stack)) {
                        bad.add(name + ": " + slot + " holds a stack that is no copy");
                    }
                }
            }
            if (copies != 2
                    || !shell.getMainHandItem().is(Items.IRON_SWORD)
                    || !ItemStack.isSameItem(shell.getOffhandItem(), held)) {
                bad.add(name + ": " + copies + " stacks in the slots, off hand " + shell.getOffhandItem());
            }
            if (!shell.getInventory().isEmpty()) {
                bad.add(name + ": a stack left in the inventory (was there before refresh: " + stored + ")");
            }
        }
        helper.assertTrue(reactions > 0, "control: the piglin put its off-hand stack away at least once");
        helper.assertTrue(bad.isEmpty(), "a hit leaves copies behind: " + bad);
        helper.succeed();
    }

    /**
     * When one morphed player attacks another's shell and both wear a Thorns III chestplate, over up to 60 attacks,
     * should the attacker be hurt by thorns at least once (the control), never more than once by one attack, and the
     * rider who was attacked never by thorns: Thorns reads the copy of the one hit, and the thorns hit is aimed at the
     * attacker only.
     *
     * <p>Method under test: {@code Shells.onRiderHurt}
     *
     * <p>Morph Part 4 spec D7.
     */
    static void twoRidersWithThornsHurtEachOtherOnce(GameTestHelper helper) {
        // Arrange
        Mob shellA = MorphTestSupport.shell(helper, EntityTypes.COW);
        ServerPlayer riderA = MorphTestSupport.rider(helper, shellA);
        Mob shellB = MorphTestSupport.shell(helper, EntityTypes.COW);
        shellB.setPos(helper.absoluteVec(MorphTestSupport.HANG.add(3.0, 0.0, 0.0)));
        ServerPlayer riderB = MorphTestSupport.rider(helper, shellB);
        for (ServerPlayer rider : List.of(riderA, riderB)) {
            rider.setItemSlot(
                    EquipmentSlot.CHEST,
                    MorphTestSupport.enchanted(helper, new ItemStack(Items.IRON_CHESTPLATE), Enchantments.THORNS, 3));
        }
        ShellDisplay.refresh(shellA, riderA);
        ShellDisplay.refresh(shellB, riderB);
        int[] thorns = {0, 0}; // on A, on B, during one attack
        int[] most = {0, 0};
        int[] total = {0, 0};
        Consumer<LivingIncomingDamageEvent> count = event -> {
            if (event.getSource().is(DamageTypes.THORNS)) {
                if (event.getEntity().equals(riderA)) {
                    thorns[0]++;
                } else if (event.getEntity().equals(riderB)) {
                    thorns[1]++;
                }
            }
        };

        // Act
        NeoForge.EVENT_BUS.addListener(LivingIncomingDamageEvent.class, count);
        try {
            for (int attack = 0; attack < 60; attack++) {
                thorns[0] = 0;
                thorns[1] = 0;
                for (ServerPlayer rider : List.of(riderA, riderB)) {
                    rider.damageCooldownTime = 0;
                    rider.setHealth(rider.getMaxHealth());
                }
                riderA.attack(shellB);
                for (int who = 0; who < 2; who++) {
                    most[who] = Math.max(most[who], thorns[who]);
                    total[who] += thorns[who];
                }
            }
        } finally {
            NeoForge.EVENT_BUS.unregister(count);
        }

        // Assert
        helper.assertTrue(total[0] > 0, "control: the attacker was hurt by thorns at least once");
        helper.assertTrue(most[0] <= 1, "the attacker is hurt by thorns at most once per attack, most was " + most[0]);
        helper.assertValueEqual(total[1], 0, "the rider who was attacked is never hurt by thorns");
        helper.succeed();
    }

    /**
     * When a cow shell's rider wears an iron chestplate and the shell wears its copy (so the shell's own armor value is
     * above 0), should a hit on the shell cost the rider what the rider's own armor makes of it, once: the shell's
     * armor is not on the damage path.
     *
     * <p>Method under test: {@code Shells.onShellHurt}
     *
     * <p>Morph Part 4 spec §4 (Protection), D7.
     */
    static void dressingTheShellAddsNoProtection(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.COW);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        ItemStack chestplate = new ItemStack(Items.IRON_CHESTPLATE);
        rider.setItemSlot(EquipmentSlot.CHEST, chestplate);
        // A mock player never gets vanilla's equipment modifiers: put the chestplate's on by hand.
        chestplate.forEachModifier(EquipmentSlot.CHEST, (attribute, modifier) -> {
            AttributeInstance instance = rider.getAttribute(attribute);
            if (instance != null) {
                instance.addOrUpdateTransientModifier(modifier);
            }
        });
        ShellDisplay.refresh(shell, rider);

        helper.runAfterDelay(2, () -> {
            helper.assertTrue(shell.getArmorValue() > 0, "control: the dressed shell has armor of its own");
            DamageSource source = MorphTestSupport.mobHit(helper);
            float scaled = MorphTestSupport.scaled(helper, 8.0F);
            float expected = CombatRules.getDamageAfterAbsorb(
                    rider, scaled, source, (float) rider.getAttributeValue(Attributes.ARMOR), (float)
                            rider.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
            float health = rider.getHealth();

            // Act
            shell.hurtServer(helper.getLevel(), source, 8.0F);

            // Assert
            helper.assertTrue(expected < scaled, "control: the rider's armor takes part of the hit");
            helper.assertTrue(
                    Math.abs(health - rider.getHealth() - expected) < 1.0E-3F,
                    "the rider's loss is " + (health - rider.getHealth()) + ", expected " + expected);
            helper.succeed();
        });
    }

    /**
     * When a cow shell's rider puts on a helmet, and later takes it off, and no test code calls a refresh, should the
     * head copy be there two ticks after the helmet went on and gone two ticks after it came off; and when the shell is
     * removed and the rider puts the helmet on again, should the removed shell stay bare.
     *
     * <p>Method under test: {@link ShellDisplay#onShellTick}
     *
     * <p>Morph Part 4 spec §5.
     */
    static void aTickRefreshesTheDisplayByItself(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.COW);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        helper.assertTrue(shell.getItemBySlot(EquipmentSlot.HEAD).isEmpty(), "setup: the head is bare");

        // Act
        rider.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));

        // Assert
        helper.runAfterDelay(2, () -> {
            ItemStack shown = shell.getItemBySlot(EquipmentSlot.HEAD);
            helper.assertTrue(
                    ItemStack.isSameItem(shown, new ItemStack(Items.IRON_HELMET)), "the head shows the helmet");
            helper.assertTrue(marked(shown), "the head holds a marked copy");
            rider.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            helper.runAfterDelay(2, () -> {
                helper.assertTrue(shell.getItemBySlot(EquipmentSlot.HEAD).isEmpty(), "the head is bare again");
                shell.discard();
                rider.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                helper.runAfterDelay(2, () -> {
                    helper.assertTrue(
                            shell.getItemBySlot(EquipmentSlot.HEAD).isEmpty(), "a removed shell is left alone");
                    helper.succeed();
                });
            });
        });
    }

    /**
     * When a wolf shell holds a hand-placed poppy in its body slot, and its rider then has matching armor, and when a
     * wither shell holds hand-placed stacks in its body and saddle slots while its rider has two helmets, should a
     * refresh leave every one of those stacks as it is: a stack that is no copy stays untouched.
     *
     * <p>Method under test: {@link ShellDisplay#refresh}
     *
     * <p>Morph Part 4 spec §5.
     */
    static void aStackThatIsNoCopyStays(GameTestHelper helper) {
        // Arrange
        Mob wolf = MorphTestSupport.shell(helper, EntityTypes.WOLF);
        ServerPlayer wolfRider = MorphTestSupport.rider(helper, wolf);
        ItemStack poppy = new ItemStack(Items.POPPY);
        wolf.setItemSlot(EquipmentSlot.BODY, poppy.copy());
        Mob wither = MorphTestSupport.shell(helper, EntityTypes.WITHER);
        ServerPlayer witherRider = MorphTestSupport.rider(helper, wither);
        ItemStack dirt = new ItemStack(Items.DIRT);
        ItemStack stick = new ItemStack(Items.STICK);
        wither.setItemSlot(EquipmentSlot.BODY, dirt.copy());
        wither.setItemSlot(EquipmentSlot.SADDLE, stick.copy());

        // Act
        ShellDisplay.refresh(wolf, wolfRider);
        MorphTestSupport.put(wolfRider, ExtraGear.MATCHING, new ItemStack(Items.WOLF_ARMOR));
        ShellDisplay.refresh(wolf, wolfRider);
        MorphTestSupport.put(witherRider, ExtraGear.RIGHT_HELMET, new ItemStack(Items.GOLDEN_HELMET));
        MorphTestSupport.put(witherRider, ExtraGear.LEFT_HELMET, new ItemStack(Items.DIAMOND_HELMET));
        ShellDisplay.refresh(wither, witherRider);

        // Assert
        helper.assertTrue(
                ItemStack.matches(wolf.getItemBySlot(EquipmentSlot.BODY), poppy), "the poppy stays in the wolf's body");
        helper.assertTrue(
                ItemStack.matches(wither.getItemBySlot(EquipmentSlot.BODY), dirt),
                "the dirt stays in the wither's body");
        helper.assertTrue(
                ItemStack.matches(wither.getItemBySlot(EquipmentSlot.SADDLE), stick),
                "the stick stays in the wither's saddle");
        helper.succeed();
    }

    /**
     * When a shell of a kind that spawns with gear (a skeleton, a piglin, a zombie) is made from an entry, should every
     * equipment slot be empty: the display's own slots start bare, so no stack of the kind's own can stay stuck in one.
     *
     * <p>Method under test: {@code MorphEntry#create}
     *
     * <p>Morph Part 4 spec §5.
     */
    static void aFreshShellHoldsNothing(GameTestHelper helper) {
        // Arrange
        List<EntityType<?>> kinds = List.of(EntityTypes.SKELETON, EntityTypes.PIGLIN, EntityTypes.ZOMBIE);
        for (EntityType<?> kind : kinds) {
            // Act
            Mob fresh = new MorphEntry(kind, new CompoundTag()).create(helper.getLevel());

            // Assert
            helper.assertTrue(fresh != null, "setup: a " + kind + " can be made");
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                helper.assertTrue(fresh.getItemBySlot(slot).isEmpty(), "a fresh " + kind + " holds nothing in " + slot);
            }
        }
        helper.succeed();
    }

    /**
     * When an allay shell's rider swaps its sword for an enchanted sword of the same item, should the shell report the
     * main hand as changed (an equipment-change event, the one that sends the packet), while an allay that is no shell
     * calls the two stacks equal.
     *
     * <p>Method under test: {@code ShellAllayEquipmentMixin}
     *
     * <p>Morph Part 4 spec §5.
     */
    static void anAllayShellShowsASameItemChange(GameTestHelper helper) {
        // Arrange
        Allay shell = MorphTestSupport.shell(helper, EntityTypes.ALLAY);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        Allay plain = MorphTestSupport.plain(helper, EntityTypes.ALLAY);
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        ItemStack sharp =
                MorphTestSupport.enchanted(helper, new ItemStack(Items.IRON_SWORD), Enchantments.SHARPNESS, 3);
        helper.assertTrue(!plain.equipmentHasChanged(sword, sharp), "control: a plain allay calls them equal");
        rider.setItemSlot(EquipmentSlot.MAINHAND, sword.copy());
        List<EquipmentSlot> changes = new ArrayList<>();
        Consumer<LivingEquipmentChangeEvent> listen = event -> {
            if (event.getEntity().equals(shell)) {
                changes.add(event.getSlot());
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, LivingEquipmentChangeEvent.class, listen);
        GameTestSupport.whenDone(helper, () -> NeoForge.EVENT_BUS.unregister(listen));

        // Act
        helper.runAfterDelay(3, () -> {
            changes.clear();
            rider.setItemSlot(EquipmentSlot.MAINHAND, sharp.copy());

            // Assert
            helper.runAfterDelay(3, () -> {
                helper.assertTrue(
                        changes.contains(EquipmentSlot.MAINHAND), "the shell reports the main hand as changed");
                helper.succeed();
            });
        });
    }
}
