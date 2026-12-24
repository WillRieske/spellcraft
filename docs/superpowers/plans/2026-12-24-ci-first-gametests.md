# CI-First GameTests Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Spec:** `docs/superpowers/specs/2026-12-24-ci-first-gametests-design.md` ("the spec")

**Goal:** The full GameTest run happens in CI; a push runs only the GameTest classes it edits.

**Architecture:** A new Gradle property names the test classes to run, and the game keeps only the tests those classes
register. A Gradle check stops a run that selects nothing, unless it is asked for by name or runs in CI. The pre-push hook
becomes a Python script that works out the edited classes from the pushed commits.

**Tech Stack:** Java 25, NeoForge 26.4.1.5-beta (ModDevGradle), Gradle with the configuration cache, Python 3 standard
library, pre-commit, Pester 3.4.

## Summary

You push a branch that edits one GameTest class. The hook runs that class and nothing else, and CI runs all 1353 tests.
Task 1 teaches the build to run chosen classes and to refuse an accidental full run. Task 2 makes the push hook use that.
Task 3 keeps the deploy script working. Task 4 changes the documents. Switching on GitHub's merge rule (spec §5) is not a
task here: it waits for Will after the merge.

## Global Constraints

- The names, exactly: Gradle properties `gameTestClasses`, `gameTests`, `allGameTests`; system property
  `spellcraft.gameTestClasses`; messages about the class list start with `GameTest selection:`.
- Error Prone runs with `-Werror`. Run `./gradlew spotlessApply` before a commit that touches Java.
- Test docs: "When …, … should …", then the method under test; `Arrange`, `Act`, `Assert` comments. American spelling.
- Never do a full GameTest run on this machine for this plan. CI does it after the push.
- Memory is short on this machine. Before a step that starts a GameTest server, check that at least 1.5 GB is free, and run
  one Gradle command at a time.
- Stage and commit in separate calls. Conventional commit messages, title at most 100 characters, no attribution lines.
  Do not push.
- Quote `"-PgameTestClasses=A,B"` wherever a person may copy it: PowerShell can split an unquoted comma list.
- The registration list in `SpellcraftGameTests` (the `X.registerAll();` lines) stays as it is.

### Task 1: Select test classes, and stop a run that selects nothing

**Files:**

- Create: `src/main/java/io/github/willrieske/spellcraft/gametest/GameTestClasses.java`
- Create: `src/test/java/io/github/willrieske/spellcraft/gametest/GameTestClassesTest.java`
- Modify: `src/main/java/io/github/willrieske/spellcraft/gametest/SpellcraftGameTests.java:46-60` (a field), after `:151`
  (a check when the static block is done), `:162` (`add`)
- Modify: `build.gradle:45-54` (the `gameTestServer` run) and after `:80` (the check)

**Interfaces:**

- Produces: `-PgameTestClasses=<A,B>`, `-PallGameTests`, and the message prefix `GameTest selection:`, which Tasks 2 to 4 use.

- [x] **Step 1: Write the failing test**

```java
package io.github.willrieske.spellcraft.gametest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** CI-first GameTests design §2. */
class GameTestClassesTest {
    /** Stands for a GameTest class: asks from inside a registerAll method, through a helper as many classes do. */
    private static final class TrailGameTests {
        static boolean registerAll(GameTestClasses selection) {
            return throughAHelper(selection);
        }
    }

    /** Stands for another GameTest class. */
    private static final class MirrorGameTests {
        static boolean registerAll(GameTestClasses selection) {
            return throughAHelper(selection);
        }
    }

    private static boolean throughAHelper(GameTestClasses selection) {
        return selection.keepsRegisteringClass();
    }

    @Nested
    class Of {
        /**
         * When the property is not set, of should select nothing, so that every test runs.
         *
         * <p>Method under test: {@link GameTestClasses#of(String)}
         */
        @Test
        void noPropertyMeansNoSelection() {
            assertThat(GameTestClasses.of(null)).isEmpty();
        }

        /**
         * When the list has no name in it, of should fail: an empty selection must not look like a pass.
         *
         * <p>Method under test: {@link GameTestClasses#of(String)}
         */
        @ParameterizedTest
        @ValueSource(strings = {"", " ", ",", " , "})
        void aListWithoutNamesFails(String list) {
            assertThatThrownBy(() -> GameTestClasses.of(list))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageStartingWith("GameTest selection:");
        }
    }

    @Nested
    class KeepsRegisteringClass {
        /**
         * When a class on the list registers a test, keepsRegisteringClass should be true, and false for a class that is
         * not, with or without spaces around the names.
         *
         * <p>Method under test: {@link GameTestClasses#keepsRegisteringClass()}
         */
        @ParameterizedTest
        @ValueSource(strings = {"TrailGameTests", " TrailGameTests , VexGameTests", "VexGameTests,TrailGameTests,"})
        void onlyListedClassesAreKept(String list) {
            // Arrange
            GameTestClasses selection = GameTestClasses.of(list).orElseThrow();
            // Act & Assert
            assertThat(TrailGameTests.registerAll(selection)).isTrue();
            assertThat(MirrorGameTests.registerAll(selection)).isFalse();
        }

        /**
         * When a test is registered outside any registerAll method, keepsRegisteringClass should fail, so that the test
         * is not dropped in silence.
         *
         * <p>Method under test: {@link GameTestClasses#keepsRegisteringClass()}
         */
        @Test
        void outsideRegisterAllFails() {
            // Arrange
            GameTestClasses selection = GameTestClasses.of("TrailGameTests").orElseThrow();
            // Act & Assert
            assertThatThrownBy(selection::keepsRegisteringClass)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageStartingWith("GameTest selection:");
        }
    }

    @Nested
    class RequireAllSeen {
        /**
         * When some listed names registered no test, requireAllSeen should fail and name each of them, and no other.
         *
         * <p>Method under test: {@link GameTestClasses#requireAllSeen()}
         */
        @Test
        void unknownNamesFail() {
            // Arrange
            GameTestClasses selection =
                    GameTestClasses.of("TrialGameTests,TrailGameTests,Nope").orElseThrow();
            TrailGameTests.registerAll(selection);
            // Act & Assert
            assertThatThrownBy(selection::requireAllSeen)
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageStartingWith("GameTest selection:")
                    .hasMessageContaining("Nope, TrialGameTests")
                    .hasMessageNotContaining("TrailGameTests");
        }

        /**
         * When every listed class registered a test, requireAllSeen should pass.
         *
         * <p>Method under test: {@link GameTestClasses#requireAllSeen()}
         */
        @Test
        void knownNamesPass() {
            // Arrange
            GameTestClasses selection = GameTestClasses.of("TrailGameTests").orElseThrow();
            TrailGameTests.registerAll(selection);
            // Act
            selection.requireAllSeen();
        }
    }
}
```

