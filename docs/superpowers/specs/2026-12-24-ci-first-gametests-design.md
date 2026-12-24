# CI-first GameTests (design)

**Date:** 2026-12-24
**Status:** Design approved by Will on 2026-12-24 (in conversation); this text awaits its review
**Amends:** [`2026-10-01-deploy-test-env-design.md`](2026-10-01-deploy-test-env-design.md) (its step 2 command and its
selector check)
**Related:** the CI-first testing prospectus, `~/.claude/docs/superpowers/specs/2026-12-23-ci-first-testing-prospectus.md`
(outside this repo). This is that approach applied to Spellcraft.

## Summary

The full GameTest suite moves from the development machine to GitHub's machines (CI). Today it runs on the development
machine at the end of a review and again on the push, about three minutes each, and slows every other project that is
testing at the time. CI already runs the same suite on every push, for free.

**An example.** You finish a review fix that edits `ShellTargets.java` and `ShellTargetGameTests.java`, and push. The push
hook runs the tests of `ShellTargetGameTests` only. GitHub runs all of them, and the pull request cannot merge until that
run passes.

What changes:

1. The push hook runs only the GameTest classes edited in the commits being pushed.
2. GitHub blocks a merge to `main` until CI passes.
3. A full run on the development machine has to be asked for by name, so no one starts one out of habit.

The price: a production change that breaks a test nobody edited shows up in CI, about 3 to 5 minutes after the push, and
not before it.

## Key terms

| Term | Meaning |
|---|---|
| **CI** | The checks GitHub runs on its own machines after a push or for a pull request (`.github/workflows/ci.yml`). |
| **GameTest** | A test that runs inside a real, headless Minecraft server. |
| **Test class** | A class in the `gametest` package with a `registerAll()` method, such as `ShellTargetGameTests`. |
| **Support file** | Any other file in that package: shared helpers, and `SpellcraftGameTests`, which registers the test classes. |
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
- `main` has no protection: GitHub would merge a pull request with failing checks.

## 2. Selecting test classes

2.1. `./gradlew runGameTestServer "-PgameTestClasses=ShellTargetGameTests,TrailGameTests"` runs the tests of those
classes only. Names are simple class names, separated by commas; spaces around a name are ignored.

2.2. A name that is no test class stops the run with a non-zero exit code and a message that lists each such name. So does
a list with no names in it. A misspelled name must never look like a pass.

2.3. `-PgameTests=<pattern>`, which matches test IDs, stays as it is. With both given, a test must match both.

2.4. How: `build.gradle` hands the list to the game as the system property `spellcraft.gameTestClasses`.
`SpellcraftGameTests.add`, the one place every test is registered through, then keeps a test only if the class whose
`registerAll()` is running is on the list. It finds that class on the call stack (`StackWalker`), and only when the
property is set. The registration list in `SpellcraftGameTests` stays as it is.

Why the call stack: the alternatives are to give each of about 87 registration lines a class name, or to change every
`add` call. Two open branches add lines to that list now, and a line added in the old form after such a change would be a
silent gap. `GameTestRegistrationTest` already checks the present form.

Why not Minecraft's own `--tests`: it takes one pattern, and a test's ID does not name its class.

## 3. No full run by accident

3.1. On the development machine, `runGameTestServer` without a selector stops before anything compiles. The message names
the three ways on: `-PgameTestClasses=`, `-PgameTests=` and `-PallGameTests`.

3.2. `-PallGameTests` allows a full run. It only lifts the stop: a selector given with it still narrows the run.

3.3. In CI nothing changes. GitHub sets the environment variable `CI` to `true`, and then a plain `runGameTestServer` is a
full run.

3.4. The other run tasks (`runClient`, `runServer`, `runData`) are not affected.

## 4. The push hook

