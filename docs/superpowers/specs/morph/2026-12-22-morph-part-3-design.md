# Spellcraft: Morph, Part 3 "morphing" (design)

**Date:** 2026-12-22
**Status:** implemented 2026-12-22 via `2026-12-22-morph-part-3.md`; playtest pending
**Target:** Minecraft Java 26.3, NeoForge 26.3.0.23-beta, Java 25, ModDevGradle
**Amends:** [`2026-11-13-morph-core-design.md`](2026-11-13-morph-core-design.md) ("the core spec"). This is its build
step 3 (§16), plus what its §20 and §21 left for "Part 3". A bare § number below is a paragraph of the core spec; "D7" is
a decision of this file. Where the two disagree, this file wins and the core spec is corrected with the code.

## Summary

Parts 1 and 2 built the mob you can ride inside and the library of mobs you collected. Part 3 joins them: you click a
mob in the Morph Library, say yes, and over three seconds you become it. You are hidden inside a real mob, your hearts
become the mob's hearts, and the world treats you as that mob. Picking Yourself turns you back in a cloud of smoke. If the
mob is too big for the space, blocks in its way break; if they cannot break, the change runs backward and you are told
there is not enough room. This part also covers what happens around being a mob: dying, sleeping, breathing,
potions, portals, other players shearing or milking you, and mobs you hit fighting back.

Not in this part: armor and held items drawn on the mob, the extra armor slots and the inventory screen (Part 4), and the
info page with ranks and family trees (Part 5).

## Key terms

| Term | Meaning |
|---|---|
| **Shell** | The real mob the player sits hidden inside and steers. |
| **Rider** | The player inside a shell. |
| **Kind** | One type of mob: wolf, cow, wither. |
| **Entry** | What the library remembers for one kind: the exact mob's look, name tag and owner. |
| **Morph state** | A saved note on the player: which kind they are, and how far a running change has got. |
| **The change** | The three seconds in which a shell slides to its true size. |
| **Reversal** | The change running backward because there is no room. |
| **Shift** | Minecraft moving a mob that grew into a wall to open space beside it. |
| **Share** | Health as a fraction of full health. |
| **Shared effect** | A potion effect of the player that is copied to the shell because it acts on the body (speed, water breathing). |
| **GameTest** | An automated test that runs inside a real Minecraft server. |
| **Mixin** | A small patch to a Minecraft method, used only where no event exists. |
| **Pure core** | Code with no Minecraft imports (`spell.rules`), tested with plain unit tests. |

## 1. Scope

**In:** §1.7 (turning back), §2.11, §4.6 on a kind, §4.10, all of §6 except what §6.8 says about a horse shell's
inventory key (Part 4), all of §7 except the extra slots in §7.5 (Part 4), the `MorphRequest` packet (§15), the hidden
rider, the hidden own shell, the hidden mount health bar (§15 Drawing), the ally rule (§19), the four brain mobs (§20),
and deleting `/morphprobe`.

**Out:** §8 and the inventory screen and key (Part 4); §4.11, §5 and the rank item (Part 5); flying and swimming
movement and mob attacks (piece 2).

**Left as built, on purpose:** the dragon's stand-in flight; squid, glow squid and shulker shells that cannot move; the
steering speed of the kinds whose speed attribute is 0.7 (the playtest asks whether they need a cap).

## 2. Approach

Three ways to drive a morph were weighed:

1. **State on the player, one tick rule that repairs it (chosen).** A saved morph state says what the player should be.
   Every tick, one check compares it with what is true (is the player in a live shell, alive, not a spectator, still
   under Morphation?) and changes the player back when they disagree. Every way out of a morph, foreseen or not, ends in the
   same method.
2. State on the shell only. No second copy to disagree, but a lost shell then leaves the player with a mob's health and
   no record of why.
3. An event handler for each way out (effect removed, dismount, removal, game mode). Fast to react, but each missed path is a
   stuck player.

Events are still used where the timing matters: death and travel.

## 3. Units