- [x] **Step 2: Run it to see it fail**

Run: `./gradlew test --tests '*GameTestClassesTest' --console=plain`
Expected: a compile error, `cannot find symbol … GameTestClasses`.

- [x] **Step 3: Write the class**

```java
package io.github.willrieske.spellcraft.gametest;

import java.lang.StackWalker.StackFrame;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * The GameTest classes a run is limited to ({@code -PgameTestClasses=A,B}). Free of Minecraft types, because a unit test
 * that touches {@link SpellcraftGameTests} would register every GameTest. CI-first GameTests design §2.
 */
final class GameTestClasses {
    /** The system property {@code build.gradle} passes the list in. */
    static final String PROPERTY = "spellcraft.gameTestClasses";

    /** Starts every message, to make it easy to find in the server's crash report. */
    private static final String PREFIX = "GameTest selection: ";

    private static final StackWalker STACK = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);

    private final Set<String> requested;
    private final Set<String> seen = new HashSet<>();

    private GameTestClasses(Set<String> requested) {
        this.requested = requested;
    }

    /**
     * Reads a selection.
     *
     * @param list simple class names, separated by commas; null when the run is not limited
     * @return the selection, or empty when {@code list} is null
     * @throws IllegalArgumentException when the list has no name in it
     */
    static Optional<GameTestClasses> of(String list) {
        if (list == null) {
            return Optional.empty();
        }
        Set<String> names = Arrays.stream(list.split(",", -1))
                .map(String::strip)
                .filter(name -> !name.isEmpty())
                .collect(Collectors.toSet());
        if (names.isEmpty()) {
            throw new IllegalArgumentException(PREFIX + "the list of test classes is empty");
        }
        return Optional.of(new GameTestClasses(names));
    }

    /**
     * Whether the class whose {@code registerAll()} is running now is on the list. The class comes from the call stack,
     * because many classes register through a shared helper.
     *
     * @return true when its tests should run
     * @throws IllegalStateException when no {@code registerAll()} is running
     */
    boolean keepsRegisteringClass() {
        String name = STACK.walk(frames -> frames.filter(
                                frame -> frame.getMethodName().equals("registerAll"))
                        .map(StackFrame::getDeclaringClass)
                        .findFirst())
                .orElseThrow(() -> new IllegalStateException(PREFIX + "a test is registered outside registerAll()"))
                .getSimpleName();
        seen.add(name);
        return requested.contains(name);
    }

    /**
     * Checks the list once every class has registered its tests.
     *
     * @throws IllegalArgumentException naming each class on the list that registered no test
     */
    void requireAllSeen() {
        Set<String> unknown = new TreeSet<>(requested);
        unknown.removeAll(seen);
        if (!unknown.isEmpty()) {
            throw new IllegalArgumentException(PREFIX + "no such test class: " + String.join(", ", unknown));
        }
    }
}
```

- [x] **Step 4: Run the test to see it pass**

Run: `./gradlew spotlessApply test --tests '*GameTestClassesTest' --console=plain`
Expected: `BUILD SUCCESSFUL`.

- [x] **Step 5: Use it in `SpellcraftGameTests`**

After the `BY_ENVIRONMENT` field and before the static block that calls `registerAll()` (static fields initialize in order):

```java
    /** The classes this run is limited to ({@code -PgameTestClasses}); empty when every test is registered. */
    private static final Optional<GameTestClasses> SELECTION =
            GameTestClasses.of(System.getProperty(GameTestClasses.PROPERTY));
```

After that static block, a block of its own, so that new `registerAll()` lines cannot land behind the check:

```java
    static {
        SELECTION.ifPresent(GameTestClasses::requireAllSeen);
    }
```

At the start of the `add` method with five parameters:

```java
        if (SELECTION.isPresent() && !SELECTION.get().keepsRegisteringClass()) {
            return;
        }
```

Import `java.util.Optional`.

- [x] **Step 6: Change `build.gradle`**

Replace the comment lines on `-PgameTests` and the `gameTestServer` block with:

```groovy
        // Launches the GameTest server, runs the registered tests, exits non-zero on failure.
        // With no tests registered it crashes by design (fail closed).
        // -PgameTestClasses=A,B runs only the tests those classes register; an unknown name fails.
        // -PgameTests=<selector> runs only the tests whose ID matches (vanilla's --tests option, wildcards
        // allowed: -PgameTests="spellcraft:bound_vex_gear_*").
        // The full run is CI's. See the check at runGameTestServer below.
        gameTestServer {
            type = "gameTestServer"
            systemProperty 'neoforge.enabledGameTestNamespaces', project.mod_id
            if (project.hasProperty('gameTestClasses')) {
                systemProperty 'spellcraft.gameTestClasses', project.property('gameTestClasses').toString()
            }
            if (project.hasProperty('gameTests')) {
                programArguments.addAll '--tests', project.property('gameTests').toString()
            }
        }
```

After the `runGameTestServer` timeout block:

```groovy
// The full GameTest run belongs to CI: here it takes minutes and slows every other project that is testing. So a run
// that selects no tests stops, before anything compiles, unless -PallGameTests asks for it. GitHub sets CI=true.
var gameTestChoices = ['gameTestClasses', 'gameTests', 'allGameTests'].collect { providers.gradleProperty(it) }
var ciVariable = providers.environmentVariable('CI')
gradle.taskGraph.whenReady { graph ->
    if (graph.hasTask(':runGameTestServer') && ciVariable.getOrElse('') != 'true' && !gameTestChoices.any { it.present }) {
        throw new GradleException('''\
            CI does the full GameTest run. Push the branch and read its CI result. To run tests here, choose them:
              "-PgameTestClasses=TrailGameTests,VexGameTests"   the tests of these classes
              "-PgameTests=spellcraft:trail_*"                  the tests whose ID matches
              -PallGameTests                                    every test, on purpose'''.stripIndent())
    }
}
```

- [x] **Step 7: Check the stop, in this order, so that cached configurations are reused**

```bash
t() { echo "== $*"; env "$@" --dry-run --console=plain 2>&1 | grep -E "CI does the full|BUILD|Configuration cache|Reusing" ; }
t CI= ./gradlew runGameTestServer
t CI=true ./gradlew runGameTestServer
t CI= ./gradlew runGameTestServer
t CI= ./gradlew runGameTestServer -PallGameTests
t CI= ./gradlew runGameTestServer
t CI= ./gradlew runGameTestServer -PgameTestClasses=TrailGameTests
t CI= ./gradlew runGameTestServer "-PgameTests=spellcraft:trail_*"
t CI=false ./gradlew runGameTestServer
t CI= ./gradlew tasks
```

Expected, in order: stops, passes, stops, passes, stops, passes, passes, stops, passes. "Stops" is the message and
`BUILD FAILED`; "passes" is `BUILD SUCCESSFUL`.

- [x] **Step 8: One real run each, after checking free memory**

```bash
./gradlew runGameTestServer -PgameTestClasses=TrialGameTests --console=plain > build/t1-unknown.log 2>&1; echo "exit $?"
grep -m1 "GameTest selection:" build/t1-unknown.log
./gradlew runGameTestServer -PgameTestClasses=GiveMorphGameTests,FreeSpotsGameTests --console=plain > build/t1-two.log 2>&1; echo "exit $?"
grep -E "required tests|Running test environment" build/t1-two.log
grep -cE '^\s+(add|SpellcraftGameTests\.add|FangGameTests\.addPadded)\(' src/main/java/io/github/willrieske/spellcraft/gametest/{GiveMorph,FreeSpots}GameTests.java
```

Expected: the first exits non-zero with `GameTest selection: no such test class: TrialGameTests`. The second exits 0 with
`All N required tests passed`, where N is the number of registrations in the two classes (count them by eye if a loop
registers some).

- [x] **Step 9: Build and commit**

Run: `./gradlew build --console=plain > build/t1-build.log 2>&1; echo "exit $?"` (expected: `exit 0`).

```bash
git add build.gradle src/main/java/io/github/willrieske/spellcraft/gametest src/test/java/io/github/willrieske/spellcraft/gametest
```

```bash
git commit -m "build(test): select GameTest classes and stop an accidental full run"
```

> **As built (`df071a0`):** diverged — committed together with Task 3; step 2's failing run was not seen; reason: the check of step 6 breaks the deploy script in a commit without Task 3, and the implementer wrote test and class in one pass. A one-line Javadoc in `SpellcraftGameTests` changed too.

### Task 2: The push hook runs the edited classes

**Files:**

- Create: `scripts/push_gametests.py`
- Create: `scripts/test_push_gametests.py`
- Modify: `.pre-commit-config.yaml:33-38` (the Python test hook) and `:47-54` (the `gametests` hook)

**Interfaces:**

- Consumes: `-PgameTestClasses=<A,B>`, `-PallGameTests` and `GameTest selection:` from Task 1.
- Produces: `choose(repo, env) -> Choice(argument, notes)` and `main(repo, env, run) -> int`.

- [x] **Step 1: Write the failing test,** `scripts/test_push_gametests.py`

