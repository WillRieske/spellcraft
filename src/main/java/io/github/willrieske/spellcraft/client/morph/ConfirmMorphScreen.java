package io.github.willrieske.spellcraft.client.morph;

import io.github.willrieske.spellcraft.morph.MorphRequest;
import java.util.Optional;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

/**
 * "Are You Sure?": a slowly turning picture, "Morph into Wolf?", Yes and No, over the library. No and Escape pop this
 * layer and leave the library as it was; Yes closes both screens and sends {@link MorphRequest}. Morph spec §4.10.
 */
final class ConfirmMorphScreen extends Screen {
    private static final int WIDTH = 160;
    private static final int HEIGHT = 140;
    private static final int PICTURE = 72;
    private static final int PICTURE_TOP = 22;
    private static final float TURN_PER_TICK = 2.0F;
    /** How far above the box's bottom edge the buttons' top edge lies; the panel keeps four pixels below them. */
    private static final int BUTTONS_FROM_BOTTOM = 24;

    private static final int LABEL = Panels.LABEL;

    private final @Nullable EntityType<?> kind;
    private final MobPictures pictures;
    private float turn;

    /**
     * Builds the box.
     *
     * @param kind the kind to morph into, or null for "Yourself"
     * @param pictures the library's pictures, which hold the mob to draw
     */
    ConfirmMorphScreen(@Nullable EntityType<?> kind, MobPictures pictures) {
        super(Component.translatable("gui.spellcraft.morph.sure"));
        this.kind = kind;
        this.pictures = pictures;
    }

    @Override
    protected void init() {
        int left = (width - WIDTH) / 2;
        int y = buttonsTop(height);
        addRenderableWidget(Button.builder(CommonComponents.GUI_YES, button -> accept())
                .bounds(left + 10, y, 65, 20)
                .build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_NO, button -> onClose())
                .bounds(left + 85, y, 65, 20)
                .build());
    }

    /**
     * The screen row of the buttons' top edge. It lies below the library's last row of squares at every screen
     * height, so the second click of a double click on a bottom-row square cannot land on Yes or No.
     *
     * @param screenHeight the scaled height of the screen
     * @return the top edge, in pixels from the top of the screen
     */
    static int buttonsTop(int screenHeight) {
        return (screenHeight + HEIGHT) / 2 - BUTTONS_FROM_BOTTOM;
    }

    private void accept() {
        minecraft.gui.setScreen(null); // closes the box and the library under it
        ClientPacketDistributor.sendToServer(
                new MorphRequest(Optional.ofNullable(kind).map(BuiltInRegistries.ENTITY_TYPE::getKey)));
    }

    /** The question under the picture: "Morph into Wolf?" or "Change back into yourself?". */
    private Component question() {
        return kind == null
                ? Component.translatable("gui.spellcraft.morph.confirm_self")
                : Component.translatable("gui.spellcraft.morph.confirm", kind.getDescription());
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        // Never super.extractBackground: the library under this box has used the one blur a frame allows, and a second
        // one throws.
        Panels.draw(graphics, (width - WIDTH) / 2, (height - HEIGHT) / 2, WIDTH, HEIGHT);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractRenderState(graphics, mouseX, mouseY, a);
        int top = (height - HEIGHT) / 2;
        graphics.centeredText(font, title, width / 2, top + 7, LABEL);
        turn += a * TURN_PER_TICK;
        int x0 = width / 2 - PICTURE / 2;
        int y0 = top + PICTURE_TOP;
        drawPicture(graphics, x0, y0);
        graphics.centeredText(font, question(), width / 2, top + PICTURE_TOP + PICTURE + 8, LABEL);
    }

    /** Draws the turning picture: the player for Yourself, the owned mob, or the spawn egg when none can be drawn. */
    private void drawPicture(GuiGraphicsExtractor graphics, int x0, int y0) {
        if (minecraft == null || minecraft.level == null || minecraft.player == null) {
            return;
        }
        LivingEntity mob = kind == null ? minecraft.player : pictures.mob(minecraft.level, kind, true);
        boolean drawn = mob != null && pictures.drawTurning(graphics, mob, x0, y0, x0 + PICTURE, y0 + PICTURE, turn);
        if (!drawn && kind != null) {
            SpawnEggItem.byId(kind)
                    .ifPresent(egg -> graphics.item(new ItemStack(egg), x0 + PICTURE / 2 - 8, y0 + PICTURE / 2 - 8));
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
