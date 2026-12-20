package io.github.willrieske.spellcraft.spell.rules;

import static org.assertj.core.api.Assertions.assertThat;

import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.constraints.IntRange;
import net.jqwik.api.constraints.LongRange;

/** Invariants of the rainbow words. Morph spec §2.7, §13 (Just acquired). */
class RainbowPropertiesTest {
    /**
     * For any line at least seven pixels tall, should the stripes start at 0, end at the height and each be at least
     * one pixel tall (strictly increasing tops).
     *
     * <p>Method under test: {@link Rainbow#bandTop}
     */
    @Property
    void stripesCoverTheLineAndEachHasAPixel(@ForAll @IntRange(min = 7, max = 200) int height) {
        // Act & Assert
        assertThat(Rainbow.bandTop(0, height)).isZero();
        assertThat(Rainbow.bandTop(7, height)).isEqualTo(height);
        for (int band = 0; band < 7; band++) {
            assertThat(Rainbow.bandTop(band + 1, height)).isGreaterThan(Rainbow.bandTop(band, height));
        }
    }

    /**
     * For any time shown, should the opacity stay from 0 to 1 and never rise as time passes.
     *
     * <p>Method under test: {@link Rainbow#alpha}
     */
    @Property
    void alphaStaysInRangeAndNeverRises(@ForAll @LongRange(min = 0, max = 1000) long ticksShown) {
        // Act
        float now = Rainbow.alpha(ticksShown);
        float next = Rainbow.alpha(ticksShown + 1);

        // Assert
        assertThat(now).isBetween(0.0F, 1.0F);
        assertThat(next).isLessThanOrEqualTo(now);
    }
}
