# Own-Shell Clicks Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Spec:** `docs/superpowers/specs/morph/2026-12-23-own-shell-clicks-design.md` ("the clicks spec"), which amends
`docs/superpowers/specs/morph/2026-11-13-morph-core-design.md` ("Morph spec")

**Status:** implemented 2026-12-24

**Goal:** A morphed player's clicks reach the block or mob behind their own shell, and a blow on their own shell does
nothing.

**Architecture:** One filter in common code, `Shells.lookingThroughOwnShell`, takes the rider's own shell out of a search.
A client Mixin gives it to both crosshair searches of `LocalPlayer`, a common Mixin gives it to `BoatItem.use`. On the
server, `Shells.onShellHurt` refuses a hit whose causing and direct entity are both the shell's rider.

**Tech Stack:** Java 25, NeoForge 26.4.1.5-beta (ModDevGradle), MixinExtras, NeoForge GameTests.

## Global Constraints

- Minecraft 26.4.1. Check every API in `C:/dev/spellcraft/build/mc-src` and `C:/dev/spellcraft/build/nf-src`. If a signature
  in this plan does not compile, find the real one there; do not guess.
- Client-only code lives under `io.github.willrieske.spellcraft.client`; common code never names it.
- Mixins: `require = 1`, thin handlers that call shared code, `@SuppressWarnings("UnusedMethod")` with the comment
  `// invoked by Mixin at runtime, not by Java code`. Add each to its Mixin JSON.
- Error Prone runs with `-Werror`. It refuses `==` on entities: use `equals`.
- Comments cite `Morph spec §6.22`; never `Functional spec §…`.
- Test docs say "When …, should …", then `<p>Method under test:`, then the spec paragraph, with `// Arrange`, `// Act`,
  `// Assert`. Every public member has Javadoc. American spelling.
- Run `./gradlew spotlessApply` before every commit. Stage and commit in separate calls. Commit messages are conventional,
  with no attribution lines. Do not push, bump the version or tag.
- A GameTest run takes 1 to 4 minutes. Use the selector given in the step; the full run is the controller's.

### Task 1: The server refuses a rider's own blow

**Files:**

- Create: `src/main/java/io/github/willrieske/spellcraft/gametest/OwnShellGameTests.java`
- Modify: `src/main/java/io/github/willrieske/spellcraft/gametest/SpellcraftGameTests.java:139` (register the class)
- Modify: `src/main/java/io/github/willrieske/spellcraft/morph/Shells.java:671-711` (`onShellHurt`)

**Interfaces:**

- Consumes: `MorphTestSupport.shell(helper, type)`, `MorphTestSupport.rider(helper, shell)`,
  `FangGameTests.addPadded(SHARED, name, body)`, `GameTestSupport.hold(player, stack)`.
- Produces: class `OwnShellGameTests` with `registerAll()`, `add(String, Consumer<GameTestHelper>)` (test ids
  `own_shell_<name>`) and `ridden(GameTestHelper, Mob)`, which Task 2 extends.

- [x] **Step 1: Write the failing tests**

Create `OwnShellGameTests.java`:

