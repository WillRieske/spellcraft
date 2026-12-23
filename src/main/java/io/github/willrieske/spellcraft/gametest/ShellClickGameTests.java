package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.morph.ShellClicks;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.armadillo.Armadillo;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.cow.MushroomCow;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.animal.golem.CopperGolem;
import net.minecraft.world.entity.animal.golem.SnowGolem;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.skeleton.Bogged;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * What another player may do to a shell by clicking it: shear, milk, dye, brush and wax, and nothing else (Morph spec
 * §14).
 */
final class ShellClickGameTests {
    private ShellClickGameTests() {}

    /** One click that must do nothing: the shell, what it is prepared with, what the clicker holds, and how. */
    private record Row(
            String label, EntityType<? extends Mob> type, ItemStack item, Consumer<Mob> prepare, boolean sneaking) {}

    /** Registers every test of this class; {@code SpellcraftGameTests} calls it once. */
    static void registerAll() {
        add("sheep_is_sheared", ShellClickGameTests::sheepIsSheared);
        add("sheep_is_dyed", ShellClickGameTests::sheepIsDyed);
        add("cow_gives_milk", ShellClickGameTests::cowGivesMilk);
        add("goat_gives_milk", ShellClickGameTests::goatGivesMilk);
        add("mooshroom_gives_milk_with_a_bucket", ShellClickGameTests::mooshroomGivesMilkWithABucket);
        add("mooshroom_gives_stew", ShellClickGameTests::mooshroomGivesStew);
        add("armadillo_drops_a_scute", ShellClickGameTests::armadilloDropsAScute);
        add("copper_golem_is_waxed", ShellClickGameTests::copperGolemIsWaxed);
        add("exposed_copper_golem_is_scraped", ShellClickGameTests::exposedCopperGolemIsScraped);
        add("snow_golem_is_sheared", ShellClickGameTests::snowGolemIsSheared);
        add("bogged_is_sheared", ShellClickGameTests::boggedIsSheared);
        add("clicks_that_do_nothing", ShellClickGameTests::clicksThatDoNothing);
        add("shears_in_the_off_hand_shear", ShellClickGameTests::shearsInTheOffHandShear);
        add("a_waxed_golem_takes_no_more_honeycomb", ShellClickGameTests::aWaxedGolemTakesNoMoreHoneycomb);
        add(
                "a_sneaking_player_does_not_tie_its_animals_to_the_shell",
                ShellClickGameTests::aSneakingPlayerDoesNotTieItsAnimalsToTheShell);
        add("the_rider_cannot_use_its_own_shell", ShellClickGameTests::theRiderCannotUseItsOwnShell);
    }

    /** Registers {@code body} as the padded test {@code shell_clicks_<name>}, in the shared batch. */
    private static void add(String name, Consumer<GameTestHelper> body) {
        FangGameTests.addPadded(SHARED, "shell_clicks_" + name, body);
    }

    /**
     * When another player clicks a sheep shell with shears, should shear it and the wool should drop.
     *
     * <p>Method under test: {@link ShellClicks#onClick}
     *
     * <p>Morph spec §14 (Shell).
     */
    static void sheepIsSheared(GameTestHelper helper) {
        // Arrange
        Sheep shell = ridden(helper, EntityTypes.SHEEP);
        ServerPlayer other = other(helper);

        // Act
        click(other, shell, new ItemStack(Items.SHEARS));

        // Assert
        helper.assertTrue(shell.isSheared(), "the sheep shell was sheared");
        helper.assertTrue(drops(helper).stream().anyMatch(drop -> drop.getItem().is(ItemTags.WOOL)), "wool dropped");
        helper.succeed();
    }

