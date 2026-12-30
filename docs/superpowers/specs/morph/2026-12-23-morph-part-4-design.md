# Spellcraft: Morph, Part 4 "gear" (design)

**Date:** 2026-12-23
**Status:** implemented 2026-12-24 via `2026-12-24-morph-part-4.md`
**Target:** Minecraft Java 26.4.1, NeoForge 26.4.1.5-beta, Java 25, ModDevGradle
**Amends:** [`2026-11-13-morph-core-design.md`](2026-11-13-morph-core-design.md) ("the core spec"). This is its build
step 4 (§16): all of §8, plus what §6.8, §7.5 and §22 left for Part 4. It changes §6.8 (the key), §6.11 (dispensers, the
sun), §8.2 (limits of wear), §8.5 (what "by hand" covers), §8.6 (wear), §13 (where the stacks and the wither's copies
live), §14 (Gear, Death) and §15 (the key, the extra slots). A bare § number is a paragraph of the core spec;
"D7" is a decision of this file. Where the two disagree, this file wins over Part B of the core spec.

**As built.** On 2026-12-24 this file was corrected in place to what the code does; the core spec's §23 lists where
the build differs from the design as first written. The limits are in §11. No tester has seen it in play; stills
of some kinds were taken with `runPictures` (`docs/pictures.md`). `docs/playtest-checklist.md` ("Morph (Part 4: gear)") says what to look at.

## Summary

Part 3 turned you into the mob. Part 4 dresses it. What you hold shows in the mob's hands, or at its mouth when it has
none. Your helmet, chestplate and leggings show on every kind of mob, sized to that mob. A wolf or horse gets one more
slot for the armor Minecraft makes for it, and a wither gets two more helmet slots, one for each extra head. Your
inventory screen shows the mob instead of you, with those slots, and the inventory key always opens your own inventory.
What you put in those slots is treated like your own armor: it comes back to you when you change shape, and when you die it
drops, stays or is destroyed as your armor would be.

Not in this part: the info page and ranks (Part 5), and flying, swimming and mob attacks (piece 2).

## Key terms

| Term | Meaning |
|---|---|
| **Shell** | The real mob the player sits hidden inside and steers. |
| **Rider** | The player inside a shell. |
| **Display copy** | A copy of one of the rider's items, worn or held by the shell only so that it can be seen. |
| **Extra slot** | One of three new slots of the player: right helmet and left helmet (wither), matching armor (wolf, horse and their like). |
| **Matching armor** | Armor Minecraft makes for one kind of mob: wolf, horse and nautilus armor. |
| **Fit** | Where and how large an armor piece is drawn on a mob. |
| **Measured fit** | A fit worked out from the mob's own model. |
| **Hand fit** | A fit written down for one kind, which wins over the measured one. |
| **Layer** | A piece of drawing code that Minecraft runs after it draws a mob's body. |
| **Settle** | The per-tick rule that hands back any extra-slot item the present shape has no slot for. |

## 1. Scope

**In:** §8.1 to §8.9; §6.8's horse inventory; §7.5 for the extra slots; Thorns (§20, Other findings); a Morph kids' guide
and a kids' playtest (§9 below).

**Out:** items that are not armor worn on the head (a carved pumpkin, a mob head) are not drawn on kinds Minecraft does
not already draw them on; llama carpets and happy ghast harnesses are decoration, not armor, and get no slot.

## 2. Approach

Three ways to show the gear were weighed:

1. **Display copies in the shell's own equipment slots (chosen).** Vanilla sends a mob's equipment to every client that
   sees it, and already draws it on many kinds. No packet and no synced attachment is added.
2. Let each client read the rider's equipment. The rider is a passenger the client knows, but the extra slots would then
   need a synced attachment, and vanilla's own layers read the mob, not its rider.
3. Move the real items to the shell. A shell that is lost would take the items with it.

The cost of 1 is that a copy must never become a real item. §5 closes each way out, and one last guard closes the rest.

## 3. Units

