package io.github.willrieske.spellcraft.spell.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import io.github.willrieske.spellcraft.spell.rules.MorphMotion.Keys;
import io.github.willrieske.spellcraft.spell.rules.MorphMotion.Style;
import io.github.willrieske.spellcraft.spell.rules.MorphMotion.Velocity;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.constraints.DoubleRange;
import net.jqwik.api.constraints.FloatRange;

/** Morph Movement spec §2.4 to §2.6. */
class MorphMotionPropertiesTest {
    /**
     * For any steered velocity, push and change, the sum of the two parts after the change should be the sum before it
     * plus the change, and the steered part should keep its direction and not grow.
     *
     * <p>Method under test: {@link MorphMotion#absorb}
     */
    @Property
    void absorbingKeepsTheSumAndTheDirection(
            @ForAll @DoubleRange(min = -1.0, max = 1.0) double sx,
            @ForAll @DoubleRange(min = -1.0, max = 1.0) double sy,
            @ForAll @DoubleRange(min = -1.0, max = 1.0) double sz,
            @ForAll @DoubleRange(min = -1.0, max = 1.0) double px,
            @ForAll @DoubleRange(min = -1.0, max = 1.0) double pz,
            @ForAll @DoubleRange(min = -2.0, max = 2.0) double dx,
            @ForAll @DoubleRange(min = -2.0, max = 2.0) double dy,
            @ForAll @DoubleRange(min = -2.0, max = 2.0) double dz) {
        // Arrange
        Velocity steered = new Velocity(sx, sy, sz);
        Velocity push = new Velocity(px, 0.0, pz);
        Velocity change = new Velocity(dx, dy, dz);

        // Act
        MorphMotion.Split split = MorphMotion.absorb(steered, push, change);

        // Assert
        Velocity before = steered.plus(push).plus(change);
        Velocity after = split.steered().plus(split.push());
        assertThat(after.x()).isCloseTo(before.x(), within(1.0E-9));
        assertThat(after.y()).isCloseTo(before.y(), within(1.0E-9));
        assertThat(after.z()).isCloseTo(before.z(), within(1.0E-9));
        assertThat(split.steered().length()).isLessThanOrEqualTo(steered.length() + 1.0E-9);
        double along = split.steered().x() * sx
                + split.steered().y() * sy
                + split.steered().z() * sz;
        assertThat(along).isGreaterThanOrEqualTo(-1.0E-9);
    }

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
            @ForAll @FloatRange(min = -1.0F, max = 1.0F) float x,
            @ForAll @FloatRange(min = -1.0F, max = 1.0F) float y) {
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
