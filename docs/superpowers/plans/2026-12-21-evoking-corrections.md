# Evoking corrections Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** You cannot hurt your own Bound Vexes; the game treats a Bound Vex as a tamed neutral animal; V no longer makes the "flush" sound; a vex can hold a firework rocket in its left hand and shoots it from a crossbow.

**Architecture:** `BoundVex` moves from `extends Vex` to `extends TamableAnimal implements NeutralMob`, taking along the few things it inherited (its flight control goes into `BoundVexMoveControl`). Ownership is derived from the existing summoner mark. The other three corrections are small changes in `BoundVex`, `BoundVexEvents`, `EvokingCaster`, `VexGear` and `VexShots`.

**Tech Stack:** Minecraft 26.3, NeoForge 26.3.0.23-beta (ModDevGradle), Java 25, NeoForge GameTests, JUnit 5, ArchUnit, Error Prone (`-Werror`), Spotless + palantir-java-format, pre-commit, gitlint.

**Spec:** `2026-12-21-evoking-corrections-design.md` ([the design](../specs/evoking/2026-12-21-evoking-corrections-design.md)); "spec §" below points into it, "Functional spec §" into `docs/superpowers/specs/evoking/evoking-functional-spec.md`.

## Global Constraints

- Branch `claude/evoking-corrections` in the worktree `C:\dev\spellcraft\.claude\worktrees\evoking-corrections`; run everything from its root, never from `C:\dev\spellcraft`. Push nothing. Never bump the version or create a tag.
- Decompiled Minecraft is in `C:/dev/spellcraft/build/mc-src`, NeoForge in `C:/dev/spellcraft/build/nf-src` (the worktree has no copy; every `build/mc-src` below means that folder): check every API there, never guess. `docs/api-notes.md` §21 and §22 hold the vex and gear facts.
- Main code is under `src/main/java/io/github/willrieske/spellcraft/`; paths below are relative to it unless they start with `src/`, `docs/` or `scripts/`. GameTests are in `gametest/`.
- Client-only code stays under `client/` (ArchUnit rule 1). Add no packet and no synced attachment.
- Error Prone and `-Xlint:all` run with `-Werror`. Never assign `getMoveControl()` to a local (raw type).
- Javadoc on every new class, method and constant, in the style of `BoundVex.java`. Comments that implement a functional-spec paragraph say exactly `Functional spec §4.8` (lists `Functional spec §4.8, §5.7`, no ranges). `FunctionalSpecReferencesTest` fails when a cited paragraph does not exist or when an existing one is named by no code under `src/main`, so each task edits the functional spec and the comments together.
- Tests follow `~/.claude/development-methodology.md`, *Unit test style*: Javadoc "When …, should …", `<p>Method under test: …`, `// Arrange` / `// Act` / `// Assert`. American spelling.
- GameTests: `SpellcraftGameTests.add(SHARED, "name", Class::method)`; a test whose vex flies uses `FangGameTests.addPadded(SHARED, …)`; anything that touches a scoreboard team uses the `"team_mutation"` environment and is synchronous. Discard every spawned entity through `whenDone`.
- GameTests live in main sources, so a new test compiles only with its production change. Where a step says "see it fail", write the test against existing API first and run it before the change.
- Inner loop: `./gradlew runGameTestServer "-PgameTests=spellcraft:<name or wildcard>" --console=plain > build/gt.log 2>&1; echo "exit=$?"; grep -nE "FAILED|required tests|error:" build/gt.log | tail`. Quote the "All N required tests passed" line in your report.
- `./gradlew spotlessApply` before each build. Commits: conventional, title at most 100 characters, body lines at most 80, no attribution lines. The commit gate runs `spotlessCheck` and `build`. Run `git add <paths>` and `git commit` as two separate tool calls, then check `git log -1 --oneline`.

## File Structure

```text
evoking/BoundVex.java              superclass, ownership, neutral, animal switches (1); friendly-player rule (2); rocket gift (4)
evoking/BoundVexMoveControl.java   new: the vex's flight (1)
evoking/ModEntities.java           CREATURE, allowed on Peaceful (1)
evoking/EvokingCaster.java         no Peaceful refusal (1); no sound at a V press (3)
evoking/Ghostrail.java             a Bound Vex flies by itself (1)
evoking/BoundVexEvents.java        blast push (2); rocket hurts the current target (4)
evoking/VexGear.java, VexShots.java, RaidMove.java   rockets (4)
client/evoking/BoundVexRenderer.java   extends MobRenderer (1)
gametest/BoundVexAnimalGameTests.java  new (1)
gametest/BoundVexFriendlyHitGameTests.java  new (2)
gametest/BoundVexFireworkGameTests.java  new (4)
```

---

### Task 1: A tamed, neutral animal

**Files:**

