package io.github.willrieske.spellcraft.client.morph;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.willrieske.spellcraft.morph.MorphEntry;
import io.github.willrieske.spellcraft.morph.MorphFacts;
import io.github.willrieske.spellcraft.spell.rules.MorphDimensions;
import io.github.willrieske.spellcraft.spell.rules.MorphGrid;
import io.github.willrieske.spellcraft.spell.rules.MorphHints;
import io.github.willrieske.spellcraft.spell.rules.MorphMotion;
import io.github.willrieske.spellcraft.spell.rules.MorphMovement;
import io.github.willrieske.spellcraft.spell.rules.MorphPages;
import io.github.willrieske.spellcraft.spell.rules.MorphRank;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * The page about one kind, over the library: a turning picture, its facts and its relatives, or a black shape and hints
 * when the player does not have it. Clicking a relative goes to its page; Back and Escape go back one page and then to
 * the library. It reads what the server sent and decides nothing. Morph spec §5; Morph Part 5 spec §2.
 */
public final class MorphInfoScreen extends Screen {
    /** The panel's width in scaled pixels; the picture tool crops by it. */
    public static final int WIDTH = 248;

    /** The panel's height in scaled pixels; the picture tool crops by it. */
    public static final int HEIGHT = 222;

    static final int ROWS_X = 8;
    static final int ROWS_Y = 118;
    static final int ROW_LABEL = 56;
    static final int ROW_HEIGHT = 20;

    static final int MARGIN = 8;
    static final int PICTURE = 72;
    static final int PICTURE_Y = 20;
    static final int FACTS_X = MARGIN + PICTURE + MARGIN;
    static final int FACT_LABEL = 42;
    static final int FACT_HEIGHT = 14;
    static final int RANK_HEIGHT = 16;
    static final int SPAWNS_Y = 96;
    static final int LINE = 10;
    static final int SPAWNS_LINES = 2;
    static final int ABILITIES_X = 164;
    static final int ABILITIES_WIDTH = 76;
    static final int ABILITIES_HEIGHT = 80;
    static final int FLIES_Y = 20;
    static final int STYLE_Y = 32;
    static final int STYLE_HEIGHT = 16;
    static final int MORE_Y = 54;
    static final int PLAIN_Y = 36;
    static final int BACK_Y = 200;
    static final int BACK_WIDTH = 60;
    static final int BACK_HEIGHT = 18;
    private static final int TOOLTIP_WIDTH = 200;
    private static final int WINDOW = 0xFF8B8B8B;
    private static final float TURN_PER_TICK = 2.0F;
    private static final String CUT = "...";

    /** A place in the family tree: the shown row and the picture in it. */
    record Place(int row, int column) {}

    /** One shown row of the family tree. */
    private record Family(Component label, List<EntityType<?>> kinds) {}

    /** A fact's label and value, the rank's item, and the height of its line. */
    private record Fact(Component label, Component value, ItemStack item, int height) {}

    private final MobPictures pictures;
    private final MorphPages<EntityType<?>> pages;
    private int left;
    private int top;
    private int libraryVersion;
    private boolean spawnsArrived;
    private boolean owned;
    private float turn;
    private Component heading = Component.empty();
    private Component spawns = Component.empty();
    private List<Fact> facts = List.of();
    private List<Family> families = List.of();
    private @Nullable Component hovered;
    private @Nullable Button back;
    private @Nullable Button style;

    /**
     * The page of a kind.
     *
     * @param kind the kind
     */
    public MorphInfoScreen(EntityType<?> kind) {
        this(kind, new MobPictures());
    }