```java
package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.morph.Shells;
import java.util.Objects;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.PiercingWeapon;
import net.minecraft.world.phys.Vec3;

/**
 * A player's own shell is never in their way: their crosshair looks through it, and a blow they land on it does
 * nothing (Morph spec §6.22). The live crosshair is client code: {@code runData} proves that its Mixin applies, and the
 * tests here run vanilla's own searches with the filter the Mixin puts in.
 */
final class OwnShellGameTests {
    /** Ticks after which a dragon shell's parts sit where its tick puts them. */
    private static final int PARTS_PLACED = 3;

    private OwnShellGameTests() {}

    /** Registers every test of this class; {@code SpellcraftGameTests} calls it once. */
    static void registerAll() {
        add("the_riders_own_blow_does_nothing", OwnShellGameTests::theRidersOwnBlowDoesNothing);
        add("the_riders_spear_spares_its_own_dragon", OwnShellGameTests::theRidersSpearSparesItsOwnDragon);
        add("the_riders_own_arrow_still_hurts", helper -> theRidersOwnMissileStillHurts(helper, (level, rider) -> level
                .damageSources()
                .arrow(new Arrow(level, rider, new ItemStack(Items.ARROW), null), rider)));
        add("the_riders_own_potion_still_hurts", helper -> theRidersOwnMissileStillHurts(helper, (level, rider) -> level
                .damageSources()
                .indirectMagic(new ThrownSplashPotion(level, rider, new ItemStack(Items.SPLASH_POTION)), rider)));
        add("the_riders_own_tnt_still_hurts", helper -> theRidersOwnMissileStillHurts(helper, (level, rider) -> level
                .damageSources()
                .explosion(new PrimedTnt(level, rider.getX(), rider.getY(), rider.getZ(), rider), rider)));
    }

    /** Registers {@code body} as the padded test {@code own_shell_<name>}, in the shared batch. */
    private static void add(String name, Consumer<GameTestHelper> body) {
        FangGameTests.addPadded(SHARED, "own_shell_" + name, body);
    }

    /**
     * When the rider of an iron golem shell attacks that shell, should cost the rider no health, and the shell should
     * neither flinch nor move.
     *
     * <p>Method under test: {@link Shells#onShellHurt}
     *
     * <p>Morph spec §6.22.
     */
    static void theRidersOwnBlowDoesNothing(GameTestHelper helper) {
        // Arrange
        IronGolem shell = MorphTestSupport.shell(helper, EntityTypes.IRON_GOLEM);
        ServerPlayer rider = ridden(helper, shell);

        // Act
        rider.attack(shell);

        // Assert
        helper.assertValueEqual(rider.getHealth(), 20.0F, "the rider's health");
        helper.assertValueEqual(shell.hurtTime, 0, "the shell's flinch");
        helper.assertTrue(shell.getDeltaMovement().equals(Vec3.ZERO), "the shell is not knocked back");
        helper.succeed();
    }

    /**
     * When the rider of a dragon shell looks straight down and stabs with a spear, should cost the rider no health:
     * vanilla spares the mount of a spear's carrier, but a dragon's part is no mount.
     *
     * <p>Method under test: {@link Shells#onShellHurt}, reached from {@code PiercingWeapon.attack}
     *
     * <p>Morph spec §6.22.
     */
    static void theRidersSpearSparesItsOwnDragon(GameTestHelper helper) {
        // Arrange
        EnderDragon shell = MorphTestSupport.shell(helper, EntityTypes.ENDER_DRAGON);
        ServerPlayer rider = ridden(helper, shell);
        ItemStack spear = new ItemStack(Items.IRON_SPEAR);
        PiercingWeapon weapon = Objects.requireNonNull(spear.get(DataComponents.PIERCING_WEAPON));
        GameTestSupport.hold(rider, spear);

        helper.startSequence()
                .thenExecuteAfter(PARTS_PLACED, () -> {
                    rider.setXRot(90.0F);

                    // Act
                    weapon.attack(rider, EquipmentSlot.MAINHAND);

                    // Assert
                    helper.assertValueEqual(rider.getHealth(), 20.0F, "the rider's health");
                })
                .thenSucceed();
    }

    /**
     * When something the rider shot, threw or lit hits its shell for four, should cost the rider four health: it is not
     * a blow, and any player is hurt by their own.
     *
     * <p>Method under test: {@link Shells#onShellHurt}
     *
     * <p>Morph spec §6.15, §6.22.
     */
    private static void theRidersOwnMissileStillHurts(
            GameTestHelper helper, BiFunction<ServerLevel, ServerPlayer, DamageSource> source) {
        // Arrange
        IronGolem shell = MorphTestSupport.shell(helper, EntityTypes.IRON_GOLEM);
        ServerPlayer rider = ridden(helper, shell);

        // Act
        shell.hurtServer(helper.getLevel(), source.apply(helper.getLevel(), rider), 4.0F);

        // Assert
        helper.assertValueEqual(rider.getHealth(), 16.0F, "the rider's health: 20 - 4");
        helper.succeed();
    }

    /** A survival player inside {@code shell}, with its eyes already at the shell's eyes (its tick would do that). */
    private static ServerPlayer ridden(GameTestHelper helper, Mob shell) {
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        rider.refreshDimensions();
        shell.positionRider(rider);
        return rider;
    }
}
```

In `SpellcraftGameTests`, add `OwnShellGameTests.registerAll();` on the line after `ShellClickGameTests.registerAll();`.

- [x] **Step 2: Run the tests and see the first two fail**

Run: `./gradlew spotlessApply runGameTestServer "-PgameTests=spellcraft:own_shell_*" --console=plain`
Expected: `own_shell_the_riders_own_blow_does_nothing` and `own_shell_the_riders_spear_spares_its_own_dragon` FAIL on "the
rider's health"; the three missile tests PASS (they guard against a rule that refuses too much). If the spear test passes,
it does not reach the dragon: print `rider.getEyePosition()` and the body part's box, and fix the setup before going on.

