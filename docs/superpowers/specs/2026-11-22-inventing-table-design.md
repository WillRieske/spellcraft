# Spellcraft: the Inventing Table, part 1: inventing items (design)

**Date:** 2026-11-22
**Status:** plan written (`2026-12-14-inventing-table-1a.md`); phase 2 plan not yet written
**Target:** Minecraft Java 26.3, NeoForge 26.3.0.23-beta, Java 25, ModDevGradle
**Idea by:** Liam (the idea as first written is in the appendix). Brainstormed 2026-11-22; §16 lists
the decisions nobody stated.
**Builds on:** nothing in the spell framework. It reuses `Fangs` (Evoking I,
[`2026-11-06-evoking-i-design.md`](evoking/2026-11-06-evoking-i-design.md)) for one special ammo
and must not be fooled by Infinity's creative powers
([`2026-09-29-infinity-design.md`](2026-09-29-infinity-design.md), §7.5 here).
**Amends:** `CLAUDE.md` in four places (the packet rule, the rule that the client reads
vanilla-synced state, the pure-core list, the Networking line under Reference docs; §10.2);
`Fangs`, which gains one public method (§6.4); `ArchitectureTest` and `build.gradle`'s pitest
lists, which gain a third pure package (§10.3); the javadoc on `EvokingNetwork` and
`EvokingRequest` that calls theirs the mod's one packet (§10.2); the Evoking functional spec,
which gains a paragraph when step 1d lets a shot raise a fang (§6.4).
**Reviewed:** 2026-11-22 by a fresh reviewer against the 26.3 sources and `HEAD`, and 2026-11-23
by a deeper panel; the findings of both are applied here. The two probes of §12 were run on
2026-11-23 and passed.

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
| **Ceiling** | The value at which a number stops rising, set by what Minecraft itself allows (§3.3). |
| **Durability** | How many uses an invention has: hits, shots, throws, blocks mined or bites. **Unlimited** means it never wears out. |
| **Shot** | The entity that flies when a ranged invention fires or a thrown invention is thrown, `spellcraft:invention_shot`. |
| **Special ammo** | An ammo item whose shot does its own thing where it lands in place of plain damage (§6). |
| **Draft** | The invention being set up in an open screen. The server holds it; the screen draws it. |
| **Book of inventions** (the book) | The host's record of every invention, one **page** each, in one file in the game folder (§8). |
| **Cover** | The plain-text part of a page: its id, the invention's name and the inventor. It can always be read, even when the rest of the page names something this world lacks. |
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

### 1.2 Part 1 is built in six steps

One spec, six plans, each small enough to build and review in one go and each ending in
something Will can play. §10.6 lists what each step touches.

| Step | What lands | Sections |
|---|---|---|
| 1a | The first playable table. The block; the screen with its Parts, Numbers and Settings tabs; the draft; emerald and netherite costs and payment; the packet; the invention item, its look and what refuses it; melee, tool and food; the book file; the notice; removing a page from the console or as the host | §2, §3, §4, §5.1–§5.4, §7.1, §7.3–§7.5, §8.1, §8.2, §8.4 (the notice), §8.6 and §8.7 in part, §9, §10 |
| 1b | Enchantments: their tab, XP prices, levels to 255, and the rows of §5.8 that melee, tool and food can show. The book reaching each player's game, the creative tab, the challenge | §4.3, §5.8, §7.2, §8.3, §8.4 |
| 1c | The shot entity; thrown and ranged inventions | §5.5–§5.7, §5.8 |
| 1d | Special ammo | §6 |
| 1e | The Book of Inventions item and its volumes; `/inventions help` and `give` | §8.5, §8.7 |
| 1f | The owner in full: `bookOwner`, the pop-up, `remove-by` | §8.6, §8.7 |

**What a step leaves switched off.** Pages are permanent and shared by every world on the host,
so no step may let a player invent something whose meaning a later step changes.

- After 1a the screen offers three kinds, melee, tool and food, and no Enchantments tab. An
  invention made then has no enchantments, and that is a whole invention: 1b changes nothing
  about it. Ranged and thrown appear with 1c.
- After 1c the special ammo items of §6.1 are refused as ammo, with the reason "That ammo is not
  ready yet." Step 1d removes the refusal. Otherwise a TNT bow invented after 1c would turn from
  a bow that hits for 1 into one that explodes when 1d lands.
- A page can be removed from the first step on. Since pages are permanent, the first build that
  can make one must be able to take one out: 1a has `/inventions remove <name> confirm` for the
  console and for the host of a single-player or LAN world. 1f adds everything else in §8.6 and
  §8.7.
- Each step adds only its own settings to the config (§9).

### 1.3 Out of scope

Parts 2 to 7, and everything else in §15.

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
the player's inventory, or drop at their feet when it is full. When it closes because the player
logged out or died, they always drop at the player's feet, as a crafting table's do
(`AbstractContainerMenu.java:618`). The preview in the result slot is never given back: it is not
an item anyone owns (§2.7), and it goes when the menu does.

### 2.3 What is on the screen

The layout is tabs (chosen from three sketches). Always in view, on every tab:

- **The cost**, top left: emeralds, XP levels, netherite. A line is red while the player cannot
  pay it. A free inventor sees "Free".
- **The name field.**
- **The result slot**, holding a preview of the invention when it can be made. It only shows;
  clicking it asks the server to invent (§2.7).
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

The server holds the draft in the menu: the kind (melee at first), the steps of each number (0 at
first), the durability (the starting durability at first, §3.4), the level of each enchantment (0
at first) and the name (empty at first). The two part slots are ordinary menu slots.

- Changing the kind sets every number's steps back to 0. The name, the durability and the
  enchantments stay.
- Changing a part changes where the numbers and the durability start; the steps stay. A
  durability that was never typed follows the new starting durability.

The server works out the cost, the reason and each number's current value from the draft and
sends them to the screen through vanilla's menu data sync (§10.1). The screen never works any of
them out. The server works them out again on every server tick while the screen is open, so a
change to the player's inventory or XP, or a name another player just took, shows at once.

### 2.5 Controls

- **Kind buttons, `<` and `>`, enchantment arrows:** vanilla menu button clicks (§10.1). `<` on a
  number at 0 steps does nothing; `>` on a number at its ceiling does nothing (§3.3). A
  shift-click on an enchantment arrow moves ten levels.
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
| 6 | The name is allowed (§8.2) | "Type a name." / "That name cannot be used." |
| 7 | No page in the book has that name (§8.2), unless it is this player's own page for this same invention (below) | "That name is taken." |
| 8 | The book has room (§8.2) | "The book of inventions is full." |
| 9 | The player has room of their own (§8.2) | "You have made all the inventions you may." |
| 10 | The player can pay (§7) | "You cannot pay for this yet." |

**Making your own invention again.** A page whose name matches is no obstacle when the player
invented it (the same UUID) and the draft is the same invention: the same kind, parts, steps,
durability and enchantments. Checks 8 and 9 are then skipped, because no page will be added, and
the reason line reads "You invented this. Taking it makes another copy." The player pays the
whole cost again and both parts are used again.

This exists because the book is saved the moment an invention is taken, while the world is saved
later. A crash or a restored backup in between brings the player back holding the parts and the
emeralds and no copy, with the page still in the book and its name taken by their own lost
invention. Now they set the same draft and take it again.

### 2.7 Taking the invention

To the player the result slot feels like a crafting result: a click puts the copy on the cursor,
and a shift-click sends it to the hotbar or inventory.

Underneath, the slot only shows. Nothing can be taken from it by any of vanilla's ways: it cannot
be picked up, moved by a shift-click, gathered by a double click, or cloned by a middle click.
The last one matters: vanilla lets a player with creative powers clone whatever a slot shows
without taking it (`AbstractContainerMenu.java:511`, `Slot.java:156`), which would hand out
copies that have no page, used no parts and took no name. And a vanilla slot can only refuse a
take before the item moves (`Slot.java:128`); its `onTake` runs after, too late to refuse.

The slot does this with three overrides, and all three are needed: it answers no to `mayPickup`,
no to `mayPlace`, and returns an empty stack from `safeClone`. Every take in vanilla's click code
asks `mayPickup` first, except the middle-click clone, which asks only `safeClone`
(`AbstractContainerMenu.java:511`). The menu's shift-click code moves nothing out of the slot,
and closing the menu does not hand the preview back (§2.2). A probe run on 2026-11-23 clicked
such a slot in twenty ways, in survival and in creative, and nothing left it (§12).

So a click on the slot sends a menu button (§10.1), and the server does the rest. It runs every
check in §2.6 again against its own state. If one fails, nothing changes. If they pass, in this
order:

1. The page is added to the book and saved (§8.1). The store checks the name and the room once
   more as it saves, against the file as it is at that instant, so another game on the same
   folder cannot have taken the name in between. If the store refuses, or the save fails, it
   stops here: nothing is charged, and the reason line shows the store's reason or "The book of
   inventions could not be saved." When the player is making their own invention again (§2.6),
   this step adds nothing and cannot fail.
2. The payment is taken (§7.4) and one item leaves each part slot.
3. The copy goes onto the cursor when the cursor is empty. With shift held, or with something on
   the cursor, it goes to the hotbar or inventory, and drops at the player's feet when it does not
   fit. The copy is built from the page, not from the draft, so every copy of one invention is
   the same (§4.1).
4. The notice is sent and the challenge is granted (§8.4). Making an invention again sends no
   notice.

Steps 2 to 4 cannot fail once step 1 has passed: they change only the server's own memory. If
one ever threw an error, the page would exist with nothing charged; the player's next try is
then "making your own invention again", which is the right outcome.

The draft stays as it was, except the name, which is cleared, so the result slot empties with
"Type a name." A second click by a slip of the finger therefore buys nothing. The screen learns
of it through the menu's data (§10.1): one value counts the takes, and when it changes the screen
empties its name field. Typing the same name again offers another copy (§2.6); typing it over a
changed draft is a different invention under a taken name, and the reason is "That name is
taken."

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
  tool data (in vanilla: pickaxes, axes, shovels, hoes, shears, swords, the trident and the
  mace), for a **food** an item with Minecraft's food data.

Only one item is used from each slot, whatever the stack size.

**A part is recorded as its item type**, plus the potion it holds when it holds a named one.
Everything else about that one stack is ignored: its name, its enchantments, its wear, its
written pages, and any made-up potion effects from `/give`. A half-worn netherite sword is as
good a part as a new one, and an enchanted one passes on none of its enchantments. This keeps a
description small and of a known size (§8.3) and makes the same two items always give the same
starting numbers.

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

