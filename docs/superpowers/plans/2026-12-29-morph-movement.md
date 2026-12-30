# Morph Movement (piece 2, part 1) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Spec:** `2026-12-29-morph-movement-design.md` ("the movement spec", in `docs/superpowers/specs/morph/`), which amends
`2026-11-13-morph-core-design.md` ("the core spec")

**Status:** implemented 2026-12-30

**Goal:** Morphed players fly and swim as their mob does, the dragon breaks what it flies into, horse shells have the jump
bar, and a shulker shell refuses Levitation.

**Architecture:** The direction math and the speed table are pure code. `ShellMotion` moves a flying, swimming or flopping
shell in place of vanilla's `travel`, on the one side that simulates it; its state is an unsynced attachment. The server only
breaks the dragon's blocks, forgets falls and answers the floating check. The flying style is a client config value behind a
common holder, so no packet is added.

**Tech Stack:** Java 25, NeoForge 26.4.1.5-beta, Mixin with MixinExtras, JUnit 5, jqwik, AssertJ, NeoForge GameTests.

## Global Constraints

- Minecraft 26.4.1; check every vanilla name against `build/mc-src` before you use it. `docs/api-notes.md` §29 to §36 hold verified facts.
- No new packet and no synced attachment. The client-only code lives under `io.github.willrieske.spellcraft.client`.
- `spell.rules` imports only `java..` and itself (ArchUnit).
- Mixins: `require = 1`, thin handlers, a class comment that says why no event serves, `@SuppressWarnings("UnusedMethod")` with its comment.
- The build runs `-Xlint:all -Werror` with Error Prone. Format with `./gradlew spotlessApply` before each commit.
- Code cites the spec as `Morph Movement spec §2.1`. American spelling.
- Every test has a When/should doc comment, "Method under test", and Arrange / Act / Assert.
- GameTests: run only the classes a task names, with `./gradlew runGameTestServer "-PgameTestClasses=A,B"`; pass means exit 0 and the log line "All N required tests passed".
- Stage in one call and commit in the next. The commit gate runs `spotlessCheck` and `build`. No attribution lines in commit messages.
- Do not claim that anything looks or feels right: that is the tester's.

## File map

| File | Responsibility | Task |
|---|---|---|
| `src/main/java/io/github/willrieske/spellcraft/spell/rules/MorphMotion.java` (new) | Velocity math, styles, double-jump, the dragon's reach | 1 |
| `src/main/java/io/github/willrieske/spellcraft/spell/rules/MorphMovement.java` (new) | The table: who flies, swims, flops, has the jump bar; speeds | 1 |
| `src/main/java/io/github/willrieske/spellcraft/spell/rules/FlyingStyleList.java` (new) | Switching a kind in the config list | 1 |
| `src/main/java/io/github/willrieske/spellcraft/morph/FlyingStyles.java` (new) | A kind's style, answered by the client | 2 |
| `src/main/java/io/github/willrieske/spellcraft/morph/ShellMotion.java` (new) | Moving a shell; its state | 2, 4, 5 |
| `src/main/java/io/github/willrieske/spellcraft/morph/MorphAttachments.java` | `SHELL_MOTION` | 2 |
| `src/main/java/io/github/willrieske/spellcraft/morph/Shells.java` | Jump key, walking speed, falls, bat; loses the dragon code | 2, 3, 4 |
| `src/main/java/io/github/willrieske/spellcraft/mixin/ShellSteeringMixin.java` | The `travel` call; the kind's own `tickRidden` for jump-bar kinds | 2, 5 |
| `src/main/java/io/github/willrieske/spellcraft/mixin/ShellFloatingMixin.java` (new) | The floating kick | 2 |
| `src/main/java/io/github/willrieske/spellcraft/morph/DragonFlight.java` (new) | The dragon's flight, parts and wings | 3 |
| `src/main/java/io/github/willrieske/spellcraft/morph/DragonBreaking.java` (new) | The dragon's block breaking | 3 |
| `src/main/java/io/github/willrieske/spellcraft/morph/MorphRoom.java` | `mayBreak` becomes package-private | 3 |
| `src/main/java/io/github/willrieske/spellcraft/mixin/ShellHorseJumpMixin.java`, `ShellCamelJumpMixin.java`, `ShellNautilusJumpMixin.java` (new) | The saddle question | 5 |
| `src/main/java/io/github/willrieske/spellcraft/morph/ShellEffects.java`, `Morphing.java` | Levitation | 6 |
| `src/main/java/io/github/willrieske/spellcraft/client/ClientConfig.java`, `src/main/java/io/github/willrieske/spellcraft/client/morph/FlyingStyleSetting.java` (new), `src/main/java/io/github/willrieske/spellcraft/client/SpellcraftClient.java`, `src/main/java/io/github/willrieske/spellcraft/client/morph/MorphInfoScreen.java`, `en_us.json` | Style setting, key, button, Abilities window | 7 |
| `src/main/java/io/github/willrieske/spellcraft/gametest/ShellMotionTestSupport.java`, `ShellFlyingGameTests.java`, `ShellSwimmingGameTests.java`, `ShellJumpBarGameTests.java`, `ShellMovementTableGameTests.java`, `DragonBreakingGameTests.java` (new) | GameTests | 2 to 5 |
| Docs, picture scenes | | 8 |

The order is the movement spec's §17, except that the style (Task 7) comes after swimming, the jump bar and Levitation: no earlier task needs it.

---

### Task 1: The pure core

**Files:**

- Create: `src/main/java/io/github/willrieske/spellcraft/spell/rules/MorphMotion.java`, `src/main/java/io/github/willrieske/spellcraft/spell/rules/MorphMovement.java`, `src/main/java/io/github/willrieske/spellcraft/spell/rules/FlyingStyleList.java`
- Test: `src/test/java/io/github/willrieske/spellcraft/spell/rules/MorphMotionTest.java`, `src/test/java/io/github/willrieske/spellcraft/spell/rules/MorphMotionPropertiesTest.java`, `src/test/java/io/github/willrieske/spellcraft/spell/rules/MorphMovementTest.java`, `src/test/java/io/github/willrieske/spellcraft/spell/rules/FlyingStyleListTest.java`

**Interfaces:**

- Produces: everything in the code of Step 3. Later tasks use `MorphMotion.Velocity`, `Keys`, `Style`, `Flight`, `wanted`,
  `ease`, `fade`, `hop`, `drift`, `reach`; `MorphMovement.of(String)`, `.type()`, `.air()`, `.water()`, `.land()`, `.flops()`,
  `hasJumpBar(String)`, `ids()`; `FlyingStyleList.toggled(List, String)`. Also `MorphMovement.Type`, `.flies()`;
  `Flight.GROUNDED`, `.tick`, `.landed`, `.flying()`; `Velocity.ZERO`, `.plus`, `.minus`, `.times`, `.length`, `.blocked`.

- [x] **Step 1: Write the failing tests**

`src/test/java/io/github/willrieske/spellcraft/spell/rules/MorphMotionTest.java`:

```java
package io.github.willrieske.spellcraft.spell.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import io.github.willrieske.spellcraft.spell.rules.MorphMotion.Flight;
import io.github.willrieske.spellcraft.spell.rules.MorphMotion.Keys;
import io.github.willrieske.spellcraft.spell.rules.MorphMotion.Style;
import io.github.willrieske.spellcraft.spell.rules.MorphMotion.Velocity;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Morph Movement spec §2, §5, §12.2. */
class MorphMotionTest {
    private static final double NEAR = 1.0E-6;
    private static final Keys FORWARD = new Keys(0.0F, 1.0F, false, false);
    private static final Keys BACK = new Keys(0.0F, -1.0F, false, false);

    /** Checks the three parts of a velocity within {@code NEAR}. */
    private static void assertVelocity(Velocity actual, double x, double y, double z) {
        assertThat(actual.x()).as("x of %s", actual).isCloseTo(x, within(NEAR));
        assertThat(actual.y()).as("y of %s", actual).isCloseTo(y, within(NEAR));
        assertThat(actual.z()).as("z of %s", actual).isCloseTo(z, within(NEAR));
    }

    /** The state after a series of ticks, one jump flag for each tick. */
    private static Flight after(Flight flight, boolean... jumps) {
        Flight result = flight;
        for (boolean jump : jumps) {
            result = result.tick(jump);
        }
        return result;
    }

    /** Tests for {@link MorphMotion#wanted}. */
    @Nested
    class Wanted {
        /**
         * When forward is held in the style Level with the eyes 60 degrees down, should fly south at full speed and keep
         * the height.
         *
         * <p>Method under test: {@link MorphMotion#wanted}
         */
        @Test
        void levelIgnoresThePitch() {
            // Arrange & Act
            Velocity wanted = MorphMotion.wanted(FORWARD, 0.0F, 60.0F, Style.LEVEL, 0.5);

            // Assert
            assertVelocity(wanted, 0.0, 0.0, 0.5);
        }

        /**
         * When forward is held in the style Look with the eyes 30 degrees up, should climb by half the speed.
         *
         * <p>Method under test: {@link MorphMotion#wanted}
         */
        @Test
        void lookFollowsThePitch() {
            // Arrange & Act
            Velocity wanted = MorphMotion.wanted(FORWARD, 0.0F, -30.0F, Style.LOOK, 0.5);

            // Assert
            assertVelocity(wanted, 0.0, 0.25, 0.5 * Math.cos(Math.toRadians(30.0)));
        }

        /**
         * When back is held in the style Look with the eyes 30 degrees down, should climb: back is the other way.
         *
         * <p>Method under test: {@link MorphMotion#wanted}
         */
        @Test
        void lookGoesBackwardAlongTheSameLine() {
            // Arrange & Act
            Velocity wanted = MorphMotion.wanted(BACK, 0.0F, 30.0F, Style.LOOK, 0.5);

            // Assert
            assertVelocity(wanted, 0.0, 0.25, -0.5 * Math.cos(Math.toRadians(30.0)));
        }

        /**
         * When strafe left is held while looking south, should go east (a player's left when it looks south), level in
         * the style Look too.
         *
         * <p>Method under test: {@link MorphMotion#wanted}
         */
        @Test
        void strafeStaysLevel() {
            // Arrange
            Keys left = new Keys(1.0F, 0.0F, false, false);

            // Act
            Velocity wanted = MorphMotion.wanted(left, 0.0F, -45.0F, Style.LOOK, 0.5);

            // Assert
            assertVelocity(wanted, 0.5, 0.0, 0.0);
        }

        /**
         * When jump, sneak, or both are held, should rise, sink, or keep the height.
         *
         * <p>Method under test: {@link MorphMotion#wanted}
         */
        @Test
        void jumpRisesSneakSinksBothHover() {
            // Arrange
            Keys jump = new Keys(0.0F, 0.0F, true, false);
            Keys sneak = new Keys(0.0F, 0.0F, false, true);
            Keys both = new Keys(0.0F, 0.0F, true, true);

            // Act & Assert
            assertVelocity(MorphMotion.wanted(jump, 0.0F, 0.0F, Style.LEVEL, 0.5), 0.0, 0.5, 0.0);
            assertVelocity(MorphMotion.wanted(sneak, 0.0F, 0.0F, Style.LEVEL, 0.5), 0.0, -0.5, 0.0);
            assertVelocity(MorphMotion.wanted(both, 0.0F, 0.0F, Style.LEVEL, 0.5), 0.0, 0.0, 0.0);
        }

        /**
         * When forward is held while looking west (yaw 90), should fly west.
         *
         * <p>Method under test: {@link MorphMotion#wanted}
         */
        @Test
        void forwardFollowsTheYaw() {
            // Arrange & Act
            Velocity wanted = MorphMotion.wanted(FORWARD, 90.0F, 0.0F, Style.LEVEL, 0.5);

            // Assert
            assertVelocity(wanted, -0.5, 0.0, 0.0);
        }

        /**
         * When strafe left is held while looking west (yaw 90), should go south: the left of a player who looks west.
         *
         * <p>Method under test: {@link MorphMotion#wanted}
         */
        @Test
        void leftFollowsTheYaw() {
            // Arrange
            Keys left = new Keys(1.0F, 0.0F, false, false);

            // Act
            Velocity wanted = MorphMotion.wanted(left, 90.0F, 0.0F, Style.LEVEL, 0.5);

            // Assert
            assertVelocity(wanted, 0.0, 0.0, 0.5);
        }

        /**
         * When forward and strafe are held together, should go at the speed, not faster.
         *
         * <p>Method under test: {@link MorphMotion#wanted}
         */
        @Test
        void twoKeysGoAtTheSameSpeedAsOne() {
            // Arrange
            Keys both = new Keys(1.0F, 1.0F, false, false);

            // Act
            Velocity wanted = MorphMotion.wanted(both, 0.0F, 0.0F, Style.LEVEL, 0.5);

            // Assert
            assertVelocity(wanted, 0.5 * Math.sqrt(0.5), 0.0, 0.5 * Math.sqrt(0.5));
        }
    }

    /** Tests for {@link MorphMotion#ease}. */
    @Nested
    class Ease {
        /**
         * When a velocity eases toward another, should go half of the way, and land exactly once it is very near.
         *
         * <p>Method under test: {@link MorphMotion#ease}
         */
        @Test
        void easesHalfWayAndThenLands() {
            // Arrange
            Velocity wanted = new Velocity(0.0, 0.0, 0.5);

            // Act & Assert
            assertVelocity(MorphMotion.ease(Velocity.ZERO, wanted), 0.0, 0.0, 0.25);
            assertThat(MorphMotion.ease(new Velocity(0.0, 0.0, 0.4999), wanted)).isEqualTo(wanted);
        }
    }

    /** Tests for {@link MorphMotion#fade}. */
    @Nested
    class Fade {
        /**
         * When a push fades, should keep nine tenths, and be zero once it is tiny.
         *
         * <p>Method under test: {@link MorphMotion#fade}
         */
        @Test
        void fadesByATenthAndThenEnds() {
            // Arrange & Act & Assert
            assertVelocity(MorphMotion.fade(new Velocity(1.0, 0.0, 0.0)), 0.9, 0.0, 0.0);
            assertThat(MorphMotion.fade(new Velocity(0.002, 0.0, 0.0))).isEqualTo(Velocity.ZERO);
        }
    }

    /** Tests for {@link Flight#tick}. */
    @Nested
    class Tick {
        /**
         * When jump is pressed, let go and pressed again at once, should fly; pressed twice more, should not.
         *
         * <p>Method under test: {@link Flight#tick}
         */
        @Test
        void twoPressesSwitchFlying() {
            // Arrange & Act
            Flight on = after(Flight.GROUNDED, true, false, true);
            Flight off = after(on, false, true, false, true);

            // Assert
            assertThat(on.flying()).isTrue();
            assertThat(off.flying()).isFalse();
        }

        /**
         * When the second press comes 6 ticks after the first, should fly; 7 ticks after, should not.
         *
         * <p>Method under test: {@link Flight#tick}
         */
        @Test
        void theSecondPressMustComeWithinSixTicks() {
            // Arrange & Act
            Flight inTime = after(Flight.GROUNDED, true, false, false, false, false, false, true);
            Flight late = after(Flight.GROUNDED, true, false, false, false, false, false, false, true);

            // Assert
            assertThat(inTime.flying()).isTrue();
            assertThat(late.flying()).isFalse();
        }

        /**
         * When jump is held down, should not fly: a held key is one press.
         *
         * <p>Method under test: {@link Flight#tick}
         */
        @Test
        void holdingIsOnePress() {
            // Arrange & Act
            Flight held = after(Flight.GROUNDED, true, true, true, true, true);

            // Assert
            assertThat(held.flying()).isFalse();
        }
    }

    /** Tests for {@link Flight#landed}. */
    @Nested
    class Landed {
        /**
         * When a flyer lands, should not fly.
         *
         * <p>Method under test: {@link Flight#landed}
         */
        @Test
        void landingEndsTheFlight() {
            // Arrange
            Flight flying = after(Flight.GROUNDED, true, false, true);

            // Act & Assert
            assertThat(flying.landed().flying()).isFalse();
        }
    }

    /** Tests for {@link MorphMotion#hop}. */
    @Nested
    class Hop {
        /**
         * When a flopper hops with forward held, should go up and a little south; with no key, straight up; with two
         * keys, at the same speed as with one.
         *
         * <p>Method under test: {@link MorphMotion#hop}
         */
        @Test
        void hopsTowardTheKeys() {
            // Arrange
            Keys none = new Keys(0.0F, 0.0F, false, false);

            // Act & Assert
            assertVelocity(MorphMotion.hop(FORWARD, 0.0F), 0.0, 0.4, 0.1);
            assertVelocity(MorphMotion.hop(none, 0.0F), 0.0, 0.4, 0.0);
            assertVelocity(
                    MorphMotion.hop(new Keys(1.0F, 1.0F, false, false), 0.0F),
                    0.1 * Math.sqrt(0.5),
                    0.4,
                    0.1 * Math.sqrt(0.5));
        }
    }

    /** Tests for {@link MorphMotion#drift}. */
    @Nested
    class Drift {
        /**
         * When a flopper is in the air, should fall as a mob falls, or keep its height without gravity.
         *
         * <p>Method under test: {@link MorphMotion#drift}
         */
        @Test
        void fallsBetweenHops() {
            // Arrange
            Velocity up = new Velocity(0.0, 0.4, 0.1);

            // Act & Assert
            assertVelocity(MorphMotion.drift(up, FORWARD, 0.0F, true), 0.0, (0.4 - 0.08) * 0.98, 0.1);
            assertVelocity(MorphMotion.drift(up, FORWARD, 0.0F, false), 0.0, 0.4, 0.1);
        }

        /**
         * When a flopper is in the air with forward held and no push yet, should gain a tenth of the gap each tick; with
         * no key held, should lose a tenth of its push.
         *
         * <p>Method under test: {@link MorphMotion#drift}
         */
        @Test
        void driftsAtATenthOfTheGap() {
            // Arrange
            Keys none = new Keys(0.0F, 0.0F, false, false);

            // Act & Assert
            assertVelocity(MorphMotion.drift(new Velocity(0.0, 0.4, 0.0), FORWARD, 0.0F, true), 0.0, 0.3136, 0.01);
            assertVelocity(MorphMotion.drift(new Velocity(0.1, 0.0, 0.1), none, 0.0F, false), 0.09, 0.0, 0.09);
        }
    }

    /** Tests for {@link Velocity#blocked}. */
    @Nested
    class Blocked {
        /**
         * When a way is blocked along x and z, should keep only the part along y.
         *
         * <p>Method under test: {@link Velocity#blocked}
         */
        @Test
        void keepsTheOpenWays() {
            // Arrange & Act & Assert
            assertThat(new Velocity(1.0, 2.0, 3.0).blocked(true, false, true)).isEqualTo(new Velocity(0.0, 2.0, 0.0));
        }
    }

    /** Tests for {@link MorphMotion#reach}. */
    @Nested
    class Reach {
        /**
         * When no key is held, should reach nowhere: a resting dragon breaks nothing.
         *
         * <p>Method under test: {@link MorphMotion#reach}
         */
        @Test
        void noKeyNoReach() {
            // Arrange
            Keys sneak = new Keys(0.0F, 0.0F, false, true);

            // Act & Assert
            assertThat(MorphMotion.reach(sneak, 0.0F, -80.0F, 4.0)).isEqualTo(Velocity.ZERO);
        }

        /**
         * When forward is held and the rider looks up, or back is held and it looks down, or jump is held without
         * sneak, should reach up too; when it looks up by one degree or down while flying forward, or jump and sneak
         * are both held, should not.
         *
         * <p>Method under test: {@link MorphMotion#reach}
         */
        @Test
        void reachesUpOnlyWhenTheDragonCanRise() {
            // Arrange
            Keys jump = new Keys(0.0F, 0.0F, true, false);
            Keys hover = new Keys(0.0F, 0.0F, true, true);

            // Act & Assert
            assertVelocity(MorphMotion.reach(hover, 0.0F, 0.0F, 4.0), 0.0, 0.0, 0.0);
            assertVelocity(MorphMotion.reach(FORWARD, 0.0F, -2.0F, 4.0), 0.0, 4.0, 4.0);
            assertVelocity(MorphMotion.reach(BACK, 0.0F, 2.0F, 4.0), 0.0, 4.0, -4.0);
            assertVelocity(MorphMotion.reach(jump, 0.0F, 0.0F, 4.0), 0.0, 4.0, 0.0);
            assertVelocity(MorphMotion.reach(FORWARD, 0.0F, -1.0F, 4.0), 0.0, 0.0, 4.0);
            assertVelocity(MorphMotion.reach(FORWARD, 0.0F, 45.0F, 4.0), 0.0, 0.0, 4.0);
        }
    }
}
```

`src/test/java/io/github/willrieske/spellcraft/spell/rules/MorphMotionPropertiesTest.java`:

```java
package io.github.willrieske.spellcraft.spell.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import io.github.willrieske.spellcraft.spell.rules.MorphMotion.Keys;
import io.github.willrieske.spellcraft.spell.rules.MorphMotion.Style;
import io.github.willrieske.spellcraft.spell.rules.MorphMotion.Velocity;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.constraints.FloatRange;

/** Morph Movement spec §2.4 to §2.6. */
class MorphMotionPropertiesTest {
    /**
     * When any keys are held in any style, should never go faster than the kind's speed.
     *
     * <p>Method under test: {@link MorphMotion#wanted}
     */
    @Property
    void neverFasterThanTheSpeed(
            @ForAll @FloatRange(min = -1.0F, max = 1.0F) float strafe,
            @ForAll @FloatRange(min = -1.0F, max = 1.0F) float forward,
            @ForAll boolean jump,
            @ForAll boolean sneak,
            @ForAll @FloatRange(min = -180.0F, max = 180.0F) float yaw,
            @ForAll @FloatRange(min = -90.0F, max = 90.0F) float pitch,
            @ForAll Style style) {
        // Arrange
        Keys keys = new Keys(strafe, forward, jump, sneak);

        // Act
        Velocity wanted = MorphMotion.wanted(keys, yaw, pitch, style, 0.7);

        // Assert
        assertThat(wanted.length()).isLessThanOrEqualTo(0.7 + 1.0E-9);
    }

    /**
     * When neither jump nor sneak is held in the style Level, should never change the height.
     *
     * <p>Method under test: {@link MorphMotion#wanted}
     */
    @Property
    void levelKeepsTheHeight(
            @ForAll @FloatRange(min = -1.0F, max = 1.0F) float strafe,
            @ForAll @FloatRange(min = -1.0F, max = 1.0F) float forward,
            @ForAll @FloatRange(min = -180.0F, max = 180.0F) float yaw,
            @ForAll @FloatRange(min = -90.0F, max = 90.0F) float pitch) {
        // Arrange
        Keys keys = new Keys(strafe, forward, false, false);

        // Act
        Velocity wanted = MorphMotion.wanted(keys, yaw, pitch, Style.LEVEL, 0.7);

        // Assert
        assertThat(wanted.y()).isEqualTo(0.0);
    }

    /**
     * When the rider looks level, should both styles want the same.
     *
     * <p>Method under test: {@link MorphMotion#wanted}
     */
    @Property
    void theStylesAgreeWhenLookingLevel(
            @ForAll @FloatRange(min = -1.0F, max = 1.0F) float strafe,
            @ForAll @FloatRange(min = -1.0F, max = 1.0F) float forward,
            @ForAll @FloatRange(min = -180.0F, max = 180.0F) float yaw) {
        // Arrange
        Keys keys = new Keys(strafe, forward, false, false);

        // Act
        Velocity level = MorphMotion.wanted(keys, yaw, 0.0F, Style.LEVEL, 0.7);
        Velocity look = MorphMotion.wanted(keys, yaw, 0.0F, Style.LOOK, 0.7);

        // Assert
        assertThat(level.minus(look).length()).isCloseTo(0.0, within(1.0E-9));
    }

    /**
     * When no key is held, should any velocity end at exactly zero within 40 ticks.
     *
     * <p>Method under test: {@link MorphMotion#ease}
     */
    @Property
    void withoutKeysTheShellStops(
            @ForAll @FloatRange(min = -1.0F, max = 1.0F) float x, @ForAll @FloatRange(min = -1.0F, max = 1.0F) float y) {
        // Arrange
        Velocity velocity = new Velocity(x, y, -x);

        // Act
        for (int tick = 0; tick < 40; tick++) {
            velocity = MorphMotion.ease(velocity, Velocity.ZERO);
        }

        // Assert
        assertThat(velocity).isEqualTo(Velocity.ZERO);
    }
}
```

`src/test/java/io/github/willrieske/spellcraft/spell/rules/MorphMovementTest.java`:

```java
package io.github.willrieske.spellcraft.spell.rules;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Morph Movement spec §5.1, §6.1, §7. */
class MorphMovementTest {
    /** Tests for {@link MorphMovement#of}. */
    @Nested
    class Of {
        /**
         * When a kind of each type is looked up, should have its type and its speeds.
         *
         * <p>Method under test: {@link MorphMovement#of}
         */
        @Test
        void findsAKindOfEachType() {
            // Arrange & Act & Assert
            assertThat(MorphMovement.of("minecraft:bee"))
                    .contains(new MorphMovement(MorphMovement.Type.WALKER_FLYER, 8.0, 0.0, 0.0, false));
            assertThat(MorphMovement.of("spellcraft:bound_vex"))
                    .contains(new MorphMovement(MorphMovement.Type.ALWAYS_FLYER, 10.0, 0.0, 0.0, false));
            assertThat(MorphMovement.of("minecraft:dolphin"))
                    .contains(new MorphMovement(MorphMovement.Type.SWIMMER, 0.0, 11.0, 0.0, true));
            assertThat(MorphMovement.of("minecraft:frog"))
                    .contains(new MorphMovement(MorphMovement.Type.SWIMMER, 0.0, 5.0, 3.0, false));
        }

        /**
         * When a kind that only walks is looked up, should be absent.
         *
         * <p>Method under test: {@link MorphMovement#of}
         */
        @Test
        void aWolfIsNotInTheTable() {
            assertThat(MorphMovement.of("minecraft:wolf")).isEmpty();
        }
    }

    /** Tests for {@link MorphMovement#ids}. */
    @Nested
    class Ids {
        /**
         * When every kind of the table is read, should have a speed for what it does and none for what it does not.
         *
         * <p>Method under test: {@link MorphMovement#ids}
         */
        @Test
        void everyRowFitsItsType() {
            // Arrange & Act & Assert
            assertThat(MorphMovement.ids()).hasSize(28).allSatisfy(id -> {
                MorphMovement kind = MorphMovement.of(id).orElseThrow();
                boolean swims = kind.type() == MorphMovement.Type.SWIMMER;
                assertThat(kind.water() > 0.0).isEqualTo(swims);
                assertThat(kind.air() > 0.0).isEqualTo(!swims);
                assertThat(kind.flops() && !swims).isFalse();
                assertThat(kind.flies()).isEqualTo(!swims);
            });
        }
    }

    /** Tests for {@link MorphMovement#hasJumpBar}. */
    @Nested
    class HasJumpBar {
        /**
         * When the kinds with Minecraft's jump bar are asked, should be the horses, camels and nautiluses, not the
         * llamas.
         *
         * <p>Method under test: {@link MorphMovement#hasJumpBar}
         */
        @Test
        void theJumpBarKinds() {
            // Arrange & Act & Assert
            assertThat(MorphMovement.hasJumpBar("minecraft:horse")).isTrue();
            assertThat(MorphMovement.hasJumpBar("minecraft:camel_husk")).isTrue();
            assertThat(MorphMovement.hasJumpBar("minecraft:zombie_nautilus")).isTrue();
            assertThat(MorphMovement.hasJumpBar("minecraft:llama")).isFalse();
        }
    }
}
```

`src/test/java/io/github/willrieske/spellcraft/spell/rules/FlyingStyleListTest.java`:

```java
package io.github.willrieske.spellcraft.spell.rules;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Morph Movement spec §3.1. */
class FlyingStyleListTest {
    /** Tests for {@link FlyingStyleList#toggled}. */
    @Nested
    class Toggled {
        /**
         * When a kind is switched twice, should be added at the end and then be gone, with the others kept in order.
         *
         * <p>Method under test: {@link FlyingStyleList#toggled}
         */
        @Test
        void addsThenRemoves() {
            // Arrange
            List<String> before = List.of("minecraft:bat", "minecraft:bee");

            // Act
            List<String> added = FlyingStyleList.toggled(before, "minecraft:phantom");
            List<String> removed = FlyingStyleList.toggled(added, "minecraft:bat");

            // Assert
            assertThat(added).containsExactly("minecraft:bat", "minecraft:bee", "minecraft:phantom");
            assertThat(removed).containsExactly("minecraft:bee", "minecraft:phantom");
        }
    }
}
```

- [x] **Step 2: Run them to see them fail**

Run: `./gradlew test --tests "*MorphMotion*" --tests "*MorphMovementTest" --tests "*FlyingStyleListTest"`
Expected: compilation FAILS with `cannot find symbol ... MorphMotion`.

- [x] **Step 3: Write the code**

`src/main/java/io/github/willrieske/spellcraft/spell/rules/MorphMotion.java`:

```java
package io.github.willrieske.spellcraft.spell.rules;

/**
 * How a flying, swimming or flopping shell moves: from the rider's keys and look to a velocity in blocks a tick. Pure.
 * Yaw and pitch are Minecraft's: yaw 0 looks south (+z), a positive pitch looks down. Morph Movement spec §2, §5, §12.2.
 */
public final class MorphMotion {
    /**
     * Creative's timer for a double-jump. A second press up to 6 ticks after the first switches flying, because the
     * timer also drops in the tick of the first press.
     */
    static final int DOUBLE_JUMP_TICKS = 7;

    /** The share of the way to the wanted velocity that a shell goes each tick. */
    private static final double EASE = 0.5;

    /** Nearer than this to the wanted velocity, a shell has it. */
    private static final double SETTLED = 1.0E-3;

    /** What is left of a push after a tick, as in vanilla's air and water. */
    private static final double PUSH_KEPT = 0.9;

    /** A push slower than this has ended. */
    private static final double PUSH_ENDED = 3.0E-3;

    private static final double HOP_UP = 0.4;
    private static final double HOP_ALONG = 0.1;
    private static final double DRIFT_EASE = 0.1;
    private static final double GRAVITY = 0.08;
    private static final double FALL_KEPT = 0.98;

    /** How far the rider must look up or down before the dragon counts as rising, in degrees. */
    private static final float RISING_PITCH = 2.0F;

    /** What W does in the air. */
    public enum Style {
        /** The height stays. */
        LEVEL,
        /** Forward follows the line of sight. */
        LOOK
    }

    /**
     * The keys a rider holds.
     *
     * @param strafe left is positive, -1 to 1
     * @param forward forward is positive, -1 to 1
     * @param jump whether jump is held
     * @param sneak whether sneak is held
     */
    public record Keys(float strafe, float forward, boolean jump, boolean sneak) {}

    /**
     * A velocity in blocks a tick.
     *
     * @param x to the east
     * @param y up
     * @param z to the south
     */
    public record Velocity(double x, double y, double z) {
        /** Standing still. */
        public static final Velocity ZERO = new Velocity(0.0, 0.0, 0.0);

        /**
         * The sum.
         *
         * @param other what to add
         * @return the sum
         */
        public Velocity plus(Velocity other) {
            return new Velocity(x + other.x, y + other.y, z + other.z);
        }

        /**
         * The difference.
         *
         * @param other what to take away
         * @return the difference
         */
        public Velocity minus(Velocity other) {
            return new Velocity(x - other.x, y - other.y, z - other.z);
        }

        /**
         * This velocity, times a factor.
         *
         * @param factor the factor
         * @return the product
         */
        public Velocity times(double factor) {
            return new Velocity(x * factor, y * factor, z * factor);
        }

        /**
         * The speed.
         *
         * @return blocks a tick
         */
        public double length() {
            return Math.sqrt(x * x + y * y + z * z);
        }

        /**
         * What is left after a collision.
         *
         * @param stopX whether the way along x was blocked
         * @param stopY whether the way up or down was blocked
         * @param stopZ whether the way along z was blocked
         * @return this velocity without the blocked parts
         */
        public Velocity blocked(boolean stopX, boolean stopY, boolean stopZ) {
            return new Velocity(stopX ? 0.0 : x, stopY ? 0.0 : y, stopZ ? 0.0 : z);
        }
    }

    /**
     * Whether a kind that walks and flies is flying, and the double-jump's timer. Morph Movement spec §2.1, §2.2.
     *
     * @param flying whether it flies
     * @param window how many ticks are left for a second press
     * @param held whether jump was held on the last tick
     */
    public record Flight(boolean flying, int window, boolean held) {
        /** On its feet, no press yet. */
        public static final Flight GROUNDED = new Flight(false, 0, false);

        /**
         * The next tick.
         *
         * @param jump whether jump is held now
         * @return the new state
         */
        public Flight tick(boolean jump) {
            int left = Math.max(0, window - 1);
            if (!jump || held) {
                return new Flight(flying, left, jump);
            }
            return left > 0 ? new Flight(!flying, 0, true) : new Flight(flying, DOUBLE_JUMP_TICKS, true);
        }

        /**
         * The state after touching the ground.
         *
         * @return this state, not flying
         */
        public Flight landed() {
            return new Flight(false, 0, held);
        }
    }

    private MorphMotion() {}

    /**
     * The velocity the keys ask for. Several keys at once are not faster than one.
     *
     * @param keys the keys
     * @param yaw the rider's yaw in degrees
     * @param pitch the rider's pitch in degrees
     * @param style what forward does
     * @param speed the full speed in blocks a tick
     * @return the wanted velocity
     */
    public static Velocity wanted(Keys keys, float yaw, float pitch, Style style, double speed) {
        double up = style == Style.LOOK ? Math.toRadians(-pitch) : 0.0;
        Velocity along = heading(yaw, keys.forward(), 0.0F).times(Math.cos(up));
        Velocity sideways = heading(yaw, 0.0F, keys.strafe());
        double rise = keys.forward() * Math.sin(up) + (keys.jump() ? 1.0 : 0.0) - (keys.sneak() ? 1.0 : 0.0);
        Velocity wanted = along.plus(sideways).plus(new Velocity(0.0, rise, 0.0));
        double length = wanted.length();
        return wanted.times(length > 1.0 ? speed / length : speed);
    }

    /** The level direction of a forward and a strafe key. */
    private static Velocity heading(float yaw, float forward, float strafe) {
        double angle = Math.toRadians(yaw);
        double sin = Math.sin(angle);
        double cos = Math.cos(angle);
        return new Velocity(strafe * cos - forward * sin, 0.0, forward * cos + strafe * sin);
    }

    /** {@link #heading} for keys, never longer than 1. */
    private static Velocity level(Keys keys, float yaw) {
        Velocity heading = heading(yaw, keys.forward(), keys.strafe());
        return heading.length() > 1.0 ? heading.times(1.0 / heading.length()) : heading;
    }

    /**
     * One tick of speeding up or slowing down.
     *
     * @param now the velocity now
     * @param wanted the wanted velocity
     * @return the next velocity
     */
    public static Velocity ease(Velocity now, Velocity wanted) {
        Velocity gap = wanted.minus(now);
        return gap.length() < SETTLED ? wanted : now.plus(gap.times(EASE));
    }

    /**
     * One tick of a push (a hit, a dash) dying down.
     *
     * @param push the push now
     * @return the push after the tick
     */
    public static Velocity fade(Velocity push) {
        return push.length() < PUSH_ENDED ? Velocity.ZERO : push.times(PUSH_KEPT);
    }

    /**
     * The hop of a flopper on the ground. Morph Movement spec §5.4.
     *
     * @param keys the keys
     * @param yaw the rider's yaw in degrees
     * @return the velocity it leaves the ground with
     */
    public static Velocity hop(Keys keys, float yaw) {
        return level(keys, yaw).times(HOP_ALONG).plus(new Velocity(0.0, HOP_UP, 0.0));
    }

    /**
     * One tick of a flopper in the air: it falls, and drifts toward the keys.
     *
     * @param now the velocity now
     * @param keys the keys
     * @param yaw the rider's yaw in degrees
     * @param falls whether gravity acts on it
     * @return the next velocity
     */
    public static Velocity drift(Velocity now, Keys keys, float yaw, boolean falls) {
        Velocity wanted = level(keys, yaw).times(HOP_ALONG);
        return new Velocity(
                now.x() + (wanted.x() - now.x()) * DRIFT_EASE,
                falls ? (now.y() - GRAVITY) * FALL_KEPT : now.y(),
                now.z() + (wanted.z() - now.z()) * DRIFT_EASE);
    }

    /**
     * How far beyond its body a dragon breaks blocks, along each axis: toward the level push of its keys, and up when it
     * can rise in either style. The server does not know the style. Morph Movement spec §12.2.
     *
     * @param keys the keys
     * @param yaw the rider's yaw in degrees
     * @param pitch the rider's pitch in degrees
     * @param blocks the reach in blocks
     * @return the reach along x and z, plus the reach up when the dragon can rise; zero when it neither moves nor rises
     */
    public static Velocity reach(Keys keys, float yaw, float pitch, double blocks) {
        boolean rises = (keys.jump() && !keys.sneak())
                || (keys.forward() > 0.0F && pitch <= -RISING_PITCH)
                || (keys.forward() < 0.0F && pitch >= RISING_PITCH);
        return level(keys, yaw).times(blocks).plus(new Velocity(0.0, rises ? blocks : 0.0, 0.0));
    }
}
```

`src/main/java/io/github/willrieske/spellcraft/spell/rules/MorphMovement.java`:

```java
package io.github.willrieske.spellcraft.spell.rules;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The kinds with their own movement, and their speeds in blocks a second. All speeds are first guesses for the playtest.
 * Pure: kinds are registry ids. Morph Movement spec §5.1, §6.1, §7.
 *
 * @param type how it moves
 * @param air the flying speed, 0 for a kind that does not fly
 * @param water the swimming speed, 0 for a kind that does not swim
 * @param land the walking speed, or 0 to keep Minecraft's
 * @param flops whether it flops on land instead of walking
 */
public record MorphMovement(Type type, double air, double water, double land, boolean flops) {
    /** How a kind moves. */
    public enum Type {
        /** Walks, and takes off with a double-jump. */
        WALKER_FLYER,
        /** Is always in the air. */
        ALWAYS_FLYER,
        /** Swims, and flops or walks on land. */
        SWIMMER
    }

    private static final Map<String, MorphMovement> KINDS = Map.ofEntries(
            Map.entry("minecraft:ender_dragon", hovers(14.0)),
            Map.entry("minecraft:phantom", hovers(14.0)),
            Map.entry("minecraft:vex", hovers(10.0)),
            Map.entry("spellcraft:bound_vex", hovers(10.0)),
            Map.entry("minecraft:bat", hovers(8.0)),
            Map.entry("minecraft:allay", hovers(8.0)),
            Map.entry("minecraft:ghast", hovers(5.0)),
            Map.entry("minecraft:happy_ghast", hovers(5.0)),
            Map.entry("minecraft:wither", takesOff(10.0)),
            Map.entry("minecraft:bee", takesOff(8.0)),
            Map.entry("minecraft:parrot", takesOff(8.0)),
            Map.entry("minecraft:blaze", takesOff(5.0)),
            Map.entry("minecraft:dolphin", flops(11.0)),
            Map.entry("minecraft:guardian", flops(7.0)),
            Map.entry("minecraft:salmon", flops(6.0)),
            Map.entry("minecraft:cod", flops(5.0)),
            Map.entry("minecraft:tropical_fish", flops(5.0)),
            Map.entry("minecraft:squid", flops(5.0)),
            Map.entry("minecraft:glow_squid", flops(5.0)),
            Map.entry("minecraft:elder_guardian", flops(4.0)),
            Map.entry("minecraft:tadpole", flops(4.0)),
            Map.entry("minecraft:pufferfish", flops(3.0)),
            Map.entry("minecraft:nautilus", swims(8.0, 1.0)),
            Map.entry("minecraft:zombie_nautilus", swims(8.0, 1.0)),
            Map.entry("minecraft:axolotl", swims(5.0, 2.0)),
            Map.entry("minecraft:frog", swims(5.0, 3.0)),
            Map.entry("minecraft:turtle", swims(5.0, 0.0)),
            Map.entry("minecraft:drowned", swims(5.0, 0.0)));

    /** The kinds with Minecraft's jump strength bar. A llama has none. */
    private static final Set<String> JUMP_BAR = Set.of(
            "minecraft:horse",
            "minecraft:donkey",
            "minecraft:mule",
            "minecraft:skeleton_horse",
            "minecraft:zombie_horse",
            "minecraft:camel",
            "minecraft:camel_husk",
            "minecraft:nautilus",
            "minecraft:zombie_nautilus");

    private static MorphMovement hovers(double air) {
        return new MorphMovement(Type.ALWAYS_FLYER, air, 0.0, 0.0, false);
    }

    private static MorphMovement takesOff(double air) {
        return new MorphMovement(Type.WALKER_FLYER, air, 0.0, 0.0, false);
    }

    private static MorphMovement flops(double water) {
        return new MorphMovement(Type.SWIMMER, 0.0, water, 0.0, true);
    }

    private static MorphMovement swims(double water, double land) {
        return new MorphMovement(Type.SWIMMER, 0.0, water, land, false);
    }

    /**
     * The movement of a kind.
     *
     * @param id its registry id, such as {@code minecraft:bat}
     * @return its movement, or empty for a kind that only walks
     */
    public static Optional<MorphMovement> of(String id) {
        return Optional.ofNullable(KINDS.get(id));
    }

    /**
     * The kinds in the table.
     *
     * @return their registry ids
     */
    public static Set<String> ids() {
        return KINDS.keySet();
    }

    /**
     * Whether a kind has Minecraft's jump strength bar.
     *
     * @param id its registry id
     * @return whether it has one
     */
    public static boolean hasJumpBar(String id) {
        return JUMP_BAR.contains(id);
    }

    /**
     * Whether this kind flies.
     *
     * @return whether it can be in the air by itself
     */
    public boolean flies() {
        return type != Type.SWIMMER;
    }
}
```

`src/main/java/io/github/willrieske/spellcraft/spell/rules/FlyingStyleList.java`:

```java
package io.github.willrieske.spellcraft.spell.rules;

import java.util.List;
import java.util.stream.Stream;

/** The list of kinds that fly where their rider looks, as the client config keeps it. Pure. Morph Movement spec §3.1. */
public final class FlyingStyleList {
    private FlyingStyleList() {}

    /**
     * The list with a kind switched.
     *
     * @param kinds the kinds that fly where their rider looks
     * @param id the kind to switch
     * @return the list without it if it was there, else with it at the end
     */
    public static List<String> toggled(List<? extends String> kinds, String id) {
        return kinds.contains(id)
                ? kinds.stream().filter(kind -> !kind.equals(id)).<String>map(kind -> kind).toList()
                : Stream.<String>concat(kinds.stream(), Stream.of(id)).toList();
    }
}
```

- [x] **Step 4: Run the tests to see them pass**

Run: `./gradlew test --tests "*MorphMotion*" --tests "*MorphMovementTest" --tests "*FlyingStyleListTest" --tests "*ArchitectureTest"`
Expected: PASS.

- [x] **Step 5: Commit**

```bash
./gradlew spotlessApply
git add src/main/java/io/github/willrieske/spellcraft/spell/rules src/test/java/io/github/willrieske/spellcraft/spell/rules
```

```bash
git commit -m "feat(morph): add the movement table and the flying and swimming math" -- src/main/java/io/github/willrieske/spellcraft/spell/rules src/test/java/io/github/willrieske/spellcraft/spell/rules
```

> **As built (`54d99dd`):** matches plan.

---

### Task 2: Flying

**Files:**

- Create: `src/main/java/io/github/willrieske/spellcraft/morph/FlyingStyles.java`, `src/main/java/io/github/willrieske/spellcraft/morph/ShellMotion.java`, `src/main/java/io/github/willrieske/spellcraft/mixin/ShellFloatingMixin.java`,
  `src/main/java/io/github/willrieske/spellcraft/gametest/ShellMotionTestSupport.java`, `src/main/java/io/github/willrieske/spellcraft/gametest/ShellFlyingGameTests.java`
- Modify: `src/main/java/io/github/willrieske/spellcraft/morph/MorphAttachments.java`, `src/main/java/io/github/willrieske/spellcraft/morph/Shells.java` (`turnToRider`, `onShellTick`, `apply`, `floatsAlways`),
  `src/main/java/io/github/willrieske/spellcraft/mixin/ShellSteeringMixin.java`, `src/main/resources/spellcraft.mixins.json`, `src/main/java/io/github/willrieske/spellcraft/gametest/SpellcraftGameTests.java`,
  `src/main/java/io/github/willrieske/spellcraft/gametest/ShellSetupGameTests.java`, `docs/api-notes.md` (new section 37, Step 3)

**Interfaces:**

- Consumes: Task 1.
- Produces: `ShellMotion.movementOf(Entity): Optional<MorphMovement>`, `ShellMotion.flies(Entity): boolean`,
  `ShellMotion.travel(LivingEntity): boolean`, `ShellMotion.takesJumpKey(LivingEntity, Player): boolean`,
  `ShellMotion.glide(Mob, State, Velocity)`, `ShellMotion.speed(LivingEntity, double): double`,
  `ShellMotion.speedFactor(LivingEntity): double`, `ShellMotion.keysOf(Player): Keys`, `ShellMotion.stateOf(Mob): State`,
  `ShellMotion.onTickStart`, `ShellMotion.onTickEnd`, `ShellMotion.onFall`, the enum `ShellMotion.Mode` (public),
  the mutable class `ShellMotion.State` (fields `flight`, `steered`, `push`, `mode` (public), `grounded`, `recorded`, `style`, `flap`,
  `seenAt`), `MorphAttachments.SHELL_MOTION`, `FlyingStyles.of(Mob, State): Style`, `FlyingStyles.useSource(Function)`;
  in `ShellMotionTestSupport`: `hold`, `style`, `assertSpeed`, `floor(GameTestHelper, int)`, `kindName(EntityType)`.

- [x] **Step 1: Write the failing GameTests**

`src/main/java/io/github/willrieske/spellcraft/gametest/ShellMotionTestSupport.java`:

```java
package io.github.willrieske.spellcraft.gametest;

import io.github.willrieske.spellcraft.morph.MorphAttachments;
import io.github.willrieske.spellcraft.spell.rules.MorphMotion;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Keys, styles, speeds, a floor and names for the movement GameTests. */
final class ShellMotionTestSupport {
    /** Ticks after which an eased shell is at full speed (it has 63 of 64 parts). */
    static final int UP_TO_SPEED = 6;

    /** How far a measured speed may be off, as a share. */
    static final double SPEED_ERROR = 0.1;

    private static final double TICKS_PER_SECOND = 20.0;

    private ShellMotionTestSupport() {}

    /**
     * Holds keys for the rest of the test. The rider's own tick clears its input, so they are set every tick.
     *
     * @param helper the test's helper
     * @param rider a server-simulated rider
     * @param strafe left is positive
     * @param forward forward is positive
     * @param jump whether jump is held
     * @param sneak whether sneak is held
     */
    static void hold(
            GameTestHelper helper, ServerPlayer rider, float strafe, float forward, boolean jump, boolean sneak) {
        BoundVexTestSupport.everyTick(helper, () -> {
            rider.xxa = strafe;
            rider.zza = forward;
            rider.setJumping(jump);
            rider.setShiftKeyDown(sneak);
        });
    }

    /**
     * Gives one shell a flying style. The common holder is shared by all tests, so a test never changes that.
     *
     * @param shell the shell
     * @param style the style
     */
    static void style(Mob shell, MorphMotion.Style style) {
        shell.getData(MorphAttachments.SHELL_MOTION).style = style;
    }

    /**
     * A stone floor whose top is at {@code HANG}'s height. It is wide enough for a camel, which is the widest shell.
     *
     * @param helper the test's helper
     * @param length how far south it reaches: the floor runs from z -2 to {@code length}, and from x -2 to 4
     */
    static void floor(GameTestHelper helper, int length) {
        int y = (int) MorphTestSupport.HANG.y - 1;
        for (int x = -2; x <= 4; x++) {
            for (int z = -2; z <= length; z++) {
                helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
            }
        }
    }

    /**
     * The registry name of a vanilla type without its namespace, for the name of a test. It reads the registry, so call
     * it only for a type that is registered when the tests are (a vanilla type, never a type of this mod).
     *
     * @param type the entity type
     * @return its path, such as {@code cod}
     */
    static String kindName(EntityType<?> type) {
        return EntityType.getKey(type).getPath();
    }

    /**
     * Fails the test unless {@code entity} went {@code perSecond} blocks a second between two ticks next to each other.
     *
     * @param helper the test's helper
     * @param entity what moved
     * @param before where it was a tick ago
     * @param direction the way it should go
     * @param perSecond the expected speed
     */
    static void assertSpeed(GameTestHelper helper, Entity entity, Vec3 before, Vec3 direction, double perSecond) {
        Vec3 step = entity.position().subtract(before).scale(TICKS_PER_SECOND);
        helper.assertTrue(
                step.distanceTo(direction.scale(perSecond)) < perSecond * SPEED_ERROR,
                "goes " + perSecond + " blocks a second along " + direction + ", got " + step);
    }
}
```

`src/main/java/io/github/willrieske/spellcraft/gametest/ShellFlyingGameTests.java`:

```java
package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.evoking.ModEntities;
import io.github.willrieske.spellcraft.morph.MorphEntry;
import io.github.willrieske.spellcraft.morph.ShellMotion;
import io.github.willrieske.spellcraft.morph.Shells;
import io.github.willrieske.spellcraft.spell.rules.MorphMotion.Style;
import io.github.willrieske.spellcraft.spell.rules.MorphMovement;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Flying shells: speed, hovering, take-off, landing, falls (Morph Movement spec §2). */
final class ShellFlyingGameTests {
    private static final Vec3 SOUTH = new Vec3(0.0, 0.0, 1.0);
    private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);
    private static final Vec3 DOWN = new Vec3(0.0, -1.0, 0.0);

    /** A flying kind: its registry id, and a supplier of its type that the test body calls late. */
    private record Kind(String id, Supplier<EntityType<? extends Mob>> type) {
        String name() {
            return id.substring(id.indexOf(':') + 1);
        }
    }

    /** The flying kinds but the dragon, which has tests of its own. */
    private static final List<Kind> HOVERERS = List.of(
            new Kind("minecraft:phantom", () -> EntityTypes.PHANTOM),
            new Kind("minecraft:vex", () -> EntityTypes.VEX),
            new Kind("spellcraft:bound_vex", ModEntities.BOUND_VEX::get),
            new Kind("minecraft:bat", () -> EntityTypes.BAT),
            new Kind("minecraft:allay", () -> EntityTypes.ALLAY),
            new Kind("minecraft:ghast", () -> EntityTypes.GHAST),
            new Kind("minecraft:happy_ghast", () -> EntityTypes.HAPPY_GHAST));

    private static final List<Kind> TAKERS_OFF = List.of(
            new Kind("minecraft:wither", () -> EntityTypes.WITHER),
            new Kind("minecraft:bee", () -> EntityTypes.BEE),
            new Kind("minecraft:parrot", () -> EntityTypes.PARROT),
            new Kind("minecraft:blaze", () -> EntityTypes.BLAZE));

    /** The flying kinds that Minecraft's tag {@code fall_damage_immune} does not list. */
    private static final List<Kind> NOT_IMMUNE_TO_FALLS = List.of(
            new Kind("minecraft:vex", () -> EntityTypes.VEX),
            new Kind("spellcraft:bound_vex", ModEntities.BOUND_VEX::get),
            new Kind("minecraft:ender_dragon", () -> EntityTypes.ENDER_DRAGON));

    private ShellFlyingGameTests() {}

    /** Registers every flying test; {@code SpellcraftGameTests} calls it once. */
    static void registerAll() {
        for (Kind kind : HOVERERS) {
            speeds(kind, false);
            add("hovers_" + kind.name(), helper -> hovers(helper, kind));
        }
        for (Kind kind : TAKERS_OFF) {
            speeds(kind, true);
        }
        for (Kind kind : NOT_IMMUNE_TO_FALLS) {
            add(
                    "a_flying_kind_takes_no_fall_damage_" + kind.name(),
                    helper -> aFlyingKindTakesNoFallDamage(helper, kind));
        }
        add("look_style_dives", ShellFlyingGameTests::lookStyleDives);
        add("level_style_keeps_the_height", ShellFlyingGameTests::levelStyleKeepsTheHeight);
        add("speed_makes_it_faster", ShellFlyingGameTests::speedMakesItFaster);
        add("a_bee_takes_off_and_lands", ShellFlyingGameTests::aBeeTakesOffAndLands);
        add("a_second_double_jump_drops_it", ShellFlyingGameTests::aSecondDoubleJumpDropsIt);
        add("a_vex_stops_at_a_wall", ShellFlyingGameTests::aVexStopsAtAWall);
        add("a_real_bat_shell_wakes", ShellFlyingGameTests::aRealBatShellWakes);
        add("sinking_is_no_fall", ShellFlyingGameTests::sinkingIsNoFall);
        add("a_push_moves_it_and_fades", ShellFlyingGameTests::aPushMovesItAndFades);
        add("levitation_changes_nothing", helper -> anEffectChangesNothing(helper, MobEffects.LEVITATION));
        add("slow_falling_changes_nothing", helper -> anEffectChangesNothing(helper, MobEffects.SLOW_FALLING));
        add("a_new_bee_shell_in_the_air_is_not_flying", ShellFlyingGameTests::aNewBeeShellInTheAirIsNotFlying);
    }

    private static void add(String name, Consumer<GameTestHelper> body) {
        FangGameTests.addPadded(SHARED, "shell_flying_" + name, body);
    }

    private static double speedOf(String id) {
        return MorphMovement.of(id).orElseThrow().air();
    }

    /** Registers {@link #flies} for one kind, forward, up and down. */
    private static void speeds(Kind kind, boolean takeOff) {
        add("flies_forward_" + kind.name(), helper -> flies(helper, kind, takeOff, 1.0F, false, false, SOUTH));
        add("flies_up_" + kind.name(), helper -> flies(helper, kind, takeOff, 0.0F, true, false, UP));
        add("flies_down_" + kind.name(), helper -> flies(helper, kind, takeOff, 0.0F, false, true, DOWN));
    }

    /** A shell that flies: a walker-flyer is put in the air by hand, as after a double-jump. */
    private static Mob flying(GameTestHelper helper, Kind kind, boolean takeOff) {
        Mob shell = MorphTestSupport.shell(helper, kind.type().get());
        if (takeOff) {
            ShellMotion.State state = ShellMotion.stateOf(shell);
            state.flight = state.flight.tick(true).tick(false).tick(true).tick(false);
        }
        return shell;
    }

    /**
     * When the rider of a flying shell of this kind holds one key, should the shell go that way at the kind's speed of
     * the table.
     *
     * <p>Method under test: {@link ShellMotion#travel}
     *
     * <p>Morph Movement spec §2.3, §7.
     */
    static void flies(
            GameTestHelper helper,
            Kind kind,
            boolean takeOff,
            float forward,
            boolean jump,
            boolean sneak,
            Vec3 direction) {
        // Arrange
        Mob shell = flying(helper, kind, takeOff);
        if (direction.equals(DOWN)) {
            // The barrier box ends 4 blocks above the structure floor, and a phantom sinks 4.2 blocks in 7 ticks.
            shell.setPos(helper.absoluteVec(MorphTestSupport.HANG.add(0.0, 4.0, 0.0)));
        }
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        rider.setYRot(0.0F);
        rider.setXRot(0.0F);
        Vec3[] before = new Vec3[1];

        // Act
        ShellMotionTestSupport.hold(helper, rider, 0.0F, forward, jump, sneak);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(ShellMotionTestSupport.UP_TO_SPEED, () -> before[0] = shell.position())
                .thenExecuteAfter(
                        1,
                        () -> ShellMotionTestSupport.assertSpeed(helper, shell, before[0], direction, speedOf(kind.id())))
                .thenSucceed();
    }

    /**
     * When the rider of an always-flying shell holds no key for ten ticks, should the shell stay where it is (a
     * regression guard; only the bat fails without {@code ShellMotion}).
     *
     * <p>Method under test: {@link ShellMotion#travel}
     *
     * <p>Morph Movement spec §2.3.
     */
    static void hovers(GameTestHelper helper, Kind kind) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, kind.type().get());
        shell.setNoGravity(false);
        MorphTestSupport.simRider(helper, shell);
        Vec3 start = shell.position();

        // Act: no key is held

        // Assert
        helper.startSequence()
                .thenExecuteAfter(10, () -> {
                    double moved = shell.position().distanceTo(start);
                    helper.assertTrue(moved < 0.01, "the shell hovers, moved " + moved);
                })
                .thenSucceed();
    }

    /**
     * When a phantom flies in the style Look with its rider's eyes 30 degrees down, should go down by half its speed.
     *
     * <p>Method under test: {@link ShellMotion#travel}
     *
     * <p>Morph Movement spec §2.5.
     */
    static void lookStyleDives(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.PHANTOM);
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        ShellMotionTestSupport.style(shell, Style.LOOK);
        rider.setYRot(0.0F);
        rider.setXRot(30.0F);
        Vec3 direction = new Vec3(0.0, -0.5, Math.cos(Math.toRadians(30.0)));
        Vec3[] before = new Vec3[1];

        // Act
        ShellMotionTestSupport.hold(helper, rider, 0.0F, 1.0F, false, false);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(ShellMotionTestSupport.UP_TO_SPEED, () -> before[0] = shell.position())
                .thenExecuteAfter(
                        1,
                        () -> ShellMotionTestSupport.assertSpeed(
                                helper, shell, before[0], direction, speedOf("minecraft:phantom")))
                .thenSucceed();
    }

    /**
     * When a phantom flies in its first style with its rider's eyes 60 degrees down, should keep its height.
     *
     * <p>Method under test: {@link ShellMotion#travel}
     *
     * <p>Morph Movement spec §2.4.
     */
    static void levelStyleKeepsTheHeight(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.PHANTOM);
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        rider.setXRot(60.0F);
        double height = shell.getY();

        // Act
        ShellMotionTestSupport.hold(helper, rider, 0.0F, 1.0F, false, false);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(
                        5,
                        () -> helper.assertTrue(
                                Math.abs(shell.getY() - height) < 0.01, "the height stays, got " + shell.getY()))
                .thenSucceed();
    }

    /**
     * When an allay's rider has Speed II (40 percent), should the allay fly 40 percent faster.
     *
     * <p>Method under test: {@link ShellMotion#speed}
     *
     * <p>Morph Movement spec §2.6.
     */
    static void speedMakesItFaster(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.ALLAY);
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        rider.setYRot(0.0F);
        Vec3[] before = new Vec3[1];

        // Act
        rider.addEffect(new MobEffectInstance(MobEffects.SPEED, 2000, 1));
        ShellMotionTestSupport.hold(helper, rider, 0.0F, 1.0F, false, false);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(ShellMotionTestSupport.UP_TO_SPEED + 2, () -> before[0] = shell.position())
                .thenExecuteAfter(
                        1,
                        () -> ShellMotionTestSupport.assertSpeed(
                                helper, shell, before[0], SOUTH, speedOf("minecraft:allay") * 1.4))
                .thenSucceed();
    }

    /** Presses jump twice, two ticks apart, then holds the keys that {@code after} sets. */
    private static void doubleJump(ServerPlayer rider, int tick, Runnable after) {
        rider.setJumping(tick == 0 || tick == 2);
        if (tick > 2) {
            after.run();
        }
    }

    /**
     * When a bee on the ground gets a double-jump, should fly and hover above the ground; when its rider then sneaks,
     * should come down, stop flying and stand.
     *
     * <p>Method under test: {@link ShellMotion#travel}
     *
     * <p>Morph Movement spec §2.1, §2.2.
     */
    static void aBeeTakesOffAndLands(GameTestHelper helper) {
        // Arrange
        ShellMotionTestSupport.floor(helper, 3);
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.BEE);
        shell.setNoGravity(false);
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        ShellMotion.State state = ShellMotion.stateOf(shell);
        int[] tick = {-3}; // a few ticks to stand
        boolean[] sneak = {false};
        double[] height = new double[1];

        // Act
        BoundVexTestSupport.everyTick(
                helper, () -> doubleJump(rider, tick[0]++, () -> rider.setShiftKeyDown(sneak[0])));

        // Assert
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(state.flight.flying(), "the bee flies"))
                .thenExecuteAfter(8, () -> height[0] = shell.getY())
                .thenExecuteAfter(5, () -> {
                    helper.assertTrue(state.flight.flying(), "it still flies");
                    helper.assertTrue(Math.abs(shell.getY() - height[0]) < 0.01, "and hovers, got " + shell.getY());
                    sneak[0] = true;
                })
                .thenWaitUntil(() -> helper.assertFalse(state.flight.flying(), "it lands"))
                .thenExecute(() -> helper.assertTrue(shell.onGround(), "on the ground"))
                .thenSucceed();
    }

    /**
     * When a flying bee gets a second double-jump, should stop flying and fall.
     *
     * <p>Method under test: {@link ShellMotion#travel}
     *
     * <p>Morph Movement spec §2.2.
     */
    static void aSecondDoubleJumpDropsIt(GameTestHelper helper) {
        // Arrange
        Mob shell = flying(helper, new Kind("minecraft:bee", () -> EntityTypes.BEE), true);
        shell.setNoGravity(false);
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        double start = shell.getY();
        int[] tick = {-3}; // a few ticks, so that the bee flies first

        // Act
        BoundVexTestSupport.everyTick(helper, () -> doubleJump(rider, tick[0]++, () -> {}));

        // Assert
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertFalse(
                        ShellMotion.stateOf(shell).flight.flying(), "the second double-jump ends the flight"))
                .thenWaitUntil(() -> helper.assertTrue(shell.getY() < start - 1.0, "and the bee falls"))
                .thenSucceed();
    }

    /**
     * When a vex shell flies at a stone wall, should stop in front of it: its own tick turns collision off, and the
     * server would refuse a move into a block.
     *
     * <p>Method under test: {@link ShellMotion#glide}
     *
     * <p>Morph Movement spec §2.9, §11.3.
     */
    static void aVexStopsAtAWall(GameTestHelper helper) {
        // Arrange
        int y = (int) MorphTestSupport.HANG.y;
        for (int x = -1; x <= 3; x++) {
            for (int dy = -1; dy <= 2; dy++) {
                helper.setBlock(new BlockPos(x, y + dy, 5), Blocks.STONE);
            }
        }
        double wall = helper.absoluteVec(new Vec3(0.0, 0.0, 5.0)).z;
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.VEX);
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        rider.setYRot(0.0F);

        // Act
        ShellMotionTestSupport.hold(helper, rider, 0.0F, 1.0F, false, false);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(15, () -> {
                    double front = shell.getBoundingBox().maxZ;
                    helper.assertTrue(front <= wall + 0.01, "the vex is in front of the wall, got " + (front - wall));
                    helper.assertTrue(front > wall - 0.5, "and flew up to it, got " + (front - wall));
                })
                .thenSucceed();
    }

    /**
     * When a player becomes a bat, should the bat shell be awake after a tick: a new bat rests, and a resting bat cannot
     * move.
     *
     * <p>Method under test: {@link Shells#onShellTick}
     *
     * <p>Morph Movement spec §11.3.
     */
    static void aRealBatShellWakes(GameTestHelper helper) {
        // Arrange
        ServerPlayer rider = MorphTestSupport.morpher(helper);

        // Act
        Mob shell = MorphTestSupport.morphed(helper, rider, new MorphEntry(EntityTypes.BAT, new CompoundTag()));

        // Assert
        helper.startSequence()
                .thenExecuteAfter(
                        2, () -> helper.assertFalse(((Bat) shell).isResting(), "the bat shell is awake"))
                .thenSucceed();
    }

    /**
     * When the server has counted a fall of 30 blocks on a wither shell (it adds every way down and no way up) and the
     * player changes back a tick later, should the player have fallen nothing; a cow shell keeps its fall.
     *
     * <p>Method under test: {@link Shells#onShellTick}
     *
     * <p>Morph Movement spec §2.7, §11.5.
     */
    static void sinkingIsNoFall(GameTestHelper helper) {
        // Arrange
        Mob wither = MorphTestSupport.shell(helper, EntityTypes.WITHER);
        ServerPlayer flyer = MorphTestSupport.rider(helper, wither);
        Mob cow = MorphTestSupport.shell(helper, EntityTypes.COW);
        ServerPlayer walker = MorphTestSupport.rider(helper, cow);

        // Act
        wither.fallDistance = 30.0;
        cow.fallDistance = 30.0;

        // Assert
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    MorphTestSupport.forget(flyer);
                    MorphTestSupport.forget(walker);
                    Shells.release(flyer);
                    Shells.release(walker);
                    helper.assertTrue(flyer.fallDistance < 1.0, "no fall for the flyer, got " + flyer.fallDistance);
                    helper.assertTrue(walker.fallDistance > 29.0, "a fall for the cow, got " + walker.fallDistance);
                })
                .thenSucceed();
    }

    /**
     * When a vex, bound vex or dragon shell (Minecraft's list of kinds that take no fall damage leaves these out) lands
     * after 30 blocks, should neither it nor its rider be hurt.
     *
     * <p>Method under test: {@link ShellMotion#onFall}
     *
     * <p>Morph Movement spec §2.7, §11.5.
     */
    static void aFlyingKindTakesNoFallDamage(GameTestHelper helper, Kind kind) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, kind.type().get());
        ServerPlayer rider = MorphTestSupport.rider(helper, shell);
        float health = rider.getHealth();

        // Act
        boolean hurt = shell.causeFallDamage(
                30.0, 1.0F, helper.getLevel().damageSources().fall());

        // Assert
        helper.assertFalse(hurt, "the fall hurts nothing");
        helper.assertValueEqual(rider.getHealth(), health, "the rider's health");
        helper.succeed();
    }

    /**
     * When an allay shell is pushed west while its rider holds no key, should move west and then come to rest.
     *
     * <p>Method under test: {@link ShellMotion#onTickStart}
     *
     * <p>Morph Movement spec §11.2, §11.3.
     */
    static void aPushMovesItAndFades(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.ALLAY);
        MorphTestSupport.simRider(helper, shell);
        double start = shell.getX();

        // Act and assert
        helper.startSequence()
                .thenExecuteAfter(3, () -> shell.addDeltaMovement(new Vec3(-0.4, 0.0, 0.0)))
                .thenExecuteAfter(
                        3, () -> helper.assertTrue(shell.getX() < start - 0.8, "pushed west, got " + shell.getX()))
                .thenExecuteAfter(
                        60,
                        () -> helper.assertTrue(
                                shell.getDeltaMovement().length() < 0.01, "and at rest, got " + shell.getDeltaMovement()))
                .thenSucceed();
    }

    /**
     * When a bat shell and its rider have Levitation (or Slow Falling) and the rider holds no key for ten ticks, should
     * the shell stay where it is: neither effect does anything to a flying shell.
     *
     * <p>Method under test: {@link ShellMotion#travel}
     *
     * <p>Morph Movement spec §2.7.
     */
    static void anEffectChangesNothing(GameTestHelper helper, Holder<MobEffect> effect) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.BAT);
        shell.setNoGravity(false);
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        Vec3 start = shell.position();

        // Act
        shell.addEffect(new MobEffectInstance(effect, 200));
        rider.addEffect(new MobEffectInstance(effect, 200));

        // Assert
        helper.startSequence()
                .thenExecuteAfter(10, () -> {
                    double moved = shell.position().distanceTo(start);
                    helper.assertTrue(moved < 0.01, "the shell stays, moved " + moved);
                })
                .thenSucceed();
    }

    /**
     * When a bee shell that has just been made stands in the air, should it not be flying: a player who finishes a
     * change in a walker-flyer in the air falls until the second press of jump.
     *
     * <p>Method under test: {@link ShellMotion#travel}
     *
     * <p>Morph Movement spec §15.
     */
    static void aNewBeeShellInTheAirIsNotFlying(GameTestHelper helper) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.BEE);
        shell.setNoGravity(false);
        MorphTestSupport.simRider(helper, shell);
        double start = shell.getY();

        // Act: no key is held

        // Assert
        helper.startSequence()
                .thenExecuteAfter(5, () -> {
                    helper.assertFalse(ShellMotion.stateOf(shell).flight.flying(), "the bee does not fly");
                    helper.assertTrue(shell.getY() < start - 0.1, "and it falls, got " + (start - shell.getY()));
                })
                .thenSucceed();
    }
}
```

Register `ShellFlyingGameTests.registerAll();` in `SpellcraftGameTests` after `ShellDragonGameTests.registerAll();`.

In `ShellSetupGameTests`, delete the three registrations `a_ghast_shell_has_no_gravity`, `a_phantom_shell_has_no_gravity`,
`an_allay_shell_has_no_gravity` and the method `aFloatingShellHasNoGravity`: the flag goes (Step 5).

- [x] **Step 2: Run to see it fail**

Run: `./gradlew compileJava`
Expected: FAILS with `cannot find symbol ... ShellMotion`.

- [x] **Step 3: Find out whether knockback reaches a real rider's shell (spec §11.7)**

