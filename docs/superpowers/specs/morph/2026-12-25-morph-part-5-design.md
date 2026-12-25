# Spellcraft: Morph, Part 5 "info page" (design)

**Date:** 2026-12-25
**Status:** design approved in conversation; waiting for Will's review of this file; no plan yet.
Build only after Part 4 has merged.
**Target:** Minecraft Java 26.4.1, NeoForge 26.4.1.5-beta, Java 25, ModDevGradle
**Amends:** [`2026-11-13-morph-core-design.md`](2026-11-13-morph-core-design.md) ("the core spec"). This is its build
step 5 (§16): §4.11, all of §5, and the rank item of §4.4. It changes §5.4 (no rare list), §5.6 (clickable, and what a
cousin is), §5.7 (how many notes), §5.8 (where the lists live) and §14 (Config). A bare § number is a
paragraph of the core spec; "D7" is a decision of this file. Where the two disagree, this file wins. The build
updates the core spec's paragraphs to match.

## Summary

Right-click a mob in the Morph Library and a page about it opens. For a mob you have, the page shows a turning picture,
whether it is friendly, its name tag, hearts, rank and owner, where it spawns, and its relatives. For a mob you do not
have, it shows a black shape and hints with missing letters. Click a relative to open its page. Each mob you have
also shows its rank as a small item in the library grid.

Most facts come from the game itself. The rest (some ranks, some types, notes on where a mob comes from, and the
relatives) come from one data file inside the mod, which a datapack can change.

Not in this part: anything a mob can do. The page has an Abilities window that says "Coming soon" until piece 2.

## Key terms

| Term | Meaning |
|---|---|
| **Kind** | A type of mob, such as "wolf". The library holds at most one mob of each kind. |
| **Entry** | What the library keeps of a collected mob: its look, name tag and owner. |
| **Rank** | One of five grades for a kind: Basic, Nonbasic, Good, Great, CRAZY. |
| **Score** | A number worked out from a kind's health and attack. It decides the rank of a kind with no rank set by hand. |
| **Hint** | A fact with some letters replaced by question marks, shown for a kind the player does not have. |
| **Family** | A named group of kinds, such as "zombies". The others in a kind's family are its cousins. |
| **Mob facts** | The data file with what is set by hand for each kind (section 5). |
| **Data map** | NeoForge's way to attach data from JSON files to kinds. It merges datapacks and sends the result to every player. |
| **Spawn list** | Minecraft's own list of which mobs appear naturally in a biome or a structure. |
| **Spawn note** | A short text that replaces "Spawns in" for a kind that is in no spawn list, such as "Built by a player". |

## 1. Scope

**In:** the info page, hints, ranks and their items, types, spawn places and notes, the family tree.

**Out:** abilities (piece 2); a page for Yourself; a page opened from anywhere but the library or another page; a config
list for ranks (D3).

## 2. What the player sees

**2.1 Opening.** Right-clicking any kind's square opens its page, whether or not the player has the kind. Right-clicking
Yourself does nothing. The page is drawn over the library and does not pause the game.

**2.2 Leaving.** Back returns to the page the player came from, or to the library from the first page. Escape does the
same. M closes the page and the library. The library keeps its search text and scroll position.

**2.3 The page of a kind the player has.**

| Line | Shows |
|---|---|
| Title | The kind's name |
| Picture | The entry's exact mob, slowly turning; its spawn egg if it cannot be drawn |
| Type | Friendly, Neutral, Hostile or Boss (section 3.2) |
| Name | The name tag, or "No name" |
| Hearts | The entry's full health in hearts, the same number as the grid's label |
| Rank | The rank's name and its item: leather, gold ingot, emerald, diamond, netherite ingot |
| Owner | The owner's name, or "Nobody" |
| Spawns in | The dimensions, or the spawn note (section 4) |
| Family tree | Up to four rows: Summons, Turns into, Cousins, Rides. An empty row is not shown |
| Abilities | A window with the words "Coming soon" |

**2.4 The page of a kind the player does not have.** The title, Name, Hearts, Rank and Owner show "???", and Rank has no
item. The picture is the black shape, turning; if it cannot be drawn the box stays empty, because the egg's colors would
give the kind away. Type and Spawns in show hints (section 3.3). The family tree is shown as in 2.5.