| Unit | Package | Job |
|---|---|---|
| `MorphRules` (grows) | `spell.rules` | `carryHealth`, `slideTicks`, `breath`; the slide numbers it already has |
| `MorphState` | `morph` | The saved morph state: the kind, and the running change if any |
| `Morphing` | `morph` | The one way in and out: `request`, `morph`, `changeBack`, `end`, the per-tick check, death |
| `MorphChange` | `morph` | One tick of the change: grow, shift, test the room, break blocks, reverse, finish |
| `MorphRoom` | `morph` | Questions about space: which blocks are in a box, and may they break |
| `FreeSpots` | `evoking` | The nearest spot where a box fits; taken out of `Ghostrail`, which then uses it |
| `MorphBody` | `morph` | The player's borrowed health and natural armor (two attribute modifiers) |
| `MorphSmoke` | `morph` | The swirl of the change and the 15-second cloud |
| `ShellTravel` | `morph` | The travel handlers, moved out of `Shells` and changed to call `Morphing.changeBack` |
| `ShellTargets` | `morph` | Who hunts whom: which mobs may hunt a rider and who fights the shell instead (`onTarget`, `isProvoked`, `settle`, `dropAll`, and `onHunterTick` for the brain mobs), moved out of `Shells` |
| `ShellEffects` | `morph` | Potion effects between shell and rider, both ways |
| `ShellLife` | `morph` | Breath and sleep: what the rider and shell do together each tick |
| `ShellClicks` | `morph` | What other players may do to a shell by hand (moved out of `Shells`) |
| `Shells` (shrinks) | `morph` | Stays the mechanism: marker, steering, mounting (`enter`, `release`, `feetOf`), damage passing, size (`setScale`, `clearScale`, `tellRider`), the dragon's flight, and keeping a shell from despawning, dropping or converting. It knows nothing of `ShellTargets` beyond calling `dropAll` and `settle` |
| `MorphRequest`, `MorphNetwork` | `morph` | The serverbound packet and its handler |
| `ConfirmMorphScreen`, `MorphLibraryScreen` | `client.morph` | The "Are You Sure?" box and the clicks that open it |
| `ShellHiding` | `client.morph` | Hides riders, and the viewer's own shell in first person |
| `MountMessage`, `ShellMountMessageCheck` | `client.morph` | Holds the "Press Shift to dismount" line for one tick; makes `runData` load the client Mixin's target |
| `ModelExtents`, `MobPictures` | `client.morph` | Measure and draw a mob's picture for the grid and the box; the turning picture is sized by the mob's own model (`MorphGrid.turnedFit`) |

`Shells` knows nothing of `Morphing`: `Morphing` calls `Shells`, never the reverse. `MorphProbe` and its GameTests are deleted.

## 4. Data

**Morph state** (player attachment `morph_state`, saved, not copied on death, not synced):

- `kind`: the kind the player is.
- `change`, only while a change runs: `ticks` done, `startScale`, `reversing`, and `from`: the entry of the shape being
  left (absent when that is Yourself).

No attachment means the player is themself. The client needs no copy: the shape it outlines (§4.6) is the kind of the
shell its own player sits in.

**D1. `from` is an entry, not the old shell's full save** (the core spec says "saved data"). `MorphEntry.of(oldShell)` is
taken when the change starts, so a wolf dyed or a sheep sheared while the player was in it comes back that way, with no
second saved format. What is lost is only timers (a copper golem's time to its next stage).

**D2. The health and armor modifiers are permanent (saved) modifiers, not transient ones** (§14 says transient). Vanilla
loads attributes, then health, and clamps health to the maximum at that moment, so with a transient modifier a wither at 280
health would log in at 20. Both use fixed ids (`spellcraft:morph_health`, `spellcraft:morph_armor`) and
add-or-replace, and the tick check removes them from a player with no morph state. The shell's scale modifier is saved too, for
the time of the change, and a shell refreshes its size as it joins a level, so a login during a change never shows (or squeezes)
the mob at full size for a tick.

## 5. Morphing

`MorphRequest` holds an optional kind id; empty means Yourself. The server ignores it unless the player is alive, not a
spectator, not asleep, has Morphation, is not in a change, is not already that shape, and (for a kind) has a
readable entry of it. (§6.1)

**Into a kind:**

1. Work out the old shape's width and height: the shell's box now, or the player's own box at that moment (a crawling
   player is 0.6 tall, so the shell starts no taller, §6.3).
2. `MorphEntry.create` builds the mob, `Shells.setScale` gives it its start size, and only then `Shells.enter` puts it at the old shape's feet, so no
   client ever sees it at full size first. The old shell is discarded once the new mob exists. The fall so far moves along (from
   player to shell, shell to shell, and back in section 7), so a change of shape never cancels a fall.