```python
"""Tests for push_gametests.py. Stdlib only. Run: python -m unittest discover -s scripts -p "test_*.py" """

import contextlib
import io
import os
import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path
from unittest import mock

import push_gametests as hook

TEST_CLASS = "final class X {\n    static void registerAll() {}\n}\n"
SUPPORT = "final class X {\n    static void help() {}\n}\n"


class PushGameTestsCase(unittest.TestCase):
    """A temporary repository whose origin/main is its first commit, checked out on the branch `feature`.

    Starting git is slow on Windows, so the class builds the repository once and each test gets a copy.
    """

    @classmethod
    def setUpClass(cls):
        # A hook in a linked worktree gets GIT_DIR and friends; git commands here would then hit the real repository.
        clean = {key: value for key, value in os.environ.items() if not key.startswith("GIT_")}
        environment = mock.patch.dict(os.environ, clean, clear=True)
        environment.start()
        cls.addClassCleanup(environment.stop)
        folder = tempfile.TemporaryDirectory()
        cls.addClassCleanup(folder.cleanup)
        cls.original = Path(folder.name) / "repo"
        first = cls()
        first.repo = cls.original
        first.repo.mkdir()
        first.git("init", "--quiet", "--template=", "--initial-branch=main")
        cls.start = first.commit(OldGameTests=TEST_CLASS, GoneGameTests=TEST_CLASS, GameTestSupport=SUPPORT)
        first.git("update-ref", "refs/remotes/origin/main", cls.start)
        first.git("checkout", "--quiet", "-b", "feature")

    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.repo = Path(folder.name) / "repo"
        shutil.copytree(self.original, self.repo)

    def git(self, *args: str) -> str:
        """Run git in the temporary repository, failing the test when git fails."""
        identity = ["-c", "user.name=t", "-c", "user.email=t@example.invalid", "-c", "commit.gpgsign=false"]
        command = ["git", "-C", str(self.repo), *identity, *args]
        return subprocess.run(command, check=True, capture_output=True, text=True).stdout.strip()

    def commit(self, **files: str) -> str:
        """Commit Java files of the gametest package, given as class name and text. Returns the commit."""
        for name, text in files.items():
            path = self.repo / hook.GAMETESTS / f"{name}.java"
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(text, encoding="utf-8")
        self.git("add", "--all")
        self.git("commit", "--quiet", "--allow-empty", "--message=x")
        return self.git("rev-parse", "HEAD")

    def env(self, **changes: str) -> dict[str, str]:
        """What pre-commit sets for a push of HEAD to `feature`, with changes (an empty value: not set)."""
        values = {
            "PRE_COMMIT_FROM_REF": self.start,
            "PRE_COMMIT_TO_REF": "HEAD",
            "PRE_COMMIT_REMOTE_BRANCH": "refs/heads/feature",
            "PRE_COMMIT_REMOTE_NAME": "origin",
        }
        return values | {f"PRE_COMMIT_{name}": value for name, value in changes.items()}


class Choose(PushGameTestsCase):
    def test_edited_and_new_classes_run(self):
        """When test classes were added or changed, choose should select exactly those.

        Function under test: :func:`push_gametests.choose`
        """
        # Arrange
        self.commit(OldGameTests=TEST_CLASS + "// edited\n", NewGameTests=TEST_CLASS)
        # Act
        choice = hook.choose(self.repo, self.env())
        # Assert
        self.assertEqual(choice.argument, "-PgameTestClasses=NewGameTests,OldGameTests")

    def test_support_file_beside_a_class_is_named_and_not_selected(self):
        """When a support file changed beside a test class, choose should run the class and name the file.

        Function under test: :func:`push_gametests.choose`
        """
        # Arrange
        self.commit(GameTestSupport=SUPPORT + "// edited\n", NewGameTests=TEST_CLASS)
        # Act
        choice = hook.choose(self.repo, self.env())
        # Assert
        self.assertEqual(choice.argument, "-PgameTestClasses=NewGameTests")
        self.assertIn("Support files changed (GameTestSupport)", choice.notes[0])

    def test_nothing_runs_without_an_edited_class(self):
        """When no test class was edited, choose should run nothing and say that CI does.

        Function under test: :func:`push_gametests.choose`
        """
        cases = {
            "a support file": {"GameTestSupport": SUPPORT + "// edited\n"},
            "a support file named like a test class": {"CastRuleGameTests": SUPPORT},
            "no file at all": {},
        }
        for name, files in cases.items():
            with self.subTest(name):
                # Arrange
                self.git("reset", "--quiet", "--hard", self.start)
                self.commit(**files)
                # Act
                choice = hook.choose(self.repo, self.env())
                # Assert
                self.assertIsNone(choice.argument)
                self.assertIn("CI runs every GameTest", choice.notes[-1])

    def test_deleted_class_is_left_out_and_renamed_class_has_its_new_name(self):
        """When a class was deleted and another renamed, choose should select only the new name.

        Function under test: :func:`push_gametests.choose`
        """
        # Arrange
        self.git("rm", "--quiet", f"{hook.GAMETESTS}/GoneGameTests.java")
        self.git("mv", f"{hook.GAMETESTS}/OldGameTests.java", f"{hook.GAMETESTS}/RenamedGameTests.java")
        self.commit()
        # Act
        choice = hook.choose(self.repo, self.env())
        # Assert
        self.assertEqual(choice.argument, "-PgameTestClasses=RenamedGameTests")

    def test_unclear_or_unguarded_pushes_run_everything(self):
        """When the range is unknown or the push may reach main, choose should pick a full run.

        Function under test: :func:`push_gametests.choose`
        """
        self.commit(NewGameTests=TEST_CLASS)
        cases = {
            "to main": {"REMOTE_BRANCH": "refs/heads/main"},
            "a tag": {"REMOTE_BRANCH": "refs/tags/v9.9.9"},
            "no branch": {"REMOTE_BRANCH": ""},
            "no start": {"FROM_REF": ""},
            "no end": {"TO_REF": ""},
            "a start git does not have": {"FROM_REF": "1" * 40},
            "a remote with no main": {"REMOTE_NAME": "elsewhere"},
        }
        for name, changes in cases.items():
            with self.subTest(name):
                self.assertEqual(hook.choose(self.repo, self.env(**changes)).argument, "-PallGameTests")

    def test_local_main_ahead_runs_everything(self):
        """When the local main has a commit the remote's main lacks, choose should pick a full run.

        Function under test: :func:`push_gametests.choose`
        """
        # Arrange
        self.git("branch", "--force", "main", self.commit(NewGameTests=TEST_CLASS))
        # Act
        choice = hook.choose(self.repo, self.env())
        # Assert
        self.assertEqual(choice.argument, "-PallGameTests")

    def test_no_local_main_still_selects(self):
        """When the clone has no local main, choose should still select the edited classes.

        Function under test: :func:`push_gametests.choose`
        """
        # Arrange
        self.commit(NewGameTests=TEST_CLASS)
        self.git("branch", "--quiet", "-D", "main")
        # Act
        choice = hook.choose(self.repo, self.env())
        # Assert
        self.assertEqual(choice.argument, "-PgameTestClasses=NewGameTests")


class Main(PushGameTestsCase):
    def run_main(self, code: int, log_text: str, **changes: str) -> tuple[int, str, list[str]]:
        """Run main with a stand-in for Gradle. Returns the exit code, the printed text and Gradle's arguments."""
        arguments: list[str] = []

        def gradle(repo: Path, argument: str, log: Path) -> int:
            arguments.append(argument)
            log.write_text(log_text, encoding="utf-8")
            return code

        printed = io.StringIO()
        with contextlib.redirect_stdout(printed):
            result = hook.main(self.repo, self.env(**changes), gradle)
        return result, printed.getvalue(), arguments

    def test_passing_run_prints_the_result_line_only(self):
        """When the run passes, main should return 0 and print the result, not the whole log.

        Function under test: :func:`push_gametests.main`
        """
        # Arrange
        self.commit(NewGameTests=TEST_CLASS)
        # Act
        code, printed, arguments = self.run_main(0, "noise\nAll 3 required tests passed :)\n")
        # Assert
        self.assertEqual((code, arguments), (0, ["-PgameTestClasses=NewGameTests"]))
        self.assertIn("All 3 required tests passed", printed)
        self.assertNotIn("noise", printed)
        self.assertNotIn("Warning", printed)

    def test_failing_run_keeps_the_exit_code_and_shows_the_failure(self):
        """When the run fails, main should return its exit code and print the failed test and the log's path.

        Function under test: :func:`push_gametests.main`
        """
        # Arrange
        self.commit(NewGameTests=TEST_CLASS)
        failure = "   - spellcraft:new_thing: broke\n" + "noise\n" * 100
        # Act
        code, printed, _ = self.run_main(7, failure)
        # Assert
        self.assertEqual(code, 7)
        self.assertIn("spellcraft:new_thing: broke", printed)
        self.assertIn("push-gametests.log", printed)
        self.assertLess(printed.count("noise"), 100)

    def test_nothing_to_run_starts_no_gradle(self):
        """When no test class was edited, main should return 0 without starting Gradle.

        Function under test: :func:`push_gametests.main`
        """
        # Act
        code, _, arguments = self.run_main(1, "")
        # Assert
        self.assertEqual((code, arguments), (0, []))

    def test_pushed_commit_not_checked_out_is_said(self):
        """When the pushed commit is not the one checked out, main should print a warning.

        Function under test: :func:`push_gametests.main`
        """
        # Arrange
        pushed = self.commit(NewGameTests=TEST_CLASS)
        self.commit()
        # Act
        _, printed, _ = self.run_main(0, "", TO_REF=pushed)
        # Assert
        self.assertIn("the pushed commit is not checked out here", printed)


if __name__ == "__main__":
    unittest.main()
```