- [x] **Step 3: Refuse the blow**

In `Shells.onShellHurt`, right after the `if` that returns for a shell with no server rider, add:

```java
        if (rider.equals(event.getSource().getEntity()) && rider.equals(event.getSource().getDirectEntity())) {
            event.setCanceled(true); // the rider's own blow; its arrows and explosions have another direct entity
            return;
        }
```

In the method's Javadoc, add before "Runs last, so it passes the amount other mods settled on.":

```java
     * A blow by the rider's own hand (it is both the causing and the direct entity: an attack, or a spear through a
     * part of its own dragon) is refused. That is asked here and not in {@code AttackEntityEvent} because a spear posts
     * no such event.
```

and change its last line to `Morph spec §6.11, §6.15, §6.22, §14 (Health and damage).`

- [x] **Step 4: Run the tests and see them pass**

Run: `./gradlew spotlessApply runGameTestServer "-PgameTests=spellcraft:own_shell_*" --console=plain`
Expected: "All 5 required tests passed".

- [x] **Step 5: Commit**

```bash
git add src/main/java
git commit -m "fix(morph): refuse a rider's own blow on its shell"
```

> **As built (`bacf942`):** diverged — the spear test passed before the fix, because Minecraft 26.4 spares a rider's own dragon itself; it stays as a guard with a control, and the Javadoc says so; reason: the plan was written from 26.3 sources left in `build/mc-src`.

### Task 2: The crosshair and boats look through the player's own shell

**Files:**

- Create: `src/main/java/io/github/willrieske/spellcraft/client/mixin/OwnShellCrosshairMixin.java`
- Create: `src/main/java/io/github/willrieske/spellcraft/mixin/OwnShellBoatMixin.java`
- Modify: `src/main/resources/spellcraft.client.mixins.json`, `src/main/resources/spellcraft.mixins.json`
- Modify: `src/main/java/io/github/willrieske/spellcraft/client/ClientMixinCheck.java:25-28` (`TARGETS`)
- Modify: `src/main/java/io/github/willrieske/spellcraft/morph/Shells.java` (after `shellOf`, line 155)
- Test: `src/main/java/io/github/willrieske/spellcraft/gametest/OwnShellGameTests.java`

**Interfaces:**

- Consumes: `OwnShellGameTests.add`, `OwnShellGameTests.ridden`, `PARTS_PLACED` (Task 1); `Shells.shellOf(Player)`;
  `Collecting.resolve(Entity)` (a dragon part gives its dragon).
- Produces: `public static Predicate<Entity> Shells.lookingThroughOwnShell(@Nullable Entity viewer, Predicate<Entity> pickable)`.

- [x] **Step 1: Write the filter as a stub, so that the tests compile**

In `Shells`, after `shellOf` (import `java.util.function.Predicate`):

```java
    /**
     * What {@code viewer} can point at: {@code pickable}, but never the shell it sits in, nor a part of it. The rider's
     * eyes are inside its shell, and vanilla's searches count a box around the eyes as the nearest thing in sight.
     * Called by {@code OwnShellCrosshairMixin} and {@code OwnShellBoatMixin}. Morph spec §6.22.
     *
     * @param viewer whose eyes the search starts at, or null
     * @param pickable vanilla's filter
     * @return {@code pickable} itself for a viewer in no shell
     */
    public static Predicate<Entity> lookingThroughOwnShell(@Nullable Entity viewer, Predicate<Entity> pickable) {
        return pickable;
    }
```

- [x] **Step 2: Write the failing tests**

Add to `OwnShellGameTests.registerAll()`:

```java
        looksThrough("iron_golem", EntityTypes.IRON_GOLEM);
        looksThrough("wolf", EntityTypes.WOLF);
        looksThrough("sulfur_cube", EntityTypes.SULFUR_CUBE);
        looksThrough("ender_dragon", EntityTypes.ENDER_DRAGON);
        add("the_rider_sees_the_cow_ahead", OwnShellGameTests::theRiderSeesTheCowAhead);
        add("a_spears_reach_looks_through_the_dragon", OwnShellGameTests::aSpearsReachLooksThroughTheDragon);
        add("another_player_still_sees_the_shell", OwnShellGameTests::anotherPlayerStillSeesTheShell);
        add("a_viewer_in_no_shell_keeps_the_filter", OwnShellGameTests::aViewerInNoShellKeepsTheFilter);
        add("the_rider_places_a_boat", OwnShellGameTests::theRiderPlacesABoat);
```

