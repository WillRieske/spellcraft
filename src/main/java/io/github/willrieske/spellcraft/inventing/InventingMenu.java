package io.github.willrieske.spellcraft.inventing;

import com.mojang.logging.LogUtils;
import io.github.willrieske.spellcraft.config.ServerConfig;
import io.github.willrieske.spellcraft.inventing.rules.BookRules;
import io.github.willrieske.spellcraft.inventing.rules.ButtonIds;
import io.github.willrieske.spellcraft.inventing.rules.DurabilityRule;
import io.github.willrieske.spellcraft.inventing.rules.InventionNumber;
import io.github.willrieske.spellcraft.inventing.rules.Kind;
import io.github.willrieske.spellcraft.inventing.rules.NameRule;
import io.github.willrieske.spellcraft.inventing.rules.PageCover;
import io.github.willrieske.spellcraft.inventing.rules.Prices;
import io.github.willrieske.spellcraft.inventing.rules.Reason;
import io.github.willrieske.spellcraft.inventing.rules.ResultCheck;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/**
 * The Inventing Table's menu. The server's copy holds the draft and decides everything; the client's copy holds only
 * the slots and the data values vanilla syncs to it.
 *
 * <p>Inventing spec §2.4 to §2.7, §10.1.
 */
public final class InventingMenu extends AbstractContainerMenu {
    /** Where an impossible payment failure is logged. */
    private static final Logger LOGGER = LogUtils.getLogger();

    /** The slot of the shape part. */
    public static final int SHAPE_SLOT = 0;

    /** The slot of the power part. */
    public static final int POWER_SLOT = 1;

    /** The slot that shows the result. */
    public static final int RESULT_SLOT = 2;

    /** The first of the player's inventory slots in this menu. */
    private static final int INVENTORY_START = 3;

    /** The data index of the emeralds the draft costs. */
    public static final int DATA_EMERALDS = 0;

    /** The data index of the netherite the draft costs. */
    public static final int DATA_NETHERITE = 1;

    /** The data index of the bits that say which prices the player can pay. */
    public static final int DATA_CAN_PAY = 2;

    /** The data index of whether the player is a free inventor. */
    public static final int DATA_FREE = 3;

    /** The data index of the reason, as its position in {@link Reason}. */
    public static final int DATA_REASON = 4;

    /** The data index of the number a reason names, such as the largest durability. */
    public static final int DATA_REASON_ARGUMENT = 5;

    /** The data index of the draft's kind, as its position in {@link Kind}. */
    public static final int DATA_KIND = 6;

    /** The data index of the power part's own durability. */
    public static final int DATA_START_DURABILITY = 7;

    /** The data index of the durability the draft will have. */
    public static final int DATA_DURABILITY = 8;

    /** The data index of how many times this menu has taken an invention. */
    public static final int DATA_TAKES = 9;

    /** The data index of the first number's values. */
    public static final int DATA_NUMBERS = 10;

    /** How many data values each number has: its steps, its value in thousandths, its next price, and its ceiling. */
    public static final int PER_NUMBER = 4;

    /** How many data values the menu has. */
    public static final int DATA_COUNT = DATA_NUMBERS + InventionNumber.values().length * PER_NUMBER;

    /** The bit of {@link #DATA_CAN_PAY} that says the emeralds can be paid. */
    public static final int CAN_PAY_EMERALDS = 1;

    /** The bit of {@link #DATA_CAN_PAY} that says the netherite can be paid. */
    public static final int CAN_PAY_NETHERITE = 2;

    /** The translation key of the screen's title. */
    public static final String TITLE_KEY = "container.spellcraft.inventing_table";

    /** The translation key of the notice everyone sees when something is invented. */
    public static final String NOTICE_KEY = "message.spellcraft.inventing.notice";

    /** Where the shape slot is drawn; the screen draws its well at the same place. */
    public static final int SHAPE_X = 44;

    /** Where the power slot is drawn. */
    public static final int POWER_X = 80;

    /** Where both part slots are drawn, from the top. */
    public static final int PARTS_Y = 78;

    /** Where the result slot is drawn, from the left. */
    public static final int RESULT_X = 152;

    /** Where the result slot is drawn, from the top. */
    public static final int RESULT_Y = 106;

    /** Where the player's inventory is drawn, from the left. */
    public static final int INVENTORY_X = 8;

