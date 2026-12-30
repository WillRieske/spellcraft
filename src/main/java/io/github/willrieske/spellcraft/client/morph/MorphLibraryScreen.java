package io.github.willrieske.spellcraft.client.morph;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.willrieske.spellcraft.morph.Collecting;
import io.github.willrieske.spellcraft.morph.MorphFacts;
import io.github.willrieske.spellcraft.morph.MorphKinds;
import io.github.willrieske.spellcraft.morph.Shells;
import io.github.willrieske.spellcraft.spell.rules.MorphGrid;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * The Morph Library: a gray panel in the creative inventory's style, a 9 by 5 grid that scrolls, Yourself first and
 * then every collectable kind A to Z, owned kinds on blue with their exact mob, the rest as black shapes on a darker
 * gray, a yellow outline on the shape the player is in, a count, a search box and a label on owned squares. A plain
 * screen: it moves no items and decides nothing. A left-click on an owned square (or Yourself) that is not the current
 * shape opens {@link ConfirmMorphScreen}; a right-click opens {@link MorphInfoScreen}. An owned square shows its rank's item in
 * the bottom right corner. Morph spec §4; Morph Part 5 spec §2.6.
 */
public final class MorphLibraryScreen extends Screen {
    /** The panel's width in scaled pixels; the picture tool crops by it. */
    public static final int WIDTH = 195;

    /** The panel's height in scaled pixels; the picture tool crops by it. */
    public static final int HEIGHT = 128;

    private static final int GRID_X = 9;
    private static final int GRID_Y = 18;
    private static final int TRACK_X = 175;
    private static final int TRACK_WIDTH = 12;
    private static final int TRACK_HEIGHT = Panels.SQUARE * MorphGrid.VISIBLE_ROWS;
    private static final int THUMB_HEIGHT = 15;
    private static final int COUNT_Y = GRID_Y + TRACK_HEIGHT + 4;

    private static final int TRACK = 0xFF8B8B8B;
    private static final int OUTLINE = 0xFFFFD800;
    private static final int LABEL = Panels.LABEL;

    private static final Identifier SCROLLER = Identifier.withDefaultNamespace("container/creative_inventory/scroller");
    private static final Identifier SCROLLER_DISABLED =
            Identifier.withDefaultNamespace("container/creative_inventory/scroller_disabled");

    private final MobPictures pictures = new MobPictures();
    private final Map<String, EntityType<?>> kindsById = new HashMap<>();
    private final Map<String, ItemStack> rankItems = new HashMap<>();
    private List<MorphGrid.Kind> kinds = List.of();
    private List<MorphGrid.Kind> squares = List.of();
    private int libraryVersion = -1;
    private int current;
    private int left;
    private int top;
    private float scroll;
    private boolean dragging;
    private @Nullable EditBox search;

    /** Opens the library with an empty search box and the grid at the top. */
    public MorphLibraryScreen() {
        super(Component.translatable("gui.spellcraft.morph.library"));
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = panelTop(height);
        EditBox box =
                new EditBox(font, left + 82, top + 5, 88, 10, Component.translatable("gui.spellcraft.morph.search"));
        box.setMaxLength(50);
        // Vanilla rebuilds the widgets on a resize or a GUI-scale change; carry the typed text over (set before the
        // responder, so it does not filter twice).
        box.setValue(search == null ? "" : search.getValue());
        box.setHint(Component.translatable("gui.spellcraft.morph.search"));
        box.setResponder(text -> refilter());
        search = addRenderableWidget(box);
        rebuild();
    }

    /** Every collectable kind as the grid sees it, owned or not; rebuilt when a new library copy arrives. */
    private void rebuild() {
        libraryVersion = ClientMorphLibrary.version();
        kindsById.clear();
        rankItems.clear();
        List<MorphGrid.Kind> all = new ArrayList<>();
        for (EntityType<?> kind : MorphKinds.all()) {
            String id = BuiltInRegistries.ENTITY_TYPE.getKey(kind).toString();
            kindsById.put(id, kind);
            boolean has = ClientMorphLibrary.has(kind);
            all.add(new MorphGrid.Kind(id, kind.getDescription().getString(), has));
            if (has) {
                rankItems.put(id, RankItems.of(MorphFacts.rankOf(kind)));
            }
        }
        kinds = List.copyOf(all);
        refilter();
    }

    private void refilter() {
        squares = MorphGrid.squares(kinds, search == null ? "" : search.getValue());
        if (rows() <= MorphGrid.VISIBLE_ROWS) {
            scroll = 0.0F;
        }
    }

    /**
     * The screen row of the panel's top edge: the panel is centered. The screen's own layout ({@code init}) and
     * {@link #gridBottom} both use it, so a test of the one guards the other.
     *
     * @param screenHeight the scaled height of the screen
     * @return the panel's top edge, in pixels from the top of the screen
     */
    static int panelTop(int screenHeight) {
        return (screenHeight - HEIGHT) / 2;
    }

