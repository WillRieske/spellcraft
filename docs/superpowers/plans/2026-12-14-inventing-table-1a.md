# Inventing Table Step 1a: The First Playable Table Implementation Plan

**Status:** not started

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A player crafts an **Inventing Table**, opens its screen, puts in a shape part and a power part, picks melee, tool or food, raises numbers for emeralds, sets durability for netherite, types a name, clicks the result and gets a working **invention**; every invention is written to the host's **book of inventions**, everyone sees the notice, and the console or the host can remove a page.

**Architecture:** A pure core, `inventing.rules`, holds every rule and number (kinds, the step rule, prices, payment, names, durability, the ordered result check, button ids, the book's room rules). `inventing` holds the Minecraft side: one block, one menu whose server copy owns the draft and recomputes it every tick, one item `spellcraft:invention` whose copies carry a `Description` data component from which all vanilla data is derived, a book kept in one JSON file through a `BookStore` (file or in-memory), one serverbound packet for the two typed fields, and one command. `client.inventing` holds the screen and an item model type that draws both parts. The client decides nothing.

**Tech Stack:** Minecraft 26.3, NeoForge 26.3.0.23-beta, Java 25, JUnit 5 + jqwik + AssertJ (pure core and the file store), NeoForge GameTests (server rules), Gson (the book file; it ships with Minecraft).

**Spec:** `2026-11-22-inventing-table-design.md`, step 1a of §1.2: §2, §3, §4 (not §4.3), §5.1–§5.4, §7.1, §7.3–§7.5, §8.1, §8.2, §8.4 (the notice only), §8.6 and §8.7 (the console and the host; `remove <name> confirm` only), §9 (the first two settings), §10, §11, §12, §13 (the 1a items). Kids' version: `inventing-table-kids-guide.md`.

**Builds on:** nothing in the spell framework. The probe of 2026-11-23 (saved beside this plan as `2026-12-14-inventing-table-1a-probe.patch`; never apply it, only read it) holds working test code for Task 8 (the refusals) and Task 10 (the show-only slot); those tasks carry it over.

## Global Constraints

- **Not in this step** (spec §1.2): enchantments (no Enchantments tab, no XP price, every invention has an empty enchantment list), thrown and ranged kinds, special ammo, the synced mirror, the creative tab's inventions, the advancements, The Book of Inventions item, `bookOwner`, the pop-up, `remove-by`, `give`, `help`. If a step seems to need one of these, stop and report.
- Server owns state. The client reads only what vanilla syncs (menu slots, menu data values, item components). **One new packet, serverbound only: `InventingText`** (Task 11). No clientbound packet, **no Mixin, no access-transformer line** in this step.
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
  - `Player.drop` takes `(ItemStack, boolean, Prediction)`. Give-or-drop is `player.getInventory().placeItemBackInInventory(stack)`.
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
| `gametest/Inventing{Copy,Guard,Block,Slot,Menu,Take,Packet,Command}GameTests.java`, `InventingTestSupport.java`, `GameTestSupport.java` | GameTests |
| `src/test/java/.../inventing/rules/*Test.java`, `inventing/FileBookStoreTest.java`, `GameTestRegistrationTest.java`, `ArchitectureTest.java`, `SpellAssetsTest.java` | Unit tests |
| `build.gradle`, `CLAUDE.md`, `README.md`, `docs/api-notes.md`, `docs/playtest-checklist.md`, `docs/mutation-testing.md`, `src/main/templates/META-INF/neoforge.mods.toml` | Gates and docs |

---

### Task 1: The pure package, kinds and the step rule

**Files:**

- Create: `inventing/rules/Kind.java`, `inventing/rules/InventionNumber.java`
- Create: `src/test/java/io/github/willrieske/spellcraft/inventing/rules/InventionNumberTest.java`, `InventionNumberPropertiesTest.java`, `KindTest.java`
- Create: `src/test/java/io/github/willrieske/spellcraft/GameTestRegistrationTest.java`
- Modify: `src/test/java/io/github/willrieske/spellcraft/ArchitectureTest.java`, `build.gradle` (pitest lists, near line 160), `CLAUDE.md` (the pure-core rule)

**Interfaces:**

- Produces:
  - `enum Kind { MELEE, TOOL, FOOD, THROWN, RANGED }` with `String id()` (lower case), `List<InventionNumber> numbers()`, `boolean available()` (true for MELEE, TOOL, FOOD in this step), `static Optional<Kind> byId(String)`, `static Optional<Kind> byIndex(int)`.
  - `enum InventionNumber { DAMAGE, ATTACK_SPEED, SHOT_SPEED, MINING_SPEED, HUNGER, SATURATION }` with `String id()`, `double smallestStep()`, `double ceiling()`, `double value(double start, int steps)`, `boolean atCeiling(double start, int steps)`, `static Optional<InventionNumber> byId(String)`, `static Optional<InventionNumber> byIndex(int)`.

- [ ] **Step 1: Measure the GameTest baseline**

Run: `./gradlew runGameTestServer --console=plain 2>&1 | grep "required tests"`
Expected: `All N required tests passed :)`. Write N in this task's commit body; later tasks add to it.

- [ ] **Step 2: Write the failing tests**

`InventionNumberTest.java`:

```java
package io.github.willrieske.spellcraft.inventing.rules;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Nested;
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
         * For any number, start below its ceiling and step count, one more step should never lower the value.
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
         * For any number, start below its ceiling and step count, the value should never pass the ceiling.
         *
         * <p>Method under test: {@link InventionNumber#value(double, int)}
         */
        @Property
        void neverPassesTheCeiling(
                @ForAll InventionNumber number,
                @ForAll @DoubleRange(min = 0.0, max = 20.0) double start,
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

- [ ] **Step 3: Run them to see them fail**

Run: `./gradlew test --tests "*inventing.rules*"`
Expected: FAIL (compilation: `Kind` and `InventionNumber` do not exist).

- [ ] **Step 4: Write the two enums**

`InventionNumber.java`:

```java
package io.github.willrieske.spellcraft.inventing.rules;

import java.util.Arrays;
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

    /** The number stored under {@code id}, if any. */
    public static Optional<InventionNumber> byId(String id) {
        return Arrays.stream(values()).filter(number -> number.id().equals(id)).findFirst();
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

    private final boolean available;
    private final List<InventionNumber> numbers;

    Kind(boolean available, InventionNumber... numbers) {
        this.available = available;
        this.numbers = List.of(numbers);
    }

    /** The name this kind is stored under: its constant name in lower case. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The numbers an invention of this kind has, in the order the screen lists them. */
    public List<InventionNumber> numbers() {
        return numbers;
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

- [ ] **Step 5: Run the tests to see them pass**

Run: `./gradlew test --tests "*inventing.rules*"`
Expected: PASS.

- [ ] **Step 6: Guard the package's purity, and the GameTest list**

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
        List<String> classes;
        try (Stream<Path> files = Files.list(GAMETESTS)) {
            classes = files.filter(file -> file.getFileName().toString().endsWith("GameTests.java"))
                    .filter(file -> !file.getFileName().toString().equals("SpellcraftGameTests.java"))
                    .filter(GameTestRegistrationTest::hasRegisterAll)
                    .map(file -> file.getFileName().toString().replace(".java", ""))
                    .toList();
        }

        // Act & Assert
        assertThat(classes).isNotEmpty().allSatisfy(name -> assertThat(registry)
                .as("%s.registerAll() in SpellcraftGameTests", name)
                .contains(name + ".registerAll();"));
    }

    private static boolean hasRegisterAll(Path file) {
        try {
            return Files.readString(file, StandardCharsets.UTF_8).contains("static void registerAll()");
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
}
```

If this test fails on an existing class (one registered some other way, such as `CastRuleGameTests`), read that class: a class with no `static void registerAll()` is already skipped by the filter; anything else is a real gap to report, not to paper over.

- [ ] **Step 7: Run the whole unit suite**

Run: `./gradlew spotlessApply test`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 8: Commit**

```bash
git add src/main/java/io/github/willrieske/spellcraft/inventing src/test/java/io/github/willrieske/spellcraft build.gradle CLAUDE.md
```

```bash
git commit -m "feat(inventing): add the pure core's kinds and step rule" -m "GameTest baseline: N required tests."
```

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

- [ ] **Step 1: Write the failing tests**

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
         * For any start and durability, one more use should never cost less, and the price should never be negative
         * nor more than unlimited costs.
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
         * When the amount owed is the largest 64-bit value, plan should find no way to pay and not overflow.
         *
         * <p>Method under test: {@link Payment#plan(long, long, long)}
         */
        @Test
        void isEmptyForAPriceTooLargeToPay() {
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

- [ ] **Step 2: Run them to see them fail**

Run: `./gradlew test --tests "*PricesTest" --tests "*PaymentTest"`
Expected: FAIL (compilation).

- [ ] **Step 3: Write the two classes**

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
        long blocksTaken = (rest + BLOCK - 1) / BLOCK;
        if (rest > Long.MAX_VALUE - BLOCK || blocksTaken > blocks) {
            return Optional.empty();
        }
        return Optional.of(new Take(looseTaken, blocksTaken, blocksTaken * BLOCK - rest));
    }
}
```

- [ ] **Step 4: Run the tests to see them pass**

Run: `./gradlew spotlessApply test --tests "*Prices*" --tests "*Payment*"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/io/github/willrieske/spellcraft/inventing/rules src/test/java/io/github/willrieske/spellcraft/inventing/rules
```

```bash
git commit -m "feat(inventing): add emerald and netherite prices and payment"
```

---

### Task 3: Names and durability

**Files:**

- Create: `inventing/rules/NameRule.java`, `inventing/rules/DurabilityRule.java`
- Create: `src/test/java/.../inventing/rules/NameRuleTest.java`, `DurabilityRuleTest.java`

**Interfaces:**

- Consumes: `Prices.UNLIMITED`, `Prices.quarter(int)`.
- Produces:
  - `enum NameRule.Verdict { OK, EMPTY, NOT_ALLOWED }`, `NameRule.MAX_LENGTH = 32`, `static NameRule.Verdict NameRule.check(String typed)`, `static String NameRule.clean(String typed)` (trimmed, runs of spaces made one), `static String NameRule.key(String name)` (two names are the same when their keys are equal).
  - `record DurabilityRule.Parsed(boolean valid, int durability)`, `static DurabilityRule.Parsed DurabilityRule.parse(String text, int start)`, `static long DurabilityRule.bound(int start)`, `DurabilityRule.MAX_TEXT = 10`.

- [ ] **Step 1: Write the failing tests**

`NameRuleTest.java`:

```java
package io.github.willrieske.spellcraft.inventing.rules;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Unit tests for {@link NameRule}. Inventing spec §8.2. */
class NameRuleTest {
    @Nested
    class Check {
        /**
         * When a name is empty or only spaces, check should say it is empty.
         *
         * <p>Method under test: {@link NameRule#check(String)}
         */
        @Test
        void saysEmptyForNothingOrSpaces() {
            assertThat(NameRule.check("")).isEqualTo(NameRule.Verdict.EMPTY);
            assertThat(NameRule.check("   ")).isEqualTo(NameRule.Verdict.EMPTY);
        }

        /**
         * When a name is 32 characters it should pass, and 33 should not.
         *
         * <p>Method under test: {@link NameRule#check(String)}
         */
        @Test
        void allowsThirtyTwoCharactersAndNoMore() {
            assertThat(NameRule.check("a".repeat(32))).isEqualTo(NameRule.Verdict.OK);
            assertThat(NameRule.check("a".repeat(33))).isEqualTo(NameRule.Verdict.NOT_ALLOWED);
        }

        /**
         * When a name holds letters, marks, digits, punctuation, symbols and plain spaces, check should allow it.
         *
         * <p>Method under test: {@link NameRule#check(String)}
         */
        @Test
        void allowsLettersDigitsPunctuationSymbolsAndSpaces() {
            assertThat(NameRule.check("Sword Slinger 2!")).isEqualTo(NameRule.Verdict.OK);
            assertThat(NameRule.check("Caf\u00e9 \u2764")).isEqualTo(NameRule.Verdict.OK);
            assertThat(NameRule.check("Cafe\u0301")).isEqualTo(NameRule.Verdict.OK);
        }

        /**
         * When a name holds a control character, a text-reversing format character, the section sign, a private-use
         * character, an unpaired surrogate, a line separator or a space that is not the plain one, check should refuse
         * it.
         *
         * <p>Method under test: {@link NameRule#check(String)}
         */
        @Test
        void refusesWhatTheSpecLists() {
            assertThat(NameRule.check("a\u0007b")).isEqualTo(NameRule.Verdict.NOT_ALLOWED);
            assertThat(NameRule.check("a\u202Eb")).isEqualTo(NameRule.Verdict.NOT_ALLOWED);
            assertThat(NameRule.check("a\u00A7b")).isEqualTo(NameRule.Verdict.NOT_ALLOWED);
            assertThat(NameRule.check("a\uE000b")).isEqualTo(NameRule.Verdict.NOT_ALLOWED);
            assertThat(NameRule.check("a\uD800b")).isEqualTo(NameRule.Verdict.NOT_ALLOWED);
            assertThat(NameRule.check("a\u2028b")).isEqualTo(NameRule.Verdict.NOT_ALLOWED);
            assertThat(NameRule.check("a\u00A0b")).isEqualTo(NameRule.Verdict.NOT_ALLOWED);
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
        @Test
        void usesTheRootLocale() {
            java.util.Locale saved = java.util.Locale.getDefault();
            try {
                java.util.Locale.setDefault(java.util.Locale.forLanguageTag("tr-TR"));
                assertThat(NameRule.key("TITAN")).isEqualTo(NameRule.key("titan"));
            } finally {
                java.util.Locale.setDefault(saved);
            }
        }

        /**
         * When a name is typed with one character for an accented letter and with a letter plus an accent, when it
         * is typed with a sharp s and with a double s, and when it has one space and two, each pair should have one
         * key.
         *
         * <p>Method under test: {@link NameRule#key(String)}
         */
        @Test
        void treatsLookAlikesAsOneName() {
            assertThat(NameRule.key("Caf\u00e9")).isEqualTo(NameRule.key("Cafe\u0301"));
            assertThat(NameRule.key("STRASSE")).isEqualTo(NameRule.key("stra\u00dfe"));
            assertThat(NameRule.key("A B")).isEqualTo(NameRule.key("A  B"));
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
import org.junit.jupiter.api.Test;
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
        @CsvSource({"16, 524", "2031, 66547", "1, 128", "2147483000, 2147483647"})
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
        @Test
        void followsTheStartWhenEmpty() {
            assertThat(DurabilityRule.parse("", 2031)).isEqualTo(new DurabilityRule.Parsed(true, 2031));
            assertThat(DurabilityRule.parse("  ", 2031)).isEqualTo(new DurabilityRule.Parsed(true, 2031));
        }

        /**
         * When the field holds digits within range, parse should give that number.
         *
         * <p>Method under test: {@link DurabilityRule#parse(String, int)}
         */
        @ParameterizedTest(name = "[{index}] \"{0}\" -> {1}")
        @CsvSource({"1, 1", "465, 465", " 465 , 465", "524, 524"})
        void readsDigits(String text, int expected) {
            assertThat(DurabilityRule.parse(text, 16)).isEqualTo(new DurabilityRule.Parsed(true, expected));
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

- [ ] **Step 2: Run them to see them fail**

Run: `./gradlew test --tests "*NameRuleTest" --tests "*DurabilityRuleTest"`
Expected: FAIL (compilation).

- [ ] **Step 3: Write the two classes**

`NameRule.java`:

```java
package io.github.willrieske.spellcraft.inventing.rules;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Which names an invention may have, and when two names are the same.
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

- [ ] **Step 4: Run the tests to see them pass**

Run: `./gradlew spotlessApply test --tests "*NameRule*" --tests "*DurabilityRule*"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/io/github/willrieske/spellcraft/inventing/rules src/test/java/io/github/willrieske/spellcraft/inventing/rules
```

```bash
git commit -m "feat(inventing): add the name rule and the durability field's rule"
```

---

### Task 4: The result check, button ids and the book's room rules

**Files:**

- Create: `inventing/rules/Reason.java`, `ResultCheck.java`, `ButtonIds.java`, `PageCover.java`, `BookRules.java`
- Create: `src/test/java/.../inventing/rules/ResultCheckTest.java`, `ButtonIdsTest.java`, `ButtonIdsPropertiesTest.java`, `BookRulesTest.java`

**Interfaces:**

- Consumes: `Kind`, `NameRule.Verdict`, `NameRule.key`.
- Produces:
  - `enum Reason` in this order, each with `String key()` (its lang key) and `boolean ok()`: `NONE` (ok), `MAKE_AGAIN` (ok), `NO_SHAPE`, `NO_POWER`, `PART_IS_INVENTION`, `POWER_NOT_TOOL`, `POWER_NOT_FOOD`, `BAD_DURABILITY`, `NO_NAME`, `BAD_NAME`, `NAME_TAKEN`, `BOOK_FULL`, `PLAYER_FULL`, `CANNOT_PAY`, `NOT_SAVED`, `NOT_READ`, `NEWER_BOOK`; `static Optional<Reason> Reason.byIndex(int)`.
  - `record PageCover(UUID id, String name, String inventorName, UUID inventorId)`.
  - `enum BookRules.Room { OK, NAME_TAKEN, BOOK_FULL, PLAYER_FULL }`, `static BookRules.Room BookRules.room(List<PageCover> covers, String name, UUID inventor, int maxInventions, int maxPerPlayer, boolean freeInventor)`, `static Optional<PageCover> BookRules.byName(List<PageCover> covers, String name)`.
  - `record ResultCheck.Inputs(boolean hasShape, boolean hasPower, boolean partIsInvention, Kind kind, boolean powerIsTool, boolean powerIsFood, boolean durabilityValid, NameRule.Verdict name, boolean makingAgain, BookRules.Room room, boolean canPay)`, `static Reason ResultCheck.first(ResultCheck.Inputs inputs)`.
  - `enum ButtonIds.Action { SET_KIND, STEP_UP, STEP_DOWN, INVENT, INVENT_SHIFT }`, `record ButtonIds.Click(ButtonIds.Action action, int argument)`, `static int ButtonIds.encode(ButtonIds.Action action, int argument)`, `static Optional<ButtonIds.Click> ButtonIds.decode(int id)`.

- [ ] **Step 1: Write the failing tests**

`BookRulesTest.java`:

```java
package io.github.willrieske.spellcraft.inventing.rules;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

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
        @Test
        void stopsAPayingPlayerAtTheirLimitAndNotAFreeInventor() {
            assertThat(BookRules.room(BOOK, "Starhammer", LIAM, 1000, 2, false)).isEqualTo(BookRules.Room.PLAYER_FULL);
            assertThat(BookRules.room(BOOK, "Starhammer", LIAM, 1000, 2, true)).isEqualTo(BookRules.Room.OK);
            assertThat(BookRules.room(BOOK, "Starhammer", LIAM, 3, 2, true)).isEqualTo(BookRules.Room.BOOK_FULL);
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
            assertThat(BookRules.byName(BOOK, "PIE")).map(PageCover::id).contains(new UUID(1, 3));
            assertThat(BookRules.byName(BOOK, "Cake")).isEmpty();
        }
    }
}
```

`ResultCheckTest.java`:

```java
package io.github.willrieske.spellcraft.inventing.rules;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Unit tests for {@link ResultCheck}: each reason alone, and the order when two apply. Inventing spec §2.6. */
class ResultCheckTest {
    /** A draft that passes every check. */
    private static final ResultCheck.Inputs GOOD = new ResultCheck.Inputs(
            true, true, false, Kind.MELEE, false, false, true, NameRule.Verdict.OK, false, BookRules.Room.OK, true);

    private static ResultCheck.Inputs with(Kind kind, boolean powerIsTool, boolean powerIsFood) {
        return new ResultCheck.Inputs(
                true, true, false, kind, powerIsTool, powerIsFood, true, NameRule.Verdict.OK, false, BookRules.Room.OK,
                true);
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
        @Test
        void givesEachReasonAlone() {
            assertThat(ResultCheck.first(new ResultCheck.Inputs(
                            false, true, false, Kind.MELEE, false, false, true, NameRule.Verdict.OK, false,
                            BookRules.Room.OK, true)))
                    .isEqualTo(Reason.NO_SHAPE);
            assertThat(ResultCheck.first(new ResultCheck.Inputs(
                            true, false, false, Kind.MELEE, false, false, true, NameRule.Verdict.OK, false,
                            BookRules.Room.OK, true)))
                    .isEqualTo(Reason.NO_POWER);
            assertThat(ResultCheck.first(new ResultCheck.Inputs(
                            true, true, true, Kind.MELEE, false, false, true, NameRule.Verdict.OK, false,
                            BookRules.Room.OK, true)))
                    .isEqualTo(Reason.PART_IS_INVENTION);
            assertThat(ResultCheck.first(with(Kind.TOOL, false, true))).isEqualTo(Reason.POWER_NOT_TOOL);
            assertThat(ResultCheck.first(with(Kind.FOOD, true, false))).isEqualTo(Reason.POWER_NOT_FOOD);
            assertThat(ResultCheck.first(new ResultCheck.Inputs(
                            true, true, false, Kind.MELEE, false, false, false, NameRule.Verdict.OK, false,
                            BookRules.Room.OK, true)))
                    .isEqualTo(Reason.BAD_DURABILITY);
            assertThat(ResultCheck.first(new ResultCheck.Inputs(
                            true, true, false, Kind.MELEE, false, false, true, NameRule.Verdict.EMPTY, false,
                            BookRules.Room.OK, true)))
                    .isEqualTo(Reason.NO_NAME);
            assertThat(ResultCheck.first(new ResultCheck.Inputs(
                            true, true, false, Kind.MELEE, false, false, true, NameRule.Verdict.NOT_ALLOWED, false,
                            BookRules.Room.OK, true)))
                    .isEqualTo(Reason.BAD_NAME);
            assertThat(ResultCheck.first(new ResultCheck.Inputs(
                            true, true, false, Kind.MELEE, false, false, true, NameRule.Verdict.OK, false,
                            BookRules.Room.NAME_TAKEN, true)))
                    .isEqualTo(Reason.NAME_TAKEN);
            assertThat(ResultCheck.first(new ResultCheck.Inputs(
                            true, true, false, Kind.MELEE, false, false, true, NameRule.Verdict.OK, false,
                            BookRules.Room.BOOK_FULL, true)))
                    .isEqualTo(Reason.BOOK_FULL);
            assertThat(ResultCheck.first(new ResultCheck.Inputs(
                            true, true, false, Kind.MELEE, false, false, true, NameRule.Verdict.OK, false,
                            BookRules.Room.PLAYER_FULL, true)))
                    .isEqualTo(Reason.PLAYER_FULL);
            assertThat(ResultCheck.first(new ResultCheck.Inputs(
                            true, true, false, Kind.MELEE, false, false, true, NameRule.Verdict.OK, false,
                            BookRules.Room.OK, false)))
                    .isEqualTo(Reason.CANNOT_PAY);
        }

        /**
         * When a tool part is the power part of a melee invention, or a food of a tool-less kind, first should not
         * mind: the fit matters only for tool and food.
         *
         * <p>Method under test: {@link ResultCheck#first}
         */
        @Test
        void checksTheFitOnlyForToolAndFood() {
            assertThat(ResultCheck.first(with(Kind.MELEE, false, false))).isEqualTo(Reason.NONE);
            assertThat(ResultCheck.first(with(Kind.TOOL, true, false))).isEqualTo(Reason.NONE);
            assertThat(ResultCheck.first(with(Kind.FOOD, false, true))).isEqualTo(Reason.NONE);
        }

        /**
         * When several checks fail, first should give the earliest in the order of spec §2.6.
         *
         * <p>Method under test: {@link ResultCheck#first}
         */
        @Test
        void givesTheEarliestWhenSeveralFail() {
            assertThat(ResultCheck.first(new ResultCheck.Inputs(
                            false, false, false, Kind.TOOL, false, false, false, NameRule.Verdict.EMPTY, false,
                            BookRules.Room.BOOK_FULL, false)))
                    .isEqualTo(Reason.NO_SHAPE);
            assertThat(ResultCheck.first(new ResultCheck.Inputs(
                            true, true, false, Kind.MELEE, false, false, false, NameRule.Verdict.EMPTY, false,
                            BookRules.Room.BOOK_FULL, false)))
                    .isEqualTo(Reason.BAD_DURABILITY);
            assertThat(ResultCheck.first(new ResultCheck.Inputs(
                            true, true, false, Kind.MELEE, false, false, true, NameRule.Verdict.OK, false,
                            BookRules.Room.PLAYER_FULL, false)))
                    .isEqualTo(Reason.PLAYER_FULL);
        }

        /**
         * When the player is making their own invention again, first should skip the name and room checks, say so,
         * and still ask whether they can pay.
         *
         * <p>Method under test: {@link ResultCheck#first}
         */
        @Test
        void letsAPlayerMakeTheirOwnInventionAgain() {
            assertThat(ResultCheck.first(new ResultCheck.Inputs(
                            true, true, false, Kind.MELEE, false, false, true, NameRule.Verdict.OK, true,
                            BookRules.Room.NAME_TAKEN, true)))
                    .isEqualTo(Reason.MAKE_AGAIN);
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

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Unit tests for {@link ButtonIds}. Inventing spec §10.1. */
class ButtonIdsTest {
    @Nested
    class Decode {
        /**
         * When an id names an action this build does not know, a negative id or an argument that does not fit,
         * decode should give nothing.
         *
         * <p>Method under test: {@link ButtonIds#decode(int)}
         */
        @Test
        void givesNothingForAnUnknownAction() {
            assertThat(ButtonIds.decode(0)).isEmpty();
            assertThat(ButtonIds.decode(-1)).isEmpty();
            assertThat(ButtonIds.decode(99 << 16)).isEmpty();
            assertThat(ButtonIds.decode(Integer.MIN_VALUE)).isEmpty();
        }

        /**
         * When an id was made by encode, decode should give back the action and the argument.
         *
         * <p>Method under test: {@link ButtonIds#decode(int)}
         */
        @Test
        void readsWhatEncodeWrote() {
            int id = ButtonIds.encode(ButtonIds.Action.STEP_UP, 3);
            assertThat(ButtonIds.decode(id)).contains(new ButtonIds.Click(ButtonIds.Action.STEP_UP, 3));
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

- [ ] **Step 2: Run them to see them fail**

Run: `./gradlew test --tests "*ResultCheckTest" --tests "*ButtonIds*" --tests "*BookRulesTest"`
Expected: FAIL (compilation).

- [ ] **Step 3: Write the five classes**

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

- [ ] **Step 4: Run the whole unit suite**

Run: `./gradlew spotlessApply test`
Expected: BUILD SUCCESSFUL (the ArchUnit purity rule of Task 1 passes with these five classes).

- [ ] **Step 5: Commit**

```bash
git add src/main/java/io/github/willrieske/spellcraft/inventing/rules src/test/java/io/github/willrieske/spellcraft/inventing/rules
```

```bash
git commit -m "feat(inventing): add the result check, button ids and the book's room rules"
```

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

A description holds only plain ids and numbers, and its codec accepts any well-formed id, known or not: if the codec failed on an unknown id, vanilla would drop the whole component from the stack as it loads, for good (`DataComponentPatch.java:22`; Inventing spec §4.1). The look-up happens in `read()`.

- [ ] **Step 1: Write the failing test**

`DescriptionTest.java` (plain JUnit: `Identifier`, `UUIDUtil` and the codec classes load without a Minecraft bootstrap; if one of them turns out to need the bootstrap, move these three tests into Task 7's GameTest class instead and say so in the commit body):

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
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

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
         * true whatever values they recorded; when any one of those differs it should be false.
         *
         * <p>Method under test: {@link Body#sameInvention(Body)}
         */
        @Test
        void comparesWhatThePlayerChose() {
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
            assertThat(first.sameInvention(body("minecraft:bone", 1, 2031))).isFalse();
            assertThat(first.sameInvention(body("minecraft:stick", 2, 2031))).isFalse();
            assertThat(first.sameInvention(body("minecraft:stick", 1, 2032))).isFalse();
        }
    }
}
```

- [ ] **Step 2: Run it to see it fail**

Run: `./gradlew test --tests "*DescriptionTest"`
Expected: FAIL (compilation).

- [ ] **Step 3: Write `Part`, `Body`, `Description`**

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
     * potion, or a format newer than this build writes, gives nothing, and the copy is then a blank invention here.
     */
    public Optional<Readable> read() {
        if (body.format() > Body.FORMAT) {
            return Optional.empty();
        }
        Optional<Kind> kind = body.kindOf();
        Optional<ItemStack> shape = body.shape().stack();
        Optional<ItemStack> power = body.power().stack();
        if (kind.isEmpty() || shape.isEmpty() || power.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new Readable(kind.get(), shape.get(), power.get()));
    }
}
```

- [ ] **Step 4: Register the component and add the config section**

`ModInventing.java`:

```java
package io.github.willrieske.spellcraft.inventing;

/** Everything the Inventing Table registers. Inventing spec §10.5. */
public final class ModInventing {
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

- [ ] **Step 5: Run the tests and the build**

Run: `./gradlew spotlessApply build`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 6: Commit**

```bash
git add src/main/java/io/github/willrieske/spellcraft src/test/java/io/github/willrieske/spellcraft/inventing
```

```bash
git commit -m "feat(inventing): add the description component and the inventing config section"
```

---

### Task 6: The book and its two stores

**Files:**

- Create: `inventing/StoredPage.java`, `inventing/BookStore.java`, `inventing/MemoryBookStore.java`, `inventing/FileBookStore.java`, `inventing/Book.java`, `inventing/Books.java`
- Create: `src/test/java/io/github/willrieske/spellcraft/inventing/FileBookStoreTest.java`, `MemoryBookStoreTest.java`

**Interfaces:**

- Consumes: `PageCover`, `BookRules.room`, `BookRules.byName`, `Description`, `Body.CODEC`.
- Produces:
  - `record StoredPage(PageCover cover, JsonObject body)`.
  - `interface BookStore` with `enum Outcome { DONE, NAME_TAKEN, BOOK_FULL, PLAYER_FULL, NOT_SAVED, NOT_READ, NEWER_BOOK }`, `record Snapshot(List<StoredPage> pages, Outcome state)` (`state` is `DONE`, `NOT_READ` or `NEWER_BOOK`), `Snapshot read()`, `Outcome add(StoredPage page, int maxInventions, int maxPerPlayer, boolean freeInventor)`, `Outcome remove(Set<UUID> ids)`.
  - `final class MemoryBookStore implements BookStore` (public no-arg constructor).
  - `final class FileBookStore implements BookStore` with `FileBookStore(Path file)` and `FileBookStore(Path file, FileBookStore.TextReader reader)`; `interface FileBookStore.TextReader { String read(Path file) throws IOException; }`; `FileBookStore.FORMAT = 1`.
  - `final class Book` with `Book(BookStore store)`, `BookStore.Snapshot snapshot()`, `List<PageCover> covers()`, `Optional<StoredPage> byName(String name)`, `Optional<Description> description(StoredPage page)`, `BookStore.Outcome add(Description description, int maxInventions, int maxPerPlayer, boolean freeInventor)`, `BookStore.Outcome remove(String name)`.
  - `Books.of(MinecraftServer server)` returns that server's `Book` (file-backed, or in-memory on a GameTest server).

The file store never decodes a page's body: it keeps each body as the JSON it read and writes it back, so a page this world cannot understand survives every change (Inventing spec §8.1). Only `Book.description` decodes a body.

- [ ] **Step 1: Write the failing tests**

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
         * read, and never rename the file.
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

            // Assert
            assertThat(snapshot.state()).isEqualTo(BookStore.Outcome.NOT_READ);
            assertThat(snapshot.pages()).extracting(p -> p.cover().name()).containsExactly("Sunblade");
            assertThat(tries[0]).isGreaterThan(1);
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
         * When a page whose body this world cannot understand is in the file, adding and removing other pages should
         * leave that page's text exactly as it was, keep its name taken, and still let it be removed.
         *
         * <p>Method under test: {@link FileBookStore#add}
         */
        @Test
        void leavesAPageItCannotUnderstandUntouched() throws IOException {
            // Arrange
            Files.createDirectories(file.getParent());
            String strange = "{\"id\":\"00000000-0000-0001-0000-000000000009\",\"name\":\"Moonhat\","
                    + "\"inventor_name\":\"Ada\",\"inventor_id\":\"00000000-0000-0000-0000-000000000007\","
                    + "\"body\":{\"format\":1,\"kind\":\"hat\",\"shape\":{\"item\":\"gone:thing\"},\"extra\":[1,2,3]}}";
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
            assertThat(sameName).isEqualTo(BookStore.Outcome.NAME_TAKEN);
            assertThat(store.remove(Set.of(before.cover().id()))).isEqualTo(BookStore.Outcome.DONE);
            assertThat(names(store)).containsExactly("Pie");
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
    }
}
```

- [ ] **Step 2: Run them to see them fail**

Run: `./gradlew test --tests "*BookStoreTest"`
Expected: FAIL (compilation).

- [ ] **Step 3: Write `StoredPage`, `BookStore`, `MemoryBookStore`**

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
        NEWER_BOOK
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
        Outcome outcome = FileBookStore.outcomeOf(BookRules.room(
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

- [ ] **Step 4: Write `FileBookStore`**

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

    private static final Gson GSON =
            new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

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

    private final Path file;
    private final Path lockFile;
    private final TextReader reader;
    private final Object monitor;

    private List<StoredPage> pages = List.of();
    private Outcome state = Outcome.DONE;
    private boolean everRead;
    private long seenTime;
    private long seenSize;

    /** A store on {@code file}, which need not exist yet. */
    public FileBookStore(Path file) {
        this(file, path -> Files.readString(path, StandardCharsets.UTF_8));
    }

    /** A store on {@code file} that reads through {@code reader}. */
    public FileBookStore(Path file, TextReader reader) {
        this.file = file.toAbsolutePath().normalize();
        this.lockFile = this.file.resolveSibling("book-of-inventions.lock");
        this.reader = reader;
        this.monitor = MONITORS.computeIfAbsent(this.file, path -> new Object());
    }

    /** The store outcome for a verdict of the room rules. */
    static Outcome outcomeOf(BookRules.Room room) {
        return switch (room) {
            case OK -> Outcome.DONE;
            case NAME_TAKEN -> Outcome.NAME_TAKEN;
            case BOOK_FULL -> Outcome.BOOK_FULL;
            case PLAYER_FULL -> Outcome.PLAYER_FULL;
        };
    }

    @Override
    public Snapshot read() {
        synchronized (monitor) {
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
            Outcome outcome = outcomeOf(BookRules.room(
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
     * {@code edit} said {@link Outcome#DONE}.
     */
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
                write(fresh);
                pages = List.copyOf(fresh);
                remember();
                return Outcome.DONE;
            } catch (IOException e) {
                LOGGER.error("The book of inventions could not be saved: {}", file, e);
                return Outcome.NOT_SAVED;
            }
        }
    }

    /** Whether the file's modified time or size differs from what this store last saw. */
    private boolean changedOnDisk() {
        try {
            if (!Files.exists(file)) {
                return seenSize != -1;
            }
            return Files.getLastModifiedTime(file).toMillis() != seenTime || Files.size(file) != seenSize;
        } catch (IOException e) {
            return true;
        }
    }

    /** Notes the file's modified time and size as seen. */
    private void remember() {
        everRead = true;
        try {
            if (Files.exists(file)) {
                seenTime = Files.getLastModifiedTime(file).toMillis();
                seenSize = Files.size(file);
            } else {
                seenTime = 0;
                seenSize = -1;
            }
        } catch (IOException e) {
            seenSize = -2;
        }
    }

    /** Reads the file fresh into {@link #pages} and {@link #state}. On {@link Loaded#BUSY} the old pages stay. */
    private Loaded load() {
        if (!Files.exists(file)) {
            pages = List.of();
            state = Outcome.DONE;
            remember();
            return Loaded.OK;
        }
        String text = null;
        for (int attempt = 0; attempt < TRIES && text == null; attempt++) {
            try {
                text = reader.read(file);
            } catch (IOException e) {
                pause();
            }
        }
        if (text == null) {
            LOGGER.warn("The book of inventions could not be opened; keeping the last one read: {}", file);
            state = Outcome.NOT_READ;
            return Loaded.BUSY;
        }
        try {
            JsonObject root = JsonParser.parseString(text).getAsJsonObject();
            if (root.get("format").getAsInt() > FORMAT) {
                pages = List.of();
                state = Outcome.NEWER_BOOK;
                remember();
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
                        page.getAsJsonObject("body")));
            }
            pages = List.copyOf(read);
            state = Outcome.DONE;
            remember();
            return Loaded.OK;
        } catch (RuntimeException e) {
            // Gson reports every malformed shape with an unchecked exception of one kind or another.
            LOGGER.warn("The book of inventions is not a book: {}", file, e);
            return Loaded.BROKEN;
        }
    }

    /** Takes the lock, reads once more, and sets the file aside if it is still not a book. */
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
        remember();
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
        Path temporary = file.resolveSibling("book-of-inventions.json.tmp");
        Files.writeString(temporary, GSON.toJson(root), StandardCharsets.UTF_8);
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
                pause();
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

Three things to check as you write it:

- `StoredPage` is a record over a Gson `JsonObject`, whose `equals` compares content; the tests rely on that.
- Error Prone may flag `Thread.sleep` (`ThreadSleep`-style checks) or the caught `RuntimeException`; suppress with the check's name and a one-line reason, as CLAUDE.md says.
- `move` ends with `throw last;`: `last` is never null there because `TRIES` is positive. If Error Prone's nullness check objects, initialise `last` with `new IOException("no attempt made")`.

- [ ] **Step 5: Write `Book` and `Books`**

`Book.java`:

```java
package io.github.willrieske.spellcraft.inventing;

/**
 * The book of inventions as the rest of the mod uses it: pages by name, descriptions in and out. The store beneath
 * decides where the pages are kept.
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
        return store.read().pages().stream().map(StoredPage::cover).toList();
    }

    /** The page whose name is the same as {@code name} by the name rule, if any. */
    public Optional<StoredPage> byName(String name) {
        String key = NameRule.key(name);
        return store.read().pages().stream()
                .filter(page -> NameRule.key(page.cover().name()).equals(key))
                .findFirst();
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
 * Each running server's book. A new store is made each time a server starts. A GameTest server always gets a book in
 * memory, because every Gradle run shares the {@code run/} folder and a test run must never write into the dev
 * game's book.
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

    /** Forgets a stopped server's book, so the next server reads the file anew. */
    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        BOOKS.remove(event.getServer());
    }
}
```

- [ ] **Step 6: Run the tests and the build**

Run: `./gradlew spotlessApply build`
Expected: BUILD SUCCESSFUL. If `leavesAPageItCannotUnderstandUntouched` or `noticesAChangeOfSizeWithTheSameModifiedTime` fails, the store is wrong, not the test: the first means a body was decoded or re-shaped, the second that the change check looks at the time alone.

- [ ] **Step 7: Commit**

```bash
git add src/main/java/io/github/willrieske/spellcraft/inventing src/test/java/io/github/willrieske/spellcraft/inventing
```

```bash
git commit -m "feat(inventing): add the book of inventions and its file and memory stores"
```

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
  - `static Description InventionStacks.describe(Kind kind, ItemStack shape, ItemStack power, Map<InventionNumber, Integer> steps, int durability, String name, String inventorName, UUID inventorId, UUID pageId)`, `static ItemStack InventionStacks.copy(Description description)`, `static void InventionStacks.sync(ItemStack stack)`, `static boolean InventionStacks.isCopy(ItemStack stack)`.
  - `InventingTestSupport`: `LIAM` (`UUID`), `static Description describe(Kind kind, Item shape, Item power, Map<InventionNumber, Integer> steps, int durability, String name)`, `static ItemStack copy(Kind kind, Item shape, Item power, Map<InventionNumber, Integer> steps, int durability)`.

How a copy works (Inventing spec §4.1, §5.1–§5.4). A copy is one `spellcraft:invention` stack with a `Description`. `InventionStacks.sync` writes the vanilla data that makes it behave, all worked out from the description, and vanilla then does the rest: `ItemStack.postHurtEnemy` takes durability through the `WEAPON` component, `Item.mineBlock` through `TOOL`, and `Item.use` starts eating through `CONSUMABLE`. The one thing the item itself does is finish a bite without shrinking the stack. `sync` is also the repair: when a copy's description is unreadable in this world, `sync` leaves only the name, so the copy does nothing here; when it is readable again, `sync` puts everything back. The item calls `sync` once a second for a copy in a hand.

- [ ] **Step 1: Write the test support and the failing GameTests**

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

    private InventingCopyGameTests() {}

    static void registerAll() {
        SpellcraftGameTests.add(SHARED, "inventing_copy_melee_numbers", InventingCopyGameTests::meleeNumbers);
        SpellcraftGameTests.add(SHARED, "inventing_copy_melee_hit_takes_a_use", InventingCopyGameTests::hitTakesAUse);
        SpellcraftGameTests.add(SHARED, "inventing_copy_last_use_breaks", InventingCopyGameTests::lastUseBreaks);
        SpellcraftGameTests.add(SHARED, "inventing_copy_unlimited_never_wears", InventingCopyGameTests::unlimited);
        SpellcraftGameTests.add(SHARED, "inventing_copy_creative_uses_none", InventingCopyGameTests::creativeUsesNone);
        SpellcraftGameTests.add(SHARED, "inventing_copy_tool_mines", InventingCopyGameTests::toolMines);
        SpellcraftGameTests.add(SHARED, "inventing_copy_food_bite", InventingCopyGameTests::foodBite);
        SpellcraftGameTests.add(SHARED, "inventing_copy_food_after_effects", InventingCopyGameTests::foodAfterEffects);
        SpellcraftGameTests.add(SHARED, "inventing_copy_blank_does_nothing", InventingCopyGameTests::blank);
        SpellcraftGameTests.add(SHARED, "inventing_copy_uses_recorded_numbers", InventingCopyGameTests::recorded);
        SpellcraftGameTests.add(SHARED, "inventing_copy_unknown_id_is_blank_here", InventingCopyGameTests::unknownId);
        SpellcraftGameTests.add(SHARED, "inventing_copy_sync_repairs", InventingCopyGameTests::syncRepairs);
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
        helper.assertTrue(Math.abs(attribute(copy, Attributes.ATTACK_SPEED, 4.0) - 2.4) < 1e-9, "attack speed 2.4");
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
     * as the pickaxe, drop what stone drops, keep the pickaxe's damage and attack speed, and lose one use per block.
     *
     * <p>Method under test: {@link InventionStacks#copy(Description)}
     */
    static void toolMines(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        ItemStack pickaxe = new ItemStack(Items.IRON_PICKAXE);
        ItemStack copy = InventingTestSupport.copy(
                Kind.TOOL, Items.STICK, Items.IRON_PICKAXE, Map.of(InventionNumber.MINING_SPEED, 4), 250);
        BlockState stone = Blocks.STONE.defaultBlockState();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.STONE);

        // Act
        copy.mineBlock(helper.getLevel(), stone, pos, player);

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
        helper.assertValueEqual(copy.getDamageValue(), 1, "one use per block, not the pickaxe's own rate");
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
        helper.assertValueEqual(player.getFoodData().getFoodLevel(), 16, "fed 6");
        helper.assertTrue(after == copy, "the same stack comes back");
        helper.assertValueEqual(copy.getCount(), 1, "still whole");
        helper.assertValueEqual(copy.getDamageValue(), 1, "one use per bite");
        helper.succeed();
    }

    /**
     * When a food copy made from a golden apple is eaten, the eater should get the apple's after-effects.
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
        helper.succeed();
    }

    /**
     * When an invention item has no description, it should be named "Blank invention" and carry nothing that acts.
     *
     * <p>Method under test: {@link InventionStacks#sync(ItemStack)}
     */
    static void blank(GameTestHelper helper) {
        // Arrange
        ItemStack blank = new ItemStack(ModInventing.INVENTION.get());

        // Act
        InventionStacks.sync(blank);

        // Assert
        helper.assertValueEqual(blank.getHoverName().getString(), "Blank invention", "name");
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
        Body body = made.body();
        Body rebalanced = new Body(
                body.format(),
                body.kind(),
                body.shape(),
                body.power(),
                body.steps(),
                Map.of(InventionNumber.DAMAGE.id(), 99.0, InventionNumber.ATTACK_SPEED.id(), 3.0),
                body.startDurability(),
                body.durability(),
                body.enchantments());

        // Act
        ItemStack copy = InventionStacks.copy(
                new Description(rebalanced, made.name(), made.inventorName(), made.inventorId(), made.pageId()));

        // Assert
        helper.assertValueEqual(attribute(copy, Attributes.ATTACK_DAMAGE, 1.0), 99.0, "recorded damage");
        helper.assertValueEqual(attribute(copy, Attributes.ATTACK_SPEED, 4.0), 3.0, "recorded attack speed");
        helper.succeed();
    }

    /**
     * When a copy's description names an item this game does not have, the copy should keep its name and its
     * description through a save and a load and carry nothing that acts.
     *
     * <p>Method under test: {@link InventionStacks#sync(ItemStack)}
     */
    static void unknownId(GameTestHelper helper) {
        // Arrange
        Description made = InventingTestSupport.describe(
                Kind.MELEE, Items.STICK, Items.NETHERITE_SWORD, Map.of(), SWORD_DURABILITY, "Moonhat");
        Body body = made.body();
        Body gone = new Body(
                body.format(),
                body.kind(),
                new Part(Identifier.parse("gone:thing"), Optional.empty()),
                body.power(),
                body.steps(),
                body.values(),
                body.startDurability(),
                body.durability(),
                body.enchantments());
        Description description =
                new Description(gone, made.name(), made.inventorName(), made.inventorId(), made.pageId());

        // Act
        ItemStack copy = InventionStacks.copy(description);
        RegistryOps<Tag> ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        Tag saved = ItemStack.CODEC.encodeStart(ops, copy).getOrThrow();
        ItemStack loaded = ItemStack.CODEC.parse(ops, saved).getOrThrow();

        // Assert
        helper.assertValueEqual(loaded.get(ModInventing.DESCRIPTION), description, "description kept whole");
        helper.assertValueEqual(loaded.getHoverName().getString(), "Moonhat", "name kept");
        helper.assertFalse(loaded.has(DataComponents.WEAPON), "no weapon data");
        helper.assertFalse(loaded.has(DataComponents.ATTRIBUTE_MODIFIERS)
                        && !loaded.get(DataComponents.ATTRIBUTE_MODIFIERS).modifiers().isEmpty(),
                "no attribute modifiers");
        helper.succeed();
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
     * When a copy that lost its tool data is in a player's hand, the item should put it back within a second.
     *
     * <p>Method under test: {@link InventionItem#inventoryTick}
     */
    static void inHand(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        ItemStack copy = InventingTestSupport.copy(Kind.TOOL, Items.STICK, Items.IRON_PICKAXE, Map.of(), 250);
        copy.remove(DataComponents.TOOL);
        GameTestSupport.hold(player, copy);

        // Act & Assert: a mock player is never ticked, so the item's tick is called by hand each game tick
        helper.succeedWhen(() -> {
            copy.getItem().inventoryTick(copy, helper.getLevel(), player, EquipmentSlot.MAINHAND);
            helper.assertTrue(copy.has(DataComponents.TOOL), "tool data back");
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
        helper.assertFalse(copy.isEnchantable(), "the enchanting table refuses it");
        helper.assertFalse(copy.supportsEnchantment(sharpness), "/enchant refuses it");
        helper.succeed();
    }
}
```

Check these names against the sources as you write the tests, and use what the sources say: `GameTestHelper.spawnWithNoFreeWill`, `HolderLookup.Provider.createSerializationContext`, `PotionContents.is(Holder<Potion>)`, `FoodData.setFoodLevel` / `getFoodLevel`, `GameTestHelper.succeedWhen`. `GameTestSupport.hold(player, stack)` already exists. `helper.assertTrue(after == copy, ...)` compares two `ItemStack` references on purpose (it asserts the very same stack comes back); if Error Prone's `ReferenceEquality` fires, suppress it on that method with the reason "asserts identity".

Add `InventingCopyGameTests.registerAll();` at the end of `SpellcraftGameTests`'s static block.

- [ ] **Step 2: Run them to see them fail**

Run: `./gradlew compileJava`
Expected: FAIL (compilation: `InventionStacks`, `PartReader`, `InventionItem`, `ModInventing.INVENTION` do not exist).

- [ ] **Step 3: Write `PartReader`**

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
    private static final double HAND_DAMAGE = 1.0;

    /** A bare hand's attack speed: what the attribute modifiers are added to. */
    private static final double HAND_SPEED = 4.0;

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

- [ ] **Step 4: Write `InventionStacks`**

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

    /** A bare hand's attack damage, which the damage modifier is added to. */
    private static final double HAND_DAMAGE = 1.0;

    /** A bare hand's attack speed, which the speed modifier is added to. */
    private static final double HAND_SPEED = 4.0;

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
        if (stack.has(DataComponents.MAX_DAMAGE)) {
            stack.set(DataComponents.DAMAGE, 0);
        }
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
                int hunger = (int) Math.clamp(Math.round(body.value(InventionNumber.HUNGER)), 0, MAX_HUNGER);
                wanted.set(
                        DataComponents.FOOD,
                        new FoodProperties(
                                hunger,
                                (float) body.value(InventionNumber.SATURATION),
                                own != null && own.canAlwaysEat()));
                wanted.set(
                        DataComponents.CONSUMABLE,
                        power.getOrDefault(DataComponents.CONSUMABLE, Consumables.DEFAULT_FOOD));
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
                                Item.BASE_ATTACK_DAMAGE_ID, damage - HAND_DAMAGE, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(
                        Attributes.ATTACK_SPEED,
                        new AttributeModifier(
                                Item.BASE_ATTACK_SPEED_ID, speed - HAND_SPEED, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .build();
    }

    /** Weapon data that takes 1 durability per hit and keeps the power part's shield-disabling time. */
    private static Weapon weapon(DataComponentMap power) {
        Weapon own = power.get(DataComponents.WEAPON);
        return new Weapon(1, own == null ? 0.0F : own.disableBlockingForSeconds());
    }

    /** The power part's tool data with every speed multiplied, taking 1 durability per block. */
    private static Tool faster(Tool own, float times) {
        List<Tool.Rule> rules = own.rules().stream()
                .map(rule -> new Tool.Rule(rule.blocks(), rule.speed().map(speed -> speed * times), rule.correctForDrops()))
                .toList();
        return new Tool(rules, own.defaultMiningSpeed() * times, 1, own.canDestroyBlocksInCreative());
    }
}
```

`describe` uses `TreeMap` so two descriptions of the same draft compare equal and encode in one order. `Math.clamp(long, int, int)` returns an `int`; if the build picks another overload, cast accordingly.

- [ ] **Step 5: Write `InventionItem` and register it**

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

- [ ] **Step 6: Run the new GameTests**

Run: `./gradlew spotlessApply build` then `./gradlew runGameTestServer "-PgameTests=spellcraft:inventing_*"`
Expected: `All 15 required tests passed :)`.

- [ ] **Step 7: Run the full GameTest suite twice**

Run: `./gradlew runGameTestServer` (twice)
Expected both times: `All M required tests passed :)`, M = Task 1's baseline + 15.

- [ ] **Step 8: Commit**

```bash
git add src/main/java/io/github/willrieske/spellcraft src/main/resources/assets/spellcraft/lang/en_us.json
```

```bash
git commit -m "feat(inventing): add the invention item and how a copy is built from its description" -m "GameTests: M required tests."
```

---

### Task 8: A copy changes nowhere but in use

**Files:**

- Create: `inventing/CopyGuards.java`, `gametest/InventingGuardGameTests.java`
- Modify: `gametest/SpellcraftGameTests.java` (register)

**Interfaces:**

- Consumes: `InventionStacks.isCopy`, `InventingTestSupport.copy`.
- Produces: `CopyGuards` (event handlers only).

The probe of 2026-11-23 proved these refusals on a bare test item (`inventing-probe.patch`, `InventingProbeGameTests`: `craftingGridRefuses`, `anvilRefuses`, `grindstoneRefuses`). This task carries those tests over to the real item, with vanilla's iron sword as the control that shows the anvil, grindstone and crafting grid doing each thing when nothing stops them. The crafting-grid refusal is already in place: Task 7 registered the item with `setNoCombineRepair()`.

- [ ] **Step 1: Write the failing GameTests**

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
     * the anvil should offer nothing; an iron sword gets all three.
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

- [ ] **Step 2: Run them to see two fail**

Run: `./gradlew spotlessApply build` then `./gradlew runGameTestServer "-PgameTests=spellcraft:inventing_guard_*"`
Expected: `inventing_guard_crafting_grid` passes; `inventing_guard_anvil` and `inventing_guard_grindstone` FAIL (the copy is repaired, renamed and stripped). `CopyGuards` must be referenced by the test's Javadoc only after it exists: comment those two `{@link}`s out for this run, or write the empty class first.

- [ ] **Step 3: Write `CopyGuards`**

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

- [ ] **Step 4: Run them to see them pass**

Run: `./gradlew spotlessApply build` then `./gradlew runGameTestServer "-PgameTests=spellcraft:inventing_guard_*"`
Expected: `All 3 required tests passed :)`.

- [ ] **Step 5: Run the full GameTest suite twice, then commit**

Run: `./gradlew runGameTestServer` (twice). Expected both times: Task 7's total + 3.

```bash
git add src/main/java/io/github/willrieske/spellcraft
```

```bash
git commit -m "feat(inventing): refuse a copy at the anvil and the grindstone" -m "GameTests: M required tests."
```

---

### Task 9: The block

**Files:**

- Create: `inventing/InventingTableBlock.java`, `gametest/InventingBlockGameTests.java`
- Create: `src/main/resources/assets/spellcraft/blockstates/inventing_table.json`, `assets/spellcraft/models/block/inventing_table.json`, `assets/spellcraft/items/inventing_table.json`
- Create: `src/main/resources/data/spellcraft/recipe/inventing_table.json`, `data/spellcraft/loot_table/blocks/inventing_table.json`, `data/minecraft/tags/block/mineable/axe.json`
- Modify: `inventing/ModInventing.java`, `Spellcraft.java` (creative tab), `gametest/SpellcraftGameTests.java`, `assets/spellcraft/lang/en_us.json`

**Interfaces:**

- Consumes: `ModInventing.ITEMS`.
- Produces: `ModInventing.BLOCKS` (`DeferredRegister.Blocks`), `ModInventing.INVENTING_TABLE` (`DeferredBlock<InventingTableBlock>`, id `spellcraft:inventing_table`), `ModInventing.INVENTING_TABLE_ITEM` (`DeferredItem<BlockItem>`). The block does not open anything yet; Task 10 adds that.

- [ ] **Step 1: Write the failing GameTests**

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
     * When a crafting table, an anvil and an enchanting table are in the crafting grid in any order, the grid should
     * offer one Inventing Table; without the anvil it should offer nothing.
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
        CraftingInput short1 = CraftingInput.of(
                2, 1, List.of(new ItemStack(Items.ENCHANTING_TABLE), new ItemStack(Items.CRAFTING_TABLE)));

        // Act
        Optional<ItemStack> made = helper.getLevel()
                .recipeAccess()
                .getRecipeFor(RecipeType.CRAFTING, full, helper.getLevel())
                .map(recipe -> recipe.value().assemble(full));
        boolean without = helper.getLevel()
                .recipeAccess()
                .getRecipeFor(RecipeType.CRAFTING, short1, helper.getLevel())
                .isPresent();

        // Assert
        helper.assertTrue(
                made.isPresent() && made.get().is(ModInventing.INVENTING_TABLE_ITEM.get()), "the grid offers a table");
        helper.assertValueEqual(made.orElseThrow().getCount(), 1, "one table");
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

`CraftingRecipe.assemble` takes the input alone or the input and a registry lookup, depending on the version: use what `build/mc-src/net/minecraft/world/item/crafting/Recipe.java` declares. Add `InventingBlockGameTests.registerAll();` at the end of `SpellcraftGameTests`'s static block.

- [ ] **Step 2: Run to see it fail**

Run: `./gradlew compileJava`
Expected: FAIL (`ModInventing.INVENTING_TABLE` does not exist).

- [ ] **Step 3: Write the block and register it**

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

and `BLOCKS.register(modEventBus);` as the first line of `register` (blocks before items). If `registerBlock`'s third parameter is a `BlockBehaviour.Properties` and not a supplier in `build/nf-src`, drop the `() ->`; `ModBlocks.java` shows the shape this mod already uses.

In `Spellcraft.addToCreativeTabs`, after the existing `if`:

```java
        if (CreativeModeTabs.FUNCTIONAL_BLOCKS.equals(event.getTabKey())) {
            event.accept(ModInventing.INVENTING_TABLE_ITEM);
        }
