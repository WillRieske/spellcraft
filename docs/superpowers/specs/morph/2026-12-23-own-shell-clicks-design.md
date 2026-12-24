# Spellcraft: Morph, the player's own shell is not a target (design)

**Date:** 2026-12-23
**Status:** plan written (`2026-12-24-own-shell-clicks.md`)
**Target:** Minecraft Java 26.4.1, NeoForge 26.4.1.5-beta, Java 25, ModDevGradle
**Amends:** [`2026-11-13-morph-core-design.md`](2026-11-13-morph-core-design.md) ("the core spec"): adds §6.22,
changes a sentence in §6.11, §6.15 and §14 ("Health and damage"), and adds a note in §22. A bare § number below is a paragraph of the core spec; "D2" is a decision of this file.

## Summary

A player who has become a mob sits hidden inside it and should mine, build and fight as before. Today every left-click
hits the mob they are sitting in, and that mob passes the hit on, so the player hurts themself. Blocks cannot be mined and
other mobs are hit only by luck. The cause is that the player looks out from inside the mob's body, and Minecraft counts
the body you are inside as the nearest thing in front of you.

The fix has two parts. The game no longer sees the player's own mob when it works out what the crosshair is on, so a click
reaches the block or mob behind it. And the server refuses any blow a player lands on their own mob, whatever the click
said.

## Key terms

| Term | Meaning |
|---|---|
| **Shell** | The real mob the player sits hidden inside and steers. |
| **Rider** | The player inside a shell. |
| **Crosshair pick** | Minecraft's search, each frame, for the block or entity the player is looking at. A click acts on its answer. |
| **Part** | One of the eight separate hitboxes of the ender dragon. Minecraft treats each as an entity of its own. |
| **Mixin** | A small patch to a Minecraft method, used only where no event exists. |
| **GameTest** | An automated test that runs inside a real Minecraft server. |

## 1. What goes wrong

The rider's eyes are put at the shell's eyes (§6.9), which are inside the shell's hitbox.

- `ProjectileUtil.getEntityHitResult` (`ProjectileUtil.java:94`) skips an entity that shares the viewer's vehicle, but
  only when the eyes are outside its box. When they are inside, it returns that entity at distance 0, which beats every
  block. If another entity is on the line too, the answer depends on the order the two are looked at.
- The click then runs `Player.attack(shell)`, and `Shells.onShellHurt` passes the hit to the rider.
- An ender dragon's parts are entities of their own, so the skip never applies to them: a rider who looks at the dragon's
  own body picks it.
- Measured on 2026-12-23 with a throwaway GameTest (not kept): iron golem, wolf, zombie, cow and horse shells were each picked in 84
  of 84 directions, and an attack cost the rider health and the shell none.

The same search in `BoatItem.use` (`BoatItem.java:41`) refuses to place a boat while the player's eyes are inside any
pickable entity, so a morphed player cannot place one.

## 2. Rule

New paragraph of the core spec:

> **6.22** The player's own shell is never in their way. The crosshair looks through it, so a click reaches the block or
> the mob behind it, and a boat can be placed from inside it where the boat does not touch it. The shell's body still takes
> up room, as a player's does: nothing solid can be placed inside it. A blow the player lands on their own shell does nothing.
> What the player's arrows, potions and explosions do to the shell is not a blow: it hurts the player, as it does a player
> in no shell. Everyone else sees and hits the shell as before.

## 3. Approach

Three places for the crosshair rule were weighed:

1. **Change the filter that the crosshair search is given (chosen).** `LocalPlayer` passes `EntitySelector.CAN_BE_PICKED`
   to both of its searches (the normal one and the one for items with their own reach, such as spears). Adding "and not
   the viewer's own shell" fixes both, covers dragon parts, and touches nobody else's view.
2. **Make a shell answer no to `Entity.canBePickedFromInside`.** One line, but it misses items with their own reach,
   dragon parts and the sulfur cube (which overrides the method), and it also changes what other players can click.
3. **Make a shell not pickable.** Then nobody could click or hit it. Refused.

No event covers any of it: NeoForge posts nothing between the search and the click but
`InputEvent.InteractionKeyMappingTriggered`, which can cancel the click but not send it to the block behind.

## 4. Design

### D1. The filter: `Shells.lookingThroughOwnShell`

```java
public static Predicate<Entity> lookingThroughOwnShell(@Nullable Entity viewer, Predicate<Entity> pickable)
```

Returns `pickable` itself when `viewer` is not a player in a shell. Otherwise returns `pickable` and not the viewer's
shell, where a dragon part counts as its dragon (`Collecting.resolve`). It is in common code, so GameTests can run
vanilla's own search with it.

### D2. The crosshair: `OwnShellCrosshairMixin` (client)

