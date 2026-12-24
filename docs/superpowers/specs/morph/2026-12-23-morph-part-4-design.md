# Spellcraft: Morph, Part 4 "gear" (design)

**Date:** 2026-12-23
**Status:** design written
**Target:** Minecraft Java 26.4.1, NeoForge 26.4.1.5-beta, Java 25, ModDevGradle
**Amends:** [`2026-11-13-morph-core-design.md`](2026-11-13-morph-core-design.md) ("the core spec"). This is its build
step 4 (§16): all of §8, plus what §6.8, §7.5 and §22 left for Part 4. A bare § number is a paragraph of the core spec;
"D7" is a decision of this file. Where the two disagree, this file wins over Part B of the core spec.

## Summary

Part 3 turned you into the mob. Part 4 dresses it. What you hold shows in the mob's hands, or at its mouth when it has
none. Your helmet, chestplate and leggings show on every kind of mob, sized to that mob. A wolf or horse gets one more
slot for the armor Minecraft makes for it, and a wither gets two more helmet slots, one for each extra head. Your
inventory screen shows the mob instead of you, with those slots, and the inventory key always opens your own inventory.
Nothing you put in a slot is ever lost: it comes back to you when you change shape, and it drops or stays with you when
you die, like the rest of your things.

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
| `MorphGrid` (grows) | `spell.rules` | The size of the inventory picture |
| `ExtraGear` | `morph` | The three stacks: codec, and the `Container` the menu slots use |
| `ExtraSlots` | `morph` | Which extra slot the player has now and what it takes; the menu slots; shift-click |
| `ShellGear` | `morph` | Display copies; settle; the extra slots' protection and wear; their death rule |
| `ShellGearLayer`, `ShellGearState` | `client.morph` | Draw armor and held items on a shell; the drawing data |
| `GearAnchors` | `client.morph` | Find a model's head and body part and measure them |
| `KindFits` | `client.morph` | The table of hand fits |
| `ShellDoll` | `client.morph` | The shell in the inventory picture |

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

- A wither shell: a right and a left helmet slot. They take what the player's own helmet slot takes.
- **D3.** A kind with matching armor: one slot. A kind has it when some registered item is equippable in the body slot,
  names that kind in its allowed entities, and gives armor there. Vanilla's are wolves, horses, zombie horses and the
  nautiluses. Modded kinds and armor work by the same test. The answer is kept per kind and forgotten when tags reload.
- A baby shell has no matching slot: Minecraft draws that armor only on adults.

**The menu.** Three slots are appended to `InventoryMenu` at the end of its constructor, on both sides, at indexes 46 to
48, for every player always; a slot the shape does not have is inactive, takes nothing, and is not shown. A cursed
(Binding) item cannot be taken out, as in an armor slot, but settle still moves it. Shift-click from the inventory fills
the matching slot with matching armor, and fills an empty extra helmet slot when the player's own helmet slot is taken;
shift-click on an extra slot moves the stack to the inventory. The server ignores `Slot.isActive`, so the rule is in
`mayPlace`.

**Creative.** The creative inventory tab lays out every menu slot from index 5 on; the three get their own places there.
The server takes creative slot changes only for indexes 1 to 45; that bound becomes 48. Vanilla does not check creative
stacks against the slot, and settle hands back a wrong one on the next tick.

**Where they are drawn,** from the panel's top left corner:

| Slot | Survival screen | Creative tab |
|---|---|---|
| Right helmet | 77, 8 | 127, 6 |
| Left helmet | 77, 26 | 127, 33 |
| Matching armor | 77, 44 | 127, 20 |

The frame is vanilla's `container/slot` sprite, drawn only for a slot the shape has.

**Protection.** The stacks' attribute modifiers go on the player while the shape takes them, with ids of our own
(`spellcraft:morph_gear/<slot>/<the modifier's id>`), because a second helmet carries the same modifier id as the first
and would replace it. They are not saved; the first tick after a login puts them back. Protection enchantments count too:
vanilla adds them up over the equipment slots, and a Mixin on `EnchantmentHelper.getDamageProtection` adds the extra
stacks' points. The total is capped by vanilla as always. An extra helmet's Respiration and Aqua Affinity do nothing.

**Wear.** A Mixin at the end of `LivingEntity.doHurtEquipment` wears the extra stacks by the same amount and rules as the
vanilla slots of that hit: helmets when the head slot is worn, matching armor when the chest slot is. `ArmorHurtEvent`
cannot do this, because it does not tell the amount when no ordinary armor is worn. A stack that breaks plays its break
sound at the player and counts in the player's statistics. It does not go through `onEquippedItemBroken`: that would take
away the attribute modifiers of the player's real helmet.

