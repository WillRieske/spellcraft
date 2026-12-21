# Spellcraft: Evoking corrections (design)

**Date:** 2026-12-21
**Status:** designed
<!-- organize-docs: pinned -->
**Current behavior in one place:** [`evoking-functional-spec.md`](evoking-functional-spec.md).
**Written by:** `/one-shot`, unattended, from Will's four corrections; §8 lists the decisions Will did not state.
**Target:** Minecraft Java 26.3, NeoForge 26.3.0.23-beta, Java 25, ModDevGradle
**Amends:** [`2026-11-07-evoking-ii-design.md`](2026-11-07-evoking-ii-design.md) §3.1 (the entity type and its class),
[`2026-11-09-evoking-ii-part-3-gear-and-stay-design.md`](2026-11-09-evoking-ii-part-3-gear-and-stay-design.md) §4.1,
§4.3, §5.2 (gear kinds, the crossbow, Peaceful drops),
[`2026-11-10-evoking-ii-parts-6-7-design.md`](2026-11-10-evoking-ii-parts-6-7-design.md) §4.4 (whom a rocket hurts),
[`2026-11-06-evoking-i-design.md`](2026-11-06-evoking-i-design.md) (the sound at the V press). Each gets a one-line
pointer to this document at the amended place.

## Summary

Will asked for four corrections.

1. **You cannot hurt your own vexes.** Your sword, arrows, potions and explosions do nothing to them.
2. **A Bound Vex is a tamed animal, not a monster.** The game now treats it like your wolf. You can sleep with vexes
   around, golems have no quarrel with them, they stay on Peaceful, and what they kill gives you experience.
3. **The "toilet flush" is gone.** V makes no sound when you press it. One second later, as the vexes appear, you hear
   only the magic poof.
4. **A vex can hold a firework rocket in its left hand**, next to the weapon in its right. With a crossbow and a rocket
   that has a firework star, it shoots rockets.

## Glossary

| Term | Meaning |
|---|---|
| **Summoner mark** | The saved note on a vex of which player summoned it (`AllyAttachments.SUMMONER`). |
| **Ally rule** | `Allies.isAllyOf(player, entity)`: the one rule fangs, vexes and the Trailing flame use to spare friends. |
| **`Enemy`** | The Minecraft marker every monster class carries. Golems, beds and others look for it. |
| **`TamableAnimal`** | The Minecraft class of wolves, cats and parrots: an animal with an owner. |
| **Off hand** | The second hand slot; on a right-handed mob, the left hand. |
| **Loaded rocket** | A firework rocket with at least one firework star. A plain rocket does no damage in Minecraft. |

## 1. You cannot hurt your own vexes

**Finding.** Minecraft 26.3 has no code that stops a player hurting a tamed animal: `Player.attack` tests only
`isAttackable` and `skipAttackInteraction`, and you can kill your own wolf. Only the sword's sweep spares allies
(`Player.java:1218`). The rule to build on is therefore the mod's own ally rule.

`BoundVex.hurtServer` returns false, before the shield test, when `source.getEntity()` is a `Player` and
`Allies.isAllyOf(player, this)`. That covers melee, sweeps, arrows, tridents, harming potions, the player's TNT,
crystals and fireworks, in every game mode. It spares a teammate's vexes too, as fangs do.

A refused hit causes nothing else: no damage, knockback, shield sound, hurt sound, grudge, or durability loss.

Not covered: damage with no attacker (poison or wither already on the vex, `/kill`, the void), and players who are no
ally, who hurt the vex as before. Wolves and other pets keep vanilla's behavior: the request names vexes.

## 2. A tamed, neutral animal

### 2.1 Class and type

`BoundVex extends TamableAnimal implements NeutralMob` instead of `extends Vex`. No smaller change works: `Vex` is a
`Monster`, which is an `Enemy`, and a subclass cannot shed an interface. The entity id `spellcraft:bound_vex` and the
save tags stay, so vexes in existing worlds load unchanged.

The type becomes `MobCategory.CREATURE` and loses `notInPeaceful()`. `requiresCustomPersistence` stays true, which also
keeps vexes out of the animal spawn cap.

### 2.2 What moves over from `Vex`