- [x] **Step 2: Run it to see it fail**

Run: `python -m unittest discover -s scripts -p "test_push*.py"`
Expected: `ModuleNotFoundError: No module named 'push_gametests'`.

- [x] **Step 3: Write the script,** `scripts/push_gametests.py`

```python
"""Pre-push hook: run the GameTest classes edited in the commits being pushed. CI runs every GameTest.

Design: docs/superpowers/specs/2026-12-24-ci-first-gametests-design.md, section 4. pre-commit gives the range of
commits and the branch on GitHub in PRE_COMMIT_* environment variables.
"""

import os
import re
import subprocess
import sys
from collections.abc import Callable, Mapping
from dataclasses import dataclass
from pathlib import Path

GAMETESTS = "src/main/java/io/github/willrieske/spellcraft/gametest"
MAIN = "refs/heads/main"
FULL_RUN = "-PallGameTests"
TEST_CLASS = re.compile(r"^\s*static void registerAll\(\)", re.MULTILINE)
RESULT_LINE = re.compile(r"required tests (passed|failed)| {3}- spellcraft:|GameTest selection:|error:")
TAIL_LINES = 40


@dataclass(frozen=True)
class Choice:
    """What to run: the Gradle property that selects the tests (None: run nothing), and what to tell the user."""

    argument: str | None
    notes: tuple[str, ...]


def git(repo: Path, *args: str) -> str | None:
    """The output of a git command, or None when it fails."""
    result = subprocess.run(["git", "-C", str(repo), *args], capture_output=True, encoding="utf-8", errors="replace")
    return result.stdout if result.returncode == 0 else None


def main_is_ahead(repo: Path, remote: str) -> bool:
    """Whether the local main has commits the remote's main lacks. True when that cannot be told."""
    if git(repo, "rev-parse", "--verify", "--quiet", MAIN) is None:
        return False
    count = git(repo, "rev-list", "--count", f"refs/remotes/{remote}/main..{MAIN}")
    return count is None or count.strip() != "0"


def choose(repo: Path, env: Mapping[str, str]) -> Choice:
    """Pick the tests for this push. Anything unclear is a full run."""
    start, end, branch = (env.get(f"PRE_COMMIT_{name}") for name in ("FROM_REF", "TO_REF", "REMOTE_BRANCH"))
    if not (start and end and branch):
        return Choice(FULL_RUN, ("Running every GameTest: the commits being pushed are not known.",))
    if branch == MAIN or not branch.startswith("refs/heads/"):
        return Choice(FULL_RUN, (f"Running every GameTest: this push goes to {branch}.",))
    if main_is_ahead(repo, env.get("PRE_COMMIT_REMOTE_NAME") or "origin"):
        return Choice(FULL_RUN, ("Running every GameTest: the local main has commits that may be in this push.",))
    changed = git(repo, "diff", "--no-renames", "--diff-filter=AM", "--name-only", "-z", start, end, "--", GAMETESTS)
    if changed is None:
        return Choice(FULL_RUN, ("Running every GameTest: git could not list the changes.",))
    classes: list[str] = []
    support: list[str] = []
    for path in (name for name in changed.split("\0") if name.endswith(".java")):
        text = git(repo, "show", f"{end}:{path}")
        if text is None:
            return Choice(FULL_RUN, (f"Running every GameTest: git could not read {path}.",))
        (classes if TEST_CLASS.search(text) else support).append(Path(path).stem)
    notes = [f"Support files changed ({', '.join(support)}): CI covers the tests that use them."] if support else []
    if not classes:
        return Choice(None, (*notes, "No GameTest class was edited, so none runs here. CI runs every GameTest."))
    notes.append(f"Running the edited GameTest classes: {', '.join(classes)}. CI runs every GameTest.")
    return Choice(f"-PgameTestClasses={','.join(classes)}", tuple(notes))


def run_gradle(repo: Path, argument: str, log: Path) -> int:
    """Run the GameTest server with its output in the log. Returns Gradle's exit code."""
    with log.open("wb") as out:
        command = ["sh", "./gradlew", "runGameTestServer", argument, "--console=plain"]
        return subprocess.run(command, cwd=repo, stdout=out, stderr=subprocess.STDOUT).returncode


def main(repo: Path, env: Mapping[str, str], run: Callable[[Path, str, Path], int] = run_gradle) -> int:
    """Choose, run and report. Returns the exit code of the run, or 0 when there is nothing to run."""
    choice = choose(repo, env)
    print(*choice.notes, sep="\n", flush=True)
    if choice.argument is None:
        return 0
    pushed = git(repo, "rev-parse", f"{env.get('PRE_COMMIT_TO_REF')}^{{commit}}")
    if pushed is not None and pushed != git(repo, "rev-parse", "HEAD"):
        print("Warning: the pushed commit is not checked out here; the tests run on the files in this folder.")
    log = repo / "build" / "push-gametests.log"
    log.parent.mkdir(exist_ok=True)
    code = run(repo, choice.argument, log)
    lines = log.read_text(encoding="utf-8", errors="replace").splitlines()
    print(*(line for line in lines if RESULT_LINE.search(line)), sep="\n")
    if code != 0:
        print("", *lines[-TAIL_LINES:], "", f"The GameTest run failed. Full log: {log}", sep="\n")
    return code


if __name__ == "__main__":
    sys.stdout.reconfigure(errors="replace")
    sys.exit(main(Path.cwd(), os.environ))
```

