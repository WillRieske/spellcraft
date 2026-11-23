# Spellcraft: the Inventing Table, part 1: inventing items (design)

**Date:** 2026-11-22
**Status:** draft; awaiting review of the written spec
**Target:** Minecraft Java 26.3, NeoForge 26.3.0.23-beta, Java 25, ModDevGradle
**Idea by:** Liam (the idea as first written is in the appendix). Brainstormed 2026-11-22; §16 lists
the decisions nobody stated.
**Builds on:** nothing in the spell framework. It reuses `Fangs` (Evoking I,
[`2026-11-06-evoking-i-design.md`](evoking/2026-11-06-evoking-i-design.md)) for one special ammo
and must not be fooled by Infinity's creative powers
([`2026-09-29-infinity-design.md`](2026-09-29-infinity-design.md), §7.5 here).
**Amends:** `CLAUDE.md`'s packet rule (one client-to-server packet becomes two, §10.2).

## Summary

The **Inventing Table** is a block where a player makes a new kind of item out of two existing
ones. You put in a **shape part**, which decides what the invention looks like, and a **power
part**, which decides what it does. A crossbow as the shape and a netherite sword as the power
part, set to "ranged", makes a crossbow that shoots netherite swords. You then raise its numbers,
set its durability, add enchantments, give it a name, pay, and click it like a crafting result.

An invention can be one of five kinds: **ranged** (it shoots), **melee** (you hit with it),
**thrown** (you throw it like a trident), **tool** (it mines) or **food** (you eat it). Some
items do something of their own as the ammo of a ranged invention: TNT explodes, an echo shard
fires the Warden's sonic boom, a spawn egg spawns its mob, a potion gives its effects, a wither
rose withers, an Evoking scroll raises fangs, and a water bucket places water.

It costs things. Both parts are used up. Raising numbers costs emeralds, and each step costs
double the last. Enchantments cost XP levels and can go past their normal top level. Durability
costs netherite, and 128 ingots make it unlimited. Operators and players in creative mode pay
nothing.

Every invention is written into **the book of inventions**, which belongs to the host and is
shared by every world on that computer. Everyone sees "<player> invented the <name>!", the
inventor's first invention completes the challenge "Making something new", creative players find
every invention in Tools & Utilities, and a craftable item, **The Book of Inventions**, lets
anyone read the pages.

Minecraft cannot add a new kind of item while it runs, so every invention is the same item
underneath, `spellcraft:invention`, and each copy carries its whole description. Nothing restarts
and nothing pauses: the item is in your hand the moment you click.

This is part 1 of seven (§1). The idea also has recipes, command lines, invented blocks, armor,
villager trades and animations; each is a later part with its own spec.

## Glossary

| Term | Meaning |
|---|---|
| **Inventing Table** | The block, `spellcraft:inventing_table`. Right-click it to open the screen. |
| **Invention** | A new kind of thing a player made at the table: a name plus a description. Not the item in your hand; that is a copy. |
| **Description** | Everything that defines an invention: kind, shape part, power part, steps, durability, enchantments. Fixed once invented. |
| **Copy** | One `spellcraft:invention` item stack. It carries the invention's whole description, so it works without the book. |
| **Kind** | What an invention does: ranged, melee, thrown, tool or food. |
| **Shape part** | The item that decides what the invention looks like. |
| **Power part** | The item that decides how the invention acts and where its numbers start. On a ranged invention it is called the **ammo**. |
| **Number** | A value of an invention that can be raised: damage, attack speed, shot speed, mining speed, hunger, saturation. |
| **Step** | One raise of a number. Each step adds the same amount and costs double the step before. |
| **Durability** | How many uses an invention has: hits, shots, throws, blocks mined or bites. **Unlimited** means it never wears out. |
| **Shot** | The entity that flies when a ranged invention fires or a thrown invention is thrown, `spellcraft:invention_shot`. |
| **Special ammo** | An ammo item whose shot does its own thing where it lands in place of plain damage (§6). |
| **Draft** | The invention being set up in an open screen. The server holds it; the screen draws it. |
| **Book of inventions** (the book) | The host's record of every invention, one **page** each, in one file in the game folder (§8). |
| **Volume** | One hundred pages of the book, in the order they were invented. |
| **The Book of Inventions** | The item, `spellcraft:book_of_inventions`, that shows one volume in Minecraft's book screen. |
| **Host** | The Minecraft installation the server runs from: a player's own game for single-player and LAN, the server's folder for a dedicated server. |
| **Owner** | Whoever may remove pages: the host player of a single-player or LAN world, the server console, and the player the config names (§8.6). |
| **Free inventor** | A player who pays no emeralds, XP or netherite: an operator, or a player whose game mode is creative (§7.5). |

## 1. Scope and delivery

### 1.1 The seven parts

Liam's idea is split into parts, each with its own spec, plan and build. This spec is part 1.

| Part | What it adds | Tab it adds to the screen |
|---|---|---|
| **1 (this spec)** | The table, the screen, invented items of five kinds, special ammo, costs, the book | Parts, Numbers, Settings, Enchantments |
| 2 | A crafting recipe for each invention, the recipe book, knowledge books | Recipe |
| 3 | Command lines on an invention (`/attribute`, `/damage`, `/summon`, `/particle`, `/effect`, `/give`, `/w`), paid in diamonds | Commands |
| 4 | Invented blocks: is a block, solid, damage on touch, fire triggers, interactible, max player use | (more rows on Settings) |
| 5 | Armor: the mob that can wear it, drawn on the screen; armor effects | Armor |
| 6 | Villager trades | Trades |
| 7 | Animations | Animations |

Part 2 must decide whether an invention made for free in one world may be crafted in another
(§8.1 shares the book between worlds).

### 1.2 Part 1 is built in four steps

One spec, four plans, each ending in something Will can play.

| Step | What lands | Sections |
|---|---|---|
| 1a | The table, the screen, the draft, costs and payment, the packet, the invention item, melee, tool and food, the book file and its sync, the notice, the challenge, the creative tab | §2, §3, §4, §5.1–§5.4, §5.8, §7, §8.1–§8.4, §9, §10 |
| 1b | The shot entity; thrown and ranged inventions | §5.5–§5.7, §5.8 |
| 1c | Special ammo | §6 |
| 1d | The Book of Inventions item, volumes, the `/inventions` commands | §8.5–§8.7 |

### 1.3 Out of scope

Parts 2 to 7. New pictures: every look is built from item models that already exist. Any
clientbound packet of the mod's own. Any Mixin. Editing an invention after it is made. Sharing the book between
computers.

## 2. The table and its screen

### 2.1 The block

