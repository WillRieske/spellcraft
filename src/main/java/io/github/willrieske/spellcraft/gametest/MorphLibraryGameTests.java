package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.MorphTestSupport.plain;
import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.evoking.ModEntities;
import io.github.willrieske.spellcraft.morph.MorphAttachments;
import io.github.willrieske.spellcraft.morph.MorphEntry;
import io.github.willrieske.spellcraft.morph.MorphKinds;
import io.github.willrieske.spellcraft.morph.MorphLibrary;
import io.github.willrieske.spellcraft.morph.MorphLibraryPayload;
import io.github.willrieske.spellcraft.morph.MorphNetwork;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.neoforged.neoforge.network.connection.ConnectionType;

/** The library: what it keeps and how it survives saves and deaths (Morph spec §1.9, §2.2, §13, §17). */
final class MorphLibraryGameTests {
    private MorphLibraryGameTests() {}

    static void registerAll() {
        add("a_library_saves_and_loads_its_entries", MorphLibraryGameTests::aLibrarySavesAndLoadsItsEntries);
        add("putting_a_kind_again_replaces_its_entry", MorphLibraryGameTests::puttingAKindAgainReplacesItsEntry);
        add(
                "an_unreadable_entry_is_kept_raw_and_written_back",
                MorphLibraryGameTests::anUnreadableEntryIsKeptRawAndWrittenBack);
        add("a_library_with_a_bad_entry_survives_a_death", MorphLibraryGameTests::aLibraryWithABadEntrySurvivesADeath);
        add("the_collectable_kinds", MorphLibraryGameTests::theCollectableKinds);
        add("the_payload_carries_the_entries", MorphLibraryGameTests::thePayloadCarriesTheEntries);
        add("a_huge_name_is_not_sent", MorphLibraryGameTests::aHugeNameIsNotSent);
        add(
                "nothing_is_sent_to_a_player_without_the_channel",
                MorphLibraryGameTests::nothingIsSentToAPlayerWithoutTheChannel);
    }

    /** Registers {@code body} as the padded test {@code morph_library_<name>}, in the shared batch. */
    private static void add(String name, Consumer<GameTestHelper> body) {
        FangGameTests.addPadded(SHARED, "morph_library_" + name, body);
    }

    /** {@code library} as a player save writes it. */
    private static CompoundTag saved(GameTestHelper helper, MorphLibrary library) {
        TagValueOutput output = TagValueOutput.createWithContext(
                ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
        MorphLibrary.SERIALIZER.write(library, output);
        return output.buildResult();
    }

    /** A library read from {@code saved}, as a player load does. */
    private static MorphLibrary loaded(GameTestHelper helper, ServerPlayer holder, CompoundTag saved) {
        return MorphLibrary.SERIALIZER.read(
                holder,
                TagValueInput.create(
                        ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), saved));
    }

    /** {@code library} written and read back through its serializer, as a player save does. */
    private static MorphLibrary roundTrip(GameTestHelper helper, ServerPlayer holder, MorphLibrary library) {
        return loaded(helper, holder, saved(helper, library));
    }

    /** A saved entry whose kind is not registered. */
    private static CompoundTag unknownKind(GameTestHelper helper) {
        CompoundTag saved = MorphEntry.of(plain(helper, EntityTypes.COW)).save();
        saved.putString("id", "removedmod:glorp");
        return saved;
    }

    /**
     * When a library of a wolf and a sheep is saved and loaded, should both entries come back in order.
     *
     * <p>Method under test: {@link MorphLibrary#SERIALIZER}
     *
     * <p>Morph spec §1.9, §13.
     */
    static void aLibrarySavesAndLoadsItsEntries(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        MorphLibrary library = new MorphLibrary();
        library.put(MorphEntry.of(plain(helper, EntityTypes.WOLF)));
        library.put(MorphEntry.of(plain(helper, EntityTypes.SHEEP)));

        // Act
        MorphLibrary loaded = roundTrip(helper, player, library);

        // Assert
        helper.assertValueEqual(
                loaded.entries().stream().map(MorphEntry::kind).toList(),
                List.<EntityType<?>>of(EntityTypes.WOLF, EntityTypes.SHEEP),
                "the kinds, in order");
        helper.assertValueEqual(loaded.unreadCount(), 0, "nothing unread");
        helper.succeed();
    }

