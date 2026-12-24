package io.github.willrieske.spellcraft.client.morph;

import java.util.Map;
import net.minecraft.client.model.geom.LayerDefinitions;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;

/** Bakes the models Minecraft itself bakes, with no graphics device, for the tests of {@link GearAnchors}. */
final class BakedModels {
    /** Every layer definition Minecraft registers. */
    static final Map<ModelLayerLocation, LayerDefinition> ROOTS;

    static {
        ROOTS = LayerDefinitions.createRoots();
    }

    private BakedModels() {}

    /**
     * Bakes a new copy of a layer, so a test may pose it as it likes.
     *
     * @param layer the layer
     * @return the root part
     */
    static ModelPart bake(ModelLayerLocation layer) {
        LayerDefinition definition = ROOTS.get(layer);
        if (definition == null) {
            throw new IllegalArgumentException("no such layer: " + layer);
        }
        return definition.bakeRoot();
    }

    /**
     * Measures a new copy of a layer.
     *
     * @param layer the layer
     * @return its anchors, which the test expects to exist
     */
    static GearAnchors anchors(ModelLayerLocation layer) {
        GearAnchors anchors = GearAnchors.of(bake(layer));
        if (anchors == null) {
            throw new IllegalArgumentException("layer has no cube: " + layer);
        }
        return anchors;
    }
}