**Ceilings.** There is no limit on steps; the price is the limit (§7.1). A number does stop
where Minecraft itself stops, and a step that would pass the ceiling lands on it:

| Number | Ceiling | Why there |
|---|---|---|
| Damage | 2,048 | Minecraft's cap on attack damage (`Attributes.java:17`) |
| Damage of TNT ammo | `maxExplosionPower`, 16 by default | §6.4 |
| Attack speed | 1,024 | Minecraft's cap on attack speed (`Attributes.java:20`) |
| Shot speed | 10 | Ten blocks a tick; a faster shot outruns the chunks loaded around the shooter |
| Mining speed | ×100 | Past this almost every block already breaks at once; only the hardest (obsidian, reinforced deepslate) still take longer |
| Hunger | 20 | The whole hunger bar |
| Saturation | 20 | The most a player can hold |

The ceilings matter only to free inventors (§7.5), who pay nothing; nobody else can afford to
reach one.

A tool's attack speed, and a thrown invention's attack speed when it is swung, are the power
part's and cannot be raised. A ranged or food invention swung at something hits like a bare hand.

### 3.4 Durability

Durability is the number of uses (§5.1). It starts at the power part's own maximum durability, or
**16** when that part has none.

- A typed durability is valid from 1 up to `start + 127 × quarter`, where `quarter` is a quarter
  of the starting durability, rounded up, and at least 1. One quarter more would cost 128
  ingots, as much as unlimited does (§7.3), so the field refuses it. The bound is worked out
  in 64-bit and never passes 2,147,483,647, the most durability Minecraft can store.
- `oo` or `∞` makes the invention unlimited.
- A new copy starts with every use left.

## 4. The invention item

### 4.1 One item, one description

Every copy is the item `spellcraft:invention`, stack size 1. The description rides on the stack as
one data component, `spellcraft:invention`, that is saved with the stack and sent to clients with
it. It holds: the kind, the shape part and the power part (each as §3.2 records a part), the
steps of each number and the value each number came to, the durability or "unlimited", the
enchantments and their levels, the name, the inventor's name and UUID, the id of its page
(§8.1), and a format version, so a later part can change the format without misreading old
copies.

**The numbers are written down, not worked out again.** A number starts from the power part
(§3.3), and what a part gives can change: a Minecraft update can rebalance a sword, and so can a
mod, differently in each world on the host. So the value each number came to, and the starting
durability, are recorded when the invention is made, and every copy of it is built from the
recorded values, in any world, at any time. Only the table's draft reads a part's numbers live.
What cannot be written down as a number still comes from the part as it is now: which blocks a
tool mines, and a food's eating time, sound and after-effects.

**Ids are plain text, and a description is read whole or not at all.** Items, potions and
enchantments are stored as their ids and looked up in the world that is running; enchantments
come from each world's datapacks, so a world can lack one that another has. If any id in a
description is not known here, the whole description counts as unreadable here: the copy is a
blank invention in this world (below) and its description is left on the stack exactly as it
was, so it works again where everything is known. A description is never half-read. The look-up
happens when the copy is used, not when the stack is loaded: the component's own reader accepts
any well-formed id, known or not. If it failed on an unknown id, vanilla would drop the whole
description from the stack as it loads, for good (`DataComponentPatch.java:22`).

When a copy is made, the server also writes the vanilla data that makes it behave, all worked out
from the description:

| Vanilla data | Set to |
|---|---|
| Item name | The invention's name |
| Enchantments | The draft's enchantments and levels |
| Maximum damage and damage | The durability, with 0 damage. Unlimited: no maximum damage, and unbreakable |
| Attribute modifiers | Melee, thrown and tool: main-hand attack damage and attack speed from §3.3 |
| Weapon | Melee, thrown and tool: 1 durability per hit, and the power part's shield-disabling time when it has one (an axe's) |
| Tool | Tool: the power part's mining rules with every speed, the default speed included, multiplied by the mining speed number; 1 durability per block; the power part's own flag for breaking blocks in creative mode (a sword's is off). Melee: no mining rules, bare-hand speed, no durability per block, and breaking blocks in creative mode off, so a creative player's swing breaks nothing, as with a sword (without tool data, vanilla lets any item break blocks in creative, `Item.java:205`) |
| Food and consumable | Food: the hunger and saturation numbers, the power part's own eating time, sound and after-effects |

The vanilla data is a convenience for the game, not a second source of truth. Everything the mod
decides about a copy, it reads from the description.

**The description wins.** Vanilla reads the vanilla data without asking the mod, and it can come
apart from the description: when a stack is loaded, vanilla quietly drops any piece it cannot
read (an enchantment whose datapack is gone, `ItemEnchantments.java:33`) and keeps the rest. So
once a second, for a copy in a player's hand whose description is readable, the item checks that
the vanilla data above is what the description builds, and writes it again when it is not. The
copy's wear is never touched. An enchantment that vanished with its datapack comes back when the
datapack does.

A copy with no description (from a bare `/give @s spellcraft:invention`) is named "Blank
invention", does nothing when used, and is drawn as the missing-model item. A copy whose
description is unreadable in this world keeps its name and is otherwise the same: it does nothing
and is drawn as the missing-model item. The tooltip says which it is: "Nothing was invented
here." or "This invention needs something this world does not have."

### 4.2 The look

The client draws a copy as its shape part's model with its power part's model laid over it, both
at full size: the two together, then the whole thing at hand size, as Liam described it. This
holds in the hand, in a slot, on the ground and in an item frame. An enchanted copy glints as any
enchanted item does.

Drawing the power part smaller, or off to one side, is not built. An item model can add another
item's layers but cannot shrink or move them afterward: the layers are private to the render
state (`ItemStackRenderState.java:28`, `:32`). If the full-size overlay looks poor in the
playtest, a special model renderer that draws the power part under its own scaled pose is the
next thing to try, in its own change.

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
  kind (§5.8). An enchantment in §5.8's "does nothing" table is never marked, whatever its
  reference item says: a trident takes Riptide and Channeling, and a thrown invention gets
  nothing from them.

### 4.4 A copy changes nowhere but in use

Once made, a copy is changed only by being used. Every vanilla way of changing an item refuses
it, and three of them have to be closed by the mod:

| Where | What happens | How |
|---|---|---|
| Enchanting table | Refused | A copy has no enchantability (`ItemStack.java:1081`) |
| `/enchant` | Refused | No enchantment lists a copy as a supported item (`EnchantCommand.java:87`) |
| Anvil | Refused: no renaming, no books, no repair | The mod cancels NeoForge's `AnvilUpdateEvent` when either input is a copy. Left alone, vanilla repairs one copy with another (`AnvilMenu.java:181`) and lets a player with creative powers put any book on one (`AnvilMenu.java:216`) |
| Grindstone | Refused | The mod cancels `GrindstoneEvent.OnPlaceItem` when either input is a copy. Left alone, vanilla strips the enchantments from a single copy and pays XP for them (`GrindstoneMenu.java:129`), so the copy would no longer match its description and the XP paid at the table would come back. Two copies are already refused by `setNoCombineRepair()` below, which the grindstone also reads (`GrindstoneMenu.java:156`); without it they would merge into one with the larger durability of the two, for no netherite |
| Crafting-grid repair | Refused | The item is registered with `setNoCombineRepair()` (`Item.java:434`). Left alone, vanilla turns two copies into one blank invention (`RepairItemRecipe.java:33`). The anvil does not read this setting (`AnvilMenu.java:181`), which is why it needs its event |

So a copy and its description always agree, apart from wear.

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
durability is vanilla's own. An unlimited copy is unbreakable and has no durability bar. A player
with unlimited materials uses no durability, as with any item (`ItemStack.java:495`): that is
creative mode, and also Strength of Infinity (§7.5). Nothing restores uses but Mending (§4.4).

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
vanilla's arrow family, which gives it flight, sticking in blocks and saving. It does not keep
the arrow's pickup, damage or despawn rules; this section and §5.6 say what replaces them.

It is in the entity tag `#minecraft:arrows`, because the Power and Punch enchantments only act
when the thing that hit is in that tag (`Enchantments.java:861`, `:883`). The tag brings three
things with it, which the spec accepts: a shot's hit counts for the "Take Aim" advancement, a
kill counts as a kill by arrow, and a shot breaks decorated pots and chorus flowers as an arrow
does (`Projectile.java:405`).

A shot carries its owner, the copy it came from (for the enchantment hooks), the item it is drawn
as (synced to clients as entity data), its damage, and which of three things it is:

| Shot | Drawn as | On hitting an entity | On hitting a block |
|---|---|---|---|
| **Thrown** | The copy | The damage number | Sticks, and waits to be picked up |
| **Plain** | The ammo | The damage number | Vanishes |
| **Special** | The ammo | Its special effect, no plain damage (§6) | Its special effect, then vanishes |

**Pickup.** A plain or special shot can never be picked up and never drops an item. Vanilla
turns pickup on when a player becomes an arrow's owner (`AbstractArrow.java:626`) and drops an
arrow's item when the arrow is deflected and nearly stopped, but only while pickup is allowed
(`:499`). So the shot sets its pickup to "disallowed" after its owner is set, and its pickup item
is a placeholder, one plain arrow, never the ammo. An arrow cannot carry an empty pickup item:
vanilla swaps an empty one for the default (`:696`) and an empty stack cannot be saved. The
placeholder can never be obtained, because both ways out are closed. The item the shot is drawn
as lives only in its synced entity data. Without this, a shot drawn as a netherite sword could
drop a netherite sword.

**Damage.** A thrown or plain hit does the damage number, plus whatever the copy's enchantments
add for that target, whatever the shot's speed. With no damage enchantment that is the damage
number exactly. Nothing random is added: there are no critical shots.

No shot uses the arrow's own hit code. That code multiplies a base by the arrow's speed, adds
the enchantments' bonus to the base first, and rounds up (`AbstractArrow.java:427-430`), so a
fast shot would hit harder and every bonus would be multiplied by the speed. The trident's hit
code has no speed in it (`ThrownTrident.java:119-148`), and the shot's hit is written after it,
once, for thrown and plain shots alike:

1. Ask vanilla what the enchantments make of the damage number for this target
   (`EnchantmentHelper.modifyDamage`, the call the trident makes).
2. Hurt the target for that. A thrown shot's damage is trident damage; a plain shot's is arrow
   damage, which Power and Punch need (§5.8).
3. If it was hurt: the enchantments' post-attack effects, then knockback and the arrow family's
   after-hit effects, as the trident does. A burning shot (Flame) sets its target on fire for 5
   seconds, as an arrow does (`AbstractArrow.java:459`).
4. A thrown shot then falls to the ground beside its target (§5.6). A plain shot vanishes,
   unless it has Piercing left.

**Piercing.** A plain shot reads the copy's Piercing when it is made
(`EnchantmentHelper.getPiercingCount`) and may pass through that many entities before the one
it stops in. It remembers which entities it has hit so it hurts none twice. Vanilla's own
piercing lives inside the arrow hit code this shot does not use (`AbstractArrow.java:431`), so
these few lines replace it. Thrown and special shots never pierce (§5.8, §6.4).

Every shot is made without a firing weapon, the way a trident is, keeps the copy in a field of
its own and answers `getWeaponItem` with it (`ThrownTrident.java:166`), so the enchantment hooks
find the copy.

The client draws a shot as its item, turned to point along its flight.

### 5.6 Thrown

Hold right-click for at least 10 ticks and let go, as with a trident. The copy leaves the hand and
flies at the shot speed number.

- A throw takes 1 durability without breaking the copy. A copy on its last use cannot be thrown,
  as a trident cannot (`TridentItem.java:75`).
- The shot sticks where it lands. Only its thrower can pick it up, whether or not they are
  online. A trident lets anyone take one whose owner is gone (`ThrownTrident.java:186`); a copy
  must not be lost that way. It never despawns while it waits for its thrower.
- With Loyalty it flies back to its thrower.
- A player with unlimited materials (creative mode, or Infinity) keeps the copy in hand, as with
  a trident (`TridentItem.java:85`). That shot can be picked up by nobody and despawns after an
  arrow's usual 1,200 ticks (`AbstractArrow.java:375`), so throwing cannot pile up shots forever.

The shot is not a trident, so nothing of the trident's comes for free. Besides the hit of §5.5,
it copies these from `ThrownTrident`: falling to the ground after its first hit, the Loyalty
return (`:63-97`), and the owner-only touch (`:186`), tightened as above.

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
| Sharpness, Smite, Bane of Arthropods, Impaling | Melee, tool and thrown hits, and every shot's hit. On a shot the bonus is the same as in the hand, not multiplied by the shot's speed (§5.5) |
| Fire Aspect | Hits with the copy in hand |
| Knockback | Hits with the copy in hand, and every shot's hit (`AbstractArrow.java:508`) |
| Looting | Kills with the copy in hand, which includes kills by its shots while it is still held |
| Breach | Hits with the copy in hand (`CombatRules.java:23`) |
| Wind Burst | Hits with the copy in hand after a fall, as on a mace |
| Unbreaking, Mending | Every copy with durability |
| Efficiency | A tool copy, on every block it mines faster than a bare hand once its mining speed number is counted (`Player.java:604`). A tool whose mining speed was raised is faster than a hand on every block, so Efficiency then acts on every block |
| Fortune, Silk Touch | Mining with any copy; useful on a tool |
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
| Sweeping Edge | It needs the sword's sweep, an ability a copy does not have (`IItemExtension.java:343`) |
| Lunge | Its effect runs only after a spear's piercing attack |
| Density | Its effect is read only by the mace's own smash |
| Armor and fishing enchantments | A copy is not armor or a rod |

Both tables are what the code reading predicts, not what a running game has shown. Every row of
both gets a GameTest in the step that builds its kind: a first-table row that the enchantment
changes the outcome, a second-table row that it does not. A row whose test disagrees moves to the
other table, and this spec is corrected in the same change.

## 6. Special ammo

### 6.1 The list

A ranged invention whose ammo is one of these fires a special shot.

| Ammo | What the shot does where it lands |
|---|---|
| TNT | An explosion as strong as the damage number, which starts at 4, a block of TNT. Whether it breaks blocks: §6.4 |
| Echo shard | No flying item. The Warden's sonic boom along the shooter's line of sight (§6.3) |
| Any spawn egg the config does not deny (§6.4) | Spawns that egg's mob at the landing spot |
| Any item holding a named potion (a potion, a splash or lingering potion, a tipped arrow) | Gives the entity it hits that potion's effects at full length. A miss does nothing |
| Wither rose | Gives the entity it hits Wither for 10 seconds. A miss does nothing |
| Evoking scroll | One evoker fang rises at the feet of the entity it hits, or at the spot it lands. The fang belongs to the shooter |
| Water bucket | Places a water source at the landing spot, by the bucket's own rule: in the Nether it evaporates |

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
damage number as sonic boom damage, which ignores armor, and is pushed along the line as the
Warden pushes: 2.5 times the line's sideways part and 0.5 times its up-or-down part, less the
entity's knockback resistance (`SonicBoom.java:80`). One sonic boom particle is shown
per block of the line and the Warden's boom sound plays. Multishot adds nothing to a boom. The
Warden's own boom hurts only the one mob it is aimed at (`SonicBoom.java:80`); a shot has no
single target, so this one hurts everything on its line.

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
  spot, reusing its existing placement code. A target in the air gets its fang on the floor
  below it when that floor is within two blocks of its feet, which is as far as Evoking's own
  search looks (`Fangs.java:238`); higher up, or over no floor, no fang rises. This is new
  Evoking behavior, so step 1d adds a paragraph to the Evoking functional spec and names it in
  the method's comment, as `CLAUDE.md` requires.
- **Nobody is hurt who could not be hit.** A plain shot, the boom and a fang already obey the
  `pvp` game rule and friendly fire, because their damage is the shooter's
  (`ServerPlayer.java:1036`). Potion and Wither-rose shots give effects, which vanilla does not
  check, so the mod does: when the entity hit is a player the shooter may not hurt
  (`Player.canHarmPlayer`), the shot leaves out every harmful effect and still gives the others,
  so a healing shot heals a teammate. An effect that acts at once, such as Harming, is credited
  to the shooter, not to the entity it hits (`PotionContents.java:163` credits the target).
  Evoking's allies get no special treatment here, as with the boom (§16).
- **The world's protections hold.** Vanilla's explosion and spawning calls check nothing
  (`Level.java:556`), so the mod checks first. "Could build there" below means both of these for
  the shooter at the landing spot: `Level.mayInteract`, which covers spawn protection and the
  world border (`ServerLevel.java:906`), and `Player.mayBuild`, which is no in adventure and
  spectator mode (`Player.java:1658`). Spawn protection exists only on a dedicated server and
  never binds an operator (`DedicatedServer.java:537`), so in single-player and on LAN the second
  test is the one that matters.
  - **TNT** breaks blocks only when `explosionsBreakBlocks` is on and the shooter could build
    there. Otherwise the explosion hurts and pushes but breaks nothing. With the `tnt_explodes`
    game rule off, the shot does nothing at all, as a lit TNT block would. The explosion is never
    stronger than `maxExplosionPower` (§3.3).
  - **Spawn eggs** spawn only where the shooter could build. An egg whose mob is named in the
    config's `deniedSpawnEggs` is plain ammo. The list names mobs (entity types), not egg items,
    so a second egg for the same mob from another mod is denied too; by default it holds the
    Wither and the Ender Dragon. The Warden's egg is allowed: a Warden is dangerous, but it does
    not take the world apart.
  - **Water** is placed only where the shooter could build.
- **A special ammo cannot be switched off as a whole.** A switch would change what a bow that
  already exists does, which §1.2 rules out. What a server can limit is in §9: whether TNT
  breaks blocks, how strong it may be, and which mobs' eggs are plain ammo.
- Each special ammo is one small class behind one interface (the potion and the Wither rose
  share one, since both only give effects), found by the ammo's item, so adding
  another is one class.

## 7. Costs

### 7.1 Emeralds, for numbers

Step `i` of a number costs `2^(i−1)` emeralds: 1, 2, 4, 8. A number raised `s` steps has cost
`2^s − 1` in all. The emerald cost of a draft is the sum over its numbers.

There is no limit on steps. The price is the limit: a full inventory of blocks of emerald is
20,736 emeralds, which pays for 14 steps of one number (16,383). §3.3 says where a number stops
for those who pay nothing.

Every price in §7 is worked out in 64-bit whole numbers that stop at the largest value instead of
wrapping around. A price can be too large to pay; it can never come out small or negative by
mistake.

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
sum over its enchantments. The player must have at least that many levels, and that many levels
are taken.

### 7.3 Netherite, for durability

With `start` the starting durability and `quarter` a quarter of it, rounded up and at least 1
(§3.4):

- A durability at or below `start` costs nothing.
- A durability above it costs one ingot per `quarter` above `start`, rounded up.
- Unlimited costs 128 ingots.

The three prices are fixed numbers in the code, not settings: Liam's idea gives them, and nobody
asked to tune them.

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
`Player.java:1360`).

So a player with Infinity is charged at the table, and that is the only place Infinity makes no
difference. Everywhere vanilla asks "unlimited materials?", Infinity answers yes: their copies
lose no durability, they keep a thrown copy in hand (§5.6), and they can take any invention, or
the emeralds to pay for one, from the creative inventory Infinity gives them. The spec accepts
that. It is what Infinity is for.

## 8. The book of inventions

### 8.1 Where it is kept

The book is one file, `spellcraft/book-of-inventions.json`, in the game folder
(`FMLPaths.GAMEDIR`): next to the worlds, not inside one. Every world a host opens reads the same
book, and a dedicated server has its own. The folder must be on the computer's own disk: on a
folder shared over a network, file locks cannot be trusted, and that is not supported.

**What the file holds.** A format version of its own, and the pages in the order they were
invented. A new page goes at the end, and the order of the file is the order of the book. Each
page has two layers:

- **The cover:** the page's id (a random UUID made when it is invented), the invention's name,
  and the inventor's name and UUID. All of it is plain text, so a cover can always be read.
- **The body:** the rest of the description (§4.1): the kind, the parts, the numbers, the
  durability and the enchantments, with ids as plain text.

The id is what the mod uses to mean "this page"; the name can be freed and taken again by a
different invention, the id cannot. A page records no time: the order of the file is the order
of the book, and nothing else would read one.

- **Reading.** The store is made new each time a server starts, and reads the book then. After
  that, before any read a player causes (opening the table's screen, using The Book of
  Inventions, a command), the file's modified time and size are compared with what the store
  last saw, and the book is read again on any difference, so a second game open on the same
  folder is noticed. A change this misses (two writes inside one tick of the clock) cannot do
  harm, because nothing is written on the strength of an old read: see Writing.
