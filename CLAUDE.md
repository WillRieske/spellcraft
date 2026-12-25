# Spellcraft

NeoForge mod: Minecraft 26.4.1, NeoForge 26.4.1.5-beta (pinned; beta), Java 25, ModDevGradle.
Spec: `docs/superpowers/specs/2026-09-28-upside-down-design.md`.
Evoking: `docs/superpowers/specs/evoking/evoking-functional-spec.md` says what the spell does, in numbered
paragraphs; the design specs beside it say how and why.
Morph: `docs/superpowers/specs/morph/2026-11-13-morph-core-design.md` (Part A says what the spell does; §20 holds what build
step 1 found, §21 step 2, §22 step 3). Code and tests cite it as `Morph spec §6.14`.
Verified API facts: `docs/api-notes.md` (§1-§32 were verified on 26.3 and their line numbers are 26.3's; §33 lists what 26.4 changed and wins). Read that before touching hooks, events or the Mixin.
Methodology: `~/.claude/development-methodology.md`.

## Commands

Run from the repo root. In the Bash tool use `./gradlew`; in PowerShell use `.\gradlew.bat`.

| Command | What |
|---|---|
| `./gradlew test` | Unit tests: JUnit 5 + jqwik + ArchUnit (seconds) |
| `./gradlew build` | spotlessCheck + Error Prone/`-Xlint:all,-classfile -Werror` + tests + jar |
| `./gradlew spotlessApply` | Format (palantir-java-format) |
| `./gradlew runGameTestServer "-PgameTestClasses=TrailGameTests,VexGameTests"` | The GameTests (server rules and common Mixins) those classes register: the normal run on this machine, while working and in reviews. An unknown class name fails with `GameTest selection:` in the log. Non-zero exit on failure |
| `./gradlew runGameTestServer "-PgameTests=spellcraft:bound_vex_gear_*"` | Only the GameTests whose ID matches (wildcards allowed), for the inner loop while writing a test. A selector that matches nothing fails. Never a substitute for the full run: a name cannot tell which tests a change affects |
| `./gradlew runGameTestServer -PallGameTests` | Every GameTest. CI does this on every push, so do not do it here out of habit; without `-PallGameTests` or a selector the command stops (not in CI). The task fails after 8 minutes (`build.gradle` `timeout`): a timeout most likely means a hung test (a test whose structure chunks never tick never starts and never times out). A full run took 3 to 6 minutes on 2026-12-23 (1353 tests), depending on the load; raise the limit if the suite outgrows it. On a loaded machine a run can pass and still hit the timeout, so read the log's "All N required tests passed" line before assuming a hung test |
| `./gradlew runData` | Headless client-dist boot (loads client classes and config specs); the only automated check of client code, and it proves the `ArmPose` enum wiring (`EvokingArmPoseCheck`) and that every client Mixin applies (`ClientMixinCheck` loads each target class) and that the renderers, particle providers, screens and item models register (since 26.4 they are entries of client registries, filled at startup); no renderer, layer or model is constructed and no texture is resolved: a green `runData` is no proof of how the renderers draw |
| `./gradlew runClient` | Dev client, for the tester's playtest only. `/givemorph <player> <kind>` and the Morph Library put the player inside a shell |
| `powershell -ExecutionPolicy Bypass -File scripts\Deploy-TestEnv.ps1` | Gate checks + GameTests, then launch the dev client (or keep a current one); asks before stopping a stale one. Skips the checks and GameTests when `src/`, the Gradle files, `.gitattributes`, the Evoking functional spec and the compiled classes are identical to the last passing run (`-Force` runs them anyway; use it after a change outside those, such as the JDK). `-CheckOnly`: status only (says whether the next run skips). Exit codes in the script header |
| `powershell -NoProfile -ExecutionPolicy Bypass -File scripts\Deploy-ToMinecraft.ps1` | Build, then put `spellcraft-<mod_version>.jar` into the mods folder of the launcher profile for this NeoForge version (`%APPDATA%\.minecraft\instances\neoforge-<neo_version>\mods`), replacing older Spellcraft jars; never launches. Refuses off `main` or with uncommitted changes (`-Force`), while Minecraft holds a jar, and when a probe shows its writes landing in the Claude app's private copy (run it from a normal PowerShell window). A failed install keeps the old jar. `-SkipBuild`, `-WhatIf`, `-ModsDir`; exit codes in the script header. A jar loads only on the exact Minecraft version it was built for, so after a NeoForge bump set up a profile with that game folder first (the script stops when the folder is missing), or give `-ModsDir` |
| `powershell -NoProfile -ExecutionPolicy Bypass -Command "Import-Module Pester -RequiredVersion 3.4.0; Invoke-Pester -Path scripts/tests -EnableExit"` | Deploy-script unit tests (Pester 3.4, pinned because a newer Pester on the module path rejects `-EnableExit`; also a pre-commit hook on Windows, skipped in CI) |
| `./gradlew pitest` | Mutation testing of the pure core (on demand) |
| `./gradlew test jacocoTestReport` | Coverage report (on demand) |
| `python scripts/spell_icons.py` | Regenerate every spell's scroll and effect icon (one glyph per spell) |
| `python scripts/robe_texture.py` | Regenerate the Caster's robe texture (`bound_vex_robe.png`) |
| `python -m unittest discover -s scripts -p "test_*.py"` | Icon-script tests (also a pre-commit hook) |

A cold build (fresh clone, cleared Gradle cache, or a NeoForge bump) takes 5–15 min. Run it
by hand in the background, never through the commit gate (300 s limit).

## Minecraft sources: read, don't guess

NeoForge 26.4 is newer than most docs, so check every API against the real code:

```bash
MC_JAR="$(find build/moddev -name '*26.4.1.5-beta*sources*.jar')"   # an old version's jar can lie beside it
NF_JAR="$(find ~/.gradle/caches -name 'neoforge-26.4.1.5-beta-sources.jar' | head -1)"
rm -rf build/mc-src build/nf-src   # unpack again after a version bump: old files would stay beside the new ones
mkdir -p build/mc-src build/nf-src
unzip -q -o "$MC_JAR" -d build/mc-src
unzip -q -o "$NF_JAR" -d build/nf-src
```

Then grep `build/mc-src` (vanilla `net.minecraft.*` with NeoForge patches applied) and `build/nf-src` (NeoForge events, registries, config) with the Grep tool.

## Rules

- **Visual verification belongs to the tester.** Never claim a visual/feel behaviour works. Add or
  point to an item in `docs/playtest-checklist.md` and hand it over.
- **Server owns state; the client renders it.** The client reads vanilla-synced state (effects, the
  effect-particle list) and never decides anything. Four custom packets: three client→server, which the server
  validates in full (Evoking's `EvokingRequest`, "this key was pressed", two request kinds: cast, team move; the
  Inventing Table's `InventingText`, the two typed fields of the open screen; Morph's `MorphRequest`, one kind id, or
  none for Yourself), and one server→client, Morph's
  `MorphLibraryPayload` (a player's mob library, sent to that player only: Morph spec §15 says why vanilla's sync and
  NeoForge's attachment sync cannot carry it). Add no other packets, and no NeoForge-synced attachments, without a
  spec that names them and says why vanilla's sync cannot carry the state (Morph's shell marker is the one such
  attachment, Morph spec §15).
- **Client-only code lives under `io.github.willrieske.spellcraft.client`.** ArchUnit rule 1
  enforces this; a violation crashes dedicated servers.
- **Pure core** (`client.upsidedown`, `spell.rules`, `inventing.rules`): no
  `net.minecraft`/NeoForge imports (ArchUnit rule 2). TDD it; add jqwik properties for invariants;
  `./gradlew pitest` after changing it and update `docs/mutation-testing.md`.
- **Mixins only where no event exists**, `require = 1`, handlers are thin and call shared code. Common
  Mixins live in `…spellcraft.mixin` (`spellcraft.mixins.json`), client ones in `…spellcraft.client.mixin`
  (`spellcraft.client.mixins.json`); a Mixin config's package holds only Mixins.
  `PlayerGhostrailMixin` (Ghostrail's `noPhysics`) is the one Mixin Part 7 adds; the Part 6 packet rule is unchanged: Part 7 adds no packet.
  Morph Part 1 adds four common Mixins: `ShellControllerMixin` (the rider steers its shell), `ShellSteeringMixin` (the
  rider's input inside `travelRidden`), `RiderSneakMixin` (sneak does not take a rider out) and `ShellCopperGolemMixin`
  (a copper golem shell never turns into a statue). Morph Part 1 adds no packet
  class: the marker is a NeoForge-synced attachment (a clientbound send we do not write), allowed by Morph spec §15.
  Morph Part 2 adds one clientbound, owner-only payload, `MorphLibraryPayload` (a player's library, sent to that player
  only), also allowed by Morph spec §15.
  Morph Part 3 adds five Mixins and one packet, `MorphRequest` (client to server; `MorphNetwork`'s version is "2").
  Four are common: `ShellPotionsMixin` (`isInvertedHealAndHarm` and `isAffectedByPotions`: instant effects post no
  event), `ShellRestMixin` (`Monster.isPreventingPlayerRest`: the sleep event says only that some monster is near), `ShellBedReachMixin`
  (`ServerPlayer.isReachableBedBlock`, private: it reads the rider's own height, which no event reaches) and
  `ShellHealthBarMixin` (`Entity.showVehicleHealth`: the food bar asks it, and canceling the hearts layer would not bring
  the food bar back). One is client: `ShellMountMessageMixin` (the "Press Shift to dismount" line and its narration in
  `ClientPacketListener.handleSetEntityPassengersPacket`: no event covers them). Part 3 adds no synced attachment.
  The own-shell clicks fix adds two (Morph spec §6.22): `OwnShellCrosshairMixin` (client; the filter of both crosshair searches
  in `LocalPlayer`) and `OwnShellBoatMixin` (common; `BoatItem.use`, which gives up while the eyes are inside an entity).
  No event sits between those searches and the click.
- **Error Prone runs with `-Werror`.** Suppress a check only with `@SuppressWarnings("<Check>")`
  plus a comment saying why (e.g. Mixin handlers → `UnusedMethod`). The `classfile` lint is off because JOML's
  class files are an old version, an annotation cannot suppress it, and `InventionItemModel.bake` must name `Matrix4fc`.
- **Evoking paragraph numbers.** Code and tests that implement a paragraph of the Evoking functional spec name it
  in a comment, written exactly `Functional spec §3.4` (a list is `Functional spec §3.4, §3.5`; no ranges). When
  Evoking behavior changes, update the functional spec and the comments in the same change; add a new number at the
  end of a section instead of renumbering. `FunctionalSpecReferencesTest` fails on a number the spec does not have
  and on a paragraph no code under `src/main` names.
- **Commits:** conventional (gitlint). The commit gate (`.claude/gate.json`) runs
  `spotlessCheck` and `build`; pre-push runs the GameTest classes edited in the pushed commits
  (`scripts/push_gametests.py`), and every GameTest when the push goes to `main` or the hook cannot tell what changed
  (design §4.2).
- **Nothing goes straight to `main`.** GitHub refuses a direct push, the owner's included, and merges a pull request only
  when `build` and `secrets` are green (design §5). A release too: bump `mod_version` on a branch, merge its pull
  request, then tag the merge commit on `main` and push the tag.
- **CI does the full GameTest run.** While working and in reviews, run the related classes with `-PgameTestClasses`, push
  the branch, and read CI. Say that the full suite passes only when every CI run for that exact commit is green
  (`gh run list --commit <sha>`). A run that fails and then passes is a flaky test to look at, not a pass.
  Design: `docs/superpowers/specs/2026-12-24-ci-first-gametests-design.md`.

## Skills

`.claude/skills/minecraft-modding` and `minecraft-testing` are vendored (see `PROVENANCE.md`).
They cover several MC versions; where they disagree with `docs/api-notes.md`, the notes win.
Their `scripts/` directories were omitted, so script mentions in them are dangling; ignore them.

## Reference docs

The NeoForge docs site is versioned 26.1, which is BEHIND our 26.4. Use these links for concepts and
paradigms only. For exact signatures, the decompiled sources in `build/mc-src` and `build/nf-src` and
`docs/api-notes.md` win.

- [NeoForge docs home](https://docs.neoforged.net/) - entry point.
- [Events](https://docs.neoforged.net/docs/concepts/events) - event bus, `@EventBusSubscriber`, mod vs game bus.
- [Sides](https://docs.neoforged.net/docs/concepts/sides) - logical/physical client and server, safe dist separation.
- [Registries](https://docs.neoforged.net/docs/concepts/registries) - `DeferredRegister`.
- [Mob effects](https://docs.neoforged.net/docs/items/mobeffects) - custom effects.
- [Items](https://docs.neoforged.net/docs/items/) - item behaviour and properties.
- [Configuration](https://docs.neoforged.net/docs/misc/config) - `ModConfigSpec`.
- [GameTests](https://docs.neoforged.net/docs/misc/gametest) - test environments, functions, instances.
- [Access transformers](https://docs.neoforged.net/docs/advanced/accesstransformers) - widening access.
- [Resources and data generation](https://docs.neoforged.net/docs/resources/) - assets, data, datagen.
- [Networking](https://docs.neoforged.net/docs/networking/) - three client-to-server packets (`EvokingRequest`, `InventingText`, `MorphRequest`) and one clientbound, owner-only payload (`MorphLibraryPayload`).
- [Mixin wiki](https://github.com/SpongePowered/Mixin/wiki) - Mixin fundamentals.
- [MixinExtras wiki](https://github.com/LlamaLad7/MixinExtras/wiki) - `WrapOperation` etc.