Read, in `build/mc-src`, `Entity.hurtMarked` and where `LivingEntity.hurtServer` sets it, `ServerEntity.sendChanges` (when
it sends a `ClientboundSetEntityMotionPacket` for a ridden entity, and whether it sends one to the rider's own connection),
`LivingEntity.travelRidden` and the server's copy of a ridden shell's velocity (it is set to zero each tick), and how a
client applies the packet (`lerpMotion`). Then create `docs/api-notes.md` section 37, "Morph Movement (2026-12-29)", with its
first subsection "Knockback of a real rider's shell": the order of the hit, the tick and the packet, with file and line
numbers, and a one-sentence answer: does a hit's velocity reach the game that simulates the shell, or is it lost today?
Task 8 adds the rest of section 37 and copies the answer into the playtest item.

The answer does not change this plan's code: `onTickStart` also serves the nautilus' dash and the test server's simulated
riders. If the answer is "lost today", say so in section 37 and leave knockback out of the spec's promises.

- [x] **Step 4: Write `FlyingStyles`, the attachment and `ShellMotion`**

`src/main/java/io/github/willrieske/spellcraft/morph/FlyingStyles.java`:

```java
package io.github.willrieske.spellcraft.morph;

import io.github.willrieske.spellcraft.spell.rules.MorphMotion.Style;
import java.util.function.Function;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;

/**
 * The flying style of each kind. Only the side that simulates a shell asks, which is the rider's own game, so the style is
 * that player's client setting and no packet carries it. Common code cannot name the client's class: the client puts its
 * answer in here. Morph Movement spec §3.1, §11.4.
 */
public final class FlyingStyles {
    private static volatile Function<EntityType<?>, Style> source = kind -> Style.LEVEL;

    private FlyingStyles() {}

    /**
     * Sets who answers. Called once, by the client's entry point.
     *
     * @param styles the style of a kind
     */
    public static void useSource(Function<EntityType<?>, Style> styles) {
        source = styles;
    }

    /**
     * The style a shell flies in.
     *
     * @param shell the shell
     * @param state its motion state, whose own style wins (a test's)
     * @return the style
     */
    static Style of(Mob shell, ShellMotion.State state) {
        return state.style != null ? state.style : source.apply(shell.getType());
    }
}
```

In `MorphAttachments`, before the private constructor:

```java
    /**
     * How a flying or swimming shell moves right now: whether it flies, its velocity, the double-jump's timer. It exists
     * only on the side that simulates the shell; never saved, never synced. An attachment and not a static map, because in
     * singleplayer the client and the server share static fields. Morph Movement spec §10, §11.4.
     */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<ShellMotion.State>> SHELL_MOTION =
            ATTACHMENT_TYPES.register(
                    "shell_motion",
                    () -> AttachmentType.builder(() -> new ShellMotion.State()).build());
```

`src/main/java/io/github/willrieske/spellcraft/morph/ShellMotion.java`:

```java
package io.github.willrieske.spellcraft.morph;

import io.github.willrieske.spellcraft.Spellcraft;
import io.github.willrieske.spellcraft.spell.rules.MorphMotion;
import io.github.willrieske.spellcraft.spell.rules.MorphMotion.Flight;
import io.github.willrieske.spellcraft.spell.rules.MorphMotion.Keys;
import io.github.willrieske.spellcraft.spell.rules.MorphMotion.Style;
import io.github.willrieske.spellcraft.spell.rules.MorphMotion.Velocity;
import io.github.willrieske.spellcraft.spell.rules.MorphMovement;
import java.util.Optional;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Moves the shells of the kinds in {@link MorphMovement} in place of vanilla's {@code travel}. The velocity has two parts:
 * the steered one eases toward what the keys ask for, the push (a hit, a dash) dies down. Kinds change their own velocity
 * around {@code travel} (a squid, a bat, a parrot, a blaze, a wither, a dolphin on land), so the velocity is kept here and
 * never read back from the entity. Morph Movement spec §11.
 */
@EventBusSubscriber(modid = Spellcraft.MODID)
public final class ShellMotion {
    private static final double TICKS_PER_SECOND = 20.0;

    /** The share of its flying speed that a shell keeps in water. */
    private static final double FLYING_IN_WATER = 0.5;

    /** How much shorter than asked a step along one axis must be to count as blocked. */
    private static final double BLOCKED = 1.0E-5;

    /** What a shell is doing. Public because the GameTests read it. */
    public enum Mode {
        /** Vanilla's own movement. */
        WALK,
        /** In the air by its own power. */
        FLY
    }

    /** A shell's motion on the side that simulates it. Mutable: it changes every tick. */
    public static final class State {
        /** Whether a walker-flyer flies, and the double-jump's timer. */
        public Flight flight = Flight.GROUNDED;

        /** The part of the velocity the keys steer. */
        Velocity steered = Velocity.ZERO;

        /** The part of the velocity that hits and dashes gave. */
        Velocity push = Velocity.ZERO;

        /** What the shell did on its last tick. Public because the GameTests read it. */
        public Mode mode = Mode.WALK;

        /** Whether the shell stood on the ground at the end of its last own move. */
        boolean grounded;

        /** The entity's velocity at the end of its last tick, or null when vanilla moves it. */
        @Nullable Vec3 recorded;

        /** A style that wins over the player's setting, for tests, or null. */
        public @Nullable Style style;

        /** The dragon's wing beat, client only. */
        float flap;

        /** Where the server saw the shell on its last tick, or null. */
        @Nullable Vec3 seenAt;
    }

    private ShellMotion() {}

    /**
     * The motion state of a shell.
     *
     * @param shell the shell
     * @return its state, made when it is first asked for
     */
    public static State stateOf(Mob shell) {
        return shell.getData(MorphAttachments.SHELL_MOTION);
    }

    /**
     * The movement of a shell's kind.
     *
     * @param entity any entity
     * @return its row of the table, or empty if it is no shell or its kind only walks
     */
    public static Optional<MorphMovement> movementOf(Entity entity) {
        return Shells.isShell(entity)
                ? MorphMovement.of(EntityType.getKey(entity.getType()).toString())
                : Optional.empty();
    }

    /**
     * Whether {@code entity} is a shell of a kind that flies, in the air or not.
     *
     * @param entity any entity
     * @return whether it can fly
     */
    public static boolean flies(Entity entity) {
        return movementOf(entity).filter(MorphMovement::flies).isPresent();
    }

    /**
     * The rider's keys as the simulating side knows them.
     *
     * @param rider the rider
     * @return its keys
     */
    static Keys keysOf(Player rider) {
        return new Keys(rider.xxa, rider.zza, rider.isJumping(), rider.isShiftKeyDown());
    }

    /**
     * A speed of the table in blocks a tick, changed by what changes the shell's movement speed (Speed, Slowness).
     *
     * @param shell the shell
     * @param perSecond the table's speed
     * @return blocks a tick
     */
    static double speed(LivingEntity shell, double perSecond) {
        return perSecond / TICKS_PER_SECOND * speedFactor(shell);
    }

    /** The movement-speed attribute's value over its base value. */
    static double speedFactor(LivingEntity shell) {
        double base = shell.getAttributeBaseValue(Attributes.MOVEMENT_SPEED);
        return base > 0.0 ? shell.getAttributeValue(Attributes.MOVEMENT_SPEED) / base : 1.0;
    }

    /**
     * Moves a shell for one tick if it flies. Called by {@code ShellSteeringMixin} in place of vanilla's {@code travel},
     * only on the side that simulates the shell.
     *
     * @param vehicle the ridden mob
     * @return true if it was moved, false to let vanilla move it
     */
    public static boolean travel(LivingEntity vehicle) {
        Player rider = Shells.riderOf(vehicle);
        MorphMovement kind = movementOf(vehicle).orElse(null);
        if (rider == null || kind == null || !(vehicle instanceof Mob shell)) {
            return false;
        }
        State state = stateOf(shell);
        Keys keys = keysOf(rider);
        if (kind.type() == MorphMovement.Type.WALKER_FLYER) {
            state.flight = state.flight.tick(keys.jump());
        }
        enter(shell, state, modeOf(rider, kind, state));
        switch (state.mode) {
            case WALK -> {
                return false;
            }
            case FLY -> fly(shell, rider, kind, state, keys);
        }
        return true;
    }

    private static Mode modeOf(Player rider, MorphMovement kind, State state) {
        if (rider.isSleeping()) {
            return Mode.WALK; // ShellLife lays the shell down
        }
        return switch (kind.type()) {
            case ALWAYS_FLYER -> Mode.FLY;
            case WALKER_FLYER -> state.flight.flying() ? Mode.FLY : Mode.WALK;
            case SWIMMER -> Mode.WALK;
        };
    }

    /** Starts a new mode: a shell that vanilla moved goes on with the velocity it has. */
    private static void enter(Mob shell, State state, Mode mode) {
        if (state.mode == mode) {
            return;
        }
        if (state.mode == Mode.WALK) {
            state.steered = of(shell.getDeltaMovement());
            state.push = Velocity.ZERO;
        }
        state.grounded = shell.onGround();
        state.mode = mode;
    }

    private static void fly(Mob shell, Player rider, MorphMovement kind, State state, Keys keys) {
        double speed = speed(shell, kind.air()) * (shell.isInWater() ? FLYING_IN_WATER : 1.0);
        Velocity wanted =
                MorphMotion.wanted(keys, rider.getYRot(), rider.getXRot(), FlyingStyles.of(shell, state), speed);
        glide(shell, state, wanted);
        if (shell.onGround()) {
            state.flight = state.flight.landed(); // a move down is the only one that reports the ground
        }
    }

    /**
     * One tick without gravity: eases toward {@code wanted}, moves by that plus the push, and lets the push die down.
     *
     * @param shell the shell
     * @param state its state
     * @param wanted the velocity the keys ask for
     */
    static void glide(Mob shell, State state, Velocity wanted) {
        state.steered = MorphMotion.ease(state.steered, wanted);
        go(shell, state);
        state.push = MorphMotion.fade(state.push);
        shell.resetFallDistance();
    }

    /**
     * Moves the shell by its velocity, with collision (a vex and a dragon have none of their own, and the server refuses a
     * vehicle's move into a block), and drops the parts of the velocity that a block stopped.
     */
    private static void go(Mob shell, State state) {
        Vec3 step = to(state.steered.plus(state.push));
        Vec3 before = shell.position();
        boolean ghost = shell.noPhysics;
        shell.noPhysics = false;
        try {
            shell.setDeltaMovement(step);
            shell.move(MoverType.SELF, step);
        } finally {
            shell.noPhysics = ghost;
        }
        Vec3 went = shell.position().subtract(before);
        boolean stopX = shell.horizontalCollision && Math.abs(went.x - step.x) > BLOCKED;
        boolean stopZ = shell.horizontalCollision && Math.abs(went.z - step.z) > BLOCKED;
        boolean stopY = shell.verticalCollision;
        state.steered = state.steered.blocked(stopX, stopY, stopZ);
        state.push = state.push.blocked(stopX, stopY, stopZ);
        state.grounded = shell.onGround();
        shell.setDeltaMovement(to(state.steered.plus(state.push)));
    }

    static Velocity of(Vec3 vector) {
        return new Velocity(vector.x, vector.y, vector.z);
    }

    static Vec3 to(Velocity velocity) {
        return new Vec3(velocity.x(), velocity.y(), velocity.z());
    }

    /**
     * Whether a shell takes its rider's jump key as a jump. Not while it is moved here: jump then means "rise", and
     * vanilla would add its own jump to it. Morph Movement spec §11.1.
     *
     * @param shell the shell
     * @param rider the rider
     * @return whether vanilla may see the key
     */
    static boolean takesJumpKey(LivingEntity shell, Player rider) {
        if (!(shell instanceof Mob mob) || rider.isSleeping()) {
            return true;
        }
        return movementOf(mob)
                .map(kind -> modeOf(rider, kind, stateOf(mob)) == Mode.WALK)
                .orElse(true);
    }

    /**
     * Finds what changed a shell's velocity between two of its ticks: that is a push. A velocity of exactly zero is no
     * push: the server's copy of a ridden shell always has it, and sends it after a hit.
     *
     * @param event a tick about to run for any entity
     */
    @SubscribeEvent
    public static void onTickStart(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof Mob shell) || !Shells.isShell(shell)) {
            return;
        }
        State state = shell.getExistingData(MorphAttachments.SHELL_MOTION).orElse(null);
        if (state == null || state.recorded == null) {
            return;
        }
        Vec3 now = shell.getDeltaMovement();
        if (!now.equals(state.recorded) && !now.equals(Vec3.ZERO)) {
            state.push = state.push.plus(of(now.subtract(state.recorded)));
        }
        state.recorded = null;
    }

    /**
     * Undoes what a kind did to its own velocity and facing after {@code travel} (a squid, a bat, a parrot, a dolphin on
     * land), and records the velocity for {@link #onTickStart}. The facing is set only on the side that simulates the
     * shell. The server of a real rider turns the shell in {@code travelRidden}, through {@code tickRidden}.
     *
     * @param event the end of any entity's tick
     */
    @SubscribeEvent
    public static void onTickEnd(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Mob shell) || shell instanceof EnderDragon) {
            return;
        }
        Player rider = Shells.riderOf(shell);
        if (rider == null || movementOf(shell).isEmpty()) {
            return;
        }
        State state = stateOf(shell);
        if (shell.canSimulateMovement() && state.mode != Mode.WALK) {
            Shells.turnToRider(shell, rider);
            Vec3 velocity = to(state.steered.plus(state.push));
            shell.setDeltaMovement(velocity);
            state.recorded = velocity;
        }
    }

    /**
     * A shell of a kind that flies takes no fall damage, nor does its rider (the event comes before the rider gets a
     * share). Morph Movement spec §2.7, §11.5.
     *
     * @param event a landing of any living entity
     */
    @SubscribeEvent
    public static void onFall(LivingFallEvent event) {
        if (flies(event.getEntity())) {
            event.setCanceled(true);
        }
    }
}
```

- [x] **Step 5: Hook it in**

`ShellSteeringMixin`, a fourth handler (add the import of `ShellMotion`):

```java
    /**
     * A shell that flies or swims is moved by {@link ShellMotion}, not by its kind's {@code travel}. Morph Movement spec
     * §11.1.
     *
     * @param vehicle the ridden mob
     * @param riddenInput the input chosen above
     * @param original the original call
     */
    @WrapOperation(
            method = "travelRidden",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/LivingEntity;travel(Lnet/minecraft/world/phys/Vec3;)V"),
            require = 1)
    @SuppressWarnings("UnusedMethod") // invoked by Mixin at runtime, not by Java code
    private void spellcraft$shellTravel(LivingEntity vehicle, Vec3 riddenInput, Operation<Void> original) {
        if (!ShellMotion.travel(vehicle)) {
            original.call(vehicle, riddenInput);
        }
    }
```

Change that class's comment: "asks the vehicle three things" stays, add "and then moves it with {@code travel}", and "wraps the three
calls" becomes "wraps the four calls".

`Shells.turnToRider`: replace its last line with

```java
        shell.setJumping(rider.isJumping() && ShellMotion.takesJumpKey(shell, rider));
```

`Shells.onShellTick`: replace the body with

```java
        Entity entity = event.getEntity();
        if (entity.level().isClientSide() || !isShell(entity)) {
            return;
        }
        if (riderOf(entity) == null) {
            entity.discard();
            event.setCanceled(true);
            return;
        }
        if (entity instanceof EnderDragon dragon && (!dragon.isNoAi() || !dragon.isNoGravity())) {
            applyDragonFlags(dragon);
        } else if (entity instanceof Bat bat && bat.isResting()) {
            // A new bat rests, a resting bat cannot move, and only its brain would wake it.
            bat.setResting(false);
        }
        if (ShellMotion.flies(entity)) {
            // The server adds every way down to the fall and takes no way up off, and release hands it to the player.
            entity.resetFallDistance();
        }
```

and add to its Javadoc: "Also wakes a bat shell and forgets the fall of a shell that can fly (Morph Movement spec §11.3, §11.5)."
Add `import net.minecraft.world.entity.ambient.Bat;` to `Shells.java`, between the imports of `Attributes` and `AbstractHorse`.

`Shells.apply`: delete the `else if (floatsAlways(shell))` branch, the method `floatsAlways` and the three imports it used. In
the Javadoc, the sentence that runs from "An ender dragon shell also gets" to "Special kinds)" (a line break and " * " split
the words ", and a ghast, phantom or allay shell the no-gravity flag", so a search for them finds nothing) becomes: "An ender
dragon shell also gets the no-AI and no-gravity flags (Morph spec §14, Special kinds)."

`src/main/java/io/github/willrieske/spellcraft/mixin/ShellFloatingMixin.java`:

```java
package io.github.willrieske.spellcraft.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.willrieske.spellcraft.morph.ShellMotion;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Keeps a server that forbids flying from kicking the rider of a shell that can fly. {@code handleMoveVehicle} counts the
 * ticks a vehicle floats unless the vehicle says it is a flying one, which only a grown happy ghast does; no event sits
 * between that check and the kick. The no-gravity flag would serve too, but a bee or a blaze needs gravity when it walks.
 * {@code require = 1}. Morph Movement spec §2.8, §11.5.
 */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class ShellFloatingMixin {
    /**
     * A shell of a kind that flies is a flying vehicle.
     *
     * @param vehicle the vehicle that moved
     * @param original vanilla's answer
     * @return whether it may float
     */
    @WrapOperation(
            method = "handleMoveVehicle",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;isFlyingVehicle()Z"),
            require = 1)
    @SuppressWarnings("UnusedMethod") // invoked by Mixin at runtime, not by Java code
    private boolean spellcraft$shellsMayFloat(Entity vehicle, Operation<Boolean> original) {
        return ShellMotion.flies(vehicle) || original.call(vehicle);
    }
}
```

Add `"ShellFloatingMixin"` to `spellcraft.mixins.json` after `"ShellDispenserMixin"`.

- [x] **Step 6: Run the tests**

Run: `./gradlew spotlessApply build`
Expected: BUILD SUCCESSFUL.

Run: `./gradlew runGameTestServer "-PgameTestClasses=ShellFlyingGameTests,ShellSetupGameTests,ShellSteeringGameTests,ShellDamageGameTests,ShellLifeGameTests,ShellDragonGameTests,ShellSurvivalGameTests,ShellTravelGameTests,ShellControllerGameTests"`
Expected: "All N required tests passed". If a kind misses its speed, find what changed its velocity (spec §11.3) and fix it in
`ShellMotion`; do not widen `SPEED_ERROR`.

- [x] **Step 7: Commit**

```bash
git add src/main docs/api-notes.md
```

```bash
git commit -m "feat(morph): fly as a bee, bat, ghast, phantom and the other flying mobs" -- src/main docs/api-notes.md
```

> **As built (`1486140`):** diverged — the test methods that take the private record Kind are private, and three tests were added (a hit's velocity, a zero velocity, the bee's jump key); reason: Error Prone's ExposedPrivateType, and review round 1. The controller ruled that onTickStart keeps the difference for an absolute velocity packet, as vanilla does for a ridden vehicle.

---

### Task 3: The dragon

**Files:**

- Create: `src/main/java/io/github/willrieske/spellcraft/morph/DragonFlight.java`, `src/main/java/io/github/willrieske/spellcraft/morph/DragonBreaking.java`, `src/main/java/io/github/willrieske/spellcraft/gametest/DragonBreakingGameTests.java`
- Modify: `src/main/java/io/github/willrieske/spellcraft/morph/Shells.java` (the dragon code moves out), `src/main/java/io/github/willrieske/spellcraft/morph/MorphRoom.java` (`mayBreak`),
  `src/main/java/io/github/willrieske/spellcraft/gametest/ShellDragonGameTests.java`, `src/main/java/io/github/willrieske/spellcraft/gametest/SpellcraftGameTests.java`,
  `src/main/java/io/github/willrieske/spellcraft/gametest/MorphTestSupport.java` (`griefingOff`), `src/main/java/io/github/willrieske/spellcraft/gametest/MorphChangeGameTests.java`,
  `src/main/java/io/github/willrieske/spellcraft/gametest/ShellSteeringGameTests.java` (a comment), `docs/api-notes.md` (the name `DragonFlight.onTick`)

**Interfaces:**

- Consumes: `ShellMotion.stateOf`, `glide`, `speed`, `keysOf`, `movementOf`, `FlyingStyles.of`; `MorphMotion.wanted`, `reach`.
- Produces: `DragonFlight.applyFlags(EnderDragon)`, `DragonFlight.onTick(EntityTickEvent.Post)`;
  `DragonBreaking.breakAhead(ServerLevel, EnderDragon, ServerPlayer)`.

- [x] **Step 1: Write the failing GameTests**

`src/main/java/io/github/willrieske/spellcraft/gametest/DragonBreakingGameTests.java`. Each test flies a dragon with a server-simulated rider, so one server both collides as
the client does and breaks as the server does. The rider's keys are set twice: `zza` steers, `setLastClientInput` is what the
server reads.

```java
package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.morph.DragonBreaking;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.PositionAndRotation;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ServerboundMoveVehiclePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.Vec3;

/** What a dragon shell breaks and what it leaves (Morph Movement spec §4, §12). */
final class DragonBreakingGameTests {
    /** The batch of the test that turns mob griefing off: a game rule is global. */
    private static final String NO_GRIEFING = "dragon_no_griefing";

    /** The nearest whole block south of the dragon's box (8 wide on each side of x and z 1.5). */
    private static final int AHEAD = 10;

    private static final int FEET = (int) MorphTestSupport.HANG.y;

    private static final Input FORWARD = new Input(true, false, false, false, false, false, false);
    private static final Input BACK = new Input(false, true, false, false, false, false, false);
    private static final Input JUMP = new Input(false, false, false, false, true, false, false);

    private DragonBreakingGameTests() {}

    /** Registers every breaking test; {@code SpellcraftGameTests} calls it once. */
    static void registerAll() {
        add(SHARED, "flies_through_a_wall", DragonBreakingGameTests::fliesThroughAWall);
        add(SHARED, "stops_at_obsidian", DragonBreakingGameTests::stopsAtObsidian);
        add(
                SHARED,
                "the_server_accepts_a_real_riders_moves_through_a_wall",
                DragonBreakingGameTests::theServerAcceptsARealRidersMovesThroughAWall);
        add(SHARED, "breaks_nothing_without_a_key", DragonBreakingGameTests::breaksNothingWithoutAKey);
        add(SHARED, "breaks_nothing_in_adventure_mode", DragonBreakingGameTests::breaksNothingInAdventureMode);
        add(SHARED, "breaks_nothing_during_a_change", DragonBreakingGameTests::breaksNothingDuringAChange);
        add(SHARED, "leaves_a_liquid", DragonBreakingGameTests::leavesALiquid);
        add(SHARED, "leaves_what_is_below_its_feet", DragonBreakingGameTests::leavesWhatIsBelowItsFeet);
        add(SHARED, "breaks_the_ceiling_when_it_rises", DragonBreakingGameTests::breaksTheCeilingWhenItRises);
        add(SHARED, "breaks_the_edge_on_a_climb", h -> breaksTheEdge(h, FORWARD, -30.0F, 1));
        add(SHARED, "breaks_the_edge_on_a_climb_backward", h -> breaksTheEdge(h, BACK, 30.0F, -1));
        add(SHARED, "drops_nothing", DragonBreakingGameTests::dropsNothing);
        add(NO_GRIEFING, "breaks_nothing_with_griefing_off", DragonBreakingGameTests::breaksNothingWithGriefingOff);
    }

    private static void add(String environment, String name, Consumer<GameTestHelper> body) {
        FangGameTests.addPadded(environment, "dragon_breaking_" + name, body);
    }

    /** One block, at a place relative to the test's structure. */
    private static BlockPos put(GameTestHelper helper, int x, int y, int z, Block block) {
        BlockPos pos = new BlockPos(x, y, z);
        helper.setBlock(pos, block);
        return pos;
    }

    private static EnderDragon dragon(GameTestHelper helper) {
        return MorphTestSupport.shell(helper, EntityTypes.ENDER_DRAGON);
    }

    /** A real (client authoritative) rider: the server moves nothing, so only the breaking is seen. */
    private static ServerPlayer rider(GameTestHelper helper, EnderDragon dragon, Input input, float pitch) {
        ServerPlayer rider = MorphTestSupport.rider(helper, dragon);
        rider.setYRot(0.0F);
        rider.setXRot(pitch);
        rider.setLastClientInput(input);
        return rider;
    }

    /**
     * When a dragon shell flies south at a stone wall three blocks thick, should be at least one block into the wall's
     * place, with the blocks in its way gone.
     *
     * <p>Method under test: {@link DragonBreaking#breakAhead}, with the collision of {@code DragonFlight}
     *
     * <p>Morph Movement spec §4.2, §12.4.
     */
    static void fliesThroughAWall(GameTestHelper helper) {
        // Arrange
        for (int x = -2; x <= 5; x++) {
            for (int y = FEET; y <= FEET + 3; y++) {
                for (int z = AHEAD; z <= AHEAD + 2; z++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
                }
            }
        }
        double wall = helper.absoluteVec(new Vec3(0.0, 0.0, AHEAD)).z;
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = MorphTestSupport.simRider(helper, dragon);
        rider.setYRot(0.0F);
        rider.setLastClientInput(FORWARD);

        // Act: until the box is a block into the wall's place, then the keys are let go
        boolean[] go = {true};
        BoundVexTestSupport.everyTick(helper, () -> rider.zza = go[0] ? 1.0F : 0.0F);

        // Assert
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        dragon.getBoundingBox().maxZ > wall + 1.0,
                        "the dragon is in the wall's place, got " + (dragon.getBoundingBox().maxZ - wall)))
                .thenExecute(() -> {
                    go[0] = false;
                    rider.setLastClientInput(Input.EMPTY);
                    helper.assertBlockPresent(Blocks.AIR, new BlockPos(1, FEET + 1, AHEAD));
                    helper.assertBlockPresent(Blocks.AIR, new BlockPos(1, FEET + 1, AHEAD + 2));
                })
                .thenSucceed();
    }

    /**
     * Confirms the teleport that placing a mock player queued, as a client does with an accept-teleportation packet: the
     * server ignores a vehicle's move while a teleport of the player is unconfirmed. The last position packet in the
     * outbound buffer holds the id of the pending one; a packet with another id does nothing.
     */
    private static void confirmTeleport(ServerPlayer rider) {
        List<Object> sent = GameTestSupport.drainOutbound(rider);
        for (int i = sent.size() - 1; i >= 0; i--) {
            if (sent.get(i) instanceof ClientboundPlayerPositionPacket position) {
                Vec3 at = rider.position();
                rider.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(
                        position.id(), at.x, at.y, at.z, rider.getYRot(), rider.getXRot()));
                return;
            }
        }
    }

    /**
     * When a real rider's client sends a vehicle-move packet each tick that moves the dragon 0.7 blocks south, at a stone
     * wall three blocks thick, should the server accept all nine moves (the dragon is where each packet said), and the
     * dragon end at least 5 blocks south of its start, with the middle of the wall gone. This is the proof of Morph
     * Movement spec §12.4: the server's check of a vehicle's move refuses a move into a block that was not there before,
     * so the blocks must go before the dragon arrives. How it feels is for the playtest.
     *
     * <p>Method under test: {@link DragonBreaking#breakAhead}, with {@code ServerGamePacketListenerImpl.handleMoveVehicle}
     *
     * <p>Morph Movement spec §12.4.
     */
    static void theServerAcceptsARealRidersMovesThroughAWall(GameTestHelper helper) {
        // Arrange: handleMoveVehicle reads a mock player's packet only when (1) the client is loaded (MockPlayers does
        // that), (2) no teleport of the player is unconfirmed (confirmTeleport), and (3) the connection has ticked, which
        // makes it remember the vehicle and where it stood (no network tick does that for a mock: the test plays it).
        for (int x = -2; x <= 5; x++) {
            for (int y = FEET; y <= FEET + 3; y++) {
                for (int z = AHEAD; z <= AHEAD + 2; z++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
                }
            }
        }
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = rider(helper, dragon, FORWARD, 0.0F);
        confirmTeleport(rider);
        Vec3[] start = new Vec3[1];

        // Act: each tick the test plays the client
        // Assert: the dragon is where the packet said
        helper.startSequence()
                .thenExecuteAfter(3, () -> start[0] = dragon.position())
                .thenExecuteFor(9, () -> {
                    rider.connection.tick();
                    Vec3 target = dragon.position().add(0.0, 0.0, 0.7);
                    rider.connection.handleMoveVehicle(new ServerboundMoveVehiclePacket(
                            PositionAndRotation.of(target, dragon.getYRot(), dragon.getXRot()), false));
                    helper.assertTrue(
                            dragon.position().distanceTo(target) < 0.01,
                            "the server accepted the move to " + target + ", the dragon is at " + dragon.position());
                })
                .thenExecute(() -> {
                    helper.assertTrue(
                            dragon.getZ() >= start[0].z + 5.0, "it is at least 5 blocks south, got " + dragon.getZ());
                    helper.assertBlockPresent(Blocks.AIR, new BlockPos(1, FEET + 1, AHEAD + 1));
                    helper.assertBlockPresent(Blocks.AIR, new BlockPos(1, FEET + 2, AHEAD + 2));
                })
                .thenSucceed();
    }

    /**
     * When a dragon shell flies at a wall of obsidian, should stop in front of it and leave it.
     *
     * <p>Method under test: {@link DragonBreaking#breakAhead}
     *
     * <p>Morph Movement spec §4.4, §4.5.
     */
    static void stopsAtObsidian(GameTestHelper helper) {
        // Arrange
        BlockPos block = put(helper, 1, FEET + 4, AHEAD + 1, Blocks.OBSIDIAN);
        double wall = helper.absoluteVec(new Vec3(0.0, 0.0, AHEAD + 1)).z;
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = MorphTestSupport.simRider(helper, dragon);
        rider.setYRot(0.0F);
        rider.setLastClientInput(FORWARD);

        // Act
        BoundVexTestSupport.everyTick(helper, () -> rider.zza = 1.0F);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(20, () -> {
                    helper.assertBlockPresent(Blocks.OBSIDIAN, block);
                    double front = dragon.getBoundingBox().maxZ;
                    helper.assertTrue(front <= wall + 0.01, "the dragon is in front of it, got " + (front - wall));
                    helper.assertTrue(front > wall - 0.5, "and flew up to it, got " + (front - wall));
                })
                .thenSucceed();
    }

    /**
     * When the rider holds no key, should the dragon leave the stone inside its box and the stone in its reach.
     *
     * <p>Method under test: {@link DragonBreaking#breakAhead}
     *
     * <p>Morph Movement spec §4.2.
     */
    static void breaksNothingWithoutAKey(GameTestHelper helper) {
        // Arrange
        BlockPos inside = put(helper, 1, FEET + 1, 1, Blocks.STONE);
        BlockPos block = put(helper, 1, FEET + 1, AHEAD, Blocks.STONE);
        rider(helper, dragon(helper), Input.EMPTY, 0.0F);

        // Act: no key is held

        // Assert
        helper.startSequence()
                .thenExecuteAfter(5, () -> {
                    helper.assertBlockPresent(Blocks.STONE, inside);
                    helper.assertBlockPresent(Blocks.STONE, block);
                })
                .thenSucceed();
    }

    /**
     * When the rider is in adventure mode and holds forward, should the dragon break nothing.
     *
     * <p>Method under test: {@link DragonBreaking#breakAhead}
     *
     * <p>Morph Movement spec §4.4.
     */
    static void breaksNothingInAdventureMode(GameTestHelper helper) {
        // Arrange
        BlockPos block = put(helper, 1, FEET + 1, AHEAD, Blocks.STONE);
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = rider(helper, dragon, FORWARD, 0.0F);
        rider.setGameMode(GameType.ADVENTURE);

        // Act
        DragonBreaking.breakAhead(helper.getLevel(), dragon, rider);

        // Assert
        helper.assertBlockPresent(Blocks.STONE, block);
        helper.succeed();
    }

    /**
     * When the rider's change runs and it holds forward, should the dragon break nothing.
     *
     * <p>Method under test: {@link DragonBreaking#breakAhead}
     *
     * <p>Morph Movement spec §4.6.
     */
    static void breaksNothingDuringAChange(GameTestHelper helper) {
        // Arrange
        BlockPos block = put(helper, 1, FEET + 1, AHEAD, Blocks.STONE);
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = rider(helper, dragon, FORWARD, 0.0F);
        MorphTestSupport.adoptChanging(rider, dragon);

        // Act
        DragonBreaking.breakAhead(helper.getLevel(), dragon, rider);

        // Assert
        helper.assertBlockPresent(Blocks.STONE, block);
        helper.succeed();
    }

    /**
     * When a block of water lies in the dragon's reach, should the dragon leave it: the dragon has no collision with a
     * fluid.
     *
     * <p>Method under test: {@link DragonBreaking#breakAhead}
     *
     * <p>Morph Movement spec §12.3.
     */
    static void leavesALiquid(GameTestHelper helper) {
        // Arrange
        BlockPos water = put(helper, 1, FEET + 1, AHEAD, Blocks.WATER);
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = rider(helper, dragon, FORWARD, 0.0F);

        // Act
        DragonBreaking.breakAhead(helper.getLevel(), dragon, rider);

        // Assert
        helper.assertBlockPresent(Blocks.WATER, water);
        helper.succeed();
    }

    /**
     * When a dragon whose feet are at the top of a slab holds forward, should leave the slab it stands on and the slab
     * ahead, and break the full block beside the slab ahead, which is higher than its feet.
     *
     * <p>Method under test: {@link DragonBreaking#breakAhead}
     *
     * <p>Morph Movement spec §4.3, §12.2.
     */
    static void leavesWhatIsBelowItsFeet(GameTestHelper helper) {
        // Arrange
        BlockPos under = new BlockPos(1, FEET, 1);
        BlockPos ahead = new BlockPos(1, FEET, AHEAD);
        for (BlockPos pos : new BlockPos[] {under, ahead}) {
            helper.setBlock(
                    pos, Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
        }
        BlockPos full = put(helper, 2, FEET, AHEAD, Blocks.STONE);
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = rider(helper, dragon, FORWARD, 0.0F);
        dragon.setPos(helper.absoluteVec(MorphTestSupport.HANG.add(0.0, 0.5, 0.0)));

        // Act
        DragonBreaking.breakAhead(helper.getLevel(), dragon, rider);

        // Assert
        helper.assertBlockPresent(Blocks.STONE_SLAB, under);
        helper.assertBlockPresent(Blocks.STONE_SLAB, ahead);
        helper.assertBlockPresent(Blocks.AIR, full);
        helper.succeed();
    }

    /**
     * When the rider holds jump, should the dragon break stone above it and leave stone beside it.
     *
     * <p>Method under test: {@link DragonBreaking#breakAhead}
     *
     * <p>Morph Movement spec §4.2.
     */
    static void breaksTheCeilingWhenItRises(GameTestHelper helper) {
        // Arrange
        BlockPos above = put(helper, 1, FEET + 9, 1, Blocks.STONE);
        BlockPos beside = put(helper, 1, FEET + 1, AHEAD, Blocks.STONE);
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = rider(helper, dragon, JUMP, 0.0F);

        // Act
        DragonBreaking.breakAhead(helper.getLevel(), dragon, rider);

        // Assert
        helper.assertBlockPresent(Blocks.AIR, above);
        helper.assertBlockPresent(Blocks.STONE, beside);
        helper.succeed();
    }

    /**
     * When the dragon climbs forward (looking up) or backward (looking down), should break the block that is both above
     * its box and beyond its side.
     *
     * <p>Method under test: {@link DragonBreaking#breakAhead}
     *
     * <p>Morph Movement spec §12.2.
     */
    static void breaksTheEdge(GameTestHelper helper, Input input, float pitch, int side) {
        // Arrange
        BlockPos edge = put(helper, 1, FEET + 9, side > 0 ? AHEAD : -8, Blocks.STONE);
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = rider(helper, dragon, input, pitch);

        // Act
        DragonBreaking.breakAhead(helper.getLevel(), dragon, rider);

        // Assert
        helper.assertBlockPresent(Blocks.AIR, edge);
        helper.succeed();
    }

    /**
     * When the dragon breaks a diamond block, should drop nothing.
     *
     * <p>Method under test: {@link DragonBreaking#breakAhead}
     *
     * <p>Morph Movement spec §4.2.
     */
    static void dropsNothing(GameTestHelper helper) {
        // Arrange
        BlockPos block = put(helper, 1, FEET + 1, AHEAD, Blocks.DIAMOND_BLOCK);
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = rider(helper, dragon, FORWARD, 0.0F);

        // Act
        DragonBreaking.breakAhead(helper.getLevel(), dragon, rider);

        // Assert
        helper.assertBlockPresent(Blocks.AIR, block);
        helper.assertTrue(
                helper.getLevel()
                        .getEntitiesOfClass(ItemEntity.class, dragon.getBoundingBox().inflate(6.0))
                        .isEmpty(),
                "nothing dropped");
        helper.succeed();
    }

    /**
     * When mob griefing is off, should the dragon break nothing.
     *
     * <p>Method under test: {@link DragonBreaking#breakAhead}
     *
     * <p>Morph Movement spec §4.4.
     */
    static void breaksNothingWithGriefingOff(GameTestHelper helper) {
        // Arrange
        MorphTestSupport.griefingOff(helper);
        BlockPos block = put(helper, 1, FEET + 1, AHEAD, Blocks.STONE);
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = rider(helper, dragon, FORWARD, 0.0F);

        // Act
        DragonBreaking.breakAhead(helper.getLevel(), dragon, rider);

        // Assert
        helper.assertBlockPresent(Blocks.STONE, block);
        helper.succeed();
    }
}
```

`MorphChangeGameTests.reversesWhenGriefingIsOff` switches the rule inline. Add to `MorphTestSupport` (import
`net.minecraft.world.level.gamerules.GameRules`; `ServerLevel` is already imported):

```java
    /**
     * Turns mob griefing off and puts the rule back when the test ends. The rule is global to the level, so a test
     * that calls this registers in a batch of its own.
     *
     * @param helper the test's helper
     */
    static void griefingOff(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        boolean saved = level.getGameRules().get(GameRules.MOB_GRIEFING);
        GameTestSupport.whenDone(
                helper, () -> level.getGameRules().set(GameRules.MOB_GRIEFING, saved, level.getServer()));
        level.getGameRules().set(GameRules.MOB_GRIEFING, false, level.getServer());
    }
```

In `MorphChangeGameTests.reversesWhenGriefingIsOff`, replace the four lines from `ServerLevel level = helper.getLevel();` to
`level.getGameRules().set(GameRules.MOB_GRIEFING, false, level.getServer());` with `MorphTestSupport.griefingOff(helper);`, and
delete the import of `GameRules` from `MorphChangeGameTests` (and `ServerLevel` too if nothing else there uses it; `spotlessApply`
removes both when unused). Register `DragonBreakingGameTests.registerAll();` after `ShellFlyingGameTests.registerAll();`.

`theServerAcceptsARealRidersMovesThroughAWall` is the proof of Morph Movement spec §12.4 (the server accepts a real rider's
moves of the dragon through a wall): a client authoritative rider, and a test that plays the client's vehicle-move packets
through the server's own `handleMoveVehicle`. It runs `rider.connection.tick()` each tick, which also ticks the mock player once
more (`tickPlayer` calls `doTick`); if that breaks the test, tell the tester, because the proof then needs a real client. Only the feel
of the flight stays a playtest item (Task 8).

In `ShellDragonGameTests` add `import io.github.willrieske.spellcraft.morph.DragonFlight;` and
`import io.github.willrieske.spellcraft.spell.rules.MorphMotion.Style;`. `climbsWhenItsRiderLooksUp` gets `ShellMotionTestSupport.style(dragon, Style.LOOK);` after `simRider`,
and "in the style Look" in its comment; `fliesAtOneSpeedInAnyDirection` measures after `ShellMotionTestSupport.UP_TO_SPEED` ticks in
place of `FLY_TICKS`; every `{@link Shells#onDragonTick}` becomes `{@link DragonFlight#onTick}`. Add one test there:

```java
    /**
     * When the rider of a dragon shell in the first style looks 45 degrees up and holds forward, should the dragon keep
     * its height.
     *
     * <p>Method under test: {@link DragonFlight#onTick}
     *
     * <p>Morph Movement spec §2.4.
     */
    static void staysLevelInTheFirstStyle(GameTestHelper helper) {
        // Arrange
        EnderDragon dragon = dragon(helper);
        ServerPlayer rider = MorphTestSupport.simRider(helper, dragon);
        double height = dragon.getY();
        rider.setXRot(-45.0F);

        // Act
        BoundVexTestSupport.everyTick(helper, () -> rider.zza = 1.0F);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(
                        FLY_TICKS,
                        () -> helper.assertTrue(
                                Math.abs(dragon.getY() - height) < NEAR, "the height stays, got " + dragon.getY()))
                .thenSucceed();
    }
```

registered as `add("stays_level_in_the_first_style", ShellDragonGameTests::staysLevelInTheFirstStyle);`.

- [x] **Step 2: Run to see it fail**

Run: `./gradlew compileJava`
Expected: FAILS with `cannot find symbol ... DragonBreaking`.

- [x] **Step 3: Move the dragon out of `Shells` into `DragonFlight`**

Create `src/main/java/io/github/willrieske/spellcraft/morph/DragonFlight.java` as an `@EventBusSubscriber(modid = Spellcraft.MODID) public final class`. Move into it from
`Shells`, with their comments: the six `DRAGON_*` constants, `applyDragonFlags` (rename to package-private `applyFlags`),
`onDragonTick` (rename to `onTick`), `flyDragon` (rename to `fly`), `placeDragonParts` (rename to `placeParts`) and `placePart`.
`onTick` now returns early for a dead or dying dragon, which HEAD's `onDragonTick` does not. Delete `dragonStep`. `Shells` calls
`DragonFlight.applyFlags`. Then remove the imports that `Shells` no longer uses (`DragonFlightHistory`, `EnderDragonPart`,
`MoverType`; check `Mth` and `Vec3`); `spotlessApply` also removes them. In `docs/api-notes.md`, change `Shells.onDragonTick` to
`DragonFlight.onTick` (grep the file). The changed methods are:

```java
    /**
     * Flies a dragon shell by its rider, places its parts, beats its wings on a client, and breaks what is ahead on the
     * server, after each of the dragon's ticks. No event or Mixin of the other shells reaches the dragon: its
     * {@code aiStep} never calls {@code travel}, and with the no-AI flag a dragon shell carries it moves nothing and
     * places no part (docs/api-notes.md §29, Ender dragon). Morph spec §14 (Special kinds); Morph Movement spec §4, §12.
     *
     * @param event the end of any entity's tick
     */
    @SubscribeEvent
    public static void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof EnderDragon dragon)) {
            return;
        }
        Player rider = Shells.riderOf(dragon);
        if (rider == null || dragon.isDeadOrDying()) {
            return;
        }
        fly(dragon, rider);
        placeParts(dragon);
        if (dragon.level() instanceof ServerLevel level) {
            if (rider instanceof ServerPlayer player) {
                DragonBreaking.breakAhead(level, dragon, player);
            }
        } else {
            beatWings(dragon);
        }
    }

    /**
     * One tick of a dragon shell's flight. Turns the dragon so that its head leads where its rider looks (a dragon's
     * head points away from its yaw, so the yaw is the rider's plus 180) and, on the side that simulates the dragon,
     * moves it by {@code ShellMotion.glide}, with collision: the rider's client in play, the server for a rider the
     * server simulates. Then records the flight history, which the client draws the dragon's facing and tilt from and
     * which vanilla does not record for a dragon with the no-AI flag. The record comes after the turn (vanilla records
     * first): the first record of a new shell fills the whole history, and with the yaw from before the turn the tail
     * would swing around for half a second after every morph.
     *
     * @param dragon the dragon shell
     * @param rider the player in it
     */
    private static void fly(EnderDragon dragon, Player rider) {
        float yaw = Mth.wrapDegrees(rider.getYRot() + 180.0F);
        dragon.setYRot(yaw);
        dragon.yRotO = yaw;
        dragon.yBodyRot = yaw;
        dragon.yHeadRot = yaw;
        if (dragon.canSimulateMovement()) {
            ShellMotion.State state = ShellMotion.stateOf(dragon);
            double speed = ShellMotion.movementOf(dragon)
                    .map(kind -> ShellMotion.speed(dragon, kind.air()))
                    .orElse(0.0);
            // Collides with blocks, which a dragon does not: the server refuses a vehicle's move into one.
            ShellMotion.glide(
                    dragon,
                    state,
                    MorphMotion.wanted(
                            ShellMotion.keysOf(rider),
                            rider.getYRot(),
                            rider.getXRot(),
                            FlyingStyles.of(dragon, state),
                            speed));
        } else {
            dragon.setDeltaMovement(Vec3.ZERO);
        }
        dragon.flightHistory.record(dragon.getY(), dragon.getYRot());
    }

    /**
     * Beats the wings by vanilla's formula ({@code EnderDragon.aiStep}), with the change of position in place of the
     * velocity (another player's client sees no velocity), and with no sitting or wall rule. A dragon with the no-AI flag
     * does not run vanilla's: it holds {@code flapTime} at 0.5, wings and jaw still. After the move, which can play the
     * flap sound.
     */
    private static void beatWings(EnderDragon dragon) {
        ShellMotion.State state = ShellMotion.stateOf(dragon);
        double dx = dragon.getX() - dragon.xo;
        double dz = dragon.getZ() - dragon.zo;
        double dy = dragon.getY() - dragon.yo;
        float beat = 0.2F / ((float) Math.sqrt(dx * dx + dz * dz) * 10.0F + 1.0F) * (float) Math.pow(2.0, dy);
        dragon.oFlapTime = state.flap;
        state.flap += beat;
        dragon.flapTime = state.flap;
    }
```

`ShellMotion.onTickStart` skips the dragon by itself: `recorded` stays null, because `onTickEnd` returns early for it.
Update the comment of `ShellSteeringGameTests.NOT_STEERED` that names `Shells.onDragonTick` (Task 4 gives it its final text).

- [x] **Step 4: Write `DragonBreaking`**

In `MorphRoom`, `mayBreak` becomes package-private (`static boolean mayBreak(...)`), and its comment says "Also asked by
{@link DragonBreaking}."

```java
package io.github.willrieske.spellcraft.morph;

import io.github.willrieske.spellcraft.spell.rules.MorphMotion;
import io.github.willrieske.spellcraft.spell.rules.MorphMotion.Keys;
import io.github.willrieske.spellcraft.spell.rules.MorphMotion.Velocity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.EventHooks;

/**
 * Breaks the blocks a dragon shell is about to fly into, on the server. The rider's own game moves the dragon and stops it
 * at blocks it still sees, so the blocks must go some ticks before the dragon arrives. Morph Movement spec §4, §12.
 */
public final class DragonBreaking {
    /** How far beyond its body the dragon breaks blocks: about six ticks of flight. */
    private static final double REACH = 4.0;

    /** A block whose top is less than this above the feet is below them; it also keeps a touched block out of the scan. */
    private static final double EDGE = 1.0E-3;

    /** Vanilla's level event for a dragon breaking blocks: a cloud and a sound. */
    private static final int BROKE_BLOCKS = 2008;

    private DragonBreaking() {}

    /**
     * Breaks, without drops, what lies in the dragon's way: its box, stretched toward where the rider's keys push it.
     * Never a block whose top is at or below its feet. Nothing while a change runs ({@code MorphRoom} rules there), with
     * no key held, or with mob griefing off.
     *
     * @param level the dragon's level
     * @param dragon the dragon shell
     * @param rider its rider
     */
    public static void breakAhead(ServerLevel level, EnderDragon dragon, ServerPlayer rider) {
        boolean changing = rider.getExistingData(MorphAttachments.MORPH_STATE)
                .filter(state -> state.change().isPresent())
                .isPresent();
        Velocity reach = MorphMotion.reach(keys(rider.getLastClientInput()), rider.getYRot(), rider.getXRot(), REACH);
        if (changing || reach.equals(Velocity.ZERO) || !EventHooks.canEntityGrief(level, dragon)) {
            return;
        }
        AABB body = dragon.getBoundingBox();
        AABB way = body.expandTowards(reach.x(), reach.y(), reach.z()).deflate(EDGE);
        BlockPos from = BlockPos.containing(way.minX, body.minY, way.minZ);
        BlockPos to = BlockPos.containing(way.maxX, way.maxY, way.maxZ);
        if (!level.hasChunksAt(from, to)) {
            return;
        }
        BlockPos broken = null;
        for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
            BlockState state = level.getBlockState(pos);
            if (!state.isAir()
                    && top(level, pos, state) > body.minY + EDGE
                    && breaks(level, dragon, rider, pos, state)
                    && level.removeBlock(pos, false)) {
                broken = pos.immutable();
            }
        }
        if (broken != null) {
            level.levelEvent(BROKE_BLOCKS, broken, 0);
        }
    }

    private static Keys keys(Input input) {
        float strafe = (input.left() ? 1.0F : 0.0F) - (input.right() ? 1.0F : 0.0F);
        float forward = (input.forward() ? 1.0F : 0.0F) - (input.backward() ? 1.0F : 0.0F);
        return new Keys(strafe, forward, input.jump(), input.shift());
    }

    /** The height of a block's top; a block with no shape (grass) counts as a full one. */
    private static double top(ServerLevel level, BlockPos pos, BlockState state) {
        VoxelShape shape = state.getCollisionShape(level, pos);
        return pos.getY() + (shape.isEmpty() ? 1.0 : shape.max(Direction.Axis.Y));
    }

    /**
     * Vanilla's rules for a dragon, then the rider's: spawn protection and adventure mode. A liquid stays (the dragon has
     * no collision with a fluid), and so does a block that cannot be broken ({@code getDestroySpeed} below 0).
     */
    private static boolean breaks(
            ServerLevel level, EnderDragon dragon, ServerPlayer rider, BlockPos pos, BlockState state) {
        return !(state.getBlock() instanceof LiquidBlock)
                && !state.is(BlockTags.DRAGON_TRANSPARENT)
                && !state.is(BlockTags.DRAGON_IMMUNE)
                && state.getDestroySpeed(level, pos) >= 0.0F
                && CommonHooks.canEntityDestroy(level, pos, dragon)
                && MorphRoom.mayBreak(level, rider, pos);
    }
}
```

The code above has no `Mth` import: `DragonBreaking` does not use it.

- [x] **Step 5: Run the tests**

Run: `./gradlew spotlessApply build`
Expected: BUILD SUCCESSFUL.

Run: `./gradlew runGameTestServer "-PgameTestClasses=DragonBreakingGameTests,ShellDragonGameTests,ShellFlyingGameTests,ShellSteeringGameTests,MorphChangeGameTests,MorphingGameTests"`
Expected: "All N required tests passed".

- [x] **Step 6: Commit**

```bash
git add src/main docs/api-notes.md
```

```bash
git commit -m "feat(morph): let the dragon shell break what it flies into" -- src/main docs/api-notes.md
```

> **As built (`e4ede15`):** diverged — CommonHooks.canEntityDestroy is taken apart so that the cheap rules and the rider's rights are asked before the event, breakAhead suppresses a deprecation warning, and three tests were added (a listener's veto, the diagonal corner, a start inside an unbreakable block); reason: review round 1 (cost beside protected land) and -Werror.

