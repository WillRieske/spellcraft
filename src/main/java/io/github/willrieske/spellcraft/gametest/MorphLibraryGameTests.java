package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.MorphTestSupport.plain;
import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.Spellcraft;
import io.github.willrieske.spellcraft.evoking.ModEntities;
import io.github.willrieske.spellcraft.morph.MorphAttachments;
import io.github.willrieske.spellcraft.morph.MorphEntry;
import io.github.willrieske.spellcraft.morph.MorphKinds;
import io.github.willrieske.spellcraft.morph.MorphLibrary;
import io.github.willrieske.spellcraft.morph.MorphLibraryPayload;
import io.github.willrieske.spellcraft.morph.MorphNetwork;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.network.registration.ChannelAttributes;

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
        add("a_huge_appearance_is_sent_empty", MorphLibraryGameTests::aHugeAppearanceIsSentEmpty);
        add(
                "a_large_library_stays_under_the_packet_limit",
                MorphLibraryGameTests::aLargeLibraryStaysUnderThePacketLimit);
        add("a_long_owner_name_is_cut", MorphLibraryGameTests::aLongOwnerNameIsCut);
        add("a_list_over_the_entry_limit_is_refused", MorphLibraryGameTests::aListOverTheEntryLimitIsRefused);
        add("a_repeated_kind_is_kept_raw", MorphLibraryGameTests::aRepeatedKindIsKeptRaw);
        add(
                "an_entries_value_that_is_not_a_list_is_kept_raw",
                MorphLibraryGameTests::anEntriesValueThatIsNotAListIsKeptRaw);
        add(
                "both_unreadable_values_survive_a_save_and_load",
                MorphLibraryGameTests::bothUnreadableValuesSurviveASaveAndLoad);
        add("a_death_copy_does_not_decode_the_entries", MorphLibraryGameTests::aDeathCopyDoesNotDecodeTheEntries);
        add(
                "the_library_is_sent_on_login_respawn_and_dimension_change",
                MorphLibraryGameTests::theLibraryIsSentOnLoginRespawnAndDimensionChange);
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
     * <p>Morph spec §13, §21 (Decided in the plan, item 3).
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

    /**
     * When an entry's appearance stays over 8 KiB even without its name tag, should the payload send it with an empty
     * appearance (and keep the library's entry whole).
     *
     * <p>Method under test: {@link MorphLibraryPayload#of}
     *
     * <p>Morph spec §13, §21 (Decided in the plan, item 3).
     */
    static void aHugeAppearanceIsSentEmpty(GameTestHelper helper) {
        // Arrange
        CompoundTag appearance = new CompoundTag();
        appearance.putString("Color", "m".repeat(20_000));
        MorphLibrary library = new MorphLibrary();
        library.put(new MorphEntry(EntityTypes.COW, appearance));

        // Act
        MorphLibraryPayload payload = MorphLibraryPayload.of(library);

        // Assert
        helper.assertTrue(payload.entries().getFirst().appearance().isEmpty(), "nothing of the appearance is sent");
        helper.assertTrue(
                library.get(EntityTypes.COW).orElseThrow().appearance().contains("Color"), "the library keeps it");
        helper.succeed();
    }

    /** The entry of {@code kind} that carries about 11 KiB on the wire, just under the per-entry limit. */
    private static MorphEntry nearLimit(EntityType<?> kind) {
        CompoundTag appearance = new CompoundTag();
        appearance.putString("Pad", "\u20ac".repeat(3900)); // 3 bytes a character on the wire, 2 in memory
        return new MorphEntry(kind, appearance, "o".repeat(40));
    }

    /**
     * When a library holds an entry of every collectable kind, each as large as one may be, should the payload,
     * written to a buffer, stay under 1 MiB (the limit of a clientbound payload), send the first entries whole and the
     * last ones empty, and read back as it was sent.
     *
     * <p>Method under test: {@link MorphLibraryPayload#of}
     *
     * <p>Morph spec §13, §21; docs/api-notes.md §30 (The library payload's size).
     */
    static void aLargeLibraryStaysUnderThePacketLimit(GameTestHelper helper) {
        // Arrange
        MorphLibrary library = new MorphLibrary();
        for (EntityType<?> kind : MorphKinds.all()) {
            library.put(nearLimit(kind));
        }
        int unbounded = 0;
        for (MorphEntry entry : library.entries()) {
            unbounded += new MorphLibraryPayload.Entry(
                            BuiltInRegistries.ENTITY_TYPE.getKey(entry.kind()), entry.appearance(), entry.owner())
                    .encodedSize();
        }
        helper.assertTrue(
                unbounded > 1_048_576,
                "setup: the entries as they are would not fit in one packet (" + unbounded + ")");
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(
                Unpooled.buffer(), helper.getLevel().registryAccess(), ConnectionType.NEOFORGE);

        // Act
        MorphLibraryPayload sent = MorphLibraryPayload.of(library);
        MorphLibraryPayload.STREAM_CODEC.encode(buffer, sent);
        int written = buffer.readableBytes();
        MorphLibraryPayload received = MorphLibraryPayload.STREAM_CODEC.decode(buffer);

        // Assert
        helper.assertTrue(written < 1_048_576, "the payload is under 1 MiB, it is " + written);
        helper.assertValueEqual(sent.entries().size(), library.entries().size(), "every entry is sent");
        helper.assertTrue(sent.entries().getFirst().appearance().contains("Pad"), "the first entry is whole");
        helper.assertTrue(sent.entries().getLast().appearance().isEmpty(), "the last entry is empty");
        helper.assertTrue(sent.entries().getLast().owner().isEmpty(), "and has no owner");
        helper.assertValueEqual(received, sent, "the payload after a round trip");
        helper.succeed();
    }

    /**
     * When an entry's owner has a name of 1 000 characters, should the payload send its first 64.
     *
     * <p>Method under test: {@link MorphLibraryPayload#of}
     *
     * <p>Morph spec §13, §21.
     */
    static void aLongOwnerNameIsCut(GameTestHelper helper) {
        // Arrange
        MorphLibrary library = new MorphLibrary();
        library.put(new MorphEntry(EntityTypes.WOLF, new CompoundTag(), "n".repeat(1_000)));

        // Act
        MorphLibraryPayload payload = MorphLibraryPayload.of(library);

        // Assert
        helper.assertValueEqual(payload.entries().getFirst().owner(), "n".repeat(64), "the cut name");
        helper.assertValueEqual(
                library.get(EntityTypes.WOLF).orElseThrow().owner().length(),
                1_000,
                "the library keeps the whole name");
        helper.succeed();
    }

    /**
     * When a buffer announces one entry more than {@code MAX_ENTRIES}, should decoding refuse it, and a list of exactly
     * that many entries (empty ones) should encode and decode.
     *
     * <p>Method under test: {@link MorphLibraryPayload#STREAM_CODEC}
     *
     * <p>Morph spec §13, §15.
     */
    static void aListOverTheEntryLimitIsRefused(GameTestHelper helper) {
        // Arrange
        RegistryFriendlyByteBuf tooMany = new RegistryFriendlyByteBuf(
                Unpooled.buffer(), helper.getLevel().registryAccess(), ConnectionType.NEOFORGE);
        tooMany.writeVarInt(MorphLibraryPayload.MAX_ENTRIES + 1);
        List<MorphLibraryPayload.Entry> limit = new ArrayList<>();
        for (int i = 0; i < MorphLibraryPayload.MAX_ENTRIES; i++) {
            limit.add(new MorphLibraryPayload.Entry(Spellcraft.id("kind_" + i), new CompoundTag(), ""));
        }
        RegistryFriendlyByteBuf full = new RegistryFriendlyByteBuf(
                Unpooled.buffer(), helper.getLevel().registryAccess(), ConnectionType.NEOFORGE);

        // Act
        boolean refused = false;
        try {
            MorphLibraryPayload.STREAM_CODEC.decode(tooMany);
        } catch (DecoderException e) {
            refused = true;
        }
        MorphLibraryPayload.STREAM_CODEC.encode(full, new MorphLibraryPayload(limit));
        MorphLibraryPayload read = MorphLibraryPayload.STREAM_CODEC.decode(full);

        // Assert
        helper.assertTrue(refused, "a list one over the limit is refused");
        helper.assertValueEqual(read.entries().size(), MorphLibraryPayload.MAX_ENTRIES, "a list at the limit is read");
        helper.succeed();
    }

    /**
     * When a saved library lists the wolf twice, should the first load, the repeat be kept unread, and a second save
     * write the repeat back unchanged.
     *
     * <p>Method under test: {@link MorphLibrary#SERIALIZER}
     *
     * <p>Morph spec §13, §17.
     */
    static void aRepeatedKindIsKeptRaw(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        MorphLibrary library = new MorphLibrary();
        library.put(MorphEntry.of(plain(helper, EntityTypes.WOLF)));
        CompoundTag saved = saved(helper, library);
        CompoundTag repeat = new MorphEntry(EntityTypes.WOLF, new CompoundTag(), "Sam").save();
        saved.getListOrEmpty("entries").add(repeat);

        // Act
        MorphLibrary loaded = loaded(helper, player, saved);
        ListTag written = saved(helper, loaded).getListOrEmpty("entries");

        // Assert
        helper.assertValueEqual(loaded.entries().size(), 1, "one wolf is shown");
        helper.assertValueEqual(loaded.get(EntityTypes.WOLF).orElseThrow().owner(), "", "it is the first one");
        helper.assertValueEqual(loaded.unreadCount(), 1, "the repeat is kept unread");
        helper.assertTrue(written.contains(repeat), "the repeat is written back unchanged");
        helper.succeed();
    }

    /**
     * When a saved library's {@code entries} is a string, and not a list, should the library be empty, write that
     * string back unchanged, and, once it has an entry, keep the string beside the new list.
     *
     * <p>Method under test: {@link MorphLibrary#SERIALIZER}
     *
     * <p>Morph spec §13, §17.
     */
    static void anEntriesValueThatIsNotAListIsKeptRaw(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        CompoundTag saved = new CompoundTag();
        saved.putString("entries", "not a list");

        // Act
        MorphLibrary loaded = loaded(helper, player, saved);
        CompoundTag again = saved(helper, loaded);
        loaded.put(MorphEntry.of(plain(helper, EntityTypes.COW)));
        MorphLibrary reloaded = roundTrip(helper, player, loaded);

        // Assert
        helper.assertTrue(loaded.hasUnreadableList(), "the value is kept");
        helper.assertValueEqual(again, saved, "an empty library writes it back unchanged");
        helper.assertTrue(reloaded.has(EntityTypes.COW), "the new entry is saved in the list");
        helper.assertTrue(reloaded.hasUnreadableList(), "the string is still kept");
        helper.assertValueEqual(
                saved(helper, reloaded).getStringOr("entries_unreadable", ""), "not a list", "beside the list");
        helper.succeed();
    }

    /**
     * When a hand-edited library holds both a non-list {@code entries} and an {@code entries_unreadable} value, should
     * both survive a save, a load and another save, with and without an entry in the list.
     *
     * <p>Method under test: {@link MorphLibrary#SERIALIZER}
     *
     * <p>Morph spec §13, §17.
     */
    static void bothUnreadableValuesSurviveASaveAndLoad(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        CompoundTag saved = new CompoundTag();
        saved.putString("entries", "first");
        saved.putString("entries_unreadable", "second");

        // Act
        MorphLibrary loaded = loaded(helper, player, saved);
        MorphLibrary reloaded = roundTrip(helper, player, loaded);
        CompoundTag empty = saved(helper, reloaded);
        reloaded.put(MorphEntry.of(plain(helper, EntityTypes.COW)));
        CompoundTag withEntry = saved(helper, roundTrip(helper, player, reloaded));

        // Assert
        helper.assertValueEqual(empty.getStringOr("entries", ""), "first", "the list value stays under entries");
        helper.assertValueEqual(
                empty.getStringOr("entries_unreadable_extra", ""), "second", "the other value is kept beside it");
        helper.assertValueEqual(
                withEntry.getStringOr("entries_unreadable", ""), "first", "the list value waits beside the list");
        helper.assertValueEqual(
                withEntry.getStringOr("entries_unreadable_extra", ""), "second", "the other value is still kept");
        helper.succeed();
    }

    /**
     * When a player whose library holds an entry the decode would change (a cow entry with a key the cow's appearance
     * never holds) dies and respawns, should the new player's entry keep that key: the death copy does not decode.
     *
     * <p>Method under test: {@link MorphLibrary#COPY}
     *
     * <p>Morph spec §13, §17.
     */
    static void aDeathCopyDoesNotDecodeTheEntries(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        MockPlayers.moveIntoTest(helper, player);
        CompoundTag appearance = new CompoundTag();
        appearance.putByte("NotAnAppearanceKey", (byte) 1);
        MorphLibrary library = new MorphLibrary();
        library.put(new MorphEntry(EntityTypes.COW, appearance));
        player.setData(MorphAttachments.LIBRARY, library);
        helper.assertFalse(
                roundTrip(helper, player, library)
                        .get(EntityTypes.COW)
                        .orElseThrow()
                        .appearance()
                        .contains("NotAnAppearanceKey"),
                "setup: a save and load would drop the key");

        // Act
        ServerPlayer respawned = MorphTestSupport.killAndRespawn(helper, player);

        // Assert
        helper.assertTrue(
                respawned
                        .getData(MorphAttachments.LIBRARY)
                        .get(EntityTypes.COW)
                        .orElseThrow()
                        .appearance()
                        .contains("NotAnAppearanceKey"),
                "the copy keeps the entry as it was");
        helper.succeed();
    }

    /** The library payloads {@code player}'s connection was sent since the last drain. */
    private static long libraryPayloadsSent(ServerPlayer player) {
        return GameTestSupport.drainOutbound(player).stream()
                .filter(packet -> packet instanceof ClientboundCustomPayloadPacket custom
                        && custom.payload() instanceof MorphLibraryPayload)
                .count();
    }

    /**
     * When a mock player's connection has the library channel (added as an ad-hoc channel, as a client's registration
     * would) and the login, respawn and dimension-change events fire, should each send the library once, and
     * {@code sendLibrary} answer true.
     *
     * <p>Method under test: {@link MorphNetwork#sendLibrary}, {@link MorphNetwork#onLogin},
     * {@link MorphNetwork#onRespawn}, {@link MorphNetwork#onDimension}
     *
     * <p>Morph spec §13, §15.
     */
    static void theLibraryIsSentOnLoginRespawnAndDimensionChange(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        ChannelAttributes.getOrCreateAdHocChannels(player.connection.getConnection())
                .add(MorphLibraryPayload.TYPE.id());
        libraryPayloadsSent(player);

        // Act
        boolean sent = MorphNetwork.sendLibrary(player);
        long direct = libraryPayloadsSent(player);
        MorphNetwork.onLogin(new PlayerEvent.PlayerLoggedInEvent(player));
        long login = libraryPayloadsSent(player);
        MorphNetwork.onRespawn(new PlayerEvent.PlayerRespawnEvent(player, false));
        long respawn = libraryPayloadsSent(player);
        MorphNetwork.onDimension(new PlayerEvent.PlayerChangedDimensionEvent(player, Level.OVERWORLD, Level.NETHER));
        long dimension = libraryPayloadsSent(player);

        // Assert
        helper.assertTrue(sent, "sendLibrary reports a send");
        helper.assertValueEqual(direct, 1L, "sendLibrary sends the library");
        helper.assertValueEqual(login, 1L, "login sends it");
        helper.assertValueEqual(respawn, 1L, "respawn sends it");
        helper.assertValueEqual(dimension, 1L, "a dimension change sends it");
        helper.succeed();
    }
}