3. The player's health and armor modifiers are replaced and health is set by `carryHealth`.
4. Effects the new kind is immune to are removed from the player (**D3**; §6.19 says only that they are not gained).
5. The morph state is written with the change at tick 0.

If the mob cannot be built (a monster on Peaceful, a kind switched off), nothing changes and the player is told "You
cannot morph into Zombie here."

**D4. The new shell stands where the old one stood.** Vanilla's dismount puts a rider on top of the old mob;
`Shells.release` now returns the rider to the shell's feet, so a chain of morphs does not climb.

**Health.** `carryHealth(health, oldMax, newMax)` is `max(1, floor(health * newMax / oldMax))`, never above `newMax`. One
point is half a heart (§6.7). It is only ever called for a living player. The health modifier adds the kind's full health minus the player's base full health, so a
health-boost effect still counts on top. Natural armor adds the kind's own armor and toughness.

## 6. The change

`MorphChange` runs once per tick, after the shell's own tick, on the server.

**D5. The change is `changeSeconds` long** (server config, `morph` section, default 3, 1 to 60), of which the first two
thirds slide the size and the last third is the swirl. `smokeSeconds` (default 15, 1 to 3600) is the smoke. Both were
promised by §14 (Config).

**One growing step:**

1. Set the scale for this tick and refresh the shell's size at once. Vanilla's own shift runs inside that call.
2. For a slime, magma cube or sulfur cube, which vanilla puts back, call the shift again under vanilla's conditions (it grew;
   the new box is at most 4 wide and tall).
3. If the shell moved, send its rider vanilla's own "your vehicle is here" packet (`ClientboundMoveVehiclePacket`).
   The rider's client steers the shell and ignores ordinary position updates, so without this its next move would undo
   the shift.
4. List the blocks whose collision shape meets the shell's box. If the box leaves the world border or the build height,
   or any listed block may not be broken, start the reversal and break nothing. Otherwise break them all, with drops.

A block may be broken when its destroy speed is not negative, `EventHooks.canEntityGrief` allows it, and
`EventHooks.onEntityDestroyBlock` is not canceled. (`CommonHooks.canEntityDestroy` is not used: see D6.)

**D6. Dragon and wither shells break what a player could break.** Vanilla's extra lists for those two (obsidian and end
stone for the dragon) are not used: §6.6 names only blocks that survival cannot break.

**D7. A vex shell is shifted like any other small mob.** §6.5 excepted it because vanilla skips the shift inside a vex's
own tick; the step runs outside that tick. §6.5 is corrected.

**Kinds that ignore scale** (the ender dragon) are at full size from the first step, so step 4 runs once on the whole box.

**The reversal.** The player is told "Not enough room to morph into Ender Dragon." The ticks count back down with the
same size line, and no block is tested or broken. At 0: from Yourself, the player is put back with their share and no smoke;
from a mob, the old shell is built again from `from`, at full size and with no new change, at the nearest spot within 8
blocks where its whole box is free (the player may have walked into a low gap while small). With no such spot, or if it
cannot be built, the player becomes themself.

**Swirl.** During the last third, portal and enchant particles sent from the server ring the shell's box.

**A login during a change** resumes it at the saved tick and size (D2).

## 7. Changing back, dying, travel

`Morphing.changeBack(player)` is the one way back: free the rider, discard the shell, place the player, remove the
modifiers with the share kept, clear the morph state, leave the smoke. `end` is the same without smoke, for a reversal and
a death. **On a death health is not touched: it stays 0.** (`carryHealth` would lift it to half a heart, and a player whose items
have dropped would be alive again.)

**Placing (§7.4).** At the shell's feet if a standing player fits. Otherwise the nearest spot within 8 blocks where a
standing player fits: one with a floor first, else one with no liquid and no fire. This is the search Ghostrail already does
when it ends inside blocks; it moves to a shared class, `FreeSpots`, that both use. If there is no spot, the player stays at
the shell's feet, where vanilla makes them crawl. The player is moved with `ServerPlayer.teleportTo(x, y, z)`, which tells
the client and posts no travel event; a plain `setPos` would not reach the client.