- [x] **Step 4: Run the tests to see them pass**

Run: `python -m unittest discover -s scripts -p "test_push*.py"`
Expected: `Ran 11 tests`, `OK` (up to half a minute on a loaded machine: each git command starts a process).

- [x] **Step 5: Change the hooks in `.pre-commit-config.yaml`**

The Python test hook becomes:

```yaml
      - id: python-script-tests
        name: Python script tests
        entry: python -m unittest discover -s scripts -p "test_*.py"
        language: system
        pass_filenames: false
        files: ^(scripts/(test_)?(spell_icons|robe_texture|push_gametests)\.py|src/main/resources/assets/spellcraft/textures/)
```

The `gametests` hook becomes:

```yaml
      # Runs only the GameTest classes edited in the pushed commits; CI runs every GameTest. `verbose`, because
      # pre-commit otherwise hides what a passing hook prints, and this one says what it left to CI.
      - id: gametests
        name: GameTests of the edited test classes
        entry: python scripts/push_gametests.py
        language: system
        pass_filenames: false
        always_run: true
        verbose: true
        stages: [pre-push]
```

- [x] **Step 6: Run the hook as pre-commit would, for this branch**

```bash
pre-commit run gametests --hook-stage pre-push --from-ref origin/main --to-ref HEAD --remote-branch refs/heads/claude/ci-first-gametests --local-branch refs/heads/claude/ci-first-gametests --remote-name origin --remote-url x
```

Expected: `Passed`, with a line that names the support files `GameTestClasses` and `SpellcraftGameTests`, and `No GameTest
class was edited, so none runs here. CI runs every GameTest.` No server starts.

