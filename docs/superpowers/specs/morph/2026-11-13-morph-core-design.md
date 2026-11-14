# Spellcraft: Morph, piece 1 "Morph core" (design)

**Date:** 2026-11-13
**Status:** design, waiting for Will's review
**Target:** Minecraft Java 26.3, NeoForge 26.3.0.23-beta, Java 25, ModDevGradle
**Builds on:** [`2026-09-29-infinity-design.md`](../2026-09-29-infinity-design.md) (the shared spell
framework: declarations, cast rules, scribing, icon generator). Nothing there is superseded.

**How to read this file.** Part A says what the spell does, in plain words and numbered
paragraphs. Will reviews Part A. Part B says how to build it and is written for the person (or
agent) who writes the code.

## Summary

**Morph** is a spell that lets you collect mobs and turn into them. You cast the Scroll of Morph
once and keep its effect, **Morphation**, for good. With it, right-clicking a mob with an empty
hand collects that mob: it freezes for 10 seconds, rainbow stars and confetti burst out, and big
rainbow words say "You acquired a mob!". Pressing M opens the **Morph Library**, a grid of every
kind of mob, with the ones you have not collected shown as dark shapes. Click a mob you own, say
yes, and over about 3 seconds you become it: a real mob of that kind appears, you sit hidden
inside it and steer it, and its hearts are your hearts. You keep your items, and armor is drawn
on the mob. Picking "Yourself" in the library turns you back in a cloud of smoke.

Morph is built in three pieces. This file is piece 1. Piece 2 adds mob powers (flying, swimming,
attacks; ender dragon, wither, phantom, dolphin and enderman first). Piece 3 adds the vex and
enderman specials and morph trading (`/askmorphtrade`).

## Glossary

| Term | Meaning |
|---|---|
| **Morphation** | The effect the Scroll of Morph gives. It never runs out. |
| **Kind** | One type of mob: wolf, cow, wither. The library has one square per kind. |
| **Collect** | Add a kind to your library by right-clicking a mob of that kind with an empty hand. |
| **Swap** | Replace the remembered mob of a kind you already have with another mob of that kind. |
| **Library** | One player's collected mobs. Also the screen that shows them (M key). |
| **Entry** | What the library remembers for one kind: the exact mob's look, name tag and owner. |
| **Morph** | Turn into a mob from your library. Also the shape you are in. |
| **Shell** | The real mob the game spawns when you morph. Its own brain is off; you steer it. |
| **Rider** | Your player while morphed: invisible, inside the shell, safe from harm. |
| **Share** | Your health as a fraction of full. Half health is a share of one half. |
| **Rank** | One of five grades for a kind: Basic, Nonbasic, Good, Great, CRAZY. |
| **Hint** | A word with some letters swapped for question marks, shown for kinds you do not have. |
| **Starter five** | Ender dragon, wither, phantom, dolphin, enderman: the mobs that get hand-tuning first. |
| **Matching armor** | Armor Minecraft already makes for one mob: wolf armor, horse armor. |
| **Pure core** | Code with no Minecraft imports, tested with plain unit tests (package `spell.rules`). |

---

## Part A: What it does

## 1. The spell

**1.1** The Scroll of Morph is a spell scroll like the others: stacks to 16, glows, is used up
by a cast, sits in the Tools & Utilities creative tab. Its icon is a yellow snowflake on the
parchment.

**1.2** The scroll is in the extreme tier, the same rare group as the Scroll of Infinity, so
the enchanting table makes it as rarely as that one.

**1.3** Casting gives the caster Morphation. Its icon is the same yellow snowflake. It is a
beneficial effect and it never runs out.

**1.4** Milk and totems do not remove Morphation.

**1.5** Dying does not remove Morphation. The player respawns with it.

**1.6** Sneaking and using the scroll does not remove Morphation. Using a scroll while the
effect is on does nothing: the scroll is kept and the player is told the effect is already on.

**1.7** `/effect clear` removes Morphation, as it removes any effect. A morphed player is turned
back at once (§7.2, without the wait of the change). The library is kept.

**1.8** Creative players can cast it. Spectators cannot collect, open the library or morph.

**1.9** Each player has their own library. It is saved with the world and stays through death,
logging out, closing the game and changing dimensions. It is kept even when the player does not
have Morphation. Each world (or server) keeps its own libraries: a new world starts with an
empty one.