**2.5 Family pictures.** Each relative is a small square like the grid's: blue with its picture when the player has it,
dark with a black shape when not. Pointing at one shows its name, or "???". Left-clicking one opens its page. A row shows
at most five pictures. When there are more, the fifth place shows "+3" (the number left), and pointing at it lists the
names, with "???" for kinds the player does not have.

**2.6 Rank items in the grid.** Each kind the player has shows its rank's item, half size, in the bottom right corner of
its square. A kind the player does not have, and Yourself, show none.

**2.7 While the page is open** and the library changes (the player collects the kind with a command, for example), the
page updates in place.

**2.8 Layout.** One page, 248 by 222 pixels, so it fits Minecraft's smallest scaled screen, 320 by 240
(`Window.BASE_WIDTH`, `BASE_HEIGHT`).

| Area | Place inside the panel |
|---|---|
| Title | Top, 7 down |
| Picture | 72 square, at the left, 20 down |
| Type, Name, Hearts, Rank, Owner | Right of the picture, 5 lines of 14 |
| Spawns in | Full width, 96 down, at most 2 lines of 10 |
| Family tree | Left, 118 down, up to 4 rows of 20: a label of 56, then 5 squares of 18 |
| Abilities | Right of the family tree, 76 wide, 80 high |
| Back | Bottom, 200 down, 60 by 18 |

A text that is too long for its place is cut with "...", and pointing at it shows all of it.

## 3. Rank, type and hints

**3.1 Rank.** A rank set by hand in the mob facts wins. Otherwise the score decides: the kind's default full health plus
four times its default attack damage (0 when the kind has no attack damage). Under 20 is Basic, under 40 Nonbasic, under
80 Good, under 200 Great, 200 and over CRAZY. The score uses the kind's defaults, not the entry's mob, so every player
sees one rank for a kind. There is no rare list (D2).

The four limits are the server config `morph.rankLimits`, default `[20, 40, 80, 200]`. Limits that are not four rising
numbers are replaced by the defaults, with one log warning.

**3.2 Type.** The first rule that fits decides:

1. A type set by hand in the mob facts.
2. Boss, for a kind in NeoForge's `c:bosses` tag (the ender dragon and the wither).
3. Neutral, when the mob's class is a `NeutralMob` (bee, enderman, iron golem, polar bear, wolf, zombified piglin).
4. Hostile, when its class is an `Enemy`.
5. Friendly.

Rules 3 and 4 need a mob to look at; the page's picture already has one. When it cannot be built, the kind's spawn
category decides instead: monster is Hostile, anything else Friendly. "Neutral" means the mob fights a player only when
the player starts it. The hand list marks the kinds whose class does not say so.

**3.3 Hints.** A hint keeps the length, spaces and punctuation of the text, and never hides the first letter. Of the
text's letters it hides half, rounded down. Which ones depends only on the kind's id, the line and the number of letters,
so a page shows the same hint every time and in every session. "Hostile" can become "H?s?i?e". For "Overworld, Nether"
the whole text is one hint. A spawn note is hidden the same way.

## 4. Spawns in

**4.1** A spawn note in the mob facts replaces everything below.

**4.2** Otherwise the server works out, for each dimension, which kinds its spawn lists name:

- the natural spawn list of every biome the dimension's generator can place. In 26.4 this list is the environment
  attribute `NATURAL_MOB_SPAWNS`: the dimension type's value, changed by the biome's. The biome's is read with
  `Biome.getModifiedEnvironmentAttributes()`, so NeoForge biome modifiers count;