**D4. Horse and nautilus armor never wear out.** Those items have no durability in Minecraft. §8.6's "it wears out" holds
for wolf armor, and for modded armor that has durability.

**Death.** Without `keepInventory` the stacks join the player's drops in `LivingDropsEvent` (lowest priority, so a
canceled drop keeps them), and a Curse of Vanishing destroys its stack. With `keepInventory`, or when the drops were
canceled, the copied attachment holds them, and settle gives them to the respawned player. That replaces the core spec's
"small death-copied attachment" (§14, Death). **D5.** With Infinity and no `keepInventory`, worn armor is destroyed at
death (Infinity's own rule), so the extra stacks are too.

## 5. Display copies

At the end of each shell's tick on the server, each of these slots of the shell is compared with the copy it should hold
and set, silently, when it differs:

| Shell slot | Shows |
|---|---|
| Main hand, off hand, head, chest, legs, feet | The rider's same slot |
| Body | Matching armor; on a wither, the right helmet |
| Saddle | On a wither, the left helmet; otherwise not touched |

**D6. The wither's two helmets travel in its body and saddle slots** instead of in the shell marker (the core spec's
§13). A wither uses neither, and vanilla syncs both to every tracker, so the marker stays a plain flag.

All six are filled for every kind (§14 Gear says only the slots the kind uses), because the armor layer needs them on
every kind.

**What a copy loses:** food, consumable and death-protection data, and the "can be sheared off" flag. **What it gains:**
the marker component `spellcraft:display_copy`. Everything else stays, so trims, dyes and glint look right.

**D7. Copies keep their enchantments.** Only the shell walks, swims and is hit, so this is what makes Depth Strider, Frost
Walker, Soul Speed, Respiration and Thorns on the player's armor work while morphed. The shell's own armor value does not
matter: a hit goes to the rider before the shell's armor. Thorns and Soul Speed wear only the copy, which is replaced; the
real piece does not wear from them (a limit).

**No copy may become an item:**

- Clicks on a shell are refused already (§6.20), and a shell drops nothing (Part 1).
- The horse and nautilus screens show the body slot. The server refuses to open a mount screen for a shell, whatever the
  client sends.
- A dispenser may not dress a shell. It then treats the shell as it does a mob that cannot wear the item. This ends the
  limit of §6.11 (the item was lost with the morph).
- The last guard: an item entity whose stack carries `spellcraft:display_copy` never joins a level.

A shell saved with copies loads with them, and the next tick compares again.

## 6. Drawing

**Data.** A render-state modifier puts `ShellGearState` on the drawing state of a shell, and of nothing else: the three
armor stacks, the wither's two, and the prepared drawing state of each hand's item. Library pictures are not shells and
draw no gear.

**The layer** is added to every living renderer except the players' in `EntityRenderersEvent.AddLayers`. It does two
things.

**Armor.** If the renderer has vanilla's `HumanoidArmorLayer`, nothing: vanilla draws it, boots included. Otherwise each
of helmet, chestplate and leggings is drawn with the humanoid armor models through `EquipmentLayerRenderer`, as
`BoundVexArmorLayer` does, so trims, dye and glint are vanilla's. Sleeves, trouser legs and boots are not drawn. Matching
armor is vanilla's own layer's work.

**Finding the parts** (`GearAnchors`), by name, anywhere in the model, first match wins:

- Head: `head`, `center_head`. Body: `body`, `ribcage`, `body1`, `body0`.
- A part with no cubes of its own (the wolf's `head`) hands over to its first descendant that has some.
- The box of a part is the box of its own cubes, before the model's animation, so it is measured once per model.
- A model with a body and no head (a bee) wears the helmet on its body. A model with neither (a silverfish) wears each
  piece over its whole box (§8.4). A model with a head and no body wears the chestplate and leggings over its whole box.
- Baby and adult models are different models and are measured separately.

**The fit** (`ArmorFit`): the armor cube is scaled on each axis to the part's box plus a padding, and moved onto it.
Paddings in model pixels: leggings 0.25, chestplate 0.5, helmet 0.75, so pieces that cover the same box do not flicker
through each other. When a body box is longer front to back than it is tall, the armor lies down along it, collar to the
front. The chestplate covers the first 70% of a body's length and the leggings all of it, so both can be seen. A part box
that is flat on an axis counts as at least one pixel there.

**Hand fits** (`KindFits`) give a part and a box in that part's pixels. They are first guesses from the models' numbers:

| Kind | Head | Body |
|---|---|---|
| Ender dragon | `head`, the skull without the snout: -8,-8,-10 to 8,8,6 | `body`: -12,-16,-16 to 12,8,48 |
| Wither | `center_head`, `right_head`, `left_head`, each its own cube | `ribcage`, its ribs |
| Phantom | `head`: -4,-2,-5 to 3,1,0 | `body`: -3,-2,-8 to 2,1,1 |
| Dolphin | `head`: -4,-3,-3 to 4,4,3 | `body`: -4,-7,0 to 4,0,13 |
| Enderman | `head`: -4,-8,-4 to 4,0,4 | `body`: -4,0,-2 to 4,12,2 |
| Slime, sulfur cube | the outer jelly's box, so armor is not inside it | the same |

**Held items:**

1. A renderer that always draws the held item itself (vanilla's hand layer, fox, dolphin, witch, villager, wandering
   trader) is left alone.
2. Vindicator, evoker and illusioner hide it while their arms are crossed, and a panda unless it sits. While vanilla
   hides it, the main-hand item is drawn at the crossed arms (illagers) or the mouth (panda).
3. A model with arms and no hand layer (the enderman) holds both items at its hands.
4. Every other kind shows the main-hand item at the bottom front edge of its head box, or of the body or whole box when
   it has no head, lying as a fox carries it. Its size follows the head's width, from half to three times normal.

**D8. The ender dragon** is not drawn by a living renderer and has no layers. A client Mixin draws the same things at the
end of `EnderDragonRenderer.submit`'s model pose, after posing the model itself.

**Failure.** A kind whose parts cannot be measured, or whose drawing throws, is drawn without gear from then on, with one
log line. It never crashes a frame.

## 7. The inventory screen and key

- **The picture** (§8.8): in the survival and creative screens the doll is the shell, following the mouse as the doll
  does, sized to fit its frame. `ShellDoll` swaps the entity in a `WrapOperation` on vanilla's call in each screen. The
  gear shows on it, because it is the shell itself.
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
is finite. The named hand-fit parts exist in the five models. The pure core gets a pitest run.

**GameTests.** Which slots each of wither, wolf, baby wolf, horse, cow and no shell has; what each takes; settle into a
full and an open inventory, on wither to wolf, on changing back, in creative; attribute protection with the same helmet
in all three slots; protection enchantments; wear by an ordinary hit, by a hit that ignores armor (none) and by a falling
anvil; a breaking extra helmet leaves the real helmet's protection; death with and without `keepInventory`, Vanishing,
Infinity; save and load; the copies: in step, stripped and marked, never an item entity; the two helmets on a wither;
Thorns hurts the attacker; a dispenser does not dress a shell; the mount screen stays shut; the menu has 49 slots, in
this order; shift-click both ways; the creative bound.

**`runData`** proves that every client Mixin applies and the layer class loads. Nothing automated proves how gear looks.

**Docs.** `docs/api-notes.md` (new section), `docs/mutation-testing.md`, `docs/playtest-checklist.md` ("Morph (Part 4:
gear)"), README, the mod description, `CLAUDE.md` (Mixin list, status), the core spec (§6.8, §6.11, §8.6, §16, a new §23
with what was built).

**For kids** (asked for by Will, 2026-12-23):

- `morph-kids-guide.md`: Morph as it is in the game after this part, in the form of the Evoking kids' guide. It says
  nothing that is not in the game.
- `morph-part-4-kids-playtest.md`: a short playtest a child can do alone once a grown-up has set it up. A "for the
  grown-up" box at the top holds the commands. Each step is one thing to do and one yes-or-no question about what they
  see, with room to write what looked funny. It covers a held item, armor on several mobs, the wolf's own armor, the
  wither's three helmets, the picture in the inventory, and getting everything back.

## 10. Mixins this part adds

| Mixin | Side | Why no event will do |
|---|---|---|
| `ShellInventoryMenuMixin` (`InventoryMenu`) | common | No event adds a slot to the player's menu |
| `ShellInventoryPacketsMixin` (`ServerGamePacketListenerImpl`) | common | The creative bound is a literal; opening a mount's screen posts no cancelable event |
| `ExtraProtectionMixin` (`EnchantmentHelper`) | common | A damage modifier can scale the enchantment reduction, but does not run when it is 0 |
| `ExtraWearMixin` (`LivingEntity`) | common | `ArmorHurtEvent` hides the amount when no ordinary armor is worn |
| `ShellDispenserMixin` (`LivingEntity`) | common | Dispensing equipment posts no event |
| `ShellDollMixin` (`InventoryScreen`), `ShellCreativeScreenMixin` (`CreativeModeInventoryScreen`) | client | The doll's entity and the creative tab's layout are fixed in code |
| `ShellInventoryKeyMixin` (`MultiPlayerGameMode`) | client | The key is taken inside vanilla's key loop |
| `ShellDragonGearMixin` (`EnderDragonRenderer`) | client | That renderer has no layers and posts no event |

No packet and no synced attachment is added.
