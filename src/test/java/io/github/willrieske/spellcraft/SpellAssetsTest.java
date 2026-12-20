package io.github.willrieske.spellcraft;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.willrieske.spellcraft.inventing.rules.InventionNumber;
import io.github.willrieske.spellcraft.inventing.rules.Kind;
import io.github.willrieske.spellcraft.inventing.rules.Reason;
import io.github.willrieske.spellcraft.spell.rules.SpellDeclarations;
import io.github.willrieske.spellcraft.spell.rules.SpellRules;
import io.github.willrieske.spellcraft.spell.rules.TeamMove;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** Every declared spell ships its assets; a gap would show as the purple-and-black missing texture in game. */
class SpellAssetsTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/spellcraft");

    static Stream<String> spellNames() {
        return SpellDeclarations.ALL.stream().map(SpellRules::name);
    }

    private static void assertSquarePng(Path path, int size) throws IOException {
        assertThat(path).exists();
        BufferedImage image = ImageIO.read(path.toFile());
        assertThat(image).as("readable PNG: " + path).isNotNull();
        assertThat(image.getWidth()).as("width of " + path).isEqualTo(size);
        assertThat(image.getHeight()).as("height of " + path).isEqualTo(size);
    }

    @ParameterizedTest
    @MethodSource("spellNames")
    void scrollTextureIs16x16(String name) throws IOException {
        assertSquarePng(ASSETS.resolve("textures/item/" + name + "_scroll.png"), 16);
    }

    /**
     * When the robe texture is read, should it be a 32 x 32 PNG: another size would mis-map the vex model's UV layout.
     *
     * <p>Method under test: the robe texture file
     */
    @Test
    void robeTextureIs32x32() throws IOException {
        assertSquarePng(ASSETS.resolve("textures/entity/bound_vex_robe.png"), 32);
    }

    @ParameterizedTest
    @MethodSource("spellNames")
    void effectIconIs18x18(String name) throws IOException {
        assertSquarePng(ASSETS.resolve("textures/mob_effect/" + name + ".png"), 18);
    }

    @ParameterizedTest
    @MethodSource("spellNames")
    void scrollHasAnItemDefinitionAndModel(String name) {
        assertThat(ASSETS.resolve("items/" + name + "_scroll.json")).exists();
        assertThat(ASSETS.resolve("models/item/" + name + "_scroll.json")).exists();
    }

    @ParameterizedTest
    @MethodSource("spellNames")
    void scrollAndEffectHaveEnglishNames(String name) throws IOException {
        String lang = Files.readString(ASSETS.resolve("lang/en_us.json"));
        assertThat(lang).contains("\"item.spellcraft." + name + "_scroll\"", "\"effect.spellcraft." + name + "\"");
    }

    /**
     * When {@code EvokingKeys.java} is read as text, every casting-key name it spells out should be a key in the lang
     * file, and the old fangs name should be gone: a mismatch would show a raw key in Controls. The client class is
     * never loaded, so the client-only rule holds.
     *
     * <p>Method under test: the lang file against {@code EvokingKeys}
     */
    @Test
    void castingKeysHaveEnglishNames() throws IOException {
        // Arrange
        String keys = Files.readString(
                Path.of("src/main/java/io/github/willrieske/spellcraft/client/evoking/EvokingKeys.java"));
        String lang = Files.readString(ASSETS.resolve("lang/en_us.json"));
        List<String> names = new ArrayList<>();
        Matcher matcher = Pattern.compile("\"(key\\.spellcraft\\.[a-z_]+)\"").matcher(keys);
        while (matcher.find()) {
            names.add(matcher.group(1));
        }
        // Act & Assert
        assertThat(names).as("key names found in EvokingKeys").hasSizeGreaterThanOrEqualTo(2);
        for (String name : names) {
            assertThat(lang).as("lang key for " + name).contains("\"" + name + "\"");
        }
        assertThat(lang).doesNotContain("\"key.spellcraft.fangs\"");
    }

    static Stream<TeamMove> playableMoves() {
        return Stream.of(TeamMove.values()).filter(move -> move != TeamMove.NONE);
    }

    /**
     * When a playable team move is shown in the J overlay, should the lang file name it: the overlay builds the key
     * from the move's id, so a typo would show a raw key.
     *
     * <p>Method under test: the lang file against {@code TeamMove#id}
     */
    @ParameterizedTest
    @MethodSource("playableMoves")
    void teamMovesHaveEnglishNames(TeamMove move) throws IOException {
        // Arrange
        String lang = Files.readString(ASSETS.resolve("lang/en_us.json"));

        // Act & Assert
        assertThat(lang).contains("\"team_move.spellcraft." + move.id() + "\"");
    }

    /**
     * When a team move starts, should the lang file have its overlay message: {@code TeamMoves.start} builds the key
     * {@code message.spellcraft.team_move_<id>}, so a typo would show a raw key.
     *
     * <p>Method under test: the lang file against {@code TeamMove#id}
     */
    @ParameterizedTest
    @MethodSource("playableMoves")
    void teamMovesHaveStartMessages(TeamMove move) throws IOException {
        // Arrange
        String lang = Files.readString(ASSETS.resolve("lang/en_us.json"));

        // Act & Assert
        assertThat(lang).contains("\"message.spellcraft.team_move_" + move.id() + "\"");
    }

    /**
     * When a team-move request is refused, should the lang file have each fixed answer: the keys are string literals
     * of {@code TeamMoves} (not loaded on the unit classpath), so a drift between the two would show a raw key.
     *
     * <p>Method under test: the lang file against the answer keys of {@code TeamMoves} and the vex-busy message
     */
    @Test
    void teamMoveAnswersHaveEnglishText() throws IOException {
        // Arrange
        String lang = Files.readString(ASSETS.resolve("lang/en_us.json"));

        // Act & Assert
        assertThat(lang)
                .contains("\"message.spellcraft.team_moves_automatic\"")
                .contains("\"message.spellcraft.team_move_running\"")
                .contains("\"message.spellcraft.team_move_cooling\"")
                .contains("\"message.spellcraft.team_move_unavailable\"")
                .contains("\"message.spellcraft.vex_busy\"")
                .contains("\"message.spellcraft.team_move_selected\"");
    }

    /**
     * When the casting effect, the Mirror image and the villager ghost are named in the lang file, should their keys
     * exist: a missing one would show a raw key in game.
     *
     * <p>Method under test: the lang file against the Part 7 names
     */
    @Test
    void part7NamesAreEnglish() throws IOException {
        // Arrange
        String lang = Files.readString(ASSETS.resolve("lang/en_us.json"));
        // Act & Assert
        assertThat(lang).contains("\"effect.spellcraft.casting_scroll\"");
        assertThat(lang).contains("\"entity.spellcraft.mirror_image\"");
        assertThat(lang).contains("\"entity.spellcraft.villager_ghost\"");
    }

    /**
     * When Morph's code names a translation key, should the lang file have it: every string literal under the morph
     * packages that looks like one of this mod's keys.
     *
     * <p>Method under test: the lang file against the keys used in {@code morph} and {@code client.morph}
     */
    @Test
    void morphKeysAreInTheLangFile() throws IOException {
        // Arrange
        String lang = Files.readString(ASSETS.resolve("lang/en_us.json"));
        Pattern key = Pattern.compile("\"((?:message|commands|gui|key)\\.spellcraft\\.[a-z0-9_.]+)\"");
        Set<String> keys = new TreeSet<>();
        try (Stream<Path> files = Files.walk(Path.of("src/main/java/io/github/willrieske/spellcraft"))) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java"))
                    .filter(path -> path.toString().replace('\\', '/').contains("/morph/"))
                    .toList()) {
                Matcher matcher = key.matcher(Files.readString(file));
                while (matcher.find()) {
                    keys.add(matcher.group(1));
                }
            }
        }

        // Act & Assert
        assertThat(keys).contains("key.spellcraft.morph_library", "gui.spellcraft.morph.named");
        for (String name : keys) {
            assertThat(Pattern.compile(Pattern.quote("\"" + name + "\"") + "\\s*:")
                            .matcher(lang)
                            .find())
                    .as("lang key " + name)
                    .isTrue();
        }
    }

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
        Pattern key = Pattern.compile(
                "\"((?:message|container|tooltip|commands|gui|block|item)\\.spellcraft\\.[a-z0-9_.]+)\"");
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
        for (Reason reason : Reason.values()) {
            keys.add(reason.key());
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
                // the key form, a quoted name then a colon: a name that is only a value would not do
                assertThat(Pattern.compile(Pattern.quote("\"" + name + "\"") + "\\s*:")
                                .matcher(lang)
                                .find())
                        .as("lang key " + name)
                        .isTrue();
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
}