    /**
     * The screen row just below the grid's last row of squares.
     *
     * @param screenHeight the scaled height of the screen
     * @return the grid's bottom edge, in pixels from the top of the screen
     */
    static int gridBottom(int screenHeight) {
        return panelTop(screenHeight) + GRID_Y + TRACK_HEIGHT;
    }

    /**
     * The kinds whose mob picture could not be built or drawn since the game started (each fell back to its spawn egg
     * or to nothing). The picture tool fails its run on any, because nothing else would notice. Morph Part 5 spec §2.3.
     *
     * @return one line for each
     */
    public static List<String> pictureProblems() {
        return MobPictures.problems();
    }

    /** Rows of the grid, Yourself included. */
    private int rows() {
        return MorphGrid.rows(squares.size() + 1);
    }

    /** The square under a screen position, or -1; square 0 is Yourself. */
    private int squareAt(double x, double y) {
        return MorphGrid.squareAt(
                x - left - GRID_X, y - top - GRID_Y, Panels.SQUARE, MorphGrid.firstRow(scroll, rows()), squares.size());
    }

    /**
     * The square the player's current shape is in: Yourself (0) outside a shell, the shell's kind's square plus one,
     * or -1 when the search filtered that kind out (nothing is outlined then). Morph spec §4.6.
     */
    private int currentShape() {
        Mob shell = minecraft == null || minecraft.player == null ? null : Shells.shellOf(minecraft.player);
        String kindId = shell == null
                ? null
                : BuiltInRegistries.ENTITY_TYPE.getKey(shell.getType()).toString();
        return MorphGrid.shapeSquare(squares, kindId);
    }

