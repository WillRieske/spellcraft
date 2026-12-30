# Spellcraft: Morph, piece 2, part 1 "movement" (design)

**Date:** 2026-12-29
**Status:** implemented 2026-12-30 via `2026-12-29-morph-movement.md`
**Target:** Minecraft Java 26.4.1, NeoForge 26.4.1.5-beta, Java 25, ModDevGradle
**Amends:** [`2026-11-13-morph-core-design.md`](2026-11-13-morph-core-design.md) ("the core spec"): §5 (the Abilities
window), §6.12 (steering), §6.19 (levitation and the shulker), §9 (piece 2), §14 (Steering, Special kinds), §16 (build
steps), §18 (tests) and §20 rows 17 to 20 (the dragon). Also the Abilities row of `2026-12-25-morph-part-5-design.md` §2.3.

"Core §6.12" is a paragraph of the core spec. A bare § number is a paragraph of this file; "D3" is a decision in
section 9. Where the two files disagree, this one wins. The build updates the core spec to match. Code cites this file as
`Morph Movement spec §2.1`.

## Summary

Until now every morphed player walks, whatever the mob. This part gives mobs that fly or swim their own movement.

- **Flying:** a bee, parrot, blaze or wither takes off with a double-jump. A bat, ghast, phantom, dragon and the like are
  always in the air. Space rises, sneak sinks. W keeps you level, as in Creative, or flies you where you look: you choose
  for each mob, on its info page or with the X key.
- **Swimming:** water mobs swim where you look and hover when still. Fish and dolphins flop on land.
- **The dragon** breaks the blocks it flies into, but not the ground it lands on.
- **Horses** and their like get Minecraft's jump strength bar: hold space to charge, let go to jump.
- **The shulker** shape cannot have the Levitation effect.

Piece 2 has three parts: this one, then the attacks of the first five mobs, then the other mobs' attacks with the rest of
the Abilities window and the friendliness rule.

## Key terms

| Term | Meaning |
|---|---|
| **Kind** | A type of mob, such as "wolf". |
| **Shell** | The real mob a morphed player sits in and steers. |
| **Rider** | The player inside the shell. |
| **Walker-flyer** | A kind that walks and can take off: bee, parrot, blaze, wither. |
| **Always-flyer** | A kind that is always in the air: bat, ghast, happy ghast, phantom, allay, vex, Bound Vex, ender dragon. |
| **Swimmer** | A kind with its own movement in water. |
| **Flying style** | What W does in the air: "Level" (height stays) or "Where you look" (up and down too). |
| **Jump bar** | Minecraft's bar that fills while a horse's rider holds space. |
| **Simulating side** | The side that works out a shell's movement: the rider's own game in play, the server for a test's mock player. |

---

## Part A: What it does

## 1. Scope

**In:** flying, swimming, flopping, the dragon's block breaking and wings, the flying style with its key and button, the
jump bar, the shulker's levitation rule.

**Out:** attacks; dashes and special moves other than the jump bar's; the shulker's movement (it teleports, which goes with
the attacks); a vex passing through blocks (piece 3); land mobs in water, which stay as they are; chickens, which still only
flutter down.

## 2. Flying

**2.1 Taking off.** A walker-flyer walks until the player presses jump twice, at most 6 ticks apart, as in Creative (its
timer of 7 also counts the first tick). It then flies.
This works on the ground and in the air.

**2.2 Landing.** A walker-flyer stops flying when it touches the ground while sinking, or when the player double-jumps
again, and then falls. An always-flyer never stops; on the ground it rests there and can rise at any time.

**2.3 Rising and sinking.** Jump rises and sneak sinks, in both styles. With both held, or neither, height does not change
(except by looking, in the style "Where you look"). With no key held the shell hovers.

**2.4 Style "Level".** Forward, back and sideways keep the height, wherever the player looks. Every kind starts with this
style, the dragon too, which until now flew where its rider looked.

**2.5 Style "Where you look".** Forward goes along the line of sight, up and down included, and back goes the other way.
Sideways stays level.

