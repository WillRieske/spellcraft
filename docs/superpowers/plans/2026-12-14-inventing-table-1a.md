# Inventing Table Step 1a: The First Playable Table Implementation Plan

**Status:** implemented 2026-12-15; playtest pending

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A player crafts an **Inventing Table**, opens its screen, puts in a shape part and a power part, picks melee, tool or food, raises numbers for emeralds, sets durability for netherite, types a name, clicks the result and gets a working **invention**; every invention is written to the host's **book of inventions**, everyone sees the notice, and the console or the host can remove a page.

**Architecture:** A pure core, `inventing.rules`, holds every rule and number (kinds, the step rule, prices, payment, names, durability, the ordered result check, button ids, the book's room rules). `inventing` holds the Minecraft side: one block, one menu whose server copy owns the draft and recomputes it every tick, one item `spellcraft:invention` whose copies carry a `Description` data component from which all vanilla data is derived, a book kept in one JSON file through a `BookStore` (file or in-memory), one serverbound packet for the two typed fields, and one command. `client.inventing` holds the screen and an item model type that draws both parts. The client decides nothing.

**Tech Stack:** Minecraft 26.3, NeoForge 26.3.0.23-beta, Java 25, JUnit 5 + jqwik + AssertJ (pure core and the file store), NeoForge GameTests (server rules), Gson (the book file; it ships with Minecraft, and Task 1 puts Minecraft's libraries on the unit-test classpath).

**Spec:** `2026-11-22-inventing-table-design.md`, step 1a of §1.2: §2, §3, §4 (not §4.3), §5.1–§5.4, §7.1, §7.3–§7.5, §8.1, §8.2, §8.4 (the notice only), §8.6 and §8.7 (the console and the host; `remove <name> confirm` only), §9 (the first two settings), §10, §11, §12, §13 (the 1a items). Kids' version: `inventing-table-kids-guide.md`.

**Builds on:** nothing in the spell framework. The probe of 2026-11-23 (saved beside this plan as `2026-12-14-inventing-table-1a-probe.patch`; never apply it, only read it) holds working test code for Task 8 (the refusals) and Tasks 10a and 10b (the show-only slot); those tasks carry it over.

## Global Constraints

- **Not in this step** (spec §1.2): enchantments (no Enchantments tab, no XP price, every invention has an empty enchantment list), thrown and ranged kinds, special ammo, the synced mirror, the creative tab's inventions, the advancements, The Book of Inventions item, `bookOwner`, the pop-up, `remove-by`, `give`, `help`. If a step seems to need one of these, stop and report.
- Server owns state. The client reads only what vanilla syncs (menu slots, menu data values, item components). **One new packet, serverbound only: `InventingText`** (Task 11). No clientbound packet, **no Mixin, no access-transformer line** in this step.
- **Task numbers.** The tasks run 1 to 9, then 10a, 10b and 10c (the menu, split in three so each part fits one worker and ends green), then 11 to 14.
- Client-only code lives under `io.github.willrieske.spellcraft.client` (ArchUnit rule 1). Pure core (`inventing.rules`): only `java..` and its own package (the ArchUnit rule Task 1 adds). TDD (RED test first); jqwik properties for invariants; `./gradlew pitest` in Task 14.
- Error Prone runs with `-Werror`; suppress only with `@SuppressWarnings("<Check>")` plus a comment saying why. Compare entities and items with `equals`/`is`, never `==` on boxed or entity values (`ReferenceEquality` fails the build).
- Javadoc on every class, method, field and constant (private ones too), lines <= 120 columns; American spelling; plain words. The snippets leave out imports and some Javadoc (enum constants, record `@param`s, private fields, overrides, test helpers) to stay short; the code you commit has both. `spotlessApply` does not wrap comments. Every test (JUnit and GameTest) gets a When/should Javadoc and a `<p>Method under test:` line.
- Tests follow `~/.claude/development-methodology.md` § Conventions, *Unit test style* (When/should docs, `// Arrange` / `// Act` / `// Assert`, `@Nested` per method, one-line form for one-statement tests; jqwik `@Group` classes are not static and carry `@SuppressWarnings("ClassCanBeStatic")` with the comment `TrailPropertiesTest` uses). Mirror `TrailTest` / `TrailPropertiesTest` (unit and properties) and `ScribingGameTests` (GameTests that drive a menu).
- **Citing the spec in code:** write `Inventing spec §3.3`. Never write the words `Functional spec` in inventing code or tests: `FunctionalSpecReferencesTest` reads them as a paragraph of the Evoking functional spec and fails.
- No new test may read a file outside `src` and the Gradle files: the deploy script's skip check hashes only those (`scripts/DeployTestEnv.psm1:177`).
- Never claim a visual or feel behavior works: Task 14 adds playtest items. Visual items are Will's.
- **Never bump the version, never create a tag.** No branch switching, no merging, no pushing.
- Never run `git checkout`/`git restore`/`git stash` on a file with uncommitted work. Stage and commit in two separate commands, then check `git log --oneline -1`. Conventional commit messages (gitlint), no attribution lines.
- Every vanilla or NeoForge call is checked against `C:\dev\spellcraft\build\mc-src` and `build\nf-src` before use (extract per CLAUDE.md "Minecraft sources" if missing). Where a snippet here disagrees with the sources, the sources win; say so in the commit body. Facts this plan already relies on, all read from those sources on 2026-12-14:
  - GUI drawing is `GuiGraphicsExtractor` with `extractBackground` / `extractLabels` / `text(...)` / `fill(...)`; there is no `GuiGraphics`, `renderBg` or `drawString`. Mouse and key handlers take `MouseButtonEvent` / `KeyEvent`.
  - `DataComponents.UNBREAKABLE` is `DataComponentType<Unit>`. `AttributeModifier` is `(Identifier id, double amount, Operation operation)`.
  - `Player.drop` takes `(ItemStack, boolean, Prediction)`. Give-or-drop is `player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY)` (`net.minecraft.util.Prediction`; there is no one-argument form, `Inventory.java:306-310`).
  - A block's and an item's properties need an id; `DeferredRegister.Blocks.registerBlock` and `DeferredRegister.Items.registerItem` / `registerSimpleBlockItem` set it.
  - `BuiltInRegistries.ITEM.getValue(id)` returns air for an unknown id; use `getOptional(id)`.
  - `ServerPlayer.tick` calls `containerMenu.broadcastChanges()` every tick; a mock player in a GameTest is never ticked, so tests call `menu.broadcastChanges()` by hand.
  - The console's `CommandSourceStack.source` is the `MinecraftServer` itself.
- GameTests: inner loop `./gradlew runGameTestServer "-PgameTests=spellcraft:inventing_*"`; before each task's commit that adds GameTests, the full `./gradlew runGameTestServer` **twice** (flakiness), expecting `All M required tests passed` both times, where M is the previous total plus the tests this task registers (count the new `add(` lines in `git diff --cached`; write M in the commit body). Task 1 measures the baseline (the last recorded total is 826, `docs/api-notes.md` §26–§27).
- **Registering a GameTest class.** Each class has `static void registerAll()` with one line per test, `SpellcraftGameTests.add(SHARED, "inventing_<name>", Class::method);`, and its call goes at the end of the static block of `SpellcraftGameTests`. A test that changes config uses the environment `"config_mutation"` and `GameTestSupport.withConfig`. Tests in one batch run at the same time: every test makes its own `MemoryBookStore` (Task 6) unless it tests the server's own book.
- Numbers below are requirements copied from the spec. Do not round or "improve" them.

## File Structure

All paths are under `src/main/java/io/github/willrieske/spellcraft/` unless they start with `src/`, `docs/` or a file name.

| File | Responsibility |
|---|---|
| `inventing/rules/Kind.java`, `InventionNumber.java` | The five kinds and their numbers; the step rule and ceilings (spec §3.1, §3.3) |
| `inventing/rules/Prices.java`, `Payment.java` | Emerald and netherite prices; what to take and what change to give (§7.1, §7.3, §7.4) |
| `inventing/rules/NameRule.java`, `DurabilityRule.java` | The name rule and its comparison key (§8.2); parsing and range of the durability field (§3.4) |
| `inventing/rules/Reason.java`, `ResultCheck.java`, `ButtonIds.java` | The ordered reasons of §2.6; menu button ids (§10.1) |
| `inventing/rules/PageCover.java`, `BookRules.java` | A page's cover; the name and room rules of an added page (§8.1, §8.2) |
| `inventing/Part.java`, `Body.java`, `Description.java` | What a copy carries, as plain ids (§4.1) |
| `inventing/ModInventing.java` | Every registration of the feature |
| `inventing/InventingTableBlock.java` | The block (§2.1, §2.2) |
| `inventing/PartReader.java`, `InventionStacks.java`, `InventionItem.java` | A part's starting numbers; a description to a copy and back in line; the item (§3.3, §4.1, §5.1–§5.4) |
| `inventing/CopyGuards.java` | The anvil and grindstone refusals (§4.4) |
| `inventing/BookStore.java`, `MemoryBookStore.java`, `FileBookStore.java`, `StoredPage.java`, `Book.java`, `Books.java` | The book: the store interface and its two forms, and the server's book (§8.1) |
| `inventing/Inventors.java`, `Wallet.java` | Who pays nothing; counting and taking emeralds and netherite (§7.4, §7.5) |
| `inventing/ShowOnlySlot.java`, `InventingMenu.java` | The slot that only shows; the menu and its draft (§2.4–§2.7, §10.1) |
| `inventing/InventingText.java`, `InventingNetwork.java` | The packet (§10.2) |
| `inventing/Owners.java`, `InventionsCommand.java` | The owner test and `/inventions remove <name> confirm` (§8.6, §8.7) |
| `client/inventing/InventingScreen.java`, `InventionItemModel.java`, `InventingClient.java` | The screen, the look, client registrations (§2.3, §4.2, §10.4) |
| `config/ServerConfig.java`, `Spellcraft.java`, `evoking/EvokingNetwork.java`, `evoking/EvokingRequest.java` | The `inventing` section; registers and the table's creative tab; two javadoc lines |
| `src/main/resources/assets/spellcraft/{blockstates,models/block,items,lang}`, `data/spellcraft/{recipe,loot_table/blocks}`, `data/minecraft/tags/block/mineable/axe.json` | The table's data and assets, the invention's item definition, lang lines |
| `gametest/Inventing{Copy,Guard,Block,Slot,Wallet,Inventors,Menu,Take,Packet,Command}GameTests.java`, `InventingTestSupport.java`, `GameTestSupport.java` | GameTests |
| `src/test/java/.../inventing/rules/*Test.java` (`ReasonTest.java` among them), `inventing/DescriptionTest.java`, `inventing/MemoryBookStoreTest.java`, `inventing/FileBookStoreTest.java`, `GameTestRegistrationTest.java`, `ArchitectureTest.java`, `SpellAssetsTest.java`, `InventingTableAssetsTest.java` | Unit tests |
| `build.gradle`, `CLAUDE.md`, `README.md`, `docs/api-notes.md`, `docs/playtest-checklist.md`, `docs/mutation-testing.md`, `docs/superpowers/specs/inventing-table-kids-guide.md`, the `**Status:**` lines of this plan and of the spec, `src/main/templates/META-INF/neoforge.mods.toml` | Gates and docs |

---

### Task 1: The pure package, kinds and the step rule

**Files:**

- Create: `inventing/rules/Kind.java`, `inventing/rules/InventionNumber.java`
- Create: `src/test/java/io/github/willrieske/spellcraft/inventing/rules/InventionNumberTest.java`, `InventionNumberPropertiesTest.java`, `KindTest.java`
- Create: `src/test/java/io/github/willrieske/spellcraft/GameTestRegistrationTest.java`
- Modify: `src/test/java/io/github/willrieske/spellcraft/ArchitectureTest.java`, `build.gradle` (Step 2: `addModdingDependenciesTo(sourceSets.test)` in the `neoForge { ... }` block, its own commit; Step 7: the pitest lists, near line 160), `CLAUDE.md` (the pure-core rule)

**Interfaces:**

- Produces:
  - `enum Kind { MELEE, TOOL, FOOD, THROWN, RANGED }` with `String id()` (lower case), `List<InventionNumber> numbers()`, `boolean available()` (true for MELEE, TOOL, FOOD in this step), `static Optional<Kind> byId(String)`, `static Optional<Kind> byIndex(int)`.
  - `enum InventionNumber { DAMAGE, ATTACK_SPEED, SHOT_SPEED, MINING_SPEED, HUNGER, SATURATION }` with `String id()`, `double smallestStep()`, `double ceiling()`, `double value(double start, int steps)`, `boolean atCeiling(double start, int steps)`, `static Optional<InventionNumber> byIndex(int)`.

- [x] **Step 1: Measure the GameTest baseline**

Run: `./gradlew runGameTestServer --console=plain 2>&1 | grep "required tests"`
Expected: `All N required tests passed :)`. Write N in this task's feature commit body (Step 9); later tasks add to it.
Run it in the background with a 10-minute timeout; in a fresh worktree the first build is a cold one (5-15 minutes).

- [x] **Step 2: Put Minecraft's libraries on the test classpath**

In `build.gradle`, inside the `neoForge { ... }` block, after the `mods { ... }` block, add:

```groovy
    addModdingDependenciesTo(sourceSets.test)
```

Run: `./gradlew dependencies --configuration testCompileClasspath`
Expected: `gson`, `slf4j-api`, `com.mojang:logging` and `datafixerupper` appear in the output.

Run: `./gradlew test`
Expected: BUILD SUCCESSFUL; the existing tests stay green.

Commit it alone:

```bash
git add build.gradle
```

```bash
git commit -m "build: put Minecraft's libraries on the test classpath"
```

This adds only the libraries; it does not start NeoForge's JUnit launch hooks for every test. Fallback, only if a later test turns out to need the game's `Bootstrap` and `net.minecraft.server.Bootstrap.bootStrap()` in a `@BeforeAll` is not enough: replace the line with the following, inside `neoForge { ... }` after `mods { ... }` (the Groovy spelling `mods."${mod_id}"` is unproven; run `./gradlew test` once and fix the syntax if Gradle rejects it):

```groovy
    unitTest {
        enable()
        testedMod = mods."${mod_id}"
    }
```

- [x] **Step 3: Write the failing tests**

`InventionNumberTest.java`:

```java
package io.github.willrieske.spellcraft.inventing.rules;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Unit tests for {@link InventionNumber}: the step rule and the ceilings. Inventing spec §3.3. */
class InventionNumberTest {
    @Nested
    class Value {
        /**
         * When a number is raised by steps, value should add a quarter of the start per step, or the smallest step
         * when that is larger.
         *
         * <p>Method under test: {@link InventionNumber#value(double, int)}
         */
        @ParameterizedTest(name = "[{index}] {0} from {1}, {2} steps -> {3}")
        @CsvSource({
            "DAMAGE, 8, 0, 8",
            "DAMAGE, 8, 1, 10",
            "DAMAGE, 8, 3, 14",
            "DAMAGE, 1, 1, 2",
            "DAMAGE, 1, 3, 4",
            "ATTACK_SPEED, 1.6, 1, 2.0",
            "ATTACK_SPEED, 0.2, 2, 0.4",
            "MINING_SPEED, 1, 4, 2",
            "HUNGER, 4, 2, 6",
            "SATURATION, 1, 1, 1.5",
            "SHOT_SPEED, 2.5, 2, 3.75"
        })
        void addsAQuarterOrTheSmallestStep(InventionNumber number, double start, int steps, double expected) {
            assertThat(number.value(start, steps)).isCloseTo(expected, org.assertj.core.data.Offset.offset(1e-9));
        }

        /**
         * When a step would pass the ceiling, value should land on the ceiling.
         *
         * <p>Method under test: {@link InventionNumber#value(double, int)}
         */
        @ParameterizedTest(name = "[{index}] {0} from {1}, {2} steps -> {3}")
        @CsvSource({
            "DAMAGE, 8, 2000, 2048",
            "ATTACK_SPEED, 4, 100000, 1024",
            "SHOT_SPEED, 2.5, 13, 10",
            "MINING_SPEED, 1, 1000, 100",
            "HUNGER, 4, 20, 20",
            "SATURATION, 1, 100, 20"
        })
        void stopsAtTheCeiling(InventionNumber number, double start, int steps, double expected) {
            assertThat(number.value(start, steps)).isEqualTo(expected);
        }

        /**
         * When a number starts past its ceiling, value should leave it as it is.
         *
         * <p>Method under test: {@link InventionNumber#value(double, int)}
         */
        @ParameterizedTest(name = "[{index}] {0} from {1}, {2} steps -> {3}")
        @CsvSource({"SHOT_SPEED, 12, 3, 12", "SHOT_SPEED, 10, 3, 10"})
        void leavesAStartPastTheCeilingAlone(InventionNumber number, double start, int steps, double expected) {
            assertThat(number.value(start, steps)).isEqualTo(expected);
        }
    }

    @Nested
    class AtCeiling {
        /**
         * When a number is below, at and past the steps that reach its ceiling, atCeiling should be false, true and
         * true.
         *
         * <p>Method under test: {@link InventionNumber#atCeiling(double, int)}
         */
        @ParameterizedTest(name = "[{index}] hunger from 4, {0} steps -> {1}")
        @CsvSource({"15, false", "16, true", "17, true"})
        void isTrueFromTheStepThatReachesIt(int steps, boolean expected) {
            assertThat(InventionNumber.HUNGER.atCeiling(4, steps)).isEqualTo(expected);
        }
    }

    @Nested
    class ByIndex {
        /**
         * When a wire index is looked up, byIndex should find the number at that position and nothing outside the
         * range.
         *
         * <p>Method under test: {@link InventionNumber#byIndex(int)}
         */
        @Test
        void findsANumberByItsPosition() {
            assertThat(InventionNumber.byIndex(0)).contains(InventionNumber.DAMAGE);
            assertThat(InventionNumber.byIndex(-1)).isEmpty();
            assertThat(InventionNumber.byIndex(6)).isEmpty();
        }
    }

    @Nested
    class Id {
        /**
         * When a number is asked for its stored name, id should be its constant name in lower case.
         *
         * <p>Method under test: {@link InventionNumber#id()}
         */
        @Test
        void isTheConstantNameInLowerCase() {
            assertThat(InventionNumber.DAMAGE.id()).isEqualTo("damage");
            assertThat(InventionNumber.ATTACK_SPEED.id()).isEqualTo("attack_speed");
        }
    }
}
```

`InventionNumberPropertiesTest.java`:

```java
package io.github.willrieske.spellcraft.inventing.rules;

import static org.assertj.core.api.Assertions.assertThat;

import net.jqwik.api.ForAll;
import net.jqwik.api.Group;
import net.jqwik.api.Property;
import net.jqwik.api.constraints.DoubleRange;
import net.jqwik.api.constraints.IntRange;

/** Properties of {@link InventionNumber}'s step rule. Inventing spec §3.3. */
class InventionNumberPropertiesTest {
    // jqwik refuses static @Group classes ("@Group classes must not be static"), so ClassCanBeStatic cannot apply.
    @Group
    @SuppressWarnings("ClassCanBeStatic")
    class Value {
        /**
         * For any number, start and step count, one more step should never lower the value.
         *
         * <p>Method under test: {@link InventionNumber#value(double, int)}
         */
        @Property
        void neverFallsAsStepsRise(
                @ForAll InventionNumber number,
                @ForAll @DoubleRange(min = 0.0, max = 20.0) double start,
                @ForAll @IntRange(min = 0, max = 100_000) int steps) {
            assertThat(number.value(start, steps + 1)).isGreaterThanOrEqualTo(number.value(start, steps));
        }

        /**
         * For any number, start at most 10 (the smallest ceiling) and step count, the value should never pass the
         * ceiling.
         *
         * <p>Method under test: {@link InventionNumber#value(double, int)}
         */
        @Property
        void neverPassesTheCeiling(
                @ForAll InventionNumber number,
                @ForAll @DoubleRange(min = 0.0, max = 10.0) double start,
                @ForAll @IntRange(min = 0, max = Integer.MAX_VALUE) int steps) {
            assertThat(number.value(start, steps)).isLessThanOrEqualTo(number.ceiling());
        }
    }
}
```

`KindTest.java`:

```java
package io.github.willrieske.spellcraft.inventing.rules;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Unit tests for {@link Kind}. Inventing spec §1.2, §3.1, §3.3. */
class KindTest {
    @Nested
    class Numbers {
        /**
         * When each kind is asked for its numbers, it should give the rows of spec §3.3 in screen order.
         *
         * <p>Method under test: {@link Kind#numbers()}
         */
        @Test
        void areTheRowsOfTheSpec() {
            assertThat(Kind.MELEE.numbers()).containsExactly(InventionNumber.DAMAGE, InventionNumber.ATTACK_SPEED);
            assertThat(Kind.TOOL.numbers()).containsExactly(InventionNumber.DAMAGE, InventionNumber.MINING_SPEED);
            assertThat(Kind.FOOD.numbers()).containsExactly(InventionNumber.HUNGER, InventionNumber.SATURATION);
            assertThat(Kind.THROWN.numbers()).containsExactly(InventionNumber.DAMAGE, InventionNumber.SHOT_SPEED);
            assertThat(Kind.RANGED.numbers()).containsExactly(InventionNumber.DAMAGE, InventionNumber.SHOT_SPEED);
        }
    }

    @Nested
    class Available {
        /**
         * When step 1a asks which kinds the screen offers, it should be melee, tool and food only.
         *
         * <p>Method under test: {@link Kind#available()}
         */
        @Test
        void isMeleeToolAndFoodInThisStep() {
            assertThat(Kind.values()).filteredOn(Kind::available).containsExactly(Kind.MELEE, Kind.TOOL, Kind.FOOD);
        }
    }

    @Nested
    class ById {
        /**
         * When an id is looked up, byId should find the kind whose id it is and nothing for an unknown one.
         *
         * <p>Method under test: {@link Kind#byId(String)}
         */
        @Test
        void findsAKindByItsLowerCaseId() {
            assertThat(Kind.byId("tool")).contains(Kind.TOOL);
            assertThat(Kind.byId("TOOL")).isEmpty();
            assertThat(Kind.byId("sword")).isEmpty();
        }
    }

    @Nested
    class ByIndex {
        /**
         * When a wire index is looked up, byIndex should find the kind at that position and nothing outside the range.
         *
         * <p>Method under test: {@link Kind#byIndex(int)}
         */
        @Test
        void findsAKindByItsPosition() {
            assertThat(Kind.byIndex(0)).contains(Kind.MELEE);
            assertThat(Kind.byIndex(-1)).isEmpty();
            assertThat(Kind.byIndex(5)).isEmpty();
        }
    }
}
```

- [x] **Step 4: Run them to see them fail**

Run: `./gradlew test --tests "*inventing.rules*"`
Expected: FAIL (compilation: `Kind` and `InventionNumber` do not exist).

- [x] **Step 5: Write the two enums**

`InventionNumber.java`:

```java
package io.github.willrieske.spellcraft.inventing.rules;

import java.util.Locale;
import java.util.Optional;

/**
 * A value of an invention that can be raised by steps. Each step adds a quarter of the starting value, or the
 * smallest step when that is larger, and a number stops at its ceiling.
 *
 * <p>Inventing spec §3.3.
 */
public enum InventionNumber {
    DAMAGE(1.0, 2048.0),
    ATTACK_SPEED(0.1, 1024.0),
    SHOT_SPEED(0.25, 10.0),
    /** A multiplier on the power part's own mining speeds: it starts at 1. */
    MINING_SPEED(0.25, 100.0),
    HUNGER(1.0, 20.0),
    SATURATION(0.5, 20.0);

    /** The share of the starting value one step adds. */
    private static final double QUARTER = 0.25;

    private final double smallestStep;
    private final double ceiling;

    InventionNumber(double smallestStep, double ceiling) {
        this.smallestStep = smallestStep;
        this.ceiling = ceiling;
    }

    /** The name this number is stored under: its constant name in lower case. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The least one step adds. */
    public double smallestStep() {
        return smallestStep;
    }

    /** The value at which this number stops rising. */
    public double ceiling() {
        return ceiling;
    }

    /**
     * The value after {@code steps} steps from {@code start}: {@code start + steps * max(start / 4, smallestStep)},
     * stopped at the ceiling. A start already at or past the ceiling stays as it is.
     */
    public double value(double start, int steps) {
        if (start >= ceiling) {
            return start;
        }
        double raised = start + steps * Math.max(start * QUARTER, smallestStep);
        return Math.min(raised, ceiling);
    }

    /** Whether {@code steps} steps from {@code start} have reached the ceiling, so that one more adds nothing. */
    public boolean atCeiling(double start, int steps) {
        return value(start, steps) >= ceiling;
    }

    /** The number at wire position {@code index}, if any. */
    public static Optional<InventionNumber> byIndex(int index) {
        return index >= 0 && index < values().length ? Optional.of(values()[index]) : Optional.empty();
    }
}
```

`Kind.java`:

```java
package io.github.willrieske.spellcraft.inventing.rules;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * What an invention does. The order is the wire order of the kind buttons.
 *
 * <p>Inventing spec §3.1; §1.2 for which kinds a build step offers.
 */
public enum Kind {
    MELEE(true, InventionNumber.DAMAGE, InventionNumber.ATTACK_SPEED),
    TOOL(true, InventionNumber.DAMAGE, InventionNumber.MINING_SPEED),
    FOOD(true, InventionNumber.HUNGER, InventionNumber.SATURATION),
    /** Built in step 1c. */
    THROWN(false, InventionNumber.DAMAGE, InventionNumber.SHOT_SPEED),
    /** Built in step 1c. */
    RANGED(false, InventionNumber.DAMAGE, InventionNumber.SHOT_SPEED);

    // Two fields, not a List field: Error Prone's ImmutableEnumChecker rejects java.util.List in an enum.
    private final boolean available;
    private final InventionNumber first;
    private final InventionNumber second;

    Kind(boolean available, InventionNumber first, InventionNumber second) {
        this.available = available;
        this.first = first;
        this.second = second;
    }

    /** The name this kind is stored under: its constant name in lower case. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The numbers an invention of this kind has, in the order the screen lists them. */
    public List<InventionNumber> numbers() {
        return List.of(first, second);
    }

    /** Whether the table offers this kind yet. */
    public boolean available() {
        return available;
    }

    /** The kind stored under {@code id}, if any. */
    public static Optional<Kind> byId(String id) {
        return Arrays.stream(values()).filter(kind -> kind.id().equals(id)).findFirst();
    }

    /** The kind at wire position {@code index}, if any. */
    public static Optional<Kind> byIndex(int index) {
        return index >= 0 && index < values().length ? Optional.of(values()[index]) : Optional.empty();
    }
}
```

- [x] **Step 6: Run the tests to see them pass**

Run: `./gradlew test --tests "*inventing.rules*"`
Expected: PASS.

- [x] **Step 7: Guard the package's purity, and the GameTest list**

In `ArchitectureTest.java`, after `spellRulesCoreIsPure`, add:

```java
    @Test
    void inventingRulesCoreIsPure() {
        classes()
                .that()
                .resideInAPackage(ROOT + ".inventing.rules..")
                .should()
                .onlyDependOnClassesThat()
                .resideInAnyPackage("java..", ROOT + ".inventing.rules..")
                .because("the pure core must be unit-testable without Minecraft or NeoForge")
                .check(PRODUCTION);
    }
```

In `build.gradle`, add `'io.github.willrieske.spellcraft.inventing.rules.*'` to both `targetClasses` and `targetTests` of the `pitest` block.

In `CLAUDE.md`, change the pure-core rule's opening to: ``**Pure core** (`client.upsidedown`, `spell.rules`, `inventing.rules`): no `net.minecraft`/NeoForge imports (ArchUnit rule 2).``

Create `GameTestRegistrationTest.java` (a GameTest class left out of `SpellcraftGameTests`'s static block never runs and the run still passes; Inventing spec §10.3):

```java
package io.github.willrieske.spellcraft;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Checks that every GameTest class is registered. Inventing spec §10.3. */
class GameTestRegistrationTest {
    private static final Path GAMETESTS = Path.of("src/main/java/io/github/willrieske/spellcraft/gametest");

    /**
     * When the gametest package is listed, every class whose name ends in GameTests and that has a registerAll method
     * should be called from the static block of SpellcraftGameTests.
     *
     * <p>Method under test: {@code SpellcraftGameTests}' static initializer
     */
    @Test
    void everyGameTestClassIsRegistered() throws IOException {
        // Arrange
        String registry = Files.readString(GAMETESTS.resolve("SpellcraftGameTests.java"), StandardCharsets.UTF_8);
        List<String> classes = new ArrayList<>();
        try (Stream<Path> files = Files.list(GAMETESTS)) {
            for (Path file : files.toList()) {
                String fileName = file.getFileName().toString();
                if (fileName.endsWith("GameTests.java")
                        && !fileName.equals("SpellcraftGameTests.java")
                        && Files.readString(file, StandardCharsets.UTF_8).contains("static void registerAll()")) {
                    classes.add(fileName.replace(".java", ""));
                }
            }
        }

        // Act & Assert
        assertThat(classes).isNotEmpty().allSatisfy(name -> assertThat(registry)
                .as("%s.registerAll() in SpellcraftGameTests", name)
                .containsPattern("(?m)^\\s+" + name + "\\.registerAll\\(\\);"));
    }
}
```

If this test fails on an existing class (one registered some other way, such as `CastRuleGameTests`), read that class: a class with no `static void registerAll()` is already skipped by the filter; anything else is a real gap to report, not to paper over.

- [x] **Step 8: Run the whole unit suite**

Run: `./gradlew spotlessApply test`
Expected: BUILD SUCCESSFUL.

Steps 7-8 have no red phase for `GameTestRegistrationTest` or the ArchUnit rule. To see `GameTestRegistrationTest` go red once, comment out one `registerAll` line in `SpellcraftGameTests` locally, run `./gradlew test --tests "*GameTestRegistrationTest*"`, then restore the line.

- [x] **Step 9: Commit**

```bash
git add src/main/java/io/github/willrieske/spellcraft/inventing src/test/java/io/github/willrieske/spellcraft build.gradle CLAUDE.md
```

```bash
git commit -m "feat(inventing): add the pure core's kinds and step rule" -m "GameTest baseline: N required tests."
```

> **As built (`7b04f89`):** diverged — `build.gradle` also excludes `slf4j-api` from the ArchUnit test dependency (Minecraft's libraries pin 2.0.17 strictly, ArchUnit 1.5.1 asks for 2.0.19), and `.gitignore` gained `logs/`; reason: test resolution failed without the exclusion (task review accepted it).

---

### Task 2: Prices and payment

**Files:**

- Create: `inventing/rules/Prices.java`, `inventing/rules/Payment.java`
- Create: `src/test/java/.../inventing/rules/PricesTest.java`, `PricesPropertiesTest.java`, `PaymentTest.java`, `PaymentPropertiesTest.java`

**Interfaces:**

- Consumes: nothing.
- Produces:
  - `Prices.UNLIMITED = -1` (the durability value that means unlimited), `Prices.NETHERITE_FOR_UNLIMITED = 128`.
  - `static long Prices.emeralds(int steps)` (all steps of one number), `static long Prices.nextStep(int steps)` (the price of step `steps + 1`), `static long Prices.add(long a, long b)` (saturating), `static int Prices.quarter(int start)`, `static long Prices.netherite(int start, int durability)`.
  - `record Payment.Take(long loose, long blocks, long change)`, `static Optional<Payment.Take> Payment.plan(long owed, long loose, long blocks)`, `Payment.BLOCK = 9`.

- [x] **Step 1: Write the failing tests**

`PricesTest.java`:

```java
package io.github.willrieske.spellcraft.inventing.rules;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Unit tests for {@link Prices}. Inventing spec §7.1, §7.3. */
class PricesTest {
    @Nested
    class Emeralds {
        /**
         * When a number has been raised by steps, emeralds should be two to the steps, less one, and stop at the
         * largest 64-bit value instead of wrapping.
         *
         * <p>Method under test: {@link Prices#emeralds(int)}
         */
        @ParameterizedTest(name = "[{index}] {0} steps -> {1}")
        @CsvSource({
            "0, 0",
            "1, 1",
            "4, 15",
            "14, 16383",
            "62, 4611686018427387903",
            "63, 9223372036854775807",
            "64, 9223372036854775807",
            "100000, 9223372036854775807"
        })
        void isTwoToTheStepsLessOne(int steps, long expected) {
            assertThat(Prices.emeralds(steps)).isEqualTo(expected);
        }
    }

    @Nested
    class NextStep {
        /**
         * When a number stands at some steps, nextStep should be the price of the step after: 1, 2, 4, 8.
         *
         * <p>Method under test: {@link Prices#nextStep(int)}
         */
        @ParameterizedTest(name = "[{index}] after {0} steps -> {1}")
        @CsvSource({"0, 1", "1, 2", "2, 4", "3, 8", "62, 4611686018427387904", "63, 9223372036854775807"})
        void doublesEachStep(int steps, long expected) {
            assertThat(Prices.nextStep(steps)).isEqualTo(expected);
        }
    }

    @Nested
    class Add {
        /**
         * When two prices would pass the largest 64-bit value, add should stop there.
         *
         * <p>Method under test: {@link Prices#add(long, long)}
         */
        @Test
        void stopsAtTheLargestValue() {
            assertThat(Prices.add(Long.MAX_VALUE, 5)).isEqualTo(Long.MAX_VALUE);
            assertThat(Prices.add(3, 4)).isEqualTo(7);
        }
    }

    @Nested
    class Quarter {
        /**
         * When a starting durability is quartered, quarter should round up and never be less than 1.
         *
         * <p>Method under test: {@link Prices#quarter(int)}
         */
        @ParameterizedTest(name = "[{index}] start {0} -> {1}")
        @CsvSource({"2031, 508", "16, 4", "5, 2", "1, 1", "2147483647, 536870912"})
        void roundsUpAndIsAtLeastOne(int start, int expected) {
            assertThat(Prices.quarter(start)).isEqualTo(expected);
        }
    }

    @Nested
    class Netherite {
        /**
         * When a durability is at, just above and far above the start, or unlimited, netherite should be nothing,
         * one ingot per quarter above the start rounded up, and 128.
         *
         * <p>Method under test: {@link Prices#netherite(int, int)}
         */
        @ParameterizedTest(name = "[{index}] start {0}, durability {1} -> {2}")
        @CsvSource({
            "2031, 1, 0",
            "2031, 2031, 0",
            "2031, 2032, 1",
            "2031, 2539, 1",
            "2031, 2540, 2",
            "16, 524, 127",
            "16, -1, 128",
            "2147483647, -1, 128"
        })
        void isOneIngotPerQuarterAboveTheStart(int start, int durability, long expected) {
            assertThat(Prices.netherite(start, durability)).isEqualTo(expected);
        }
    }
}
```

`PricesPropertiesTest.java`:

```java
package io.github.willrieske.spellcraft.inventing.rules;

import static org.assertj.core.api.Assertions.assertThat;

import net.jqwik.api.ForAll;
import net.jqwik.api.Group;
import net.jqwik.api.Property;
import net.jqwik.api.constraints.IntRange;

/** Properties of {@link Prices}: a price never falls as its input rises and is never negative. Spec §7.1. */
class PricesPropertiesTest {
    // jqwik refuses static @Group classes ("@Group classes must not be static"), so ClassCanBeStatic cannot apply.
    @Group
    @SuppressWarnings("ClassCanBeStatic")
    class Emeralds {
        /**
         * For any step count, one more step should never cost less in all, and the price should never be negative.
         *
         * <p>Method under test: {@link Prices#emeralds(int)}
         */
        @Property
        void neverFallsAndIsNeverNegative(@ForAll @IntRange(min = 0, max = 1_000_000) int steps) {
            assertThat(Prices.emeralds(steps)).isNotNegative().isLessThanOrEqualTo(Prices.emeralds(steps + 1));
        }
    }

    // jqwik refuses static @Group classes ("@Group classes must not be static"), so ClassCanBeStatic cannot apply.
    @Group
    @SuppressWarnings("ClassCanBeStatic")
    class Netherite {
        /**
         * For any start and durability, one more use should never cost less, and the price should never be negative.
         *
         * <p>Method under test: {@link Prices#netherite(int, int)}
         */
        @Property
        void neverFallsAndIsNeverNegative(
                @ForAll @IntRange(min = 1, max = Integer.MAX_VALUE) int start,
                @ForAll @IntRange(min = 1, max = Integer.MAX_VALUE - 1) int durability) {
            assertThat(Prices.netherite(start, durability))
                    .isNotNegative()
                    .isLessThanOrEqualTo(Prices.netherite(start, durability + 1));
        }
    }
}
```

`PaymentTest.java`:

```java
package io.github.willrieske.spellcraft.inventing.rules;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Unit tests for {@link Payment}. Inventing spec §7.4. */
class PaymentTest {
    @Nested
    class Plan {
        /**
         * When loose items cover what is owed, plan should take only loose items.
         *
         * <p>Method under test: {@link Payment#plan(long, long, long)}
         */
        @Test
        void takesLooseItemsOnlyWhenTheyCover() {
            assertThat(Payment.plan(5, 7, 3)).contains(new Payment.Take(5, 0, 0));
        }

        /**
         * When there are no loose items and 5 is owed, plan should take one block and give 4 back.
         *
         * <p>Method under test: {@link Payment#plan(long, long, long)}
         */
        @Test
        void takesOneBlockAndGivesChange() {
            assertThat(Payment.plan(5, 0, 2)).contains(new Payment.Take(0, 1, 4));
        }

        /**
         * When loose items cover part, plan should take them all and blocks for the rest.
         *
         * <p>Method under test: {@link Payment#plan(long, long, long)}
         */
        @Test
        void takesLooseFirstThenBlocks() {
            assertThat(Payment.plan(20, 3, 5)).contains(new Payment.Take(3, 2, 1));
        }

        /**
         * When the amount owed is exactly what the player has, plan should take everything with no change.
         *
         * <p>Method under test: {@link Payment#plan(long, long, long)}
         */
        @Test
        void takesEverythingWhenExact() {
            assertThat(Payment.plan(21, 3, 2)).contains(new Payment.Take(3, 2, 0));
        }

        /**
         * When the player is short by one, plan should find no way to pay.
         *
         * <p>Method under test: {@link Payment#plan(long, long, long)}
         */
        @Test
        void isEmptyWhenShortByOne() {
            assertThat(Payment.plan(22, 3, 2)).isEmpty();
        }

        /**
         * When nothing is owed, plan should take nothing.
         *
         * <p>Method under test: {@link Payment#plan(long, long, long)}
         */
        @Test
        void takesNothingWhenNothingIsOwed() {
            assertThat(Payment.plan(0, 3, 2)).contains(new Payment.Take(0, 0, 0));
        }

        /**
         * When the amount owed is the largest 64-bit value, or within a block of it, with no loose items to take
         * first, plan should find no way to pay and not overflow.
         *
         * <p>Method under test: {@link Payment#plan(long, long, long)}
         */
        @Test
        void isEmptyForAPriceTooLargeToPay() {
            // Arrange
            long inTheWindowOfOverflow = Long.MAX_VALUE - 4;

            // Act & Assert
            assertThat(Payment.plan(Long.MAX_VALUE, 0, 2304)).isEmpty();
            assertThat(Payment.plan(inTheWindowOfOverflow, 0, 2304)).isEmpty();
            assertThat(Payment.plan(Long.MAX_VALUE, 2304, 2304)).isEmpty();
        }
    }
}
```

`PaymentPropertiesTest.java`:

```java
package io.github.willrieske.spellcraft.inventing.rules;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import net.jqwik.api.ForAll;
import net.jqwik.api.Group;
import net.jqwik.api.Property;
import net.jqwik.api.constraints.LongRange;

/** Properties of {@link Payment}. Inventing spec §7.4. */
class PaymentPropertiesTest {
    // jqwik refuses static @Group classes ("@Group classes must not be static"), so ClassCanBeStatic cannot apply.
    @Group
    @SuppressWarnings("ClassCanBeStatic")
    class Plan {
        /**
         * For any amount owed and any holdings, a plan should exist exactly when the holdings are worth enough; then
         * the value taken less the change should equal what was owed, nothing more than is held should be taken, the
         * change should be less than one block, and no block should be taken when the loose items cover it.
         *
         * <p>Method under test: {@link Payment#plan(long, long, long)}
         */
        @Property
        void paysExactlyWhatIsOwed(
                @ForAll @LongRange(min = 0, max = 30_000) long owed,
                @ForAll @LongRange(min = 0, max = 2304) long loose,
                @ForAll @LongRange(min = 0, max = 2304) long blocks) {
            // Act
            Optional<Payment.Take> plan = Payment.plan(owed, loose, blocks);

            // Assert
            assertThat(plan.isPresent()).isEqualTo(loose + blocks * Payment.BLOCK >= owed);
            plan.ifPresent(take -> {
                assertThat(take.loose() + take.blocks() * Payment.BLOCK - take.change())
                        .isEqualTo(owed);
                assertThat(take.loose()).isBetween(0L, loose);
                assertThat(take.blocks()).isBetween(0L, blocks);
                assertThat(take.change()).isBetween(0L, Payment.BLOCK - 1);
                if (loose >= owed) {
                    assertThat(take.blocks()).isZero();
                }
            });
        }
    }
}
```

- [x] **Step 2: Run them to see them fail**

Run: `./gradlew test --tests "*PricesTest" --tests "*PaymentTest"`
Expected: FAIL (compilation).

- [x] **Step 3: Write the two classes**

`Prices.java`:

```java
package io.github.willrieske.spellcraft.inventing.rules;

/**
 * What an invention costs in emeralds and netherite. Every price is a 64-bit whole number that stops at the largest
 * value instead of wrapping: a price can be too large to pay, never small or negative by mistake.
 *
 * <p>Inventing spec §7.1, §7.3. The XP price of enchantments comes with step 1b.
 */
public final class Prices {
    /** The durability value that means "unlimited". */
    public static final int UNLIMITED = -1;

    /** Ingots for unlimited durability. */
    public static final long NETHERITE_FOR_UNLIMITED = 128;

    /** From this many steps on, two to the steps no longer fits in 64 bits. */
    private static final int STEPS_THAT_OVERFLOW = 63;

    private Prices() {}

    /** Emeralds for all of a number's {@code steps} steps: two to the steps, less one. */
    public static long emeralds(int steps) {
        return steps >= STEPS_THAT_OVERFLOW ? Long.MAX_VALUE : (1L << steps) - 1;
    }

    /** Emeralds for the one step after {@code steps}: 1, 2, 4, 8. */
    public static long nextStep(int steps) {
        return steps >= STEPS_THAT_OVERFLOW ? Long.MAX_VALUE : 1L << steps;
    }

    /** The sum of two prices, stopped at the largest value. */
    public static long add(long a, long b) {
        long sum = a + b;
        return sum < 0 ? Long.MAX_VALUE : sum;
    }

    /** A quarter of a starting durability, rounded up, and at least 1: what one netherite ingot adds. */
    public static int quarter(int start) {
        return Math.max(1, (int) ((start + 3L) / 4));
    }

    /**
     * Ingots for {@code durability} on an invention whose durability starts at {@code start}: nothing at or below the
     * start, one per quarter above it rounded up, and {@link #NETHERITE_FOR_UNLIMITED} for {@link #UNLIMITED}.
     */
    public static long netherite(int start, int durability) {
        if (durability == UNLIMITED) {
            return NETHERITE_FOR_UNLIMITED;
        }
        if (durability <= start) {
            return 0;
        }
        long above = (long) durability - start;
        int quarter = quarter(start);
        return (above + quarter - 1) / quarter;
    }
}
```

`Payment.java`:

```java
package io.github.willrieske.spellcraft.inventing.rules;

import java.util.Optional;

/**
 * How a price is paid from loose items and blocks of nine. Loose items go first; blocks are taken only for what the
 * loose items do not cover, and the difference comes back as loose items.
 *
 * <p>Inventing spec §7.4.
 */
public final class Payment {
    /** How many loose items one block is worth. */
    public static final long BLOCK = 9;

    private Payment() {}

    /**
     * What to take and what to give back.
     *
     * @param loose loose items to take
     * @param blocks blocks to take
     * @param change loose items to give back
     */
    public record Take(long loose, long blocks, long change) {}

    /**
     * The way to pay {@code owed} from {@code loose} loose items and {@code blocks} blocks, or nothing when they are
     * not worth enough.
     */
    public static Optional<Take> plan(long owed, long loose, long blocks) {
        long looseTaken = Math.min(loose, owed);
        long rest = owed - looseTaken;
        if (rest > Long.MAX_VALUE - BLOCK) {
            return Optional.empty();
        }
        long blocksTaken = (rest + BLOCK - 1) / BLOCK;
        if (blocksTaken > blocks) {
            return Optional.empty();
        }
        return Optional.of(new Take(looseTaken, blocksTaken, blocksTaken * BLOCK - rest));
    }
}
```

- [x] **Step 4: Run the tests to see them pass**

Run: `./gradlew spotlessApply test --tests "*Prices*" --tests "*Payment*"`
Expected: PASS.

- [x] **Step 5: Commit**

```bash
git add src/main/java/io/github/willrieske/spellcraft/inventing/rules src/test/java/io/github/willrieske/spellcraft/inventing/rules
```

```bash
git commit -m "feat(inventing): add emerald and netherite prices and payment"
```

> **As built (`055401b`):** matches plan.

---

### Task 3: Names and durability

**Files:**

- Create: `inventing/rules/NameRule.java`, `inventing/rules/DurabilityRule.java`
- Create: `src/test/java/.../inventing/rules/NameRuleTest.java`, `DurabilityRuleTest.java`

**Interfaces:**

- Consumes: `Prices.UNLIMITED`, `Prices.NETHERITE_FOR_UNLIMITED`, `Prices.quarter(int)`.
- Produces:
  - `enum NameRule.Verdict { OK, EMPTY, NOT_ALLOWED }`, `NameRule.MAX_LENGTH = 32`, `static NameRule.Verdict NameRule.check(String typed)`, `static String NameRule.clean(String typed)` (trimmed, runs of spaces made one), `static String NameRule.key(String name)` (two names are the same when their keys are equal).
  - `record DurabilityRule.Parsed(boolean valid, int durability)`, `static DurabilityRule.Parsed DurabilityRule.parse(String text, int start)`, `static long DurabilityRule.bound(int start)`, `DurabilityRule.MAX_TEXT = 10`.

- [x] **Step 1: Write the failing tests**

`NameRuleTest.java`:

```java
package io.github.willrieske.spellcraft.inventing.rules;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceAccessMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Unit tests for {@link NameRule}. Inventing spec §8.2. */
class NameRuleTest {
    @Nested
    class Check {
        /**
         * When a name is empty or only spaces, check should say it is empty.
         *
         * <p>Method under test: {@link NameRule#check(String)}
         */
        @ParameterizedTest
        @ValueSource(strings = {"", "   "})
        void saysEmptyForNothingOrSpaces(String text) {
            assertThat(NameRule.check(text)).isEqualTo(NameRule.Verdict.EMPTY);
        }

        /**
         * When a name is 32 characters it should pass, and 33 should not.
         *
         * <p>Method under test: {@link NameRule#check(String)}
         */
        @ParameterizedTest(name = "[{index}] {0} characters -> {1}")
        @CsvSource({"32, OK", "33, NOT_ALLOWED"})
        void allowsThirtyTwoCharactersAndNoMore(int length, NameRule.Verdict expected) {
            assertThat(NameRule.check("a".repeat(length))).isEqualTo(expected);
        }

        /**
         * When a name is 32 characters followed by spaces, check should allow it: the length is counted after the
         * name is cleaned.
         *
         * <p>Method under test: {@link NameRule#check(String)}
         */
        @Test
        void countsTheLengthAfterCleaning() {
            assertThat(NameRule.check("a".repeat(32) + "  ")).isEqualTo(NameRule.Verdict.OK);
        }

        /**
         * When a name holds letters, marks, digits, punctuation, symbols, an emoji (a valid surrogate pair) and plain
         * spaces, check should allow it.
         *
         * <p>Method under test: {@link NameRule#check(String)}
         */
        @ParameterizedTest
        @ValueSource(strings = {"Sword Slinger 2!", "Caf\u00e9 \u2764", "Cafe\u0301", "\ud83d\ude00"})
        void allowsLettersDigitsPunctuationSymbolsAndSpaces(String text) {
            assertThat(NameRule.check(text)).isEqualTo(NameRule.Verdict.OK);
        }

        /**
         * When a name holds a control character, a text-reversing format character, the section sign, a private-use
         * character, an unassigned character, an unpaired surrogate, a line or paragraph separator or a space that is
         * not the plain one, check should refuse it.
         *
         * <p>Method under test: {@link NameRule#check(String)}
         */
        @ParameterizedTest
        @ValueSource(
                strings = {
                    "a\u0007b",
                    "a\u202eb",
                    "a\u00a7b",
                    "a\ue000b",
                    "a\u0378b",
                    "a\uD800b",
                    "a\u2028b",
                    "a\u2029b",
                    "a\u00a0b"
                })
        void refusesWhatTheSpecLists(String text) {
            assertThat(NameRule.check(text)).isEqualTo(NameRule.Verdict.NOT_ALLOWED);
        }
    }

    @Nested
    class Clean {
        /**
         * When a name has spaces at its ends and runs of spaces inside, clean should trim it and make each run one.
         *
         * <p>Method under test: {@link NameRule#clean(String)}
         */
        @Test
        void trimsAndMakesRunsOfSpacesOne() {
            assertThat(NameRule.clean("  A   B  ")).isEqualTo("A B");
        }
    }

    @Nested
    class Key {
        /**
         * When two names differ only in case, their keys should be equal.
         *
         * <p>Method under test: {@link NameRule#key(String)}
         */
        @Test
        void ignoresCase() {
            assertThat(NameRule.key("Sunblade")).isEqualTo(NameRule.key("sUNBLADE"));
        }

        /**
         * When a pair lower-cases differently under a Turkish locale than under the root one, their keys should
         * still be equal, whatever the machine's locale.
         *
         * <p>Method under test: {@link NameRule#key(String)}
         */
        // Changes the JVM-wide default locale, and the suite runs tests concurrently: take the locale lock.
        @Test
        @ResourceLock(value = Resources.LOCALE, mode = ResourceAccessMode.READ_WRITE)
        void usesTheRootLocale() {
            // Arrange
            Locale saved = Locale.getDefault();
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            try {
                // Act
                String upper = NameRule.key("TITAN");
                String lower = NameRule.key("titan");

                // Assert
                assertThat(upper).isEqualTo(lower);
            } finally {
                Locale.setDefault(saved);
            }
        }

        /**
         * When a name is typed with one character for an accented letter and with a letter plus an accent, when it
         * is typed with a sharp s and with a double s, and when it has one space and two, each pair should have one
         * key.
         *
         * <p>Method under test: {@link NameRule#key(String)}
         */
        @ParameterizedTest(name = "[{index}] \"{0}\" and \"{1}\"")
        @CsvSource({"Caf\u00e9, Cafe\u0301", "STRASSE, stra\u00dfe", "A B, 'A  B'"})
        void treatsLookAlikesAsOneName(String first, String second) {
            assertThat(NameRule.key(first)).isEqualTo(NameRule.key(second));
        }

        /**
         * When two names are different words, their keys should differ.
         *
         * <p>Method under test: {@link NameRule#key(String)}
         */
        @Test
        void keepsDifferentNamesApart() {
            assertThat(NameRule.key("Sunblade")).isNotEqualTo(NameRule.key("Sunblade 2"));
        }
    }
}
```

`DurabilityRuleTest.java`:

```java
package io.github.willrieske.spellcraft.inventing.rules;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Unit tests for {@link DurabilityRule}. Inventing spec §3.4. */
class DurabilityRuleTest {
    @Nested
    class Bound {
        /**
         * When a starting durability is small, large or near the largest whole number, bound should be the start plus
         * 127 quarters, and never pass the most durability Minecraft can store.
         *
         * <p>Method under test: {@link DurabilityRule#bound(int)}
         */
        @ParameterizedTest(name = "[{index}] start {0} -> {1}")
        @CsvSource({"16, 524", "2031, 66547", "1, 128", "2147483000, 2147483647", "2147483647, 2147483647"})
        void isTheStartPlusOneHundredTwentySevenQuarters(int start, long expected) {
            assertThat(DurabilityRule.bound(start)).isEqualTo(expected);
        }
    }

    @Nested
    class Parse {
        /**
         * When the field was never typed in, parse should follow the starting durability.
         *
         * <p>Method under test: {@link DurabilityRule#parse(String, int)}
         */
        @ParameterizedTest
        @ValueSource(strings = {"", "  "})
        void followsTheStartWhenEmpty(String text) {
            assertThat(DurabilityRule.parse(text, 2031)).isEqualTo(new DurabilityRule.Parsed(true, 2031));
        }

        /**
         * When the field holds digits within range, parse should give that number.
         *
         * <p>Method under test: {@link DurabilityRule#parse(String, int)}
         */
        @ParameterizedTest(name = "[{index}] \"{0}\" -> {1}")
        @CsvSource({"1, 1", "465, 465", "' 465 ', 465", "524, 524"})
        void readsDigits(String text, int expected) {
            assertThat(DurabilityRule.parse(text, 16)).isEqualTo(new DurabilityRule.Parsed(true, expected));
        }

        /**
         * When the field holds the largest whole number and the start allows it, parse should accept it, and refuse
         * one more.
         *
         * <p>Method under test: {@link DurabilityRule#parse(String, int)}
         */
        @ParameterizedTest(name = "[{index}] \"{0}\" -> valid {1}")
        @CsvSource({"2147483647, true", "2147483648, false"})
        void stopsAtTheLargestWholeNumber(String text, boolean valid) {
            assertThat(DurabilityRule.parse(text, 2147483000).valid()).isEqualTo(valid);
        }

        /**
         * When the field holds oo or the infinity sign, parse should give unlimited.
         *
         * <p>Method under test: {@link DurabilityRule#parse(String, int)}
         */
        @ParameterizedTest
        @ValueSource(strings = {"oo", "OO", "\u221e"})
        void readsUnlimited(String text) {
            assertThat(DurabilityRule.parse(text, 16)).isEqualTo(new DurabilityRule.Parsed(true, Prices.UNLIMITED));
        }

        /**
         * When the field holds zero, a negative, letters, one more than the largest valid value or more digits than a
         * whole number has, parse should say it is not valid.
         *
         * <p>Method under test: {@link DurabilityRule#parse(String, int)}
         */
        @ParameterizedTest
        @ValueSource(strings = {"0", "-5", "abc", "12a", "525", "99999999999", "1.5"})
        void refusesEverythingElse(String text) {
            assertThat(DurabilityRule.parse(text, 16).valid()).isFalse();
        }
    }
}
```

- [x] **Step 2: Run them to see them fail**

Run: `./gradlew test --tests "*NameRuleTest" --tests "*DurabilityRuleTest"`
Expected: FAIL (compilation).

- [x] **Step 3: Write the two classes**

`NameRule.java`:

```java
package io.github.willrieske.spellcraft.inventing.rules;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Which names an invention may have, and when two names are the same.
 *
 * <p>Length is counted in UTF-16 units, as the edit box and the packet count it.
 *
 * <p>Inventing spec §8.2.
 */
public final class NameRule {
    /** The most characters a name may have. */
    public static final int MAX_LENGTH = 32;

    /** The section sign: Minecraft's formatting-code marker. */
    private static final int SECTION_SIGN = 0x00A7;

    private NameRule() {}

    /** What {@link #check} found. */
    public enum Verdict {
        OK,
        /** Nothing was typed. */
        EMPTY,
        /** Too long, or it holds a character that is not allowed. */
        NOT_ALLOWED
    }

    /** The name as it is stored: trimmed, with each run of spaces made one space. */
    public static String clean(String typed) {
        return typed.strip().replaceAll(" {2,}", " ");
    }

    /**
     * Whether {@code typed}, once cleaned, may be a name: 1 to {@link #MAX_LENGTH} characters of letters, marks,
     * digits, punctuation, symbols and plain spaces.
     */
    public static Verdict check(String typed) {
        String name = clean(typed);
        if (name.isEmpty()) {
            return Verdict.EMPTY;
        }
        if (name.length() > MAX_LENGTH || !name.codePoints().allMatch(NameRule::allowed)) {
            return Verdict.NOT_ALLOWED;
        }
        return Verdict.OK;
    }

    /**
     * The text two names are compared by: put in one standard Unicode form (NFKC) and case-folded with the root
     * locale, so look-alikes are one name.
     */
    public static String key(String name) {
        String normal = Normalizer.normalize(clean(name), Normalizer.Form.NFKC);
        String folded = normal.toUpperCase(Locale.ROOT).toLowerCase(Locale.ROOT);
        return Normalizer.normalize(folded, Normalizer.Form.NFKC);
    }

    private static boolean allowed(int codePoint) {
        if (codePoint == SECTION_SIGN) {
            return false;
        }
        return switch (Character.getType(codePoint)) {
            case Character.CONTROL,
                    Character.FORMAT,
                    Character.PRIVATE_USE,
                    Character.UNASSIGNED,
                    Character.SURROGATE,
                    Character.LINE_SEPARATOR,
                    Character.PARAGRAPH_SEPARATOR -> false;
            case Character.SPACE_SEPARATOR -> codePoint == ' ';
            default -> true;
        };
    }
}
```

`DurabilityRule.java`:

```java
package io.github.willrieske.spellcraft.inventing.rules;

/**
 * The durability field: what may be typed and what it means.
 *
 * <p>Inventing spec §3.4.
 */
public final class DurabilityRule {
    /** The most characters the field may hold. */
    public static final int MAX_TEXT = 10;

    /** How many quarters above the start may be typed; one more would cost as much as unlimited. */
    private static final long QUARTERS = Prices.NETHERITE_FOR_UNLIMITED - 1;

    private DurabilityRule() {}

    /**
     * What the field's text means.
     *
     * @param valid whether the text is a durability
     * @param durability the durability, or {@link Prices#UNLIMITED}; meaningless when not valid
     */
    public record Parsed(boolean valid, int durability) {}

    /** The largest durability that may be typed for a starting durability, never past what Minecraft can store. */
    public static long bound(int start) {
        return Math.min(Integer.MAX_VALUE, start + QUARTERS * Prices.quarter(start));
    }

    /**
     * Reads the field. Empty text means the field was never typed in, and follows {@code start}. {@code oo} or the
     * infinity sign is unlimited. Digits are a durability from 1 to {@link #bound}.
     */
    public static Parsed parse(String text, int start) {
        String typed = text.strip();
        if (typed.isEmpty()) {
            return new Parsed(true, start);
        }
        if (typed.equalsIgnoreCase("oo") || typed.equals("\u221e")) {
            return new Parsed(true, Prices.UNLIMITED);
        }
        if (typed.length() > MAX_TEXT || !typed.chars().allMatch(c -> c >= '0' && c <= '9')) {
            return new Parsed(false, 0);
        }
        long value = Long.parseLong(typed);
        return value >= 1 && value <= bound(start) ? new Parsed(true, (int) value) : new Parsed(false, 0);
    }
}
```

Note for the implementer: the snippets above write `\u221e` and other escapes inside string literals on purpose. Type them as the six characters backslash-u-2-2-1-e, not as the character itself, so the source stays ASCII. If your editor tool turns the escape into the real character, write the file from a shell instead.

- [x] **Step 4: Run the tests to see them pass**

Run: `./gradlew spotlessApply test --tests "*NameRule*" --tests "*DurabilityRule*"`
Expected: PASS.

- [x] **Step 5: Commit**

```bash
git add src/main/java/io/github/willrieske/spellcraft/inventing/rules src/test/java/io/github/willrieske/spellcraft/inventing/rules
```

```bash
git commit -m "feat(inventing): add the name rule and the durability field's rule"
```

> **As built (`ea17946`):** matches plan.

---

### Task 4: The result check, button ids and the book's room rules

**Files:**

- Create: `inventing/rules/Reason.java`, `ResultCheck.java`, `ButtonIds.java`, `PageCover.java`, `BookRules.java`
- Create: `src/test/java/.../inventing/rules/ReasonTest.java`, `ResultCheckTest.java`, `ButtonIdsTest.java`, `ButtonIdsPropertiesTest.java`, `BookRulesTest.java`

**Interfaces:**

- Consumes: `Kind`, `NameRule.Verdict`, `NameRule.key`.
- Produces:
  - `enum Reason` in this order, each with `String key()` (its lang key) and `boolean ok()`: `NONE` (ok), `MAKE_AGAIN` (ok), `NO_SHAPE`, `NO_POWER`, `PART_IS_INVENTION`, `POWER_NOT_TOOL`, `POWER_NOT_FOOD`, `BAD_DURABILITY`, `NO_NAME`, `BAD_NAME`, `NAME_TAKEN`, `BOOK_FULL`, `PLAYER_FULL`, `CANNOT_PAY`, `NOT_SAVED`, `NOT_READ`, `NEWER_BOOK`; `static Optional<Reason> Reason.byIndex(int)`.
  - `record PageCover(UUID id, String name, String inventorName, UUID inventorId)`.
  - `enum BookRules.Room { OK, NAME_TAKEN, BOOK_FULL, PLAYER_FULL }`, `static BookRules.Room BookRules.room(List<PageCover> covers, String name, UUID inventor, int maxInventions, int maxPerPlayer, boolean freeInventor)`, `static Optional<PageCover> BookRules.byName(List<PageCover> covers, String name)`.
  - `record ResultCheck.Inputs(boolean hasShape, boolean hasPower, boolean partIsInvention, Kind kind, boolean powerIsTool, boolean powerIsFood, boolean durabilityValid, NameRule.Verdict name, boolean makingAgain, BookRules.Room room, boolean canPay)`, `static Reason ResultCheck.first(ResultCheck.Inputs inputs)`.
  - `enum ButtonIds.Action { SET_KIND, STEP_UP, STEP_DOWN, INVENT, INVENT_SHIFT }`, `record ButtonIds.Click(ButtonIds.Action action, int argument)`, `static int ButtonIds.encode(ButtonIds.Action action, int argument)`, `static Optional<ButtonIds.Click> ButtonIds.decode(int id)`.

- [x] **Step 1: Write the failing tests**

`BookRulesTest.java`:

```java
package io.github.willrieske.spellcraft.inventing.rules;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Unit tests for {@link BookRules}. Inventing spec §8.2. */
class BookRulesTest {
    private static final UUID LIAM = new UUID(0, 1);
    private static final UUID WILL = new UUID(0, 2);

    private static PageCover page(int number, String name, UUID inventor) {
        return new PageCover(new UUID(1, number), name, "someone", inventor);
    }

    private static final List<PageCover> BOOK =
            List.of(page(1, "Sunblade", LIAM), page(2, "Mooncleaver", LIAM), page(3, "Pie", WILL));

    @Nested
    class RoomFor {
        /**
         * When no page has the name and both limits have room, room should be OK.
         *
         * <p>Method under test: {@link BookRules#room}
         */
        @Test
        void isOkWhenTheNameIsFreeAndThereIsRoom() {
            assertThat(BookRules.room(BOOK, "Starhammer", LIAM, 1000, 50, false)).isEqualTo(BookRules.Room.OK);
        }

        /**
         * When a page has the same name by the name rule's key, room should say the name is taken, before it looks
         * at the limits.
         *
         * <p>Method under test: {@link BookRules#room}
         */
        @Test
        void saysTakenForTheSameNameInAnotherCase() {
            assertThat(BookRules.room(BOOK, "sunBLADE", WILL, 3, 1, false)).isEqualTo(BookRules.Room.NAME_TAKEN);
        }

        /**
         * When the book holds as many pages as it may, room should say the book is full, before the player's limit.
         *
         * <p>Method under test: {@link BookRules#room}
         */
        @Test
        void saysTheBookIsFull() {
            assertThat(BookRules.room(BOOK, "Starhammer", LIAM, 3, 2, false)).isEqualTo(BookRules.Room.BOOK_FULL);
        }

        /**
         * When a paying player has as many pages as one player may, room should say so; a free inventor is exempt
         * from that limit only.
         *
         * <p>Method under test: {@link BookRules#room}
         */
        @ParameterizedTest(name = "[{index}] book limit {0}, free inventor {1} -> {2}")
        @CsvSource({"1000, false, PLAYER_FULL", "1000, true, OK", "3, true, BOOK_FULL"})
        void stopsAPayingPlayerAtTheirLimitAndNotAFreeInventor(
                int maxInventions, boolean freeInventor, BookRules.Room expected) {
            assertThat(BookRules.room(BOOK, "Starhammer", LIAM, maxInventions, 2, freeInventor))
                    .isEqualTo(expected);
        }

        /**
         * When the book is not full and another player has as many pages as one player may but this player has fewer,
         * room should be OK: only the player's own pages count toward their limit.
         *
         * <p>Method under test: {@link BookRules#room}
         */
        @Test
        void countsOnlyThePlayersOwnPages() {
            assertThat(BookRules.room(BOOK, "Starhammer", WILL, 1000, 2, false)).isEqualTo(BookRules.Room.OK);
        }
    }

    @Nested
    class ByName {
        /**
         * When a name is looked up, byName should find the page with the same key and nothing for an unused name.
         *
         * <p>Method under test: {@link BookRules#byName}
         */
        @Test
        void findsAPageByItsNameKey() {
            // Act
            Optional<PageCover> found = BookRules.byName(BOOK, "PIE");
            Optional<PageCover> missing = BookRules.byName(BOOK, "Cake");

            // Assert
            assertThat(found).map(PageCover::id).contains(new UUID(1, 3));
            assertThat(missing).isEmpty();
        }
    }
}
```

`ReasonTest.java`:

```java
package io.github.willrieske.spellcraft.inventing.rules;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Unit tests for {@link Reason}: the wire order and the lang keys. Inventing spec §8.1. */
class ReasonTest {
    @Nested
    class ByIndex {
        /**
         * When the index is 0, byIndex should give NONE.
         *
         * <p>Method under test: {@link Reason#byIndex(int)}
         */
        @Test
        void givesNoneForZero() {
            assertThat(Reason.byIndex(0)).contains(Reason.NONE);
        }

        /**
         * When the index is a reason's ordinal, byIndex should give that reason: the declaration order is the wire
         * order.
         *
         * <p>Method under test: {@link Reason#byIndex(int)}
         */
        @ParameterizedTest
        @EnumSource(Reason.class)
        void givesTheReasonAtItsOrdinal(Reason reason) {
            assertThat(Reason.byIndex(reason.ordinal())).contains(reason);
        }

        /**
         * When the index is negative or past the last reason, byIndex should give nothing.
         *
         * <p>Method under test: {@link Reason#byIndex(int)}
         */
        @Test
        void givesNothingOutsideTheRange() {
            // Arrange
            int past = Reason.values().length;

            // Act & Assert
            assertThat(Reason.byIndex(-1)).isEmpty();
            assertThat(Reason.byIndex(past)).isEmpty();
        }
    }

    @Nested
    class Key {
        /**
         * When two reasons are compared, their lang keys should differ.
         *
         * <p>Method under test: {@link Reason#key()}
         */
        @Test
        void isUniquePerReason() {
            assertThat(Arrays.stream(Reason.values()).map(Reason::key)).doesNotHaveDuplicates();
        }

        /**
         * When a reason gives its lang key, the key should start with the inventing message prefix.
         *
         * <p>Method under test: {@link Reason#key()}
         */
        @ParameterizedTest
        @EnumSource(Reason.class)
        void startsWithTheInventingMessagePrefix(Reason reason) {
            assertThat(reason.key()).startsWith("message.spellcraft.inventing.");
        }
    }
}
```

`ResultCheckTest.java`:

```java
package io.github.willrieske.spellcraft.inventing.rules;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

/** Unit tests for {@link ResultCheck}: each reason alone, and the order when two apply. Inventing spec §2.6. */
class ResultCheckTest {
    /** A draft that passes every check. */
    private static final ResultCheck.Inputs GOOD = broken(Set.of());

    /**
     * A draft that passes every check except the given ones. When both POWER_NOT_TOOL and POWER_NOT_FOOD are given
     * the kind is TOOL, and when both NO_NAME and BAD_NAME are given the name is empty, so the earlier check is the
     * one that fails; likewise NAME_TAKEN, then BOOK_FULL, then PLAYER_FULL.
     */
    private static ResultCheck.Inputs broken(Set<Reason> reasons) {
        Kind kind = Kind.MELEE;
        if (reasons.contains(Reason.POWER_NOT_TOOL)) {
            kind = Kind.TOOL;
        } else if (reasons.contains(Reason.POWER_NOT_FOOD)) {
            kind = Kind.FOOD;
        }
        NameRule.Verdict name = NameRule.Verdict.OK;
        if (reasons.contains(Reason.NO_NAME)) {
            name = NameRule.Verdict.EMPTY;
        } else if (reasons.contains(Reason.BAD_NAME)) {
            name = NameRule.Verdict.NOT_ALLOWED;
        }
        BookRules.Room room = BookRules.Room.OK;
        if (reasons.contains(Reason.NAME_TAKEN)) {
            room = BookRules.Room.NAME_TAKEN;
        } else if (reasons.contains(Reason.BOOK_FULL)) {
            room = BookRules.Room.BOOK_FULL;
        } else if (reasons.contains(Reason.PLAYER_FULL)) {
            room = BookRules.Room.PLAYER_FULL;
        }
        return new ResultCheck.Inputs(
                !reasons.contains(Reason.NO_SHAPE),
                !reasons.contains(Reason.NO_POWER),
                reasons.contains(Reason.PART_IS_INVENTION),
                kind,
                false,
                false,
                !reasons.contains(Reason.BAD_DURABILITY),
                name,
                false,
                room,
                !reasons.contains(Reason.CANNOT_PAY));
    }

    @Nested
    class First {
        /**
         * When every check passes, first should give no reason.
         *
         * <p>Method under test: {@link ResultCheck#first}
         */
        @Test
        void isNoneWhenEverythingPasses() {
            assertThat(ResultCheck.first(GOOD)).isEqualTo(Reason.NONE);
        }

        /**
         * When exactly one check fails, first should give that check's reason.
         *
         * <p>Method under test: {@link ResultCheck#first}
         */
        @ParameterizedTest
        @EnumSource(
                value = Reason.class,
                mode = EnumSource.Mode.EXCLUDE,
                names = {"NONE", "MAKE_AGAIN", "NOT_SAVED", "NOT_READ", "NEWER_BOOK"})
        void givesEachReasonAlone(Reason reason) {
            assertThat(ResultCheck.first(broken(Set.of(reason)))).isEqualTo(reason);
        }

        /**
         * When the kind is melee, or the power part has the data its kind needs, first should find no fault with the
         * fit: the fit is checked only for tool and food.
         *
         * <p>Method under test: {@link ResultCheck#first}
         */
        @ParameterizedTest(name = "[{index}] {0}, tool data {1}, food data {2}")
        @CsvSource({"MELEE, false, false", "TOOL, true, false", "FOOD, false, true"})
        void checksTheFitOnlyForToolAndFood(Kind kind, boolean powerIsTool, boolean powerIsFood) {
            assertThat(ResultCheck.first(new ResultCheck.Inputs(
                            true,
                            true,
                            false,
                            kind,
                            powerIsTool,
                            powerIsFood,
                            true,
                            NameRule.Verdict.OK,
                            false,
                            BookRules.Room.OK,
                            true)))
                    .isEqualTo(Reason.NONE);
        }

        /**
         * When every check from one onward fails, first should give that one: each check comes before all the later
         * ones, in the order of spec §2.6 (the order the reasons are declared in).
         *
         * <p>Method under test: {@link ResultCheck#first}
         */
        @ParameterizedTest
        @EnumSource(
                value = Reason.class,
                mode = EnumSource.Mode.EXCLUDE,
                names = {"NONE", "MAKE_AGAIN", "NOT_SAVED", "NOT_READ", "NEWER_BOOK"})
        void givesTheEarliestWhenSeveralFail(Reason earliest) {
            assertThat(ResultCheck.first(broken(EnumSet.range(earliest, Reason.CANNOT_PAY))))
                    .isEqualTo(earliest);
        }

        /**
         * When the player is making their own invention again, first should skip the room checks and say so.
         *
         * <p>Method under test: {@link ResultCheck#first}
         */
        @Test
        void letsAPlayerMakeTheirOwnInventionAgain() {
            assertThat(ResultCheck.first(new ResultCheck.Inputs(
                            true, true, false, Kind.MELEE, false, false, true, NameRule.Verdict.OK, true,
                            BookRules.Room.NAME_TAKEN, true)))
                    .isEqualTo(Reason.MAKE_AGAIN);
        }

        /**
         * When the player is making their own invention again and cannot pay, first should still say so.
         *
         * <p>Method under test: {@link ResultCheck#first}
         */
        @Test
        void asksWhetherThePlayerCanPayWhenMakingAgain() {
            assertThat(ResultCheck.first(new ResultCheck.Inputs(
                            true, true, false, Kind.MELEE, false, false, true, NameRule.Verdict.OK, true,
                            BookRules.Room.BOOK_FULL, false)))
                    .isEqualTo(Reason.CANNOT_PAY);
        }
    }

    @Nested
    class Ok {
        /**
         * When a reason is asked whether the result may be taken, only NONE and MAKE_AGAIN should say yes.
         *
         * <p>Method under test: {@link Reason#ok()}
         */
        @Test
        void isTrueOnlyForNoneAndMakeAgain() {
            assertThat(Reason.values()).filteredOn(Reason::ok).containsExactly(Reason.NONE, Reason.MAKE_AGAIN);
        }
    }
}
```

`ButtonIdsTest.java`:

```java
package io.github.willrieske.spellcraft.inventing.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Unit tests for {@link ButtonIds}. Inventing spec §10.1. */
class ButtonIdsTest {
    @Nested
    class Decode {
        /**
         * When an id names an action this build does not know, or is negative, decode should give nothing.
         *
         * <p>Method under test: {@link ButtonIds#decode(int)}
         */
        @ParameterizedTest
        @ValueSource(ints = {0, -1, 99 << 16, Integer.MIN_VALUE})
        void givesNothingForAnUnknownAction(int id) {
            assertThat(ButtonIds.decode(id)).isEmpty();
        }

        /**
         * When an id was made by encode, decode should give back the action and the argument.
         *
         * <p>Method under test: {@link ButtonIds#decode(int)}
         */
        @Test
        void readsWhatEncodeWrote() {
            assertThat(ButtonIds.decode(ButtonIds.encode(ButtonIds.Action.STEP_UP, 3)))
                    .contains(new ButtonIds.Click(ButtonIds.Action.STEP_UP, 3));
        }
    }

    @Nested
    class Encode {
        /**
         * When the argument is negative or does not fit in 16 bits, encode should throw.
         *
         * <p>Method under test: {@link ButtonIds#encode(ButtonIds.Action, int)}
         */
        @ParameterizedTest
        @ValueSource(ints = {-1, 65536})
        void refusesAnArgumentThatDoesNotFit(int argument) {
            assertThatThrownBy(() -> ButtonIds.encode(ButtonIds.Action.STEP_UP, argument))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }
}
```

`ButtonIdsPropertiesTest.java`:

```java
package io.github.willrieske.spellcraft.inventing.rules;

import static org.assertj.core.api.Assertions.assertThat;

import net.jqwik.api.ForAll;
import net.jqwik.api.Group;
import net.jqwik.api.Property;
import net.jqwik.api.constraints.IntRange;

/** Properties of {@link ButtonIds}. Inventing spec §10.1. */
class ButtonIdsPropertiesTest {
    // jqwik refuses static @Group classes ("@Group classes must not be static"), so ClassCanBeStatic cannot apply.
    @Group
    @SuppressWarnings("ClassCanBeStatic")
    class Decode {
        /**
         * For any action and any argument that fits in 16 bits, decode should undo encode.
         *
         * <p>Method under test: {@link ButtonIds#decode(int)}
         */
        @Property
        void undoesEncode(@ForAll ButtonIds.Action action, @ForAll @IntRange(min = 0, max = 0xFFFF) int argument) {
            assertThat(ButtonIds.decode(ButtonIds.encode(action, argument)))
                    .contains(new ButtonIds.Click(action, argument));
        }

        /**
         * For any whole number at all, decode should never throw.
         *
         * <p>Method under test: {@link ButtonIds#decode(int)}
         */
        @Property
        void neverThrows(@ForAll int id) {
            assertThat(ButtonIds.decode(id)).isNotNull();
        }
    }
}
```

- [x] **Step 2: Run them to see them fail**

Run: `./gradlew test --tests "*ReasonTest" --tests "*ResultCheckTest" --tests "*ButtonIds*" --tests "*BookRulesTest"`
Expected: FAIL (compilation).

- [x] **Step 3: Write the five classes**

`Reason.java`:

```java
package io.github.willrieske.spellcraft.inventing.rules;

import java.util.Optional;

/**
 * Why the result slot is empty, or that it is not. The order is the wire order; the checks of spec §2.6 are
 * {@link #NO_SHAPE} to {@link #CANNOT_PAY}, in that order.
 *
 * <p>Inventing spec §2.6, §2.7, §8.1.
 */
public enum Reason {
    /** Nothing is wrong: the result can be taken. */
    NONE("message.spellcraft.inventing.none", true),
    /** The player's own invention, set up the same way: taking it makes another copy. */
    MAKE_AGAIN("message.spellcraft.inventing.make_again", true),
    NO_SHAPE("message.spellcraft.inventing.no_shape", false),
    NO_POWER("message.spellcraft.inventing.no_power", false),
    PART_IS_INVENTION("message.spellcraft.inventing.part_is_invention", false),
    POWER_NOT_TOOL("message.spellcraft.inventing.power_not_tool", false),
    POWER_NOT_FOOD("message.spellcraft.inventing.power_not_food", false),
    /** Its lang line takes one argument: the largest durability that may be typed. */
    BAD_DURABILITY("message.spellcraft.inventing.bad_durability", false),
    NO_NAME("message.spellcraft.inventing.no_name", false),
    BAD_NAME("message.spellcraft.inventing.bad_name", false),
    NAME_TAKEN("message.spellcraft.inventing.name_taken", false),
    BOOK_FULL("message.spellcraft.inventing.book_full", false),
    PLAYER_FULL("message.spellcraft.inventing.player_full", false),
    CANNOT_PAY("message.spellcraft.inventing.cannot_pay", false),
    /** The book could not be written. */
    NOT_SAVED("message.spellcraft.inventing.not_saved", false),
    /** The book could not be opened just now. */
    NOT_READ("message.spellcraft.inventing.not_read", false),
    /** The book was made by a newer Spellcraft. */
    NEWER_BOOK("message.spellcraft.inventing.newer_book", false);

    private final String key;
    private final boolean ok;

    Reason(String key, boolean ok) {
        this.key = key;
        this.ok = ok;
    }

    /** The lang key of the line the screen shows. */
    public String key() {
        return key;
    }

    /** Whether the result can be taken. */
    public boolean ok() {
        return ok;
    }

    /** The reason at wire position {@code index}, if any. */
    public static Optional<Reason> byIndex(int index) {
        return index >= 0 && index < values().length ? Optional.of(values()[index]) : Optional.empty();
    }
}
```

`PageCover.java`:

```java
package io.github.willrieske.spellcraft.inventing.rules;

import java.util.UUID;

/**
 * The plain-text part of a page of the book of inventions. It can always be read, even when the rest of the page
 * names something this world lacks.
 *
 * <p>Inventing spec §8.1.
 *
 * @param id what the mod means by "this page"; it never changes and is never used again
 * @param name the invention's name, as typed
 * @param inventorName the inventor's name when it was invented
 * @param inventorId the inventor's UUID
 */
public record PageCover(UUID id, String name, String inventorName, UUID inventorId) {}
```

`BookRules.java`:

```java
package io.github.willrieske.spellcraft.inventing.rules;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Whether the book has room for one more page: checks 7, 8 and 9 of the result check. The store runs them again
 * under its lock as it saves.
 *
 * <p>Inventing spec §2.6, §8.1, §8.2.
 */
public final class BookRules {
    private BookRules() {}

    /** What {@link #room} found. */
    public enum Room {
        OK,
        NAME_TAKEN,
        BOOK_FULL,
        PLAYER_FULL
    }

    /** The page whose name is the same as {@code name} by {@link NameRule#key}, if any. */
    public static Optional<PageCover> byName(List<PageCover> covers, String name) {
        String key = NameRule.key(name);
        return covers.stream()
                .filter(cover -> NameRule.key(cover.name()).equals(key))
                .findFirst();
    }

    /**
     * Whether a page named {@code name} by {@code inventor} may be added: the name must be unused, the book must hold
     * fewer than {@code maxInventions} pages, and a player who is not a free inventor must have fewer than
     * {@code maxPerPlayer} pages of their own.
     */
    public static Room room(
            List<PageCover> covers,
            String name,
            UUID inventor,
            int maxInventions,
            int maxPerPlayer,
            boolean freeInventor) {
        if (byName(covers, name).isPresent()) {
            return Room.NAME_TAKEN;
        }
        if (covers.size() >= maxInventions) {
            return Room.BOOK_FULL;
        }
        long own = covers.stream()
                .filter(cover -> cover.inventorId().equals(inventor))
                .count();
        return !freeInventor && own >= maxPerPlayer ? Room.PLAYER_FULL : Room.OK;
    }
}
```

`ResultCheck.java`:

```java
package io.github.willrieske.spellcraft.inventing.rules;

/**
 * The ten checks that decide whether the result slot holds a preview, in order; the first that fails is the reason
 * the screen shows.
 *
 * <p>Inventing spec §2.6.
 */
public final class ResultCheck {
    private ResultCheck() {}

    /**
     * Everything the checks look at, as plain values.
     *
     * @param hasShape the shape slot holds an item
     * @param hasPower the power slot holds an item
     * @param partIsInvention either part is an invention
     * @param kind the draft's kind
     * @param powerIsTool the power part has Minecraft's tool data
     * @param powerIsFood the power part has Minecraft's food data
     * @param durabilityValid the durability field holds a durability
     * @param name what the name rule says of the typed name
     * @param makingAgain a page has this name, and it is this player's own page for this same invention
     * @param room what the book's room rules say of adding this page
     * @param canPay the player has enough of everything, or pays nothing
     */
    public record Inputs(
            boolean hasShape,
            boolean hasPower,
            boolean partIsInvention,
            Kind kind,
            boolean powerIsTool,
            boolean powerIsFood,
            boolean durabilityValid,
            NameRule.Verdict name,
            boolean makingAgain,
            BookRules.Room room,
            boolean canPay) {}

    /** The first check that fails, or {@link Reason#NONE} or {@link Reason#MAKE_AGAIN} when none does. */
    public static Reason first(Inputs inputs) {
        if (!inputs.hasShape()) {
            return Reason.NO_SHAPE;
        }
        if (!inputs.hasPower()) {
            return Reason.NO_POWER;
        }
        if (inputs.partIsInvention()) {
            return Reason.PART_IS_INVENTION;
        }
        if (inputs.kind() == Kind.TOOL && !inputs.powerIsTool()) {
            return Reason.POWER_NOT_TOOL;
        }
        if (inputs.kind() == Kind.FOOD && !inputs.powerIsFood()) {
            return Reason.POWER_NOT_FOOD;
        }
        if (!inputs.durabilityValid()) {
            return Reason.BAD_DURABILITY;
        }
        if (inputs.name() == NameRule.Verdict.EMPTY) {
            return Reason.NO_NAME;
        }
        if (inputs.name() == NameRule.Verdict.NOT_ALLOWED) {
            return Reason.BAD_NAME;
        }
        if (!inputs.makingAgain()) {
            switch (inputs.room()) {
                case NAME_TAKEN -> {
                    return Reason.NAME_TAKEN;
                }
                case BOOK_FULL -> {
                    return Reason.BOOK_FULL;
                }
                case PLAYER_FULL -> {
                    return Reason.PLAYER_FULL;
                }
                case OK -> {}
            }
        }
        if (!inputs.canPay()) {
            return Reason.CANNOT_PAY;
        }
        return inputs.makingAgain() ? Reason.MAKE_AGAIN : Reason.NONE;
    }
}
```

`ButtonIds.java`:

```java
package io.github.willrieske.spellcraft.inventing.rules;

import java.util.Optional;

/**
 * The whole number a menu button click carries: an action in its high half and an argument in its low half.
 *
 * <p>Inventing spec §10.1. Codes 4 to 7 are kept for step 1b's enchantment arrows.
 */
public final class ButtonIds {
    /** How far the action is shifted; the argument is the 16 bits below it. */
    private static final int SHIFT = 16;

    /** The largest argument. */
    private static final int ARGUMENT_MASK = 0xFFFF;

    private ButtonIds() {}

    /** What a click asks for. */
    public enum Action {
        /** The argument is the kind's wire position. */
        SET_KIND(1),
        /** The argument is the number's wire position. */
        STEP_UP(2),
        /** The argument is the number's wire position. */
        STEP_DOWN(3),
        /** A click on the result slot. */
        INVENT(8),
        /** A shift-click on the result slot. */
        INVENT_SHIFT(9);

        private final int code;

        Action(int code) {
            this.code = code;
        }
    }

    /**
     * A decoded click.
     *
     * @param action what it asks for
     * @param argument which kind or number, by wire position; 0 when the action has none
     */
    public record Click(Action action, int argument) {}

    /** The button id for {@code action} with {@code argument}, which must fit in 16 bits. */
    public static int encode(Action action, int argument) {
        if (argument < 0 || argument > ARGUMENT_MASK) {
            throw new IllegalArgumentException("argument out of range: " + argument);
        }
        return action.code << SHIFT | argument;
    }

    /** The click an id stands for, or nothing when this build does not know its action. */
    public static Optional<Click> decode(int id) {
        if (id < 0) {
            return Optional.empty();
        }
        int code = id >>> SHIFT;
        for (Action action : Action.values()) {
            if (action.code == code) {
                return Optional.of(new Click(action, id & ARGUMENT_MASK));
            }
        }
        return Optional.empty();
    }
}
```

- [x] **Step 4: Run the whole unit suite**

Run: `./gradlew spotlessApply test`
Expected: BUILD SUCCESSFUL (the ArchUnit purity rule of Task 1 passes with these five classes).

- [x] **Step 5: Commit**

```bash
git add src/main/java/io/github/willrieske/spellcraft/inventing/rules src/test/java/io/github/willrieske/spellcraft/inventing/rules
```

```bash
git commit -m "feat(inventing): add the result check, button ids and the book's room rules"
```

> **As built (`4d4ccda`):** diverged — `ReasonTest.givesTheReasonAtItsOrdinal` carries `@SuppressWarnings("EnumOrdinal")` with a comment; reason: Error Prone flags `ordinal()` under `-Werror`, and the ordinal is the wire value under test.

---

### Task 5: The description, its data component and the config section

**Files:**

- Create: `inventing/Part.java`, `inventing/Body.java`, `inventing/Description.java`, `inventing/ModInventing.java`
- Create: `src/test/java/io/github/willrieske/spellcraft/inventing/DescriptionTest.java`
- Modify: `Spellcraft.java` (register), `config/ServerConfig.java` (the `inventing` section)

**Interfaces:**

- Consumes: `Kind`, `InventionNumber`, `PageCover`, `Prices.UNLIMITED`.
- Produces:
  - `record Part(Identifier item, Optional<Identifier> potion)` with `Part.CODEC`, `static Part of(ItemStack stack)`, `Optional<ItemStack> stack()` (empty when an id is unknown here).
  - `record Body(int format, String kind, Part shape, Part power, Map<String, Integer> steps, Map<String, Double> values, int startDurability, int durability, Map<Identifier, Integer> enchantments)` with `Body.FORMAT = 1`, `Body.MAP_CODEC`, `Body.CODEC`, `Optional<Kind> kindOf()`, `double value(InventionNumber number)`, `boolean unlimited()`, `boolean sameInvention(Body other)`.
  - `record Description(Body body, String name, String inventorName, UUID inventorId, UUID pageId)` with `Description.CODEC`, `PageCover cover()`, `Optional<Description.Readable> read()`; `record Description.Readable(Kind kind, ItemStack shape, ItemStack power)`.
  - `ModInventing.DATA_COMPONENTS` and `ModInventing.DESCRIPTION` (`DeferredHolder<DataComponentType<?>, DataComponentType<Description>>`, id `spellcraft:invention`); `static void ModInventing.register(IEventBus modEventBus)`.
  - `ServerConfig.MAX_INVENTIONS`, `ServerConfig.MAX_INVENTIONS_PER_PLAYER` and the accessors `static int maxInventions()`, `static int maxInventionsPerPlayer()`.

A description holds only plain ids and numbers, and its codec accepts any well-formed id, known or not: if the codec failed on an unknown id, vanilla would refuse to read the component (and with it the component list, at worst the stack) on load, for good (`DataComponentPatch.java:22`, `ItemStack.java:119`; not verified beyond the codec's definition; Inventing spec §4.1). The look-up happens in `read()`.

`read()` and `Part.stack()` need the registries, so they are not unit tested here; Task 7's `inventing_copy_*` GameTests cover them (a newer format, an unknown kind, an unknown shape item, an unknown power item, an unknown potion, and a body that carries enchantments). The config defaults (1000 and 50) are checked by the GameTest `inventing_menu_config_defaults` that Task 10b adds.

- [x] **Step 1: Write the failing test**

`DescriptionTest.java` (plain JUnit: Minecraft's libraries are on the test classpath since Task 1; if `Identifier.parse` or a codec throws because the game is not bootstrapped, call `net.minecraft.server.Bootstrap.bootStrap()` in a `@BeforeAll`; only if that fails, move these tests into Task 7's GameTest class and say so in the commit body):

```java
package io.github.willrieske.spellcraft.inventing;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import io.github.willrieske.spellcraft.inventing.rules.InventionNumber;
import io.github.willrieske.spellcraft.inventing.rules.Kind;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** Unit tests for {@link Description} and {@link Body}: what is stored, and that unknown ids never fail to load. */
class DescriptionTest {
    private static Body body(String shape, int damageSteps, int durability) {
        return new Body(
                Body.FORMAT,
                Kind.MELEE.id(),
                new Part(Identifier.parse(shape), Optional.empty()),
                new Part(Identifier.parse("minecraft:netherite_sword"), Optional.empty()),
                Map.of(InventionNumber.DAMAGE.id(), damageSteps),
                Map.of(InventionNumber.DAMAGE.id(), 10.0, InventionNumber.ATTACK_SPEED.id(), 1.6),
                2031,
                durability,
                Map.of());
    }

    private static Description described(Body body) {
        return new Description(body, "Sunblade", "Liam", new UUID(0, 1), new UUID(0, 2));
    }

    @Nested
    class Codec {
        /**
         * When a description is written to JSON and read back, it should be equal to the one written.
         *
         * <p>Method under test: {@link Description#CODEC}
         */
        @Test
        void readsBackWhatItWrote() {
            // Arrange
            Description description = described(body("minecraft:stick", 1, 2031));

            // Act
            JsonElement json =
                    Description.CODEC.encodeStart(JsonOps.INSTANCE, description).getOrThrow();
            Description back = Description.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();

            // Assert
            assertThat(back).isEqualTo(description);
            assertThat(json.getAsJsonObject().has("format")).isTrue();
        }

        /**
         * When a stored body has no enchantments field, the codec should read it with no enchantments, so a page
         * written by step 1a can be read by step 1b.
         *
         * <p>Method under test: {@link Body#CODEC}
         */
        @Test
        void readsABodyWithoutEnchantments() {
            // Arrange
            JsonElement json =
                    Body.CODEC.encodeStart(JsonOps.INSTANCE, body("minecraft:stick", 1, 2031)).getOrThrow();
            json.getAsJsonObject().remove("enchantments");

            // Act
            Body back = Body.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();

            // Assert
            assertThat(back.enchantments()).isEmpty();
        }

        /**
         * When a description names an item and a kind that do not exist, the codec should still read it whole, so
         * vanilla never drops it from a stack.
         *
         * <p>Method under test: {@link Description#CODEC}
         */
        @Test
        void acceptsIdsNobodyKnows() {
            // Arrange
            Body unknown = new Body(
                    7,
                    "hat",
                    new Part(Identifier.parse("gone:thing"), Optional.of(Identifier.parse("gone:brew"))),
                    new Part(Identifier.parse("gone:other"), Optional.empty()),
                    Map.of("sparkle", 3),
                    Map.of("sparkle", 9.5),
                    16,
                    -1,
                    Map.of(Identifier.parse("gone:shiny"), 255));
            JsonElement json =
                    Description.CODEC.encodeStart(JsonOps.INSTANCE, described(unknown)).getOrThrow();

            // Act
            Description back = Description.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();

            // Assert
            assertThat(back.body()).isEqualTo(unknown);
            assertThat(back.body().kindOf()).isEmpty();
        }
    }

    @Nested
    class SameInvention {
        /**
         * When two bodies have the same kind, parts, steps, durability and enchantments, sameInvention should be
         * true whatever values they recorded.
         *
         * <p>Method under test: {@link Body#sameInvention(Body)}
         */
        @Test
        void ignoresTheRecordedValues() {
            // Arrange
            Body first = body("minecraft:stick", 1, 2031);
            Body rebalanced = new Body(
                    Body.FORMAT,
                    first.kind(),
                    first.shape(),
                    first.power(),
                    first.steps(),
                    Map.of(InventionNumber.DAMAGE.id(), 12.5),
                    1561,
                    first.durability(),
                    first.enchantments());

            // Act & Assert
            assertThat(first.sameInvention(rebalanced)).isTrue();
        }

        /**
         * When one of kind, shape, power, steps, durability or enchantments differs, sameInvention should be false.
         *
         * <p>Method under test: {@link Body#sameInvention(Body)}
         */
        @ParameterizedTest
        @MethodSource("bodiesWithOneFieldChanged")
        void seesEachFieldThePlayerChose(Body changed) {
            assertThat(body("minecraft:stick", 1, 2031).sameInvention(changed)).isFalse();
        }

        static Stream<Body> bodiesWithOneFieldChanged() {
            Body first = body("minecraft:stick", 1, 2031);
            Part sword = new Part(Identifier.parse("minecraft:diamond_sword"), Optional.empty());
            return Stream.of(
                    new Body(
                            Body.FORMAT,
                            Kind.TOOL.id(),
                            first.shape(),
                            first.power(),
                            first.steps(),
                            first.values(),
                            first.startDurability(),
                            first.durability(),
                            first.enchantments()),
                    body("minecraft:bone", 1, 2031),
                    new Body(
                            Body.FORMAT,
                            first.kind(),
                            first.shape(),
                            sword,
                            first.steps(),
                            first.values(),
                            first.startDurability(),
                            first.durability(),
                            first.enchantments()),
                    body("minecraft:stick", 2, 2031),
                    body("minecraft:stick", 1, 2032),
                    new Body(
                            Body.FORMAT,
                            first.kind(),
                            first.shape(),
                            first.power(),
                            first.steps(),
                            first.values(),
                            first.startDurability(),
                            first.durability(),
                            Map.of(Identifier.parse("minecraft:sharpness"), 1)));
        }
    }
}
```

- [x] **Step 2: Run it to see it fail**

Run: `./gradlew test --tests "*DescriptionTest"`
Expected: FAIL (compilation).

- [x] **Step 3: Write `Part`, `Body`, `Description`**

`Part.java`:

```java
package io.github.willrieske.spellcraft.inventing;

/**
 * One part of an invention, recorded as its item type plus the potion it holds when it holds a named one. Nothing
 * else of the stack is kept: not its name, enchantments, wear or made-up potion effects.
 *
 * <p>Inventing spec §3.2.
 *
 * @param item the item's id
 * @param potion the id of the named potion the item holds, if any
 */
public record Part(Identifier item, Optional<Identifier> potion) {
    /** Reads and writes a part. */
    public static final Codec<Part> CODEC = RecordCodecBuilder.create(i -> i.group(
                    Identifier.CODEC.fieldOf("item").forGetter(Part::item),
                    Identifier.CODEC.optionalFieldOf("potion").forGetter(Part::potion))
            .apply(i, Part::new));

    /** The part a stack is recorded as. */
    public static Part of(ItemStack stack) {
        Optional<Identifier> potion = Optional.ofNullable(stack.get(DataComponents.POTION_CONTENTS))
                .flatMap(PotionContents::potion)
                .flatMap(Holder::unwrapKey)
                .map(ResourceKey::identifier);
        return new Part(BuiltInRegistries.ITEM.getKey(stack.getItem()), potion);
    }

    /** One new item of this part, or nothing when its item or its potion does not exist in this game. */
    public Optional<ItemStack> stack() {
        Optional<Item> known = BuiltInRegistries.ITEM.getOptional(item);
        if (known.isEmpty()) {
            return Optional.empty();
        }
        ItemStack stack = new ItemStack(known.get());
        if (potion.isPresent()) {
            Optional<Holder.Reference<Potion>> brew = BuiltInRegistries.POTION.get(potion.get());
            if (brew.isEmpty()) {
                return Optional.empty();
            }
            stack.set(DataComponents.POTION_CONTENTS, new PotionContents(brew.get()));
        }
        return Optional.of(stack);
    }
}
```

Check against the sources before relying on them: `ResourceKey.identifier()` (the accessor's name in 26.3) and that `BuiltInRegistries.ITEM.getOptional(Identifier)` returns empty, not air, for an unknown id (`DefaultedMappedRegistry.java:54`).

`Body.java`:

```java
package io.github.willrieske.spellcraft.inventing;

/**
 * What an invention is, without who made it or what it is called: the part of a description that is also the body of
 * its page in the book. Everything is a plain id or a number.
 *
 * <p>Inventing spec §4.1, §8.1.
 *
 * @param format the format version this was written in
 * @param kind the kind's id
 * @param shape the part that decides the look
 * @param power the part that decides how it acts
 * @param steps how many steps each number was raised, by the number's id
 * @param values the value each number came to when the invention was made, by the number's id
 * @param startDurability the durability the power part gave when the invention was made
 * @param durability the invention's uses, or {@link Prices#UNLIMITED}
 * @param enchantments each enchantment's level, by its id; empty until step 1b
 */
public record Body(
        int format,
        String kind,
        Part shape,
        Part power,
        Map<String, Integer> steps,
        Map<String, Double> values,
        int startDurability,
        int durability,
        Map<Identifier, Integer> enchantments) {
    /** The format this build writes and the newest it reads. */
    public static final int FORMAT = 1;

    /** Reads and writes a body as the fields of its parent (a description or a page). */
    public static final MapCodec<Body> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                    Codec.INT.fieldOf("format").forGetter(Body::format),
                    Codec.STRING.fieldOf("kind").forGetter(Body::kind),
                    Part.CODEC.fieldOf("shape").forGetter(Body::shape),
                    Part.CODEC.fieldOf("power").forGetter(Body::power),
                    Codec.unboundedMap(Codec.STRING, Codec.INT).fieldOf("steps").forGetter(Body::steps),
                    Codec.unboundedMap(Codec.STRING, Codec.DOUBLE).fieldOf("values").forGetter(Body::values),
                    Codec.INT.fieldOf("start_durability").forGetter(Body::startDurability),
                    Codec.INT.fieldOf("durability").forGetter(Body::durability),
                    Codec.unboundedMap(Identifier.CODEC, Codec.INT)
                            .optionalFieldOf("enchantments", Map.of())
                            .forGetter(Body::enchantments))
            .apply(i, Body::new));

    /** Reads and writes a body as an object of its own (a page's body). */
    public static final Codec<Body> CODEC = MAP_CODEC.codec();

    /** The kind, or nothing when this build does not know it. */
    public Optional<Kind> kindOf() {
        return Kind.byId(kind);
    }

    /** The value a number came to, or 0 when none was recorded. */
    public double value(InventionNumber number) {
        return values.getOrDefault(number.id(), 0.0);
    }

    /** Whether the invention never wears out. */
    public boolean unlimited() {
        return durability == Prices.UNLIMITED;
    }

    /**
     * Whether {@code other} is the same invention: the same kind, parts, steps, durability and enchantments. The
     * recorded values are left out, because a rebalanced part must not make a player's own invention a stranger.
     */
    public boolean sameInvention(Body other) {
        return kind.equals(other.kind)
                && shape.equals(other.shape)
                && power.equals(other.power)
                && steps.equals(other.steps)
                && durability == other.durability
                && enchantments.equals(other.enchantments);
    }
}
```

`Description.java`:

```java
package io.github.willrieske.spellcraft.inventing;

/**
 * Everything that defines one invention. Every copy carries it as the data component
 * {@link ModInventing#DESCRIPTION}, and all of a copy's vanilla data is worked out from it.
 *
 * <p>Inventing spec §4.1.
 *
 * @param body what the invention is
 * @param name its name, as typed
 * @param inventorName the inventor's name when it was invented
 * @param inventorId the inventor's UUID
 * @param pageId the id of its page in the book
 */
public record Description(Body body, String name, String inventorName, UUID inventorId, UUID pageId) {
    /** Reads and writes a whole description. */
    public static final Codec<Description> CODEC = RecordCodecBuilder.create(i -> i.group(
                    Body.MAP_CODEC.forGetter(Description::body),
                    Codec.STRING.fieldOf("name").forGetter(Description::name),
                    Codec.STRING.fieldOf("inventor_name").forGetter(Description::inventorName),
                    UUIDUtil.STRING_CODEC.fieldOf("inventor_id").forGetter(Description::inventorId),
                    UUIDUtil.STRING_CODEC.fieldOf("page_id").forGetter(Description::pageId))
            .apply(i, Description::new));

    /**
     * A description whose every id is known here.
     *
     * @param kind the kind
     * @param shape one new item of the shape part
     * @param power one new item of the power part
     */
    public record Readable(Kind kind, ItemStack shape, ItemStack power) {}

    /** The cover of this invention's page. */
    public PageCover cover() {
        return new PageCover(pageId, name, inventorName, inventorId);
    }

    /**
     * Looks up everything this description names. A description is read whole or not at all: an unknown kind, item or
     * potion, any enchantment (this step knows none), or a format newer than this build writes, gives nothing, and the
     * copy is then a blank invention here.
     */
    public Optional<Readable> read() {
        if (body.format() > Body.FORMAT) {
            return Optional.empty();
        }
        Optional<Kind> kind = body.kindOf();
        Optional<ItemStack> shape = body.shape().stack();
        Optional<ItemStack> power = body.power().stack();
        // step 1a knows no enchantments (Inventing spec §4.1)
        if (kind.isEmpty() || shape.isEmpty() || power.isEmpty() || !body.enchantments().isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new Readable(kind.get(), shape.get(), power.get()));
    }
}
```

- [x] **Step 4: Register the component and add the config section**

`ModInventing.java`:

```java
package io.github.willrieske.spellcraft.inventing;

/** Everything the Inventing Table registers. Inventing spec §10.5. */
public final class ModInventing {
    /** The register of the feature's data components. */
    public static final DeferredRegister.DataComponents DATA_COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Spellcraft.MODID);

    /**
     * The description every copy carries. Saved with the stack and sent to clients with it; with no stream codec
     * given, vanilla sends it through {@link Description#CODEC}.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Description>> DESCRIPTION =
            DATA_COMPONENTS.<Description>registerComponentType(
                    "invention", builder -> builder.persistent(Description.CODEC).cacheEncoding());

    private ModInventing() {}

    /** Adds every register of the feature to the mod bus. */
    public static void register(IEventBus modEventBus) {
        DATA_COMPONENTS.register(modEventBus);
    }
}
```

In `Spellcraft.java`'s constructor, after `EvokingAttachments.ATTACHMENT_TYPES.register(modEventBus);`, add `ModInventing.register(modEventBus);`.

In `ServerConfig.java`, add the fields beside the others:

```java
    /** The most pages the book of inventions may hold (Inventing spec §8.2, §9). */
    public static final ModConfigSpec.IntValue MAX_INVENTIONS;

    /** The most pages one paying player may have in the book (Inventing spec §8.2, §9). */
    public static final ModConfigSpec.IntValue MAX_INVENTIONS_PER_PLAYER;
```

In its static block, before `SPEC = builder.build();`:

```java
        builder.push("inventing");
        MAX_INVENTIONS = builder.comment("The most pages the book of inventions may hold.")
                .defineInRange("maxInventions", 1000, 1, 2000);
        MAX_INVENTIONS_PER_PLAYER = builder.comment(
                        "The most pages one paying player may have in the book. Operators and creative players are"
                                + " exempt.")
                .defineInRange("maxInventionsPerPlayer", 50, 1, 2000);
        builder.pop();
```

And the accessors:

```java
    /** The most pages the book of inventions may hold. */
    public static int maxInventions() {
        return MAX_INVENTIONS.getAsInt();
    }

    /** The most pages one paying player may have in the book. */
    public static int maxInventionsPerPlayer() {
        return MAX_INVENTIONS_PER_PLAYER.getAsInt();
    }
```

- [x] **Step 5: Run the tests and the build**

Run: `./gradlew spotlessApply build`
Expected: BUILD SUCCESSFUL.

- [x] **Step 6: Commit**

```bash
git add src/main/java/io/github/willrieske/spellcraft src/test/java/io/github/willrieske/spellcraft/inventing
```

```bash
git commit -m "feat(inventing): add the description component and the inventing config section"
```

> **As built (`1bee9ec`):** diverged — `Description.Readable` carries `@SuppressWarnings("AvoidCommonTypeNames")` with a comment (the name clashes with `java.lang.Readable`); the unit tests needed no `Bootstrap.bootStrap()`; reason: Error Prone flags the name under `-Werror`, and the plan and later tasks use it.

---

### Task 6: The book and its two stores

**Files:**

- Create: `inventing/StoredPage.java`, `inventing/BookStore.java`, `inventing/MemoryBookStore.java`, `inventing/FileBookStore.java`, `inventing/Book.java`, `inventing/Books.java`
- Create: `src/test/java/io/github/willrieske/spellcraft/inventing/FileBookStoreTest.java`, `MemoryBookStoreTest.java`

**Interfaces:**

- Consumes: `PageCover`, `BookRules.room`, `BookRules.byName`, `Description`, `Body.CODEC`.
- Produces:
  - `record StoredPage(PageCover cover, JsonObject body)`.
  - `interface BookStore` with `enum Outcome { DONE, NAME_TAKEN, BOOK_FULL, PLAYER_FULL, NOT_SAVED, NOT_READ, NEWER_BOOK }` (and `static Outcome Outcome.of(BookRules.Room room)`, the outcome for a room verdict, used by both stores), `record Snapshot(List<StoredPage> pages, Outcome state)` (`state` is `DONE`, `NOT_READ` or `NEWER_BOOK`), `Snapshot read()`, `Outcome add(StoredPage page, int maxInventions, int maxPerPlayer, boolean freeInventor)`, `Outcome remove(Set<UUID> ids)`.
  - `final class MemoryBookStore implements BookStore` (public no-arg constructor).
  - `final class FileBookStore implements BookStore` with `FileBookStore(Path file)` and `FileBookStore(Path file, FileBookStore.TextReader reader)`; `interface FileBookStore.TextReader { String read(Path file) throws IOException; }`; `FileBookStore.FORMAT = 1`.
  - `final class Book` with `Book(BookStore store)`, `BookStore.Snapshot snapshot()`, `List<PageCover> covers()`, `Optional<StoredPage> byName(String name)`, `Optional<Description> description(StoredPage page)`, `BookStore.Outcome add(Description description, int maxInventions, int maxPerPlayer, boolean freeInventor)`, `BookStore.Outcome remove(String name)`, and two static helpers that work on one snapshot: `static List<PageCover> covers(BookStore.Snapshot snapshot)` and `static Optional<StoredPage> byName(BookStore.Snapshot snapshot, String name)`. Each instance method reads the store once per call (`covers()` is `covers(snapshot())`, `byName(name)` is `byName(snapshot(), name)`); a caller that needs two answers from the same book takes `snapshot()` once and uses the static helpers (Task 10b's `recompute` does).
  - `Books.of(MinecraftServer server)` returns that server's `Book` (file-backed, or in-memory on a GameTest server).

The file store never decodes a page's body: it keeps each body as the JSON it read and writes it back, so a page this world cannot understand survives every change (Inventing spec §8.1). Only `Book.description` decodes a body.

Two things this task leaves to others. `Book.description` returns empty for a body it cannot understand, and `Book.remove(name)` on such a page works; the GameTest `inventing_command_page_not_understood`, which Task 12 adds, covers both. The once-only warning that Inventing spec §8.1 asks for when a page is not understood belongs to the first real caller of `description` (none in step 1a logs it), so nobody adds it twice.

- [x] **Step 1: Check that the test classpath has what this task needs**

Task 1 put Minecraft's libraries on the test classpath (it, not this task, edits `build.gradle`). Confirm it before writing tests that import Gson:

Run: `./gradlew dependencies --configuration testCompileClasspath`
Expected: the output lists `gson`, `slf4j-api` and `com.mojang:logging`. If one is missing, stop: Task 1's `addModdingDependenciesTo(sourceSets.test)` step did not take effect, and this task cannot compile its tests.

- [x] **Step 2: Write the failing tests**

`MemoryBookStoreTest.java`:

```java
package io.github.willrieske.spellcraft.inventing;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.gson.JsonObject;
import io.github.willrieske.spellcraft.inventing.rules.PageCover;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Unit tests for {@link MemoryBookStore}. Inventing spec §8.1, §8.2. */
class MemoryBookStoreTest {
    static StoredPage page(int number, String name, UUID inventor) {
        JsonObject body = new JsonObject();
        body.addProperty("kind", "melee");
        body.addProperty("number", number);
        return new StoredPage(new PageCover(new UUID(1, number), name, "someone", inventor), body);
    }

    static final UUID LIAM = new UUID(0, 1);

    @Nested
    class Add {
        /**
         * When pages are added, read should give them in the order they were added.
         *
         * <p>Method under test: {@link MemoryBookStore#add}
         */
        @Test
        void keepsPagesInOrder() {
            // Arrange
            MemoryBookStore store = new MemoryBookStore();

            // Act
            store.add(page(1, "Sunblade", LIAM), 1000, 50, false);
            store.add(page(2, "Pie", LIAM), 1000, 50, false);

            // Assert
            assertThat(store.read().pages()).extracting(p -> p.cover().name()).containsExactly("Sunblade", "Pie");
        }

        /**
         * When a name is taken or a limit is reached, add should say which and add nothing.
         *
         * <p>Method under test: {@link MemoryBookStore#add}
         */
        @Test
        void refusesATakenNameAndAFullBook() {
            // Arrange
            MemoryBookStore store = new MemoryBookStore();
            store.add(page(1, "Sunblade", LIAM), 1000, 50, false);

            // Act & Assert
            assertThat(store.add(page(2, "SUNBLADE", LIAM), 1000, 50, false)).isEqualTo(BookStore.Outcome.NAME_TAKEN);
            assertThat(store.add(page(2, "Pie", LIAM), 1, 50, false)).isEqualTo(BookStore.Outcome.BOOK_FULL);
            assertThat(store.add(page(2, "Pie", LIAM), 1000, 1, false)).isEqualTo(BookStore.Outcome.PLAYER_FULL);
            assertThat(store.add(page(2, "Pie", LIAM), 1000, 1, true)).isEqualTo(BookStore.Outcome.DONE);
        }
    }

    @Nested
    class Remove {
        /**
         * When a page is removed by its id, read should no longer give it and its name should be free.
         *
         * <p>Method under test: {@link MemoryBookStore#remove}
         */
        @Test
        void takesThePageOutAndFreesItsName() {
            // Arrange
            MemoryBookStore store = new MemoryBookStore();
            store.add(page(1, "Sunblade", LIAM), 1000, 50, false);

            // Act
            BookStore.Outcome outcome = store.remove(Set.of(new UUID(1, 1)));

            // Assert
            assertThat(outcome).isEqualTo(BookStore.Outcome.DONE);
            assertThat(store.read().pages()).isEmpty();
            assertThat(store.add(page(2, "Sunblade", LIAM), 1000, 50, false)).isEqualTo(BookStore.Outcome.DONE);
        }
    }
}
```

`FileBookStoreTest.java`:

```java
package io.github.willrieske.spellcraft.inventing;

import static io.github.willrieske.spellcraft.inventing.MemoryBookStoreTest.LIAM;
import static io.github.willrieske.spellcraft.inventing.MemoryBookStoreTest.page;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Unit tests for {@link FileBookStore}, against a temporary folder. Inventing spec §8.1, §13.2. */
class FileBookStoreTest {
    private static final UUID WILL = new UUID(0, 2);

    @TempDir
    Path folder;

    private Path file;

    @BeforeEach
    void setUp() {
        file = folder.resolve("spellcraft").resolve("book-of-inventions.json");
    }

    private List<String> names(BookStore store) {
        return store.read().pages().stream().map(p -> p.cover().name()).toList();
    }

    private List<Path> files() throws IOException {
        try (Stream<Path> listed = Files.list(file.getParent())) {
            return listed.toList();
        }
    }

    @Nested
    class Read {
        /**
         * When there is no file yet, read should give an empty book and make no file.
         *
         * <p>Method under test: {@link FileBookStore#read()}
         */
        @Test
        void givesAnEmptyBookWhenThereIsNoFile() {
            // Act
            BookStore.Snapshot snapshot = new FileBookStore(file).read();

            // Assert
            assertThat(snapshot.pages()).isEmpty();
            assertThat(snapshot.state()).isEqualTo(BookStore.Outcome.DONE);
            assertThat(file).doesNotExist();
        }

        /**
         * When pages were added by one store, a new store on the same file should read them back in order, covers
         * and bodies alike.
         *
         * <p>Method under test: {@link FileBookStore#read()}
         */
        @Test
        void readsBackWhatAnotherStoreWrote() {
            // Arrange
            FileBookStore writer = new FileBookStore(file);
            writer.add(page(1, "Sunblade", LIAM), 1000, 50, false);
            writer.add(page(2, "Pie", WILL), 1000, 50, false);

            // Act
            List<StoredPage> pages = new FileBookStore(file).read().pages();

            // Assert
            assertThat(pages).containsExactly(page(1, "Sunblade", LIAM), page(2, "Pie", WILL));
        }

        /**
         * When another store changes the file after this one read it, the next read should see the change.
         *
         * <p>Method under test: {@link FileBookStore#read()}
         */
        @Test
        void noticesAChangeOnDisk() {
            // Arrange
            FileBookStore first = new FileBookStore(file);
            first.add(page(1, "Sunblade", LIAM), 1000, 50, false);
            first.read();
            new FileBookStore(file).add(page(2, "Pie", WILL), 1000, 50, false);

            // Act & Assert
            assertThat(names(first)).containsExactly("Sunblade", "Pie");
        }

        /**
         * When the file changes in size but keeps its modified time, read should still see the change.
         *
         * <p>Method under test: {@link FileBookStore#read()}
         */
        @Test
        void noticesAChangeOfSizeWithTheSameModifiedTime() throws IOException {
            // Arrange
            FileBookStore first = new FileBookStore(file);
            first.add(page(1, "Sunblade", LIAM), 1000, 50, false);
            first.read();
            FileTime time = Files.getLastModifiedTime(file);
            new FileBookStore(file).add(page(2, "Pie", WILL), 1000, 50, false);
            Files.setLastModifiedTime(file, time);

            // Act & Assert
            assertThat(names(first)).containsExactly("Sunblade", "Pie");
        }

        /**
         * When the file cannot be opened, read should try again, then keep the book it last read, say it could not
         * read, never rename the file, and not try the file again at once on the next read.
         *
         * <p>Method under test: {@link FileBookStore#read()}
         */
        @Test
        void keepsTheLastBookWhenTheFileCannotBeOpened() throws IOException {
            // Arrange
            new FileBookStore(file).add(page(1, "Sunblade", LIAM), 1000, 50, false);
            boolean[] busy = {false};
            int[] tries = {0};
            FileBookStore store = new FileBookStore(file, path -> {
                if (busy[0]) {
                    tries[0]++;
                    throw new IOException("in use by another process");
                }
                return Files.readString(path, StandardCharsets.UTF_8);
            });
            store.read();
            new FileBookStore(file).add(page(2, "Pie", WILL), 1000, 50, false);
            busy[0] = true;

            // Act
            BookStore.Snapshot snapshot = store.read();
            int triesByFirstRead = tries[0];
            store.read();

            // Assert
            assertThat(snapshot.state()).isEqualTo(BookStore.Outcome.NOT_READ);
            assertThat(snapshot.pages()).extracting(p -> p.cover().name()).containsExactly("Sunblade");
            assertThat(triesByFirstRead).isGreaterThan(1);
            assertThat(tries[0]).isEqualTo(triesByFirstRead);
            assertThat(files()).noneMatch(f -> f.getFileName().toString().contains("broken"));
            assertThat(store.add(page(3, "Cake", WILL), 1000, 50, false)).isEqualTo(BookStore.Outcome.NOT_READ);
        }

        /**
         * When the file's content is not a book, read should set it aside under a broken name and start empty.
         *
         * <p>Method under test: {@link FileBookStore#read()}
         */
        @Test
        void setsAsideAFileThatIsNotABook() throws IOException {
            // Arrange
            Files.createDirectories(file.getParent());
            Files.writeString(file, "{ this is not json", StandardCharsets.UTF_8);

            // Act
            BookStore.Snapshot snapshot = new FileBookStore(file).read();

            // Assert
            assertThat(snapshot.pages()).isEmpty();
            assertThat(snapshot.state()).isEqualTo(BookStore.Outcome.DONE);
            assertThat(file).doesNotExist();
            assertThat(files()).anyMatch(f -> f.getFileName().toString().startsWith("book-of-inventions.broken-"));
        }

        /**
         * When the file was made by a newer Spellcraft, read should say so, and the store should neither write nor
         * rename it.
         *
         * <p>Method under test: {@link FileBookStore#read()}
         */
        @Test
        void leavesANewerBookAlone() throws IOException {
            // Arrange
            Files.createDirectories(file.getParent());
            String newer = "{\"format\": 99, \"pages\": [], \"something_new\": true}";
            Files.writeString(file, newer, StandardCharsets.UTF_8);
            FileBookStore store = new FileBookStore(file);

            // Act
            BookStore.Snapshot snapshot = store.read();
            BookStore.Outcome added = store.add(page(1, "Sunblade", LIAM), 1000, 50, false);
            BookStore.Outcome removed = store.remove(Set.of(new UUID(1, 1)));

            // Assert
            assertThat(snapshot.state()).isEqualTo(BookStore.Outcome.NEWER_BOOK);
            assertThat(added).isEqualTo(BookStore.Outcome.NEWER_BOOK);
            assertThat(removed).isEqualTo(BookStore.Outcome.NEWER_BOOK);
            assertThat(Files.readString(file, StandardCharsets.UTF_8)).isEqualTo(newer);
            assertThat(files()).noneMatch(f -> f.getFileName().toString().contains("broken"));
        }
    }

    @Nested
    class Add {
        /**
         * When two stores on one file each add a page, each should keep the other's page.
         *
         * <p>Method under test: {@link FileBookStore#add}
         */
        @Test
        void keepsAnotherStoresPage() {
            // Arrange
            FileBookStore first = new FileBookStore(file);
            FileBookStore second = new FileBookStore(file);
            first.read();
            second.read();

            // Act
            first.add(page(1, "Sunblade", LIAM), 1000, 50, false);
            second.add(page(2, "Pie", WILL), 1000, 50, false);

            // Assert
            assertThat(names(first)).containsExactly("Sunblade", "Pie");
            assertThat(names(second)).containsExactly("Sunblade", "Pie");
        }

        /**
         * When two stores on one file try the same name, the second should be refused and write nothing, though its
         * own view of the book was old.
         *
         * <p>Method under test: {@link FileBookStore#add}
         */
        @Test
        void refusesANameAnotherStoreJustTook() throws IOException {
            // Arrange
            FileBookStore first = new FileBookStore(file);
            FileBookStore second = new FileBookStore(file);
            second.read();
            first.add(page(1, "Sunblade", LIAM), 1000, 50, false);
            String before = Files.readString(file, StandardCharsets.UTF_8);

            // Act
            BookStore.Outcome outcome = second.add(page(2, "sunblade", WILL), 1000, 50, false);

            // Assert
            assertThat(outcome).isEqualTo(BookStore.Outcome.NAME_TAKEN);
            assertThat(Files.readString(file, StandardCharsets.UTF_8)).isEqualTo(before);
        }

        /**
         * When another store filled the book or a player's room, add should be refused by the limit, though this
         * store's own view was old.
         *
         * <p>Method under test: {@link FileBookStore#add}
         */
        @Test
        void refusesWhenAnotherStoreFilledTheBook() {
            // Arrange
            FileBookStore first = new FileBookStore(file);
            FileBookStore second = new FileBookStore(file);
            second.read();
            first.add(page(1, "Sunblade", LIAM), 1000, 50, false);

            // Act & Assert
            assertThat(second.add(page(2, "Pie", WILL), 1, 50, false)).isEqualTo(BookStore.Outcome.BOOK_FULL);
            assertThat(second.add(page(2, "Pie", LIAM), 1000, 1, false)).isEqualTo(BookStore.Outcome.PLAYER_FULL);
        }

        /**
         * When another program holds the book open for a moment, add should wait and still save.
         *
         * <p>Method under test: {@link FileBookStore#add}
         */
        @Test
        void retriesTheRenameWhileAnotherProgramHoldsTheBook() throws Exception {
            // Arrange
            FileBookStore store = new FileBookStore(file);
            store.add(page(1, "Sunblade", LIAM), 1000, 50, false);
            InputStream holder = Files.newInputStream(file);
            Thread closer = new Thread(() -> {
                try {
                    Thread.sleep(60);
                    holder.close();
                } catch (IOException | InterruptedException e) {
                    throw new IllegalStateException(e);
                }
            });
            closer.start();

            // Act
            BookStore.Outcome outcome = store.add(page(2, "Pie", WILL), 1000, 50, false);
            closer.join();

            // Assert
            assertThat(outcome).isEqualTo(BookStore.Outcome.DONE);
            assertThat(names(new FileBookStore(file))).containsExactly("Sunblade", "Pie");
        }

        /**
         * When the folder cannot be written, add should say the book was not saved and keep the book as it was.
         *
         * <p>Method under test: {@link FileBookStore#add}
         */
        @Test
        void saysNotSavedWhenTheFolderCannotBeMade() throws IOException {
            // Arrange: a plain file where the book's folder should be
            Files.writeString(folder.resolve("spellcraft"), "in the way", StandardCharsets.UTF_8);
            FileBookStore store = new FileBookStore(file);

            // Act
            BookStore.Outcome outcome = store.add(page(1, "Sunblade", LIAM), 1000, 50, false);

            // Assert
            assertThat(outcome).isEqualTo(BookStore.Outcome.NOT_SAVED);
            assertThat(store.read().pages()).isEmpty();
        }
    }

    @Nested
    class StrangePages {
        /**
         * When a page whose body this world cannot understand is in the file, adding and removing other pages should
         * leave that page's content, number text and member order as they were, keep its name taken, and still let it
         * be removed.
         *
         * <p>Method under test: {@link FileBookStore#add}, {@link FileBookStore#remove}
         */
        @Test
        void leavesAPageItCannotUnderstandUntouched() throws IOException {
            // Arrange
            Files.createDirectories(file.getParent());
            String strange = "{\"id\":\"00000000-0000-0001-0000-000000000009\",\"name\":\"Moonhat\","
                    + "\"inventor_name\":\"Ada\",\"inventor_id\":\"00000000-0000-0000-0000-000000000007\","
                    + "\"body\":{\"format\":1,\"kind\":\"hat\",\"shape\":{\"item\":\"gone:thing\"},"
                    + "\"extra\":[1,2,3],\"nothing\":null,\"f\":1.50,\"e\":1E3}}";
            Files.writeString(file, "{\"format\":1,\"pages\":[" + strange + "]}", StandardCharsets.UTF_8);
            FileBookStore store = new FileBookStore(file);
            StoredPage before = store.read().pages().getFirst();

            // Act
            store.add(page(1, "Sunblade", LIAM), 1000, 50, false);
            store.add(page(2, "Pie", WILL), 1000, 50, false);
            store.remove(Set.of(new UUID(1, 1)));
            BookStore.Outcome sameName = store.add(page(3, "MOONHAT", WILL), 1000, 50, false);

            // Assert
            assertThat(new FileBookStore(file).read().pages()).containsExactly(before, page(2, "Pie", WILL));
            assertThat(new FileBookStore(file).read().pages().getFirst().body().toString())
                    .isEqualTo(before.body().toString());
            assertThat(sameName).isEqualTo(BookStore.Outcome.NAME_TAKEN);
            assertThat(store.remove(Set.of(before.cover().id()))).isEqualTo(BookStore.Outcome.DONE);
            assertThat(names(store)).containsExactly("Pie");
        }
    }

    @Nested
    class Remove {
        /**
         * When pages are removed by id, the file should keep the others in order, and an id nobody has should change
         * nothing.
         *
         * <p>Method under test: {@link FileBookStore#remove}
         */
        @Test
        void takesOutOnlyTheNamedPages() {
            // Arrange
            FileBookStore store = new FileBookStore(file);
            store.add(page(1, "Sunblade", LIAM), 1000, 50, false);
            store.add(page(2, "Pie", WILL), 1000, 50, false);
            store.add(page(3, "Cake", WILL), 1000, 50, false);

            // Act
            store.remove(Set.of(new UUID(1, 2), new UUID(9, 9)));

            // Assert
            assertThat(names(new FileBookStore(file))).containsExactly("Sunblade", "Cake");
        }

        /**
         * When no page has the ids asked for, remove should say it is done and not write the file.
         *
         * <p>Method under test: {@link FileBookStore#remove}
         */
        @Test
        void writesNothingWhenNoPageHasTheIds() throws IOException {
            // Arrange
            FileBookStore store = new FileBookStore(file);
            store.add(page(1, "Sunblade", LIAM), 1000, 50, false);
            FileTime old = FileTime.fromMillis(1_000_000_000L);
            Files.setLastModifiedTime(file, old);

            // Act
            BookStore.Outcome outcome = store.remove(Set.of(new UUID(9, 9)));

            // Assert
            assertThat(outcome).isEqualTo(BookStore.Outcome.DONE);
            assertThat(Files.getLastModifiedTime(file)).isEqualTo(old);
        }
    }
}
```

- [x] **Step 3: Run them to see them fail**

Run: `./gradlew test --tests "*BookStoreTest"`
Expected: FAIL (compilation).

- [x] **Step 4: Write `StoredPage`, `BookStore`, `MemoryBookStore`**

`StoredPage.java`:

```java
package io.github.willrieske.spellcraft.inventing;

/**
 * One page of the book as a store keeps it: its cover, and its body as the JSON it was read as. A store never looks
 * inside a body, so a body this world cannot understand is kept as it is.
 *
 * <p>Inventing spec §8.1.
 *
 * @param cover the plain-text part
 * @param body the rest of the description, as JSON
 */
public record StoredPage(PageCover cover, JsonObject body) {}
```

`BookStore.java`:

```java
package io.github.willrieske.spellcraft.inventing;

/**
 * Where the pages of the book of inventions are kept. Tests never touch the real file: a GameTest server gets the
 * in-memory store, and a test that needs a book to itself makes its own.
 *
 * <p>Inventing spec §8.1.
 */
public interface BookStore {
    /** How a read or a change went. */
    enum Outcome {
        DONE,
        NAME_TAKEN,
        BOOK_FULL,
        PLAYER_FULL,
        /** The book could not be written. */
        NOT_SAVED,
        /** The book could not be opened just now. */
        NOT_READ,
        /** The book was made by a newer Spellcraft; this store will not write it. */
        NEWER_BOOK;

        /** The outcome for a verdict of the room rules. */
        static Outcome of(BookRules.Room room) {
            return switch (room) {
                case OK -> DONE;
                case NAME_TAKEN -> NAME_TAKEN;
                case BOOK_FULL -> BOOK_FULL;
                case PLAYER_FULL -> PLAYER_FULL;
            };
        }
    }

    /**
     * The book as the store last read it.
     *
     * @param pages every page, in the order of the book
     * @param state {@link Outcome#DONE}, or {@link Outcome#NOT_READ} or {@link Outcome#NEWER_BOOK}
     */
    record Snapshot(List<StoredPage> pages, Outcome state) {}

    /** The book as it is now, read again if it changed. */
    Snapshot read();

    /**
     * Adds one page at the end, after checking its name and the room for it against the book as it is at that
     * instant (checks 7, 8 and 9 of the result check). Nothing is written unless the outcome is {@link Outcome#DONE}.
     */
    Outcome add(StoredPage page, int maxInventions, int maxPerPlayer, boolean freeInventor);

    /** Removes the pages with these ids. An id no page has is ignored. */
    Outcome remove(Set<UUID> ids);
}
```

`MemoryBookStore.java`:

```java
package io.github.willrieske.spellcraft.inventing;

/** A book kept in memory: the store of every GameTest server and of any test that wants a book to itself. */
public final class MemoryBookStore implements BookStore {
    private final List<StoredPage> pages = new ArrayList<>();

    @Override
    public synchronized Snapshot read() {
        return new Snapshot(List.copyOf(pages), Outcome.DONE);
    }

    @Override
    public synchronized Outcome add(StoredPage page, int maxInventions, int maxPerPlayer, boolean freeInventor) {
        Outcome outcome = Outcome.of(BookRules.room(
                pages.stream().map(StoredPage::cover).toList(),
                page.cover().name(),
                page.cover().inventorId(),
                maxInventions,
                maxPerPlayer,
                freeInventor));
        if (outcome == Outcome.DONE) {
            pages.add(page);
        }
        return outcome;
    }

    @Override
    public synchronized Outcome remove(Set<UUID> ids) {
        pages.removeIf(page -> ids.contains(page.cover().id()));
        return Outcome.DONE;
    }
}
```

- [x] **Step 5: Write `FileBookStore`**

```java
package io.github.willrieske.spellcraft.inventing;

/**
 * The book of inventions as one JSON file in the game folder, shared by every world a host opens.
 *
 * <p>Every change is made under an exclusive operating-system lock on a lock file beside the book: the store reads
 * the file fresh, checks the change against what it just read, writes the result to a temporary file and renames
 * that over the book. So two games on one folder cannot erase each other's pages or both take a name, and a crash
 * cannot leave half a book. A file that cannot be opened for a moment is not a broken book: only content that does
 * not parse is set aside.
 *
 * <p>Inventing spec §8.1.
 */
public final class FileBookStore implements BookStore {
    /** The file format this build writes and the newest it will change. */
    public static final int FORMAT = 1;

    private static final Logger LOGGER = LogUtils.getLogger();

    /** How many times an open or a rename is tried before giving up. */
    private static final int TRIES = 5;

    /** The wait between tries, in milliseconds. */
    private static final long WAIT_MILLIS = 40;

    /** One monitor per book file in this JVM: the operating system's lock cannot be taken twice by one process. */
    private static final Map<Path, Object> MONITORS = new ConcurrentHashMap<>();

    /** After a busy read, how long reads give the last book without trying the file again. */
    private static final long BUSY_BACKOFF_NANOS = 1_000_000_000L;

    /** Nulls are kept, so a page this world cannot understand is written back as it was read. */
    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .disableHtmlEscaping()
            .serializeNulls()
            .create();

    /** Reads a whole file as text. Tests pass one that fails, to stand in for a file another program holds. */
    public interface TextReader {
        /** The text of {@code file}. */
        String read(Path file) throws IOException;
    }

    /** What a fresh read of the file found. */
    private enum Loaded {
        OK,
        BUSY,
        NEWER,
        BROKEN
    }

    /** What the file looked like at one moment: its modified time and size, or a marker for missing or unknown. */
    private record Stamp(long time, long size) {
        static final Stamp MISSING = new Stamp(0, -1);
        static final Stamp UNKNOWN = new Stamp(0, -2);
    }

    private final Path file;
    private final Path lockFile;
    private final TextReader reader;
    private final Object monitor;

    private List<StoredPage> pages = List.of();
    private Outcome state = Outcome.DONE;
    private boolean everRead;
    private Stamp seen = Stamp.MISSING;
    private boolean busy;
    private long busyAtNanos;

    /** A store on {@code file}, which need not exist yet. */
    public FileBookStore(Path file) {
        this(file, path -> Files.readString(path, StandardCharsets.UTF_8));
    }

    /** A store on {@code file} that reads through {@code reader}. */
    public FileBookStore(Path file, TextReader reader) {
        this.file = file.toAbsolutePath().normalize();
        this.lockFile = this.file.resolveSibling(this.file.getFileName() + ".lock");
        this.reader = reader;
        this.monitor = MONITORS.computeIfAbsent(this.file, path -> new Object());
    }

    @Override
    public Snapshot read() {
        synchronized (monitor) {
            if (busy && System.nanoTime() - busyAtNanos < BUSY_BACKOFF_NANOS) {
                return new Snapshot(pages, state);
            }
            if (!everRead || changedOnDisk()) {
                Loaded loaded = load();
                if (loaded == Loaded.BROKEN) {
                    setAsideUnderLock();
                }
            }
            return new Snapshot(pages, state);
        }
    }

    @Override
    public Outcome add(StoredPage page, int maxInventions, int maxPerPlayer, boolean freeInventor) {
        return change(fresh -> {
            Outcome outcome = Outcome.of(BookRules.room(
                    fresh.stream().map(StoredPage::cover).toList(),
                    page.cover().name(),
                    page.cover().inventorId(),
                    maxInventions,
                    maxPerPlayer,
                    freeInventor));
            if (outcome == Outcome.DONE) {
                fresh.add(page);
            }
            return outcome;
        });
    }

    @Override
    public Outcome remove(Set<UUID> ids) {
        return change(fresh -> {
            fresh.removeIf(page -> ids.contains(page.cover().id()));
            return Outcome.DONE;
        });
    }

    /**
     * Makes one change under the lock: a fresh read, then {@code edit} on a copy of the pages, then a write if
     * {@code edit} said {@link Outcome#DONE} and changed something.
     */
    // The lock is held by the open resource and never read: -Xlint:try would warn about it.
    @SuppressWarnings("try")
    private Outcome change(Function<List<StoredPage>, Outcome> edit) {
        synchronized (monitor) {
            try {
                Files.createDirectories(file.getParent());
            } catch (IOException e) {
                LOGGER.error("The book of inventions' folder could not be made: {}", file.getParent(), e);
                return Outcome.NOT_SAVED;
            }
            try (FileChannel channel =
                            FileChannel.open(lockFile, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
                    FileLock ignored = channel.lock()) {
                Loaded loaded = load();
                if (loaded == Loaded.BROKEN) {
                    setAside();
                } else if (loaded == Loaded.BUSY) {
                    return Outcome.NOT_READ;
                } else if (loaded == Loaded.NEWER) {
                    return Outcome.NEWER_BOOK;
                }
                List<StoredPage> fresh = new ArrayList<>(pages);
                Outcome outcome = edit.apply(fresh);
                if (outcome != Outcome.DONE) {
                    return outcome;
                }
                if (fresh.equals(pages)) {
                    return Outcome.DONE;
                }
                write(fresh);
                pages = List.copyOf(fresh);
                remember(stamp());
                return Outcome.DONE;
            } catch (IOException e) {
                LOGGER.error("The book of inventions could not be saved: {}", file, e);
                return Outcome.NOT_SAVED;
            }
        }
    }

    /** The file's modified time and size now, from one attribute read. */
    private Stamp stamp() {
        try {
            BasicFileAttributes attributes = Files.readAttributes(file, BasicFileAttributes.class);
            return new Stamp(attributes.lastModifiedTime().toMillis(), attributes.size());
        } catch (NoSuchFileException e) {
            return Stamp.MISSING;
        } catch (IOException e) {
            return Stamp.UNKNOWN;
        }
    }

    /** Whether the file's modified time or size differs from what this store last saw. */
    private boolean changedOnDisk() {
        Stamp now = stamp();
        return now.equals(Stamp.UNKNOWN) || !now.equals(seen);
    }

    /** Notes {@code stamp} as the file this store has seen, and that the last read was not busy. */
    private void remember(Stamp stamp) {
        everRead = true;
        busy = false;
        seen = stamp;
    }

    /** Reads the file fresh into {@link #pages} and {@link #state}. On {@link Loaded#BUSY} the old pages stay. */
    private Loaded load() {
        // The stamp is taken before the read, so a rewrite that lands during the read is noticed by the next one.
        Stamp before = stamp();
        if (before.equals(Stamp.MISSING)) {
            pages = List.of();
            state = Outcome.DONE;
            remember(before);
            return Loaded.OK;
        }
        String text = null;
        for (int attempt = 0; attempt < TRIES && text == null; attempt++) {
            try {
                text = reader.read(file);
            } catch (IOException e) {
                if (attempt < TRIES - 1) {
                    pause();
                }
            }
        }
        if (text == null) {
            LOGGER.warn("The book of inventions could not be opened; keeping the last one read: {}", file);
            state = Outcome.NOT_READ;
            busy = true;
            busyAtNanos = System.nanoTime();
            return Loaded.BUSY;
        }
        try {
            JsonObject root = JsonParser.parseString(text).getAsJsonObject();
            if (root.get("format").getAsInt() > FORMAT) {
                pages = List.of();
                state = Outcome.NEWER_BOOK;
                remember(before);
                return Loaded.NEWER;
            }
            List<StoredPage> read = new ArrayList<>();
            for (JsonElement element : root.getAsJsonArray("pages")) {
                JsonObject page = element.getAsJsonObject();
                read.add(new StoredPage(
                        new PageCover(
                                UUID.fromString(page.get("id").getAsString()),
                                page.get("name").getAsString(),
                                page.get("inventor_name").getAsString(),
                                UUID.fromString(page.get("inventor_id").getAsString())),
                        page.get("body").getAsJsonObject()));
            }
            pages = List.copyOf(read);
            state = Outcome.DONE;
            remember(before);
            return Loaded.OK;
        } catch (RuntimeException e) {
            // Gson reports every malformed shape with an unchecked exception of one kind or another.
            LOGGER.warn("The book of inventions is not a book: {}", file, e);
            return Loaded.BROKEN;
        }
    }

    /** Takes the lock, reads once more, and sets the file aside if it is still not a book. */
    // The lock is held by the open resource and never read: -Xlint:try would warn about it.
    @SuppressWarnings("try")
    private void setAsideUnderLock() {
        try {
            Files.createDirectories(file.getParent());
            try (FileChannel channel =
                            FileChannel.open(lockFile, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
                    FileLock ignored = channel.lock()) {
                if (load() == Loaded.BROKEN) {
                    setAside();
                }
            }
        } catch (IOException e) {
            LOGGER.error("The broken book of inventions could not be set aside: {}", file, e);
            pages = List.of();
            state = Outcome.NOT_READ;
        }
    }

    /** Renames the file to {@code book-of-inventions.broken-<time>.json} and starts an empty book. */
    private void setAside() throws IOException {
        Path broken = file.resolveSibling("book-of-inventions.broken-" + System.currentTimeMillis() + ".json");
        move(file, broken);
        LOGGER.warn("The book of inventions was set aside as {} and a new one started", broken);
        pages = List.of();
        state = Outcome.DONE;
        remember(Stamp.MISSING);
    }

    /** Writes {@code fresh} to a temporary file and renames it over the book. */
    private void write(List<StoredPage> fresh) throws IOException {
        JsonObject root = new JsonObject();
        root.addProperty("format", FORMAT);
        JsonArray array = new JsonArray();
        for (StoredPage page : fresh) {
            JsonObject json = new JsonObject();
            json.addProperty("id", page.cover().id().toString());
            json.addProperty("name", page.cover().name());
            json.addProperty("inventor_name", page.cover().inventorName());
            json.addProperty("inventor_id", page.cover().inventorId().toString());
            json.add("body", page.body());
            array.add(json);
        }
        root.add("pages", array);
        Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
        ByteBuffer bytes = StandardCharsets.UTF_8.encode(GSON.toJson(root));
        try (FileChannel out = FileChannel.open(
                temporary,
                StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING,
                StandardOpenOption.WRITE)) {
            while (bytes.hasRemaining()) {
                out.write(bytes);
            }
            // The data must be on disk before the rename, or a power cut could leave the new name with an empty file.
            out.force(true);
        }
        move(temporary, file);
    }

    /** Renames {@code from} over {@code to}, trying again while another program holds either. */
    private static void move(Path from, Path to) throws IOException {
        IOException last = null;
        for (int attempt = 0; attempt < TRIES; attempt++) {
            try {
                Files.move(from, to, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                return;
            } catch (IOException e) {
                last = e;
                if (attempt < TRIES - 1) {
                    pause();
                }
            }
        }
        throw last;
    }

    private static void pause() {
        try {
            Thread.sleep(WAIT_MILLIS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
```

Two things to know as you write it:

- `FileLock ignored` needs `@SuppressWarnings("try")` (javac `-Xlint:try`, verified on JDK 25), as the snippet has it; Error Prone 2.50.0 has no `Thread.sleep` check.
- `StoredPage`'s `equals` relies on `JsonObject.equals`, which compares content (verified, including a built `Integer 1` against a parsed `1`).

- [x] **Step 6: Write `Book` and `Books`**

`Book.java`:

```java
package io.github.willrieske.spellcraft.inventing;

/**
 * The book of inventions as the rest of the mod uses it: pages by name, descriptions in and out. The store beneath
 * decides where the pages are kept.
 *
 * <p>Each method reads the store once per call. A caller that needs two answers from the same book takes
 * {@link #snapshot()} once and uses the static {@link #covers(BookStore.Snapshot)} and
 * {@link #byName(BookStore.Snapshot, String)}.
 *
 * <p>Inventing spec §8.1, §8.2.
 */
public final class Book {
    private final BookStore store;

    /** A book kept in {@code store}. */
    public Book(BookStore store) {
        this.store = store;
    }

    /** The book as it is now. */
    public BookStore.Snapshot snapshot() {
        return store.read();
    }

    /** Every page's cover, in the order of the book. */
    public List<PageCover> covers() {
        return covers(snapshot());
    }

    /** Every page's cover in {@code snapshot}, in the order of the book. */
    public static List<PageCover> covers(BookStore.Snapshot snapshot) {
        return snapshot.pages().stream().map(StoredPage::cover).toList();
    }

    /** The page whose name is the same as {@code name} by the name rule, if any. */
    public Optional<StoredPage> byName(String name) {
        return byName(snapshot(), name);
    }

    /** The page of {@code snapshot} whose name is the same as {@code name} by the name rule, if any. */
    public static Optional<StoredPage> byName(BookStore.Snapshot snapshot, String name) {
        return BookRules.byName(covers(snapshot), name)
                .flatMap(cover -> snapshot.pages().stream()
                        .filter(page -> page.cover().id().equals(cover.id()))
                        .findFirst());
    }

    /** The description on a page, or nothing when its body is not one this build can decode. */
    public Optional<Description> description(StoredPage page) {
        PageCover cover = page.cover();
        return Body.CODEC
                .parse(JsonOps.INSTANCE, page.body())
                .result()
                .map(body -> new Description(body, cover.name(), cover.inventorName(), cover.inventorId(), cover.id()));
    }

    /** Adds the page of {@code description}; see {@link BookStore#add}. */
    public BookStore.Outcome add(Description description, int maxInventions, int maxPerPlayer, boolean freeInventor) {
        JsonObject body = Body.CODEC
                .encodeStart(JsonOps.INSTANCE, description.body())
                .getOrThrow()
                .getAsJsonObject();
        return store.add(new StoredPage(description.cover(), body), maxInventions, maxPerPlayer, freeInventor);
    }

    /** Removes the page named {@code name}. With no such page, nothing changes and the outcome is still DONE. */
    public BookStore.Outcome remove(String name) {
        return byName(name)
                .map(page -> store.remove(Set.of(page.cover().id())))
                .orElse(BookStore.Outcome.DONE);
    }
}
```

`Books.java`:

```java
package io.github.willrieske.spellcraft.inventing;

/**
 * Each running server's book. A store is made when its server starts (or at the first {@link #of} for it, if that
 * comes first), and the start reads the file, so a broken file is set aside, and a warning logged, then. A GameTest
 * server always gets a book in memory, because every Gradle run shares the {@code run/} folder and a test run must
 * never write into the dev game's book.
 *
 * <p>Inventing spec §8.1.
 */
@EventBusSubscriber(modid = Spellcraft.MODID)
public final class Books {
    /** The book's path under the game folder. */
    private static final String FILE = "spellcraft/book-of-inventions.json";

    private static final Map<MinecraftServer, Book> BOOKS = new ConcurrentHashMap<>();

    private Books() {}

    /** The book of {@code server}. */
    public static Book of(MinecraftServer server) {
        return BOOKS.computeIfAbsent(server, Books::open);
    }

    private static Book open(MinecraftServer server) {
        if (server instanceof GameTestServer) {
            return new Book(new MemoryBookStore());
        }
        return new Book(new FileBookStore(FMLPaths.GAMEDIR.get().resolve(FILE)));
    }

    /** Opens the book as the server starts, so a file that is not a book is set aside then, not at first use. */
    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        of(event.getServer()).snapshot();
    }

    /** Forgets a stopped server's book, so the next server reads the file anew. */
    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        BOOKS.remove(event.getServer());
    }
}
```

Imports to get right (the `net.minecraft.gametest.framework` and `net.neoforged.fml.startup` packages each hold a `GameTestServer`, and only the first is meant):

- `net.minecraft.gametest.framework.GameTestServer`, not `net.neoforged.fml.startup.GameTestServer`.
- `net.neoforged.fml.loading.FMLPaths` (`GAMEDIR`; first use in this repo, so confirm it compiles).
- `net.neoforged.neoforge.event.server.ServerStartedEvent` and `net.neoforged.neoforge.event.server.ServerStoppedEvent` (both have `getServer()`).
- `com.mojang.serialization.JsonOps` (in `Book`), `java.nio.ByteBuffer`, `java.nio.file.NoSuchFileException` and `java.nio.file.attribute.BasicFileAttributes` (in `FileBookStore`).

- [x] **Step 7: Run the tests and the build**

Run: `./gradlew spotlessApply build`
Expected: BUILD SUCCESSFUL. If `leavesAPageItCannotUnderstandUntouched` or `noticesAChangeOfSizeWithTheSameModifiedTime` fails, the store is wrong, not the test: the first means a body was decoded or re-shaped, the second that the change check looks at the time alone.

- [x] **Step 8: Commit**

```bash
git add src/main/java/io/github/willrieske/spellcraft/inventing src/test/java/io/github/willrieske/spellcraft/inventing
```

```bash
git commit -m "feat(inventing): add the book of inventions and its file and memory stores"
```

> **As built (`1db4bb4`):** diverged — when a broken file cannot be renamed aside the store keeps the last good book, reports `NOT_READ` and starts the 1-second back-off (the plan emptied the pages and retried on every read); `load` takes a `logBroken` flag so the "not a book" warning is logged once; the rename-retry test is `waitsAndRetriesTheRenameWhileAnotherProgramHoldsTheBook`, holds the file with a `FileInputStream`, is Windows-only (as is the new broken-file test) and asserts at least 50 ms elapsed; reason: task review (Opus) and the coordinator's ruling in line with spec §8.1.

---

### Task 7: The invention item

**Files:**

- Create: `inventing/PartReader.java`, `inventing/InventionStacks.java`, `inventing/InventionItem.java`
- Create: `gametest/InventingTestSupport.java`, `gametest/InventingCopyGameTests.java`
- Modify: `inventing/ModInventing.java` (the item), `gametest/SpellcraftGameTests.java` (register), `src/main/resources/assets/spellcraft/lang/en_us.json`

**Interfaces:**

- Consumes: `Description`, `Body`, `Part`, `Kind`, `InventionNumber`, `Prices.UNLIMITED`, `ModInventing.DESCRIPTION`.
- Produces:
  - `ModInventing.ITEMS` (`DeferredRegister.Items`), `ModInventing.INVENTION` (`DeferredItem<InventionItem>`, id `spellcraft:invention`).
  - `PartReader.DEFAULT_DURABILITY = 16`, `static boolean PartReader.isTool(ItemStack part)`, `static boolean PartReader.isFood(ItemStack part)`, `static double PartReader.start(ItemStack power, InventionNumber number)`, `static int PartReader.startDurability(ItemStack power)`.
  - `static Description InventionStacks.describe(Kind kind, ItemStack shape, ItemStack power, Map<InventionNumber, Integer> steps, int durability, String name, String inventorName, UUID inventorId, UUID pageId)`, `static ItemStack InventionStacks.copy(Description description)`, `static void InventionStacks.sync(ItemStack stack)`, `static boolean InventionStacks.isCopy(ItemStack stack)`, `public static Consumable InventionStacks.withABite(Consumable own)`.
  - `PartReader.HAND_DAMAGE = 1.0` and `PartReader.HAND_SPEED = 4.0` (package-private `static final double`), shared with `InventionStacks`.
  - `InventingTestSupport`: `LIAM` (`UUID`), `static Description describe(Kind kind, Item shape, Item power, Map<InventionNumber, Integer> steps, int durability, String name)`, `static ItemStack copy(Kind kind, Item shape, Item power, Map<InventionNumber, Integer> steps, int durability)`.

How a copy works (Inventing spec §4.1, §5.1–§5.4). A copy is one `spellcraft:invention` stack with a `Description`. `InventionStacks.sync` writes the vanilla data that makes it behave, all worked out from the description, and vanilla then does the rest: `ItemStack.postHurtEnemy` takes durability through the `WEAPON` component, `Item.mineBlock` through `TOOL`, and `Item.use` starts eating through `CONSUMABLE`. The one thing the item itself does is finish a bite without shrinking the stack. `sync` is also the repair: when a copy's description is unreadable in this world, `sync` leaves only the name, so the copy does nothing here; when it is readable again, `sync` puts everything back. The item calls `sync` once a second for a copy in a hand.

- [x] **Step 1: Write the test support and the failing GameTests**

`InventingTestSupport.java`:

```java
package io.github.willrieske.spellcraft.gametest;

/** Shared helpers of the Inventing Table's GameTests. */
public final class InventingTestSupport {
    /** A fixed inventor for descriptions made in tests. */
    public static final UUID LIAM = new UUID(0, 1);

    private InventingTestSupport() {}

    /** A description made from new items of {@code shape} and {@code power}, on a fresh page, by {@link #LIAM}. */
    public static Description describe(
            Kind kind, Item shape, Item power, Map<InventionNumber, Integer> steps, int durability, String name) {
        return InventionStacks.describe(
                kind, new ItemStack(shape), new ItemStack(power), steps, durability, name, "Liam", LIAM,
                UUID.randomUUID());
    }

    /** A copy named "Test" made from new items of {@code shape} and {@code power}. */
    public static ItemStack copy(
            Kind kind, Item shape, Item power, Map<InventionNumber, Integer> steps, int durability) {
        return InventionStacks.copy(describe(kind, shape, power, steps, durability, "Test"));
    }
}
```

`InventingCopyGameTests.java` (each `static void` below gets the When/should Javadoc shown, and one `SpellcraftGameTests.add` line in `registerAll` under the name in the comment before it):

```java
package io.github.willrieske.spellcraft.gametest;

/** GameTests for a copy of an invention: what it carries and how it acts. Inventing spec §4.1, §5.1 to §5.4. */
public final class InventingCopyGameTests {
    private static final int SWORD_DURABILITY = 2031;

    /** Recorded numbers that no part gives: what a rebalanced sword might have given when the page was made. */
    private static final Map<String, Double> REBALANCED =
            Map.of(InventionNumber.DAMAGE.id(), 99.0, InventionNumber.ATTACK_SPEED.id(), 3.0);

    private InventingCopyGameTests() {}

    static void registerAll() {
        SpellcraftGameTests.add(SHARED, "inventing_copy_melee_numbers", InventingCopyGameTests::meleeNumbers);
        SpellcraftGameTests.add(SHARED, "inventing_copy_melee_hit_takes_a_use", InventingCopyGameTests::hitTakesAUse);
        SpellcraftGameTests.add(SHARED, "inventing_copy_last_use_breaks", InventingCopyGameTests::lastUseBreaks);
        SpellcraftGameTests.add(SHARED, "inventing_copy_unlimited_never_wears", InventingCopyGameTests::unlimited);
        SpellcraftGameTests.add(SHARED, "inventing_copy_creative_uses_none", InventingCopyGameTests::creativeUsesNone);
        SpellcraftGameTests.add(SHARED, "inventing_copy_tool_mines", InventingCopyGameTests::toolMines);
        SpellcraftGameTests.add(
                SHARED, "inventing_copy_tool_sword_block_rate", InventingCopyGameTests::toolSwordBlockRate);
        SpellcraftGameTests.add(
                SHARED, "inventing_copy_last_use_breaks_tool", InventingCopyGameTests::lastUseBreaksTool);
        SpellcraftGameTests.add(SHARED, "inventing_copy_food_bite", InventingCopyGameTests::foodBite);
        SpellcraftGameTests.add(SHARED, "inventing_copy_food_after_effects", InventingCopyGameTests::foodAfterEffects);
        SpellcraftGameTests.add(
                SHARED, "inventing_copy_last_use_breaks_food", InventingCopyGameTests::lastUseBreaksFood);
        SpellcraftGameTests.add(
                SHARED, "inventing_copy_instant_food_gets_a_bite", InventingCopyGameTests::instantFoodGetsABite);
        SpellcraftGameTests.add(SHARED, "inventing_copy_blank_does_nothing", InventingCopyGameTests::blank);
        SpellcraftGameTests.add(SHARED, "inventing_copy_uses_recorded_numbers", InventingCopyGameTests::recorded);
        SpellcraftGameTests.add(
                SHARED, "inventing_copy_equal_when_part_rebalanced", InventingCopyGameTests::equalWhenPartRebalanced);
        SpellcraftGameTests.add(
                SHARED, "inventing_copy_unreadable_is_blank_here", InventingCopyGameTests::unreadableIsBlankHere);
        SpellcraftGameTests.add(SHARED, "inventing_copy_sync_repairs", InventingCopyGameTests::syncRepairs);
        SpellcraftGameTests.add(
                SHARED, "inventing_copy_sync_writes_only_what_differs", InventingCopyGameTests::syncSkipsWhatMatches);
        SpellcraftGameTests.add(SHARED, "inventing_copy_repaired_in_hand", 60, 0, InventingCopyGameTests::inHand);
        SpellcraftGameTests.add(SHARED, "inventing_part_keeps_type_and_potion", InventingCopyGameTests::partOf);
        SpellcraftGameTests.add(SHARED, "inventing_copy_refuses_enchanting", InventingCopyGameTests::notEnchantable);
    }

    private static double attribute(ItemStack stack, Holder<Attribute> attribute, double base) {
        return stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY)
                .compute(attribute, base, EquipmentSlot.MAINHAND);
    }

    /**
     * When a melee copy is made from a netherite sword with one damage step and two attack speed steps, it should hit
     * for 10 at an attack speed of 2.4, carry the name, and have the sword's durability.
     *
     * <p>Method under test: {@link InventionStacks#copy(Description)}
     */
    static void meleeNumbers(GameTestHelper helper) {
        // Arrange & Act
        ItemStack copy = InventingTestSupport.copy(
                Kind.MELEE,
                Items.STICK,
                Items.NETHERITE_SWORD,
                Map.of(InventionNumber.DAMAGE, 1, InventionNumber.ATTACK_SPEED, 2),
                SWORD_DURABILITY);

        // Assert
        helper.assertValueEqual(attribute(copy, Attributes.ATTACK_DAMAGE, 1.0), 10.0, "damage");
        // The sword's modifier is the float -2.4F, so the sum is 2.39999986 in double: 1e-6 is the right width.
        helper.assertTrue(Math.abs(attribute(copy, Attributes.ATTACK_SPEED, 4.0) - 2.4) < 1e-6, "attack speed 2.4");
        helper.assertValueEqual(copy.getHoverName().getString(), "Test", "name");
        helper.assertValueEqual(copy.getMaxDamage(), SWORD_DURABILITY, "durability");
        helper.assertValueEqual(copy.getDamageValue(), 0, "starts with every use left");
        helper.assertValueEqual(copy.getMaxStackSize(), 1, "one to a stack");
        helper.succeed();
    }

    /**
     * When a survival player hits a mob with a melee copy, the copy should lose exactly one use.
     *
     * <p>Method under test: {@link ItemStack#postHurtEnemy}, through the copy's weapon data
     */
    static void hitTakesAUse(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        ItemStack copy = InventingTestSupport.copy(Kind.MELEE, Items.STICK, Items.NETHERITE_SWORD, Map.of(), 100);
        GameTestSupport.hold(player, copy);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 1, 1));

        // Act
        copy.postHurtEnemy(zombie, player);

        // Assert
        helper.assertValueEqual(copy.getDamageValue(), 1, "one use taken");
        helper.succeed();
    }

    /**
     * When a copy with one use left is used, it should break.
     *
     * <p>Method under test: {@link ItemStack#postHurtEnemy}, through the copy's weapon data
     */
    static void lastUseBreaks(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        ItemStack copy = InventingTestSupport.copy(Kind.MELEE, Items.STICK, Items.NETHERITE_SWORD, Map.of(), 1);
        GameTestSupport.hold(player, copy);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 1, 1));

        // Act
        copy.postHurtEnemy(zombie, player);

        // Assert
        helper.assertTrue(copy.isEmpty(), "the copy broke");
        helper.succeed();
    }

    /**
     * When an unlimited copy is used, it should be unbreakable, have no durability bar and lose nothing.
     *
     * <p>Method under test: {@link InventionStacks#copy(Description)}
     */
    static void unlimited(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        ItemStack copy =
                InventingTestSupport.copy(Kind.MELEE, Items.STICK, Items.NETHERITE_SWORD, Map.of(), Prices.UNLIMITED);
        GameTestSupport.hold(player, copy);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 1, 1));

        // Act
        copy.postHurtEnemy(zombie, player);

        // Assert
        helper.assertTrue(copy.has(DataComponents.UNBREAKABLE), "unbreakable");
        helper.assertFalse(copy.has(DataComponents.MAX_DAMAGE), "no durability bar");
        helper.assertFalse(copy.isDamageableItem(), "never wears");
        helper.assertFalse(copy.isEmpty(), "still there");
        helper.succeed();
    }

    /**
     * When a creative player uses a copy, it should lose no use.
     *
     * <p>Method under test: {@link ItemStack#postHurtEnemy}, through the copy's weapon data
     */
    static void creativeUsesNone(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.CREATIVE);
        ItemStack copy = InventingTestSupport.copy(Kind.MELEE, Items.STICK, Items.NETHERITE_SWORD, Map.of(), 100);
        GameTestSupport.hold(player, copy);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 1, 1));

        // Act
        copy.postHurtEnemy(zombie, player);

        // Assert
        helper.assertValueEqual(copy.getDamageValue(), 0, "no use taken");
        helper.succeed();
    }

    /**
     * When a tool copy is made from an iron pickaxe with four mining speed steps, it should mine stone twice as fast
     * as the pickaxe, drop what stone drops, keep the pickaxe's damage and attack speed, and lose one use for a block
     * and one for a hit (the pickaxe's own hit takes 2).
     *
     * <p>Method under test: {@link InventionStacks#copy(Description)}
     */
    static void toolMines(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        ItemStack pickaxe = new ItemStack(Items.IRON_PICKAXE);
        ItemStack copy = InventingTestSupport.copy(
                Kind.TOOL, Items.STICK, Items.IRON_PICKAXE, Map.of(InventionNumber.MINING_SPEED, 4), 250);
        GameTestSupport.hold(player, copy);
        BlockState stone = Blocks.STONE.defaultBlockState();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.STONE);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(2, 1, 1));

        // Act
        copy.mineBlock(helper.getLevel(), stone, pos, player);
        copy.postHurtEnemy(zombie, player);

        // Assert
        helper.assertValueEqual(copy.getDestroySpeed(stone), pickaxe.getDestroySpeed(stone) * 2.0F, "mining speed");
        helper.assertTrue(copy.isCorrectToolForDrops(stone), "drops what stone drops");
        helper.assertFalse(copy.isCorrectToolForDrops(Blocks.OBSIDIAN.defaultBlockState()), "not obsidian");
        helper.assertValueEqual(
                attribute(copy, Attributes.ATTACK_DAMAGE, 1.0),
                attribute(pickaxe, Attributes.ATTACK_DAMAGE, 1.0),
                "the pickaxe's damage");
        helper.assertValueEqual(
                attribute(copy, Attributes.ATTACK_SPEED, 4.0),
                attribute(pickaxe, Attributes.ATTACK_SPEED, 4.0),
                "the pickaxe's attack speed");
        helper.assertValueEqual(copy.getDamageValue(), 2, "one use for the block, one for the hit");
        helper.succeed();
    }

    /**
     * When a tool copy is made from a netherite sword with a mining speed step and mines cobweb, it should lose one
     * use (a sword's own rate is 2) and have a finite mining speed, though the sword's cobweb rule is the largest
     * float.
     *
     * <p>Method under test: {@link InventionStacks#copy(Description)}
     */
    static void toolSwordBlockRate(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        ItemStack copy = InventingTestSupport.copy(
                Kind.TOOL, Items.STICK, Items.NETHERITE_SWORD, Map.of(InventionNumber.MINING_SPEED, 4), 100);
        GameTestSupport.hold(player, copy);
        BlockState cobweb = Blocks.COBWEB.defaultBlockState();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.COBWEB);

        // Act
        copy.mineBlock(helper.getLevel(), cobweb, pos, player);

        // Assert
        helper.assertValueEqual(copy.getDamageValue(), 1, "one use per block, not the sword's own 2");
        helper.assertTrue(Float.isFinite(copy.getDestroySpeed(cobweb)), "a finite mining speed");
        helper.succeed();
    }

    /**
     * When a tool copy with one use left mines a block, it should break.
     *
     * <p>Method under test: {@link ItemStack#mineBlock}, through the copy's tool data
     */
    static void lastUseBreaksTool(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        ItemStack copy = InventingTestSupport.copy(Kind.TOOL, Items.STICK, Items.IRON_PICKAXE, Map.of(), 1);
        GameTestSupport.hold(player, copy);
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.STONE);

        // Act
        copy.mineBlock(helper.getLevel(), Blocks.STONE.defaultBlockState(), pos, player);

        // Assert
        helper.assertTrue(copy.isEmpty(), "the copy broke");
        helper.succeed();
    }

    /**
     * When a hungry survival player finishes a bite of a food copy made from bread with one hunger step, the copy
     * should feed 6 (5 plus a quarter, rounded), stay in the hand whole and lose one use.
     *
     * <p>Method under test: {@link InventionItem#finishUsingItem}
     */
    static void foodBite(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        player.getFoodData().setFoodLevel(10);
        ItemStack copy =
                InventingTestSupport.copy(Kind.FOOD, Items.STICK, Items.BREAD, Map.of(InventionNumber.HUNGER, 1), 16);
        GameTestSupport.hold(player, copy);

        // Act
        ItemStack after = copy.finishUsingItem(helper.getLevel(), player);

        // Assert
        helper.assertValueEqual(copy.get(DataComponents.FOOD).nutrition(), 6, "hunger rounded");
        helper.assertValueEqual(
                copy.get(DataComponents.FOOD).saturation(),
                Items.BREAD.components().get(DataComponents.FOOD).saturation(),
                "saturation kept at 0 steps");
        helper.assertValueEqual(player.getFoodData().getFoodLevel(), 16, "fed 6");
        helper.assertTrue(after == copy, "the same stack comes back");
        helper.assertValueEqual(copy.getCount(), 1, "still whole");
        helper.assertValueEqual(copy.getDamageValue(), 1, "one use per bite");
        helper.succeed();
    }

    /**
     * When a food copy made from a golden apple is eaten, the eater should get the apple's after-effects, and the
     * copy should stay always-edible.
     *
     * <p>Method under test: {@link InventionItem#finishUsingItem}
     */
    static void foodAfterEffects(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        ItemStack copy = InventingTestSupport.copy(Kind.FOOD, Items.STICK, Items.GOLDEN_APPLE, Map.of(), 16);
        GameTestSupport.hold(player, copy);

        // Act
        copy.finishUsingItem(helper.getLevel(), player);

        // Assert
        helper.assertTrue(player.hasEffect(MobEffects.REGENERATION), "regeneration");
        helper.assertTrue(player.hasEffect(MobEffects.ABSORPTION), "absorption");
        helper.assertTrue(copy.get(DataComponents.FOOD).canAlwaysEat(), "a golden apple stays always-edible");
        helper.succeed();
    }

    /**
     * When a food copy with one use left is eaten, the bite should empty the copy and still feed.
     *
     * <p>Method under test: {@link InventionItem#finishUsingItem}
     */
    static void lastUseBreaksFood(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        player.getFoodData().setFoodLevel(10);
        ItemStack copy = InventingTestSupport.copy(Kind.FOOD, Items.STICK, Items.BREAD, Map.of(), 1);
        GameTestSupport.hold(player, copy);

        // Act
        copy.finishUsingItem(helper.getLevel(), player);

        // Assert
        helper.assertTrue(copy.isEmpty(), "the copy broke");
        helper.assertTrue(player.getFoodData().getFoodLevel() > 10, "the last bite still fed");
        helper.succeed();
    }

    /**
     * When a power part's eating time is zero, the copy's should be one tick, so that eating goes through the
     * item's own bite and not through the shrinking vanilla uses for an instant meal; any other time stays as it is.
     *
     * <p>Method under test: {@link InventionStacks#withABite(Consumable)}
     */
    static void instantFoodGetsABite(GameTestHelper helper) {
        // Arrange
        Consumable usual = Consumables.DEFAULT_FOOD;
        Consumable instant = new Consumable(
                0.0F, usual.animation(), usual.sound(), usual.hasConsumeParticles(), usual.onConsumeEffects());

        // Act & Assert
        helper.assertValueEqual(InventionStacks.withABite(instant).consumeTicks(), 1, "one tick, not none");
        helper.assertValueEqual(InventionStacks.withABite(usual), usual, "a usual time is kept");
        helper.succeed();
    }

    /**
     * When an invention item has no description, it should be named by the blank invention's key and carry nothing
     * that acts.
     *
     * <p>Method under test: {@link InventionStacks#sync(ItemStack)}
     */
    static void blank(GameTestHelper helper) {
        // Arrange
        ItemStack blank = new ItemStack(ModInventing.INVENTION.get());

        // Act
        InventionStacks.sync(blank);

        // Assert
        helper.assertTrue(
                blank.getItemName().getContents() instanceof TranslatableContents c
                        && c.getKey().equals("item.spellcraft.invention"),
                "named by the blank key");
        helper.assertFalse(blank.has(DataComponents.WEAPON), "no weapon data");
        helper.assertFalse(blank.has(DataComponents.TOOL), "no tool data");
        helper.assertFalse(blank.has(DataComponents.FOOD), "no food data");
        helper.assertFalse(blank.isDamageableItem(), "no durability");
        helper.succeed();
    }

    /**
     * When a description records a damage of 99, a copy should hit for 99 whatever its power part gives today, so
     * every copy of one invention is the same.
     *
     * <p>Method under test: {@link InventionStacks#copy(Description)}
     */
    static void recorded(GameTestHelper helper) {
        // Arrange
        Description made = InventingTestSupport.describe(
                Kind.MELEE, Items.STICK, Items.NETHERITE_SWORD, Map.of(), SWORD_DURABILITY, "Old");

        // Act
        ItemStack copy = InventionStacks.copy(withValues(made, REBALANCED));

        // Assert
        helper.assertValueEqual(attribute(copy, Attributes.ATTACK_DAMAGE, 1.0), 99.0, "recorded damage");
        helper.assertValueEqual(attribute(copy, Attributes.ATTACK_SPEED, 4.0), 3.0, "recorded attack speed");
        helper.succeed();
    }

    /**
     * When two copies are made from one description, they should be the same item with the same components, whatever
     * the power part gives today; a description that records other numbers gives a copy that differs, so the numbers
     * a copy carries come from the description alone. This is Inventing spec §4.1 ("every copy of it is built from
     * the recorded values") and §13.2 ("two copies of one page are equal"); a copy is a pure function of its
     * description.
     *
     * <p>Method under test: {@link InventionStacks#copy(Description)}
     */
    static void equalWhenPartRebalanced(GameTestHelper helper) {
        // Arrange
        Description made = InventingTestSupport.describe(
                Kind.MELEE, Items.STICK, Items.NETHERITE_SWORD, Map.of(), SWORD_DURABILITY, "Twin");

        // Act
        ItemStack first = InventionStacks.copy(made);
        ItemStack second = InventionStacks.copy(made);
        ItemStack rebalanced = InventionStacks.copy(withValues(made, REBALANCED));

        // Assert
        helper.assertTrue(ItemStack.isSameItemSameComponents(first, second), "copies of one description are equal");
        helper.assertFalse(ItemStack.isSameItemSameComponents(first, rebalanced), "other recorded numbers differ");
        helper.assertValueEqual(attribute(rebalanced, Attributes.ATTACK_DAMAGE, 1.0), 99.0, "the recorded damage");
        helper.succeed();
    }

    /**
     * When a readable copy's description becomes unreadable here (an unknown shape item, power item or potion, an
     * unknown kind, a newer format, or an enchantment, which step 1a knows none of), sync should leave only the name,
     * the wear and the description, which should survive a save and a load; when the good description is back, sync
     * should put the weapon data back. This is Inventing spec §4.1.
     *
     * <p>Method under test: {@link InventionStacks#sync(ItemStack)}
     */
    static void unreadableIsBlankHere(GameTestHelper helper) {
        // Arrange
        Description good = InventingTestSupport.describe(
                Kind.MELEE, Items.STICK, Items.NETHERITE_SWORD, Map.of(), SWORD_DURABILITY, "Moonhat");
        Body body = good.body();
        Part gonePart = new Part(Identifier.parse("gone:thing"), Optional.empty());
        Map<String, Body> variants = new LinkedHashMap<>();
        variants.put("unknown shape item", brokenBody(body, body.format(), body.kind(), gonePart, body.power()));
        variants.put("unknown power item", brokenBody(body, body.format(), body.kind(), body.shape(), gonePart));
        variants.put(
                "unknown potion",
                brokenBody(
                        body,
                        body.format(),
                        body.kind(),
                        body.shape(),
                        new Part(body.power().item(), Optional.of(Identifier.parse("gone:brew")))));
        variants.put("unknown kind", brokenBody(body, body.format(), "hat", body.shape(), body.power()));
        variants.put(
                "newer format", brokenBody(body, body.format() + 1, body.kind(), body.shape(), body.power()));
        variants.put(
                "enchantments",
                new Body(
                        body.format(),
                        body.kind(),
                        body.shape(),
                        body.power(),
                        body.steps(),
                        body.values(),
                        body.startDurability(),
                        body.durability(),
                        Map.of(Identifier.withDefaultNamespace("sharpness"), 1)));

        variants.forEach((label, broken) -> {
            ItemStack copy = InventionStacks.copy(good);
            copy.setDamageValue(3);
            Description unreadable =
                    new Description(broken, good.name(), good.inventorName(), good.inventorId(), good.pageId());

            // Act
            copy.set(ModInventing.DESCRIPTION, unreadable);
            InventionStacks.sync(copy);
            ItemStack loaded = saveAndLoad(helper, copy);

            // Assert
            helper.assertFalse(copy.has(DataComponents.WEAPON), label + ": no weapon data");
            helper.assertFalse(copy.has(DataComponents.ATTRIBUTE_MODIFIERS), label + ": no attribute modifiers");
            helper.assertFalse(copy.has(DataComponents.MAX_DAMAGE), label + ": no durability");
            helper.assertValueEqual(copy.getOrDefault(DataComponents.DAMAGE, 0), 3, label + ": wear kept");
            helper.assertValueEqual(copy.getHoverName().getString(), "Moonhat", label + ": name kept");
            helper.assertValueEqual(loaded.get(ModInventing.DESCRIPTION), unreadable, label + ": description kept");
            helper.assertFalse(loaded.has(DataComponents.WEAPON), label + ": still no weapon data after a load");

            // Act again: the world knows everything again
            copy.set(ModInventing.DESCRIPTION, good);
            InventionStacks.sync(copy);

            // Assert again
            helper.assertTrue(copy.has(DataComponents.WEAPON), label + ": weapon data back");
            helper.assertValueEqual(copy.getMaxDamage(), SWORD_DURABILITY, label + ": durability back");
            helper.assertValueEqual(copy.getDamageValue(), 3, label + ": wear kept through both");
        });
        helper.succeed();
    }

    /**
     * When a tool copy, a sword's tool copy and a food copy are saved and loaded, then synced, sync should change
     * nothing: a held copy that is in line with its description is not rewritten every second. The sword's cobweb rule
     * holds its blocks in a direct set, which is the likeliest to compare unequal after a load.
     *
     * <p>Method under test: {@link InventionStacks#sync(ItemStack)}
     */
    static void syncSkipsWhatMatches(GameTestHelper helper) {
        // Arrange
        List<ItemStack> copies = List.of(
                InventingTestSupport.copy(Kind.TOOL, Items.STICK, Items.IRON_PICKAXE, Map.of(), 250),
                InventingTestSupport.copy(
                        Kind.TOOL, Items.STICK, Items.NETHERITE_SWORD, Map.of(InventionNumber.MINING_SPEED, 2), 100),
                InventingTestSupport.copy(Kind.FOOD, Items.STICK, Items.BREAD, Map.of(), 16));

        for (ItemStack copy : copies) {
            ItemStack loaded = saveAndLoad(helper, copy);
            DataComponentPatch before = loaded.getComponentsPatch();

            // Act
            InventionStacks.sync(loaded);

            // Assert
            helper.assertValueEqual(loaded.getComponentsPatch(), before, "sync wrote nothing to a copy in line");
        }
        helper.succeed();
    }

    private static Body brokenBody(Body body, int format, String kind, Part shape, Part power) {
        return new Body(
                format,
                kind,
                shape,
                power,
                body.steps(),
                body.values(),
                body.startDurability(),
                body.durability(),
                body.enchantments());
    }

    private static Description withValues(Description description, Map<String, Double> values) {
        Body body = description.body();
        Body changed = new Body(
                body.format(),
                body.kind(),
                body.shape(),
                body.power(),
                body.steps(),
                values,
                body.startDurability(),
                body.durability(),
                body.enchantments());
        return new Description(
                changed,
                description.name(),
                description.inventorName(),
                description.inventorId(),
                description.pageId());
    }

    private static ItemStack saveAndLoad(GameTestHelper helper, ItemStack stack) {
        RegistryOps<Tag> ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        Tag saved = ItemStack.CODEC.encodeStart(ops, stack).getOrThrow();
        return ItemStack.CODEC.parse(ops, saved).getOrThrow();
    }

    /**
     * When a tool copy has lost its tool data and has been used three times, sync should put the tool data back and
     * leave the wear as it was.
     *
     * <p>Method under test: {@link InventionStacks#sync(ItemStack)}
     */
    static void syncRepairs(GameTestHelper helper) {
        // Arrange
        ItemStack copy = InventingTestSupport.copy(Kind.TOOL, Items.STICK, Items.IRON_PICKAXE, Map.of(), 250);
        Tool tool = copy.get(DataComponents.TOOL);
        copy.remove(DataComponents.TOOL);
        copy.setDamageValue(3);

        // Act
        InventionStacks.sync(copy);

        // Assert
        helper.assertValueEqual(copy.get(DataComponents.TOOL), tool, "tool data back");
        helper.assertValueEqual(copy.getDamageValue(), 3, "wear untouched");
        helper.succeed();
    }

    /**
     * When a tool copy that lost its tool data and a food copy that lost its food data are in a player's hand, the
     * item should put the data back within a second and leave the wear (3 uses) as it was.
     *
     * <p>Method under test: {@link InventionItem#inventoryTick}
     */
    static void inHand(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        ItemStack tool = InventingTestSupport.copy(Kind.TOOL, Items.STICK, Items.IRON_PICKAXE, Map.of(), 250);
        ItemStack food = InventingTestSupport.copy(Kind.FOOD, Items.STICK, Items.BREAD, Map.of(), 16);
        tool.remove(DataComponents.TOOL);
        food.remove(DataComponents.FOOD);
        tool.setDamageValue(3);
        food.setDamageValue(3);
        GameTestSupport.hold(player, tool);

        // Act & Assert: a mock player is never ticked, so the item's tick is called by hand each game tick
        helper.succeedWhen(() -> {
            tool.getItem().inventoryTick(tool, helper.getLevel(), player, EquipmentSlot.MAINHAND);
            food.getItem().inventoryTick(food, helper.getLevel(), player, EquipmentSlot.OFFHAND);
            helper.assertTrue(tool.has(DataComponents.TOOL), "tool data back");
            helper.assertTrue(food.has(DataComponents.FOOD), "food data back");
            helper.assertValueEqual(tool.getDamageValue(), 3, "tool wear unchanged");
            helper.assertValueEqual(food.getDamageValue(), 3, "food wear unchanged");
        });
    }

    /**
     * When a worn, renamed, enchanted sword and a new one are recorded as parts, they should be the same part; a
     * potion should keep its named potion.
     *
     * <p>Method under test: {@link Part#of(ItemStack)}
     */
    static void partOf(GameTestHelper helper) {
        // Arrange
        ItemStack used = new ItemStack(Items.NETHERITE_SWORD);
        used.setDamageValue(500);
        used.set(DataComponents.CUSTOM_NAME, Component.literal("Old Faithful"));
        used.enchant(
                helper.getLevel()
                        .registryAccess()
                        .lookupOrThrow(Registries.ENCHANTMENT)
                        .getOrThrow(Enchantments.SHARPNESS),
                5);
        ItemStack potion = new ItemStack(Items.POTION);
        potion.set(DataComponents.POTION_CONTENTS, new PotionContents(Potions.HEALING));

        // Act & Assert
        helper.assertValueEqual(Part.of(used), Part.of(new ItemStack(Items.NETHERITE_SWORD)), "only the type");
        helper.assertValueEqual(
                Part.of(potion).potion(), Optional.of(Identifier.withDefaultNamespace("healing")), "the potion");
        helper.assertTrue(
                Part.of(potion).stack().orElseThrow().get(DataComponents.POTION_CONTENTS).is(Potions.HEALING),
                "and back");
        helper.succeed();
    }

    /**
     * When a copy is offered to the enchanting table's test and to an enchantment's own, both should refuse it.
     *
     * <p>Method under test: {@link ItemStack#isEnchantable()} and {@code supportsEnchantment}, on a copy
     */
    static void notEnchantable(GameTestHelper helper) {
        // Arrange
        ItemStack copy = InventingTestSupport.copy(Kind.MELEE, Items.STICK, Items.NETHERITE_SWORD, Map.of(), 100);
        Holder<Enchantment> sharpness = helper.getLevel()
                .registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.SHARPNESS);

        // Act & Assert
        helper.assertTrue(new ItemStack(Items.IRON_SWORD).isEnchantable(), "control: an iron sword can be enchanted");
        helper.assertTrue(
                new ItemStack(Items.IRON_SWORD).supportsEnchantment(sharpness),
                "control: Sharpness fits an iron sword");
        helper.assertFalse(copy.isEnchantable(), "the enchanting table refuses it");
        helper.assertFalse(copy.supportsEnchantment(sharpness), "/enchant refuses it");
        helper.succeed();
    }
}
```

Check these names against the sources as you write the tests, and use what the sources say: `GameTestHelper.spawnWithNoFreeWill`, `HolderLookup.Provider.createSerializationContext`, `PotionContents.is(Holder<Potion>)`, `FoodData.setFoodLevel` / `getFoodLevel`, `GameTestHelper.succeedWhen`. `GameTestSupport.hold(player, stack)` already exists. `helper.assertTrue(after == copy, ...)` compares two `ItemStack` references on purpose (it asserts the very same stack comes back).

Add `InventingCopyGameTests.registerAll();` at the end of `SpellcraftGameTests`'s static block.

- [x] **Step 2: Run them to see them fail**

Run: `./gradlew compileJava`
Expected: FAIL (compilation: `InventionStacks`, `PartReader`, `InventionItem`, `ModInventing.INVENTION` do not exist).

- [x] **Step 3: Write `PartReader`**

```java
package io.github.willrieske.spellcraft.inventing;

/**
 * Where an invention's numbers start: read from the power part's item type, never from the stack in the slot, so a
 * worn or enchanted part gives what a new one does.
 *
 * <p>Inventing spec §3.2, §3.3, §3.4.
 */
public final class PartReader {
    /** The starting durability when the power part has none. */
    public static final int DEFAULT_DURABILITY = 16;

    /** A bare hand's attack damage: what the attribute modifiers are added to. */
    static final double HAND_DAMAGE = 1.0;

    /** A bare hand's attack speed: what the attribute modifiers are added to. */
    static final double HAND_SPEED = 4.0;

    /** A trident's throw: where shot speed starts. */
    private static final double SHOT_SPEED = 2.5;

    private PartReader() {}

    /** Whether a part has Minecraft's tool data, as a tool invention's power part must. */
    public static boolean isTool(ItemStack part) {
        return part.getItem().components().has(DataComponents.TOOL);
    }

    /** Whether a part has Minecraft's food data, as a food invention's power part must. */
    public static boolean isFood(ItemStack part) {
        return part.getItem().components().has(DataComponents.FOOD);
    }

    /** The value {@code number} starts at for this power part. */
    public static double start(ItemStack power, InventionNumber number) {
        DataComponentMap prototype = power.getItem().components();
        ItemAttributeModifiers modifiers =
                prototype.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        FoodProperties food = prototype.get(DataComponents.FOOD);
        return switch (number) {
            case DAMAGE -> modifiers.compute(Attributes.ATTACK_DAMAGE, HAND_DAMAGE, EquipmentSlot.MAINHAND);
            case ATTACK_SPEED -> modifiers.compute(Attributes.ATTACK_SPEED, HAND_SPEED, EquipmentSlot.MAINHAND);
            case SHOT_SPEED -> SHOT_SPEED;
            case MINING_SPEED -> 1.0;
            case HUNGER -> food == null ? 0.0 : food.nutrition();
            case SATURATION -> food == null ? 0.0 : food.saturation();
        };
    }

    /** The durability an invention starts at: the power part's own, or {@link #DEFAULT_DURABILITY}. */
    public static int startDurability(ItemStack power) {
        return power.getItem().components().getOrDefault(DataComponents.MAX_DAMAGE, DEFAULT_DURABILITY);
    }
}
```

- [x] **Step 4: Write `InventionStacks`**

```java
package io.github.willrieske.spellcraft.inventing;

/**
 * Turns a description into a copy, and keeps a copy's vanilla data in line with its description. The description is
 * the one source of truth; the vanilla data only makes the game act on it.
 *
 * <p>Inventing spec §4.1.
 */
public final class InventionStacks {
    /** Every vanilla component {@link #sync} owns. A copy's wear ({@code DAMAGE}) is never touched. */
    private static final List<DataComponentType<?>> DERIVED = List.of(
            DataComponents.ITEM_NAME,
            DataComponents.MAX_DAMAGE,
            DataComponents.UNBREAKABLE,
            DataComponents.ATTRIBUTE_MODIFIERS,
            DataComponents.WEAPON,
            DataComponents.TOOL,
            DataComponents.FOOD,
            DataComponents.CONSUMABLE);

    /** The whole hunger bar. */
    private static final int MAX_HUNGER = 20;

    private static final Logger LOGGER = LogUtils.getLogger();

    /** The pages whose copies were already logged as unreadable in this run of the game. */
    private static final Set<UUID> UNREADABLE = ConcurrentHashMap.newKeySet();

    private InventionStacks() {}

    /** Whether a stack is an invention item, with or without a description. */
    public static boolean isCopy(ItemStack stack) {
        return stack.is(ModInventing.INVENTION.get());
    }

    /**
     * The description of an invention made now from these two parts: the numbers each step count comes to today are
     * written down, with the starting durability, so every later copy is built from them and not from the parts.
     */
    public static Description describe(
            Kind kind,
            ItemStack shape,
            ItemStack power,
            Map<InventionNumber, Integer> steps,
            int durability,
            String name,
            String inventorName,
            UUID inventorId,
            UUID pageId) {
        Map<String, Integer> stepsById = new TreeMap<>();
        Map<String, Double> values = new TreeMap<>();
        for (InventionNumber number : kind.numbers()) {
            int taken = steps.getOrDefault(number, 0);
            stepsById.put(number.id(), taken);
            values.put(number.id(), number.value(PartReader.start(power, number), taken));
        }
        Body body = new Body(
                Body.FORMAT,
                kind.id(),
                Part.of(shape),
                Part.of(power),
                stepsById,
                values,
                PartReader.startDurability(power),
                durability,
                Map.of());
        return new Description(body, name, inventorName, inventorId, pageId);
    }

    /** One new copy of the invention {@code description} defines. */
    public static ItemStack copy(Description description) {
        ItemStack stack = new ItemStack(ModInventing.INVENTION.get());
        stack.set(ModInventing.DESCRIPTION, description);
        sync(stack);
        return stack;
    }

    /**
     * Makes a copy's vanilla data what its description builds, writing only what differs. A copy with no description
     * is left alone. A copy whose description is unreadable in this world keeps its name and loses everything that
     * acts, so it does nothing here; the description itself stays on the stack untouched, and when it is readable
     * again this puts everything back.
     */
    public static void sync(ItemStack stack) {
        Description description = stack.get(ModInventing.DESCRIPTION);
        if (description == null) {
            return;
        }
        ItemStack wanted = new ItemStack(stack.getItem());
        wanted.set(DataComponents.ITEM_NAME, Component.literal(description.name()));
        Optional<Description.Readable> readable = description.read();
        if (readable.isPresent()) {
            derive(wanted, description.body(), readable.get());
        } else if (UNREADABLE.add(description.pageId())) {
            // Once for each invention, not once a second for each copy (Inventing spec §11).
            LOGGER.warn(
                    "The invention {} names something this world does not have; its copies do nothing here",
                    description.name());
        }
        for (DataComponentType<?> type : DERIVED) {
            match(type, wanted, stack);
        }
        if (stack.has(DataComponents.MAX_DAMAGE) && !stack.has(DataComponents.DAMAGE)) {
            stack.set(DataComponents.DAMAGE, 0);
        }
    }

    private static <T> void match(DataComponentType<T> type, ItemStack wanted, ItemStack stack) {
        T value = wanted.get(type);
        if (Objects.equals(stack.get(type), value)) {
            return;
        }
        if (value == null) {
            stack.remove(type);
        } else {
            stack.set(type, value);
        }
    }

    /** Writes onto {@code wanted} everything a readable description builds. Inventing spec §4.1's table. */
    private static void derive(ItemStack wanted, Body body, Description.Readable readable) {
        if (body.unlimited()) {
            wanted.set(DataComponents.UNBREAKABLE, Unit.INSTANCE);
        } else {
            wanted.set(DataComponents.MAX_DAMAGE, Math.max(1, body.durability()));
        }
        DataComponentMap power = readable.power().getItem().components();
        switch (readable.kind()) {
            case MELEE -> {
                wanted.set(
                        DataComponents.ATTRIBUTE_MODIFIERS,
                        attack(body.value(InventionNumber.DAMAGE), body.value(InventionNumber.ATTACK_SPEED)));
                wanted.set(DataComponents.WEAPON, weapon(power));
            }
            case TOOL -> {
                wanted.set(
                        DataComponents.ATTRIBUTE_MODIFIERS,
                        attack(
                                body.value(InventionNumber.DAMAGE),
                                PartReader.start(readable.power(), InventionNumber.ATTACK_SPEED)));
                wanted.set(DataComponents.WEAPON, weapon(power));
                Tool own = power.get(DataComponents.TOOL);
                if (own != null) {
                    wanted.set(DataComponents.TOOL, faster(own, (float) body.value(InventionNumber.MINING_SPEED)));
                }
            }
            case FOOD -> {
                FoodProperties own = power.get(DataComponents.FOOD);
                int hunger = Math.clamp(Math.round(body.value(InventionNumber.HUNGER)), 0, MAX_HUNGER);
                wanted.set(
                        DataComponents.FOOD,
                        new FoodProperties(
                                hunger,
                                (float) body.value(InventionNumber.SATURATION),
                                own != null && own.canAlwaysEat()));
                wanted.set(
                        DataComponents.CONSUMABLE,
                        withABite(power.getOrDefault(DataComponents.CONSUMABLE, Consumables.DEFAULT_FOOD)));
            }
            case THROWN, RANGED -> {
                // Built in step 1c.
            }
        }
    }

    /** Main-hand modifiers that make a hit do {@code damage} at {@code speed}. */
    private static ItemAttributeModifiers attack(double damage, double speed) {
        return ItemAttributeModifiers.builder()
                .add(
                        Attributes.ATTACK_DAMAGE,
                        new AttributeModifier(
                                Item.BASE_ATTACK_DAMAGE_ID,
                                damage - PartReader.HAND_DAMAGE,
                                AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(
                        Attributes.ATTACK_SPEED,
                        new AttributeModifier(
                                Item.BASE_ATTACK_SPEED_ID,
                                speed - PartReader.HAND_SPEED,
                                AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .build();
    }

    /** Weapon data that takes 1 durability per hit and keeps the power part's shield-disabling time. */
    private static Weapon weapon(DataComponentMap power) {
        Weapon own = power.get(DataComponents.WEAPON);
        return new Weapon(1, own == null ? 0.0F : own.disableBlockingForSeconds());
    }

    /**
     * The power part's tool data with every speed multiplied, taking 1 durability per block. A speed stops at the
     * largest float, because a sword's cobweb rule is already that large and a multiple of it is infinity, which no
     * JSON dump of the stack can hold.
     */
    private static Tool faster(Tool own, float times) {
        List<Tool.Rule> rules = own.rules().stream()
                .map(rule -> new Tool.Rule(
                        rule.blocks(),
                        rule.speed().map(speed -> Math.min(speed * times, Float.MAX_VALUE)),
                        rule.correctForDrops()))
                .toList();
        return new Tool(
                rules,
                Math.min(own.defaultMiningSpeed() * times, Float.MAX_VALUE),
                1,
                own.canDestroyBlocksInCreative());
    }

    /**
     * The eating data with at least one tick of eating. Vanilla finishes a zero-time meal at once, on the real stack
     * and not through {@link InventionItem#finishUsingItem}, and would shrink the whole invention; a modded power part
     * can have such a meal. Every other time is kept.
     */
    public static Consumable withABite(Consumable own) {
        if (own.consumeTicks() > 0) {
            return own;
        }
        // 0.05 seconds is one tick.
        return new Consumable(0.05F, own.animation(), own.sound(), own.hasConsumeParticles(), own.onConsumeEffects());
    }
}
```

`describe` uses `TreeMap` so two descriptions of the same draft compare equal and encode in one order. `Math.round` returns a `long`, so the hunger line is `Math.clamp(long, int, int)`, which returns an `int`: no cast (a cast is a redundant-cast error under `-Xlint:all -Werror`).

A copy starts at 0 wear because `sync` ends by setting `DAMAGE` to 0 on a stack that has `MAX_DAMAGE` and no `DAMAGE`; `copy` does not write it again.

- [x] **Step 5: Write `InventionItem` and register it**

```java
package io.github.willrieske.spellcraft.inventing;

/**
 * The one item every invention is. Almost everything a copy does is vanilla acting on the data
 * {@link InventionStacks#sync} wrote; this class only finishes a bite without eating the whole copy, keeps a held
 * copy in line with its description, and writes the tooltip.
 *
 * <p>Inventing spec §4.1, §4.2, §5.4.
 */
public final class InventionItem extends Item {
    /** How often, in ticks, a held copy is checked against its description: once a second. */
    private static final int SYNC_EVERY = 20;

    /** Tooltip line for a copy with no description. */
    public static final String BLANK_KEY = "tooltip.spellcraft.invention.blank";

    /** Tooltip line for a copy whose description names something this world lacks. */
    public static final String MISSING_KEY = "tooltip.spellcraft.invention.missing";

    /** Tooltip line "Invented by %s". */
    public static final String INVENTOR_KEY = "tooltip.spellcraft.invention.inventor";

    /** Tooltip line "%s with %s", naming the two parts. */
    public static final String PARTS_KEY = "tooltip.spellcraft.invention.parts";

    /** Prefix of the tooltip line naming the kind; the kind's id follows. */
    public static final String KIND_KEY = "tooltip.spellcraft.invention.kind.";

    public InventionItem(Item.Properties properties) {
        super(properties);
    }

    /**
     * Finishes a bite. Vanilla ends every bite by shrinking the stack, which would eat a whole invention at once. So
     * the food, the sounds and the after-effects are given through a throwaway twin of the stack, and the real one
     * stays whole and loses one use.
     */
    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        Consumable consumable = stack.get(DataComponents.CONSUMABLE);
        if (consumable == null) {
            return stack;
        }
        consumable.onConsume(level, entity, stack.copyWithCount(1));
        stack.hurtAndBreak(1, entity, entity.getUsedItemHand());
        return stack;
    }

    /** Once a second, puts a held copy's vanilla data back in line with its description. */
    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
        boolean held = slot == EquipmentSlot.MAINHAND || slot == EquipmentSlot.OFFHAND;
        if (held && level.getGameTime() % SYNC_EVERY == 0) {
            InventionStacks.sync(stack);
        }
    }

    // appendHoverText is deprecated in favor of data-component tooltips, but it is still the hook vanilla calls for
    // an item's own lines, and these lines are read from a mod component.
    @SuppressWarnings("deprecation")
    @Override
    public void appendHoverText(
            ItemStack stack,
            Item.TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> builder,
            TooltipFlag flag) {
        Description description = stack.get(ModInventing.DESCRIPTION);
        if (description == null) {
            builder.accept(Component.translatable(BLANK_KEY).withStyle(ChatFormatting.GRAY));
            return;
        }
        builder.accept(
                Component.translatable(INVENTOR_KEY, description.inventorName()).withStyle(ChatFormatting.GRAY));
        Optional<Description.Readable> readable = description.read();
        if (readable.isEmpty()) {
            builder.accept(Component.translatable(MISSING_KEY).withStyle(ChatFormatting.RED));
            return;
        }
        builder.accept(Component.translatable(KIND_KEY + readable.get().kind().id())
                .withStyle(ChatFormatting.GRAY));
        builder.accept(Component.translatable(
                        PARTS_KEY,
                        readable.get().shape().getItemName(),
                        readable.get().power().getItemName())
                .withStyle(ChatFormatting.GRAY));
    }
}
```

No `items/invention.json` exists until Task 13; a client logs a missing item definition for `spellcraft:invention` until then. That is expected and no test reads it.

`entity.getUsedItemHand()` is the hand being used while eating; when `finishUsingItem` is called outside a use (as the GameTests do) it is the main hand, which is where the tests hold the copy. If `ItemStack.hurtAndBreak(int, LivingEntity, InteractionHand)` is not in the sources under that shape, use the `EquipmentSlot` overload with `LivingEntity.getSlotForHand(hand)`.

In `ModInventing.java` add:

```java
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Spellcraft.MODID);

    /**
     * The invention item. One to a stack; never repaired by combining two in the crafting grid or the grindstone,
     * which would give durability away (Inventing spec §4.4).
     */
    public static final DeferredItem<InventionItem> INVENTION = ITEMS.registerItem(
            "invention", InventionItem::new, () -> new Item.Properties().stacksTo(1).setNoCombineRepair());
```

and `ITEMS.register(modEventBus);` in `register`.

In `en_us.json`, after the last `item.spellcraft.*` line, add:

```json
  "item.spellcraft.invention": "Blank invention",
  "tooltip.spellcraft.invention.blank": "Nothing was invented here.",
  "tooltip.spellcraft.invention.missing": "This invention needs something this world does not have.",
  "tooltip.spellcraft.invention.inventor": "Invented by %s",
  "tooltip.spellcraft.invention.parts": "%s with %s",
  "tooltip.spellcraft.invention.kind.melee": "Melee",
  "tooltip.spellcraft.invention.kind.tool": "Tool",
  "tooltip.spellcraft.invention.kind.food": "Food",
  "tooltip.spellcraft.invention.kind.thrown": "Thrown",
  "tooltip.spellcraft.invention.kind.ranged": "Ranged",
```

- [x] **Step 6: Run the new GameTests**

Run: `./gradlew spotlessApply build` then `./gradlew runGameTestServer "-PgameTests=spellcraft:inventing_*"`
Expected: `All 21 required tests passed :)`.

- [x] **Step 7: Run the full GameTest suite twice**

Run: `./gradlew runGameTestServer` (twice)
Expected both times: `All M required tests passed :)`, M = Task 1's baseline + 21.

- [x] **Step 8: Commit**

```bash
git add src/main/java/io/github/willrieske/spellcraft src/main/resources/assets/spellcraft/lang/en_us.json
```

```bash
git commit -m "feat(inventing): add the invention item and how a copy is built from its description" -m "GameTests: M required tests."
```

> **As built (`b6fda60`):** diverged — `unreadableIsBlankHere` asserts the attribute-modifier list is empty (every stack carries an empty `ATTRIBUTE_MODIFIERS` by default, so "absent" can never hold); the tests use `EntityTypes.ZOMBIE` (the 26.3 name); reason: the sources won, task review accepted both.

---

### Task 8: A copy changes nowhere but in use

**Files:**

- Create: `inventing/CopyGuards.java`, `gametest/InventingGuardGameTests.java`
- Modify: `gametest/SpellcraftGameTests.java` (register)

**Interfaces:**

- Consumes: `InventionStacks.isCopy`, `InventingTestSupport.copy`.
- Produces: `CopyGuards` (event handlers only).

The probe of 2026-11-23 proved these refusals on a bare test item (`2026-12-14-inventing-table-1a-probe.patch`, `InventingProbeGameTests`: `craftingGridRefuses`, `anvilRefuses`, `grindstoneRefuses`). This task carries those tests over to the real item, with vanilla's iron sword as the control that shows the anvil, grindstone and crafting grid doing each thing when nothing stops them. The crafting-grid refusal is already in place: Task 7 registered the item with `setNoCombineRepair()`.

- [x] **Step 1: Write the failing GameTests**

`InventingGuardGameTests.java`:

```java
package io.github.willrieske.spellcraft.gametest;

/**
 * GameTests that the anvil, the grindstone and the crafting grid refuse a copy. Each has a control that shows
 * vanilla doing the thing to an iron sword. Inventing spec §4.4.
 */
public final class InventingGuardGameTests {
    private static final int WORN = 60;

    private InventingGuardGameTests() {}

    static void registerAll() {
        SpellcraftGameTests.add(SHARED, "inventing_guard_crafting_grid", InventingGuardGameTests::craftingGrid);
        SpellcraftGameTests.add(SHARED, "inventing_guard_anvil", InventingGuardGameTests::anvil);
        SpellcraftGameTests.add(SHARED, "inventing_guard_grindstone", InventingGuardGameTests::grindstone);
    }

    private static ItemStack wornCopy() {
        ItemStack copy = InventingTestSupport.copy(Kind.MELEE, Items.STICK, Items.IRON_SWORD, Map.of(), 250);
        copy.setDamageValue(WORN);
        return copy;
    }

    private static ItemStack wornSword() {
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        sword.setDamageValue(WORN);
        return sword;
    }

    private static ItemStack sharp(GameTestHelper helper, ItemStack stack) {
        stack.enchant(
                helper.getLevel()
                        .registryAccess()
                        .lookupOrThrow(Registries.ENCHANTMENT)
                        .getOrThrow(Enchantments.SHARPNESS),
                1);
        return stack;
    }

    private static boolean crafts(GameTestHelper helper, ItemStack first, ItemStack second) {
        CraftingInput grid = CraftingInput.of(2, 1, List.of(first, second));
        return helper.getLevel()
                .recipeAccess()
                .getRecipeFor(RecipeType.CRAFTING, grid, helper.getLevel())
                .isPresent();
    }

    /**
     * When two worn copies are put in the crafting grid, it should offer nothing; two worn iron swords combine.
     *
     * <p>Method under test: the invention item's {@code setNoCombineRepair()} registration
     */
    static void craftingGrid(GameTestHelper helper) {
        // Act & Assert
        helper.assertTrue(crafts(helper, wornSword(), wornSword()), "control: two swords combine");
        helper.assertFalse(crafts(helper, wornCopy(), wornCopy()), "two copies do not combine");
        helper.succeed();
    }

    private static ItemStack anvilResult(ServerPlayer player, ItemStack left, ItemStack right, String name) {
        AnvilMenu menu = new AnvilMenu(1, player.getInventory());
        menu.getSlot(AnvilMenu.INPUT_SLOT).set(left);
        menu.getSlot(AnvilMenu.ADDITIONAL_SLOT).set(right);
        if (!name.isEmpty()) {
            menu.setItemName(name);
        }
        return menu.getSlot(AnvilMenu.RESULT_SLOT).getItem();
    }

    /**
     * When a copy is on an anvil, to repair with another copy, to rename, or to take a book from a creative player,
     * or when a copy is alone in the right slot, the anvil should offer nothing; an iron sword gets the first three.
     *
     * <p>Method under test: {@link CopyGuards#onAnvil}
     */
    static void anvil(GameTestHelper helper) {
        // Arrange
        ServerPlayer survivor = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        ServerPlayer creator = MockPlayers.inLevel(helper, GameType.CREATIVE);
        ItemStack book = sharp(helper, new ItemStack(Items.ENCHANTED_BOOK));

        // Act & Assert
        helper.assertFalse(anvilResult(survivor, wornSword(), wornSword(), "").isEmpty(), "control: repair");
        helper.assertFalse(anvilResult(survivor, wornSword(), ItemStack.EMPTY, "Renamed").isEmpty(), "control: rename");
        helper.assertFalse(anvilResult(creator, wornSword(), book.copy(), "").isEmpty(), "control: a book");
        helper.assertTrue(anvilResult(survivor, wornCopy(), wornCopy(), "").isEmpty(), "two copies do not repair");
        helper.assertTrue(anvilResult(survivor, wornCopy(), ItemStack.EMPTY, "Renamed").isEmpty(), "no renaming");
        helper.assertTrue(anvilResult(creator, wornCopy(), book.copy(), "").isEmpty(), "no book, even in creative");
        helper.assertTrue(anvilResult(survivor, book.copy(), wornCopy(), "").isEmpty(), "a copy in the right slot");
        helper.succeed();
    }

    private static ItemStack grindstoneResult(ServerPlayer player, ItemStack top, ItemStack bottom) {
        GrindstoneMenu menu = new GrindstoneMenu(1, player.getInventory());
        menu.getSlot(0).set(top);
        menu.getSlot(1).set(bottom);
        return menu.getSlot(2).getItem();
    }

    /**
     * When a copy is on a grindstone, two to merge or one enchanted copy in either slot, the grindstone should offer
     * nothing; iron swords merge and lose their enchantments.
     *
     * <p>Method under test: {@link CopyGuards#onGrindstone}
     */
    static void grindstone(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);

        // Act & Assert
        helper.assertFalse(grindstoneResult(player, wornSword(), wornSword()).isEmpty(), "control: two swords merge");
        helper.assertFalse(
                grindstoneResult(player, sharp(helper, wornSword()), ItemStack.EMPTY).isEmpty(),
                "control: a sword loses its enchantments");
        helper.assertTrue(grindstoneResult(player, wornCopy(), wornCopy()).isEmpty(), "two copies do not merge");
        helper.assertTrue(
                grindstoneResult(player, sharp(helper, wornCopy()), ItemStack.EMPTY).isEmpty(),
                "a copy keeps its enchantments (top slot)");
        helper.assertTrue(
                grindstoneResult(player, ItemStack.EMPTY, sharp(helper, wornCopy())).isEmpty(),
                "a copy keeps its enchantments (bottom slot)");
        helper.succeed();
    }
}
```

Add `InventingGuardGameTests.registerAll();` at the end of `SpellcraftGameTests`'s static block.

- [x] **Step 2: Run them to see two fail**

Run: `./gradlew spotlessApply build` then `./gradlew runGameTestServer "-PgameTests=spellcraft:inventing_guard_*"`
Expected: `inventing_guard_crafting_grid` passes; `inventing_guard_anvil` and `inventing_guard_grindstone` FAIL (the copy is repaired, renamed and stripped). Two assertions pass even now and are regression checks, not part of the failure: `two copies do not merge` (a copy's `setNoCombineRepair` already makes the grindstone's merge return empty) and `a copy in the right slot` (vanilla's anvil already returns empty for an enchanted book with a non-book, non-repair copy on the right). The failures come from the other copy assertions.

First create `inventing/CopyGuards.java` as an empty final class (Javadoc, private constructor, `@EventBusSubscriber(modid = Spellcraft.MODID)`, no handlers) and import it in the test, so the tests' `{@link CopyGuards#onAnvil}` Javadoc compiles. Then run `./gradlew spotlessApply compileJava compileTestJava` and the GameTest command below.

- [x] **Step 3: Write `CopyGuards`**

```java
package io.github.willrieske.spellcraft.inventing;

/**
 * Keeps a copy from being changed at the anvil and the grindstone. Left alone, an anvil repairs one copy with
 * another, renames it, and lets a creative player put any book on it; a grindstone strips a copy's enchantments and
 * pays their XP back. A copy and its description must always agree, apart from wear.
 *
 * <p>Inventing spec §4.4.
 */
@EventBusSubscriber(modid = Spellcraft.MODID)
public final class CopyGuards {
    private CopyGuards() {}

    /** The anvil refuses a copy in either slot. */
    @SubscribeEvent
    public static void onAnvil(AnvilUpdateEvent event) {
        if (InventionStacks.isCopy(event.getLeft()) || InventionStacks.isCopy(event.getRight())) {
            event.setCanceled(true);
        }
    }

    /** The grindstone refuses a copy in either slot. */
    @SubscribeEvent
    public static void onGrindstone(GrindstoneEvent.OnPlaceItem event) {
        if (InventionStacks.isCopy(event.getTopItem()) || InventionStacks.isCopy(event.getBottomItem())) {
            event.setCanceled(true);
        }
    }
}
```

- [x] **Step 4: Run them to see them pass**

Run: `./gradlew spotlessApply build` then `./gradlew runGameTestServer "-PgameTests=spellcraft:inventing_guard_*"`
Expected: `All 3 required tests passed :)`.

- [x] **Step 5: Run the full GameTest suite twice, then commit**

Run: `./gradlew runGameTestServer` (twice). Expected both times: Task 7's total + 3.

```bash
git add src/main/java/io/github/willrieske/spellcraft
```

```bash
git commit -m "feat(inventing): refuse a copy at the anvil and the grindstone" -m "GameTests: M required tests."
```

> **As built (`3ec5120`):** matches plan.

---

### Task 9: The block

**Files:**

- Create: `inventing/InventingTableBlock.java`, `gametest/InventingBlockGameTests.java`
- Create (test): `src/test/java/io/github/willrieske/spellcraft/InventingTableAssetsTest.java`
- Create: `src/main/resources/assets/spellcraft/blockstates/inventing_table.json`, `assets/spellcraft/models/block/inventing_table.json`, `assets/spellcraft/items/inventing_table.json`
- Create: `src/main/resources/data/spellcraft/recipe/inventing_table.json`, `data/spellcraft/loot_table/blocks/inventing_table.json`, `data/minecraft/tags/block/mineable/axe.json`
- Modify: `inventing/ModInventing.java`, `Spellcraft.java` (creative tab), `gametest/SpellcraftGameTests.java`, `assets/spellcraft/lang/en_us.json`

**Interfaces:**

- Consumes: `ModInventing.ITEMS`.
- Produces: `ModInventing.BLOCKS` (`DeferredRegister.Blocks`), `ModInventing.INVENTING_TABLE` (`DeferredBlock<InventingTableBlock>`, id `spellcraft:inventing_table`), `ModInventing.INVENTING_TABLE_ITEM` (`DeferredItem<BlockItem>`). The block does not open anything yet; Task 10b adds that.

- [x] **Step 1: Write the failing GameTests**

`InventingBlockGameTests.java`:

```java
package io.github.willrieske.spellcraft.gametest;

/** GameTests for the Inventing Table block's data: its recipe, its drop and its tool. Inventing spec §2.1. */
public final class InventingBlockGameTests {
    private InventingBlockGameTests() {}

    static void registerAll() {
        SpellcraftGameTests.add(SHARED, "inventing_block_recipe", InventingBlockGameTests::recipe);
        SpellcraftGameTests.add(SHARED, "inventing_block_drops_itself", InventingBlockGameTests::dropsItself);
        SpellcraftGameTests.add(SHARED, "inventing_block_axe_mines_it", InventingBlockGameTests::axeMinesIt);
    }

    /**
     * When a crafting table, an anvil and an enchanting table are in the crafting grid, in either of two orders, the
     * grid should offer one Inventing Table; without the anvil it should offer nothing.
     *
     * <p>Method under test: the recipe {@code spellcraft:inventing_table}
     */
    static void recipe(GameTestHelper helper) {
        // Arrange
        CraftingInput full = CraftingInput.of(
                3,
                1,
                List.of(
                        new ItemStack(Items.ENCHANTING_TABLE),
                        new ItemStack(Items.CRAFTING_TABLE),
                        new ItemStack(Items.ANVIL)));
        CraftingInput reversed = CraftingInput.of(
                3,
                1,
                List.of(
                        new ItemStack(Items.ANVIL),
                        new ItemStack(Items.CRAFTING_TABLE),
                        new ItemStack(Items.ENCHANTING_TABLE)));
        CraftingInput short1 = CraftingInput.of(
                2, 1, List.of(new ItemStack(Items.ENCHANTING_TABLE), new ItemStack(Items.CRAFTING_TABLE)));

        // Act
        Optional<ItemStack> made = helper.getLevel()
                .recipeAccess()
                .getRecipeFor(RecipeType.CRAFTING, full, helper.getLevel())
                .map(recipe -> recipe.value().assemble(full));
        boolean reversedOffers = helper.getLevel()
                .recipeAccess()
                .getRecipeFor(RecipeType.CRAFTING, reversed, helper.getLevel())
                .isPresent();
        boolean without = helper.getLevel()
                .recipeAccess()
                .getRecipeFor(RecipeType.CRAFTING, short1, helper.getLevel())
                .isPresent();

        // Assert
        helper.assertTrue(
                made.isPresent() && made.get().is(ModInventing.INVENTING_TABLE_ITEM.get()), "the grid offers a table");
        helper.assertValueEqual(made.orElseThrow().getCount(), 1, "one table");
        helper.assertTrue(reversedOffers, "the grid offers a table in the other order");
        helper.assertFalse(without, "nothing without the anvil");
        helper.succeed();
    }

    /**
     * When an Inventing Table is broken, it should drop itself.
     *
     * <p>Method under test: the loot table {@code spellcraft:blocks/inventing_table}
     */
    static void dropsItself(GameTestHelper helper) {
        // Arrange
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, ModInventing.INVENTING_TABLE.get());

        // Act
        List<ItemStack> drops = Block.getDrops(
                helper.getBlockState(pos), helper.getLevel(), helper.absolutePos(pos), null);

        // Assert
        helper.assertValueEqual(drops.size(), 1, "one stack");
        helper.assertTrue(drops.getFirst().is(ModInventing.INVENTING_TABLE_ITEM.get()), "the table itself");
        helper.succeed();
    }

    /**
     * When the Inventing Table's block state is asked for its tags, it should be mineable with an axe.
     *
     * <p>Method under test: the tag {@code minecraft:mineable/axe}
     */
    static void axeMinesIt(GameTestHelper helper) {
        helper.assertTrue(
                ModInventing.INVENTING_TABLE.get().defaultBlockState().is(BlockTags.MINEABLE_WITH_AXE),
                "mineable with an axe");
        helper.succeed();
    }
}
```

`recipe.value().assemble(full)` takes the input alone (`Recipe.java:31`). Add `InventingBlockGameTests.registerAll();` at the end of `SpellcraftGameTests`'s static block.

`src/test/java/io/github/willrieske/spellcraft/InventingTableAssetsTest.java` (no GameTest can see a typo in these files: it would show as the purple-and-black texture or a raw key; it reads only files under `src`, like `SpellAssetsTest`):

```java
package io.github.willrieske.spellcraft;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The Inventing Table ships its blockstate, model, item definition and English name. Inventing spec §2.1. */
class InventingTableAssetsTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/spellcraft");

    /**
     * When the Inventing Table's asset files are looked up, each should exist.
     *
     * <p>Method under test: the blockstate, block model and item definition files
     */
    @ParameterizedTest
    @ValueSource(strings = {"blockstates", "models/block", "items"})
    void assetFileExists(String folder) {
        assertThat(ASSETS.resolve(folder + "/inventing_table.json")).exists();
    }

    /**
     * When the English lang file is read, it should name the block.
     *
     * <p>Method under test: the lang key {@code block.spellcraft.inventing_table}
     */
    @Test
    void blockHasAnEnglishName() throws IOException {
        assertThat(Files.readString(ASSETS.resolve("lang/en_us.json")))
                .contains("\"block.spellcraft.inventing_table\"");
    }
}
```

- [x] **Step 2: Run to see it fail**

Run: `./gradlew compileJava`
Expected: FAIL (`ModInventing.INVENTING_TABLE` does not exist).

- [x] **Step 3: Write the block and register it**

`InventingTableBlock.java`:

```java
package io.github.willrieske.spellcraft.inventing;

/**
 * The Inventing Table: a full, solid block with no block entity and no state. Right-clicking it opens the inventing
 * screen (added with the menu).
 *
 * <p>Inventing spec §2.1, §2.2.
 */
public final class InventingTableBlock extends Block {
    public InventingTableBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }
}
```

In `ModInventing.java`:

```java
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Spellcraft.MODID);

    /** The Inventing Table. It is wood, as a crafting table is: the same strength, sound and note. */
    public static final DeferredBlock<InventingTableBlock> INVENTING_TABLE = BLOCKS.registerBlock(
            "inventing_table",
            InventingTableBlock::new,
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .instrument(NoteBlockInstrument.BASS)
                    .strength(2.5F)
                    .sound(SoundType.WOOD)
                    .ignitedByLava());

    /** The Inventing Table as an item. */
    public static final DeferredItem<BlockItem> INVENTING_TABLE_ITEM = ITEMS.registerSimpleBlockItem(INVENTING_TABLE);
```

and `BLOCKS.register(modEventBus);` as the first line of `register` (blocks before items). `INVENTING_TABLE_ITEM` must be declared below Task 7's `ITEMS` (static initialization runs in declaration order, and `INVENTING_TABLE_ITEM` uses `ITEMS`). If `registerBlock`'s third parameter is a `BlockBehaviour.Properties` and not a supplier in `build/nf-src`, drop the `() ->`; `ModBlocks.java` shows the shape this mod already uses.

In `Spellcraft.addToCreativeTabs`, after the existing `if`:

```java
        if (CreativeModeTabs.FUNCTIONAL_BLOCKS.equals(event.getTabKey())) {
            event.accept(ModInventing.INVENTING_TABLE_ITEM);
        }
```

- [x] **Step 4: Write the data and assets**

`assets/spellcraft/blockstates/inventing_table.json`:

```json
{
  "variants": {
    "": { "model": "spellcraft:block/inventing_table" }
  }
}
```

`assets/spellcraft/models/block/inventing_table.json` (vanilla textures until someone draws one):

```json
{
  "parent": "minecraft:block/cube",
  "textures": {
    "particle": "minecraft:block/smithing_table_front",
    "down": "minecraft:block/smithing_table_bottom",
    "up": "minecraft:block/crafting_table_top",
    "north": "minecraft:block/smithing_table_front",
    "south": "minecraft:block/smithing_table_front",
    "east": "minecraft:block/smithing_table_side",
    "west": "minecraft:block/smithing_table_side"
  }
}
```

`assets/spellcraft/items/inventing_table.json`:

```json
{
  "model": {
    "type": "minecraft:model",
    "model": "spellcraft:block/inventing_table"
  }
}
```

`data/spellcraft/recipe/inventing_table.json`:

```json
{
  "type": "minecraft:crafting_shapeless",
  "category": "misc",
  "ingredients": [
    "minecraft:crafting_table",
    "minecraft:anvil",
    "minecraft:enchanting_table"
  ],
  "result": {
    "id": "spellcraft:inventing_table",
    "count": 1
  }
}
```

`data/spellcraft/loot_table/blocks/inventing_table.json` (diff its shape against `build/mc-src/data/minecraft/loot_table/blocks/crafting_table.json`; a pool takes one `condition` object, not a `conditions` list):

```json
{
  "type": "minecraft:block",
  "pools": [
    {
      "condition": {
        "type": "minecraft:survives_explosion"
      },
      "entries": [
        {
          "type": "minecraft:item",
          "name": "spellcraft:inventing_table"
        }
      ],
      "rolls": 1
    }
  ],
  "random_sequence": "spellcraft:blocks/inventing_table"
}
```

`data/minecraft/tags/block/mineable/axe.json`:

```json
{
  "values": [
    "spellcraft:inventing_table"
  ]
}
```

In `en_us.json`, insert this line directly after the `"tooltip.spellcraft.invention.kind.ranged"` line Task 7 added, never at the end of the file (the last line of the file has no comma, and a line with a comma there makes the file invalid JSON, so every string in the mod would show as a raw key):

```json
  "block.spellcraft.inventing_table": "Inventing Table",
```

- [x] **Step 5: Run the tests**

Run: `./gradlew spotlessApply build` then `./gradlew runGameTestServer "-PgameTests=spellcraft:inventing_block_*"`
Expected: `build` passes, including `InventingTableAssetsTest`, and the GameTest run prints `All 3 required tests passed :)`. The `runGameTestServer` console output must show no "Couldn't parse" or "Unknown" line that names `inventing_table`.

- [x] **Step 6: Run the full GameTest suite twice, then commit**

Run: `./gradlew runGameTestServer` (twice). Expected both times: Task 8's total + 3.

```bash
git add src/main/java/io/github/willrieske/spellcraft src/main/resources src/test/java/io/github/willrieske/spellcraft/InventingTableAssetsTest.java
```

```bash
git commit -m "feat(inventing): add the Inventing Table block, its recipe and its drop" -m "GameTests: M required tests."
```

> **As built (`38b46ed`):** matches plan.

---

### Task 10a: Who pays, the wallet and the show-only slot

**Files:**

- Create: `inventing/Inventors.java`, `inventing/Wallet.java`, `inventing/ShowOnlySlot.java`
- Create: `gametest/InventingSlotGameTests.java`, `gametest/InventingWalletGameTests.java`, `gametest/InventingInventorsGameTests.java`
- Modify: `gametest/SpellcraftGameTests.java`

**Interfaces:**

- Consumes: `Payment.plan` and `Payment.Take` (Task 2); `InventingTestSupport.copy` (Task 7); `InfinityGameTests.infinite()` and `AbilitySync.sync` (the Infinity spell's existing code and tests); `MockPlayers`.
- Produces:
  - `public static boolean Inventors.isFree(ServerPlayer player)`.
  - `public static boolean Wallet.covers(Inventory inventory, Item loose, Item block, long owed)`, `public static boolean Wallet.pay(ServerPlayer player, Item loose, Item block, long owed)` (true when it took the price and gave the change; false, with nothing taken, when the player cannot pay).
  - `public ShowOnlySlot(Container container, int index, int x, int y)`.

These three classes need no menu, so they come first and have their own tests. Task 10b's menu stands on them, and Task 10c's taking uses `Wallet.pay`.

- [x] **Step 1: Write the failing slot GameTests**

`InventingSlotGameTests.java` carries the probe's slot tests over (`inventing-probe.patch`, from `// ---- §2.7: a slot that only shows` to the end of `InventingProbeGameTests`). Take with them the three class constants that sit above that marker and that the copied code uses: `PADDING = 8`, `TICKS = 20` and `CLICKED_AWAY = AbstractContainerMenu.SLOT_CLICKED_OUTSIDE` (patch lines 185-187). Do not take `WORN` (only the anvil tests use it, and an unused private constant fails Error Prone `UnusedVariable`). Change the copied text as listed here, and in no other way:

- the class is `InventingSlotGameTests`, with the class Javadoc "GameTests that a slot that only shows gives nothing to any kind of click. Inventing spec §2.7.";
- the probe's `ProbeMenu` becomes the private static nested class `SlotMenu` (final text below); its `new ShowOnlySlot(shown, 0)` becomes `new ShowOnlySlot(shown, 0, 0, 0)`, the real slot class (import `io.github.willrieske.spellcraft.inventing.ShowOnlySlot`);
- every `ProbeMenu.SHOWN` in the scenarios and in `drag` becomes `RESULT`, and `rig()` builds `SlotMenu menu = new SlotMenu(player.getInventory(), showOnly); menu.shown.setItem(0, scenario.shown().copy());` and returns `new Rig(player, menu)`. The `showOnly` boolean stays: the control test passes `false`;
- `gave()` uses `ItemStack.matches(rig.menu().getSlot(RESULT).getItem(), scenario.shown())`;
- `copy()` returns `InventingTestSupport.copy(Kind.MELEE, Items.STICK, Items.NETHERITE_SWORD, Map.of(), 100)`, a real copy;
- the two tests are registered as `inventing_slot_show_only_gives_nothing` and `inventing_slot_plain_gives_to_every_click`, each with `TICKS` and `PADDING`:

```java
    static void registerAll() {
        SpellcraftGameTests.add(
                SHARED,
                "inventing_slot_show_only_gives_nothing",
                TICKS,
                PADDING,
                InventingSlotGameTests::showOnlySlotGivesNothing);
        SpellcraftGameTests.add(
                SHARED,
                "inventing_slot_plain_gives_to_every_click",
                TICKS,
                PADDING,
                InventingSlotGameTests::plainSlotGivesToEveryClick);
    }
```

- each test and helper gets the When/should Javadoc and `Method under test:` line of the Global Constraints (`{@link ShowOnlySlot}` for both).

The final text of the pieces that change (the rest of the probe's code stays as it is):

```java
    /** The slot under test in {@link SlotMenu}: where Task 10b's real result slot is, so every scenario clicks it. */
    private static final int RESULT = 2;

    /** The first main-inventory slot in {@link SlotMenu} and in the real menu; empty in every scenario. */
    private static final int EMPTY_INVENTORY_SLOT = 3;

    /** One player at one menu: a {@link SlotMenu} or, from Task 10b, the real {@code InventingMenu}. */
    private record Rig(ServerPlayer player, AbstractContainerMenu menu) {
        void click(int slot, int button, ContainerInput input) {
            menu.clicked(slot, button, input, player);
        }
    }

    /** Two filler slots (0 and 1), the slot under test (2, where the real result slot is), then the inventory. */
    private static final class SlotMenu extends AbstractContainerMenu {
        final Container shown = new SimpleContainer(1);

        SlotMenu(Inventory inventory, boolean showOnly) {
            super(null, 1);
            addSlot(new Slot(new SimpleContainer(2), 0, 0, 0));
            addSlot(new Slot(new SimpleContainer(2), 1, 0, 0));
            addSlot(showOnly ? new ShowOnlySlot(shown, 0, 0, 0) : new Slot(shown, 0, 0, 0));
            addStandardInventorySlots(inventory, 0, 0);
        }

        @Override
        public ItemStack quickMoveStack(Player player, int index) {
            Slot slot = slots.get(index);
            if (index != RESULT || !slot.hasItem()) {
                return ItemStack.EMPTY;
            }
            ItemStack stack = slot.getItem();
            ItemStack moved = stack.copy();
            if (!moveItemStackTo(stack, RESULT + 1, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
            if (stack.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
            slot.onTake(player, moved);
            return moved;
        }

        @Override
        public boolean stillValid(Player player) {
            return true;
        }
    }
```

All twenty scenarios, the `Takers` enum, `gave`, `outside`, `countIn`, `dropped` and `players` stay as they are in the patch (`PADDING`, `TICKS` and `CLICKED_AWAY` come with the class header): they passed on 2026-11-23, and the control test is what proves each click reaches the vanilla branch it names. `RESULT` is the literal `2` here only because the real menu does not exist yet; Task 10b replaces it with `InventingMenu.RESULT_SLOT`.

Add `InventingSlotGameTests.registerAll();`, `InventingWalletGameTests.registerAll();` and `InventingInventorsGameTests.registerAll();` at the end of `SpellcraftGameTests`'s static block.

- [x] **Step 2: Write the failing wallet GameTests**

`InventingWalletGameTests.java`, five tests that fill a survival player's inventory and call `Wallet` directly. `Payment.plan` (Task 2) is the rule for what to take; these tests prove the wallet applies it to a real inventory (loose items first, then blocks, the change given back, and nothing taken when the player cannot pay).

```java
package io.github.willrieske.spellcraft.gametest;

/** GameTests for the wallet: what it counts, what it takes and where the change goes. Inventing spec §7.4. */
public final class InventingWalletGameTests {
    private InventingWalletGameTests() {}

    static void registerAll() {
        SpellcraftGameTests.add(
                SHARED,
                "inventing_wallet_covers_loose_items_and_blocks",
                InventingWalletGameTests::coversLooseItemsAndBlocks);
        SpellcraftGameTests.add(SHARED, "inventing_wallet_pays_loose_first", InventingWalletGameTests::paysLooseFirst);
        SpellcraftGameTests.add(
                SHARED,
                "inventing_wallet_pays_a_block_with_change",
                InventingWalletGameTests::paysABlockWithChange);
        SpellcraftGameTests.add(
                SHARED,
                "inventing_wallet_change_drops_when_full",
                InventingWalletGameTests::changeDropsWhenFull);
        SpellcraftGameTests.add(
                SHARED,
                "inventing_wallet_cannot_pay_takes_nothing",
                InventingWalletGameTests::cannotPayTakesNothing);
    }

    /** A survival player with an empty inventory. */
    private static ServerPlayer payer(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        player.getInventory().clearContent();
        return player;
    }

    private static void give(ServerPlayer player, Item item, int count) {
        player.getInventory().add(new ItemStack(item, count));
    }

    private static int count(ServerPlayer player, Item item) {
        return player.getInventory().countItem(item);
    }

    /**
     * When the inventory holds loose items and blocks, covers should count a block as nine loose items, and say no
     * when the total is short.
     *
     * <p>Method under test: {@link Wallet#covers}
     */
    static void coversLooseItemsAndBlocks(GameTestHelper helper) {
        // Arrange: 3 loose and 2 blocks are worth 3 + 18 = 21
        ServerPlayer player = payer(helper);
        give(player, Items.EMERALD, 3);
        give(player, Items.EMERALD_BLOCK, 2);
        Inventory inventory = player.getInventory();

        // Act & Assert
        helper.assertTrue(Wallet.covers(inventory, Items.EMERALD, Items.EMERALD_BLOCK, 21), "21 is covered");
        helper.assertFalse(Wallet.covers(inventory, Items.EMERALD, Items.EMERALD_BLOCK, 22), "22 is not");
        helper.assertTrue(Wallet.covers(inventory, Items.EMERALD, Items.EMERALD_BLOCK, 0), "nothing owed is covered");
        helper.succeed();
    }

    /**
     * When the player holds enough loose items, pay should take only loose items and leave the blocks.
     *
     * <p>Method under test: {@link Wallet#pay}
     */
    static void paysLooseFirst(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = payer(helper);
        give(player, Items.EMERALD, 5);
        give(player, Items.EMERALD_BLOCK, 1);

        // Act
        boolean paid = Wallet.pay(player, Items.EMERALD, Items.EMERALD_BLOCK, 4);

        // Assert
        helper.assertTrue(paid, "paid");
        helper.assertValueEqual(count(player, Items.EMERALD), 1, "four loose emeralds taken");
        helper.assertValueEqual(count(player, Items.EMERALD_BLOCK), 1, "the block stays");
        helper.succeed();
    }

    /**
     * When the player holds only blocks, pay should take one block and give the change back as loose items.
     *
     * <p>Method under test: {@link Wallet#pay}
     */
    static void paysABlockWithChange(GameTestHelper helper) {
        // Arrange: 5 owed from two blocks is one block (9) and 4 change
        ServerPlayer player = payer(helper);
        give(player, Items.EMERALD_BLOCK, 2);

        // Act
        boolean paid = Wallet.pay(player, Items.EMERALD, Items.EMERALD_BLOCK, 5);

        // Assert
        helper.assertTrue(paid, "paid");
        helper.assertValueEqual(count(player, Items.EMERALD_BLOCK), 1, "one block taken");
        helper.assertValueEqual(count(player, Items.EMERALD), 4, "the change is back as loose emeralds");
        helper.succeed();
    }

    /**
     * When the change does not fit in the inventory, pay should drop it at the player's feet.
     *
     * <p>Method under test: {@link Wallet#pay}
     */
    static void changeDropsWhenFull(GameTestHelper helper) {
        // Arrange: two blocks in the first slot and dirt in every other slot; the single block left after paying keeps
        // its slot, so the change has no room
        ServerPlayer player = payer(helper);
        MockPlayers.moveIntoTest(helper, player);
        Inventory inventory = player.getInventory();
        inventory.setItem(0, new ItemStack(Items.EMERALD_BLOCK, 2));
        for (int slot = 1; slot < Inventory.INVENTORY_SIZE; slot++) {
            inventory.setItem(slot, new ItemStack(Items.DIRT, 64));
        }

        // Act: 7 owed is one block and 2 change
        boolean paid = Wallet.pay(player, Items.EMERALD, Items.EMERALD_BLOCK, 7);

        // Assert
        List<ItemEntity> dropped = helper.getLevel()
                .getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(3.0));
        helper.assertTrue(paid, "paid");
        helper.assertValueEqual(count(player, Items.EMERALD_BLOCK), 1, "one block taken");
        helper.assertValueEqual(count(player, Items.EMERALD), 0, "the change is not in the inventory");
        helper.assertTrue(
                dropped.stream()
                        .map(ItemEntity::getItem)
                        .anyMatch(stack -> stack.is(Items.EMERALD) && stack.getCount() == 2),
                "the change of 2 dropped at the player's feet");
        dropped.forEach(ItemEntity::discard);
        helper.succeed();
    }

    /**
     * When the player cannot pay, pay should say so and take nothing.
     *
     * <p>Method under test: {@link Wallet#pay}
     */
    static void cannotPayTakesNothing(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = payer(helper);
        give(player, Items.EMERALD, 3);

        // Act
        boolean paid = Wallet.pay(player, Items.EMERALD, Items.EMERALD_BLOCK, 4);

        // Assert
        helper.assertFalse(paid, "not paid");
        helper.assertValueEqual(count(player, Items.EMERALD), 3, "nothing taken");
        helper.succeed();
    }
}
```

`Inventory.countItem(Item)` is `Container.countItem` (a default method, `Container.java:66`).

- [x] **Step 3: Write the failing inventors GameTests**

`InventingInventorsGameTests.java`: who is free is one rule, and these four tests pin it. They need the imports `net.minecraft.server.players.PlayerList`, `net.minecraft.server.permissions.LevelBasedPermissionSet`, `net.minecraft.server.permissions.Permissions`, `java.util.Optional` and `io.github.willrieske.spellcraft.infinity.AbilitySync`.

```java
package io.github.willrieske.spellcraft.gametest;

/** GameTests for who invents for nothing. Inventing spec §7.5. */
public final class InventingInventorsGameTests {
    private InventingInventorsGameTests() {}

    static void registerAll() {
        SpellcraftGameTests.add(
                SHARED, "inventing_inventors_creative_is_free", InventingInventorsGameTests::creativeIsFree);
        SpellcraftGameTests.add(
                SHARED, "inventing_inventors_operator_is_free", InventingInventorsGameTests::operatorIsFree);
        SpellcraftGameTests.add(
                SHARED, "inventing_inventors_survival_is_not_free", InventingInventorsGameTests::survivalIsNotFree);
        SpellcraftGameTests.add(
                SHARED, "inventing_inventors_infinity_is_not_free", InventingInventorsGameTests::infinityIsNotFree);
    }

    /**
     * When a player's game mode is creative, they should invent for nothing.
     *
     * <p>Method under test: {@link Inventors#isFree}
     */
    static void creativeIsFree(GameTestHelper helper) {
        helper.assertTrue(Inventors.isFree(MockPlayers.inLevel(helper, GameType.CREATIVE)), "creative is free");
        helper.succeed();
    }

    /**
     * When a survival player is an operator with the game master permission (a GameTest server gives {@code op}
     * with no level only level 0, so the test asks for {@code LevelBasedPermissionSet.GAMEMASTER}), they should invent
     * for nothing. The call writes {@code ops.json} in the run folder, and {@code deop} leaves it empty.
     *
     * <p>Method under test: {@link Inventors#isFree}
     */
    static void operatorIsFree(GameTestHelper helper) {
        // Arrange
        ServerPlayer operator = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        PlayerList players = helper.getLevel().getServer().getPlayerList();
        players.op(operator.nameAndId(), Optional.of(LevelBasedPermissionSet.GAMEMASTER), Optional.empty());
        try {
            helper.assertTrue(
                    operator.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER),
                    "premise: op gives game master");

            // Act & Assert
            helper.assertTrue(Inventors.isFree(operator), "an operator is free");
        } finally {
            players.deop(operator.nameAndId());
        }
        helper.succeed();
    }

    /**
     * When a player is in survival and is not an operator, they should pay.
     *
     * <p>Method under test: {@link Inventors#isFree}
     */
    static void survivalIsNotFree(GameTestHelper helper) {
        helper.assertFalse(Inventors.isFree(MockPlayers.inLevel(helper, GameType.SURVIVAL)), "survival pays");
        helper.succeed();
    }

    /**
     * When a survival player has Strength of Infinity, they should still pay: the table reads the real game mode, not
     * "unlimited materials". A mock player is never ticked, so the test applies the abilities itself.
     *
     * <p>Method under test: {@link Inventors#isFree}
     */
    static void infinityIsNotFree(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        player.addEffect(InfinityGameTests.infinite());
        AbilitySync.sync(player);
        helper.assertTrue(player.hasInfiniteMaterials(), "premise: Infinity gives unlimited materials");

        // Act & Assert
        helper.assertFalse(Inventors.isFree(player), "Infinity does not make the table free");
        helper.succeed();
    }
}
```

- [x] **Step 4: Run to see it fail**

Run: `./gradlew compileJava`
Expected: FAIL (compilation: `Inventors`, `Wallet` and `ShowOnlySlot` do not exist).

- [x] **Step 5: Write `Inventors`, `Wallet`, `ShowOnlySlot`**

`Inventors.java`:

```java
package io.github.willrieske.spellcraft.inventing;

/** Who invents for nothing. Inventing spec §7.5. */
public final class Inventors {
    private Inventors() {}

    /**
     * Whether a player pays nothing at the table: an operator, or a player whose game mode is creative. This reads
     * the real game mode and never {@code hasInfiniteMaterials()}, which Strength of Infinity turns on for survival
     * players.
     */
    public static boolean isFree(ServerPlayer player) {
        return player.gameMode() == GameType.CREATIVE
                || player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }
}
```

`Wallet.java` (import `net.minecraft.util.Prediction`; `Inventory.placeItemBackInInventory` in 26.3 takes a `Prediction`, as vanilla's own menu code does with `Prediction.SERVER_ONLY`, `AbstractContainerMenu.java:622`):

```java
package io.github.willrieske.spellcraft.inventing;

/**
 * Counts and takes a price from a player's inventory, in loose items and blocks of nine. The rule for what to take
 * is {@link Payment}; this only moves the items.
 *
 * <p>Inventing spec §7.4.
 */
public final class Wallet {
    private Wallet() {}

    /** How many of {@code item} the inventory holds, in every slot. */
    private static long count(Inventory inventory, Item item) {
        long count = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.is(item)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    /** Takes {@code amount} of {@code item} from the inventory, from the first slots that hold it. */
    private static void remove(Inventory inventory, Item item, long amount) {
        long left = amount;
        for (int slot = 0; slot < inventory.getContainerSize() && left > 0; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.is(item)) {
                int taken = (int) Math.min(left, stack.getCount());
                stack.shrink(taken);
                left -= taken;
            }
        }
    }

    /** Whether the inventory's loose items and blocks are worth {@code owed}. */
    public static boolean covers(Inventory inventory, Item loose, Item block, long owed) {
        return Payment.plan(owed, count(inventory, loose), count(inventory, block))
                .isPresent();
    }

    /**
     * Takes {@code owed} from the player: loose items first, then blocks, with the change given back as loose items
     * (dropped at the player's feet when they do not fit).
     *
     * @return true when the price was taken; false, with nothing taken, when the player cannot pay
     */
    public static boolean pay(ServerPlayer player, Item loose, Item block, long owed) {
        Inventory inventory = player.getInventory();
        Optional<Payment.Take> plan = Payment.plan(owed, count(inventory, loose), count(inventory, block));
        if (plan.isEmpty()) {
            return false;
        }
        remove(inventory, loose, plan.get().loose());
        remove(inventory, block, plan.get().blocks());
        long change = plan.get().change();
        while (change > 0) {
            int given = (int) Math.min(change, loose.getDefaultMaxStackSize());
            inventory.placeItemBackInInventory(new ItemStack(loose, given), Prediction.SERVER_ONLY);
            change -= given;
        }
        return true;
    }
}
```

`ShowOnlySlot.java`:

```java
package io.github.willrieske.spellcraft.inventing;

/**
 * A slot that only shows. Nothing can be taken from it, put into it or cloned from it by any of vanilla's clicks. All
 * three overrides are needed: every take asks {@code mayPickup} first, except the middle-click clone a creative
 * player has, which asks only {@code safeClone}.
 *
 * <p>Inventing spec §2.7.
 */
public final class ShowOnlySlot extends Slot {
    public ShowOnlySlot(Container container, int index, int x, int y) {
        super(container, index, x, y);
    }

    @Override
    public boolean mayPickup(Player player) {
        return false;
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return false;
    }

    @Override
    public ItemStack safeClone(Player player) {
        return ItemStack.EMPTY;
    }
}
```

- [x] **Step 6: Run the new GameTests**

Run: `./gradlew spotlessApply build`, then the three inner-loop runs:

```bash
./gradlew runGameTestServer "-PgameTests=spellcraft:inventing_slot_*"
./gradlew runGameTestServer "-PgameTests=spellcraft:inventing_wallet_*"
./gradlew runGameTestServer "-PgameTests=spellcraft:inventing_inventors_*"
```

Expected: `All 2 required tests passed :)`, `All 5 required tests passed :)` and `All 4 required tests passed :)`.

- [x] **Step 7: Run the full GameTest suite twice, then commit**

Run: `./gradlew runGameTestServer` (twice). Expected both times: Task 9's total + 11.

```bash
git add src/main/java/io/github/willrieske/spellcraft
```

```bash
git commit -m "feat(inventing): add the wallet, the free-inventor rule and the show-only slot" -m "GameTests: 11 required tests."
```

> **As built (`238d6c8`):** matches plan.

---

### Task 10b: The menu and its draft

**Files:**

- Create: `inventing/InventingMenu.java`
- Create: `gametest/InventingMenuGameTests.java`
- Modify: `inventing/ModInventing.java` (menu type), `inventing/InventingTableBlock.java` (opening), `inventing/Book.java` (`store()`), `gametest/InventingTestSupport.java`, `gametest/InventingSlotGameTests.java` (the preview test), `gametest/SpellcraftGameTests.java`, `assets/spellcraft/lang/en_us.json`

**Interfaces:**

- Consumes: everything in `inventing.rules`; `Book` (`snapshot`, the static `covers(BookStore.Snapshot)` and `byName(BookStore.Snapshot, String)`, `description`, `add`), `BookStore.Outcome`, `Books.of`; `InventionStacks.describe` / `copy` / `isCopy`; `PartReader`; `Part.of`; `ServerConfig.maxInventions()` / `maxInventionsPerPlayer()`; Task 10a's `Inventors.isFree`, `Wallet.covers` and `ShowOnlySlot`.
- Produces:
  - `ModInventing.MENUS`, `ModInventing.INVENTING_MENU` (`DeferredHolder<MenuType<?>, MenuType<InventingMenu>>`, id `spellcraft:inventing_table`).
  - `InventingMenu(int containerId, Inventory inventory)` (the client's), `InventingMenu(int containerId, Inventory inventory, ContainerLevelAccess access, Book book)` (the server's); `void setText(String name, String durability)`; `int data(int index)`; `boolean partsShown` (a public field the screen sets; always true on the server).
  - `InventingMenu` slot numbers: `SHAPE_SLOT = 0`, `POWER_SLOT = 1`, `RESULT_SLOT = 2`.
  - `InventingMenu` data indices: `DATA_EMERALDS = 0`, `DATA_NETHERITE = 1`, `DATA_CAN_PAY = 2` (bit `CAN_PAY_EMERALDS = 1`, bit `CAN_PAY_NETHERITE = 2`), `DATA_FREE = 3`, `DATA_REASON = 4`, `DATA_REASON_ARGUMENT = 5`, `DATA_KIND = 6`, `DATA_START_DURABILITY = 7`, `DATA_DURABILITY = 8`, `DATA_TAKES = 9`, `DATA_NUMBERS = 10`, `PER_NUMBER = 4` (steps, value in thousandths, next price, at ceiling: `DATA_NUMBERS + number.ordinal() * PER_NUMBER + 0..3`), `DATA_COUNT = 34`.
  - `InventingMenu` layout constants, which the screen draws its wells at: `SHAPE_X = 44`, `POWER_X = 80`, `PARTS_Y = 78`, `RESULT_X = 152`, `RESULT_Y = 106`, `INVENTORY_X = 8`, `INVENTORY_Y = 140`.
  - `InventingMenu.TITLE_KEY = "container.spellcraft.inventing_table"`, `InventingMenu.NOTICE_KEY = "message.spellcraft.inventing.notice"` (the notice itself is Task 10c's).
  - `public BookStore Book.store()`.
  - `InventingTestSupport.Table` (record `(ServerPlayer player, InventingMenu menu, Book book)` with `void click(ButtonIds.Action action, int argument)`, `void type(String name, String durability)`, `void parts(ItemStack shape, ItemStack power)`, `Reason reason()`, `ItemStack preview()`, `int data(int index)`), `static Table InventingTestSupport.table(ServerPlayer player)`, `static Table InventingTestSupport.ready(ServerPlayer player, String name)`.

How the menu works (Inventing spec §2.4 to §2.7, §10.1). The server's menu holds the draft in plain fields. Vanilla calls `broadcastChanges()` on a player's open menu every server tick; the menu overrides it to work everything out again first (`recompute`): the reason, the costs, the preview in the result slot, and the 34 data values the screen reads. Clicks on the screen arrive as `clickMenuButton(player, id)`; the two typed fields arrive through `setText` (Task 11's packet). The result slot only shows. A click on it arrives as the button `INVENT` or `INVENT_SHIFT`; this task decodes those two ids and ignores them (the menu cannot take anything yet), and Task 10c adds `take`.

One detail worth knowing before reading the code:

- **The preview's page id.** The preview is built from a description, and a description has a page id. A fresh random id every tick would make the preview a different stack every tick, and vanilla would resend the slot 20 times a second. So the menu keeps one id for its next page and makes a new one only after a take (Task 10c); until then it never changes. The menu also keeps the last description and the preview built from it, and reuses the preview while the description is equal, so vanilla's `ItemStack.matches` is an identity hit.

- [x] **Step 1: Write the test support**

In `InventingTestSupport.java`:

```java
    /**
     * One player at one Inventing Table menu with a book of its own. A mock player is never ticked, so every change
     * here ends by calling {@code broadcastChanges()}, as the server does each tick.
     *
     * @param player the player
     * @param menu the server's menu
     * @param book the menu's book, in memory
     */
    public record Table(ServerPlayer player, InventingMenu menu, Book book) {
        /** Clicks a menu button, then lets the menu work everything out. */
        public void click(ButtonIds.Action action, int argument) {
            menu.clickMenuButton(player, ButtonIds.encode(action, argument));
            menu.broadcastChanges();
        }

        /** Types both fields, then lets the menu work everything out. */
        public void type(String name, String durability) {
            menu.setText(name, durability);
            menu.broadcastChanges();
        }

        /** Puts stacks in the two part slots, then lets the menu work everything out. */
        public void parts(ItemStack shape, ItemStack power) {
            menu.getSlot(InventingMenu.SHAPE_SLOT).set(shape);
            menu.getSlot(InventingMenu.POWER_SLOT).set(power);
            menu.broadcastChanges();
        }

        /** The reason the menu shows. */
        public Reason reason() {
            return Reason.byIndex(menu.data(InventingMenu.DATA_REASON)).orElseThrow();
        }

        /** What the result slot holds. */
        public ItemStack preview() {
            return menu.getSlot(InventingMenu.RESULT_SLOT).getItem();
        }

        /** One of the menu's data values. */
        public int data(int index) {
            return menu.data(index);
        }
    }

    /** A new menu for {@code player}, with an empty inventory and an empty book of its own. */
    public static Table table(ServerPlayer player) {
        player.getInventory().clearContent();
        Book book = new Book(new MemoryBookStore());
        InventingMenu menu = new InventingMenu(1, player.getInventory(), ContainerLevelAccess.NULL, book);
        Table table = new Table(player, menu, book);
        menu.broadcastChanges();
        return table;
    }

    /** A table whose draft can be taken: a melee invention of a stick and a netherite sword, named {@code name}. */
    public static Table ready(ServerPlayer player, String name) {
        Table table = table(player);
        table.parts(new ItemStack(Items.STICK, 2), new ItemStack(Items.NETHERITE_SWORD));
        table.type(name, "");
        return table;
    }
```

- [x] **Step 2: Write the failing slot preview GameTest**

Task 10a left `InventingSlotGameTests` with a `SlotMenu` that stands in for the real menu. Now the same twenty clicks run against the real result slot. First two edits to the class:

- `private static final int RESULT = 2;` becomes `private static final int RESULT = InventingMenu.RESULT_SLOT;`, with the Javadoc "The slot under test in {@link SlotMenu} and the real menu's result slot; every scenario clicks it." `EMPTY_INVENTORY_SLOT = 3` stays: it is the first inventory slot in `SlotMenu` and in the real menu alike.
- `registerAll` gets a third registration, with `TICKS` and `PADDING` like the other two (the test counts dropped items within `PADDING / 2.0` blocks of its player, and a neighboring test's drop must not be counted):

```java
        SpellcraftGameTests.add(
                SHARED,
                "inventing_slot_preview_gives_nothing",
                TICKS,
                PADDING,
                InventingSlotGameTests::previewGivesNothing);
```

Then the test, on the real menu. It keeps all twenty scenarios: the scenario's `shown` field only matters for the control test and is unused here, because the real slot always holds the real preview and what is counted is `invention`.

```java
    /**
     * When the real menu shows a preview, clicking the result slot in each of vanilla's ways should take nothing: the
     * preview stays, the book gains no page, and no invention is anywhere else, in survival and in creative.
     *
     * <p>Method under test: {@link AbstractContainerMenu#clicked}, through the result slot of {@link InventingMenu}
     */
    static void previewGivesNothing(GameTestHelper helper) {
        for (ServerPlayer player : players(helper)) {
            for (Scenario scenario : scenarios()) {
                // Arrange
                InventingTestSupport.Table table = InventingTestSupport.ready(player, "Sunblade");
                table.menu().setCarried(scenario.carried().copy());
                player.getInventory().setItem(0, scenario.hotbar().copy());
                ItemStack preview = table.preview().copy();
                helper.assertFalse(preview.isEmpty(), "the draft shows a preview");
                Item invention = preview.getItem();

                // Act: the same clicks, aimed at the real result slot
                Rig rig = new Rig(player, table.menu());
                scenario.clicks().accept(rig);
                table.menu().broadcastChanges();

                // Assert
                String where = scenario.name() + " in " + player.gameMode().getName();
                helper.assertTrue(ItemStack.matches(table.preview(), preview), where + ": the preview stays");
                helper.assertValueEqual(outside(rig, invention), 0, where + ": no invention outside the slot");
                helper.assertValueEqual(table.book().covers().size(), 0, where + ": no page");
                dropped(rig).forEach(ItemEntity::discard);
            }
        }
        helper.succeed();
    }
```

This compiles because Task 10a's `Rig` already holds an `AbstractContainerMenu`, the scenarios already click `RESULT`, and `SlotMenu` puts its slot under test at 2 and its inventory at 3, where the real menu has them.

- [x] **Step 3: Write the failing menu GameTests**

`InventingMenuGameTests.java`. Every test below is `static void name(GameTestHelper helper)` and has the Javadoc shown. None of them clicks the invent button: taking is Task 10c.

```java
package io.github.willrieske.spellcraft.gametest;

/** GameTests for the Inventing Table's menu: opening, the draft, the reasons and what the screen is told. */
public final class InventingMenuGameTests {
    private static final int SWORD_DURABILITY = 2031;

    /** The menu slot of the player's first hotbar slot: the three menu slots, then 27 main-inventory slots. */
    private static final int FIRST_HOTBAR_SLOT = 30;

    private InventingMenuGameTests() {}

    static void registerAll() {
        SpellcraftGameTests.add(
                SHARED, "inventing_menu_opens_from_the_block", InventingMenuGameTests::opensFromTheBlock);
        SpellcraftGameTests.add(
                SHARED, "inventing_menu_parts_return_on_close", InventingMenuGameTests::partsReturnOnClose);
        SpellcraftGameTests.add(
                SHARED, "inventing_menu_parts_drop_after_log_out", InventingMenuGameTests::partsDropAfterLogOut);
        SpellcraftGameTests.add(
                SHARED, "inventing_menu_parts_drop_after_death", InventingMenuGameTests::partsDropAfterDeath);
        SpellcraftGameTests.add(
                SHARED,
                "inventing_menu_each_reason_empties_the_result",
                InventingMenuGameTests::eachReasonEmptiesTheResult);
        SpellcraftGameTests.add("config_mutation", "inventing_menu_limits", InventingMenuGameTests::limits);
        SpellcraftGameTests.add(
                SHARED, "inventing_menu_draft_keeps_and_resets", InventingMenuGameTests::draftKeepsAndResets);
        SpellcraftGameTests.add(
                SHARED, "inventing_menu_clicks_that_do_nothing", InventingMenuGameTests::clicksThatDoNothing);
        SpellcraftGameTests.add(
                SHARED, "inventing_menu_tells_the_screen_the_costs", InventingMenuGameTests::tellsTheScreenTheCosts);
        SpellcraftGameTests.add(
                SHARED,
                "inventing_menu_empties_when_the_name_is_taken",
                InventingMenuGameTests::emptiesWhenTheNameIsTaken);
        SpellcraftGameTests.add(
                SHARED,
                "inventing_menu_server_book_is_in_memory",
                InventingMenuGameTests::serverBookIsInMemory);
        SpellcraftGameTests.add(
                SHARED,
                "inventing_menu_preview_is_stable_between_ticks",
                InventingMenuGameTests::previewIsStableBetweenTicks);
        SpellcraftGameTests.add(
                SHARED, "inventing_menu_shift_click_routes_parts", InventingMenuGameTests::shiftClickRoutesParts);
        SpellcraftGameTests.add(SHARED, "inventing_menu_config_defaults", InventingMenuGameTests::configDefaults);
        SpellcraftGameTests.add(
                SHARED,
                "inventing_menu_first_frame_is_worked_out",
                InventingMenuGameTests::firstFrameIsWorkedOut);
    }

    private static ItemStack sword() {
        return new ItemStack(Items.NETHERITE_SWORD);
    }

    private static ItemStack stick() {
        return new ItemStack(Items.STICK);
    }

    private static int numberData(InventingTestSupport.Table table, InventionNumber number, int offset) {
        return table.data(InventingMenu.DATA_NUMBERS + number.ordinal() * InventingMenu.PER_NUMBER + offset);
    }

    /**
     * When an Inventing Table is asked for its menu, it should give an Inventing Table menu that is valid while the
     * block stands and the player is near, and not after the block is gone or the player has walked away.
     *
     * <p>Method under test: {@link InventingTableBlock#getMenuProvider} and {@link InventingMenu#stillValid}
     */
    static void opensFromTheBlock(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        MockPlayers.moveIntoTest(helper, player);
        BlockPos pos = new BlockPos(1, 1, 2);
        helper.setBlock(pos, ModInventing.INVENTING_TABLE.get());
        MenuProvider provider = helper.getBlockState(pos).getMenuProvider(helper.getLevel(), helper.absolutePos(pos));

        // Act
        AbstractContainerMenu menu = provider.createMenu(1, player.getInventory(), player);

        // Assert
        helper.assertTrue(menu instanceof InventingMenu, "an Inventing Table menu");
        helper.assertTrue(menu.stillValid(player), "valid beside the table");
        MockPlayers.moveTo(helper, player, new Vec3(1.5, 1, 30.5));
        helper.assertFalse(menu.stillValid(player), "not valid from far away");
        MockPlayers.moveIntoTest(helper, player);
        helper.setBlock(pos, Blocks.AIR);
        helper.assertFalse(menu.stillValid(player), "not valid once the block is gone");
        helper.succeed();
    }

    /**
     * When the menu closes, both parts should go back to the player's inventory, and the preview should not.
     *
     * <p>Method under test: {@link InventingMenu#removed}
     */
    static void partsReturnOnClose(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        InventingTestSupport.Table table = InventingTestSupport.ready(player, "Sunblade");
        helper.assertFalse(table.preview().isEmpty(), "a preview is showing");

        // Act
        table.menu().removed(player);

        // Assert
        Inventory inventory = player.getInventory();
        helper.assertValueEqual(inventory.countItem(Items.STICK), 2, "the sticks are back");
        helper.assertValueEqual(inventory.countItem(Items.NETHERITE_SWORD), 1, "the sword is back");
        helper.assertValueEqual(inventory.countItem(ModInventing.INVENTION.get()), 0, "the preview is not");
        helper.succeed();
    }

    /**
     * When the menu closes after the player logged out, both parts should drop at the player's feet. A mock player
     * has not logged out until {@code disconnect()} says so, and vanilla only drops for a player who has.
     *
     * <p>Method under test: {@link InventingMenu#removed}
     */
    static void partsDropAfterLogOut(GameTestHelper helper) {
        dropsAfter(helper, ServerPlayer::disconnect);
    }

    /**
     * When the menu closes after the player died, both parts should drop at the player's feet. A dead player's old
     * entity is removed with the reason {@code KILLED}, which is the state {@code PlayerList.respawn} leaves it in; a
     * health of 0 alone changes nothing for vanilla's drop-or-return choice.
     *
     * <p>Method under test: {@link InventingMenu#removed}
     */
    static void partsDropAfterDeath(GameTestHelper helper) {
        dropsAfter(helper, player -> player.remove(Entity.RemovalReason.KILLED));
    }

    /** Ends the player's session as {@code end} says, closes their menu, and checks that both parts dropped. */
    private static void dropsAfter(GameTestHelper helper, Consumer<ServerPlayer> end) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        MockPlayers.moveIntoTest(helper, player);
        InventingTestSupport.Table table = InventingTestSupport.ready(player, "Sunblade");
        end.accept(player);

        // Act
        table.menu().removed(player);

        // Assert
        List<ItemEntity> entities = helper.getLevel()
                .getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(3.0));
        helper.assertTrue(entities.stream().anyMatch(entity -> entity.getItem().is(Items.STICK)), "the sticks dropped");
        helper.assertTrue(
                entities.stream().anyMatch(entity -> entity.getItem().is(Items.NETHERITE_SWORD)), "the sword dropped");
        helper.assertValueEqual(player.getInventory().countItem(Items.STICK), 0, "nothing went to the inventory");
        entities.forEach(ItemEntity::discard);
        helper.succeed();
    }

    /**
     * When each check of the result check fails in turn, the result slot should be empty and the reason should be
     * that check's; when all pass, the slot should hold a preview.
     *
     * <p>Method under test: {@link InventingMenu#broadcastChanges}
     */
    static void eachReasonEmptiesTheResult(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        InventingTestSupport.Table table = InventingTestSupport.table(player);
        ItemStack copy = InventingTestSupport.copy(Kind.MELEE, Items.STICK, Items.NETHERITE_SWORD, Map.of(), 100);
        table.book()
                .add(
                        InventingTestSupport.describe(
                                Kind.MELEE, Items.BONE, Items.IRON_SWORD, Map.of(), 250, "Taken"),
                        1000,
                        50,
                        false);
        table.type("Sunblade", "");

        // Act & Assert, one check at a time
        expect(helper, table, Reason.NO_SHAPE);
        table.parts(stick(), ItemStack.EMPTY);
        expect(helper, table, Reason.NO_POWER);
        table.parts(stick(), copy);
        expect(helper, table, Reason.PART_IS_INVENTION);
        table.parts(stick(), stick());
        table.click(ButtonIds.Action.SET_KIND, Kind.TOOL.ordinal());
        expect(helper, table, Reason.POWER_NOT_TOOL);
        table.click(ButtonIds.Action.SET_KIND, Kind.FOOD.ordinal());
        expect(helper, table, Reason.POWER_NOT_FOOD);
        table.click(ButtonIds.Action.SET_KIND, Kind.MELEE.ordinal());
        table.parts(stick(), sword());
        table.type("Sunblade", "0");
        expect(helper, table, Reason.BAD_DURABILITY);
        helper.assertValueEqual(
                table.data(InventingMenu.DATA_REASON_ARGUMENT),
                (int) DurabilityRule.bound(SWORD_DURABILITY),
                "the reason names the largest durability");
        table.type("", "");
        expect(helper, table, Reason.NO_NAME);
        table.type("Sun\tblade", "");
        expect(helper, table, Reason.BAD_NAME);
        table.type("TAKEN", "");
        expect(helper, table, Reason.NAME_TAKEN);
        table.type("Sunblade", "");
        table.click(ButtonIds.Action.STEP_UP, InventionNumber.DAMAGE.ordinal());
        expect(helper, table, Reason.CANNOT_PAY);
        table.click(ButtonIds.Action.STEP_DOWN, InventionNumber.DAMAGE.ordinal());
        helper.assertValueEqual(table.reason(), Reason.NONE, "every check passes");
        helper.assertTrue(InventionStacks.isCopy(table.preview()), "the result slot holds a preview");
        helper.assertValueEqual(table.preview().getHoverName().getString(), "Sunblade", "named as typed");
        helper.succeed();
    }

    private static void expect(GameTestHelper helper, InventingTestSupport.Table table, Reason reason) {
        helper.assertValueEqual(table.reason(), reason, "the reason");
        helper.assertTrue(table.preview().isEmpty(), "no preview while " + reason);
    }

    /**
     * When the book is full or the player has made all they may, the result should be empty with that reason; a free
     * inventor should not be stopped by the per-player limit.
     *
     * <p>Method under test: {@link InventingMenu#broadcastChanges}
     */
    static void limits(GameTestHelper helper) {
        // Arrange
        ServerPlayer payer = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        ServerPlayer creator = MockPlayers.inLevel(helper, GameType.CREATIVE);
        InventingTestSupport.Table paying = InventingTestSupport.ready(payer, "Sunblade");
        InventingTestSupport.Table free = InventingTestSupport.ready(creator, "Sunblade");
        for (InventingTestSupport.Table table : List.of(paying, free)) {
            Description own = InventionStacks.describe(
                    Kind.MELEE, stick(), sword(), Map.of(), 100, "Mine", "x", table.player().getUUID(),
                    UUID.randomUUID());
            table.book().add(own, 1000, 50, true);
        }

        // Act & Assert
        GameTestSupport.withConfig(ServerConfig.MAX_INVENTIONS_PER_PLAYER, 1, () -> {
            paying.menu().broadcastChanges();
            free.menu().broadcastChanges();
            helper.assertValueEqual(paying.reason(), Reason.PLAYER_FULL, "a paying player is stopped");
            helper.assertTrue(paying.preview().isEmpty(), "and gets no preview");
            helper.assertValueEqual(free.reason(), Reason.NONE, "a free inventor is not");
        });
        GameTestSupport.withConfig(ServerConfig.MAX_INVENTIONS, 1, () -> {
            paying.menu().broadcastChanges();
            free.menu().broadcastChanges();
            helper.assertValueEqual(paying.reason(), Reason.BOOK_FULL, "the book is full for a paying player");
            helper.assertValueEqual(free.reason(), Reason.BOOK_FULL, "and for a free inventor");
        });
        helper.succeed();
    }

    /**
     * When the kind changes, every number's steps should go back to 0 and the name and a typed durability should
     * stay; when a part changes, the steps should stay and a durability that was never typed should follow the new
     * part.
     *
     * <p>Method under test: {@link InventingMenu#clickMenuButton}
     */
    static void draftKeepsAndResets(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.CREATIVE);
        InventingTestSupport.Table table = InventingTestSupport.ready(player, "Sunblade");
        table.click(ButtonIds.Action.STEP_UP, InventionNumber.DAMAGE.ordinal());
        table.click(ButtonIds.Action.STEP_UP, InventionNumber.DAMAGE.ordinal());

        // Act & Assert: a new power part keeps the steps and moves the durability
        table.parts(stick(), new ItemStack(Items.IRON_SWORD));
        helper.assertValueEqual(numberData(table, InventionNumber.DAMAGE, 0), 2, "steps stay");
        helper.assertValueEqual(numberData(table, InventionNumber.DAMAGE, 1), 9000, "6 damage plus two steps of 1.5");
        helper.assertValueEqual(table.data(InventingMenu.DATA_DURABILITY), 250, "durability follows the new part");

        // Act & Assert: a new kind resets the steps and keeps the typed durability and the name
        table.parts(stick(), sword());
        table.type("Sunblade", Integer.toString(SWORD_DURABILITY + 508));
        table.click(ButtonIds.Action.SET_KIND, Kind.TOOL.ordinal());
        helper.assertValueEqual(table.data(InventingMenu.DATA_KIND), Kind.TOOL.ordinal(), "the kind changed");
        helper.assertValueEqual(numberData(table, InventionNumber.DAMAGE, 0), 0, "steps reset");
        helper.assertValueEqual(
                table.data(InventingMenu.DATA_DURABILITY), SWORD_DURABILITY + 508, "the typed durability stays");
        helper.assertValueEqual(table.reason(), Reason.NONE, "the name stays, and every check passes");
        helper.succeed();
    }

    /**
     * When {@code <} is clicked at 0 steps, {@code >} at a ceiling, a kind that is not built yet, a number of another
     * kind, or an id that decodes to nothing, the draft should not change.
     *
     * <p>Method under test: {@link InventingMenu#clickMenuButton}
     */
    static void clicksThatDoNothing(GameTestHelper helper) {
        // Arrange: bread starts at 5 hunger; twelve steps of 1.25 reach the ceiling of 20
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.CREATIVE);
        InventingTestSupport.Table table = InventingTestSupport.table(player);
        table.parts(stick(), new ItemStack(Items.BREAD));
        table.click(ButtonIds.Action.SET_KIND, Kind.FOOD.ordinal());

        // Act
        table.click(ButtonIds.Action.STEP_DOWN, InventionNumber.HUNGER.ordinal());
        for (int click = 0; click < 20; click++) {
            table.click(ButtonIds.Action.STEP_UP, InventionNumber.HUNGER.ordinal());
        }
        table.click(ButtonIds.Action.STEP_UP, InventionNumber.DAMAGE.ordinal());
        table.click(ButtonIds.Action.SET_KIND, Kind.THROWN.ordinal());
        table.click(ButtonIds.Action.SET_KIND, 99);
        boolean unknownAction = table.menu().clickMenuButton(player, 7 << 16);
        boolean negativeId = table.menu().clickMenuButton(player, -5);
        table.menu().broadcastChanges();

        // Assert
        helper.assertFalse(unknownAction, "an unknown action is refused, so vanilla sends nothing");
        helper.assertFalse(negativeId, "a negative id is refused too");
        helper.assertValueEqual(numberData(table, InventionNumber.HUNGER, 0), 12, "steps stop at the ceiling");
        helper.assertValueEqual(numberData(table, InventionNumber.HUNGER, 1), 20000, "hunger 20");
        helper.assertValueEqual(numberData(table, InventionNumber.HUNGER, 3), 1, "marked as at its ceiling");
        helper.assertValueEqual(numberData(table, InventionNumber.DAMAGE, 0), 0, "a number of another kind is ignored");
        helper.assertValueEqual(table.data(InventingMenu.DATA_KIND), Kind.FOOD.ordinal(), "the kind is unchanged");
        helper.succeed();
    }

    /**
     * When a paying player sets one damage step and one quarter more durability, the screen should be told 1 emerald,
     * 1 netherite, a next step of 2, and that neither can be paid; unlimited should be 128 netherite; a free inventor
     * should be told they are free.
     *
     * <p>Method under test: {@link InventingMenu#broadcastChanges}
     */
    static void tellsTheScreenTheCosts(GameTestHelper helper) {
        // Arrange
        ServerPlayer payer = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        InventingTestSupport.Table table = InventingTestSupport.ready(payer, "Sunblade");

        // Act
        table.click(ButtonIds.Action.STEP_UP, InventionNumber.DAMAGE.ordinal());
        table.type("Sunblade", Integer.toString(SWORD_DURABILITY + 508));

        // Assert
        helper.assertValueEqual(table.data(InventingMenu.DATA_EMERALDS), 1, "emeralds");
        helper.assertValueEqual(table.data(InventingMenu.DATA_NETHERITE), 1, "netherite");
        helper.assertValueEqual(table.data(InventingMenu.DATA_CAN_PAY), 0, "cannot pay either");
        helper.assertValueEqual(table.data(InventingMenu.DATA_FREE), 0, "not free");
        helper.assertValueEqual(numberData(table, InventionNumber.DAMAGE, 1), 10000, "damage 10");
        helper.assertValueEqual(numberData(table, InventionNumber.DAMAGE, 2), 2, "the next step costs 2");
        helper.assertValueEqual(table.data(InventingMenu.DATA_START_DURABILITY), SWORD_DURABILITY, "start");
        table.type("Sunblade", "oo");
        helper.assertValueEqual(table.data(InventingMenu.DATA_NETHERITE), 128, "unlimited costs 128");
        helper.assertValueEqual(table.data(InventingMenu.DATA_DURABILITY), Prices.UNLIMITED, "unlimited");
        ServerPlayer creator = MockPlayers.inLevel(helper, GameType.CREATIVE);
        helper.assertValueEqual(
                InventingTestSupport.ready(creator, "Other").data(InventingMenu.DATA_FREE), 1, "creative is free");
        helper.succeed();
    }

    /**
     * When another player takes the name while the screen is open, the result should empty on the next tick.
     *
     * <p>Method under test: {@link InventingMenu#broadcastChanges}
     */
    static void emptiesWhenTheNameIsTaken(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        InventingTestSupport.Table table = InventingTestSupport.ready(player, "Sunblade");
        helper.assertFalse(table.preview().isEmpty(), "a preview is showing");

        // Act
        table.book()
                .add(
                        InventingTestSupport.describe(
                                Kind.MELEE, Items.BONE, Items.IRON_SWORD, Map.of(), 250, "SUNBLADE"),
                        1000,
                        50,
                        false);
        table.menu().broadcastChanges();

        // Assert
        expect(helper, table, Reason.NAME_TAKEN);
        helper.succeed();
    }

    /**
     * When the GameTest server is asked for its book, the book should be kept in memory, so a test run never writes
     * the game folder's book file.
     *
     * <p>Method under test: {@link Books#of}
     */
    static void serverBookIsInMemory(GameTestHelper helper) {
        helper.assertTrue(
                Books.of(helper.getLevel().getServer()).store() instanceof MemoryBookStore, "kept in memory");
        helper.succeed();
    }

    /**
     * When the draft is worked out twice with nothing changed, the result slot should hold an equal preview both
     * times, so vanilla sends the slot once and not every tick.
     *
     * <p>Method under test: {@link InventingMenu#broadcastChanges}
     */
    static void previewIsStableBetweenTicks(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        InventingTestSupport.Table table = InventingTestSupport.ready(player, "Sunblade");
        ItemStack first = table.preview().copy();

        // Act
        table.menu().broadcastChanges();

        // Assert
        helper.assertFalse(first.isEmpty(), "a preview is showing");
        helper.assertTrue(ItemStack.matches(first, table.preview()), "the same preview a tick later");
        helper.succeed();
    }

    /**
     * When the player shift-clicks inventory items, a shape and a power part should go to their own slots and a third
     * item should stay; when they shift-click a part, it should go back to the inventory; when they shift-click the
     * preview, nothing should move.
     *
     * <p>Method under test: {@link InventingMenu#quickMoveStack}
     */
    static void shiftClickRoutesParts(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        InventingTestSupport.Table table = InventingTestSupport.table(player);
        InventingMenu menu = table.menu();
        player.getInventory().setItem(0, stick());
        player.getInventory().setItem(1, sword());
        player.getInventory().setItem(2, new ItemStack(Items.DIRT));
        table.type("Sunblade", "");

        // Act: shift-click the three inventory items
        for (int slot = 0; slot < 3; slot++) {
            menu.clicked(FIRST_HOTBAR_SLOT + slot, 0, ContainerInput.QUICK_MOVE, player);
        }
        menu.broadcastChanges();

        // Assert: the parts went to their slots, the third item stayed, and the draft shows a preview
        helper.assertTrue(menu.getSlot(InventingMenu.SHAPE_SLOT).getItem().is(Items.STICK), "the stick is the shape");
        helper.assertTrue(
                menu.getSlot(InventingMenu.POWER_SLOT).getItem().is(Items.NETHERITE_SWORD), "the sword is the power");
        helper.assertValueEqual(player.getInventory().countItem(Items.DIRT), 1, "the third item stays");
        helper.assertFalse(table.preview().isEmpty(), "the draft shows a preview");

        // Act & Assert: the preview does not move
        ItemStack preview = table.preview().copy();
        menu.clicked(InventingMenu.RESULT_SLOT, 0, ContainerInput.QUICK_MOVE, player);
        helper.assertTrue(ItemStack.matches(table.preview(), preview), "the preview stays");
        helper.assertValueEqual(player.getInventory().countItem(ModInventing.INVENTION.get()), 0, "none was moved");

        // Act & Assert: each part goes back to the inventory
        menu.clicked(InventingMenu.SHAPE_SLOT, 0, ContainerInput.QUICK_MOVE, player);
        menu.clicked(InventingMenu.POWER_SLOT, 0, ContainerInput.QUICK_MOVE, player);
        helper.assertValueEqual(player.getInventory().countItem(Items.STICK), 1, "the stick is back");
        helper.assertValueEqual(player.getInventory().countItem(Items.NETHERITE_SWORD), 1, "the sword is back");
        helper.assertTrue(menu.getSlot(InventingMenu.SHAPE_SLOT).getItem().isEmpty(), "the shape slot is empty");
        helper.assertTrue(menu.getSlot(InventingMenu.POWER_SLOT).getItem().isEmpty(), "the power slot is empty");
        helper.succeed();
    }

    /**
     * When the config is read with no change, the book should hold 1000 inventions by default and a player may make
     * 50.
     *
     * <p>Method under test: {@link ServerConfig#MAX_INVENTIONS} and {@link ServerConfig#MAX_INVENTIONS_PER_PLAYER}
     */
    static void configDefaults(GameTestHelper helper) {
        helper.assertValueEqual(ServerConfig.MAX_INVENTIONS.getDefault(), 1000, "the book's default");
        helper.assertValueEqual(ServerConfig.MAX_INVENTIONS_PER_PLAYER.getDefault(), 50, "each player's default");
        helper.succeed();
    }

    /**
     * When a server's menu has just been made and nothing has ticked, it should already have worked out its data, so
     * the first frame the screen gets is not all zeros.
     *
     * <p>Method under test: {@link InventingMenu#InventingMenu(int, Inventory, ContainerLevelAccess, Book)}
     */
    static void firstFrameIsWorkedOut(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);

        // Act: no broadcastChanges call
        InventingMenu menu = new InventingMenu(
                1, player.getInventory(), ContainerLevelAccess.NULL, new Book(new MemoryBookStore()));

        // Assert
        helper.assertValueEqual(
                menu.data(InventingMenu.DATA_REASON), Reason.NO_SHAPE.ordinal(), "the reason is already there");
        helper.assertValueEqual(
                menu.data(InventingMenu.DATA_START_DURABILITY),
                PartReader.DEFAULT_DURABILITY,
                "so is the bare-hand durability");
        helper.succeed();
    }
}
```

`FIRST_HOTBAR_SLOT = 30` is read off `AbstractContainerMenu.addStandardInventorySlots`: the menu's three slots, then the 27 main-inventory slots, then the 9 hotbar slots.

Add `InventingMenuGameTests.registerAll();` at the end of `SpellcraftGameTests`'s static block.

- [x] **Step 4: Run to see it fail**

Run: `./gradlew compileJava`
Expected: FAIL (compilation: `InventingMenu` and `Book.store()` do not exist).

- [x] **Step 5: Write `InventingMenu`**

```java
package io.github.willrieske.spellcraft.inventing;

/**
 * The Inventing Table's menu. The server's copy holds the draft and decides everything; the client's copy holds only
 * the slots and the data values vanilla syncs to it.
 *
 * <p>Inventing spec §2.4 to §2.7, §10.1.
 */
public final class InventingMenu extends AbstractContainerMenu {
    public static final int SHAPE_SLOT = 0;
    public static final int POWER_SLOT = 1;
    public static final int RESULT_SLOT = 2;

    /** The first of the player's inventory slots in this menu. */
    private static final int INVENTORY_START = 3;

    public static final int DATA_EMERALDS = 0;
    public static final int DATA_NETHERITE = 1;
    public static final int DATA_CAN_PAY = 2;
    public static final int DATA_FREE = 3;
    public static final int DATA_REASON = 4;
    public static final int DATA_REASON_ARGUMENT = 5;
    public static final int DATA_KIND = 6;
    public static final int DATA_START_DURABILITY = 7;
    public static final int DATA_DURABILITY = 8;
    public static final int DATA_TAKES = 9;
    public static final int DATA_NUMBERS = 10;
    public static final int PER_NUMBER = 4;
    public static final int DATA_COUNT = DATA_NUMBERS + InventionNumber.values().length * PER_NUMBER;

    /** The bit of {@link #DATA_CAN_PAY} that says the emeralds can be paid. */
    public static final int CAN_PAY_EMERALDS = 1;

    /** The bit of {@link #DATA_CAN_PAY} that says the netherite can be paid. */
    public static final int CAN_PAY_NETHERITE = 2;

    public static final String TITLE_KEY = "container.spellcraft.inventing_table";
    public static final String NOTICE_KEY = "message.spellcraft.inventing.notice";

    /** Where the slots are drawn; the screen draws its wells at the same places. */
    public static final int SHAPE_X = 44;
    public static final int POWER_X = 80;
    public static final int PARTS_Y = 78;
    public static final int RESULT_X = 152;
    public static final int RESULT_Y = 106;
    public static final int INVENTORY_X = 8;
    public static final int INVENTORY_Y = 140;

    /** Whether the two part slots are in view. The screen clears it on other tabs; the server never does. */
    public boolean partsShown = true;

    private final Container parts = new SimpleContainer(2);
    private final Container result = new SimpleContainer(1);
    private final ContainerData data = new SimpleContainerData(DATA_COUNT);
    private final ContainerLevelAccess access;
    private final Player player;
    private final @Nullable Book book;

    private Kind kind = Kind.MELEE;
    private final Map<InventionNumber, Integer> steps = new EnumMap<>(InventionNumber.class);
    private String name = "";
    private String durabilityText = "";
    private int takes;
    private UUID nextPageId = UUID.randomUUID();
    private @Nullable Description lastDescription;
    private ItemStack lastPreview = ItemStack.EMPTY;

    /** The client's menu. */
    public InventingMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, ContainerLevelAccess.NULL, null);
    }

    /** The server's menu, for the table at {@code access}, writing to {@code book}. */
    public InventingMenu(int containerId, Inventory inventory, ContainerLevelAccess access, @Nullable Book book) {
        super(ModInventing.INVENTING_MENU.get(), containerId);
        this.access = access;
        this.player = inventory.player;
        this.book = book;
        addSlot(new PartSlot(parts, SHAPE_SLOT, SHAPE_X, PARTS_Y));
        addSlot(new PartSlot(parts, POWER_SLOT, POWER_X, PARTS_Y));
        addSlot(new ShowOnlySlot(result, 0, RESULT_X, RESULT_Y));
        addStandardInventorySlots(inventory, INVENTORY_X, INVENTORY_Y);
        addDataSlots(data);
        // vanilla sends every slot and data value when the menu opens, before the first tick: work them out now
        refresh();
    }

    /** A part slot, hidden while the screen shows another tab. */
    private final class PartSlot extends Slot {
        PartSlot(Container container, int index, int x, int y) {
            super(container, index, x, y);
        }

        @Override
        public boolean isActive() {
            return partsShown;
        }
    }

    /** One of the data values the screen reads. */
    public int data(int index) {
        return data.get(index);
    }

    /** Sets the two typed fields. The packet's codec has already limited their lengths. */
    public void setText(String name, String durability) {
        this.name = name;
        this.durabilityText = durability;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, ModInventing.INVENTING_TABLE.get());
    }

    /** Works the draft out again, then lets vanilla send whatever changed. The server calls this every tick. */
    @Override
    public void broadcastChanges() {
        refresh();
        super.broadcastChanges();
    }

    /** Works the draft out again when this is the server's menu; the client's has no book and nothing to work out. */
    private void refresh() {
        if (player instanceof ServerPlayer inventor && book != null) {
            recompute(inventor, book);
        }
    }

    private int steps(InventionNumber number) {
        return steps.getOrDefault(number, 0);
    }

    /**
     * Works out the reason, the costs, the preview and every data value from the draft, and returns the reason.
     * Inventing spec §2.6. The book is read once, through one snapshot, so a busy book file costs one failed read a
     * tick and not one for each question.
     */
    private Reason recompute(ServerPlayer inventor, Book book) {
        BookStore.Snapshot snapshot = book.snapshot();
        ItemStack shape = parts.getItem(SHAPE_SLOT);
        ItemStack power = parts.getItem(POWER_SLOT);
        boolean free = Inventors.isFree(inventor);
        int startDurability = PartReader.startDurability(power);
        DurabilityRule.Parsed durability = DurabilityRule.parse(durabilityText, startDurability);

        long emeralds = 0;
        for (InventionNumber number : kind.numbers()) {
            emeralds = Prices.add(emeralds, Prices.emeralds(steps(number)));
        }
        long netherite = durability.valid() ? Prices.netherite(startDurability, durability.durability()) : 0;
        Inventory inventory = inventor.getInventory();
        boolean canEmeralds = free || Wallet.covers(inventory, Items.EMERALD, Items.EMERALD_BLOCK, emeralds);
        boolean canNetherite =
                free || Wallet.covers(inventory, Items.NETHERITE_INGOT, Items.NETHERITE_BLOCK, netherite);

        String clean = NameRule.clean(name);
        Optional<Description> drafted = shape.isEmpty() || power.isEmpty() || !durability.valid()
                ? Optional.empty()
                : Optional.of(InventionStacks.describe(
                        kind,
                        shape,
                        power,
                        steps,
                        durability.durability(),
                        clean,
                        inventor.getGameProfile().name(),
                        inventor.getUUID(),
                        nextPageId));
        Optional<Description> own = drafted.flatMap(draft -> ownPage(book, snapshot, inventor, clean, draft));
        Reason reason = ResultCheck.first(new ResultCheck.Inputs(
                !shape.isEmpty(),
                !power.isEmpty(),
                InventionStacks.isCopy(shape) || InventionStacks.isCopy(power),
                kind,
                PartReader.isTool(power),
                PartReader.isFood(power),
                durability.valid(),
                NameRule.check(name),
                own.isPresent(),
                BookRules.room(
                        Book.covers(snapshot),
                        clean,
                        inventor.getUUID(),
                        ServerConfig.maxInventions(),
                        ServerConfig.maxInventionsPerPlayer(),
                        free),
                canEmeralds && canNetherite));

        // The preview is built from the page when there is one, so every copy of one invention is the same. It is
        // built again only when the description changes: an equal description keeps the same stack, so vanilla's
        // ItemStack.matches finds it identical and sends nothing.
        if (reason.ok()) {
            Description shown = own.or(() -> drafted).orElseThrow();
            if (!shown.equals(lastDescription)) {
                lastDescription = shown;
                lastPreview = InventionStacks.copy(shown);
            }
            result.setItem(0, lastPreview);
        } else {
            result.setItem(0, ItemStack.EMPTY);
        }

        data.set(DATA_EMERALDS, clamp(emeralds));
        data.set(DATA_NETHERITE, clamp(netherite));
        data.set(DATA_CAN_PAY, (canEmeralds ? CAN_PAY_EMERALDS : 0) | (canNetherite ? CAN_PAY_NETHERITE : 0));
        data.set(DATA_FREE, free ? 1 : 0);
        data.set(DATA_REASON, reason.ordinal());
        data.set(DATA_REASON_ARGUMENT, clamp(DurabilityRule.bound(startDurability)));
        data.set(DATA_KIND, kind.ordinal());
        data.set(DATA_START_DURABILITY, startDurability);
        data.set(DATA_DURABILITY, durability.valid() ? durability.durability() : startDurability);
        data.set(DATA_TAKES, takes);
        for (InventionNumber number : InventionNumber.values()) {
            int at = DATA_NUMBERS + number.ordinal() * PER_NUMBER;
            double start = PartReader.start(power, number);
            int taken = steps(number);
            data.set(at, taken);
            data.set(at + 1, clamp(Math.round(number.value(start, taken) * 1000.0)));
            data.set(at + 2, clamp(Prices.nextStep(taken)));
            data.set(at + 3, number.atCeiling(start, taken) ? 1 : 0);
        }
        return reason;
    }

    /** A price or a value as a data value: the largest one when it does not fit. */
    private static int clamp(long value) {
        return (int) Math.min(value, Integer.MAX_VALUE);
    }

    /**
     * The page the player is making again, if the typed name is the name of a page they invented and the draft is
     * that same invention. {@code snapshot} is the one book read of this tick.
     */
    private static Optional<Description> ownPage(
            Book book, BookStore.Snapshot snapshot, ServerPlayer inventor, String name, Description draft) {
        return Book.byName(snapshot, name)
                .filter(page -> page.cover().inventorId().equals(inventor.getUUID()))
                .flatMap(book::description)
                .filter(page -> page.body().sameInvention(draft.body()));
    }

    /**
     * A click on one of the screen's buttons. An id that decodes to nothing, or to something the draft does not allow,
     * changes nothing and returns false, so vanilla sends nothing.
     */
    @Override
    public boolean clickMenuButton(Player clicker, int id) {
        if (!(clicker instanceof ServerPlayer) || book == null) {
            return false;
        }
        Optional<ButtonIds.Click> click = ButtonIds.decode(id);
        if (click.isEmpty()) {
            return false;
        }
        int argument = click.get().argument();
        switch (click.get().action()) {
            case SET_KIND -> Kind.byIndex(argument).filter(Kind::available).ifPresent(this::setKind);
            case STEP_UP -> number(argument).ifPresent(this::stepUp);
            case STEP_DOWN -> number(argument)
                    .ifPresent(number -> steps.computeIfPresent(number, (key, taken) -> taken > 1 ? taken - 1 : null));
            case INVENT, INVENT_SHIFT -> {
                // Decoded and ignored until Task 10c adds `take`.
                return false;
            }
        }
        return true;
    }

    private void setKind(Kind chosen) {
        if (chosen != kind) {
            kind = chosen;
            steps.clear();
        }
    }

    /** The number at a wire position, when the draft's kind has it. */
    private Optional<InventionNumber> number(int index) {
        return InventionNumber.byIndex(index).filter(number -> kind.numbers().contains(number));
    }

    private void stepUp(InventionNumber number) {
        double start = PartReader.start(parts.getItem(POWER_SLOT), number);
        if (!number.atCeiling(start, steps(number))) {
            steps.put(number, steps(number) + 1);
        }
    }

    /** Shift-click: a part goes back to the inventory, an inventory item goes to a part slot. The result stays. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (index == RESULT_SLOT || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        boolean moved = index < INVENTORY_START
                ? moveItemStackTo(stack, INVENTORY_START, slots.size(), true)
                : moveItemStackTo(stack, SHAPE_SLOT, RESULT_SLOT, false);
        if (!moved) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return before;
    }

    /** Gives both parts back, or drops them after a log-out or a death. The preview is nobody's and is not given. */
    @Override
    public void removed(Player player) {
        super.removed(player);
        if (player instanceof ServerPlayer) {
            clearContainer(player, parts);
        }
    }
}
```

Things to know as you write it:

- `inventor.getGameProfile().name()` is a record accessor in 26.3 (older code has `getName()`).
- `recompute` runs once a tick for each open screen, takes one `book.snapshot()` and answers every question about the book from it (`Book.covers(snapshot)`, `Book.byName(snapshot, name)`). That is what keeps a busy book file at one failed read a tick, and the read each tick is what makes "a name another player just took shows at once" true across two games on one folder.
- For an empty power slot the number data are the bare-hand values (damage 1.0, attack speed 4.0, shot speed 2.5, mining speed 1.0, hunger and saturation 0), and the start durability is 16: `PartReader.startDurability` of an empty stack reads the components of air and falls back to its default. `firstFrameIsWorkedOut` checks the 16.
- The constructor ends with `refresh()` because `ServerPlayer.openMenu` sends every slot and data value before the first tick; without it the screen's first frame would hold 34 zeros.
- An INVENT button changes nothing in this task (`clickMenuButton` returns false for both ids); `owedEmeralds`, `owedNetherite`, the store's sticky refusal and `take` arrive in Task 10c.

Add to `Book.java` (Task 6's class) the accessor the test uses:

```java
    /** The store beneath this book. */
    public BookStore store() {
        return store;
    }
```

- [x] **Step 6: Register the menu type and open it from the block**

In `ModInventing.java`:

```java
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, Spellcraft.MODID);

    /** The Inventing Table's menu. */
    public static final DeferredHolder<MenuType<?>, MenuType<InventingMenu>> INVENTING_MENU = MENUS.register(
            "inventing_table", () -> new MenuType<>(InventingMenu::new, FeatureFlags.DEFAULT_FLAGS));
```

and `MENUS.register(modEventBus);` in `register`.

In `InventingTableBlock.java`, as `CraftingTableBlock` does it:

```java
    /** The screen's title. */
    private static final Component TITLE = Component.translatable(InventingMenu.TITLE_KEY);

    @Override
    protected InteractionResult useWithoutItem(
            BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide()) {
            player.openMenu(state.getMenuProvider(level, pos));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected MenuProvider getMenuProvider(BlockState state, Level level, BlockPos pos) {
        return new SimpleMenuProvider(
                (containerId, inventory, player) -> new InventingMenu(
                        containerId, inventory, ContainerLevelAccess.create(level, pos), Books.of(level.getServer())),
                TITLE);
    }
```

The provider is also built on the client (`BlockBehaviour.showAsInteractableInSpectatorMode` calls `getMenuProvider` on whatever level it is given), so `Books.of` must stay inside the lambda: the lambda runs only in `createMenu`, on the server, where `level.getServer()` is not null.

In `en_us.json`, insert these lines directly after the `"block.spellcraft.inventing_table"` line Task 9 added, never at the end of the file (the file's last line has no comma, and a comma before the closing brace makes the file invalid JSON, so every string in the mod would show as a raw key). They are the title, the notice (sent by Task 10c) and one line per `Reason` (the keys are `Reason.key()`); the two store messages are the spec's text (Inventing spec §8.1). Every line ends in a comma because the lines after it in the file follow:

```json
  "container.spellcraft.inventing_table": "Inventing Table",
  "message.spellcraft.inventing.notice": "%s invented the %s!",
  "message.spellcraft.inventing.none": "",
  "message.spellcraft.inventing.make_again": "You invented this. Taking it makes another copy.",
  "message.spellcraft.inventing.no_shape": "Put in a shape part.",
  "message.spellcraft.inventing.no_power": "Put in a power part.",
  "message.spellcraft.inventing.part_is_invention": "An invention cannot be a part.",
  "message.spellcraft.inventing.power_not_tool": "A tool invention needs a tool as its power part.",
  "message.spellcraft.inventing.power_not_food": "A food invention needs a food as its power part.",
  "message.spellcraft.inventing.bad_durability": "Durability must be a number from 1 to %s, or oo.",
  "message.spellcraft.inventing.no_name": "Type a name.",
  "message.spellcraft.inventing.bad_name": "That name cannot be used.",
  "message.spellcraft.inventing.name_taken": "That name is taken.",
  "message.spellcraft.inventing.book_full": "The book of inventions is full.",
  "message.spellcraft.inventing.player_full": "You have made all the inventions you may.",
  "message.spellcraft.inventing.cannot_pay": "You cannot pay for this yet.",
  "message.spellcraft.inventing.not_saved": "The book of inventions could not be saved.",
  "message.spellcraft.inventing.not_read": "The book of inventions could not be read. Try again.",
  "message.spellcraft.inventing.newer_book": "The book of inventions was made by a newer version of Spellcraft.",
```

- [x] **Step 7: Run the new GameTests**

Run: `./gradlew spotlessApply build`, then the inner-loop runs:

```bash
./gradlew runGameTestServer "-PgameTests=spellcraft:inventing_menu_*"
./gradlew runGameTestServer "-PgameTests=spellcraft:inventing_slot_*"
```

Expected: `All 15 required tests passed :)` and `All 3 required tests passed :)` (the two slot tests of Task 10a and the new preview test).

- [x] **Step 8: Run the full GameTest suite twice, then commit**

Run: `./gradlew runGameTestServer` (twice). Expected both times: Task 10a's total + 16 (15 menu tests and the slot preview test).

```bash
git add src/main/java/io/github/willrieske/spellcraft src/main/resources/assets/spellcraft/lang/en_us.json
```

```bash
git commit -m "feat(inventing): add the Inventing Table's menu and its draft" -m "GameTests: 16 required tests."
```

> **As built (`40698c2`):** diverged — `takes` and `nextPageId` are `final` until Task 10c reassigns them; `EnumOrdinal` is suppressed at class level on `InventingMenu` (Task 10c narrows it to `recompute`) and on `InventingMenuGameTests`; no RED run was recorded for this task; reason: `-Werror` rejects fields that are never reassigned or read, and the implementer wrote tests and code before the first compile (task review approved, Minor notes passed to 10c).

---

### Task 10c: Taking the invention

**Files:**

- Create: `gametest/InventingTakeGameTests.java`
- Modify: `inventing/InventingMenu.java` (the buttons INVENT and INVENT_SHIFT, `take`, `reasonOf`, the store's sticky refusal), `gametest/GameTestSupport.java` (`drainChat`), `gametest/SpellcraftGameTests.java`

**Interfaces:**

- Consumes: Task 10b's `InventingMenu` and `InventingTestSupport.Table`; Task 10a's `Wallet.pay` and `Inventors.isFree`; `Book.add`, `BookStore`, `BookStore.Outcome`; `InventionStacks.copy`; `ModInventing.DESCRIPTION`; `Reason`; `InventingMenu.NOTICE_KEY` (Task 10b).
- Produces:
  - `static Reason InventingMenu.reasonOf(BookStore.Outcome outcome)` (package-private; Task 12's command calls it).
  - `static List<Component> GameTestSupport.drainChat(ServerPlayer player)`.
  - The behavior: a click on the result slot's button, `INVENT` or `INVENT_SHIFT`, takes the invention (the four steps of Inventing spec §2.7, in order).

How taking works (Inventing spec §2.7). `take` runs every check again (`recompute`, never the last tick's answer), then does four steps in order: the page is added to the book (making your own invention again adds nothing), the price and one of each part are taken, the copy is given, and every player is told. Nothing is charged until the book has accepted the page.

One detail worth knowing before reading the code:

- **A store's refusal sticks between ticks, not between clicks.** When the book cannot be saved, the reason line must say so, but the next tick's `recompute` knows nothing of it. So `take` remembers the store's reason together with the draft it was for, and `recompute` shows it until the draft changes. Every click on INVENT first forgets it and asks the store again: the line says "Try again", and a store that failed after keeping the page (spec §2.7: the page is kept, the failure reported) must let the same click make that page again.

- [x] **Step 1: Write the test support**

In `GameTestSupport.java`, beside `drainActionBar`:

```java
    /**
     * Empties the mock player's outbound packet buffer, as {@link #drainActionBar} does, and returns the chat-window
     * system messages it held (not the action-bar ones). Draining drops every other packet too.
     */
    public static List<Component> drainChat(ServerPlayer player) {
        List<Component> messages = new ArrayList<>();
        for (Object packet : drainOutbound(player)) {
            if (packet instanceof ClientboundSystemChatPacket chat && !chat.overlay()) {
                messages.add(chat.content());
            }
        }
        return messages;
    }
```

- [x] **Step 2: Write the failing take GameTests**

`InventingTakeGameTests.java`. Every test below is `static void name(GameTestHelper helper)` and has the Javadoc shown; the class registers each in `registerAll` in `SHARED`, under the names in the `registerAll` below. Every test makes its own book (`ready()` and `table()` each give the menu a `MemoryBookStore` of its own), so names never clash between tests.

```java
package io.github.willrieske.spellcraft.gametest;

/** GameTests for taking an invention: what is charged, where the copy goes, and what the book and players see. */
public final class InventingTakeGameTests {
    private static final int DAMAGE = InventionNumber.DAMAGE.ordinal();

    private InventingTakeGameTests() {}

    static void registerAll() {
        SpellcraftGameTests.add(
                SHARED, "inventing_take_charges_and_gives_change", InventingTakeGameTests::chargesAndGivesChange);
        SpellcraftGameTests.add(
                SHARED, "inventing_take_a_second_click_buys_nothing", InventingTakeGameTests::aSecondClickBuysNothing);
        SpellcraftGameTests.add(
                SHARED, "inventing_take_where_the_copy_goes", InventingTakeGameTests::whereTheCopyGoes);
        SpellcraftGameTests.add(
                SHARED,
                "inventing_take_a_creative_player_pays_nothing",
                InventingTakeGameTests::aCreativePlayerPaysNothing);
        SpellcraftGameTests.add(
                SHARED, "inventing_take_rechecks_at_the_click", InventingTakeGameTests::rechecksAtTheClick);
        SpellcraftGameTests.add(
                SHARED,
                "inventing_take_a_failed_save_charges_nothing",
                InventingTakeGameTests::aFailedSaveChargesNothing);
        SpellcraftGameTests.add(
                SHARED,
                "inventing_take_page_kept_but_save_reported_failed",
                InventingTakeGameTests::pageKeptButSaveReportedFailed);
        SpellcraftGameTests.add(SHARED, "inventing_take_sends_the_notice", InventingTakeGameTests::sendsTheNotice);
        SpellcraftGameTests.add(
                SHARED, "inventing_take_making_your_own_again", InventingTakeGameTests::makingYourOwnAgain);
        SpellcraftGameTests.add(
                SHARED, "inventing_take_change_drops_when_full", InventingTakeGameTests::changeDropsWhenFull);
        SpellcraftGameTests.add(
                SHARED,
                "inventing_take_the_next_preview_has_a_new_page_id",
                InventingTakeGameTests::theNextPreviewHasANewPageId);
    }

    private static void give(ServerPlayer player, Item item, int count) {
        player.getInventory().add(new ItemStack(item, count));
    }

    private static int count(ServerPlayer player, Item item) {
        return player.getInventory().countItem(item);
    }

    private static UUID pageIdOf(ItemStack invention) {
        return Objects.requireNonNull(invention.get(ModInventing.DESCRIPTION)).pageId();
    }

    /**
     * When a paying player takes an invention with three damage steps and one quarter more durability, they should
     * pay 7 emeralds (loose ones first, then a block, with change) and 1 netherite ingot, lose one of each part, get
     * the copy on the cursor, and find a page in the book.
     *
     * <p>Method under test: {@link InventingMenu#clickMenuButton}, the invent button
     */
    static void chargesAndGivesChange(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        InventingTestSupport.Table table = InventingTestSupport.ready(player, "Sunblade");
        give(player, Items.EMERALD, 2);
        give(player, Items.EMERALD_BLOCK, 1);
        give(player, Items.NETHERITE_INGOT, 1);
        table.click(ButtonIds.Action.STEP_UP, DAMAGE);
        table.click(ButtonIds.Action.STEP_UP, DAMAGE);
        table.click(ButtonIds.Action.STEP_UP, DAMAGE);
        table.type("Sunblade", Integer.toString(2031 + 508));
        helper.assertValueEqual(table.reason(), Reason.NONE, "the draft can be taken");

        // Act
        table.click(ButtonIds.Action.INVENT, 0);

        // Assert
        ItemStack carried = table.menu().getCarried();
        helper.assertTrue(InventionStacks.isCopy(carried), "the copy is on the cursor");
        helper.assertValueEqual(carried.getHoverName().getString(), "Sunblade", "with its name");
        helper.assertValueEqual(carried.getMaxDamage(), 2539, "and its durability");
        helper.assertValueEqual(count(player, Items.EMERALD), 4, "2 loose and a block taken, 4 back");
        helper.assertValueEqual(count(player, Items.EMERALD_BLOCK), 0, "the block is gone");
        helper.assertValueEqual(count(player, Items.NETHERITE_INGOT), 0, "one ingot taken");
        helper.assertValueEqual(
                table.menu().getSlot(InventingMenu.SHAPE_SLOT).getItem().getCount(), 1, "one stick used");
        helper.assertTrue(table.menu().getSlot(InventingMenu.POWER_SLOT).getItem().isEmpty(), "the sword used");
        helper.assertValueEqual(table.book().covers().size(), 1, "one page");
        helper.assertValueEqual(table.book().covers().getFirst().inventorId(), player.getUUID(), "by this player");
        helper.assertValueEqual(
                table.book().description(table.book().byName("sunblade").orElseThrow()).orElseThrow(),
                carried.get(ModInventing.DESCRIPTION),
                "the copy is the page's invention");
        helper.succeed();
    }

    /**
     * When an invention is taken, the name should be cleared and the take count should rise, so a second click buys
     * nothing.
     *
     * <p>Method under test: {@link InventingMenu#clickMenuButton}, the invent button
     */
    static void aSecondClickBuysNothing(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.CREATIVE);
        InventingTestSupport.Table table = InventingTestSupport.ready(player, "Sunblade");

        // Act
        table.click(ButtonIds.Action.INVENT, 0);
        table.menu().getSlot(InventingMenu.POWER_SLOT).set(new ItemStack(Items.NETHERITE_SWORD));
        table.click(ButtonIds.Action.INVENT, 0);

        // Assert
        helper.assertValueEqual(table.data(InventingMenu.DATA_TAKES), 1, "one take counted");
        helper.assertValueEqual(table.reason(), Reason.NO_NAME, "the name was cleared");
        helper.assertValueEqual(table.book().covers().size(), 1, "still one page");
        helper.assertFalse(
                table.menu().getSlot(InventingMenu.POWER_SLOT).getItem().isEmpty(), "the second sword was not used");
        helper.succeed();
    }

    /**
     * When the invent button is clicked with shift, or with something on the cursor, the copy should go to the
     * inventory; when the inventory is full too, it should drop at the player's feet.
     *
     * <p>Method under test: {@link InventingMenu#clickMenuButton}, the invent buttons
     */
    static void whereTheCopyGoes(GameTestHelper helper) {
        // Arrange: a survival player, whose draft has no steps and so costs nothing
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        MockPlayers.moveIntoTest(helper, player);
        Item invention = ModInventing.INVENTION.get();

        // Act & Assert: shift. Each ready() below empties the inventory first, which is why every count starts from 0.
        InventingTestSupport.Table shifted = InventingTestSupport.ready(player, "One");
        shifted.click(ButtonIds.Action.INVENT_SHIFT, 0);
        helper.assertTrue(shifted.menu().getCarried().isEmpty(), "shift leaves the cursor empty");
        helper.assertValueEqual(count(player, invention), 1, "shift sends the copy to the inventory");

        // Act & Assert: a busy cursor
        InventingTestSupport.Table busy = InventingTestSupport.ready(player, "Two");
        helper.assertValueEqual(count(player, invention), 0, "the new table emptied the inventory");
        busy.menu().setCarried(new ItemStack(Items.DIRT));
        busy.click(ButtonIds.Action.INVENT, 0);
        helper.assertTrue(busy.menu().getCarried().is(Items.DIRT), "the cursor keeps what it held");
        helper.assertValueEqual(count(player, invention), 1, "the copy goes to the inventory");

        // Act & Assert: no room anywhere
        InventingTestSupport.Table full = InventingTestSupport.ready(player, "Three");
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
            inventory.setItem(slot, new ItemStack(Items.DIRT, 64));
        }
        full.click(ButtonIds.Action.INVENT_SHIFT, 0);
        List<ItemEntity> entities = helper.getLevel()
                .getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(3.0));
        helper.assertTrue(
                entities.stream().anyMatch(entity -> entity.getItem().is(invention)),
                "with no room the copy drops at the player's feet");
        helper.assertValueEqual(full.book().covers().size(), 1, "and the page is still added");
        entities.forEach(ItemEntity::discard);
        helper.succeed();
    }

    /**
     * When a creative player takes an invention that costs emeralds and netherite, nothing should be charged and both
     * parts should still be used. (That an operator is free, and that Strength of Infinity does not make a player
     * free, are tested on {@link Inventors#isFree} in Task 10a.)
     *
     * <p>Method under test: {@link InventingMenu#clickMenuButton}, the invent button
     */
    static void aCreativePlayerPaysNothing(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.CREATIVE);
        InventingTestSupport.Table table = InventingTestSupport.ready(player, "Free");
        give(player, Items.EMERALD, 5);
        table.click(ButtonIds.Action.STEP_UP, DAMAGE);
        table.type("Free", "oo");
        helper.assertValueEqual(table.data(InventingMenu.DATA_FREE), 1, "told they are free");

        // Act
        table.click(ButtonIds.Action.INVENT, 0);

        // Assert
        helper.assertTrue(InventionStacks.isCopy(table.menu().getCarried()), "the copy is made");
        helper.assertValueEqual(count(player, Items.EMERALD), 5, "no emeralds taken");
        helper.assertTrue(
                table.menu().getSlot(InventingMenu.POWER_SLOT).getItem().isEmpty(), "the parts are still used");
        helper.succeed();
    }

    /**
     * When a draft is changed after its preview showed, so that it can no longer be paid for, the invent button
     * should do nothing: the checks run again at the click, not on the last tick's answer.
     *
     * <p>Method under test: {@link InventingMenu#clickMenuButton}, the invent button
     */
    static void rechecksAtTheClick(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        InventingTestSupport.Table table = InventingTestSupport.ready(player, "Sunblade");
        give(player, Items.EMERALD, 1);
        table.click(ButtonIds.Action.STEP_UP, DAMAGE);
        helper.assertValueEqual(table.reason(), Reason.NONE, "the preview shows");

        // Act: the emerald leaves, and the click comes before the next tick
        player.getInventory().clearContent();
        table.menu().clickMenuButton(player, ButtonIds.encode(ButtonIds.Action.INVENT, 0));

        // Assert
        helper.assertTrue(table.menu().getCarried().isEmpty(), "nothing was made");
        helper.assertValueEqual(table.book().covers().size(), 0, "no page");
        helper.assertFalse(table.menu().getSlot(InventingMenu.POWER_SLOT).getItem().isEmpty(), "the parts stay");
        helper.succeed();
    }

    /** A store whose book cannot be written. */
    private static final class FailingStore implements BookStore {
        @Override
        public Snapshot read() {
            return new Snapshot(List.of(), Outcome.DONE);
        }

        @Override
        public Outcome add(StoredPage page, int maxInventions, int maxPerPlayer, boolean freeInventor) {
            return Outcome.NOT_SAVED;
        }

        @Override
        public Outcome remove(Set<UUID> ids) {
            return Outcome.NOT_SAVED;
        }
    }

    /**
     * When the book cannot be saved, taking should charge nothing, leave the parts, give no copy, send no notice, and
     * show "could not be saved"; a second click on the same draft should ask the store again and get the same answer,
     * and a changed draft should be allowed again.
     *
     * <p>Method under test: {@link InventingMenu#clickMenuButton}, the invent button
     */
    static void aFailedSaveChargesNothing(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        player.getInventory().clearContent();
        Book failing = new Book(new FailingStore());
        InventingMenu menu = new InventingMenu(1, player.getInventory(), ContainerLevelAccess.NULL, failing);
        InventingTestSupport.Table table = new InventingTestSupport.Table(player, menu, failing);
        table.parts(new ItemStack(Items.STICK), new ItemStack(Items.NETHERITE_SWORD));
        give(player, Items.EMERALD, 1);
        table.type("Sunblade", "");
        table.click(ButtonIds.Action.STEP_UP, DAMAGE);
        GameTestSupport.drainChat(player);

        // Act
        table.click(ButtonIds.Action.INVENT, 0);

        // Assert
        helper.assertValueEqual(table.reason(), Reason.NOT_SAVED, "the reason is the store's");
        helper.assertTrue(table.preview().isEmpty(), "no preview while it shows");
        helper.assertTrue(menu.getCarried().isEmpty(), "no copy");
        helper.assertValueEqual(count(player, Items.EMERALD), 1, "nothing charged");
        helper.assertFalse(menu.getSlot(InventingMenu.POWER_SLOT).getItem().isEmpty(), "the parts stay");
        helper.assertTrue(GameTestSupport.drainChat(player).isEmpty(), "no notice");

        // Act & Assert: the same draft, clicked again, asks the store again
        table.click(ButtonIds.Action.INVENT, 0);
        helper.assertValueEqual(table.reason(), Reason.NOT_SAVED, "refused again by the store, not by a stored line");
        helper.assertValueEqual(count(player, Items.EMERALD), 1, "still nothing charged");
        helper.assertTrue(menu.getCarried().isEmpty(), "still no copy");

        // Act & Assert: a changed draft is allowed again
        table.type("Sunblade II", "");
        helper.assertValueEqual(table.reason(), Reason.NONE, "a changed draft may be tried again");
        helper.succeed();
    }

    /** A store that keeps a page but reports that the save failed, the first time only. */
    private static final class KeepsThenFailsStore implements BookStore {
        private final MemoryBookStore kept = new MemoryBookStore();
        private boolean failed;

        @Override
        public Snapshot read() {
            return kept.read();
        }

        @Override
        public Outcome add(StoredPage page, int maxInventions, int maxPerPlayer, boolean freeInventor) {
            Outcome outcome = kept.add(page, maxInventions, maxPerPlayer, freeInventor);
            if (failed) {
                return outcome;
            }
            failed = true;
            return Outcome.NOT_SAVED;
        }

        @Override
        public Outcome remove(Set<UUID> ids) {
            return kept.remove(ids);
        }
    }

    /**
     * When the store keeps the page but reports that the save failed (a failure after the rename), the first click
     * should charge nothing and report it, and the second click on the same draft should make the player's own
     * invention again: the whole cost, the copy, no second page and no notice. Inventing spec §2.7.
     *
     * <p>Method under test: {@link InventingMenu#clickMenuButton}, the invent button
     */
    static void pageKeptButSaveReportedFailed(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        ServerPlayer other = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        player.getInventory().clearContent();
        Book book = new Book(new KeepsThenFailsStore());
        InventingMenu menu = new InventingMenu(1, player.getInventory(), ContainerLevelAccess.NULL, book);
        InventingTestSupport.Table table = new InventingTestSupport.Table(player, menu, book);
        table.parts(new ItemStack(Items.STICK), new ItemStack(Items.NETHERITE_SWORD));
        give(player, Items.EMERALD, 1);
        table.type("Sunblade", "");
        table.click(ButtonIds.Action.STEP_UP, DAMAGE);
        GameTestSupport.drainChat(other);

        // Act: the first click, whose save is reported as failed after the page was kept
        table.click(ButtonIds.Action.INVENT, 0);

        // Assert
        helper.assertValueEqual(table.reason(), Reason.NOT_SAVED, "the failure is reported");
        helper.assertValueEqual(count(player, Items.EMERALD), 1, "nothing charged");
        helper.assertFalse(menu.getSlot(InventingMenu.POWER_SLOT).getItem().isEmpty(), "the parts stay");
        helper.assertTrue(menu.getCarried().isEmpty(), "no copy");

        // Act: the second click, on the same draft
        table.click(ButtonIds.Action.INVENT, 0);

        // Assert
        helper.assertTrue(InventionStacks.isCopy(menu.getCarried()), "the copy is on the cursor");
        helper.assertValueEqual(count(player, Items.EMERALD), 0, "the whole cost taken");
        helper.assertTrue(menu.getSlot(InventingMenu.POWER_SLOT).getItem().isEmpty(), "the parts used");
        helper.assertValueEqual(book.covers().size(), 1, "still one page");
        helper.assertTrue(GameTestSupport.drainChat(other).isEmpty(), "no notice");
        helper.succeed();
    }

    /**
     * When an invention is taken, every player should get the notice naming the inventor and the invention.
     *
     * <p>Method under test: {@link InventingMenu#clickMenuButton}, the invent button
     */
    static void sendsTheNotice(GameTestHelper helper) {
        // Arrange
        ServerPlayer inventor = MockPlayers.inLevel(helper, GameType.CREATIVE);
        ServerPlayer other = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        String name = "Notice";
        InventingTestSupport.Table table = InventingTestSupport.ready(inventor, name);
        GameTestSupport.drainChat(other);

        // Act
        table.click(ButtonIds.Action.INVENT, 0);

        // Assert
        boolean told = GameTestSupport.drainChat(other).stream()
                .anyMatch(message -> message.getContents() instanceof TranslatableContents contents
                        && contents.getKey().equals(InventingMenu.NOTICE_KEY)
                        && Arrays.asList(contents.getArgs()).contains(name));
        helper.assertTrue(told, "another player is told");
        helper.succeed();
    }

    /**
     * When a player sets the same draft under the name of their own page, taking should charge the whole cost again,
     * add no page, send no notice and give a copy equal to the first; a different draft under that name should be
     * refused as taken, and so should another player's same draft.
     *
     * <p>Method under test: {@link InventingMenu#broadcastChanges}, making your own invention again
     */
    static void makingYourOwnAgain(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        ServerPlayer other = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        String name = "Again";
        InventingTestSupport.Table table = InventingTestSupport.ready(player, name);
        give(player, Items.EMERALD, 2);
        table.click(ButtonIds.Action.STEP_UP, DAMAGE);
        table.click(ButtonIds.Action.INVENT, 0);
        ItemStack first = table.menu().getCarried().copy();
        helper.assertTrue(InventionStacks.isCopy(first), "the first copy was made");
        table.menu().setCarried(ItemStack.EMPTY);
        table.menu().getSlot(InventingMenu.POWER_SLOT).set(new ItemStack(Items.NETHERITE_SWORD));
        GameTestSupport.drainChat(other);

        // Act
        table.type(name.toUpperCase(Locale.ROOT), "");
        helper.assertValueEqual(table.reason(), Reason.MAKE_AGAIN, "their own invention may be made again");
        helper.assertFalse(table.preview().isEmpty(), "and shows a preview");
        table.click(ButtonIds.Action.INVENT, 0);

        // Assert
        helper.assertTrue(ItemStack.matches(table.menu().getCarried(), first), "an equal copy");
        helper.assertValueEqual(count(player, Items.EMERALD), 0, "the whole cost again");
        helper.assertValueEqual(table.book().covers().size(), 1, "no new page");
        helper.assertTrue(GameTestSupport.drainChat(other).isEmpty(), "no notice");
        helper.assertValueEqual(table.data(InventingMenu.DATA_TAKES), 2, "the take count rose each time");

        // A changed draft, and another player, are strangers to the name
        table.menu().setCarried(ItemStack.EMPTY);
        table.parts(new ItemStack(Items.STICK), new ItemStack(Items.NETHERITE_SWORD));
        table.type(name, "");
        table.click(ButtonIds.Action.STEP_UP, DAMAGE);
        helper.assertValueEqual(table.reason(), Reason.NAME_TAKEN, "a different draft is refused");
        InventingMenu theirs =
                new InventingMenu(2, other.getInventory(), ContainerLevelAccess.NULL, table.book());
        InventingTestSupport.Table stranger = new InventingTestSupport.Table(other, theirs, table.book());
        stranger.parts(new ItemStack(Items.STICK), new ItemStack(Items.NETHERITE_SWORD));
        stranger.click(ButtonIds.Action.STEP_UP, DAMAGE);
        stranger.type(name, "");
        helper.assertValueEqual(stranger.reason(), Reason.NAME_TAKEN, "another player's same draft is refused");
        helper.succeed();
    }

    /**
     * When the change for a price does not fit in the inventory, it should drop at the player's feet, as the copy
     * does. Inventing spec §2.7.
     *
     * <p>Method under test: {@link InventingMenu#clickMenuButton}, the invent button
     */
    static void changeDropsWhenFull(GameTestHelper helper) {
        // Arrange: two emerald blocks in one slot and dirt in the other 35. Three damage steps owe 7, which is one
        // block and 2 change; the single block left keeps its slot occupied, so the change has no room.
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        MockPlayers.moveIntoTest(helper, player);
        InventingTestSupport.Table table = InventingTestSupport.ready(player, "Sunblade");
        Inventory inventory = player.getInventory();
        inventory.setItem(0, new ItemStack(Items.EMERALD_BLOCK, 2));
        for (int slot = 1; slot < Inventory.INVENTORY_SIZE; slot++) {
            inventory.setItem(slot, new ItemStack(Items.DIRT, 64));
        }
        table.click(ButtonIds.Action.STEP_UP, DAMAGE);
        table.click(ButtonIds.Action.STEP_UP, DAMAGE);
        table.click(ButtonIds.Action.STEP_UP, DAMAGE);
        helper.assertValueEqual(table.reason(), Reason.NONE, "the draft can be taken");

        // Act
        table.click(ButtonIds.Action.INVENT, 0);

        // Assert
        List<ItemEntity> entities = helper.getLevel()
                .getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(3.0));
        helper.assertValueEqual(count(player, Items.EMERALD_BLOCK), 1, "one block taken");
        helper.assertValueEqual(count(player, Items.EMERALD), 0, "the change is not in the inventory");
        helper.assertTrue(
                entities.stream()
                        .map(ItemEntity::getItem)
                        .anyMatch(stack -> stack.is(Items.EMERALD) && stack.getCount() == 2),
                "the change of 2 dropped at the player's feet");
        helper.assertTrue(InventionStacks.isCopy(table.menu().getCarried()), "the copy is on the cursor");
        entities.forEach(ItemEntity::discard);
        helper.succeed();
    }

    /**
     * When one invention has been taken and another is drafted, the second preview should carry a new page id, so
     * two pages never share one (removing by id would remove both).
     *
     * <p>Method under test: {@link InventingMenu#clickMenuButton}, the invent button
     */
    static void theNextPreviewHasANewPageId(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.CREATIVE);
        InventingTestSupport.Table table = InventingTestSupport.ready(player, "Sunblade");
        UUID first = pageIdOf(table.preview());

        // Act
        table.click(ButtonIds.Action.INVENT, 0);
        table.menu().setCarried(ItemStack.EMPTY);
        table.parts(new ItemStack(Items.STICK), new ItemStack(Items.NETHERITE_SWORD));
        table.type("Moonblade", "");

        // Assert
        helper.assertFalse(table.preview().isEmpty(), "the second draft shows a preview");
        helper.assertFalse(first.equals(pageIdOf(table.preview())), "a new page id");
        helper.succeed();
    }
}
```

Add `InventingTakeGameTests.registerAll();` at the end of `SpellcraftGameTests`'s static block.

- [x] **Step 3: Run to see it fail**

Run: `./gradlew spotlessApply build`, then `./gradlew runGameTestServer "-PgameTests=spellcraft:inventing_take_*"`
Expected: `build` passes (the tests compile against Task 10b's menu), and the GameTest run FAILS in 10 of the 11 tests: the invent buttons are decoded and ignored, so no copy is made. The eleventh, `inventing_take_rechecks_at_the_click`, only asserts that nothing happens and passes for now; it earns its place after Step 4, when the click really runs.

- [x] **Step 4: Add taking to `InventingMenu`**

Five edits to `InventingMenu.java`, in this order. Imports to add: `com.mojang.logging.LogUtils`, `org.slf4j.Logger`, `net.minecraft.network.chat.Component`, `net.minecraft.util.Prediction`.

**Edit 1.** A logger beside the constants, and the fields for the owed prices and the store's refusal beside the other private fields:

```java
    private static final Logger LOGGER = LogUtils.getLogger();
```

```java
    private long owedEmeralds;
    private long owedNetherite;
    private @Nullable Reason storeReason;
    private @Nullable Object storeReasonDraft;
```

**Edit 2.** After `steps(InventionNumber)`:

```java
    /** Everything a stored refusal belongs to: when any of it changes, the refusal is forgotten. */
    private Object draftKey() {
        return List.of(
                kind,
                Map.copyOf(steps),
                name,
                durabilityText,
                Part.of(parts.getItem(SHAPE_SLOT)),
                Part.of(parts.getItem(POWER_SLOT)));
    }
```

**Edit 3.** In `recompute`: directly after the statement `boolean canNetherite = ...;` add

```java
        owedEmeralds = free ? 0 : emeralds;
        owedNetherite = free ? 0 : netherite;
```

and directly after the statement `Reason reason = ResultCheck.first(...);` (before the comment about the preview) add

```java
        if (storeReason != null && !draftKey().equals(storeReasonDraft)) {
            storeReason = null;
            storeReasonDraft = null;
        }
        if (reason.ok() && storeReason != null) {
            reason = storeReason;
        }
```

**Edit 4.** In `clickMenuButton`: the guard binds the player, `if (!(clicker instanceof ServerPlayer inventor) || book == null) {`, and the case that ignored the invent buttons becomes

```java
            case INVENT -> take(inventor, book, false);
            case INVENT_SHIFT -> take(inventor, book, true);
```

**Edit 5.** After `stepUp`, add `take` and `reasonOf`:

```java
    /** Takes the invention: every check again, then the four steps of Inventing spec §2.7, in order. */
    private void take(ServerPlayer inventor, Book book, boolean shift) {
        // A store's refusal lasts between ticks, not between clicks: every click asks the store again.
        storeReason = null;
        storeReasonDraft = null;
        Reason reason = recompute(inventor, book);
        Description described = result.getItem(0).get(ModInventing.DESCRIPTION);
        if (!reason.ok() || described == null) {
            return;
        }
        boolean free = Inventors.isFree(inventor);
        // 1. The page. Making your own invention again adds nothing.
        if (reason == Reason.NONE) {
            BookStore.Outcome outcome =
                    book.add(described, ServerConfig.maxInventions(), ServerConfig.maxInventionsPerPlayer(), free);
            if (outcome != BookStore.Outcome.DONE) {
                storeReason = reasonOf(outcome);
                storeReasonDraft = draftKey();
                recompute(inventor, book);
                return;
            }
        }
        // 2. The payment and the parts. `recompute` has just found both prices covered, so a failure here is a bug:
        // log it and take no parts. The page stays, and the next click makes the player's own invention again.
        boolean paid = Wallet.pay(inventor, Items.EMERALD, Items.EMERALD_BLOCK, owedEmeralds)
                && Wallet.pay(inventor, Items.NETHERITE_INGOT, Items.NETHERITE_BLOCK, owedNetherite);
        if (!paid) {
            LOGGER.error(
                    "{} could not pay for the invention '{}' although every check had passed",
                    inventor.getGameProfile().name(),
                    described.name());
            return;
        }
        parts.removeItem(SHAPE_SLOT, 1);
        parts.removeItem(POWER_SLOT, 1);
        // 3. The copy.
        ItemStack copy = InventionStacks.copy(described);
        if (!shift && getCarried().isEmpty()) {
            setCarried(copy);
        } else {
            inventor.getInventory().placeItemBackInInventory(copy, Prediction.SERVER_ONLY);
        }
        // 4. The notice.
        if (reason == Reason.NONE) {
            inventor.level()
                    .getServer()
                    .getPlayerList()
                    .broadcastSystemMessage(
                            Component.translatable(NOTICE_KEY, inventor.getDisplayName(), described.name()), false);
        }
        name = "";
        takes++;
        nextPageId = UUID.randomUUID();
        recompute(inventor, book);
    }

    /** The reason line for a store's refusal; also used by the remove command. */
    static Reason reasonOf(BookStore.Outcome outcome) {
        return switch (outcome) {
            case NAME_TAKEN -> Reason.NAME_TAKEN;
            case BOOK_FULL -> Reason.BOOK_FULL;
            case PLAYER_FULL -> Reason.PLAYER_FULL;
            case NOT_READ -> Reason.NOT_READ;
            case NEWER_BOOK -> Reason.NEWER_BOOK;
            case NOT_SAVED, DONE -> Reason.NOT_SAVED;
        };
    }
```

`take` reads its own reason from `recompute`'s return value, not from the menu's data slots. `inventor.level().getServer()` is not null on a server player.

- [x] **Step 5: Run the new GameTests**

Run: `./gradlew spotlessApply build`, then `./gradlew runGameTestServer "-PgameTests=spellcraft:inventing_take_*"`
Expected: `All 11 required tests passed :)`.

- [x] **Step 6: Run the full GameTest suite twice, then commit**

Run: `./gradlew runGameTestServer` (twice). Expected both times: Task 10b's total + 11.

```bash
git add src/main/java/io/github/willrieske/spellcraft
```

```bash
git commit -m "feat(inventing): take an invention from the table" -m "GameTests: 11 required tests."
```

> **As built (`e2ba706`):** diverged — 13 GameTests, not 11: `inventing_menu_opens_on_use` (from the Task 10b review) and `inventing_take_a_name_taken_at_the_save_charges_nothing` (from the Task 10c review) were added, so the suite total after this task is 893; `take` checks both prices with `Wallet.covers` before paying either; the `EnumOrdinal` suppression sits on `recompute`; reason: task reviews (10b Sonnet, 10c Opus) and the coordinator's ruling to fix their Minor findings.

---

### Task 11: The packet

**Files:**

- Create: `inventing/InventingText.java`, `inventing/InventingNetwork.java`, `gametest/InventingPacketGameTests.java`
- Modify: `evoking/EvokingNetwork.java`, `evoking/EvokingRequest.java` (Javadoc only), `CLAUDE.md`, `gametest/SpellcraftGameTests.java`

**Interfaces:**

- Consumes: `InventingMenu.setText`, `InventingMenu.stillValid`, `InventingMenu.DATA_DURABILITY`, `InventingMenu.data(int)` and its public constructor `InventingMenu(int, Inventory, ContainerLevelAccess, Book)` (Task 10b); `InventingTestSupport.Table` (with `menu()`, `data(int)`, `reason()`) and `InventingTestSupport.ready` (Task 10b); `Reason` (`NO_NAME`, `CANNOT_PAY`); `Prices.UNLIMITED`; `NameRule.MAX_LENGTH`, `DurabilityRule.MAX_TEXT`; `Book`, `MemoryBookStore`.
- Produces: `record InventingText(String name, String durability) implements CustomPacketPayload` with `InventingText.TYPE` and `InventingText.STREAM_CODEC` (`StreamCodec<ByteBuf, InventingText>`); `static void InventingNetwork.apply(ServerPlayer player, InventingText text)`.

- [x] **Step 1: Write the failing GameTests**

`InventingPacketGameTests.java`, registered in `SHARED` as `inventing_packet_sets_the_fields`, `inventing_packet_ignored_without_the_menu`, `inventing_packet_ignored_when_not_valid` and `inventing_packet_refuses_long_text`:

```java
package io.github.willrieske.spellcraft.gametest;

/** GameTests for the packet that carries the two typed fields. Inventing spec §10.2. */
public final class InventingPacketGameTests {
    private InventingPacketGameTests() {}

    /**
     * When the packet arrives from a player whose open menu is an Inventing Table, the menu should take both fields.
     *
     * <p>Method under test: {@link InventingNetwork#apply}
     */
    static void setsTheFields(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        InventingTestSupport.Table table = InventingTestSupport.ready(player, "");
        player.containerMenu = table.menu();
        try {
            // Act
            InventingNetwork.apply(player, new InventingText("Sunblade", "oo"));
            table.menu().broadcastChanges();

            // Assert
            helper.assertValueEqual(table.data(InventingMenu.DATA_DURABILITY), Prices.UNLIMITED, "the durability");
            helper.assertValueEqual(
                    table.reason(), Reason.CANNOT_PAY, "the name passed and only the price is missing");
        } finally {
            player.containerMenu = player.inventoryMenu;
        }
        helper.succeed();
    }

    /**
     * When the packet arrives from a player whose open menu is not that Inventing Table, nothing should change.
     *
     * <p>Method under test: {@link InventingNetwork#apply}
     */
    static void ignoredWithoutTheMenu(GameTestHelper helper) {
        // Arrange: the menu exists, but the player's open menu is their own inventory
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        InventingTestSupport.Table table = InventingTestSupport.ready(player, "");

        // Act
        InventingNetwork.apply(player, new InventingText("Sunblade", "oo"));
        table.menu().broadcastChanges();

        // Assert
        helper.assertValueEqual(table.reason(), Reason.NO_NAME, "the name did not arrive");
        helper.succeed();
    }

    /**
     * When the packet arrives from a player whose open menu is an Inventing Table that is no longer valid for them (the
     * table block is gone), the draft should not change.
     *
     * <p>Method under test: {@link InventingNetwork#apply}
     */
    static void ignoredWhenNotValid(GameTestHelper helper) {
        // Arrange: a menu tied to an air block, so stillValid is false; it is the player's open menu
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        InventingMenu menu = new InventingMenu(
                1,
                player.getInventory(),
                ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(new BlockPos(1, 1, 1))),
                new Book(new MemoryBookStore()));
        int before = menu.data(InventingMenu.DATA_DURABILITY);
        player.containerMenu = menu;
        try {
            // Act
            InventingNetwork.apply(player, new InventingText("Sunblade", "oo"));
            menu.broadcastChanges();

            // Assert
            helper.assertValueEqual(menu.data(InventingMenu.DATA_DURABILITY), before, "the durability did not change");
        } finally {
            player.containerMenu = player.inventoryMenu;
        }
        helper.succeed();
    }

    /**
     * When a name of 33 characters or a durability of 11 is decoded, the codec should refuse it; 32 and 10 pass.
     *
     * <p>Method under test: {@link InventingText#STREAM_CODEC}
     */
    static void refusesLongText(GameTestHelper helper) {
        // Arrange: written with no limit, as a client that lies would
        StreamCodec<ByteBuf, InventingText> unlimited = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, InventingText::name,
                ByteBufCodecs.STRING_UTF8, InventingText::durability,
                InventingText::new);

        // Act & Assert
        helper.assertTrue(decodes(unlimited, new InventingText("a".repeat(32), "1".repeat(10))), "32 and 10 pass");
        helper.assertFalse(decodes(unlimited, new InventingText("a".repeat(33), "1")), "a name of 33 is refused");
        helper.assertFalse(decodes(unlimited, new InventingText("a", "1".repeat(11))), "a durability of 11 is refused");
        helper.succeed();
    }

    private static boolean decodes(StreamCodec<ByteBuf, InventingText> writer, InventingText text) {
        ByteBuf buffer = Unpooled.buffer();
        try {
            writer.encode(buffer, text);
            InventingText.STREAM_CODEC.decode(buffer);
            return true;
        } catch (DecoderException e) {
            return false;
        } finally {
            buffer.release();
        }
    }
}
```

Add `InventingPacketGameTests.registerAll();` (four `add` lines) at the end of `SpellcraftGameTests`'s static block.

- [x] **Step 2: Run to see it fail**

Run: `./gradlew compileJava`
Expected: FAIL (`InventingText`, `InventingNetwork` do not exist).

- [x] **Step 3: Write the packet and its registration**

`InventingText.java`:

```java
package io.github.willrieske.spellcraft.inventing;

/**
 * The two fields a player types at the Inventing Table, sent to the server as they type. Vanilla cannot carry them:
 * its only packet for typed text in a container is the anvil's rename, which the server accepts only with an anvil
 * open, and a menu button carries one number.
 *
 * <p>Inventing spec §10.2.
 *
 * @param name the name field, at most 32 characters
 * @param durability the durability field, at most 10 characters
 */
public record InventingText(String name, String durability) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<InventingText> TYPE =
            new CustomPacketPayload.Type<>(Spellcraft.id("inventing_text"));

    /** The codec. Its length limits refuse anything longer, on both sides. */
    public static final StreamCodec<ByteBuf, InventingText> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(NameRule.MAX_LENGTH), InventingText::name,
            ByteBufCodecs.stringUtf8(DurabilityRule.MAX_TEXT), InventingText::durability,
            InventingText::new);

    @Override
    public CustomPacketPayload.Type<InventingText> type() {
        return TYPE;
    }
}
```

`InventingNetwork.java` (mirror `EvokingNetwork` for the subscriber annotation and the handler's shape):

```java
package io.github.willrieske.spellcraft.inventing;

/**
 * Registers the Inventing Table's one packet, client to server, handled on the main thread. It has its own registrar
 * version; Evoking's packet and its version are untouched.
 *
 * <p>Inventing spec §10.2.
 */
@EventBusSubscriber(modid = Spellcraft.MODID)
public final class InventingNetwork {
    /** This packet's protocol version. */
    private static final String VERSION = "1";

    private InventingNetwork() {}

    @SubscribeEvent
    public static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar(VERSION).playToServer(InventingText.TYPE, InventingText.STREAM_CODEC, InventingNetwork::handle);
    }

    private static void handle(InventingText text, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            apply(player, text);
        }
    }

    /**
     * Hands the typed fields to the sender's open Inventing Table menu; without one that is still valid, does
     * nothing.
     */
    public static void apply(ServerPlayer player, InventingText text) {
        if (player.containerMenu instanceof InventingMenu menu && menu.stillValid(player)) {
            menu.setText(text.name(), text.durability());
        }
    }
}
```

- [x] **Step 4: Stop calling Evoking's packet the only one**

- `EvokingNetwork.java:14`: change `the mod's one payload` to `Evoking's one payload`. `EvokingRequest.java:14`: change `the mod's one custom packet` to `Evoking's one custom packet`. Nothing else on those lines changes; if the longer text pushes a line past the file's wrap width, rewrap that Javadoc paragraph.
- `CLAUDE.md`, the rule **Server owns state; the client renders it.**: replace "The one custom packet is Evoking's client→server `EvokingRequest` (…), which the server validates in full; nothing is sent clientbound. Add no other packets without a spec that says why vanilla's sync cannot carry the state." with:

  > The two custom packets are both client→server and the server validates each in full: Evoking's `EvokingRequest` ("this key was pressed"; two request kinds: cast, team move) and the Inventing Table's `InventingText` (the two typed fields of the open screen). Nothing is sent clientbound. Add no other packets without a spec that says why vanilla's sync cannot carry the state.

  That sentence is wrapped across lines 52-56 of `CLAUDE.md` (`Evoking's` ends line 53); rewrap the replacement to the file's roughly 100-column style.

- `CLAUDE.md`, Reference docs, the Networking line: "one client-to-server packet only (Evoking's `EvokingRequest`)" becomes "two client-to-server packets only (`EvokingRequest`, `InventingText`)".

- [x] **Step 5: Run the tests, the full suite twice, and commit**

Run: `./gradlew spotlessApply build`, then `./gradlew runGameTestServer "-PgameTests=spellcraft:inventing_packet_*"` (expected: `All 4 required tests passed :)`), then `./gradlew runGameTestServer` twice (expected: Task 10c's total + 4).

```bash
git add src/main/java/io/github/willrieske/spellcraft CLAUDE.md
```

```bash
git commit -m "feat(inventing): add the packet for the name and durability fields" -m "GameTests: M required tests."
```

> **As built (`4ff9aea`):** matches plan.

---

### Task 12: The owner and the remove command

**Files:**

- Create: `inventing/Owners.java`, `inventing/InventionsCommand.java`, `gametest/InventingCommandGameTests.java`
- Modify: `gametest/SpellcraftGameTests.java`, `assets/spellcraft/lang/en_us.json`

**Interfaces:**

- Consumes: `Book` (`add`, `byName`, `description`, `remove`, `covers`), `Books.of`, `StoredPage`, `PageCover.name()`, `BookStore.Outcome`, `MemoryBookStore`, `Reason.key()` and `Reason.NEWER_BOOK/NOT_READ/NOT_SAVED`, `InventingMenu.reasonOf(BookStore.Outcome)` (package-private, Task 10c), `InventingTestSupport.describe` (Task 10b), `MockPlayers.inLevel`.
- Produces: `static boolean Owners.isOwner(CommandSourceStack source)`; `static int InventionsCommand.remove(CommandSourceStack source, Book book, String name)` (1 when a page was removed, else 0); the command `/inventions remove <name> confirm`.

Only the first two owners of Inventing spec §8.6 are built here: the console and the host player. The test looks at where a command came from (`CommandSourceStack.source`), never at who it runs as, so `/execute as <host> run …` from an operator stays the operator's.

- [x] **Step 1: Write the failing GameTests**

`InventingCommandGameTests.java`, registered in `SHARED` as `inventing_command_console_removes`, `inventing_command_player_refused`, `inventing_command_operator_refused`, `inventing_command_rcon_refused`, `inventing_command_function_refused`, `inventing_command_unknown_name`, `inventing_command_page_not_understood` and `inventing_command_is_registered`. `.requires` with a refused source is not tested here; step 1f tests it.

```java
package io.github.willrieske.spellcraft.gametest;

/** GameTests for {@code /inventions remove <name> confirm}. Inventing spec §8.6, §8.7. */
public final class InventingCommandGameTests {
    private InventingCommandGameTests() {}

    private static Book bookWith(String name) {
        Book book = new Book(new MemoryBookStore());
        book.add(
                InventingTestSupport.describe(Kind.MELEE, Items.STICK, Items.NETHERITE_SWORD, Map.of(), 100, name),
                1000,
                50,
                false);
        return book;
    }

    /**
     * When the console removes a page, the page should go and its name should be free again.
     *
     * <p>Method under test: {@link InventionsCommand#remove}
     */
    static void consoleRemoves(GameTestHelper helper) {
        // Arrange
        Book book = bookWith("Sword Slinger");
        CommandSourceStack console = helper.getLevel().getServer().createCommandSourceStack();

        // Act
        int removed = InventionsCommand.remove(console, book, "sword slinger");

        // Assert
        helper.assertValueEqual(removed, 1, "one page removed");
        helper.assertTrue(book.covers().isEmpty(), "the page is gone");
        helper.assertValueEqual(
                book.add(
                        InventingTestSupport.describe(
                                Kind.MELEE, Items.BONE, Items.IRON_SWORD, Map.of(), 250, "Sword Slinger"),
                        1000,
                        50,
                        false),
                BookStore.Outcome.DONE,
                "the name is free");
        helper.succeed();
    }

    /**
     * When a player who is not the host tries to remove a page, as themselves or with the console swapped in as the
     * entity, they should be refused and the page should stay; the console running as that player is still the
     * console.
     *
     * <p>Method under test: {@link Owners#isOwner}
     */
    static void playerRefused(GameTestHelper helper) {
        // Arrange
        Book book = bookWith("Sunblade");
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.CREATIVE);
        CommandSourceStack console = helper.getLevel().getServer().createCommandSourceStack();

        // Act & Assert
        helper.assertValueEqual(
                InventionsCommand.remove(player.createCommandSourceStack(), book, "Sunblade"), 0, "a player is refused");
        helper.assertValueEqual(book.covers().size(), 1, "the page stays");
        helper.assertTrue(Owners.isOwner(console.withEntity(player)), "the console as a player is the console");
        helper.assertFalse(Owners.isOwner(player.createCommandSourceStack()), "a player who is not the host");
        helper.succeed();
    }

    /**
     * When an operator who is not the host removes a page, they should be refused and the page should stay.
     *
     * <p>Method under test: {@link Owners#isOwner}
     */
    static void operatorRefused(GameTestHelper helper) {
        // Arrange
        Book book = bookWith("Sunblade");
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.CREATIVE);
        CommandSourceStack operator =
                player.createCommandSourceStack().withPermission(LevelBasedPermissionSet.GAMEMASTER);

        // Act & Assert
        helper.assertValueEqual(InventionsCommand.remove(operator, book, "Sunblade"), 0, "an operator is refused");
        helper.assertValueEqual(book.covers().size(), 1, "the page stays");
        helper.succeed();
    }

    /**
     * When a command comes from a remote console (RCON), it should not be the owner.
     *
     * <p>Method under test: {@link Owners#isOwner}
     */
    static void rconRefused(GameTestHelper helper) {
        // Arrange
        Book book = bookWith("Sunblade");
        MinecraftServer server = helper.getLevel().getServer();
        CommandSourceStack rcon = server.createCommandSourceStack().withSource(new RconConsoleSource(server));

        // Act & Assert
        helper.assertValueEqual(InventionsCommand.remove(rcon, book, "Sunblade"), 0, "RCON is refused");
        helper.assertValueEqual(book.covers().size(), 1, "the page stays");
        helper.succeed();
    }

    /**
     * When the server runs a command with its output suppressed, as a datapack function does, it should not be the
     * owner.
     *
     * <p>Method under test: {@link Owners#isOwner}
     */
    static void functionRefused(GameTestHelper helper) {
        // Arrange
        Book book = bookWith("Sunblade");
        CommandSourceStack function =
                helper.getLevel().getServer().createCommandSourceStack().withSuppressedOutput();

        // Act & Assert
        helper.assertValueEqual(InventionsCommand.remove(function, book, "Sunblade"), 0, "a function is refused");
        helper.assertValueEqual(book.covers().size(), 1, "the page stays");
        helper.succeed();
    }

    /**
     * When the console names an invention the book does not have, nothing should be removed.
     *
     * <p>Method under test: {@link InventionsCommand#remove}
     */
    static void unknownName(GameTestHelper helper) {
        // Arrange
        Book book = bookWith("Sunblade");
        CommandSourceStack console = helper.getLevel().getServer().createCommandSourceStack();

        // Act & Assert
        helper.assertValueEqual(InventionsCommand.remove(console, book, "Moonblade"), 0, "nothing removed");
        helper.assertValueEqual(book.covers().size(), 1, "the page stays");
        helper.succeed();
    }

    /**
     * When the book holds a page this world cannot understand, its description should be empty, the page should still
     * be found by name, and removing it by name should empty the book.
     *
     * <p>Method under test: {@link Book#remove}
     */
    static void pageNotUnderstood(GameTestHelper helper) {
        // Arrange: a page whose body names a kind this mod does not know
        MemoryBookStore store = new MemoryBookStore();
        PageCover cover = new PageCover(new UUID(1, 1), "Odd Hat", "someone", new UUID(2, 2));
        JsonObject body = new JsonObject();
        body.addProperty("kind", "hat");
        StoredPage page = new StoredPage(cover, body);
        store.add(page, 1000, 50, false);
        Book book = new Book(store);

        // Act
        Optional<StoredPage> found = book.byName("odd hat");
        BookStore.Outcome outcome = book.remove("odd hat");

        // Assert
        helper.assertTrue(book.description(page).isEmpty(), "the page is left out of the book's descriptions");
        helper.assertTrue(found.isPresent(), "the page is found by name");
        helper.assertValueEqual(outcome, BookStore.Outcome.DONE, "it is removed by name");
        helper.assertTrue(book.covers().isEmpty(), "the book is empty");
        helper.succeed();
    }

    /**
     * When the console types the command with a quoted name, the server's own book should lose that page.
     *
     * <p>Method under test: the registered command {@code /inventions remove <name> confirm}
     */
    static void isRegistered(GameTestHelper helper) {
        // Arrange: the server's own book, so the name is one no other test uses
        MinecraftServer server = helper.getLevel().getServer();
        Book book = Books.of(server);
        String name = "Typed " + UUID.randomUUID().toString().substring(0, 8);
        book.add(
                InventingTestSupport.describe(Kind.MELEE, Items.STICK, Items.NETHERITE_SWORD, Map.of(), 100, name),
                2000,
                2000,
                true);

        // Act
        int result;
        try {
            result = server.getCommands()
                    .getDispatcher()
                    .execute("inventions remove \"" + name + "\" confirm", server.createCommandSourceStack());
        } catch (CommandSyntaxException e) {
            helper.fail("the command did not parse: " + e.getMessage());
            return;
        }

        // Assert
        helper.assertValueEqual(result, 1, "the command ran");
        helper.assertTrue(book.byName(name).isEmpty(), "the page is gone from the server's book");
        helper.succeed();
    }
}
```

- [x] **Step 2: Run to see it fail**

Run: `./gradlew compileJava`
Expected: FAIL (`Owners`, `InventionsCommand` do not exist).

- [x] **Step 3: Write `Owners` and `InventionsCommand`**

`Owners.java`:

```java
package io.github.willrieske.spellcraft.inventing;

/**
 * Who may remove a page from the book of inventions. The book is shared by every world on the host, so only the host
 * may: the server console, or the host player of a single-player or LAN world. The test looks at where a command
 * came from, not at who it runs as.
 *
 * <p>Inventing spec §8.6. The config's {@code bookOwner} comes with step 1f.
 */
public final class Owners {
    private Owners() {}

    /**
     * Whether a command source is the owner. A source with its output suppressed never is: vanilla runs a datapack
     * function (an advancement reward, {@code /function}) with the origin of whoever started it, the console or the
     * host player, and suppresses its output.
     */
    public static boolean isOwner(CommandSourceStack source) {
        if (source.isSilent()) {
            return false;
        }
        MinecraftServer server = source.getServer();
        // The console's origin is the server itself.
        if (source.source.equals(server)) {
            return true;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (source.source.equals(player.commandSource())) {
                return server.isSingleplayerOwner(player.nameAndId());
            }
        }
        return false;
    }
}
```

`CommandSourceStack.source` is a public final field in 26.3 and `ServerPlayer.commandSource()` (`ServerPlayer.java:1901-1903`) returns the object the player's own command sources carry (`createCommandSourceStack()`, `ServerPlayer.java:1905-1906`). Neither class overrides `equals`, so `equals` here is identity, which is what is wanted; it is written as `equals` rather than `==` to keep clear of Error Prone's `ReferenceEquality`.

`InventionsCommand.java`:

```java
package io.github.willrieske.spellcraft.inventing;

/**
 * The {@code /inventions} command. This step builds {@code remove <name> confirm} only.
 *
 * <p>Inventing spec §8.7.
 */
@EventBusSubscriber(modid = Spellcraft.MODID)
public final class InventionsCommand {
    public static final String NOT_OWNER_KEY = "commands.spellcraft.inventions.not_owner";
    public static final String UNKNOWN_KEY = "commands.spellcraft.inventions.unknown";
    public static final String REMOVED_KEY = "commands.spellcraft.inventions.removed";

    private InventionsCommand() {}

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher()
                .register(Commands.literal("inventions")
                        .then(Commands.literal("remove")
                                // Shown to operators and to the owner, who is often not an operator; the owner test
                                // inside decides.
                                .requires(source -> Owners.isOwner(source)
                                        || source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER))
                                .then(Commands.argument("name", StringArgumentType.string())
                                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                                names(context.getSource()), builder))
                                        .then(Commands.literal("confirm")
                                                .executes(context -> remove(
                                                        context.getSource(),
                                                        Books.of(context.getSource().getServer()),
                                                        StringArgumentType.getString(context, "name")))))));
    }

    /** The book's names, quoted where a name needs it. */
    private static List<String> names(CommandSourceStack source) {
        return Books.of(source.getServer()).covers().stream()
                .map(cover -> StringArgumentType.escapeIfRequired(cover.name()))
                .toList();
    }

    /** Removes the page named {@code name} from {@code book} and tells the operators. Returns 1 when a page went. */
    public static int remove(CommandSourceStack source, Book book, String name) {
        if (!Owners.isOwner(source)) {
            source.sendFailure(Component.translatable(NOT_OWNER_KEY));
            return 0;
        }
        Optional<StoredPage> page = book.byName(name);
        if (page.isEmpty()) {
            source.sendFailure(Component.translatable(UNKNOWN_KEY, name));
            return 0;
        }
        BookStore.Outcome outcome = book.remove(name);
        if (outcome != BookStore.Outcome.DONE) {
            source.sendFailure(Component.translatable(InventingMenu.reasonOf(outcome).key()));
            return 0;
        }
        String removed = page.get().cover().name();
        source.sendSuccess(() -> Component.translatable(REMOVED_KEY, removed), true);
        return 1;
    }
}
```

In `en_us.json`, insert these lines directly after the last `message.spellcraft.inventing.*` line Task 10b added, never at the end of the file (the file's last entry has no comma, and the closing brace must not follow a comma):

```json
  "commands.spellcraft.inventions.not_owner": "Only the owner of this server can remove inventions.",
  "commands.spellcraft.inventions.unknown": "There is no invention named %s.",
  "commands.spellcraft.inventions.removed": "Removed the invention %s from the book.",
```

- [x] **Step 4: Run the tests, the full suite twice, and commit**

Run: `./gradlew spotlessApply build`, then `./gradlew runGameTestServer "-PgameTests=spellcraft:inventing_command_*"` (expected: `All 8 required tests passed :)`), then `./gradlew runGameTestServer` twice (expected: Task 11's total + 8).

```bash
git add src/main/java/io/github/willrieske/spellcraft src/main/resources/assets/spellcraft/lang/en_us.json
```

```bash
git commit -m "feat(inventing): add /inventions remove for the console and the host" -m "GameTests: M required tests."
```

> **As built (`83eaaaf`):** diverged — 9 GameTests, not 8: `inventing_command_host_is_the_owner` was added, with a public three-argument `Owners.isOwner(source, server, Predicate<ServerPlayer>)` that the one-argument form delegates to (it exists for tests of the host rule), so the suite total after this task is 906; `isRegistered` removes its page before failing on a parse error; reason: the task review found no test reached the host branch of the owner check.

---

### Task 13: The screen and the look

**Files:**

- Create: `client/inventing/InventingScreen.java`, `client/inventing/InventionItemModel.java`, `client/inventing/InventingClient.java`
- Create: `src/main/resources/assets/spellcraft/items/invention.json`
- Modify: `assets/spellcraft/lang/en_us.json`, `src/test/java/io/github/willrieske/spellcraft/SpellAssetsTest.java`

**Interfaces:**

- Consumes: `InventingMenu` (Task 10b: its `data(int)`, `partsShown`, `RESULT_SLOT`, the `DATA_*` constants including `DATA_START_DURABILITY`, `CAN_PAY_EMERALDS`, `CAN_PAY_NETHERITE`, `PER_NUMBER`, and the layout constants `SHAPE_X`, `POWER_X`, `PARTS_Y`, `RESULT_X`, `RESULT_Y`, `INVENTORY_X`, `INVENTORY_Y`), `ButtonIds`, `Kind` (`numbers`, `available`, `byIndex`, `id`), `InventionNumber` (`id`), `Reason` (`byIndex`, `key`, `ok`), `InventingText`, `NameRule.MAX_LENGTH`, `DurabilityRule.MAX_TEXT`, `Description.read()`, `ModInventing.DESCRIPTION`, `ModInventing.INVENTING_MENU`.
- Produces: nothing other tasks use.

Nothing here can be checked by a test that runs: `runData` loads these classes and constructs none of them (CLAUDE.md). The screen decides nothing; it draws what the menu's data says and sends clicks and the two typed fields. Before writing these two classes, read these in `build/mc-src` and follow their signatures where this plan's differ: `AnvilScreen.java:36-79` (a container screen with a text field: `setInitialFocus`, `resize`, `keyPressed`), `AbstractContainerScreen.java:60-141`, `305-385` and `514-540` (constructor, rendering, clicks), and `renderer/item/BundleSelectedItemSpecialRenderer.java` (the model `ItemModels.java:21` registers as `bundle/selected_item`: an item model whose `update` appends itself and then calls `resolver.appendItemLayers`). Where a source differs from a snippet below, the source wins; the commit body in Step 6 lists each such place.

- [x] **Step 1: Write the lang-key test (RED)**

In `SpellAssetsTest.java` add:

```java
    /**
     * When the Inventing Table's code names a translation key, should the lang file have it: every string literal
     * under the inventing packages that looks like one of this mod's keys, and the keys built from each reason, kind
     * and number.
     *
     * <p>Method under test: the lang file against the keys used in {@code inventing} and {@code client.inventing}
     */
    @Test
    void inventingKeysAreInTheLangFile() throws IOException {
        // Arrange
        String lang = Files.readString(ASSETS.resolve("lang/en_us.json"));
        Path sources = Path.of("src/main/java/io/github/willrieske/spellcraft");
        Pattern key = Pattern.compile("\"((?:message|container|tooltip|commands|gui|block|item)\\.spellcraft\\.[a-z0-9_.]+)\"");
        Set<String> keys = new TreeSet<>();
        try (Stream<Path> files = Files.walk(sources)) {
            List<Path> inventing = files.filter(path -> path.toString().endsWith(".java"))
                    .filter(path -> path.toString().replace('\\', '/').contains("/inventing/"))
                    .toList();
            for (Path file : inventing) {
                Matcher matcher = key.matcher(Files.readString(file));
                while (matcher.find()) {
                    keys.add(matcher.group(1));
                }
            }
        }
        for (Kind kind : Kind.values()) {
            keys.add("tooltip.spellcraft.invention.kind." + kind.id());
            keys.add("gui.spellcraft.inventing.kind." + kind.id());
        }
        for (InventionNumber number : InventionNumber.values()) {
            keys.add("gui.spellcraft.inventing.number." + number.id());
        }
        for (String tab : List.of("parts", "numbers", "settings")) {
            keys.add("gui.spellcraft.inventing.tab." + tab);
        }
        keys.add("block.spellcraft.inventing_table");
        keys.add("item.spellcraft.invention");

        // Act & Assert
        assertThat(keys).isNotEmpty();
        for (String name : keys) {
            if (!name.endsWith(".")) {
                assertThat(lang).as("lang key " + name).contains("\"" + name + "\"");
            }
        }
    }

    /**
     * When the lang file is read as text, should it be one object with no comma before the closing brace and no key
     * twice.
     *
     * <p>Method under test: the lang file's shape
     */
    @Test
    void langFileIsWellFormed() throws IOException {
        // Arrange
        String lang = Files.readString(ASSETS.resolve("lang/en_us.json"));
        List<String> keys = Pattern.compile("(?m)^\\s*\"([^\"]+)\"\\s*:")
                .matcher(lang)
                .results()
                .map(match -> match.group(1))
                .toList();

        // Act & Assert
        assertThat(lang.strip()).startsWith("{").endsWith("}");
        assertThat(lang).doesNotContainPattern("(?s),\\s*\\}\\s*\\z");
        assertThat(keys).doesNotHaveDuplicates();
    }

    /**
     * When the invention's item definition is read as text, should its model be of the type the client registers.
     *
     * <p>Method under test: {@code assets/spellcraft/items/invention.json}
     */
    @Test
    void inventionItemDefinitionNamesTheRegisteredModelType() throws IOException {
        assertThat(Files.readString(ASSETS.resolve("items/invention.json")))
                .containsPattern("\"type\"\\s*:\\s*\"spellcraft:invention\"");
    }
```

(A literal that ends in a dot is a prefix the code adds an id to; the loops above name what it builds, so the three tab keys are covered. The walk covers the whole `spellcraft` source tree and keeps the files under any `inventing/` folder, so it needs no folder to exist yet. `block.spellcraft.inventing_table` and `item.spellcraft.invention` appear in no string literal under those folders, so the test names them; the second is the lang-file guard for the blank invention's name, which Task 7's `blank` GameTest checks by key. Imports beyond the file's current ones: `java.util.Set`, `java.util.TreeSet`, `Kind`, `InventionNumber`.)

Run: `./gradlew test --tests "*SpellAssetsTest"`
Expected: `inventingKeysAreInTheLangFile` FAILS on `lang key gui.spellcraft.inventing.kind.food` (the first of the screen's keys, in sorted order, that the lang file does not have yet); `inventionItemDefinitionNamesTheRegisteredModelType` FAILS with `NoSuchFileException` (Step 4 creates the file); `langFileIsWellFormed` PASSES (the file is well formed before this task touches it).

- [x] **Step 2: Add the screen's lang lines**

Insert these lines directly after the last line the previous task added to `en_us.json` (Task 12's last lang line), never at the end of the file. Every line below ends in a comma, and the file's original last line (the one before the closing brace) has none; pasting this block at the end would leave a comma before `}`, and the game would reject the whole file. `langFileIsWellFormed` fails on that mistake.

```json
  "gui.spellcraft.inventing.tab.parts": "Parts",
  "gui.spellcraft.inventing.tab.numbers": "Numbers",
  "gui.spellcraft.inventing.tab.settings": "Settings",
  "gui.spellcraft.inventing.kind.melee": "Melee",
  "gui.spellcraft.inventing.kind.tool": "Tool",
  "gui.spellcraft.inventing.kind.food": "Food",
  "gui.spellcraft.inventing.kind.thrown": "Thrown",
  "gui.spellcraft.inventing.kind.ranged": "Ranged",
  "gui.spellcraft.inventing.number.damage": "Damage",
  "gui.spellcraft.inventing.number.attack_speed": "Attack speed",
  "gui.spellcraft.inventing.number.shot_speed": "Shot speed",
  "gui.spellcraft.inventing.number.mining_speed": "Mining speed",
  "gui.spellcraft.inventing.number.hunger": "Hunger",
  "gui.spellcraft.inventing.number.saturation": "Saturation",
  "gui.spellcraft.inventing.shape": "Shape",
  "gui.spellcraft.inventing.power": "Power",
  "gui.spellcraft.inventing.name": "Name",
  "gui.spellcraft.inventing.durability": "Durability (oo for unlimited)",
  "gui.spellcraft.inventing.durability_start": "Starts at %s",
  "gui.spellcraft.inventing.emeralds": "Emeralds: %s",
  "gui.spellcraft.inventing.netherite": "Netherite: %s",
  "gui.spellcraft.inventing.free": "Free",
  "gui.spellcraft.inventing.next": "next: %s",
  "gui.spellcraft.inventing.max": "max",
```

The ids after `kind.` and `number.` must equal `Kind.id()` and `InventionNumber.id()` as Task 1 wrote them; if a number's id differs from the line above (for example `attackSpeed`), the lang line follows the code.

- [x] **Step 3: Write `InventingScreen`**

The panel is 176 wide and 222 high and is drawn with plain fills: no new texture. Positions are relative to the panel's top left corner.

| What | Where |
|---|---|
| Cost: emeralds line, netherite line (or "Free") | x 8, y 6 and y 16 |
| Name field | x 100, y 6, 68 wide, 12 high (clear of a cost line of up to about 12 characters) |
| Tab buttons Parts, Numbers, Settings | y 30, 14 high, 52 wide, at x 8, 62, 116 |
| Parts tab: kind buttons Melee, Tool, Food | y 50, 14 high, 52 wide, at x 8, 62, 116 |
| Parts tab: "Shape" and "Power" labels; the two slots | labels at y 68 above each slot; slots at `InventingMenu.SHAPE_X` / `POWER_X`, `PARTS_Y` |
| Numbers tab: one row per number of the kind | rows at y 52 and y 72: name and value at x 8, `<` at x 96, `>` at x 112 (each 14 by 14), next price right-aligned to x 168 |
| Settings tab: durability label, field and start line | label at x 8, y 52; field at x 8, y 64, 80 wide, 12 high; "Starts at N" at x 8, y 80 |
| Reason line (wrapped to 138 wide, up to three lines, so it ends at y 125, above the inventory label at y 129) | x 8, y 98 |
| Result slot | `InventingMenu.RESULT_X`, `RESULT_Y` |
| Inventory | `InventingMenu.INVENTORY_X`, `INVENTORY_Y` |

```java
package io.github.willrieske.spellcraft.client.inventing;

/**
 * The Inventing Table's screen. It draws what the menu's data values say and sends clicks and the two typed fields;
 * it works nothing out and decides nothing.
 *
 * <p>Inventing spec §2.3, §2.5, §10.4.
 */
public final class InventingScreen extends AbstractContainerScreen<InventingMenu> {
    private static final int WIDTH = 176;
    private static final int HEIGHT = 222;
    private static final int PANEL = 0xFFC6C6C6;
    private static final int WELL = 0xFF8B8B8B;
    private static final int TEXT = 0xFF404040;
    private static final int CANNOT = 0xFFC02020;
    private static final int TAB_PARTS = 0;
    private static final int TAB_NUMBERS = 1;
    private static final int TAB_SETTINGS = 2;
    private static final int BUTTON_WIDTH = 52;
    private static final int BUTTON_HEIGHT = 14;
    private static final int[] COLUMNS = {8, 62, 116};
    private static final int[] ROWS = {52, 72};
    private static final int REASON_WIDTH = 138;

    private int tab = TAB_PARTS;
    private int seenTakes;
    /** What the name field holds, kept so a resize (which rebuilds the widgets through {@link #init()}) restores it. */
    private String nameText = "";
    /** What the durability field holds, kept for the same reason. */
    private String durabilityText = "";
    private EditBox name;
    private EditBox durability;
    private final List<Button> tabButtons = new ArrayList<>();
    private final Map<Kind, Button> kindButtons = new EnumMap<>(Kind.class);
    private final List<Button> downButtons = new ArrayList<>();
    private final List<Button> upButtons = new ArrayList<>();

    public InventingScreen(InventingMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WIDTH, HEIGHT);
        inventoryLabelY = InventingMenu.INVENTORY_Y - 11;
    }

    @Override
    protected void init() {
        super.init();
        tabButtons.clear();
        kindButtons.clear();
        downButtons.clear();
        upButtons.clear();
        String[] tabs = {"parts", "numbers", "settings"};
        for (int index = 0; index < tabs.length; index++) {
            int chosen = index;
            tabButtons.add(addRenderableWidget(Button.builder(
                            Component.translatable("gui.spellcraft.inventing.tab." + tabs[index]),
                            button -> showTab(chosen))
                    .bounds(leftPos + COLUMNS[index], topPos + 30, BUTTON_WIDTH, BUTTON_HEIGHT)
                    .build()));
        }
        int column = 0;
        for (Kind kind : Kind.values()) {
            if (!kind.available()) {
                continue;
            }
            kindButtons.put(kind, addRenderableWidget(Button.builder(
                            Component.translatable("gui.spellcraft.inventing.kind." + kind.id()),
                            button -> click(ButtonIds.Action.SET_KIND, kind.ordinal()))
                    .bounds(leftPos + COLUMNS[column++], topPos + 50, BUTTON_WIDTH, BUTTON_HEIGHT)
                    .build()));
        }
        for (int row = 0; row < ROWS.length; row++) {
            int which = row;
            downButtons.add(addRenderableWidget(Button.builder(
                            Component.literal("<"), button -> step(ButtonIds.Action.STEP_DOWN, which))
                    .bounds(leftPos + 96, topPos + ROWS[row] - 3, BUTTON_HEIGHT, BUTTON_HEIGHT)
                    .build()));
            upButtons.add(addRenderableWidget(Button.builder(
                            Component.literal(">"), button -> step(ButtonIds.Action.STEP_UP, which))
                    .bounds(leftPos + 112, topPos + ROWS[row] - 3, BUTTON_HEIGHT, BUTTON_HEIGHT)
                    .build()));
        }
        name = new EditBox(
                font, leftPos + 100, topPos + 6, 68, 12, Component.translatable("gui.spellcraft.inventing.name"));
        name.setMaxLength(NameRule.MAX_LENGTH);
        name.setValue(nameText);
        name.setResponder(text -> {
            nameText = text;
            sendText();
        });
        addRenderableWidget(name);
        durability = new EditBox(
                font, leftPos + 8, topPos + 64, 80, 12, Component.translatable("gui.spellcraft.inventing.durability"));
        durability.setMaxLength(DurabilityRule.MAX_TEXT);
        durability.setValue(durabilityText);
        durability.setResponder(text -> {
            durabilityText = text;
            sendText();
        });
        addRenderableWidget(durability);
        seenTakes = menu.data(InventingMenu.DATA_TAKES);
        showTab(tab);
    }

    /** Puts the cursor in the name field when the screen opens or is rebuilt, as the anvil's screen does. */
    @Override
    protected void setInitialFocus() {
        setInitialFocus(name);
    }

    /** Shows one tab's widgets and hides the others'. */
    private void showTab(int chosen) {
        tab = chosen;
        menu.partsShown = tab == TAB_PARTS;
        kindButtons.values().forEach(button -> button.visible = tab == TAB_PARTS);
        downButtons.forEach(button -> button.visible = tab == TAB_NUMBERS);
        upButtons.forEach(button -> button.visible = tab == TAB_NUMBERS);
        durability.setVisible(tab == TAB_SETTINGS);
    }

    /** The kind the server says the draft has. */
    private Kind kind() {
        return Kind.byIndex(menu.data(InventingMenu.DATA_KIND)).orElse(Kind.MELEE);
    }

    private int numberData(InventionNumber number, int offset) {
        return menu.data(InventingMenu.DATA_NUMBERS + number.ordinal() * InventingMenu.PER_NUMBER + offset);
    }

    private void click(ButtonIds.Action action, int argument) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, ButtonIds.encode(action, argument));
    }

    /** A {@code <} or {@code >} click on a row of the Numbers tab. */
    private void step(ButtonIds.Action action, int row) {
        List<InventionNumber> numbers = kind().numbers();
        if (row < numbers.size()) {
            click(action, numbers.get(row).ordinal());
        }
    }

    private void sendText() {
        ClientPacketDistributor.sendToServer(new InventingText(nameText, durabilityText));
    }

    /**
     * Empties the name field when the server says an invention was taken, and greys out the button of the tab and the
     * kind that are showing.
     */
    @Override
    protected void containerTick() {
        super.containerTick();
        int takes = menu.data(InventingMenu.DATA_TAKES);
        if (takes != seenTakes) {
            seenTakes = takes;
            name.setValue("");
        }
        for (int index = 0; index < tabButtons.size(); index++) {
            tabButtons.get(index).active = index != tab;
        }
        Kind chosen = kind();
        kindButtons.forEach((kind, button) -> button.active = kind != chosen);
    }

    /** A left click on the result slot asks the server to invent; the slot itself gives nothing. */
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (hoveredSlot != null
                && hoveredSlot.index == InventingMenu.RESULT_SLOT
                && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            click(event.hasShiftDown() ? ButtonIds.Action.INVENT_SHIFT : ButtonIds.Action.INVENT, 0);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    /** Keeps the inventory key from closing the screen while a field is being typed in, as the anvil's screen does. */
    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isEscape()) {
            return super.keyPressed(event);
        }
        for (EditBox field : List.of(name, durability)) {
            if (field.isFocused() && (field.keyPressed(event) || field.canConsumeInput())) {
                return true;
            }
        }
        return super.keyPressed(event);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractBackground(graphics, mouseX, mouseY, a);
        graphics.fill(leftPos, topPos, leftPos + WIDTH, topPos + HEIGHT, PANEL);
        for (Slot slot : menu.slots) {
            if (slot.isActive()) {
                graphics.fill(leftPos + slot.x - 1, topPos + slot.y - 1, leftPos + slot.x + 17, topPos + slot.y + 17, WELL);
            }
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, TEXT, false);
        if (menu.data(InventingMenu.DATA_FREE) == 1) {
            graphics.text(font, Component.translatable("gui.spellcraft.inventing.free"), 8, 6, TEXT, false);
        } else {
            int canPay = menu.data(InventingMenu.DATA_CAN_PAY);
            graphics.text(
                    font,
                    Component.translatable("gui.spellcraft.inventing.emeralds", menu.data(InventingMenu.DATA_EMERALDS)),
                    8,
                    6,
                    (canPay & InventingMenu.CAN_PAY_EMERALDS) != 0 ? TEXT : CANNOT,
                    false);
            graphics.text(
                    font,
                    Component.translatable(
                            "gui.spellcraft.inventing.netherite", menu.data(InventingMenu.DATA_NETHERITE)),
                    8,
                    16,
                    (canPay & InventingMenu.CAN_PAY_NETHERITE) != 0 ? TEXT : CANNOT,
                    false);
        }
        if (tab == TAB_PARTS) {
            graphics.text(
                    font, Component.translatable("gui.spellcraft.inventing.shape"), InventingMenu.SHAPE_X - 6, 68, TEXT, false);
            graphics.text(
                    font, Component.translatable("gui.spellcraft.inventing.power"), InventingMenu.POWER_X - 6, 68, TEXT, false);
        } else if (tab == TAB_NUMBERS) {
            List<InventionNumber> numbers = kind().numbers();
            for (int row = 0; row < numbers.size() && row < ROWS.length; row++) {
                InventionNumber number = numbers.get(row);
                String value = formatValue(numberData(number, 1));
                graphics.text(
                        font,
                        Component.translatable("gui.spellcraft.inventing.number." + number.id())
                                .append(" " + value),
                        8,
                        ROWS[row],
                        TEXT,
                        false);
                Component next = numberData(number, 3) == 1
                        ? Component.translatable("gui.spellcraft.inventing.max")
                        : Component.translatable("gui.spellcraft.inventing.next", numberData(number, 2));
                graphics.text(font, next, WIDTH - 8 - font.width(next), ROWS[row], TEXT, false);
            }
        } else {
            graphics.text(font, Component.translatable("gui.spellcraft.inventing.durability"), 8, 52, TEXT, false);
            graphics.text(
                    font,
                    Component.translatable(
                            "gui.spellcraft.inventing.durability_start", menu.data(InventingMenu.DATA_START_DURABILITY)),
                    8,
                    80,
                    TEXT,
                    false);
        }
        Reason reason = Reason.byIndex(menu.data(InventingMenu.DATA_REASON)).orElse(Reason.NONE);
        if (reason != Reason.NONE) {
            graphics.textWithWordWrap(
                    font,
                    Component.translatable(reason.key(), menu.data(InventingMenu.DATA_REASON_ARGUMENT)),
                    8,
                    98,
                    REASON_WIDTH,
                    reason.ok() ? TEXT : CANNOT,
                    false);
        }
    }

    /** A number's value for the screen: whole when it is whole, one decimal for a half, else two. */
    private static String formatValue(int thousandths) {
        if (thousandths % 1000 == 0) {
            return Integer.toString(thousandths / 1000);
        }
        return String.format(Locale.ROOT, thousandths % 500 == 0 ? "%.1f" : "%.2f", thousandths / 1000.0);
    }
}
```

`extractLabels` draws relative to the panel: `AbstractContainerScreen.extractContents` (`:98-114`) draws the widgets first through `super.extractRenderState`, then translates to `leftPos`, `topPos`, calls `extractLabels` (`protected void extractLabels(GuiGraphicsExtractor, int, int)`, `:194`), then draws the slots. `extractBackground` draws in screen coordinates, is `public`, and calls `super` first, which dims the world as `AnvilScreen.java:124` does. The base class draws the title at `titleLabelX`, `titleLabelY`; this screen overrides `extractLabels` without calling super, so no title is drawn, which leaves the top row to the cost and the name. Tooltips on hovered slots come from the base class (`extractRenderState` calls `extractTooltip`, `:91-96`, `:169-178`); add nothing.

Every pixel position and width in the table and the code is an estimate from vanilla's font (about 6 pixels a character); nothing here measures them. The playtest checklist (Task 14) asks Will to look at each: the cost against the name field, the number rows against their buttons and next price, and a three-line reason against the inventory label.

- [x] **Step 4: Write `InventionItemModel`, `InventingClient` and the item definition**

`InventionItemModel.java`:

```java
package io.github.willrieske.spellcraft.client.inventing;

/**
 * How a copy looks: its shape part's model with its power part's model laid over it, both at full size, each with its
 * own transforms. A copy with no readable description is drawn as the missing model.
 *
 * <p>Inventing spec §4.2, §10.4. Whether it looks right is on the playtest checklist.
 */
public final class InventionItemModel implements ItemModel {
    /** What a blank invention is drawn as. */
    private final ItemModel blank;

    private InventionItemModel(ItemModel blank) {
        this.blank = blank;
    }

    @Override
    public void update(
            ItemStackRenderState output,
            ItemStack item,
            ItemModelResolver resolver,
            ItemDisplayContext displayContext,
            @Nullable ClientLevel level,
            @Nullable ItemOwner owner,
            int seed) {
        Description description = item.get(ModInventing.DESCRIPTION);
        Optional<Description.Readable> readable =
                description == null ? Optional.empty() : description.read();
        if (description == null || readable.isEmpty()) {
            blank.update(output, item, resolver, displayContext, level, owner, seed);
            return;
        }
        // Mark the state with both parts, so the game's cache of drawn items cannot show one invention as another.
        output.appendModelIdentityElement(this);
        output.appendModelIdentityElement(description.body().shape());
        output.appendModelIdentityElement(description.body().power());
        resolver.appendItemLayers(output, readable.get().shape(), displayContext, level, owner, seed);
        resolver.appendItemLayers(output, readable.get().power(), displayContext, level, owner, seed);
    }

    /** The model type as an item definition names it: {@code {"type": "spellcraft:invention"}}. */
    public record Unbaked() implements ItemModel.Unbaked {
        public static final MapCodec<Unbaked> MAP_CODEC = MapCodec.unit(new Unbaked());

        @Override
        public MapCodec<Unbaked> type() {
            return MAP_CODEC;
        }

        @Override
        public ItemModel bake(ItemModel.BakingContext context, Matrix4fc transformation) {
            return new InventionItemModel(context.missingItemModel(transformation));
        }

        @Override
        public void resolveDependencies(ResolvableModel.Resolver resolver) {
            // The parts' models are looked up when a copy is drawn; this model needs none of its own.
        }
    }
}
```

`InventingClient.java`:

```java
package io.github.willrieske.spellcraft.client.inventing;

/** The Inventing Table's client registrations: its screen and the invention's item model type. */
@EventBusSubscriber(modid = Spellcraft.MODID, value = Dist.CLIENT)
public final class InventingClient {
    private InventingClient() {}

    @SubscribeEvent
    public static void onRegisterScreens(RegisterMenuScreensEvent event) {
        event.register(ModInventing.INVENTING_MENU.get(), InventingScreen::new);
    }

    @SubscribeEvent
    public static void onRegisterItemModels(RegisterItemModelsEvent event) {
        event.register(Spellcraft.id("invention"), InventionItemModel.Unbaked.MAP_CODEC);
    }
}
```

`assets/spellcraft/items/invention.json`:

```json
{
  "model": {
    "type": "spellcraft:invention"
  }
}
```

- [x] **Step 5: Run every automated check there is for client code**

Run: `./gradlew spotlessApply build` (the lang-key test passes; ArchUnit rule 1 passes with the three classes under `client`), then `./gradlew runData`.
Expected: both BUILD SUCCESSFUL (all three `SpellAssetsTest` tests above now pass), and the `runData` log has no error that names `invention`, `inventing_table` or `InventingClient`. This proves the registration code runs; the item definition is parsed and baked by the model manager's resource reload, which `runData` does not reach, and the unit test only checks the model's type id in the JSON text. It does not prove the screen or the look: say so in the commit body.

- [x] **Step 6: Commit**

```bash
git add src/main/java/io/github/willrieske/spellcraft/client/inventing src/main/resources/assets/spellcraft src/test/java/io/github/willrieske/spellcraft/SpellAssetsTest.java
```

Write the commit body from what you actually found: one line for each place where the 26.3 sources differed from this task's snippets and the sources won, each with the `file:line` you read it at (Task 14's API notes are written from these lines). The snippets above already carry the corrections the reviews found; add any further ones. Run the commit with one `-m` for the subject and a second `-m` holding these lines and the last sentence below.

```bash
git commit -m "feat(inventing): add the Inventing Table's screen and the invention's look" -m "<one line per place the sources won, with file:line>. Loaded by runData only; the screen and the look are unverified until the playtest."
```

> **As built (`795f65b`):** diverged — `build.gradle` passes `-Xlint:all,-classfile` (JOML's `Matrix4fc`, which `InventionItemModel.bake` must name, is an old-version class file, and that lint cannot be suppressed by annotation), and `CLAUDE.md` says so; the screen has no `resize` override (`Screen.resize` rebuilds the widgets through `init`, which restores the two typed fields); `inventingKeysAreInTheLangFile` also loops over `Reason.values()`; reason: the sources won (task review checked every override against 26.3), and the Minor review findings were fixed.

---

### Task 14: Docs, mutation testing and the last checks

**Files:**

- Modify: `README.md`, `docs/api-notes.md`, `docs/playtest-checklist.md`, `docs/mutation-testing.md`, `src/main/templates/META-INF/neoforge.mods.toml`, `docs/superpowers/specs/inventing-table-kids-guide.md`, `docs/superpowers/specs/2026-11-22-inventing-table-design.md` (the `**Status:**` line only), this plan (Status)

- [x] **Step 1: README**

The README has no per-spell sections: its spells are bullets under the intro, then the scribing paragraph, then `## Run it`. Add a new `## The Inventing Table` section directly before `## Run it`, in the README's own voice. Where the intro says the mod "adds spells cast from scrolls", add a short clause that it also adds an Inventing Table. Under `## Docs`, add a bullet linking `docs/superpowers/specs/2026-11-22-inventing-table-design.md` ("the Inventing Table's design").

```markdown
## The Inventing Table

Craft one from a crafting table, an anvil and an enchanting table (in any arrangement). Right-click it to invent an item of
your own:

- Put in a **shape part** (what it looks like) and a **power part** (how it acts).
- Pick a kind: **melee**, **tool** or **food**. A tool needs a tool as its power part and a food needs a food.
- Raise its numbers for emeralds; each step of one number costs twice the step before (1, 2, 4, 8).
- Set its durability for netherite: one ingot per quarter above where it starts, 128 for unlimited (type `oo`).
- Type a name nobody has used and click the result.

Operators and creative players pay nothing, but the parts are still used up. Every invention is written to the
host's book of inventions (`spellcraft/book-of-inventions.json` in the game folder, shared by every world on that
computer) and everyone on the server is told. The console, or the host of a single-player or LAN world, can take a
page out with `/inventions remove <name> confirm`; copies players already hold keep working.

Not built yet: enchantments, thrown and ranged inventions, special ammo, The Book of Inventions item.
```

- [x] **Step 2: API notes**

The last section of `docs/api-notes.md` is `## 27.`; its headings read `## N. Title (context)`. Add `## 28. Inventing Table, step 1a (Task 14)` in the file's own format, with every 26.3 fact this plan's code turned out to depend on, each with the `file:line` you read it at (re-read the line before citing it). First read the bodies of the Task 1-13 commits (`git log main..HEAD --format=%B`): each line there saying the sources won over a snippet is a bullet. At least:

- the GUI names (`GuiGraphicsExtractor`, `extractBackground`, `extractLabels`, `MouseButtonEvent`, `KeyEvent`) and how `AnvilScreen` handles its text field's keys;
- the screen facts the reviews verified: the left mouse button is `InputConstants.MOUSE_BUTTON_LEFT` = 1 (`InputConstants.java:148`; a test for `0` never matches a left click); `KeyEvent.isEscape()` (`InputWithModifiers.java:29-31`; the key code is 41, not GLFW's 256); `imageWidth` and `imageHeight` are `final` and set by the 5-argument constructor `(menu, inventory, title, imageWidth, imageHeight)` (`AbstractContainerScreen.java:38-39`, `:64-76`); `extractBackground` is `public` with `(graphics, mouseX, mouseY, a)` and its `super` call dims the world (`Screen.java:393-395`); `Screen.resize` rebuilds the widgets through `init()` (`Screen.java:358-366`, `:450-458`), so typed text must be kept by the screen;
- `Slot.safeClone` and why a show-only slot needs all three overrides (`AbstractContainerMenu.java:511`, `Slot.java:156`), with the probe's result;
- `ServerPlayer.tick` calls `containerMenu.broadcastChanges()` every tick, and menu data values are sent as whole ints by NeoForge (`AdvancedContainerSetDataPayload`);
- the data component's codec: if it failed on an unknown id, vanilla would refuse to read the component (and with it the component list, at worst the stack) on load (`DataComponentPatch.java:22`, `ItemStack.java:119`); not verified beyond the codec's definition;
- `Consumable.onConsume` shrinks the stack, and how `InventionItem.finishUsingItem` avoids it;
- `Inventory.placeItemBackInInventory(stack, Prediction.SERVER_ONLY)` is the form that exists (there is no one-argument form);
- a `LootPool` reads a single `"condition"` with a `"type"` key (the table's loot JSON);
- `PlayerList.op(NameAndId)` on a GameTest server gives no permissions: use the three-argument form with `LevelBasedPermissionSet.GAMEMASTER`;
- `setNoCombineRepair`, `AnvilUpdateEvent` and `GrindstoneEvent.OnPlaceItem`, and what each one alone leaves open;
- the console's `CommandSourceStack.source` is the server; a function's is too, silent; a function run as a player has a suppressed-output source whose `source` is the player's own `commandSource`; `ServerPlayer.commandSource()`;
- on Windows 11 with JDK 25, `Files.move` with `ATOMIC_MOVE` and `REPLACE_EXISTING` over a file another handle holds open through `Files.newInputStream` (which `Files.readString` uses) throws `AccessDeniedException`, as it does with the older `FileInputStream`; so the rename retry in the book store is the only defence, and has its own test (probe run 2026-12-14);
- `RegisterItemModelsEvent`, `ItemModel.update`, `appendItemLayers` and `appendModelIdentityElement`;
- anything where the sources disagreed with this plan's snippets, and what you used instead;
- the GameTest total after this plan (write it after Step 6's run, then amend this bullet).

- [x] **Step 3: Playtest checklist**

Add a section "Inventing Table (part 1)" to `docs/playtest-checklist.md` directly before `## Real profile` (the file ends `## Evoking II (Part 7)`, `## Real profile`, `## Findings`), in the file's checkbox format (each existing item is one long line; the wrapped lines below are fine):

```markdown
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
- [ ] The durability bar shows and the copy breaks on its last use; an unlimited copy shows no bar.
- [ ] Everyone on the server sees "… invented the …!".
- [ ] The anvil, the grindstone and the crafting grid offer nothing for a copy.
- [ ] `spellcraft/book-of-inventions.json` appears in the game folder after the first invention, and a second world
      on the same computer refuses the first world's names.
- [ ] In a single-player world with cheats off, `/inventions remove <name> confirm` is offered and works for the
      host; a LAN guest is not offered it, and cannot join under the host's name.
- [ ] From the dedicated server console, `inventions remove "<name>" confirm` removes the page and operators are told.
- [ ] As the single-player host, run a datapack function (or `/function`) containing `inventions remove <name> confirm`:
      it must be refused.
- [ ] After a crash or a restored backup that loses a copy, setting the same draft under the same name reads "You
      invented this. Taking it makes another copy." and works.
```

- [x] **Step 4: Mutation testing**

Run: `./gradlew pitest` (in the background, with a timeout of 20 minutes).
Expected: a report that lists `io.github.willrieske.spellcraft.inventing.rules`. The table in `docs/mutation-testing.md` is `| Date | Mutation score | Line coverage | Known survivors (equivalent mutants) |`, and each row is the total for the whole PIT scope (the last row reads 99%, 555/562 killed, 94%, 409/433). Add `| 2026-12-DD (Inventing Table 1a) | S% (K/N killed; from 99%, 555/562, on 2026-11-12) | L% (c/t) | <each new class by name with its mutant count; each survivor and why it is equivalent> |`, and add `io.github.willrieske.spellcraft.inventing.rules.*` to the `Scope:` line (line 3). For every surviving mutant either add the unit test that kills it (TDD: watch it fail against the mutant's behavior first) or write one line in the row saying why it is equivalent. Re-run `./gradlew pitest` if tests were added and record the final numbers.

- [x] **Step 5: Mod description and kids' guide**

- `src/main/templates/META-INF/neoforge.mods.toml`: the `description` is a `'''` literal (lines 45-47). Append one sentence after `...Strength of Ghostrail.` in its existing voice: "An Inventing Table lets players invent their own melee weapons, tools and foods from two parts."
- `docs/superpowers/specs/inventing-table-kids-guide.md`: "not in the game yet" is a clause inside the intro paragraph (lines 5-7). Reword that clause so it reads "Part of it is in the game now, and the rest is what we plan to build.", and add a new line after the paragraph, before `## What is it?`: "The table, and melee, tool and food inventions, are in the game now."

- [x] **Step 6: The last full run**

Run, in this order, each to completion:

1. `./gradlew spotlessApply build` — BUILD SUCCESSFUL.
2. `./gradlew runGameTestServer` twice — `All M required tests passed :)` both times, M = Task 1's baseline + the number of GameTests this plan registers:

   | Task | GameTests |
   |---|---|
   | 7 (copy) | 21 |
   | 8 (guards) | 3 |
   | 9 (block) | 3 |
   | 10a (slot, wallet, inventors) | 11 |
   | 10b (menu, preview slot) | 16 |
   | 10c (take, plus `inventing_menu_opens_on_use` and the save-race test from the task reviews) | 13 |
   | 11 (packet) | 4 |
   | 12 (command, plus `inventing_command_host_is_the_owner` from the task review) | 9 |
   | **Total** | **80** |

   Count the registrations in the code with `git diff main -- src/main/java | grep -c '^+ *SpellcraftGameTests.add(SHARED, "inventing_'` (run it from the repo root in the Bash tool). If that count differs from the numbers above, the count from the code is the truth; say which in the commit body.
3. `./gradlew runData` — BUILD SUCCESSFUL.
4. `powershell -ExecutionPolicy Bypass -File scripts\Deploy-TestEnv.ps1 -CheckOnly` — note its status line for the commit body in Step 7; do not launch the client.

- [x] **Step 7: Mark the plan and commit**

Set this plan's `**Status:**` line (in the preamble, before the first `##` heading) to `implemented <YYYY-MM-DD>; playtest pending`, using today's date, as the repo's earlier plans carry the date. The spec defines steps 1b to 1f, which have no plan yet, so the spec's own `**Status:**` line (line 4) keeps the "more plans to come" form: confirm it reads ``**Status:** plan written (`2026-12-14-inventing-table-1a.md`); phase 2 plan not yet written`` and change it to that if it does not. Then:

```bash
git add README.md docs src/main/templates/META-INF/neoforge.mods.toml src/test
```

```bash
git commit -m "docs(inventing): document step 1a of the Inventing Table" -m "GameTests: M required tests. Deploy-TestEnv -CheckOnly: <its status line>. Screen and look unverified until the playtest."
```

> **As built (`cb336f7`):** diverged — four unit tests were added to kill mutation survivors (`Prices.add(0, 0)`, `InventionNumber.smallestStep`, `Payment.plan` at `Long.MAX_VALUE - 9`, `DurabilityRule.parse("109")`), their RED being the surviving mutant in the pitest report; the registrations were counted with `SpellcraftGameTests.add(` (80), because many registration lines wrap and the plan's grep matched 31; five playtest items were added for what the task reviews could not verify; reason: the plan's pitest step and the task reviews.

---

## Self-review notes

- **Spec coverage.** §2.1 Task 9; §2.2 Tasks 9, 10b; §2.3 Task 13; §2.4–§2.6 Task 10b; §2.7 Task 10c; §3 Tasks 1, 3, 7, 10b; §4.1 Tasks 5, 7; §4.2 Task 13; §4.4 Tasks 7, 8; §5.1–§5.4 Task 7; §7.1, §7.3 Task 2; §7.4, §7.5 Task 10a; §8.1 Task 6; §8.2 Tasks 3, 4, 6; §8.4 (notice) Task 10c; §8.6, §8.7 Task 12; §9 Task 5; §10.1 Tasks 4, 10b; §10.2 Task 11; §10.3 Tasks 1, 4; §10.4 Task 13; §11 Tasks 6, 7, 10b, 10c; §13 across; §14 Task 14.
- **Left for later steps, on purpose:** everything in the first Global Constraint.
- **Not provable here:** the screen, the look, the eating animation, a real second game on one folder, the single-player host with cheats off. Each has a playtest item.

## Divergence index

<!-- generated by plan_map.py --write-index; do not edit -->

| Task | SHA | Divergence |
|---|---|---|
| 1 | `7b04f89` | `build.gradle` also excludes `slf4j-api` from the ArchUnit test dependency (Minecraft's libraries pin 2.0.17 strictly, ArchUnit 1.5.1 asks for 2.0.19), and `.gitignore` gained `logs/`; reason: test resolution failed without the exclusion (task review accepted it). |
| 4 | `4d4ccda` | `ReasonTest.givesTheReasonAtItsOrdinal` carries `@SuppressWarnings("EnumOrdinal")` with a comment; reason: Error Prone flags `ordinal()` under `-Werror`, and the ordinal is the wire value under test. |
| 5 | `1bee9ec` | `Description.Readable` carries `@SuppressWarnings("AvoidCommonTypeNames")` with a comment (the name clashes with `java.lang.Readable`); the unit tests needed no `Bootstrap.bootStrap()`; reason: Error Prone flags the name under `-Werror`, and the plan and later tasks use it. |
| 6 | `1db4bb4` | when a broken file cannot be renamed aside the store keeps the last good book, reports `NOT_READ` and starts the 1-second back-off (the plan emptied the pages and retried on every read); `load` takes a `logBroken` flag so the "not a book" warning is logged once; the rename-retry test is `waitsAndRetriesTheRenameWhileAnotherProgramHoldsTheBook`, holds the file with a `FileInputStream`, is Windows-only (as is the new broken-file test) and asserts at least 50 ms elapsed; reason: task review (Opus) and the coordinator's ruling in line with spec §8.1. |
| 7 | `b6fda60` | `unreadableIsBlankHere` asserts the attribute-modifier list is empty (every stack carries an empty `ATTRIBUTE_MODIFIERS` by default, so "absent" can never hold); the tests use `EntityTypes.ZOMBIE` (the 26.3 name); reason: the sources won, task review accepted both. |
| 10b | `40698c2` | `takes` and `nextPageId` are `final` until Task 10c reassigns them; `EnumOrdinal` is suppressed at class level on `InventingMenu` (Task 10c narrows it to `recompute`) and on `InventingMenuGameTests`; no RED run was recorded for this task; reason: `-Werror` rejects fields that are never reassigned or read, and the implementer wrote tests and code before the first compile (task review approved, Minor notes passed to 10c). |
| 10c | `e2ba706` | 13 GameTests, not 11: `inventing_menu_opens_on_use` (from the Task 10b review) and `inventing_take_a_name_taken_at_the_save_charges_nothing` (from the Task 10c review) were added, so the suite total after this task is 893; `take` checks both prices with `Wallet.covers` before paying either; the `EnumOrdinal` suppression sits on `recompute`; reason: task reviews (10b Sonnet, 10c Opus) and the coordinator's ruling to fix their Minor findings. |
| 12 | `83eaaaf` | 9 GameTests, not 8: `inventing_command_host_is_the_owner` was added, with a public three-argument `Owners.isOwner(source, server, Predicate<ServerPlayer>)` that the one-argument form delegates to (it exists for tests of the host rule), so the suite total after this task is 906; `isRegistered` removes its page before failing on a parse error; reason: the task review found no test reached the host branch of the owner check. |
| 13 | `795f65b` | `build.gradle` passes `-Xlint:all,-classfile` (JOML's `Matrix4fc`, which `InventionItemModel.bake` must name, is an old-version class file, and that lint cannot be suppressed by annotation), and `CLAUDE.md` says so; the screen has no `resize` override (`Screen.resize` rebuilds the widgets through `init`, which restores the two typed fields); `inventingKeysAreInTheLangFile` also loops over `Reason.values()`; reason: the sources won (task review checked every override against 26.3), and the Minor review findings were fixed. |
| 14 | `cb336f7` | four unit tests were added to kill mutation survivors (`Prices.add(0, 0)`, `InventionNumber.smallestStep`, `Payment.plan` at `Long.MAX_VALUE - 9`, `DurabilityRule.parse("109")`), their RED being the surviving mutant in the pitest report; the registrations were counted with `SpellcraftGameTests.add(` (80), because many registration lines wrap and the plan's grep matched 31; five playtest items were added for what the task reviews could not verify; reason: the plan's pitest step and the task reviews. |

## Resume State

- Last completed task: Task 13: The screen and the look
- Commit SHA: cb336f7
- Checkboxes: 100/123 ticked
- Next task: none (plan complete)
- Known-failing tests / caveats: Plan complete: all 16 tasks built and task-reviewed. Automated checks at cb336f7: build green, runData OK, pitest 710/721 (98%), All 906 required tests passed twice (826 baseline + 80). Not verified by any automated check: the screen, the item's look, the real single-player host, two games on one folder (see docs/playtest-checklist.md). Known flake outside this feature: villager_ghost_is_sent_for_a_record_46_blocks_away. Three spec wording changes (8.1 file handling, 4.1 unknown ids, 8.2 name length) await the owner's decision; the spec body is untouched. Deferred Minor findings are in the SDD ledger for /review-will.