---

### Task 4: Swimming and flopping

**Files:**

- Create: `src/main/java/io/github/willrieske/spellcraft/gametest/ShellSwimmingGameTests.java`, `src/main/java/io/github/willrieske/spellcraft/gametest/ShellMovementTableGameTests.java`
- Modify: `src/main/java/io/github/willrieske/spellcraft/morph/ShellMotion.java`, `src/main/java/io/github/willrieske/spellcraft/morph/Shells.java` (`riddenSpeed`), `src/main/java/io/github/willrieske/spellcraft/gametest/ShellSteeringGameTests.java`
  (`NOT_STEERED`), `src/main/java/io/github/willrieske/spellcraft/gametest/ShellMotionTestSupport.java` (`pool`), `src/main/java/io/github/willrieske/spellcraft/gametest/SpellcraftGameTests.java`

**Interfaces:**

- Consumes: Task 2's `ShellMotion` (`Mode`, `State.mode`, `stateOf`, `speedFactor`, `onTickEnd`), `ShellMotionTestSupport.hold`, `.floor(helper, length)`
  and `.kindName(EntityType)`.
- Produces: `Mode.SWIM`, `Mode.FLOP`; `ShellMotionTestSupport.pool(helper, length)`; the new `modeOf(Mob, Player, MorphMovement, State)`
  and `swim(...)`, which Task 5 changes.

- [x] **Step 1: Write the failing GameTests**

Add to `ShellMotionTestSupport` (`BlockPos` and `Blocks` are imported there since Task 2):

```java
    /**
     * A glass tank full of water around {@code HANG}: 7 wide, 6 deep, {@code length} long to the south, open at the top.
     *
     * @param helper the test's helper
     * @param length how many blocks of water lie south of the shell
     */
    static void pool(GameTestHelper helper, int length) {
        int y = (int) MorphTestSupport.HANG.y;
        for (int x = -3; x <= 5; x++) {
            for (int dy = -4; dy <= 2; dy++) {
                for (int z = -3; z <= length + 2; z++) {
                    boolean wall = x == -3 || x == 5 || dy == -4 || z == -3 || z == length + 2;
                    helper.setBlock(new BlockPos(x, y + dy, z), wall ? Blocks.GLASS : Blocks.WATER);
                }
            }
        }
    }
```

`src/main/java/io/github/willrieske/spellcraft/gametest/ShellSwimmingGameTests.java`:

```java
package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.morph.ShellMotion;
import io.github.willrieske.spellcraft.morph.Shells;
import io.github.willrieske.spellcraft.spell.rules.MorphMovement;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Swimming shells: speed, hovering, leaping, flopping, walking ashore (Morph Movement spec §5). */
final class ShellSwimmingGameTests {
    private static final Vec3 SOUTH = new Vec3(0.0, 0.0, 1.0);
    private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);
    private static final Vec3 DOWN = new Vec3(0.0, -1.0, 0.0);

    private static final List<EntityType<? extends Mob>> SWIMMERS = List.of(
            EntityTypes.COD,
            EntityTypes.SALMON,
            EntityTypes.TROPICAL_FISH,
            EntityTypes.PUFFERFISH,
            EntityTypes.TADPOLE,
            EntityTypes.SQUID,
            EntityTypes.GLOW_SQUID,
            EntityTypes.DOLPHIN,
            EntityTypes.GUARDIAN,
            EntityTypes.ELDER_GUARDIAN,
            EntityTypes.NAUTILUS,
            EntityTypes.ZOMBIE_NAUTILUS,
            EntityTypes.AXOLOTL,
            EntityTypes.TURTLE,
            EntityTypes.FROG,
            EntityTypes.DROWNED);

    private static final List<EntityType<? extends Mob>> FLOPPERS =
            List.of(EntityTypes.COD, EntityTypes.SQUID, EntityTypes.GUARDIAN, EntityTypes.DOLPHIN);

    private static final List<EntityType<? extends Mob>> SLOW_WALKERS =
            List.of(EntityTypes.FROG, EntityTypes.AXOLOTL, EntityTypes.NAUTILUS, EntityTypes.ZOMBIE_NAUTILUS);

    private ShellSwimmingGameTests() {}

    /** Registers every swimming test; {@code SpellcraftGameTests} calls it once. */
    static void registerAll() {
        for (EntityType<? extends Mob> type : SWIMMERS) {
            String name = ShellMotionTestSupport.kindName(type);
            boolean nautilus = type == EntityTypes.NAUTILUS || type == EntityTypes.ZOMBIE_NAUTILUS;
            add("swims_forward_" + name, helper -> swims(helper, type, 1.0F, false, false, 0.0F, SOUTH));
            // A nautilus does not rise with the jump key (spec §6.3): its "up" is the rider looking straight up.
            add(
                    "swims_up_" + name,
                    nautilus
                            ? helper -> swims(helper, type, 1.0F, false, false, -90.0F, UP)
                            : helper -> swims(helper, type, 0.0F, true, false, 0.0F, UP));
            add("swims_down_" + name, helper -> swims(helper, type, 0.0F, false, true, 0.0F, DOWN));
            add("hovers_in_water_" + name, helper -> hoversInWater(helper, type));
        }
        for (EntityType<? extends Mob> type : FLOPPERS) {
            add("flops_" + ShellMotionTestSupport.kindName(type), helper -> flops(helper, type));
        }
        for (EntityType<? extends Mob> type : SLOW_WALKERS) {
            add("walks_" + ShellMotionTestSupport.kindName(type), helper -> walks(helper, type));
        }
        add("dives_where_its_rider_looks", ShellSwimmingGameTests::divesWhereItsRiderLooks);
        add("a_dolphin_leaps_out", ShellSwimmingGameTests::aDolphinLeapsOut);
        add("a_turtle_climbs_a_bank", ShellSwimmingGameTests::aTurtleClimbsABank);
        add("a_cod_ignores_jump_on_land", ShellSwimmingGameTests::aCodIgnoresJumpOnLand);
        add("a_cod_in_lava_walks", ShellSwimmingGameTests::aCodInLavaWalks);
        add("a_guardian_shows_that_it_moves", ShellSwimmingGameTests::aGuardianShowsThatItMoves);
        add("a_bee_in_water_flies_at_half_speed", ShellSwimmingGameTests::aBeeInWaterFliesAtHalfSpeed);
    }

    private static void add(String name, Consumer<GameTestHelper> body) {
        FangGameTests.addPadded(SHARED, "shell_swimming_" + name, body);
    }

    private static MorphMovement movement(EntityType<?> type) {
        return MorphMovement.of(EntityType.getKey(type).toString()).orElseThrow();
    }

    /**
     * When the rider of a swimming shell of this kind holds one key in water (or, for a nautilus going up, looks straight
     * up and holds forward), should the shell go that way at the kind's speed of the table.
     *
     * <p>Method under test: {@link ShellMotion#travel}
     *
     * <p>Morph Movement spec §5.2, §7.
     */
    static void swims(
            GameTestHelper helper,
            EntityType<? extends Mob> type,
            float forward,
            boolean jump,
            boolean sneak,
            float pitch,
            Vec3 direction) {
        // Arrange
        ShellMotionTestSupport.pool(helper, 8);
        Mob shell = MorphTestSupport.shell(helper, type);
        // The tank is 6 deep and a dolphin covers 3.85 blocks in 8 ticks: start away from the nearest limit. (An elder
        // guardian's box then reaches above the water in the down test; it still touches the water, so it still swims.)
        if (direction.equals(UP)) {
            shell.setPos(helper.absoluteVec(MorphTestSupport.HANG.add(0.0, -2.5, 0.0)));
        } else if (direction.equals(DOWN)) {
            shell.setPos(helper.absoluteVec(MorphTestSupport.HANG.add(0.0, 1.5, 0.0)));
        }
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        rider.setYRot(0.0F);
        rider.setXRot(pitch);
        Vec3[] before = new Vec3[1];

        // Act
        ShellMotionTestSupport.hold(helper, rider, 0.0F, forward, jump, sneak);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(ShellMotionTestSupport.UP_TO_SPEED + 1, () -> before[0] = shell.position())
                .thenExecuteAfter(
                        1,
                        () -> ShellMotionTestSupport.assertSpeed(
                                helper, shell, before[0], direction, movement(type).water()))
                .thenSucceed();
    }

    /**
     * When the rider of a swimming shell holds no key in water, should the shell neither sink nor rise, although gravity
     * acts on it.
     *
     * <p>Method under test: {@link ShellMotion#travel}
     *
     * <p>Morph Movement spec §5.2.
     */
    static void hoversInWater(GameTestHelper helper, EntityType<? extends Mob> type) {
        // Arrange
        ShellMotionTestSupport.pool(helper, 3);
        Mob shell = MorphTestSupport.shell(helper, type);
        shell.setNoGravity(false);
        MorphTestSupport.simRider(helper, shell);
        Vec3[] start = new Vec3[1];

        // Act: no key is held

        // Assert
        helper.startSequence()
                .thenExecuteAfter(5, () -> start[0] = shell.position())
                .thenExecuteAfter(10, () -> {
                    double moved = shell.position().distanceTo(start[0]);
                    helper.assertTrue(moved < 0.02, "the shell hovers, moved " + moved);
                })
                .thenSucceed();
    }

    /**
     * When a salmon's rider looks 45 degrees down in water and holds forward, should the salmon go down as fast as south.
     *
     * <p>Method under test: {@link ShellMotion#travel}
     *
     * <p>Morph Movement spec §5.2.
     */
    static void divesWhereItsRiderLooks(GameTestHelper helper) {
        // Arrange
        ShellMotionTestSupport.pool(helper, 8);
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.SALMON);
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        rider.setYRot(0.0F);
        rider.setXRot(45.0F);
        Vec3 start = shell.position();

        // Act
        ShellMotionTestSupport.hold(helper, rider, 0.0F, 1.0F, false, false);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(5, () -> {
                    Vec3 moved = shell.position().subtract(start);
                    helper.assertTrue(moved.y < -0.5, "down, got " + moved.y);
                    helper.assertTrue(Math.abs(moved.y + moved.z) < 0.1, "and as far south, got " + moved);
                })
                .thenSucceed();
    }

    /**
     * When a dolphin swims straight up out of the water, should rise at least a block above it, and then fall back.
     *
     * <p>Method under test: {@link ShellMotion#travel}
     *
     * <p>Morph Movement spec §5.3.
     */
    static void aDolphinLeapsOut(GameTestHelper helper) {
        // Arrange
        ShellMotionTestSupport.pool(helper, 3);
        double surface = helper.absoluteVec(MorphTestSupport.HANG.add(0.0, 3.0, 0.0)).y;
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.DOLPHIN);
        shell.setNoGravity(false);
        shell.setNoAi(false);
        shell.setPos(helper.absoluteVec(MorphTestSupport.HANG.add(0.0, -2.5, 0.0)));
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        rider.setXRot(-90.0F);

        // Act
        ShellMotionTestSupport.hold(helper, rider, 0.0F, 1.0F, false, false);

        // Assert
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(shell.getY() > surface + 1.0, "leaps, got " + shell.getY()))
                .thenWaitUntil(() -> helper.assertTrue(shell.getY() < surface, "falls back, got " + shell.getY()))
                .thenSucceed();
    }

    /**
     * When a turtle swims at the surface toward a bank whose top is level with the water's top layer, should end up on
     * the bank: only the climb code can lift it, because it looks level.
     *
     * <p>Method under test: {@link ShellMotion#travel}
     *
     * <p>Morph Movement spec §5.3, §11.2.
     */
    static void aTurtleClimbsABank(GameTestHelper helper) {
        // Arrange: the pool's south wall and what lies behind it are stone, level with the water's top layer, so the
        // stone's top is 0.11 above the surface
        ShellMotionTestSupport.pool(helper, 3);
        int top = (int) MorphTestSupport.HANG.y + 2;
        for (int x = -3; x <= 5; x++) {
            for (int z = 5; z <= 9; z++) {
                helper.setBlock(new BlockPos(x, top, z), Blocks.STONE);
                helper.setBlock(new BlockPos(x, top - 1, z), Blocks.STONE);
            }
        }
        double bank = helper.absoluteVec(new Vec3(0.0, top + 1.0, 0.0)).y;
        double edge = helper.absoluteVec(new Vec3(0.0, 0.0, 5.0)).z;
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.TURTLE);
        shell.setNoGravity(false);
        shell.setPos(helper.absoluteVec(MorphTestSupport.HANG.add(0.0, 2.35, 0.0))); // box bottom 10.35: lifted 0.6 it is above the water at 10.89
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        rider.setYRot(0.0F);
        rider.setXRot(0.0F);

        // Act
        ShellMotionTestSupport.hold(helper, rider, 0.0F, 1.0F, false, false);

        // Assert
        helper.startSequence()
                .thenWaitUntil(() -> {
                    helper.assertTrue(shell.getY() >= bank - 0.01, "on the bank, got " + (shell.getY() - bank));
                    helper.assertTrue(shell.getZ() > edge, "past its edge, got " + (shell.getZ() - edge));
                })
                .thenSucceed();
    }

    /**
     * When a flopper of this kind lies on land and its rider holds forward, should hop off the ground and get south at
     * 2 blocks a second, exactly not sideways: the hop of {@code ShellMotion}, not the kind's own (a cod's own hop walks
     * 8 blocks or more in the same 40 ticks).
     *
     * <p>Method under test: {@link ShellMotion#travel}
     *
     * <p>Morph Movement spec §5.4.
     */
    static void flops(GameTestHelper helper, EntityType<? extends Mob> type) {
        // Arrange
        ShellMotionTestSupport.floor(helper, 9);
        Mob shell = MorphTestSupport.shell(helper, type);
        shell.setNoGravity(false);
        shell.setNoAi(false); // a dolphin's own hop runs only with its AI
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        rider.setYRot(0.0F);
        Vec3 start = shell.position();
        double[] highest = {start.y};

        // Act
        ShellMotionTestSupport.hold(helper, rider, 0.0F, 1.0F, false, false);
        BoundVexTestSupport.everyTick(helper, () -> highest[0] = Math.max(highest[0], shell.getY()));

        // Assert
        helper.startSequence()
                .thenExecuteAfter(40, () -> {
                    Vec3 moved = shell.position().subtract(start);
                    helper.assertTrue(highest[0] - start.y > 0.5, "it hopped, got " + (highest[0] - start.y));
                    helper.assertTrue(moved.z > 3.0 && moved.z < 4.5, "south at 2 blocks a second, got " + moved.z);
                    helper.assertTrue(Math.abs(moved.x) < 1.0E-3, "and exactly not sideways, got " + moved.x);
                })
                .thenSucceed();
    }

    /**
     * When a cod lies on land and its rider holds jump, should not pass the jump key on to vanilla.
     *
     * <p>Method under test: {@link ShellMotion#takesJumpKey}
     *
     * <p>Morph Movement spec §5.4, §11.1.
     */
    static void aCodIgnoresJumpOnLand(GameTestHelper helper) {
        // Arrange
        ShellMotionTestSupport.floor(helper, 3);
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.COD);
        shell.setNoGravity(false);
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);

        // Act
        ShellMotionTestSupport.hold(helper, rider, 0.0F, 0.0F, true, false);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(5, () -> helper.assertFalse(shell.isJumping(), "vanilla never sees the key"))
                .thenSucceed();
    }

    /**
     * When a cod shell hangs in a block of lava, should its mode be {@code WALK}: swimmers in lava move as vanilla moves
     * them, and a flopper hops only out of the water.
     *
     * <p>Method under test: {@code ShellMotion.modeOf}
     *
     * <p>Morph Movement spec §5.6.
     */
    static void aCodInLavaWalks(GameTestHelper helper) {
        // Arrange
        for (int x = 0; x <= 2; x++) {
            for (int y = 7; y <= 9; y++) {
                for (int z = 0; z <= 2; z++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.LAVA);
                }
            }
        }
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.COD);
        shell.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 200));
        MorphTestSupport.simRider(helper, shell);

        // Act: no key is held

        // Assert
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(shell.isInLava(), "setup: the cod is in lava");
                    helper.assertValueEqual(ShellMotion.stateOf(shell).mode, ShellMotion.Mode.WALK, "the mode");
                })
                .thenSucceed();
    }

    /**
     * When a guardian shell swims with a moving rider, should the guardian show that it moves (its spikes lie down).
     *
     * <p>Method under test: {@link ShellMotion#onTickEnd}
     *
     * <p>Morph Movement spec §11.4.
     */
    static void aGuardianShowsThatItMoves(GameTestHelper helper) {
        // Arrange
        ShellMotionTestSupport.pool(helper, 8);
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.GUARDIAN);
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        rider.setYRot(0.0F);

        // Act
        ShellMotionTestSupport.hold(helper, rider, 0.0F, 1.0F, false, false);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(5, () -> helper.assertTrue(((Guardian) shell).isMoving(), "the guardian moves"))
                .thenSucceed();
    }

    /**
     * When a bee shell that flies swims in water and its rider holds forward, should it go at half its flying speed.
     *
     * <p>Method under test: {@link ShellMotion#travel}
     *
     * <p>Morph Movement spec §2.6.
     */
    static void aBeeInWaterFliesAtHalfSpeed(GameTestHelper helper) {
        // Arrange
        ShellMotionTestSupport.pool(helper, 8);
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.BEE);
        ShellMotion.State state = ShellMotion.stateOf(shell);
        state.flight = state.flight.tick(true).tick(false).tick(true).tick(false);
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        rider.setYRot(0.0F);
        rider.setXRot(0.0F);
        Vec3[] before = new Vec3[1];

        // Act
        ShellMotionTestSupport.hold(helper, rider, 0.0F, 1.0F, false, false);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(ShellMotionTestSupport.UP_TO_SPEED + 1, () -> before[0] = shell.position())
                .thenExecuteAfter(
                        1,
                        () -> ShellMotionTestSupport.assertSpeed(
                                helper, shell, before[0], SOUTH, movement(EntityTypes.BEE).air() * 0.5))
                .thenSucceed();
    }

    /**
     * When a shell of a kind with a walking speed walks south on stone, should go at that speed.
     *
     * <p>Method under test: {@link Shells#riddenSpeed}
     *
     * <p>Morph Movement spec §5.5, §11.6.
     */
    static void walks(GameTestHelper helper, EntityType<? extends Mob> type) {
        // Arrange
        ShellMotionTestSupport.floor(helper, 9);
        Mob shell = MorphTestSupport.shell(helper, type);
        shell.setNoGravity(false);
        shell.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 1000)); // a zombie nautilus burns in daylight
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        rider.setYRot(0.0F);
        Vec3[] before = new Vec3[1];

        // Act
        ShellMotionTestSupport.hold(helper, rider, 0.0F, 1.0F, false, false);

        // Assert: over a second, because a frog's friction on the ground is not a player's
        helper.startSequence()
                .thenExecuteAfter(10, () -> before[0] = shell.position())
                .thenExecuteAfter(20, () -> {
                    double perSecond = shell.position().subtract(before[0]).z;
                    double expected = movement(type).land();
                    helper.assertTrue(
                            Math.abs(perSecond - expected) < expected * ShellMotionTestSupport.SPEED_ERROR,
                            "walks " + expected + " blocks a second, got " + perSecond);
                })
                .thenSucceed();
    }
}
```

`src/main/java/io/github/willrieske/spellcraft/gametest/ShellMovementTableGameTests.java`: the completeness test.

```java
package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.spell.rules.MorphMovement;
import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation;
import net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation;

/** That no mob that flies or swims is missing from the movement table (Morph Movement spec §16). */
final class ShellMovementTableGameTests {
    /**
     * Every vanilla mob of 26.4.1. A new one fails the test until somebody sorts it: does it fly or swim? Then it needs a
     * row in {@link MorphMovement}; add it here in either case.
     */
    private static final Set<String> SORTED = Arrays.stream("""
            allay armadillo axolotl bat bee blaze bogged breeze camel camel_husk cat cave_spider chicken cod copper_golem
            cow creaking creeper dolphin donkey drowned elder_guardian ender_dragon enderman endermite evoker fox frog
            frostbite ghast giant glow_squid goat guardian happy_ghast hoglin horse husk illusioner iron_golem llama
            magma_cube mooshroom mule nautilus ocelot panda parched parrot phantom pig piglin piglin_brute pillager
            polar_bear pufferfish rabbit ravager salmon sheep shulker silverfish skeleton skeleton_horse slime sniffer
            snow_golem spider squid stray strider sulfur_cube tadpole trader_llama tropical_fish turtle vex villager
            vindicator wandering_trader warden witch wither wither_skeleton wolf zoglin zombie zombie_horse
            zombie_nautilus zombie_villager zombified_piglin
            """.strip().split("\\s+")).collect(Collectors.toUnmodifiableSet());

    private ShellMovementTableGameTests() {}

    /** Registers the test; {@code SpellcraftGameTests} calls it once. */
    static void registerAll() {
        SpellcraftGameTests.add(
                SHARED, "shell_movement_table_is_complete", ShellMovementTableGameTests::theTableIsComplete);
    }

    /**
     * When every vanilla mob is built, should each be known, and each that steers through the air, has a flying speed or
     * finds its way through water be in the table.
     *
     * <p>Method under test: {@link MorphMovement#of}
     *
     * <p>Morph Movement spec §16.
     */
    static void theTableIsComplete(GameTestHelper helper) {
        // Arrange
        Set<String> found = new TreeSet<>();
        Set<String> missing = new TreeSet<>();

        // Act
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            String id = EntityType.getKey(type).toString();
            if (id.startsWith("minecraft:")
                    && DefaultAttributes.hasSupplier(type)
                    && type.create(helper.getLevel(), EntitySpawnReason.MOB_SUMMONED) instanceof Mob mob) {
                found.add(EntityType.getKey(type).getPath());
                boolean flies = mob.getMoveControl() instanceof FlyingMoveControl
                        || mob.getAttributes().hasAttribute(Attributes.FLYING_SPEED);
                boolean swims = mob.getNavigation() instanceof WaterBoundPathNavigation
                        || mob.getNavigation() instanceof AmphibiousPathNavigation;
                if ((flies || swims) && MorphMovement.of(id).isEmpty()) {
                    missing.add(id);
                }
            }
        }

        // Assert
        helper.assertValueEqual(found, new TreeSet<>(SORTED), "the vanilla mobs");
        helper.assertTrue(missing.isEmpty(), "flies or swims and has no row: " + missing);
        helper.succeed();
    }
}
```

If the test finds a real exception (a kind with one of these marks that should only walk), add a `Map<String, String>` of
exceptions with a reason each and subtract its keys. On Peaceful `create` returns null for a monster; GameTests run on the server's
default difficulty, which the other sweeps already rely on.

Register both classes after `DragonBreakingGameTests.registerAll();`. In `ShellSteeringGameTests`, `NOT_STEERED` becomes
`Set.of("minecraft:shulker")` and its comment becomes: "The kinds a rider cannot steer, by id: the shulker, because
`getDeltaMovement` is always zero. Every change goes into docs/api-notes.md §29 with the reason."; in the comment of `aCodShellSwims`, the two sentences about
the fish's own acceleration become "Morph Movement spec §5.2 gives the speed; this test only asks that it moves.".

- [x] **Step 2: Run to see them fail**

Run: `./gradlew spotlessApply runGameTestServer "-PgameTestClasses=ShellSwimmingGameTests,ShellMovementTableGameTests"`
Expected: the swims, walks, leap, bank, jump-key and squid flop tests FAIL (the shells walk or sink); the hover test of the squid and the table test pass. The other flop tests may fail or pass at HEAD (vanilla already hops a cod); only the upper bound of the south speed tells `ShellMotion`'s hop from vanilla's.

- [x] **Step 3: Add the two modes to `ShellMotion`**

`Mode` gets:

```java
        /** Swimming, or hovering in water. */
        SWIM,
        /** Hopping on land, or in the air between two hops. */
        FLOP
```

`modeOf` takes the shell too (`modeOf(Mob shell, Player rider, MorphMovement kind, State state)`; change both callers), and its last
case becomes:

```java
            case SWIMMER -> shell.isInWater() ? Mode.SWIM : kind.flops() && !shell.isInLava() ? Mode.FLOP : Mode.WALK;
```

Add a comma after `FLY` in the enum `Mode`. Import `net.minecraft.world.entity.monster.Guardian` in `ShellMotion` and
`io.github.willrieske.spellcraft.spell.rules.MorphMovement` in `Shells`.

The `switch` in `travel` gets:

```java
            case SWIM -> swim(shell, rider, kind, state, keys);
            case FLOP -> flop(shell, rider, state, keys);
```

New methods:

```java
    /**
     * Swims where the rider looks. At a bank it climbs as vanilla's {@code jumpOutOfFluid} does: that method is
     * protected, so its test is repeated here, with the height before the move taken away as vanilla does.
     */
    private static void swim(Mob shell, Player rider, MorphMovement kind, State state, Keys keys) {
        double oldY = shell.getY();
        glide(
                shell,
                state,
                MorphMotion.wanted(
                        keys, rider.getYRot(), rider.getXRot(), Style.LOOK, speed(shell, kind.water())));
        Vec3 velocity = shell.getDeltaMovement();
        boolean pushes = keys.forward() != 0.0F || keys.strafe() != 0.0F;
        if (pushes
                && shell.horizontalCollision
                && shell.isFree(
                        velocity.x, velocity.y + OUT_OF_WATER_ROOM - (shell.getY() - oldY), velocity.z)) {
            state.steered = new Velocity(state.steered.x(), OUT_OF_WATER, state.steered.z());
            shell.setDeltaMovement(to(state.steered.plus(state.push)));
        }
    }

    /**
     * Hops off the ground toward the keys, or falls until the next hop. Fish, guardians and dolphins hop at random by
     * themselves; that is overwritten. The state remembers the ground, because a dolphin's own hop hides it.
     */
    private static void flop(Mob shell, Player rider, State state, Keys keys) {
        state.steered = state.grounded
                ? MorphMotion.hop(keys, rider.getYRot())
                : MorphMotion.drift(state.steered, keys, rider.getYRot(), !shell.isNoGravity());
        go(shell, state);
        state.push = MorphMotion.fade(state.push);
    }
```

with the constants

```java
    /** The rise that lifts a swimmer over a bank ({@code LivingEntity.jumpOutOfFluid}). */
    private static final double OUT_OF_WATER = 0.3;

    /** The room above a bank that a swimmer needs to climb it ({@code LivingEntity.jumpOutOfFluid}). */
    private static final double OUT_OF_WATER_ROOM = 0.6;
```

In `onTickEnd`, before the `if (shell.canSimulateMovement() ...)`, add the guardian's flag, and the facing and velocity of a shell
this side does not simulate:

```java
        if (!shell.level().isClientSide()) {
            // Only its brain says that a guardian moves, which lays its spikes down on every screen.
            if (shell instanceof Guardian guardian) {
                boolean moved = state.seenAt != null && state.seenAt.distanceToSqr(shell.position()) > MOVED_SQR;
                guardian.setMoving(moved);
            }
            state.seenAt = shell.position();
            if (!shell.canSimulateMovement()) {
                Shells.turnToRider(shell, rider); // a squid turns itself by its velocity, which is zero here
                shell.setDeltaMovement(Vec3.ZERO); // Dolphin.tick adds a hop after travelRidden; travelRidden clears it next tick
            }
        }
```

with `private static final double MOVED_SQR = 1.0E-4;`. `Guardian.setMoving` is public (`Guardian.java:105`, checked).
`travelRidden` already clears this shell's velocity each tick (spec §11.7), so the line changes no knockback behavior; it only stops
a dolphin shell on land from sending a random hop of its own to the rider's game, on top of the hop of `ShellMotion`.

Rewrite the Javadoc of `onTickEnd`: it undoes what a kind did to its own velocity and facing after `travel` (a squid, a bat, a parrot,
a dolphin on land) and records the velocity for `onTickStart`, on the side that simulates the shell; the server of a real rider turns a
shell it does not simulate to its rider and clears that shell's velocity.

`Shells.riddenSpeed` becomes:

```java
    /**
     * The speed a shell is steered at when vanilla moves it: the walking speed of the movement table, for a kind whose
     * own number is meant for water, or else the kind's movement-speed attribute. Not {@code getSpeed()}, which is 0 for a
     * mob whose AI does not run. Morph spec §14 (Steering 2); Morph Movement spec §11.6.
     *
     * @param shell the shell
     * @return the speed for {@code LivingEntity.setSpeed}
     */
    public static float riddenSpeed(LivingEntity shell) {
        double land = ShellMotion.movementOf(shell).map(MorphMovement::land).orElse(0.0);
        return (float) (land > 0.0
                ? land / WALKED_PER_SPEED * ShellMotion.speedFactor(shell)
                : shell.getAttributeValue(Attributes.MOVEMENT_SPEED));
    }
```

with `/** Blocks a second that a walker covers for each 1.0 of its movement speed: a player's 0.1 walks 4.32. */ private static final
double WALKED_PER_SPEED = 43.2;`. That number is for input 1.0 on ground of ordinary friction; if the walking tests come out off by
one common factor, correct the constant and its comment to what the test measures.

- [x] **Step 4: Run the tests**

Run: `./gradlew spotlessApply build`
Expected: BUILD SUCCESSFUL.

Run: `./gradlew runGameTestServer "-PgameTestClasses=ShellSwimmingGameTests,ShellMovementTableGameTests,ShellSteeringGameTests,ShellFlyingGameTests,ShellLifeGameTests"`
Expected: "All N required tests passed". `a_turtle_climbs_a_bank` passes only if the climb code lifts the turtle from the
surface, so check by hand that the turtle then also walks over the bank's edge: the hand-over from `SWIM` to vanilla travel
happens at the lip.

- [x] **Step 5: Commit**

```bash
git add src/main
```

```bash
git commit -m "feat(morph): swim as the water mobs do and flop on land" -- src/main
```

> **As built (`f35f513`):** diverged — the turtle test starts 0.1 higher, because Entity.isFree refuses a box that touches a block with any fluid, and the steering sweep steers each kind for 12 ticks, because a nautilus now walks slowly; reason: the plan's arithmetic, and the new walking speeds.

---

### Task 5: The jump bar

**Files:**

- Create: `src/main/java/io/github/willrieske/spellcraft/mixin/ShellHorseJumpMixin.java`, `src/main/java/io/github/willrieske/spellcraft/mixin/ShellCamelJumpMixin.java`, `src/main/java/io/github/willrieske/spellcraft/mixin/ShellNautilusJumpMixin.java`,
  `src/main/java/io/github/willrieske/spellcraft/gametest/ShellJumpBarGameTests.java`
- Modify: `src/main/java/io/github/willrieske/spellcraft/mixin/ShellSteeringMixin.java` (`spellcraft$shellTurn`), `src/main/java/io/github/willrieske/spellcraft/morph/ShellMotion.java`, `spellcraft.mixins.json`,
  `src/main/java/io/github/willrieske/spellcraft/gametest/SpellcraftGameTests.java`

