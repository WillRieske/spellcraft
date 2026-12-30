# Spellcraft: Morph, piece 1 "Morph core" (design)

**Date:** 2026-11-13
**Status:** implemented 2026-12-26 via `2026-12-25-morph-part-5.md`
<!-- child-plans: 2026-11-18-morph-part-1.md, 2026-12-20-morph-part-2.md, 2026-12-22-morph-part-3.md, 2026-12-24-morph-part-4.md, 2026-12-25-morph-part-5.md -->
**Review:** Part A is waiting for Will's review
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
inside it and steer it, and your full health becomes the mob's. You keep your items, and armor is drawn
on the mob. Picking "Yourself" in the library turns you back in a cloud of smoke.

Morph is built in three pieces. This file is piece 1. Piece 2 adds mob powers (flying, swimming,
attacks; ender dragon, wither, phantom, dolphin and enderman first); its part 1, flying and swimming, is built (§25). Piece 3 adds the vex and
enderman specials and morph trading (`/askmorphtrade`).

## Glossary

| Term | Meaning |
|---|---|
| **Morphation** | The effect the Scroll of Morph gives. It never runs out. |
| **Kind** | One type of mob: wolf, cow, wither. The library has one square per kind. |
| **Collect** | Add a kind to your library by right-clicking a mob of that kind with an empty hand. |
| **Swap** | Replace the remembered mob of a kind you already have with another mob of that kind. |
| **Library** | One player's collected mobs. Also the screen that shows them (M key). |
| **Entry** | What the library remembers for one kind: the exact mob's appearance details, name tag and owner. |
| **Appearance details** | The saved facts that make a mob look and sound like the one collected: wool color, variant, size, a copper golem's tarnish. |
| **Morph** | Turn into a mob from your library. Also the shape you are in. |
| **Shell** | The real mob the game spawns when you morph. Its own brain is off; you steer it. |
| **Rider** | Your player while morphed: invisible, inside the shell. Hits land on the shell and pass to you. |
| **Share** | Your health as a fraction of full. Half health is a share of one half. |
| **Rank** | One of five grades for a kind: Basic, Nonbasic, Good, Great, CRAZY. |
| **Hint** | A fact (a word or a whole text) with some letters replaced by question marks, shown for kinds you do not have. |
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
clicking the dragon. These cannot be collected: players, any player's shell (the player's own
included), armor stands, mannequins, and this mod's own helper entities (mirror images,
villager ghosts and bound vexes). Things that are not alive (boats, minecarts) are never
collected.

**2.3** Collecting adds an entry for that kind. The entry remembers the exact mob: its kind, its
name tag, its owner's name (or nobody), and its appearance details (coat, wool color, villager
job and clothes, slime size, baby or adult, a copper golem's tarnish, a goat's scream, and so on). The owner's name is only remembered for the info
page: a shell built from the entry belongs to the player riding it, so a wolf shell is tame to
that player, whoever owned the wolf collected.