`spellcraft:inventing_table` is a full, solid block with no block entity and no state. An axe
mines it fastest and it drops itself. Its model reuses vanilla textures (the smithing table's
sides and bottom, the crafting table's top) until someone draws one.

It is crafted without a shape from one crafting table, one anvil and one enchanting table.

### 2.2 Opening and closing

Right-clicking the table opens the Inventing Table menu for that player. Each open screen has its
own draft: two players at one table do not share anything. A new screen starts with an empty
draft.

The menu stays valid while the block is still an Inventing Table and the player is within reach,
by the same test a crafting table uses. When the menu closes for any reason, both parts go back to
the player's inventory, or drop at their feet when it is full.

### 2.3 What is on the screen

The layout is tabs (chosen from three sketches). Always in view, on every tab:

- **The cost**, top left: emeralds, XP levels, netherite. A line is red while the player cannot
  pay it. A free inventor sees "Free".
- **The name field.**
- **The result slot**, holding a preview of the invention when it can be made.
- **The reason line**, saying why the result slot is empty (§2.6).
- **The player's inventory**, below, as on every container screen.

The tabs:

| Tab | Holds |
|---|---|
| **Parts** | The five kind buttons; the shape slot; the power slot (labeled "Ammo" for ranged, "Power" otherwise) |
| **Numbers** | One row per number of the chosen kind (§3.3): its current value, a `<` and a `>` button, and the price of the next step |
| **Settings** | The durability field. Part 4 adds its toggles here. |
| **Enchantments** | A search field and one row per enchantment, sorted by name (§4.3) |

Tabs for later parts are not drawn until their part is built.

### 2.4 The draft

The server holds the draft in the menu: the kind (ranged at first), the steps of each number (0 at
first), the durability (the starting durability at first, §3.4), the level of each enchantment (0
at first) and the name (empty at first). The two part slots are ordinary menu slots.

- Changing the kind sets every number's steps back to 0. The name, the durability and the
  enchantments stay.
- Changing a part changes where the numbers and the durability start; the steps stay. A
  durability that was never typed follows the new starting durability.

The server works out the cost, the reason and each number's current value from the draft and
sends them to the screen through vanilla's menu data sync (§10.1). The screen never works any of
them out.

### 2.5 Controls

- **Kind buttons, `<` and `>`, enchantment arrows:** vanilla menu button clicks (§10.1). `<` on a
  number at 0 steps does nothing; `>` at 20 steps does nothing (§7.1). A shift-click on an
  enchantment arrow moves ten levels.
- **Name:** up to 32 characters, sent in the packet (§10.2) as the player types.
- **Durability:** a whole number, or `oo` or `∞` for unlimited; sent in the same packet.
- **Search:** filters the enchantment rows on the client only. It changes nothing in the draft.

### 2.6 When the result appears

The result slot holds a preview copy when every check below passes. Otherwise it is empty and the
reason line shows the first check that fails, in this order:

| # | Check | Reason line |
|---|---|---|
| 1 | The shape slot holds an item | "Put in a shape part." |
| 2 | The power slot holds an item | "Put in a power part." (ranged: "Put in an ammo.") |
| 3 | Neither part is an invention | "An invention cannot be a part." |
| 4 | The power part fits the kind (§3.2) | "A tool invention needs a tool as its power part." / "A food invention needs a food as its power part." |
| 5 | The durability is valid (§3.4) | "Durability must be a number from 1 to %s, or oo." |
| 6 | The name is 1 to 32 characters after trimming, with no control characters and no `§` | "Type a name." / "That name cannot be used." |
| 7 | No page in the book has that name, ignoring case (§8.2) | "That name is taken." |
| 8 | The book has room (§8.2) | "The book of inventions is full." |
| 9 | The player can pay (§7) | "You cannot pay for this yet." |

### 2.7 Taking the invention

The result slot behaves like a crafting result: a click puts the copy on the cursor, and a
shift-click sends it to the hotbar or inventory. A copy that does not fit drops at the player's
feet.

At the moment of taking, the server runs every check in §2.6 again against its own state. If one
fails, nothing is taken and nothing is charged. If they pass, in this order: the payment is taken
(§7.4), one item leaves each part slot, the page is added to the book (§8), the copy is handed
over, the notice is sent and the challenge is granted (§8.4).

The draft stays as it was. The name is now taken, so the result slot empties with "That name is
taken." until the player types another.

## 3. Kinds, parts and numbers

### 3.1 The five kinds

| Kind | Power part is called | What the invention takes from it |
|---|---|---|
| **Ranged** | Ammo | The ammo is what flies out. Its attack damage is the shot's damage, unless it is special ammo (§6) |
| **Melee** | Power | Attack damage and attack speed |
| **Thrown** | Power | Attack damage. The invention itself is thrown |
| **Tool** | Power | What it can mine and how fast; attack damage and attack speed |
| **Food** | Power | Hunger and saturation |

### 3.2 What fits

- **Shape part:** any item that is not an invention.
- **Power part:** any item that is not an invention, and for a **tool** an item with Minecraft's
  tool data (a pickaxe, an axe, a shovel, a hoe, shears), for a **food** an item with
  Minecraft's food data.

Only one item is used from each slot, whatever the stack size.

**A part is recorded as its item type**, plus its potion contents when it has any. Everything else
about that one stack is ignored: its name, its enchantments, its wear, its written pages. A
half-worn netherite sword is as good a part as a new one, and an enchanted one passes on none of
its enchantments. This keeps a description small and makes the same two items always give the
same starting numbers.

### 3.3 Numbers

A number starts at a value read from the power part and rises by steps.

| Number | Kinds | Starts at | Smallest step |
|---|---|---|---|
| **Damage** | melee, thrown, ranged, tool | The damage a player does holding the power part: 1 plus its main-hand attack damage. A netherite sword gives 8, a stick 1. Special ammo: §6.2 | 1 |
| **Attack speed** | melee | 4 plus the power part's main-hand attack speed. A netherite sword gives 1.6, a stick 4 | 0.1 |
| **Shot speed** | ranged, thrown | 2.5, a trident's throw | 0.25 |
| **Mining speed** | tool | ×1: the power part's own mining speeds | ×0.25 |
| **Hunger** | food | The power part's hunger points | 1 |
| **Saturation** | food | The power part's saturation | 0.5 |

**The step rule.** One step adds a quarter of the starting value, or the smallest step if that is
larger. After `s` steps:

`value = start + s × max(start × 0.25, smallest step)`

A netherite sword's damage of 8 goes 10, 12, 14. A stick's damage of 1 goes 2, 3, 4. Hunger is
rounded to the nearest whole point when the copy is made.

A tool's attack speed, and a thrown invention's attack speed when it is swung, are the power
part's and cannot be raised. A ranged or food invention swung at something hits like a bare hand.

### 3.4 Durability

Durability is the number of uses (§5.1). It starts at the power part's own maximum durability, or
**16** when that part has none.

- A typed durability is valid from 1 up to `start + 127 × quarter`, where `quarter` is a quarter
  of the starting durability, rounded up, and at least 1. More than that always costs more than
  unlimited does (§7.3), so the field refuses it.
- `oo` or `∞` makes the invention unlimited.
- A new copy starts with every use left.

## 4. The invention item

### 4.1 One item, one description

Every copy is the item `spellcraft:invention`, stack size 1. The description rides on the stack as
one data component, `spellcraft:invention`, that is saved with the stack and sent to clients with
it. It holds: the kind, the shape part and the power part (each as §3.2 records a part), the
steps of each number, the durability or "unlimited", the enchantments and their levels, the name,
and the inventor's name and UUID.

When a copy is made, the server also writes the vanilla data that makes it behave, all worked out
from the description:

| Vanilla data | Set to |
|---|---|
| Item name | The invention's name |
| Enchantments | The draft's enchantments and levels |
| Maximum damage and damage | The durability, with 0 damage. Unlimited: no maximum damage, and unbreakable |
| Attribute modifiers | Melee, thrown and tool: main-hand attack damage and attack speed from §3.3 |
| Weapon | Melee, thrown and tool: 1 durability per hit |
| Tool | Tool: the power part's mining rules with every speed multiplied by the mining speed number, 1 durability per block |
| Food and consumable | Food: the hunger and saturation numbers, the power part's own eating time, sound and after-effects |

The vanilla data is a convenience for the game, not a second source of truth. Everything the mod
decides about a copy, it reads from the description.

A copy with no description (from a bare `/give @s spellcraft:invention`) is named "Blank
invention", does nothing when used, and is drawn as the missing-model item.

### 4.2 The look

The client draws a copy as its shape part's model with its power part's model on top, at half
size, toward the lower right. This holds in the hand, in a slot, on the ground and in an item
frame. An enchanted copy glints as any enchanted item does.

The tooltip shows, under the name: "Invented by %s", the kind, and "%s with %s" naming the two
parts.

All of this is drawn by a client item model type, `spellcraft:invention`, that reads the two parts
from the description (§10.4). Whether it looks right is Will's to check (§13.4).

### 4.3 Enchantments

The Enchantments tab lists every enchantment in the game's registry, sorted by the name the
player sees, with a search field over it.

- An enchantment whose own top level is 1 (Mending, Multishot, Silk Touch) has an on/off button.
- Every other enchantment has a `<` and a `>`: none, I, II, and on past its normal top level, up
  to 255, the most Minecraft can store.
- Any mix is allowed, including pairs Minecraft normally refuses, such as Sharpness with Smite.
- An enchantment that Minecraft says fits the kind has a small mark. "Fits" means Minecraft would
  allow it on the kind's reference item:

  | Kind | Reference item |
  |---|---|
  | Melee | Netherite sword |
  | Ranged | Bow or crossbow |
  | Thrown | Trident |
  | Tool | The power part in the slot |
  | Food | Shield (Unbreaking and Mending: the enchantments of anything with durability) |

  The mark is advice. Unmarked enchantments can still be chosen, and some will do nothing on that
  kind (§5.8).

A copy cannot be enchanted anywhere else: it has no enchantability and no enchantment lists it as
a supported item, so the enchanting table and the anvil refuse it.

## 5. How an invention acts

### 5.1 Durability and uses

| Kind | One use is | Taken by |
|---|---|---|
| Melee | A hit | Vanilla, through the weapon data |
| Tool | A block mined, or a hit | Vanilla, through the tool and weapon data |
| Food | A bite | The mod (§5.4) |
| Thrown | A throw, or a hit when swung | The mod on a throw; vanilla on a hit |
| Ranged | A release of the string, however many shots Multishot adds | The mod |

When the last use is spent the copy breaks, as any tool does. Unbreaking and Mending work, because
durability is vanilla's own. An unlimited copy is unbreakable and has no durability bar. Players
in creative mode use no durability, as with any item. A copy has no repair material, so an anvil
cannot repair it; Mending is the only way to restore uses.

### 5.2 Melee

The copy carries main-hand attribute modifiers that make a hit do the damage number at the attack
speed number, and weapon data that takes 1 durability per hit. Hitting runs vanilla's attack code.
Minecraft caps attack damage at 2,048.

### 5.3 Tool

The copy carries the power part's tool data with every mining speed multiplied by the mining speed
number, taking 1 durability per block. It carries the damage number and the power part's attack
speed as attribute modifiers, and weapon data that takes 1 durability per hit. Mining and hitting
run vanilla code.

### 5.4 Food

The copy carries food data (the hunger and saturation numbers, and whether the power part can be
eaten on a full stomach) and the power part's consumable data (eating time, sound, particles and
after-effects, such as a golden apple's). Starting to eat is vanilla's.

Finishing a bite is the mod's. Vanilla ends every bite by shrinking the stack
(`Consumable.java:91`), which would eat a whole invention in one bite. So the item's own
`finishUsingItem` gives the food, the sounds and the after-effects as vanilla does, leaves the
stack whole, and takes 1 durability.

### 5.5 The shot

`spellcraft:invention_shot` is one entity type for everything that flies. It is a member of
vanilla's arrow family, so it inherits flight, sticking in blocks, pickup rules and saving. It is
in the entity tag `#minecraft:arrows`, because the Power and Punch enchantments only act when the
thing that hit is in that tag (`Enchantments.java:861`, `:883`).

A shot carries its owner, the copy it came from (for the enchantment hooks), the item it is drawn
as (synced to clients as entity data), its damage, and which of three things it is:

| Shot | Drawn as | On hitting an entity | On hitting a block |
|---|---|---|---|
| **Thrown** | The copy | The damage number | Sticks, and waits to be picked up |
| **Plain** | The ammo | The damage number | Vanishes |
| **Special** | The ammo | Its special effect, no plain damage (§6) | Its special effect, then vanishes |

A hit's damage is the damage number whatever the shot's speed, then changed by the copy's
enchantments through the same hooks vanilla's arrows and tridents call (`modifyDamage`,
`modifyKnockback`, the post-attack effects, `getPiercingCount`, `onHitBlock`). A thrown shot's
damage is trident damage; a plain shot's is arrow damage.

