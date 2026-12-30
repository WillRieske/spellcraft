# Spellcraft: Morph, Part 5 "info page" (design)

**Date:** 2026-12-25
**Status:** implemented 2026-12-26 via `2026-12-25-morph-part-5.md`
**Target:** Minecraft Java 26.4.1, NeoForge 26.4.1.5-beta, Java 25, ModDevGradle
**Amends:** [`2026-11-13-morph-core-design.md`](2026-11-13-morph-core-design.md) ("the core spec"). This is its build
step 5 (§16): §4.11, all of §5, and the rank item of §4.4. It changes:

- §5.1 (Hearts is the entry's, not the kind's), §5.2 (a relative the player has shows its picture), §5.4 (no rare list),
  §5.6 (clickable; what a cousin is), §5.7 (how many notes), §5.8 (where the lists live);
- §11 (the units), §14 (Config), §15 (the shape and name of `MorphSpawnsPayload`; the notes are not config), §17 (no
  config list names
  kinds), §18 (no rare boost), and the glossary's "Hint" (a hint can be a whole text).

A bare § number is a paragraph of the core spec; "D7" is a decision of this file. Where the two disagree, this file wins.
The build updates the core spec's paragraphs to match. Build only after Part 4 has merged.

## Summary

Right-click a mob in the Morph Library and a page about it opens. For a mob you have, the page shows a turning picture,
whether it is friendly, its name tag, hearts, rank and owner, where it spawns, and its relatives. For a mob you do not
have, it shows a black shape and hints with missing letters. Click a relative to open its page. Each mob you have
also shows its rank as a small item in the library grid.

Most facts come from the game itself. The rest (some ranks, some types, notes on where a mob comes from, and the
relatives) come from one data file inside the mod, which a datapack can change.

Not in this part: anything a mob can do. The page has an Abilities window that says "Coming soon" until piece 2. *Since Morph Movement (piece 2 part 1) only a kind the player does not have still says it; see the Abilities row in section 2.3.*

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
same. The second click of a double-click on Back
does nothing. M closes the page and the library. The library keeps its search text and scroll position.

**2.3 The page of a kind the player has.**

| Line | Shows |
|---|---|
| Title | The kind's name |
| Picture | The entry's exact mob, slowly turning; its spawn egg if it cannot be drawn |
| Type | Friendly, Neutral, Hostile or Boss (section 3.2) |
| Name | The name tag, or "No name" |
| Hearts | The entry's full health in hearts, as the grid's label shows it. If the mob cannot be built (a monster on Peaceful), the kind's default full health |
| Rank | The rank's name and its item: leather, gold ingot, emerald, diamond, netherite ingot |
| Owner | The owner's name, or "Nobody" |
| Spawns in | The dimensions, or the spawn note (section 4) |
| Family tree | Up to four rows: Summons, Turns into, Cousins, Rides. An empty row is not shown |
| Abilities | A window with the words "Coming soon" in Part 5. Since Morph Movement it shows "Flies" or "Swims" for a kind the player has, the flying-style button for a flying kind, and "More coming soon"; a kind the player does not have still shows "Coming soon" (Morph Movement spec §3.3, §3.4) |

**2.4 The page of a kind the player does not have.** The title, Name, Hearts, Rank and Owner show "???", and Rank has no
item. The picture is the black shape, turning, in a dark box; if it cannot be drawn the box stays empty, because the
egg's colors would
give the kind away. Type and Spawns in show hints (section 3.3). The family tree is shown as in 2.5.

**2.5 Family pictures.** Each relative is a small square like the grid's: blue with its picture when the player has it,
dark with a black shape when not. Pointing at one shows its name, or "???". Left-clicking one opens its page. The second
click of a double-click does nothing, because the squares have the same places on every page and it would open a relative
of the relative. A row shows its first five pictures; the longest shipped row has four.

**2.6 Rank items in the grid.** Each kind the player has shows its rank's item, half size, in the bottom right corner of
its square. A kind the player does not have, and Yourself, show none.

**2.7 While the page is open** and the library changes (the player collects the kind with a command, for example), the
page updates in place.

**2.8 Layout.** One page, 248 by 222 pixels, so it fits Minecraft's smallest scaled screen, 320 by 240
(`Window.BASE_WIDTH`, `BASE_HEIGHT`). Only with Force Unicode Font on can a screen be lower; the top of the page then
stays
visible. The narrator reads the page's title.

| Area | Place inside the panel |
|---|---|
| Title | Top, 7 down |
| Picture | 72 square, at the left, 20 down |
| Type, Name, Hearts, Rank, Owner | Right of the picture: four lines of 14, and 16 for Rank, whose item is 16 high |
| Spawns in | Full width, 96 down, at most 2 lines of 10 |
| Family tree | Left, 118 down, no heading, up to 4 rows of 20: a label of 56, then 5 squares of 18 |
| Abilities | Right of the family tree, 76 wide, 80 high |
| Back | Bottom, 200 down, 60 by 18 |