- **Writing.** A change is one page added, or pages removed. The store takes an exclusive lock
  from the operating system on a lock file beside the book (`FileChannel.lock`; a game that
  crashes cannot leave such a lock behind), reads the file fresh, checks the change against what
  it just read, applies it, writes the result to a temporary file and renames that over the
  book. For an added page the check is checks 7, 8 and 9 of §2.6 over again, with the limits of
  the world doing the adding: when one fails, nothing is written and the table shows that
  reason. So two games on one folder cannot both take a name, or pass a limit, however old
  either one's view was. A crash cannot leave half a book.
- **Pages the store does not change are written back as they were read, text for text.** That
  includes pages this world cannot understand.
- **A page whose body is not understood here** names something this world lacks: an item from a
  mod that is gone, an enchantment from a datapack only another world has, an id a Minecraft
  update renamed. Its cover still reads. It is left out of the Book, the creative tab and
  `give`, and a warning is logged once. It stays in the file untouched, so it works again
  wherever its things exist. Its name stays taken and it counts toward both limits meanwhile,
  by its cover. The owner can still remove it by name (§8.7), so a page that will never be
  understood again cannot hold a name forever.
- **A file that cannot be opened** is not a broken book. Another program may hold it for an
  instant: antivirus, a backup, a second game reading it. The read is tried again a few times,
  a moment apart. If it still fails, the store keeps the book it last read, and a table that
  needed a fresh read shows "The book of inventions could not be read. Try again." The rename
  that ends a write is retried the same way. Files are opened with the calls that let other
  programs replace them meanwhile (`Files.readString`, `Files.move`), never the older stream
  classes: a test on Windows on 2026-11-23 showed the older kind blocking the rename.
- **A file whose content is not a book** (it was read whole and cannot be parsed) is renamed
  `book-of-inventions.broken-<time>.json`, a warning is logged, and the book starts empty. This
  is done under the lock, after reading once more, so two games cannot rename each other's good
  file.
- **A file from a newer Spellcraft** (its format version is higher than this one knows) is never
  written and never renamed. The table says "The book of inventions was made by a newer version
  of Spellcraft." and nothing can be invented or removed until the mod is updated.
- The book is not part of any world. A copied or backed-up world carries its copies but not the
  pages; deleting a world leaves its pages in the book. Because the book is saved at once and a
  world is saved later, a crash or a restored backup can leave a page whose only copy is gone.
  Its inventor can make it again (§2.6); the owner can remove it (§8.6).

Tests never touch the real file. The store is an interface with a file version and an in-memory
version. A GameTest server always gets the in-memory one, chosen from the server's type when it
starts, because every Gradle run shares the `run/` folder and a test run must not write into the
dev game's book. Every rule that reads or changes the book takes the book as an argument, so a
test that needs a book to itself (the limits, the name rule) makes its own, and tests running
side by side do not see each other's pages.

### 8.2 Names and room

**Names.** A name is trimmed, then must be 1 to 32 characters. Letters, marks, digits,
punctuation, symbols and plain spaces are allowed. Control characters, format characters (which
include the ones that reverse text), private-use and unassigned characters, unpaired surrogates,
line separators and `§` are not. A run of spaces inside a name becomes one space. Two names are
the same when they are equal after being put in one standard Unicode form (NFKC) and case-folded
with the root locale, so "Café" typed two ways, or "STRASSE" and "straße", cannot be two pages.
No two pages may have the same name.

Names are shown to everyone as typed. They do not pass through chat filtering; the owner can
remove a page (§8.6).

**Room.** The book holds at most `maxInventions` pages (default 1,000). A player who is not a
free inventor may have at most `maxInventionsPerPlayer` pages of their own in it (default 50),
counted by the inventor's UUID. Without the second limit one survival player could fill the
shared book, and so every world on the host, with inventions made of two blocks of dirt, and
spam everyone with a notice for each.

### 8.3 Reaching each player's game