**The tick check** runs on `EntityTickEvent.Post` of every living `ServerPlayer` (`PlayerTickEvent` does not fire for a
GameTest's mock players). A login places the player and mounts the saved shell in one call, so no check runs between:

| Finding | Result |
|---|---|
| Morph state, but no live shell | change back where they are |
| Morph state, but no Morphation (`/effect clear`, §1.7) | change back |
| Morph state, and a spectator | change back |
| Morph state, and the shell's kind is not the state's | change back |
| No morph state, but in a shell | let out, no smoke |
| No morph state, but a morph modifier | remove it, keep the share |

It does not touch a dead player.

**Death (§7.5).** On the player's death event (lowest priority, so a death another mod cancels is not seen): the shell
goes, the player stands at its feet (so items drop there, not at eye height), and the state is cleared. Nothing is
copied to the respawned player except what Part 2 already keeps.

**Travel (§6.16).** The three handlers keep their conditions and their timing and now call `changeBack`, so the smoke is left
at the old place.

**Smoke (§7.3).** An `AreaEffectCloud` with no effects, no wait, radius 1.5 and the campfire smoke particle, for
`smokeSeconds`. It lays its smoke at the feet and the smoke rises slowly, so one burst of the same particle fills the height
of a player at the first moment.

## 8. Being the mob

**D8. A mob the player hits fights back, against the shell** (§6.11 "the world treats the shell as the mob it is"). The rider
can never be a target, so today a hit mob does nothing at all. When a mob is about to target a rider and that rider
provoked it (it was the last to hurt it, or the mob is a neutral mob angry at it), the target becomes the shell. Any
other try to target the rider is still refused. The redirect runs at low priority, after Mirror's own redirect, so mirror
images still draw attackers off. Mobs that only join a fight because a neighbor was hit (a second zombie) do not join:
accepted, since vanilla hands them the rider and they were not provoked themselves.

**Brain mobs (§20).** Creaking, warden, hoglin and zoglin can write the rider as their target past the event. After each of
its own ticks, such a mob with a rider as target is pointed at the shell if provoked, else its target is dropped.

**Grudges move with the target.** Two kinds re-check their grudge and would forget the shell at once. A piglin or piglin
brute whose `ANGRY_AT` memory names the rider gets the shell's id there instead, for the same time. A warden provoked by the rider
gets its anger at the rider added to the shell, and then forgets the rider; an unprovoked one just forgets the rider.

**Allies (§6.11).** For `Allies`, a shell is its rider and nothing else: an ally exactly when the rider is one. A villager
shell of a stranger is therefore not spared as a villager. The player's own shell is always spared. The shell rule comes first in
`Allies.isAllyOf` and `TrailFires.isSpared`, and the quick pre-check `Allies.mayHaveAllies` answers true for any shell. A golem
that is after the shell counts as mad at its rider (`Allies.isMadAt`), so the player's spells may fight it (Evoking functional
spec §4.3).

**Potion effects (§6.19).**

- An effect given to a shell is given to its rider instead. (A wither or dragon shell takes no effects at all, as those kinds
  do not; what a splash gives such a shell is lost.)
- The rider refuses an effect the shell's kind is immune to (`shell.canBeAffected`).
- Healing and harming follow the shell's kind.
- Healing from outside given to a shell (a splash, a tipped arrow) goes to the rider. Healing a mob gives itself in its own
  tick (an allay heals every half second) is dropped: it would make an allay shell close to unkillable, and §6.7 says the player
  heals as a player does.
- A splash or lingering potion reaches only the shell, never both, so nothing counts twice.
- **D9. Shared effects:** speed, slowness, jump boost, slow falling, levitation, water breathing, conduit power,
  dolphin's grace, invisibility and glowing are copied from the rider to the shell, because only the shell moves,
  breathes and is seen. The list is the effect tag `spellcraft:shared_with_shell`. A copy is written only when the shell
  lacks the effect or has another strength, with no end time and no particles, and taken away when the rider's ends. It is written
  with `forceAddEffect`, since a wither's and a dragon's `addEffect` refuse everything.
