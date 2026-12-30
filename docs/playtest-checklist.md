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
- [ ] Let the effect run out (set `durationSeconds` low in the world's `syncedconfig/spellcraft-synced.toml` to save time): the view rolls out at the end.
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
      offered and works; a second player on LAN is not offered it in tab completion (an operator is, and is told no),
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

## Morph (Part 1: shells)

Dev client (`./gradlew runClient`), a world with cheats on. Get the Scroll of Morph (Tools & Utilities tab, or `/give @s spellcraft:morph_scroll`) and read it. Put a kind in your library with `/givemorph @s minecraft:<kind>`, press M, click the mob and say yes. `/morphprobe` is gone: Part 3 deleted it, and the Morph Library is the way in and out (pick Yourself). Part 1 asked whether riding a mob can carry a morph; Parts 2 and 3 are built on it, so these items now ask how it feels. Each item asks what you see; write it under Findings. The items that Part 3 settled (the slide, the second player's clicks, sleeping, the hoglin question) moved to the Part 3 section below.

- [ ] Become a wolf: the keys move the wolf where you look, it turns with you, space jumps, it steps up a full block, and nothing pulls you back (no rubber-banding).
- [ ] The camera sits at the mob's eyes in first person, in a wolf, a horse, a slime and a ravager. In third person (F5) you see the mob and not your own model; look at whether the mob and the camera look right, in a small kind (a bee, a silverfish) too.
- [ ] Hold sneak in a shell: you stay in. Does the camera snap or shake while sneak is held?
- [ ] Take a hit in a wolf shell: `/damage @e[type=wolf,distance=..3,limit=1] 4` (name the shell's own kind), a fall, or lit TNT. Your hearts go down, the shell flashes red, your armor wears. A zombie, skeleton or creeper beside you does nothing: mobs hunt the shell as the mob it is, never you, and a wolf is not their prey. In a villager shell a zombie does come for you.
- [ ] In a wolf shell, starve (`/effect give @s minecraft:hunger 200 255`, then wait: your hearts drop one at a time), then `/effect give @s minecraft:poison 10` and `/effect give @s minecraft:wither 10`: each hurts you as it does a player (poison stops at half a heart). Standing under water in a wolf shell drowns you only as the wolf's own breath runs out (see Part 3, breath).
- [ ] Only if you have a few minutes: in an oxidized copper golem shell (become a copper golem, then `/data merge entity @e[type=copper_golem,limit=1,sort=nearest] {weather_state:"oxidized"}`), stand in the open for two minutes: you stay in the shell (a normal oxidized golem beside you turns into a statue within about nine seconds on average), the keys do not move it, and it still falls if you dig the block away.
- [ ] The inventory key: Part 4 made it open your own inventory on every shell, a horse, donkey or llama shell too (it never opens the mob's screen). The items are in the Part 4 section, "The key".
- [ ] A strider shell on lava and on land, and a horse shell: does the camera bob, or sit off the mob's eyes?
- [ ] A cod shell in water swims; a pig shell under water keeps you in (you drown only as the pig does).
- [ ] A shulker shell turns with you but does not move (expected). A squid or glow squid shell now swims: see "Morph (Movement: flying, swimming, the jump bar)".
- [ ] Leave the world and come back while in a shell: you are in the same shell.
- [ ] `/kill @e[type=wolf,distance=..3]` while in a wolf shell kills you (the hit passes to you).
- [ ] Become an ender dragon while standing on the ground (it appears at full size at once), then fly up: does it lift off, or are you held or pulled back because its box starts inside the ground? Since Morph Movement it flies level by default (the style key X, or the button on its page, switches to where you look) and hangs still with no key held. Is its speed (section 7 of the movement spec) a good one? Where is the camera, in first person and in F5?
- [ ] The dragon is drawn turning with you (its drawn turn trails by about a third of a second, as a real dragon's does), with (by the source) its neck in the sitting pose; since Morph Movement its wings beat, even while it hovers; near an End crystal it should show the healing beam.
- [ ] Fly the dragon toward a hill and low over the ground: it now breaks the blocks its body is about to enter, and you are not pulled back (see the dragon items in the Movement section).
- [ ] In the dragon, `/damage @e[type=ender_dragon,distance=..10,limit=1] 4` does nothing to you, and lit TNT beside it hurts you (only players and explosions hurt a dragon). `/kill @e[type=ender_dragon,distance=..10]` kills you, as `/kill` on a wolf shell does.
- [ ] With hitboxes shown (F3 + B), the dragon's eight boxes sit on the drawn dragon while you fly and turn.
- [ ] Only if a dedicated server is at hand, with `allow-flight=false`: hover in a ghast, phantom or allay shell and in the dragon for five seconds each. You should not be kicked for flying in any of them (only the dragon has the no-gravity flag now; since Morph Movement `ShellFloatingMixin` makes the other three count as flying vehicles).

## Real profile

- [ ] The tester installs the new jar. From the repo root, in a normal PowerShell window, on
      `main` with nothing uncommitted and Minecraft closed, they run the command below. It builds, then copies the jar
      whose name carries `mod_version` into `%APPDATA%\.minecraft\instances\neoforge-<neo_version>\mods` (the game
      folder of the profile for this NeoForge version) and removes every other Spellcraft jar there
      (other mods stay). They then launch the NeoForge 26.4.1 profile and cast each scroll once.

  ```powershell
  powershell -NoProfile -ExecutionPolicy Bypass -File scripts\Deploy-ToMinecraft.ps1
  ```

## Morph (Part 2: scroll, library, collecting, the grid)

Dev client (`./gradlew runClient`), a world with cheats on; for the dedicated-server item, a dedicated server and two players. Get the scroll from the Tools & Utilities tab (or `/give @s spellcraft:morph_scroll`) and read it. Part 2 collects mobs and shows them; clicking a square to morph is Part 3's, in the next section. Each item asks what you see; write it under Findings.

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
- [ ] Left-click on an owned square opens the "Are You Sure?" box (Part 3, next section); right-click opens its page (Part 5 section).
- [ ] (Review 2026-12-20) Type text in the search box, then resize the window or change the GUI scale (Options, Video Settings): the typed text and the filtered grid stay. Right- or middle-click on the scroll track does nothing; left-click and drag still scrolls.
- [ ] (Fix 2026-12-30; also redo the two items above) Left-click on a mob you have, and on Yourself while you are a mob, opens "Are You Sure?", and Yes morphs you. Right-click on a mob opens its page. With the left button you can drag the scroll bar, and a left-click on a related mob's square opens that mob's page. A middle-click does nothing.
- [ ] (Review 2026-12-20) A kind that cannot be pictured (disabled feature, a modded kind with a broken renderer, if you have one): owned, it shows its spawn egg; not owned, a plain dark square (no colored egg). The game log has one "Morph Library: cannot build/draw" warning for it, not one per frame.
- [ ] The library reaches the client: after logging in, after a respawn, after changing dimension, the grid shows what you own; after logging out and into another world, the old world's library is gone.
- [ ] `/givemorph @s minecraft:wolf` as an operator adds a plain wolf and says "Added Wolf to your morph library."; again says you already have it; `/givemorph @s minecraft:armor_stand` is refused; a player who is not an operator cannot run it.
- [ ] On a dedicated server, two players: each sees only their own library.

## Morph (Part 3: morphing)

Dev client (`./gradlew runClient`), a world with cheats on. Read the Scroll of Morph, `/givemorph @s minecraft:<kind>` for each kind below, press M, click a mob, say yes. A second player (a second client on the same world) is needed for the items that say so. Nothing here has been seen by anyone yet: the code is checked by tests, and every item asks what you see. Write it under Findings.

The "Are You Sure?" box:

- [ ] Left-click an owned mob square: "Are You Sure?" opens over the library, with a larger picture of the mob turning slowly, "Morph into Wolf?", and Yes and No. The library stays visible behind it and nothing crashes (a second blur in one frame would).
- [ ] Yes closes both screens and starts the change; No and Escape return to the library as it was. M does not close the box (as vanilla's confirm boxes).
- [ ] Nothing opens when you click Yourself while you are yourself, the square with the yellow outline (the shape you are in), a dark square, or empty space.
- [ ] The yellow outline sits on the shell's kind while you are morphed; with a search that hides that kind, no outline shows.
- [ ] Every one of these in the box through a full turn: wolf, pig, spider, ravager, dolphin, ghast, ender dragon, and a vindicator holding its axe. At every angle the mob stays fully inside the picture square, with a similar margin on each side, and keeps one size the whole time (it is measured from the mob's own model; the measuring was never run on the real renderers). A kind drawn as a spawn egg stays put.
- [ ] Which way do the pictures spin, and is the turn slow and smooth? A zombie is the same size in the box as in the grid, and the grid's pictures themselves do not turn.
- [ ] Click Yourself while morphed: the box says "Change back into yourself?" and shows a normal standing player (not tiny, not sitting, not crouching), and Yes changes you back.
- [ ] The library screen still shows the mob pictures, and the inventory shows your own doll while you are yourself (while you are a mob it shows the mob: Part 4).
- [ ] Click the lowest pixel rows of a bottom-row square, then click the same spot again at once (a double-click): the box opens and the second click presses neither Yes nor No. Try it at two window heights (resize the window).
- [ ] After opening the box for a wolf, a dolphin, a ghast and an ender dragon, search the game log (`logs/latest.log`) for "cannot measure": there is none for a common kind.

The change:

- [ ] Become a ravager while walking: the shell grows smoothly over two seconds, the camera rises with it, and you are not pulled back while it grows. The first two seconds are the slide and the last second is the swirl.
- [ ] Become a silverfish: the shell starts as big as you were and shrinks to its size.
- [ ] The swirl: in the last second, portal and enchant particles ring the mob. Does it look like a change, from outside and from inside?
- [ ] From a mob to another mob (a wolf, then a cow): the wolf goes with no smoke, the cow starts no bigger than the wolf and slides to its size, your hearts keep their share, and a fall carries over.
- [ ] Breaking out of a house: become an iron golem or a ravager in a one-block room of dirt or planks. The blocks around you break and drop as items.
- [ ] The same in a room with a bedrock corner (or a barrier block), or with `/gamerule mob_griefing false`: the change runs backward, you are told "Not enough room to morph into Iron Golem.", and you are yourself again (or the old mob comes back, in the nearest free spot if you walked into a low gap meanwhile). Nothing was broken.
- [ ] You may not break it: (a) `/gamemode adventure`, then become an iron golem in a one-block room of dirt: the change runs backward with "Not enough room to morph into Iron Golem." and the dirt stays. (b) On a dedicated server, as a player who is not an operator, standing just outside the spawn protection radius (`spawn-protection` in `server.properties`, default 16) with an ender dragon or iron golem in your library (give it as an operator, then `/deop` yourself): become it facing the protected blocks. The change runs backward and the protected blocks stay. Spawn protection has no automated test.
- [ ] Effects come back: `/effect give @s minecraft:regeneration 600`, then become a zombie (undead kinds ignore regeneration, so it is taken off you). Pick Yourself: Regeneration is back (look at the effect icons, or the hearts' flash). Then do it in the room with the bedrock corner, so the change reverses: Regeneration is back there too. Last, drink milk while the change is still sliding and let it reverse: the effect does not come back.
- [ ] `/difficulty peaceful`, then `/givemorph @s minecraft:zombie`, press M, click the zombie and say yes: nothing changes and the chat says "You cannot morph into Zombie here." On `/difficulty normal` it works.
- [ ] Ride a horse (saddled; `/summon horse` and a saddle) and become a wolf: you get off the horse where vanilla would put you off it, and the wolf starts there. You are not stuck on the horse.
- [ ] A small mob that grows beside a wall (a cow, a slime, a vex): does the shell hop aside into free space, and does it jump back or does your own view snap? Shifts are meant to happen without a visible pull.
- [ ] A dolphin shell on land: does it hop? Is that fine or silly?
- [ ] Edit the world's `syncedconfig/spellcraft-synced.toml`, section `[morph]`: set `changeSeconds = 10` and `smokeSeconds = 30`, save, and reload the world (on a dedicated server, restart it). The change takes ten seconds (about the first seven slide, the rest swirl) and the smoke stays thirty. Put both back afterwards.
- [ ] Log out in the middle of a change and back in: the change goes on from where it was, and the mob is never full size for a tick (or squeezed into a wall).
- [ ] Log out and in as a wither (300 health, with `/givemorph`): your health is the same as before, above 20. The bar cannot show it, so run `/data get entity @s Health` before you log out and again after you log in: the two numbers match.

Changing back:

- [ ] Pick Yourself: thick smoke fills the spot, hides a player standing in it, and lasts 15 seconds; you can walk out of it. Does the smoke fill your height at the first moment, or does it show only at your feet?
- [ ] Change back from a small shell in a one-block gap (a silverfish): you are put at the nearest free spot where you fit.
- [ ] A portal, `/tp`, an ender pearl and chorus fruit each change you back first, with smoke at the old place, and then move you. A dragon, wither or heart-bound Creaking shell at a portal stays put (no event comes): pick Yourself.
- [ ] The End's exit before the credits (a new world's player has not seen them): `/execute in minecraft:the_end run tp @s 100 49 0`, which is the obsidian platform, then `/fill ~2 ~-1 ~ ~3 ~-1 ~1 minecraft:end_portal` for a patch of portal beside you, and walk a wolf shell onto it (the portal block has no floor, so you drop into it): you change back at once, in smoke, and the credits play for you (you stand in the portal yourself). After the credits, become the wolf again, return to the End the same way and walk onto the patch: you change back and arrive in the Overworld as a player. A dragon or wither shell on the patch changes nothing.
- [ ] Die in a wolf shell (a hit, `/kill`, starvation): you die as yourself, the items drop where you stood, the shell drops nothing, and you respawn as yourself with full health, Morphation and your library.
- [ ] Take Morphation off (`/effect clear @s spellcraft:morph`; Morphation is only the effect's display name) while morphed: you change back at once.
- [ ] While morphed, `/gamemode spectator`: you change back at once and fly as a spectator. `/gamemode survival` and become a mob again: it works.
- [ ] Swap while morphed: become a wolf, then sneak and right-click another wolf that has a different name tag (as in the swap item of the Morph Library section). The chat says "Your Wolf is now ..." and your shell stays the same wolf, with no change and no smoke. Pick Yourself and become a wolf again: it is the new wolf (its name tag, its collar color).

Hiding and the screen:

- [ ] First person, wolf shell: no wolf body, shadow, name tag or fire shows around the camera. Third person (F5): the wolf shows and your own model does not.
- [ ] A second player, from their screen: your player model is gone and the mob shows, with the mob's name tag if it has one, not your name. In a mob that burns, the fire shows once, on the mob.
- [ ] Become an ender dragon: no player model shows inside it, and the dragon hides in first person.
- [ ] The smoke hides a player from a second player's screen too.
- [ ] Becoming a mob: no "Press Shift to dismount" line and no narration. Ride a real horse and a boat: the line still shows (on a horse about two ticks late; the wait is two client ticks).
- [ ] The mount's hearts never show above your food bar while you are a mob; on a real horse they do.
- [ ] Log out morphed and in again: no dismount line for the shell and no hearts above the food bar. Is there a flash of either before they go? The spec assumes the shell's marker arrives after its passenger, which nobody has seen; this item asks.
- [ ] Join a world: no crash, and the held dismount line works (the injection is already checked by `runData`, so this asks only what you see).

Speed:

- [ ] Too fast to steer? Try bat, cod, ghast, phantom, pufferfish, salmon, slime, sulfur cube, tropical fish, vex, wandering trader and Bound Vex (their speed attribute is 0.7). Do any of them need a cap?

Being the mob:

- [ ] Hit a zombie, a skeleton, a wolf with your fist while you are a cow: it fights the cow, not you, and keeps at it. One you never touched leaves you alone.
- [ ] The same with `/summon minecraft:hoglin ~4 ~ ~`, `/summon minecraft:zoglin ~4 ~ ~`, `/summon minecraft:piglin ~4 ~ ~` and a warden (`/summon minecraft:warden ~30 ~ ~` on open ground; hit it with a bow from there): each fights the shell once you hit it, and none attacks you before you do. A piglin you hit before you became a mob (hit it as yourself, then become a cow) stays angry at the shell.
- [ ] Grudges come back: as a cow, hit a wolf (`/summon minecraft:wolf ~4 ~ ~`), then pick Yourself: the wolf is still angry and comes for you. Repeat with a piglin and a warden. Repeat once more but pick another kind (a pig) instead of Yourself: the mob goes on hunting the new shell. After you die as a mob, the mobs you had hit do not come for the respawned you.
- [ ] A second player hits your shell: your hearts go down (PvP on) and the shell flashes red.
- [ ] An angry mob that lost sight of you: in survival, `/summon minecraft:zombified_piglin ~6 ~ ~`, hit it, then run far enough that it stops chasing. While it is still angry (within about half a minute), morph into a pig next to it. It may charge the pig at once. Change back while it is still angry: it hunts you again.
- [ ] Potions: `/give @s minecraft:potion[potion_contents={potion:"minecraft:healing"}]`, the same with `minecraft:harming`, `minecraft:swiftness`, `minecraft:water_breathing` and `minecraft:poison`, and `minecraft:splash_potion[...]` for the splash ones. In a zombie shell, drink healing: it hurts you; harming heals you. In a wolf shell the other way round. A splash potion thrown at your feet lands once. Swiftness makes the wolf faster; water breathing stops a wolf shell drowning (stand in water); poison in a skeleton shell does not start.
- [ ] An allay shell does not heal you by itself; milk and food heal you as a player.
- [ ] Breath: your bubbles show the shell's. A wolf under water runs out of air and drowns as the wolf does; a cod out of water dries out; a cod in water stays full; a dolphin out of water dries by its moisture.
- [ ] Mining: with a pickaxe in a wolf shell you mine at a standing player's speed (not five times slower). Mining under water is still slow, like a player's, and not faster.
- [ ] Clicks (survival, `/gamerule pvp true`): in an iron golem shell, left-click the air: your hearts do not move. Hold
  left-click on a stone block: it cracks and breaks. Hit a cow in front of you: the cow is hurt, not you. Right-click with a
  torch and with a boat on the ground two or three blocks ahead: each is placed. Repeat the first three in a wolf shell,
  with an iron spear (`/give @s minecraft:iron_spear`) too.
- [ ] Clicks in an ender dragon shell: look straight down and left-click with an empty hand, then with an iron spear: you
  are not hurt. Known limit: you cannot place a block or a boat (everything in reach is inside the dragon's box).
  An arrow shot steeply downward does not hit you either.
- [ ] A second player clicks your shell: shears on a sheep, snow golem or bogged shell shear it; dye colors a sheep; an empty bucket milks a cow, mooshroom or goat; a bowl milks a mooshroom; a brush works on an armadillo; honeycomb and an axe work on a copper golem. Shears on a mooshroom shell do nothing. Feeding, leashing, naming, riding, saddling and trading do nothing.
- [ ] Two players (Open to LAN + a second client), `/gamerule pvp true`: A becomes a zombie and hits B. B's tamed wolf (feed a wolf bones to tame it) fights A's shell, and B's Bound Vexes (B reads the Evoking scroll and presses V first) may fight it too. Then `/gamerule pvp false`: B's Bound Vexes and Fangs leave A's shell alone.
- [ ] The End crit (Open to LAN + a second client): both players `/execute in minecraft:the_end run tp @s 100 49 0`; the second one becomes a zombie; the first has the Evoking scroll (`/give @s spellcraft:evoking_scroll`), casts Bound Vexes (V), and `/gamerule pvp true`. When a vex hits the zombie shell, the crit sound and sparks show once, and the second player loses one tripled hit (compare `/data get entity <name> Health` before and after), not nine times a hit.
- [ ] Enderman shell with the Mirror scroll (`/give @s spellcraft:mirror_scroll`): the images stand on the floor around the shell, not in the air above it.
- [ ] Trailing (`/give @s spellcraft:trailing_scroll`): as a cow or a zombie, walk: a flame trail lies behind the shell, at its feet. As a bat or a ghast: no flames.
- [ ] Known limits, nothing to check: an iron golem that defends a village does not answer a morphed player who angered it; a morphed player gets no vex rescue and no void catch, and Ghostrail records no start spot for it; a dispenser no longer dresses a shell (Part 4).
- [ ] Your own bound vexes and mirror images treat your shell as you; a golem does not spare a villager shell of a stranger. Ghostrail while morphed still protects you from hits but does not carry the shell through blocks.

Sleeping:

- [ ] Sleep in a bed as a zombie, an enderman, a wither and a pig: each works (a zombie shell never counts as a monster near the bed). An iron golem or ender dragon shell is refused with "You are too big to sleep in a bed."
- [ ] Lying down and getting up as seen on screen: where is the camera while the mob lies in the bed, and does the mob lie in the bed on a second player's screen? When you get up, does the mob or the view jump?
- [ ] Hit your sleeping shell: both wake together. Sleep in a second bed after getting up from the first: the shell lies in the second.
- [ ] Log out in bed and in again, in a real log out and not a command: you are awake, the mob stands beside the bed, nothing is stuck, and the bed is free.

## Morph (Part 4: gear)

Dev client (`./gradlew runClient`), a Survival world with cheats on, in an open flat place (a Superflat world is easiest: a horse, a wither and the dragon need room, and a growing mob breaks blocks around it). Read the Scroll of Morph (`/give @s spellcraft:morph_scroll`), `/givemorph @s minecraft:<kind>` for each kind an item names, press M, click the mob, say yes, and wait three seconds. Set the scene once: `/difficulty easy` (Peaceful refuses slime, wither and every other monster), `/time set noon`, `/gamerule advance_time false`, `/gamerule spawn_mobs false`, `/gamerule keep_inventory true` (set it back to false for the death items). Turn the view to third person (F5) for anything about looks: first person hides your own mob. A slime has one point of health, a half heart, so stay on flat ground in it. A second player is needed only for the item that says so. No tester has seen this part in play yet: the code is checked by tests, stills of some kinds were taken (`docs/pictures.md`), and every item asks what you see. Write it under Findings. For a kind that looks wrong, write the fix you would make with a number (move it up 2 pixels, make it 1.5 times wider). A child's playtest in 18 steps is `docs/superpowers/specs/morph/morph-part-4-kids-playtest.md` (a grown-up sets it up); copy its answers under Findings too.

Tools to give yourself (each `/give @s`): `minecraft:iron_sword`, `minecraft:iron_helmet`, `minecraft:iron_chestplate`, `minecraft:iron_leggings`, `minecraft:iron_boots`, `minecraft:wolf_armor`, `minecraft:iron_horse_armor`, `minecraft:iron_nautilus_armor`, `minecraft:shield`, `minecraft:diamond_axe`. Put armor on in the inventory screen (E) or with shift-click.

Held items (F5; hold the iron sword in the main hand unless the item says more):

- [ ] Ender dragon (`ender_dragon`): hold the sword and look at the dragon from the side. Is the sword under the jaw's tip? (Fly: on the ground the head droops into the floor.)
- [ ] Ender dragon again: the jaw is half open (Morph Movement section 4 says it moves while the dragon flies). Is the sword under its tip and clear of the jaw?
- [ ] Wither (`wither`): hold the sword. Is it under the middle head's chin?
- [ ] Phantom (`phantom`): hold the sword. Is it under the front edge of the head?
- [ ] Dolphin (`dolphin`): hold the sword. Is it held the way vanilla holds an item in a dolphin's mouth, and only once?
- [ ] Enderman (`enderman`): hold the sword in the main hand and a shield in the off hand. Is one at each hand?
- [ ] Cow (`cow`): hold the sword. Is it at the front, low on the head, lying as a fox carries it?
- [ ] Fox (`fox`): hold the sword. Is it in the fox's mouth and drawn once, not twice?
- [ ] Panda (`panda`): hold the sword and stand still. Is it at the panda's mouth? (Vanilla draws a panda's item only while it sits; a shell cannot sit.)
- [ ] Vindicator (`vindicator`): hold the sword. Is it at the crossed arms, once, and never also in a hand?
- [ ] Evoker (`evoker`): hold the sword. Is the item drawn at the crossed arms and gone again while the arms are not crossed?
- [ ] Horse (`horse`), camel (`camel`) and llama (`llama`): hold the sword. Is it at the snout, not inside it and not in the air?
- [ ] Nautilus (`nautilus`), in water: hold the sword. It swims shell first: is the sword between the lips at the back?
- [ ] Goat (`goat`): hold the sword. Is it at the mouth, not in the beard and not inside the snout?
- [ ] Slime (`slime`), in full armor: hold the sword. Can you see it in front of the armor, without it floating away from the slime?
- [ ] Shulker (`shulker`): hold the sword. Can you see it, hanging on the lid?
- [ ] Bee (`bee`): hold the diamond axe. Is it small, but still easy to see? (The item's size follows the head's width, from half to three times normal.)
- [ ] Ravager (`ravager`): hold the diamond axe. Is it big, but not huge?
- [ ] Zombie (`zombie`): sword in the main hand, shield in the off hand. Are both held as a zombie holds them, once each?
- [ ] Wolf (`wolf`): switch the main hand from the sword to the axe, then to an empty hand. Does the drawn item change at once and vanish when the hand is empty?

Pictures of five of these, a walking wolf and the inventory are in `docs/images/morph`, and `./gradlew runPictures "-PpictureKinds=cow,bee"` takes one of any kind. `walking_wolf` as the kind gives nine frames of a walk. They show no more than single moments: the questions below still need your eyes.

Armor fits, the most doubtful first. For each kind: `/givemorph @s minecraft:<kind>`, wear the iron helmet, chestplate and leggings (and boots), look from the front, side and back in F5. One question each: does every piece sit on the right part of the mob, not inside it, not floating, not flickering through another piece? Write a number for each piece you would move. Boots are drawn only on kinds that vanilla already dresses (zombie, skeleton, piglin and the like), so none on the others is expected.

- [ ] Ender dragon (`ender_dragon`): the helmet on the skull, the chestplate and leggings along the 64-pixel body lying along the flight line (the hand boxes and the snout are first guesses). Numbers: ____
- [ ] Wither (`wither`): a helmet on the center head, then one in each extra helmet slot (E, shift-click): one on each of the three heads? The chestplate on the turned ribcage? Numbers: ____
- [ ] Wolf, adult (`wolf`): helmet on the head behind the snout, with the ears out; chestplate on the upper body (turned), leggings on the hind body. Numbers: ____
- [ ] Wolf, baby: `/summon minecraft:wolf ~3 ~ ~ {Age:-24000}`, sneak and right-click it with an empty hand (that swaps it for your adult wolf), become it. Do the pieces fit the small model, the helmet behind the snout? Numbers: ____
- [ ] Sheep with wool (`sheep`): the pieces sit over the wool, not inside it, and the helmet over the head (the wool grows the body by 1.75 and the head by 0.6). Numbers: ____
- [ ] Sheep without wool: `/summon minecraft:sheep ~3 ~ ~ {Sheared:1b}`, sneak-click it, become it. Do the pieces fit the bare body? Numbers: ____
- [ ] Slime (`slime`), then a size-4 slime (`/summon minecraft:slime ~3 ~ ~ {Size:3}`, sneak-click it): is each piece outside the jelly, not inside, at both sizes? Numbers: ____
- [ ] Magma cube (`magma_cube`) and sulfur cube (`sulfur_cube`): same question. Neither has a hand fit: the measured box is used. Numbers: ____
- [ ] Shulker (`shulker`): the helmet on the lid; do the chestplate and leggings cover the box below it? Numbers: ____
- [ ] Guardian (`guardian`) and elder guardian (`elder_guardian`, 2.35 times bigger): every piece on the head, which is the whole fish without its spikes and tail. Numbers: ____
- [ ] Horse (`horse`), cow (`cow`) and pig (`pig`): the body lies along its length, so the armor lies down with its collar to the front. Is the collar at the front on each, and does the chestplate cover the first 70% of the body? Numbers: ____
- [ ] Baby horse, donkey and mule (`/summon minecraft:horse ~2 ~ ~ {Age:-24000}` and so on, sneak-click it, become it): is the helmet on the back of the head, and the snout free? Numbers: ____
- [ ] Camel (`camel`) and llama (`llama`): is the helmet on the skull and not down the neck? Is it too tall on the llama, whose ears it covers? Numbers: ____
- [ ] Nautilus (`nautilus`): does each piece sit on the body, and none deep in the shell? Numbers: ____
- [ ] Goat (`goat`): the helmet is tilted with the skull. Are the horns and the snout free? Numbers: ____
- [ ] Creaking (`creaking`) and copper golem (`copper_golem`): is the helmet on the skull, with the branches and the lightning rod sticking out? Numbers: ____
- [ ] Villager (`villager`), witch (`witch`) and illager (`vindicator`): the jacket or robe is a grown cube. Does the chestplate sit outside the robe? Numbers: ____
- [ ] Bee (`bee`): a body with no head: the helmet on the body? Numbers: ____
- [ ] Breeze (`breeze`), phantom (`phantom`), enderman (`enderman`), dolphin (`dolphin`): the measured fits, no hand numbers. Do the pieces sit right on each? Numbers: ____
- [ ] Zombie (`zombie`): vanilla draws the armor, boots too. Is it the same as on a player?
- [ ] Silverfish (`silverfish`): no head or body part: each piece over the whole box. Numbers: ____
- [ ] Ghast (`ghast`): each piece over the whole body. Numbers: ____
- [ ] Parrot (`parrot`): the head is tiny. Is the helmet a speck, and is that fine? Numbers: ____

Trims, dye and glint, in the wolf (our layer) and the zombie (vanilla's layer):

- [ ] `/give @s minecraft:iron_chestplate[trim={material:"minecraft:gold",pattern:"minecraft:coast"}]`, wear it. Does the trim show on the wolf, and look the same as on the zombie?
- [ ] `/give @s minecraft:leather_helmet[dyed_color=16711680]` (red). Is the helmet red on a cow?
- [ ] `/give @s minecraft:iron_helmet[enchantments={"minecraft:protection":4}]`. Does the helmet glint on a cow?
- [ ] `/give @s minecraft:wolf_armor[dyed_color=255]` (blue), in the wolf's matching slot. Is it blue?

Matching armor and its cracks, in the wolf (slot at the bottom of the three beside the picture):

- [ ] `/give @s minecraft:wolf_armor[damage=10]`, then `[damage=30]`, then `[damage=50]` (it lasts 64). Does the armor show light, medium and heavy cracks?
- [ ] Wear the plain wolf armor and your iron helmet, and take a hit: `/damage @e[type=wolf,distance=..3,limit=1] 10 minecraft:mob_attack`. Does the armor's durability bar show in the matching slot (hover it; F3 + H shows the numbers)?
- [ ] Horse (`horse`): put `minecraft:iron_horse_armor` in the matching slot, take the same hit. Does the armor stay as it is (horse and nautilus armor never wear out)?
- [ ] Nautilus (`nautilus`): put `minecraft:iron_nautilus_armor` in the matching slot. Is it drawn, and does it protect?
- [ ] Break sound and particles of an extra piece: wear your iron helmet, put `/give @s minecraft:iron_helmet[damage=164]` into a wither's right helmet slot, then hit as above (`type=wither`). Do you hear an item break and see item particles at the shell's eyes?
- [ ] After that break, `/attribute @s minecraft:armor get` is 2 lower than before, not 4: does your real helmet still count?
- [ ] `/give @s minecraft:wolf_armor[damage=63]` in a wolf, with your own helmet on: the same hit. Does it break the same way, and is the slot empty at once in the open screen?
- [ ] Three helmets (a wither): read `/attribute @s minecraft:armor get` with no helmet, with one in your own slot, and with the two extras too. Does it rise by 2 each time?

The screens (E):

- [ ] Wolf, survival screen: is the little picture the wolf, following the mouse, with one new square (lowest of the three, right of the picture) and a frame around it, and no frame for the other two?
- [ ] Wither: two frames (the upper two) and the wither in the picture, with a helmet on each of three heads.
- [ ] Cow: are there no extra frames at all?
- [ ] Pick Yourself, press E: is it your own doll with no extra frames, as vanilla?
- [ ] Open the recipe book (the button beside the crafting grid), with a wolf: do the frames move with the panel, and does the book overlap nothing?
- [ ] Hover an extra square the shape does not have (for a cow, where it would be): no highlight, no tooltip, no empty-slot icon, and a click does nothing.
- [ ] Phantom: is the picture the phantom with its wings, and are the wings in the picture where they are in the world?
- [ ] Dragon: does the picture face you and follow the mouse (the picture is small)? Move the mouse to each corner of the panel: does it stay whole?
- [ ] Slime at size 1 and at size 4, in turn: is the picture the right size each time (not tiny, not past the box) and the same each time you open it?
- [ ] Pufferfish puffed: `/summon minecraft:pufferfish ~3 ~ ~ {PuffState:2}`, right-click it with an empty hand (sneak-click if you already own one), become it. Is the picture the puffed fish, whole?
- [ ] Bat (`bat`), in the air: is the picture a flying bat, not a hanging one?
- [ ] Ghast (`ghast`), mouse at the far left, far right, top and bottom of the screen: do the tentacle tips clip by more than a few pixels?
- [ ] First person, wolf: press E. Is the doll there (your own shell is hidden only in the world)?
- [ ] A named wolf: `/summon minecraft:wolf ~3 ~ ~ {CustomName:"Rex"}`, sneak-click it, become it, press E. Is there no name above the picture?
- [ ] A zombie shell burning in the sun with no helmet (see The sun), then E. Does the picture show flames, as the vanilla doll does for a burning player?
- [ ] F3 + T (reload), then E and look in the world, with armor on a wolf: do the gear and the picture still draw, and is there no "Spellcraft: drawing ..." error in `logs/latest.log`?
- [ ] Creative: `/gamemode creative`, E. Is the doll the shell on the inventory tab, with the extra squares at the right of the doll (wither: two; wolf: the one in the middle), and no overlap with vanilla's squares? Other tabs and the search tab show no extra frames.
- [ ] Creative, wither: take an iron helmet from the picker into an extra helmet square. Does it stay? Put a stick there: does it come back to your inventory within a tick?
- [ ] Creative, wolf with the matching slot: the matching square sits in the same column as the two helmet squares; a wither never has both. Is it clear and unclipped?

The key (E):

- [ ] Press E in a horse (`horse`), then a donkey (`donkey`), a llama (`llama`) and a nautilus (`nautilus`). Does your own inventory open each time, with the mob in the picture, and never a horse screen?
- [ ] A real tamed horse: `/summon minecraft:horse ~3 ~ ~ {Tame:1b}`, as yourself give it a saddle (`/give @s minecraft:saddle`, right-click the horse), mount it, press E. Does the horse's own screen open?
- [ ] On foot, press E. Does your own inventory open, as always, with your own doll?
- [ ] As a wolf, press E. Does your own inventory open, with the wolf in the picture?

Moving items:

- [ ] Shift-click the wolf armor from the hotbar while a wolf. Does it jump into the matching square?
- [ ] Shift-click a helmet from the hotbar with your own helmet slot empty. Does it go to your head slot?
- [ ] Shift-click a second helmet from the hotbar as a wither, with your own helmet on. Does it go to an extra helmet square?
- [ ] Shift-click an item in an extra square: does it go to your inventory?
- [ ] Wolf with wolf armor in its square, then pick the cow: is the wolf armor back in your inventory within a moment?
- [ ] Wither with two extra helmets, then the wolf: are both helmets back in your inventory, each once?
- [ ] The same with a full inventory (fill it with `/give @s minecraft:dirt 64` over and over): does the item drop at your feet, and is it still yours to pick up?
- [ ] Put a cursed helmet (`/give @s minecraft:iron_helmet[enchantments={"minecraft:binding_curse":1}]`) in an extra square: can you not take it out, and does a change of shape still hand it back?

Death:

- [ ] `/gamerule keep_inventory false`, a wither with two extra helmets, `/kill @s`. Do all three helmets drop where you died, and do you respawn as yourself?
- [ ] `/gamerule keep_inventory true`, the same. Are the extra helmets in your inventory after you respawn?
- [ ] A helmet with `minecraft:vanishing_curse` in an extra square, `keep_inventory false`, `/kill @s`: is it gone and the others dropped?

The sun:

- [ ] Zombie shell (`zombie`) at noon in the open, no helmet: does it burn? (It should: the control.)
- [ ] The same with an iron helmet on: does it not burn?
- [ ] Zombie horse (`zombie_horse`) at noon with `minecraft:iron_horse_armor` in its matching square: does it not burn? (Without the armor it does.)

No gear becomes a real item:

- [ ] Allay (`allay`): `/summon minecraft:item ~2 ~ ~ {Item:{id:"minecraft:cobblestone",count:5}}` and walk over it. Is the cobblestone in your inventory once, nothing doubled or lost when you change back, and does the allay not fly to it?
- [ ] Sulfur cube (`sulfur_cube`): `/summon minecraft:item ~2 ~ ~ {Item:{id:"minecraft:dirt",count:5}}`. Does the shell swallow nothing?
- [ ] Donkey (`donkey`) in front of a dispenser holding a chest: `/setblock ~2 ~ ~ minecraft:dispenser[facing=west]{Items:[{Slot:0b,id:"minecraft:chest",count:1}]}` then `/setblock ~2 ~1 ~ minecraft:redstone_block`, standing in the block it faces. Does the donkey stay without a chest, and the chest drop to the ground?
- [ ] Zombie (`zombie`) in front of a dispenser holding an iron helmet (the same, with `minecraft:iron_helmet`): does the zombie stay bare, and the helmet drop?
- [ ] A wolf with a sword, helmet and wolf armor: pick Yourself. Is there no extra sword, helmet or armor lying on the ground, only the ones you had?

A second player:

- [ ] A second client on the same world watches you in a wolf holding the sword, with helmet, chestplate, leggings and wolf armor. Does the second player see them all, as you do?
- [ ] The same as a wither with three helmets, and as the dragon with a helmet and a sword. Does the second player see the three helmets and the dragon's gear?
- [ ] The second player right-clicks your armored wolf with shears. Does nothing come off it?

Limits, nothing to check:

- Mending does not repair a stack in an extra slot, and `/clear` does not remove one.
- A carved pumpkin or a mob head is not drawn on kinds Minecraft does not already dress with them; llama carpets and happy ghast harnesses get no slot.
- A baby in adult armor, and a parrot's tiny head, look as they look.
- A dying dragon's gear does not fade with its body. The helmet's hat cube overshoots a little; its texture is normally empty there.
- Thorns on a morphed wearer scales with the difficulty, like a mob's. Frost Walker on a shell obeys the mob griefing rule.
- Another mod that cancels `ArmorHurtEvent` does not spare the extra pieces. A mod's own `convertTo` carries copies into the new mob; they are harmless and never become items.
- `/item replace` on slot 499 of a donkey shell is refused; other slot commands are admin tools and are not guarded.
- A dispenser that is refused drops the item into the world; that is how Minecraft's list ends.

## Morph (Part 5: info page)

Nothing here has been seen in a running game except the still pictures in `docs/images/morph/`.

Dev client (`./gradlew runClient`), a world with cheats on. Read the Scroll of Morph, press M and right-click squares.
`/givemorph @s minecraft:<kind>` adds a kind, and `/difficulty peaceful` is for the Peaceful item. No command removes a
kind, so look at a kind you do not have before you give it to yourself. For the relatives items give yourself `zombie` and
`husk` (the zombie's page lists the husk, and the other way round). The items that begin "Dedicated server" need a dedicated
server and a client that joins it; the rank limits are `morph.rankLimits` in `config/spellcraft-synced.toml`, section
`[morph]`. The datapack items use the example in `README.md` (Scroll of Morph). `page.png`, `page-hints.png` and `library.png` show the layout. Write what you see
under Findings.

- [ ] The library shows a picture of each mob, not its spawn egg. (Until Part 5 a missing entity id made every picture fail.)
- [ ] Each mob you have shows a small rank item in its square's bottom right corner, on top of the mob, and it is easy to tell apart.
- [ ] Right-click a mob you have: its page opens with a turning picture, type, name tag, hearts, rank, owner, spawn places, relatives and an Abilities window that says "Coming soon" (since Morph Movement only for a kind you do not have; for one you have it says "Flies" or "Swims" where that applies, then "More coming soon"). Nothing overlaps at GUI scale "Auto" and at the largest scale.
- [ ] Right-click a mob you do not have: a black turning shape, "???" and hints with missing letters. The hints are fun and not too easy. Open it again: the same letters are missing.
- [ ] Right-click Yourself: nothing happens.
- [ ] Click relatives from page to page, then Back and Escape: one page back each time, then the library, with its search text and scroll as you left them.
- [ ] Point at a relative you have: its name. Point at one you do not have: "???", and it is a black shape on a dark square.
- [ ] Double-click a relative: only one page opens. Double-click Back: only one page back.
- [ ] M on a page closes the page and the library.
- [ ] `/givemorph` a mob while its page is open (from a second player or the server console): the page changes from hints to facts.
- [ ] Give a mob a very long name tag and collect it: the name ends in "..." and pointing at it shows all of it.
- [ ] On Peaceful, with a husk in your library and no zombie (look at the zombie's page first, before you give yourself one): the husk's page shows a spawn egg, 10 hearts and "Hostile"; the enderman's still says "Neutral". The page of the zombie you do not have shows an empty dark box and no egg.
- [ ] In a normal world, read some spawn places and notes: do they sound right? Do the ranks feel right?
- [ ] Dedicated server: change `morph.rankLimits` in the server's config; close and open the library and a page: the ranks have changed.
- [ ] Dedicated server: soon after you join, "Spawns in" names dimensions, not "Unknown".
- [ ] No label is cut at GUI scales 2 and 3. With Force Unicode Font on, the title is still on the screen and Escape works.
- [ ] With the narrator on, each page says its mob's name, or "???".
- [ ] Dedicated server: a datapack that sets the ghast's rank changes it on your screen, and its cousins stay.
- [ ] Dedicated server, then another server or world without that datapack: the old ranks and spawn places are gone.

## Morph (Movement: flying, swimming, the jump bar)

Nothing here has been seen in a running game except the still pictures in `docs/images/morph/`. Every item asks what you see
or feel; the code is checked by tests, and none of them can say how flying feels. The pictures cannot show forward flight
either: the walk picture sets `player.zza = 1`, and the movement reads the keys through `ShellMotion.keysOf`, so only your
playtest judges how a shell flies forward.

Dev client (`./gradlew runClient`), a Survival world with cheats on, in an open flat place with water and a hill nearby.
`/givemorph @s minecraft:<kind>` for each kind an item names, then the Morph Library (M) and the page of that kind. The style
key X is under Spellcraft in Controls. Write what you see under Findings. An item that names a second player, or a dedicated
server, needs a LAN world (Open to LAN, a second client) or a real server; the single-player world cannot do it.

- [ ] Take off and land as a bee: two quick presses of jump lift it, jump rises, sneak sinks, and touching the ground while
  sinking lands it. Do the first press and the second feel the same as in Creative?
- [ ] Each flying kind's feel and speed (bee, bat, parrot, allay, vex, blaze, ghast, phantom, wither, dragon, and the others
  in section 7 of the movement spec): does it speed up and slow down over a few ticks, and is each speed good for the kind?
- [ ] The same for each swimmer (cod, salmon, pufferfish, tropical fish, squid, glow squid, dolphin, guardian, turtle, frog,
  axolotl, and the others in section 7).
- [ ] As a phantom, fly in both styles: switch with X and with the button on the phantom's page. Level keeps the height
  wherever you look; "where you look" follows the line of sight. Quit and start the game again: the style is kept.
- [ ] X in Survival switches the style of the kind you are in. In Creative with a saved hotbar, X together with a number key
  loads the hotbar and also switches the style (the known clash, movement spec §3.5). As a cow, X does nothing and says
  nothing (a playtest item, not a fault).
- [ ] After X the message above the hotbar names the kind and the style, for example "Phantom: fly where you look".
- [ ] Controls lists the key under Spellcraft, and shows the clash with "Load Hotbar Activator" in red.
- [ ] The button's tooltip explains the style in plain words and fits on the screen.
- [ ] The button works on the page of a flying kind you have but are not in, and the style then holds when you morph into it.
- [ ] The page of a flying kind you do not have shows only "Coming soon", with no button.
- [ ] The Abilities window of the bee shows "Flies", the button and "More coming soon" inside the window with nothing cut; the
  cod's shows "Swims" and no button; the zombie's shows neither and no button.
- [ ] The dragon flies through a hill. The server accepts these moves (`theServerAcceptsARealRidersMovesThroughAWall`
  proves it), so judge only a jerk or a pull-back.
- [ ] The dragon at a hillside from above: it breaks what its body enters, and the ground below its feet stays. Land it on
  grass: no pit. At obsidian it stops or slides. With `/gamerule mob_griefing false` it breaks nothing.
- [ ] The dragon clears the leaves and grass its body touches while any key is held.
- [ ] `/gamemode adventure` as the dragon, then fly at a hill: it breaks nothing and you slide along it.
- [ ] Spawn protection and another mod's land claims need a dedicated server and a player who is not an operator (an operator
  is not stopped by spawn protection; no GameTest can do it): the dragon at a hill inside the protected area breaks nothing.
  A claim mod that sends the player a message for each refusal may send many beside a claim, since each refused block is
  asked about once every 20 ticks (Morph Movement spec §12.3): judge whether that is tolerable.
  Drop this item if no server is at hand.
- [ ] The dragon breaks a chest and a shulker box with things in them: the contents lie on the ground, the box does not drop,
  and a torch on a broken block drops as an item.
- [ ] In the style "Level" (the default), hold forward with a glance up under a roof two blocks above you: the roof stays. In
  "Look", fly up at a ceiling: you break it, rise and go on through. Do you stall at the ceiling for more than a moment?
- [ ] The dragon's wings and neck in flight: do the wings beat, and does the neck look right in a climb and a dive?
- [ ] A cod, a squid and a dolphin out of the water: each flops. Does it look right and is it not too fast?
- [ ] A dolphin's leap out of the water, and a dolphin shell on land: it hops only as `ShellMotion` hops (no second, random hop).
- [ ] A turtle climbing out of the water onto a bank.
- [ ] Climbing out of water by looking up or by holding jump: both work. Pressing forward at the bank while looking level
  does nothing (known, by design). Bobbing at the surface: does it look right?
- [ ] Walking as a frog and as an axolotl: the speeds feel right on land.
- [ ] The jump bar as a horse: does the bar fill while you hold jump, is a tap a small jump and a full charge a higher one, does
  the horse rear and make its sound, and does holding jump no longer hop? With and without the locator bar (with it on, the
  bar shows only while charging, as in Minecraft).
- [ ] The jump bar as a camel and as a nautilus: does a charge send it dashing forward, and does it then wait until the bar is
  ready again? Does a nautilus not rise with the jump key (it rises by looking up) and sink with sneak?
- [ ] A skeleton horse in deep water: it sinks unless the jump key is held, and rises while the key is held. To know, not a fault: a skeleton horse that
  stands on the bottom of shallow water keeps rising with the jump key, but its charged jump never fires (`takesJumpKey`
  hands it the key, and `AbstractHorse.tickRidden` runs the jump only while the horse is not jumping).
- [ ] A shulker shell hit by a shulker bullet: Levitation does nothing, and its icon does not show in the effect list.
- [ ] Speed and Slowness (`/effect give @s minecraft:speed 60 1` and `slowness`) change the flying and the swimming speed.
- [ ] A flying shell (a bee, a phantom) flying through water goes at half speed.
- [ ] A vex and a Bound Vex shell stop at a wall and do not go through it.
- [ ] The flying style you chose in one world is kept in another world (it is a setting of the client, not of the world).
- [ ] A hit while flying: does it push you? By the source (api-notes §37) it depends on which ticks first. (a) A player's
  melee hit (a second player): you should be pushed at once. (b) A mob or projectile that ticks after your shell in the same
  tick (try a skeleton's arrow and a zombie): you should be pushed, the push fading over a few ticks as your steering takes
  over. (c) A source that ticks before your shell: you should feel nothing, because the shell's own tick zeroes the
  velocity before it is sent; this is so on `main` too, and not a fault. If you cannot tell the order, hit it several times.
- [ ] Fly a phantom at full speed and get hit from behind (a zombie on the ground below cannot; use a second player, or a
  skeleton's arrow from behind): the hit slows you only for about three ticks, then you are at full speed again. Does a hit
  head on stop you and push you back, and a hit from the side push you aside, each for under a second?
- [ ] A dolphin or nautilus shell in a river current, a waterfall and a bubble column, and a cod on a slime block: they are not
  moved by the current or the bubbles, and the cod does not bounce (movement spec §5.7, known, by design). Does it look wrong?
- [ ] Change back high up after a long descent, and just above the ground: you fall only from where you are, not from
  where the shell sank to.
- [ ] A second player watching a bat, a squid, a guardian and the dragon: wings, tentacles and spikes move.
- [ ] A dedicated server with `allow-flight=false`: hover for ten seconds as a bee, a blaze and a vex. Nobody is kicked.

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

## Port to Minecraft 26.4.1 (2026-12-23)

26.4 draws with Vulkan by default and rebuilt the screens, so these are about what you see. Do them on a copy of a world.

- [ ] The game starts and a world made on 26.3 loads; `logs/latest.log` has no error naming `spellcraft`.
- [ ] Enchanting table with paper and lapis: hover each of the three options. The tooltip says Scribe, the odds and the
  cost, in the right colors, and clicking one gives a scroll. With a sword instead of paper the tooltip is vanilla's.
- [ ] Inventing Table: the three tabs show and hide their buttons and slots; hovering a slot highlights it and shows the
  item's tooltip; a click and a Shift-click on the result invent; typing E in the name does not close the screen. With
  the keyboard only (Tab and the arrow keys): Enter on the result invents, Shift+Enter too.
- [ ] An invention in the hotbar, in the hand and on the ground draws its shape part, not a missing texture.
- [ ] A Bound Vex, a Mirror image and a villager ghost draw as before: robe, armor, held items, see-through ghosts.
- [ ] Cast with the arms up: the colored hand particles show, and no casting icon shows in the HUD or inventory.
- [ ] Morph Library: mobs draw in their squares, unowned ones as black shapes, the Frostbite among them; the search box,
  scroll bar and tooltips work. The confirm box shows the turning mob over the library.
- [ ] Collect a mob: the big words fade in and out over the crosshair.
- [ ] Upside-Down: the view rolls and the mouse and keys still match it.
- [ ] Morph into a pig and let a Frostbite hit you: you get Freezing, the pig slows down and shakes,
  and you lose hearts at a steady rate. Milk ends it. In leather boots you lose none.
- [ ] As a zombie, stand in powder snow for 30 seconds: you stay a zombie.
- [ ] Repeat the enchanting table, the Morph Library and one Bound Vex with the OpenGL renderer (Video Settings).

## Findings

- 2026-12-19, Morph Part 1: in first person the inside of the shell blocks the view (Minecraft draws mob models from
  both sides). Decided: step 3 hides your own shell in first person (Morph spec §6.9).
- 2026-12-19, Morph Part 1: in a small shell (a cat) your full-size body shows. Expected until step 3 hides the rider
  (Morph spec §6.2, §20 row 22); the shell is already the cat's own size.
- 2026-12-19, Morph Part 1: asked for `/morphprobe @s` as another way to change back. Added.

(record here)