- Create: `evoking/BoundVexMoveControl.java`, `gametest/BoundVexAnimalGameTests.java`
- Modify: `evoking/BoundVex.java`, `evoking/ModEntities.java`, `evoking/EvokingCaster.java`, `evoking/VexSummons.java` (Javadoc only), `evoking/Ghostrail.java`, `client/evoking/BoundVexRenderer.java`, `client/evoking/BoundVexRenderers.java` (Javadoc only), `src/main/resources/assets/spellcraft/lang/en_us.json`, `spell/GolemMercy.java` and `spell/Allies.java` (Javadoc only)
- Modify tests: `gametest/VexGameTests.java`, `gametest/FangGameTests.java`, `gametest/BoundVexGearGameTests.java`, `gametest/ScrollMobGameTests.java`, `gametest/GameTestSupport.java`, `gametest/BoundVexCapGameTests.java`, `gametest/VillagerGhostGameTests.java`, `gametest/SpellcraftGameTests.java`, and any other test that casts a Bound Vex to `Vex`
- Modify: `docs/superpowers/specs/evoking/evoking-functional-spec.md`

**Interfaces:**

- Produces: `public final class BoundVex extends TamableAnimal implements NeutralMob`, keeping its public API, plus `public boolean isCharging()`, `public void setIsCharging(boolean)`, `public @Nullable BlockPos getBoundOrigin()`, `public void setBoundOrigin(@Nullable BlockPos)`, `public @Nullable EntityReference<LivingEntity> getOwnerReference()`, `public boolean isTame()`. `EvokingCaster.Request` loses `PEACEFUL`; `EvokingCaster.PEACEFUL_KEY` is gone.

- [x] **Step 1: Write `BoundVexMoveControl`**

```java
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
        Vec3 facing = target == null ? mob.getDeltaMovement() : target.position().subtract(mob.position());
        mob.setYRot(-((float) Mth.atan2(facing.x, facing.z)) * Mth.RAD_TO_DEG);
        mob.yBodyRot = mob.getYRot();
    }
}
```

- [x] **Step 2: Move `BoundVex` to `TamableAnimal`**

Compare with `build/mc-src/net/minecraft/world/entity/monster/Vex.java` as you go. Change the declaration to `public final class BoundVex extends TamableAnimal implements NeutralMob` (final, because the constructor now hands `this` to another class, which `-Xlint:this-escape` rejects in an open one). In the constructor drop the `xpReward` line and its comment and set `moveControl = new BoundVexMoveControl(this);`. Remove the `checkDespawn` override and imports it leaves unused. Keep the four existing `restoreFrom`/`onAddedToLevel`/`requiresCustomPersistence`/`removeWhenFarAway` overrides. Then add or change:

```java
    /** Synced: whether the vex is charging (the client swaps the texture and raises the arms), as vanilla's vex. */
    private static final EntityDataAccessor<Boolean> CHARGING =
            SynchedEntityData.defineId(BoundVex.class, EntityDataSerializers.BOOLEAN);

    /** The save tag of the bound origin: vanilla's vex tag, so vexes saved before the change of class load as before. */
    private static final String BOUND_ORIGIN_TAG = "bound_pos";

    /** Ticks between ambient sounds: a vex's 80, not an animal's 120. */
    private static final int AMBIENT_INTERVAL = 80;

    private @Nullable BlockPos boundOrigin;

    public static AttributeSupplier.Builder createAttributes() {
        return Animal.createAnimalAttributes()
                .add(Attributes.MAX_HEALTH, 14.0)
                .add(Attributes.ATTACK_DAMAGE, 4.0)
                .add(Attributes.FOLLOW_RANGE, GuardArea.FOLLOW_RANGE);
    }

    // defineSynchedData: also entityData.define(CHARGING, false);
    // addAdditionalSaveData: also output.storeNullable(BOUND_ORIGIN_TAG, BlockPos.CODEC, boundOrigin);
    // readAdditionalSaveData, right after super: boundOrigin = input.read(BOUND_ORIGIN_TAG, BlockPos.CODEC).orElse(null);
    //                                            setLeftHanded(false); // Functional spec §5.1

    /** Passes through blocks: no physics during its own tick only, and never any gravity, as vanilla's vex. */
    @Override
    public void tick() {
        noPhysics = true;
        super.tick();
        noPhysics = false;
        setNoGravity(true);
    }

    @Override
    public boolean isFlapping() {
        return tickCount % Vex.TICKS_PER_FLAP == 0;
    }

    @Override
    protected boolean isAffectedByBlocks() {
        return !isRemoved();
    }

    public boolean isCharging() { return entityData.get(CHARGING); }
    public void setIsCharging(boolean charging) { entityData.set(CHARGING, charging); }
    public @Nullable BlockPos getBoundOrigin() { return boundOrigin; }
    public void setBoundOrigin(@Nullable BlockPos origin) { boundOrigin = origin; }

    /**
     * The summoner, from the summoner mark: the mark is the one record of who owns a vex (Evoking corrections spec
     * §2.3), so {@code TamableAnimal}'s own owner field is never read. The mark is not synced: null on a client.
     * Functional spec §5.7.
     */
    @Override
    public @Nullable EntityReference<LivingEntity> getOwnerReference() {
        Optional<UUID> summoner = summonerId();
        return summoner.isPresent() ? EntityReference.of(summoner.get()) : null;
    }

    /** Tame exactly when somebody summoned it. Functional spec §5.7. */
    @Override
    public boolean isTame() {
        return summonerId().isPresent();
    }

    // NeutralMob, derived from the current target and never stored (spec §2.4). Functional spec §5.7.
    @Override
    public long getPersistentAngerEndTime() {
        return getTarget() != null ? level().getGameTime() + 1 : NO_ANGER_END_TIME;
    }

    @Override
    public void setPersistentAngerEndTime(long endTime) {}

    @Override
    public @Nullable EntityReference<LivingEntity> getPersistentAngerTarget() {
        LivingEntity target = getTarget();
        return target != null ? EntityReference.of(target) : null;
    }

    @Override
    public void setPersistentAngerTarget(@Nullable EntityReference<LivingEntity> target) {}

    @Override
    public void startPersistentAngerTimer() {}

    // What an animal does and a vex does not (spec §2.5). Functional spec §5.2, §5.7.
    @Override
    protected boolean canBeABaby() { return false; }

    @Override
    public boolean isFood(ItemStack stack) { return false; }

    @Override
    public boolean canMate(Animal partner) { return false; }

    @Override
    public @Nullable AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) { return null; }

    /** Never on a lead: a click with one does nothing. Functional spec §8.1. */
    @Override
    public boolean canBeLeashed() { return false; }

    /** No experience: summon-and-kill would farm it. Functional spec §5.2. */
    @Override
    protected int getBaseExperienceReward(ServerLevel level) { return 0; }

    @Override
    public int getAmbientSoundInterval() { return AMBIENT_INTERVAL; }

    @Override
    protected SoundEvent getAmbientSound() { return SoundEvents.VEX_AMBIENT; }

    @Override
    protected SoundEvent getDeathSound() { return SoundEvents.VEX_DEATH; }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.VEX_HURT; }

    @Override
    public float getLightLevelDependentMagicValue() { return 1.0F; }

    /** Vanilla's vex: an iron sword that does not drop by chance (the death drop marks it itself). */
    @Override
    protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        setDropChance(EquipmentSlot.MAINHAND, 0.0F);
    }
```

One-line bodies above are shorthand: Spotless expands them. Error Prone may want a comment or a suppression with a reason on the empty setters.

`finalizeSpawn` starts with what `Vex.finalizeSpawn` did, and ends right-handed:

```java
        RandomSource random = level.getRandom();
        populateDefaultEquipmentSlots(random, difficulty);
        populateDefaultEquipmentEnchantments(level, random, difficulty);
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, groupData);
        // Vanilla makes one mob in twenty left-handed, which would swap weapon and shield. Functional spec §5.1.
        setLeftHanded(false);
```

Update the class Javadoc: no longer a `Vex`; add `§5.7` to its functional-spec list. `§5.4` moves to `ModEntities`.

- [x] **Step 3: The type, the press, Ghostrail**

- `ModEntities.BOUND_VEX`: `MobCategory.CREATURE`, no `.notInPeaceful()`. Its Javadoc says a Bound Vex counts as a creature and lives on Peaceful, `Functional spec §5.2, §5.4, §5.7`.
- `EvokingCaster`: delete the `canSpawn` block, `Request.PEACEFUL`, `PEACEFUL_KEY`, and every mention of Peaceful; drop `§5.4` from its comments. Delete `message.spellcraft.peaceful_vexes` from `en_us.json`.
- `VexSummons.summon` Javadoc: `create` returns null only when the entity type cannot spawn; no Peaceful wording.
- `Ghostrail.flies`: `carrier instanceof Vex || carrier instanceof BoundVex || carrier instanceof VillagerGhost`, Javadoc to match.
- The existing `GhostrailGameTests` test `ghostrail_vex_carrier_is_left_alone` uses a Bound Vex: it is the proof of the `flies` change.
- Stale words: `client/evoking/BoundVexRenderers.java:21-22` ("vanilla's VexRenderer"), `BoundVexCapGameTests:376` ("constructor (xpReward)" is now `getBaseExperienceReward`), `VillagerGhostGameTests:380` ("an Enemy that carries a summoner mark": a Bound Vex is no `Enemy` now), `BoundVexGearGameTests:111` (cites `peacefulNotice`).
- `GolemMercy.onChangeTarget` Javadoc: a Bound Vex is no `Enemy`, but a golem one hits would still target it. `Allies` class Javadoc: correct what it says of vexes only if it is now false.

- [x] **Step 4: The renderer**

