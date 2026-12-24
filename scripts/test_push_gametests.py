"""Tests for push_gametests.py. Stdlib only. Run: python -m unittest discover -s scripts -p "test_*.py" """

import contextlib
import io
import os
import re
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


class TestClassPattern(unittest.TestCase):
    def test_every_registered_class_and_no_other_is_a_test_class(self):
        """When the real gametest package is read, TEST_CLASS should match exactly the registered classes.

        Rule under test: a file is a test class if it has a registerAll method (CI-first GameTests design, 4.3).
        """
        # Arrange
        package = Path(__file__).resolve().parent.parent / hook.GAMETESTS
        texts = {path.stem: path.read_text(encoding="utf-8") for path in package.glob("*.java")}
        registered = set(re.findall(r"^\s+(\w+)\.registerAll\(\);", texts["SpellcraftGameTests"], re.MULTILINE))
        # Act
        matched = {name for name, text in texts.items() if hook.TEST_CLASS.search(text)}
        # Assert
        self.assertGreater(len(registered), 80)
        self.assertEqual(matched, registered)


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