- [x] **Step 7: Commit**

```bash
git add scripts/push_gametests.py scripts/test_push_gametests.py .pre-commit-config.yaml
```

```bash
git commit -m "ci(test): run only the edited GameTest classes before a push"
```

> **As built (`736b706`):** diverged — committed before Task 1; reason: pre-commit does not run while its own config has unstaged changes.

### Task 3: The deploy script

**Files:**

- Modify: `scripts/Deploy-TestEnv.ps1:61`
- Modify: `scripts/DeployTestEnv.psm1:312-362` (`Get-GameTestSelectorSource`)
- Test: `scripts/tests/DeployTestEnv.Tests.ps1:1393-1471`

**Interfaces:**

- Consumes: `-PallGameTests` and the property name `gameTestClasses` from Task 1.

- [x] **Step 1: Write the failing tests.** In `Describe 'Get-GameTestSelectorSource'`:

Add `ORG_GRADLE_PROJECT_gameTestClasses = $null` to `$Clear`. After the test `'names the environment variable
ORG_GRADLE_PROJECT_gameTests'` add:

```powershell
    It 'names the environment variable ORG_GRADLE_PROJECT_gameTestClasses' {
        $d = New-Dirs 'env-project-classes'
        $vars = $Clear.Clone()
        $vars.ORG_GRADLE_PROJECT_gameTestClasses = 'TrailGameTests'
        $r = Invoke-WithEnv $vars { Get-GameTestSelectorSource -RepoRoot $d.Repo -GradleUserHome $d.Home }
        $r | Should Match 'ORG_GRADLE_PROJECT_gameTestClasses'
    }
    It 'names GRADLE_OPTS when it carries -Dorg.gradle.project.gameTestClasses' {
        $d = New-Dirs 'env-opts-classes'
        $vars = $Clear.Clone()
        $vars.GRADLE_OPTS = '-Xmx1g -Dorg.gradle.project.gameTestClasses=TrailGameTests'
        $r = Invoke-WithEnv $vars { Get-GameTestSelectorSource -RepoRoot $d.Repo -GradleUserHome $d.Home }
        $r | Should Match 'GRADLE_OPTS'
    }
```

Add `'gameTestClasses=TrailGameTests'` to the list of lines found in the repo's `gradle.properties`, and
`'gameTestClassesExtra=1', 'allGameTests=1'` to the list of lines that are no selector.

- [x] **Step 2: Run them to see the three new positive tests fail**

Run: `powershell -NoProfile -ExecutionPolicy Bypass -Command "Import-Module Pester -RequiredVersion 3.4.0; Invoke-Pester -Path scripts/tests/DeployTestEnv.Tests.ps1 -TestName 'Get-GameTestSelectorSource' -EnableExit"`
Expected: 3 failed.

- [x] **Step 3: Change `Get-GameTestSelectorSource`**

The environment check becomes a loop, and both patterns take either name:

```powershell
    foreach ($property in 'gameTests', 'gameTestClasses') {
        if ([Environment]::GetEnvironmentVariable("ORG_GRADLE_PROJECT_$property")) {
            return "the environment variable ORG_GRADLE_PROJECT_$property"
        }
    }
```

```powershell
        if ($value -and $value -match '(?<![\w.])-Dorg\.gradle\.project\.(gameTests|gameTestClasses)(?![\w.])') {
```

```powershell
            if ($line -match '^\s*(systemProp\.)?(org\.gradle\.project\.)?(gameTests|gameTestClasses)(\s*[=:]|\s|$)') { return $path }
```

In its help text, the first sentence of `.DESCRIPTION` becomes: "build.gradle runs only some of the GameTests when the
Gradle project property gameTests (a test ID pattern) or gameTestClasses (class names) exists, so such a run must not be
recorded as a full pass." Where the rest of that text names `gameTests` as the example property, add "(or
gameTestClasses)" once.

- [x] **Step 4: Ask for the full run in `Deploy-TestEnv.ps1`**

```powershell
    -RunGameTests { & .\gradlew.bat runGameTestServer -PallGameTests | Out-Host; $LASTEXITCODE } `