## 2. Collecting

**2.1** A player collects when all of these are true: they have Morphation, their main hand is
empty, they right-click a mob within normal reach, and their library does not have that kind
yet. Sneaking makes no difference. It works while the player is themself or morphed.

**2.2** Any living mob can be collected. Clicking any part of the ender dragon counts as
clicking the dragon. These cannot be collected: players, another player's shell, armor stands,
and this mod's own helper entities (mirror images, villager ghosts and bound vexes). Things that are not alive (boats, minecarts)
are never collected.

**2.3** Collecting adds an entry for that kind. The entry remembers the exact mob: its kind, its
name tag, its owner's name (or nobody), and its look (coat, wool color, villager job and
clothes, slime size, baby or adult, and so on).

**2.4** The entry does not remember what the mob held, wore or carried (a donkey's chest and its
contents, a villager's or piglin's pockets), its health, its effects or where it was.

**2.5** On a collect the mob freezes for 10 seconds: it cannot walk, turn or attack, and it
stays where it is, in the air too. It can still be hurt. If the world is saved and loaded during
the freeze, the mob thaws on time.

**2.6** On a collect rainbow star particles rise above the player's head, and confetti bursts
out when the stars start. Players nearby see both. A happy sound plays.

**2.7** On a collect the player (and only that player) sees big words in the middle of the
screen: "You acquired a mob!". Each letter is striped top to bottom: red, orange, yellow, green,
blue, indigo, violet. Under it, smaller and plain, is the mob's name, with its name tag in
brackets if it has one: "Wolf (Rex)". The words stay about 3 seconds, then fade.

**2.8** The mob's normal right-click action (trade, ride, sit) does not happen on a collect.

**2.9** Right-clicking a mob of a kind the player already has does the normal Minecraft thing.

**2.10** Swap: with Morphation, an empty main hand and sneak held, right-clicking a mob of a
kind the player already has replaces that kind's entry with this mob. The mob does not freeze.
There are no stars, confetti or big words. The player gets one plain line: "Your Wolf is now
Rex." The mob's normal right-click action does not happen.

**2.11** Swapping the kind the player is morphed into changes the entry but not the shape they
are in now. The next morph into that kind uses the new entry.

## 3. The `/givemorph` command

**3.1** `/givemorph <player> <kind>`, for example `/givemorph @s minecraft:wolf`. The player
part takes `@s`, `@p`, `@n` or a player name.

**3.2** Only players who can use cheats (the same level as `/give`) can run it.

**3.3** It adds a plain entry of that kind to the named player's library: no name tag, no
owner, the default look. It works whether or not that player has Morphation.

**3.4** The player whose library changed gets a plain chat line: "Added Wolf to your morph
library." Nothing freezes. There are no stars, confetti or big words.

**3.5** If that player already has the kind, the command says so and changes nothing.

**3.6** A kind that cannot be collected (§2.2) is refused with a message.

## 4. The library screen

**4.1** With Morphation, pressing M opens the Morph Library. The key can be changed in the
controls screen. The game does not pause. M or Escape closes it. Without Morphation the key does
nothing.

**4.2** The screen is a gray panel in the style of the creative inventory, titled "Morph
Library", with a grid of squares 9 across and 5 down, and a scroll bar when there are more.

**4.3** The first square is always "Yourself", showing the player's skin. After it comes every
kind that can be collected, A to Z by name, mobs from other mods included.

**4.4** A kind the player has: a blue background, a live picture of the entry's exact mob drawn
whole (head to feet) and shrunk to fit, and the kind's rank item in a corner. If a mob cannot be
drawn, the square shows its spawn egg.

**4.5** A kind the player does not have: the mob's shape in black on a darker background, no
rank item, and "???" for a name.

**4.6** The shape the player is in now (a kind, or Yourself) has a yellow outline.

**4.7** A line at the bottom counts the kinds: "Collected 12 of 81."

**4.8** A search box at the top right filters the squares by name as the player types. It
matches only kinds the player has, and Yourself.

**4.9** Pointing at a square of a kind the player has shows a label: the name, the name tag in
brackets if any, and the hearts. "Wolf (Rex), 4 hearts."

