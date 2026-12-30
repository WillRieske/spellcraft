# Spellcraft: Morph, piece 2, part 1 "movement" (design)

**Date:** 2026-12-29
**Status:** written, waiting for Will's review
**Target:** Minecraft Java 26.4.1, NeoForge 26.4.1.5-beta, Java 25, ModDevGradle
**Amends:** [`2026-11-13-morph-core-design.md`](2026-11-13-morph-core-design.md) ("the core spec"): §5 (the Abilities
window), §6.12 (steering), §6.19 (levitation and the shulker), §9 (piece 2), §14 (Steering, Special kinds) and §20 rows
17 to 20 (the dragon). Also the Abilities row of `2026-12-25-morph-part-5-design.md` §2.3.

"Core §6.12" is a paragraph of the core spec. A bare § number is a paragraph of this file; "D3" is a decision in
section 9. Where the two files disagree, this one wins. The build updates the core spec to match. Code cites this file as
`Morph Movement spec §2.1`.

## Summary

Until now every morphed player walks, whatever the mob. This part gives mobs that fly or swim their own movement.

- **Flying:** a bee, parrot, blaze or wither takes off with a double-jump. A bat, ghast, phantom, dragon and the like are
  always in the air. Space rises, sneak sinks. W keeps you level, as in Creative, or flies you where you look: you choose
  for each mob, on its info page or with the X key.
- **Swimming:** water mobs swim where you look and hover when still. Fish flop on land.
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

**2.1 Taking off.** A walker-flyer walks until the player presses jump twice within 7 ticks, as in Creative. It then flies.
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
Levitation and Slow Falling do nothing to a shell while it flies.

**2.8 Servers.** A server that forbids flying does not kick a player for flying in a shell of a flying kind.

**2.9 Vex and Bound Vex.** Their shells stop at blocks.

## 3. Flying style: key and button

**3.1** The style is remembered for each kind, on the player's own computer. It is the same in every world and on every
server, and nobody else sees it.

**3.2 The key.** X switches the style of the kind the player is in now and shows a short message above the hotbar: "Phantom:
fly where you look" or "Phantom: fly level". For a player who is not in a flying kind, the key does nothing. It is listed in
Controls with the other Spellcraft keys and can be changed.

**3.3 The button.** For a flying kind the player has, the info page's Abilities window has a button that shows the style and
switches it. It works whether or not the player is in that kind.

**3.4 The Abilities window.** For a kind the player has, it shows "Flies", "Swims" or neither, then the button for a flying
kind, then "More coming soon". For a kind the player does not have, it still says only "Coming soon".

**3.5 Known clash.** X is also Minecraft's "Load Hotbar Activator". It only acts in Creative, held together with a number
key. Loading a hotbar that way while in a flying kind also switches the style, and Controls shows both keys in red. Will
chose X knowing this (D2).

## 4. The dragon

**4.1** A dragon shell flies as an always-flyer. Its wings and jaw move while it flies.

**4.2 Breaking.** While the player holds a movement key, the dragon breaks the blocks its body is about to enter: beside it
in the direction it is pushed, and above it when it rises. Broken blocks drop nothing, as with Minecraft's dragon. "Its body"
is the shell's box, 16 wide and 8 tall.

**4.3 The ground stays.** The dragon never breaks a block below its feet, whatever the style. Sinking or diving onto the
ground lands it.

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

**5.3 Leaving the water.** The shell keeps its speed and then falls, so a fast swimmer that aims up leaps out.

**5.4 On land, floppers.** Fish, the tadpole, squid and guardians flop: each time they touch the ground they hop, and while a
movement key is held the hop goes that way. The jump key does nothing there.

**5.5 On land, the rest** walk. Dolphin, axolotl, frog and nautilus have their own walking speed, because the number Minecraft
stores for them is meant for water and is far too fast on land.

**5.6** Drying out and breath stay as core §6.18 says. Swimmers in lava move as today.

## 6. Jump bar and levitation

**6.1 The jump bar.** In a shell of a horse, donkey, mule, skeleton horse, zombie horse, camel, camel husk, nautilus or zombie
nautilus, Minecraft's own jump bar shows in the place of the experience bar, exactly as on a ridden horse. No saddle is needed.

**6.2** Holding jump fills the bar; letting go jumps, higher the fuller it is. A tap is a small jump. A horse rears and makes
its sound, as when ridden. These shells no longer hop while jump is held.

**6.3** Camels and nautiluses do in Minecraft what their bar is for: they dash forward, then wait for the bar to be ready
again. So a nautilus shell does not rise with the jump key; it rises by looking up. Sneak still sinks it.

**6.4** Llamas have no jump bar in Minecraft and keep their plain jump.