`BoundVex` now owns what it inherited, copied from `Vex.java`: `isFlapping`, `isAffectedByBlocks`, the
`noPhysics`/`setNoGravity` tick, the move control, the synced charging flag, the bound origin and its `bound_pos` tag,
the three sounds, the full-bright value, the iron sword at spawn, and the attributes (14 health, 4 attack damage, on
`Animal.createAnimalAttributes()`). Not copied: the limited life and vanilla's own owner field, which Bound Vexes never
used. The ambient sound interval stays 80 ticks (animals use 120).

The flight control and the synced flag go into the class in the simplest form; the plan may put the move control in its
own file, since `BoundVex.java` is already over 1,100 lines.

### 2.3 Ownership has one source

The summoner mark stays the only record of who owns a vex. `BoundVex` overrides:

- `getOwnerReference()`: an `EntityReference` of the mark's UUID, or null.
- `isTame()`: whether the mark is present.

Everything in `TamableAnimal` reads those two, so an old vex is tame the moment it loads and the two cannot disagree. The
mark is not synced, so on a client a vex still reads as untamed; nothing there needs it. A `/summon`ed vex is an untamed
animal that does nothing, as before.

### 2.4 Neutral

`NeutralMob`'s anger is derived, not stored: the anger target is the current target and the vex is angry while it has
one. The setters do nothing. The target goals stay the only thing that decides whom a vex fights.

### 2.5 Animal behavior switched off

| Vanilla animal feature | Bound Vex |
|---|---|
| Babies, aging | `canBeABaby()` false |
| Food, love, breeding | `isFood` false, `canMate` false, `getBreedOffspring` null |
| Leads | `canBeLeashed()` false: the click table (functional spec 8.1) stays as it is |
| Experience on death (1–3) | 0, by overriding `getBaseExperienceReward` |
| Sitting | Never set; stay is the vex's own |
| The "tame an animal" advancement | Not triggered by a summon |

### 2.6 What changes in play

| Situation | Before | Now |
|---|---|---|
| Sleeping with vexes near the bed | "Monsters nearby" | Allowed |
| Snow golems, conduits, anything hunting `Enemy` | Attack vexes | Ignore them |
| Peaceful | V refused, vexes removed, gear dropped | V works, vexes stay |
| A mob your vex kills | No experience | Experience and player-only drops, as with a wolf's kill |
| A vex dies | Silent | Its summoner gets the death message, as for a pet |
| An evoker counting vexes before it summons | Counts yours | Does not |
| Another player's wolves | May attack a vex | Leave a tamed one alone |
| Sound slider | Hostile Creatures | Friendly Creatures |
| A vex with no team whose summoner joins one later | No team | Its summoner's team |

### 2.7 Code that names `Vex`, `Enemy` or Peaceful

- `Ghostrail.flies` must also accept `BoundVex`.
- `BoundVexRenderer` can no longer extend `VexRenderer` (it is a `MobRenderer<Vex, …>`). It extends
  `MobRenderer<BoundVex, VexRenderState, VexModel>` and repeats that class's shadow (0.3), held-item layer, block light
  of 15, two textures and extraction. The model, layers and state are unchanged.
- `BribeGoal`, `BoundVexEvents.onJoin` and `FleeFromViewGoal` mean the evoker's vex and stay.
- `BoundVex.checkDespawn` (gear drops on Peaceful), `EvokingCaster`'s Peaceful refusal, `Request.PEACEFUL`,
  `PEACEFUL_KEY` and its lang line are removed.
- `GolemMercy.onChangeTarget` stays: a golem a vex hits would still answer.
- `BoundVexEvents.sparesWithoutOwner` and `BoundVex.huntable` keep their code. A Bound Vex is no `Enemy` any more, so
  both already spare it; the summoner-mark tests still matter for other summoned mobs.

## 3. The summoning sound

V plays two evoker sounds. Measured from the game's files:

| Sound | When | Length | Shape |
|---|---|---|---|
| `EVOKER_PREPARE_SUMMON` | At the press | 3.5 s | Loud steady rush that slowly drains away: the flush |
| `EVOKER_CAST_SPELL` | As the vexes appear | 1.6–2.0 s | A short burst: the poof |

`EvokingCaster` plays no sound at a V press. The arms, the particles and the poof stay. Fangs keep both of their sounds.
Casters and villager ghosts, which also use the prepare sound when they cast Mirror or Ghostrail, are not a vex summoning
and keep it.

## 4. Fireworks in the left hand

### 4.1 Holding