    /** Where the player's inventory is drawn, from the top. */
    public static final int INVENTORY_Y = 140;

    /** Whether the two part slots are in view. The screen clears it on other tabs; the server never does. */
    public boolean partsShown = true;

    /** The shape and power parts. */
    private final Container parts = new SimpleContainer(2);

    /** The one-slot container that shows the preview. */
    private final Container result = new SimpleContainer(1);

    /** The values the screen reads. */
    private final ContainerData data = new SimpleContainerData(DATA_COUNT);

    /** Where the table is, for the distance check. */
    private final ContainerLevelAccess access;

    /** The player who owns the menu. */
    private final Player player;

    /** The book the server's menu writes to, or null on the client. */
    private final @Nullable Book book;

    /** The draft's kind. */
    private Kind kind = Kind.MELEE;

    /** The steps taken for each number. */
    private final Map<InventionNumber, Integer> steps = new EnumMap<>(InventionNumber.class);

    /** The typed name. */
    private String name = "";

    /** The typed durability. */
    private String durabilityText = "";

    /** How many times this menu has taken an invention. */
    private int takes;

    /** The id the next page will have; it changes only after a take. */
    private UUID nextPageId = UUID.randomUUID();

    /** The emeralds the draft costs this player, 0 for a free inventor; set by {@link #recompute}. */
    private long owedEmeralds;

    /** The netherite the draft costs this player, 0 for a free inventor; set by {@link #recompute}. */
    private long owedNetherite;

    /** The reason the store gave when it refused the page, shown until the draft changes. */
    private @Nullable Reason storeReason;

    /** The draft {@link #storeReason} was for, as {@link #draftKey} made it. */
    private @Nullable Object storeReasonDraft;

    /** The description the preview was built from. */
    private @Nullable Description lastDescription;

    /** The preview built from {@link #lastDescription}. */
    private ItemStack lastPreview = ItemStack.EMPTY;