The client draws a shot as its item, turned to point along its flight.

### 5.6 Thrown

Hold right-click for at least 10 ticks and let go, as with a trident. The copy leaves the hand and
flies at the shot speed number.

- A throw takes 1 durability without breaking the copy. A copy on its last use cannot be thrown,
  as a trident cannot (`TridentItem.java:75`).
- The shot sticks where it lands. Only its thrower can pick it up, and it never despawns while
  stuck.
- With Loyalty it flies back to its thrower, by the same rule a trident uses.
- A player in creative mode keeps the copy in hand, and that shot can only be picked up in
  creative mode.

### 5.7 Ranged

Hold right-click for at least 10 ticks and let go. One release takes 1 durability and fires one
shot, or more with Multishot, spread as a crossbow spreads them. The last use fires and then the
copy breaks, as a bow does.

No ammo item is needed or used: durability is the only ammo. The shot flies at the shot speed
number, drawn as the ammo. A plain shot hits for the damage number and vanishes. With Piercing it
passes through that many more entities first.

### 5.8 Which enchantments act

Vanilla runs an enchantment's effect by the slot the item is in, not by what the item is
(`EnchantmentHelper.java:164`), so most enchantments act on a copy as they would on the item they
were made for.

| Enchantment | Acts on |
|---|---|
| Sharpness, Smite, Bane of Arthropods, Impaling | Melee, tool and thrown hits, and every shot's hit |
| Fire Aspect, Knockback, Looting | Hits with the copy in hand |
| Unbreaking, Mending | Every copy with durability |
| Efficiency, Fortune, Silk Touch | Mining with any copy; useful on a tool |
| Power, Punch | Every shot's hit |
| Flame | Every shot |
| Piercing | Plain shots |
| Multishot | Ranged |
| Loyalty | Thrown |
| Curse of Vanishing | Every copy |

These do nothing on a copy, and the spec accepts that:

| Enchantment | Why |
|---|---|
| Riptide | The push is written into the trident's own code (`TridentItem.java:98-116`) |
| Channeling | Its data requires the thing that hit to be a trident |
| Quick Charge | It changes the crossbow's own loading |
| Infinity | No ammo is used, so there is nothing to save |
| Armor, fishing and mace enchantments | A copy is not armor, a rod or a mace |