A text that is too long for its place is cut with "...", and pointing at it shows all of it. For a cut hint that is
the whole hint, never the real text.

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
category decides instead: monster is Hostile, anything else Friendly. That happens to every monster on Peaceful, so the
hand list also names the two neutral ones among them (6.2). "Neutral" means the mob fights a player only when
the player starts it. The hand list marks the kinds whose class does not say so.

**3.3 Hints.** A hint keeps the length, spaces and punctuation of the text. It never hides the first letter of the whole
text. Of the text's `n` letters it hides `n / 2`, rounded down. "Hostile" can become "H?s?i?e". "Overworld, The Nether" is
one text with one hint. A spawn note is hidden the same way. The two texts of 4.4 are never hidden.

Which letters are hidden depends only on the kind's id, the line and `n`, so a hint is the same every time and for every
player:

1. The seed is the 64-bit FNV-1a hash of the UTF-8 text `<kind id>|<line>|<n>`. The line is `type` or `spawns`.
2. SplitMix64, started from that seed, gives the random numbers.
3. A partial Fisher-Yates shuffle over the letters after the first picks the `n / 2` letters to hide.
4. In that shuffle, pick `i` (from 0) adds SplitMix64's step to the state, takes the state's output modulo the number of
   letters not yet picked, as unsigned numbers, and swaps the letter at that place among them with the first of them. That
   letter is hidden.

A letter is a Unicode letter, taken as a whole code point, so names in other languages are not broken.

## 4. Spawns in

**4.1** A spawn note in the mob facts replaces everything below.

**4.2** Otherwise the server works out, for each dimension, which kinds its spawn lists name:

- the natural spawn list of every biome the dimension's generator can place. In 26.4 this list is the environment
  attribute `NATURAL_MOB_SPAWNS`: the dimension type's value, changed by the biome's. The biome's is read with
  `Biome.getModifiedEnvironmentAttributes()`, so NeoForge biome modifiers count;
