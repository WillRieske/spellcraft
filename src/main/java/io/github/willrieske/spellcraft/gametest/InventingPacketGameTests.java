package io.github.willrieske.spellcraft.gametest;

import static io.github.willrieske.spellcraft.gametest.SpellcraftGameTests.SHARED;

import io.github.willrieske.spellcraft.inventing.Book;
import io.github.willrieske.spellcraft.inventing.InventingMenu;
import io.github.willrieske.spellcraft.inventing.InventingNetwork;
import io.github.willrieske.spellcraft.inventing.InventingText;
import io.github.willrieske.spellcraft.inventing.MemoryBookStore;
import io.github.willrieske.spellcraft.inventing.rules.Prices;
import io.github.willrieske.spellcraft.inventing.rules.Reason;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.GameType;

/** GameTests for the packet that carries the two typed fields. Inventing spec §10.2. */
public final class InventingPacketGameTests {
    /** Not instantiable: every member is static. */
    private InventingPacketGameTests() {}

    /** Registers every test of this class. */
    static void registerAll() {
        SpellcraftGameTests.add(SHARED, "inventing_packet_sets_the_fields", InventingPacketGameTests::setsTheFields);
        SpellcraftGameTests.add(
                SHARED, "inventing_packet_ignored_without_the_menu", InventingPacketGameTests::ignoredWithoutTheMenu);
        SpellcraftGameTests.add(
                SHARED, "inventing_packet_ignored_when_not_valid", InventingPacketGameTests::ignoredWhenNotValid);
        SpellcraftGameTests.add(
                SHARED, "inventing_packet_refuses_long_text", InventingPacketGameTests::refusesLongText);
    }

    /**
     * When the packet arrives from a player whose open menu is an Inventing Table, the menu should take both fields.
     *
     * <p>Method under test: {@link InventingNetwork#apply}
     */
    static void setsTheFields(GameTestHelper helper) {
        // Arrange
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        InventingTestSupport.Table table = InventingTestSupport.ready(player, "");
        player.containerMenu = table.menu();
        try {
            // Act
            InventingNetwork.apply(player, new InventingText("Sunblade", "oo"));
            table.menu().broadcastChanges();

            // Assert
            helper.assertValueEqual(table.data(InventingMenu.DATA_DURABILITY), Prices.UNLIMITED, "the durability");
            helper.assertValueEqual(table.reason(), Reason.CANNOT_PAY, "the name passed and only the price is missing");
        } finally {
            player.containerMenu = player.inventoryMenu;
        }
        helper.succeed();
    }

    /**
     * When the packet arrives from a player whose open menu is not that Inventing Table, nothing should change.
     *
     * <p>Method under test: {@link InventingNetwork#apply}
     */
    static void ignoredWithoutTheMenu(GameTestHelper helper) {
        // Arrange: the menu exists, but the player's open menu is their own inventory
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        InventingTestSupport.Table table = InventingTestSupport.ready(player, "");

        // Act
        InventingNetwork.apply(player, new InventingText("Sunblade", "oo"));
        table.menu().broadcastChanges();

        // Assert
        helper.assertValueEqual(table.reason(), Reason.NO_NAME, "the name did not arrive");
        helper.succeed();
    }

    /**
     * When the packet arrives from a player whose open menu is an Inventing Table that is no longer valid for them (the
     * table block is gone), the draft should not change.
     *
     * <p>Method under test: {@link InventingNetwork#apply}
     */
    static void ignoredWhenNotValid(GameTestHelper helper) {
        // Arrange: a menu tied to an air block, so stillValid is false; it is the player's open menu
        ServerPlayer player = MockPlayers.inLevel(helper, GameType.SURVIVAL);
        InventingMenu menu = new InventingMenu(
                1,
                player.getInventory(),
                ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(new BlockPos(1, 1, 1))),
                new Book(new MemoryBookStore()));
        int before = menu.data(InventingMenu.DATA_DURABILITY);
        int reasonBefore = menu.data(InventingMenu.DATA_REASON);
        // the packet's "oo" would make the durability unlimited, so the durability before must not be unlimited
        helper.assertTrue(before != Prices.UNLIMITED, "the durability before is not unlimited");
        player.containerMenu = menu;
        try {
            // Act
            InventingNetwork.apply(player, new InventingText("Sunblade", "oo"));
            menu.broadcastChanges();

            // Assert
            helper.assertValueEqual(menu.data(InventingMenu.DATA_DURABILITY), before, "the durability did not change");
            helper.assertValueEqual(menu.data(InventingMenu.DATA_REASON), reasonBefore, "the reason did not change");
        } finally {
            player.containerMenu = player.inventoryMenu;
        }
        helper.succeed();
    }

    /**
     * When a name of 33 characters or a durability of 11 is decoded, the codec should refuse it; 32 and 10 pass.
     *
     * <p>Method under test: {@link InventingText#STREAM_CODEC}
     */
    static void refusesLongText(GameTestHelper helper) {
        // Arrange: written with no limit, as a client that lies would
        StreamCodec<ByteBuf, InventingText> unlimited = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8,
                InventingText::name,
                ByteBufCodecs.STRING_UTF8,
                InventingText::durability,
                InventingText::new);

        // Act & Assert
        helper.assertTrue(decodes(unlimited, new InventingText("a".repeat(32), "1".repeat(10))), "32 and 10 pass");
        helper.assertFalse(decodes(unlimited, new InventingText("a".repeat(33), "1")), "a name of 33 is refused");
        helper.assertFalse(decodes(unlimited, new InventingText("a", "1".repeat(11))), "a durability of 11 is refused");
        helper.succeed();
    }

    /**
     * Writes {@code text} with {@code writer}, then reads it back with the packet's own codec.
     *
     * @param writer the codec that writes
     * @param text the text to write
     * @return whether the packet's codec accepted it
     */
    private static boolean decodes(StreamCodec<ByteBuf, InventingText> writer, InventingText text) {
        ByteBuf buffer = Unpooled.buffer();
        try {
            writer.encode(buffer, text);
            InventingText.STREAM_CODEC.decode(buffer);
            return true;
        } catch (DecoderException e) {
            return false;
        } finally {
            buffer.release();
        }
    }
}