    /** The page of a kind over the library, whose pictures it shares. */
    MorphInfoScreen(EntityType<?> kind, MobPictures pictures) {
        super(Component.translatable("gui.spellcraft.morph.library"));
        this.pictures = pictures;
        this.pages = new MorphPages<>(kind);
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = Math.max(0, (height - HEIGHT) / 2); // Force Unicode Font can make the screen lower than the panel
        style = addRenderableWidget(Button.builder(Component.empty(), button -> {
                    FlyingStyleSetting.toggle(pages.current());
                    showStyle();
                })
                .bounds(left + ABILITIES_X + 4, top + ROWS_Y + STYLE_Y, ABILITIES_WIDTH - 8, STYLE_HEIGHT)
                .build());
        back = addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, button -> onClose())
                .bounds(left + (WIDTH - BACK_WIDTH) / 2, top + BACK_Y, BACK_WIDTH, BACK_HEIGHT)
                .build());
        rebuild();
    }

    /**
     * Reads everything the page shows; again for each page, library copy and arrival of the spawn
     * places. A changed config shows when the page opens again.
     */
    private void rebuild() {
        libraryVersion = ClientMorphLibrary.version();
        spawnsArrived = ClientMorphSpawns.arrived();
        EntityType<?> kind = pages.current();
        owned = ClientMorphLibrary.has(kind);
        LivingEntity mob = mob(kind);
        Component type = Component.translatable(
                "gui.spellcraft.morph.type." + MorphFacts.typeOf(kind, mob).id());
        Component unknown = Component.translatable("gui.spellcraft.morph.unknown");
        heading = owned ? kind.getDescription() : unknown;
        spawns = Component.translatable("gui.spellcraft.morph.info.spawns", spawnsText(kind));
        if (owned) {
            MorphRank rank = MorphFacts.rankOf(kind);
            Optional<MorphEntry> entry = ClientMorphLibrary.get(kind);
            String owner = entry.map(MorphEntry::owner).orElse("");
            facts = List.of(
                    fact("type", type),
                    fact("name", nameTag(entry)),
                    fact(
                            "hearts",
                            Component.literal(MorphGrid.hearts(
                                    mob == null ? MorphFacts.defaultHealth(kind) : mob.getMaxHealth()))),
                    new Fact(
                            label("rank"),
                            Component.translatable("gui.spellcraft.morph.rank." + rank.id()),
                            RankItems.of(rank),
                            RANK_HEIGHT),
                    fact(
                            "owner",
                            owner.isEmpty()
                                    ? Component.translatable("gui.spellcraft.morph.info.nobody")
                                    : Component.literal(owner)));
        } else {
            facts = List.of(
                    fact("type", hint(kind, "type", type)),
                    fact("name", unknown),
                    fact("hearts", unknown),
                    new Fact(label("rank"), unknown, ItemStack.EMPTY, RANK_HEIGHT),
                    fact("owner", unknown));
        }
        families = Arrays.stream(MorphFacts.Row.values())
                .map(row -> new Family(
                        Component.translatable("gui.spellcraft.morph.row." + row.id()),
                        MorphPages.shown(MorphFacts.relatives(kind, row))))
                .filter(family -> !family.kinds().isEmpty())
                .toList();
        showStyle();
    }

    /** The style button: only for a flying kind the player has. Morph Movement spec §3.3. */
    private void showStyle() {
        if (style == null) {
            return;
        }
        EntityType<?> kind = pages.current();
        boolean shown = owned && FlyingStyleSetting.has(kind);
        style.setVisible(shown); // the widget's field is protected: use the public method
        if (shown) {
            MorphMotion.Style now = FlyingStyleSetting.of(kind);
            style.setMessage(FlyingStyleSetting.text("gui.spellcraft.morph.flying.", now));
            style.setTooltip(Tooltip.create(FlyingStyleSetting.text("gui.spellcraft.morph.flying.tip.", now)));
        }
    }

    private @Nullable LivingEntity mob(EntityType<?> kind) {
        return minecraft.level == null ? null : pictures.mob(minecraft.level, kind, owned);
    }

    private Component nameTag(Optional<MorphEntry> entry) {
        ClientLevel level = minecraft.level;
        return entry.filter(present -> level != null)
                .flatMap(
                        present -> present.nameTag(Objects.requireNonNull(level).registryAccess()))
                .orElseGet(() -> Component.translatable("gui.spellcraft.morph.info.no_name"));
    }

    /** What follows "Spawns in": the note, the dimensions, or why there are none. Morph Part 5 spec §4. */
    private Component spawnsText(EntityType<?> kind) {
        Optional<Component> note = MorphFacts.of(kind).spawnNote();
        List<String> dimensions = ClientMorphSpawns.dimensionsOf(kind);
        if (note.isEmpty() && dimensions.isEmpty()) {
            return Component.translatable(
                    spawnsArrived ? "gui.spellcraft.morph.info.nowhere" : "gui.spellcraft.morph.info.not_yet");
        }
        Component text = note.orElseGet(() -> Component.literal(dimensions.stream()
                .map(id -> Component.translatableWithFallback(
                                Identifier.parse(id).toLanguageKey("dimension"), MorphDimensions.plainName(id))
                        .getString())
                .collect(Collectors.joining(", "))));
        return owned ? text : hint(kind, "spawns", text);
    }

    private static Component hint(EntityType<?> kind, String line, Component text) {
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(kind).toString();
        return Component.literal(MorphHints.hint(id, line, text.getString()));
    }

    private static Component label(String name) {
        return Component.translatable("gui.spellcraft.morph.info." + name);
    }

    private static Fact fact(String name, Component value) {
        return new Fact(label(name), value, ItemStack.EMPTY, FACT_HEIGHT);
    }

    @Override
    public void tick() {
        if (libraryVersion != ClientMorphLibrary.version() || spawnsArrived != ClientMorphSpawns.arrived()) {
            rebuild();
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        // Never super.extractBackground: the library under this page has used the one blur a frame allows.
        Panels.draw(graphics, left, top, WIDTH, HEIGHT);
        graphics.fill(
                left + MARGIN,
                top + PICTURE_Y,
                left + MARGIN + PICTURE,
                top + PICTURE_Y + PICTURE,
                owned ? Panels.OWNED : Panels.UNOWNED);
        graphics.fill(
                left + ABILITIES_X,
                top + ROWS_Y,
                left + ABILITIES_X + ABILITIES_WIDTH,
                top + ROWS_Y + ABILITIES_HEIGHT,
                WINDOW);
        for (int row = 0; row < families.size(); row++) {
            List<EntityType<?>> kinds = families.get(row).kinds();
            for (int column = 0; column < kinds.size(); column++) {
                int x = squareX(column);
                int y = top + ROWS_Y + row * ROW_HEIGHT;
                int color = ClientMorphLibrary.has(kinds.get(column)) ? Panels.OWNED : Panels.UNOWNED;
                graphics.fill(x, y, x + Panels.SQUARE - 1, y + Panels.SQUARE - 1, color);
            }
        }
    }

    private int squareX(int column) {
        return left + ROWS_X + ROW_LABEL + column * Panels.SQUARE;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        hovered = null;
        int middle = left + WIDTH / 2;
        int room = WIDTH - 2 * MARGIN;
        if (font.width(heading) > room) {
            drawCut(graphics, heading, left + MARGIN, top + 7, room); // a long modded or translated name. Spec §2.8
        } else {
            centered(graphics, heading, middle, top + 7);
        }
        drawPicture(graphics);
        int y = top + PICTURE_Y;
        for (Fact fact : facts) {
            y += drawFact(graphics, fact, y);
        }
        drawSpawns(graphics);
        drawFamilies(graphics);
        int window = left + ABILITIES_X + ABILITIES_WIDTH / 2;
        centered(graphics, label("abilities"), window, top + ROWS_Y + 6);
        drawAbilities(graphics, window);
        if (hovered != null) {
            graphics.setTooltipForNextFrame(
                    font, font.split(hovered, TOOLTIP_WIDTH), graphics.mouseX(), graphics.mouseY());
        }
    }

    /** What the kind can do, for a kind the player has; the rest is still to come. Morph Movement spec §3.4. */
    private void drawAbilities(GuiGraphicsExtractor graphics, int middle) {
        Optional<MorphMovement> movement =
                owned ? MorphMovement.of(EntityType.getKey(pages.current()).toString()) : Optional.empty();
        if (movement.isPresent()) {
            Component does = movement.get().flies() ? label("flies") : label("swims");
            centered(graphics, does, middle, top + ROWS_Y + FLIES_Y);
        }
        // A flying kind has the button between its "Flies" and the rest; a swimmer has no button and no gap
        int y = top + ROWS_Y + (owned && FlyingStyleSetting.has(pages.current()) ? MORE_Y : PLAIN_Y);
        Component rest = owned ? label("more_soon") : label("coming_soon");
        for (FormattedText line : font.splitIgnoringLanguage(rest, ABILITIES_WIDTH - 4)) {
            centered(graphics, Component.literal(line.getString(Integer.MAX_VALUE)), middle, y);
            y += LINE;
        }
    }

    /** Draws a line centered on {@code middle}, without the shadow of {@code centeredText}, as the page's other text. */
    private void centered(GuiGraphicsExtractor graphics, Component text, int middle, int y) {
        graphics.text(font, text, middle - font.width(text) / 2, y, Panels.LABEL, false);
    }

    /** The turning mob or black shape; an owned kind's spawn egg when no mob can be drawn. Morph Part 5 spec §2.3, §2.4. */
    private void drawPicture(GuiGraphicsExtractor graphics) {
        turn += graphics.partialTicks() * TURN_PER_TICK;
        EntityType<?> kind = pages.current();
        int x = left + MARGIN;
        int y = top + PICTURE_Y;
        LivingEntity mob = mob(kind);
        boolean drawn =
                mob != null && pictures.drawTurning(graphics, mob, x, y, x + PICTURE, y + PICTURE, turn, !owned);
        if (!drawn) {
            pictures.drawEgg(graphics, kind, owned, x, y, PICTURE);
        }
    }

    /** Draws a fact's line and returns its height. */
    private int drawFact(GuiGraphicsExtractor graphics, Fact fact, int y) {
        int textY = y + (fact.height() - 8) / 2;
        int x = left + FACTS_X;
        graphics.text(font, fact.label(), x, textY, Panels.LABEL, false);
        x += FACT_LABEL;
        if (!fact.item().isEmpty()) {
            graphics.item(fact.item(), x, y);
            x += 18;
        }
        drawCut(graphics, fact.value(), x, textY, left + WIDTH - MARGIN - x);
        return fact.height();
    }

    /** Draws one line, cut with "..." when it is too long; pointing at a cut line shows all of it. */
    private void drawCut(GuiGraphicsExtractor graphics, Component text, int x, int y, int room) {
        if (font.width(text) <= room) {
            graphics.text(font, text, x, y, Panels.LABEL, false);
            return;
        }
        graphics.text(font, cut(text.getString(), room), x, y, Panels.LABEL, false);
        hover(graphics, text, x, y - 1, room, LINE);
    }

    private String cut(String text, int room) {
        return font.plainSubstrByWidth(text, room - font.width(CUT)) + CUT;
    }

    private void hover(GuiGraphicsExtractor graphics, Component text, int x, int y, int w, int h) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        if (mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h) {
            hovered = text;
        }
    }

    private void drawSpawns(GuiGraphicsExtractor graphics) {
        int room = WIDTH - 2 * MARGIN;
        int x = left + MARGIN;
        List<FormattedText> lines = font.splitIgnoringLanguage(spawns, room);
        for (int i = 0; i < Math.min(SPAWNS_LINES, lines.size()); i++) {
            String line = lines.get(i).getString(Integer.MAX_VALUE);
            if (i == SPAWNS_LINES - 1 && lines.size() > SPAWNS_LINES) {
                line = cut(line + " " + lines.get(i + 1).getString(Integer.MAX_VALUE), room);
                hover(graphics, spawns, x, top + SPAWNS_Y, room, SPAWNS_LINES * LINE);
            }
            graphics.text(font, line, x, top + SPAWNS_Y + i * LINE, Panels.LABEL, false);
        }
    }

    private void drawFamilies(GuiGraphicsExtractor graphics) {
        if (minecraft.level == null) {
            return;
        }
        for (int row = 0; row < families.size(); row++) {
            Family family = families.get(row);
            int y = top + ROWS_Y + row * ROW_HEIGHT;
            drawCut(graphics, family.label(), left + ROWS_X, y + 5, ROW_LABEL - 2);
            for (int column = 0; column < family.kinds().size(); column++) {
                EntityType<?> relative = family.kinds().get(column);
                boolean has = ClientMorphLibrary.has(relative);
                pictures.drawSquare(graphics, minecraft.level, relative, has, squareX(column), y);
                hover(
                        graphics,
                        has ? relative.getDescription() : Component.translatable("gui.spellcraft.morph.unknown"),
                        squareX(column),
                        y,
                        Panels.SQUARE,
                        Panels.SQUARE);
            }
        }
    }

    /**
     * The picture at a point of the panel, or null.
     *
     * @param x pixels from the panel's left
     * @param y pixels from the panel's top
     * @param sizes how many pictures each shown row has
     * @return the place
     */
    static @Nullable Place relativeAt(double x, double y, int[] sizes) {
        double across = x - ROWS_X - ROW_LABEL;
        double down = y - ROWS_Y;
        if (across < 0 || down < 0) {
            return null;
        }
        int row = (int) (down / ROW_HEIGHT);
        int column = (int) (across / Panels.SQUARE);
        boolean onPicture = down - row * ROW_HEIGHT < Panels.SQUARE;
        return row < sizes.length && column < sizes[row] && onPicture ? new Place(row, column) : null;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        // Back and the squares have the same places on every page: a double click must not walk two pages. Morph Part 5
        // spec §2.2, §2.5.
        if (doubleClick && back != null && back.isMouseOver(event.x(), event.y())) {
            return true;
        }
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            Place place = relativeAt(
                    event.x() - left,
                    event.y() - top,
                    families.stream().mapToInt(family -> family.kinds().size()).toArray());
            if (place != null) {
                if (!doubleClick && pages.open(families.get(place.row()).kinds().get(place.column()))) {
                    turnPage();
                }
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (MorphClient.MORPH_LIBRARY.matches(event)) {
            minecraft.gui.setScreen(null); // the library under this page too
            return true;
        }
        return super.keyPressed(event);
    }

    /** Shows the page now on top, and lets the narrator say so. */
    private void turnPage() {
        rebuild();
        triggerImmediateNarration(false);
    }

    /** The narrator reads the page's title: the kind's name, or "???". */
    @Override
    public Component getNarrationMessage() {
        return heading;
    }

    /** Back and Escape: one page back, or down to the library. */
    @Override
    public void onClose() {
        if (pages.back()) {
            turnPage();
        } else {
            super.onClose();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
