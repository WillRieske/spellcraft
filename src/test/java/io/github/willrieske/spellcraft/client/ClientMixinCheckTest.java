package io.github.willrieske.spellcraft.client;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Unit tests for {@link ClientMixinCheck}. */
class ClientMixinCheckTest {
    private static final String MIXIN = "org.spongepowered.asm.mixin.Mixin";

    /** Tests for {@link ClientMixinCheck#TARGETS}. */
    @Nested
    class Targets {
        /** When a client Mixin exists, should list its target class, so {@code runData} proves that it applies. */
        @Test
        void listsTheTargetOfEveryClientMixin() {
            // Arrange & Act
            List<String> targets = new ClassFileImporter()
                    .importPackages("io.github.willrieske.spellcraft.client.mixin").stream()
                            .filter(type -> type.isAnnotatedWith(MIXIN))
                            .flatMap(ClientMixinCheckTest::targets)
                            .toList();

            // Assert
            assertThat(targets).isNotEmpty();
            assertThat(ClientMixinCheck.TARGETS).containsExactlyInAnyOrderElementsOf(targets);
        }
    }

    private static Stream<String> targets(JavaClass mixin) {
        JavaClass[] value =
                (JavaClass[]) mixin.getAnnotationOfType(MIXIN).get("value").orElseThrow();
        return Arrays.stream(value).map(JavaClass::getName);
    }
}
