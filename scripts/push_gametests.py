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