    @Override
    public void tick() {
        if (libraryVersion != ClientMorphLibrary.version()) {
            rebuild();
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        current = currentShape(); // once a frame: the squares and the outline read it
        Panels.draw(graphics, left, top, WIDTH, HEIGHT);
        graphics.fill(left + TRACK_X, top + GRID_Y, left + TRACK_X + TRACK_WIDTH, top + GRID_Y + TRACK_HEIGHT, TRACK);
        int first = MorphGrid.firstRow(scroll, rows());
        for (int row = 0; row < MorphGrid.VISIBLE_ROWS; row++) {
            for (int column = 0; column < MorphGrid.COLUMNS; column++) {
                int index = MorphGrid.squareIndex(column, row, first, squares.size());
                if (index < 0) {
                    continue;
                }
                int x = left + GRID_X + column * Panels.SQUARE;
                int y = top + GRID_Y + row * Panels.SQUARE;
                boolean owned = index == 0 || squares.get(index - 1).owned();
                graphics.fill(
                        x, y, x + Panels.SQUARE - 1, y + Panels.SQUARE - 1, owned ? Panels.OWNED : Panels.UNOWNED);
                if (index == current) {
                    graphics.outline(x - 1, y - 1, Panels.SQUARE + 1, Panels.SQUARE + 1, OUTLINE);
                }
            }
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        graphics.text(font, title, left + 8, top + 6, LABEL, false);
        int first = MorphGrid.firstRow(scroll, rows());
        // The page always hides the whole library, and each square's picture is a full render pass: skip them while
        // it is open (the confirm box leaves the grid showing, so it keeps them). Morph Part 5 spec §2.3.
        boolean covered = minecraft != null && minecraft.gui.screen() instanceof MorphInfoScreen;
        for (int row = 0; row < MorphGrid.VISIBLE_ROWS && !covered; row++) {
            for (int column = 0; column < MorphGrid.COLUMNS; column++) {
                int index = MorphGrid.squareIndex(column, row, first, squares.size());
                if (index >= 0) {
                    drawSquare(
                            graphics,
                            index,
                            left + GRID_X + column * Panels.SQUARE,
                            top + GRID_Y + row * Panels.SQUARE);
                }
            }
        }
        boolean canScroll = rows() > MorphGrid.VISIBLE_ROWS;
        graphics.blitSprite(
                GuiPipeline.TEXTURED,
                canScroll ? SCROLLER : SCROLLER_DISABLED,
                left + TRACK_X,
                top + GRID_Y + (int) ((TRACK_HEIGHT - THUMB_HEIGHT) * scroll),
                TRACK_WIDTH,
                THUMB_HEIGHT);
        long owned = kinds.stream().filter(MorphGrid.Kind::owned).count();
        graphics.text(
                font,
                Component.translatable("gui.spellcraft.morph.collected", owned, kinds.size()),
                left + 8,
                top + COUNT_Y,
                LABEL,
                false);
        int hovered = squareAt(graphics.mouseX(), graphics.mouseY());
        if (hovered >= 0) {
            graphics.setTooltipForNextFrame(font, label(hovered), graphics.mouseX(), graphics.mouseY());
        }
    }

    /** Draws one square's picture: the player, an owned mob, a black shape, or an owned kind's spawn egg. */
    private void drawSquare(GuiGraphicsExtractor graphics, int index, int x, int y) {
        if (minecraft == null || minecraft.level == null || minecraft.player == null) {
            return;
        }
        if (index == 0) {
            pictures.draw(
                    graphics, minecraft.player, x + 1, y + 1, x + Panels.SQUARE - 2, y + Panels.SQUARE - 2, false);
            return;
        }
        MorphGrid.Kind square = squares.get(index - 1);
        EntityType<?> kind = kindsById.get(square.id());
        if (kind == null) {
            return; // an id this client does not know
        }
        pictures.drawSquare(graphics, minecraft.level, kind, square.owned(), x, y);
        ItemStack rank = rankItems.get(square.id());
        if (rank != null) {
            // Half size, in the bottom right corner; drawn after the mob, so it lands on top. Morph Part 5 spec §2.6.
            graphics.pose().pushMatrix();
            graphics.pose().translate(x + Panels.SQUARE / 2.0F, y + Panels.SQUARE / 2.0F);
            graphics.pose().scale(0.5F, 0.5F);
            graphics.item(rank, 0, 0);
            graphics.pose().popMatrix();
        }
    }

    /**
     * The label of a square: "Yourself"; "Wolf (Rex), 4 hearts" for an owned kind; "???" for the rest. Morph spec §4.9.
     */
    private Component label(int index) {
        if (index == 0) {
            return Component.translatable("gui.spellcraft.morph.yourself");
        }
        MorphGrid.Kind square = squares.get(index - 1);
        if (!square.owned() || minecraft == null || minecraft.level == null) {
            return Component.translatable("gui.spellcraft.morph.unknown");
        }
        EntityType<?> kind = kindsById.get(square.id());
        Component name = kind.getDescription();
        Optional<Component> tag =
                ClientMorphLibrary.get(kind).flatMap(entry -> entry.nameTag(minecraft.level.registryAccess()));
        Component named = tag.<Component>map(t -> Component.translatable(Collecting.NAMED_KEY, name, t))
                .orElse(name);
        LivingEntity mob = pictures.mob(minecraft.level, kind, true);
        if (mob == null) {
            return named;
        }
        String hearts = MorphGrid.hearts(mob.getMaxHealth());
        return Component.translatable(
                hearts.equals("1") ? "gui.spellcraft.morph.label_one" : "gui.spellcraft.morph.label", named, hearts);
    }

    /** What a click on the library asks for. */
    enum Click {
        /** Move the scroll bar. */
        DRAG,
        /** Ask "Are You Sure?". Morph spec §4.10. */
        MORPH,
        /** Open the kind's page. Morph spec §4.11. */
        PAGE,
        /** Nothing of the library's own. */
        NONE
    }

    /**
     * What a click with a mouse button asks for.
     *
     * @param button the button, one of {@link InputConstants}' {@code MOUSE_BUTTON_} numbers (not a container button)
     * @param onTrack whether the click is on the scroll track and the grid can scroll
     * @return what to do
     */
    static Click clickOf(int button, boolean onTrack) {
        return switch (button) {
            case InputConstants.MOUSE_BUTTON_LEFT -> onTrack ? Click.DRAG : Click.MORPH;
            case InputConstants.MOUSE_BUTTON_RIGHT -> Click.PAGE;
            default -> Click.NONE;
        };
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        Click click = clickOf(event.button(), insideTrack(event.x(), event.y()) && rows() > MorphGrid.VISIBLE_ROWS);
        if (click == Click.DRAG) {
            dragging = true;
            dragTo(event.y());
            return true;
        }
        if (click == Click.MORPH) {
            int index = squareAt(event.x(), event.y());
            boolean owned = index == 0 || (index > 0 && squares.get(index - 1).owned());
            if (MorphGrid.asksToMorph(index, currentShape(), owned) && minecraft != null) {
                EntityType<?> kind =
                        index == 0 ? null : kindsById.get(squares.get(index - 1).id());
                if (index > 0 && kind == null) {
                    return super.mouseClicked(event, doubleClick); // an id this client does not know: nothing to ask
                }
                minecraft.gui.pushScreenLayer(new ConfirmMorphScreen(kind, pictures));
                return true;
            }
        }
        if (click == Click.PAGE && minecraft != null) {
            int index = squareAt(event.x(), event.y());
            EntityType<?> kind =
                    index > 0 ? kindsById.get(squares.get(index - 1).id()) : null;
            if (kind != null) {
                minecraft.gui.pushScreenLayer(new MorphInfoScreen(kind, pictures)); // Morph spec §4.11
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = false;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragging) {
            dragTo(event.y());
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        scroll = MorphGrid.scrollBy(scroll, scrollY, rows());
        return true;
    }

    private boolean insideTrack(double x, double y) {
        return x >= left + TRACK_X
                && x < left + TRACK_X + TRACK_WIDTH
                && y >= top + GRID_Y
                && y < top + GRID_Y + TRACK_HEIGHT;
    }

    private void dragTo(double y) {
        float position = (float) ((y - top - GRID_Y - THUMB_HEIGHT / 2.0) / (TRACK_HEIGHT - THUMB_HEIGHT));
        scroll = Math.max(0.0F, Math.min(1.0F, position));
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if ((search == null || !search.isFocused()) && MorphClient.MORPH_LIBRARY.matches(event)) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