**4.10** Left-clicking a kind the player has (or Yourself) opens the "Are You Sure?" box: a
larger picture of the mob slowly turning, "Morph into Wolf?", and Yes and No. No returns to the
grid. Yes closes the library and asks the server to morph (§6). Left-clicking a dark square, or
the shape the player is already in, does nothing.

**4.11** Right-clicking any kind's square opens its info page (§5).

## 5. The info page

**5.1** The info page opens over the grid and has a Back button. For a kind the player has, it
shows:

| Line | Shows |
|---|---|
| Look | A large picture of the entry's exact mob, slowly turning |
| Type | Friendly, Neutral, Hostile or Boss |
| Name | The name tag, or "No name" |
| Hearts | The kind's full health |
| Rank | The rank's name and item picture (§5.3) |
| Owner | The owner's name, or "Nobody" |
| Spawns in | Overworld, Nether, The End (one or more), or a special note |
| Family tree | Four labeled rows: Summons, Turns into, Cousins, Rides (§5.6) |
| Abilities | An empty window with the words "Coming soon" |

**5.2** For a kind the player does not have, the page shows hints. The picture is the black
shape. Name and Owner show "???". Rank shows "???" and no item. Hearts shows "???". Type and
Spawns in show their real words with some letters replaced by question marks, for example
"NE??R??L". Family tree rows show only dark shapes.

**5.3** There are five ranks, each with an item picture: Basic (leather), Nonbasic (gold
ingot), Good (emerald), Great (diamond), CRAZY (netherite ingot).

**5.4** A kind's rank comes from a score: its full health points plus four times its attack
damage. Under 20 is Basic, under 40 Nonbasic, under 80 Good, under 200 Great, 200 and over
CRAZY. A kind on the rare list moves up one rank. The ender dragon and the wither are always
CRAZY. A rank set by hand for a kind wins over all of this.

**5.5** A hint always hides the same letters for the same kind and line. It hides about half of
the letters, never the first one.

**5.6** The family tree shows the kinds related to this one, as small pictures (dark shapes for
kinds the player does not have): **Summons** (evoker to vex), **Turns into** (zombie to
drowned), **Cousins** (zombie, husk, drowned) and **Rides** (skeleton on skeleton horse). A row
with nothing in it is not shown.

**5.7** "Spawns in" lists the dimensions where the game's own spawn lists place the kind. A
special note written for the kind replaces the list ("Built by a player" for the wither).

**5.8** Will can edit these without code changes: the rare list, ranks set by hand, the rank
score limits, the family tree, and the special spawn notes.

## 6. Morphing

**6.1** The server morphs a player who asks only when the player has Morphation, is not a
spectator, has that kind in their library, and is not already in that shape. Otherwise nothing
happens.

**6.2** A shell appears where the player stands: a real mob of that kind, built from the entry
(its look and name tag). It can be hurt like any mob, but its own brain is off. The player
becomes its rider: invisible, inside it, steering it.

**6.3** The change takes 3 seconds. The shell starts as tall as the shape the player was in and
slides to its true size over the first 2 seconds. Swirling particles cover it for the last
second. The player can move and can be hurt during the change.

**6.4** A player can morph from one mob straight into another. The old shell goes away as in
§7.3, without the smoke, and the new one starts at the old one's size.

**6.5** While it grows, the shell breaks blocks in its way. They drop as items, as if mined.

**6.6** The change runs backward, and the player returns to the shape they were in with the
message "Not enough room to morph into Ender Dragon.", when the growing shell meets: a block
that cannot be broken in survival (bedrock, barrier, end portal frame, command block), the world
border, the top or bottom of the world, or any block at all while the mob griefing rule is off.

**6.7** The shell's hearts are the player's hearts, and the health bar shows them. The player
keeps their share through every change of shape: the new health is the share times the new full
health, rounded down to a half heart and never less than half a heart. (Rounding down means
changing shape back and forth never heals; only the half-heart floor can lift health.)

**6.8** Hunger, food, experience, chat and the whole inventory keep working. The player can
mine, build, eat and fight with held items. In piece 1 a morphed player's hits are a player's
hits. The inventory key opens the player's own inventory, never the shell's (a horse or donkey
shell has no saddlebag screen).

**6.9** The camera sits at the shell's eyes. The third-person view shows the shell.