    /**
     * When a kind is put a second time, should its entry be replaced and the library still hold one entry.
     *
     * <p>Method under test: {@link MorphLibrary#put}
     *
     * <p>Morph spec §2.10.
     */
    static void puttingAKindAgainReplacesItsEntry(GameTestHelper helper) {
        // Arrange
        MorphLibrary library = new MorphLibrary();
        library.put(new MorphEntry(EntityTypes.WOLF, new CompoundTag(), "Alex"));

        // Act
        library.put(new MorphEntry(EntityTypes.WOLF, new CompoundTag(), "Sam"));

        // Assert
        helper.assertValueEqual(library.entries().size(), 1, "one entry");
        helper.assertValueEqual(library.get(EntityTypes.WOLF).orElseThrow().owner(), "Sam", "the new entry");
        helper.succeed();
    }

    /**
     * When a saved library holds an entry of an unknown kind and a broken one beside a good one, should the good one
     * load, the others (and a non-compound element) be kept unread, and a second save write them back unchanged.
     *
     * <p>Method under test: {@link MorphLibrary#SERIALIZER}
     *
     * <p>Morph spec §13, §17.
     */
    static void anUnreadableEntryIsKeptRawAndWrittenBack(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        MorphLibrary library = new MorphLibrary();
        library.put(MorphEntry.of(plain(helper, EntityTypes.WOLF)));
        CompoundTag saved = saved(helper, library);
        CompoundTag broken = new CompoundTag();
        broken.putInt("id", 5);
        CompoundTag unknown = unknownKind(helper);
        StringTag notACompound = StringTag.valueOf("not an entry");
        saved.getListOrEmpty("entries").add(unknown);
        saved.getListOrEmpty("entries").add(broken);
        saved.getListOrEmpty("entries").add(notACompound);

        // Act
        MorphLibrary loaded = loaded(helper, player, saved);
        MorphLibrary again = roundTrip(helper, player, loaded);

        // Assert
        helper.assertTrue(loaded.has(EntityTypes.WOLF), "the good entry loads");
        helper.assertValueEqual(loaded.entries().size(), 1, "only the good entry is shown");
        helper.assertValueEqual(loaded.unreadCount(), 3, "three entries kept unread");
        helper.assertValueEqual(again.unreadCount(), 3, "all written back and still unread");
        ListTag written = saved(helper, again).getListOrEmpty("entries");
        helper.assertTrue(written.contains(unknown), "the unknown-kind entry is written back unchanged");
        helper.assertTrue(written.contains(broken), "the broken entry is written back unchanged");
        helper.assertTrue(written.contains(notACompound), "the non-compound element is written back unchanged");
        helper.succeed();
    }

    /**
     * When a player with a wolf entry and an unread entry dies and respawns, should the new player's library hold
     * the same wolf and the same unread entry.
     *
     * <p>Method under test: {@code MorphAttachments.LIBRARY} (copy on death, {@link MorphLibrary#COPY})
     *
     * <p>Morph spec §1.9, §13, §17.
     */
    static void aLibraryWithABadEntrySurvivesADeath(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        MockPlayers.moveIntoTest(helper, player);
        MorphLibrary library = new MorphLibrary();
        library.put(MorphEntry.of(plain(helper, EntityTypes.WOLF)));
        CompoundTag saved = saved(helper, library);
        saved.getListOrEmpty("entries").add(unknownKind(helper));
        player.setData(MorphAttachments.LIBRARY, loaded(helper, player, saved));

        // Act
        ServerPlayer respawned = MorphTestSupport.killAndRespawn(helper, player);

        // Assert
        MorphLibrary kept = respawned.getData(MorphAttachments.LIBRARY);
        helper.assertTrue(kept.has(EntityTypes.WOLF), "the wolf is kept");
        helper.assertValueEqual(kept.unreadCount(), 1, "the unread entry is kept");
        helper.assertValueEqual(saved(helper, kept), saved, "the whole library is kept unchanged");
        helper.succeed();
    }

