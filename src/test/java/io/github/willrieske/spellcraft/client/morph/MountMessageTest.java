package io.github.willrieske.spellcraft.client.morph;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Tests for {@link MountMessage}'s count of held ticks, which needs no entity. */
class MountMessageTest {
    private static MountMessage.Held held(Runnable show) {
        return new MountMessage.Held(null, show, 0);
    }

    @Nested
    class Advance {
        /**
         * When one client tick has ended after a call was held, should the call not be due yet: the packet drain and
         * the tick share one pass, so one tick is not enough time for a late marker.
         *
         * <p>Method under test: {@link MountMessage#advance}
         */
        @Test
        void aCallIsNotDueAfterOneTick() {
            // Arrange
            List<MountMessage.Held> held = new ArrayList<>(List.of(held(() -> {})));

            // Act
            List<MountMessage.Held> due = MountMessage.advance(held);

            // Assert
            assertThat(due).isEmpty();
            assertThat(held).hasSize(1);
        }

        /**
         * When two client ticks have ended after a call was held, should the call be due and no longer held.
         *
         * <p>Method under test: {@link MountMessage#advance}
         */
        @Test
        void aCallIsDueAfterTwoTicks() {
            // Arrange
            List<MountMessage.Held> held = new ArrayList<>(List.of(held(() -> {})));
            MountMessage.advance(held);

            // Act
            List<MountMessage.Held> due = MountMessage.advance(held);

            // Assert
            assertThat(due).hasSize(1);
            assertThat(held).isEmpty();
        }

        /**
         * When a call is held one tick after another, should each be due two ticks after its own start, in the order
         * they were held.
         *
         * <p>Method under test: {@link MountMessage#advance}
         */
        @Test
        void eachCallCountsFromItsOwnStart() {
            // Arrange
            Runnable first = () -> {};
            Runnable second = () -> {};
            List<MountMessage.Held> held = new ArrayList<>(List.of(held(first)));
            MountMessage.advance(held);
            held.add(held(second));

            // Act
            List<MountMessage.Held> afterTwo = MountMessage.advance(held);
            List<MountMessage.Held> afterThree = MountMessage.advance(held);

            // Assert
            assertThat(afterTwo).extracting(MountMessage.Held::show).containsExactly(first);
            assertThat(afterThree).extracting(MountMessage.Held::show).containsExactly(second);
        }
    }
}