**6.10** Other players see the shell and its name tag (if the entry has one), not the player's
name.

**6.11** The world treats the shell as the mob it is. Mobs that leave that kind alone leave the
player alone; mobs that hunt that kind hunt the player. What the kind does by nature still
happens: a zombie shell burns in daylight, a fish shell out of water dries out.

**6.12** In piece 1 every shell is steered like a walking mob, with gravity. Kinds that fly or
swim get their own movement in piece 2.

**6.13** A morph has no time limit.

**6.14** Sneaking does not take the player out of the shell. Nothing takes the rider out except
changing back (§7), dying (§7.5) and losing Morphation (§1.7).

**6.15** The rider cannot be hurt, targeted, pushed or clicked on. Everything that would hit
the player hits the shell.

**6.16** A player who logs out morphed logs back in morphed, in the same shell with the same
health. A morphed player goes through portals as the shell.

## 7. Changing back and dying

**7.1** A player changes back by picking Yourself in the library and clicking Yes.

**7.2** The shell vanishes. It drops nothing and gives no experience. The player stands where
the shell was, visible, with every item, at the same share of health.

**7.3** Thick smoke fills the spot for 15 seconds, enough to hide a player standing in it. The
smoke stays where it started; the player can walk out of it.

**7.4** If there is no room for a player where the shell was (a small shell in a one-block
gap), the player is placed at the nearest free spot.

**7.5** When the shell's health runs out, the player dies the normal way: the death message
names the player, items drop or are kept by the world's rules, and the player respawns as
themself with Morphation and their library. The shell drops nothing. Items in the extra slots
(§8.6, §8.7) count as the player's items: they drop or are kept like the rest.

## 8. Items and armor on a shell

**8.1** The item in the player's main hand is drawn at the shell's hand spot. Kinds with hands
(zombie, skeleton, piglin, enderman, vex) hold it as that mob does. Every other kind has one
hand spot: hand-picked for the starter five, and for the rest a best guess (the front of the
head).

**8.2** A shell of any kind can wear a helmet, chestplate, leggings and boots. They protect the
player as they would on a player, and they wear out as they would on a player.

**8.3** Armor is drawn on the shell. Kinds Minecraft already draws armor on (zombie, skeleton,
piglin and their like) use that. For every other kind the helmet is fitted to the mob's head and
the chestplate and leggings to its body, sized from the mob's own model. Boots are drawn only on
kinds Minecraft already draws them on.

**8.4** A kind with no separate head or body part (slime, ghast) gets each armor piece
stretched over its whole body.

**8.5** The starter five have their armor fitted by hand. Any kind Will reports as looking
wrong gets a hand fit, which wins over the measured one.

**8.6** A kind that has matching armor in Minecraft (wolf, horse) gets one more slot that takes
only that armor. It is drawn as Minecraft draws it on that mob, and it protects.

**8.7** A wither shell has three helmet slots, one for each head. All three helmets are drawn
and all three protect, each as much as a helmet does.

**8.8** While morphed, the inventory screen shows the shell in the small picture and shows the
slots that shape has (§8.6, §8.7).

**8.9** When the shape changes, any worn item with no slot on the new shape moves to the
inventory, or drops at the player's feet if the inventory is full. Nothing is ever lost.

---

## Part B: How to build it

## 9. Scope

**In scope:** everything in Part A, its tests, docs and playtest items.

**Out of scope (later pieces):**

- Piece 2: mob powers and their own movement (flying, swimming), mob attacks, power clips on the
  info page, the rule that the player's own kind stays friendly whatever the player wears or
  holds. Starter five first.
- Piece 3: vex and enderman specials (F1 teleport, F2 block carrying; both keys are vanilla's
  hide-HUD and screenshot keys, to be settled in that design), `/askmorphtrade`, more hand fits.
- No command morphs a player. Morphing is only through the library.

## 10. The approach, and why

Will chose **a real mob with the player inside** over a client-side puppet drawn in the
player's place. The world then treats the player as the mob without extra rules (§6.11), mob
equipment and looks come from vanilla, and piece 2's powers can call the real mob's own code.

The mechanism is vanilla riding. A player on a horse keeps inventory, hunger and chat; the
client simulates the vehicle's movement and the server accepts it; and a player who logs out
riding is saved together with the vehicle. Verified in `build/mc-src` on 2026-11-13:

- `Mob.getControllingPassenger()` (`Mob.java:227`) decides who steers. It returns only a `Mob`
  passenger, and nobody when the vehicle has the no-AI flag, so a shell must never carry that
  flag. `AbstractHorse`, `Pig`, `Strider`, `HappyGhast` and `AbstractNautilus` override it, so a
  Mixin on `Mob`'s method alone does not reach those kinds.
- `LivingEntity.travel` uses it (`LivingEntity.java:3233`) and calls `travelRidden`
  (`LivingEntity.java:2736`), which calls `getRiddenInput`, `tickRidden` and `getRiddenSpeed`.
  The defaults (`LivingEntity.java:2747-2756`) pass the mob's own input through, turn nothing and
  use the mob's own speed, so a wolf with a player on it does not move by the player's keys; only
  the rideable kinds above (and `Camel`) override them.
- `ServerPlayer` saves and restores a `RootVehicle` (`ServerPlayer.java:455`, `:465`).
- `Entity.load` takes the saved `UUID` (`Entity.java:2226`), so mob data copied into an entry must
  lose it, or every shell would share the original mob's UUID.
- The inventory key while riding opens the vehicle's own screen when it has one
  (`ServerGamePacketListenerImpl.java:1846`, `HasCustomInventoryScreen`: horses, nautiluses).
- `Player.wantsToStopRiding()` (`Player.java:308`) is the sneak-dismount test.
- `Attributes.SCALE` exists; NeoForge has `RenderPlayerEvent`, `RenderLivingEvent`,
  `EntityEvent.Size`, `PlayerInteractEvent`, `RegisterGuiLayersEvent`, `RegisterCommandsEvent`,
  and `AttachmentType.Builder.sync(...)` for server-to-client attachment sync.

Everything else in this part is design, not yet checked against the sources. Build step 1
(§16) checks it before any feature is built.

## 11. Units

| Unit | Package | Job | Depends on |
|---|---|---|---|
| `MorphRules` and friends | `spell.rules` (pure core) | Health share (§6.7), rank score and bands (§5.4), hint masking (§5.5), library order and search (§4.3, §4.8), armor fit math from box sizes (§8.3, §8.4), the size slide curve (§6.3) | nothing |
| `MorphLibrary`, `MorphAttachments` | `morph` | A player's entries; codec; copy on death; sync to the owning client | pure core |
| `MorphEntry` | `morph` | One entry: kind id, stripped mob data, name tag, owner name. Builds a mob from itself. | vanilla |
| `Collecting` | `morph` | The right-click rule (§2), the freeze, the particles and sound | library |
| `GiveMorphCommand` | `morph` | §3 | library |
| `Morphing` | `morph` | Shell spawn, rider set-up, the change, block breaking, reversal, health, death, change back, smoke | library, shell |
| `Shells` | `morph` | What makes a mob a shell: the marker, brain off, no drops, rider protection, steering | vanilla, Mixins |
| `ShellGear` | `morph` | Keeps the shell's equipment in step with the player's; extra slots (§8.6, §8.7) | shell |
| `MorphFacts` | `morph` | Per-kind facts for the screens: type, hearts, rank, dimensions, family | config, registries |
| `MorphNetwork`, `MorphRequest` | `morph` | The one serverbound packet and the clientbound facts payload | library |
| Screens | `client.morph` | `MorphLibraryScreen`, `ConfirmMorphScreen`, `MorphInfoScreen`, the inventory changes | synced library, facts |
| Drawing | `client.morph` | `ShellArmorLayer`, `ShellHeldItemLayer`, `AcquiredOverlay` (rainbow words), particle providers, rider hiding, camera, health bar | synced state |

Client-only code stays under `client` (ArchUnit rule 1). The pure core imports no Minecraft
(rule 2); it gets TDD, jqwik properties and a pitest run.

## 12. Spell framework entries

`SpellDeclarations.MORPH = new SpellRules("morph", SpellTier.EXTREME, Recast.REFUSE, false,
false)`, added to `SpellDeclarations.ALL`; `Spells.MORPH` (duration `Spell.INFINITE`), added to
`Spells.ALL`. The effect `ModEffects.MORPHATION` is a marker effect, beneficial, yellow, that
implements `CureImmune` (§1.4). `scripts/spell_icons.py` gets a `morph` glyph: a yellow
snowflake, in a yellow clearly apart from Infinity's gold (`0xD69614`). Lang: *Scroll of Morph*,
*Morphation*, and every string in Part A.