Add these members (new imports: `io.github.willrieske.spellcraft.morph.Collecting`, `java.util.List`,
`java.util.function.Predicate`, `net.minecraft.core.BlockPos`, `net.minecraft.world.entity.Entity`,
`net.minecraft.world.entity.EntitySelector`, `net.minecraft.world.entity.EntityType`,
`net.minecraft.world.entity.animal.cow.Cow`, `net.minecraft.world.entity.animal.pig.Pig`,
`net.minecraft.world.entity.projectile.ProjectileUtil`, `net.minecraft.world.entity.vehicle.boat.AbstractBoat`,
`net.minecraft.world.item.component.AttackRange`, `net.minecraft.world.level.block.Blocks`,
`net.minecraft.world.phys.AABB`, `net.minecraft.world.phys.EntityHitResult`, `org.jspecify.annotations.Nullable`):

```java
    /** A survival player's reach for blocks, the distance {@code LocalPlayer.pick} searches for entities too. */
    private static final double REACH = 4.5;

    /** Registers {@link #theRiderLooksThroughItsShell} for one kind, as {@code the_rider_looks_through_<name>}. */
    private static void looksThrough(String name, EntityType<? extends Mob> type) {
        add("the_rider_looks_through_" + name, helper -> theRiderLooksThroughItsShell(helper, type));
    }

    /**
     * When the rider of a shell looks in any direction with nothing else near, should find nothing, where vanilla's own
     * filter finds the shell (looking straight down, which meets a dragon's body too).
     *
     * <p>Method under test: {@link Shells#lookingThroughOwnShell}
     *
     * <p>Morph spec §6.22.
     */
    private static void theRiderLooksThroughItsShell(GameTestHelper helper, EntityType<? extends Mob> type) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, type);
        ServerPlayer rider = ridden(helper, shell);

        helper.startSequence()
                .thenExecuteAfter(PARTS_PLACED, () -> {
                    Entity control = picked(rider, EntitySelector.CAN_BE_PICKED, 90.0F, 0.0F);
                    helper.assertTrue(
                            control != null && shell.equals(Collecting.resolve(control)),
                            "setup: vanilla's filter finds the shell, got " + control);

                    // Act
                    Predicate<Entity> filter = Shells.lookingThroughOwnShell(rider, EntitySelector.CAN_BE_PICKED);

                    // Assert
                    for (int yaw = -180; yaw < 180; yaw += 30) {
                        for (int pitch = -90; pitch <= 90; pitch += 30) {
                            Entity found = picked(rider, filter, pitch, yaw);
                            helper.assertTrue(
                                    found == null, "nothing at pitch " + pitch + ", yaw " + yaw + ", got " + found);
                        }
                    }
                })
                .thenSucceed();
    }

    /**
     * When a cow stands in front of an iron golem shell, should find the cow.
     *
     * <p>Method under test: {@link Shells#lookingThroughOwnShell}
     *
     * <p>Morph spec §6.22.
     */
    static void theRiderSeesTheCowAhead(GameTestHelper helper) {
        // Arrange
        ServerPlayer rider = ridden(helper, MorphTestSupport.shell(helper, EntityTypes.IRON_GOLEM));
        Cow cow = MorphTestSupport.plain(helper, EntityTypes.COW);
        cow.setPos(rider.getEyePosition().add(0.0, -0.7, 2.0)); // its middle is level with the rider's eyes

        // Act
        Entity found = picked(
                rider, Shells.lookingThroughOwnShell(rider, EntitySelector.CAN_BE_PICKED), 0.0F, 0.0F);

        // Assert
        helper.assertTrue(cow.equals(found), "the rider points at the cow, got " + found);
        helper.succeed();
    }

    /**
     * When the rider of a dragon shell looks straight down with a spear's reach, should find no part of the dragon,
     * where vanilla's own filter finds one. This is the search {@code LocalPlayer} runs for an item with its own reach.
     *
     * <p>Method under test: {@link Shells#lookingThroughOwnShell}
     *
     * <p>Morph spec §6.22.
     */
    static void aSpearsReachLooksThroughTheDragon(GameTestHelper helper) {
        // Arrange
        ServerPlayer rider = ridden(helper, MorphTestSupport.shell(helper, EntityTypes.ENDER_DRAGON));
        AttackRange reach =
                Objects.requireNonNull(new ItemStack(Items.IRON_SPEAR).get(DataComponents.ATTACK_RANGE));

        helper.startSequence()
                .thenExecuteAfter(PARTS_PLACED, () -> {
                    rider.setXRot(90.0F);
                    helper.assertTrue(
                            reach.getClosesetHit(rider, 1.0F, EntitySelector.CAN_BE_PICKED) instanceof EntityHitResult,
                            "setup: vanilla's filter finds the dragon");

                    // Act
                    Predicate<Entity> filter = Shells.lookingThroughOwnShell(rider, EntitySelector.CAN_BE_PICKED);

                    // Assert
                    helper.assertFalse(
                            reach.getClosesetHit(rider, 1.0F, filter) instanceof EntityHitResult,
                            "the spear's search finds no entity");
                })
                .thenSucceed();
    }

    /**
     * When another player looks at a shell, should find the shell: only its rider looks through it.
     *
     * <p>Method under test: {@link Shells#lookingThroughOwnShell}
     *
     * <p>Morph spec §6.22.
     */
    static void anotherPlayerStillSeesTheShell(GameTestHelper helper) {
        // Arrange
        IronGolem shell = MorphTestSupport.shell(helper, EntityTypes.IRON_GOLEM);
        ridden(helper, shell);
        ServerPlayer other = MorphTestSupport.player(helper);
        GameTestSupport.whenDone(helper, other::discard);
        MockPlayers.moveTo(helper, other, MorphTestSupport.HANG.add(0.0, 0.0, 3.0));

        // Act
        Entity found = picked(
                other, Shells.lookingThroughOwnShell(other, EntitySelector.CAN_BE_PICKED), 0.0F, 180.0F);

        // Assert
        helper.assertTrue(shell.equals(found), "the other player points at the shell, got " + found);
        helper.succeed();
    }

    /**
     * When the viewer is missing, or rides an ordinary mount, should give vanilla's filter back.
     *
     * <p>Method under test: {@link Shells#lookingThroughOwnShell}
     *
     * <p>Morph spec §6.22.
     */
    static void aViewerInNoShellKeepsTheFilter(GameTestHelper helper) {
        // Arrange
        Pig pig = MorphTestSupport.plain(helper, EntityTypes.PIG);
        ServerPlayer rider = MorphTestSupport.rider(helper, pig);
        Predicate<Entity> vanilla = EntitySelector.CAN_BE_PICKED;

        // Act & Assert
        helper.assertTrue(vanilla.equals(Shells.lookingThroughOwnShell(null, vanilla)), "no viewer");
        helper.assertTrue(vanilla.equals(Shells.lookingThroughOwnShell(rider, vanilla)), "a pig's rider");
        helper.succeed();
    }

    /**
     * When the rider of an iron golem shell uses a boat on a floor three blocks ahead, should place the boat: vanilla
     * places none while the player's eyes are inside an entity.
     *
     * <p>Method under test: {@code OwnShellBoatMixin}
     *
     * <p>Morph spec §6.22.
     */
    static void theRiderPlacesABoat(GameTestHelper helper) {
        // Arrange: the floor's top is level with the shell's feet
        ServerPlayer rider = ridden(helper, MorphTestSupport.shell(helper, EntityTypes.IRON_GOLEM));
        BlockPos below = BlockPos.containing(MorphTestSupport.HANG).below();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = 2; dz <= 4; dz++) {
                helper.setBlock(below.offset(dx, 0, dz), Blocks.STONE);
            }
        }
        Vec3 spot = helper.absoluteVec(MorphTestSupport.HANG.add(0.0, 0.0, 3.0));
        Vec3 look = spot.subtract(rider.getEyePosition());
        rider.setYRot(0.0F);
        rider.setXRot((float) Math.toDegrees(Math.atan2(-look.y, look.z)));
        GameTestSupport.hold(rider, new ItemStack(Items.OAK_BOAT));

        // Act
        GameTestSupport.useHeldViaServer(rider);

        // Assert
        List<AbstractBoat> boats =
                helper.getLevel().getEntitiesOfClass(AbstractBoat.class, new AABB(spot, spot).inflate(1.0));
        GameTestSupport.whenDone(helper, () -> boats.forEach(Entity::discard));
        helper.assertValueEqual(boats.size(), 1, "the number of boats placed");
        helper.succeed();
    }

    /**
     * What {@code viewer} points at, by the search {@code LocalPlayer.pick} runs when no block is near.
     *
     * @param viewer whose eyes the search starts at
     * @param filter what can be picked
     * @param pitch the look's pitch (90 is straight down)
     * @param yaw the look's yaw (0 is south)
     * @return the entity, or null
     */
    private static @Nullable Entity picked(ServerPlayer viewer, Predicate<Entity> filter, float pitch, float yaw) {
        Vec3 eyes = viewer.getEyePosition();
        Vec3 reach = Vec3.directionFromRotation(pitch, yaw).scale(REACH);
        AABB box = viewer.getBoundingBox().expandTowards(reach).inflate(1.0);
        EntityHitResult hit =
                ProjectileUtil.getEntityHitResult(viewer, eyes, eyes.add(reach), box, filter, REACH * REACH);
        return hit == null ? null : hit.getEntity();
    }
```