`BoundVexRenderer extends MobRenderer<BoundVex, VexRenderState, VexModel>`. Read `build/mc-src/net/minecraft/client/renderer/entity/VexRenderer.java` and repeat it:

```java
    private static final Identifier TEXTURE = Identifier.withDefaultNamespace("textures/entity/illager/vex.png");
    private static final Identifier CHARGING_TEXTURE =
            Identifier.withDefaultNamespace("textures/entity/illager/vex_charging.png");
    private static final float SHADOW_RADIUS = 0.3F;

    public BoundVexRenderer(EntityRendererProvider.Context context) {
        super(context, new BoundVexModel(context.bakeLayer(ModelLayers.VEX)), SHADOW_RADIUS);
        addLayer(new ItemInHandLayer<>(this));
        addLayer(new BoundVexRobeLayer(this));
        addLayer(new BoundVexArmorLayer(this, context));
    }

    @Override
    protected int getBlockLightLevel(BoundVex entity, BlockPos pos) {
        return 15;
    }

    @Override
    public Identifier getTextureLocation(VexRenderState state) {
        return state.isCharging ? CHARGING_TEXTURE : TEXTURE;
    }
```

`extractRenderState(BoundVex entity, …)` calls `super`, then `ArmedEntityRenderState.extractArmedEntityRenderState(entity, state, itemModelResolver, partialTicks)`, sets `state.isCharging`, then the existing body (`gear.caster = entity.isCaster()`). `createRenderState` stays.

- [x] **Step 5: Compile and repair the existing tests**

Run `./gradlew compileJava --console=plain`. In tests, a Bound Vex is no longer a `Vex`:

- `VexGameTests.vexesAround` returns `List<BoundVex>` from `BoundVex.class`; its callers follow, and `vex instanceof BoundVex` assertions that became trivial go.
- `FangGameTests` (the Nether cleanup, line 317) also discards `BoundVex.class`.
- Search every `Vex.class` and `instanceof Vex` in `gametest/` and check which kind it means.
- Replace `VexGameTests.peacefulNotice` (test name `vexes_peaceful_notice` → `vexes_work_on_peaceful`, same `"peaceful"` environment and difficulty restore): on Peaceful, `parkedVex.checkDespawn()` leaves it alive; `request(VEXES)` is `STARTED`; after `WARMUP` and `FangGameTests.step(player)` there are `VexRing.SUMMON_COUNT` new vexes besides the parked one. `Functional spec §5.4.`
- Delete `BoundVexGearGameTests.peacefulRemovalDropsGear` and its registration; drop `§5.4` from that class's list.

- [x] **Step 6: Write `BoundVexAnimalGameTests`** and register it in `SpellcraftGameTests`

These are written against the new class, so there is no red run. In `GameTestSupport`, split `reloaded` so a test can load an edited save:

```java
    /** Loads {@code tag} (a save, perhaps edited) into a fresh entity of {@code type}, as a chunk load does. */
    public static Entity loaded(ServerLevel level, EntityType<?> type, CompoundTag tag) {
        return EntityType.create(
                        type,
                        TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag),
                        level,
                        EntitySpawnReason.LOAD)
                .orElseThrow(() -> new IllegalStateException("could not load " + type));
    }
```

`reloaded` becomes `return loaded(level, entity.getType(), saved(entity));`. Test names start with `bound_vex_animal_`. Tests, each with full Javadoc:

| Test | Asserts |
|---|---|
| `is_a_tame_neutral_animal` | With `Entity entity = boundVex(…)`: `instanceof TamableAnimal`, `instanceof NeutralMob`; not `Enemy`, not `Monster`, not `Vex`; type category `CREATURE`; `isTame()`; `getOwner()` is the summoner; `summoner.isAlliedTo(entity)`; `getSoundSource()` is `NEUTRAL`. `unmarkedVex` is not tame and has a null owner reference |
| `loads_an_old_save` | A staying Caster vex with a helmet and a bound origin: `tag = GameTestSupport.saved(vex)`, remove `Owner`, `Sitting`, `InLove`, `LoveCause`, put `LeftHanded` true, `loaded(…)`: tame, same owner UUID, staying, Caster, helmet, bound origin, not left-handed |
| `loads_a_new_save` | `GameTestSupport.reloaded` keeps it tame with the same owner; an unmarked one stays untamed |
| `anger_follows_the_target` | `isAngry()` false without a target, true with one, and `getPersistentAngerTarget()` matches it; false once cleared |
| `is_no_farm_animal` | `isFood` false for wheat and beef; a click with a lead or a golden dandelion changes nothing (`isLeashed()` false) and leaves the item in hand; `setBaby(true)` leaves it adult; killed by a player who is no ally, no `ExperienceOrb` within 3 blocks |
| `flies_through_blocks` (padded) | With no goals, two blocks from a stone block and a wanted position beyond it, reaches the far side; `noPhysics` is false between ticks |
| `its_kill_counts_as_its_summoners` | A husk killed by `mobAttack(vex)` for 1000 leaves experience orbs near it (wait up to 40 ticks), a husk killed by `generic()` elsewhere leaves none |
| `its_death_is_told_to_its_summoner` | After `drainChat`, a vex killed by a husk sends its summoner exactly one chat line |
| `joins_its_summoners_later_team` (`team_mutation`) | Inside `withTeam`, adding only the summoner makes `vex.getTeam()` that team |
| `strangers_wolf_leaves_it_alone` | A wolf tamed by another player: `wantsToAttack(vex, stranger)` false; true for an unmarked vex |