Keeping the effect through death (§1.5) is new: no spell does it today (`CureImmune` says death
removes such effects, and `ServerPlayer.restoreFrom` copies no effects on a death). Re-grant it in
a `PlayerEvent.Clone` handler when `isWasDeath()` and the original player had Morphation, the
same hook `InfinityDeath.onClone` uses (api-notes §12).

## 13. Data

**Library (player attachment, serialized, copied on death).** A map from kind id to
`MorphEntry`. Synced to the owning client only (`sync` with a predicate: holder is the
receiver). An entry's mob data is the mob's saved data with these removed: id, UUID, position,
motion, rotation, health, equipment and drop chances, passengers, leash, effects, anger and
brain memories, attachments, and every item store (`Items` and `ChestedHorse` on chested horses
and llamas, `Inventory` on villagers, piglins and allays, and any other item list the data
holds). Left in, the UUID would make every shell collide with the original mob, and an item
store would let the player take the same items out of every new shell. The owner's name is
resolved to text at collect time. An entry whose kind is no longer registered (its mod removed)
is kept in the saved data but not shown or counted, so it returns with the mod.

**Morph state (player attachment, serialized, not copied on death).** The kind the player is in,
and the extra slot stacks (two more wither helmets, the matching armor). Death moves the extra
slot stacks out first (§14, Death), so a respawn starts with an empty state.

**Shell marker (entity attachment on the shell, serialized, synced to every tracking client).**
The rider's UUID and the extra slot stacks, so other clients can draw them and hide the rider.

**Frozen marker (entity attachment, serialized).** The game time the freeze ends and whether
the mob had no AI before.

## 14. Server design

**Collecting.** `PlayerInteractEvent.EntityInteract`, main hand only. An `EnderDragonPart`
resolves to its dragon. The collectable set is every entity type with default attributes,
except players and the entity tag `spellcraft:cannot_morph` (armor stand, and this mod's
`mirror_image`, `villager_ghost` and `bound_vex`, which all get default attributes in
`ModEntities.onAttributes`). The same set gives the count in §4.7. A collect or swap cancels the event with a
success result so the normal action is skipped.

**Freeze.** Set the frozen marker, then stop the mob (no-AI flag, or the equivalent that also
holds a flying mob in place). A level-tick sweep thaws mobs whose time is up and restores the
earlier flag. The ender dragon and the wither run their own movement code; step 1 checks what
stops them.

**Shell.** Created from the entry with `EntityType.create` and the stripped data. Then: goals
and targets cleared (not the no-AI flag, which also stops travel), persistence required, no
natural despawn, no loot and no experience on death, cannot pick up items, cannot be leashed,
bred, ridden by others, converted (zombie to drowned) or teleported by its own nature. Other
mobs' targeting sees the shell, never the rider.

**Steering.** Three common Mixins, thin, `require = 1`, each calling shared `Shells` code:

1. `getControllingPassenger` returns the rider for a shell. One Mixin class targets `Mob` and
   every vanilla class that overrides the method (`AbstractHorse`, `Pig`, `Strider`,
   `HappyGhast`, `AbstractNautilus`; §10). A modded kind that overrides it again is not steered;
   step 1 records that as a known limit.
2. `LivingEntity.travelRidden`: wrap its three calls (`getRiddenInput`, `tickRidden`,
   `getRiddenSpeed`) so that for a shell they use the rider's walk and strafe input, turn the
   shell to the rider's look, handle jump, and use the kind's own movement speed. Wrapping the
   call sites, not the methods, covers every subclass override at once.
3. `Player.wantsToStopRiding` returns false for a rider.

The inventory key while morphed is caught before vanilla opens the shell's own screen (§6.8,
`HasCustomInventoryScreen`) and opens the player's inventory instead; step 1 finds the hook. Dismount is also refused on every other path (water, vehicle removal by others) through
the mount event, except when `Morphing` itself removes the rider.

**Rider.** Invulnerable, no collision, no targeting, tiny size (so nothing can click or hit
it), eye position at the shell's eye height. Damage aimed at the rider is ignored; the shell
takes the world's damage as the real mob it is.