- [x] **Step 3: Run the tests and see them fail**

Run: `./gradlew spotlessApply runGameTestServer "-PgameTests=spellcraft:own_shell_*" --console=plain`
Expected: the four `the_rider_looks_through_*` tests, `a_spears_reach_looks_through_the_dragon` and
`the_rider_places_a_boat` FAIL on their last assertion, none on a "setup:" one. `the_rider_sees_the_cow_ahead` may fail or
pass: vanilla's answer depends on the order of the two mobs. The other two and Task 1's five PASS.

- [x] **Step 4: Write the filter**

Replace the stub's body:

```java
        Mob shell = viewer instanceof Player player ? shellOf(player) : null;
        if (shell == null) {
            return pickable;
        }
        return entity -> !shell.equals(Collecting.resolve(entity)) && pickable.test(entity);
```

- [x] **Step 5: Write the two Mixins**

`client/mixin/OwnShellCrosshairMixin.java`:

```java
package io.github.willrieske.spellcraft.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.willrieske.spellcraft.morph.Shells;
import java.util.function.Predicate;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The crosshair looks through the player's own shell, so a click reaches the block or mob behind it. A morphed player's
 * eyes are inside their shell, and vanilla's searches then answer the shell, before any block. No event sits between
 * the search and the click that could name another target. Two searches read the filter: {@code raycastHitResult} for
 * an item with its own reach (a spear), and {@code pick} for the rest. Both {@code require = 1}.
 *
 * <p>Morph spec §6.22.
 */
@Mixin(LocalPlayer.class)
abstract class OwnShellCrosshairMixin {
    /**
     * Takes the viewer's own shell out of the search for an item with its own reach.
     *
     * @param pickable vanilla's filter
     * @param partialTicks the frame's part of a tick
     * @param cameraEntity whose eyes the search starts at
     * @return the filter to search with
     */
    @ModifyExpressionValue(
            method = "raycastHitResult",
            at =
                    @At(
                            value = "FIELD",
                            target =
                                    "Lnet/minecraft/world/entity/EntitySelector;CAN_BE_PICKED:Ljava/util/function/Predicate;"),
            require = 1)
    @SuppressWarnings("UnusedMethod") // invoked by Mixin at runtime, not by Java code
    private Predicate<Entity> spellcraft$itemReachLooksThroughOwnShell(
            Predicate<Entity> pickable, float partialTicks, Entity cameraEntity) {
        return Shells.lookingThroughOwnShell(cameraEntity, pickable);
    }

    /**
     * Takes the viewer's own shell out of the normal search. Static, as {@code pick} is.
     *
     * @param pickable vanilla's filter
     * @param cameraEntity whose eyes the search starts at
     * @return the filter to search with
     */
    @ModifyExpressionValue(
            method = "pick",
            at =
                    @At(
                            value = "FIELD",
                            target =
                                    "Lnet/minecraft/world/entity/EntitySelector;CAN_BE_PICKED:Ljava/util/function/Predicate;"),
            require = 1)
    @SuppressWarnings("UnusedMethod") // invoked by Mixin at runtime, not by Java code
    private static Predicate<Entity> spellcraft$crosshairLooksThroughOwnShell(
            Predicate<Entity> pickable, Entity cameraEntity) {
        return Shells.lookingThroughOwnShell(cameraEntity, pickable);
    }
}
```