In `ScrollMobGameTests` add `drops_on_a_bound_vexes_kill` beside `dropsOnAPlayerKill`, using `killedWith(helper, level -> level.damageSources().mobAttack(vex))`: one scroll. `Functional spec §15.3.`

- [x] **Step 7: Functional spec**

```markdown
**5.1 The summon.** … Each arrives holding an iron sword in its right hand; a Bound Vex is never left-handed. …
**5.4 Peaceful.** Bound Vexes live on Peaceful like any tamed animal: V summons them there, and switching a world to
Peaceful leaves them alone.
**5.7 A tamed animal.** To the game a Bound Vex is its summoner's tamed, neutral animal, not a monster. You can sleep with
vexes near your bed, golems have no quarrel with them, and another player's tamed wolves leave them alone. A mob your vex
kills gives experience and drops as if you had killed it, as with a wolf. You get a message when one of your vexes dies.
They cannot be fed, bred or put on a lead. One made with `/summon` is an untamed animal.
**15.3 The drop.** Killed by a player, or by a player's tamed animal or Bound Vex, …
```

"…" stands for the paragraph's existing words; keep each heading exactly, because `FunctionalSpecReferencesTest` reads it. In 5.2 the experience and loot sentences stay true; check the rest. Put 5.7 after 5.6. Read the whole of sections 4.6, 5, 6.5 and 15 for other sentences this makes false.

- [x] **Step 8: Verify and commit**

Run `./gradlew spotlessApply build runData --console=plain` (exit 0), then the **full** `./gradlew runGameTestServer`: a changed superclass can break any vex test. Record N from "All N required tests passed". Commit `feat(evoking): make a Bound Vex a tamed neutral animal instead of a monster`.

> **As built (`304a059`):** diverged — `mobInteract` is public and `getLightLevelDependentMagicValue` carries a deprecation suppression; reason: the vanilla sources require it.

---

### Task 2: You cannot hurt your own vexes

**Files:**

- Create: `gametest/BoundVexFriendlyHitGameTests.java`
- Modify: `evoking/BoundVex.java` (`hurtServer`, new `isFriendlyPlayer`, new `addEffect`), `evoking/BoundVexEvents.java` (`onExplosionKnockback`), `gametest/SpellcraftGameTests.java`, the functional spec

**Interfaces:**

- Consumes: `BoundVex` from Task 1.
- Produces: `boolean isFriendlyPlayer(@Nullable Entity entity)` on `BoundVex` (package-private).

- [x] **Step 1: Write the tests and see them fail.** Names start with `bound_vex_friendly_hit_`; all use `parked` vexes and set `vex.damageCooldownTime = 0` before each hit.

| Test | Asserts |
|---|---|
| `melee_does_nothing` | `player.attack(vex)` with an iron sword: full health, zero added motion, sword damage value 0, `getLastHurtByMob()` null; the same with a shield in the off hand, and no `SHIELD_BLOCK` in `drainSounds(player)`; the same for a creative player |
| `arrow_and_harming_do_nothing` | `hurtServer` with `arrow(arrow, player)` and `indirectMagic(potion, player)` returns false, full health |
| `tnt_neither_hurts_nor_pushes` | `level.explode(player, x + 1.5, y, z, 3.0F, Level.ExplosionInteraction.NONE)`: full health, `getDeltaMovement()` zero. Control: the same blast by a zombie does both |
| `lasting_effects_are_refused` | `addEffect(new MobEffectInstance(MobEffects.POISON, 200), player)` false and no effect; the same through an `AreaEffectCloud` whose owner is the player and through a `ThrownSplashPotion` of the player; `REGENERATION` from the player is accepted; `POISON` from a husk, and with a null source, is accepted |
| `a_teammates_hit_does_nothing` (`team_mutation`) | Another player on the summoner's team: `hurtServer(playerAttack(mate))` false |
| `others_still_hurt_it` | `playerAttack(stranger)` and `mobAttack(husk)` return true and lower its health |

- [x] **Step 2: Implement**