```

- [ ] **Step 4: Write the data and assets**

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

`data/spellcraft/loot_table/blocks/inventing_table.json`:

```json
{
  "type": "minecraft:block",
  "pools": [
    {
      "rolls": 1,
      "entries": [
        { "type": "minecraft:item", "name": "spellcraft:inventing_table" }
      ],
      "conditions": [
        { "condition": "minecraft:survives_explosion" }
      ]
    }
  ]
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

In `en_us.json` add `"block.spellcraft.inventing_table": "Inventing Table",`.

- [ ] **Step 5: Run the tests**

Run: `./gradlew spotlessApply build` then `./gradlew runGameTestServer "-PgameTests=spellcraft:inventing_block_*"`
Expected: `All 3 required tests passed :)`. The server log must show no "Couldn't parse" or "Unknown" line that names `inventing_table`.

- [ ] **Step 6: Run the full GameTest suite twice, then commit**

Run: `./gradlew runGameTestServer` (twice). Expected both times: Task 8's total + 3.

```bash
git add src/main/java/io/github/willrieske/spellcraft src/main/resources
```

```bash
git commit -m "feat(inventing): add the Inventing Table block, its recipe and its drop" -m "GameTests: M required tests."
```

---

### Task 10: The menu and its draft

**Files:**

- Create: `inventing/Inventors.java`, `inventing/Wallet.java`, `inventing/ShowOnlySlot.java`, `inventing/InventingMenu.java`
- Create: `gametest/InventingSlotGameTests.java`, `gametest/InventingMenuGameTests.java`, `gametest/InventingTakeGameTests.java`
- Modify: `inventing/ModInventing.java` (menu type), `inventing/InventingTableBlock.java` (opening), `gametest/InventingTestSupport.java`, `gametest/GameTestSupport.java` (`drainChat`), `gametest/SpellcraftGameTests.java`, `assets/spellcraft/lang/en_us.json`

**Interfaces:**

- Consumes: everything in `inventing.rules`; `Book`, `BookStore.Outcome`, `Books.of`; `InventionStacks.describe` / `copy` / `isCopy`; `PartReader`; `Part.of`; `ServerConfig.maxInventions()` / `maxInventionsPerPlayer()`.
- Produces:
  - `static boolean Inventors.isFree(ServerPlayer player)`.
  - `static boolean Wallet.covers(Inventory inventory, Item loose, Item block, long owed)`, `static void Wallet.pay(ServerPlayer player, Item loose, Item block, long owed)`.
  - `ShowOnlySlot(Container container, int index, int x, int y)`.
  - `ModInventing.MENUS`, `ModInventing.INVENTING_MENU` (`DeferredHolder<MenuType<?>, MenuType<InventingMenu>>`, id `spellcraft:inventing_table`).
  - `InventingMenu(int containerId, Inventory inventory)` (the client's), `InventingMenu(int containerId, Inventory inventory, ContainerLevelAccess access, Book book)` (the server's); `void setText(String name, String durability)`; `int data(int index)`; `boolean partsShown` (a public field the screen sets; always true on the server); constants `SHAPE_SLOT = 0`, `POWER_SLOT = 1`, `RESULT_SLOT = 2`, `DATA_EMERALDS = 0`, `DATA_NETHERITE = 1`, `DATA_CAN_PAY = 2` (bit 0 emeralds, bit 1 netherite), `DATA_FREE = 3`, `DATA_REASON = 4`, `DATA_REASON_ARGUMENT = 5`, `DATA_KIND = 6`, `DATA_START_DURABILITY = 7`, `DATA_DURABILITY = 8`, `DATA_TAKES = 9`, `DATA_NUMBERS = 10`, `PER_NUMBER = 4` (steps, value in thousandths, next price, at ceiling: `DATA_NUMBERS + number.ordinal() * PER_NUMBER + 0..3`), `DATA_COUNT = 34`; `InventingMenu.TITLE_KEY = "container.spellcraft.inventing_table"`, `InventingMenu.NOTICE_KEY = "message.spellcraft.inventing.notice"`.
  - `InventingTestSupport.Table` (record `(ServerPlayer player, InventingMenu menu, Book book)` with `void click(ButtonIds.Action action, int argument)`, `void type(String name, String durability)`, `void parts(ItemStack shape, ItemStack power)`, `Reason reason()`, `ItemStack preview()`, `int data(int index)`), `static Table InventingTestSupport.table(ServerPlayer player)`, `static Table InventingTestSupport.ready(ServerPlayer player, String name)`.
  - `static List<Component> GameTestSupport.drainChat(ServerPlayer player)`.

How the menu works (Inventing spec §2.4 to §2.7, §10.1). The server's menu holds the draft in plain fields. Vanilla calls `broadcastChanges()` on a player's open menu every server tick; the menu overrides it to work everything out again first (`recompute`): the reason, the costs, the preview in the result slot, and the 34 data values the screen reads. Clicks on the screen arrive as `clickMenuButton(player, id)`; the two typed fields arrive through `setText` (Task 11's packet). The result slot only shows. A click on it arrives as the button `INVENT` or `INVENT_SHIFT`, and `take` then checks everything again and does the four steps of §2.7 in order.

Two details worth knowing before reading the code:

- **The preview's page id.** The preview is built from a description, and a description has a page id. A fresh random id every tick would make the preview a different stack every tick, and vanilla would resend the slot 20 times a second. So the menu keeps one id for its next page and makes a new one only after a take.
- **A store's refusal sticks.** When the book cannot be saved, the reason line must say so, but the next tick's `recompute` knows nothing of it. So `take` remembers the store's reason together with the draft it was for, and `recompute` shows it until the draft changes.

- [ ] **Step 1: Write the test support**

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

- [ ] **Step 2: Write the failing slot GameTests**

`InventingSlotGameTests.java` carries the probe's slot tests over (`inventing-probe.patch`, from `// ---- §2.7: a slot that only shows` to the end of `InventingProbeGameTests`), with these changes and no others:

- the class is `InventingSlotGameTests`, with the class Javadoc "GameTests that a slot that only shows gives nothing to any kind of click. Inventing spec §2.7.";
- the probe's `ProbeMenu` (copy it from `InventingProbe` in the same patch) becomes a private static nested class `SlotMenu` of the test class, and its `new ShowOnlySlot(shown, 0)` becomes `new io.github.willrieske.spellcraft.inventing.ShowOnlySlot(shown, 0, 0, 0)` (imported), the real slot class;
- `copy()` returns `InventingTestSupport.copy(Kind.MELEE, Items.STICK, Items.NETHERITE_SWORD, Map.of(), 100)`, a real copy;
- the two tests are registered as `inventing_slot_show_only_gives_nothing` and `inventing_slot_plain_gives_to_every_click`, with the same `TICKS` and `PADDING`;
- each test and helper gets the When/should Javadoc and `Method under test:` line of the Global Constraints (`{@link ShowOnlySlot}` for both).

All twenty scenarios, the `Takers` enum, `gave`, `outside`, `countIn`, `dropped` and `players` stay as they are in the patch: they passed on 2026-11-23, and the control test is what proves each click reaches the vanilla branch it names.

Add to the same class one more test, on the real menu, registered as `inventing_slot_preview_gives_nothing`:

```java
    /**
     * When the real menu shows a preview, clicking the result slot in each of vanilla's ways should take nothing: the
     * preview stays, the book gains no page, and no invention is anywhere else, in survival and in creative.
     *
     * <p>Method under test: {@link InventingMenu#clicked}, through its result slot
     */
    static void previewGivesNothing(GameTestHelper helper) {
        for (ServerPlayer player : players(helper)) {
            for (Scenario scenario : scenarios()) {
                if (!InventionStacks.isCopy(scenario.shown())) {
                    continue;
                }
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

For this to compile, `Rig` holds an `AbstractContainerMenu` (not a `SlotMenu`), the scenarios click `RESULT` where the probe clicked `ProbeMenu.SHOWN`, and both menus put the slot under test where the scenarios expect it: give `SlotMenu` two plain filler slots first (two `new Slot(new SimpleContainer(2), i, 0, 0)`), so its slot under test is number 2 like the real menu's `RESULT_SLOT`, its inventory starts at 3, `private static final int RESULT = InventingMenu.RESULT_SLOT;` and `EMPTY_INVENTORY_SLOT = 3`. `SlotMenu.quickMoveStack` moves from `RESULT` into `RESULT + 1 .. slots.size()`. Where the probe's `gave` and `rig` read or fill `menu.shown`, read `rig.menu().getSlot(RESULT).getItem()` and fill the `SlotMenu`'s own container before wrapping it in a `Rig`.

- [ ] **Step 3: Write the failing menu GameTests**

`InventingMenuGameTests.java`. Every test below is `static void name(GameTestHelper helper)`, has the Javadoc shown, and is registered in `registerAll` as `SpellcraftGameTests.add(SHARED, "inventing_menu_<name in snake case>", InventingMenuGameTests::<name>);` except `limits`, which uses the environment `"config_mutation"`.

```java
package io.github.willrieske.spellcraft.gametest;

/** GameTests for the Inventing Table's menu: opening, the draft, the reasons and what the screen is told. */
public final class InventingMenuGameTests {
    private static final int SWORD_DURABILITY = 2031;

    private InventingMenuGameTests() {}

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
     * When the menu closes because the player died, both parts should drop at the player's feet.
     *
     * <p>Method under test: {@link InventingMenu#removed}
     */
    static void partsDropAfterDeath(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        MockPlayers.moveIntoTest(helper, player);
        InventingTestSupport.Table table = InventingTestSupport.ready(player, "Sunblade");
        player.setHealth(0.0F);

        // Act
        table.menu().removed(player);

        // Assert
        List<ItemStack> dropped = helper.getLevel()
                .getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(3.0))
                .stream()
                .map(ItemEntity::getItem)
                .toList();
        helper.assertTrue(dropped.stream().anyMatch(stack -> stack.is(Items.STICK)), "the sticks dropped");
        helper.assertTrue(dropped.stream().anyMatch(stack -> stack.is(Items.NETHERITE_SWORD)), "the sword dropped");
        helper.assertValueEqual(player.getInventory().countItem(Items.STICK), 0, "nothing went to the inventory");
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
     * When the kind changes, every number's steps should go back to 0; when a part changes, the steps should stay and
     * a durability that was never typed should follow the new part.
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

        // Act & Assert: a new kind resets them
        table.click(ButtonIds.Action.SET_KIND, Kind.TOOL.ordinal());
        helper.assertValueEqual(table.data(InventingMenu.DATA_KIND), Kind.TOOL.ordinal(), "the kind changed");
        helper.assertValueEqual(numberData(table, InventionNumber.DAMAGE, 0), 0, "steps reset");
        helper.assertTrue(table.reason() != Reason.NO_NAME, "the name stays");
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
        table.menu().clickMenuButton(player, 7 << 16);
        table.menu().clickMenuButton(player, -5);
        table.menu().broadcastChanges();

        // Assert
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
    static void gameTestServerBookIsInMemory(GameTestHelper helper) {
        helper.assertTrue(
                Books.of(helper.getLevel().getServer()).store() instanceof MemoryBookStore, "kept in memory");
        helper.succeed();
    }
}
```

`Inventory.countItem(Item)` is the vanilla count across the inventory; if 26.3 names it differently, use what `Inventory.java` has.

- [ ] **Step 4: Write the failing take GameTests**

`InventingTakeGameTests.java`, registered as `inventing_take_<name in snake case>` in `SHARED`:

```java
package io.github.willrieske.spellcraft.gametest;

/** GameTests for taking an invention: what is charged, where the copy goes, and what the book and players see. */
public final class InventingTakeGameTests {
    private InventingTakeGameTests() {}

    private static final int DAMAGE = InventionNumber.DAMAGE.ordinal();

    private static void give(ServerPlayer player, Item item, int count) {
        player.getInventory().add(new ItemStack(item, count));
    }

    private static int count(ServerPlayer player, Item item) {
        return player.getInventory().countItem(item);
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
        helper.assertValueEqual(table.menu().getSlot(InventingMenu.SHAPE_SLOT).getItem().getCount(), 1, "one stick used");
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

        // Act & Assert: shift
        InventingTestSupport.Table shifted = InventingTestSupport.ready(player, "One");
        shifted.click(ButtonIds.Action.INVENT_SHIFT, 0);
        helper.assertTrue(shifted.menu().getCarried().isEmpty(), "shift leaves the cursor empty");
        helper.assertValueEqual(count(player, invention), 1, "shift sends the copy to the inventory");

        // Act & Assert: a busy cursor
        InventingTestSupport.Table busy = InventingTestSupport.ready(player, "Two");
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
        boolean dropped = helper.getLevel()
                .getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(3.0))
                .stream()
                .anyMatch(entity -> entity.getItem().is(invention));
        helper.assertTrue(dropped, "with no room the copy drops at the player's feet");
        helper.assertValueEqual(full.book().covers().size(), 1, "and the page is still added");
        helper.succeed();
    }

    /**
     * When a creative player or an operator takes an invention that costs emeralds and netherite, nothing should be
     * charged and both parts should still be used.
     *
     * <p>Method under test: {@link Inventors#isFree}, through the menu
     */
    static void freeInventorsPayNothing(GameTestHelper helper) {
        // Arrange
        ServerPlayer creator = MockPlayers.inLevel(helper, GameType.CREATIVE);
        ServerPlayer operator = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        PlayerList players = helper.getLevel().getServer().getPlayerList();
        players.op(operator.nameAndId());
        try {
            for (ServerPlayer player : List.of(creator, operator)) {
                InventingTestSupport.Table table = InventingTestSupport.ready(player, "Free " + player.getUUID());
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
            }
        } finally {
            players.deop(operator.nameAndId());
        }
        helper.succeed();
    }

    /**
     * When a survival player with Strength of Infinity takes an invention, they should be charged like anyone else:
     * the table reads the real game mode, not "unlimited materials".
     *
     * <p>Method under test: {@link Inventors#isFree}, through the menu
     */
    static void infinityIsCharged(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        player.addEffect(InfinityGameTests.infinite());
        helper.assertTrue(player.hasInfiniteMaterials(), "premise: Infinity gives unlimited materials");
        InventingTestSupport.Table table = InventingTestSupport.ready(player, "Sunblade");
        give(player, Items.EMERALD, 3);
        table.click(ButtonIds.Action.STEP_UP, DAMAGE);
        helper.assertValueEqual(table.data(InventingMenu.DATA_FREE), 0, "not a free inventor");

        // Act
        table.click(ButtonIds.Action.INVENT, 0);

        // Assert
        helper.assertValueEqual(count(player, Items.EMERALD), 2, "one emerald taken");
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
     * show "could not be saved" until the draft changes.
     *
     * <p>Method under test: {@link InventingMenu#clickMenuButton}, the invent button
     */
    static void aFailedSaveChargesNothing(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        player.getInventory().clearContent();
        InventingMenu menu = new InventingMenu(
                1, player.getInventory(), ContainerLevelAccess.NULL, new Book(new FailingStore()));
        InventingTestSupport.Table table = new InventingTestSupport.Table(player, menu, new Book(new FailingStore()));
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
        table.type("Sunblade II", "");
        helper.assertValueEqual(table.reason(), Reason.NONE, "a changed draft may be tried again");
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
        String name = "Notice " + inventor.getUUID();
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
        String name = "Again " + player.getUUID();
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
}
```

`InfinityGameTests.infinite()` is the effect instance the Infinity tests already use; if it is private, make it package-private.

Add `InventingSlotGameTests.registerAll();`, `InventingMenuGameTests.registerAll();` and `InventingTakeGameTests.registerAll();` at the end of `SpellcraftGameTests`'s static block.

- [ ] **Step 5: Run to see it fail**

Run: `./gradlew compileJava`
Expected: FAIL (compilation: `InventingMenu`, `ShowOnlySlot`, `Inventors`, `Book.store()` do not exist).

- [ ] **Step 6: Write `Inventors`, `Wallet`, `ShowOnlySlot`**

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

`Wallet.java`:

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
     * (dropped at the player's feet when they do not fit). Does nothing when the player cannot pay.
     */
    public static void pay(ServerPlayer player, Item loose, Item block, long owed) {
        Inventory inventory = player.getInventory();
        Optional<Payment.Take> plan = Payment.plan(owed, count(inventory, loose), count(inventory, block));
        if (plan.isEmpty()) {
            return;
        }
        remove(inventory, loose, plan.get().loose());
        remove(inventory, block, plan.get().blocks());
        long change = plan.get().change();
        while (change > 0) {
            int given = (int) Math.min(change, loose.getDefaultMaxStackSize());
            inventory.placeItemBackInInventory(new ItemStack(loose, given));
            change -= given;
        }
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

- [ ] **Step 7: Write `InventingMenu`**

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
    private long owedEmeralds;
    private long owedNetherite;
    private @Nullable Reason storeReason;
    private @Nullable Object storeReasonDraft;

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
        if (player instanceof ServerPlayer inventor && book != null) {
            recompute(inventor, book);
        }
        super.broadcastChanges();
    }

    private int steps(InventionNumber number) {
        return steps.getOrDefault(number, 0);
    }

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

    /** Works out the reason, the costs, the preview and every data value from the draft. Inventing spec §2.6. */
    private void recompute(ServerPlayer inventor, Book book) {
        ItemStack shape = parts.getItem(SHAPE_SLOT);
        ItemStack power = parts.getItem(POWER_SLOT);
        boolean free = Inventors.isFree(inventor);
        int startDurability = power.isEmpty() ? PartReader.DEFAULT_DURABILITY : PartReader.startDurability(power);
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
        owedEmeralds = free ? 0 : emeralds;
        owedNetherite = free ? 0 : netherite;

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
        Optional<Description> own = drafted.flatMap(draft -> ownPage(book, inventor, clean, draft));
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
                        book.covers(),
                        clean,
                        inventor.getUUID(),
                        ServerConfig.maxInventions(),
                        ServerConfig.maxInventionsPerPlayer(),
                        free),
                canEmeralds && canNetherite));
        if (storeReason != null && !draftKey().equals(storeReasonDraft)) {
            storeReason = null;
            storeReasonDraft = null;
        }
        if (reason.ok() && storeReason != null) {
            reason = storeReason;
        }

        // The copy is built from the page when there is one, so every copy of one invention is the same.
        result.setItem(
                0,
                reason.ok() ? InventionStacks.copy(own.or(() -> drafted).orElseThrow()) : ItemStack.EMPTY);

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
    }

    /** A price or a value as a data value: the largest one when it does not fit. */
    private static int clamp(long value) {
        return (int) Math.min(value, Integer.MAX_VALUE);
    }

    /**
     * The page the player is making again, if the typed name is the name of a page they invented and the draft is
     * that same invention.
     */
    private static Optional<Description> ownPage(Book book, ServerPlayer inventor, String name, Description draft) {
        return book.byName(name)
                .filter(page -> page.cover().inventorId().equals(inventor.getUUID()))
                .flatMap(book::description)
                .filter(page -> page.body().sameInvention(draft.body()));
    }

    /** A click on one of the screen's buttons. An id that decodes to nothing, or to something the draft does not allow, is ignored. */
    @Override
    public boolean clickMenuButton(Player clicker, int id) {
        if (!(clicker instanceof ServerPlayer inventor) || book == null) {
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
            case STEP_DOWN -> number(argument).ifPresent(number -> steps.put(number, Math.max(0, steps(number) - 1)));
            case INVENT -> take(inventor, book, false);
            case INVENT_SHIFT -> take(inventor, book, true);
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

    /** Takes the invention: every check again, then the four steps of Inventing spec §2.7, in order. */
    private void take(ServerPlayer inventor, Book book, boolean shift) {
        recompute(inventor, book);
        Reason reason = Reason.byIndex(data.get(DATA_REASON)).orElse(Reason.NO_SHAPE);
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
        // 2. The payment and the parts.
        Wallet.pay(inventor, Items.EMERALD, Items.EMERALD_BLOCK, owedEmeralds);
        Wallet.pay(inventor, Items.NETHERITE_INGOT, Items.NETHERITE_BLOCK, owedNetherite);
        parts.removeItem(SHAPE_SLOT, 1);
        parts.removeItem(POWER_SLOT, 1);
        // 3. The copy.
        ItemStack copy = InventionStacks.copy(described);
        if (!shift && getCarried().isEmpty()) {
            setCarried(copy);
        } else {
            inventor.getInventory().placeItemBackInInventory(copy);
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

    /** The reason line for a store's refusal. */
    private static Reason reasonOf(BookStore.Outcome outcome) {
        return switch (outcome) {
            case NAME_TAKEN -> Reason.NAME_TAKEN;
            case BOOK_FULL -> Reason.BOOK_FULL;
            case PLAYER_FULL -> Reason.PLAYER_FULL;
            case NOT_READ -> Reason.NOT_READ;
            case NEWER_BOOK -> Reason.NEWER_BOOK;
            case NOT_SAVED, DONE -> Reason.NOT_SAVED;
        };
    }

    /** Shift-click: a part goes back to the inventory, an inventory item goes to a part slot. The result never moves. */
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

    /** Gives both parts back, or drops them after a log-out or a death. The preview is nobody's and goes with the menu. */
    @Override
    public void removed(Player player) {
        super.removed(player);
        if (player instanceof ServerPlayer) {
            clearContainer(player, parts);
        }
    }
}
```

Things to check as you write it:

- `inventor.getGameProfile().name()` (a record accessor in 26.3; older code has `getName()`), `inventor.level().getServer()`, `Item.getDefaultMaxStackSize()`.
- The Javadoc lines above that pass 120 columns must be wrapped.
- `recompute` runs once a tick for each open screen and reads the book each time. `FileBookStore.read` then costs two file-attribute reads a tick, which is what makes "a name another player just took shows at once" true across two games on one folder.
- `draftKey()` holds a `Map.copyOf(steps)`; `Part.of` on an empty stack is the part of air, which is fine for a comparison.

Add to `Book.java` (Task 6's class) the accessor the test uses:

```java
    /** The store beneath this book. */
    public BookStore store() {
        return store;
    }
```

- [ ] **Step 8: Register the menu type and open it from the block**

In `ModInventing.java`:

```java
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, Spellcraft.MODID);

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

`getMenuProvider` is only reached on the server (`useWithoutItem` guards it, and the GameTest calls it on a server level), where `level.getServer()` is never null; if the compiler's nullness check objects, wrap it in `Objects.requireNonNull`.

In `en_us.json` add the title, the notice and one line per `Reason` (the keys are `Reason.key()`):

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
  "message.spellcraft.inventing.not_read": "The book of inventions is busy. Try again.",
  "message.spellcraft.inventing.newer_book": "The book of inventions was made by a newer Spellcraft.",
```

- [ ] **Step 9: Run the new GameTests**

Run: `./gradlew spotlessApply build` then `./gradlew runGameTestServer "-PgameTests=spellcraft:inventing_*"`
Expected: every `inventing_` test passes (the 21 of Tasks 7 to 9, plus 3 slot, 10 menu and 9 take tests: 43).

If `inventing_take_free_inventors_pay_nothing` fails for the operator only, read how `ServerPlayer.permissions()` is worked out in the sources before changing anything: the test's `op()` call may need the permission level the server's settings give operators.

- [ ] **Step 10: Run the full GameTest suite twice, then commit**

Run: `./gradlew runGameTestServer` (twice). Expected both times: Task 9's total + 22.

```bash
git add src/main/java/io/github/willrieske/spellcraft src/main/resources/assets/spellcraft/lang/en_us.json
```

```bash
git commit -m "feat(inventing): add the Inventing Table's menu, its draft and taking an invention" -m "GameTests: M required tests."
```

---

### Task 11: The packet

**Files:**

- Create: `inventing/InventingText.java`, `inventing/InventingNetwork.java`, `gametest/InventingPacketGameTests.java`
- Modify: `evoking/EvokingNetwork.java`, `evoking/EvokingRequest.java` (Javadoc only), `CLAUDE.md`, `gametest/SpellcraftGameTests.java`

**Interfaces:**

- Consumes: `InventingMenu.setText`, `InventingMenu.stillValid`, `NameRule.MAX_LENGTH`, `DurabilityRule.MAX_TEXT`.
- Produces: `record InventingText(String name, String durability) implements CustomPacketPayload` with `InventingText.TYPE` and `InventingText.STREAM_CODEC` (`StreamCodec<ByteBuf, InventingText>`); `static void InventingNetwork.apply(ServerPlayer player, InventingText text)`.

- [ ] **Step 1: Write the failing GameTests**

`InventingPacketGameTests.java`, registered in `SHARED` as `inventing_packet_sets_the_fields`, `inventing_packet_ignored_without_the_menu` and `inventing_packet_refuses_long_text`:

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

        // Act
        InventingNetwork.apply(player, new InventingText("Sunblade", "oo"));
        table.menu().broadcastChanges();

        // Assert
        helper.assertValueEqual(table.data(InventingMenu.DATA_DURABILITY), Prices.UNLIMITED, "the durability");
        helper.assertValueEqual(table.reason(), Reason.CANNOT_PAY, "the name passed and only the price is missing");
        player.containerMenu = player.inventoryMenu;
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

Add `InventingPacketGameTests.registerAll();` (three `add` lines) at the end of `SpellcraftGameTests`'s static block.

- [ ] **Step 2: Run to see it fail**

Run: `./gradlew compileJava`
Expected: FAIL (`InventingText`, `InventingNetwork` do not exist).

- [ ] **Step 3: Write the packet and its registration**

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

    /** Hands the typed fields to the sender's open Inventing Table menu; without one that is still valid, does nothing. */
    public static void apply(ServerPlayer player, InventingText text) {
        if (player.containerMenu instanceof InventingMenu menu && menu.stillValid(player)) {
            menu.setText(text.name(), text.durability());
        }
    }
}
```

- [ ] **Step 4: Stop calling Evoking's packet the only one**

- `EvokingNetwork.java:14` and `EvokingRequest.java:14`: each Javadoc calls its packet the mod's one packet. Reword each to "Evoking's one packet" (keep the rest of the sentence).
- `CLAUDE.md`, the rule **Server owns state; the client renders it.**: replace "The one custom packet is Evoking's client→server `EvokingRequest` (…), which the server validates in full; nothing is sent clientbound. Add no other packets without a spec that says why vanilla's sync cannot carry the state." with:

  > The two custom packets are both client→server and the server validates each in full: Evoking's `EvokingRequest` ("this key was pressed"; two request kinds: cast, team move) and the Inventing Table's `InventingText` (the two typed fields of the open screen). Nothing is sent clientbound. Add no other packets without a spec that says why vanilla's sync cannot carry the state.

- `CLAUDE.md`, Reference docs, the Networking line: "one client-to-server packet only (Evoking's `EvokingRequest`)" becomes "two client-to-server packets only (`EvokingRequest`, `InventingText`)".

- [ ] **Step 5: Run the tests, the full suite twice, and commit**

Run: `./gradlew spotlessApply build`, then `./gradlew runGameTestServer "-PgameTests=spellcraft:inventing_packet_*"` (expected: `All 3 required tests passed :)`), then `./gradlew runGameTestServer` twice (expected: Task 10's total + 3).

```bash
git add src/main/java/io/github/willrieske/spellcraft CLAUDE.md
```

```bash
git commit -m "feat(inventing): add the packet for the name and durability fields" -m "GameTests: M required tests."
```

---

### Task 12: The owner and the remove command

**Files:**

- Create: `inventing/Owners.java`, `inventing/InventionsCommand.java`, `gametest/InventingCommandGameTests.java`
- Modify: `gametest/SpellcraftGameTests.java`, `assets/spellcraft/lang/en_us.json`

**Interfaces:**

- Consumes: `Book.byName`, `Book.remove`, `Book.covers`, `Books.of`, `Reason.key()`.
- Produces: `static boolean Owners.isOwner(CommandSourceStack source)`; `static int InventionsCommand.remove(CommandSourceStack source, Book book, String name)` (1 when a page was removed, else 0); the command `/inventions remove <name> confirm`.

Only the first two owners of Inventing spec §8.6 are built here: the console and the host player. The test looks at where a command came from (`CommandSourceStack.source`), never at who it runs as, so `/execute as <host> run …` from an operator stays the operator's.

- [ ] **Step 1: Write the failing GameTests**

`InventingCommandGameTests.java`, registered in `SHARED` as `inventing_command_console_removes`, `inventing_command_player_refused`, `inventing_command_function_refused`, `inventing_command_unknown_name` and `inventing_command_is_registered`:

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
     * When the console types the command with a quoted name, the server's own book should lose that page.
     *
     * <p>Method under test: the registered command {@code /inventions remove <name> confirm}
     */
    static void isRegistered(GameTestHelper helper) throws CommandSyntaxException {
        // Arrange: the server's own book, so the name is one no other test uses
        MinecraftServer server = helper.getLevel().getServer();
        Book book = Books.of(server);
        String name = "Typed " + UUID.randomUUID();
        book.add(
                InventingTestSupport.describe(Kind.MELEE, Items.STICK, Items.NETHERITE_SWORD, Map.of(), 100, name),
                2000,
                2000,
                true);

        // Act
        int result = server.getCommands()
                .getDispatcher()
                .execute("inventions remove \"" + name + "\" confirm", server.createCommandSourceStack());

        // Assert
        helper.assertValueEqual(result, 1, "the command ran");
        helper.assertTrue(book.byName(name).isEmpty(), "the page is gone from the server's book");
        helper.succeed();
    }
}
```

`SpellcraftGameTests.add` takes a body that throws nothing; if `isRegistered`'s `throws` does not fit, catch `CommandSyntaxException` in the test and `helper.fail` with its message.

- [ ] **Step 2: Run to see it fail**

Run: `./gradlew compileJava`
Expected: FAIL (`Owners`, `InventionsCommand` do not exist).

- [ ] **Step 3: Write `Owners` and `InventionsCommand`**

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

    /** Whether a command source is the owner. */
    public static boolean isOwner(CommandSourceStack source) {
        MinecraftServer server = source.getServer();
        // The console's origin is the server itself; a datapack function's is too, with its output suppressed.
        if (source.source.equals(server)) {
            return !source.isSilent();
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

`CommandSourceStack.source` is a public final field in 26.3 and `ServerPlayer.commandSource()` returns the object the player's own command sources carry (`ServerPlayer.java:1906`). Neither class overrides `equals`, so `equals` here is identity, which is what is wanted; it is written as `equals` because Error Prone's `ReferenceEquality` fails the build on `==`.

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
            Reason reason = outcome == BookStore.Outcome.NEWER_BOOK
                    ? Reason.NEWER_BOOK
                    : outcome == BookStore.Outcome.NOT_READ ? Reason.NOT_READ : Reason.NOT_SAVED;
            source.sendFailure(Component.translatable(reason.key()));
            return 0;
        }
        String removed = page.get().cover().name();
        source.sendSuccess(() -> Component.translatable(REMOVED_KEY, removed), true);
        return 1;
    }
}
```

In `en_us.json` add:

```json
  "commands.spellcraft.inventions.not_owner": "Only the owner of this server can remove inventions.",
  "commands.spellcraft.inventions.unknown": "There is no invention named %s.",
  "commands.spellcraft.inventions.removed": "Removed the invention %s from the book.",
```

- [ ] **Step 4: Run the tests, the full suite twice, and commit**

Run: `./gradlew spotlessApply build`, then `./gradlew runGameTestServer "-PgameTests=spellcraft:inventing_command_*"` (expected: `All 5 required tests passed :)`), then `./gradlew runGameTestServer` twice (expected: Task 11's total + 5).

```bash
git add src/main/java/io/github/willrieske/spellcraft src/main/resources/assets/spellcraft/lang/en_us.json
```

```bash
git commit -m "feat(inventing): add /inventions remove for the console and the host" -m "GameTests: M required tests."
```

---

### Task 13: The screen and the look

**Files:**

- Create: `client/inventing/InventingScreen.java`, `client/inventing/InventionItemModel.java`, `client/inventing/InventingClient.java`
- Create: `src/main/resources/assets/spellcraft/items/invention.json`
- Modify: `assets/spellcraft/lang/en_us.json`, `src/test/java/io/github/willrieske/spellcraft/SpellAssetsTest.java`

**Interfaces:**

- Consumes: `InventingMenu` (its `data(int)`, its `DATA_*` and position constants, `partsShown`, `RESULT_SLOT`), `ButtonIds`, `Kind`, `InventionNumber`, `Reason`, `InventingText`, `NameRule.MAX_LENGTH`, `DurabilityRule.MAX_TEXT`, `Description.read()`, `ModInventing.DESCRIPTION`, `ModInventing.INVENTING_MENU`.
- Produces: nothing other tasks use.

Nothing here can be checked by a test that runs: `runData` loads these classes and constructs none of them (CLAUDE.md). The screen decides nothing; it draws what the menu's data says and sends clicks and the two typed fields. Read `AnvilScreen.java` (a container screen with a text field) and `BundleItemModel` or whichever class `ItemModels.java` registers for the bundle's selected item (an item model that adds another stack's layers) in `build/mc-src` before writing these two classes, and follow their signatures where this plan's differ.

- [ ] **Step 1: Write the lang-key test (RED)**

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
        Pattern key = Pattern.compile("\"((?:message|container|tooltip|commands|gui|block|item)\\.spellcraft\\.[a-z_.]+)\"");
        Set<String> keys = new TreeSet<>();
        for (Path folder : List.of(sources.resolve("inventing"), sources.resolve("client/inventing"))) {
            try (Stream<Path> files = Files.walk(folder)) {
                for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                    Matcher matcher = key.matcher(Files.readString(file));
                    while (matcher.find()) {
                        keys.add(matcher.group(1));
                    }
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

        // Act & Assert
        assertThat(keys).isNotEmpty();
        for (String name : keys) {
            if (!name.endsWith(".")) {
                assertThat(lang).as("lang key " + name).contains("\"" + name + "\"");
            }
        }
    }
```

(A literal that ends in a dot is a prefix the code adds an id to; the loops above name what it builds.)

Run: `./gradlew test --tests "*SpellAssetsTest"`
Expected: FAIL on the first `gui.spellcraft.inventing.` key, which the lang file does not have yet.

- [ ] **Step 2: Add the screen's lang lines**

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
  "gui.spellcraft.inventing.emeralds": "Emeralds: %s",
  "gui.spellcraft.inventing.netherite": "Netherite: %s",
  "gui.spellcraft.inventing.free": "Free",
  "gui.spellcraft.inventing.next": "next: %s",
  "gui.spellcraft.inventing.max": "max",
```

The ids after `kind.` and `number.` must equal `Kind.id()` and `InventionNumber.id()` as Task 1 wrote them; if a number's id differs from the line above (for example `attackSpeed`), the lang line follows the code.

- [ ] **Step 3: Write `InventingScreen`**

The panel is 176 wide and 222 high and is drawn with plain fills: no new texture. Positions are relative to the panel's top left corner.

| What | Where |
|---|---|
| Cost: emeralds line, netherite line (or "Free") | x 8, y 6 and y 16 |
| Name field | x 80, y 6, 88 wide, 12 high |
| Tab buttons Parts, Numbers, Settings | y 30, 14 high, 52 wide, at x 8, 62, 116 |
| Parts tab: kind buttons Melee, Tool, Food | y 50, 14 high, 52 wide, at x 8, 62, 116 |
| Parts tab: "Shape" and "Power" labels; the two slots | labels at y 68 above each slot; slots at `InventingMenu.SHAPE_X` / `POWER_X`, `PARTS_Y` |
| Numbers tab: one row per number of the kind | rows at y 52 and y 72: name and value at x 8, `<` at x 104, `>` at x 120 (each 14 by 14), next price at x 138 |
| Settings tab: durability label and field | label at x 8, y 52; field at x 8, y 64, 80 wide, 12 high |
| Reason line (wrapped to 138 wide, two lines) | x 8, y 104 |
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
    private EditBox name;
    private EditBox durability;
    private final List<Button> kindButtons = new ArrayList<>();
    private final List<Button> downButtons = new ArrayList<>();
    private final List<Button> upButtons = new ArrayList<>();

    public InventingScreen(InventingMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = WIDTH;
        imageHeight = HEIGHT;
        inventoryLabelY = InventingMenu.INVENTORY_Y - 11;
    }

    @Override
    protected void init() {
        super.init();
        kindButtons.clear();
        downButtons.clear();
        upButtons.clear();
        String[] tabs = {"parts", "numbers", "settings"};
        for (int index = 0; index < tabs.length; index++) {
            int chosen = index;
            addRenderableWidget(Button.builder(
                            Component.translatable("gui.spellcraft.inventing.tab." + tabs[index]),
                            button -> showTab(chosen))
                    .bounds(leftPos + COLUMNS[index], topPos + 30, BUTTON_WIDTH, BUTTON_HEIGHT)
                    .build());
        }
        int column = 0;
        for (Kind kind : Kind.values()) {
            if (!kind.available()) {
                continue;
            }
            kindButtons.add(addRenderableWidget(Button.builder(
                            Component.translatable("gui.spellcraft.inventing.kind." + kind.id()),
                            button -> click(ButtonIds.Action.SET_KIND, kind.ordinal()))
                    .bounds(leftPos + COLUMNS[column++], topPos + 50, BUTTON_WIDTH, BUTTON_HEIGHT)
                    .build()));
        }
        for (int row = 0; row < ROWS.length; row++) {
            int which = row;
            downButtons.add(addRenderableWidget(Button.builder(
                            Component.literal("<"), button -> step(ButtonIds.Action.STEP_DOWN, which))
                    .bounds(leftPos + 104, topPos + ROWS[row] - 3, BUTTON_HEIGHT, BUTTON_HEIGHT)
                    .build()));
            upButtons.add(addRenderableWidget(Button.builder(
                            Component.literal(">"), button -> step(ButtonIds.Action.STEP_UP, which))
                    .bounds(leftPos + 120, topPos + ROWS[row] - 3, BUTTON_HEIGHT, BUTTON_HEIGHT)
                    .build()));
        }
        name = new EditBox(
                font, leftPos + 80, topPos + 6, 88, 12, Component.translatable("gui.spellcraft.inventing.name"));
        name.setMaxLength(NameRule.MAX_LENGTH);
        name.setResponder(text -> sendText());
        addRenderableWidget(name);
        durability = new EditBox(
                font, leftPos + 8, topPos + 64, 80, 12, Component.translatable("gui.spellcraft.inventing.durability"));
        durability.setMaxLength(DurabilityRule.MAX_TEXT);
        durability.setResponder(text -> sendText());
        addRenderableWidget(durability);
        seenTakes = menu.data(InventingMenu.DATA_TAKES);
        showTab(tab);
    }

    /** Shows one tab's widgets and hides the others'. */
    private void showTab(int chosen) {
        tab = chosen;
        menu.partsShown = tab == TAB_PARTS;
        kindButtons.forEach(button -> button.visible = tab == TAB_PARTS);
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
        ClientPacketDistributor.sendToServer(new InventingText(name.getValue(), durability.getValue()));
    }

    /** Empties the name field when the server says an invention was taken. */
    @Override
    protected void containerTick() {
        super.containerTick();
        int takes = menu.data(InventingMenu.DATA_TAKES);
        if (takes != seenTakes) {
            seenTakes = takes;
            name.setValue("");
        }
    }

    /** A click on the result slot asks the server to invent; the slot itself gives nothing. */
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (hoveredSlot != null && hoveredSlot.index == InventingMenu.RESULT_SLOT && event.button() == 0) {
            click(event.hasShiftDown() ? ButtonIds.Action.INVENT_SHIFT : ButtonIds.Action.INVENT, 0);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    /** Keeps the inventory key from closing the screen while a field is being typed in, as the anvil's screen does. */
    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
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
    protected void extractBackground(GuiGraphicsExtractor graphics, float partialTick, int mouseX, int mouseY) {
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
                String value = String.format(Locale.ROOT, "%.2f", numberData(number, 1) / 1000.0);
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
                graphics.text(font, next, 138, ROWS[row], TEXT, false);
            }
        } else {
            graphics.text(font, Component.translatable("gui.spellcraft.inventing.durability"), 8, 52, TEXT, false);
        }
        Reason reason = Reason.byIndex(menu.data(InventingMenu.DATA_REASON)).orElse(Reason.NONE);
        if (reason != Reason.NONE) {
            graphics.textWithWordWrap(
                    font,
                    Component.translatable(reason.key(), menu.data(InventingMenu.DATA_REASON_ARGUMENT)),
                    8,
                    104,
                    REASON_WIDTH,
                    reason.ok() ? TEXT : CANNOT,
                    false);
        }
    }
}
```

`extractLabels` draws relative to the panel (vanilla translates to `leftPos`, `topPos` before calling it; confirm in `AbstractContainerScreen`), while `extractBackground` draws in screen coordinates. The base class draws the title at `titleLabelX`, `titleLabelY`; this screen overrides `extractLabels` without calling super, so no title is drawn, which leaves the top row to the cost and the name. Tooltips on hovered slots come from the base class's own extract method; if vanilla's container screens call a tooltip method from an override (as `AnvilScreen` does in its render-state method), do the same.

- [ ] **Step 4: Write `InventionItemModel`, `InventingClient` and the item definition**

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

- [ ] **Step 5: Run every automated check there is for client code**

Run: `./gradlew spotlessApply build` (the lang-key test passes; ArchUnit rule 1 passes with the three classes under `client`), then `./gradlew runData`.
Expected: both BUILD SUCCESSFUL, and the `runData` log has no error that names `invention`, `inventing_table` or `InventingClient`. This proves the classes load and the item definition parses. It does not prove the screen or the look: say so in the commit body.

- [ ] **Step 6: Commit**

```bash
git add src/main/java/io/github/willrieske/spellcraft/client/inventing src/main/resources/assets/spellcraft src/test/java/io/github/willrieske/spellcraft/SpellAssetsTest.java
```

```bash
git commit -m "feat(inventing): add the Inventing Table's screen and the invention's look" -m "Loaded by runData only; the screen and the look are unverified until the playtest."
```

---

### Task 14: Docs, mutation testing and the last checks

**Files:**

- Modify: `README.md`, `docs/api-notes.md`, `docs/playtest-checklist.md`, `docs/mutation-testing.md`, `src/main/templates/META-INF/neoforge.mods.toml`, `docs/superpowers/specs/inventing-table-kids-guide.md`, this plan (Status)

- [ ] **Step 1: README**

Add a section "The Inventing Table" after the last spell's section, in the README's own voice:

```markdown
## The Inventing Table

Craft one from a crafting table, an anvil and an enchanting table (no shape). Right-click it to invent an item of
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

- [ ] **Step 2: API notes**

Add `## 28. Inventing Table (2026-12-14)` to `docs/api-notes.md`, in the file's own format, with every 26.3 fact this plan's code turned out to depend on, each with the `file:line` you read it at. At least:

- the GUI names (`GuiGraphicsExtractor`, `extractBackground`, `extractLabels`, `MouseButtonEvent`, `KeyEvent`) and how `AnvilScreen` handles its text field's keys;
- `Slot.safeClone` and why a show-only slot needs all three overrides (`AbstractContainerMenu.java:511`, `Slot.java:156`), with the probe's result;
- `ServerPlayer.tick` calls `containerMenu.broadcastChanges()` every tick, and menu data values are sent as whole ints by NeoForge (`AdvancedContainerSetDataPayload`);
- a data component's codec must accept unknown ids or vanilla drops the component on load (`DataComponentPatch.java:22`);
- `Consumable.onConsume` shrinks the stack, and how `InventionItem.finishUsingItem` avoids it;
- `setNoCombineRepair`, `AnvilUpdateEvent` and `GrindstoneEvent.OnPlaceItem`, and what each one alone leaves open;
- the console's `CommandSourceStack.source` is the server; a function's is too, silent; `ServerPlayer.commandSource()`;
- `RegisterItemModelsEvent`, `ItemModel.update`, `appendItemLayers` and `appendModelIdentityElement`;
- anything where the sources disagreed with this plan's snippets, and what you used instead;
- the GameTest total after this plan.

- [ ] **Step 3: Playtest checklist**

Add a section "Inventing Table (part 1)" to `docs/playtest-checklist.md`, in the file's checkbox format:

```markdown
## Inventing Table (part 1)

Step 1a: the table, melee, tool and food.

- [ ] The table looks like a table (smithing-table sides, crafting-table top), is in the Functional Blocks creative
      tab, crafts from a crafting table + an anvil + an enchanting table in any arrangement, breaks fastest with an
      axe and drops itself.
- [ ] Right-clicking it opens the screen. At GUI scales 1 to 4 and in a small window, all three tabs (Parts, Numbers,
      Settings) fit and read; the two part slots show only on Parts; the name field and the cost do not overlap.
- [ ] Typing in the name or durability field does not close the screen on `E`; Esc closes it and both parts come back.
- [ ] The cost shows emeralds and netherite, turns red when you cannot pay, and reads "Free" in creative and for an
      operator.
- [ ] The reason line reads well for each reason and wraps without covering the result slot.
- [ ] `<` and `>` change a number and its next price at once; `>` stops at "max".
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
- [ ] After a crash or a restored backup that loses a copy, setting the same draft under the same name reads "You
      invented this. Taking it makes another copy." and works.
```

- [ ] **Step 4: Mutation testing**

Run: `./gradlew pitest` (in the background, with a timeout of 20 minutes).
Expected: a report that lists `io.github.willrieske.spellcraft.inventing.rules`. Add its row to `docs/mutation-testing.md` in the file's format (date, package, mutants, killed, score), and for every surviving mutant either add the unit test that kills it (TDD: watch it fail against the mutant's behavior first) or write one line in the doc saying why it is equivalent. Re-run `./gradlew pitest` if tests were added and record the final numbers.

- [ ] **Step 5: Mod description and kids' guide**

- `src/main/templates/META-INF/neoforge.mods.toml`: add one sentence to the `description` in its existing voice: "An Inventing Table lets players invent their own melee weapons, tools and foods from two parts."
- `docs/superpowers/specs/inventing-table-kids-guide.md`: its "not in the game yet" line stays (part 1 is not all playable), but add after it one line: "The table, and melee, tool and food inventions, are in the game now."

- [ ] **Step 6: The last full run**

Run, in this order, each to completion:

1. `./gradlew spotlessApply build` — BUILD SUCCESSFUL.
2. `./gradlew runGameTestServer` twice — `All M required tests passed :)` both times, M = Task 1's baseline + 51 (15 copy, 3 guard, 3 block, 3 slot, 10 menu, 9 take, 3 packet, 5 command). If your count of registered tests differs, the count in `git diff main --stat` of `add(` lines is the truth; say which in the commit body.
3. `./gradlew runData` — BUILD SUCCESSFUL.
4. `powershell -ExecutionPolicy Bypass -File scripts\Deploy-TestEnv.ps1 -CheckOnly` — report its status line in the commit body; do not launch the client.

- [ ] **Step 7: Mark the plan and commit**

Set this plan's `**Status:**` line to `implemented; playtest pending`, then:

```bash
git add README.md docs src/main/templates/META-INF/neoforge.mods.toml src/test
```

```bash
git commit -m "docs(inventing): document step 1a of the Inventing Table" -m "GameTests: M required tests. Screen and look unverified until the playtest."
```

---

## Self-review notes

- **Spec coverage.** §2.1 Task 9; §2.2 Tasks 9, 10; §2.3 Task 13; §2.4–§2.7 Task 10; §3 Tasks 1, 3, 7, 10; §4.1 Tasks 5, 7; §4.2 Task 13; §4.4 Tasks 7, 8; §5.1–§5.4 Task 7; §7.1, §7.3 Task 2; §7.4, §7.5 Task 10; §8.1 Task 6; §8.2 Tasks 3, 4, 6; §8.4 (notice) Task 10; §8.6, §8.7 Task 12; §9 Task 5; §10.1 Tasks 4, 10; §10.2 Task 11; §10.3 Tasks 1, 4; §10.4 Task 13; §11 Tasks 6, 7, 10; §13 across; §14 Task 14.
- **Left for later steps, on purpose:** everything in the first Global Constraint.
- **Not provable here:** the screen, the look, the eating animation, a real second game on one folder, the single-player host with cheats off. Each has a playtest item.