`mixin/OwnShellBoatMixin.java`:

```java
package io.github.willrieske.spellcraft.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.willrieske.spellcraft.morph.Shells;
import java.util.function.Predicate;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A morphed player can place a boat. {@code BoatItem.use} gives up while the player's eyes are inside any entity, and a
 * morphed player's are always inside their shell. No event reaches that check. Vanilla's later check, that the boat
 * touches nothing, still counts the shell. {@code require = 1}.
 *
 * <p>Morph spec §6.22.
 */
@Mixin(BoatItem.class)
abstract class OwnShellBoatMixin {
    /**
     * Takes the player's own shell out of the check.
     *
     * @param pickable vanilla's filter
     * @param level the level
     * @param player the player who uses the boat
     * @return the filter to check with
     */
    @ModifyExpressionValue(
            method = "use",
            at =
                    @At(
                            value = "FIELD",
                            target =
                                    "Lnet/minecraft/world/entity/EntitySelector;CAN_BE_PICKED:Ljava/util/function/Predicate;"),
            require = 1)
    @SuppressWarnings("UnusedMethod") // invoked by Mixin at runtime, not by Java code
    private Predicate<Entity> spellcraft$boatIgnoresOwnShell(Predicate<Entity> pickable, Level level, Player player) {
        return Shells.lookingThroughOwnShell(player, pickable);
    }
}
```

