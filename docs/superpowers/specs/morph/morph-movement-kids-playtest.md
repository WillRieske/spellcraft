# Morph movement (flying, swimming, jumping): the kids' playtest

<!-- organize-docs: pinned -->

This is a game test, and you are the tester! You will turn into mobs that fly, swim and jump. You will tell us how
they feel. There are 16 steps. You can stop and finish another day. Read the guide first if you like:
[`morph-kids-guide.md`](morph-kids-guide.md).

There are no wrong answers. If something looks or feels silly, that is good news for us. Write it down!

My name: ______________________  Today's date: ______________

## For the grown-up

The kid does not need to read this box.

Before you start:

1. Start the game: `./gradlew runClient` in the Spellcraft folder. Clicking a mob in the Morph Library only works
   with the fix from pull request 36, so use a build that has it.
2. Make a new world. Game mode **Survival**, difficulty **Easy**, cheats (Allow Commands) **on**, world type
   **Superflat**. Do not use Peaceful: some mobs cannot be made there.
3. Stand on flat grass and type the commands below, one at a time, in the chat (press T). **Do not move** until you
   have typed both `/fill` commands: they build a pool on one side of you and a hill on the other.
4. Read the scroll once: hold it, right-click. (It is used up.)

```text
/difficulty easy
/time set midnight
/gamerule advance_time false
/gamerule spawn_mobs false
/gamerule keep_inventory true
/effect give @s minecraft:night_vision infinite 0 true
/fill ~3 ~-3 ~-10 ~23 ~-1 ~10 minecraft:water
/fill ~-28 ~ ~-7 ~-16 ~9 ~7 minecraft:dirt
/give @s spellcraft:morph_scroll
/givemorph @s minecraft:bee
/givemorph @s minecraft:phantom
/givemorph @s minecraft:ghast
/givemorph @s minecraft:ender_dragon
/givemorph @s minecraft:dolphin
/givemorph @s minecraft:cod
/givemorph @s minecraft:turtle
/givemorph @s minecraft:horse
/givemorph @s minecraft:camel
```

**Why these settings:** it stays night, because a phantom burns in the sun. Night vision makes it bright anyway.
(If the kid dies, type the `/effect` line again.) No mobs spawn, so nothing hunts the kid, and with
`keep_inventory` a death costs nothing.

**Stay near for steps 11 and 12.** A fish out of water runs out of air, as a real one does. In step 12 the kid is a
dolphin on land for a short time only.

**While they play:** the change takes 3 seconds. If the kid is stuck, M, then **Yourself**, then **Yes**. Do not
fix anything that looks wrong. Write it down.

**After:** copy the answers under **Findings** in `docs/playtest-checklist.md`, with the date and "Morph Movement,
kids' playtest".

## The 16 steps

You will use these keys:

- **M** opens the Morph Library: a screen with squares of mobs. **Left-click** a mob, then click **Yes**, to turn
  into it. The first square, **Yourself**, is you.
- **W A S D** move you.
- **Space** is jump. **Shift** is sneak.
- **X** changes how you fly.
- **F5** changes the view. Press it until you can see your mob.

### Step 1

**Do this:** Press **M**. Click the bee. Click **Yes**. Wait 3 seconds. Press **F5** until you can see your bee.
Now tap **Space** two times, fast. Then hold **Space**.

**Look:** Did you take off and go up?

[ ] Yes  [ ] No

Funny thing I saw: ______________________________________________

### Step 2

**Do this:** Fly around with **W**. Then let go of every key.

**Look:** Do you stay in the air, in one place, like a real bee hovering?

[ ] Yes  [ ] No

Funny thing I saw: ______________________________________________

### Step 3

**Do this:** Hold **Shift** until you touch the ground.

**Look:** Did you land, without getting hurt?

[ ] Yes  [ ] No

Funny thing I saw: ______________________________________________

### Step 4

**Do this:** Press **M**. Turn into the phantom. Fly up with **Space**. Hold **W** and look up, then down.

**Look:** Do you stay at the same height, even when you look up or down?

[ ] Yes  [ ] No

Funny thing I saw: ______________________________________________

### Step 5

**Do this:** Press **X** one time. A message shows above your item bar. Hold **W** and look up, then down.

**Look:** Do you fly where you look now?

[ ] Yes  [ ] No

Funny thing I saw: ______________________________________________

### Step 6

**Do this:** Try both ways again. Press **X** to swap between them.

Which way did you like best?  [ ] Staying level  [ ] Flying where I look

Why? ______________________________________________

### Step 7

**Do this:** Press **M**. Turn into the ghast. Fly around.

**Look:** Does the ghast feel big and slow, like it should?

[ ] Yes  [ ] No

Funny thing I saw: ______________________________________________

### Step 8

**Do this:** Press **M**. Turn into the ender dragon. Hold **Space** to go up high. Then fly around.

**Look:** Do the wings flap?

[ ] Yes  [ ] No

Funny thing I saw: ______________________________________________

### Step 9

**Do this:** Stay a dragon. Fly into the side of the dirt hill.

**Look:** Did you smash a hole through it?

[ ] Yes  [ ] No

Funny thing I saw: ______________________________________________

### Step 10

**Do this:** Fly down to flat grass and hold **Shift** until you land. Wait a moment.

**Look:** Is the ground under you still there, with no hole?

[ ] Yes  [ ] No

Funny thing I saw: ______________________________________________

### Step 11

**Do this:** Press **M**. Turn into **Yourself**. Jump into the pool. Press **M** and turn into the dolphin. Swim
where you look. Swim fast and aim up out of the water.

**Look:** Did you swim well, and could you leap like a dolphin?

[ ] Yes  [ ] No

Funny thing I saw: ______________________________________________

### Step 12

**Do this:** Ask your grown-up to watch. Swim up to the edge and leap onto the grass. Hold **W** and count to 10.
Then press **M** and turn into **Yourself**.

**Look:** Did you flop around like a fish out of water?

[ ] Yes  [ ] No

Funny thing I saw: ______________________________________________

### Step 13

**Do this:** Get back in the pool. Turn into the cod. Swim, then let go of every key.

**Look:** Do you stay where you are, without sinking?

[ ] Yes  [ ] No

Funny thing I saw: ______________________________________________

### Step 14

**Do this:** Turn into the turtle. Swim to the edge of the pool and climb out onto the grass.

**Look:** Could you climb out?

[ ] Yes  [ ] No

Funny thing I saw: ______________________________________________

### Step 15

**Do this:** Go away from the pool. Turn into the horse. Hold **Space** and watch the bar at the bottom of the
screen fill up. Let go. Try a tiny tap too.

**Look:** Does holding longer make you jump higher?

[ ] Yes  [ ] No

Funny thing I saw: ______________________________________________

### Step 16

**Do this:** Turn into the camel. Hold **Space**, then let go.

**Look:** Did you zoom forward?

[ ] Yes  [ ] No

Funny thing I saw: ______________________________________________

## The end

Which mob was the most fun to be? ______________________________________________

Which one felt too fast or too slow? ______________________________________________

Which one felt wrong? ______________________________________________

Thank you! You did a great job.