```java
    /**
     * Whether {@code entity} is a player this vex is an ally of ({@link Allies#isAllyOf}: its summoner, or a player on
     * its team), who can do it no harm (Evoking corrections spec §1). Vanilla has no such rule even for wolves, so
     * this uses the one the spells use. Functional spec §4.8.
     *
     * @param entity whoever caused the harm, or null
     * @return true when the harm is refused
     */
    boolean isFriendlyPlayer(@Nullable Entity entity) {
        return entity instanceof Player player && Allies.isAllyOf(player, this);
    }

    /**
     * Refuses a harmful effect from a friendly player: poison and wither hurt with no attacker named, so
     * {@link #hurtServer} could not refuse them later. A splash passes the thrower or the potion as the source, a
     * lingering cloud passes itself; both name their owner. Functional spec §4.8.
     */
    @Override
    public boolean addEffect(MobEffectInstance effect, @Nullable Entity source) {
        Entity from = source instanceof TraceableEntity traceable ? traceable.getOwner() : source;
        if (effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL && isFriendlyPlayer(from)) {
            return false;
        }
        return super.addEffect(effect, source);
    }
```

First lines of `hurtServer`: `if (isFriendlyPlayer(source.getEntity())) { return false; }`, with a Javadoc sentence and `§4.8`. In `BoundVexEvents.onExplosionKnockback`, after the crystal case:

```java
        if (affected instanceof BoundVex vex
                && vex.isFriendlyPlayer(explosion.getDamageSource().getEntity())) {
            event.setKnockbackVelocity(Vec3.ZERO); // the damage was refused, so the push is too: Functional spec §4.8
            return;
        }
```

- [x] **Step 3: Functional spec**, after 4.7, and in 4.2 and 10.9 as needed so neither contradicts it (a crystal you break no longer throws your vexes):

```markdown
**4.8 Your own hits.** Nothing you hit, shoot, throw or blow up hurts your Bound Vexes, in any game mode: not your sword,
arrows, thrown potions, explosions or fireworks. They are not pushed, poisoned or angered either. The same goes for a teammate's hits. Other
players can still hurt them when PvP allows. Your wolves and other pets have no such protection from you: that is
Minecraft's own rule.
```

- [x] **Step 4: Verify and commit.** `spellcraft:bound_vex_*` GameTests pass; commit `fix(evoking): stop players hurting their own Bound Vexes`.

> **As built (`1e4d3b9`):** matches plan.

---

### Task 3: The summoning sound

**Files:**

- Modify: `evoking/EvokingCaster.java`, `gametest/VexGameTests.java`, `gametest/BoundVexCapGameTests.java`, the functional spec

- [x] **Step 1: Write `VexGameTests.summonSounds`** (`vexes_summon_sounds`, padded) and see it fail: after `drainSounds`, a `STARTED` V press sends none of `EVOKER_PREPARE_SUMMON`, `EVOKER_PREPARE_ATTACK`, `EVOKER_CAST_SPELL`; after `WARMUP` and a step, the sounds contain `EVOKER_CAST_SPELL` and not `EVOKER_PREPARE_SUMMON`. `Functional spec §2.2.` Check that a Y press with a target still sends `EVOKER_PREPARE_ATTACK` (extend an existing fang test if none asserts it).

- [x] **Step 2: Implement.** Delete `prepareSound`. In `request`:

```java
        if (spell == EvokerSpell.FANGS) {
            // Vexes start silent: vanilla's summon sound is a long rush of water-like noise. Functional spec §2.2.
            playSound(level, player, SoundEvents.EVOKER_PREPARE_ATTACK);
        }
```

Correct the method's Javadoc ("prepare sound").

- [x] **Step 3: Repair `BoundVexCapGameTests`** (lines 505-530). A silent V press proves nothing about sound any more: assert the refused press sends no sound at all and gives no `CASTING_VEXES` effect, and that the control press gives the effect. Keep a control that this mock player hears sounds: `level.playSound(null, x, y, z, SoundEvents.VEX_AMBIENT, SoundSource.PLAYERS, 1.0F, 1.0F)` at the player, then `drainSounds(player)` contains it.

- [x] **Step 4: Functional spec 2.2**

```markdown
**2.2 A cast.** When a press is accepted your arms go up; for fangs you also hear the evoker's "prepare" sound, while
vexes start in silence. One second later the spell happens, with the evoker's "cast" sound (a magic poof). …
```

- [x] **Step 5: Verify and commit.** `spellcraft:vexes_*` and `spellcraft:bound_vex_cap_*` (check the real prefix) pass; commit `fix(evoking): drop the rushing sound at a vex summon`.

> **As built (`1842d38`):** matches plan.

---

### Task 4: Fireworks in the left hand

**Files:**

- Create: `gametest/BoundVexFireworkGameTests.java`
- Modify: `evoking/VexGear.java`, `evoking/VexShots.java`, `evoking/RaidMove.java`, `evoking/BoundVex.java` (`give`), `evoking/BoundVexEvents.java` (`sparesFromRocket`), `gametest/BoundVexGearGameTests.java` (`kindsAndSlots`), `gametest/SpellcraftGameTests.java`, the functional spec

**Interfaces:**