**2.4** The entry does not remember what the mob held, wore or carried (a donkey's chest and its
contents, a villager's or piglin's pockets, an enderman's block), its health, its effects, where
it was, or what it was doing (a lit creeper, a charging wither, a zombie villager being cured, a
villager's trades). A shell starts as a calm, healthy mob with those appearance details. A baby stays a baby.

**2.5** On a collect the mob freezes for 10 seconds: it cannot walk, turn or attack, and it
stays where it is, in the air too. It can still be hurt. If the world is saved and loaded during
the freeze, the mob thaws on time. A mob that turns into another kind while frozen (a pig struck
by lightning) stays frozen until the same time. If a second player collects a mob that is
already frozen, the collect works and the freeze starts its 10 seconds again. A mob that a
command or another mod has frozen for good (no AI) stays that way: collecting it adds the entry
but never thaws it.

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

**5.1** Right-clicking a square of the library (Yourself's does nothing) opens the info page over the grid. It has
a Back button. For a kind the player has, it shows:

| Line | Shows |
|---|---|
| Look | A large picture of the entry's exact mob, slowly turning; its spawn egg if the mob cannot be drawn |
| Type | Friendly, Neutral, Hostile or Boss |
| Name | The name tag, or "No name" |
| Hearts | The entry's full health in hearts, as the grid's label shows it (the kind's default full health when the mob cannot be built: a monster on Peaceful) |
| Rank | The rank's name and item picture (§5.3) |
| Owner | The owner's name, or "Nobody" |
| Spawns in | Overworld, Nether, The End (one or more), or a special note |
| Family tree | Four labeled rows: Summons, Turns into, Cousins, Rides (§5.6) |
| Abilities | A window. For a kind the player has: "Flies" or "Swims" where the kind does either, a button that shows and switches the flying style for a flying kind, and "More coming soon". For a kind the player does not have: "Coming soon" (Morph Movement spec §3.3, §3.4) |

**5.2** For a kind the player does not have, the page shows hints. The picture is the black shape, turning, in a
dark box; the box stays empty when the shape cannot be drawn, because the egg's colors would give the kind away. The
title, Name and Owner show "???". Rank shows "???" and no item. Hearts shows "???". Type and Spawns in show hints: their
real words with some letters replaced by question marks, for example "NE??R??L" (a whole text can be one hint, §5.5).
The family tree shows each relative as a small square, as for a kind the player has: its picture on blue when the player
has it, a dark shape when not.

**5.3** There are five ranks, each with an item picture: Basic (leather), Nonbasic (gold
ingot), Good (emerald), Great (diamond), CRAZY (netherite ingot).

**5.4** A kind's rank comes from a score: its default full health points plus four times its default attack
damage (0 when it has none). Under 20 is Basic, under 40 Nonbasic, under 80 Good, under 200 Great, 200 and over
CRAZY; the four limits are the server config `morph.rankLimits`. A rank set by hand in the mob facts (§5.8) wins over
the score. There is no rare list: the kinds it would have moved up are set by hand. The ender dragon and the wither are
CRAZY by hand as well, so that changed limits cannot lower them.

**5.5** A hint always hides the same letters for the same kind and line. It hides half of the text's letters,
rounded down, never the first one of the text. Morph Part 5 spec §3.3 gives the exact method.

**5.6** The family tree shows the kinds related to this one, as small pictures (dark shapes for
kinds the player does not have): **Summons** (evoker to vex), **Turns into** (zombie to
drowned), **Cousins** (zombie, husk, drowned) and **Rides** (skeleton on skeleton horse). A row
with nothing in it is not shown. A row shows its first five kinds. Left-clicking a picture opens that kind's page.
Cousins are the other kinds with the same family in the mob facts (§5.8), A to Z; a kind is never its own cousin.

**5.7** "Spawns in" lists the dimensions where the game's own spawn lists place the kind. A
special note written for the kind replaces the list ("Built by a player" for the wither). 33 vanilla kinds
are in no spawn list and have a note (Morph Part 5 spec §6.3). Until the server's lists arrive the line says "Unknown";
a kind with neither a place nor a note says "Not in this world".

**5.8** Will can edit these without code changes. The ranks and types set by hand, the families, the Summons, Turns into
and Rides rows and the special spawn notes are one data map, `spellcraft:morph_facts`
(`data/spellcraft/data_maps/entity_type/morph_facts.json`): the mod ships it, and a datapack changes it field by field
(Morph Part 5 spec §5). The rank score limits are the one config list, `morph.rankLimits` (§14).

## 6. Morphing

**6.1** The server morphs a player who asks only when the player has Morphation, is not a
spectator, has that kind in their library, is not already in that shape, and is not in the
middle of a change. Otherwise nothing happens.

**6.2** A shell appears where the player stands: a real mob of that kind, built from the entry
(its appearance details and name tag). It does nothing on its own; the player steers it. The player becomes
its rider: invisible, inside it.

**6.3** The change takes 3 seconds. The shell starts no bigger than the shape the player was in
(it fits inside the old shape's height and width) and slides to its true size over the first 2
seconds. Swirling particles cover it for the last second. The player can move and can be hurt
during the change. Kinds that Minecraft keeps at one size (the ender dragon) appear at full
size at once.

**6.4** A player can morph from one mob straight into another. The old shell goes away as in
§7.3, without the smoke, and the new one starts no bigger than the old one is at that moment.

**6.5** While it grows, the shell first shifts to nearby open space if Minecraft finds some, as
any growing mob does. Blocks still in its way break and drop as items, as if mined. A slime,
magma cube or sulfur cube shell is shifted too, although Minecraft does not shift those kinds by
itself, and so is a vex, although it passes through blocks (Morph Part 3 spec D7). A mob that
grows past 4 blocks wide or tall is not shifted: for those, the blocks in the way break straight away.

**6.6** The change runs backward, and the player returns to the shape they were in with the
message "Not enough room to morph into Ender Dragon.", when the growing shell meets: a block
that cannot be broken in survival (bedrock, barrier, end portal frame, command block), the world
border, the top or bottom of the world, or any block at all where mobs may not break blocks
(the mob griefing rule is off, or a mod forbids it there), or a block the player could not break themself (spawn
protection, adventure mode).

**6.7** While morphed, the player's full health is the kind's full health, and the normal health
bar shows it. The player keeps their share through every change of shape: the new health is
the share times the new full health, rounded down to a half heart and never less than half a
heart. (Rounding down means changing shape back and forth never heals; only the half-heart floor
can lift health.) The server remembers what the floor added and takes it off at the next change, so a player at 1 of 20
who becomes a kind with 1 full health and back is at 1 of 20 again, not healed (Morph Part 3 spec §5). Food, regeneration, potions and golden apples heal as they do for a player;
starving hurts as it does for a player.

**6.8** Hunger, food, experience, chat and the whole inventory keep working. The player can
mine, build, eat and fight with held items. Mining runs at a standing player's speed: Minecraft
would mine a fifth as fast for anyone who is riding, and a morphed player is not slowed (water still slows them, as
it does a player; Morph Part 3 spec D12). In piece 1 a morphed player's hits are a player's hits. The inventory key opens the player's own inventory, never the shell's (a horse or donkey
shell has no saddlebag screen). It is vanilla's own key code: a shell answers "no" to "is this a server-controlled
inventory", and the server also refuses to open a shell's mount screen (Morph Part 4 spec §7, §4).

**6.9** The camera sits at the shell's eyes. The third-person view shows the shell. In first person
the player does not see their own shell, as no player sees their own body there; other players
and the third-person view still show it.

**6.10** Other players see the shell and its name tag (if the entry has one), not the player's
name.

**6.11** The world treats the shell as the mob it is. Mobs that leave that kind alone leave the
player alone; mobs that hunt that kind hunt the player. What the kind does by nature still
happens: a zombie shell burns in daylight unless a helmet is on it (the shell's copy takes the sun, and the real
helmet wears nothing; matching armor does the same for a zombie horse or zombie nautilus; Morph Part 4 spec D9), a fish shell out of water dries out, a chicken shell
lays eggs, a dispenser with shears shears a sheep shell. A dispenser puts nothing on a shell: it treats the shell as a mob that cannot wear the item and drops it
(Morph Part 4 spec §5; it was a limit before Part 4). An ender dragon shell is hurt only by
other players and explosions, as the dragon is. A mob the player hits
fights back, against the shell, since it cannot hunt the hidden player; a mob that was not provoked leaves the player
alone (Morph Part 3 spec D8). A pet joins when its owner is in a fight with the player. An iron golem that defends a
villager does not: it goes by village reputation, and that stays a limit. The player's own
helpers (bound vexes, mirror images) and allies treat the shell as the player, and for them a shell is its rider and
nothing else: a villager shell of a stranger is not spared as a villager. Other players
can hurt the shell exactly when they could hurt the player: the PvP setting and teams apply, and their Bound Vexes and Fangs follow the same rule.

**6.12** A shell is steered like a walking mob, with gravity, and steps up full
blocks as a ridden horse does. A kind that flies or swims in the Morph Movement spec's table moves as that spec says
instead: it flies, swims or flops, at its own speed (Morph Movement spec §2, §5, §7). A horse, camel or nautilus shell has
Minecraft's jump bar (Morph Movement spec §6.1).

**6.13** A morph has no time limit.

**6.14** Sneaking does not take the player out of the shell, and a morphed player cannot ride
anything else (boats, minecarts, horses). Nothing takes the rider out except changing back
(§7), dying (§7.5), losing Morphation (§1.7), becoming a spectator, and travel (§6.16).

**6.15** The rider cannot be hurt, targeted, pushed or clicked on directly. Everything that would
hit the player hits the shell, and the shell passes the hit to the player (§6.7), except the
player's own blows (§6.22): the player's armor protects and wears as usual, and a totem in the
player's hand saves them as usual. Starvation and the damage of effects (poison, wither) still
hurt the player directly; the player's own drowning and choking inside blocks do not, because the
shell's breath decides (§6.18).

**6.16** A player who logs out morphed logs back in morphed, in the same shell with the same
health. Portals, the End's exit, `/tp`, ender pearls and chorus fruit change the player back
first (§7.2, smoke included), then move them as vanilla does. A shell that Minecraft never lets
through a portal (the ender dragon, the wither, a Creaking bound to its heart) stays where it is with the player inside.
The End's exit before the player has seen the credits works the other way: the shell cannot go through, so when it
touches the exit portal the player is changed back (smoke included) and stands in the portal themself, and vanilla shows
the credits. After the credits the shell goes through as any shell does.

**6.17** A morphed player can sleep in a bed when their shell is no wider than one block: a
wither shell can, an iron golem or ender dragon shell cannot ("You are too big to sleep in a
bed."). The shell lies in the bed with the player, and both wake together; a hit on the shell wakes the
player. A bed under water works the same. A shell never counts as a monster near the bed, so a zombie shell can sleep
and does not keep its neighbors awake (Morph Part 3 spec D10). A player who logs out in bed comes back awake.

**6.18** The player's air bubbles show the shell's breath. A shell of a water kind in water stays
at full breath, asleep or awake; out of water its breath runs out and it dries out as the kind
does. A shell of a land kind under water runs out of breath and drowns as the kind does.

**6.19** Effects on the player follow the shell's kind: the player does not get an effect the
kind is immune to (an undead kind ignores poison and regeneration; a wither or wither skeleton
ignores wither), and healing and harming work the other way round in an undead shell. An effect the new kind is immune to is also
taken off the player when they morph (D3). An effect given to the shell lands on the player. Speed, slowness, jump
boost, slow falling, levitation, water breathing, conduit power, dolphin's grace, invisibility, glowing and freezing on the
player are copied to the shell, because only the shell moves, breathes and is seen (D9), except that a shulker shell refuses
Levitation (a new one is refused and one the player has goes away when they become a shulker; Morph Movement spec §6.5),
and that Levitation and Slow Falling do nothing to a shell while it flies (Morph Movement spec §2.7). A freezing shell slows down and
passes one hit on; the player's own freezing damage is refused, and the player's leather armor keeps the cold out.

**6.20** Other players can do to a shell what they could do to the mob by hand: dye, shear,
milk, brush, wax or scrape it. They cannot leash, feed, breed, ride, trade with, bucket, name
or saddle it. Only these pairs work: shears on a sheep, snow golem, bogged or a modded kind that can be sheared; dye on
a sheep; an empty bucket on a cow, mooshroom or goat; a bowl on a mooshroom; a brush on an armadillo; honeycomb or an
axe on a copper golem. Shears on a mooshroom shell do nothing: shearing turns it into a cow, and a shell never changes
kind (Morph Part 3 spec D11).

**6.21** A copper golem shell tarnishes over time as the golem does. A fully oxidized shell
never turns into a statue: it freezes in place, and the player cannot move it until they
change back or the shell is scraped back one stage (another player's axe, or lightning).
Honeycomb wax from another player stops the tarnish.

**6.22** The player's own shell is never in their way. The crosshair looks through it, so a click reaches the block or
the mob behind it, and a boat can be placed from inside it where the boat does not touch it. The shell's body still takes
up room, as a player's does: nothing solid can be placed inside it. A blow the player lands on their own shell does nothing.
What the player's arrows, potions and explosions do to the shell is not a blow: it hurts the player, as it does a player
in no shell. Everyone else sees and hits the shell as before.

## 7. Changing back and dying

**7.1** A player changes back by picking Yourself in the library and clicking Yes.

**7.2** The shell vanishes. It drops nothing and gives no experience. The player stands where
the shell was, visible, with every item, at the same share of health.

**7.3** Thick smoke fills the spot for 15 seconds, enough to hide a player standing in it. The
smoke stays where it started; the player can walk out of it.

**7.4** If there is no room for a player where the shell was (a small shell in a one-block
gap), the player is placed at the nearest free spot.

**7.5** When the player's health runs out, by a hit on the shell or any other way (`/kill`, the
void), the player dies the normal way: the death message names the player and what killed them,
items drop or are kept by the world's rules, and the player respawns as themself with Morphation
and their library. The shell vanishes and drops nothing. Items in the extra slots (§8.6, §8.7)
count as the player's items: they drop or are kept like the rest.

**7.6** `/kill` on a shell kills its player, as any hit on the shell is passed on. This holds for
an ender dragon shell too.

## 8. Items and armor on a shell

**8.1** The items in the player's two hands are drawn at the shell's hand spots. Kinds with
hands (zombie, skeleton, piglin, enderman, vex) hold them as that mob does. Every other kind has
one hand spot, for the main hand only: hand-picked for the starter five, and for the rest a best
guess (the front of the head). The shell never uses, eats or spends what it shows.

**8.2** A shell of any kind can wear a helmet, chestplate, leggings and boots. They are the
player's own armor slots: they protect and wear out as they do on a player, except that Thorns and Soul Speed do not
wear the real piece (the shell is hit and walks, so their copies are what those enchantments read), and neither does
the sun on a helmet (Morph Part 4 spec D7, D9).

**8.3** Armor is drawn on the shell. Kinds Minecraft already draws armor on (zombie, skeleton,
piglin and their like) use that. For every other kind the helmet is fitted to the mob's head and
the chestplate and leggings to its body, sized from the mob's own model. Boots are drawn only on
kinds Minecraft already draws them on.

**8.4** A kind with no separate head or body part (slime, ghast) gets each armor piece
stretched over its whole body.

**8.5** The starter five have their armor fitted by hand, except that for the phantom, dolphin and enderman the
measured box is the very box a hand fit would name, so they have no row of numbers until the playtest asks for one
(Morph Part 4 spec D10). Any kind Will reports as looking wrong gets a hand fit, which wins over the measured one.

**8.6** A kind that has matching armor in Minecraft (wolf, horse) gets one more slot that takes
only that armor. It is drawn as Minecraft draws it on that mob, it protects, and, if it has durability, it wears out
when the player is hurt, as worn armor does. Only wolf armor and modded armor with durability have any: horse and
nautilus armor never wear out, as in Minecraft (Morph Part 4 spec D4). A wither never has this slot.

**8.7** A wither shell has three helmet slots, one for each head. All three helmets are drawn
and all three protect and wear, each as much as a helmet does.

**8.8** While morphed, the inventory screen shows the shell in the small picture and shows the
slots that shape has (§8.6, §8.7).

**8.9** When the shape changes, any worn item with no slot on the new shape moves to the
inventory, or drops at the player's feet if the inventory is full. Nothing is ever lost.

---

## Part B: How to build it

## 9. Scope

**In scope:** everything in Part A, its tests, docs and playtest items.

**Out of scope (later pieces):**

- Piece 2: mob powers and their own movement, mob attacks, power clips on the
  info page, the rule that the player's own kind stays friendly whatever the player wears or
  holds. Starter five first. Part 1 of piece 2 (movement) is built (§25): flying kinds share one
  control (double-jump starts flying, jump rises, sneak sinks, each kind at its own speed), swimming kinds swim and flop,
  horses, camels and nautiluses have the jump bar, and an ender dragon shell breaks the blocks it flies into as vanilla's
  dragon does, under the mob griefing rule. Mob attacks, power clips and the friendly-kind rule are still to come.
- Piece 3: vex and enderman specials (F1 teleport, F2 block carrying; both keys are vanilla's
  hide-HUD and screenshot keys, to be settled in that design), `/askmorphtrade`, more hand fits.
- No command morphs a player. Morphing is only through the library.

## 10. The approach, and why

Will chose **a real mob with the player inside** over a client-side puppet drawn in the
player's place. The world then treats the player as the mob without extra rules (§6.11), mob
looks come from vanilla, and piece 2's powers can call the real mob's own code.

The mechanism is vanilla riding. A player on a horse keeps inventory, hunger and chat; the
client simulates the vehicle's movement and the server accepts it; and a player who logs out
riding is saved together with the vehicle. The shell is a body the player steers and a target
the world hits; the player stays the one who has health, armor and items (§14, Health and
damage). Verified in `build/mc-src` and `build/nf-src` on 2026-11-13:

- `Mob.getControllingPassenger()` (`Mob.java:227`) decides who steers. It returns only a `Mob`
  passenger, and nobody when the vehicle has the no-AI flag. `AbstractHorse`, `Pig`, `Strider`,
  `HappyGhast` and `AbstractNautilus` override it, so a Mixin on `Mob`'s method alone does not
  reach those kinds.
- `LivingEntity.travel` uses it (`LivingEntity.java:3233`) and calls `travelRidden`
  (`LivingEntity.java:2736`), which calls `getRiddenInput`, `tickRidden` and `getRiddenSpeed`.
  The defaults (`LivingEntity.java:2747-2756`) pass the mob's own input through, turn nothing and
  use the mob's own speed, so a wolf with a player on it does not move by the player's keys; only
  the rideable kinds above (and `Camel`) override them.
- **Brain off comes free.** Once a player controls a mob, the server's copy is not authoritative
  (`Entity.isEffectiveAi`, `Entity.java:3754`, through `isClientAuthoritative`, `:3737`), so
  `LivingEntity.aiStep` skips `serverAiStep` (`LivingEntity.java:3181`): goals and brains
  (villager, piglin, warden) do not run. The shell never needs the no-AI flag, which would also
  take away its controller (above). The ender dragon is the exception: its `aiStep` runs its
  phase code unless it has no AI (§14, Special kinds).
- `ServerPlayer` saves and restores a `RootVehicle` (`ServerPlayer.java:455`, `:465`).
- `Entity.load` takes the saved `UUID` (`Entity.java:2226`), so mob data copied into an entry must
  never carry it, or every shell would share the original mob's UUID.
- The inventory key while riding is decided on the client: a vehicle that is
  `HasCustomInventoryScreen` makes it send `OPEN_INVENTORY` instead of opening the player's
  screen, and the server opens the vehicle's screen (`ServerGamePacketListenerImpl.java:1846`).
- A cross-dimension teleport starts by ejecting passengers (`Entity.teleportCrossDimension`,
  `Entity.java:3212`).
- `Attributes.SCALE` is clamped to 0.0625-16 (`Attributes.java:90`). `EnderDragon.sanitizeScale`
  returns 1 (`EnderDragon.java:909`), so the dragon cannot slide.
- Every size change of a non-player mob runs `fudgePositionAfterSizeChange` (`Entity.java:3535`),
  which shifts it to nearby free space (§6.5).
- `Player.wantsToStopRiding()` (`Player.java:308`) is the sneak-dismount test.
- `AttachmentType.Builder.sync(predicate, codec)` applies its predicate to updates only. The
  first sync to a player who starts tracking the holder writes every synced attachment
  regardless (`AttachmentSync.syncInitialAttachments`, `AttachmentSync.java:162`), so a library
  synced this way would reach every nearby player (§13).
- NeoForge has `RenderPlayerEvent`, `RenderLivingEvent`, `EntityEvent.Size`,
  `PlayerInteractEvent`, `RegisterGuiLayersEvent`, `RegisterCommandsEvent`.

Everything else in this part is design, not yet checked against the sources. Build step 1
(§16) checks it before any feature is built.

## 11. Units

| Unit | Package | Job | Depends on |
|---|---|---|---|
| `MorphRules` and friends | `spell.rules` (pure core) | Health share (§6.7), library order and search (§4.3, §4.8), armor fit math from box sizes (`ArmorFit`; §8.3, §8.4), the slide's start scale and its clamp (§6.3); Part 5 adds `MorphRank` (score and bands, §5.4), `MorphType` (§5.1), `MorphHints` (§5.5), `MorphDimensions` (the order and plain names of dimensions) and `MorphPages` (the page history) | nothing |
| `MorphLibrary`, `MorphAttachments` | `morph` | A player's entries; the lenient codec; copy on death | pure core |
| `MorphEntry` | `morph` | One entry: kind id, appearance details, name tag, owner text, data version. Builds a calm mob from itself. | vanilla |
| `Collecting` | `morph` | The right-click rule (§2), the freeze and thaw, the particles and sound | library |
| `GiveMorphCommand` | `morph` | §3 | library |
| `Morphing` | `morph` | The change and its record, block breaking, reversal, change back, smoke, travel | library, shell |
| `Shells` | `morph` | What makes a mob a shell (`Shells.apply`), steering, dismount and mount rules, rider protection, damage passing, the per-tick rider check | vanilla, Mixins |
| `ShellGear`, `ExtraGear`, `ExtraSlots` | `morph` | The extra slots: their stacks, which one a shape has, settle, protection, wear and death (the Part 4 spec's §3 has every unit) | shell |
| `ShellDisplay` | `morph` | Display copies on the shell, and the guards that keep a copy from becoming an item | shell |
| `MorphNetwork`, `MorphRequest`, `MorphSpawns`, `MorphSpawnsPayload`, `MorphFacts` | `morph` | The serverbound request; the owner-only library payload; the spawn-dimension map and its payload, sent once at login; the mob facts data map (§5.8) | library |
| Screens | `client.morph` | `MorphLibraryScreen`, `ConfirmMorphScreen`, `MorphInfoScreen` (the page, one layer over the library; it reads the library copy, the mob facts, the spawn lists and the config, and decides nothing) with `RankItems`, the inventory changes, the inventory key | synced library, server config |
| Drawing | `client.morph` | `ShellGearLayer` (armor and held items; `KindFits`: hand spot and armor fit per kind, measured by default; Part 4 built it and names its other units), `AcquiredOverlay` (rainbow words), rider hiding, camera, vehicle health bar hidden | synced state |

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
removes such effects, and `ServerPlayer.restoreFrom` copies no effects on a death). Remember in the
player's `LivingDeathEvent` that they had Morphation (the effect is already gone when
`PlayerEvent.Clone` is posted: api-notes §29, "Effects through a respawn"), then give it back in a
`PlayerEvent.Clone` handler when `isWasDeath()`, the event `InfinityDeath.onClone` also uses
(api-notes §12). The `CureImmune` Javadoc is updated to
say so.

## 13. Data

**Library (player attachment, serialized, copied on death, not synced through the attachment
sync).** A list of entries, each kept by its kind id. The codec is written by hand: it decodes
entry by entry, and an entry it cannot read (unknown kind, bad data) is kept as raw data, not
shown or counted, and written back unchanged, so a removed mod's kinds return with the mod and
one bad entry never costs the others. A saved `entries` value that is not a list is kept raw the same way. Each
load logs one warning with how many entries it kept raw as corrupt or repeated (an unknown kind is normal while a mod
is missing, so it is not counted). Its copy handler copies the raw data without a decode
round trip, so a bad entry cannot break a respawn.

An entry holds the kind id (once, not also as a map key), the name tag, the owner's name as text
(resolved at collect time), and the **appearance details**: an allow-list of the mob's saved
fields that set how it looks and sounds. The allow-list is per kind in `MorphEntry`: name and its visibility, variant
fields (`variant`, `Variant`, `sound_variant`, `Type`, `RabbitType`, genes), colors (`Color`,
`CollarColor`), sizes (`Size`, `size`, `PuffState`), baby or adult (as a flag, never the growing
age), `VillagerData`, `LeftHanded`, `powered`, `Sheared`, horns, `Pumpkin`, the copper golem's
`weather_state`, the goat's `IsScreamingGoat`. Everything else is
dropped: UUIDs of every kind (the mob's own, owner, `Trusted`, `LoveCause`, anger, last
attackers, lightning), item stores, equipment, health, effects, timers (`life_ticks`, `Invul`,
`Fuse` and `ignited`, `DespawnDelay`, `ConversionTime`), trades and gossip, flags (`NoAI`,
`Invulnerable`, `NoGravity`, `Silent`, `PersistenceRequired`, `CanPickUpLoot`), tags and
attachments. A modded kind with no allow-list keeps all its data except a deny-list of these same
vanilla keys (and the state keys of `TamableAnimal`, `Zombie` and `AbstractHorse`: `Sitting`, `CanBreakDoors`, the
drowning and freezing timers, `Tame`, `Bred`, `Temper`), and its shell is normalized after creation (§14, Shell). Each entry stores the
data version it was saved at and is upgraded through Minecraft's data fixers on load, then filtered by the same rules as
when it was made.

The library goes to its owner only, through `MorphNetwork`'s owner-only payload (§15): on
login, respawn, dimension change and every change. It carries what the screens need (kind,
name tag, owner text, appearance details), never raw saved data. It is also kept far under the 1 MiB a clientbound
payload may hold (§21, "Changed by the review of 2026-12-20").

**Extra gear (player attachment `extra_gear`, serialized, copied on death, not synced).** The three extra slot stacks
(right and left helmet of a wither, matching armor), in one attachment of their own, not in the morph state: the morph
state is rewritten and removed on every change, and each such place would have to carry the stacks along (Morph Part 4
spec D1). The codec is lenient: a stack that cannot be read is dropped with a warning and the others load. The
attachment is replaced as a whole object on load and on a respawn, so nothing keeps it.

**Morph state (player attachment, serialized, not copied on death).** The kind the player is
in; and, during a change, the **change record**: phase, ticks done, the kind changed from, the
slide's start scale, and the entry of the old shape (a mob-to-mob change keeps the old shell as an entry taken when
the change starts, never as a second live entity or the shell's full saved data; Morph Part 3 spec D1).

**Shell marker (entity attachment on the shell, serialized, synced to every tracking client).**
Only that the mob is a shell. The rider is the shell's first passenger, not a stored UUID. Matching armor (§8.6) is
shown in the shell's own body slot (`EquipmentSlot.BODY`), so vanilla draws it; a wither's two extra helmets are shown
in its body and saddle slots, which it does not use (Morph Part 4 spec D6).

**Just acquired (player attachment, not serialized, synced to the owner).** The kind and the game
time of the last collect. Only `Collecting` sets it. The client shows the rainbow words when that
game time is within a few ticks of its own level time, so a value that arrives later with a
login or dimension sync is ignored. (It holds nothing private, so the first-sight sync to
trackers in §10 does no harm; the client reads only its own player's value.)

**Frozen marker (entity attachment, serialized, copied on conversion).** The game time the freeze
ends, and whether Morph set the mob's no-AI flag (true only when Morph turned it from off to on).

## 14. Server design

**Collecting.** `PlayerInteractEvent.EntityInteract`, main hand only. An `EnderDragonPart`
resolves to its dragon. A shell (any player's) is refused. The collectable set is every entity
type with default attributes, except players and the entity tag `spellcraft:cannot_morph`
(armor stand, `minecraft:mannequin`, and this mod's `mirror_image`, `villager_ghost` and
`bound_vex`, which all get default attributes in `ModEntities.onAttributes`). The clicked
entity must also be a `Mob`; `/givemorph` refuses a kind whose created instance is not one. The
same set gives the count in §4.7. A collect or swap cancels the event with a success result so
the normal action is skipped. The entry's appearance details are read before the freeze touches the mob.

**Freeze.** If the mob already has the no-AI flag and no frozen marker, nothing is frozen and
nothing will be thawed. Otherwise set (or extend) the frozen marker: a second freeze only moves
the end time; Morph sets the no-AI flag only if it is off, and records that it did. Thaw clears
the flag only when Morph set it and no other system holds it (the Bound Vex cure's mark, checked
the way `CureEvents` does). Thawing is not a world sweep: a per-level set of frozen mobs is
filled at freeze and on `EntityJoinLevelEvent` (a mob loaded past its end time thaws at once),
and checked each level tick. `LivingConversionEvent.Post` copies the marker to the new mob.

**Shell.** Created from the entry with `EntityType.create` and the appearance details, then
`Shells.apply(mob)`: owned by the rider where the kind can be owned; persistence required, no
natural despawn, no loot and no experience on death, cannot pick up items, cannot be leashed,
bred, ridden by others or converted, targets cleared. For a modded kind also: no-AI off,
health full, fire, air and freeze reset, not invulnerable, absorption 0. `Shells.apply` is
idempotent and keyed on the shell marker; it runs at creation and on every
`EntityJoinLevelEvent` of a marked mob (load, chunk load), so a rebuilt shell is a shell again.
Brain off needs nothing more while ridden (§10); for the moments before the rider is set, goals
and targets are cleared.

**Special kinds.** Kinds whose `sanitizeScale` pins their size (the ender dragon) skip the
slide and appear at full size, with the room check run once on the full box. The ender dragon
runs its flight and parts in `aiStep`: its shell gets the no-AI flag, Mixin 1 ignores that flag
for shells, and a tick handler positions its parts from the steered body (since piece 2 part 1 the same handler flies it
and breaks the blocks its body enters: Morph Movement spec §4, §12). If step 1 cannot make
the dragon steer and be hit right, the dragon is refused for morphing in this piece with a
message, and that goes to Will. The wither starts with no charge-up (its `Invul` is never
copied). Ghast, phantom and allay shells got the no-gravity flag in piece 1, so that a server that
forbids flight would not kick their rider; piece 2 part 1 replaced the flag by `ShellFloatingMixin`, which makes any
flying kind's shell count as a flying vehicle (Morph Movement spec §11.5), and the three shells no longer have the flag. A shell that leaves its level as
killed (`/kill` removes an ender dragon instead of hurting it) kills its rider (§7.6). A copper
golem shell never turns into a statue (§6.21).

**Steering.** Three common Mixins, thin, `require = 1`, each calling shared `Shells` code:

1. `getControllingPassenger` returns the rider for a shell. One Mixin class targets `Mob` and
   every vanilla class that overrides the method (`AbstractHorse`, `Pig`, `Strider`,
   `HappyGhast`, `AbstractNautilus`; §10). The same class overrides
   `canBeRiddenUnderFluidType` for shells, so water never ejects the rider. A modded kind that
   overrides either method again is not steered; step 1's every-kind test lists them.
2. `LivingEntity.travelRidden`: wrap its four calls (`getRiddenInput`, `tickRidden`,
   `getRiddenSpeed` and, since piece 2 part 1, `travel`, which hands a flying, swimming or flopping shell to
   `ShellMotion`: Morph Movement spec §11.1) so that for a shell they use the rider's walk and strafe input, turn the
   shell to the rider's look, handle jump, and use the kind's `MOVEMENT_SPEED` attribute (not
   `getSpeed()`, which is 0 for a mob whose AI does not run). Wrapping the call sites, not the
   methods, covers every subclass override at once.
3. `Player.wantsToStopRiding` returns false for a rider. Step 1 checks whether the narrow mount
   rule below already covers the sneak path; if it does, this Mixin is dropped.

**Dismount and mount rules.** `EntityMountEvent` is cancelled only in two cases: a dismount of
a rider from its live (not removed) shell that `Morphing` did not start, and any mount by a
morphed player onto something else (§6.14). Every vanilla path that must succeed is let
through: removal of the shell, spectator mode, logout. `Morphing`'s check runs at the end of each
rider's shell's tick, and of each player's own tick when they are in no shell: a morphed player whose vehicle is not
their live shell is changed back at their spot (§17; §22). Travel (§6.16) is caught before it starts: portals and the End exit through
`EntityTravelToDimensionEvent`, `/tp`, pearls and chorus fruit through `EntityTeleportEvent`;
each changes the player back, then lets the travel proceed. Step 1 confirms each event fires
for a riding player.

**Rider.** No collision, no targeting, tiny size (so nothing can click or hit it), its eyes at
the shell's eye height: `EntityEvent.Size` gives the rider dimensions whose eye height and
vehicle attachment put the camera at the shell's eyes, on both sides (the client computes it
from the synced morph state). Rider state is never saved as such: the scale and health
health and armor modifiers are saved ones with fixed ids, so a login keeps them (D2), the shell's scale modifier is saved
too, and protection is checked
each time, not stored as the `Invulnerable` flag. All modifiers use fixed ids and
add-or-replace.

**Health and damage.** The player is the one with health. Morphing adds a saved
`MAX_HEALTH` modifier (D2) to the player so their full health is the kind's, and sets health by
`MorphRules.carryHealth`. Vanilla's health bar, regeneration, starvation and potions then work
unchanged. A hit on the shell passes the kind's own immunities first (a blaze shell is fire
proof), then is passed to the rider with the same damage source and the amount before armor,
through a NeoForge damage event; the shell itself loses no health but still flinches. A blow by
the rider's own hand is refused before it is passed on (§6.22). The player's armor, enchantments,
totem, death message and death rules run as vanilla. The kind's natural armor is a modifier on
the player while morphed. Damage aimed at the rider directly (not passed from its shell) is
refused, except starvation, effect damage (poison, wither), thorns (it is aimed at whoever struck; Morph Part 4
spec D7) and damage that bypasses invulnerability (`/kill`, the void), which hurt the player normally; the rider's own drowning and
suffocation are refused (§6.15, §6.18). Step 1 picks the damage event that gives the amount before
armor and checks that a zero-damage hit still flinches.

**Gear.** The player's inventory keeps the real items, and the player's armor is the armor that
counts. `ShellDisplay` gives the shell display copies in its two hands and four armor slots, one way only
(real to copy, never back), refreshed when they differ: copies with no death-protection, food, consumable, container or
block-data parts, so the shell never uses or eats them, and unbreakable (matching armor stays breakable), with the
component `spellcraft:display_copy`, so that no copy can become an item. All six slots are filled for every kind,
because the armor layer needs them on every kind (§8.1 says only what is drawn). Extra slots (§8.6, §8.7): their stacks
live in the `extra_gear` attachment (§13); their items' attribute modifiers go on the player with ids of our own, their
protection enchantments are added to vanilla's count by a Mixin, and their wear is applied by a Mixin in
`doHurtEquipment`, by the amount and rules of the ordinary slots (Morph Part 4 spec §4). **Settle:** at the end of
every tick of a player who has the attachment, each extra stack the present shape does not take moves to the
inventory, or drops at the feet (§8.9).

**Death.** The shell is discarded with no drops. Without `keepInventory`, the extra stacks join the player's drops in
`LivingDropsEvent` (lowest priority, so a drop another handler canceled keeps them in the attachment's copy), and a
Curse of Vanishing destroys its stack. With `keepInventory`, or when the drops were canceled, the attachment copied on
death holds them, and settle gives them to the respawned player. Infinity without `keepInventory` destroys worn armor,
so it destroys the extra stacks too (Morph Part 4 spec D5). On respawn Morphation is re-granted (§12).

**Change back.** Remove the rider, discard the shell, place the player (nearest free spot if
needed), remove the health and armor modifiers keeping the share, spawn
the smoke: a vanilla `AreaEffectCloud` at the spot with a smoke particle, a radius that hides a
player, no effects, for `smokeSeconds` (15 seconds, 300 ticks, by default). Extra-slot items come back by settle, on the
next tick (§8.9).

**The change.** The change record in the morph state drives it. A saved scale modifier on the
shell slides from the start scale to 1 over the first two thirds of `changeSeconds` (40 ticks by default), then is set
to exactly 1; the last third (20 ticks) is particles. The start scale is the smaller of (old height / new height) and (old width /
new width), clamped to the SCALE range. Each tick, before growing, test the next box: any block in
it is broken with drops (fluids are not blocks to break), unless it is unbreakable (negative
destroy speed), outside the build limits or the world border, or mobs may not break it there
(`EventHooks.canEntityGrief` and `EventHooks.onEntityDestroyBlock`; not `CommonHooks.canEntityDestroy`, because a
dragon or wither shell breaks what a player could, D6). On such a block the change
reverses: for a morph from Yourself, the shell shrinks back and the player is restored; for a
morph from another kind, the old shell is rebuilt from the record. A server stop mid-change
resumes from the record. After each grow step, a slime, magma cube or sulfur cube shell calls
`Entity.fudgePositionAfterSizeChange` itself with its box from before the step, because
`AbstractCubeMob.refreshDimensions` puts the mob back after vanilla's shift (§6.5). It does so only
when the box grew and the new box is at most 4 wide and 4 tall, since `fudgePositionAfterSizeChange` checks neither.
Vanilla's other conditions (on the server, after the mob's first tick, no `noPhysics`, not a player) hold for a step that
runs from the shell's tick (`Entity.refreshDimensions`).

**Config (server).** `morph` section: change time, freeze time, smoke time and rank limits. Built: `freezeSeconds`, `changeSeconds` (default 3, 1 to
60), `smokeSeconds` (default 15, 1 to 3600) and `rankLimits` (four rising numbers, default `[20, 40, 80, 200]`; any other
list is replaced by the default with one log warning; Morph Part 5 spec §3.1). The rare list, rank overrides, family tree
rows and spawn notes are not config: they are the mob facts data map (§5.8; Morph Part 5 spec D3). The server config
reaches clients through NeoForge's config sync, so the screens read the rank limits directly.

## 15. Client design and the packet rule

**Packets.** The project rule allows one packet (Evoking's) and asks for a written reason for
any other. Morph adds:

| Direction | What | Why vanilla's sync cannot carry it |
|---|---|---|
| Server to client | The shell marker, through NeoForge's attachment sync to trackers; just-acquired, the same way | Nothing in vanilla marks a mob as "a player's shell" or a collect as just done |
| Server to client | The library, one owner-only payload on login, respawn, dimension change and change | Vanilla syncs no per-player collection, and NeoForge's attachment sync sends a player's attachments to every tracker on first sight (§10) |
| Server to client | `MorphSpawnsPayload`: the kinds that spawn in each dimension, as registry numbers, once at login (Morph Part 5 spec §4.5) | Biome spawn lists and structure spawn overrides live only on the server |
| Client to server | `MorphRequest(kind or Yourself)` | Choosing a square in a screen is not a vanilla action |

The server validates `MorphRequest` in full (§6.1) and the client decides nothing.

**Screens.** Plain `Screen`s, not container menus: they move no items. The library grid draws
mobs with the inventory's entity-in-GUI drawing, built from the synced entry; dark shapes are
the same drawing tinted black. Type, hearts and rank are computed on the client from the registries, default attributes, the synced mob facts and the
synced server config (`MorphType`, `MorphRank`, `MorphFacts`). "Spawns in" comes from `MorphSpawns`, worked out on the
server and sent as `MorphSpawnsPayload`, which lists biome spawns plus structure spawn overrides; kinds that
neither covers (phantom, raid mobs, wandering trader, golems, warden, creaking, wither, dragon)
get a special note in the shipped mob facts (§5.7). The inventory changes (§8.8) are the one place a
menu changes: three extra slots appended to the player's menu on both sides, backed by the `extra_gear` attachment
(§13). The inventory key is vanilla's own: a Mixin makes `isServerControlledInventory` answer no for a shell, so
vanilla's key code opens the player's screen (§6.8; Morph Part 4 spec §7).

**Drawing.** `ShellGearLayer`, added to every living renderer (the players' excepted) through
`EntityRenderersEvent.AddLayers`, draws armor on shells only: vanilla's equipment renderer with humanoid armor models,
posed at the model's `head` and `body` parts when present and scaled by `ArmorFit` (`spell.rules`) from those parts'
boxes; whole-model bounds when the parts are missing; the `KindFits` table for hand fits. Shell state reaches the render
state through `RegisterRenderStateModifiersEvent`. The same layer draws the held items at the hand spots where the
renderer's own layers do not. The ender dragon has no layers: a client Mixin draws its gear. The rider is never drawn, and in first person a shell is not drawn
for its own rider (§6.9): mob models are drawn from both sides (`RenderPipelines.ENTITY_CUTOUT`
turns culling off), so from the eyes the inside of the head would fill the view. Vanilla's mount
health bar is hidden for
shells, so the player's own hearts and food bar show. Particles use vanilla types (dust,
firework, enchant) sent from the server as `ScrollFx` does; no new particle type.

**The rainbow words.** A GUI layer draws the text scaled up, once per color band with a
scissor box, so each letter is striped top to bottom. It reads only the local player's
just-acquired value.

## 16. Build steps

Each step ends playable. Step 1 is first because the approach leans on riding doing things it
was not made for; a failure there goes back to Will before anything else is built.

1. **Checks** (built: Part 1 plan). Small GameTests and source reading, recorded in `docs/api-notes.md`:
   - steering a wolf, slime, fish, wither, ender dragon, pig and unsaddled horse through the
     Mixins; every registered living kind builds a shell that steers (lists the ones that do
     not); the sneak path with and without Mixin 3;
   - two shells of one kind next to the collected mob (no UUID clash); a shell built from a
     lit creeper, a vex, a charging wither and a curing zombie villager stays calm;
   - logout and login as a rider, a crash with the shell saved twice, and the shell's set-up
     after both;
   - each travel event (portal, End exit, `/tp`, pearl, chorus) fires for a rider; a boat
     click; spectator mode; a shell removed by `/kill`;
   - damage passing: which event gives the amount before armor, a zero-damage flinch, `/kill`
     on the rider, a totem in each hand;
   - scale sliding with collision, the shift to free space, and the client's vehicle moves
     while growing; the camera height;
   - the freeze and thaw on a walking, a flying and a boss mob, through a conversion;
   - the library payload reaches only its owner, its size with 80 full entries, and the shell
     marker's arrival before or after the passenger packet;
   - the inventory key on a horse shell; a synced server config read in a screen on a dedicated
     server; `EntityInteract` on dragon parts; effect kept through respawn.
2. (Built: Part 2 plan; §21.) Scroll, effect, library, collecting, freeze, celebration, `/givemorph`, the grid.
3. (Built: Part 3 plan; §22.) Morphing, the change, block breaking, health and damage, death, changing back, smoke,
   travel; the rider hidden (§6.2), the own shell hidden in first person (§6.9), sleeping (§6.17), breath (§6.18), effects that follow the kind
   (§6.19), other players' clicks on a shell (§6.20), the copper golem's freeze (§6.21), the cube kinds' shift (§6.5).
4. (Built: Part 4 plan; §23.) Gear: held items, armor on every kind, extra slots, the inventory screen and key.
5. (Built: Part 5 plan; §24.) Info page, ranks, family tree, hints, spawn map.
6. (Built: Morph Movement plan; §25.) Piece 2, part 1: flying, swimming, the jump bar, Levitation in a shulker shell, the
   flying style on the client, the Abilities window.

## 17. Error handling

| Risk | Handling |
|---|---|
| Beta API drift | Step 1, and every hook recorded in `docs/api-notes.md` before use. |
| A step 1 check fails for one kind (most likely the ender dragon) | Report to Will with the choices; do not work around it silently. That kind may be refused for morphing in this piece (§14, Special kinds). |
| A kind's mod is removed | Its entries are kept as raw data but not shown or counted (§13); they return with the mod. |
| A registered kind cannot be created from its entry (data changed) | The square shows the kind's spawn egg and morphing into it is refused with a message. The library still loads. |
| Corrupt library data | The bad entry is kept raw with a logged warning; the rest load. Never fail a login or a respawn. |
| Shell lost or removed while the player is morphed (killed by a command, chunk error) | `Morphing`'s check finds a morphed player whose vehicle is not their live shell and changes them back by §7.2, at their current spot. |
| A shell with no rider (crash between steps, rider data lost) | It is discarded when it next joins a level or ticks. |
| Server stops mid-change | On load the change resumes from the change record: finished at full size if there is room, else reversed. |
| Mob facts name unknown kinds or are mistaken | A relative that names no kind, or one that cannot be collected, is skipped with one log warning. In a datapack, NeoForge logs a kind that does not exist and skips it, and skips a whole file that does not parse or has a misspelled rank; the mod's own facts still apply (Morph Part 5 spec §5.3, §8). Bad `rankLimits` fall back to the defaults with one warning. |
| Hostile `MorphRequest` (kind not owned, spam) | Validated server-side; ignored. A request during a change is ignored. |

## 18. Testing

**Unit tests and jqwik properties (pure core).** Health share: rounds down to a half heart, floor
at half a heart, there-and-back never gains health unless the floor applied. Rank: bands, a rank set by hand wins, bad limits fall back. Hints: same input gives the same mask, first letter
kept, half of the letters hidden (rounded down), length kept. Library order: Yourself first, then A to Z; search matches
only owned kinds. Armor fit: a fitted box never is larger than its target part by more than the
armor's own padding. Slide start: the smaller ratio, clamped to 0.0625-16, never bigger than the
old box.

**GameTests (server rules).** Cast rules (§1), including `/effect clear` turning a morphed
player back (§1.7) and Morphation kept through respawn (§1.5). Collect: each condition of §2.1,
the excluded entities (each of the mod's three, a mannequin, a shell), what an entry keeps and
drops (appearance details kept; no UUID; a chested donkey's chest and items, a villager's inventory and
trades, an enderman's block gone), freeze and thaw across a save, a second collect of a frozen
mob, a frozen pig struck by lightning, an already no-AI mob never thawed, swap, the normal action
skipped or kept. `/givemorph`: permission, plain entry, already owned, refused kinds. Morph:
each condition of §6.1, shell built from the entry and owned by the rider, a shell spawned while
the collected mob still lives (both exist), the shell set up again after a save and load,
steering moves a wolf and a pig shell by the rider's input, share kept in both directions,
regeneration and starvation while morphed, block breaking with drops, each reversal cause of
§6.6, mob-to-mob, no dismount on sneak, no boat ride while morphed, a zombie targets a villager
shell and the player's own bound vex does not (§6.11), another player's hit on a shell with PvP
off. Travel: a portal and `/tp` change the player back first. Damage and death: a hit on the
shell hurts the player by the same source, the player's armor wears, a totem in either hand
saves once, `/kill` on the player with matching armor worn (with and without `keepInventory`),
the death message names the killer, no drops from the shell, extra-slot items dropped with the
player's or kept, effect and library kept. Change back: nearest free spot, extra-slot items
returned, modifiers removed. Gear: display copies in step, a fox shell does not eat a held golden
apple, three helmets protect and wear, matching armor protects and wears, no slot means the item
moves. Persistence: library and morph state codecs, a library with one corrupt entry survives a
save, a death and a respawn with the others intact, an entry of an unregistered kind kept, an
entry saved at an older data version loads.

**`runData`** proves the client classes load. It constructs no screen or renderer. Since piece 2 part 1 it also proves that
the client's entry point set the flying-style source (`FlyingStyleSourceCheck`).

**Movement (piece 2 part 1).** The Morph Movement spec's §16 lists the tests: the pure core (`MorphMotion`,
`MorphMovement`, `FlyingStyleList`), GameTests for flying, the dragon's blocks, swimming and flopping, the jump bar and
Levitation, and the playtest section "Morph (Movement: flying, swimming, the jump bar)".

**Playtest (Will).** New section in `docs/playtest-checklist.md`: scroll and effect icon; stars,
confetti, rainbow words (first collect included), sound; the freeze on a walking, a flying and a
boss mob; every screen; dark shapes and hints; the change and the size slide; breaking out of a
house; the reversal message; the camera for a small, a tall and a huge mob; steering; the
health bar; held items and armor on the starter five, on a zombie, a wolf with wolf armor, a
slime, and the three wither helmets; the inventory screen and key; smoke; logout while morphed;
a portal changing the player back; a second player's view.
Armor on every other kind is one checklist line per kind, filled in as Will meets them.

## 19. Delivery

- `mod_version` follows the commit types (1.3.0 is already the Inventing Table's release, so the
  next release with a `feat` commit is 1.4.0); README and `neoforge.mods.toml` name the
  new spell.
- `docs/api-notes.md` (new section from step 1, including the SCALE caps of the dragon, happy
  ghast and shulker, and each hook used), `docs/mutation-testing.md` (new row),
  `docs/playtest-checklist.md` (new section), `CLAUDE.md` (the packet rule names Morph's
  packets; the Mixin list names the new Mixins), `effect/CureImmune.java` Javadoc (§12).
- `spell/Allies.java`: a shell counts as its rider for the ally rule (§6.11), with GameTests.
- Registrations: the attachment types in `Spellcraft.java` beside the others, the Mixins in
  `spellcraft.mixins.json`.
- Code comments cite this spec as `Morph spec §6.7`, never `Functional spec §…`, which
  `FunctionalSpecReferencesTest` reads as an Evoking paragraph.
- The plan may split by build step, as Evoking II did.

## 20. Step 1 findings

Build step 1 (§16) was built by `docs/superpowers/plans/2026-11-18-morph-part-1.md`. This section records where the
sources did not fit Part B, what was built instead, and what Will decided. Part B above is left as it was written:
where a row here disagrees with it, the row is what was built. The facts and their line numbers are in
`docs/api-notes.md` §29.

### Built differently from Part B

| # | Spec says | The sources say | What was built |
|---|---|---|---|
| 1 | The ender dragon is steered through Mixin 2 (§14, Special kinds) | `EnderDragon.aiStep` never calls `super.aiStep()` or `travel`, so `travelRidden` is never reached for it | Steers a dragon shell from a tick handler (Task 10) |
| 2 | Mixin 1 also overrides `canBeRiddenUnderFluidType` (§14, Steering 1) | In water, a kind in the `dismounts_underwater` tag (pig, horse, strider and others; a wolf is not one) asks the rider to get off through `stopRiding()` (`CommonHooks.onLivingBreathe`), which the mount rule refuses | Builds no fluid override; Task 5 tests a pig shell under water |
| 3 | Mixin 3 is dropped if the mount rule covers the sneak path (§14, Steering 3) | It does not: with the dismount refused, `Player.rideTick` still skips `super.rideTick()` while sneak is held, so the rider is neither ticked nor moved with the shell | Keeps Mixin 3 (Task 5) |
| 4 | A shell with no rider is discarded "when it next joins a level or ticks" (§17) | A login adds the saved shell to the level before the rider mounts it (`ServerPlayer.loadAndSpawnParentVehicle`) | Discards on the shell's tick only, never at join (Task 5) |
| 5 | Every size change of a mob shifts it to free space (§10) | Only growth, only on the server, and only when the new box is at most 4 wide and 4 tall (`Entity.refreshDimensions`); never for a slime, magma cube or sulfur cube (`AbstractCubeMob.refreshDimensions` puts the mob back) nor for a vex (`noPhysics` during its tick) | Records it; Task 9 tests the shift on a cow and its absence on a slime. Decided: step 3 shifts the three cube kinds itself (§6.5, §14 The change) |
| 6 | Portals and the End exit are caught through `EntityTravelToDimensionEvent`, `/tp`, pearls and chorus fruit through `EntityTeleportEvent` (§14) | `ServerPlayer.teleport` fires `EntityTravelToDimensionEvent` for every teleport, in the same dimension too; a riding player cannot use a portal (`canUsePortal(false)`), the shell does | Listens to both events, for the rider and for the shell (Task 6) |
| 7 | Step 1 picks the damage event (§14, Health and damage) | `LivingIncomingDamageEvent` runs after the kind's own immunities and before blocking and armor; setting its amount to 0 leaves the flinch | Uses that event (Task 8) |
| 8 | "A shell removed by `/kill`" (§16) | `/kill` hurts a living mob; the hit passes to the rider like any other, so `/kill` on a shell kills the player | Tests exactly that (Task 8); a shell is only ever removed by a discard (except a dragon shell: row 18) |
| 9 | A shell cannot be leashed, bred or ridden by others (§14, Shell) | All three start with a click on the mob | Refuses every click on a shell (Task 7b), which also stops shearing, milking, dyeing and trading |
| 10 | A morphed player cannot ride anything else (§6.14); `EntityMountEvent` is canceled only in two cases (§14) | A boat or a minecart can also pick up the mob; a forced mount (`/ride`) can put another player on a shell | A shell may not mount anything either, and nobody may mount a shell that already has a passenger (Task 5), which is how "ridden by others" (§14, Shell) holds for a forced mount |
| 11 | GameTests check the marker's arrival and the owner-only payload (§16) | A GameTest's mock player has no NeoForge channel, so attachment sync and custom payloads are never sent to it | Answers both by source reading (Task 1) |
| 12 | Mixin 1 targets `Mob` and each class that overrides `getControllingPassenger` (§14, Steering 1) | The five `Mob` overrides (`AbstractHorse`, `Pig`, `Strider`, `HappyGhast`, `AbstractNautilus`) each return their own rider or fall back to `super`, so `Mob`'s answer is reached for every shell | Targets `Mob` only (Task 3) |
| 13 | Portals and the End's exit change the player back first, then move them (§6.16) | A riding player never uses a portal; its shell does, and only if the shell may: a dragon or wither shell never can (`canUsePortal` is false), and no shell can take the End's exit while its rider has not seen the credits (`Entity.canTeleport`). In those cases no travel event fires and the rider stays in | Records the limits (Task 6) and adds no rule. Decided: no rule; §6.16 said so. Changed by the branch review of Part 3: the End exit now changes a rider back (§22) |
| 14 | Says nothing about beds (§6.14) | `LivingEntity.startSleeping` asks the rider to get off and ignores the refusal, so a rider can be asleep while still in its shell | Pins what vanilla does with a GameTest (Task 5) and adds no rule. Decided: §6.17, build step 3 |
| 15 | Pearls, chorus fruit and `/tp` are caught through `EntityTeleportEvent` (§14) | The same event fires for an enderman's or a shulker's own teleport, which carries the rider along | Releases on `EntityTeleportEvent` only when the entity is a player; a shell's own travel is caught through `EntityTravelToDimensionEvent` (Task 6) |
| 16 | A hit on the shell is passed to the rider and the shell takes none (§14, Health and damage) | A hit set to 0 still starts the shell's own 20-tick invulnerability, which then answers "not hurt", with no flinch, for a second hit the rider did take | Sets the shell's invulnerability ticks to 0 on a passed hit, so only the rider's own window counts (Task 8) |
| 17 | Every shell is steered like a walking mob, with gravity (§6.12); a tick handler positions the dragon's parts from the steered body (§14, Special kinds) | The dragon cannot walk: it has no `travel`, no gravity and no collision. `EnderDragon.aiStep` runs its phases unless the dragon has the no-AI flag, whoever controls it, and the client draws its facing from a flight history that a no-AI dragon never records | `Shells.apply` gives a dragon shell the no-AI and no-gravity flags; a tick handler flies it where its rider looks at 0.7 blocks a tick, records the flight history and places the eight parts with vanilla's formulas (Task 10). The flight is a stand-in until piece 2; Will judges it in the playtest; the tick also sets the flags again whenever something cleared them, because a ridden dragon shell without the no-AI flag crashes the server tick ("Attempted to move entity on a logical side not permitted to simulate movement"), pinned by a sixteenth test (Task 10) **Closed by piece 2 part 1 (§25): every flying and swimming kind has its own movement; the dragon flies through `ShellMotion` and beats its wings.** |
| 18 | A hit on the shell passes the kind's own immunities first, then goes to the rider (§14, Health and damage); `/kill` on a shell (§16) | A dragon lets only a player's hit or an explosion through and quarters a hit that is not on its head or neck; `EnderDragon.kill` removes the dragon and hurts nothing | Builds no rule: the rider of a dragon shell is hurt only by players and explosions, and `/kill` on a dragon shell freed its rider alive (the exception to row 8) until the step 1 fix. GameTests pin both (Task 10). Decided: keep the hits (§6.11); `/kill` kills the rider (§7.6), a step 1 fix **Closed by piece 2 part 1 (§25): the hit rule stands, and `/kill` still kills the rider.** |
| 19 | Says nothing about servers that forbid flight | A dedicated server with `allow-flight=false` (the default) kicks a player whose vehicle floats for 80 ticks, unless the vehicle has the no-gravity flag or is a happy ghast. Ghast, phantom and allay shells float | The dragon shell is exempt through its no-gravity flag (Task 10). The other three are recorded and not handled. Decided: they get the flag too (§14, Special kinds), a step 1 fix **Closed by piece 2 part 1 (§25): `ShellFloatingMixin` replaces the no-gravity flag for the ghast, phantom and allay.** |
| 20 | Says nothing about a dragon shell and blocks | The dragon has no collision, so its rider's client flies it into blocks, and the server refuses a vehicle move that ends inside a new block: the shell is pulled back wherever its 16 by 8 box would enter a block. With the no-AI flag it breaks no blocks and hurts nothing it touches | Records it and adds a playtest item (Tasks 10, 12). Decided: step 1 leaves the pull-back; piece 2 breaks blocks as vanilla's dragon does (§9) **Closed by piece 2 part 1 (§25): the dragon breaks the blocks its body enters and is not pulled back.** |
| 21 | Direct damage to the rider is refused except what bypasses invulnerability (§14, Health and damage); "starving hurts as it does for a player" (§6.7, §18) | Starvation is a direct hit on the player (`FoodData.java:64`) and `starve` is not in `bypasses_invulnerability` (`DamageTypeTagsProvider.java:61`); the rider's own drowning (`CommonHooks.java:1454`) and its poison and wither damage are direct hits too | Builds the §14 rule as written (Task 8), so the rider takes none of them. Decided: starvation and effect damage hurt, the rider's own drowning and suffocation do not (§6.15, §14), a step 1 fix |
| 22 | The player becomes its rider: invisible, inside it (§6.2); the rider is never drawn (§15) | Nothing in Part 1 hides the player: the hitbox is 0.1 wide but the model is drawn at full size, and Part 1 adds no client code | Hides nothing. The playtest item for F5 says the player is still drawn. Decided: build step 3 (§16) |

### Other findings

- The kinds a rider cannot steer in this part: squid, glow squid and shulker (Task 4; the ender dragon, which the first
  sweep also listed, is steered from a tick handler since Task 10). They can be morphed into and stand still until
  piece 2. Piece 2 part 1 made the squid and glow squid swim (§25); the shulker's movement waits for the attacks part.
- The kinds whose logged speed is the attribute's default 0.7 may be too fast: bat, cod, ghast, phantom, pufferfish,
  salmon, slime, sulfur cube, tropical fish, vex, wandering trader and the Bound Vex (api-notes §29, "Sweep (Task 4)").
- Thorns and other post-attack effects on the rider's armor never fire, because the attacker's target is the shell
  (Task 8). For Part 4.
- `Creaking`, `Warden`, hoglins and `Zoglin` set their attack target in brain memory, past the target rule (Task 8).
  Unverified whether they ever pick the rider. For Part 3.
- Two appearance details were not on §13's list (added, decided below): the copper golem's `weather_state` (a collected oxidized golem comes out
  unweathered) and the goat's `IsScreamingGoat` (sound only) (Task 7a).
- `Shells.setScale` is a transient modifier, so Part 3 must set it again at each login; and changing back needs a slide
  from the current scale to the start scale, which `MorphRules.slideScale` (always toward 1) does not give (Task 9).
- The no-AI flag does not stop a hissing creeper's fuse, and a mob frozen in mid-air hangs there (Task 11). For
  Part 2's freeze.
- A death drops every effect, and it is already dropped when `PlayerEvent.Clone` is posted, so spec §14's "the same
  hook" for keeping Morphation through a death cannot copy it from the dead player: Part 2 must remember the effect
  before the death and give it back in Clone. A GameTest pins both halves
  (`shell_survival_a_clone_handler_gives_back_an_effect_it_remembered_before_the_death`; api-notes §29, "Effects through
  a respawn") (Task 11).
- A ridden dragon shell without the no-AI flag crashes the server tick ("Attempted to move entity on a logical side not
  permitted to simulate movement"), so `Shells.onShellTick` sets a dragon shell's flags again whenever something
  cleared them (Task 10; one test more than the plan wrote, 16 dragon tests).
- Every kind was also built through `Shells.spawn` (Task 7b, `every_kind_builds_a_shell`): 91 of the 95 kinds with
  attributes build a shell; the four that do not are not mobs (armor stand, mannequin, this mod's mirror image and
  villager ghost).
- A mock player's equipment modifiers are never applied, so the armor test sets the armor attribute directly (Task 8).
  In the playtest list, the hit item is where real armor is seen to work.
- The measured library size (api-notes §29, "Library size (Task 11)"): the heaviest appearance details of the kinds tried is a zombie
  villager's, 188 bytes, and 80 of them are 14,966 bytes. A command-made name can be long, so the real payload can be
  larger.
- By the source (`EnderDragon.java:199, 212, 364`) the dragon shell should be drawn in the sitting pose with still
  wings, and near an End crystal it should show the healing beam (Task 10). Only the tester can see it: the dragon
  playtest item checks it.
- `/morphprobe` is meant to be kept out of a release by FML's guess whether the game is a production run; that is not
  yet proven, and the real-profile playtest item checks it.
- The config-sync playtest item moves to Part 5, the first part with a screen that reads a config value.
- Rider hiding has no build step in §16: nothing in Part 1 hides the player's own model (row 22).
- Not in any part of the plan, and waiting for Parts 2 and 3: `Shells.checkRider` (spec §14, §17; needs the morph state,
  so Part 3), the ally rule of `spell/Allies.java` (§6.11, §19; no build step names it, Part 3 is the natural one), and
  the modded-kind set-up of `Shells.apply` (§14, Shell; Part 2, with the deny-list).
- The rider's size and seat come from the shell it rides (its vehicle and marker), on both sides, not from the morph
  state (Task 9; spec §14, Rider). Part 3 may keep that or move it to the morph state.
- Travel releases the rider and discards the shell with `Shells.release`: no smoke, no health share, no free-spot
  search (Task 6; spec §6.16 says "smoke included"). Part 3 replaces it with the real change back.
- On a horse, donkey or llama shell the inventory key opens the mob's screen until Part 4 takes the key first (api-notes
  §29, The inventory key; spec §6.8, §15). Closed by Part 4 (§23).
- Version: spec §19 planned a bump to 1.3.0 for build step 3, but `gradle.properties` on main already says
  `mod_version=1.3.0` (the Inventing Table's release), so the release after Part 3 needs a new number (decided below);
  Part 1 bumps nothing.

### Other findings after step 1

- A fully oxidized copper golem turns into a statue block at random (`CopperGolem.updateWeathering`, `turnToStatue`
  discards the mob), and its tarnish runs in `tick()`, whether or not the mob's brain runs. A copper golem shell does
  the same, which drops its rider out. Tarnish takes 504,000 to 552,000 ticks a stage (about 7 hours of play), three
  stages to oxidized. An axe scrapes off one stage, honeycomb waxes the golem so it stops, lightning undoes one stage.
- A slime, magma cube or sulfur cube is put back after the shift because `AbstractCubeMob.refreshDimensions` saves its
  position, calls the base method (which shifts it) and then sets the saved position again.
- Vanilla's undead kinds are in `ignores_poison_and_regen`; only the wither and the wither skeleton refuse the wither
  effect (`LivingEntity.canBeAffected` and its overrides). A zombie does take the wither effect.

### Decided (2026-12-19)

Step 1 fixes, built on the step 1 branch before it merges:

- `/kill` on a dragon shell kills its rider (rows 8, 18; §7.6, §14 Special kinds).
- Ghast, phantom and allay shells get the no-gravity flag (row 19; §14 Special kinds). *Replaced by piece 2 part 1: `ShellFloatingMixin` makes them floating vehicles and the flag is gone from them; only the dragon keeps its own (§25).*
- Starvation and effect damage reach the rider; its own drowning and suffocation do not (row 21; §6.15, §14 Health and
  damage).
- The copper golem's `weather_state` and the goat's `IsScreamingGoat` join the appearance details (§13), and code and
  docs call them appearance details, not look keys.
- A copper golem shell never turns into a statue (§6.21, §14 Special kinds).
- From the playtest: `/morphprobe @s` changes the player back, as `/morphprobe off` does.

Recorded for later steps:

- Portals and the End's exit (row 13): no rule; the player changes back to go through (§6.16).
- Beds (row 14): a shell no wider than one block sleeps with its player; a bed under water works (§6.17, step 3).
- Breath (§6.18), effects that follow the kind (§6.19), other players' clicks on a shell (§6.20) and the copper golem's
  freeze (§6.21): step 3.
- The kinds not shifted when they grow (row 5): step 3 shifts slime, magma cube and sulfur cube shells itself; the
  vex and mobs past 4 blocks are not shifted (§6.5, §14 The change). Step 3 replaces the GameTest
  `a_growing_slime_is_not_shifted` with one that the slime shell is shifted.
- The dragon (rows 17, 18, 20): the stand-in flight stayed until piece 2; it is hurt only by players and explosions
  (§6.11); piece 2 breaks the blocks it flies into (§9). Flying kinds share one control in piece 2 (§9). *Done in piece 2
  part 1 (§25): the dragon flies by `ShellMotion` and breaks the blocks its body enters; the hit rule stands.*
- Rider hiding (row 22): step 3 (§16). The playtest saw the player's full-size body around a small shell (a cat);
  the shell is already the kind's own size and the rider's box is tiny, so hiding the rider is the whole fix.
- From the playtest: in first person the inside of the shell's head blocks the view. Step 3 hides the player's own
  shell in first person (§6.9, §15 Drawing).
- From the playtest: mobs should treat a shell as the mob it is (an enderman shell is left alone by mobs that leave
  endermen alone). That is §6.11 as written, and step 1 does it for goal-based targeting; the known gaps are the four
  brain mobs (Other findings, for Part 3).
- Items a live shell makes (a chicken's egg, a dispenser's shears): they stay, as the kind's nature (§6.11).
- Morphation through a death: remembered at the death, given back in Clone (§12).
- Version: follows the commit types; 1.4.0 is next (§19).

Still open: anything the playtest of `docs/playtest-checklist.md` ("Morph (Part 1: shells)", "Morph (Part 3: morphing)") turns
up. If the playtest shows the dragon pulled back somewhere else than row 20 says, correct row 20 here and the checklist
item together.

## 21. Step 2 notes

Build step 2 (§16) was built by `docs/superpowers/plans/2026-12-20-morph-part-2.md`. This section records what that plan
decided, what it left for later parts, and where what was built differs from Part B. Part B above is left as it was
written: where a row here disagrees with it, the row is what was built. The facts and their line numbers are in
`docs/api-notes.md` §30.

### Decided in the plan

1. **Yourself is always shown**, first in the grid, whatever the search says (§4.3 says "always"; §4.8 lets the search
   match it, and an always-present square is the simpler reading).
2. **A hissing creeper stops hissing when frozen**: its swell direction is set to -1, so the fuse runs back down. A
   creeper lit with flint and steel (`ignited`) still explodes: vanilla keeps it lit for good (api-notes §30, "The
   creeper during a freeze").
3. **An entry too big to send** (its appearance over 8 KiB, which only a huge command-made name can reach) is sent to
   the client without its name tag, one still larger is sent with an empty appearance, and the server logs a warning;
   the saved entry keeps the name (api-notes §30, "The 8 KiB name rule").
4. **The grid's squares are the creative inventory's**: 18 pixels, on a gray panel drawn with fills in the creative
   inventory's colors, with vanilla's scroller sprites.

### Changed by the review of 2026-12-20

- **The death flag is written from the current state.** `MorphationDeath.onDeath` now sets `MORPHATION_AT_DEATH` to
  whether the dying player has Morphation (it used to only set it), so a flag left by a death another mod canceled
  cannot give Morphation back after a later death without it (§1.5, §1.7). The respawn cast takes its duration from
  `Spells.MORPH`.

- **The payload's total size is bounded.** `MorphLibraryPayload.of` adds up each entry's encoded bytes; once they reach
  512 KiB, every later entry is sent with an empty appearance and owner, and an owner name is cut to 64 characters. The
  per-entry 8 KiB rule alone allowed up to 4096 entries of 8 KiB, an oversize packet that would disconnect the owner on
  every login (api-notes §30, "The library payload's size"). Each degraded send is logged once per run, not on every send.
- **Corrupt library data stays raw and is logged (§13, §17).** An entry whose `appearance` or `owner` has the wrong type
  stays raw (it used to load as an empty entry and be overwritten); an `entries` value that is not a list is written
  back unchanged; a load logs one warning with the count of corrupt or repeated entries.
- **A load filters again after the data fixer**, by the allow-list or deny-list of §13, and keeps a modded kind's own
  `id` key. The deny-list gained `Sitting`, `CanBreakDoors`, `InWaterTime`, `DrownedConversionTime`, `Tame`, `Bred` and
  `Temper` (each checked against the save methods in `build/mc-src`). Other mods' own UUID and item keys are still not
  known; the deny-list design stays.
- **A click attaches no library.** `Collecting.onClick` reads the player's library with `getExistingData` for the
  owned-kind test and attaches one only when it collects or swaps, so a player who never collects gets no empty library
  saved (§2.1, §14 Collecting). `Celebrations` keys its shows by the player's UUID (a respawned player is a new object
  with the old one's id).
- **The grid's drawing fails soft (§4.4, §4.5, §17).** A mob whose renderer throws is remembered until the next library
  copy and shown as its spawn egg (it used to crash the frame); each build or draw failure is logged once per kind and
  library version. The spawn egg shows only on an owned square: an unowned kind that cannot be pictured stays the plain
  dark square, so the egg's colors do not show what is not collected. The black shape respects the current scissor.
  Only a left-click on the scroll track drags it, and typed search text survives a window resize.
- **The words' and the grid's logic lives in the pure core.** `Rainbow` holds the "no collect" value (`NO_COLLECT`), the
  rule for when a look at the synced value starts new words (`starts`) and the words' phase (`phase`); `MorphGrid` holds
  the point-to-square arithmetic (`squareIndex`, `squareAt`). The client classes only call them.

### Left for later parts

- **Part 3 (morphing; built, §22):** §4.10 (left-click and the "Are You Sure?" box; Part 2's left-click does nothing), the outline
  of §4.6 on a kind (Part 2 always outlines Yourself, because nobody can be morphed yet), §1.7's turning back, §2.11.
- **Part 5 (info page):** §4.11 (right-click), §5, the rank item of §4.4.

### As built, where it differs from Part B or the plan

- **Rainbow.isFresh** accepts a collect from `FRESH_TICKS` before to `FRESH_TICKS` after the client's level time, not
  only from before. The client's level time is re-synced from the server about every 20 ticks, so it can lag the
  server's, and a fresh collect can look slightly in the future (Task 12 review ruling; no §30 fact, a design ruling). A value that arrives with a
  login or a dimension change is far older and is still ignored (§13, Just acquired).
- **AcquiredOverlay** (the rainbow words' layer) forgets its state on leaving a world, skips a negative age and clears
  itself once faded, so no old words appear after joining another world (Task 12 review; no §30 fact).
- **The scroll's icon glyph** has its origin at (6, 4), not (5, 5): no closer origin keeps the glyph on the paper. Milk is
  drunk in tests with `milk.getItem().finishUsingItem(milk, level, player)`, the 26.3 form (Task 4; no §30 fact, found by a compile error).
- **26.3 names:** the class is `Enderman` (not `EnderMan`); `MorphKinds` tests the tag through
  `BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(kind).is(...)` (26.3 has no `EntityType.is(TagKey)`, and
  `builtInRegistryHolder()` is deprecated); the library screen is read and opened through `minecraft.gui.screen()` and
  `minecraft.gui.setScreen(...)` (26.3 has no `Minecraft.screen` or `Minecraft.setScreen`); a test payload buffer uses
  the three-argument `RegistryFriendlyByteBuf` constructor with `ConnectionType.NEOFORGE` (Tasks 5, 6, 7, 11; none of these has a §30 fact, all were found by compile errors).
- **Error Prone** refuses `==` on entities and entity types, so the code and tests compare with `equals` (the just-acquired
  sync predicate is `holder.equals(player)`, the player kind is compared with `equals`) and find the piglin with
  `getEntitiesOfClass(ZombifiedPiglin.class, box)` (Tasks 6, 8, 9; no §30 fact, a compiler check).
- **Test details the reviews added:** a chested donkey is loaded from a tag (its inventory is sized only on load); the
  3700 entry carries a JSON-string name that only the data fixer turns into a component, so its test proves the upgrade
  runs (§30, "Data fixing an entry"); unread entries come back unchanged, a non-compound element included, and a death
  keeps the whole saved library (Tasks 5, 6).
- **Docs:** `CLAUDE.md`'s packet rule now names the one clientbound payload, `MorphLibraryPayload`, beside the two
  client-to-server packets; §15's "library payload" row is built as written. The shell marker and just-acquired values go
  through NeoForge's attachment sync, as §15 allows (§30, "Attachment serializer" and "Clientbound payloads").

## 22. Step 3 notes

Build step 3 (§16) was built by `docs/superpowers/plans/2026-12-22-morph-part-3.md` from
`2026-12-22-morph-part-3-design.md` ("the Part 3 spec"; a "D" number is one of its decisions). This section records the
decisions, what the plan left for later parts, and where what was built differs from Part B, the Part 3 spec or the
plan. Part B above is corrected where a numbered paragraph or a Part B sentence said something the code now does
differently; elsewhere it is left as written, and a row here wins. The facts and their line numbers are in
`docs/api-notes.md` §32. The full GameTest run ends with "All 1349 required tests passed" (2026-12-23, 3 to 6
minutes). No tester has seen this step in play: the playtest list is `docs/playtest-checklist.md`, "Morph
(Part 3: morphing)".

### Decided in the Part 3 spec

1. **D1.** The change record keeps the entry of the shape being left (`MorphEntry.of(oldShell)`), not the old shell's
   full saved data. A wolf dyed while the player was in it comes back dyed; only timers are lost (§13, §6.4).
2. **D2.** The health and armor modifiers are saved (permanent) modifiers with fixed ids, not transient ones, so a login
   keeps them and a wither's 300 health is not clamped to 20 by the load. The shell's scale modifier is saved too (§14).
3. **D3.** Effects the new kind is immune to are removed from the player when they morph, not only refused later
   (§6.19).
4. **D4.** The new shell stands where the old one stood, and a released rider is put at the shell's feet, so a chain of
   morphs does not climb.
5. **D5.** The change lasts `changeSeconds` (server config, `morph` section, default 3, 1 to 60): the first two thirds
   slide the size, the last third is the swirl. The smoke lasts `smokeSeconds` (default 15, 1 to 3600) (§14).
6. **D6.** Dragon and wither shells break what a player could break, not vanilla's lists for those two kinds (§6.6).
7. **D7.** A vex shell is shifted like any other small mob (§6.5).
8. **D8.** A mob the player hits fights back, against the shell; brain mobs and the grudges of piglins and wardens move
   to the shell with it (§6.11, §6.15).
9. **D9.** Speed, slowness, jump boost, slow falling, levitation, water breathing, conduit power, dolphin's grace,
   invisibility and glowing are copied from the rider to the shell; the list is the effect tag
   `spellcraft:shared_with_shell` (§6.19).
10. **D10.** A shell never keeps players awake, so a zombie shell can sleep (§6.17).
11. **D11.** A mooshroom shell cannot be sheared, because shearing turns it into a cow (§6.20).
12. **D12.** A morphed player mines at a standing player's speed, not the fifth a passenger gets (§6.8).
13. **D13.** Ghostrail while morphed still protects the player from hits but does not carry the shell through blocks.

### Closed from step 1 (§20)

- The four brain mobs (`Creaking`, `Warden`, `Hoglin`, `Zoglin`) and the piglins are settled after each of their own
  ticks by `ShellTargets.onHunterTick`; the playtest no longer has to find out whether one of them attacks.
- `Shells.checkRider` is `Morphing`'s per-tick check (§14, Dismount and mount rules). The ally rule of `Allies` and
  `TrailFires` is built (§6.11, §19). `Shells.setScale` is a saved modifier, so nothing sets it again at a login (§20,
  "Other findings"). Beds, hiding the rider and the cube kinds' shift are built as §16 step 3 says.
- `/morphprobe` is deleted, with its GameTests. The real change back replaced the probe's stand-in.

### Left for later parts

- **Part 4 (gear):** held items and armor drawn on every kind, the extra slots, the inventory screen and key (§8, and
  §6.8's horse inventory). Built: §23.
- **Part 5 (info page):** §4.11, §5, the rank item of §4.4.
- **Piece 2:** flying, swimming and the mobs' own attacks. The dragon keeps its stand-in flight; squid, glow squid and
  shulker shells still cannot move. *Piece 2 part 1 (§25) replaced the dragon's stand-in flight and made the squid and glow
  squid swim; only the shulker shell still cannot move (movement spec D8).* Whether the kinds with speed 0.7 need a cap is a playtest question.
- **Accepted limits:** a mob that joins a fight only because a neighbor was hit (a second zombie) does not join; healing a
  mob gives itself is dropped; a zombified piglin's own rest rule is not reached by `ShellRestMixin`, so a wide rider in
  the Nether is told "too big" and the bed does not explode; a request made during a change is ignored without a word;
  in the confirm box M does not close it (Escape and No do); the mount's hearts or the dismount line may flash at a
  login, if the shell's marker arrives after its passenger, as the Part 3 spec assumes (the playtest asks); hidden model parts count when the confirm box
  measures a mob (it can only make the picture a little smaller); a modded shearable that is not ready for shearing
  runs its own click code.
- **Limits found by the branch review of Part 3** (left as they are; the Part 3 spec §8 and its "Limits of Part 3" say more):
  an iron golem that defends a villager answers nothing to a rider who angered a village (`DefendVillageTargetGoal` picks the
  player by village reputation, and `ShellTargets.onTarget` cancels it because `isProvoked` knows nothing of a village);
  a rider gets no Bound Vex rescue, no void catch, and Ghostrail records no start spot for it (a design decision: a shell
  cannot use them yet); a dispenser can dress a shell with armor, a saddle or a carpet and the item is lost with the morph
  (§6.11; closed by Part 4, §23); `/effect clear <effect>` in the middle of a change does not stop that effect from coming back at a reversal;
  a restart or a logout in the middle of a fight loses the return of grudges; amount modifiers of other mods run twice on a
  hit on a shell.

### As built, where it differs from Part B, the Part 3 spec or the plan

- **Where a rider is checked.** The check of a rider runs on its shell's `EntityTickEvent.Post` (the Part 3 spec §7 says
  so too), and the player's own only when the player is in no shell: vanilla resets a rider's fall right after the rider's own tick, which would lose the
  fall a release carries over. `MorphChange`'s step is at low priority on the same event, after the check, and only for a
  shell that is live and whose rider's state names its kind.
- **`Morphing.end`.** It moves the player to the shell's feet when the shell is already being removed (a killed
  dragon was not released), and places the player only when there was a shell or a state.
- **Health.** `carryHealth` takes and returns the lift of the one-point floor, which the morph state keeps (`lift`), so a
  size 1 slime does not heal a player on the way back (§6.7; Part 3 spec §5). `MorphState.Change` also keeps the effects
  it removed (`removed`), and every way out that leaves the player as themself gives them back (Part 3 spec §6).
- **The room.** The rider's own right to break a block (`ServerLevel.mayInteract`, `Player.blockActionRestricted`) is asked
  as well, and the test runs on every tick of the slide, also for a kind that ignores scale (Part 3 spec §6).
- **The End exit.** No longer a limit: `ShellTravel.onShellTick` changes a rider back that has not seen the credits when
  its shell touches an End portal block in the End (§6.16). The dragon, the wither and a heart-bound Creaking stay as
  limits. A player on another mount gets off at vanilla's dismount spot when they morph.
- **Grudges.** `ShellTargets.returnAll` gives a mob's grudge back to the player when the shell goes, and a pet joins its
  owner's fight with the rider (Part 3 spec §8).
- **Other spells.** For another player's Bound Vexes and Fangs a shell is its rider (Evoking functional spec §4.9); Mirror,
  Fangs and Trailing work from a shell's feet, and a walking shell lays a trail (Trailing design, "Grounded").
- **Piglins.** `onHunterTick` also settles piglins and piglin brutes (`ANGRY_AT`), as a fifth brain kind: the grudge moves
  to the shell for the same time, whether or not the rider hit it (ruling of Task 7).
- **Potions.** `magic` joins `spellcraft:reaches_a_rider`, and the rule also lets `indirect_magic` through when the
  rider is both its causing and its direct entity (a drunk potion). Evoker fangs with no owner reach the rider once:
  vanilla's damage cooldown drops the second hit.
- **Sleep.** `ShellLife` keeps a set of shells it laid down, so a shell that got up by itself (a hit, a broken bed) is put
  back while the rider still sleeps, and compares bed positions, so a shell follows its rider to another bed. Getting up
  leaves the bed occupied when another entity sleeps in it. A sneaking rider with an item in a hand is not refused a
  bed: vanilla places a block then.
- **Clicks.** An empty bucket on a mooshroom shell is allowed: vanilla milks it (D11 is only about shears). A sneaking
  player is refused whatever they hold, because vanilla would tie the animals they lead to the shell first.
- **The box and its pictures.** The codec of `MorphRequest` is `StreamCodec<ByteBuf, MorphRequest>`. The confirm box
  measures the mob's own model (`ModelExtents`, `MorphGrid.turnedFit`) instead of guessing from its bounding box: the
  guess clipped a dolphin, a wolf, a pig, a ravager and a ghast. A click on a square whose kind cannot be looked up opens
  nothing.
- **`ShellMountMessageCheck`** (`ClientMixinCheck` since the 26.4.1 port). One class more than the Part 3 spec names: it makes `runData` apply the client Mixin
  (§12), so "the client Mixin is first checked when a world is joined" is no longer true.
- **Tests.** Several tests were written after the code and shown to bite by switching the handler off (the change, the
  check, the effects, the hunters). A mock player's instant effects do not tick, so the splash test applies the effect
  as the potion's loop does. Docs: `CLAUDE.md` names four packets and the five Mixins of Part 3.
- **Own-shell clicks (after Part 3).** Until 2026-12-24 every click of a morphed player hit their own shell, and so
  themself: their eyes are inside its box, and vanilla's crosshair search answers that box first. §6.22 is new;
  `2026-12-23-own-shell-clicks-design.md` has the design and its limits (a dragon shell can place nothing solid).

## 23. Step 4 notes

Build step 4 (§16) was built by `docs/superpowers/plans/2026-12-24-morph-part-4.md` from
`2026-12-23-morph-part-4-design.md` ("the Part 4 spec"; a "D" number is one of its decisions, and its §11 lists the
limits). This section records the decisions, what is left for later parts, and where what was built differs from Part B,
the Part 4 spec as first written or the plan. Part B above is corrected where a numbered paragraph or a Part B sentence
said something the code now does differently; elsewhere it is left as written, and a row here wins. The Part 4 spec was
corrected in place to what was built. The facts and their line numbers are in `docs/api-notes.md` §35. The full
GameTest run before main was merged in (at `949cbad`, 2026-12-24) ended with "All 1439 required tests passed"; CI runs
the merged code.
No tester has seen it in play; stills of some kinds were taken with `runPictures` (`docs/pictures.md`). The playtest
list is `docs/playtest-checklist.md`, "Morph (Part 4: gear)", and a shorter one for children is `docs/superpowers/specs/morph/morph-part-4-kids-playtest.md`.

### Decided in the Part 4 spec

1. **D1.** The three extra stacks live in a player attachment of their own, `extra_gear`, not in the morph state (§13).
2. **D2.** Settle: at the end of every tick, each extra stack the present shape does not take goes to the inventory or
   drops at the feet. This one rule is §8.9 for every way a shape can change.
3. **D3.** A kind has a matching slot when some registered item is equippable in the body slot, names that kind and gives
   armor there. The answer is kept per kind and forgotten when tags or default components reload. A baby has none.
4. **D4.** Horse and nautilus armor never wear out: they have no durability in Minecraft (§8.6).
5. **D5.** With Infinity and no `keepInventory`, the extra stacks are destroyed with the worn armor (§14, Death).
6. **D6.** A wither's two extra helmets are shown in its body and saddle slots, not in the shell marker (§13).
7. **D7.** Display copies keep their enchantments, so Depth Strider, Frost Walker, Soul Speed, Respiration and Thorns on
   the player's armor work while morphed. A thorns hit reaches a rider (`Shells.reachesARider` accepts `minecraft:thorns`).
8. **D8.** The ender dragon, which has no layers, gets its gear from a client Mixin at the end of its model pose.
9. **D9.** A helmet keeps the sun off a zombie or skeleton shell, and matching armor does so for a zombie horse or zombie
   nautilus (§6.11).
10. **D10.** Phantom, dolphin and enderman have no row in the hand-fit table: the measured box is the box a row would
    name (§8.5).

### Closed from earlier steps

- A dispenser dressing a shell (§6.11, §22): refused, and the item is dropped by the dispenser.
- The inventory key on a horse, donkey or llama shell (§20, Other findings; §6.8): it opens the player's screen.
- Thorns and other post-attack effects on the rider's armor (§20, Other findings): Thorns works, through the copy on
  the shell (D7).

### Left for later parts

- **Part 5 (info page):** §4.11, §5, the rank item of §4.4.
- **Piece 2:** flying, swimming and the mobs' own attacks. Until then a dragon shape's wings and jaw stay still. *Since piece 2 part 1 (§25) the wings and the jaw move with the dragon's flight, because the model drives both from `flapTime`, which `DragonFlight.beatWings` advances.*
- **Limits** (the Part 4 spec's §11 has each in full): Mending does not repair a stack in an extra slot and `/clear` does
  not remove one; a carved pumpkin or a mob head is drawn only where Minecraft already draws it; where our layer draws, a
  baby wears the adult armor model fitted to its smaller box; a parrot's head, and so its helmet, is tiny; Thorns from a
  morphed wearer scales with the difficulty and Frost Walker obeys the mob-griefing rule, both because the shell is a
  mob; a mod's own conversion that posts no event would carry the copies into the new mob; a refused dispenser drops the
  item; a dying dragon's gear does not fade with its body; the helmet model's hat cube overshoots its padding;
  a ghast's tentacle tips can clip in the inventory picture at the mouse's extremes,
  and the dragon's picture is tiny; extra gear wears even when another mod cancels `ArmorHurtEvent`. No fit, hand spot,
  picture or frame has been judged by the tester; stills of some kinds exist ("Pictures", below).

### As built, where it differs from Part B, the Part 4 spec or the plan

- **Thirteen Mixins, not nine.** The plan counted nine. The review of Task 5 found that the hand copy made an allay shell
  pick up the player's items off the ground and destroy them, and that a dispenser could feed a sulfur cube shell or put
  a chest on a donkey, mule or llama shell, so `ShellPickupMixin`, `ShellSulfurCubeMixin` and `ShellChestMixin` were
  added (`CLAUDE.md` lists all thirteen). A shell now picks up no item, whatever its kind says. The branch review added
  `ShellAllayEquipmentMixin`: an allay calls two stacks of one item equal and would send no update for a changed copy.
- **Copies.** They also lose `BLOCK_ENTITY_DATA`. `refresh` removes a stale marked copy from the body and saddle slots,
  and every marked stack from a piglin shell's inventory, where a hit moves a copy.
- **Death.** The drops are made with `createItemStackToDrop` and added to the event, and settle's hand-back spawns its
  item itself: NeoForge's toss event ends the drop capture and a canceled toss deletes the stack.
- **The menu.** `ExtraSlot` takes the container, the player and an index; shift-click finds the slots by their class,
  never by number; a wither never has the matching slot, even for modded armor, so the creative tab's overlap of the
  matching slot with the helmet slots never shows.
- **Wear.** A break also sends item particles at the shell's eyes; `ExtraGear` starts with no applied modifiers, so the
  first refresh sweeps all three slots.
- **Drawing.** `ShellGearEvents` holds the state modifier and the layer wiring; one layer, `ShellGearLayer`, draws both
  armor and held items. A reload (F3+T) renews the failure guard, so a failed kind gets a fresh chance. An illager's
  hidden item is drawn only while its arms are crossed. `ArmorModelsTest` ties the fitted cubes to the real armor
  models.
- **The table.** The hand fits are a table by registry path, checked in `runData` by `KindFitsCheck`. The magma cube and
  sulfur cube have no row, because the measured whole box is already right. The shulker's held item hangs on its lid,
  because its head is hidden. The dragon's item hangs under its jaw and moves with it.
- **Pictures.** `./gradlew runPictures` photographs shapes in gear. Its first pictures (2026-12-24) showed the horses' item
  inside the snout and the slime's inside the jelly, the camels' and llamas' in the air with a helmet that reached down the
  neck, the nautiluses' inside the shell and the dragon's inside its half-open jaw. A zombie also caught fire in its first
  tick, before the helmet copy arrived; `Morphing` now dresses a new shell at once. The horses, long-necked mobs and
  nautiluses got rows. Later pictures (2026-12-25) showed the wolf's and the baby horse's helmet over the snout, and the
  slime's item hidden by its own armor; all three were fitted again. `FitGeometryTest` now searches every mob model but
  a few listed ones for such item spots, and for helmets around air. It found the grown goat (its helmet sat on the ears
  and the beard, its item below the beard), the creaking (a helmet as wide as its branches) and the copper golem (a
  helmet as tall as its lightning rod); each got a row.
- **The inventory picture.** The size comes from the model's own measure (`DollFits`, kept for each kind, baby flag, box
  and frame), and the picture's middle is the measured middle (`MorphGrid.dollOffsetY`). Two access transformer lines
  more than the plan: `AbstractContainerScreen.leftPos` and `topPos`, because Mixin cannot shadow an inherited field. The
  picture shows no name tag.
- **Docs.** `CLAUDE.md` names the thirteen Mixins and `KindFitsCheck`; the Part 4 spec was corrected in place.

## 24. Step 5 notes

Build step 5 (§16) was built by `docs/superpowers/plans/2026-12-25-morph-part-5.md` from
`2026-12-25-morph-part-5-design.md` ("the Part 5 spec"; a "D" number is one of its decisions). This section records the
decisions, what is left, and where what was built differs from Part B, the Part 5 spec as first written or the plan.
Part B above is corrected where a numbered paragraph or a Part B sentence said something the code now does differently
(the glossary's Hint, §5.1, §5.2, §5.4 to §5.8, §11, §14, §15, §17 and §18); elsewhere it is left as written, and a row here
wins. The Part 5 spec was corrected in place. The facts and their line numbers are in `docs/api-notes.md` §36. Step 5 is the
last step of piece 1, so this spec's Status is "implemented"; pieces 2 and 3 get specs of their own. No full GameTest run was made
for this note: CI runs the whole suite on the pull request. No tester has seen the page in play; `./gradlew runPictures`
took stills of the page, the hints page and the library (`docs/images/morph`, `docs/pictures.md`). The playtest list is
`docs/playtest-checklist.md`, "Morph (Part 5: info page)". Pitest, 2026-12-26: all 78 mutants of the five new pure classes
were killed (`docs/mutation-testing.md`).

### Decided in the Part 5 spec

1. **D1.** One page, everything at once, so the dark relatives are seen. If abilities need more room in piece 2, they get
   their own page then.
2. **D2.** One hand-set list and no rare list: a rank set by hand does what the rare list did (§5.4).
3. **D3.** The facts are a data map, not config, because NeoForge copies a config list into `config/spellcraft-synced.toml` on
   the first run and that copy then wins over every later version of the mod. A rank changes for oneself with a small datapack
   (§5.8); `rankLimits` is the one config list.
4. **D4.** Families instead of cousin lists, so cousins always match in both directions.
5. **D5.** The rank comes from the kind, the hearts from the entry's mob: two horses can differ in hearts but not in rank.

### Closed from earlier steps

- The config-sync playtest item (§20, "Other findings"): the page reads `morph.rankLimits` on the client; its
  dedicated-server item is in the Part 5 playtest section.
- Right-click in the library (§4.11) and the rank item of §4.4: built.

### Left for later parts

- **Piece 2:** the page's Abilities window says "Coming soon" until mob powers (flying, swimming, attacks) exist. *Since piece 2 part 1 (§25) it shows "Flies" or "Swims", the style button for a flying kind and "More coming soon" for a kind the player has; "Coming soon" stays only for a kind the player does not have.*
- **Piece 3:** the vex and enderman specials and morph trading (`/askmorphtrade`).
- **Limits** (the Part 5 spec §4.6): spawns another mod adds in code while the game runs, spawn lists that change with the
  time of day and spawner blocks are not covered; such a kind needs a spawn note. The lists are worked out once, at the first
  login, and `/reload` does not change them.
- **Not judged by a tester:** the page's look and size, whether the hints are fun and not too easy, whether the black
  shape of a large mob (the ghast's) gives the kind away, and whether the ranks and notes read right.

### As built, where it differs from Part B, the Part 5 spec or the plan

- **The void biome.** The plan's GameTest for "a biome with no spawn settings keeps the dimension's list" first used
  `minecraft:the_void`. It is built with `MobSpawnSettings.NO_SPAWNS`, which defines every category with an empty list, so it
  empties the dimension's own list; a biome with no spawn settings defines no category and keeps it. That one GameTest
  now builds a plain biome for the keeping case and also uses the real void biome for the emptying case (`api-notes.md` §36).
- **Picture mobs have an entity id.** The mobs `MobPictures` builds get the id -1. Without one no mob was drawn: the library
  had shown spawn eggs and empty squares since Part 2, and the first pictures of the page found it (`api-notes.md` §27 says
  how and where the logs of 2026-12-20 and 2026-12-21 show it).
- **A title too long for the page is cut** with "...", like the other texts, and pointing at it shows the whole heading
  (on a hints page that is "???").
- **The language-file test reads the page's label names from its source.** The page builds some keys from an id
  (`gui.spellcraft.morph.info.` plus a label, a rank, a type or a row), which `SpellAssetsTest` cannot take for whole keys. The
  test skips those prefixes and a second test reads the label names out of `MorphInfoScreen`'s source, so a renamed label
  fails it.
- **The packet rule.** `CLAUDE.md` names five packets (`MorphSpawnsPayload` is the new one) and says Part 5 adds no Mixin;
  `MorphNetwork`'s version is "3".
- **Pictures.** `PictureSession` takes scenes of a screen (its library entries and its size); a rank item was seen drawn on
  top of its mob in `library.png`. No fault was found in the pictures; whether they look right is the tester's.
- **Every library picture is sized by the measured model.** The grid had sized a square by the mob's bounding box, which
  cropped a panda, a polar bear, a frog, a hoglin, a turtle, a salmon and a cow (a model reaches beyond its box). Every
  picture (grid, family rows, page, confirm box) now uses `MorphGrid.turnedFit` from `ModelExtents`, and the bounding box is
  only the fallback when measuring fails. The fit allows for a full turn, so a long mob (a dolphin, a turtle) is smaller than
  it would be for the grid's one fixed angle. The one-time probe and the fit are keyed by kind and look (owned or plain).

## 25. Piece 2, part 1 notes

Piece 2, part 1 (movement) was built by `docs/superpowers/plans/2026-12-29-morph-movement.md` from
`2026-12-29-morph-movement-design.md` ("the movement spec"; a "D" number is one of its decisions). The movement spec's
"Amends" line lists what it corrects here: §5's Abilities row, §6.12, §6.19, §9, §14 (Steering and Special kinds), §16 and
§18, all corrected in place above, and §20 rows 17 to 20, marked closed. Its §18 "As built" says where the build differs from
its design.

### Decided in the movement spec

- Flying and swimming kinds have their own movement (`ShellMotion`), with a table of speeds that are first guesses for the
  playtest (movement spec §7).
- The flying style (level or where you look) is a setting of each player's own game, so no packet carries it (D1, D3). X
  switches it (D2) and the Abilities button does the same.
- The dragon never breaks the block below its feet (D4). Swimming has no style (D5). Horse shells have the jump bar (D6). A
  shulker shell refuses Levitation (D7), and its movement waits for the attacks part (D8).

### Closed from step 1 (§20)

Rows 17 to 20: the dragon's own flight, its hits, the floating kick and its blocks. See the rows themselves.

### Left for later parts

- **Piece 2, the rest:** the mobs' own attacks, power clips on the page, the player's own kind staying friendly, and the
  shulker's movement. The Abilities window says "More coming soon".
- **Playtest:** everything in "Morph (Movement: flying, swimming, the jump bar)". No tester has seen the movement in play.
  The speeds, the feel of each kind, the dragon's blocks and the knockback answer of `docs/api-notes.md` §37 are open.

### As built, where it differs from Part B, the movement spec or the plan

- **The steering sweep steers each kind for 12 ticks, not 6.** A nautilus now walks slowly (1 block a second), and the sweep
  of `shell_steering_sweep_every_kind` needs the longer time to see every walker move. `docs/api-notes.md` §29 says so.
- **The turtle test starts 0.1 block higher.** `Entity.isFree` refuses a box that touches a block with any fluid, so a turtle
  at the bank's lip needs the head start.
- **The dragon's break rule is taken apart.** `CommonHooks.canEntityDestroy` is not called whole: the cheap rules and the
  rider's rights are asked before the event, so that a dragon beside protected land does not cost three events a block each
  tick. The branch review added `BreakBlockEvent` for the rider as the last rule, and a 20-tick memory of refused positions
  (movement spec §12.3, §18). A broken shulker box spills its contents, and a look alone reaches up only a quarter block until
  the server sees the dragon rise.
- **A hit's velocity.** `onTickStart` keeps the difference for an absolute velocity packet, as vanilla does for a vehicle its
  rider simulates: the hit's velocity becomes the shell's. The part of the change against the steering takes from the steered
  part first (`MorphMotion.absorb`), so the steering wins it back within a few ticks (`docs/api-notes.md` §37). Whether a hit reaches the rider depends on which ticks first, the attacker or the shell (a
  playtest item).
- **Squid and glow squid steer** (`docs/api-notes.md` §29 gives the old reason, now replaced by `ShellMotion`).
- **`FlyingStyleSourceCheck`** is new: `runData` fails when `SpellcraftClient` does not set the style source, which no unit
  test can see.
- **Queued presses of X** count together in one tick: an odd number switches once, an even number not at all.
- **Known, left alone.** Another mod that cancels `MobEffectEvent.Remove` keeps Levitation on a shulker shell and is asked
  every tick. X does nothing and says nothing in a kind that does not fly. The one Error Prone crash on
  `ShellCamelJumpMixin` during Task 5 went away on a recompile, and its cause is not proven.
- **Pictures.** No fault was found in the pictures of the Abilities window (a bee, a cod and a zombie), the library and the
  dragon's walk (`docs/images/morph`); they cannot show forward flight (`docs/pictures.md`).
