package io.github.willrieske.spellcraft.client.inventing;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.willrieske.spellcraft.inventing.InventingMenu;
import io.github.willrieske.spellcraft.inventing.InventingText;
import io.github.willrieske.spellcraft.inventing.rules.ButtonIds;
import io.github.willrieske.spellcraft.inventing.rules.DurabilityRule;
import io.github.willrieske.spellcraft.inventing.rules.InventionNumber;
import io.github.willrieske.spellcraft.inventing.rules.Kind;
import io.github.willrieske.spellcraft.inventing.rules.NameRule;
import io.github.willrieske.spellcraft.inventing.rules.Reason;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

/**
 * The Inventing Table's screen. It draws what the menu's data values say and sends clicks and the two typed fields;
 * it works nothing out and decides nothing.
 *
 * <p>Inventing spec §2.3, §2.5, §10.4.
 */
public final class InventingScreen extends AbstractContainerScreen<InventingMenu> {
    /** The panel's width. */
    private static final int WIDTH = 176;

    /** The panel's height. */
    private static final int HEIGHT = 222;

    /** The panel's color. */
    private static final int PANEL = 0xFFC6C6C6;

    /** The color of the well drawn behind each slot. */
    private static final int WELL = 0xFF8B8B8B;

    /** The color of ordinary text. */
    private static final int TEXT = 0xFF404040;

    /** The color of text that says something cannot be done. */
    private static final int CANNOT = 0xFFC02020;

    /** The position of the Parts tab. */
    private static final int TAB_PARTS = 0;

    /** The position of the Numbers tab. */
    private static final int TAB_NUMBERS = 1;

    /** The position of the Settings tab. */
    private static final int TAB_SETTINGS = 2;

    /** The width of a tab or kind button. */
    private static final int BUTTON_WIDTH = 52;

    /** The height of a button. */
    private static final int BUTTON_HEIGHT = 14;

    /** The left edges of the three buttons in a row of tab or kind buttons. */
    private static final int[] COLUMNS = {8, 62, 116};

    /** The tops of the two number rows. */
    private static final int[] ROWS = {52, 72};

    /** The width the reason line is wrapped to. */
    private static final int REASON_WIDTH = 138;

    /** The tab showing now. */
    private int tab = TAB_PARTS;

    /** How many takes the menu had when this screen last looked. */
    private int seenTakes;

    /** What the name field holds, kept so a resize (which rebuilds the widgets through {@link #init()}) restores it. */
    private String nameText = "";

    /** What the durability field holds, kept for the same reason. */
    private String durabilityText = "";

    /** The name field. */
    private EditBox name;

    /** The durability field. */
    private EditBox durability;

    /** The three tab buttons. */
    private final List<Button> tabButtons = new ArrayList<>();

    /** The kind buttons, one for each kind the table offers. */
    private final Map<Kind, Button> kindButtons = new EnumMap<>(Kind.class);

    /** The {@code <} buttons, one for each number row. */
    private final List<Button> downButtons = new ArrayList<>();

    /** The {@code >} buttons, one for each number row. */
    private final List<Button> upButtons = new ArrayList<>();