    /**
     * When kinds are asked whether they can be collected, should mobs be yes and the player, the armor stand, the
     * mannequin, this mod's three helpers and a boat be no.
     *
     * <p>Method under test: {@link MorphKinds#isCollectable}
     *
     * <p>Morph spec §2.2.
     */
    static void theCollectableKinds(GameTestHelper helper) {
        // Act & Assert
        for (EntityType<?> yes :
                List.<EntityType<?>>of(EntityTypes.WOLF, EntityTypes.ENDER_DRAGON, EntityTypes.SLIME)) {
            helper.assertTrue(MorphKinds.isCollectable(yes), "collectable: " + yes);
        }
        for (EntityType<?> no : List.<EntityType<?>>of(
                EntityTypes.PLAYER,
                EntityTypes.ARMOR_STAND,
                EntityTypes.MANNEQUIN,
                ModEntities.MIRROR_IMAGE.get(),
                ModEntities.VILLAGER_GHOST.get(),
                ModEntities.BOUND_VEX.get(),
                EntityTypes.OAK_BOAT)) {
            helper.assertFalse(MorphKinds.isCollectable(no), "not collectable: " + no);
        }
        helper.assertTrue(MorphKinds.all().contains(EntityTypes.WOLF), "the full list holds the wolf");
        helper.succeed();
    }

    /**
     * When a library of a named wolf and a cow is written to a buffer and read back, should the same kinds,
     * appearances and owners arrive.
     *
     * <p>Method under test: {@link MorphLibraryPayload#STREAM_CODEC}, {@link MorphLibraryPayload#of}
     *
     * <p>Morph spec §13, §15.
     */
    static void thePayloadCarriesTheEntries(GameTestHelper helper) {
        // Arrange
        MorphLibrary library = new MorphLibrary();
        Wolf wolf = plain(helper, EntityTypes.WOLF);
        wolf.setCustomName(Component.literal("Rex"));
        library.put(new MorphEntry(EntityTypes.WOLF, MorphEntry.of(wolf).appearance(), "Alex"));
        library.put(MorphEntry.of(plain(helper, EntityTypes.COW)));
        MorphLibraryPayload sent = MorphLibraryPayload.of(library);
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(
                Unpooled.buffer(), helper.getLevel().registryAccess(), ConnectionType.NEOFORGE);

        // Act
        MorphLibraryPayload.STREAM_CODEC.encode(buffer, sent);
        MorphLibraryPayload received = MorphLibraryPayload.STREAM_CODEC.decode(buffer);

        // Assert
        helper.assertValueEqual(received, sent, "the payload after a round trip");
        helper.assertValueEqual(received.entries().size(), 2, "two entries");
        helper.assertValueEqual(received.entries().getFirst().owner(), "Alex", "the owner");
        helper.assertTrue(received.entries().getFirst().appearance().contains("CustomName"), "the name tag");
        helper.succeed();
    }

    /**
     * When an entry's appearance is over 8 KiB because of a huge name, should the payload send it without the name,
     * and the library keep the name.
     *
     * <p>Method under test: {@link MorphLibraryPayload#of}
     *
     * <p>Morph spec §13; this plan's decision 3.
     */
    static void aHugeNameIsNotSent(GameTestHelper helper) {
        // Arrange
        Cow cow = plain(helper, EntityTypes.COW);
        cow.setCustomName(Component.literal("m".repeat(20_000)));
        MorphLibrary library = new MorphLibrary();
        library.put(MorphEntry.of(cow));

        // Act
        MorphLibraryPayload payload = MorphLibraryPayload.of(library);

        // Assert
        helper.assertFalse(payload.entries().getFirst().appearance().contains("CustomName"), "the name is not sent");
        helper.assertTrue(
                library.get(EntityTypes.COW).orElseThrow().appearance().contains("CustomName"), "the library keeps it");
        helper.succeed();
    }

    /**
     * When the library is sent to a mock player, whose connection has no channel, should nothing be sent and nothing
     * thrown.
     *
     * <p>Method under test: {@link MorphNetwork#sendLibrary}
     *
     * <p>Morph spec §13.
     */
    static void nothingIsSentToAPlayerWithoutTheChannel(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);

        // Act
        boolean sent = MorphNetwork.sendLibrary(player);

        // Assert
        helper.assertFalse(sent, "nothing is sent without the channel");
        helper.succeed();
    }
}