| Unit | Package | Job |
|---|---|---|
| `ArmorFit` | `spell.rules` (pure core) | From a part's box to the scale, shift and turn that put an armor piece on it; the held item's spot and size |
| `MorphGrid` (grows) | `spell.rules` | The size and middle of the inventory picture, and the yaw of the dragon in it |
| `ExtraGear` | `morph` | The three stacks and their codec |
| `ExtraSlots`, `MatchingArmor` | `morph` | Which extra slot the player has now and what it takes; where a shift-click goes; which kinds have matching armor |
| `ExtraSlot`, `ExtraGearContainer` | `morph` | One menu slot, its places in the two screens; the `Container` that looks the stacks up (`ShellInventoryMenuMixin` appends the slots) |
| `ShellGear` | `morph` | Settle; the extra slots' protection and wear; their death rule |
| `ShellDisplay`, `MorphComponents` | `morph` | The display copies on the shell and the guards on them; the component that marks them |
| `ShellGearLayer`, `ShellGearState`, `ShellGearEvents`, `ShellGearDrawing`, `HeldRule` | `client.morph` | The layer; the drawing data; their registration; the drawing and its failure guard; who draws a held item |
| `GearAnchors` | `client.morph` | Find a model's head and body part and measure them |
| `KindFits`, `KindFitsCheck` | `client.morph` | The table of hand fits; its check in `runData` |
| `ShellDoll`, `DollFits` | `client.morph` | The shell in the inventory picture and the slots' frames; the picture's sizes, kept |

`Shells` stays the mechanism and knows nothing of these. `Morphing` is not changed except where §4 says.

## 4. The extra slots

**D1. The three stacks live in their own player attachment, `extra_gear`, not in the morph state** (the core spec's §13
puts them in the morph state). `Morphing` rewrites and removes that state on every change, and each such place would have
to carry the stacks along; one missed path would lose items. The attachment is saved, copied on death, and not synced: the
owner's client gets the stacks as menu slots, which vanilla syncs.

**D2. Settle.** At the end of every tick of a living player who has the attachment, each extra stack that the present
shape does not take moves to the inventory, or is dropped at the player's feet if there is no free space. The shape is the
shell the player sits in. A player whose morph state says a mob but who sits in no shell yet is left alone for that tick:
`Morphing`'s check settles that first. This one rule is §8.9 for every way a shape can change, the ones nobody foresaw
included. A creative player's stack is dropped when no slot is free, because `Inventory.add` deletes it.

**Which slots a shape has:**

- A wither shell: a right and a left helmet slot. They take what the player's own helmet slot takes. A wither never
  has the matching slot, not even for armor a mod makes for it: its body slot shows the right helmet (§5), and
  `ExtraSlots.has` says no before it asks which armor exists.
- **D3.** A kind with matching armor: one slot. A kind has it when some registered item is equippable in the body slot,
  names that kind in its allowed entities, and gives armor there. Vanilla's are wolves, the horses that may wear horse armor, and the
  nautiluses. Modded kinds and armor work by the same test. The answer is kept per kind and forgotten when tags or default components
  reload.
- A baby shell has no matching slot: Minecraft draws that armor only on adults.

**The menu.** Three slots are appended to `InventoryMenu` at the end of its constructor, on both sides, for every player
always (indexes 46 to 48 when no other mod appends any; the code finds them by their class, never by number); a slot the shape does not have is inactive, takes nothing, and is not shown. A cursed
(Binding) item cannot be taken out, as in an armor slot, but settle still moves it. Shift-click from the inventory fills
the matching slot with matching armor, and fills an empty extra helmet slot when the player's own helmet slot is taken;
shift-click on an extra slot moves the stack to the inventory. The server ignores `Slot.isActive`, so the rule is in
`mayPlace`. **The slots' container holds only the player.** It looks the `extra_gear` attachment up on every read and
write and never keeps the object: the menu is built in the player's constructor, and loading or a respawn later puts
another object in its place. A read never creates the attachment.

**Creative.** The creative inventory tab lays out every menu slot from index 5 on; the three get their own places there.
The server takes creative slot changes only for indexes 1 to 45; it now takes them for an extra slot too. Vanilla does not check creative
stacks against the slot, and settle hands back a wrong one on the next tick.

