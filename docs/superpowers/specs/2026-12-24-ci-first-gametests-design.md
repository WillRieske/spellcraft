# CI-first GameTests (design)

**Date:** 2026-12-24
**Status:** implemented 2026-12-24 via `2026-12-24-ci-first-gametests.md`
**Amends:** [`2026-10-01-deploy-test-env-design.md`](2026-10-01-deploy-test-env-design.md) (its step 2 command and its
selector check) and [`2026-09-28-upside-down-design.md`](2026-09-28-upside-down-design.md) (what runs before a push)
**Related:** the CI-first testing prospectus, `~/.claude/docs/superpowers/specs/2026-12-23-ci-first-testing-prospectus.md`
(outside this repo). This is that approach applied to Spellcraft.

## Summary

The full GameTest suite moves from the development machine to GitHub's machines (CI). Today it runs on the development
machine at the end of a review and again on the push, about three minutes each, and slows every other project that is
testing at the time. CI already runs the same suite on every push, for free.

**An example.** You finish a review fix that edits `ShellTargets.java` and `ShellTargetGameTests.java`, and push. The push
hook runs the tests of `ShellTargetGameTests` only. GitHub runs all of them, and
the pull request cannot merge until that run passes (section 5).

What changes:

1. The push hook runs only the GameTest classes edited in the commits being pushed.
2. GitHub blocks a merge to `main` until CI passes, and refuses a push straight to `main`. This binds the owner too.
3. A full run on the development machine has to be asked for by name, so no one starts one out of habit.

The price: a production change that breaks a test nobody edited shows up in CI, about 3 to 5 minutes after the push, and
not before it.

## Key terms

| Term | Meaning |
|---|---|
| **CI** | The checks GitHub runs on its own machines after a push or for a pull request (`.github/workflows/ci.yml`). |
| **GameTest** | A test that runs inside a real, headless Minecraft server. |
| **Test class** | A class in the `gametest` package with a `registerAll()` method, such as `ShellTargetGameTests`. |
| **Support file** | Any other file in that package: shared helpers, and `SpellcraftGameTests`, which registers the test classes. `CastRuleGameTests` is one, whatever its name says: it has no `registerAll()`. |
| **Full run** | `runGameTestServer` with every GameTest. |
| **Push hook** | The `gametests` hook in `.pre-commit-config.yaml`, which git runs before a push. |
| **Required check** | A CI job that GitHub insists on before it lets a pull request merge. |

## 1. What is known today

Measured 2026-12-23.

- Morph Part 3 did a full run at the end of its review (1348 tests, 3 min 7 s) and another on the push 5 minutes later
  (1349 tests). In between, one test class changed and one production class got new comments.
- The 26.4.1 port did a full run and then the push hook repeated it on the same commit; Will had the push redone with
  `--no-verify`.
- In CI the GameTest step took 2 min 32 s for Part 3, and the whole job about 4 minutes. The repository is public, so CI
  is free.
- CI runs on every push to any branch, and once more for each pull request.
- `main` had no protection before this design: GitHub would merge a pull request with failing checks.

## 2. Selecting test classes

2.1. `./gradlew runGameTestServer "-PgameTestClasses=ShellTargetGameTests,TrailGameTests"` runs the tests of those
classes only. Names are simple class names, separated by commas; spaces around a name are ignored.

2.2. A name that is no test class stops the run with a non-zero exit code and a message that lists each such name. So do
a class that registers no test and a list with no names in it. A misspelled name must never look like a pass.

2.3. `-PgameTests=<pattern>`, which matches test IDs, stays as it is. With both given, a test must match both.

2.4. How: `build.gradle` hands the list to the game as the system property `spellcraft.gameTestClasses`.
`SpellcraftGameTests.add`, the one place every test is registered through, then keeps a test only if the class whose
`registerAll()` is running is on the list. It finds that class on the call stack (`StackWalker`: the frame of a method named `registerAll`, not the
direct caller, because many classes register through a shared helper), and only when the property is set. A test
registered with no such frame stops the run, so none is dropped in silence. The known names are the classes seen while
registering. The registration list in `SpellcraftGameTests` stays as it is.

2.5. The message of 2.2 starts with `GameTest selection:`. It ends up as a nested cause in the server's crash report, and
that phrase makes it easy to find.