- the spawn overrides of every structure the dimension can generate (a wither skeleton is only in the fortress's list).

**4.3** The dimensions are listed in the order Overworld, Nether, The End, then others by id. A dimension of another mod
shows its translated name if it has one, else its id's path in plain words ("deep_dark" is "Deep Dark").

**4.4** A kind with neither a note nor a dimension shows "Unknown". No vanilla kind may end up there (section 8).

**4.5 Sending it.** `MorphSpawns` is one server-to-client payload, allowed by §15: spawn lists live only on the server.
It holds, for each dimension, the ids of the kinds that spawn there. It goes to each player once, at login: `/reload`
does not change biomes, structures or dimensions. The server works the lists out at the first login and keeps them until
it stops. The payload holds at most 256 dimensions and 4096 kinds in each; more are left out
with a log warning. `MorphNetwork`'s version becomes "3". The client forgets the lists on leaving a server.

**4.6 Limits.** Not covered: spawns another mod adds in code while the game runs (NeoForge's potential-spawns event),
spawn lists that change with the time of day, and spawner blocks. Such a kind needs a spawn note.

## 5. The mob facts

**5.1** One data map on kinds, `spellcraft:morph_facts`, in
`data/spellcraft/data_maps/entity_type/morph_facts.json`. NeoForge sends it to the players. It is not a mandatory map, so
it never refuses a connection by itself. Every field is optional:

| Field | Holds |
|---|---|
| `rank` | `basic`, `nonbasic`, `good`, `great` or `crazy` |
| `type` | `friendly`, `neutral`, `hostile` or `boss` |
| `spawn_note` | A text, or a translation key as `{"translate": "..."}` (the shipped notes use keys) |
| `family` | The family's id. Kinds with the same id are cousins |
| `summons`, `turns_into`, `rides` | Lists of kind ids |

```json
{
  "values": {
    "minecraft:zombie": {
      "family": "spellcraft:zombies",
      "turns_into": ["minecraft:drowned", "minecraft:frostbite"],
      "rides": ["minecraft:chicken", "minecraft:zombie_horse"]
    }
  }
}
```

**5.2 Datapacks.** A datapack's file with the same path is merged field by field: a field it gives wins, and a field it
leaves out keeps the mod's value. So a pack that only sets the ghast's rank keeps the ghast's family. An empty list
clears a row. This needs a merger of our own, because the default one replaces a kind's whole entry.

**5.3 Unknown kinds.** Relatives are kept as ids and looked up when a page is drawn. An id that names no kind, or a kind
that cannot be collected, is skipped, with one log warning for each id. A kind never appears in its own Cousins row.

**5.4 Order.** Summons, Turns into and Rides keep the order of the file. Cousins are A to Z by name.

## 6. The shipped facts

A kind that is not in these tables has no facts set by hand. Ids are without `minecraft:`.

### 6.1 Ranks

| Rank | Kinds |
|---|---|
| Basic | frog |
| Nonbasic | horse, donkey, mule, llama, trader_llama, mooshroom, skeleton_horse, sniffer |
| Good | ghast, creaking, creeper, shulker, witch, wither_skeleton, phantom, vex, axolotl, allay, happy_ghast |
| Great | evoker |
| CRAZY | ender_dragon, wither |

The dragon and the wither reach CRAZY by score too. They are listed so that changed limits cannot lower them (§5.4).

### 6.2 Types

Neutral: spider, cave_spider, piglin, goat, llama, trader_llama, dolphin, panda, nautilus, zombie_nautilus.

A spider hunts players in the dark, and a piglin attacks a player who wears no gold. Both are called Neutral because
there is a common case in which they leave the player alone.

### 6.3 Spawn notes

These 33 kinds are in no spawn list of 26.4.1.

| Kind | Note |
|---|---|
| allay | Outposts and mansions |
| bee | Bee nests |
| breeze | Trial chambers |
| camel_husk | Deserts, ridden by a husk |
| copper_golem | Built by a player |
| creaking | Pale gardens, at night |
| elder_guardian | Ocean monuments |
| ender_dragon | The End's main island |
| endermite | Thrown ender pearls |
| evoker | Mansions and raids |
| giant | Only by command |
| happy_ghast | Grows from a dried ghast |
| illusioner | Only by command |
| iron_golem | Villages, or built by a player |
| mule | Bred from a horse and a donkey |
| phantom | The night sky, if you do not sleep |
| piglin_brute | Bastions |
| ravager | Raids |
| shulker | End cities |
| silverfish | Strongholds and infested stone |
| skeleton_horse | Thunderstorms |
| sniffer | Hatches from a sniffer egg |
| snow_golem | Built by a player |
| tadpole | Hatches from frogspawn |
| trader_llama | With a wandering trader |
| vex | Summoned by an evoker |
| villager | Villages |
| vindicator | Mansions and raids |
| wandering_trader | Visits players |
| warden | The deep dark, if you are too loud |
| wither | Built by a player |
| zoglin | A hoglin that left the Nether |
| zombie_nautilus | Oceans, ridden by a drowned |

### 6.4 Families

| Family | Kinds |
|---|---|
| zombies | zombie, husk, drowned, zombie_villager, frostbite |
| skeletons | skeleton, stray, bogged, parched, wither_skeleton |
| piglins | piglin, piglin_brute, zombified_piglin |
| hoglins | hoglin, zoglin |
| illagers | evoker, vindicator, pillager, illusioner |
| spiders | spider, cave_spider |
| cubes | slime, magma_cube, sulfur_cube |
| ghasts | ghast, happy_ghast |
| guardians | guardian, elder_guardian |
| golems | iron_golem, snow_golem, copper_golem |
| horses | horse, donkey, mule, skeleton_horse, zombie_horse |
| camels | camel, camel_husk |
| llamas | llama, trader_llama |
| cows | cow, mooshroom |
| cats | cat, ocelot |
| dogs | wolf, fox |
| bears | polar_bear, panda |
| fish | cod, salmon, tropical_fish, pufferfish |
| squids | squid, glow_squid |
| nautiluses | nautilus, zombie_nautilus |
| traders | villager, wandering_trader |

### 6.5 Summons, Turns into, Rides

| Kind | Row | Relatives |
|---|---|---|
| evoker | Summons | vex |
| zombie | Turns into | drowned, frostbite |
| husk | Turns into | zombie |
| drowned | Turns into | zombie |
| frostbite | Turns into | zombie |
| zombie_villager | Turns into | villager |
| villager | Turns into | zombie_villager, witch |
| skeleton | Turns into | stray |
| pig | Turns into | zombified_piglin |
| piglin | Turns into | zombified_piglin |
| piglin_brute | Turns into | zombified_piglin |
| hoglin | Turns into | zoglin |
| mooshroom | Turns into | cow |
| tadpole | Turns into | frog |
| zombie | Rides | chicken, zombie_horse |
| husk | Rides | chicken, camel_husk |
| drowned | Rides | chicken, zombie_nautilus |
| zombie_villager | Rides | chicken |
| frostbite | Rides | chicken |
| zombified_piglin | Rides | chicken, strider |
| skeleton | Rides | skeleton_horse, spider |
| parched | Rides | camel_husk |
| piglin | Rides | hoglin |
| pillager | Rides | ravager |
| vindicator | Rides | ravager |
| evoker | Rides | ravager |

"Rides" lists what the kind rides, not who rides it, so the chicken's page has no such row.

## 7. How to build it

| Unit | Package | Job |
|---|---|---|
| `MorphRank`, `MorphType` | `spell.rules` (pure core) | The five ranks and the score rule (3.1); the four types and the order of the rules (3.2) |
| `MorphHints` | `spell.rules` | The hint of a text (3.3) |
| `MorphPages` | `spell.rules` | The page history (2.2), which pictures a row shows (2.5) |
| `MorphFacts` | `morph` | The data map: its codec, merger, registration, and the lookups of 5.3 and 5.4 |
| `MorphSpawns` | `morph` | Works out the spawn dimensions; the payload |
| `MorphInfoScreen` | `client.morph` | The page. Reads the library copy, the facts, the spawn lists and the config; decides nothing |
| `ClientMorphSpawns` | `client.morph` | The spawn lists as last sent |
| `MorphLibraryScreen` (grows) | `client.morph` | The right-click and the rank items |
| `MobPictures` (grows) | `client.morph` | A turning picture as a black shape |

- **The page is one screen layer** over the library, as the confirm box is. The history lives inside it, so following ten
  relatives does not stack ten screens. Like the confirm box it draws no blur of its own, because a frame allows one.
- **The history** is a list of kinds. Opening the page already shown does nothing.
- **M** must work on the page as in the library: it closes every layer.
- **Letters** in hints are Unicode letters, taken as whole code points, so names in other languages are not broken. The
  choice of letters uses a small mixing function written here, not `Random` or `hashCode`, whose results are not ours.
- **Rank items over pictures.** The grid's mobs are drawn as pictures in pictures. The plan first checks that an item
  drawn after one lands on top of it.
- **No new Mixin.** The only new packet is `MorphSpawns`. `CLAUDE.md`'s packet rule changes to five packets and names it.

## 8. Errors and tests

| Risk | Handling |
|---|---|
| A mistake in a datapack's facts file (a misspelled rank, broken JSON) | NeoForge logs an error and skips that whole file (`DataMapLoader`); the mod's own facts still apply |
| The mod's own facts file has a mistake | The GameTest of the shipped facts fails, so it cannot be released |
| A kind's mob cannot be built or drawn | The spawn egg when owned, an empty box when not; the other lines still show |
| The spawn lists have not arrived | "Spawns in" shows "Unknown" until they do |
| Working out the spawn lists throws for one dimension | That dimension is left out with a log warning; a login never fails |
| The client has no channel for the payload | Nothing is sent, as `sendLibrary` does |

**Unit tests and properties (pure core).** Every score limit from both sides; a hand rank wins; bad limits fall back. The
type rules in order. Hints: same input, same hint; first letter kept; half hidden, rounded down; length, spaces and
punctuation kept; one-letter and empty texts; letters outside the basic plane. History: back from each depth, the same
page twice. A row of 0, 5, 6 and 20 relatives.

**GameTests.** The shipped facts: every id names a collectable kind; every collectable vanilla kind has a spawn dimension
or a note; no kind has both; the 33 noted kinds are exactly those without a spawn list. This fails when a
Minecraft update adds a kind, which is its purpose. Ranks and types of a sample from each rule. Spawns: a cow is in the Overworld, a ghast in the
Nether, an enderman in all three, a wither skeleton in the Nether through its structure. The merger: a field given, left
out, and an empty list. The payload's round trip and its caps.

GameTests run in their own world. If its dimensions cannot place vanilla's biomes, the spawn tests work from the
registries through the same code; the plan checks this first.

**`runData`** loads the new client classes. It draws nothing.

**Pictures.** `./gradlew runPictures` gets scenes of the page: a kind the player has, one the player does not have, the
zombie's (the fullest tree), and the grid with rank items, all at the smallest screen size.

**Playtest (Will).** The page's look and size; hints that are fun and not too easy; every rank and note reads right;
clicking through relatives and back; the rank items at a glance. Core §20 left one item for this part: on a dedicated
server, changed `rankLimits` reach the player's screen.

## 9. Decisions

1. **D1. One page.** Everything at once, so the dark relatives are seen. Two pages were weighed: more room, but the family
   tree is easy to miss. If abilities need more room in piece 2, they get their own page then.
2. **D2. One hand-set list, no rare list.** A rank set by hand does what the rare list did. Two lists would leave a
   question of which one wins. The six rare kinds (mooshroom, skeleton horse, sniffer, axolotl, allay, happy ghast) are
   in 6.1.
3. **D3. The facts are a data map, not config.** NeoForge writes a config list into `config/spellcraft-synced.toml` on
   the first run, and that copy then wins over every later version of the mod, so fixes and new kinds would not arrive.
   The cost: changing a rank for oneself takes a small datapack. A config line for ranks was weighed and left out: it is a
   second place to look, and easy to add later.
4. **D4. Families instead of cousin lists.** Cousins then always match in both directions, and a new kind joins with one
   line.
5. **D5. The rank comes from the kind, the hearts from the entry's mob.** Two horses can differ in hearts but not in rank.

## 10. Delivery

- Branch from `main` after Part 4 (pull request 29) has merged. This file's own branch is stacked on Part 4's.
- `docs/api-notes.md` gets a section with each hook used; `docs/mutation-testing.md` a row after a `pitest` run;
  `docs/playtest-checklist.md` a section "Morph (Part 5: info page)"; the README and the kids' guide the page; the core
  spec the changed paragraphs and a §24 "Step 5 notes".
- Language keys for every text above, the notes included.
- Code cites `Morph spec §5.4` for core paragraphs and `Morph Part 5 spec 3.3` for this file.
