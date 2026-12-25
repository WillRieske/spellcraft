# Morph, part 4 (armor and things in your hands): the kids' playtest

<!-- organize-docs: pinned -->

This is a game test, and you are the tester! You will turn into mobs and dress them up. You will tell us what
you see. There are 18 steps. You can stop and finish another day. Read the guide first if you like: [`morph-kids-guide.md`](morph-kids-guide.md).

There are no wrong answers. If something looks silly, that is good news for us. Write it down!

My name: ______________________  Today's date: ______________

## For the grown-up

The kid does not need to read this box.

Before you start:

1. Start the game: `./gradlew runClient` in the Spellcraft folder.
2. Make a new world. Game mode **Survival**, difficulty **Easy**, cheats (Allow Commands) **on**. A **Superflat**
   world is best: it is flat and open. A horse, a wither and a dragon need room, and a big mob breaks blocks around it.
   Do not use Peaceful: monsters, like the slime and the wither, cannot be made there.
3. Type the commands below, one at a time, in the chat (press T). Order matters for the hotbar keys.
4. Read the scroll once: hold it, right-click. (It is used up.)

```text
/difficulty easy
/time set noon
/gamerule advance_time false
/gamerule spawn_mobs false
/gamerule keep_inventory true
/give @s spellcraft:morph_scroll
/give @s minecraft:iron_sword
/give @s minecraft:iron_helmet 3
/give @s minecraft:iron_chestplate
/give @s minecraft:iron_leggings
/give @s minecraft:wolf_armor
/give @s minecraft:iron_horse_armor
/givemorph @s minecraft:wolf
/givemorph @s minecraft:cow
/givemorph @s minecraft:sheep
/givemorph @s minecraft:slime
/givemorph @s minecraft:horse
/givemorph @s minecraft:llama
/givemorph @s minecraft:wither
/givemorph @s minecraft:ender_dragon
```

After the scroll is read, the hotbar (the number keys) holds:

| Key | Item |
|---|---|
| 2 | Iron sword |
| 3, 4, 5 | Iron helmets |
| 6 | Iron chestplate |
| 7 | Iron leggings |
| 8 | Wolf armor |
| 9 | Iron horse armor |

**Why these settings:** it is daytime and no mobs spawn, so nothing hunts the kid. The slime has only half a
heart, so stay near and keep the kid on flat ground. With `keep_inventory` a death costs nothing: the kid comes
back as themself, with all the items. In a Superflat world there is no cave or lava to fall into.

**At step 14** please look with the kid. A dragon is so big that its mouth is hard to see from the usual view.

**At step 16** the kid needs a baby wolf. Type `/summon minecraft:wolf ~2 ~ ~ {Age:-24000}` when they get there.

**Not finished yet, so not a mistake:** the dragon's wings do not flap and its mouth stays half open.

**While they play:** the change takes 3 seconds. If the kid is stuck, M, then **Yourself**, then **Yes**. Do not
fix anything that looks wrong. Write it down.

**After:** copy the answers under **Findings** in `docs/playtest-checklist.md`, with the date and "Morph Part 4,
kids' playtest".

## The 18 steps

You will use these keys:

- **M** opens the Morph Library: a screen with squares of mobs. Blue squares are mobs you have. The first
  square, **Yourself**, is you. Type a name in the search box at the top right to find a mob fast, like "wolf".
- **E** opens your bag.
- **F5** changes the view. Press it again, up to three times, until you can see your mob.
- The **hotbar** is the row of squares at the bottom of the screen. Press a number key to hold that square's thing.
- **Shift-click** means: hold Shift and click an item. It jumps to the right place.

### Step 1

**Do this:** Press **M**. Click the wolf. Click **Yes**. Wait 3 seconds. Press **2** to hold the sword. Press
**F5** until you can see your wolf.

**Look:** Is the sword at the wolf's mouth?

[ ] Yes  [ ] No

Funny thing I saw: ______________________________________________

### Step 2

**Do this:** Press **E**. Shift-click a helmet in your hotbar. It goes on your head. Press **E** again to close.

**Look:** Is the helmet on the wolf's head?

[ ] Yes  [ ] No

Funny thing I saw: ______________________________________________

### Step 3

**Do this:** Press **E**. Look at the little picture. A new square may show up beside it. That new square is an
**extra slot**: a place for one more thing. Only some mobs get one.

**Look:** Do you see the wolf in the little picture, with a new square beside it?

[ ] Yes  [ ] No

Funny thing I saw: ______________________________________________

### Step 4

**Do this:** Find the wolf armor in your hotbar. (Point at it to see its name.) Shift-click it. It goes in the new
square. Press **E** to close. Look at your wolf.