**2.6 Speed.** Each kind has its own (section 7). Moving in several directions at once is not faster. The shell speeds up
and slows down over a few ticks. The Speed and Slowness effects change flying speed as they change walking speed. In water a
flying shell goes at half speed.

**2.7 No costs.** Flying has no time limit and costs no extra hunger. A shell of a flying kind takes no damage from falling.
A player who changes back in the air falls only from there: what the shell sank before does not count.
Levitation and Slow Falling do nothing to a shell while it flies.

**2.8 Servers.** A server that forbids flying does not kick a player for flying in a shell of a flying kind, nor in a shell
that is a Ghast, a Phantom or an Allay by class (a subclass from another mod has no row in the table).

**2.9 Vex and Bound Vex.** Their shells stop at blocks.

## 3. Flying style: key and button

**3.1** The style is remembered for each kind, on the player's own computer. It is the same in every world and on every
server, and nobody else sees it.

**3.2 The key.** X switches the style of the kind the player is in now and shows a short message above the hotbar: "Phantom:
fly where you look" or "Phantom: fly level". For a player who is not in a flying kind, the key does nothing. It is listed in
Controls with the other Spellcraft keys and can be changed.

**3.3 The button.** For a flying kind the player has, the info page's Abilities window has a button that shows the style and
switches it. Its text is "Fly: level" or "Fly: look", because the window is 76 pixels wide; pointing at it explains the style. It works whether or not the player is in that kind.

**3.4 The Abilities window.** For a kind the player has, it shows "Flies", "Swims" or neither, then the button for a flying
kind, then "More coming soon". For a kind the player does not have, it still says only "Coming soon".

**3.5 Known clash.** X is also Minecraft's "Load Hotbar Activator". It only acts in Creative, held together with a number
key. Loading a hotbar that way while in a flying kind also switches the style, and Controls shows both keys in red. Will
chose X knowing this (D2).

## 4. The dragon

**4.1** A dragon shell flies as an always-flyer. Its wings and jaw move while it flies.

**4.2 Breaking.** While the player holds a movement key, the dragon breaks the blocks its body is about to enter: beside it
in the direction it is pushed, and above it when it rises. "Its body" is the shell's box, 16 wide
and 8 tall. Broken blocks drop nothing, as with Minecraft's dragon, but what a container held is not lost: a broken chest spills its
contents, and so does a broken shulker box (the box itself drops nothing). The rule is general: after the removal, a block
entity that is a container and still holds items gets them spilled. A block that hung on a broken one (a torch, half a
door, a sign, a bed half) is updated by vanilla and can drop as an item; no removal flag stops that. It also clears what its body is already in, such as leaves and grass, while a key that moves it is held.

**4.3 The ground stays.** The dragon never breaks a block below its feet, whatever the style. A block is below the feet when the
top of its shape is at or below the bottom of the body, so a slab or a path it stands on stays too. Sinking or diving onto the
ground lands it; diving at a hillside slides it down the slope.

**4.4 What does not break.** Blocks in Minecraft's `dragon_immune` tag (bedrock, obsidian, end stone, iron bars and others),
and any block when mob griefing is off, when another mod forbids it, or when the player could not break it themself (spawn
protection, adventure mode). Fire and the light block, which vanilla's dragon flies through (`dragon_transparent`), are left.

**4.5** At a block that does not break, the dragon stops, or slides along it. It is not pulled back.

**4.6** Nothing breaks this way during the three seconds of a change; core §6.5 and §6.6 rule there.

## 5. Swimming

**5.1 Who.** Cod, salmon, tropical fish, pufferfish, tadpole, squid, glow squid, dolphin, guardian, elder guardian, nautilus,
zombie nautilus, axolotl, turtle, frog and drowned.

**5.2 In water** the shell swims where the player looks, with no style setting. Jump rises, sneak sinks, and with no key held
it hovers and does not sink. Each kind has its own speed (section 7). Speed and Slowness count, as in §2.6.

**5.3 Leaving the water.** The shell keeps its speed and then falls, so a fast swimmer that aims up leaps out. A swimmer that
pushes against a bank one block high climbs out, as mobs do.