- the spawn overrides of every structure the dimension can generate (a wither skeleton is only in the fortress's list).
  Each structure of a set is checked against the dimension's biomes, because one set can serve several dimensions.

**4.3** The dimensions are listed in the order Overworld, Nether, The End, then others by id. A name is
the translation of `dimension.<namespace>.<path>`, NeoForge's own convention (`ILevelExtension`). NeoForge itself names
the three vanilla dimensions ("Overworld", "The Nether", "The End"), so Spellcraft adds no names. A dimension without a
translation shows its id's path in plain
words ("deep_dark" is "Deep Dark").

**4.4** Until the lists arrive, a kind without a note shows "Unknown". After that, a kind with neither a note nor a
dimension shows "Not in this world": a superflat or one-biome world really has no place for most kinds. In a normal world
no vanilla kind may end up there (section 8).

**4.5 Sending it.** `MorphSpawnsPayload` is one server-to-client payload, allowed by §15: spawn lists live only on the
server.
It holds, for each dimension, the kinds that spawn there, as registry numbers. It goes to each player once, at login:
`/reload`
does not change biomes, structures or dimensions. The server works the lists out at the first login and keeps them until
it stops. A dimension that would take the payload past 512 KiB is left out with a log warning, as
`MorphLibraryPayload.BUDGET_BYTES` does for the library. `MorphNetwork`'s version becomes "3". The client forgets the
lists on leaving a server.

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
clears a row. This needs a merger of our own, because the default one replaces a kind's whole entry. To drop a rank, type,
note or family, a pack gives the kind's entry with NeoForge's `"replace": true` and repeats the fields it keeps.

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

The dragon and the wither reach CRAZY by score too. They are listed so that changed limits cannot lower them (§3.1).

### 6.2 Types

Neutral: spider, cave_spider, piglin, goat, llama, trader_llama, dolphin, panda, nautilus, zombie_nautilus, enderman,
zombified_piglin.

The last two are here only for Peaceful (3.2).

A spider hunts players in the dark, and a piglin attacks a player who wears no gold. Both are called Neutral because
there is a common case in which they leave the player alone.

### 6.3 Spawn notes

These 33 kinds are in no spawn list of 26.4.1.

| Kind | Note |
|---|---|
| allay | Outposts and mansions |
| bee | Bee nests |
| breeze | Trial chambers |
| camel_husk | Deserts, ridden by a husk and a parched |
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

"Rides" lists what the kind rides, not who rides it, so the chicken's page has no such row. A baby strider can ride a
strider; that is left out, because the kind would list itself.

## 7. How to build it

| Unit | Package | Job |
|---|---|---|
| `MorphRank`, `MorphType` | `spell.rules` (pure core) | The five ranks and the score rule (3.1); the four types and the order of the rules (3.2) |
| `MorphHints` | `spell.rules` | The hint of a text (3.3) |
| `MorphDimensions` | `spell.rules` | The order of dimensions and the plain-words name (4.3) |
| `MorphPages` | `spell.rules` | The page history (2.2), the first five of a row (2.5) |
| `MorphFacts` | `morph` | The data map: its codec, merger, registration, and the lookups of 5.3 and 5.4 |
| `MorphSpawns` | `morph` | Works out the spawn dimensions |
| `MorphSpawnsPayload` | `morph` | The payload (4.5) |
| `MorphInfoScreen` | `client.morph` | The page. Reads the library copy, the facts, the spawn lists and the config; decides nothing |
| `ClientMorphSpawns` | `client.morph` | The spawn lists as last sent |
| `MorphLibraryScreen` (grows) | `client.morph` | The right-click and the rank items |
| `MobPictures` (grows) | `client.morph` | A turning picture as a black shape |
| `Scene`, `PictureSession` (grow) | `src/pictures` | Scenes of a screen: its library entries and its size |

- **The page is one screen layer** over the library, as the confirm box is. The history lives inside it, so following ten
  relatives does not stack ten screens. Like the confirm box it draws no blur of its own, because a frame allows one.
- **The history** is a list of kinds. Opening the page already shown does nothing.
- **M** must work on the page as in the library: it closes every layer.
- **Hints** use the mixing functions of 3.3, not `Random` or `hashCode`, whose results are not ours.
- **Rank items** land on top of the mob when they are drawn after it: `GuiRenderState` puts a later item above any picture
  it overlaps, and an item's bounds follow the pose, so half size works.
- **`MorphSpawns` works from its inputs, not from a level:** the dimension type, the biome source and the structures. The
  server passes each level's; the tests pass others (section 8).
- **No new Mixin.** The only new packet is `MorphSpawnsPayload`. `CLAUDE.md`'s packet rule changes to five packets and
  names it, and so does
  its Networking link line.

## 8. Errors and tests

| Risk | Handling |
|---|---|
| A mistake in a datapack's facts file (a misspelled rank, broken JSON) | NeoForge logs an error and skips that whole file (`DataMapLoader`); the mod's own facts still apply |
| The mod's own facts file has a mistake | The GameTests of the shipped facts fail. One reads the JSON file itself, because NeoForge drops a misspelled kind with only a log line and ignores a misspelled field |
| A kind's mob cannot be built or drawn | The spawn egg when owned, an empty box when not; the other lines still show |
| The spawn lists have not arrived | "Spawns in" shows "Unknown" until they do (4.4) |
| Working out the spawn lists throws for one dimension | That dimension is left out with a log warning; a login never fails |
| The client has no channel for the payload | Nothing is sent, as `sendLibrary` does |

**Unit tests and properties (pure core).** Every score limit from both sides; a hand rank wins; bad limits fall back. The
type rules in order. Hints: two pinned hints; same input, same hint; first letter kept; half hidden, rounded down; length,
spaces and punctuation kept; one-letter and empty texts; letters outside the basic plane. History: back from each depth,
the same page twice. A row of 0, 5 and 6 relatives. The order of dimensions, and a name without a translation.

**GameTests.**

- *The mod's own JSON file, read as a file:* each key under `values` is a collectable kind, each field name is one of the
  seven of 5.1, each relative is a collectable kind.
- *The shipped facts as loaded,* with the spawn lists of the `minecraft:normal` world preset: every collectable vanilla
  kind has a spawn dimension or a note, and no kind has both. This fails when a Minecraft update adds a kind, which is its
  purpose.
- *Types:* a sample from each rule. For every vanilla kind that cannot be built on Peaceful, the category fallback with
  the
  hand list gives the same type as the class rules.
- *Ranks:* a sample by score and by hand.
- *Relatives:* an unknown and an uncollectable id are skipped; a kind is not its own cousin; the order of 5.4.
- *The merger:* a field given, a field left out, an empty list.
- *Spawns,* normal preset: a cow is in the Overworld, a ghast in the Nether, an enderman in all three, a wither skeleton
  in
  the Nether through its structure. A dimension that throws is left out and the others stay.
- *Spawns, the live path:* the test world's flat Nether is basalt deltas, and the ghast is found there.
- *The payload:* its round trip, its byte budget, and a player without the channel, who gets nothing and still logs in.

The GameTest world is flat, with one biome in each dimension (desert, basalt deltas, the End), so its own levels cannot
answer for the normal world. The tests build the normal preset's dimensions from the registries.

**`runData`** loads the new client classes. It draws nothing.

**Pictures.** `./gradlew runPictures` gets scenes of the page: a kind the player has, one the player does not have, the
zombie's (the fullest tree), and the grid with rank items, all at the smallest screen size. The picture world is flat too,
so its scenes use kinds with a note or kinds that spawn there; the zombie does (desert).

**Playtest (Will).** The page's look and size; hints that are fun and not too easy; every rank and note reads right;
clicking through relatives and back; the rank items at a glance. Also:

- Back and Escape step back one page, M closes both screens, and the library keeps its search and scroll.
- A right-click on Yourself does nothing. A double-click on a relative opens one page.
- The page updates after `/givemorph`. A cut text shows in full when pointed at. The page works on Peaceful.
- On a dedicated server: changed `rankLimits` (left for this part by core §20), a datapack's change to the facts, and the
  spawn lists reach the player. After a switch to another server the old lists are gone.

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
- Code cites `Morph spec §5.4` for core paragraphs and `Morph Part 5 spec §3.3` for this file.