- Produces: `VexGear.Kind.FIREWORK`; `public static boolean VexGear.isLoadedRocket(ItemStack)`; `static void VexShots.rocket(BoundVex vex, LivingEntity at, ItemStack rocket)`; `static ItemStack VexShots.oneStarRocket()`.

- [x] **Step 1: `VexGear`**

`kindOf`, after the shield test: `if (stack.is(Items.FIREWORK_ROCKET)) { return Kind.FIREWORK; }`. `slotFor`: `case SHIELD, FIREWORK -> Optional.of(EquipmentSlot.OFFHAND);`. The enum constant's Javadoc: "A firework rocket: held in the off hand; a crossbow shoots it when it is loaded. Functional spec §8.14." And:

```java
    /**
     * Whether {@code stack} is a firework rocket with at least one star. A plain rocket does no damage
     * ({@code FireworkRocketEntity.dealExplosionDamage}), so a vex does not shoot one. Functional spec §8.14.
     *
     * @param stack the item
     * @return true for a rocket that can hurt
     */
    public static boolean isLoadedRocket(ItemStack stack) {
        Fireworks fireworks = stack.get(DataComponents.FIREWORKS);
        return stack.is(Items.FIREWORK_ROCKET) && fireworks != null && !fireworks.explosions().isEmpty();
    }
```

Add plain and loaded rockets to `kindsAndSlots`.

- [x] **Step 2: `VexShots` and `RaidMove`**

`rocket` takes the stack as its third parameter instead of building it; `oneStarRocket()` holds the two lines that built it; `RaidMove` calls `VexShots.rocket(vex, enemy, VexShots.oneStarRocket())`. In `launch`, `case LAUNCHER` starts:

```java
                ItemStack rocket = vex.getOffhandItem();
                if (held.getItem() instanceof CrossbowItem && VexGear.isLoadedRocket(rocket)) {
                    rocket(vex, at, rocket.copyWithCount(1)); // Functional spec §8.14
                    return;
                }
```

- [x] **Step 3: `give`.** `boolean silent = slot == EquipmentSlot.MAINHAND || VexGear.kindOf(gift) == VexGear.Kind.FIREWORK;` and one Javadoc clause: a rocket has no equip sound.

- [x] **Step 4: `sparesFromRocket`**

```java
        return source.getDirectEntity() instanceof FireworkRocketEntity
                && !(vex.isPrey(victim)
                        && (BoundVex.huntable(owner.getUUID(), victim) || victim.equals(vex.getTarget())));
```

Javadoc: the current target counts even when a patrol would not pick it (a creeper, a player, a mad golem). `Functional spec §8.14, §11.11.`

- [x] **Step 5: Write `BoundVexFireworkGameTests`.** Names start with `bound_vex_firework_`. Move `arrowsOf` and `toughen` (`BoundVexGearGameTests`) and `rockets` (`BoundVexTeamMoveRaidGameTests`) to `BoundVexTestSupport` as package-private statics and use them from all three classes. `gametest/BoundVexTestSupport.java` and `gametest/BoundVexTeamMoveRaidGameTests.java` are part of this task's files. A two-star rocket is `new Fireworks(1, List.of(FireworkExplosion.DEFAULT, FireworkExplosion.DEFAULT))`.

| Test | Asserts |
|---|---|
| `is_given_to_the_left_hand` | A click with 3 rockets: the off hand holds 1, the player 2, the sword stays in the main hand, `VEX_AMBIENT` heard |
| `swaps_with_a_shield` | Shield given over a rocket gives the rocket back, and the reverse |
| `waits_under_a_conjured_shield` | Rocket held, `conjure(OFFHAND, shield)`, `dismiss`: the rocket is back; a rocket given meanwhile waits in the stash |
| `is_saved_and_dropped` | Kept by `reloaded`; dropped when the vex dies |
| `a_crossbow_shoots_the_held_rocket` (padded) | `stayingVex` with a crossbow and the two-star rocket, a toughened husk 5 blocks east: within 130 ticks a rocket owned by the vex with two stars flies, no arrow does, the husk is hurt, and the off hand still holds one two-star rocket |
| `a_plain_rocket_is_not_shot` (padded) | Same with a plain rocket: an arrow flies, no rocket |
| `a_bow_ignores_the_rocket` (padded) | Same with a bow and the loaded rocket |
| `a_caster_does_not_shoot` (padded) | Same with `setCaster(true)`: neither for 100 ticks |
| `a_volley_still_fires_arrows` | A vex with a Multishot crossbow in its main hand and a loaded rocket in its off hand, in the Multishot scene of `BoundVexTeamMoveMultishotGameTests`: arrows fly, no rocket, and the rocket is still held |
| `the_blast_hurts_the_target_only` | `hurtServer` with `fireworks(rocketEntity, vex)`: a calm creeper is unhurt; hurt once it is `vex.getTarget()`; a cow, the summoner and a sibling vex are unhurt |

