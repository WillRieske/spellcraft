package io.github.willrieske.spellcraft.client.morph;

import io.github.willrieske.spellcraft.Spellcraft;
import io.github.willrieske.spellcraft.morph.JustAcquired;
import io.github.willrieske.spellcraft.morph.MorphAttachments;
import io.github.willrieske.spellcraft.spell.rules.Rainbow;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * "You acquired a mob!" in big striped letters, and the mob's name under it, for a few seconds after the local
 * player collects. The value comes from the player's synced just-acquired attachment; a value older than a few ticks
 * when first seen (a login, a dimension change) shows nothing. Morph spec §2.7, §13, §15.
 */
final class AcquiredOverlay {
    /** The GUI layer's id. */
    static final Identifier ID = Spellcraft.id("morph_acquired");

    /** How much bigger than normal text the big words are. */
    private static final int BIG = 3;

    /** How far above the middle of the screen the big words sit, in GUI pixels. */
    private static final int RAISE = 40;

    /** Text alpha below this is not drawn (a near-zero alpha can read as opaque). */
    private static final float MIN_ALPHA = 0.05F;

    private static JustAcquired lastSeen = JustAcquired.NONE;
    private static JustAcquired shown = JustAcquired.NONE;
    private static long shownSince = Rainbow.NO_COLLECT;

    private AcquiredOverlay() {}

    /** Each client tick: starts the words when a new, fresh value arrives; forgets everything outside a world. */
    static void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.level == null) {
            forget();
            return;
        }
        JustAcquired value = player.getData(MorphAttachments.JUST_ACQUIRED);
        boolean changed = !value.equals(lastSeen);
        lastSeen = value;
        long now = minecraft.level.getGameTime();
        if (Rainbow.starts(changed, now, value.gameTime())) {
            shown = value;
            shownSince = now;
        }
    }

    /** Clears the words and the last value seen, so a new world starts with nothing shown. */
    private static void forget() {
        lastSeen = JustAcquired.NONE;
        shown = JustAcquired.NONE;
        shownSince = Rainbow.NO_COLLECT;
    }

    /** Draws the words while they show. A level time before the collect's start shows nothing. */
    static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        long now = minecraft.level.getGameTime();
        Rainbow.Phase phase = Rainbow.phase(now, shownSince);
        if (phase == Rainbow.Phase.FINISHED) {
            forget();
            return;
        }
        if (phase != Rainbow.Phase.SHOWING) {
            return;
        }
        float alpha = Rainbow.alpha(now - shownSince);
        if (alpha < MIN_ALPHA) {
            return;
        }
        Font font = minecraft.font;
        Component words = Component.translatable("gui.spellcraft.morph.acquired");
        int bigWidth = font.width(words) * BIG;
        int bigHeight = font.lineHeight * BIG;
        int x = (graphics.guiWidth() - bigWidth) / 2;
        int y = graphics.guiHeight() / 2 - RAISE - bigHeight;
        int alphaBits = Math.round(alpha * 255.0F) << 24;
        for (int band = 0; band < Rainbow.COLORS.size(); band++) {
            int bandTop = y + Rainbow.bandTop(band, bigHeight);
            int bandBottom = y + Rainbow.bandTop(band + 1, bigHeight);
            graphics.enableScissor(x - BIG, bandTop, x + bigWidth + BIG, bandBottom);
            graphics.pose().pushMatrix();
            graphics.pose().translate(x, y);
            graphics.pose().scale(BIG, BIG);
            graphics.text(font, words, 0, 0, alphaBits | (Rainbow.COLORS.get(band) & 0xFFFFFF), true);
            graphics.pose().popMatrix();
            graphics.disableScissor();
        }
        graphics.centeredText(font, shown.label(), graphics.guiWidth() / 2, y + bigHeight + 6, alphaBits | 0xFFFFFF);
    }
}
