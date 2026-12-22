# Playtest checklist: Spellcraft

Run `powershell -ExecutionPolicy Bypass -File scripts\Deploy-TestEnv.ps1` (checks, GameTests, then the client), or `./gradlew runClient`. Create a Creative world (superflat is easiest) and take the
*Scroll of Upside-Down* from the Tools & Utilities tab. Tick each item; record anything odd
under **Findings** with what you did and what you saw.

Config used below (all in one place): for the mid-roll items set the client config `transitionSeconds = 10` (the sideways point then lasts several seconds; at the default 1 s it is gone in half a second). For the "run out" item set the server config `durationSeconds` low. Restore the defaults afterwards (`transitionSeconds = 1.0`, `durationSeconds = 180`). The Trailing section names its own server settings (`trailing.durationSeconds`, default 480; `trailing.maxTrailBlocks`, default 1024) where it uses them.

## Cast and roll

- [ ] The scroll's inventory/hotbar icon is a parchment with a purple down-arrow (not the plain paper item).
- [ ] Right-click: over ~1 s the view does a smooth half barrel roll; grass ends up across the top.
- [ ] The effect icon (purple down-arrow) and a 3:00 countdown show in the HUD and inventory.
- [ ] Sneak + right-click: the view keeps turning **the same way** back to upright (one full barrel roll overall), not back the way it came. One scroll is used up.
- [ ] Right-click again during that roll-out: the roll reverses smoothly back to flipped, with no jump (needs a second scroll).
- [ ] Sneak + right-click and re-cast only work with the scroll **in your hand** (dispel and reversal are scroll actions). With another item held (or empty hand) while flipped, sneak + right-click does nothing; the spell ends only by milk or expiry. Covered server-side by the `sneak_use_without_scroll_keeps_effect` GameTest. "Sneak" is the vanilla Sneak binding (Left Shift by default); Right Shift does nothing unless you rebind Sneak in Controls.
- [ ] Recast while settled flipped: no animation; the countdown resets to 3:00. One scroll is used up.
- [ ] Drink milk: the effect clears, then the view rolls out.
- [ ] Let the effect run out (set `durationSeconds` low in the world's `serverconfig/spellcraft-server.toml` to save time): the view rolls out at the end.
- [ ] Client config `transitionSeconds = 0`: flips snap instantly both ways.

## Controls while flipped

- [ ] Mouse right/left/up/down pans the view right/left/up/down **on screen**.
- [ ] Mid-roll (around the sideways point), the mouse is still screen-relative. If it is mirrored only mid-roll, report "turn() sin sign". Do not just flip the sign in `turn` and its property test together: the property test shares the same axis assumption and would hide the error. Re-derive the axes from `Camera.setRotation` (docs/api-notes.md fact 1) first.
- [ ] A/D move you left/right on screen; W/S unchanged.
- [ ] During a roll, A/D swap exactly once (at the sideways point).
- [ ] Creative flight: Space moves you **down** on screen (away from the grass), Shift moves you up; stopping flight, you fall **up** on screen toward the grass.

## View

- [ ] HUD, crosshair, chat and hotbar stay upright and unmoved.
- [ ] Your hand and held item are unchanged (not flipped).
- [ ] F5 behind and in front: the scene is rotated; you hang head-down from the grass. (Front view negates the roll in vanilla, so mouse and A/D compensation is exact only at 0° and 180° there; mid-roll front view is an accepted limitation. Note anything odd.)
- [ ] Look nearly straight up and straight down (pitch near ±90°) while flipped: the view does not glitch or snap.
- [ ] Mods > Spellcraft > Config: the server and client config screens open and show readable labels.
- [ ] Turning quickly: no chunks popping in or out at the screen edges.

## Sound

- [ ] Flipped: a sound on your screen-left (e.g. a note block) plays in your left ear.
- [ ] During the roll, stereo pans smoothly with the view.

## Situations

- [ ] Elytra while flipped: controllable. Note how it feels.
- [ ] Boat while flipped: view flipped, controls usable.
- [ ] Standard minecart: flip applies. (With the experimental new-minecart feature enabled the camera takes a different code path: the flip is not drawn and mouse/A/D stay normal, because the compensation follows what is drawn; known, see `docs/api-notes.md` fact 2.)
- [ ] Nether portal mid-spell: you arrive still flipped, with no roll animation.
- [ ] Die mid-spell: you respawn upright, with no animation.
- [ ] Quit to title mid-spell and reload the world: flipped immediately, countdown continued.
- [ ] Optional (Open to LAN + a second client): the other player sees nothing unusual — no particles, normal model.

## Scrolls (every spell)

- [ ] Each use that works makes the scroll vanish in a puff of dark smoke with a short fizzle. Note whether the particle and sound feel right.
- [ ] Scrolls stack to 16 and a stack goes down by exactly one per use, in survival **and** creative.
- [ ] A refused use (Infinity in creative, or while Infinity is active) shows "Scroll not needed; already have effect!" above the hotbar, keeps the scroll, and doesn't swing the arm.
- [ ] Icons: the Scroll of Infinity shows a gold ∞ on the diagonal parchment; the Infinity effect icon is a gold ∞; the Upside-Down effect icon is the purple arrow, re-rendered from its scroll glyph (slightly chunkier than before). Nothing shows the purple-and-black missing texture.
- [ ] Client Mixins: with the mod loaded, the game starts (runClient) with no Mixin errors, and the existing mouse-turning behaviour of Upside-Down still works (MouseHandlerMixin now loads from spellcraft.client.mixins.json; runData does not prove this headlessly).

## Strength of Infinity

Use a **Survival** world. Take the Scroll of Infinity from Tools & Utilities in a creative world, or `/give @s spellcraft:infinity_scroll`.

- [ ] Use it: the HUD shows the Infinity effect with "∞" instead of a countdown.
- [ ] Double-tap Space: you fly. Flight feels like creative flight.
- [ ] `E` opens the **creative** inventory. Items taken from it stay after closing it and after quitting to title and rejoining.
- [ ] Blocks break instantly; placed blocks aren't used up.
- [ ] You still take damage and get hungry (e.g. jump off something while not flying).
- [ ] Drink milk and use a totem: Infinity stays.
- [ ] `/gamemode creative` then `/gamemode survival`: flight and the creative inventory come back (double-tap Space again to fly).
- [ ] `/effect clear @s` while flying high: you fall, and `E` opens the survival inventory.
- [ ] Adventure mode: the scroll works there too.

## Dying with Infinity

- [ ] Wear armor, fill hotbar, main inventory and offhand, then die (e.g. `/kill`). No items appear around you.
- [ ] Respawn: hotbar, main inventory and offhand are back in the same slots; armor is gone; XP is 0; no Infinity, no flight, survival inventory.
- [ ] Die with Infinity, then **quit to title on the death screen**, rejoin and respawn: the items are restored.
- [ ] Die with Infinity in the Nether, respawn in the Overworld: items restored.
- [ ] Item with Curse of Vanishing: gone after an Infinity death.
- [ ] Items in the 2x2 inventory crafting grid and on the cursor when you die with Infinity: note whether they still drop (the stash covers the main inventory, hotbar and offhand only; vanilla handles the crafting grid and cursor).

## Scribing

- [ ] Put paper and lapis in an enchanting table: three options show as usable, with 1/2/3 costs and the usual enchanting-script text.
- [ ] Hover each: the tooltip says "Scribe a random scroll", "25% / 50% / 75% chance of an extreme-tier spell", then the lapis and level cost (red when you're short). If the tooltip is vanilla's plain text instead, the client Mixin did not apply.
- [ ] Click one: the paper turns into a scroll, the lapis and levels are taken, the enchanting sound plays.
- [ ] Hover each option row at its very top and bottom edge: the tooltip appears for the row you are on and not the neighbouring one.
- [ ] A book still enchants normally.
- [ ] With Infinity on (creative inventory), scribing costs nothing.

## Strength of Trailing

Use a **Survival** world with open ground. `/give @s spellcraft:trailing_scroll`, or take it from Tools & Utilities in creative.

- [ ] Scroll icon: a light-blue flame on the parchment. Effect icon: the same flame; the HUD shows an 8:00 countdown.
- [ ] Walk: a light-blue flame appears on each block you step **off**, never under you. Sprint: same, a longer line.
- [ ] Jump: the block you jumped from gets a flame; nothing appears in the air; the block you land on gets one when you leave it.
- [ ] Stand still: the far end of the trail goes out about one block a second, toward you.
- [ ] Walk over soul sand or soul soil: those flames linger about twice as long before going out.
- [ ] Walk over a snow layer: the flame replaces the snow. Walk over carpet or along the top of slabs: no flames there (accepted).
- [ ] Walk back through your own trail: no damage, no burning.
- [ ] A zombie, cow or pig in the trail catches fire and takes damage. A villager, a wandering trader or an iron golem does not. A dropped item burns up.
- [ ] Tame a wolf, then lure it into the trail: it is unharmed. (Optional, LAN: a teammate via `/team` is unharmed; a player on no team burns.)
- [ ] Walk through an obsidian portal frame (4×5) in the Overworld: no portal lights.
- [ ] Walk past TNT and along wooden planks: nothing catches; the flames never spread.
- [ ] Throw a splash water bottle at a flame: it goes out. Break a flame by hand: the extinguish sound plays.
- [ ] Ride a horse, boat or minecart: no flames.
- [ ] Creative flight: no flames; landing and walking: flames again. `/gamemode spectator` and move along the ground: no flames.
- [ ] Walk through a nether portal with the effect on: no flame appears on arrival, and none on the portal block itself; the first ordinary block you step off in the new dimension lights; the same coming back.
- [ ] Sneak + right-click with a second scroll: the effect ends; the trail keeps fading on its own.
- [ ] Drink milk: the effect ends the same way.
- [ ] Recast while the effect is on (right-click a second scroll without sneaking): the HUD countdown resets to 8:00 and the second scroll is used up; the existing trail keeps fading.
- [ ] Scribe paper with one lapis a few times: a Scroll of Trailing comes up among the results.
- [ ] Server config `trailing.maxTrailBlocks = 5`, then walk a line: only the last five flames stand at any time. Restore 1024.
- [ ] Server config `trailing.durationSeconds = 20`: the effect ends after 20 s and the trail keeps fading afterwards. Restore 480.
- [ ] Quit to title mid-trail and rejoin: the trail is still there and keeps fading; walking back through it is still safe.
- [ ] `/setblock ~ ~ ~ spellcraft:trail_fire`: it looks like soul fire and burns you (no owner); it disappears by itself on a random tick (about a minute on average at the default `randomTickSpeed`, sometimes much longer; `/gamerule randomTickSpeed 100` makes it seconds).
- [ ] Mods > Spellcraft > Config: the `trailing` section shows "Duration (seconds)" and "Most flames per trail".

## Strength of Evoking

Use a **Survival** world with open flat ground and a few animals (cows, pigs) about. `/give @s spellcraft:evoking_scroll`, or take it from Tools & Utilities in creative. Y and V are the defaults; Controls → Spellcraft shows "Evoking: Fangs" and "Evoking: Summon Vexes". Y shows no conflict; V shows red (it shares the F3-chord Dump Version Info, accepted).

- [ ] Launch the client and cast: this proves what `runData` cannot, the real render of the raised arms.
- [ ] Scroll icon: a light-mint "Y" with raised arms, a one-pixel neck and a square head, on the parchment. Effect icon: the same glyph; the HUD shows "∞".
- [ ] Recast while the effect is on: "Scroll not needed; already have effect!", the scroll is kept. Sneak + right-click with a scroll: the effect ends. Drink milk: the effect ends.
- [ ] Y with a cow a few blocks ahead: the evoker's "prepare attack" sound; in F5, your arms go up like an evoker's and sway; dark purple particles swirl at both hands for two seconds. A second later one fang rises under the cow (none anywhere else) and bites it (6 damage).
- [ ] Turn slowly on the spot and press Y each time it is ready (every five seconds): each time, the fangs find a cow ahead of you, wherever the square points.
- [ ] Y with nothing ahead: no arms, no sound; after a second "No targets in range" above the hotbar. Press Y twice quickly with nothing ahead: one message.
- [ ] Y while the arms are still up, or within five seconds of a cast: nothing happens (no message; a known decision, say if you want a hint).
- [ ] Stand on a hill above a cow, and in a pit below one: the fangs find the ground at both heights.
- [ ] V: no sound at the press (see the corrections section below), arms up for five seconds, pale particles at the hands; after a second three Bound Vexes appear 2–3 blocks from you, one block up. They look like vexes, fly around you and ignore you. Tame a wolf: they ignore it. They do not die on their own (watch one for three minutes).
- [ ] With vexes out, press Y at a cow near them: the fangs do not hurt your vexes. Cast Strength of Trailing and walk your vexes through the trail: unharmed.
- [ ] Creative players and spectators ahead are not targets (a LAN second client in creative is never bitten).
- [ ] Press F with Evoking on: your hands swap as normal. Press Y: the cast starts and nothing swaps (Y is free in vanilla). Rebind Fangs to F in Controls: F casts instead of swapping while Evoking is on, and swaps again once the effect ends. Rebind Fangs to Shift+F: a plain F press swaps, Shift+F casts.
- [ ] Press V, then open the inventory within the five seconds: no "Casting Fangs" / "Casting Vexes" row in the effect list; the HUD shows no icon for them either; the doll in the inventory has its arms raised.
- [ ] First person during a cast: your own hand particles do not block the view (they may show at the screen edge), and your arms stay vanilla.
- [ ] No vanilla swirl around the body during a cast, and no extra mint swirl besides the two hand particles.
- [ ] Type "y" and "v" in chat, and in an anvil rename box: nothing casts (the keys work only in game).
- [ ] `/tick freeze`, press V, wait a few seconds, `/tick unfreeze`: no burst of hand particles.
- [ ] Fangs near the edge of simulation distance place no fangs in the far, non-ticking cells.
- [ ] On Peaceful, press V: it casts as on Normal (arms up, three vexes appear); there is no Peaceful message.
- [ ] With `/gamerule pvp false`, Y with only another player in the square gives `No targets in range`, and V's vexes never attack another player or that player's vexes. With pvp on, they attack another player or that player's vexes only after it hurts you, one of your vexes or an ally of yours inside their guard box, or after you hit it: never on sight (a vex that merely hovers near another player's vex ignores it).
- [ ] Press Esc (singleplayer) during a V cast and wait ten seconds: nothing piles up; on resume the hand particles continue normally.
- [ ] Optional (Open to LAN + a second client): the other player sees your arms raised and the hand particles during a cast, and nothing else unusual.
- [ ] Optional (dedicated server with the built jar, a client joining): the server starts without a client-class error, the client joins, and a cast works.
- [ ] In Creative, stand next to a nether portal with a cow within six blocks ahead, press Y (then, after it ends, V), and step in: no fangs appear anywhere in the Nether; for V, the vexes appear beside you in the Nether (the portal is instant in Creative).
- [ ] Mods > Spellcraft > Config: unchanged (Evoking has no settings).

## Evoking II (Part 1)

Survival world, open ground, a village nearby if you can. The items below add to the Strength of Evoking ones above. Where a golem can hurt you, give yourself Resistance (`/effect give @s resistance 600 4`). (Creative players cannot make a golem mad.)

- [ ] Use the same game profile where you had Fangs on F (its saved settings carry over): Controls shows Fangs on Y, not F.
- [ ] Y at a group of three cows standing apart: three fangs, one under each, none on the grass between them.
- [ ] Y at a ravager (`/summon ravager` is fine) or at an iron golem that is mad at you (hit a village golem once first, then step back): several fangs rise under it, one on each block it stands on.
- [ ] Stand on a cliff 10–14 blocks above a cow and press Y: the fang reaches it. A cow on a ledge 6 blocks above you: bitten. A cow 7 or more blocks above you, or 15 or more below: "No targets in range".
- [ ] Hit a pig so it runs, then press Y at it while it flees: a fang rises where it was, and a second one where it ran to; no third.
- [ ] Y with only a villager, a wandering trader, or a calm iron golem ahead: "No targets in range". Vexes ignore them too.
- [ ] Hit a village iron golem with a sword again and again: when its health reads 25.0 (use the `/data get entity @e[type=iron_golem,limit=1,sort=nearest] Health` command, which shows `25.0f`) it stops losing health, and on that hit it stops chasing you. Your tamed wolf (have one with you) and your fangs stop there too.
- [ ] Make a golem mad at you, then call your vexes next to it: once it hits you (or you hit it), the vexes fight it; it ends at 25 health and calms down.
- [ ] With Strength of Trailing on too, make a mad golem chase you across your fire trail: the golem is not hurt and does not catch fire.
- [ ] Summon vexes near a village golem: the golem never swings at them.

## Evoking II (Part 2)

Survival world, open ground, a village nearby if you can, with Strength of Evoking on. The vexes in the Strength of Evoking items above are Bound Vexes now; these items add to them. Where a golem or a creeper can hurt you, give yourself Resistance (`/effect give @s resistance 600 4`).

- [ ] Press V four times (wait for each cooldown): 3, 6, 9, 12 vexes (`/execute if entity @e[type=spellcraft:bound_vex]` prints the count). A fifth press: "You have too many vexes" above the hotbar, arms stay down, no sound; `/kill @e[type=spellcraft:bound_vex,limit=1]` and V works again at once (no cooldown was spent on the refusal). `/kill @e[type=spellcraft:bound_vex,limit=2]` from twelve: V summons two. From eleven: one.
- [ ] Walk and sprint around: the vexes keep up and hover 2–4 blocks from you, and settle there without darting through you. `/tp @s ~15 ~ ~`: they pop up beside you within a second.
- [ ] Sneak and right-click a vex with an empty hand: the vex's sound and your arm swings; it stops following and hangs still on that spot (it does not drift). Walk 20 blocks away: it stays. Sneak and right-click it again: it follows. A friend's click (LAN): nothing.
- [ ] Hold an ender pearl (or a shield) in your off hand and an empty main hand, then sneak and right-click your vex: stay toggles, and no pearl is thrown (no shield is raised).
- [ ] Walk through a nether portal with vexes near you: they arrive beside you in the Nether, still yours (a sneak click still toggles stay). A staying vex stays behind in the Overworld, and so does a following vex more than 16 blocks from you when you step in.
- [ ] The End exit: with vexes following you in the End (after the dragon, or `/tp` to the exit portal if you have not seen the credits), step into the exit portal for the first time: the credits play, and when you wake in the Overworld the following vexes are beside you, still yours. A staying vex stays in the End. Step into the exit portal a second time (no credits): the vexes come along as through any portal. Die in the End and respawn: no vex follows.
- [ ] Spectator: switch to spectator mode (`/gamemode spectator`) with vexes following you: they stop following and stay put, and do not attack a nearby zombie. Back to survival: they fly to you again and fight as before.
- [ ] Log out and back in: the vexes are where you left them, still yours. Quit to title and reopen the world: same.
- [ ] Die (or, on LAN, have the friend whose vexes are out log out): the vexes hover where they are and fight nothing until you respawn near them (or the friend returns).
- [ ] A zombie attacks you: the vexes go for it. Hit a cow yourself: they go for the cow. A creeper walks up to you: ignored until it hurts you or a vex, then they attack it. A zombie attacks your wolf or a village golem: the vexes go for it.
- [ ] Your tamed wolf (standing, no target) joins when a vex picks a target; a sitting wolf stays put. A creeper that hurt a vex: the vexes attack it, your wolf does not.
- [ ] In the Nether, near zombified piglins: the vexes attack them (the game counts them as hostile mobs), which angers the whole group. Note how that plays; it is the spec's rule, not a bug.
- [ ] `/summon creeper ~5 ~ ~ {NoAI:1b,ignited:1b,Fuse:200s}` with your vexes near you: they fly straight away from it to about eight blocks and hold there; when it explodes ten seconds later they come back to you. Then let a normal creeper walk up and start hissing: the vexes back off; run more than seven blocks away so it stops hissing: they come back.
- [ ] Make a village golem mad at you and stand so a vex hovers within three blocks of the golem, between you and it: after the golem swings at you, the vex sidesteps (it reacts to the swing; it cannot avoid that one). The vexes fighting it stop at 25 health and it calms down (Part 1).
- [ ] Hurt a calm golem without angering it, standing a few blocks from it with your vexes (`/damage @e[type=iron_golem,limit=1,sort=nearest] 40`): one vex flies to its chest, an iron ingot appears in its hand there, and every 1.5 seconds you hear the repair sound (an anvil-like clank; the vex's arm may not move, the vex model has no swing) until the golem is full; then it holds its sword again. A second vex nearby does not join the repair. Walk off mid-repair: the vex finishes (at most about three seconds) before it follows.
- [ ] While a vex repairs a golem, `/summon zombie` beside it: the vex drops the repair, fights the zombie, and holds its sword again (not the ingot).
- [ ] `/summon spellcraft:bound_vex`: a vex that hovers and fights nothing, even with a zombie next to it; its name reads "Bound Vex" (`/data get entity @e[type=spellcraft:bound_vex,limit=1,sort=nearest] id` shows `spellcraft:bound_vex`; `/kill` it and the death message names it).
- [ ] On Peaceful: existing Bound Vexes stay (they are tamed animals, not monsters), and V works there.
- [ ] Optional (LAN, two players with vexes, `/gamerule pvp false`): your vexes and theirs leave each other alone; with pvp on, they still ignore each other on sight and fight only after one side hurts the other, its player or an ally.
- [ ] Known and accepted: two vexes can land on the same spot after a portal; a vex only follows or rides a portal while its chunk is loaded, so after an elytra flight, a pearl or a `/tp` far away, vexes left in unloaded chunks stay there until you come back.
- [ ] If this world still has round-one vexes (summoned before this update): those vanilla vexes may attack you for their remaining seconds, then die on their own.

## Evoking II (Part 3)

Survival world, open ground, Strength of Evoking on, a few Bound Vexes out. Where a mob can hurt you, give yourself Resistance (`/effect give @s resistance 600 4`).

- [ ] FIRST: start the client and look at any Bound Vex: the game loads without a crash and the vex draws as before. (The armor layer's construction is not covered by any automated check; `runData` does not build entity renderers.)
- [ ] Sneak + right-click a vex with an empty hand: its sound, your arm swings, it stops and hovers on the spot. Walk 20 blocks away: it has not moved. A zombie that walks within 6 blocks of the spot is attacked, and the vex flies back to the spot afterwards; a zombie 8 blocks away is left alone. Sneak + right-click again: it follows.
- [ ] A staying vex that is pulled far from its post (fights something 6 blocks out, or you push it) and returns settles on its post without wobbling back and forth.
- [ ] Is it clear enough which vexes are staying? (There is no marker beyond the hover.)
- [ ] Right-click (not sneaking) with an empty hand: you now hold the vex's iron sword and the vex fights bare-handed. Right-click it holding the sword: it has it back.
- [ ] Give a helmet, a chestplate and leggings (iron, diamond, a dyed leather piece, a trimmed piece): each shows on the vex, sits where it should and is the right size; giving a second helmet returns the first to you. Boots: nothing happens.
- [ ] Armor fit, per slot: the helmet follows the vex's head turn; the chestplate has no sleeves; the leggings' hem shows under a chestplate; an enchanted piece glints; a trimmed piece shows its trim and a dyed leather piece its color. The numbers live in `BoundVexArmorLayer`'s `HEAD_FIT`, `CHEST_FIT` and `LEGS_FIT`: report what to change.
- [ ] Give a diamond sword: the iron sword comes back, and the vex kills a zombie faster. Give an axe, a mace, a trident: held and used in melee.
- [ ] Give a shield: it shows in the left hand, the sword stays in the right. Let a skeleton shoot at the vex from the front: arrows are blocked with the shield sound.
- [ ] A shielded vex hit from the front by a zombie blocks it and then answers the attacker (it turns on the zombie even if you and the vex were not fighting it).
- [ ] Give a bow, then a crossbow: the vex backs off to about 6 to 10 blocks and shoots an arrow every two seconds. The arrows cannot be picked up. A following bow vex keeps shooting one target instead of flitting back and forth between targets.
- [ ] A bow vex behind you does not shoot you: stand between it and a zombie and it waits (no arrow) until you step aside. Same with a pet or a village golem in the way. A lingering harmful cloud on the ground can still catch you if you walk into it (known).
- [ ] Give a splash potion of harming (from a stack of several: only one leaves your hand): the vex throws one at its target every two seconds and still holds one.
- [ ] Give a splash potion of healing, then get below half health near the vex: it throws healing at you. It does not attack while it holds the healing potion. A zombie or skeleton ally of yours is not healed (it would be hurt).
- [ ] Refused gifts: a splash water bottle, boots and a regeneration-tipped arrow are not taken (the click does nothing).
- [ ] Give a vex full armor, a shield and a sword, then `/kill` it: everything drops, undamaged. Switch to Peaceful with a geared vex out: the vex and its gear stay.
- [ ] While a vex repairs a golem (ingot in hand), give it a sword: the ingot stays until the repair ends, then the new sword is in its hand and the old one came back to you.
- [ ] A friend (LAN) right-clicks your vex with a sword or an empty hand: nothing happens.
- [ ] Hold an ender pearl in your off hand, empty main hand, and click your vex (sneaking and not): no pearl is thrown.

## Evoking II (Part 4)

Survival world, open ground, Strength of Evoking on, a few Bound Vexes out. Where a mob can hurt you, give yourself Resistance (`/effect give @s resistance 600 4`). Zombie villagers come from `/summon zombie_villager` (a leather helmet on it stops the sun burning it).

- [ ] The cure's look: a vex flies to a zombie villager and holds a golden apple at its face: crumbs at the zombie villager's mouth and the eating sound for about a second and a half. Then the vex turns its head away and a gray splash lands at the zombie villager's feet while nobody near is weakened. Then green and white smoke rises around the zombie villager for 20 seconds, and it stands still the whole time.
- [ ] The vex stops short of the zombie villager's head (a block or so away, not inside it); its head turn is visible and the potion flies in an arc to the zombie villager's feet rather than straight down.
- [ ] After the 20 seconds it is a villager again, and its trades show the cured-villager discount for you.
- [ ] A cure in daylight, without a helmet on the zombie villager: does it burn before it turns? (Known: a frozen zombie villager still burns in sunlight.)
- [ ] A village golem beside a curing zombie villager leaves it alone, and so do your fangs. Your other vexes never attack it.
- [ ] A village golem that was already fighting the zombie villager stops when a vex claims it, and the zombie villager is not hurt afterwards.
- [ ] A zombie villager that was chasing you stops when a vex claims it, even mid-fight.
- [ ] A creeper hissing next to the curing vex makes it flee; the cure stops (the zombie villager walks again) and then restarts once the creeper is gone.
- [ ] The bribe: an enemy vex (an evoker's) attacks you and a Bound Vex flies up and holds out an emerald, with one villager "hmm" at the start. With a dozen vexes out, the others hold off during the offer.
- [ ] A bribed vex flies away from you through walls and is gone without sound or drop (it vanishes at once when out of sight, or after ten seconds at most).
- [ ] A refused bribe (one time in three) is followed by a normal fight, and the same vex is not offered a second emerald.

## Evoking II (Part 5)

Survival world, Strength of Evoking on, a dozen Bound Vexes out. Where a mob can hurt you, give yourself Resistance (`/effect give @s resistance 600 4`) and a way to heal.

- [ ] Twelve vexes overhead at night, in the Nether and in the End: are they out of the way of your clicks (draw a bow, place a block, hit a mob)? Is "above your head" the right place?
- [ ] A vex stopping dead above your head when it arrives: does the stop look abrupt?
- [ ] The change of posture at dusk and dawn, and in a thunderstorm: do the vexes move up and in, and back out, without a visible jump?
- [ ] The lava pull on a real client: do you reach the shore, can you still steer, does it feel like a pull and not a teleport? A lake with no shore within 6 blocks: are you held at the surface?
- [ ] The Nether's water bucket: the bucket in the vex's hand, the two sounds, the splash, the fire out.
- [ ] The drowning push: under open water you rise; under a ceiling you are left alone.
- [ ] The drowning push lifts at 0.4 blocks per tick (about 8 blocks a second, more than twice a natural swim-up): is that too fast?
- [ ] The void catch: step off the End island; where you land; the apple in the vex's hand; the eating sound; the four effects. Riding a strider or a boat off the edge. With an elytra open: no catch.
- [ ] The fireball return: the sound, the fireball's path back to the ghast, the one-hit kill and its advancement.
- [ ] A returned fireball passing through your other vexes: it flies on without hurting them or stopping.
- [ ] Two summoners' vexes bouncing one fireball (LAN, two players with vexes near a ghast): does it bounce between them as the spec says, and does it end?
- [ ] Crystals: vexes break them (caged ones too) while you stand on a tower beside one: no damage, no throw. A crystal you shoot yourself still throws you.
- [ ] Critical hits in the End: the particles and sound on every vex hit.
- [ ] A rescuer that was mid-cure or fleeing a creeper: does it come, and does the cure restart afterwards?

## Evoking II (Part 6)

Survival world, Strength of Evoking on, twelve Bound Vexes out. Give yourself Resistance (`/effect give @s resistance 600 4`) for the fights.

- [ ] Shield: three, or nine, vexes with a shield in each hand fly at something big (an enderman, a ravager), take turns lunging, and back off to about six blocks. Do the bashes read as bashes? Is the sound right? Do the shields in both hands look odd on the vex model?
- [ ] Multishot: a zombie with a raised attack (or a pillager captain, a piglin brute) going after one vex: the vex and two friends hold crossbows and fire three arrows at once. Is the spread right? Do the volleys look like a crossbow volley, with the crossbow visible in the vex's hand? Do the three stand apart on an arc round the enemy (not in a row), and do all three keep firing every couple of seconds, not only the middle one?
- [ ] Multishot members each keep their own slot on the arc round the enemy, even if they arrived in a line, and all three keep firing every couple of seconds (none goes silent behind another).
- [ ] Evader: drop below half health (`/damage @s 12`). Do three vexes circle you at two blocks, shove a zombie that gets close, and knock a skeleton's arrow back? Does the circle get in the way of your clicks? Does it end when you are healed?
- [ ] The Evader orbit looks smooth and keeps up with a sprinting summoner (the circle stays centered on you, not trailing behind).
- [ ] Raid: a ravager (`/summon ravager`) with twelve vexes out. Do they gear up, line up in a 3 x 4 block eight blocks from it facing it, charge together, and do the crossbow ones fire rockets that hurt the ravager and not you? Are the armor and weapons visible? Rocket hit rate on small and large giants. Do the crossbow vexes keep firing rockets during the charge, or only once? The melee vexes hang in the line of fire; the rocketeers ignore them (the summoner and non-roster vexes still stop a shot).
- [ ] Raid rocketeers hit short enemies (spiders, creepers, silverfish): the rocket is aimed straight at the enemy's lower body, so it should not fly over them at 7 to 9 blocks. Farm animals or villagers standing near the enemy are not hurt by the blast.
- [ ] Which mobs trigger what. Walk past an enderman, a witch, a pillager party, a baby zombie with a raised attack: do the moves start when you would want them to, and not when you would not?
- [ ] J and K: J cycles Shield, Multishot, Evader, Raid and shows the "Team move: ..." line; K in automatic mode says "Team moves are automatic"; with `teamMoves = MANUAL` K starts the picked move, and the four refusals read right (already in a move, not ready yet, not enough vexes or no enemy).
- [ ] A move does not fight you for control of your vexes: the empty-hand clicks say "That vex is busy" and change nothing; giving a vex gear still works and the gift waits until the move ends.
- [ ] Rescues in a move: stand in lava with a Shield running; the rescuer (a team-move member) still pulls you out but shows no bucket or apple while its main hand holds a kit item, and it keeps its kit and goes back to the move.
- [ ] The moves with the Evoking effect gone: the vexes finish the move.
- [ ] The setting in the in-game config screen: "Team moves" under "Evoking".

## Evoking II (Part 7)

Survival world, Strength of Evoking on, three Bound Vexes out. `/give @s spellcraft:mirror_scroll` and `/give @s spellcraft:ghostrail_scroll`; `/summon evoker` and `/summon zombie` for fights.

- [ ] The scroll icons: Mirror (two facing figures, magenta) and Ghostrail (an arrow through a wall, pale blue) read at 16 x 16 and as effect icons.
- [ ] First launch of the client after Part 7 (nothing automated constructs the new renderers): summon a Mirror image (cast the scroll), a Caster (`/summon` plus the V key until one rolls) and a villager ghost (kill a villager with a zombie, then get hurt): no crash, a clean log (no missing texture, model layer or field errors) on the first render of each.
- [ ] Casters: one vex in three wears a torn purple robe. Does it look like a robe (the 1.06 growth and the z-offset render type: no flicker against the body at range; head and wings bare)? Is the trim readable?
- [ ] A Caster with a target keeps its distance and never attacks; with two zombies near and you beside it, it raises both arms, purple particles rise from its hands, the sounds play, a Mirror scroll shows in its hand for a second, then you have Mirror. A hurt you (below a quarter health, or in a wall) gets Ghostrail first.
- [ ] A Caster hit while robed: the robe flashes red with the body (both use the hurt overlay).
- [ ] A Caster in a Raid: it casts Mirror at the start of the gather without the wind-up, then holds its place in the grid and does nothing else.
- [ ] Mirror: do the thirteen images look like you (your skin from the first frame, slim or wide as yours is, the right size, your held items; no armor: an armored player gets unarmored images, by design)? No "Mannequin" label above or below an image, and one shadow under it, not two stacked? Do the legs walk in step, or lag the walk slightly (the walk animation is smoothed twice)? Do they wander without piling up or walking into walls, flash and fall back when hit, vanish in a puff at the end and when you milk the effect, and when the carrier dies (even on the death screen)?
- [ ] A Mirror image of an invisible or burning carrier: the stand-in copies the pose but not the on-fire, invisible or glowing flags, so check whether images of an invisible or burning player look acceptable.
- [ ] A player image's cape: the mannequin stand-in's cape and flight smoothing are never ticked, so the cape may hang still. Is that acceptable?
- [ ] Mirror and a dimension change: step through a portal with Mirror on; the images stay behind in the old dimension and the effect ends within about a second (a player carrier with no image of theirs in the level loses Mirror, so a scroll can be cast again). The same rule ends a Mirror left over after a relog. Does that feel right?
- [ ] Mirror in a real fight: do zombies, skeletons, spiders and creepers go for copies about 13 times in 14? Does a mob that keeps the same target for a long time keep going for the copy (the same-target re-set must not re-roll and drag it back to you; no GameTest drives a real target goal)? Does a pillager crossbow or a creeper still reach you? Are brain mobs (piglins, villagers, the Warden) unfooled, as accepted?
- [ ] A mob's Mirror (an evoker with a scroll): the images look like evokers; a golem going for the evoker goes for an image.
- [ ] Ghostrail and blocks: a carrier has no collision, so it also triggers no block effects: walk (fly) through a nether portal frame, a pressure plate, cobweb, honey and powder snow and see that nothing reacts. Is that fine?
- [ ] Ghostrail: fly through a hill and walls, no rubber-banding; the white-smoke trail; fall damage and mob hits do nothing; the end inside a hill moves you out (where, is it the nearest air?), and deep inside stone with nothing within eight blocks it puts you back where you started or leaves you suffocating (accepted).
- [ ] Ghostrail with Infinity on: ending Ghostrail keeps Infinity's flight; ending Infinity keeps Ghostrail's.
- [ ] A pillager or evoker with a Ghostrail scroll comes straight at you through a wall for two seconds. Does it look right? Does it stay put behind the wall afterwards?
- [ ] Scroll mobs: how often a raid party carries scrolls; the scroll drop on a player kill (about half the time).
- [ ] Villager ghosts: kill a villager with a zombie, then go hurt near it. Does the ghost float in (translucent pale blue, the profession clothes), hover about two blocks from you at your eye height, cast, and fade when the fight is over? Does the translucent texture look right at distance and in the dark? Does it glide smoothly (its update interval is 1 tick) rather than in steps? A hurt you with no monster anywhere near gets no ghost.
- [ ] Config screen and keys: nothing new (Part 7 adds no setting and no key).

## Inventing Table (part 1)

Step 1a: the table, melee, tool and food.

- [ ] The table looks like a table (smithing-table sides, crafting-table top), is in the Functional Blocks creative
      tab, crafts from a crafting table + an anvil + an enchanting table in any arrangement, breaks fastest with an
      axe and drops itself.
- [ ] Right-clicking it opens the screen. At GUI scales 1 to 4 and in a small window, all three tabs (Parts, Numbers,
      Settings) fit and read; the two part slots show only on Parts; the name field and the cost do not overlap.
- [ ] Typing in the name or durability field does not close the screen on `E`; with the name field focused, Esc closes
      the screen and both parts come back.
- [ ] Type a name and a durability, then change the GUI scale (or resize the window): both are still there, and the
      cost and reason line still match them.
- [ ] The screen is laid out as designed (every width is an estimate): the cost never runs under the name field, even
      with a large price; on the Numbers tab each row's name and value stay clear of its `<` `>` buttons and its next
      price; a three-line reason stays above the "Inventory" label and clear of the result slot.
- [ ] The tab and the kind that are showing are greyed out; the Settings tab shows "Starts at N" for the durability.
- [ ] The cost shows emeralds and netherite, turns red when you cannot pay, and reads "Free" in creative and for an
      operator.
- [ ] The reason line reads well for each reason and wraps without covering the result slot. With the table open,
      change what you hold or the parts: the reason line and the costs follow within a tick.
- [ ] `<` and `>` change a number and its next price at once; `>` stops at "max". Hunger and saturation read as whole
      or half numbers, not `6.00`.
- [ ] Left-click on the result invents; right-click does not.
- [ ] Clicking the result puts the invention on the cursor; shift-click sends it to the inventory; the name field
      empties after a take; emeralds, netherite and one of each part are gone, with change for a block of emerald.
- [ ] Middle-clicking the preview in creative gives nothing.
- [ ] A copy looks like its shape part with its power part laid over it: in the hand (first and third person), in a
      slot, on the ground and in an item frame. Two different inventions in neighboring slots look different. A
      blank invention (`/give @s spellcraft:invention`) shows the missing model and does nothing. If the overlay
      looks poor, say so: spec §4.2 names the next thing to try.
- [ ] The tooltip reads: name, "Invented by …", the kind, "… with …".
- [ ] A melee copy hits for its damage and swings at its attack speed; a tool copy mines what its power part mines,
      at its speed; a food copy eats with the food's animation and sound, stays in the hand and loses one use a bite.
- [ ] In creative mode, swinging a melee copy at a block breaks nothing (as with a sword); a tool copy made from a
      pickaxe still breaks blocks there. In survival, a melee copy breaks blocks at bare-hand speed and loses no use.
- [ ] The durability bar shows and the copy breaks on its last use; an unlimited copy shows no bar.
- [ ] Everyone on the server sees "… invented the …!".
- [ ] The anvil, the grindstone and the crafting grid offer nothing for a copy.
- [ ] `spellcraft/book-of-inventions.json` appears in the game folder after the first invention, and a second world
      on the same computer refuses the first world's names.
- [ ] As the single-player host, once with cheats on and once with cheats off, `/inventions remove <name> confirm` is
      offered and works; a second player on LAN, even an operator, is refused and is not offered it in tab completion,
      and cannot join under the host's name. (No GameTest server has a host.)
- [ ] From the dedicated server console, `inventions remove "<name>" confirm` removes the page and operators are told.
- [ ] As the single-player host, run a datapack function (or `/function`) containing `inventions remove <name> confirm`:
      it must be refused.
- [ ] After a crash or a restored backup that loses a copy, setting the same draft under the same name reads "You
      invented this. Taking it makes another copy." and works.
- [ ] Shift-click a sword first and a stick second into the table: they go to the shape and power slots in that order
      (the menu routes by order, not by kind). Check that this reads sensibly, and that the reason line says what is
      wrong when the order is the wrong way round.
- [ ] Two game windows open on the same game folder: invent in one, and the other sees the page (the name is taken)
      within a tick or two; neither loses a page. A real dedicated or integrated server writes
      `book-of-inventions.json` in the game folder (GameTests only ever use the in-memory store).
- [ ] With many inventions on screen (a chest full of them, and the hotbar), the frame rate does not drop: the item
      model reads each copy's description for every drawn item every frame.
- [ ] Blow up an Inventing Table with TNT: it sometimes drops nothing (the loot table's `survives_explosion`), as a
      crafting table does.

## Morph (Part 1: shells, with `/morphprobe`)

Dev client (`./gradlew runClient`), a world with cheats on. `/morphprobe <kind>` puts you inside a shell of that kind, `/morphprobe <kind> slide` starts it at your size and grows it over two seconds, `/morphprobe off` or `/morphprobe @s` lets you out. This is not the spell yet: Part 1 only proves that riding a mob can carry a morph, and the command goes away in Part 3. Each item asks what you see; write it under Findings. A "no" to one of the first five goes back to the design before Part 2 is planned.

- [ ] `/morphprobe wolf`: the keys move the wolf where you look, it turns with you, space jumps, it steps up a full block, and nothing pulls you back (no rubber-banding).
- [ ] The camera sits at the mob's eyes in first person, in a wolf, a horse, a slime and a ravager. In third person (F5) you see the mob, and the player's own model is still drawn too (hiding the rider is built later: spec §6.2 and §15); look only at whether the mob and the camera look right, in a small kind (a bee, a silverfish) too. This item cannot send the design back.
- [ ] `/morphprobe ravager slide`, walking while it grows: the shell grows smoothly for two seconds, the camera rises with it, and you are not pulled back while it grows.
- [ ] `/morphprobe silverfish slide`: the shell starts as big as you and shrinks to its size.
- [ ] Hold sneak in a shell: you stay in. Does the camera snap or shake while sneak is held?
- [ ] Take a hit in a shell: `/damage @e[type=wolf,distance=..3,limit=1] 4` (name the shell's own kind), a fall, or lit TNT. Your hearts go down, the shell flashes red, your armor wears. A zombie, skeleton or creeper beside you does nothing: mobs hunt the shell as the mob it is, never you, and a wolf is not their prey. In a villager shell (`/morphprobe villager`) a zombie does come for you.
- [ ] In a wolf shell, starve (`/effect give @s minecraft:hunger 200 255`, then wait: your hearts drop one at a time), then `/effect give @s minecraft:poison 10` and `/effect give @s minecraft:wither 10`: each hurts you as it does a player (poison stops at half a heart). Standing under water in the shell does not drown you.
- [ ] Only if you have a few minutes: in an oxidized copper golem shell (`/morphprobe copper_golem`, then `/data merge entity @e[type=copper_golem,limit=1,sort=nearest] {weather_state:"oxidized"}`), stand in the open for two minutes: you stay in the shell (a normal oxidized golem beside you turns into a statue within about nine seconds on average).
- [ ] In a wolf shell, `/summon hoglin ~3 ~ ~`, then a zoglin, then (from far off) a warden: does one of them ever attack you? These kinds pick their target another way than the rule covers (Part 3 handles a yes).
- [ ] The inventory key: on a horse, donkey or llama shell it opens the mob's screen; on a wolf shell your own (Part 4 changes the first).
- [ ] A strider shell on lava and on land, and a horse shell: does the camera bob, or sit off the mob's eyes?
- [ ] A cod shell in water swims; a pig shell under water keeps you in.
- [ ] A squid, glow squid or shulker shell turns with you but does not move (expected in this part).
- [ ] Too fast to steer? Try bat, cod, ghast, phantom, pufferfish, salmon, slime, sulfur cube, tropical fish, vex, wandering trader, Bound Vex.
- [ ] Only if a second player is at hand: they right-click your shell with an empty hand, with wheat, with a lead and with a snowball. The shell does not react (no feeding, no lead, no mounting), and the snowball is thrown as if they had clicked nothing.
- [ ] Sleep in a bed while in a shell: what happens? (Nothing stops it; see the spec's findings.)
- [ ] Leave the world and come back while in a shell: you are in the same shell.
- [ ] `/kill @e[type=wolf,distance=..3]` while in a wolf shell kills you (the hit passes to you).
- [ ] `/morphprobe ender_dragon` while standing on the ground, then fly up: does it lift off, or are you held or pulled back because its box starts inside the ground? It flies where you look, up and down too, and hangs still with no key held. Is 14 blocks a second a good speed? Where is the camera, in first person and in F5?
- [ ] The dragon is drawn turning with you (its drawn turn trails by about a third of a second, as a real dragon's does), with (by the source) its neck in the sitting pose and its wings still; near an End crystal it should show the healing beam. Good enough until piece 2?
- [ ] Fly the dragon toward a hill and low over the ground: where are you pulled back? (Expected: wherever its whole box, 16 wide and 8 tall, would enter a block, so well before the wall.) It breaks no blocks and hurts nothing it touches.
- [ ] In the dragon, `/damage @e[type=ender_dragon,distance=..10,limit=1] 4` does nothing to you, and lit TNT beside it hurts you (only players and explosions hurt a dragon). `/kill @e[type=ender_dragon,distance=..10]` kills you, as `/kill` on a wolf shell does.
- [ ] With hitboxes shown (F3 + B), the dragon's eight boxes sit on the drawn dragon while you fly and turn.
- [ ] Only if a dedicated server is at hand, with `allow-flight=false`: hover in a ghast, phantom or allay shell and in the dragon for five seconds each. You should not be kicked for flying in any of them (each shell has the no-gravity flag).

## Real profile

- [ ] The tester installs the new jar. From the repo root, in a normal PowerShell window, on
      `main` with nothing uncommitted and Minecraft closed, they run the command below. It builds, then copies the jar
      whose name carries `mod_version` into `%APPDATA%\.minecraft\mods` and removes every other Spellcraft jar there
      (other mods stay). They then launch the NeoForge 26.3 profile and cast each scroll once.

  ```powershell
  powershell -NoProfile -ExecutionPolicy Bypass -File scripts\Deploy-ToMinecraft.ps1
  ```

- [ ] Morph Part 1: with the new jar in the real profile, in a world with cheats on, `/morphprobe wolf` answers "Unknown or incomplete command". If the command works there, the check that keeps it out of a release is wrong: tell Claude before the jar is used anywhere else.

## Morph (Part 2: scroll, library, collecting, the grid)

Dev client (`./gradlew runClient`), a world with cheats on; for the dedicated-server item, a dedicated server and two players. Get the scroll from the Tools & Utilities tab (or `/give @s spellcraft:morph_scroll`) and read it. Part 2 only collects and shows mobs: nothing morphs you yet, and clicking a square does nothing. Each item asks what you see; write it under Findings.

- [ ] The Scroll of Morph's icon (a yellow snowflake on the parchment) in the Tools & Utilities tab; Morphation's icon in the effect list, with no end time.
- [ ] The Scroll of Morph's snowflake looks centered on the parchment (the glyph's origin is (6, 4)); judge whether it looks off-center.
- [ ] Milk and a totem leave Morphation on; dying and respawning gives it back.
- [ ] Collect a cow (right-click it with an empty hand): it freezes for 10 seconds (does not walk, turn or attack, can still be hurt); rainbow stars rise above your head and confetti bursts as they start; a happy sound; "You acquired a mob!" in big striped letters (red at the top to violet at the bottom of each letter) with "Cow" under it, for about 3 seconds, then a fade. The first collect of a new world included.
- [ ] A second player standing near sees the stars and confetti, and not the words.
- [ ] Collect a bat in the air (it hangs there) and a boss (a wither): both freeze and thaw.
- [ ] Collect a named, tamed wolf: the words say "Wolf (Rex)"; it does not sit.
- [ ] Client click prediction: right-clicking a wolf you are collecting does not make it sit on your screen even for a moment.
- [ ] A wolf you have: a plain click makes it sit; a sneak click on another named wolf says "Your Wolf is now Rex." with no stars, words or freeze.
- [ ] A hissing creeper collected mid-hiss stops hissing and does not explode.
- [ ] The words' drop shadow is not cut off between the colored stripes (if it is, the fallback is drawing without a shadow).
- [ ] The words show for a collect right after joining a world and after a long session (the client clock can lag); and after leaving a world where you collected and joining another, no old words appear.
- [ ] M opens the Morph Library; the game does not pause; M and Escape close it; without Morphation, and as a spectator, M does nothing. The key is under Spellcraft's keys in Controls and can be rebound.
- [ ] The grid: Yourself first with your skin and a yellow outline; then every kind A to Z; owned kinds on blue with the exact mob you collected (the wolf's collar color, the sheep's wool, a baby stays a baby); the rest as black shapes on dark gray; huge mobs (the ender dragon, the ghast) shrunk to fit whole; a mob that cannot be drawn shows its spawn egg.
- [ ] "Collected N of M." at the bottom; it counts up after a collect while the screen is open.
- [ ] The scroll bar and the mouse wheel move through the rows.
- [ ] The search box (top right) keeps only owned kinds whose name holds the text; Yourself stays.
- [ ] Pointing at an owned square shows "Wolf (Rex), 4 hearts"; at a dark one, "???"; at Yourself, "Yourself".
- [ ] Left- and right-clicking squares does nothing yet (Parts 3 and 5).
- [ ] (Review 2026-12-20) Type text in the search box, then resize the window or change the GUI scale (Options, Video Settings): the typed text and the filtered grid stay. Right- or middle-click on the scroll track does nothing; left-click and drag still scrolls.
- [ ] (Review 2026-12-20) A kind that cannot be pictured (disabled feature, a modded kind with a broken renderer, if you have one): owned, it shows its spawn egg; not owned, a plain dark square (no colored egg). The game log has one "Morph Library: cannot build/draw" warning for it, not one per frame.
- [ ] The library reaches the client: after logging in, after a respawn, after changing dimension, the grid shows what you own; after logging out and into another world, the old world's library is gone.
- [ ] `/givemorph @s minecraft:wolf` as an operator adds a plain wolf and says "Added Wolf to your morph library."; again says you already have it; `/givemorph @s minecraft:armor_stand` is refused; a player who is not an operator cannot run it.
- [ ] On a dedicated server, two players: each sees only their own library.

## Evoking corrections (2026-12-21)

Survival world, Strength of Evoking on, three or more Bound Vexes out.

- [ ] Hit your own vex with a sword, a bow, a splash potion of poison and lit TNT beside it: nothing happens to it (no
  damage, no push, no poison, no hurt sound) except the dull "no damage" thud at you for the sword.
- [ ] The same hits from a second player on no team of yours still hurt it (PvP on).
- [ ] Press V: no sound at the press. About a second later, as the vexes appear, only the short magic poof (no long
  rushing sound). A Caster casting Mirror still makes the long sound.
- [ ] The vexes look as before: the charging face, the robe, the armor, the item in hand, the shadow, and they glow in
  the dark.
- [ ] Sleep in a bed with your vexes around: it works (no "monsters nearby" message).
- [ ] Switch to Peaceful: the vexes stay, and V works.
- [ ] Give a vex a firework rocket (right-click with it): the rocket shows in its left hand and the weapon in its right,
  at rest and while it charges. Give it a shield next: the rocket comes back to you and the shield shows in its left hand.
- [ ] Give a vex a crossbow and a rocket with a firework star, then let it fight a zombie: it shoots the rocket, the
  burst looks and sounds right, and the rocket stays in its hand. With a plain rocket it shoots arrows.
- [ ] Load a world saved before this update that has vexes in it: they are all there, with their gear and posts, and
  they follow you.

## Findings

- 2026-12-19, Morph Part 1: in first person the inside of the shell blocks the view (Minecraft draws mob models from
  both sides). Decided: step 3 hides your own shell in first person (Morph spec §6.9).
- 2026-12-19, Morph Part 1: in a small shell (a cat) your full-size body shows. Expected until step 3 hides the rider
  (Morph spec §6.2, §20 row 22); the shell is already the cat's own size.
- 2026-12-19, Morph Part 1: asked for `/morphprobe @s` as another way to change back. Added.

(record here)