**The change.** A scale modifier on the shell slides from (old height / new height) to 1 over
40 ticks; 20 more ticks of particles follow. Each tick, before growing, test the next box: any
block in it is broken with drops, unless it is unbreakable (negative destroy speed), outside
the build limits or the world border, or the mob griefing rule is off. On such a block the
change reverses: for a morph from Yourself, the shell shrinks back and the player is restored;
for a morph from another kind, the old shell is restored. So the old shape is kept until the
change ends.

**Health.** `MorphRules.share` computes the new health. The shell's health is the truth while
morphed; the player's own health is held at the same share so that vanilla systems that read it
behave.

**Gear.** The player's inventory keeps the real items. `ShellGear` gives the shell copies in
its own equipment slots (drop chance 0) every tick they differ, so vanilla syncs and draws them
and the shell's armor value is real. Wear on a copy is passed to the real item. Extra slots
live in the morph state; their protection is an attribute modifier on the shell.

**Death.** On the shell's death: no drops; the extra slot stacks move into the player's
inventory (dropped at the player's feet when it is full, §8.9); then the rider is removed and
killed with the same damage source, so vanilla's death rules (and Infinity's, which runs at
`LOWEST` priority) treat those items like the rest. On respawn the morph state starts empty and
Morphation is re-granted (§12).

**Change back.** Remove the rider, discard the shell, place the player (nearest free spot if
needed), set health by share, return extra-slot items, spawn the smoke: a marker at the spot
that emits dense smoke particles for 300 ticks.

**Config (server).** `morph` section: change time, grow time, freeze time, smoke time, rank
limits, rare list, rank overrides, family tree rows, spawn notes. Lists are strings in the
config file (§5.8).

## 15. Client design and the packet rule

