# Taking pictures: `runPictures`

`runPictures` opens the game, turns a player into mobs in full gear, saves a picture of each, and quits. Use it to look at
a change before a review, and to keep the pictures in `docs/images` up to date. `CLAUDE.md` ("Pictures in every review and
pull request") says when pictures are needed.

## Take the documentation's pictures

```powershell
.\gradlew.bat runPictures
```

- A game window opens for 2 to 5 minutes. You need a screen; do not type or click in the window.
- The pictures land in `build/pictures`, and the pictures of the run before are deleted. `sheet.png` shows all of them,
  small, in the order taken; of a walk it shows the last frame only. The `check-library-N.png` pictures are checks (see
  below).
- The run uses its own game folder, `run/pictures`. It does not touch the dev client's worlds or options.
- The pages: `page.png` (a zombie: no ability button), `page-flyer.png` (a bee: "Flies", the style button and "More coming
  soon") and `page-swimmer.png` (a cod: "Swims"). `library.png` shows the bee and the cod among the collected kinds.
- `walking_ender_dragon.png` (committed as `docs/images/morph/walking-ender-dragon.png`, with hyphens) shows nine frames of a walk with the wings in different places, because they beat even when
  the shell hovers. The picture sets `player.zza = 1` and the movement reads the keys through `ShellMotion.keysOf`, so it
  does not show forward flight: only the playtest judges that.

## The check pictures

A run without `-PpictureKinds` also saves `check-library-1.png`, `check-library-2.png` and `check-library-3.png`. They are a
check, not documentation: do not copy them to `docs/images`. They show the Morph Library with every kind owned (and a zombie
with a visible custom name), scrolled through all its rows, so that every collectable kind is built and drawn once.

- The run **fails** if the library could not build or draw a mob (the log says "cannot build a picture" or "cannot
  draw", and `failed.txt` lists the kinds). Before this check a mob that fell back to its spawn egg drew no fault of its
  own, so the only guard was a person looking at a picture. The pictures run is still the only place that guards the
  mobs' entity id (`MobPictures.PICTURE_ID`): the build, the unit tests and CI never load that code.
- Look at the three pictures anyway. Any spawn egg among owned kinds, any floating name tag, any empty blue square and any
  mob that sticks out of its square is a fault: name the kind.
- With more than 15 rows of squares the run stops and says to add a scene to `Scene.CHECKS`.

## Take pictures of other mobs

```powershell
.\gradlew.bat runPictures "-PpictureKinds=cow,nautilus@150@-0.2,baby_wolf,walking_horse@80@0.1"
```

Keep the quotation marks. Each entry is one picture:

| Write | You get |
|---|---|
| `cow` | A cow, from the front and a little to the side (40 degrees, a little above) |
| `cow@90` | The camera 90 degrees from the front: the side. `0` is the front, `180` the back |
| `cow@90@-0.2` | Also the camera's height above the mob's middle, in lengths of the mob. Below 0 looks up at it |
| `baby_cow` | A calf |
| `walking_cow` | Nine frames of a walk, two game ticks apart, in one file. The mob nods as it walks |
| `walking_baby_cow@80@0.1` | All of it together |

- The names are Minecraft's ids without `minecraft:`.
- Write commas and no spaces between the entries, and no entry twice. The run stops with a message before the game opens
  if it cannot read an entry.
- `cow,cow@90` is fine: a second angle of the same mob takes less time than a new mob.
- The file is named after the entry, with `_` for `@`: `cow_90_-0.2.png`.
- These pictures show the ordinary gear only: a golden helmet, a diamond chestplate, golden leggings and a diamond sword.
  The extra slots are filled only in the documentation's pictures.

## What to look for

1. Is each piece there: the helmet, the chestplate, the leggings and the item? A thing you cannot find is a mistake until
   you can explain it. Take another angle.
2. Is it on the right part of the mob, not inside it and not in the air?
3. In a walk: does each piece sit on the same spot of the mob in every frame? Does a leg or the head cut through it?

Pictures show single moments. They do not show feel or quick flicker, so they do not replace the playtest.

## Put a picture in the documentation

1. Copy it from `build/pictures` to `docs/images/<feature>`. Copy only pictures whose look changed: every version stays in
   the history for good.
2. In a pull request, link it by commit SHA, so that it does not change later:
   `https://raw.githubusercontent.com/WillRieske/spellcraft/<sha>/docs/images/morph/wolf.png`

## Add a picture to the standard set

1. Add a `Scene` to `DOCUMENTATION` in
   [`Scene.java`](../src/pictures/java/io/github/willrieske/spellcraft/pictures/Scene.java).
2. Run `runPictures` and copy the new picture as above.

The tool photographs shapes in gear, the inventory, the Morph Library and its pages. For another screen, add a `Show`
with its panel's size (the screen's public `WIDTH` and `HEIGHT` plus `Scene.MARGIN`) and a case in
`PictureSession.screen`. For something else (a particle), extend
`PictureSession.step`, which runs once each client tick.

## When a run fails

| You see | Do this |
|---|---|
| `pictureKinds has an entry that cannot be read` | Correct the entry. The table above shows the forms |
| `Minecraft has no such mob` | Check the id: `polar_bear`, not `polarbear` |
| `No picture of ...` | The reason stands behind it: no player can become this mob, or this mob has no baby |
| `did not get ready in time`, or `The game closed before the last picture` | Read `run/pictures/logs/latest.log` |
| `non-zero exit value -1073740771` | The graphics driver crashed at the start. It happened once, with little free memory. Run it again |
| `Timeout has been exceeded` | The limit is 10 minutes. Other test runs were using the machine. Wait for them, then run it again |
| Another non-zero exit value | Read the newest file in `run/pictures/crash-reports` |
| A zombie horse or a zombie nautilus burns | That is right. Only its own kind of armor keeps the sun off |
| The dragon's wings and jaw never move | That is right for now. A dragon shape has no flight animation yet |

## How it works

`src/pictures` is a small mod of its own, `spellcraft_pictures`. Only `runPictures` loads it, and it is never in the
released jar. `check` compiles it, so CI notices when a change breaks it; CI cannot run it, because it has no screen.

`PictureSession` makes a fresh flat world, gives the player the gear, and puts the player in the shape. It waits until the change has ended, puts a camera beside the mob, and saves the frame. A dragon hangs 5
blocks up, because its head droops below its feet. `Choice` reads the entries; `ChoiceTest` tests it.