    /**
     * When another player clicks a sheep shell with red dye, should dye it red and use up one dye.
     *
     * <p>Method under test: {@link ShellClicks#onClick}
     *
     * <p>Morph spec §14 (Shell).
     */
    static void sheepIsDyed(GameTestHelper helper) {
        // Arrange
        Sheep shell = ridden(helper, EntityTypes.SHEEP);
        shell.setColor(DyeColor.WHITE);
        ServerPlayer other = other(helper);

        // Act
        click(other, shell, new ItemStack(Items.DYE.pick(DyeColor.RED), 2));

        // Assert
        helper.assertValueEqual(shell.getColor(), DyeColor.RED, "the sheep shell's color");
        helper.assertValueEqual(other.getMainHandItem().getCount(), 1, "dye left in hand");
        helper.succeed();
    }

    /**
     * When another player clicks a cow shell with an empty bucket, should end up holding a milk bucket.
     *
     * <p>Method under test: {@link ShellClicks#onClick}
     *
     * <p>Morph spec §14 (Shell).
     */
    static void cowGivesMilk(GameTestHelper helper) {
        // Arrange
        Cow shell = ridden(helper, EntityTypes.COW);
        ServerPlayer other = other(helper);

        // Act
        click(other, shell, new ItemStack(Items.BUCKET));

        // Assert
        helper.assertTrue(other.getMainHandItem().is(Items.MILK_BUCKET), "the player holds a milk bucket");
        helper.succeed();
    }

    /**
     * When another player clicks a goat shell with an empty bucket, should end up holding a milk bucket.
     *
     * <p>Method under test: {@link ShellClicks#onClick}
     *
     * <p>Morph spec §14 (Shell).
     */
    static void goatGivesMilk(GameTestHelper helper) {
        // Arrange
        Goat shell = ridden(helper, EntityTypes.GOAT);
        ServerPlayer other = other(helper);

        // Act
        click(other, shell, new ItemStack(Items.BUCKET));

        // Assert
        helper.assertTrue(other.getMainHandItem().is(Items.MILK_BUCKET), "the player holds a milk bucket");
        helper.succeed();
    }

    /**
     * When another player clicks a mooshroom shell with an empty bucket, should end up holding a milk bucket (a
     * mooshroom is a cow).
     *
     * <p>Method under test: {@link ShellClicks#onClick}
     *
     * <p>Morph spec §14 (Shell).
     */
    static void mooshroomGivesMilkWithABucket(GameTestHelper helper) {
        // Arrange
        MushroomCow shell = ridden(helper, EntityTypes.MOOSHROOM);
        ServerPlayer other = other(helper);

        // Act
        click(other, shell, new ItemStack(Items.BUCKET));

        // Assert
        helper.assertTrue(other.getMainHandItem().is(Items.MILK_BUCKET), "the player holds a milk bucket");
        helper.succeed();
    }

    /**
     * When another player clicks a mooshroom shell with a bowl, should end up holding mushroom stew.
     *
     * <p>Method under test: {@link ShellClicks#onClick}
     *
     * <p>Morph spec §14 (Shell).
     */
    static void mooshroomGivesStew(GameTestHelper helper) {
        // Arrange
        MushroomCow shell = ridden(helper, EntityTypes.MOOSHROOM);
        ServerPlayer other = other(helper);

        // Act
        click(other, shell, new ItemStack(Items.BOWL));

        // Assert
        helper.assertTrue(other.getMainHandItem().is(Items.MUSHROOM_STEW), "the player holds mushroom stew");
        helper.succeed();
    }

    /**
     * When another player clicks an armadillo shell with a brush, should make it drop a scute.
     *
     * <p>Method under test: {@link ShellClicks#onClick}
     *
     * <p>Morph spec §14 (Shell).
     */
    static void armadilloDropsAScute(GameTestHelper helper) {
        // Arrange
        Armadillo shell = ridden(helper, EntityTypes.ARMADILLO);
        ServerPlayer other = other(helper);

        // Act
        click(other, shell, new ItemStack(Items.BRUSH));

        // Assert
        helper.assertTrue(
                drops(helper).stream().anyMatch(drop -> drop.getItem().is(Items.ARMADILLO_SCUTE)), "a scute dropped");
        helper.succeed();
    }