**Packets.** The project rule allows one packet (Evoking's) and asks for a written reason for
any other. Morph adds:

| Direction | What | Why vanilla's sync cannot carry it |
|---|---|---|
| Server to client | The library and the shell marker, through NeoForge's built-in attachment sync | Vanilla syncs no per-player collection, and nothing marks a mob as "a player's shell" |
| Server to client | `MorphFacts`, one payload at login and on config reload | Spawn lists per dimension and the config lists exist only on the server |
| Client to server | `MorphRequest(kind or Yourself)` | Choosing a square in a screen is not a vanilla action |

The server validates `MorphRequest` in full (§6.1) and the client decides nothing. The rainbow
words need no packet: the client shows them when a sync update adds a kind through a collect.
To tell a collect from `/givemorph` (§3.4) or a swap (§2.10), each entry carries how it was
added. The first sync after login (or a dimension change) only sets the baseline: kinds it
brings never show the words.

**Screens.** Plain `Screen`s, not container menus: they move no items. The library grid draws
mobs with the inventory's entity-in-GUI drawing, built from the synced entry; dark shapes are
the same drawing tinted black. The inventory changes (§8.8) are the one place a menu changes:
extra slots backed by the morph state.

**Drawing.** A layer added to every living renderer draws armor on shells only: vanilla's
equipment renderer with humanoid armor models, posed at the model's `head` and `body` parts and
scaled by `MorphRules` from those parts' boxes; whole-model bounds when the parts are missing;
a per-kind override table for hand fits. `BoundVexArmorLayer` is the pattern. A second layer
draws the held item at the hand spot. The rider is never drawn. The health bar draws the
shell's hearts and keeps the food bar (vanilla replaces the food bar with mount hearts).

**The rainbow words.** A GUI layer draws the text scaled up, once per color band with a
scissor box, so each letter is striped top to bottom.

## 16. Build steps

Each step ends playable. Step 1 is first because the approach leans on riding doing things it
was not made for; a failure there goes back to Will before anything else is built.

1. **Checks.** Small GameTests and source reading, recorded in `docs/api-notes.md`: a player
   steering a goal-less wolf, slime, wither, ender dragon, pig and horse (an unsaddled one: the
   override path) through the three Mixins; two shells of one kind at once next to the
   collected mob (no UUID clash); the inventory key on a horse shell; logout and
   login as a rider; a portal as a rider; rider protection; scale sliding with collision; what
   freezes each of those mobs; attachment sync to the owner only and to trackers; effect kept
   through respawn; the mob griefing rule's name in 26.3; `EntityInteract` on dragon parts.
2. Scroll, effect, library, collecting, freeze, celebration, `/givemorph`, the grid.
3. Morphing, the change, block breaking, health, death, changing back, smoke.
4. Gear: held item, armor on every kind, extra slots, the inventory screen.
5. Info page, ranks, family tree, hints, facts payload.

## 17. Error handling

| Risk | Handling |
|---|---|
| Beta API drift | Step 1, and every hook recorded in `docs/api-notes.md` before use. |
| A step 1 check fails for one kind (most likely the ender dragon) | Report to Will with the choices; do not work around it silently. |
| A kind's mod is removed | Its entries are kept but not shown or counted (§13); they return with the mod. |
| A registered kind cannot be created from its entry (data changed) | The square shows the kind's spawn egg and morphing into it is refused with a message. The library still loads. |
| Corrupt library data | An unreadable entry is dropped with a logged warning; the rest load. Never fail a login. |
| Shell lost while the player is morphed (killed by a command, chunk error) | The next tick finds a rider with no shell and changes the player back by §7.2, at their current spot. |
| A shell with no rider (crash between steps, rider data lost) | It is discarded on its next tick. |
| Server stops mid-change | On load the change is finished at full size if there is room, else the player is changed back. |
| Config lists name unknown kinds | Ignored with a logged warning. |
| Hostile `MorphRequest` (kind not owned, spam) | Validated server-side; ignored. A request during a change is ignored. |

## 18. Testing

**Unit tests and jqwik properties (pure core).** Health share: rounds down to a half heart, floor
at half a heart, there-and-back never gains health unless the floor applied. Rank: bands, the rare boost stops at CRAZY,
overrides win. Hints: same input gives the same mask, first letter kept, about half hidden,
length kept. Library order: Yourself first, then A to Z; search matches only owned kinds. Armor
fit: a fitted box never is larger than its target part by more than the armor's own padding.
Size slide: starts at the old height, ends at exactly 1, never overshoots.

**GameTests (server rules).** Cast rules (§1), including `/effect clear` turning a morphed
player back (§1.7) and Morphation kept through respawn (§1.5). Collect: each condition of §2.1,
the excluded entities (each of the mod's three), what an entry keeps and drops (no UUID; a
chested donkey's chest and items and a villager's inventory gone), freeze and thaw across a
save, swap, the normal action skipped or kept. `/givemorph`: permission, plain entry, already
owned, refused kinds. Morph: each condition of §6.1, shell built from the entry, a shell spawned
while the collected mob still lives (both exist), rider protection, steering moves a wolf and a
pig shell by the rider's input, share kept in both directions, block breaking with drops, each
reversal cause of §6.6, mob-to-mob, no dismount on sneak, a zombie targets a villager shell
(§6.11). Death and change back: no drops from the shell, the player's death rules, extra-slot
items dropped with the player's (kept under keepInventory), effect and library kept, nearest
free spot, extra-slot items returned. Gear: copies in step, wear passed on, three helmets
protect, no slot means the item moves. Persistence: library and morph state codecs, an entry of
an unregistered kind kept through a save.

**`runData`** proves the client classes load. It constructs no screen or renderer.

**Playtest (Will).** New section in `docs/playtest-checklist.md`: scroll and effect icon; stars,
confetti, rainbow words, sound; the freeze on a walking, a flying and a boss mob; every screen;
dark shapes and hints; the change and the size slide; breaking out of a house; the reversal
message; the camera for a small, a tall and a huge mob; steering; the health bar; held item and
armor on the starter five, on a zombie, a wolf with wolf armor, a slime, and the three wither
helmets; the inventory screen; smoke; logout and portal while morphed; a second player's view.
Armor on every other kind is one checklist line per kind, filled in as Will meets them.

## 19. Delivery

- `mod_version` 1.2.2 to **1.3.0** when step 3 lands; README and `neoforge.mods.toml` name the
  new spell.
- `docs/api-notes.md` (new section from step 1), `docs/mutation-testing.md` (new row),
  `docs/playtest-checklist.md` (new section), `CLAUDE.md` (the packet rule names Morph's
  packets; the Mixin list names the three new Mixins).
- The plan may split by build step, as Evoking II did.