Why the call stack: the alternatives are to give each of about 87 registration lines a class name, or to change every
`add` call. Branches in progress are expected to add lines to that list, and a line added in the old form after such a
change would be a silent gap. `GameTestRegistrationTest` already checks the present form.

Why not Minecraft's own `--tests`: it takes one pattern, and a test's ID does not name its class.

## 3. No full run by accident

3.1. On the development machine, `runGameTestServer` without a selector stops before anything compiles. The message names
the three ways on: `-PgameTestClasses=`, `-PgameTests=` and `-PallGameTests`.

How: a `gradle.taskGraph.whenReady` check that `:runGameTestServer` is among the tasks to run. A `doFirst` on the task
would come after the compilation, and a check while the task is configured would also stop commands such as
`./gradlew tasks`. The settings are read with `providers.gradleProperty` and `providers.environmentVariable`, so that the
configuration cache, which this project uses, does not answer with an old decision.

3.2. `-PallGameTests` allows a full run. It only lifts the stop: a selector given with it still narrows the run.

3.3. In CI nothing changes. GitHub sets the environment variable `CI` to `true`, and then a plain `runGameTestServer` is a
full run. Any other value of `CI` does not count.

3.4. The other run tasks (`runClient`, `runServer`, `runData`) are not affected.

3.5. CI runs `./gradlew runData` as a step of its own after the build (added with the Morph Movement branch review,
2026-12-30). It is the only run of the client checks (`ClientMixinCheck`, `KindFitsCheck`, `FlyingStyleSourceCheck` and the
others), which no unit test can do and which the commit gate (`spotlessCheck` and `build`) does not run. Without it, a removed
line in the client's entry point would fail nothing.

## 4. The push hook

4.1. The hook runs `python scripts/push_gametests.py`. The script gets the range of commits being pushed and the full name
of the branch on GitHub (`refs/heads/main`, not `main`) from pre-commit, in `PRE_COMMIT_FROM_REF`, `PRE_COMMIT_TO_REF`
and `PRE_COMMIT_REMOTE_BRANCH`.

4.2. What it runs. The first row that fits decides:

| Case | Run |
|---|---|
| The branch or the range is missing, or git cannot list the changes | A full run (`-PallGameTests`) |
| The push goes to `main`, or to anything that is not a branch (a tag with new commits) | A full run |
| The local `main` has commits that GitHub's `main` lacks | A full run (see 4.8) |
| Test classes were edited | Those classes (`-PgameTestClasses=`) |
| No test class was edited | Nothing. It says that CI decides |

A push with no new commits runs no hook at all, as before.

4.3. Edited means added or changed between the two ends of the range. A deleted class has no tests to run. A renamed class
counts under its new name. A file is a test class if it is in the `gametest` package and has a `registerAll()` method; its
name does not decide it.

4.4. A support file has no tests of its own. When one was edited, the script names it and says that CI covers the tests
that use it.

4.5. The script prints what it runs, why, and the result. The hook is marked `verbose`, because pre-commit otherwise shows
nothing of a hook that passes. Gradle's output is long (about 5 MB), so it goes to `build/push-gametests.log`; when the run
fails, the script prints the failed tests, the end of the log and where the log is. The script ends with Gradle's exit
code, so a failing test still blocks the push.

4.6. A branch's first push covers all of the branch's commits. For Morph Part 3 that is 22 test classes and 369 of 1349
tests. Later pushes cover only the new commits, except after a rebase or a merge from `main`: then the classes that
`main` changed run too.

4.7. The tests run on the files in the folder, as before. When the pushed commit is not the one checked out there, the
script says so.

4.8. Why `main` keeps the full run: when this was built, the owner could push to `main` directly, and nothing on GitHub
stopped a red commit there. Since 5.3 GitHub refuses such a push, so this row is only a backup for a time when the rule is
off. The rest of this paragraph is about that case.
pre-commit tells the hook about only the first branch of a push that has new commits. `git push origin feature main` could
then update `main` after the tests of `feature` alone. Until now that did not matter, because every push ran everything. So
the hook also does a full run whenever the local `main` is ahead. One gap stays: a push that sends some other branch to
`main` as its second part (`git push origin feature other:main`).

## 5. Merging

