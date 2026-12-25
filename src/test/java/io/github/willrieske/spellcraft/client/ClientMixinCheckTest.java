package io.github.willrieske.spellcraft.client;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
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

    /** Tests for the Mixin config's list of client Mixins. */
    @Nested
    class Config {
        /**
         * When a class sits in the client Mixin package, should {@code spellcraft.client.mixins.json} list it, and
         * list nothing else: a Mixin missing from the JSON is never applied, and no other check notices.
         */
        @Test
        void listsEveryClientMixinClassAndNothingElse() throws IOException {
            // Arrange
            List<String> onDisk = new ClassFileImporter()
                    .importPackages("io.github.willrieske.spellcraft.client.mixin").stream()
                            .filter(type -> !type.isNestedClass())
                            .map(JavaClass::getSimpleName)
                            .toList();
            List<String> listed = new ArrayList<>();
            try (InputStream in = getClass().getClassLoader().getResourceAsStream("spellcraft.client.mixins.json")) {
                assertThat(in).isNotNull();
                JsonObject json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                        .getAsJsonObject();
                json.getAsJsonArray("client").forEach(name -> listed.add(name.getAsString()));
            }

            // Act & Assert
            assertThat(onDisk).isNotEmpty();
            assertThat(listed).containsExactlyInAnyOrderElementsOf(onDisk);
        }
    }

    private static Stream<String> targets(JavaClass mixin) {
        JavaClass[] value =
                (JavaClass[]) mixin.getAnnotationOfType(MIXIN).get("value").orElseThrow();
        return Arrays.stream(value).map(JavaClass::getName);
    }
}