    /**
     * When another player clicks a copper golem shell with honeycomb, should wax it (the saved weathering clock reads
     * -2) and use up the honeycomb.
     *
     * <p>Method under test: {@link ShellClicks#onClick}
     *
     * <p>Morph spec §14 (Shell).
     */
    static void copperGolemIsWaxed(GameTestHelper helper) {
        // Arrange
        CopperGolem shell = ridden(helper, EntityTypes.COPPER_GOLEM);
        ServerPlayer other = other(helper);

        // Act
        click(other, shell, new ItemStack(Items.HONEYCOMB));

        // Assert
        helper.assertValueEqual(saved(shell).getLongOr("next_weather_age", 0L), -2L, "saved next_weather_age");
        helper.assertTrue(other.getMainHandItem().isEmpty(), "the honeycomb was used up");
        helper.succeed();
    }

    /**
     * When another player clicks an exposed copper golem shell with an axe, should scrape it back to unaffected.
     *
     * <p>Method under test: {@link ShellClicks#onClick}
     *
     * <p>Morph spec §14 (Shell).
     */
    static void exposedCopperGolemIsScraped(GameTestHelper helper) {
        // Arrange
        CopperGolem shell = ridden(helper, EntityTypes.COPPER_GOLEM);
        shell.setWeatherState(WeatheringCopper.WeatherState.EXPOSED);
        ServerPlayer other = other(helper);

        // Act
        click(other, shell, new ItemStack(Items.IRON_AXE));

        // Assert
        helper.assertValueEqual(shell.getWeatherState(), WeatheringCopper.WeatherState.UNAFFECTED, "weathering");
        helper.succeed();
    }

    /**
     * When another player clicks a snow golem shell with shears, should take its pumpkin.
     *
     * <p>Method under test: {@link ShellClicks#onClick}
     *
     * <p>Morph spec §14 (Shell).
     */
    static void snowGolemIsSheared(GameTestHelper helper) {
        // Arrange
        SnowGolem shell = ridden(helper, EntityTypes.SNOW_GOLEM);
        ServerPlayer other = other(helper);
        helper.assertTrue(shell.hasPumpkin(), "setup: the snow golem wears a pumpkin");

        // Act
        click(other, shell, new ItemStack(Items.SHEARS));

        // Assert
        helper.assertFalse(shell.hasPumpkin(), "the pumpkin is gone");
        helper.succeed();
    }

    /**
     * When another player clicks a bogged shell with shears, should shear its mushrooms.
     *
     * <p>Method under test: {@link ShellClicks#onClick}
     *
     * <p>Morph spec §14 (Shell).
     */
    static void boggedIsSheared(GameTestHelper helper) {
        // Arrange
        Bogged shell = ridden(helper, EntityTypes.BOGGED);
        ServerPlayer other = other(helper);

        // Act
        click(other, shell, new ItemStack(Items.SHEARS));

        // Assert
        helper.assertTrue(shell.isSheared(), "the bogged shell was sheared");
        helper.succeed();
    }

