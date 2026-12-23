package io.github.willrieske.spellcraft.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.EnchantmentMenu;

/** The enchanting-table tooltip for a scribing option (spec §5). Vanilla's cost lines, our first two lines. */
public final class ScribingTooltip {
    private ScribingTooltip() {}

    /** The first line, and the option button's name for the narrator. */
    public static Component title() {
        return Component.translatable("container.spellcraft.scribe").withStyle(ChatFormatting.WHITE);
    }

    /** The tooltip for scribing option {@code option}; the narrator skips the title, which is the button's name. */
    public static Tooltip tooltip(EnchantmentMenu menu, int option, LocalPlayer player) {
        List<Component> lines = lines(menu, option, player);
        return Tooltip.create(
                CommonComponents.joinLines(lines), CommonComponents.joinLines(lines.subList(1, lines.size())));
    }

    /** The tooltip lines for scribing option {@code option}: title, odds, then the cost (or the level requirement). */
    private static List<Component> lines(EnchantmentMenu menu, int option, LocalPlayer player) {
        List<Component> lines = new ArrayList<>();
        lines.add(title());
        lines.add(Component.translatable("container.spellcraft.scribe.chance", menu.levelClue[option])
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        if (player.hasInfiniteMaterials()) {
            return lines;
        }
        lines.add(CommonComponents.EMPTY);
        int cost = option + 1;
        if (player.experienceLevel < menu.costs[option]) {
            lines.add(Component.translatable("container.enchant.level.requirement", menu.costs[option])
                    .withStyle(ChatFormatting.RED));
            return lines;
        }
        Component lapis = cost == 1
                ? Component.translatable("container.enchant.lapis.one")
                : Component.translatable("container.enchant.lapis.many", cost);
        lines.add(lapis.copy().withStyle(menu.getGoldCount() >= cost ? ChatFormatting.GRAY : ChatFormatting.RED));
        Component levels = cost == 1
                ? Component.translatable("container.enchant.level.one")
                : Component.translatable("container.enchant.level.many", cost);
        lines.add(levels.copy().withStyle(ChatFormatting.GRAY));
        return lines;
    }
}
