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

        /**
         * When the gap to the wanted velocity is exactly the settling distance, should still go half of the way: only
         * a smaller gap lands.
         *
         * <p>Method under test: {@link MorphMotion#ease}
         */
        @Test
        void aGapOfExactlyTheSettlingDistanceStillEases() {
            // Arrange
            Velocity wanted = new Velocity(1.0E-3, 0.0, 0.0);

            // Act
            Velocity next = MorphMotion.ease(Velocity.ZERO, wanted);

            // Assert
            assertVelocity(next, 5.0E-4, 0.0, 0.0);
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

        /**
         * When a push is exactly the size at which pushes end, should still fade by a tenth: only a smaller one ends.
         *
         * <p>Method under test: {@link MorphMotion#fade}
         */
        @Test
        void aPushOfExactlyTheEndingSizeStillFades() {
            // Arrange
            Velocity push = new Velocity(3.0E-3, 0.0, 0.0);

            // Act
            Velocity next = MorphMotion.fade(push);

            // Assert
            assertVelocity(next, 2.7E-3, 0.0, 0.0);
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

        /**
         * When a flyer lands with jump still held, should not count the held key as a new press: a release and one
         * press afterward start a window and do not fly.
         *
         * <p>Method under test: {@link Flight#landed}
         */
        @Test
        void aHeldKeyAtLandingIsNotAPress() {
            // Arrange
            Flight landed = after(Flight.GROUNDED, true, false, true).landed();

            // Act
            Flight result = after(landed, true, false, true);

            // Assert
            assertThat(result.flying()).isFalse();
        }

        /**
         * When a flyer lands while a second press is pending, should forget the first press: a press after landing only
         * starts a new window.
         *
         * <p>Method under test: {@link Flight#landed}
         */
        @Test
        void landingClearsAPendingWindow() {
            // Arrange
            Flight pending = after(Flight.GROUNDED, true, false);

            // Act
            Flight result = after(pending.landed(), true);

            // Assert
            assertThat(result.flying()).isFalse();
            assertThat(result.window()).isEqualTo(MorphMotion.DOUBLE_JUMP_TICKS);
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
            assertThat(MorphMotion.reach(sneak, 0.0F, -80.0F, false, 4.0)).isEqualTo(Velocity.ZERO);
        }

        /**
         * When jump is held without sneak, should reach up the full distance, with or without a rise seen; when jump and
         * sneak are both held, or when forward is held at less than 2 degrees up, or down, should not reach up.
         *
         * <p>Method under test: {@link MorphMotion#reach}
         */
        @Test
        void theJumpKeyAloneReachesUp() {
            // Arrange
            Keys jump = new Keys(0.0F, 0.0F, true, false);
            Keys hover = new Keys(0.0F, 0.0F, true, true);

            // Act & Assert
            assertVelocity(MorphMotion.reach(jump, 0.0F, 0.0F, false, 4.0), 0.0, 4.0, 0.0);
            assertVelocity(MorphMotion.reach(jump, 0.0F, 0.0F, true, 4.0), 0.0, 4.0, 0.0);
            assertVelocity(MorphMotion.reach(hover, 0.0F, 0.0F, true, 4.0), 0.0, 0.0, 0.0);
            assertVelocity(MorphMotion.reach(FORWARD, 0.0F, -1.0F, true, 4.0), 0.0, 0.0, 4.0);
            assertVelocity(MorphMotion.reach(FORWARD, 0.0F, 45.0F, true, 4.0), 0.0, 0.0, 4.0);
        }

        /**
         * When forward is held and the rider looks up by 2 degrees or more, or back is held and it looks down, and the
         * server has not seen the dragon rise since its last tick, should reach up only a quarter block: a glance at a
         * ceiling that the dragon never flies up to (the style Level) breaks no roof.
         *
         * <p>Method under test: {@link MorphMotion#reach}
         */
        @Test
        void aLookAloneReachesUpOnlyAQuarterBlock() {
            // Arrange & Act & Assert
            assertVelocity(MorphMotion.reach(FORWARD, 0.0F, -2.0F, false, 4.0), 0.0, 0.25, 4.0);
            assertVelocity(MorphMotion.reach(BACK, 0.0F, 2.0F, false, 4.0), 0.0, 0.25, -4.0);
            assertVelocity(MorphMotion.reach(FORWARD, 0.0F, -80.0F, false, 4.0), 0.0, 0.25, 4.0);
        }

        /**
         * When the same looks come after the server saw the dragon rise, should reach up the full distance: in the style
         * Look a dragon that rises goes on to break what is above and ahead.
         *
         * <p>Method under test: {@link MorphMotion#reach}
         */
        @Test
        void aLookAfterARiseReachesUpTheFullDistance() {
            // Arrange & Act & Assert
            assertVelocity(MorphMotion.reach(FORWARD, 0.0F, -2.0F, true, 4.0), 0.0, 4.0, 4.0);
            assertVelocity(MorphMotion.reach(BACK, 0.0F, 2.0F, true, 4.0), 0.0, 4.0, -4.0);
        }

        /**
         * When the whole reach is shorter than a quarter block, should not reach up by more than the whole reach.
         *
         * <p>Method under test: {@link MorphMotion#reach}
         */
        @Test
        void aShortReachCapsTheGlance() {
            // Arrange & Act & Assert
            assertVelocity(MorphMotion.reach(FORWARD, 0.0F, -30.0F, false, 0.1), 0.0, 0.1, 0.1);
        }

        /**
         * When no forward or back key is held, should not reach up however steeply the rider looks: looking is not
         * enough to rise.
         *
         * <p>Method under test: {@link MorphMotion#reach}
         */
        @Test
        void lookingSteeplyWithoutAForwardOrBackKeyReachesNowhere() {
            // Arrange
            Keys sideways = new Keys(1.0F, 0.0F, false, false);

            // Act & Assert
            assertVelocity(MorphMotion.reach(sideways, 0.0F, 80.0F, false, 4.0), 4.0, 0.0, 0.0);
            assertVelocity(MorphMotion.reach(sideways, 0.0F, -80.0F, false, 4.0), 4.0, 0.0, 0.0);
        }
    }

    /** Tests for {@link MorphMotion#absorb}: a change of velocity that nobody steered. */
    @Nested
    class Absorb {
        private static final Velocity FAST = new Velocity(0.0, 0.0, 0.7);

        /**
         * When a hit from behind makes the packet's velocity 0.4 forward while the shell flies 0.7 forward (the change is
         * 0.3 against the steering), should take the 0.3 off the steered part and leave the push alone.
         *
         * <p>Method under test: {@link MorphMotion#absorb}
         */
        @Test
        void aHitFromBehindWhileFastTakesFromTheSteeredPart() {
            // Arrange & Act
            MorphMotion.Split split = MorphMotion.absorb(FAST, Velocity.ZERO, new Velocity(0.0, 0.0, -0.3));

            // Assert
            assertVelocity(split.steered(), 0.0, 0.0, 0.4);
            assertVelocity(split.push(), 0.0, 0.0, 0.0);
        }

        /**
         * When a hit from above cuts a climb (the shell rises 0.5 and the change is 0.2 down), should take the 0.2 off the
         * steered part: the vertical part of a change counts like the others.
         *
         * <p>Method under test: {@link MorphMotion#absorb}
         */
        @Test
        void aHitFromAboveCutsAClimb() {
            // Arrange & Act
            MorphMotion.Split split =
                    MorphMotion.absorb(new Velocity(0.0, 0.5, 0.0), Velocity.ZERO, new Velocity(0.0, -0.2, 0.0));

            // Assert
            assertVelocity(split.steered(), 0.0, 0.3, 0.0);
            assertVelocity(split.push(), 0.0, 0.0, 0.0);
        }

        /**
         * When a hit from the side changes the velocity at a right angle to the steering, should add all of it to the push.
         *
         * <p>Method under test: {@link MorphMotion#absorb}
         */
        @Test
        void aHitFromTheSideIsAllPush() {
            // Arrange & Act
            MorphMotion.Split split = MorphMotion.absorb(FAST, Velocity.ZERO, new Velocity(0.4, 0.0, 0.0));

            // Assert
            assertVelocity(split.steered(), 0.0, 0.0, 0.7);
            assertVelocity(split.push(), 0.4, 0.0, 0.0);
        }

        /**
         * When a hit head on makes the packet's velocity 0.5 backward while the shell flies 0.7 forward (the change is 1.2
         * against the steering), should take all 0.7 of the steered part, and push by the 0.5 that is left.
         *
         * <p>Method under test: {@link MorphMotion#absorb}
         */
        @Test
        void aHitHeadOnTakesAllOfTheSteeredPartAndPushesByTheRest() {
            // Arrange & Act
            MorphMotion.Split split = MorphMotion.absorb(FAST, Velocity.ZERO, new Velocity(0.0, 0.0, -1.2));

            // Assert
            assertVelocity(split.steered(), 0.0, 0.0, 0.0);
            assertVelocity(split.push(), 0.0, 0.0, -0.5);
        }

        /**
         * When a shell at rest is hit, should add all of the change to the push: there is no steering to take from.
         *
         * <p>Method under test: {@link MorphMotion#absorb}
         */
        @Test
        void aShellAtRestTakesItAsPush() {
            // Arrange & Act
            MorphMotion.Split split = MorphMotion.absorb(Velocity.ZERO, Velocity.ZERO, new Velocity(0.1, 0.2, -0.3));

            // Assert
            assertVelocity(split.steered(), 0.0, 0.0, 0.0);
            assertVelocity(split.push(), 0.1, 0.2, -0.3);
        }

        /**
         * When an explosion adds to the velocity along the steering, should add all of it to the push, and keep the
         * push that was there.
         *
         * <p>Method under test: {@link MorphMotion#absorb}
         */
        @Test
        void anExplosionThatAddsIsAllPush() {
            // Arrange & Act
            MorphMotion.Split split =
                    MorphMotion.absorb(FAST, new Velocity(0.1, 0.0, 0.0), new Velocity(0.0, 0.0, 0.5));

            // Assert
            assertVelocity(split.steered(), 0.0, 0.0, 0.7);
            assertVelocity(split.push(), 0.1, 0.0, 0.5);
        }
    }

    /** Tests for {@link MorphMotion#hop} with the rider turned. */
    @Nested
    class HopTurned {
        /**
         * When a flopper hops with forward held while looking west (yaw 90), should go up and a little west.
         *
         * <p>Method under test: {@link MorphMotion#hop}
         */
        @Test
        void hopsAlongTheYaw() {
            // Arrange & Act & Assert
            assertVelocity(MorphMotion.hop(FORWARD, 90.0F), -0.1, 0.4, 0.0);
        }
    }

    /** Tests for {@link MorphMotion#drift} with the rider turned. */
    @Nested
    class DriftTurned {
        /**
         * When a flopper stands still in the air with forward held while looking west (yaw 90), should gain a tenth of
         * the gap toward the west.
         *
         * <p>Method under test: {@link MorphMotion#drift}
         */
        @Test
        void driftsAlongTheYaw() {
            // Arrange & Act & Assert
            assertVelocity(MorphMotion.drift(Velocity.ZERO, FORWARD, 90.0F, false), -0.01, 0.0, 0.0);
        }
    }

    /** Tests for {@link MorphMotion#reach} with the rider turned. */
    @Nested
    class ReachTurned {
        /**
         * When forward is held while looking west (yaw 90) and level, should reach west and not up.
         *
         * <p>Method under test: {@link MorphMotion#reach}
         */
        @Test
        void forwardReachesAlongTheYaw() {
            // Arrange & Act & Assert
            assertVelocity(MorphMotion.reach(FORWARD, 90.0F, 0.0F, false, 4.0), -4.0, 0.0, 0.0);
        }

        /**
         * When strafe left is held while looking west (yaw 90), should reach south.
         *
         * <p>Method under test: {@link MorphMotion#reach}
         */
        @Test
        void strafeReachesAlongTheYaw() {
            // Arrange
            Keys left = new Keys(1.0F, 0.0F, false, false);

            // Act & Assert
            assertVelocity(MorphMotion.reach(left, 90.0F, 0.0F, false, 4.0), 0.0, 0.0, 4.0);
        }
    }
}