4.1. The hook runs `python scripts/push_gametests.py`. The script gets the range of commits being pushed and the branch
name on GitHub from pre-commit (`PRE_COMMIT_FROM_REF`, `PRE_COMMIT_TO_REF`, `PRE_COMMIT_REMOTE_BRANCH`).

4.2. What it runs:

| Case | Run |
|---|---|
| The push goes to a branch other than `main`, and test classes were edited | Those classes (`-PgameTestClasses=`) |
| The push goes to a branch other than `main`, and no test class was edited | Nothing. It says that CI decides |
| The push goes to `main`, or to anything that is not a branch (a tag with new commits) | A full run |
| The branch or the range is missing, or git cannot list the changes | A full run |

4.3. Edited means added or changed between the two ends of the range. A deleted class has no tests to run. A renamed class
counts under its new name.

4.4. A support file has no tests of its own. When one was edited, the script names it and says that CI covers the tests
that use it.

4.5. The script prints what it runs and why, and ends with Gradle's exit code, so a failing test still blocks the push.

4.6. A branch's first push covers all of the branch's commits. For Morph Part 3 that is 22 test classes and 369 of 1349
tests. Later pushes cover only the new commits.

Why `main` keeps the full run: the owner can push to `main` directly, and nothing on GitHub stops a red commit there.

Known limit: when one push updates several branches or tags, pre-commit passes on only the first one with new commits.
This was already so.

## 5. Merging

5.1. `main` on GitHub gets a branch protection rule: the checks `build` and `secrets` must pass before a pull request
merges. The branch need not be up to date with `main` first.

5.2. The rule does not bind the owner as administrator: release commits can still go straight to `main` (4.2 checks them
locally), and the owner can override a red check on purpose. This matches decision 5 of the prospectus.

5.3. This is a setting of the repository, not a file. It is switched on once, with Will's go-ahead, after the pull request
for this design has merged.

## 6. Reviews and reports

`CLAUDE.md` gets these rules:

6.1. While working and in reviews, run the GameTests related to the change with a selector. Do not do a full run on the
development machine; push the branch and read CI.

6.2. Say that the full suite passes only when CI is green for that exact commit.

6.3. Its commands table lists `-PgameTestClasses`, `-PallGameTests` and what the push hook runs.

`README.md` gets the changed commands.

## 7. The deploy script

7.1. `scripts/Deploy-TestEnv.ps1` keeps its full run before a playtest, and still skips it when nothing changed since the
last passing run. Its command gets `-PallGameTests`.

7.2. `Get-GameTestSelectorSource` looks for `gameTestClasses` as it does for `gameTests`: when either is set outside the
command line, only some tests run, so the run is not recorded as verified.

## 8. Tests

- **Unit tests (JUnit):** reading the class list: one name, several, spaces, an empty list; and finding the names that are
  no test class.
- **Script tests (Python `unittest`):** every row of the table in 4.2, a deleted class, a renamed class, a support file
  only, a support file together with a test class, and passing on the exit code. The renamed and deleted cases use a real
  temporary git repository, with git's own `GIT_*` variables cleared first: a hook that runs in a linked worktree sets
  them, and a test once wrote into the real repository because of that (2026-11-23).
- **Deploy-script tests (Pester):** the new selector name in each place 7.2 looks.
- **By running Gradle once each:** no selector stops with the message; an unknown class fails; a known class runs just its
  tests; `CI=true` with a selector is accepted.
- **CI:** the pull request's own run is the full run.
- **After 5.3 is on:** GitHub reports `build` and `secrets` as required on an open pull request.

## 9. Not in this step

- Picking tests by recorded coverage, as testmon does for Python. It gives an earlier warning, not a stronger check. It is
  worth another look if CI often finds failures that the local tests missed.
- Making the suite itself faster. Two of its batches take 19 of 166 seconds each.
- A nightly full run. Nothing on the development machine keeps a backlog that one would clear.
- Changing the CI workflow. A pull request's commit is tested twice, which costs nothing and can expose a flaky test.