- Both effect handlers run on the server only (the rider's client also posts these events when it receives the copies), and
  skip the copy `ShellEffects` itself is writing.
- A potion the rider drinks works: damage whose direct and causing entity are both the rider, of the type `indirect_magic`, gets
  through, and `magic` with no entity (`/effect give`) joins `spellcraft:reaches_a_rider`.

**Breath (§6.18).** The rider's own breath neither runs out nor refills. After each tick the rider's bubbles are set to the
shell's breath as a share of its full breath. A dolphin's is the lower of its breath and its moisture.

**Sleep (§6.17).** A click on a bed by the rider of a shell wider than one block (at true size) is refused with "You
are too big to sleep in a bed." Otherwise vanilla decides, measured from the shell's feet and not from its eyes (an
enderman's eyes are over 2 blocks up, which vanilla calls too far away). From then on **the rider decides**, checked each tick:
rider asleep and shell not, the shell lies down in the rider's bed; rider awake and shell asleep, the shell gets up. A hit on the
shell wakes the rider, because the hit is passed on. When the shell gets up, its rider's client is told where it stands, as in
section 6. A player who logs out asleep is saved awake with a sleeping shell, and the same rule gets the shell up at login.

**D10. A shell never keeps players awake.** Vanilla refuses a bed near a monster, so without this a zombie shell could
never sleep, nor its neighbors.

**Clicks (§6.20).** Another player's click on a shell passes only for these pairs; everything else, and every click by the
rider on their own shell, does nothing:

| Shell | Item |
|---|---|
| Sheep, snow golem, bogged, and any modded kind that can be sheared | shears |
| Sheep | dye |
| Cow, mooshroom, goat | empty bucket |
| Mooshroom | bowl |
| Armadillo | brush |
| Copper golem | honeycomb, axe |

**D11. A mooshroom shell cannot be sheared**: shearing turns it into a cow, and a shell never turns into another kind.

**Copper golem (§6.21).** A fully oxidized shell takes no steering, jump or turn from its rider. It still falls.

**D12. Mining speed.** Vanilla mines five times slower for any passenger, because a passenger is never "on the ground".
A morphed player mines at a standing player's speed (§6.8).

**D13. Ghostrail while morphed** still protects the player from hits but does not carry the shell through blocks.

## 9. Client

**Library clicks (§4.10).** A left-click on an owned square or Yourself opens `ConfirmMorphScreen` over the grid: a larger
picture that turns slowly, "Morph into Wolf?" (or "Change back into yourself?"), Yes and No. No and Escape return to the
grid as it was. Yes closes both screens and sends `MorphRequest`. A click on a dark square, or on the shape the player
is in, does nothing.

**Hiding.** NeoForge lets a mod add a value to an entity's drawing state while the entity is known, and edit the list of
states about to be drawn in the world. `ShellHiding` marks a player who rides a shell, and the shell the camera's
own entity rides in first person, and then drops the marked states from that world list. This removes the model, name
tag, shadow and flames together, covers the ender dragon, and leaves the pictures in the library and inventory alone,
because those are never in that list.

**HUD.** `Entity.showVehicleHealth` answers false for a shell, so the mount's hearts go and the food bar stays. The "Press
Shift to dismount" line is not shown for a shell, since it is not true there. At a login the shell's marker arrives after its
passengers, so the line is held back for one tick and shown only if the vehicle turns out not to be a shell.

## 10. Packets and Mixins

One new packet: `MorphRequest`, client to server, as §15 allows. `MorphNetwork`'s version goes to "2".

| New Mixin | Method | Why no event does it |
|---|---|---|
| `ShellPotionsMixin` (common) | `LivingEntity.isInvertedHealAndHarm`, `LivingEntity.isAffectedByPotions` | Instant effects post no event |
| `ShellRestMixin` (common) | `Monster.isPreventingPlayerRest` | The sleep event is never posted in 26.3 |
| `ShellBedReachMixin` (common) | `ServerPlayer.isReachableBedBlock` (private) | The bed's distance test reads the rider's own height; no event reaches it |
| `ShellHealthBarMixin` (common) | `Entity.showVehicleHealth` | The food bar asks this method; canceling the layer does not bring it back |
| `ShellMountMessageMixin` (client) | `ClientPacketListener.handleSetEntityPassengersPacket` | The line and its narration have no event |

Each is thin and `require = 1`.

## 11. When things go wrong

| Risk | Handling |
|---|---|
| The shell vanishes (command, chunk error, another mod) | The tick check changes the player back where they are |
| The kind's mod is removed while morphed | The state cannot be read or the shell is gone; the tick check removes the modifiers |
| The new mob builds but the level or the mount refuses it | The old shell is already gone; the tick check changes the player back |
| A forged or repeated `MorphRequest` | Ignored by the rules of section 5 |
| An unknown kind id in the packet | Ignored |
| A crash between player save and world save | The shell is saved inside the player, so the two always agree |

## 12. Testing

**Pure core (TDD, jqwik, PIT).** `carryHealth`: whole points, at least 1, at most the new maximum, there and back never
gains unless the floor applied. `slideTicks`: two thirds, at least 1. `breath`: 0 to 300, full gives full, empty gives 0.

**GameTests.** Every condition of section 5, each with the request that must be ignored; a swap while morphed changes the entry and not the shape (§2.11). Morph into and out of a wolf, a
slime, an ender dragon; mob to mob, with the old shell gone and the new one at its feet. Health share both ways, natural armor,
the fall carried both ways, an immune effect removed (D3).
The change: sizes at the start, middle and end; blocks broken with drops; the cube shift; a reversal for each cause of §6.6
(unbreakable block, griefing off, a canceled destroy event, border, build height), from Yourself and from a mob, breaking
nothing; a reversal to a mob in a low gap finds a free spot; a crawling player's start size; a dragon shell breaks obsidian (D6);
the vex is shifted (D7). A save and load in a morph and in a change, health above 20 kept. Change back: in the open, in a one-block
gap, the smoke cloud and its length. Each row of the tick-check table. Death: by a hit, `/kill`, starvation; health still 0
after it, a full-health player after the respawn, the state, shell and modifiers gone, nothing dropped by the shell, Morphation and
library kept. Travel: smoke and share. Section 8: each click pair allowed and a sample refused; every effect rule by name (speed
reaches a wolf's and a wither's speed and leaves again; a splash lands once; a drunk healing and harming potion in a wolf and
in a zombie shell; an allay shell heals nobody by itself); breath of a wolf and a cod in and out of water; sleep in a zombie
shell and an enderman shell, refusal in an iron golem shell, waking by a hit, a logout asleep; an oxidized golem not steered;
retaliation by a wolf, a hoglin, a piglin and a warden, each still after the shell 20 ticks later; allies, with a cow shell in its
rider's own trail and a mad golem; Ghostrail (D13); mining speed.

**Existing shell tests.** They mount mock players on raw shells with no morph state and no Morphation, which the tick check would
undo. `MorphTestSupport` gives such a rider both, so those tests keep testing the mechanism alone. The travel tests move to
`ShellTravel`. `a_growing_slime_is_not_shifted` is replaced by one where a morphing slime is shifted (§20).

**`runData`** proves that `ShellHiding` and `MountMessage` load and, through `ShellMountMessageCheck`, that the client Mixin applies (its two
targets exist: a target that moved fails the run). What the held line then does on screen is checked by the playtest.

**Playtest (Will).** Everything seen or felt: the confirm box, the slide, the swirl, the smoke, hiding in first and third
person and for a second player, the HUD, sleeping, breaking out of a house, whether the shell jumps back when it is
shifted. The Part 1 checklist items that used `/morphprobe` are rewritten to use `/givemorph` and the library. The list is
`docs/playtest-checklist.md`, "Morph (Part 3: morphing)". Two things only the playtest can prove: the drawing-state mark of section 9, and the
confirm box's measuring of a mob's own model, which no test ran on a real renderer.

## 13. Delivery

- `CLAUDE.md` (three custom packets become four, the Mixin list, the `/morphprobe` row), `README.md` and `neoforge.mods.toml` (what Morph does now),
  `docs/api-notes.md` (new section), `docs/mutation-testing.md`, `docs/playtest-checklist.md`, the core spec (status,
  §6.5 for D7, §6.11 for D8, §6.17 for D10, §6.19 for D3 and D9, §6.20 for D11, §13, §14, §16 and a new §22 "Step 3 notes").
- The version is not bumped here: releases bump it in their own commit, and the next one is 1.4.0 (§19).

## 14. Read from the sources, then run

These are the claims a GameTest had to prove early in the build, before code leaned on them. All three held (`docs/api-notes.md` §32):

1. Refreshing a shell's size right after setting its scale takes effect in the same call.
2. A shell put to sleep in its rider's bed stays there, and both wake together.
3. A shared effect copied with `forceAddEffect` changes a wolf's and a wither's speed, and nothing recurses.

The drawing-state mark (section 9) can only be proven by the playtest. If it fails there, the fallback is a client Mixin
on `LevelExtractor.extractVisibleEntities`.