Add `"OwnShellCrosshairMixin"` to `client` in `spellcraft.client.mixins.json` (after `"MouseHandlerMixin"`), and
`"OwnShellBoatMixin"` to `mixins` in `spellcraft.mixins.json` (after `"EnchantmentMenuMixin"`). Add
`"net.minecraft.client.player.LocalPlayer"` to `ClientMixinCheck.TARGETS`.

- [x] **Step 6: Run the tests, the build and `runData`**

Run: `./gradlew spotlessApply runGameTestServer "-PgameTests=spellcraft:own_shell_*" --console=plain`
Expected: "All 14 required tests passed".

Run: `./gradlew build runData --console=plain`
Expected: BUILD SUCCESSFUL (`runData` applies `OwnShellCrosshairMixin`), and `git status --short` shows only this task's files.

- [x] **Step 7: Prove that `runData` would catch a broken crosshair Mixin**

Change `method = "pick"` to `method = "pickX"`, run `./gradlew runData --console=plain`, and see it FAIL naming
`OwnShellCrosshairMixin` or `LocalPlayer`. Change it back.

- [x] **Step 8: Commit**

```bash
git add src/main
git commit -m "fix(morph): look through the player's own shell"
```

> **As built (`81f829b`):** diverged — the handlers also suppress `UnusedVariable`, and the two spear tests share `spearReach()`; reason: Error Prone flags parameters that only hold a place, and the Task 1 review asked for the control.

### Task 3: Documentation

**Files:**

- Modify: `docs/superpowers/specs/morph/2026-11-13-morph-core-design.md` (§6.11, §6.15, new §6.22, §14, §22)
- Modify: `CLAUDE.md:85` (after the Part 3 Mixin list), `docs/api-notes.md` (end), `docs/playtest-checklist.md:490`

**Interfaces:**

- Consumes: the names built by Tasks 1 and 2.

- [x] **Step 1: Amend the core spec**

- §6.11 (line 289): "An ender dragon shell is hurt only by players and explosions, as the dragon is." becomes "An ender
  dragon shell is hurt only by other players and explosions, as the dragon is."
- §6.15 (line 308): "and the shell passes the hit to the player (§6.7): the player's" becomes "and the shell passes the hit
  to the player (§6.7), except the player's own blows (§6.22): the player's".
- After §6.21, add:

```markdown
**6.22** The player's own shell is never in their way. The crosshair looks through it, so a click reaches the block or
the mob behind it, and a boat can be placed from inside it where the boat does not touch it. The shell's body still takes
up room, as a player's does: nothing solid can be placed inside it. A blow the player lands on their own shell does nothing.
What the player's arrows, potions and explosions do to the shell is not a blow: it hurts the player, as it does a player
in no shell. Everyone else sees and hits the shell as before.
```

- §14 "Health and damage", after the sentence that ends "through a NeoForge damage event; the shell itself loses no health but
  still flinches.": add "A blow by the rider's own hand is refused before it is passed on (§6.22)."
- At the end of §22, add:

```markdown
- **Own-shell clicks (after Part 3).** Until 2026-12-24 every click of a morphed player hit their own shell, and so
  themself: their eyes are inside its box, and vanilla's crosshair search answers that box first. §6.22 is new;
  `2026-12-23-own-shell-clicks-design.md` has the design and its limits (a dragon shell can place nothing solid, and a
  dragon rider who shoots steeply downward hits their own dragon).
```