**Where they are drawn,** from the panel's top left corner:

| Slot | Survival screen | Creative tab |
|---|---|---|
| Right helmet | 77, 8 | 127, 6 |
| Left helmet | 77, 26 | 127, 33 |
| Matching armor | 77, 44 | 127, 20 |

The frame is vanilla's `container/slot` sprite, drawn only for a slot the shape has, by the two screen Mixins of §10 right
after the panel's background. In the creative tab the matching slot shares a column with the two helmet slots and
overlaps them; that is allowed because a shape never has both (a wither has no matching slot). The survival frames touch
one another and the offhand's frame and overlap nothing. In the creative screen the extra slots appear on the inventory tab only; the survival screen has them too.

**Protection.** The items' own attribute modifiers (for the head slot, or the body slot for matching armor) go on the
player while the shape takes them, with ids of our own (`spellcraft:morph_gear/<slot>/<the modifier's id>`), because a
second helmet carries the same modifier id as the first and would replace it. When a stack changes, every modifier whose
id starts with that slot's prefix goes first. They are not saved; the first tick after a login puts them back.
Attributes that come from enchantments are left out, or three Aqua Affinity helmets would mine 125 times as fast. Protection enchantments count too:
vanilla adds them up over the equipment slots, and a Mixin on `EnchantmentHelper.getDamageProtection` adds the extra
stacks' points. The total is capped by vanilla as always. An extra helmet's Respiration and Aqua Affinity
do nothing, and neither do the knockback and burning-time parts of its Blast and Fire Protection.

**Wear.** A Mixin in `LivingEntity.doHurtEquipment`, right after its call to `CommonHooks.onArmorHurt` (the method returns
early, so its tail is not reached by a real hit), wears the extra stacks by the same amount and rules as the vanilla slots
of that hit: helmets when the head slot is worn, matching armor when the chest slot is. `ArmorHurtEvent`
cannot do this, because it does not tell the amount when no ordinary armor is worn; a mod that cancels that event does not
spare the extra stacks. A stack that breaks plays its break sound at the player, sends break particles (the item's, as an ordinary particle
packet at the shell's eyes: vanilla draws them from the item in a slot, and an extra stack is in none) and awards
`ITEM_BROKEN` itself. It does not go through `onEquippedItemBroken`: that would take
away the attribute modifiers of the player's real helmet. The broken slot is emptied and its modifiers go at once.

**D4. Horse and nautilus armor never wear out.** Those items have no durability in Minecraft. §8.6's "it wears out" holds
for wolf armor, and for modded armor that has durability.

**Limits.** Mending does not repair a stack in an extra slot, and `/clear` does not remove one: both read only vanilla's
slots.

**Death.** `LivingDropsEvent` is posted whatever the rules say, so its handler reads `keepInventory` itself. Without it the stacks join the player's drops in `LivingDropsEvent` (lowest priority, so a
canceled drop keeps them), and a Curse of Vanishing destroys its stack. With `keepInventory`, or when the drops were
canceled, the copied attachment holds them, and settle gives them to the respawned player. That replaces the core spec's
"small death-copied attachment" (§14, Death). **D5.** With Infinity and no `keepInventory`, worn armor is destroyed at
death (Infinity's own rule), so the extra stacks are too: `InfinityDeath.stash` empties them where it empties the armor,
before any drop is worked out.

## 5. Display copies

At the end of each shell's tick on the server, each of these slots of the shell is compared with the copy it should hold
and, when it differs, set with `setItemSlot(slot, stack, true)`, which makes no sound and skips a skeleton's change of
weapon goals:

| Shell slot | Shows |
|---|---|
| Main hand, off hand, head, chest, legs, feet | The rider's same slot |
| Body | Matching armor; on a wither, the right helmet |
| Saddle | On a wither, the left helmet; otherwise not touched |

**D6. The wither's two helmets travel in its body and saddle slots** instead of in the shell marker (the core spec's
§13). A wither uses neither, and vanilla syncs both to every tracker, so the marker stays a plain flag.