The first table is what the code reading predicts. Every row gets a GameTest in the step that
builds its kind. A row whose test fails moves to the second table, and this spec is corrected in
the same change.

## 6. Special ammo

### 6.1 The list

A ranged invention whose ammo is one of these fires a special shot.

| Ammo | Config name | What the shot does where it lands |
|---|---|---|
| TNT | `tnt` | An explosion as strong as the damage number, which starts at 4, a block of TNT. It breaks blocks unless the config says no (§9) |
| Echo shard | `echo_shard` | No flying item. The Warden's sonic boom along the shooter's line of sight (§6.3) |
| Any spawn egg | `spawn_egg` | Spawns that egg's mob at the landing spot |
| Any item with potion contents (a potion, a splash or lingering potion, a tipped arrow) | `potion` | Gives the entity it hits that potion's effects at full length. A miss does nothing |
| Wither rose | `wither_rose` | Gives the entity it hits Wither for 10 seconds. A miss does nothing |
| Evoking scroll | `evoking_scroll` | One evoker fang rises at the feet of the entity it hits, or at the spot it lands. The fang belongs to the shooter |
| Water bucket | `water_bucket` | Places a water source at the landing spot, by the bucket's own rule: in the Nether it evaporates |

The landing spot is the entity hit, or for a block the open space on the side that was hit.

### 6.2 Numbers of special ammo

- TNT and the echo shard have a **damage** number: the explosion's strength (starts at 4,
  smallest step 1) and the boom's damage (starts at 10, smallest step 1).
- The other five have no damage number. A fang always does a fang's 6 damage
  (`EvokerFangs.java:108`).
- Every special ammo except the echo shard has the **shot speed** number.

### 6.3 The sonic boom

On release, a line 15 blocks long is drawn from the shooter's eyes along where they look. It
passes through blocks. Every living entity the line touches, other than the shooter, takes the
damage number as sonic boom damage, which ignores armor, and is pushed back as the Warden pushes
(2.5 along the line and 0.5 up, less its knockback resistance). One sonic boom particle is shown
per block of the line and the Warden's boom sound plays. Multishot adds nothing to a boom.

### 6.4 Rules for all of them

- **Durability is the only ammo** here too. A TNT bow uses one TNT when it is invented and none
  after.
- **The ammo alone decides.** The shape is only the look.
- **Ranged only.** TNT as the power part of a melee, thrown, tool or food invention is a plain
  part.