    /**
     * The client's menu.
     *
     * @param containerId the menu's id
     * @param inventory the player's inventory
     */
    public InventingMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, ContainerLevelAccess.NULL, null);
    }

    /**
     * The server's menu, for the table at {@code access}, writing to {@code book}.
     *
     * @param containerId the menu's id
     * @param inventory the player's inventory
     * @param access where the table is
     * @param book the book to write to, or null for the client's copy
     */
    public InventingMenu(int containerId, Inventory inventory, ContainerLevelAccess access, @Nullable Book book) {
        super(ModInventing.INVENTING_MENU.get(), containerId);
        this.access = access;
        this.player = inventory.player;
        this.book = book;
        addSlot(new PartSlot(parts, SHAPE_SLOT, SHAPE_X, PARTS_Y));
        addSlot(new PartSlot(parts, POWER_SLOT, POWER_X, PARTS_Y));
        addSlot(new ShowOnlySlot(result, 0, RESULT_X, RESULT_Y));
        addStandardInventorySlots(inventory, INVENTORY_X, INVENTORY_Y);
        addDataSlots(data);
        // vanilla sends every slot and data value when the menu opens, before the first tick: work them out now
        refresh();
    }

    /** A part slot, hidden while the screen shows another tab. */
    private final class PartSlot extends Slot {
        /**
         * Makes a part slot in {@code container}.
         *
         * @param container the container holding the part
         * @param index the slot's index in that container
         * @param x the slot's x position on the screen
         * @param y the slot's y position on the screen
         */
        PartSlot(Container container, int index, int x, int y) {
            super(container, index, x, y, Section.INPUT);
        }

        /** The slot is active while the screen shows the parts. */
        @Override
        public boolean isActive() {
            return partsShown;
        }
    }

    /**
     * One of the data values the screen reads.
     *
     * @param index the data index
     * @return the value
     */
    public int data(int index) {
        return data.get(index);
    }

    /**
     * Sets the two typed fields. The packet's codec has already limited their lengths.
     *
     * @param name the typed name
     * @param durability the typed durability
     */
    public void setText(String name, String durability) {
        this.name = name;
        this.durabilityText = durability;
    }

    /** The menu stays open while the table stands and the player is near it. */
    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, ModInventing.INVENTING_TABLE.get());
    }

    /** Works the draft out again, then lets vanilla send whatever changed. The server calls this every tick. */
    @Override
    public void broadcastChanges() {
        refresh();
        super.broadcastChanges();
    }

    /** Works the draft out again when this is the server's menu; the client's has no book and nothing to work out. */
    private void refresh() {
        if (player instanceof ServerPlayer inventor && book != null) {
            recompute(inventor, book);
        }
    }

    /** The steps taken for {@code number}. */
    private int steps(InventionNumber number) {
        return steps.getOrDefault(number, 0);
    }

    /** Everything a stored refusal belongs to: when any of it changes, the refusal is forgotten. */
    private Object draftKey() {
        return List.of(
                kind,
                Map.copyOf(steps),
                name,
                durabilityText,
                Part.of(parts.getItem(SHAPE_SLOT)),
                Part.of(parts.getItem(POWER_SLOT)));
    }

    /**
     * Works out the reason, the costs, the preview and every data value from the draft, and returns the reason.
     * Inventing spec §2.6. The book is read once, through one snapshot, so a busy book file costs one failed read a
     * tick and not one for each question. The menu's data values are enum positions on the wire, so the ordinals are
     * the data.
     */
    @SuppressWarnings("EnumOrdinal")
    private Reason recompute(ServerPlayer inventor, Book book) {
        BookStore.Snapshot snapshot = book.snapshot();
        ItemStack shape = parts.getItem(SHAPE_SLOT);
        ItemStack power = parts.getItem(POWER_SLOT);
        boolean free = Inventors.isFree(inventor);
        int startDurability = PartReader.startDurability(power);
        DurabilityRule.Parsed durability = DurabilityRule.parse(durabilityText, startDurability);

        long emeralds = 0;
        for (InventionNumber number : kind.numbers()) {
            emeralds = Prices.add(emeralds, Prices.emeralds(steps(number)));
        }
        long netherite = durability.valid() ? Prices.netherite(startDurability, durability.durability()) : 0;
        Inventory inventory = inventor.getInventory();
        boolean canEmeralds = free || Wallet.covers(inventory, Items.EMERALD, Items.EMERALD_BLOCK, emeralds);
        boolean canNetherite =
                free || Wallet.covers(inventory, Items.NETHERITE_INGOT, Items.NETHERITE_BLOCK, netherite);
        owedEmeralds = free ? 0 : emeralds;
        owedNetherite = free ? 0 : netherite;

        String clean = NameRule.clean(name);
        Optional<Description> drafted = shape.isEmpty() || power.isEmpty() || !durability.valid()
                ? Optional.empty()
                : Optional.of(InventionStacks.describe(
                        kind,
                        shape,
                        power,
                        steps,
                        durability.durability(),
                        clean,
                        inventor.getGameProfile().name(),
                        inventor.getUUID(),
                        nextPageId));
        // The book's covers are built once, and only when the typed name can be used: with a name that is empty or not
        // allowed the result check stops before it asks about the book, so neither lookup is needed.
        NameRule.Verdict nameVerdict = NameRule.check(name);
        boolean nameUsable = nameVerdict == NameRule.Verdict.OK;
        List<PageCover> covers = nameUsable ? Book.covers(snapshot) : List.of();
        Optional<Description> own = nameUsable
                ? drafted.flatMap(draft -> ownPage(book, snapshot, covers, inventor, clean, draft))
                : Optional.empty();
        BookRules.Room room = nameUsable
                ? BookRules.room(
                        covers,
                        clean,
                        inventor.getUUID(),
                        ServerConfig.maxInventions(),
                        ServerConfig.maxInventionsPerPlayer(),
                        free)
                : BookRules.Room.OK;
        Reason reason = ResultCheck.first(new ResultCheck.Inputs(
                !shape.isEmpty(),
                !power.isEmpty(),
                InventionStacks.isCopy(shape) || InventionStacks.isCopy(power),
                kind,
                PartReader.isTool(power),
                PartReader.isFood(power),
                durability.valid(),
                nameVerdict,
                own.isPresent(),
                room,
                canEmeralds && canNetherite));
        if (storeReason != null && !draftKey().equals(storeReasonDraft)) {
            storeReason = null;
            storeReasonDraft = null;
        }
        if (reason.ok() && storeReason != null) {
            reason = storeReason;
        }

        // The preview is built from the page when there is one, so every copy of one invention is the same. It is
        // built again only when the description changes: an equal description keeps the same stack, so vanilla's
        // ItemStack.matches finds it identical and sends nothing.
        if (reason.ok()) {
            Description shown = own.or(() -> drafted).orElseThrow();
            if (!shown.equals(lastDescription)) {
                lastDescription = shown;
                lastPreview = InventionStacks.copy(shown);
            }
            result.setItem(0, lastPreview);
        } else {
            result.setItem(0, ItemStack.EMPTY);
        }

        data.set(DATA_EMERALDS, clamp(emeralds));
        data.set(DATA_NETHERITE, clamp(netherite));
        data.set(DATA_CAN_PAY, (canEmeralds ? CAN_PAY_EMERALDS : 0) | (canNetherite ? CAN_PAY_NETHERITE : 0));
        data.set(DATA_FREE, free ? 1 : 0);
        data.set(DATA_REASON, reason.ordinal());
        data.set(DATA_REASON_ARGUMENT, clamp(DurabilityRule.bound(startDurability)));
        data.set(DATA_KIND, kind.ordinal());
        data.set(DATA_START_DURABILITY, startDurability);
        data.set(DATA_DURABILITY, durability.valid() ? durability.durability() : startDurability);
        data.set(DATA_TAKES, takes);
        for (InventionNumber number : InventionNumber.values()) {
            int at = DATA_NUMBERS + number.ordinal() * PER_NUMBER;
            double start = PartReader.start(power, number);
            int taken = steps(number);
            data.set(at, taken);
            data.set(at + 1, clamp(Math.round(number.value(start, taken) * 1000.0)));
            data.set(at + 2, clamp(Prices.nextStep(taken)));
            data.set(at + 3, number.atCeiling(start, taken) ? 1 : 0);
        }
        return reason;
    }

    /** A price or a value as a data value: the largest one when it does not fit. */
    private static int clamp(long value) {
        return (int) Math.min(value, Integer.MAX_VALUE);
    }

    /**
     * The page the player is making again, if the typed name is the name of a page they invented and the draft is that
     * same invention. {@code snapshot} is the one book read of this tick and {@code covers} its covers.
     */
    private static Optional<Description> ownPage(
            Book book,
            BookStore.Snapshot snapshot,
            List<PageCover> covers,
            ServerPlayer inventor,
            String name,
            Description draft) {
        return BookRules.byName(covers, name)
                .flatMap(cover -> snapshot.pages().stream()
                        .filter(page -> page.cover().id().equals(cover.id()))
                        .findFirst())
                .filter(page -> page.cover().inventorId().equals(inventor.getUUID()))
                .flatMap(book::description)
                .filter(page -> page.body().sameInvention(draft.body()));
    }

    /**
     * A click on one of the screen's buttons. An id that does not decode changes nothing and returns false, so vanilla
     * sends nothing. Any id that decodes to a known action for this menu returns true, even when the draft does not
     * allow it (an unavailable kind, a number of another kind, a step at the ceiling or a step down at 0): that click
     * changes nothing either.
     */
    @Override
    public boolean clickMenuButton(Player clicker, int id) {
        if (!(clicker instanceof ServerPlayer inventor) || book == null) {
            return false;
        }
        Optional<ButtonIds.Click> click = ButtonIds.decode(id);
        if (click.isEmpty()) {
            return false;
        }
        int argument = click.get().argument();
        switch (click.get().action()) {
            case SET_KIND -> Kind.byIndex(argument).filter(Kind::available).ifPresent(this::setKind);
            case STEP_UP -> number(argument).ifPresent(this::stepUp);
            case STEP_DOWN ->
                number(argument)
                        .ifPresent(
                                number -> steps.computeIfPresent(number, (key, taken) -> taken > 1 ? taken - 1 : null));
            case INVENT -> take(inventor, book, false);
            case INVENT_SHIFT -> take(inventor, book, true);
        }
        return true;
    }

    /** Changes the kind; a different kind starts again with no steps. */
    private void setKind(Kind chosen) {
        if (chosen != kind) {
            kind = chosen;
            steps.clear();
        }
    }

    /** The number at a wire position, when the draft's kind has it. */
    private Optional<InventionNumber> number(int index) {
        return InventionNumber.byIndex(index).filter(number -> kind.numbers().contains(number));
    }

    /** Takes one more step of {@code number}, unless it is at its ceiling. */
    private void stepUp(InventionNumber number) {
        double start = PartReader.start(parts.getItem(POWER_SLOT), number);
        if (!number.atCeiling(start, steps(number))) {
            steps.put(number, steps(number) + 1);
        }
    }

    /** Takes the invention: every check again, then the four steps of Inventing spec §2.7, in order. */
    private void take(ServerPlayer inventor, Book book, boolean shift) {
        // A store's refusal lasts between ticks, not between clicks: every click asks the store again.
        storeReason = null;
        storeReasonDraft = null;
        Reason reason = recompute(inventor, book);
        Description described = result.getItem(0).get(ModInventing.DESCRIPTION);
        if (!reason.ok() || described == null) {
            return;
        }
        boolean free = Inventors.isFree(inventor);
        // 1. The page. Making your own invention again adds nothing.
        if (reason == Reason.NONE) {
            BookStore.Outcome outcome =
                    book.add(described, ServerConfig.maxInventions(), ServerConfig.maxInventionsPerPlayer(), free);
            if (outcome != BookStore.Outcome.DONE) {
                storeReason = reasonOf(outcome);
                storeReasonDraft = draftKey();
                recompute(inventor, book);
                return;
            }
        }
        // 2. The payment and the parts. `recompute` has just found both prices covered, so a failure here is a bug.
        // Both amounts are checked before either is paid, so a failure takes nothing: log it and stop with the parts
        // and the money untouched. The page stays, and the next click makes the player's own invention again.
        Inventory inventory = inventor.getInventory();
        boolean covered = Wallet.covers(inventory, Items.EMERALD, Items.EMERALD_BLOCK, owedEmeralds)
                && Wallet.covers(inventory, Items.NETHERITE_INGOT, Items.NETHERITE_BLOCK, owedNetherite);
        // A payment that still fails after both were covered is logged the same way; nothing more is taken.
        boolean paid = covered
                && Wallet.pay(inventor, Items.EMERALD, Items.EMERALD_BLOCK, owedEmeralds)
                && Wallet.pay(inventor, Items.NETHERITE_INGOT, Items.NETHERITE_BLOCK, owedNetherite);
        if (!paid) {
            LOGGER.error(
                    "{} could not pay for the invention '{}' although every check had passed",
                    inventor.getGameProfile().name(),
                    described.name());
            return;
        }
        parts.removeItem(SHAPE_SLOT, 1);
        parts.removeItem(POWER_SLOT, 1);
        // 3. The copy.
        ItemStack copy = InventionStacks.copy(described);
        if (!shift && getCarried().isEmpty()) {
            setCarried(copy);
        } else {
            inventor.getInventory().placeItemBackInInventory(copy, Prediction.SERVER_ONLY);
        }
        // 4. The notice.
        if (reason == Reason.NONE) {
            inventor.level()
                    .getServer()
                    .getPlayerList()
                    .broadcastSystemMessage(
                            Component.translatable(NOTICE_KEY, inventor.getDisplayName(), described.name()), false);
        }
        name = "";
        takes++;
        nextPageId = UUID.randomUUID();
        recompute(inventor, book);
    }

    /**
     * The reason line for a store's refusal; also used by the remove command.
     *
     * @param outcome how the store's change went
     * @return the reason that says so
     */
    static Reason reasonOf(BookStore.Outcome outcome) {
        return switch (outcome) {
            case NAME_TAKEN -> Reason.NAME_TAKEN;
            case BOOK_FULL -> Reason.BOOK_FULL;
            case PLAYER_FULL -> Reason.PLAYER_FULL;
            case NOT_READ -> Reason.NOT_READ;
            case NEWER_BOOK -> Reason.NEWER_BOOK;
            case NOT_SAVED, DONE -> Reason.NOT_SAVED;
        };
    }

    /** Shift-click: a part goes back to the inventory, an inventory item goes to a part slot. The result stays. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (index == RESULT_SLOT || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        boolean moved = index < INVENTORY_START
                ? moveItemStackTo(stack, INVENTORY_START, slots.size(), true)
                : moveItemStackTo(stack, SHAPE_SLOT, RESULT_SLOT, false);
        if (!moved) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return before;
    }

    /** Gives both parts back, or drops them after a log-out or a death. The preview is nobody's and is not given. */
    @Override
    public void removed(Player player) {
        super.removed(player);
        if (player instanceof ServerPlayer) {
            clearContainer(player, parts);
        }
    }
}