```

- [x] **Step 5: Run all deploy tests to see them pass**

Run: `powershell -NoProfile -ExecutionPolicy Bypass -Command "Import-Module Pester -RequiredVersion 3.4.0; Invoke-Pester -Path scripts/tests -EnableExit"`
Expected: 0 failed. Then `.\gradlew.bat runGameTestServer -PallGameTests --dry-run` from PowerShell ends with
`BUILD SUCCESSFUL`, which proves that PowerShell passes the flag on.

- [x] **Step 6: Commit**

```bash
git add scripts/Deploy-TestEnv.ps1 scripts/DeployTestEnv.psm1 scripts/tests/DeployTestEnv.Tests.ps1
```

```bash
git commit -m "fix(scripts): ask for the full GameTest run and know the class selector"
```

> **As built (`df071a0`):** diverged — 4 new tests failed at first, not 3, because one line is tested in two files; reason: miscount in the plan.

### Task 4: The documents

**Files:**

- Modify: `CLAUDE.md:21-22`, `:94-95`; `README.md:146-147`
- Modify: `docs/superpowers/specs/2026-10-01-deploy-test-env-design.md:108-112`, `:150`
- Modify: `docs/superpowers/specs/2026-09-28-upside-down-design.md:126`, `:160`

- [x] **Step 1: `CLAUDE.md`, commands table.** Replace the two `runGameTestServer` rows with these three:

```markdown
| `./gradlew runGameTestServer "-PgameTestClasses=TrailGameTests,VexGameTests"` | The GameTests (server rules and common Mixins) those classes register: the normal run on this machine, while working and in reviews. An unknown class name fails with `GameTest selection:` in the log. Non-zero exit on failure |
| `./gradlew runGameTestServer "-PgameTests=spellcraft:bound_vex_gear_*"` | Only the GameTests whose ID matches (wildcards allowed), for the inner loop while writing a test. A selector that matches nothing fails. Never a substitute for the full run: a name cannot tell which tests a change affects |
| `./gradlew runGameTestServer -PallGameTests` | Every GameTest. CI does this on every push, so do not do it here out of habit; without `-PallGameTests` or a selector the command stops (not in CI). The task fails after 8 minutes (`build.gradle` `timeout`): a timeout most likely means a hung test (a test whose structure chunks never tick never starts and never times out). A full run took 3 to 6 minutes on 2026-12-23 (1353 tests), depending on the load; raise the limit if the suite outgrows it. On a loaded machine a run can pass and still hit the timeout, so read the log's "All N required tests passed" line before assuming a hung test |
```

- [x] **Step 2: `CLAUDE.md`, rules.** Replace the last bullet of the rules (`**Commits:**`) with:

```markdown
- **Commits:** conventional (gitlint). The commit gate (`.claude/gate.json`) runs
  `spotlessCheck` and `build`; pre-push runs the GameTest classes edited in the pushed commits
  (`scripts/push_gametests.py`), and every GameTest when the push goes to `main`. Push `main` on its own, never in one
  command with another branch: the hook sees only the first.
- **CI does the full GameTest run.** While working and in reviews, run the related classes with `-PgameTestClasses`, push
  the branch, and read CI. Say that the full suite passes only when every CI run for that exact commit is green
  (`gh run list --commit <sha>`). A run that fails and then passes is a flaky test to look at, not a pass.
  Design: `docs/superpowers/specs/2026-12-24-ci-first-gametests-design.md`.
```

- [x] **Step 3: `README.md`.** Replace the two `runGameTestServer` rows with:

```markdown
| `./gradlew runGameTestServer "-PgameTestClasses=TrailGameTests"` | GameTests on a headless server, only those of the classes named (separate several with commas) |
| `./gradlew runGameTestServer "-PgameTests=spellcraft:trail_*"` | Only the GameTests whose ID matches (wildcards allowed) |
| `./gradlew runGameTestServer -PallGameTests` | Every GameTest (3 to 6 minutes; CI does this on every push) |
```

- [x] **Step 4: The amended specs**

In `2026-10-01-deploy-test-env-design.md`: in the paragraph that starts "A GameTest selector set outside the command line",
write "the Gradle property `gameTests` or `gameTestClasses`" for "the Gradle property `gameTests`". In step 2 of its flow
write `.\gradlew.bat runGameTestServer -PallGameTests` for `.\gradlew.bat runGameTestServer`, and after that sentence add:
"(The flag dates from 2026-12-24: without it a full run stops, see
[`2026-12-24-ci-first-gametests-design.md`](2026-12-24-ci-first-gametests-design.md).)"

In `2026-09-28-upside-down-design.md`: the table row becomes
``| pre-push | The GameTest classes edited in the push; CI runs all of them ([design](2026-12-24-ci-first-gametests-design.md)) |``.
In its test list write ``**GameTests (`gradlew runGameTestServer -PallGameTests`)**`` for
``**GameTests (`gradlew runGameTestServer`)**``.

- [x] **Step 5: Look for what was missed**

Run: `git grep -nE "runGameTestServer" -- ':!docs/superpowers/plans' ':!docs/api-notes.md' ':!docs/superpowers/specs/evoking' ':!docs/superpowers/specs/morph'`
Expected: no line outside CI's `ci.yml` presents the bare command as something to run on this machine. Fix any that does.

- [x] **Step 6: Lint and commit**

Run: `pre-commit run markdownlint-cli2 --files CLAUDE.md README.md docs/superpowers/specs/2026-10-01-deploy-test-env-design.md docs/superpowers/specs/2026-09-28-upside-down-design.md`
Expected: `Passed`.

```bash
git add CLAUDE.md README.md docs/superpowers/specs
```

```bash
git commit -m "docs(test): CI does the full GameTest run"
```

> **As built (`4927aa6`):** diverged — the release steps in the Upside Down spec (line 188) also got `-PallGameTests`; reason: step 5's search found them.

## After the tasks

- The branch review, the push and the pull request. The push itself is the first real use of the hook, and the pull
  request's CI is the full run.
- Will's go-ahead for GitHub's merge rule (spec §5), after the merge.

## Divergence index

<!-- generated by plan_map.py --write-index; do not edit -->

| Task | SHA | Divergence |
|---|---|---|
| 1 | `df071a0` | committed together with Task 3; step 2's failing run was not seen; reason: the check of step 6 breaks the deploy script in a commit without Task 3, and the implementer wrote test and class in one pass. A one-line Javadoc in `SpellcraftGameTests` changed too. |
| 2 | `736b706` | committed before Task 1; reason: pre-commit does not run while its own config has unstaged changes. |
| 3 | `df071a0` | 4 new tests failed at first, not 3, because one line is tested in two files; reason: miscount in the plan. |
| 4 | `4927aa6` | the release steps in the Upside Down spec (line 188) also got `-PallGameTests`; reason: step 5's search found them. |