`VexGear` gains the kind `FIREWORK`: `Items.FIREWORK_ROCKET`, plain or loaded, held in the off hand. Everything the
shield's slot does applies: one rocket is taken per click; the shield or rocket that was there comes back; it is set
aside while a team move or job uses that hand; it is saved; it drops when the vex dies; it cannot be taken back with an
empty hand. A rocket and a shield share the hand, so a vex holds one or the other. The gift is confirmed with the vex's
own sound, because vanilla plays no equip sound for a rocket.

A vex may hold a rocket with any weapon, or with none. Vanilla makes 5% of mobs left-handed, which would swap the two
hands on screen, so a Bound Vex is always right-handed: set at spawn and on load.

### 4.2 Shooting

A vex with a crossbow in its main hand and a **loaded** rocket in its off hand shoots a copy of that rocket instead of an
arrow, with the same distance, rhythm and hold-fire rule. The rocket keeps its stars and flight time, so more stars do
more damage. It is not used up. With a plain rocket the crossbow shoots arrows, since a plain rocket would never hurt
anything. A bow always shoots arrows. A Caster never shoots. The Multishot team move keeps firing arrows.

`VexShots.rocket(vex, at)` becomes `rocket(vex, at, ItemStack rocket)`: `RaidMove` passes its conjured one-star rocket,
`launch` passes a copy of the held one.

### 4.3 Whom the blast hurts

The blast reaches 5 blocks. The Raid's rule stands: it hurts only what the vex may hunt on patrol and fight. That rule
excludes creepers and players, which a vex does fight after they hurt your side, so such a target would never be hurt by
a rocket. `sparesFromRocket` therefore also lets the blast hurt the vex's **current target**, as long as it is prey.

## 5. Error handling

An off hand emptied or changed between shots is read at each shot. A summoner who is away changes nothing here: the
existing absent-summoner rule still covers a rocket in flight.

## 6. Tests

GameTests, in the project's When/should form, with existing tests changed where this design changes the behavior:

- **Own hits:** the summoner's melee, arrow, harming potion and TNT leave a vex at full health, unshielded and shielded;
  a teammate's hit does too; another player's hit (PvP on) and a zombie's still hurt.
- **Type:** a Bound Vex is a `TamableAnimal` and a `NeutralMob`, no `Enemy`, and in `CREATURE`; tame with the right owner
  when marked, untamed without the mark; a vex saved in the old format loads tame, with its post, gear and Caster flag;
  golden dandelions, leads and food do nothing; no experience on death.
- **World:** sleeping is not refused because of a vex; a snow golem does not target one; V works on Peaceful and the vexes
  survive the despawn check; a zombie a vex kills drops experience; the summoner gets the death message.
- **Flight:** still passes through blocks; Ghostrail leaves its physics alone.
- **Sound:** a V press sends no evoker sound; the summon sends `EVOKER_CAST_SPELL` and not `EVOKER_PREPARE_SUMMON`; Y
  still sends `EVOKER_PREPARE_ATTACK`.
- **Fireworks:** give, swap with a shield both ways, stash under a conjured shield, save, drop; crossbow with a loaded
  rocket shoots a rocket with the held stars and keeps the item; crossbow with a plain rocket and bow with a loaded one
  shoot arrows; a cow beside the target is unhurt; a creeper that is the current target is hurt.

`runData` proves the client classes load, not that the renderer works, so the dev client is booted once and its log read
for renderer errors. How it looks and sounds is Will's to judge, through new items in `docs/playtest-checklist.md`.

## 7. Documentation

Functional spec: 2.2, 4.2, 5.1, 5.2, 5.4, 8.2, 8.6, 8.11 and 11.11 changed; new 4.8 (own hits), 5.7 (a tamed animal), 8.14
(fireworks). Kids' guide, README, mod description, `docs/api-notes.md` (a new section, and §21's class facts),
`docs/playtest-checklist.md`.

## 8. Decisions Will did not state

1. **Peaceful no longer removes vexes and V works there.** Removal is how the game treats monsters; tamed animals stay.
2. **You can no longer get rid of a vex by hitting it.** With twelve out, only danger, another player or `/kill` frees a
   place, and armor or an off-hand item comes back only by swapping it. No dismissal is added, since none was asked for.
3. **Creative players cannot hurt their vexes either.**
4. **The request is about vexes, so wolves and other pets can still be hurt.**
5. **A crossbow shoots the rocket held beside it**, because that is what the pair does in a player's hands.
6. **No version bump.** Releasing is Will's call.