While a witch shell drinks (`isDrinkingPotion`), its main hand is left alone: the witch puts its own potion there and
applies whatever potion it finds there at the end, so a copy would give the rider a free potion or take the witch's away.

All six are filled for every kind (§14 Gear says only the slots the kind uses), because the armor layer needs them on
every kind.

A copy is also taken out when its slot has nothing to show: a *marked* copy in the body slot of a shape with no matching
armor (the armor was taken off, or the shape changed), and one in the saddle slot of a shell that is no wither. A stack
that is no copy is left alone. The extra stacks are read through `ExtraSlots.takes`, so matching armor that the shape
does not take for the one tick before settle is not shown. A piglin that is hit moves what it holds in its off hand to
its main hand, or into its inventory when the main hand is taken, where a copy would stay for good: the refresh deletes
marked stacks from a piglin shell's inventory. An allay treats two stacks of the same item as equal, so for an allay
shell a Mixin compares them in full; otherwise a newly enchanted or dyed item would not reach other clients.

**What a copy loses:** food, consumable and death-protection data, what a shulker box or bundle holds, the saved data of
a block it would place (`BLOCK_ENTITY_DATA`), and the "can be sheared off" flag. **What it gains:**
the marker component `spellcraft:display_copy` (saved with the stack, so a loaded shell's copies carry it), and
`unbreakable`, so that nothing the shell does wears or breaks a copy. Matching armor stays breakable, because Minecraft
shows a wolf armor's cracks only then; no hit on a shell reaches it. Everything else stays, so trims, dyes and glint look right.

**D7. Copies keep their enchantments.** Only the shell walks, swims and is hit, so this is what makes Depth Strider, Frost
Walker, Soul Speed, Respiration and Thorns on the player's armor work while morphed. The shell's own armor value does not
matter: a hit goes to the rider before the shell's armor. The real
piece does not wear from Thorns or Soul Speed (a limit of §8.2). Thorns damage (`minecraft:thorns`) reaches a rider
directly, since it is aimed at the attacker and never also hits the shell; so a morphed player who hits a Thorns wearer or
a guardian is hurt as any player is.

**D9. A helmet keeps the sun off** a zombie, skeleton or other shell that burns by day, and matching armor does so for a
zombie horse or zombie nautilus, as they do for the mob (§6.11). The real piece does not wear from it (a limit). A new
shell is dressed when it is made (`Morphing.dress`), not at the end of its first tick: the sun could light it before that.

**No copy may become an item:**

- Clicks on a shell are refused already (§6.20), and a shell drops nothing (Part 1).
- The horse and nautilus screens show the body slot. The server refuses to open a mount screen for a shell, whatever the
  client sends.
- A dispenser may not dress a shell (`ShellDispenserMixin`). It then treats the shell as it does a mob that cannot wear
  the item, and a dispenser's default list ends in dropping the item, so a refused item lies in the world. This ends the
  limit of §6.11 (the item was lost with the morph).
- Two dispenser behaviors skip that question and get their own guard: a sulfur cube shell swallows nothing a dispenser
  offers (`ShellSulfurCubeMixin`), and a donkey, mule or llama shell takes no chest from one (`ShellChestMixin`; the same
  slot answers `/item`, which a shell refuses there too).
- A shell picks up nothing lying on the ground (`ShellPickupMixin`). `Shells.apply` clears the pick-up flag, but an allay
  answers from its hand, which a copy fills, and a sulfur cube from its empty body. Without the Mixin an allay shell took
  real items from the ground and the next refresh destroyed them.
- Every vanilla conversion asks for a `LivingConversionEvent.Pre` first, and a shell cancels it, so no copy moves into a
  new mob.
- The last guard: an item entity whose stack carries `spellcraft:display_copy` never joins a level.

A shell saved with copies loads with them, and the next tick compares again.

## 6. Drawing

**Data.** A render-state modifier puts `ShellGearState` on the drawing state of a shell, and of nothing else: the three
armor stacks, the wither's two, and the prepared drawing state of each hand's item. Library pictures are not shells and
draw no gear.

**The layer** is added to every living renderer except the players' in `EntityRenderersEvent.AddLayers`. It does two
things. To see which layers a renderer already has, an access transformer opens `LivingEntityRenderer.layers`.

**Armor.** If the renderer has vanilla's `HumanoidArmorLayer`, nothing: vanilla draws it, boots included. Otherwise each
of helmet, chestplate and leggings is drawn with the humanoid armor models through `EquipmentLayerRenderer`, as
`BoundVexArmorLayer` does, so trims, dye and glint are vanilla's. Sleeves, trouser legs and boots are not drawn. Matching
armor is vanilla's own layer's work.

**Finding the parts** (`GearAnchors`), by name, anywhere in the model; the first name in the
list wins, then the shortest path:

- Head: `head`, `center_head`. Body: `body`, `ribcage`, `upper_body`, `body1`, `body0`.
- A part with no cubes of its own (the wolf's `head`) hands over to its largest descendant that has some.
- The search is one `ModelPart.visit` of the whole model, which gives each cube with its part's path. The path is kept, and
  each frame the layer walks it from the root with `getChild` and `translateAndRotate`, so a nested part (a phantom's head)
  is found where the animation has put it.
- The box of a part is the box around the drawn corners of its own cubes (a cube's plain numbers leave out its growth, and
  an illager's robe is a grown cube) and of its child named `jacket` (villagers, witches), in the part's own space. It is
  measured once per model.
- A model with a body and no head (a bee) wears the helmet on its body. A model with neither (a silverfish) wears each
  piece over its whole box (§8.4). A model with a head and no body wears the chestplate and leggings over its whole box.
- Baby and adult models are different models and are measured separately.

**The fit** (`ArmorFit`): the armor cube is scaled on each axis to the part's box plus a padding, and moved onto it.
Paddings in model pixels: leggings 0.25, chestplate 0.5, helmet 0.75, so pieces that cover the same box do not flicker
through each other. When a body box is longer front to back than it is tall, the armor lies down along it, collar to the
front, unless the model has already turned that part onto its side (a cow's, a wolf's). The chestplate covers the first 70% of a body's length and the leggings all of it, so both can be seen. A part box
that is flat on an axis counts as at least one pixel there.

**Hand fits** (`KindFits`) name a part, and a box in that part's pixels where the part's own box is wrong. They are first
guesses from the models' numbers:

| Kind | Fit | Hand spot |
|---|---|---|
| Ender dragon | Head: `head`, the skull without the snout, -8,-8,-10 to 8,8,6. Body: `body` without the back plates, -12,-16,-16 to 12,8,48 | Under the tip of `jaw`, in the jaw's own space: the box -6,0,-20 to 6,4.5,0. The jaw is half open at rest, and a spot fixed to the head was inside it |
| Wither | Heads: `center_head`, `right_head`, `left_head`. Body: `ribcage` | Under the middle head's chin |
| Phantom | Measured | Under the head's front edge |
| Dolphin | Measured | Vanilla's own |
| Enderman | Measured | Its two hands |
| Wolf (adult) | Helmet on the head's own cube, without the snout and the ears; chestplate on `upper_body`, all of it; leggings on `body` | Measured |
| Wolf (baby) | Helmet on the head's own cube, without the snout; the rest measured | Measured |
| Sheep with wool | Measured, grown by the wool's 1.75 on the body and 0.6 on the head | Measured |
| Slime | The outer cube's box, so armor is not inside the jelly | Half way up the outer cube and 1.75 in front of it: at its edge the armor covered the item |
| Shulker | Helmet on the lid; its head is hidden in the shell | The lid, so the item can be seen |
| Guardian, elder guardian | Every piece on `head`, which is the whole fish without its spikes and tail | Measured |
| Horse, donkey, mule, skeleton horse, zombie horse (adult) | Measured | Under the tip of `upper_mouth`: the snout is a part beside the head, and at the head's own front edge the item was inside it |
| The same, as babies | Helmet on the back of the head, as deep as the head is wide: the snout is in the same cube | Measured |
| Camel, camel husk, llama, trader llama | Helmet on the skull: the snout and, behind it, as much as the head is wide. The head part holds the neck too | Under the snout |
| Nautilus, zombie nautilus | Measured | Between the lips, at the back: it swims shell first, and the body's front edge is inside the shell |
| Goat (adult) | Helmet on the back of `nose`, as deep as it is wide: that cube is the skull and the snout, and `head` holds only the ears and the beard | Just ahead of `nose`, under the tip of the snout |
| Creaking | Helmet on the skull, -3,-13,-3 to 3,0,3, without the branches | Measured |
| Copper golem | Helmet on the skull, -4,-5,-5 to 4,0,5, without the lightning rod | Its hands |

The magma cube and the sulfur cube have no row. The magma cube has no outer cube. The sulfur cube's renderer draws the
larger, outer cube (and its small one for a baby), and the cube inside belongs to another layer, so the measured whole
box is already right at both sizes. `KindFitsCheck` (`runData`) checks that each row names a real kind and that no other
kind has one.

**D10.** §8.5 promises the starter five a fit by hand. For the phantom, dolphin and enderman the measured box is the very
box a hand fit would name, so they have no row of numbers until the playtest asks for one.

**Held items:**

1. A renderer that always draws the held item itself (vanilla's hand layer, fox, dolphin, witch, villager, wandering
   trader) is left alone.
2. Vindicator, evoker and illusioner hide it while their arms are crossed, and a panda unless it sits. While vanilla
   hides it, the main-hand item is drawn at the crossed arms (illagers) or the mouth (panda). An illager's item is drawn
   only while its arm pose is crossed: any other pose (a raid win, a spell) draws nothing of ours.
3. A model with arms and no hand layer (the enderman) holds both items at its hands.
4. Every other kind shows the main-hand item at the bottom front edge of its head box, or of the body or whole box when
   it has no head, lying as a fox carries it. Its size follows the head's width, from half to three times normal.

**D8. The ender dragon** is not drawn by a living renderer and has no layers. A client Mixin draws the same things at the
end of `EnderDragonRenderer.submit`'s model pose, after posing the model itself.

**Failure.** A kind whose parts cannot be measured, or whose drawing throws, is drawn without gear from then on, with one
log line. It never crashes a frame. A resource reload (F3+T) makes a new drawing and gives a failed kind a fresh chance.

## 7. The inventory screen and key

- **The dragon's picture.** Vanilla turns only living drawing states to the mouse, and a dragon's facing comes from its
  flight history. `ShellDoll` prepares the dragon's state itself: every history sample gets the yaw that faces the viewer,
  turned by the mouse, and the healing beam is left out.
- **The picture** (§8.8): in the survival and creative screens the doll is the shell, following the mouse as the doll
  does, sized to fit its frame. `ShellDoll` swaps the entity in a `WrapOperation` on vanilla's call in each screen. The
  gear shows on it, because it is the shell itself. The size comes from what the shell's own model measures, so a wide
  part (a phantom's wings) stays inside the frame (`MorphGrid.dollMeasuredScale`), and the picture's middle is the middle
  of what was measured, not of the mob's box (`MorphGrid.dollOffsetY`). The measure is made once for each kind, baby
  flag, box and frame (`DollFits`, at most 64 entries, forgotten on a reload), never per frame. A model that cannot be
  measured is sized from its box (`dollBoxScale`) and keeps vanilla's offset. The picture has no name tag.
- **The key** (§6.8): `MultiPlayerGameMode.isServerControlledInventory` answers false for a shell, so vanilla's own key
  code opens the player's screen. The core spec's §15 took the key in a tick event instead; that would copy vanilla's
  code for opening each screen.

## 8. Error handling

| Risk | Handling |
|---|---|
| A saved extra stack cannot be read (its mod is gone) | That stack is dropped from the save with a logged warning, as vanilla does for an inventory slot; the others load |
| The shell vanishes with items in the extra slots | `Morphing`'s check changes the player back; settle returns the items on the next tick |
| Logout, crash, dimension change | The attachment is saved with the player; settle runs on the first tick |
| A crash between two saves | Player and attachment are one save, so no item is doubled or lost |
| Another mod replaces the inventory screen | The slots exist in the menu, but it may not draw them; settle still returns the items |

## 9. Testing and docs

**Unit tests.** `ArmorFit`: exact values for a cube, a lying and a standing body; jqwik properties: a fitted piece never
passes its box by more than its padding, and always covers its share of it; item size stays in its limits. The picture
size. `GearAnchors` over **every** model Minecraft bakes (`LayerDefinitions.createRoots`): it never throws, and every fit
is finite. `headFront` (the foremost cube of a head) is tested apart. Every row of `KindFits` names parts that exist in each
baked layer its kinds use. `FitGeometryTest` checks every mob model but a few listed ones: no held item's spot lies inside
a part or away from the model, and no helmet's box is mostly air. The pure core gets a pitest run.

**GameTests.** Which slots each of wither, wolf, baby wolf, horse, cow and no shell has; what each takes; settle into a
full and an open inventory, on wither to wolf, on changing back, in creative; attribute protection with the same helmet
in all three slots; protection enchantments; wear by an ordinary hit, by a hit that ignores armor (none) and by a falling
anvil; a breaking extra helmet leaves the real helmet's protection; death with and without `keepInventory`, Vanishing,
Infinity; save and load; the copies: in step, stripped and marked, never an item entity; the two helmets on a wither;
Thorns hurts the attacker; a dispenser does not dress a shell; the mount screen stays shut; the three slots come after vanilla's, in
this order; shift-click both ways; the creative bound; drops canceled by another handler; the End return; a login and a
respawn with stacks, read and written through the menu slots after the load; a Binding item; modifiers gone when a slot
empties; Aqua Affinity in all three slots mines no faster than one; settle waits while the state has no shell; Depth
Strider and Respiration work on a shell; a wolf shell's armor copy takes no wear from a hit; a burning witch shell with a
sword and with a strength potion in the rider's hand; a zombie shell with and without a helmet by day; a new shell, and
one that comes back after a reversal, is dressed at once, extra slots included; Thorns reaches a morphed attacker.

**`runData`** proves that every client Mixin applies and the layer class loads, and (`KindFitsCheck`) that each row of the
hand-fit table names a real kind and that each kind has the row it should: a unit test cannot load the entity types.
Nothing automated proves how gear looks. `runPictures` takes stills for a person to look at (`docs/pictures.md`); its
`-PpictureKinds` entries are read by `Choice`, which `ChoiceTest` tests.

**Docs.** `docs/api-notes.md` (new section), `docs/mutation-testing.md`, `docs/pictures.md`, `docs/playtest-checklist.md` ("Morph (Part 4:
gear)"), README, the mod description, `CLAUDE.md` (Mixin list, status), the core spec (its Status line, §6.8, §6.11, §8.2, §8.5, §8.6, §13, §14,
§15, §16, and a new §23 with what was built).

**For kids** (asked for by Will, 2026-12-23):

- `morph-kids-guide.md`: Morph as it is in the game after this part, in the form of the Evoking kids' guide. It says
  nothing that is not in the game.
- `morph-part-4-kids-playtest.md`: a short playtest a child can do alone once a grown-up has set it up. A "for the
  grown-up" box at the top holds the commands. Each step is one thing to do and one yes-or-no question about what they
  see, with room to write what looked funny. It covers a held item, armor on several mobs, the wolf's own armor, the
  wither's three helmets, the llama's and the dragon's item, the baby wolf, gear on a mob that runs, the picture in the
  inventory, and getting everything back.

## 10. Mixins this part adds

| Mixin | Side | Why no event will do |
|---|---|---|
| `ShellInventoryMenuMixin` (`InventoryMenu`) | common | No event adds a slot to the player's menu |
| `ShellInventoryPacketsMixin` (`ServerGamePacketListenerImpl`) | common | The creative bound is a literal; opening a mount's screen posts no cancelable event |
| `ExtraProtectionMixin` (`EnchantmentHelper`) | common | A damage modifier can scale the enchantment reduction, but does not run when it is 0 |
| `ExtraWearMixin` (`LivingEntity`) | common | `ArmorHurtEvent` hides the amount when no ordinary armor is worn |
| `ShellDispenserMixin` (`LivingEntity`) | common | Dispensing equipment posts no event |
| `ShellSulfurCubeMixin` (`SulfurCube`) | common | The dispenser's sulfur cube behavior calls `equipItem` itself, past `canEquipWithDispenser` |
| `ShellChestMixin` (`AbstractChestedHorse`) | common | The dispenser's chest behavior puts a chest in through `getSlot(499)`, past `canEquipWithDispenser` |
| `ShellPickupMixin` (`Mob`) | common | Picking up an item is `Mob.aiStep`'s own loop and posts no event; some kinds ignore the flag that `Shells.apply` clears |
| `ShellAllayEquipmentMixin` (`Allay`) | common | `Allay.equipmentHasChanged` calls two stacks of one item equal, so a changed copy of the same item sends no equipment packet; the method has no event |
| `ShellInventoryScreenMixin` (`InventoryScreen`), `ShellCreativeScreenMixin` (`CreativeModeInventoryScreen`) | client | The doll's entity, the panel's slot frames and the creative tab's layout are fixed in code |
| `ShellInventoryKeyMixin` (`MultiPlayerGameMode`) | client | The key is taken inside vanilla's key loop |
| `ShellDragonGearMixin` (`EnderDragonRenderer`) | client | That renderer has no layers and posts no event |

Thirteen Mixins, nine common and four client. Access transformers: `LivingEntityRenderer.layers`, the creative screen's
`SlotWrapper`, and `AbstractContainerScreen`'s `leftPos` and `topPos` (`@Shadow` cannot reach a field a superclass
declares). `ShellInventoryPacketsMixin` changes how two packets that exist are handled. No packet and no synced
attachment is added.

## 11. Limits

What was built and is left as it is. A row here wins over the text above.

- **Thorns scales with difficulty.** The thorns damage type scales when a living non-player caused it, and the shell is a
  mob, so Thorns on a morphed wearer's armor hurts the attacker more on a higher difficulty than it would a player's
  (D7).
- **Frost Walker obeys the mob-griefing rule.** Its effect acts for a mob only while that rule is on, and the shell is a
  mob (D7).
- **A mod's own conversion.** A mod that turns one mob into another with `convertTo` and posts no conversion event would
  carry the display copies into the new mob. They are unbreakable, hold nothing and cannot be eaten, and an item entity
  made of one never joins a level.
- **A refused dispenser drops the item.** Its default behavior list ends in dropping, so the item lies in the world.
- **A dying dragon's gear does not fade** with its body.
- **The helmet's hat cube.** The helmet model's second cube overshoots the padding; its texture is normally empty there.
- **The ghast's tentacle tips** can be clipped by a few pixels in the inventory picture when the mouse is at an
  extreme, and **the dragon's picture is tiny**.
- **Extra gear wears when another mod cancels `ArmorHurtEvent`.** The Mixin runs after the hook whatever the event did.
- **Mending** does not repair a stack in an extra slot, and `/clear` does not remove one (§4).
- **Pumpkins and heads.** A carved pumpkin or a mob head is drawn only on kinds Minecraft already draws it on (§1).
- **Babies in adult armor.** Where our layer draws, a baby wears the adult armor model fitted to its own, smaller box;
  vanilla's baby armor models are used only where vanilla's layer draws.
- **A parrot's head** is tiny, and so is its helmet.
- **Not judged.** The fits come from the models' numbers. `./gradlew runPictures` has photographed some kinds, some
  of them as babies and in a walk (2026-12-24, 2026-12-25). Nobody has seen the other kinds, or the gear in play. The
  tester judges each.
- **A still dragon.** A dragon shape's wings and jaw do not move until piece 2 (flying); the jaw stays half open. *Since piece 2 part 1 (core spec §25) the wings and the jaw move while the dragon flies.*