**5.4 On land, floppers.** Fish, the tadpole, squid, guardians and the dolphin flop: each time they touch the ground they hop, and while a
movement key is held the hop goes that way. The jump key does nothing there.

**5.5 On land, the rest** walk. Axolotl, frog and nautiluses have their own walking speed, because the number Minecraft
stores for them is meant for water and is far too fast on land.

**5.6** Drying out and breath stay as core §6.18 says. Swimmers in lava move as today.

**5.7 World forces.** Water currents, bubble columns and slime do not move a shell that flies, swims or flops: the shell's
velocity is its own (§11), and what the world adds to it inside a tick is overwritten. A dolphin or nautilus shell hovers in a
river current, a waterfall or a bubble column, and a flopper does not bounce on slime. Hits and explosions still move it
(§11.7).

## 6. Jump bar and levitation

**6.1 The jump bar.** In a shell of a horse, donkey, mule, skeleton horse, zombie horse, camel, camel husk, nautilus or zombie
nautilus, Minecraft's own jump bar shows in the place of the experience bar, exactly as on a ridden horse. No saddle is needed.
A baby keeps the bar too: vanilla refuses a baby a saddle, but a library entry can be a baby, and the bar does not ask the age.

**6.2** Holding jump fills the bar; letting go jumps, higher the fuller it is. A tap is a small jump. A horse rears and makes
its sound, as when ridden. These shells no longer hop while jump is held. In water they float
or sink as when ridden, except that a skeleton horse, which Minecraft lets sink, still rises with the jump key as today.

**6.3** Camels and nautiluses do in Minecraft what their bar is for: they dash forward, then wait for the bar to be ready
again. So a nautilus shell does not rise with the jump key; it rises by looking up. Sneak still sinks it.

**6.4** Llamas have no jump bar in Minecraft and keep their plain jump.

**6.5 Shulker and levitation.** A player in a shulker shell cannot have Levitation. A new one is refused, so not even its icon
shows; one the player already has goes away at once when they become a shulker. If it gets on the player by some other way, it
is removed on the next tick. A shulker bullet still does its damage. The effect does not come back after leaving the shape. Only if the
change itself runs backward (core §6.6) does the player get it back, as with every effect a change takes.

## 7. Speeds

Blocks per second at full speed. **All are first guesses for the playtest**, kept in one table. For comparison: walking is about
4.3, sprinting 5.6, Creative flight 11.

| Flying | Speed |
|---|---|
| Ender dragon, phantom | 14 |
| Wither, vex, Bound Vex | 10 |
| Bat, bee, parrot, allay | 8 |
| Blaze, ghast, happy ghast | 5 |

| Swimming | Speed |
|---|---|
| Dolphin | 11 |
| Nautilus, zombie nautilus | 8 |
| Guardian | 7 |
| Salmon | 6 |
| Cod, tropical fish, squid, glow squid, axolotl, turtle, frog, drowned | 5 |
| Elder guardian, tadpole | 4 |
| Pufferfish | 3 |

| Walking on land | Speed |
|---|---|
| Frog | 3 |
| Axolotl | 2 |
| Nautilus, zombie nautilus | 1 |

Turtle and drowned keep Minecraft's walking speed.

## 8. Limits

- Another mod's flying or water mob walks, as today: the table names only Minecraft's kinds and the Bound Vex.
- The library does not keep a mob's own attributes (core §13), so every horse shell jumps with the kind's standard strength,
  not that of the horse collected.
- On a slow connection the dragon can wait briefly at a wall until the server has broken it.
- The server does not know the style (§11). In "Level" a glance up with forward held breaks only what touches the top of the
  dragon (a quarter block of reach up), never a roof it does not reach; the jump key reaches 4 blocks up in either style
  (§12.2).
- Dolphin's Grace does not speed up a swimmer shell.
- Currents, bubble columns and slime do not move a shell that flies, swims or flops (§5.7).
- A Speed effect from a command, at about level 20 and up, makes a shell go more than 3 blocks a tick. The server's "moved
  too quickly" check (10 blocks of moves since the tick began) then fires after a short lag and the rider rubber-bands. There
  is no cap; the player must give the effect to themself.