    /**
     * Makes the screen for a menu.
     *
     * @param menu the client's copy of the menu
     * @param inventory the player's inventory
     * @param title the screen's title
     */
    public InventingScreen(InventingMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WIDTH, HEIGHT);
        inventoryLabelY = InventingMenu.INVENTORY_Y - 11;
    }

    /** Builds every widget at the panel's place; a resize calls this again, and the fields get their text back. */
    // The kind's position in Kind is its wire value (Kind.byIndex reads it back), so the ordinal is the argument.
    @SuppressWarnings("EnumOrdinal")
    @Override
    protected void init() {
        super.init();
        tabButtons.clear();
        kindButtons.clear();
        downButtons.clear();
        upButtons.clear();
        String[] tabs = {"parts", "numbers", "settings"};
        for (int index = 0; index < tabs.length; index++) {
            int chosen = index;
            tabButtons.add(addRenderableWidget(Button.builder(
                            Component.translatable("gui.spellcraft.inventing.tab." + tabs[index]),
                            button -> showTab(chosen))
                    .bounds(leftPos + COLUMNS[index], topPos + 30, BUTTON_WIDTH, BUTTON_HEIGHT)
                    .build()));
        }
        int column = 0;
        for (Kind kind : Kind.values()) {
            if (!kind.available()) {
                continue;
            }
            kindButtons.put(
                    kind,
                    addRenderableWidget(Button.builder(
                                    Component.translatable("gui.spellcraft.inventing.kind." + kind.id()),
                                    button -> click(ButtonIds.Action.SET_KIND, kind.ordinal()))
                            .bounds(leftPos + COLUMNS[column++], topPos + 50, BUTTON_WIDTH, BUTTON_HEIGHT)
                            .build()));
        }
        for (int row = 0; row < ROWS.length; row++) {
            int which = row;
            downButtons.add(addRenderableWidget(
                    Button.builder(Component.literal("<"), button -> step(ButtonIds.Action.STEP_DOWN, which))
                            .bounds(leftPos + 96, topPos + ROWS[row] - 3, BUTTON_HEIGHT, BUTTON_HEIGHT)
                            .build()));
            upButtons.add(addRenderableWidget(
                    Button.builder(Component.literal(">"), button -> step(ButtonIds.Action.STEP_UP, which))
                            .bounds(leftPos + 112, topPos + ROWS[row] - 3, BUTTON_HEIGHT, BUTTON_HEIGHT)
                            .build()));
        }
        name = new EditBox(
                font, leftPos + 100, topPos + 6, 68, 12, Component.translatable("gui.spellcraft.inventing.name"));
        name.setMaxLength(NameRule.MAX_LENGTH);
        name.setValue(nameText);
        name.setResponder(text -> {
            nameText = text;
            sendText();
        });
        addRenderableWidget(name);
        durability = new EditBox(
                font, leftPos + 8, topPos + 64, 80, 12, Component.translatable("gui.spellcraft.inventing.durability"));
        durability.setMaxLength(DurabilityRule.MAX_TEXT);
        durability.setValue(durabilityText);
        durability.setResponder(text -> {
            durabilityText = text;
            sendText();
        });
        addRenderableWidget(durability);
        seenTakes = menu.data(InventingMenu.DATA_TAKES);
        showTab(tab);
    }

    /** Puts the cursor in the name field when the screen opens or is rebuilt, as the anvil's screen does. */
    @Override
    protected void setInitialFocus() {
        setInitialFocus(name);
    }

    /** Shows one tab's widgets and hides the others'. */
    private void showTab(int chosen) {
        tab = chosen;
        menu.partsShown = tab == TAB_PARTS;
        kindButtons.values().forEach(button -> button.setVisible(tab == TAB_PARTS));
        downButtons.forEach(button -> button.setVisible(tab == TAB_NUMBERS));
        upButtons.forEach(button -> button.setVisible(tab == TAB_NUMBERS));
        durability.setVisible(tab == TAB_SETTINGS);
    }

    /** The kind the server says the draft has. */
    private Kind kind() {
        return Kind.byIndex(menu.data(InventingMenu.DATA_KIND)).orElse(Kind.MELEE);
    }

    /** One of a number's four data values: 0 its steps, 1 its value in thousandths, 2 its next price, 3 its ceiling. */
    // The number's position in InventionNumber is its place in the menu's data (InventingMenu.recompute).
    @SuppressWarnings("EnumOrdinal")
    private int numberData(InventionNumber number, int offset) {
        return menu.data(InventingMenu.DATA_NUMBERS + number.ordinal() * InventingMenu.PER_NUMBER + offset);
    }

    /** Sends one menu button click to the server. */
    private void click(ButtonIds.Action action, int argument) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, ButtonIds.encode(action, argument));
    }

    /** A {@code <} or {@code >} click on a row of the Numbers tab. */
    // The number's position in InventionNumber is its wire value (InventionNumber.byIndex reads it back).
    @SuppressWarnings("EnumOrdinal")
    private void step(ButtonIds.Action action, int row) {
        List<InventionNumber> numbers = kind().numbers();
        if (row < numbers.size()) {
            click(action, numbers.get(row).ordinal());
        }
    }

    /** Sends both typed fields to the server. */
    private void sendText() {
        ClientPacketDistributor.sendToServer(new InventingText(nameText, durabilityText));
    }

    /**
     * Empties the name field when the server says an invention was taken, and greys out the button of the tab and the
     * kind that are showing.
     */
    @Override
    protected void containerTick() {
        super.containerTick();
        int takes = menu.data(InventingMenu.DATA_TAKES);
        if (takes != seenTakes) {
            seenTakes = takes;
            name.setValue("");
        }
        for (int index = 0; index < tabButtons.size(); index++) {
            tabButtons.get(index).active = index != tab;
        }
        Kind chosen = kind();
        kindButtons.forEach((kind, button) -> button.active = kind != chosen);
    }

    /** A left click on the result slot asks the server to invent; the slot itself gives nothing. */
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        SlotWidget hovered = getHoveredSlot();
        if (hovered != null
                && hovered.slot().index == InventingMenu.RESULT_SLOT
                && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            invent(event.hasShiftDown());
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    /** Enter or Space on the focused result slot, which vanilla sends here, invents as a left click does. */
    @Override
    protected void slotClicked(@Nullable SlotWidget slot, int slotId, int button, ContainerInput input) {
        boolean pickUp = input == ContainerInput.PICKUP || input == ContainerInput.QUICK_MOVE;
        if (slot != null && slot.slot().index == InventingMenu.RESULT_SLOT && pickUp && button == 0) {
            invent(input == ContainerInput.QUICK_MOVE);
        } else {
            super.slotClicked(slot, slotId, button, input);
        }
    }

    /** Asks the server to invent; {@code shift} sends the invention straight to the inventory. */
    private void invent(boolean shift) {
        click(shift ? ButtonIds.Action.INVENT_SHIFT : ButtonIds.Action.INVENT, 0);
    }

    /** Keeps the inventory key from closing the screen while a field is being typed in, as the anvil's screen does. */
    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isEscape()) {
            return super.keyPressed(event);
        }
        for (EditBox field : List.of(name, durability)) {
            if (field.isFocused() && (field.keyPressed(event) || field.canConsumeInput())) {
                return true;
            }
        }
        return super.keyPressed(event);
    }

    /** Draws the panel and a well behind each slot that is in view, after the world is dimmed. */
    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        graphics.fill(leftPos, topPos, leftPos + WIDTH, topPos + HEIGHT, PANEL);
        for (Slot slot : menu.slots) {
            if (slot.isActive()) {
                graphics.fill(
                        leftPos + slot.x - 1, topPos + slot.y - 1, leftPos + slot.x + 17, topPos + slot.y + 17, WELL);
            }
        }
    }

    /** Draws the cost, the tab's own text and the reason, relative to the panel; it draws no title. */
    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics) {
        graphics.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, TEXT, false);
        if (menu.data(InventingMenu.DATA_FREE) == 1) {
            graphics.text(font, Component.translatable("gui.spellcraft.inventing.free"), 8, 6, TEXT, false);
        } else {
            int canPay = menu.data(InventingMenu.DATA_CAN_PAY);
            graphics.text(
                    font,
                    Component.translatable("gui.spellcraft.inventing.emeralds", menu.data(InventingMenu.DATA_EMERALDS)),
                    8,
                    6,
                    (canPay & InventingMenu.CAN_PAY_EMERALDS) != 0 ? TEXT : CANNOT,
                    false);
            graphics.text(
                    font,
                    Component.translatable(
                            "gui.spellcraft.inventing.netherite", menu.data(InventingMenu.DATA_NETHERITE)),
                    8,
                    16,
                    (canPay & InventingMenu.CAN_PAY_NETHERITE) != 0 ? TEXT : CANNOT,
                    false);
        }
        if (tab == TAB_PARTS) {
            graphics.text(
                    font,
                    Component.translatable("gui.spellcraft.inventing.shape"),
                    InventingMenu.SHAPE_X - 6,
                    68,
                    TEXT,
                    false);
            graphics.text(
                    font,
                    Component.translatable("gui.spellcraft.inventing.power"),
                    InventingMenu.POWER_X - 6,
                    68,
                    TEXT,
                    false);
        } else if (tab == TAB_NUMBERS) {
            List<InventionNumber> numbers = kind().numbers();
            for (int row = 0; row < numbers.size() && row < ROWS.length; row++) {
                InventionNumber number = numbers.get(row);
                String value = formatValue(numberData(number, 1));
                graphics.text(
                        font,
                        Component.translatable("gui.spellcraft.inventing.number." + number.id())
                                .append(" " + value),
                        8,
                        ROWS[row],
                        TEXT,
                        false);
                Component next = numberData(number, 3) == 1
                        ? Component.translatable("gui.spellcraft.inventing.max")
                        : Component.translatable("gui.spellcraft.inventing.next", numberData(number, 2));
                graphics.text(font, next, WIDTH - 8 - font.width(next), ROWS[row], TEXT, false);
            }
        } else {
            graphics.text(font, Component.translatable("gui.spellcraft.inventing.durability"), 8, 52, TEXT, false);
            graphics.text(
                    font,
                    Component.translatable(
                            "gui.spellcraft.inventing.durability_start",
                            menu.data(InventingMenu.DATA_START_DURABILITY)),
                    8,
                    80,
                    TEXT,
                    false);
        }
        Reason reason = Reason.byIndex(menu.data(InventingMenu.DATA_REASON)).orElse(Reason.NONE);
        if (reason != Reason.NONE) {
            graphics.textWithWordWrap(
                    font,
                    Component.translatable(reason.key(), menu.data(InventingMenu.DATA_REASON_ARGUMENT)),
                    8,
                    98,
                    REASON_WIDTH,
                    reason.ok() ? TEXT : CANNOT,
                    false);
        }
    }

    /** A number's value for the screen: whole when it is whole, one decimal for a half, else two. */
    private static String formatValue(int thousandths) {
        if (thousandths % 1000 == 0) {
            return Integer.toString(thousandths / 1000);
        }
        return String.format(Locale.ROOT, thousandths % 500 == 0 ? "%.1f" : "%.2f", thousandths / 1000.0);
    }
}