- [x] **Step 2: Name the Mixins in `CLAUDE.md`**

After "Part 3 adds no synced attachment." add:

```markdown
  The own-shell clicks fix adds two (Morph spec §6.22): `OwnShellCrosshairMixin` (client; the filter of both crosshair searches
  in `LocalPlayer`) and `OwnShellBoatMixin` (common; `BoatItem.use`, which gives up while the eyes are inside an entity).
  No event sits between those searches and the click.
```

- [x] **Step 3: Add the facts to `docs/api-notes.md`**

At the end:

```markdown
## 34. The crosshair from inside a mob (2026-12-24)

Verified on 26.4.1.

- **Two searches.** `LocalPlayer.raycastHitResult` (`client/player/LocalPlayer.java:1291`) first asks
  `AttackRange.getClosesetHit` when the held item has an `ATTACK_RANGE` (only spears do), then the private static `pick`. Both
  read `EntitySelector.CAN_BE_PICKED`.
- **Inside a box.** `ProjectileUtil.getEntityHitResult(Entity, …, double)` (`ProjectileUtil.java:97`) returns an entity
  whose box holds the eyes at distance 0, before any block. It skips an entity of the viewer's own vehicle only when the eyes
  are outside its box. `Entity.canBePickedFromInside` is true but for a sulfur cube with an item.
- **Dragon parts** are entities with no vehicle of their own, so every "same vehicle" test misses them: the crosshair,
  `PiercingWeapon.canHitEntity` and `Projectile.canHitEntity`.
- **`BoatItem.use`** returns `PASS` while the eyes are inside any pickable entity (`BoatItem.java:41`).
- **A spear posts no `AttackEntityEvent`:** `PiercingWeapon.attack` calls `Player.stabAttack`. `Player.attack` posts it.
- **`EnderDragon.hurt`** returns true for a player's hit even when the damage event was canceled.
- **No sweep from a mount:** `Player.tick` takes a passenger off the ground (`Player.java:244`), and a sweep needs the ground.
```

- [x] **Step 4: Add the playtest items**

In `docs/playtest-checklist.md`, after the "Mining:" item:

```markdown
- [x] Clicks (survival, `/gamerule pvp true`): in an iron golem shell, left-click the air: your hearts do not move. Hold
  left-click on a stone block: it cracks and breaks. Hit a cow in front of you: the cow is hurt, not you. Right-click with a
  torch and with a boat on the ground two or three blocks ahead: each is placed. Repeat the first three in a wolf shell,
  with an iron spear (`/give @s minecraft:iron_spear`) too.
- [x] Clicks in an ender dragon shell: look straight down and left-click with an empty hand, then with an iron spear: you
  are not hurt. Known limits: you cannot place a block or a boat (everything in reach is inside the dragon's box), and an
  arrow shot steeply downward hits you.
```

- [x] **Step 5: Lint and commit**

Run: `npx --yes markdownlint-cli2 "docs/**/*.md" CLAUDE.md`
Expected: 0 errors.

```bash
git add docs CLAUDE.md
git commit -m "docs(morph): describe clicks from inside a shell"
```

> **As built (`0f3669b`):** diverged — line numbers and the facts on spears, shots and dragon parts were corrected to 26.4, two limits went away, and `CLAUDE.md` names the 26.4 sources jar; reason: as Task 1.

## Final checks (controller)

- [x] `./gradlew build` and the full `./gradlew runGameTestServer`: "All 1368 required tests passed" (1353 + 15, one added by the branch review).
- [x] The clicks spec's Status becomes `implemented <date> via` this file; this plan gets a Status line.

## Divergence index

<!-- generated by plan_map.py --write-index; do not edit -->

| Task | SHA | Divergence |
|---|---|---|
| 1 | `bacf942` | the spear test passed before the fix, because Minecraft 26.4 spares a rider's own dragon itself; it stays as a guard with a control, and the Javadoc says so; reason: the plan was written from 26.3 sources left in `build/mc-src`. |
| 2 | `81f829b` | the handlers also suppress `UnusedVariable`, and the two spear tests share `spearReach()`; reason: Error Prone flags parameters that only hold a place, and the Task 1 review asked for the control. |
| 3 | `0f3669b` | line numbers and the facts on spears, shots and dragon parts were corrected to 26.4, two limits went away, and `CLAUDE.md` names the 26.4 sources jar; reason: as Task 1. |