**Look:** Does the wolf wear the wolf armor?

[ ] Yes  [ ] No

Funny thing I saw: ______________________________________________

### Step 5

**Do this:** Stay a wolf. Press **F5** until you can see it. Run around. Turn, jump, and look up and down.

**Look:** Does everything stay on the wolf, without sliding or blinking?

[ ] Yes  [ ] No

Funny thing I saw: ______________________________________________

### Step 6

**Do this:** Press **E**. Shift-click the chestplate and the leggings. Press **E** to close. Now press **M**,
click the cow, and click **Yes**. Wait 3 seconds.

**Look:** Do the helmet, the chestplate and the leggings all fit the cow?

[ ] Yes  [ ] No

Funny thing I saw: ______________________________________________

### Step 7

**Do this:** Press **E**. Look in your hotbar and in your bag. Press **E** to close.

**Look:** Did the wolf armor come back?

[ ] Yes  [ ] No

Funny thing I saw: ______________________________________________

### Step 8

**Do this:** Press **M**. Click the sheep. Click **Yes**. Wait 3 seconds. Look at the sheep from all sides.

**Look:** Can you see the armor on the wool?

[ ] Yes  [ ] No

Funny thing I saw: ______________________________________________

### Step 9

**Do this:** Press **M**. Click the slime. Click **Yes**. Wait 3 seconds. Be careful: a slime is tiny and has only
a little bit of health. Stay on flat ground.

**Look:** Is the armor on the outside of the slime?

[ ] Yes  [ ] No

Funny thing I saw: ______________________________________________

### Step 10

**Do this:** Press **M**. Click the horse. Click **Yes**. Wait 3 seconds. Then press **E**. Shift-click the horse
armor to put it in the extra slot. Press **E** to close.

**Look:** Did your own bag open, the same one as always (and not a special horse bag)?

[ ] Yes  [ ] No

Funny thing I saw: ______________________________________________

### Step 11

**Do this:** Press **M**. Click the llama. Click **Yes**. Wait 3 seconds. Press **2** to hold the sword.

**Look:** Is the sword at the llama's mouth, and not floating in the air?

[ ] Yes  [ ] No

Funny thing I saw: ______________________________________________

### Step 12

**Do this:** Stand where there is lots of room and nothing over your head. Press **M**. Click the wither. Click
**Yes**. Wait 3 seconds. The wither is big and has three heads. It will not hurt you: you are inside it! Press
**E**. Two new squares show up. Shift-click the two helmets that are left in your hotbar. Press **E** to close.
Press **F5** until you can see your wither.

**Look:** Does every head have a helmet?

[ ] Yes  [ ] No

Funny thing I saw: ______________________________________________

### Step 13

**Do this:** Stay where there is lots of room. Press **M**. Click the ender dragon. Click **Yes**. Wait 3 seconds.
Look up a little and hold **W**.

**Look:** Do you fly?

[ ] Yes  [ ] No

Funny thing I saw: ______________________________________________

### Step 14

**Do this:** Stay a dragon. Fly low, just above the ground. Press **2** to hold the sword. Press **F5** until you see the
dragon's face. Ask your grown-up to look too.

**Look:** Is the sword under the dragon's mouth?

[ ] Yes  [ ] No

Funny thing I saw: ______________________________________________

### Step 15

**Do this:** Fly down to the ground, so you do not fall. Press **M**. Click **Yourself**. Click **Yes**. Wait for the smoke.
Then press **E**. Look at your head and in your hotbar and bag. Press **E** to close.

**Look:** Are all three helmets still yours?

[ ] Yes  [ ] No

Funny thing I saw: ______________________________________________

### Step 16

**Do this:** Ask the grown-up for the baby wolf. Press **1** to hold nothing. Walk up to the baby wolf. Hold **Shift** and
right-click it. Then press **M**, click the wolf, and click **Yes**. Wait 3 seconds. Press **F5** until you can see
your mob.

**Look:** Are you a baby wolf?

[ ] Yes  [ ] No

Funny thing I saw: ______________________________________________

### Step 17

**Do this:** Stay a baby wolf. Look at its head from all sides.

**Look:** Does the helmet fit its head?

[ ] Yes  [ ] No

Funny thing I saw: ______________________________________________

### Step 18

**Do this:** Press **M**. Turn into the mob you like best. Press **F5** until you can see it.

**Look:** Does it look good?

[ ] Yes  [ ] No

Funny thing I saw: ______________________________________________

## The end

Which mob looked the silliest? ______________________________________________

Which one looked wrong? ______________________________________________

Thank you! You did a great job.