5.1. `main` on GitHub has a branch protection rule: every change comes in through a pull request, and the checks `build`
and `secrets` must pass before it merges. No approval is needed, because the owner cannot approve their own pull request.
The branch need not be up to date with `main` first. Force pushes to `main` and deleting it are off.

A pull request's commit has two CI runs, one for the push and one for the pull request, and each has a job named `build`.
GitHub's documentation says that required checks look at the latest run of a workflow, so a red run followed by a green one
may not block. The one for the pull request tests the merge with `main`. Rule 6.2 covers the other.

5.2. The rule binds the owner as administrator too (Will's decision, 2026-12-24): no direct pushes and no overrides. A
release therefore also takes a pull request: bump the version on a branch, merge it, then tag the merge commit on `main`
and push the tag. This is stricter than decision 5 of the prospectus, which leaves the owner free. If CI itself is broken
and a merge cannot wait, the owner has to switch the rule off in the repository's settings first.

5.3. This is a setting of the repository, not a file. It was switched on 2026-12-24, after the pull request for this design
had merged. To read it: `gh api repos/{owner}/{repo}/branches/main/protection`.

## 6. Reviews and reports

`CLAUDE.md` gets these rules:

6.1. While working and in reviews, run the GameTests related to the change with a selector. Do not do a full run on the
development machine; push the branch and read CI.

6.2. Say that the full suite passes only when every CI run for that exact commit is green
(`gh run list --commit <sha>`). A failed run that passes on a second try is a flaky test to look at, not a pass.

6.3. Its commands table lists `-PgameTestClasses`, `-PallGameTests` and what the push hook runs.

6.4. These places say today that a plain run, or a run of everything, is the normal way, and change too: `CLAUDE.md` (the
two `runGameTestServer` rows and the commits rule), the comment on `-PgameTests` in `build.gradle`, `README.md` (its
command table), and the two amended specs.

## 7. The deploy script

7.1. `scripts/Deploy-TestEnv.ps1` keeps its full run before a playtest, and still skips it when nothing changed since the
last passing run. Its command gets `-PallGameTests`.

7.2. `Get-GameTestSelectorSource` looks for `gameTestClasses` as it does for `gameTests`: when either is set outside the
command line, only some tests run, so the run is not recorded as verified.

## 8. Tests

- **Unit tests (JUnit):** reading the class list: one name, several, spaces, an empty list; and finding the names that are
  no test class. This code is a class of its own without Minecraft imports: a unit test that touches
  `SpellcraftGameTests` would register every GameTest.
- **Script tests (Python `unittest`):** every row of the table in 4.2, with the full branch names; a deleted class; a
  renamed class; a support file only, with `CastRuleGameTests` as one case; a support file together with a test class; a
  pushed commit that is not checked out; and passing on the exit code. The cases that need git use a real temporary
  repository, with git's own `GIT_*` variables cleared first: a hook that runs in a linked worktree sets them, and a test
  once wrote into the real repository because of that (2026-11-23). The pre-commit hook that runs the Python tests gets
  the new script and its test in its `files` pattern.
- **Deploy-script tests (Pester):** the new selector name in each place 7.2 looks.
- **The stop of 3.1, with `--dry-run`** (no server starts), in this order, so that cached configurations are reused: no
  selector stops; `CI=true` without a selector is accepted; no selector stops again; `-PallGameTests` is accepted; no
  selector stops again; each selector is accepted; `CI=false` stops.
- **One real run each:** an unknown class fails with the message of 2.5; a known class runs just its tests.
- **CI:** the pull request's own run is the full run. A second, short step runs an unknown class and expects the failure of
  2.2: no unit test can load `SpellcraftGameTests`, so nothing else would notice if that check were lost.
- **After 5.3 is on:** GitHub reports `build` and `secrets` as required on an open pull request.

## 9. Not in this step

- Picking tests by recorded coverage, as testmon does for Python. It gives an earlier warning, not a stronger check. It is
  worth another look if CI often finds failures that the local tests missed.
- Making the suite itself faster. Two of its batches take 19 of 166 seconds each.
- A nightly full run. Nothing on the development machine keeps a backlog that one would clear.
- Testing a pull request's commit only once in CI. It is tested twice, which costs nothing and can show a flaky test
  (it may not block on it: 5.1).