**6.5 Shulker and levitation.** A player in a shulker shell cannot have Levitation. A new one is refused, so not even its icon
shows; one the player already has goes away at once when they become a shulker. If it gets on the player by some other way, it
is removed on the next tick. A shulker bullet still does its damage. The effect does not come back after leaving the shape.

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
| Dolphin, nautilus, zombie nautilus | 1 |

Turtle and drowned keep Minecraft's walking speed.

## 8. Limits

- Another mod's flying or water mob walks, as today: the table names only Minecraft's kinds and the Bound Vex.
- The library does not keep a mob's own attributes (core §13), so every horse shell jumps with the kind's standard strength,
  not that of the horse collected.
- On a slow connection the dragon can wait briefly at a wall until the server has broken it.
- In the style "Level", a dragon whose rider looks steeply up while flying forward also breaks a ceiling close above it: the
  server does not know the style (§11).
- Dolphin's Grace does not speed up a swimmer shell.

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
| `spell.rules.MorphMotion` (pure core) | The math: input, yaw, pitch and style to a wanted velocity; easing toward it; the double-jump timer; which horizontal sides the dragon pushes at. No Minecraft types |
| `spell.rules.MorphMovement` (pure core) | The table by registry path: type (walker-flyer, always-flyer, swimmer), the speeds of section 7, flops or not |
| `morph.ShellMotion` | Moves a flying, swimming or flopping shell on the simulating side, and keeps its transient state (flying or not, jump timer) |
| `morph.FlyingStyles` | A common holder that answers a kind's style. It says "Level" unless the client has put its own answer in, so common code names no client class |
| `morph.DragonFlight` | The dragon's code, moved out of `Shells` (already 897 lines): flags, steering, parts, wing beat |
| `morph.DragonBreaking` | The server's block breaking (§12) |
| `client.morph.FlyingStyleSetting` | The X key, the message, and the client config list `morph.flyWhereYouLook` of kind ids |
| `client.morph.MorphInfoScreen` | The Abilities window of §3.4 |

## 11. Steering and sides

**11.1 The hook.** `LivingEntity.travelRidden` calls `this.travel(riddenInput)` only on the side that may simulate the shell.
`ShellSteeringMixin` gets a fourth `@WrapOperation`, on that call: for a shell that flies, swims in water or flops,
`ShellMotion` moves it instead. This one place passes by every kind's own `travel` and `travelInWater`, including the squid's,
which ignores its input. All other shells go on as today.

**11.2 One step.** Work out the wanted velocity, ease the velocity toward it, `move`, store the velocity. No gravity while
flying or swimming. The table's speed is multiplied by the movement-speed attribute's value over its base value, which carries
Speed and Slowness.

**11.3 Kinds that change the velocity themselves.** Each must still reach its table speed:

- Blaze and wither multiply their vertical speed by 0.6 in `aiStep`, before `travel`.
- A squid's `aiStep` overwrites its velocity after `travel`. `ShellMotion` therefore keeps the velocity it last chose and
  starts from that, not from the entity's, unless the entity was pushed (knockback must still work).
- Vexes set `noPhysics` during their tick. `ShellMotion` clears it around its own `move`, or the server would refuse moves that
  end in a block.
- Fish hop at random in `AbstractFish.aiStep`, and guardians in their own; the shell's hop replaces the direction.

**11.4 No packet.** The style, the flying state and the double-jump exist only on the simulating side. The server receives the
shell's position by the vanilla vehicle packet and checks it as it checks any vehicle. Other players' games get "on the ground
or not" the same way; the wings of parrots and bees are drawn from it. The bat shell must not be in its resting state.

**11.5 Fall damage and the floating kick.** The server works out falls from the vehicle's moves, so it must refuse them for
every flying kind: most are in Minecraft's `fall_damage_immune` tag or override `checkFallDamage`, the vex kinds are not. For
the kick, a new common Mixin wraps the `isFlyingVehicle()` call in
`ServerGamePacketListenerImpl.handleMoveVehicle`: true for a shell of a flying kind. No event sits there. The no-gravity flags
that core §14 gave the ghast, phantom and allay for this are then not needed and are removed; the dragon keeps its flags.

## 12. The dragon's blocks

**12.1 Client.** The dragon has no collision of its own, and the server refuses a vehicle move that ends inside a new block.
So on the simulating side the dragon now collides with blocks: it stops at them and slides along them. That alone ends the
pull-back.

**12.2 Server.** Each tick, for a dragon shell whose rider holds a movement key (`ServerPlayer.getLastClientInput`), the server
breaks what lies up to 2 blocks outside the shell's box on the sides the keys and the yaw point to, and above it when jump is
held or when forward is held and the rider looks up by more than 10 degrees. Never below the box's bottom. The horizontal
direction is the same in both styles, so the server does not need the style.

