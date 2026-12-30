package io.github.willrieske.spellcraft.client.morph;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

/** Tests for {@link FlyingStyleSourceCheck}'s check, apart from the datagen event that runs it. Morph Movement spec §3.1. */
class FlyingStyleSourceCheckTest {
    /**
     * When the client's entry point set no source, should the check fail and name the line that is missing.
     *
     * <p>Method under test: {@link FlyingStyleSourceCheck#check}
     */
    @Test
    void failsWithoutASource() {
        // Arrange & Act & Assert
        assertThatThrownBy(() -> FlyingStyleSourceCheck.check(false))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("FlyingStyles.useSource");
    }

    /**
     * When the client's entry point set a source, should the check pass.
     *
     * <p>Method under test: {@link FlyingStyleSourceCheck#check}
     */
    @Test
    void passesWithASource() {
        // Arrange & Act & Assert
        assertThatCode(() -> FlyingStyleSourceCheck.check(true)).doesNotThrowAnyException();
    }
}