- [x] **Step 6: Functional spec.** 8.1/8.2: a firework rocket is gear (off hand). 8.4: "armor and the off-hand item". 8.6: point to 8.14. 8.11: "the main-hand item and the off-hand item". 11.11: "hurts only what your vexes would hunt, and the enemy itself". New:

```markdown
**8.14 Fireworks.** A vex can hold a firework rocket in its left hand, beside any weapon in its right. The rocket shares
that hand with the shield: giving one hands back the other. A vex with a crossbow and a rocket that has at least one
firework star shoots copies of that rocket instead of arrows, as in 8.6 and 8.7; more stars hurt more, and the rocket is
never used up. The blast reaches 5 blocks but hurts only the vex's target and what your vexes would hunt. A rocket with
no star does no damage in Minecraft, so a vex only holds it and its crossbow shoots arrows. A bow always shoots arrows.
```

- [x] **Step 7: Verify and commit.** `spellcraft:bound_vex_*` pass; commit `feat(evoking): let a Bound Vex hold and shoot firework rockets`.

> **As built (`f47360c`):** matches plan.

---

### Task 5: Documentation

**Files:**

- Modify: `README.md`, `docs/superpowers/specs/evoking/evoking-kids-guide.md`, `evoking-functional-spec.md` (header date, sources table, summary), the four amended design specs, `docs/api-notes.md`, `docs/playtest-checklist.md`, `CLAUDE.md` only if a sentence in it became false, `src/main/templates/META-INF/neoforge.mods.toml` only if its description became false

- [x] **Step 1: Player docs.** README line 20: vexes stay until they die, on Peaceful too. README and kids' guide: you cannot hurt your own vexes; they count as your pets (sleep near them, experience from their kills); the rocket row in the gear table ("A firework rocket: it holds it in its left hand. With a crossbow, it shoots it, if the rocket has a firework star.").
- [x] **Step 2: Design specs.** At each amended place add one line: `**Amended 2026-12-21:** see [Evoking corrections](2026-12-21-evoking-corrections-design.md) §N.` Places: Evoking I at the Peaceful refusal and at the V press sound; Evoking II §3.1 (twice: the type, and the Peaceful press at line 213) and §3.2; Part 3 §4.1, §4.3, §5.2; Parts 6-7 §4.4. Add the new spec to the functional spec's sources table.
- [x] **Step 3: `docs/api-notes.md`.** New `## 31. Evoking corrections: a Bound Vex as a tamed animal`: what `Vex` gave and where it lives now; `TamableAnimal`'s readers of `isTame`/`getOwnerReference` (`LivingEntity.java:1443` kill credit, `die` message, `getTeam`, `considersEntityAsAlly`); vanilla has no friendly-fire rule for pets (`Player.java:986`, sweep `:1218`); `ServerExplosion` pushes even when `hurtServer` is false; which source `addEffect` gets from a splash and from a cloud; a plain rocket does no damage; the lengths of the two evoker sounds (spec §3); the new GameTest baseline N. In §20 (lines 479-480), §21 and §22 mark the facts about Peaceful and `extends Vex` as superseded by §31.
- [x] **Step 4: Playtest checklist.** Correct lines 135, 145, 189 and 213. New section "Evoking corrections (2026-12-21)", items: hitting your vex with a sword, bow, splash of poison and TNT does nothing but the dull thud; V is silent at the press and only poofs as the vexes appear (a Caster casting Mirror still makes the long sound); vexes look as before (charging face, robe, armor, item in hand, shadow, glow in the dark); sleep with vexes around; Peaceful keeps them; a rocket shows in the left hand, weapon in the right, at rest and charging; a crossbow vex with a star rocket shoots it and the burst looks and sounds right; a vex from an existing world is intact.
- [x] **Step 5: Verify and commit.** `./gradlew test` (functional-spec references), `pre-commit run markdownlint-cli2 --all-files`; commit `docs(evoking): describe the four corrections`.

> **As built (`c626117`):** matches plan.

---

### Task 6: Whole-branch verification

- [x] **Step 1:** `./gradlew build runData --console=plain`, then the full `runGameTestServer`; quote its "All N required tests passed" line.
- [x] **Step 2:** Boot the dev client once and read `run/logs/latest.log` for errors that name `BoundVex`, a renderer, a model or a texture; stop only the client you started. If it cannot run unattended, say so.

> **As built (`1550296`):** matches plan.

---

## Divergence index

<!-- generated by plan_map.py --write-index; do not edit -->

| Task | SHA | Divergence |
|---|---|---|
| 1 | `304a059` | `mobInteract` is public and `getLightLevelDependentMagicValue` carries a deprecation suppression; reason: the vanilla sources require it. |

## Resume State

- Last completed task: Task 6: Whole-branch verification
- Commit SHA: 1550296
- Checkboxes: 31/31 ticked
- Next task: none (plan complete)
- Known-failing tests / caveats: visual and sound checks are open in docs/playtest-checklist.md