    /**
     * When another player clicks a shell with anything outside the allowed pairs (a lead, a name tag, wheat, a
     * saddle, an empty hand, shears on a mooshroom, a water bucket on a cod) or clicks while sneaking, should change
     * nothing: the shell's save and the player's item stay as they were, the shell stays alive, and only the rider
     * rides it.
     *
     * <p>Method under test: {@link ShellClicks#onClick}
     *
     * <p>Morph spec §14 (Shell).
     */
    static void clicksThatDoNothing(GameTestHelper helper) {
        // Arrange
        List<Row> rows = List.of(
                new Row("lead on a pig", EntityTypes.PIG, new ItemStack(Items.LEAD), m -> {}, false),
                new Row("name tag on a cow", EntityTypes.COW, named(), m -> {}, false),
                new Row("wheat on a cow", EntityTypes.COW, new ItemStack(Items.WHEAT), m -> {}, false),
                new Row(
                        "saddle on a tamed horse",
                        EntityTypes.HORSE,
                        new ItemStack(Items.SADDLE),
                        m -> ((Horse) m).setTamed(true),
                        false),
                new Row("empty hand on a horse", EntityTypes.HORSE, ItemStack.EMPTY, m -> {}, false),
                new Row(
                        "empty hand on a copper golem that holds an item",
                        EntityTypes.COPPER_GOLEM,
                        ItemStack.EMPTY,
                        m -> m.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.APPLE)),
                        false),
                new Row("shears on a mooshroom", EntityTypes.MOOSHROOM, new ItemStack(Items.SHEARS), m -> {}, false),
                new Row("water bucket on a cod", EntityTypes.COD, new ItemStack(Items.WATER_BUCKET), m -> {}, false),
                new Row("shears on a pig", EntityTypes.PIG, new ItemStack(Items.SHEARS), m -> {}, false),
                new Row(
                        "shears on a sheep while sneaking",
                        EntityTypes.SHEEP,
                        new ItemStack(Items.SHEARS),
                        m -> {},
                        true),
                new Row("bucket on a cow while sneaking", EntityTypes.COW, new ItemStack(Items.BUCKET), m -> {}, true),
                new Row(
                        "shears on a baby sheep",
                        EntityTypes.SHEEP,
                        new ItemStack(Items.SHEARS),
                        m -> ((Sheep) m).setAge(-24000),
                        false),
                new Row(
                        "shears on a sheep already sheared",
                        EntityTypes.SHEEP,
                        new ItemStack(Items.SHEARS),
                        m -> ((Sheep) m).setSheared(true),
                        false));

        for (Row row : rows) {
            Mob shell = ridden(helper, row.type());
            row.prepare().accept(shell);
            ServerPlayer rider = (ServerPlayer) shell.getFirstPassenger();
            ServerPlayer other = other(helper);
            other.setShiftKeyDown(row.sneaking());
            CompoundTag before = saved(shell);
            ItemStack held = row.item().copy();

            // Act
            click(other, shell, held);

            // Assert
            String label = row.label();
            helper.assertTrue(!shell.isRemoved(), label + ": the shell is still there");
            helper.assertTrue(before.equals(saved(shell)), label + ": the shell is unchanged");
            helper.assertTrue(
                    ItemStack.matches(row.item(), other.getMainHandItem()), label + ": the player's item is unchanged");
            helper.assertTrue(shell.getPassengers().equals(List.of(rider)), label + ": nobody else rides the shell");
            shell.discard();
        }
        helper.succeed();
    }

    /**
     * When another player clicks a sheep shell with shears in the off hand (the main hand empty), should shear it: the
     * item of the hand that clicked decides.
     *
     * <p>Method under test: {@link ShellClicks#onClick}
     *
     * <p>Morph spec §14 (Shell).
     */
    static void shearsInTheOffHandShear(GameTestHelper helper) {
        // Arrange
        Sheep shell = ridden(helper, EntityTypes.SHEEP);
        ServerPlayer other = other(helper);
        GameTestSupport.hold(other, ItemStack.EMPTY);
        other.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHEARS));

        // Act
        other.interactOn(shell, InteractionHand.OFF_HAND, Vec3.ZERO);

        // Assert
        helper.assertTrue(shell.isSheared(), "the sheep shell was sheared from the off hand");
        helper.succeed();
    }

    /**
     * When another player clicks a copper golem shell that is already waxed with honeycomb, should change nothing and
     * keep the honeycomb.
     *
     * <p>Method under test: {@link ShellClicks#onClick}
     *
     * <p>Morph spec §14 (Shell).
     */
    static void aWaxedGolemTakesNoMoreHoneycomb(GameTestHelper helper) {
        // Arrange
        CopperGolem shell = ridden(helper, EntityTypes.COPPER_GOLEM);
        ServerPlayer other = other(helper);
        click(other, shell, new ItemStack(Items.HONEYCOMB));
        helper.assertValueEqual(saved(shell).getLongOr("next_weather_age", 0L), -2L, "setup: the golem is waxed");
        CompoundTag before = saved(shell);

        // Act
        click(other, shell, new ItemStack(Items.HONEYCOMB));

        // Assert
        helper.assertTrue(before.equals(saved(shell)), "the shell is unchanged");
        helper.assertValueEqual(other.getMainHandItem().getCount(), 1, "the honeycomb was kept");
        helper.succeed();
    }

    /**
     * When another player who leads a pig clicks a cow shell while sneaking, should not tie the pig to the shell (as
     * vanilla would to any cow): the pig is still led by the player.
     *
     * <p>Method under test: {@link ShellClicks#onClick}
     *
     * <p>Morph spec §14 (Shell).
     */
    static void aSneakingPlayerDoesNotTieItsAnimalsToTheShell(GameTestHelper helper) {
        // Arrange
        Cow shell = ridden(helper, EntityTypes.COW);
        ServerPlayer other = other(helper);
        Pig pig = MorphTestSupport.plain(helper, EntityTypes.PIG);
        pig.setLeashedTo(other, true);
        other.setShiftKeyDown(true);

        // Act
        click(other, shell, ItemStack.EMPTY);

        // Assert
        helper.assertTrue(other.equals(pig.getLeashHolder()), "the pig is still led by the player");
        helper.assertTrue(shell.getLeashHolder() == null, "the shell holds no lead");
        helper.succeed();
    }

    /**
     * When the rider clicks its own shell with shears, should do nothing: the rider is not "another player".
     *
     * <p>Method under test: {@link ShellClicks#onClick}
     *
     * <p>Morph spec §14 (Shell).
     */
    static void theRiderCannotUseItsOwnShell(GameTestHelper helper) {
        // Arrange
        Sheep shell = MorphTestSupport.shell(helper, EntityTypes.SHEEP);
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);

        // Act
        click(rider, shell, new ItemStack(Items.SHEARS));

        // Assert
        helper.assertFalse(shell.isSheared(), "the shell was not sheared by its own rider");
        helper.succeed();
    }

    /** A shell of {@code type} with a rider inside. */
    private static <T extends Mob> T ridden(GameTestHelper helper, EntityType<T> type) {
        T shell = MorphTestSupport.shell(helper, type);
        MorphTestSupport.rider(helper, shell);
        return shell;
    }

    /** A second survival player at the shell's place; its drops are cleared when the test ends. */
    private static ServerPlayer other(GameTestHelper helper) {
        ServerPlayer other = MorphTestSupport.player(helper);
        GameTestSupport.whenDone(helper, other::discard);
        GameTestSupport.whenDone(helper, () -> drops(helper).forEach(ItemEntity::discard));
        return other;
    }

    /** {@code player} clicks {@code shell} with {@code item} in the main hand. */
    private static void click(ServerPlayer player, Mob shell, ItemStack item) {
        GameTestSupport.hold(player, item);
        player.interactOn(shell, InteractionHand.MAIN_HAND, Vec3.ZERO);
    }

    /** Every dropped item near the hanging shell. */
    private static List<ItemEntity> drops(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Vec3 hang = helper.absoluteVec(MorphTestSupport.HANG);
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(hang, hang).inflate(6.0));
    }

    /** A name tag with a name. */
    private static ItemStack named() {
        ItemStack tag = new ItemStack(Items.NAME_TAG);
        tag.set(DataComponents.CUSTOM_NAME, Component.literal("Bob"));
        return tag;
    }

    /** What {@code mob} would save to disk now. */
    private static CompoundTag saved(Mob mob) {
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, mob.registryAccess());
        mob.saveWithoutId(output);
        return output.buildResult();
    }
}