On `LocalPlayer`. `@ModifyExpressionValue` on the read of `EntitySelector.CAN_BE_PICKED`, `require = 1`, once in
`raycastHitResult` and once in the private static `pick`. Both have the camera entity as a parameter; it is the viewer, so
a spectator who looks through a morphed player's eyes also looks through the shell. Handlers only call D1. The handler for
`pick` is static, as `pick` is. While the shell's marker has not reached the client yet, vanilla's filter runs; a click in
that moment is refused by D4 (left) or `ShellClicks` (right).
`net.minecraft.client.player.LocalPlayer` joins `ClientMixinCheck.TARGETS`, so `runData` proves that it applies.

### D3. The boat: `OwnShellBoatMixin` (common)

On `BoatItem.use`, the same change with the player as the viewer. Vanilla's later check that the boat touches nothing
(`noCollision`) stays. Placing works on both sides, so the Mixin is common.

### D4. The refusal: `Shells.onShellHurt`

A hit whose causing entity and direct entity are both the shell's rider is canceled before it is passed on. That is every
blow by hand: `Player.attack` and a spear's `stabAttack`. The rider loses no health, the shell does not flinch and is not
knocked back.

- **Why at the damage and not at `AttackEntityEvent`:** a spear posts no such event. Vanilla spares the spear carrier's own
  mount (`PiercingWeapon.canHitEntity`), but not a dragon part, which is no vehicle: a spear used inside a dragon shell
  hits the player's own dragon today. One rule at the damage covers both.
- **Why both entities:** an arrow, a thrown potion or TNT has the rider as its cause but itself (or nothing) as the direct
  entity, and still hurts, as it hurts any player who is hit by their own (§6.15).
- **Sweeping:** a passenger is never on the ground (`Player.java:244`), and only a player on the ground sweeps. A sweep
  that another mod forces is refused by the same rule, since it has the same source.
- **A dragon shell still answers "hit".** `EnderDragon.hurt` returns true for every player's hit, also a canceled one. A
  spear that passes through the player's own dragon costs no health, but it wears, makes its hit sound and costs a little
  food. This is a limit.

### Limits

- A dragon shell can place no solid block and no boat: its box is 16 wide and 8 high, so everything in reach is inside it
  (`BlockItem.canPlace`, `BoatItem.use`'s `noCollision`). It can still mine.
- A dragon rider who shoots or throws steeply downward hits their own dragon and is hurt: vanilla spares the shooter's
  vehicle at launch, but not a dragon's parts (`Projectile.canHitEntity`). Every other shell is spared.
- A brush in a dragon shell can still be stopped by the dragon's own parts: `BrushItem` runs a search of its own. In every
  other shell that search does not see the box it starts in.
- The advancement test "looking at" (`PlayerPredicate`) can be stopped by the player's own dragon parts, and the bee and
  brain debug overlays pick the player's own shell. Both are left.

## 5. Errors

Both Mixins `require = 1`: a renamed method stops the game loudly (the client one in `runData`, the common one at server
start). A viewer that is null or no player gets vanilla's filter.

## 6. Testing

GameTests, with `ProjectileUtil.getEntityHitResult` called with the arguments `LocalPlayer.pick` uses:

- In an iron golem, a wolf, a sulfur cube (without a body item) and an ender dragon shell, the filter finds nothing in any
  direction. Each has a control: vanilla's own filter does find the shell there (the dragon when the rider looks straight
  down, at least one tick after the mount, because its tick places its parts).
- With a cow in front of an iron golem shell, the filter finds the cow.
- `AttackRange.getClosesetHit`, the search for items with their own reach, with an iron spear's range: the filter finds no
  part of the rider's own dragon; vanilla's filter finds one.
- Another player who looks at the shell still finds it; a player on an ordinary mount gets vanilla's filter object back.
- An attack by the rider on its own shell costs the rider no health; the shell's `hurtTime` stays 0 and its motion does not
  change. `PiercingWeapon.attack` with an iron spear, looking straight down from a dragon shell, costs the rider no health.
- Damage on the shell with the rider as cause and an arrow, a thrown potion or a primed TNT as direct entity still costs the
  rider health. Another player's attack does too. (These tests build the damage source: a real arrow leaves a golem shell
  without hitting it.)
- A rider in an iron golem shell with a boat in hand, who looks at a block at least 2 blocks from the shell's middle, places
  the boat.

`runData` proves D2 applies. That the live crosshair reaches blocks and mobs is for the tester: a new item in
`docs/playtest-checklist.md`, for a golem, a wolf and a dragon shell.

## 7. Documentation

The core spec: §6.22 is new; §6.15 gets "except the player's own blows (§6.22)" after "the shell passes the hit to the
player"; §6.11 gets "other" before "players and explosions" for the dragon shell; §14 "Health and damage" gets "A blow by
the rider's own hand is refused before it is passed on (§6.22)."; §22 gets a note. Also `CLAUDE.md` (the two Mixins), `docs/api-notes.md` (a new section with
the facts of §1 and D4), and the playtest checklist. The README does not describe clicks and needs no change.