- A look up of less than 2 degrees does not break a ceiling; the dragon slides along it.
- Other players may see a dolphin's tail beat less than it should: its picture reads a speed the server does not have.
- In Creative, a double-jump in a jump bar shape can turn on the player's own Creative flight, as on a ridden horse. It shows
  after changing back.

## 9. Decisions

1. **D1.** Both flying styles, one setting for each kind, "Level" by default (Will).
2. **D2.** The setting is on the info page and on a key, and the key is X in spite of the clash (Will).
3. **D3.** The style is a client setting. The rider's game already works out the movement, so no packet is needed.
4. **D4.** The dragon never breaks the ground below it. Otherwise each landing digs a pit 16 blocks wide.
5. **D5.** Swimming has no style setting: a player also swims where they look.
6. **D6.** Horse shells get the jump bar (Will). Every kind that has the bar in Minecraft gets it, because the bar is one
   mechanism there; camels and nautiluses use it for their dash.
7. **D7.** A shulker shell refuses Levitation (Will asked for instant removal). Refusing is the same rule as "a kind's
   immunities" (core §6.19), and the removal each tick stays as a safety net.
8. **D8.** The shulker's movement waits for the attacks part.

---

## Part B: How to build it

## 10. Units

| Unit | Job |
|---|---|
| `spell.rules.MorphMotion` (pure core) | The math: input, yaw, pitch and style to a wanted velocity; easing toward it; the double-jump timer; how far the dragon reaches (`reach`); how a hit's change of velocity is shared between the steered part and the push (`absorb`). No Minecraft types |
| `spell.rules.MorphMovement` (pure core) | The table by registry path: type (walker-flyer, always-flyer, swimmer), the speeds of section 7, flops or not |
| `morph.ShellMotion` | Moves a flying, swimming or flopping shell on the simulating side. Its state (flying or not, jump timer, own velocity, a test's style) is an unsaved, unsynced data attachment on the shell: in singleplayer both sides share static fields, so a static map would mix the two copies |
| `spell.rules.FlyingStyleList` (pure core) | The kinds that fly where their rider looks, as the client config keeps them: switching one, and whether some key presses switch the style (an odd number does) |
| `morph.FlyingStyles` | A common holder that answers a kind's style. It says "Level" unless the client has put its own answer in, so common code names no client class. A test sets a style on one shell's state instead, because GameTests share one server |
| `morph.DragonFlight` | The dragon's code, moved out of `Shells` (already 897 lines): flags, steering, parts, wing beat |
| `morph.DragonBreaking` | The server's block breaking (§12) |
| `client.morph.FlyingStyleSetting` | The X key, the message, and the client config list `morph.flyWhereYouLook` of kind ids |
| `client.morph.MorphInfoScreen` | The Abilities window of §3.4 |

## 11. Steering and sides

**11.1 The hook.** `LivingEntity.travelRidden` calls `this.travel(riddenInput)` only on the side that may simulate the shell.
`ShellSteeringMixin` gets a fourth `@WrapOperation`, on that call: for a shell that flies, swims in water or flops,
`ShellMotion` moves it instead. This one place passes by every kind's own `travel` and `travelInWater`, including the squid's,
which ignores its input. All other shells go on as today.

While `ShellMotion` moves a shell, `turnToRider` gives it `setJumping(false)`; otherwise vanilla adds its own jump or its own
rise in a fluid a tick later. Only a walker-flyer that is not flying and a swimmer that walks on land get the jump key, and never a
nautilus (§13.3).

**11.2 One step.** The velocity has two parts. The **steered** part eases toward the wanted velocity, over a few ticks. The
**push** part holds knockback and dashes, and shrinks to 0.9 of itself each tick, as vanilla's do. The shell moves by the sum,
and both parts lose what a collision stops. No gravity while flying or swimming. The table's speed is multiplied by the
movement-speed attribute's value over its base value, which carries Speed and Slowness. At a bank, `ShellMotion` repeats
the test of vanilla's `jumpOutOfFluid`, which is protected and which it passes by.

**11.3 Kinds that change the velocity themselves.** Each must still reach its table speed. Before its tick: blaze (only while it
sinks) and wither multiply the vertical speed by 0.6; fish and guardians hop on the ground at random; the jump key acts. After
`travel`: a squid sets or shrinks its velocity; a bat and a sinking parrot multiply the vertical speed by 0.6; a dolphin on
the ground is thrown up with a random turn. The rules:

- `ShellMotion` never reads its own velocity back from the entity. At `EntityTickEvent.Post` it records the entity's velocity;
  at the next `Pre`, the difference from that record is a push (a hit, an explosion) and joins the push part.
- For a nautilus it measures the velocity before and after the kind's `tickRidden`; the difference is the dash.
- A flopper's hop is `ShellMotion`'s own: a hop up, and forward to the input. The kinds' random hops and turns are overwritten.
- A frozen bat: a new bat rests, and a resting bat cannot move. `Shells.onShellTick` calls `setResting(false)` on a bat shell
  every tick on the server.
- Vexes and the Bound Vex set `noPhysics` during their tick. `ShellMotion` clears it around its own `move`, or the server would
  refuse moves that end in a block.

**11.4 No packet.** The style, the flying state and the double-jump exist only on the simulating side. The server receives the
shell's position by the vanilla vehicle packet and checks it as it checks any vehicle. Other players' games get "on the ground
or not" the same way; the wings of parrots and bees are drawn from it. A guardian's spikes follow a synced flag that only its brain sets, so the
server sets it from the shell's movement.

**11.5 Fall damage and the floating kick.** The server adds every downward vehicle move to the shell's fall distance and never
takes a climb off, and `Shells.release` and `Shells.enter` hand that distance to the player and to the next shell. So
`Shells.onShellTick` calls `resetFallDistance()` on every shell of a flying kind, every tick, flying or not (the server does not
know which). `LivingFallEvent` is canceled for these shells too; it comes before the rider gets a share of the fall. The vex, the
Bound Vex and the ender dragon need this for damage as well: Minecraft does not protect them from falls. For
the kick, a new common Mixin wraps the `isFlyingVehicle()` call in
`ServerGamePacketListenerImpl.handleMoveVehicle`: true for a shell of a flying kind. No event sits there. The no-gravity flags
that core §14 gave the ghast, phantom and allay for this are then not needed and are removed; the dragon keeps its flags.
A saved shell that still has the flag is harmless.

**11.6 Walking speeds.** `Shells.riddenSpeed` returns, for a kind with a walking speed in section 7, that speed / 43.2 (a player's
attribute of 0.1 walks 4.32 blocks a second), times the attribute's value over its base value.

**11.7 Knockback today.** `travelRidden` sets the server's velocity to zero each tick, so a real rider's shell may already lose
knockback before it is sent. The build finds this out first, from the source (the order of the hit, the tick and the motion packet).
If it is lost today, this part does not have to add it, and the
playtest list says so.

A hit that reaches the rider's game changes the shell's velocity against the steering as often as along it (the packet is
absolute, and carries only the hit). `MorphMotion.absorb` shares such a change out: the part of it that points against the
steered velocity takes from the steered part first, and the rest is added to the push. The velocity right after the hit is
exactly the one the packet carried. The steering then comes back by halves each tick, while a push fades by a tenth, so a hit
from behind at full speed does not hold the shell back for long (api-notes §37 has the times).

## 12. The dragon's blocks

**12.1 Client.** The dragon has no collision of its own, and the server refuses a vehicle move that ends inside a new block.
So on the simulating side the dragon now collides with blocks: it stops at them and slides along them. That alone ends the
pull-back. `noPhysics` is cleared only around the dragon's own `move` there, then restored; the server's copy keeps it.

**12.2 Server.** Each tick, for a dragon shell whose rider holds a movement key (`ServerPlayer.getLastClientInput`), the server
breaks what lies in one region: the shell's box stretched by the reach along the horizontal push, and stretched up by the reach
when the dragon can rise, as one box, so the edge ahead and above is in it. The jump key without sneak reaches the whole 4 blocks up. A look alone (forward held and the rider looks up, or back held and
it looks down, by 2 degrees or more) reaches up only 0.25 block, unless the server saw the dragon rise by more than 0.25 block
since its last tick (the height is kept in the shell's unsynced state): then it reaches 4. The two distances are one constant,
`MorphMotion.GLANCE_REACH`: a climb slower than that is covered by the quarter-block reach itself, and a faster one is a real
climb. Before, any rise counted, so for a few ticks after a tap of jump in "Level" a glance up broke 4 blocks above. So a glance up in "Level" breaks no roof the dragon
never reaches, while in "Look" a dragon that touches a ceiling breaks it, rises, and from then on breaks 4 blocks ahead
and above. `MorphMotion.reach` holds the rule. A block whose
shape ends at or below the box's bottom is left; the scan starts at `floor(minY)`. The horizontal direction is the same in both
styles, so the server does not need the style.

**12.3 Rules.** First, once a tick: `EventHooks.canEntityGrief`; if it says no, nothing is scanned. Then per block: not air, not `dragon_transparent`, not `dragon_immune`, `MorphRoom`'s `mayBreak` for the rider (shared rather
than copied), the block's own `canEntityDestroy`, and last the events: `LivingDestroyBlockEvent` for the dragon, then
NeoForge's `BreakBlockEvent` for the rider, the event a claim mod watches for a player who mines. A canceled event keeps the
block, and the position is not asked again for 20 ticks. A claim mod that sends the player a message for each refusal can
therefore send many beside a claim, since each refused block is asked about once every 20 ticks; the playtest list has it. `CommonHooks.fireBlockBreak` is not used: it also asks the held
item and sends a packet for every refused block. A liquid stays: the dragon
does not collide with it. `level.removeBlock`, no drops, and vanilla's level event 2008
for one broken block a tick.

**12.4 Try this first.** The reach starts at 4 blocks: about six ticks of lead at 0.7 blocks a tick, four with Speed II. The first
build step proves with a test that sends vehicle-move packets that the server accepts the dragon's moves through a wall. The feel, and flying at a hillside from above, are
playtest items; the reach is one constant. The server breaks from the last vehicle-move packet it accepted, so on a fast climb
its copy of the dragon is up to about a block and a half below the rider's: it can break a little terrain ahead that lies
under the rider's real feet. A descent errs on the safe side. This is a playtest point.

**12.5 Wings.** With the no-AI flag `EnderDragon.aiStep` pins `flapTime` to 0.5, which holds wings and jaw still. The tick
handler, which runs after it, sets `oFlapTime` and `flapTime` from its own counter on the client, after its `move`: `move` can
also play the flap sound, which would then sound twice. If the sitting pose of the
hovering phase looks wrong in flight, that is a finding for the playtest.

## 13. The jump bar

**13.1** The client shows the bar when `LocalPlayer.jumpableVehicle()` answers: the controlled vehicle implements
`PlayerRideableJumping` and `canJump()` is true. The bar, the charge, the packet and the sound are vanilla's from there.

**13.2** What stops it today is the saddle. `canJump` and `onPlayerJump` of `AbstractHorse` and `AbstractNautilus`, and `onPlayerJump` of `Camel`, ask
`isSaddled()` (`Camel.canJump` asks `refuseToMove()` and then `super.canJump()`, so `AbstractHorse`'s test serves it). A common
Mixin on each wraps that call: true for a shell of a kind in §6.1. Both sides need it, because the
server also asks `canJump` before the start of a jump. A llama's answer stays as it is. No event covers these calls.

**13.3** The jump itself runs in the kind's own `tickRidden`, which the shell steering replaces. For these kinds
`ShellSteeringMixin` calls the original `tickRidden` first and then turns the shell, without passing the jump key on: vanilla
jumps only while `isJumping()` is false. In a liquid, a kind that is not in `can_float_while_ridden` and is not a nautilus (the
skeleton horse) still gets the jump key.

**13.4** In water a nautilus shell moves by §5.2, and its dash is a push (§11.2, §11.3).

## 14. Levitation

`ShellEffects` gets one question, "does this shell's kind refuse this effect": vanilla's `canBeAffected`, or a shulker and
Levitation. `ShellEffects.onApplicable` and `Morphing.become` both ask it. `ShellEffects.onRiderTick` also removes Levitation
from the rider of a shulker shell, before the shared effects are copied.

## 15. Errors and odd cases

- A kind id in the client config that does not exist, or does not fly, is ignored.
- A player who logs in, or finishes a change, in a walker-flyer in the air is not flying: it falls without damage and can
  double-jump.
- A rider with a screen open sends no keys, so the shell hovers.
- A sleeping rider's shell and a dying dragon do not move. During a change the shell moves as usual, as core §6.3 says; the
  rider's game does not know that a change is running.

## 16. Tests

- **Unit and jqwik** (`MorphMotion`, `MorphMovement`): "Level" never changes the height without jump or sneak; no input ever
  gives more than the kind's speed; looking level, both styles agree; no key eases to a stop; the double-jump window's edges.
  Run pitest after it and update `docs/mutation-testing.md`.
- **Test traps.** `MorphTestSupport.shell` builds a shell with no AI and no gravity and without `Shells.apply`. That hides the
  dolphin's hop and all gravity, so the land and fall tests clear both flags; the hover tests of a bat and a phantom keep no AI.
  The breaking tests must call `setLastClientInput`.
- **Existing tests to change:** `ShellSetupGameTests` (no-gravity flag of ghast, phantom, allay), `ShellSteeringGameTests`
  (`NOT_STEERED` keeps only the shulker), `ShellDragonGameTests.climbsWhenItsRiderLooksUp` (needs the style "Where you look").
- **GameTests**, with the server-simulated mock rider:
  - each kind in the table reaches its speed within 10 percent, forward, up and down (a nautilus goes up only by looking up,
    §6.3); each hovers without input;
  - take-off, both ways to land, no fall damage for each flying kind; after sinking 30 blocks and changing back in the air, the
    player's fall distance is near 0;
  - the squid swims, a cod and a dolphin flop toward the input and ignore jump, a dolphin leaps out of the water, a turtle
    climbs a one-block bank; frog, axolotl and nautilus walk at their speed;
  - the dragon breaks a wall beside it, a ceiling, and the edge between when it climbs forward or backward; it leaves the
    floor, a slab it stands on beside full blocks, obsidian, and everything with mob griefing off, and
    breaks nothing without a key held;
  - the jump bar kinds answer `canJump` without a saddle, a llama does not; a full charge jumps higher than a tap; the same
    unsaddled mobs that are not shells still answer false;
  - a shulker shell's rider refuses Levitation, loses it on morphing, and loses one forced on; a cow shell's rider keeps it;
  - a skeleton horse shell rises in water with the jump key;
  - a completeness test: every vanilla kind that steers with `FlyingMoveControl`, has the flying-speed attribute, or uses water or
    amphibious navigation is in the table (no kind needs an exception, so the test has none). Those marks miss the bat,
    blaze, phantom, vex, squid and dragon, so the test also pins the full list of vanilla mob ids: a new mob fails it until
    somebody sorts it.
- **`runData`** proves that the new Mixins apply.
- **What no test can see**, because a mock player has no client: the real vehicle packets, the kick, the bar and the key. They
  are playtest items: the feel and speed of each kind, both styles, the dragon through a hill and landing on grass, the bar, the
  X key in Survival and Creative, a dedicated server with `allow-flight=false`, and the bar
  with the locator bar on (it then shows only while charging, as in Minecraft).
- **Pictures** (`runPictures`) of the Abilities window for a flying, a swimming and a plain kind, and of the dragon in flight.

## 17. Build order

1. The pure core and the table.
2. Flying, with fall damage and the kick.
3. The dragon's collision and breaking (§12.4): the riskiest, as early as its base allows.
4. Swimming and flopping.
5. The jump bar.
6. Levitation (independent, small).
7. The style: config, key, button, Abilities window.
8. Mutation tests and pictures (`pitest`, `runPictures`), then the docs: the core spec, `CLAUDE.md` (the Mixin list), `README.md`, `docs/api-notes.md`, the playtest checklist. (The javadoc of `ShellSteeringMixin` was corrected in step 5, where its Mixin was written.)

## 18. As built

The plan is `2026-12-29-morph-movement.md`. The design above was built as written, except for these differences. The core
spec's section 25 records the same, with what is left for later parts.

- **Order.** Section 17 now lists the plan's order. The mutation tests and the pictures are part of the last step.
- **The dragon's break rule** is taken apart: the cheap rules and the rider's rights are asked before `CommonHooks.canEntityDestroy`'s
  event, because a dragon beside protected land would otherwise cost about three events a block each tick (§12.3). The branch
  review then added `BreakBlockEvent` for the rider as the last rule (not `CommonHooks.fireBlockBreak`, which also asks the
  held item and sends a packet for each refused block), and a memory of refused positions for 20 ticks, so a claim mod that
  watches only the player's break event is asked, and not 4,800 times a tick.
- **What the dragon spills and where it reaches (branch review, 2026-12-30).** A container block entity that still holds items
  after the removal gets them spilled, so a broken shulker box loses nothing (§4.2). A look alone reaches up 0.25 block until
  the server sees the dragon rise since its last tick, then 4 (§12.2): the server does not know the style, and in "Level" a
  glance up must not break a roof the dragon never reaches. A real-packet GameTest (`a_dragon_that_looks_up_climbs_through_a_thick_ceiling`)
  climbed 9.8 blocks in 14 ticks through a ceiling six blocks thick with no stalled tick.
- **A hit's velocity.** The packet that carries a hit is absolute, as for any vehicle its rider simulates. `onTickStart`
  shares the difference between the recorded velocity and the entity's with `MorphMotion.absorb`: the part against the steering
  takes from the steered part first, and the rest is added to the push, so that steered plus push equals the packet's
  velocity, and a packet of exactly zero is skipped. The branch review changed this from "all of it is push", which held a
  fast shell back for 14 to 44 ticks after a hit from behind; now it takes 3 ticks to be within 10 percent of full speed. The
  answer for each order of attacker and shell is in `docs/api-notes.md` §37 (§11.7).
- **Other branch review fixes (2026-12-30).** A Ghast, Phantom or Allay by class may float on a server that forbids flying
  (§2.8). A baby keeps the jump bar (§6.1). The server copy of a real rider's shell has a GameTest. CI runs `./gradlew runData`
  as a step of its own. `FlyingStyleSourceCheck.check(boolean)`, `FlyingStyleList.switches` and a caught config write failure
  (`ClientConfig.setFlyWhereYouLook`: the loader's write code throws unchecked) are new. Currents, bubble columns and slime do
  not move a shell (§5.7), and a Speed effect of about level 20 and up runs into the server's "moved too quickly" check (§8).
- **The steering sweep** steers each kind for 12 ticks, not 6, because a nautilus now walks slowly. The squid and glow squid
  steer now, so `NOT_STEERED` keeps only the shulker (§16).
- **The turtle test** starts 0.1 block higher, because `Entity.isFree` refuses a box that touches a block with any fluid.
- **Style key.** Queued presses in one tick count together: an odd number switches the style once, an even number not at all.
  A new `FlyingStyleSourceCheck` fails `runData` when the client's entry point does not set the style source, which a unit
  test cannot see. `ClientConfig.flyWhereYouLook` keeps text that is not a kind's id, drops an entry that is not text when
  NeoForge corrects the file, and resets to empty if no text entry is left.
- **Mutation tests.** `MorphMotion` (with `Velocity`, `Flight` and `Split`), `MorphMovement` and `FlyingStyleList` were run again after the branch
  review: the equivalent survivors are `MorphMotion:173`, `:187` and `:224` (`docs/mutation-testing.md`).
- **Pictures.** `page.png`, `page-hints.png`, `page-flyer.png`, `page-swimmer.png`, `library.png`, `ender-dragon.png` and
  `walking-ender-dragon.png` in `docs/images/morph`. No fault was found in them. They cannot show forward flight.
- **Left for the playtest:** everything in the checklist section "Morph (Movement: flying, swimming, the jump bar)".