**Interfaces:**

- Consumes: `MorphMovement.hasJumpBar`, `ShellMotion.State.push`, Task 4's `Mode`, `modeOf`, `swim` and `ShellMotionTestSupport.pool`,
  Task 2's `ShellMotionTestSupport.floor` and `.hold`.
- Produces: `ShellMotion.hasJumpBar(Entity): boolean`, `ShellMotion.addPush(LivingEntity, Vec3)`.

- [x] **Step 1: Write the failing GameTests**

`src/main/java/io/github/willrieske/spellcraft/gametest/ShellJumpBarGameTests.java`:

```java
package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.morph.ShellMotion;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PlayerRideableJumping;

/** The jump strength bar of horse-like shells (Morph Movement spec §6.1 to §6.4). */
final class ShellJumpBarGameTests {
    private static final int FULL = 100;
    private static final int TAP = 0;

    private static final List<EntityType<? extends Mob>> KINDS = List.of(
            EntityTypes.HORSE,
            EntityTypes.DONKEY,
            EntityTypes.MULE,
            EntityTypes.SKELETON_HORSE,
            EntityTypes.ZOMBIE_HORSE,
            EntityTypes.CAMEL,
            EntityTypes.CAMEL_HUSK,
            EntityTypes.NAUTILUS,
            EntityTypes.ZOMBIE_NAUTILUS);

    private ShellJumpBarGameTests() {}

    /** Registers every jump bar test; {@code SpellcraftGameTests} calls it once. */
    static void registerAll() {
        for (EntityType<? extends Mob> type : KINDS) {
            add("has_the_bar_" + ShellMotionTestSupport.kindName(type), helper -> hasTheBar(helper, type));
        }
        add("a_llama_has_no_bar", ShellJumpBarGameTests::aLlamaHasNoBar);
        add("a_full_charge_jumps_higher", ShellJumpBarGameTests::aFullChargeJumpsHigher);
        add("holding_jump_does_not_hop", ShellJumpBarGameTests::holdingJumpDoesNotHop);
        add("a_camel_dashes", ShellJumpBarGameTests::aCamelDashes);
        add("a_nautilus_dashes_in_water", ShellJumpBarGameTests::aNautilusDashesInWater);
        add("a_nautilus_does_not_rise_with_jump", ShellJumpBarGameTests::aNautilusDoesNotRiseWithJump);
        add("a_skeleton_horse_rises_in_water", ShellJumpBarGameTests::aSkeletonHorseRisesInWater);
    }

    private static void add(String name, Consumer<GameTestHelper> body) {
        FangGameTests.addPadded(SHARED, "shell_jump_bar_" + name, body);
    }

    /**
     * Waits until a camel can stand: a camel made without {@code finalizeSpawn} has its last pose change at tick 0 and is in
     * a pose transition until game time 52, so it refuses to move and cannot jump. A world's first ticks fall in that time
     * when only one class of tests runs.
     */
    private static void afterTheCamelCanStand(GameTestHelper helper, Runnable then) {
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(helper.getLevel().getGameTime() > 60, "setup: a camel can stand"))
                .thenExecute(then)
                .thenSucceed();
    }

    /**
     * When an unsaddled mob of this kind is a shell, should be able to jump by the bar; when it is no shell, should not.
     *
     * <p>Method under test: the wrapped {@code isSaddled} call in {@code canJump}
     *
     * <p>Morph Movement spec §6.1, §13.2.
     */
    static void hasTheBar(GameTestHelper helper, EntityType<? extends Mob> type) {
        // Arrange
        Mob shell = MorphTestSupport.shell(helper, type);
        Mob plain = MorphTestSupport.plain(helper, type);

        // Act & Assert
        afterTheCamelCanStand(helper, () -> {
            helper.assertTrue(((PlayerRideableJumping) shell).canJump(), "the shell can");
            helper.assertFalse(((PlayerRideableJumping) plain).canJump(), "the mob without a saddle cannot");
        });
    }

    /**
     * When a llama is a shell, should have no bar, as in Minecraft.
     *
     * <p>Method under test: the wrapped {@code isSaddled} call in {@code canJump}
     *
     * <p>Morph Movement spec §6.4.
     */
    static void aLlamaHasNoBar(GameTestHelper helper) {
        // Arrange & Act
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.LLAMA);

        // Assert
        helper.assertFalse(((PlayerRideableJumping) shell).canJump(), "a llama shell cannot");
        helper.succeed();
    }

    /**
     * Jumps a horse shell with {@code charge} and, 20 ticks later, stores the highest point above its start in
     * {@code height[0]}, then runs {@code then}.
     */
    private static void jump(GameTestHelper helper, int charge, double[] height, Runnable then) {
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.HORSE);
        shell.setNoGravity(false);
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        double[] ground = new double[1];
        BoundVexTestSupport.everyTick(helper, () -> height[0] = Math.max(height[0], shell.getY() - ground[0]));
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(shell.onGround(), "setup: the horse stands"))
                .thenExecute(() -> {
                    ground[0] = shell.getY();
                    height[0] = 0.0;
                    ((PlayerRideableJumping) shell).onPlayerJump(charge);
                })
                .thenExecuteAfter(20, () -> {
                    rider.discard();
                    shell.discard();
                    then.run();
                });
    }

    /**
     * When a horse shell's rider lets go of a full bar, should the horse jump at least a block and a half, and clearly
     * higher than after a tap.
     *
     * <p>Method under test: the kind's own {@code tickRidden}, which {@code ShellSteeringMixin} runs
     *
     * <p>Morph Movement spec §6.2, §13.3.
     */
    static void aFullChargeJumpsHigher(GameTestHelper helper) {
        // Arrange
        ShellMotionTestSupport.floor(helper, 9);
        double[] full = new double[1];
        double[] tap = new double[1];

        // Act and assert
        jump(helper, FULL, full, () -> jump(helper, TAP, tap, () -> {
            helper.assertTrue(full[0] > 1.5, "a full bar jumps high, got " + full[0]);
            helper.assertTrue(tap[0] > 0.1, "a tap jumps a little, got " + tap[0]);
            helper.assertTrue(full[0] > tap[0] + 0.5, "full " + full[0] + " against a tap's " + tap[0]);
            helper.succeed();
        }));
    }

    /**
     * When a horse shell's rider holds jump, should the horse stay on the ground: the bar fills.
     *
     * <p>Method under test: {@link ShellMotion#takesJumpKey}
     *
     * <p>Morph Movement spec §6.2.
     */
    static void holdingJumpDoesNotHop(GameTestHelper helper) {
        // Arrange
        ShellMotionTestSupport.floor(helper, 9);
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.HORSE);
        shell.setNoGravity(false);
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);

        // Act
        ShellMotionTestSupport.hold(helper, rider, 0.0F, 0.0F, true, false);

        // Assert
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(shell.onGround(), "setup: the horse stands"))
                .thenExecuteAfter(10, () -> helper.assertTrue(shell.onGround(), "and still stands"))
                .thenSucceed();
    }

    /**
     * When a camel shell's rider lets go of a full bar, should the camel dash south and have to wait for the next dash.
     *
     * <p>Method under test: the kind's own {@code tickRidden}, which {@code ShellSteeringMixin} runs
     *
     * <p>Morph Movement spec §6.3.
     */
    static void aCamelDashes(GameTestHelper helper) {
        // Arrange
        ShellMotionTestSupport.floor(helper, 9);
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.CAMEL);
        shell.setNoGravity(false);
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        rider.setYRot(0.0F);
        double start = shell.getZ();

        // Act and assert
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(helper.getLevel().getGameTime() > 60, "setup: a camel can stand"))
                .thenWaitUntil(() -> helper.assertTrue(shell.onGround(), "setup: the camel stands"))
                .thenExecute(() -> ((PlayerRideableJumping) shell).onPlayerJump(FULL))
                .thenExecuteAfter(6, () -> {
                    helper.assertTrue(shell.getZ() - start > 2.0, "dashed south, got " + (shell.getZ() - start));
                    helper.assertTrue(((PlayerRideableJumping) shell).getJumpCooldown() > 0, "and must wait");
                })
                .thenSucceed();
    }

    /**
     * When a nautilus shell in water hovers and its rider lets go of a full bar, should the nautilus dash south.
     *
     * <p>Method under test: {@link ShellMotion#addPush}
     *
     * <p>Morph Movement spec §6.3, §13.4.
     */
    static void aNautilusDashesInWater(GameTestHelper helper) {
        // Arrange
        ShellMotionTestSupport.pool(helper, 8);
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.NAUTILUS);
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        rider.setYRot(0.0F);
        rider.setXRot(0.0F);
        double start = shell.getZ();

        // Act and assert
        helper.startSequence()
                .thenExecuteAfter(3, () -> ((PlayerRideableJumping) shell).onPlayerJump(FULL))
                .thenExecuteAfter(
                        6,
                        () -> helper.assertTrue(
                                shell.getZ() - start > 2.0, "dashed south, got " + (shell.getZ() - start)))
                .thenSucceed();
    }

    /**
     * When a nautilus shell is in water and its rider holds jump, should the nautilus stay at its height: the key charges
     * the bar, it does not lift the nautilus.
     *
     * <p>Method under test: {@code ShellMotion.swim}
     *
     * <p>Morph Movement spec §6.3.
     */
    static void aNautilusDoesNotRiseWithJump(GameTestHelper helper) {
        // Arrange
        ShellMotionTestSupport.pool(helper, 3);
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.NAUTILUS);
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        double start = shell.getY();

        // Act
        ShellMotionTestSupport.hold(helper, rider, 0.0F, 0.0F, true, false);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(
                        10,
                        () -> helper.assertTrue(
                                Math.abs(shell.getY() - start) < 0.1, "it stays, moved " + (shell.getY() - start)))
                .thenSucceed();
    }

    /**
     * When a skeleton horse shell is under water and its rider holds jump, should rise: it is the one horse that
     * Minecraft does not let float under a rider.
     *
     * <p>Method under test: {@link ShellMotion#takesJumpKey}
     *
     * <p>Morph Movement spec §6.2, §13.3.
     */
    static void aSkeletonHorseRisesInWater(GameTestHelper helper) {
        // Arrange
        ShellMotionTestSupport.pool(helper, 3);
        Mob shell = MorphTestSupport.shell(helper, EntityTypes.SKELETON_HORSE);
        shell.setNoGravity(false);
        shell.setPos(helper.absoluteVec(MorphTestSupport.HANG.add(0.0, -2.0, 0.0)));
        ServerPlayer rider = MorphTestSupport.simRider(helper, shell);
        double start = shell.getY();

        // Act
        ShellMotionTestSupport.hold(helper, rider, 0.0F, 0.0F, true, false);

        // Assert
        helper.startSequence()
                .thenWaitUntil(
                        () -> helper.assertTrue(shell.getY() > start + 1.0, "rises, got " + (shell.getY() - start)))
                .thenSucceed();
    }
}
```

Register it after `ShellMovementTableGameTests.registerAll();`.

- [x] **Step 2: Run to see it fail**

Run: `./gradlew spotlessApply runGameTestServer "-PgameTestClasses=ShellJumpBarGameTests"`
Expected: FAIL: the bar tests ("the shell can"), the jump and dash tests, and `holding_jump_does_not_hop`.
`a_llama_has_no_bar` and `a_skeleton_horse_rises_in_water` pass already (at HEAD `takesJumpKey` returns true for both kinds); they
guard the new code against a regression. `a_nautilus_does_not_rise_with_jump` fails now (Task 4's `swim` lets the jump key lift
the nautilus) and passes with the `swim` change of Step 4: that is the test's red run.

- [x] **Step 3: The three Mixins**

`src/main/java/io/github/willrieske/spellcraft/mixin/ShellHorseJumpMixin.java`:

```java
package io.github.willrieske.spellcraft.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.willrieske.spellcraft.morph.ShellMotion;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Lets the rider of a horse, donkey or mule shell charge a jump without a saddle. The client shows the jump bar, and both
 * sides accept the jump, only if {@code canJump} and {@code onPlayerJump} find a saddle, and no event covers either. A
 * shell has no saddle and cannot be given one. {@code ShellCamelJumpMixin} and {@code ShellNautilusJumpMixin} do the same
 * for the classes with their own code. {@code require = 1} for each method. Morph Movement spec §6.1, §13.2.
 */
@Mixin(AbstractHorse.class)
abstract class ShellHorseJumpMixin {
    /**
     * A shell with a jump bar counts as saddled when it asks whether it may jump.
     *
     * @param horse the horse
     * @param original whether it wears a saddle
     * @return whether it may jump
     */
    @WrapOperation(
            method = "canJump",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/animal/equine/AbstractHorse;isSaddled()Z"),
            require = 1)
    @SuppressWarnings("UnusedMethod") // invoked by Mixin at runtime, not by Java code
    private boolean spellcraft$shellCanJump(AbstractHorse horse, Operation<Boolean> original) {
        return ShellMotion.hasJumpBar(horse) || original.call(horse);
    }

    /**
     * The same when the rider lets go of the key.
     *
     * @param horse the horse
     * @param original whether it wears a saddle
     * @return whether the jump counts
     */
    @WrapOperation(
            method = "onPlayerJump",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/animal/equine/AbstractHorse;isSaddled()Z"),
            require = 1)
    @SuppressWarnings("UnusedMethod") // invoked by Mixin at runtime, not by Java code
    private boolean spellcraft$shellJumps(AbstractHorse horse, Operation<Boolean> original) {
        return ShellMotion.hasJumpBar(horse) || original.call(horse);
    }
}
```

`src/main/java/io/github/willrieske/spellcraft/mixin/ShellNautilusJumpMixin.java` is the same class body with `AbstractNautilus`
(`net.minecraft.world.entity.animal.nautilus.AbstractNautilus`) in place of `AbstractHorse` everywhere, the targets
`Lnet/minecraft/world/entity/animal/nautilus/AbstractNautilus;isSaddled()Z`, the handler names `spellcraft$shellCanDash` and
`spellcraft$shellDashes`, the parameter `nautilus`, and this class comment: "Lets the rider of a nautilus shell charge a dash without
a saddle, as {@code ShellHorseJumpMixin} does for a horse: this class has its own {@code canJump} and {@code onPlayerJump}."

`src/main/java/io/github/willrieske/spellcraft/mixin/ShellCamelJumpMixin.java` has only the `onPlayerJump` handler, on `Camel`
(`net.minecraft.world.entity.animal.camel.Camel`), target `Lnet/minecraft/world/entity/animal/camel/Camel;isSaddled()Z`, name
`spellcraft$shellCamelDashes`, parameter `camel`, and this class comment: "Lets the rider of a camel shell charge a dash without a
saddle: {@code Camel.onPlayerJump} asks for the saddle before {@code AbstractHorse} does. Its {@code canJump} asks only
{@code AbstractHorse}'s, which {@code ShellHorseJumpMixin} answers."

Confirm each owner in the target with `javap -c` on the class in `build/moddev/artifacts` if a Mixin fails to apply. In
`src/main/resources/spellcraft.mixins.json`, add `"ShellCamelJumpMixin"` after `"ShellBedReachMixin"`, `"ShellHorseJumpMixin"` after
`"ShellHealthBarMixin"`, and `"ShellNautilusJumpMixin"` after `"ShellInventoryPacketsMixin"`.

- [x] **Step 4: Run the kind's own `tickRidden`**

`ShellMotion`:

```java
    /**
     * Whether {@code entity} is a shell of a kind with Minecraft's jump strength bar. Morph Movement spec §6.1.
     *
     * @param entity any entity
     * @return whether its rider charges jumps
     */
    public static boolean hasJumpBar(Entity entity) {
        return Shells.isShell(entity)
                && MorphMovement.hasJumpBar(EntityType.getKey(entity.getType()).toString());
    }

    /**
     * Adds what a kind's own code gave a swimming shell (a nautilus's dash) to its push. A shell that vanilla moves keeps
     * it in its velocity. On the first tick in water the dash is in the velocity that {@code enter} takes over, so it is
     * not added here.
     *
     * @param vehicle the shell
     * @param dash the velocity that was added
     */
    public static void addPush(LivingEntity vehicle, Vec3 dash) {
        if (vehicle instanceof Mob shell && !dash.equals(Vec3.ZERO)) {
            State state = stateOf(shell);
            if (state.mode != Mode.WALK) {
                state.push = state.push.plus(of(dash));
            }
        }
    }
```

`takesJumpKey` starts with (imports `net.minecraft.tags.EntityTypeTags`,
`net.minecraft.world.entity.animal.nautilus.AbstractNautilus`); add to its Javadoc: "A kind with a jump bar gets the key only in a
liquid, and not a nautilus or a kind that floats when ridden.":

```java
        if (hasJumpBar(shell)) {
            // The key charges the bar. Only a skeleton horse still needs it in water: it does not float under a rider.
            return shell.isInLiquid()
                    && !(shell instanceof AbstractNautilus)
                    && !shell.is(EntityTypeTags.CAN_FLOAT_WHILE_RIDDEN);
        }
```

and a nautilus must not rise by jump either: in `swim`, the keys passed to `wanted` are
`hasJumpBar(shell) ? new Keys(keys.strafe(), keys.forward(), false, keys.sneak()) : keys`.

`ShellSteeringMixin.spellcraft$shellTurn`'s body:

```java
        if (ShellMotion.hasJumpBar(vehicle)) {
            // The kind's own code runs the charged jump; the turn after it is the shell's.
            Vec3 before = vehicle.getDeltaMovement();
            original.call(vehicle, controller, riddenInput);
            ShellMotion.addPush(vehicle, vehicle.getDeltaMovement().subtract(before));
            Shells.turnToRider(vehicle, controller);
        } else if (Shells.isShell(vehicle)) {
            Shells.turnToRider(vehicle, controller);
        } else {
            original.call(vehicle, controller, riddenInput);
        }
```

In that class's comment, replace the sentence that starts with "A shell of a rideable kind therefore" and ends with "in this piece."
(it spans three lines: "A shell of a" / "rideable kind therefore ... walks alike in" / "this piece.") with "A shell of a rideable kind therefore
does not use its own ridden code, but for the kinds with a jump bar, whose {@code tickRidden} runs the charged jump (Morph Movement
spec §13)." Change the handler Javadoc of `spellcraft$shellTurn` to: "A shell turns to its rider. It takes the jump key only if
the kind has no jump bar."

- [x] **Step 5: Run the tests**

Run: `./gradlew spotlessApply build`
Expected: BUILD SUCCESSFUL.

Run: `./gradlew runGameTestServer "-PgameTestClasses=ShellJumpBarGameTests,ShellSteeringGameTests,ShellSwimmingGameTests,ShellMountGameTests"`
Expected: "All N required tests passed".

- [x] **Step 6: Commit**

```bash
git add src/main
```

```bash
git commit -m "feat(morph): give horse, camel and nautilus shells the jump strength bar" -- src/main
```

> **As built (`327d9c7`):** diverged — hasTheBar also calls onPlayerJump and reads the pending jump by reflection, a test shows that a nautilus dash ends, and ShellMotion.addPush got a comment on the stale push; reason: the review of this task asked for them after `65a6d8f`.

---

### Task 6: No Levitation for a shulker shell

**Files:**

- Modify: `src/main/java/io/github/willrieske/spellcraft/morph/ShellEffects.java`, `src/main/java/io/github/willrieske/spellcraft/morph/Morphing.java` (`become`, `canBeAffected`), `src/main/java/io/github/willrieske/spellcraft/gametest/ShellEffectGameTests.java`

**Interfaces:**

- Produces: `ShellEffects.refuses(Mob, MobEffectInstance): boolean`.

- [x] **Step 1: Write the failing GameTests** in `ShellEffectGameTests`, registered with its `add`:

```java
        add("a_shulker_shell_refuses_levitation", ShellEffectGameTests::aShulkerShellRefusesLevitation);
        add("becoming_a_shulker_ends_levitation", ShellEffectGameTests::becomingAShulkerEndsLevitation);
        add("a_forced_levitation_leaves_a_shulker_shell", ShellEffectGameTests::aForcedLevitationLeaves);
```

```java
    /**
     * When Levitation is given to a shulker shell and to its rider, should neither have it; the rider of a cow shell
     * should.
     *
     * <p>Method under test: {@link ShellEffects#onApplicable}
     *
     * <p>Morph Movement spec §6.5.
     */
    static void aShulkerShellRefusesLevitation(GameTestHelper helper) {
        // Arrange
        Mob shulker = MorphTestSupport.shell(helper, EntityTypes.SHULKER);
        ServerPlayer rider = MorphTestSupport.rider(helper, shulker);
        ServerPlayer cowRider = MorphTestSupport.rider(helper, MorphTestSupport.shell(helper, EntityTypes.COW));

        // Act
        shulker.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 200));
        rider.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 200));
        cowRider.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 200));

        // Assert
        helper.assertFalse(rider.hasEffect(MobEffects.LEVITATION), "the rider refuses it");
        helper.assertFalse(shulker.hasEffect(MobEffects.LEVITATION), "the shell refuses it");
        helper.assertTrue(cowRider.hasEffect(MobEffects.LEVITATION), "a cow's rider has it");
        helper.succeed();
    }

    /**
     * When a player with Levitation becomes a shulker, should have lost it at once.
     *
     * <p>Method under test: {@link Morphing#morph}
     *
     * <p>Morph Movement spec §6.5.
     */
    static void becomingAShulkerEndsLevitation(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MorphTestSupport.morpher(helper);
        player.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 200));

        // Act
        morphedInto(helper, player, EntityTypes.SHULKER);

        // Assert
        helper.assertFalse(player.hasEffect(MobEffects.LEVITATION), "the effect is gone");
        helper.succeed();
    }

    /**
     * When Levitation is forced on the rider of a shulker shell (no event asks), should the rider and the shell be
     * without it two ticks later.
     *
     * <p>Method under test: {@link ShellEffects#onRiderTick}
     *
     * <p>Morph Movement spec §6.5.
     */
    static void aForcedLevitationLeaves(GameTestHelper helper) {
        // Arrange
        Mob shulker = MorphTestSupport.shell(helper, EntityTypes.SHULKER);
        ServerPlayer rider = MorphTestSupport.rider(helper, shulker);

        // Act
        rider.forceAddEffect(new MobEffectInstance(MobEffects.LEVITATION, 200), null);

        // Assert
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    helper.assertFalse(rider.hasEffect(MobEffects.LEVITATION), "the rider lost it");
                    helper.assertFalse(shulker.hasEffect(MobEffects.LEVITATION), "and the shell has no copy");
                })
                .thenSucceed();
    }
```

- [x] **Step 2: Run to see them fail**

Run: `./gradlew spotlessApply runGameTestServer "-PgameTestClasses=ShellEffectGameTests"`
Expected: the three new tests FAIL ("the rider refuses it", "the effect is gone", "the rider lost it").

Add `import io.github.willrieske.spellcraft.morph.Morphing;` to `ShellEffectGameTests` (the Javadoc link of the second test names
it). The class's own private `morphedInto` and `MorphTestSupport.morpher` serve the second test, so it needs no `CompoundTag`.

- [x] **Step 3: Write the rule**

Import `net.minecraft.world.effect.MobEffects` and `net.minecraft.world.entity.monster.Shulker` in `ShellEffects`. Add to the
Javadoc of `onApplicable` "and Levitation in a shulker shell (Morph Movement spec §6.5)", and in the class comment, where it says
the rider refuses what the shell's kind is immune to, the same words.

`ShellEffects`:

```java
    /**
     * Whether a shell's rider cannot have an effect: what the shell's kind is immune to, and Levitation for a shulker,
     * which gives it to others. Morph spec §6.19; Morph Movement spec §6.5.
     *
     * @param shell the shell
     * @param effect the effect
     * @return whether it is refused
     */
    // CommonHooks.canMobEffectBeApplied would post Applicable for the shell, which onApplicable hands to the rider
    @SuppressWarnings("deprecation")
    static boolean refuses(Mob shell, MobEffectInstance effect) {
        return !shell.canBeAffected(effect) || (shell instanceof Shulker && effect.is(MobEffects.LEVITATION));
    }
```

`onApplicable` asks `shell != null && refuses(shell, event.getEffectInstance())`, and loses its own `@SuppressWarnings` and comment.
`onRiderTick`, before `share(rider, shell)`:

```java
                if (shell instanceof Shulker && rider.hasEffect(MobEffects.LEVITATION)) {
                    rider.removeEffect(MobEffects.LEVITATION); // forced on, past the event
                }
```

(`removeEffect` posts `MobEffectEvent.Remove` even when the rider has no effect, and another mod can cancel it; asking first
keeps it to one event when there is something to remove.)

`Morphing.become` asks `if (ShellEffects.refuses(shell, effect))`; delete `Morphing.canBeAffected`. `MobEffectInstance.is(Holder)`
exists (`MobEffectInstance.java:353`).

- [x] **Step 4: Run the tests**

Run: `./gradlew spotlessApply build runGameTestServer "-PgameTestClasses=ShellEffectGameTests,MorphingGameTests,MorphChangeGameTests"`
Expected: "All N required tests passed".

- [x] **Step 5: Commit**

```bash
git add src/main
```

```bash
git commit -m "feat(morph): refuse levitation in a shulker shell" -- src/main
```

> **As built (`9c56df9`):** diverged — the test method is named aForcedLevitationLeavesAShulkerShell; reason: it matches its registered id, as the review of this task asked after `5036eed`.