The server mirrors the book (each page's id and description, in order) into a NeoForge data
attachment on every loaded dimension. Only pages this world understands are in it. The
attachment is synced and not saved: it is set whenever a dimension loads (NeoForge's level load
event, which also fires for a dimension a mod adds later), and set again on every change. NeoForge sends it
to a player when they join, respawn or change dimension, and to everyone in a dimension when it
is set (`AttachmentSync.java:151`, `:243`; `PlayerList.java:684`).

The client reads it from its current level. It is the only thing the client knows about the book.

The mirror is sent whole on every join, respawn and dimension change, so its size matters, though
nothing in the game limits it: NeoForge splits large payloads (`GenericPacketSplitter.java:44`),
and vanilla's 1 MiB cap applies only to payloads of an unknown type
(`ClientboundCustomPayloadPacket.java:16`). So the spec sets its own budget of 1 MiB.

A page's size has a known worst case. A part is an item type and at most a potion's id (§3.2), a
name is at most 32 characters, and the largest piece is one level for every enchantment in the
registry. `maxInventions` is limited to 2,000, and a test encodes a 2,000-page book in which
every page carries every enchantment and the longest name, and checks it stays inside the budget.

That test knows only vanilla's enchantments. A world's datapacks can add more, so when a server
starts it works out the worst page for its own registry, and logs a warning when `maxInventions`
of those would pass the budget, naming the largest `maxInventions` that fits.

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
  book, after the scrolls, in the book's order. The scrolls are added by the common listener in
  `Spellcraft` and the inventions by a client listener, which places its copies after the last
  scroll with `insertAfter`. That call throws when the scroll is not in the tab yet
  (`BuildCreativeModeTabContentsEvent.java:197`), so the order of the two listeners matters: the
  client listener is registered at low priority so it runs second, and when it does not find the
  last scroll it adds its copies at the end instead of throwing.
  The tabs rebuild only when game features or
  permissions change (`CreativeModeTabs.java:1824`), so when the synced book changes the client
  clears the tabs' cached state, and the creative screen rebuilds them on its next tick
  (`CreativeModeInventoryScreen.java:135`, `:187`). The cached state is private; one access
  transformer line opens it. The client learns of a change by looking, not by being told: every sync
  puts a newly decoded mirror on the level, and a client tick handler under `client.inventing`
  clears the cached state when the mirror on its current level is not the same object as the
  last one it saw. A join, a respawn and a dimension change also bring a new object; the extra
  rebuild costs nothing a player would notice. So the attachment needs no sync handler of its
  own, and no client class is named from common code.

A copy from the creative tab, from `/inventions give` and from the table is built by the same
function from the same page, with its recorded numbers (§4.1), so the three are identical. The
creative tab's copy is built on the client and handed to the server by vanilla's creative-mode
slot packet, which the server does not check against the book. The spec accepts that: vanilla
lets a creative player make any stack at all, and creative players are free inventors anyway.

The Inventing Table's own item goes in the Functional Blocks tab and The Book of Inventions in
Tools & Utilities, both added by the common listener that adds the scrolls.

### 8.5 The Book of Inventions

`spellcraft:book_of_inventions` is an item crafted without a shape from one book and one emerald.
It does not stack. It carries a volume number, 1 at first.

- **Its name** is "The Book of Inventions" for volume 1, then "The Book of Inventions Two",
  "Three" and so on to "Ten", then "The Book of Inventions 11" with digits.
- **Using it** opens Minecraft's own book screen on that volume. The client reads the pages
  from its own copy of the held stack when it is told to open a book
  (`ClientPacketListener.java:2193`), and the screen keeps its own copy of them from then on. So
  the server builds the pages from the book at that moment and sends three vanilla packets, in
  this order, in one tick: the held slot as a copy of the Book with the pages on it as
  written-book content (`ClientboundSetPlayerInventoryPacket`); open the book
  (`ClientboundOpenBookPacket`); the held slot as it really is. The client checks only for the
  content, not the item (`BookViewScreen.java:269`), so the item needs no screen of its own and
  is never out of date.
- **The pages are never on the real stack.** The server's own stack is not changed at all, and
  the third packet puts the client's back. A Book in a chest or a save file holds a volume number
  and nothing else, and nothing has to be tidied up later.
- **Title and author.** Written-book content with a title shows that title as the item's name
  (`ItemStack.java:888`), so the title is the volume's name. The author is "Many inventors".
- **A volume** is 100 inventions, in the order of the file (§8.1), counted over the pages now in
  the book that this world understands: removing a page moves every later page up one, and a
  world that lacks a mod or a datapack counts without the pages it cannot understand. So a
  volume number means "the pages from here to here, in this world, today", and a Book carried to
  another world, or opened after a removal, can show different inventions. Written-book content has no page
  limit (`WrittenBookContent.java:84`). The book has as many volumes as its pages need, and at
  least one. A Book turned to a volume that no longer exists opens the last volume and sets its
  number to match.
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

- the server console: the command comes from the server itself with its output not suppressed.
  Datapack functions also run as the server, with output suppressed
  (`ServerFunctionManager.java:91`), and are not the owner;
- the host player of a single-player or LAN world (`MinecraftServer.isSingleplayerOwner`),
  with cheats on or off. Vanilla makes this test by the host's name
  (`IntegratedServer.java:446`). Whether a LAN guest can ever join under the host's name has
  not been tested (§12);
- the player whose UUID the server config gives as `bookOwner` (empty by default). A UUID and
  not a name, so a renamed account or a look-alike on an offline-mode server cannot claim it.
  Since 26.4 the server config is a `SYNCED` file, which every client receives. Before step 1f, decide where
  `bookOwner` goes; a `LOCAL` config file is not sent.

The test looks at where the command came from, not at who it runs as. `/execute as <owner> run
…` keeps the origin and swaps only the entity (`CommandSourceStack.java:159`), so an operator
cannot borrow the owner that way. Command blocks are never the owner.

Step 1a builds the first two of these and `remove <name> confirm` only; step 1f builds the rest
of this section and of §8.7 (§1.2).

On a dedicated server with `bookOwner` empty, only the console can remove. A remote console
(RCON) is not the console: its commands come from a source of its own, so it cannot remove.

### 8.7 Commands

A name in a command is a quotable string: `Sunblade`, or `"Sword Slinger"` when it has a space.
Tab completion offers the book's names, with quotes where needed.

| Command | Who | What it does |
|---|---|---|
| `/inventions help` | Anyone | Prints the paragraph below |
| `/inventions give <targets> <name>` | Operators | Gives each target one new copy. An unknown name fails with "There is no invention named %s." |
| `/inventions remove <name>` | The owner | A player gets Minecraft's confirmation pop-up: "Remove %s?", with the text "This takes its page out of the book in every world on this host. Copies players already hold keep working. This cannot be undone." and Yes and No. The console is told to add `confirm` |
| `/inventions remove <name> confirm` | The owner | Removes the page at once and tells the operators |
| `/inventions remove-by <inventor>` | The owner | The same pop-up for every page that player invented: "Remove all %s inventions by %s?" |
| `/inventions remove-by <inventor> confirm` | The owner | Removes them at once and tells the operators |

`<inventor>` is an inventor's name as the book records it, so it works for a player who is
offline; tab completion offers the names. It exists so that cleaning up after one player is one
command, not one per page. Pages are counted and removed by the inventor's UUID, and a name is
only a way to say which UUID. Usually one name means one UUID. When it does not (a player
renamed their account, or the name passed to another account, or the same person played online
and offline), the command removes nothing, lists the UUIDs that name goes with and how many
pages each has, and asks for the command again with a UUID in place of the name.

`remove` and `remove-by` also reach pages this world cannot understand (§8.1): their names and
inventors are on their covers, and tab completion offers them too.

`give` is shown to operators and hidden from everyone else. `remove` and `remove-by` are shown to
operators and to the owner, and hidden from everyone else. The owner is often not an operator: a
single-player host with cheats off is not one, and a `bookOwner` need not be. A command that only
operators could reach would lock those owners out before the owner test ever ran, so the two
commands ask "an operator, or the owner" to be shown, and the owner test inside decides. An
operator who is not the owner and runs `remove` or `remove-by` is told "Only the owner of this
server can remove inventions."

**The pop-up** is a vanilla confirmation dialog built on the spot and shown with
`ServerPlayer.openDialog` (`ServerPlayer.java:1420`); it needs no datapack entry. Its Yes button
sends vanilla's custom click action, which NeoForge hands to the server as
`CustomClickActionEvent`. The action carries the page's id, not its name (for `remove-by`, the
inventor's UUID): if the page was removed and its name taken by another invention while the
pop-up was open, Yes removes nothing. The handler checks again that the player is the owner and
that the page exists, then removes it. The button does not run the command itself: a button that
runs a command needing permissions makes the client show a second warning screen of its own
(`ClientPacketListener.java:2707`).

Removing a page frees its name and takes it out of the creative tab. Copies that exist keep
working.

**The paragraph** (also volume 1's front page):

> The Book of Inventions lists every invention made on this host's worlds. Operators can run
> `/inventions give <player> <name>` to hand that player one copy, for example
> `/inventions give Liam "Sword Slinger"`. The owner of the server can run
> `/inventions remove <name>` to take a page out of the book for good, or
> `/inventions remove-by <player>` for everything one player invented; copies that players
> already hold keep working. Put quotes around a name that has a space, or type its first letters
> and press Tab.

## 9. Server config

A new section, `inventing`, in the existing server config.

| Setting | Default | Range | What it does |
|---|---|---|---|
| `maxInventions` | 1000 | 1–2000 | Pages the book may hold (§8.2) |
| `maxInventionsPerPlayer` | 50 | 1–2000 | Pages one paying player may have in the book (§8.2) |
| `explosionsBreakBlocks` | true | | Whether TNT ammo breaks blocks (§6.4) |
| `maxExplosionPower` | 16 | 1–64 | The strongest explosion TNT ammo can make (§3.3) |
| `deniedSpawnEggs` | `minecraft:wither`, `minecraft:ender_dragon` | Entity type ids; an entry that names no entity type is refused when the config loads | Mobs whose spawn eggs are plain ammo (§6.4) |
| `bookOwner` | (empty) | a UUID | A player who may remove pages (§8.6) |

Step 1a adds the first two; 1d adds `explosionsBreakBlocks`, `maxExplosionPower` and
`deniedSpawnEggs`; 1f adds `bookOwner`. The prices are not settings (§7.3).

The server config belongs to a world while the book belongs to the host, so two worlds on one
host can have different limits. The limit a world applies is its own.

## 10. How it is built

### 10.1 The server owns the draft

`InventingMenu` on the server holds the draft (§2.4). The client's copy of the menu holds only
what vanilla syncs to it.

**Clicks** are vanilla menu button clicks. The button id is a whole number on the wire
(`ServerboundContainerButtonClickPacket.java:9`), so it carries an action in its high half and an
argument in its low half: set kind (the kind), step up, step down (the number), enchantment up,
down, up ten, down ten (the enchantment's registry id), and invent, with or without shift (§2.7).
The server ignores an id it cannot decode and an action the draft does not allow. An
enchantment's registry id is the same number on the client and the server for as long as they
are connected, which is all a click needs; nothing saved uses it.

**What the screen shows** comes from the menu's data values, which NeoForge sends as whole numbers
(`AdvancedContainerSetDataPayload.java:25`): the three costs and whether each can be paid,
whether the player is a free inventor, the reason and its argument, the kind, each number's
steps, its current value (in thousandths), the price of its next step and whether it is at its
ceiling, the starting durability, the draft's durability, a count of the takes made from this
screen (§2.7), and one level per enchantment in the registry. A cost too large for a data value is sent as the largest one; it cannot be paid either
way. The result slot's preview is a slot that only shows (§2.7).

### 10.2 The packet

One new client-to-server packet, `InventingText`, carries the two typed fields: the name (at most
32 characters) and the durability text (at most 10). The codec's own length limits refuse anything
longer. The server ignores the packet unless the sender has an Inventing Table menu open that is
still valid, and then validates both fields as §2.6 says; the durability text is parsed on the
server.

Why vanilla cannot carry it: the only vanilla packet for typed text in a container is the anvil's
rename, which the server accepts only with an anvil open
(`ServerGamePacketListenerImpl.java:803`), and a menu button carries one number.

It is registered by its own class, `InventingNetwork`, with its own registrar version `"1"`, as a
play-to-server payload handled on the main thread. `EvokingNetwork` and its version `"2"` are
untouched, except that its javadoc and `EvokingRequest`'s stop calling theirs the mod's one
packet (`EvokingNetwork.java:14`, `EvokingRequest.java:14`).

The mod adds no packet to clients. Copies travel as item data, shots as entity data, the draft as
menu data, the book as a NeoForge attachment, the pop-up as a vanilla dialog and its answer as
vanilla's custom click action.

`CLAUDE.md` changes in four places:

- the packet rule names two client-to-server packets, `EvokingRequest` and `InventingText`;
- the rule that the client reads vanilla-synced state adds the book's synced NeoForge attachment
  to what the client may read;
- the pure-core list adds `inventing.rules`;
- the Networking line under Reference docs says two packets, not one.

### 10.3 Packages

| Package | Holds |
|---|---|
| `inventing.rules` (pure core) | `Kind`; `InventionNumber` and the step rule; `Prices` (emeralds, XP, netherite); `Payment` (what to take and what change to give); `NameRule`; `DurabilityRule` (parsing, range, ingots); `ResultCheck` (the ordered reasons of §2.6 from plain inputs); `ButtonIds` (encode and decode); `Volumes` (which pages are in which volume, and volume names) |
| `inventing` | `InventingTableBlock`; `InventingMenu` and its draft; `Description` and its codecs; `InventionItem`; `InventionStacks` (a description to a copy); `PartReader` (a part's starting numbers); `InventionShot`; `SpecialAmmo` and its six classes; `Book`, `BookStore` (file and in-memory), `BookSync`; `BookOfInventionsItem`, `BookPages`; `InventionsCommand`; `InventingText`, `InventingNetwork`; `ModInventing` (registrations) |
| `client.inventing` | `InventingScreen` and its tabs; `InventionItemModel`; `InventionShotRenderer`; the creative tab listener and refresh; client registrations |

`inventing.rules` has no Minecraft or NeoForge imports. Two lists name the pure packages one by
one, and both gain it:

- `ArchitectureTest` gains a third purity test of the same shape as the two it has,
  `inventingRulesCoreIsPure`.
- `build.gradle`'s pitest `targetClasses` and `targetTests` gain the package
  (`build.gradle:163`). Left out, mutation testing would skip it without a word.

`Spellcraft`'s constructor registers the new deferred registers beside the ones it has.

Four more places in the mod list their members by hand, and each needs the new one:

- **`SpellcraftGameTests`** names every GameTest class in one static block
  (`SpellcraftGameTests.java:62`). A class left out never runs, and the run still passes. Step
  1a adds a unit test that finds every `*GameTests` class in the `gametest` package and fails
  when one is missing from that block.
- **The entity renderers** are registered one by one (`BoundVexRenderers.java:27`). The shot's
  renderer is registered in `client.inventing`'s own client registrations.
- **`FunctionalSpecReferencesTest`** reads the words `Functional spec §` anywhere under `src` as
  a paragraph of the Evoking functional spec. Inventing code that names this spec writes
  `Inventing spec §3.3`, never `Functional spec`.
- **The deploy script's skip check** hashes `src`, the Gradle files and the Evoking functional
  spec (`DeployTestEnv.psm1:177`). No test added here may read a file outside those. The lang-key
  check of §13.3 finds its lines by scanning the translation keys used in `src`, not by reading
  this spec.

Evoking's Evader team move deflects every projectile that comes at a warded player from the
other side (`EvaderMove.java:142`). A shot is a projectile, so it is deflected too. That is
wanted: an invention is not a way round a ward.

### 10.4 Client

- **The screen** is bound to the menu type with `RegisterMenuScreensEvent`. It draws what the
  menu's data says and sends clicks and the two typed fields. It decides nothing.
- **The look** is an item model type registered with `RegisterItemModelsEvent`. Its `update` is
  handed a model resolver (`ItemModel.java:22`) and asks it to add the shape part's layers and
  then the power part's, as vanilla's bundle model adds the layers of the item inside it
  (`BundleSelectedItemSpecialRenderer.java:21`). Each part is drawn with its own transforms, at
  full size (§4.2). The model marks the render state with both parts, as the bundle model marks
  it with itself, so that the game's cache of drawn items cannot show one invention as another.
  The copy's item model file names that type.
- **The shot** has its own renderer, which draws the shot's item turned along its flight.

### 10.5 Registrations and data

A block and its item; the invention item; the Book of Inventions item; a menu type; two data
components (`spellcraft:invention`, `spellcraft:volume`), the mod's first; an entity type; an
attachment type; the `/inventions` command; one config section.

The invention item is registered with `setNoCombineRepair()`, and two event handlers refuse a
copy at the anvil and the grindstone (§4.4).

Data and assets: two recipes (the table, the Book); the table's loot table and its mineable
tag; `spellcraft:invention_shot` added to `#minecraft:arrows`; two advancements; block state,
block and item models that reuse vanilla textures, the vanilla written book's for The Book of
Inventions; lang entries for every line the player sees.

One access transformer line: `public net.minecraft.world.item.CreativeModeTabs CACHED_PARAMETERS`.

No Mixin.

### 10.6 What each step touches

- **1a:** all of `inventing.rules` but the XP price and `Volumes`; the block, the menu,
  `Description`, `InventionItem` (melee, tool, food), `InventionStacks`, `PartReader`, `Book`,
  `BookStore`, the packet, the first two settings, the notice, the anvil and grindstone
  handlers, `InventionsCommand` with `remove <name> confirm` only; the screen with three kinds
  and three tabs, the item model type;
  `Spellcraft.java` (registers, and the table's item in its creative tab), `SpellcraftGameTests`
  and the test that checks its list, `ArchitectureTest`, `build.gradle` (pitest),
  `SpellAssetsTest` (lang keys); the javadoc on `EvokingNetwork` and `EvokingRequest`;
  `CLAUDE.md`, `README.md`, `docs/api-notes.md`.
- **1b:** the XP price; enchantments in the draft, the menu's data and buttons; the
  Enchantments tab with its search and marks; `BookSync` and the attachment; the creative tab
  listener and refresh, with the access transformer line; the two advancements; the `CLAUDE.md`
  line about what the client reads.
- **1c:** `InventionShot`, thrown and ranged in `InventionItem` and on the screen, the refusal
  of special ammo items, the entity tag; the shot renderer.
- **1d:** `SpecialAmmo` and its classes, its three settings, the new method on `Fangs`, the
  Evoking functional spec's new paragraph; the refusal from 1c goes.
- **1e:** `Volumes`, `BookOfInventionsItem`, `BookPages`, the Book's recipe and model; `help`
  and `give` in `InventionsCommand`.
- **1f:** the `bookOwner` setting, the pop-up and its click handler, `remove` without `confirm`,
  `remove-by`.

## 11. Errors and edge cases

- **A client that lies.** Every check in §2.6 runs on the server at the moment of taking, against
  the server's own draft, slots, book and inventory. A button id or packet the server cannot make
  sense of is ignored.
- **The player walks away, the table is broken, the player logs out or dies.** The menu closes
  and the parts return, to the inventory or, after a log-out or a death, to the ground at the
  player's feet (§2.2). Nothing was charged, because charging happens only on taking.
- **Two players take the same name in the same tick.** The server handles them one after the
  other; the second fails check 7 and is charged nothing. Two players in two games on the same
  folder are handled by the store's own check under its lock (§8.1); the second is charged
  nothing either.
- **The book cannot be written** (disk full, no permission). The invention is not made, nothing
  is charged, the reason line shows "The book of inventions could not be saved.", and the error is
  logged.
- **The book cannot be opened for a moment** (another program holds it). The store tries again,
  then goes on with the book it last read; it never takes a busy file for a broken one (§8.1).
- **The game crashes, or a backup is restored, after an invention was taken.** The page is in
  the book and the copy may be gone. Its inventor makes it again (§2.6).
- **A full inventory** drops the copy, or the change, at the player's feet.
- **A copy whose description names something this world lacks** is a blank invention here and
  works again where everything exists (§4.1). A copy from a later format version is treated the
  same way. Each logs once.
- **A copy whose vanilla data lost a piece** (an enchantment whose datapack was away for a
  while) is put right from its description the next time a player holds it (§4.1).
- **An anvil, a grindstone, a crafting grid.** None of them accepts a copy (§4.4).
- **A screen left open while the book changes.** The checks run again every tick and at the
  click, so a name someone else just took, or a book that just filled, empties the result at
  once.
- **A player with creative powers middle-clicks the preview.** Nothing happens (§2.7).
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
| Vanilla's 1 MiB payload cap applies only to payloads of unknown type; NeoForge splits large ones | `ClientboundCustomPayloadPacket.java:16`, `GenericPacketSplitter.java:44` |
| Left alone, two copies repair at an anvil, and combine in the crafting grid and merge at a grindstone unless the item is set not to combine; a grindstone strips a single enchanted copy either way | `AnvilMenu.java:181-201`, `RepairItemRecipe.java:33`, `GrindstoneMenu.java:129`, `:156`, `Item.java:434` |
| The anvil and grindstone events can be canceled | `AnvilUpdateEvent.java:21`, `GrindstoneEvent.java:79` |
| A slot can refuse a take only before it happens; a middle click clones what a slot shows for a player with unlimited materials, and asks only `safeClone` | `Slot.java:128`, `:150`, `:156`, `AbstractContainerMenu.java:511` |
| An arrow's pickup turns on with a player owner; a deflected arrow drops its item only while pickup is allowed; an empty pickup item becomes the default; piercing's bookkeeping and setter are private, and the level is set when the arrow is made from a weapon | `AbstractArrow.java:626`, `:499`, `:696`, `:76`, `:682`, `:103` |
| Arrow damage is the speed times a base that the enchantments' bonus was added to, rounded up; the trident's hit has no speed in it; an arrow's own piercing lives inside its hit code | `AbstractArrow.java:422-446`, `ThrownTrident.java:119-148` |
| A player's hurt check refuses damage from a player who may not harm them, and an arrow whose owner may not; potion effects are given with no such check, and instant ones are credited to the target | `ServerPlayer.java:1036-1040`, `PotionContents.java:163-175` |
| `mayInteract` asks spawn protection and the world border only; spawn protection exists only on a dedicated server and exempts operators; `mayBuild` is the game mode's answer | `ServerLevel.java:906`, `MinecraftServer.java:1449`, `DedicatedServer.java:537`, `Player.java:1658` |
| `insertAfter` throws when the entry it should follow is not in the tab | `BuildCreativeModeTabContentsEvent.java:104`, `:197` |
| A closing menu drops its items instead of returning them when the player is gone or dead | `AbstractContainerMenu.java:618-627` |
| The Warden's boom hurts only its target | `SonicBoom.java:80` |
| `openItemGui` sends the stack only when it resolved text, so the Book does not use it; the client sets a slot from one packet and reads the held stack when told to open a book | `ServerPlayer.java:1518`, `ClientPacketListener.java:1458`, `:2193` |
| `execute as` keeps a command's origin; functions run as the server with output suppressed | `CommandSourceStack.java:159`, `ServerFunctionManager.java:91` |
| An item model cannot move or shrink layers it appended | `ItemStackRenderState.java:28`, `:32` |
| Attack damage stops at 2,048 and attack speed at 1,024 | `Attributes.java:17`, `:20` |
| Efficiency needs a block the tool already mines faster than a hand; Knockback acts on arrows; Sweeping Edge needs the sword's sweep | `Player.java:604`, `AbstractArrow.java:508`, `IItemExtension.java:343` |
| Creative tabs rebuild only on a change of features, permissions or registries, checked every tick of the creative screen | `CreativeModeTabs.java:67`, `:1824`, `CreativeModeInventoryScreen.java:135`, `:187` |
| Explosion, sonic boom, spawn egg, potion and bucket entry points | `Level.java:556`, `SonicBoom.java:44-82`, `SpawnEggItem.java:144`, `EntityType.java:152`, `PotionContents.java:163`, `BucketItem.java:116` |
| A fang does 6 damage; `Fangs` has no public single-fang method | `EvokerFangs.java:108`, the mod's `Fangs.java:218` |
| The game folder | `FMLPaths.java:20`, `:85` |
| Awarding an advancement from code; the challenge frame | `PlayerAdvancements.java:165`, `AdvancementType.java:17` |
| Infinity turns on `instabuild`, which is all `hasInfiniteMaterials` reads | the mod's `AbilitySync.java:81`, `Player.java:1360` |
| A stack's components are read one by one, and one that fails to read is dropped while the rest are kept; the same holds for one enchantment inside the enchantments component; an unknown item id is an error with nothing kept | `DataComponentPatch.java:22`, `ItemEnchantments.java:33`, `TagValueInput.java:403`, `Registry.java:40` |
| Enchantments are a registry loaded from each world's datapacks | `RegistryDataLoader.java:136`, `Enchantment.java:70` |
| A world is saved every 6,000 ticks; a menu's cursor and slots are not saved | `MinecraftServer.java:204` |
| A spawn egg's mob is read from the egg's own data | `SpawnEggItem.java:144` |
| On Windows, a file held open through the older stream classes cannot be renamed over; held through `Files.readString` it can, though the rename may need a retry; two writes can share one modified time | Scripts run on 2026-11-23, kept with the review's notes |
| An offline player's UUID is made from their name, so one person can have two | `UUIDUtil.java:86` |

**Proven by a probe on 2026-11-23.** Two claims the design leans on could be proven without eyes
on a screen, so they were, before any plan was written (the methodology's shift-left rule). Five
throwaway GameTests ran against a bare test item and a bare test slot and all passed. The code
was not merged; step 1a's plan writes the same tests against the real item and the real menu
(§13.2).

- **The crafting grid, the anvil and the grindstone refuse an item set up as §4.4 says.** Two
  worn copies give no crafting result and no anvil result; a rename gives none; a book gives
  none, even for a creative player; two copies at a grindstone give none; a single enchanted copy
  at a grindstone, in either slot, gives none. A second test item with nothing closed showed
  vanilla doing each of those things, so the refusals are the mod's doing.
- **A slot that only shows gives nothing to any click.** With the three overrides of §2.7,
  twenty kinds of click were tried by a survival player and a creative player: left and right
  click with an empty cursor, with another item, with a matching item and with a bundle;
  shift-click; the number keys onto an empty and a full hotbar slot; the off-hand key; middle
  click; the drop and drop-all keys; a double click; and the three kinds of drag. The slot's
  item never moved, changed or multiplied. The same clicks on an ordinary slot each took, copied
  or changed its item, so every one of them really reaches the code it is meant to test.

Not yet proven by running the game. Each of these has a test or a playtest item below:

- that a LAN guest cannot join under the host's name and so pass for the owner (§8.6; to be
  tried by hand on a LAN world in step 1a, which is when the host first counts as the owner);
- that a loaded stack really keeps its other components when one piece of one of them cannot be
  read, which §4.1's "the description wins" rests on; it is read from the codec code, not yet run
  (a GameTest in step 1a, "a copy over time");
- that the creative screen rebuilds while it is open (playtest);
- that two parts draw well laid over each other, and that two inventions draw differently in
  neighboring slots (playtest);
- that the Book's pages are on the client when the screen opens, and stay readable after the
  third packet puts the real stack back (playtest);
- that the pop-up's Yes reaches the server handler (playtest);
- that each row of §5.8 is in the right table (GameTests, as each kind is built).

## 13. Tests

### 13.1 Unit tests and jqwik properties (`inventing.rules`)

- **Step rule:** values for each number at 0, 1 and many steps; the smallest step wins when a
  quarter is smaller; a step that would pass a ceiling lands on it. Properties: the value never
  falls as steps rise and never passes its ceiling.
- **Prices:** emeralds for 0, 1, 4, 14, 62 and 64 steps (the last two straddle where 64-bit
  stops); XP for a one-level enchantment, for level 255, and for every enchantment at level
  255; netherite at, just above and far above the start, and unlimited.
  Properties: each price never falls as its input rises and is never negative.
- **Payment:** loose only, blocks only, both, exact, short by one. Property: for any owed amount
  that can be paid, value taken minus change equals the amount owed, and no block is taken when
  the loose items cover it.
- **Names:** empty, blank, 32 and 33 characters, a control character, a text-reversing format
  character, `§`, two names that differ only in case, and a pair that lower-cases differently
  under a Turkish locale than under the root one; "Café" typed as one character and as a letter
  plus an accent, "STRASSE" and "straße", and "A B" with one space and with two, each pair
  counting as one name.
- **Durability:** digits, `oo`, `∞`, 0, a negative, letters, the largest valid value and one more;
  the bound for a small and a large start; a starting durability near the largest whole number.
- **Room:** the book's limit and the per-player limit, with a free inventor exempt from the
  second only; a page this world cannot understand still counts, by its cover.
- **Result check, making it again:** the player's own page with the same kind, parts, steps,
  durability and enchantments passes check 7 and skips checks 8 and 9; another player's page, or
  the player's own with any one of those changed, is "That name is taken."
- **Result check:** each reason alone, and the order when two apply.
- **Button ids:** property: decode undoes encode; an unknown action decodes to nothing.
- **Volumes:** 0, 1, 100, 101 and 1,000 pages; the volume names to Ten and past it.

Mutation testing covers the package (`./gradlew pitest`), and `docs/mutation-testing.md` records
the result.

### 13.2 GameTests

Every test uses the in-memory book.

- **The table (1a):** the menu opens from the block and closes when the block is gone or the
  player is out of reach; parts
  return on close, and drop at the player's feet after a log-out or a death; the preview is not
  among what comes back; each reason of §2.6 empties the result; taking charges emeralds and
  netherite and returns change; a free inventor (an operator, and a creative player) is charged
  nothing but loses the parts; a survival player with Infinity is charged; a draft changed between
  preview and taking is rechecked; a decoded-wrong button id and an out-of-menu packet change
  nothing; the page is added and the notice is sent; `/inventions remove <name> confirm` from
  the console removes a page and frees its name, and from a player who is not the host is
  refused.
- **The result slot and the draft (1a):** the slot gives nothing to any of the twenty kinds of
  click the probe tried (§12), in survival and in creative, and the same clicks on an ordinary
  slot do take, so the test cannot pass by clicking wrongly; a failed save charges nothing and leaves the parts;
  the copy goes to the cursor, to the inventory with shift, and to the ground when neither has
  room, as change does; changing the kind resets steps, changing a part keeps them, and an
  untyped durability follows the new start; `<` at 0 and `>` at a ceiling do nothing; a part
  passes on only its type and its potion; the per-player
  limit stops a paying player and not a free inventor; the result empties when another player
  takes the name while the screen is open; the packet's length limits refuse a longer name.
- **A copy changes nowhere else (1a):** the enchanting table, `/enchant`, the anvil (a rename, a
  book, a second copy), the grindstone (one enchanted copy in either slot, two copies) and the
  crafting grid (two copies) each leave a copy as it was.
- **Melee, tool, food (1a):** a melee copy does its damage number; a tool copy mines what its
  power part mines and drops what it should; a food copy feeds its numbers, stays in the hand and
  loses one use per bite; the last use breaks each; an unlimited copy loses none; a melee copy
  swings at its attack speed number; hunger is rounded; a food made from a golden apple gives
  its after-effects; a player with unlimited materials uses none; a blank invention does
  nothing.
- **The book (1a):** add, remove, the name rule, the limit; a GameTest server never creates the
  book file.
- **Enchantments, the mirror, the creative tab's data, the challenge (1b):** taking charges XP
  levels; a shift-click moves ten levels; Sharpness, Unbreaking, Efficiency and Mending act, and
  every other row of §5.8 that melee, tool and food can show has its test; an invention made
  before this step, with no enchantments, still reads and works; the mirror is on every
  dimension and matches, and leaves out a page this world cannot understand; a worst-case
  2,000-page mirror encodes under 1 MiB, and a registry too large for the budget logs the
  warning; the challenge is awarded on taking and the root advancement comes from holding a
  table; a copy whose vanilla enchantments were cut down gets them back within a second in a
  player's hand, with its wear unchanged; a copy naming an unknown enchantment does nothing and
  works again when the enchantment is known.
- **The file store (1a, plain JUnit against a temporary folder):** the round trip; two stores on
  one file each keeping the other's page; two stores on one file trying the same name, where the
  second is refused and writes nothing, though its own view was stale; the same for the book's
  limit and a player's limit; a page this world cannot understand is, byte for byte, the same
  text after another page is added and after another is removed, keeps its name taken, and can
  be removed by name; a file that cannot be opened is retried and then leaves the last book in
  place, and is never renamed; a file that does not parse is renamed and the book starts empty;
  a file with a newer format version is neither written nor renamed; a change of size with the
  same modified time is noticed; a store that fails after its rename leaves a page the same
  player can make again.
- **A copy over time (1a):** two copies of one page are equal when the power part's own numbers
  were changed between making them; a copy whose description names an unknown item or potion
  does nothing, keeps its description through a save and a load, and works again when the id is
  known; a copy whose vanilla tool or food data was taken off gets it back within a second in a
  player's hand, with its wear unchanged; making your own invention again charges
  the whole cost, adds no page, sends no notice and gives an equal copy; the name field's take
  count rises on each take.
- **Thrown and ranged (1c):** a throw needs 10 ticks; the shot hits for the damage number and
  sticks; only the thrower picks it up; it does not despawn; a copy on its last use is not thrown;
  Loyalty returns it; a release fires one plain shot that hits for exactly the damage number and
  vanishes, at the slowest, the starting and the fastest shot speed; a plain shot with Sharpness
  hits for the damage number plus Sharpness's bonus at each of those speeds; Multishot, Power,
  Punch and Flame act, and every remaining row of §5.8 has its test; a plain shot with Piercing
  II hurts three entities in a line once each and stops in the third; Piercing adds nothing to a
  thrown shot; a plain shot that
  is deflected or stops drops no item and cannot be picked up, and a shot in flight saves and
  loads without a logged problem; a thrown copy stays its thrower's while they are offline; a thrown shot
  from a player with unlimited materials despawns and the copy stays in hand; the last use of a
  ranged copy fires and then breaks it; the special ammo items are refused as ammo until 1d.
- **Special ammo (1d):** one test per ammo for its effect on an entity and on a block; TNT with
  block breaking on and off; the boom through a wall, sparing the shooter; a fang sparing the
  shooter's ally; water evaporating in the Nether and refused under spawn protection; TNT
  breaking nothing and a spawn egg spawning nothing
  under spawn protection; TNT doing nothing with `tnt_explodes` off and never passing
  `maxExplosionPower`; a denied egg flying as plain ammo; the boom's push, and Multishot adding
  nothing to it; Piercing adding nothing to a special shot; a fang for a target one block up and
  none for a target four blocks up; a special shot whose shooter has left; with `pvp` off, a
  Harming shot and a Wither-rose shot doing nothing to a player while a Healing shot still heals;
  a Harming kill credited to the shooter; TNT breaking nothing, water not placed and an egg
  spawning nothing for a shooter in adventure mode.
- **The Book, `help` and `give` (1e):** using the Book sends the three packets in order, the
  first carrying the right pages for volumes 1 and 2, and leaves the server's stack unchanged;
  sneaking turns the volume and wraps; a Book turned to a vanished volume opens the last; a
  volume counts only the pages this world understands; the front page, "and %s more" and "No
  inventions yet." appear when they should; `give` hands out a copy equal to the table's, fails
  on an unknown name and works with a quoted one.
- **The owner (1f):** `remove` is refused for an operator who is not the owner, asks the console for `confirm`, and
  with `confirm` removes the page and frees the name; a `bookOwner` who is not an operator can
  run `remove` and `remove-by` and cannot run `give`; a player who is neither is not offered
  them (the single-player host with cheats off cannot be made in a GameTest, so that case is on
  the playtest list); the custom click handler refuses a player
  who is not the owner, and removes nothing when the page's id is gone; `remove-by` removes one
  inventor's pages and no others, and for a name that goes with two UUIDs removes nothing and
  lists both; `remove` reaches a page this world cannot understand; `/execute as <owner>`, a
  function and a command block are all refused.

### 13.3 Architecture, client loading

`ArchitectureTest`'s new purity test (§10.3). `SpellAssetsTest` checks lang keys for spells only
today; it gains a check that every line this spec shows a player has its lang key.
`./gradlew runData` loads the client classes; as
`CLAUDE.md` says, it constructs no renderer, model or screen, so it proves nothing about how they
look.

### 13.4 Playtest checklist additions (Will)

New section "Inventing Table (part 1)" in `docs/playtest-checklist.md`:

- The table's look, and its screen at GUI scales 1 to 4 and in a small window: every tab fits and
  reads.
- The cost turns red, the reason line reads well, and the search narrows the enchantment list.
- The marks on fitting enchantments match §4.3's reference items, and nothing in §5.8's "does
  nothing" table is marked.
- A copy looks like its shape part with its power part laid over it, in the hand, in a slot, on
  the ground and in an item frame; the tooltip reads well. If the overlay looks poor, say so:
  §4.2 names the next thing to try.
- Two different inventions in neighboring slots look different.
- A join, a respawn and a trip through a portal each leave the creative tab showing the book.
- Eating, throwing and firing animations look right; a shot points along its flight.
- Each special ammo looks and sounds right.
- A new invention appears in Tools & Utilities with the creative screen open and with it closed,
  and a removed one disappears.
- The Book of Inventions opens on the right volume the first time, not the one before; its pages
  read well and stay readable while the book is open; the Book in the hotbar looks the same
  after closing it; the volume name changes; the pop-up
  reads well and its Yes removes the page.
- The challenge toast shows on the first invention.
- In a single-player world with cheats off, `/inventions remove` is offered and works for the
  host; a LAN guest who is not an operator is not offered it, and no guest can join under the host's name.

## 14. Docs to update

`README.md` (the Inventing Table, in plain words); `CLAUDE.md` (the packet rule, the pure core
list); `docs/api-notes.md` (§12); `docs/playtest-checklist.md` (§13.4);
`docs/mutation-testing.md`; in step 1d, the Evoking functional spec (a paragraph for a fang
raised by a shot, §6.4) and the `Functional spec §…` comment on the new `Fangs` method. The
kids' guide, [`inventing-table-kids-guide.md`](inventing-table-kids-guide.md), is the short, easy
version of this spec; it changes whenever this spec changes what a player sees, and drops its
"not in the game yet" line when part 1 is playable.

## 15. Not built in part 1

Recipes, the recipe book and knowledge books; command lines and their diamond price; invented
blocks; armor; villager trades; animations. Drawing new pictures: every look is built from item
models that already exist. Any clientbound packet of the mod's own. Any Mixin. Editing an
invention after it is made. A "needs ammo" setting (asked about, then dropped: durability is the
only ammo). Special parts for melee, thrown, tool and food inventions. Sharing the book between
computers. A setting to give each world its own book. A minimum price or a wait between
inventions (the per-player limit does that job). Settings for the prices, and a switch for each
special ammo. Drawing the power part smaller or to one side. Renaming a copy.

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
| Where a number stops | No limit on steps; a ceiling where Minecraft itself stops (§3.3) | "No limit" was Liam's choice, and the first draft's cap of 20 steps reversed it. A free inventor still needs some end: Minecraft stops attack damage at 2,048, and the other ceilings follow that pattern. |
| Attack speed on a tool or thrown copy | The power part's, not raisable | Their numbers are mining speed and shot speed. |
| A tool takes 1 durability per hit | Not vanilla's 2 | "One use" is one of anything. |
| A stuck thrown copy never despawns | Kept forever, and its thrower's even while they are offline | A copy is unique and costly; an arrow's one minute would lose it, and a trident's rule would let anyone take it. A shot thrown with unlimited materials does despawn. |
| Loyalty returns a thrown copy | Built | It is the enchantment marked for thrown. |
| Enchantment marks | By a reference item per kind | Uses Minecraft's own lists, so modded enchantments are marked too. |
| A shift-click moves ten levels | Added | Level 255 would otherwise be 255 clicks. |
| Wither rose | Wither I for 10 seconds | Minecraft has no wither potion. Touching the flower gives 2 seconds; 10 makes a shot worth firing. |
| Potions | Every item with potion contents, on a direct hit only | "Gives the bottle's effects to whatever it hits" was approved; a splash radius was not asked for. |
| The boom hits everything on its line but the shooter | Allies included | The Warden's boom hurts one target; a shot has none to choose, so the line hurts every living thing on it and cannot tell friends apart. |
| A shot's hit is written after the trident's, not the arrow's | One hit for thrown and plain shots; a few lines of the mod's own for Piercing | An arrow multiplies its whole damage, enchantment bonus included, by its speed and rounds up: Sharpness V on the fastest shot would add 30, not 3, and a hit could come out one too high. An earlier draft bent the arrow's arithmetic to fit; using the trident's is simpler and exact. |
| No critical shots | Added | A critical arrow adds a random amount, and "the damage number" would stop being true. |
| With `pvp` off, a potion or Wither-rose shot | Leaves out the harmful effects, still gives the helpful ones | Evoking's rule is that nothing of yours hurts a player you may not hurt. Liam asked for healing and regeneration shots, and those should still reach a friend. |
| "Could build there" also asks the game mode | Added | Spawn protection exists only on a dedicated server. Without the game-mode test, an adventure-mode player on a map could blast and flood what vanilla forbids them to touch. |
| The owner can remove without being an operator | `remove` and `remove-by` are shown to operators and to the owner | A single-player host with cheats off is the owner and not an operator; hidden commands would have locked them out. |
| A remote console (RCON) | Not the owner | Only the real console is; `bookOwner` covers anyone else. |
| Fangs have no damage number | Always 6 | Vanilla fixes a fang's damage. |
| Water needs `mayInteract` | Added | Spawn protection should hold. |
| Switching one special ammo off | Not possible | An earlier draft had a setting that made a switched-off ammo plain. Turning it back on would change what a bow that already exists does, and nobody asked for it. The limits that matter are their own settings (§9). |
| The three prices | Fixed numbers, not settings | Liam's idea gives them. An earlier draft made each a setting, and the durability field's range then depended on one. |
| Blocks count as 9, with change | Added | The doubling price outgrows loose emeralds after eleven steps. |
| An operator in survival is free | Liam's rule | Stated; listed here because it differs from vanilla, where only creative mode is free. |
| The challenge has a parent | A root advancement for owning the table | An advancement tab needs a root, and the mod has none. |
| The challenge gives 50 XP | Added | Vanilla challenges give XP. |
| Unbuilt tabs | Not drawn | The sketch showed them faded; a tab that does nothing is clutter. |
| Names in commands are quoted | `"Sword Slinger"` | A name can hold spaces, and `confirm` must be told apart from the name. |
| The pop-up's Yes is a custom action | Not a command | Avoids the client's second warning screen. |
| The dedicated server's owner | The console, plus `bookOwner` as a UUID | Every operator is owner-level by default there (`DedicatedServerProperties.java:91`), so the level cannot pick one person. A name can be renamed or faked. |
| The file is locked and reread on change | Added | Two games on one folder would otherwise erase each other's pages. |
| The store checks the name and the room again as it saves | Added | A game's view of a shared file can be old; only a check made under the lock is sure. |
| A page has a cover in plain text | Id, name, inventor | So a page from another world's mods still holds its name and counts, and can be removed, when its body cannot be understood. |
| A busy file is not a broken file | Retried, then the last book is kept | Otherwise an antivirus scan at the wrong instant would set the whole book aside and start an empty one. |
| The file has a format version | A newer file is never written or renamed | An older Spellcraft on the same folder would otherwise treat the book as broken. |
| A folder on a network drive | Not supported | File locks cannot be trusted there. |
| Making your own invention again | Allowed, at the whole cost, with no new page | The book is saved at once and the world later, so a crash can leave a page with no copy. It is also how a paying player gets a second copy without filling the book with "Sunblade 2". The alternative is to leave lost copies to the owner and `/inventions give`. |
| The name is cleared after a take | Added | Once making it again is allowed, a second click would otherwise buy a second copy by accident. |
| A page records the value each number came to | Not only the steps | A Minecraft update or a mod can change what a part gives; an invention should not change under its owner, or differ between two worlds on one host. |
| A description is read whole or not at all | Unknown id: blank in this world, untouched on the stack | Half an invention is worse than none, and vanilla would otherwise drop the description for good. |
| The description wins over the vanilla data | Checked once a second in the hand | Vanilla drops what it cannot read when a stack loads; this puts a paid-for enchantment back when its datapack returns. |
| Two names that look the same are the same | Compared after Unicode normalizing and case folding | Names are handles in commands, in a book every world shares. |
| `remove-by` and a name with two UUIDs | Removes nothing, lists them, asks for a UUID | Accounts get renamed, and offline play gives the same person another UUID. |
| The time on a page | Not recorded | Nothing would read it. The order of the book is the order of the file. |
| The table and the Book in the creative inventory | Functional Blocks; Tools & Utilities | Nobody said; every other item of the mod is in a tab. |
| A shot and Evoking's Evader ward | Deflected like any projectile | An invention should not be a way round a ward. |
| The book's limit | 1,000, at most 2,000 | Keeps the join-time sync inside the 1 MiB budget this spec sets (§8.3). |
| A page shows five enchantments | Then "and %s more" | A book page holds 14 lines. |
| The look | Both parts at full size, one over the other | An item model cannot shrink a layer it added. The first draft's half-size picture in the corner could not be built as written. |
| A player's own limit | 50 pages; free inventors exempt | Review finding: one player could fill the shared book with inventions made of dirt. |
| `remove-by` | Added | Cleaning up after one player should be one command. |
| Boss spawn eggs | The Wither and the Ender Dragon denied by default, by mob and not by egg item; the Warden allowed | Otherwise a bow could fire Withers. The config can allow them, or deny more. |
| The strongest explosion | 16 by default | Four times a block of TNT. Larger blasts stall a server. |
| TNT, eggs and water ask "could build there" | Added | Spawn protection and the game mode should hold for all three. |
| A copy is refused by the anvil, the grindstone and the crafting grid | Added | Vanilla would merge two copies and so give durability away, and a grindstone would take a copy's enchantments off and pay their XP back. It also means a copy cannot be renamed. |
| The result slot only shows | A button does the taking | A vanilla slot cannot refuse a take after the fact, and creative players can clone what one shows. |
| A potion part | The named potion only | A made-up effect list has no size limit. |
| Pages have ids | A random UUID each | A name can be freed and taken again; an id cannot. Part 2's recipes will want it too. |
| The Book's author line | "Many inventors" | The book screen always shows one. |
| The Book's pages | Sent to the client around the open packet; never on the real stack | So a Book in a chest does not carry a hundred stale pages, and nothing has to be taken off later. |
| The packet's registrar | Its own, version "1" | Leaves Evoking's untouched. |
| Six build steps | 1a to 1f (§1.2) | The first draft had four, and its first step held half the feature. Smaller steps are easier to build and to review. |
| What a step leaves off | Three kinds and no enchantments after 1a; special ammo refused until 1d | Pages are permanent, so nothing half-built may reach them. |
| Removing a page exists from step 1a | The console and the host, with `confirm` | Pages are permanent and shared, so the first build that can make one must be able to take one out. |
| Kept although nobody asked: the marks on fitting enchantments, Loyalty's return, the root advancement | Kept | A review suggested cutting each. The marks stop a player paying XP for an enchantment that does nothing on that kind; a thrown thing that does not come back with Loyalty would surprise; the root advancement is one small file. Any of them can go. |
| Draft's first kind | Melee | It is the simplest kind and exists from step 1a. |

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
| When an invention is made | Everyone sees "<player> invented the <name>!"; it goes into Tools & Utilities; the inventor's first one completes the challenge "Making something new" |
| The book | A real item, The Book of Inventions, with further volumes; shared by all of a host's worlds; `/inventions give`; a help paragraph |
| Removing a page | Only the server's owner, after an "Are you sure?" pop-up |