- **A special shot never does plain damage** and Piercing does nothing for it.
- **Fangs follow Evoking's rules** for an owned fang: they spare the shooter and the shooter's
  allies. `Fangs` has no public way to raise one fang (`Fangs.java:218` is private and takes
  Evoking's own types), so it gains one small public method that raises a single owned fang at a
  spot, reusing its existing placement code.
- **Water is placed only where the shooter could place it** (`Level.mayInteract`), so spawn
  protection holds.
- **A switched-off special ammo is plain ammo.** With `tnt` off in the config, TNT as ammo is a
  flying TNT block that hits for 1.
- Each special ammo is one small class behind one interface, found by the ammo's item, so adding
  another is one class and one config name.

## 7. Costs

### 7.1 Emeralds, for numbers

Step `i` of a number costs `stepBasePrice × 2^(i−1)` emeralds: 1, 2, 4, 8 with the default price
of 1. A number raised `s` steps has cost `stepBasePrice × (2^s − 1)` in all. The emerald cost of a
draft is the sum over its numbers.

A number stops at **20 steps** (1,048,575 emeralds for that number alone). No inventory can pay
for that many; the limit only keeps the arithmetic inside a whole number.

The kind and the name cost nothing.

### 7.2 XP levels, for enchantments

Level `n` of an enchantment costs `n × anvil price` XP levels, so having it at level `L` costs
`anvil price × L × (L + 1) / 2`. The anvil price is the one Minecraft's own data gives each
enchantment:

| Anvil price | Enchantments (examples) |
|---|---|
| 1 | Sharpness, Power, Piercing, Efficiency |
| 2 | Unbreaking, Loyalty |
| 4 | Punch, Flame, Multishot, Mending, Fire Aspect, Looting, Fortune |
| 8 | Infinity, Channeling, Silk Touch |

Power VII costs 28 levels, Sharpness X costs 55, Mending costs 4. The XP cost of a draft is the
sum over its enchantments, times `enchantmentPriceMultiplier` (default 1). The player must have at
least that many levels, and that many levels are taken.

### 7.3 Netherite, for durability

With `start` the starting durability and `quarter` a quarter of it, rounded up and at least 1
(§3.4):

- A durability at or below `start` costs nothing.
- A durability above it costs one ingot per `quarter` above `start`, rounded up.
- Unlimited costs `netheritePerUnlimited` ingots (default 128).

A netherite sword as the power part starts at 2,031 uses, so each ingot adds 508.

### 7.4 Paying

Payment is taken from the player's inventory when the invention is taken (§2.7).

- Emeralds and blocks of emerald both count, a block as 9. The same holds for netherite ingots and
  blocks of netherite.
- Loose items are taken first. Blocks are taken only for what the loose items do not cover, and
  the difference comes back as loose items: owing 5 with no loose emeralds takes one block and
  returns 4 emeralds.
- Change that does not fit in the inventory drops at the player's feet.
- "Can pay" in §2.6 means: enough emerald value, enough netherite value and enough XP levels, all
  three.

### 7.5 Who pays nothing

A **free inventor** pays no emeralds, no XP and no netherite, and sees "Free" where the cost would
be. The parts are still used up: they are what the invention is made of.

A player is a free inventor when either is true:

- They are an operator: they hold the game master permission, the level that can use `/give`. In
  a single-player world with cheats on, the host is one.
- Their game mode is creative.

The test reads the real game mode. It must not use `Player.hasInfiniteMaterials()`, because
Strength of Infinity turns that on for survival players (`AbilitySync.java:81`,
`Player.java:1360`). A player with Infinity pays like anyone, though they can take the emeralds
and netherite from their creative inventory.

## 8. The book of inventions

### 8.1 Where it is kept

The book is one file, `spellcraft/book-of-inventions.json`, in the game folder
(`FMLPaths.GAMEDIR`): next to the worlds, not inside one. Every world a host opens reads the same
book, and a dedicated server has its own.

Each page holds the name, the inventor's name and UUID, the time it was invented, and the
description.

- **Reading.** The book is read when a server starts. After that, before any read a player
  causes (opening the table's screen, using The Book of Inventions, a command), the file's
  modified time is checked and the book is read again if it changed, so a second game open on the
  same folder is noticed.
- **Writing.** A change is one page added or one page removed. Under an exclusive lock on a lock
  file beside the book, the store reads the file fresh, applies that one change, writes the result
  to a temporary file and renames it over the book. A crash cannot leave half a book, and two
  games open at once cannot erase each other's pages.
- **A file that cannot be read** is renamed `book-of-inventions.broken-<time>.json`, a warning is
  logged, and the book starts empty.
- **A page that cannot be read** (it names an item from a mod that is gone) is skipped with a
  warning. It stays in the file untouched, so it comes back if the mod does.
- The book is not part of any world. A copied or backed-up world carries its copies but not the
  pages; deleting a world leaves its pages in the book.

Tests never touch the real file: the store is an interface with a file version and an in-memory
version, and the GameTest environment uses the in-memory one.

### 8.2 Names and room

A name is trimmed, then must be 1 to 32 characters with no control characters and no `§`. No two
pages may have names that are equal ignoring case. The book holds at most `maxInventions` pages
(default 1,000).

### 8.3 Reaching each player's game

The server mirrors the book (each page's name, inventor name and description, in order) into a
NeoForge data attachment on every loaded dimension. The attachment is synced and not saved: it is
set when the server starts and a dimension loads, and set again on every change. NeoForge sends it
to a player when they join, respawn or change dimension, and to everyone in a dimension when it
is set (`AttachmentSync.java:151`, `:243`; `PlayerList.java:684`).

The client reads it from its current level. It is the only thing the client knows about the book.

A synced payload may be at most 1 MiB (`ClientboundCustomPayloadPacket.java:16`). A page is about
300 bytes at worst, so `maxInventions` is limited to 2,000, and a test encodes a worst-case book
of that size and checks it fits.

### 8.4 The notice, the challenge, the creative tab

- **The notice.** When an invention is taken, every player on the server gets the system message
  "%s invented the %s!" with the inventor's display name and the invention's name.
- **The challenge.** The mod gains its first advancements, in their own tab:
  - `spellcraft:inventing/root`, "The Inventing Table": earned by having an Inventing Table in
    the inventory. A task.
  - `spellcraft:inventing/making_something_new`, "Making something new": a challenge, with 50 XP,
    whose only criterion is one that code alone can meet. The server awards it each time a player
    takes an invention; the second award changes nothing.
- **The creative tab.** On the client, Tools & Utilities gains one copy per page of the synced
  book, after the scrolls, in the book's order. The tabs rebuild only when game features or
  permissions change (`CreativeModeTabs.java:1824`), so when the synced book changes the client
  clears the tabs' cached state, and the creative screen rebuilds them on its next tick
  (`CreativeModeInventoryScreen.java:135`, `:187`). The cached state is private; one access
  transformer line opens it.

A copy from the creative tab, from `/inventions give` and from the table is built by the same
function from the same description, so the three are identical.

### 8.5 The Book of Inventions

`spellcraft:book_of_inventions` is an item crafted without a shape from one book and one emerald.
It does not stack. It carries a volume number, 1 at first.

- **Its name** is "The Book of Inventions" for volume 1, then "The Book of Inventions Two",
  "Three" and so on to "Ten", then "The Book of Inventions 11" with digits.
- **Using it** opens Minecraft's own book screen on that volume. The server builds the pages from
  the book at that moment, puts them on the held stack as written-book content and opens it
  (`ServerPlayer.java:1518`; the client checks only for that content, not the item,
  `BookViewScreen.java:269`). So the item is never out of date and needs no screen of its own.
- **A volume** is 100 inventions, in the order they were invented. Written-book content has no
  page limit (`WrittenBookContent.java:84`). The book has as many volumes as its pages need, and
  at least one.
- **Volume 1 opens with a front page**: the paragraph in §8.7.
- **An invention's page** shows its name, "Invented by %s", its kind, its two parts, its numbers,
  its durability and its enchantments. A page shows at most five enchantments and then "and %s
  more".
- **A volume with no inventions** (volume 1 of an empty book) says "No inventions yet."
- **Sneaking and using it** turns it to the next volume, back to 1 after the last, and shows the
  new name above the hotbar.

### 8.6 The owner

Only the owner may remove a page, because the book is shared by every world on the host. A command
source is the owner when it is one of:

- the server console;
- the host player of a single-player or LAN world (`MinecraftServer.isSingleplayerOwner`);
- the player whose name the server config gives as `bookOwner` (empty by default).

On a dedicated server with `bookOwner` empty, only the console can remove. Command blocks and
functions are never the owner.

### 8.7 Commands

A name in a command is a quotable string: `Sunblade`, or `"Sword Slinger"` when it has a space.
Tab completion offers the book's names, with quotes where needed.

| Command | Who | What it does |
|---|---|---|
| `/inventions help` | Anyone | Prints the paragraph below |
| `/inventions give <targets> <name>` | Operators | Gives each target one new copy. An unknown name fails with "There is no invention named %s." |
| `/inventions remove <name>` | The owner | A player gets Minecraft's confirmation pop-up: "Remove %s?", with the text "This takes its page out of the book in every world on this host. Copies players already hold keep working. This cannot be undone." and Yes and No. The console is told to add `confirm` |
| `/inventions remove <name> confirm` | The owner | Removes the page at once and tells the operators |

**The pop-up** is a vanilla confirmation dialog built on the spot and shown with
`ServerPlayer.openDialog` (`ServerPlayer.java:1420`); it needs no datapack entry. Its Yes button
sends vanilla's custom click action, which NeoForge hands to the server as
`CustomClickActionEvent`. The handler checks again that the player is the owner and that the page
exists, then removes it. The button does not run the command itself: a button that runs a command
needing permissions makes the client show a second warning screen of its own
(`ClientPacketListener.java:2707`).

Anyone who is not the owner is refused with "Only the owner of this server can remove
inventions.", and does not see `remove` in tab completion.

Removing a page frees its name and takes it out of the creative tab. Copies that exist keep
working.

**The paragraph** (also volume 1's front page):

> The Book of Inventions lists every invention made on this host's worlds. Operators can run
> `/inventions give <player> <name>` to hand that player one copy, for example
> `/inventions give Liam "Sword Slinger"`. The owner of the server can run
> `/inventions remove <name>` to take a page out of the book for good; copies that players already
> hold keep working. Put quotes around a name that has a space, or type its first letters and
> press Tab.

## 9. Server config

A new section, `inventing`, in the existing server config.

| Setting | Default | Range | What it does |
|---|---|---|---|
| `stepBasePrice` | 1 | 1–64 | Emeralds for the first step of a number (§7.1) |
| `enchantmentPriceMultiplier` | 1 | 0–100 | Multiplies the XP cost (§7.2) |
| `netheritePerUnlimited` | 128 | 1–2304 | Ingots for unlimited durability (§7.3) |
| `maxInventions` | 1000 | 1–2000 | Pages the book may hold (§8.2) |
| `explosionsBreakBlocks` | true | | Whether TNT ammo breaks blocks (§6.1) |
| `specialAmmo` | all seven names | | The special ammo that is switched on (§6.1) |
| `bookOwner` | (empty) | | A player who may remove pages (§8.6) |

The server config belongs to a world while the book belongs to the host, so two worlds on one
host can have different limits and prices. The limit a world applies is its own.

## 10. How it is built

### 10.1 The server owns the draft

`InventingMenu` on the server holds the draft (§2.4). The client's copy of the menu holds only
what vanilla syncs to it.

**Clicks** are vanilla menu button clicks. The button id is a whole number on the wire
(`ServerboundContainerButtonClickPacket.java:9`), so it carries an action in its high half and an
argument in its low half: set kind (the kind), step up, step down (the number), enchantment up,
down, up ten, down ten (the enchantment's registry id). The server ignores an id it cannot decode
and an action the draft does not allow.

**What the screen shows** comes from the menu's data values, which NeoForge sends as whole numbers
(`AdvancedContainerSetDataPayload.java:25`): the three costs, whether the player is a free
inventor, the reason and its argument, the kind, each number's steps, its current value (in
thousandths) and the price of its next step, the starting durability, the draft's durability, and
one level per enchantment in the registry. The result slot's preview is an ordinary slot.

### 10.2 The packet

One new client-to-server packet, `InventingText`, carries the two typed fields: the name (at most
32 characters) and the durability text (at most 10). The codec's own length limits refuse anything
longer. The server ignores the packet unless the sender has an Inventing Table menu open that is
still valid, and then validates both fields as §2.6 says; the durability text is parsed on the
server.

Why vanilla cannot carry it: the only vanilla packet for typed text in a container is the anvil's
rename, which the server accepts only with an anvil open
(`ServerGamePacketListenerImpl.java:803`), and a menu button carries one number.

It is registered beside `EvokingRequest` as a play-to-server payload, handled on the main thread,
and the registrar's version goes from `"2"` to `"3"`.

The mod adds no packet to clients. Copies travel as item data, shots as entity data, the draft as
menu data, the book as a NeoForge attachment, the pop-up as a vanilla dialog. `CLAUDE.md`'s packet
rule changes to name two client-to-server packets, `EvokingRequest` and `InventingText`.

### 10.3 Packages

| Package | Holds |
|---|---|
| `inventing.rules` (pure core) | `Kind`; `InventionNumber` and the step rule; `Prices` (emeralds, XP, netherite); `Payment` (what to take and what change to give); `NameRule`; `DurabilityRule` (parsing, range, ingots); `ResultCheck` (the ordered reasons of §2.6 from plain inputs); `ButtonIds` (encode and decode); `Volumes` (which pages are in which volume, and volume names) |
| `inventing` | `InventingTableBlock`; `InventingMenu` and its draft; `Description` and its codecs; `InventionItem`; `InventionStacks` (a description to a copy); `PartReader` (a part's starting numbers); `InventionShot`; `SpecialAmmo` and its seven classes; `Book`, `BookStore` (file and in-memory), `BookSync`; `BookOfInventionsItem`, `BookPages`; `InventionsCommand`; `InventingText`, `InventingNetwork`; `ModInventing` (registrations) |
| `client.inventing` | `InventingScreen` and its tabs; `InventionItemModel`; `InventionShotRenderer`; the creative tab listener and refresh; client registrations |

`inventing.rules` has no Minecraft or NeoForge imports. `ArchitectureTest` gains a third purity
test of the same shape as the two it has, `inventingRulesCoreIsPure`.

### 10.4 Client

- **The screen** is bound to the menu type with `RegisterMenuScreensEvent`. It draws what the
  menu's data says and sends clicks and the two typed fields. It decides nothing.
- **The look** is an item model type registered with `RegisterItemModelsEvent`. Its `update` is
  handed a model resolver (`ItemModel.java:22`) and asks it to add the shape part's layers and
  then the power part's, as vanilla's bundle model adds the layers of the item inside it
  (`BundleSelectedItemSpecialRenderer.java:21`). The copy's item model file names that type.
- **The shot** has its own renderer, which draws the shot's item turned along its flight.

### 10.5 Registrations and data

A block and its item; the invention item; the Book of Inventions item; a menu type; two data
components (`spellcraft:invention`, `spellcraft:volume`), the mod's first; an entity type; an
attachment type; the `/inventions` command; one config section.

Data and assets: three recipes (the table, the Book); the table's loot table and its mineable
tag; `spellcraft:invention_shot` added to `#minecraft:arrows`; two advancements; block state,
block and item models that reuse vanilla textures; an icon for The Book of Inventions; lang
entries for every line the player sees.

One access transformer line: `public net.minecraft.world.item.CreativeModeTabs CACHED_PARAMETERS`.

No Mixin.

### 10.6 What each step touches

- **1a:** all of `inventing.rules` but `Volumes`; the block, the menu, `Description`,
  `InventionItem` (melee, tool, food), `InventionStacks`, `PartReader`, `Book`, `BookStore`,
  `BookSync`, the packet, the config section, the advancements; the screen, the item model type,
  the creative tab; `ArchitectureTest`; `CLAUDE.md`, `README.md`, `docs/api-notes.md`.
- **1b:** `InventionShot`, thrown and ranged in `InventionItem`, the entity tag; the shot
  renderer.
- **1c:** `SpecialAmmo` and its classes, the `specialAmmo` and `explosionsBreakBlocks` settings,
  the new method on `Fangs`.
- **1d:** `Volumes`, `BookOfInventionsItem`, `BookPages`, `InventionsCommand`, the `bookOwner`
  setting, the Book's recipe and icon.

## 11. Errors and edge cases

- **A client that lies.** Every check in §2.6 runs on the server at the moment of taking, against
  the server's own draft, slots, book and inventory. A button id or packet the server cannot make
  sense of is ignored.
- **The player walks away, the table is broken, the player logs out or dies.** The menu closes
  and the parts return (§2.2). Nothing was charged, because charging happens only on taking.
- **Two players take the same name in the same tick.** The server handles them one after the
  other; the second fails check 7 and is charged nothing.
- **The book cannot be written** (disk full, no permission). The invention is not made, nothing
  is charged, the reason line shows "The book of inventions could not be saved.", and the error is
  logged.
- **A full inventory** drops the copy, or the change, at the player's feet.
- **A copy with a description this version cannot read** behaves as a blank invention (§4.1) and
  logs once.
- **A grindstone** strips a copy's enchantments, as it does for any item. The copy then differs
  from its page; nothing depends on them matching.
- **The shooter is gone when a shot lands.** A plain or thrown shot still hits. A special shot
  that needs its owner (fangs, water) does nothing.
- **A thrown copy in the void or in lava** is lost, as a trident is, unless Loyalty brings it
  back.
- **A removed page.** Copies keep working. The name is free, so a different invention may take
  it; old copies keep their own description.

## 12. Facts checked against the game code

Checked on 2026-11-22 against the decompiled 26.3 sources. The plans add these to
`docs/api-notes.md`.

| Fact | Where |
|---|---|
| A block opens a menu from `useWithoutItem` through `ServerPlayer.openMenu` | `BlockBehaviour.java:185`, `ServerPlayer.java:1429`, `CraftingTableBlock.java:25` |
| A screen is bound to a menu type with `RegisterMenuScreensEvent.register` | `RegisterMenuScreensEvent.java:27` |
| A menu button id is a whole number on the wire | `ServerboundContainerButtonClickPacket.java:9` |
| Menu data values are whole numbers with NeoForge on both sides (vanilla alone sends 16 bits) | `AdvancedContainerSetDataPayload.java:25`, `ServerPlayer.java:324` |
| The rename packet works only with an anvil open | `ServerGamePacketListenerImpl.java:803` |
| A mod registers data components with `DeferredRegister.createDataComponents` | `DeferredRegister.java:172`, `:788` |
| Enchantment levels are stored from 1 to 255 | `ItemEnchantments.java:32` |
| Enchantment effects run by slot, not by supported item | `EnchantmentHelper.java:164` |
| Power and Punch need the direct attacker in `#minecraft:arrows` | `Enchantments.java:861`, `:883` |
| Riptide's push is hard-coded in the trident | `TridentItem.java:98-116` |
| Anvil prices: 1 (sharpness, power, piercing, efficiency), 2 (unbreaking, loyalty), 4 (punch, flame, multishot, mending, riptide, fire_aspect, looting, fortune), 8 (infinity, channeling, silk_touch) | `data/minecraft/enchantment/*.json` |
| Eating always shrinks the stack and never reads durability | `Consumable.java:91`, `ItemStack.java:1205` |
| A trident needs 10 ticks, refuses its last use, flies at 2.5 and is owner-only to pick up | `TridentItem.java:66-91`, `ThrownTrident.java:186` |
| Projectile enchantment hooks and their call sites | `EnchantmentHelper.java:194-430`, `AbstractArrow.java:103-546`, `ThrownTrident.java:126-207` |
| An item model's `update` gets a resolver and may add another stack's layers | `ItemModel.java:22`, `ItemModelResolver.java:51`, `BundleSelectedItemSpecialRenderer.java:21` |
| Any stack with written-book content opens the vanilla book screen; that content has no page limit | `ServerPlayer.java:1518`, `BookViewScreen.java:269`, `WrittenBookContent.java:84` |
| A confirmation dialog can be built at run time and shown; a custom action reaches `CustomClickActionEvent` | `ConfirmationDialog.java:9`, `Dialog.java:23`, `ServerPlayer.java:1420`, `CustomClickActionEvent.java:28` |
| A dialog button that runs a permission-gated command triggers the client's own warning | `ClientPacketListener.java:2707` |
| Operator test: `permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)`; command gate: `Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)` | `Permissions.java:6`, `Commands.java:558` |
| The console's command source is the server itself; the single-player host is found by name | `MinecraftServer.java:1713`, `:1848`, `IntegratedServer.java:446` |
| Level attachments are per dimension; `setData` syncs to that dimension; the first sync is on join, respawn and dimension change | `AttachmentSync.java:151`, `:243`, `AttachmentHolder.java:97`, `PlayerList.java:684` |
| A clientbound custom payload may be 1 MiB | `ClientboundCustomPayloadPacket.java:16` |
| Creative tabs rebuild only on a change of features, permissions or registries, checked every tick of the creative screen | `CreativeModeTabs.java:67`, `:1824`, `CreativeModeInventoryScreen.java:135`, `:187` |
| Explosion, sonic boom, spawn egg, potion and bucket entry points | `Level.java:556`, `SonicBoom.java:44-82`, `SpawnEggItem.java:144`, `EntityType.java:152`, `PotionContents.java:163`, `BucketItem.java:116` |
| A fang does 6 damage; `Fangs` has no public single-fang method | `EvokerFangs.java:108`, the mod's `Fangs.java:218` |
| The game folder | `FMLPaths.java:20`, `:85` |
| Awarding an advancement from code; the challenge frame | `PlayerAdvancements.java:165`, `AdvancementType.java:17` |
| Infinity turns on `instabuild`, which is all `hasInfiniteMaterials` reads | the mod's `AbilitySync.java:81`, `Player.java:1360` |

Not yet proven by running the game, and each has a test or a playtest item below: that the
creative screen rebuilds while it is open; that two stacks' layers draw well together at half
size; that the dialog's Yes reaches the server handler; that every enchantment in §5.8's first
table acts.

## 13. Tests

### 13.1 Unit tests and jqwik properties (`inventing.rules`)

- **Step rule:** values for each number at 0, 1 and 20 steps; the smallest step wins when a
  quarter is smaller. Property: the value never falls as steps rise.
- **Prices:** emeralds for 0, 1, 4 and 20 steps; XP for a one-level enchantment and for level 255;
  netherite at, just above and far above the start, and unlimited. Properties: each price never
  falls as its input rises; no price overflows.
- **Payment:** loose only, blocks only, both, exact, short by one. Property: for any owed amount
  that can be paid, value taken minus change equals the amount owed, and no block is taken when
  the loose items cover it.
- **Names:** empty, blank, 32 and 33 characters, a control character, `§`, equal ignoring case.
- **Durability:** digits, `oo`, `∞`, 0, a negative, letters, the largest valid value and one more.
- **Result check:** each reason alone, and the order when two apply.
- **Button ids:** property: decode undoes encode; an unknown action decodes to nothing.
- **Volumes:** 0, 1, 100, 101 and 1,000 pages; the volume names to Ten and past it.

Mutation testing covers the package (`./gradlew pitest`), and `docs/mutation-testing.md` records
the result.

### 13.2 GameTests

Every test uses the in-memory book.

- **The table (1a):** the menu opens from the block and closes when the block is gone; parts
  return on close; each reason of §2.6 empties the result; taking charges emeralds, XP and
  netherite and returns change; a free inventor (an operator, and a creative player) is charged
  nothing but loses the parts; a survival player with Infinity is charged; a draft changed between
  preview and taking is rechecked; a decoded-wrong button id and an out-of-menu packet change
  nothing; the page is added, the notice is sent and the advancement is awarded.
- **Melee, tool, food (1a):** a melee copy does its damage number; a tool copy mines what its
  power part mines and drops what it should; a food copy feeds its numbers, stays in the hand and
  loses one use per bite; the last use breaks each; an unlimited copy loses none; Sharpness,
  Unbreaking and Efficiency act.
- **The book (1a):** add, remove, the name rule, the limit; the file store's round trip, its
  broken-file and unreadable-page handling, and two stores on one file each keeping the other's
  page (plain JUnit against a temporary folder); the mirror is on every dimension and matches; a
  worst-case 2,000-page mirror encodes under 1 MiB.
- **Thrown and ranged (1b):** a throw needs 10 ticks; the shot hits for the damage number and
  sticks; only the thrower picks it up; it does not despawn; a copy on its last use is not thrown;
  Loyalty returns it; a release fires one plain shot that hits for the damage number and
  vanishes, at any shot speed; Multishot, Piercing, Power, Punch and Flame act.
- **Special ammo (1c):** one test per ammo for its effect on an entity and on a block; TNT with
  block breaking on and off; the boom through a wall, sparing the shooter; a fang sparing the
  shooter's ally; water evaporating in the Nether and refused under spawn protection; a
  switched-off ammo flying as plain ammo.
- **The Book and commands (1d):** using the Book puts the right pages on the stack for volumes 1
  and 2; sneaking turns the volume and wraps; `give` hands out a copy equal to the table's;
  `remove` is refused for an operator who is not the owner, asks the console for `confirm`, and
  with `confirm` removes the page and frees the name; the custom click handler refuses a player
  who is not the owner.

### 13.3 Architecture, client loading

`ArchitectureTest`'s new purity test (§10.3). `./gradlew runData` loads the client classes; as
`CLAUDE.md` says, it constructs no renderer, model or screen, so it proves nothing about how they
look.

### 13.4 Playtest checklist additions (Will)

New section "Inventing Table (part 1)" in `docs/playtest-checklist.md`:

- The table's look, and its screen at GUI scales 1 to 4 and in a small window: every tab fits and
  reads.
- The cost turns red, the reason line reads well, and the search narrows the enchantment list.
- A copy looks like its shape part with its power part on it, in the hand, in a slot, on the
  ground and in an item frame; the tooltip reads well.
- Eating, throwing and firing animations look right; a shot points along its flight.
- Each special ammo looks and sounds right.
- A new invention appears in Tools & Utilities with the creative screen open and with it closed,
  and a removed one disappears.
- The Book of Inventions' pages read well; the volume name changes; the pop-up reads well and its
  Yes removes the page.
- The challenge toast shows on the first invention.

## 14. Docs to update

`README.md` (the Inventing Table, in plain words); `CLAUDE.md` (the packet rule, the pure core
list); `docs/api-notes.md` (§12); `docs/playtest-checklist.md` (§13.4);
`docs/mutation-testing.md`. A kids' guide like Evoking's can follow once part 1 is playable.

## 15. Not built in part 1

Recipes, the recipe book and knowledge books; command lines and their diamond price; invented
blocks; armor; villager trades; animations. Drawing new pictures. Editing an invention. A "needs
ammo" setting (asked about, then dropped: durability is the only ammo). Special parts for melee,
thrown, tool and food inventions. Sharing the book between computers. A setting to give each
world its own book.

## 16. Decisions nobody stated

Liam and Will chose the things in appendix B. These were filled in while writing; any of them can
be changed in review.

| Decision | Choice | Why, and the alternative |
|---|---|---|
| The table's recipe | Crafting table + anvil + enchanting table, shapeless | Proposed and accepted without discussion. It does a little of what each does. |
| The table's look | Vanilla textures | No art exists yet. A drawn texture can replace it at any time. |
| A part is recorded as its item type | Plus potion contents only | A whole stack could carry a 32,000-character book; the type keeps pages small and numbers predictable. The alternative, keeping the stack's enchantments, would let a part smuggle free enchantments in. |
| An invention cannot be a part | Refused | Otherwise a description could hold a description without end. |
| Ranged durability starts from the ammo | The ammo's durability, or 16 | "The second part's durability" was approved for every kind. The alternative is the shape's (a crossbow's 465). |
| An arrow as ammo | Hits for 1, an arrow's damage in the hand | One rule for every ammo. The alternative is a table of overrides. |
| Smallest steps | 1, 0.1, 0.25, ×0.25, 1, 0.5 | So a step is never worth nothing on a weak part. |
| The step limit | 20 | Arithmetic safety only; nobody can pay for it. |
| Attack speed on a tool or thrown copy | The power part's, not raisable | Their numbers are mining speed and shot speed. |
| A tool takes 1 durability per hit | Not vanilla's 2 | "One use" is one of anything. |
| A stuck thrown copy never despawns | Kept forever | A copy is unique and costly; a trident's five minutes would lose it. |
| Loyalty returns a thrown copy | Built | It is the enchantment marked for thrown. |
| Enchantment marks | By a reference item per kind | Uses Minecraft's own lists, so modded enchantments are marked too. |
| A shift-click moves ten levels | Added | Level 255 would otherwise be 255 clicks. |
| Wither rose | Wither I for 10 seconds | Minecraft has no wither potion. Touching the flower gives 2 seconds; 10 makes a shot worth firing. |
| Potions | Every item with potion contents, on a direct hit only | "Gives the bottle's effects to whatever it hits" was approved; a splash radius was not asked for. |
| The boom hits everything on its line but the shooter | Allies included | It is the Warden's attack, and it cannot tell friends apart. |
| Fangs have no damage number | Always 6 | Vanilla fixes a fang's damage. |
| Water needs `mayInteract` | Added | Spawn protection should hold. |
| A switched-off special ammo | Plain ammo | Simpler than refusing the invention, and existing copies keep working. |
| Blocks count as 9, with change | Added | The doubling price outgrows loose emeralds after ten steps. |
| An operator in survival is free | Liam's rule | Stated; listed here because it differs from vanilla, where only creative mode is free. |
| The challenge has a parent | A root advancement for owning the table | An advancement tab needs a root, and the mod has none. |
| The challenge gives 50 XP | Added | Vanilla challenges give XP. |
| Unbuilt tabs | Not drawn | The sketch showed them faded; a tab that does nothing is clutter. |
| Names in commands are quoted | `"Sword Slinger"` | A name can hold spaces, and `confirm` must be told apart from the name. |
| The pop-up's Yes is a custom action | Not a command | Avoids the client's second warning screen. |
| The dedicated server's owner | The console, plus `bookOwner` | Every operator is owner-level by default there (`DedicatedServerProperties.java:91`), so the level cannot pick one person. |
| The file is locked and reread on change | Added | Two games on one folder would otherwise erase each other's pages. |
| The time on a page | Real time | Game time differs between the worlds that share the book. |
| The book's limit | 1,000, at most 2,000 | Bounded by the 1 MiB sync. |
| A page shows five enchantments | Then "and %s more" | A book page holds 14 lines. |

## Appendix A: the idea as Liam wrote it

> **New block: Inventing Table**
>
> Right-click the Inventing Table to see a screen with toggles and fill-ins. There will be
> `damage on touch` [default. X], `is a block` [default.X], `fire triggers` [has to be a block,
> default.X], `soild` [default.Y], and `interactible` [has to be a block, default.X]. For the
> setting- -not yes-or-no, there's `max player use: _` [has to be a block, you can leave oo there
> to let unlimited use at a time], `durability: _` [has to be an item, leave oo for unlimited
> durability], `animatians`, `types of villagers that can trade it for something`, `NAME`,
> `mob that can equip the thing` [has to be armor, the mob will be drawn on the create-the-item
> screen, this is not needed, if you chose nothing, it will be for a player], `armor effects:`.
>
> You can also add lines of commads such as /attribute, /damage, /summon (the mobs will attack the
> victim), /particle, /effect, /give, /damage, and /w.
>
> You can also attach enchantments to the item in a section showing a search bar, and under that,
> there's many bars of enchantments sorted alphabetically. On the left and right, there are arrows
> allowing you to increase the strength of the enchantments, starting at -I, though this is not
> true for enchantments like mending and multishot.
>
> It costs things to make the thing. You need to make a crafting recipe (you can use more then
> crafting to make the recipe to!) for the item with items, pay xp for the enchantments, pay
> diamonds for the commands (unless your an operater!), pay emeralds for the settings of the item,
> and pay netherite ingots for the amounts of the player usage and durability (128 ingots for the
> oo!) Show the cost in the top left area of the screen.

## Appendix B: what was chosen in the brainstorm

| Question | Choice |
|---|---|
| One spec or several | Seven parts; this is part 1 |
| How a new item exists | One invention item whose copies carry their data; no restart, no pause, no LAN mode |
| Where recipes go | Part 2 |
| Where an invention starts | From two parts: one for the look, one for the act ("look different and act different") |
| The look | The two parts drawn together |
| Kinds in part 1 | Ranged, melee, thrown, tool, food |
| Where numbers come from | The parts set the start; paying raises them |
| How far a number can rise | No limit; the price doubles each step |
| Enchantment levels | None upward, past the normal top to 255; one-level enchantments are on or off |
| Ammo | Durability is the only ammo |
| Screen layout | Tabs |
| How a copy is stored | Each copy carries its whole description |
| Special ammo | TNT, echo shard, spawn eggs, potions (wither, healing, regeneration first), Evoking scroll, water bucket |
| Who pays nothing | Operators, and players in creative mode |
| The book | A real item, The Book of Inventions, with further volumes; shared by all of a host's worlds; `/inventions give`; a help paragraph |
| Removing a page | Only the server's owner, after an "Are you sure?" pop-up |