---

### Task 7: The flying style on the client

**Files:**

- Create: `src/main/java/io/github/willrieske/spellcraft/client/morph/FlyingStyleSetting.java`
- Modify: `src/main/java/io/github/willrieske/spellcraft/client/ClientConfig.java`, `src/main/java/io/github/willrieske/spellcraft/client/SpellcraftClient.java`, `src/main/java/io/github/willrieske/spellcraft/client/morph/MorphInfoScreen.java`,
  `src/main/resources/assets/spellcraft/lang/en_us.json`, `src/pictures/java/io/github/willrieske/spellcraft/pictures/Scene.java`,
  `src/pictures/java/io/github/willrieske/spellcraft/pictures/PictureSession.java`,
  `src/test/java/io/github/willrieske/spellcraft/client/morph/MorphInfoScreenTest.java`, `src/test/java/io/github/willrieske/spellcraft/SpellAssetsTest.java`

**Interfaces:**

- Consumes: Task 2's `FlyingStyles.useSource` (and `FlyingStyles.of`, which the client's answer feeds), `FlyingStyleList.toggled`, `MorphMovement.of`.
- Produces: `FlyingStyleSetting.of(EntityType<?>): Style`, `FlyingStyleSetting.toggle(EntityType<?>): Style`.

`MorphInfoScreenTest` pins the layout of the Abilities window and `SpellAssetsTest` pins the lang keys (both are changed in this task);
the rest of the code is reached only by `runData` (it loads and registers the classes) and the pictures; the list logic is Task 1's.

- [x] **Step 1: The config value**

Imports: `java.util.List` in `ClientConfig`. In `ClientConfig`: a field `private static final ModConfigSpec.ConfigValue<List<? extends String>> FLY_WHERE_YOU_LOOK;`, and in the
static block after `builder.pop();`:

```java
        builder.push("morph");
        FLY_WHERE_YOU_LOOK = builder.comment(
                        "The flying mobs that fly where you look instead of level, as ids such as minecraft:phantom."
                                + " The X key and the button on a mob's page change this list.")
                .defineListAllowEmpty(
                        "flyWhereYouLook", List::of, () -> "minecraft:phantom", value -> value instanceof String);
        builder.pop();
```

and:

```java
    /**
     * The kinds that fly where their rider looks. Morph Movement spec §3.1.
     *
     * @return their registry ids; other text in the file is harmless
     */
    public static List<? extends String> flyWhereYouLook() {
        return FLY_WHERE_YOU_LOOK.get();
    }

    /**
     * Changes the kinds that fly where their rider looks, and saves the file.
     *
     * @param kinds their registry ids
     */
    public static void setFlyWhereYouLook(List<String> kinds) {
        FLY_WHERE_YOU_LOOK.set(kinds);
        FLY_WHERE_YOU_LOOK.save();
    }
```

The class comment "Per-player visual settings." becomes "Per-player settings."

- [x] **Step 2: `FlyingStyleSetting`**

```java
package io.github.willrieske.spellcraft.client.morph;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.willrieske.spellcraft.Spellcraft;
import io.github.willrieske.spellcraft.client.ClientConfig;
import io.github.willrieske.spellcraft.client.evoking.EvokingKeys;
import io.github.willrieske.spellcraft.morph.Shells;
import io.github.willrieske.spellcraft.spell.rules.FlyingStyleList;
import io.github.willrieske.spellcraft.spell.rules.MorphMotion.Style;
import io.github.willrieske.spellcraft.spell.rules.MorphMovement;
import java.util.Locale;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;

/**
 * The flying style of each kind: a setting of this player's own game, switched by a key or on the kind's page. The game
 * works out its own shell's movement, so the server needs to know nothing. Morph Movement spec §3.
 */
@EventBusSubscriber(modid = Spellcraft.MODID, value = Dist.CLIENT)
public final class FlyingStyleSetting {
    /**
     * Switches the style of the kind the player is in. Default X, which Will chose although it is also Creative's "Load
     * Hotbar Activator" (Morph Movement spec §3.5).
     */
    public static final KeyMapping KEY = new KeyMapping(
            "key.spellcraft.flying_style",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYBOARD,
            InputConstants.KEY_X,
            EvokingKeys.CATEGORY);

    private FlyingStyleSetting() {}

    /**
     * Whether a kind has a style: only the kinds that fly do.
     *
     * @param kind the kind
     * @return whether it flies
     */
    static boolean has(EntityType<?> kind) {
        return MorphMovement.of(id(kind)).filter(MorphMovement::flies).isPresent();
    }

    /**
     * The style of a kind.
     *
     * @param kind the kind
     * @return its style, Level unless the player switched it
     */
    public static Style of(EntityType<?> kind) {
        return ClientConfig.flyWhereYouLook().contains(id(kind)) ? Style.LOOK : Style.LEVEL;
    }

    /**
     * Switches the style of a kind and saves it.
     *
     * @param kind the kind
     * @return the new style
     */
    static Style toggle(EntityType<?> kind) {
        ClientConfig.setFlyWhereYouLook(FlyingStyleList.toggled(ClientConfig.flyWhereYouLook(), id(kind)));
        return of(kind);
    }

    /**
     * The key of a text about a style: the prefix, which ends in a dot, then the style's name. The prefix ends in a dot
     * so that {@code SpellAssetsTest} leaves the literal alone; the keys built from it are checked there by style.
     *
     * @param prefix the first part of the key, ending in a dot
     * @param style the style, whose name ends the key
     * @return the key
     */
    static String key(String prefix, Style style) {
        return prefix + style.name().toLowerCase(Locale.ROOT);
    }

    /**
     * A translated text about a style.
     *
     * @param prefix the first part of the key, ending in a dot
     * @param style the style, whose name ends the key
     * @param args the text's values
     * @return the text
     */
    static Component text(String prefix, Style style, Object... args) {
        return Component.translatable(key(prefix, style), args);
    }

    private static String id(EntityType<?> kind) {
        return EntityType.getKey(kind).toString();
    }

    /**
     * Registers the key.
     *
     * @param event the key registration
     */
    @SubscribeEvent
    public static void onRegisterKeys(RegisterKeyMappingsEvent event) {
        event.register(KEY);
    }

    /**
     * Switches the style on a press, and says so above the hotbar. A press does nothing for a player who is in no flying
     * kind.
     *
     * @param event the client's end of tick
     */
    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        while (KEY.consumeClick()) {
            LocalPlayer player = Minecraft.getInstance().player;
            Mob shell = player == null ? null : Shells.shellOf(player);
            if (player != null && shell != null && has(shell.getType())) {
                Style style = toggle(shell.getType());
                player.sendOverlayMessage(
                        text("message.spellcraft.morph.flying.", style, shell.getType().getDescription()));
            }
        }
    }
}
```

`SpellcraftClient`'s constructor, after `registerConfig`: `FlyingStyles.useSource(FlyingStyleSetting::of);` (import
`io.github.willrieske.spellcraft.morph.FlyingStyles`).

`en_us.json`, in four places (each line ends with a comma, as each has a line after it):

- after `"key.spellcraft.morph_library"`:

```json
  "key.spellcraft.flying_style": "Morph: Flying Style",
```

- after `"gui.spellcraft.morph.info.coming_soon"`:

```json
  "gui.spellcraft.morph.info.flies": "Flies",
  "gui.spellcraft.morph.info.swims": "Swims",
  "gui.spellcraft.morph.info.more_soon": "More coming soon",
  "gui.spellcraft.morph.flying.level": "Fly: level",
  "gui.spellcraft.morph.flying.look": "Fly: look",
  "gui.spellcraft.morph.flying.tip.level": "Forward keeps your height, as in Creative. Click to fly where you look.",
  "gui.spellcraft.morph.flying.tip.look": "Forward flies where you look, up and down too. Click to stay level.",
```

- after `"message.spellcraft.morph.too_big"`:

```json
  "message.spellcraft.morph.flying.level": "%s: fly level",
  "message.spellcraft.morph.flying.look": "%s: fly where you look",
```

- after `"spellcraft.configuration.transitionSeconds"`, for the config screen:

```json
  "spellcraft.configuration.morph": "Morph",
  "spellcraft.configuration.flyWhereYouLook": "Mobs that fly where you look",
```

Every literal here that looks like a key and does not end in a dot is checked by `SpellAssetsTest.morphKeysAreInTheLangFile`
(it reads every file under `morph/`); the keys built from a prefix are not, so add to `SpellAssetsTest` a test of them, in the style
of `morphInfoKeysBuiltFromIdsAreInTheLangFile` (the same `lang` text and `assertInLang`; import
`io.github.willrieske.spellcraft.spell.rules.MorphMotion` and `java.util.Locale`):

```java
    /**
     * When the flying style's texts are built from a prefix and a style (the client's {@code FlyingStyleSetting}), should
     * the lang file have the button's text, its tooltip and the overlay message of every style.
     *
     * <p>Method under test: the lang file against {@code FlyingStyleSetting.key}
     *
     * <p>Morph Movement spec §3.
     */
    @Test
    void flyingStyleKeysBuiltFromPrefixesAreInTheLangFile() throws IOException {
        // Arrange
        String lang = Files.readString(ASSETS.resolve("lang/en_us.json"));
        Set<String> names = new TreeSet<>();
        for (MorphMotion.Style style : MorphMotion.Style.values()) {
            String name = style.name().toLowerCase(Locale.ROOT);
            names.add("gui.spellcraft.morph.flying." + name);
            names.add("gui.spellcraft.morph.flying.tip." + name);
            names.add("message.spellcraft.morph.flying." + name);
        }

        // Act & Assert
        assertInLang(lang, names);
    }
```

In `morphInfoKeysBuiltFromIdsAreInTheLangFile`, change `.contains("rank", "abilities")` to
`.contains("rank", "abilities", "flies", "swims", "more_soon", "coming_soon")`.

- [x] **Step 3: The Abilities window**

`MorphInfoScreen`: imports `io.github.willrieske.spellcraft.spell.rules.MorphMotion`,
`io.github.willrieske.spellcraft.spell.rules.MorphMovement` and `net.minecraft.client.gui.components.Tooltip` (no `java.util.Locale`).
Constants, with the rows of the Abilities window counted from `ROWS_Y` (the code and `MorphInfoScreenTest` use these numbers and no others):

```java
    static final int FLIES_Y = 20;
    static final int STYLE_Y = 32;
    static final int STYLE_HEIGHT = 16;
    static final int MORE_Y = 54;
    static final int PLAIN_Y = 36;
```

and a field `private @Nullable Button style;`. In `init`, create the style button before `back` (add it before the Back button, so
that Tab goes from the button to Back, in the order of the screen):

```java
        style = addRenderableWidget(Button.builder(Component.empty(), button -> {
                    FlyingStyleSetting.toggle(pages.current());
                    showStyle();
                })
                .bounds(left + ABILITIES_X + 4, top + ROWS_Y + STYLE_Y, ABILITIES_WIDTH - 8, STYLE_HEIGHT)
                .build());
```

at the end of `rebuild()`: `showStyle();`, and:

```java
    /** The style button: only for a flying kind the player has. Morph Movement spec §3.3. */
    private void showStyle() {
        if (style == null) {
            return;
        }
        EntityType<?> kind = pages.current();
        boolean shown = owned && FlyingStyleSetting.has(kind);
        style.setVisible(shown); // the widget's field is protected: use the public method
        if (shown) {
            MorphMotion.Style now = FlyingStyleSetting.of(kind);
            style.setMessage(FlyingStyleSetting.text("gui.spellcraft.morph.flying.", now));
            style.setTooltip(Tooltip.create(FlyingStyleSetting.text("gui.spellcraft.morph.flying.tip.", now)));
        }
    }
```

In `extractRenderState`, the line that draws `coming_soon` becomes `drawAbilities(graphics, window);`. Each label literal stands in
a `label("...")` call of its own, so that `SpellAssetsTest` finds it (it does not read a ternary):

```java
    /** What the kind can do, for a kind the player has; the rest is still to come. Morph Movement spec §3.4. */
    private void drawAbilities(GuiGraphicsExtractor graphics, int middle) {
        Optional<MorphMovement> movement =
                owned ? MorphMovement.of(EntityType.getKey(pages.current()).toString()) : Optional.empty();
        if (movement.isPresent()) {
            Component does = movement.get().flies() ? label("flies") : label("swims");
            centered(graphics, does, middle, top + ROWS_Y + FLIES_Y);
        }
        // A flying kind has the button between its "Flies" and the rest; a swimmer has no button and no gap
        int y = top + ROWS_Y + (movement.filter(MorphMovement::flies).isPresent() ? MORE_Y : PLAIN_Y);
        Component rest = owned ? label("more_soon") : label("coming_soon");
        for (FormattedText line : font.splitIgnoringLanguage(rest, ABILITIES_WIDTH - 4)) {
            centered(graphics, Component.literal(line.getString(Integer.MAX_VALUE)), middle, y);
            y += LINE;
        }
    }
```

`label(String)` is the class's existing private static method; it returns a `Component` (`MorphInfoScreen.java:204`).

In `MorphInfoScreenTest.theAreasDoNotOverlap` (same Arrange/Act/Assert style), add:

```java
        assertThat(MorphInfoScreen.STYLE_Y + MorphInfoScreen.STYLE_HEIGHT)
                .as("the style button is inside the Abilities window")
                .isLessThanOrEqualTo(MorphInfoScreen.ABILITIES_HEIGHT);
        assertThat(MorphInfoScreen.FLIES_Y + MorphInfoScreen.LINE).isLessThanOrEqualTo(MorphInfoScreen.STYLE_Y);
        assertThat(MorphInfoScreen.STYLE_Y + MorphInfoScreen.STYLE_HEIGHT).isLessThanOrEqualTo(MorphInfoScreen.MORE_Y);
        assertThat(MorphInfoScreen.MORE_Y + 2 * MorphInfoScreen.LINE)
                .as("two lines of More coming soon")
                .isLessThanOrEqualTo(MorphInfoScreen.ABILITIES_HEIGHT);
        assertThat(MorphInfoScreen.FLIES_Y + MorphInfoScreen.LINE).isLessThanOrEqualTo(MorphInfoScreen.PLAIN_Y);
```

A click on the button must not fall through to the family tree: the button lies right of it, so `relativeAt` answers null there
(the widest row ends at `8 + 56 + 5 * 18 = 154`, the window starts at 164).

- [x] **Step 4: Pictures of the window**

`Scene.Show` gets `/** The page about a bee, which flies. */ FLYER_PAGE` and `/** The page about a cod, which swims. */ SWIMMER_PAGE`,
both with `PAGE`'s size; two scenes beside `page`: `adult("page-flyer", EntityTypes.WOLF, WOLF_ARMOR, 0, 0.35F, 3, Show.FLYER_PAGE)` and
the same as `page-swimmer` with `SWIMMER_PAGE`; `PictureSession`'s screen switch answers `new MorphInfoScreen(EntityTypes.BEE)` and
`new MorphInfoScreen(EntityTypes.COD)`. The zombie's `page` is the plain kind. The session gives the player the zombie for `PAGE`
through the constant `COLLECTED` in `PictureSession` (read by `prepareWorld`): add `EntityTypes.BEE` and `EntityTypes.COD` to it, and
change its Javadoc ("the zombie with two of its relatives"): the library's first rows now also hold a bee and a cod. The library
has two more owned kinds then, so `library.png` and its "Collected N of M" line change (Task 8 keeps the new one). `ChoiceTest` needs
no change.

- [x] **Step 5: Check it**

Run: `./gradlew spotlessApply build runData`
Expected: BUILD SUCCESSFUL; `runData` proves that the client classes load and the key registers.

- [x] **Step 6: Commit**

```bash
git add src
```

```bash
git commit -m "feat(morph): choose for each flying mob whether it flies level or where you look" -- src
```

> **As built (`66ed729`):** diverged — FlyingStyles starts without a source and falls back to Level, the runData check FlyingStyleSourceCheck was added, several presses of the key in one tick switch once or not at all, and ClientConfig says what a non-text entry does; reason: the review of this task found that nothing would notice a missing source and that queued presses switched one by one.

---

### Task 8: Pictures, mutation tests and docs

**Files:**

- Modify: `docs/mutation-testing.md`, `docs/playtest-checklist.md`, `docs/api-notes.md`, `docs/pictures.md` (if it lists the scenes),
  `README.md`, `CLAUDE.md`, `src/main/templates/META-INF/neoforge.mods.toml`,
  `docs/superpowers/specs/morph/2026-11-13-morph-core-design.md`, `docs/superpowers/specs/morph/2026-12-25-morph-part-5-design.md`,
  `docs/superpowers/specs/morph/2026-12-29-morph-movement-design.md`, `docs/images/morph`

- [x] **Step 1: Mutation tests**

Run: `./gradlew pitest` (in the background, it takes minutes). Kill each surviving mutant in `MorphMotion`, `MorphMovement` and
`FlyingStyleList` with a test, or record it in `docs/mutation-testing.md` as equivalent with its reason, in that file's format.

- [x] **Step 2: Pictures**

Run: `./gradlew runPictures`, copy the whole `build/pictures` folder aside (each run deletes the pictures before it), then
`./gradlew runPictures "-PpictureKinds=ender_dragon,walking_ender_dragon,bee,phantom,squid,cod,horse"`. Open every picture. Check:
"Flies", the button and "More coming soon" inside the window with nothing cut; "Swims" for the cod; the zombie's page without a
button; the dragon's wings in different places in the walk's frames (they beat even when the shell hovers: the walk picture sets
`player.zza = 1`, and the new movement reads the keys through `ShellMotion.keysOf`, so the picture does not show forward flight, and the
playtest item judges that). Copy `library.png` (it changed: Task 7 adds a bee and a cod to the collected kinds), `page.png`,
`page-flyer.png`, `page-swimmer.png` and any other picture that changed to `docs/images/morph`. A thing that is missing is a fault to
fix. Put the same words about forward flight in the pull request's "what only the tester can judge" line.

- [x] **Step 3: Docs**

- `docs/playtest-checklist.md`: a section `## Morph (Movement: flying, swimming, the jump bar)` before `## Evoking corrections`, in the
  style of the Part 5 section, one checkbox per item: take off and land as a bee; each flying kind's feel and speed; the same for each
  swimmer; both styles as a phantom, by X and by the button, and that the style is kept after a restart; X in Survival, in Creative
  with a saved hotbar, and as a cow (nothing); the message above the hotbar after X ("Phantom: fly where you look"); Controls lists the
  key under Spellcraft and shows the clash with "Load Hotbar Activator"; the button's tooltip text; the button on the page of a flying
  kind the player has but is not in; a page of a flying kind the player does not have shows only "Coming soon"; the dragon through a
  hill (the server accepts the moves: `theServerAcceptsARealRidersMovesThroughAWall` proves it, so here only any jerk or
  pull-back is judged), at a hillside from above, landing on grass (no pit), at obsidian, with `/gamerule` mob griefing off; its wings
  and neck in flight; flops of a cod, a squid, a dolphin; a dolphin's leap; a dolphin shell on land hops only as `ShellMotion` hops
  (no second, random hop); a turtle climbing out; walking as a frog and an axolotl; the jump bar as a horse, a camel and a nautilus,
  with and without the locator bar; a skeleton horse in deep water; a shulker shell hit by a shulker bullet; a hit while flying (does it
  push you, or stop you for a moment? The answer of §37 says which to expect); changing back high up after a long descent, and just
  above the ground; a second player watching a bat, a squid, a guardian and the dragon; a dedicated server with `allow-flight=false`,
  hovering for ten seconds as a bee, a blaze and a vex. Where an older item says that squid stand still, that the dragon's wings are
  still or that it is pulled back from blocks, correct it. Also an item "to know", not a fault: a skeleton horse that stands on the
  bottom of shallow water keeps rising with the jump key, but its charged jump never fires (`takesJumpKey` hands it the key, and
  `AbstractHorse.tickRidden` runs the jump only while the horse is not jumping).
- `docs/api-notes.md`: Task 2, Step 3 created `## 37. Morph Movement (2026-12-29)` with the knockback answer. Add the facts this plan
  used and their `file:line` in `build/mc-src`: `travelRidden`'s calls, what each kind does to its own velocity, the fall distance of
  vehicle moves, the floating check, `isSaddled` in the jump methods, `can_float_while_ridden`, what `flapTime` drives. Copy the
  knockback answer into the playtest item above. Mark the 2026-12-19 decision in §29, "Floating vehicles" (that `Shells.apply` gives
  three kinds the no-gravity flag, with its three tests), as replaced by `ShellFloatingMixin` and by section 37.
- `CLAUDE.md`: add the line "Morph piece 2, part 1 (movement): `docs/superpowers/specs/morph/2026-12-29-morph-movement-design.md` ("the
  movement spec"). Code cites it as `Morph Movement spec §2.1`." after the Part 5 line at the top; in the Mixin rule,
  "Morph piece 2 part 1 adds four common Mixins, no packet and no synced attachment", with `ShellFloatingMixin`, `ShellHorseJumpMixin`,
  `ShellCamelJumpMixin` and `ShellNautilusJumpMixin` and a clause on why each has no event, and that `ShellSteeringMixin` also wraps
  `travel`.
- `README.md` and the mod description: morphed players fly and swim; X switches the flying style; the jump bar. The client config
  (`config/spellcraft-client.toml`, section `morph`, option `flyWhereYouLook`) lists the mobs that fly where you look.
- Core spec: correct in place what the movement spec's "Amends" line lists (§5's Abilities row, §6.12, §6.19, §9, §14 Steering and
  Special kinds, §16, §18), mark §20 rows 17 to 20 as closed by piece 2 part 1, and add a section 25 "Piece 2, part 1 notes" with where
  the build differs. Part 5 spec §2.3: the Abilities row.
- Movement spec: correct §17's order to this plan's, record under a new section 18 "As built" what differs, and set its Status by the
  form in `~/.claude/development-methodology.md`; the same for this plan's Status. (Other edits of the movement spec are made
  outside this plan.)

- [x] **Step 4: Check and commit**

Run: `./gradlew build` and `python -m unittest discover -s scripts -p "test_*.py"`
Expected: both pass.

```bash
git add docs README.md CLAUDE.md src
```

```bash
git commit -m "docs(morph): describe flying, swimming and the jump bar" -- docs README.md CLAUDE.md src
```

> **As built (`6eaa576`):** diverged — the Part 3 and Part 4 specs also got corrections; reason: a review found older sentences there that contradicted the build.

---

## Self-review

- **Spec coverage:** §2 Task 2; §3 Task 7; §4 and §12 Task 3; §5 Task 4; §6.1 to §6.4 and §13 Task 5; §6.5 and §14 Task 6; §7 Task 1;
  §8 docs; §11.7 Task 2 (Step 3) and Task 8 (the playtest item); §12.4 Task 3 (`theServerAcceptsARealRidersMovesThroughAWall`; the feel
  is a playtest item); §15 in `modeOf` (sleep), `DragonFlight.onTick` (dying) and `Flight.GROUNDED` (login); §16 in each task.
- **Known risk:** the numbers `EASE`, `HOP_*` and `WALKED_PER_SPEED` are guesses that the GameTests measure.

## Divergence index

<!-- generated by plan_map.py --write-index; do not edit -->

| Task | SHA | Divergence |
|---|---|---|
| 2 | `1486140` | the test methods that take the private record Kind are private, and three tests were added (a hit's velocity, a zero velocity, the bee's jump key); reason: Error Prone's ExposedPrivateType, and review round 1. The controller ruled that onTickStart keeps the difference for an absolute velocity packet, as vanilla does for a ridden vehicle. |
| 3 | `e4ede15` | CommonHooks.canEntityDestroy is taken apart so that the cheap rules and the rider's rights are asked before the event, breakAhead suppresses a deprecation warning, and three tests were added (a listener's veto, the diagonal corner, a start inside an unbreakable block); reason: review round 1 (cost beside protected land) and -Werror. |
| 4 | `f35f513` | the turtle test starts 0.1 higher, because Entity.isFree refuses a box that touches a block with any fluid, and the steering sweep steers each kind for 12 ticks, because a nautilus now walks slowly; reason: the plan's arithmetic, and the new walking speeds. |
| 5 | `327d9c7` | hasTheBar also calls onPlayerJump and reads the pending jump by reflection, a test shows that a nautilus dash ends, and ShellMotion.addPush got a comment on the stale push; reason: the review of this task asked for them after `65a6d8f`. |
| 6 | `9c56df9` | the test method is named aForcedLevitationLeavesAShulkerShell; reason: it matches its registered id, as the review of this task asked after `5036eed`. |
| 7 | `66ed729` | FlyingStyles starts without a source and falls back to Level, the runData check FlyingStyleSourceCheck was added, several presses of the key in one tick switch once or not at all, and ClientConfig says what a non-text entry does; reason: the review of this task found that nothing would notice a missing source and that queued presses switched one by one. |
| 8 | `6eaa576` | the Part 3 and Part 4 specs also got corrections; reason: a review found older sentences there that contradicted the build. |

## Resume State

- Last completed task: Task 8: Pictures, mutation tests and docs
- Commit SHA: e80fab3
- Checkboxes: 44/44 ticked
- Next task: none (plan complete)
- Known-failing tests / caveats: The full GameTest suite runs in CI only. No visual or feel claim is verified: see docs/playtest-checklist.md, "Morph (Movement)". Next: /review-will on the branch, then a draft pull request.
