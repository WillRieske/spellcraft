package io.github.willrieske.spellcraft.client.morph;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import io.github.willrieske.spellcraft.spell.rules.ArmorFit.Box;
import io.github.willrieske.spellcraft.spell.rules.ArmorFit.Piece;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import org.junit.jupiter.api.Test;

/**
 * Ties {@link Piece}'s cubes to the armor models Minecraft really bakes (the zombie's, which the shell drawing uses), so
 * that a Minecraft change to them fails here and not in a playtest. Morph Part 4 spec D5, §6 ("The fit").
 */
class ArmorModelsTest {
    private static final float TOLERANCE = 0.001F;

    private static void assertCube(Box measured, Piece piece) {
        Box cube = piece.cube();
        assertThat(new float[] {
                    measured.minX(), measured.minY(), measured.minZ(), measured.maxX(), measured.maxY(), measured.maxZ()
                })
                .containsExactly(
                        new float[] {cube.minX(), cube.minY(), cube.minZ(), cube.maxX(), cube.maxY(), cube.maxZ()},
                        within(TOLERANCE));
    }

    private static GearAnchors.Anchor part(ModelLayerLocation layer, String name) {
        GearAnchors.Anchor anchor = BakedModels.anchors(layer).part(name);
        assertThat(anchor).as(layer + " has a part " + name).isNotNull();
        return anchor;
    }

    /**
     * When the helmet's armor model is measured, should its {@code head} part's cubes be the helmet cube, with the
     * model's pivot and no offset (the drawing relies on both).
     *
     * <p>Method under test: {@link Piece#cube}
     */
    @Test
    void theHelmetCubeIsTheArmorModelsHead() {
        // Arrange & Act
        GearAnchors.Anchor head = part(ModelLayers.ZOMBIE_ARMOR.head(), "head");

        // Assert
        assertCube(head.box(), Piece.HELMET);
        assertThat(head.path()).containsExactly("head");
    }

    /**
     * When the chestplate's armor model is measured, should its {@code body} part be the chestplate cube.
     *
     * <p>Method under test: {@link Piece#cube}
     */
    @Test
    void theChestplateCubeIsTheArmorModelsBody() {
        // Arrange & Act
        GearAnchors.Anchor body = part(ModelLayers.ZOMBIE_ARMOR.chest(), "body");

        // Assert
        assertCube(body.box(), Piece.CHESTPLATE);
    }

    /**
     * When the leggings' armor model is measured, should its {@code body} part be the leggings cube.
     *
     * <p>Method under test: {@link Piece#cube}
     */
    @Test
    void theLeggingsCubeIsTheArmorModelsBody() {
        // Arrange & Act
        GearAnchors.Anchor body = part(ModelLayers.ZOMBIE_ARMOR.legs(), "body");

        // Assert
        assertCube(body.box(), Piece.LEGGINGS);
    }
}