**12.3 Rules.** Per block: not air, not `dragon_transparent`, not `dragon_immune`, `CommonHooks.canEntityDestroy` agrees, and
`MorphRoom`'s `mayBreak` for the rider, shared rather than copied. `level.removeBlock`, no drops, and vanilla's level event 2008
for one broken block a tick.

**12.4 Try this first.** Two blocks at 0.7 blocks a tick is about three ticks of lead. The first build step proves with a real
client that the dragon flies through a hill without jerking; if it waits at each block, raise the reach.

**12.5 Wings.** With the no-AI flag `EnderDragon.aiStep` pins `flapTime` to 0.5, which holds wings and jaw still. The tick
handler, which runs after it, sets `oFlapTime` and `flapTime` from its own counter on the client. If the sitting pose of the
hovering phase looks wrong in flight, that is a finding for the playtest.

## 13. The jump bar

**13.1** The client shows the bar when `LocalPlayer.jumpableVehicle()` answers: the controlled vehicle implements
`PlayerRideableJumping` and `canJump()` is true. The bar, the charge, the packet and the sound are vanilla's from there.

**13.2** What stops it today is the saddle. `canJump` and `onPlayerJump` of `AbstractHorse`, `Camel` and `AbstractNautilus` ask
`isSaddled()`. A common Mixin on each wraps that call: true for a shell of a kind in §6.1. Both sides need it, because the
server also asks `canJump` before the start of a jump. A llama's answer stays as it is. No event covers these calls.

**13.3** The jump itself runs in the kind's own `tickRidden`, which the shell steering replaces. For these kinds
`ShellSteeringMixin` calls the original `tickRidden` first and then turns the shell, without passing the jump key on: vanilla
jumps only while `isJumping()` is false.

**13.4** In water a nautilus shell moves by §5.2, and its dash is a push that `ShellMotion` must let through and ease out
(§11.3, knockback).

## 14. Levitation

`ShellEffects` gets one question, "does this shell's kind refuse this effect": vanilla's `canBeAffected`, or a shulker and
Levitation. `ShellEffects.onApplicable` and `Morphing.become` both ask it. `ShellEffects.onRiderTick` also removes Levitation
from the rider of a shulker shell, before the shared effects are copied.

## 15. Errors and odd cases

- A kind id in the client config that does not exist, or does not fly, is ignored.
- A player who logs in, or finishes a change, in a walker-flyer in the air is not flying: it falls without damage and can
  double-jump.
- A rider with a screen open sends no keys, so the shell hovers.
- A shell that sleeps, is changing back or is a dragon that is dying is not moved by `ShellMotion`.

## 16. Tests

- **Unit and jqwik** (`MorphMotion`, `MorphMovement`): "Level" never changes the height without jump or sneak; no input ever
  gives more than the kind's speed; looking level, both styles agree; no key eases to a stop; the double-jump window's edges.
  Run pitest after it and update `docs/mutation-testing.md`.
- **GameTests**, with the server-simulated mock rider:
  - each kind in the table reaches its speed within 10 percent, forward, up and down; each hovers without input;
  - take-off, both ways to land, no fall damage for each flying kind;
  - the squid swims, a cod flops toward the input, a dolphin leaves the water;
  - the dragon breaks a wall beside it and a ceiling, leaves the floor, obsidian, and everything with mob griefing off, and
    breaks nothing without a key held;
  - the jump bar kinds answer `canJump` without a saddle, a llama does not; a full charge jumps higher than a tap; the same
    unsaddled mobs that are not shells still answer false;
  - a shulker shell's rider refuses Levitation, loses it on morphing, and loses one forced on; a cow shell's rider keeps it;
  - a completeness test: every vanilla kind that steers with `FlyingMoveControl`, has the flying-speed attribute, or uses water or
    amphibious navigation is in the table, or in a short list of exceptions with a reason each.
- **`runData`** proves that the new Mixins apply.
- **What no test can see**, because a mock player has no client: the real vehicle packets, the kick, the bar and the key. They
  are playtest items: the feel and speed of each kind, both styles, the dragon through a hill and landing on grass, the bar, the
  X key in Survival and Creative, a dedicated server with `allow-flight=false`.
- **Pictures** (`runPictures`) of the Abilities window for a flying, a swimming and a plain kind, and of the dragon in flight.

## 17. Build order

1. The dragon's collision and breaking, tried in a real client (§12.4): it is the riskiest.
2. The pure core and the table.
3. Flying, with fall damage and the kick.
4. The style: config, key, button, Abilities window.
5. Swimming and flopping.
6. The jump bar.
7. Levitation (independent, small).
8. Docs: the core spec, `CLAUDE.md` (the Mixin list), `docs/api-notes.md`, the playtest checklist.
