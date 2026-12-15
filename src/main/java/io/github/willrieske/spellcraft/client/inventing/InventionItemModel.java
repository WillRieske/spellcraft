package io.github.willrieske.spellcraft.client.inventing;

import com.mojang.serialization.MapCodec;
import io.github.willrieske.spellcraft.inventing.Description;
import io.github.willrieske.spellcraft.inventing.ModInventing;
import java.util.Optional;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4fc;
import org.jspecify.annotations.Nullable;

/**
 * How a copy looks: its shape part's model with its power part's model laid over it, both at full size, each with its
 * own transforms. A copy with no readable description is drawn as the missing model.
 *
 * <p>Inventing spec §4.2, §10.4. Whether it looks right is on the playtest checklist.
 */
public final class InventionItemModel implements ItemModel {
    /** What a blank invention is drawn as. */
    private final ItemModel blank;

    /** Makes the model with the model a blank invention is drawn as. */
    private InventionItemModel(ItemModel blank) {
        this.blank = blank;
    }

    /** Adds the shape part's layers and then the power part's, or lets the blank model draw an unreadable copy. */
    @Override
    public void update(
            ItemStackRenderState output,
            ItemStack item,
            ItemModelResolver resolver,
            ItemDisplayContext displayContext,
            @Nullable ClientLevel level,
            @Nullable ItemOwner owner,
            int seed) {
        Description description = item.get(ModInventing.DESCRIPTION);
        Optional<Description.Readable> readable = description == null ? Optional.empty() : description.read();
        if (description == null || readable.isEmpty()) {
            blank.update(output, item, resolver, displayContext, level, owner, seed);
            return;
        }
        // Mirrors vanilla's bundle model; appendModelIdentityElement does nothing in 26.3
        // (ItemStackRenderState.java:73-74).
        output.appendModelIdentityElement(this);
        output.appendModelIdentityElement(description.body().shape());
        output.appendModelIdentityElement(description.body().power());
        resolver.appendItemLayers(output, readable.get().shape(), displayContext, level, owner, seed);
        resolver.appendItemLayers(output, readable.get().power(), displayContext, level, owner, seed);
    }

    /** The model type as an item definition names it: {@code {"type": "spellcraft:invention"}}. */
    public record Unbaked() implements ItemModel.Unbaked {
        /** The codec of the type: it has no fields. */
        public static final MapCodec<Unbaked> MAP_CODEC = MapCodec.unit(new Unbaked());

        /** Says which model type this is. */
        @Override
        public MapCodec<Unbaked> type() {
            return MAP_CODEC;
        }

        /** Makes the model, with the game's missing model as the look of a blank invention. */
        @Override
        public ItemModel bake(ItemModel.BakingContext context, Matrix4fc transformation) {
            return new InventionItemModel(context.missingItemModel(transformation));
        }

        /** Names no model of its own to load. */
        @Override
        public void resolveDependencies(ResolvableModel.Resolver resolver) {
            // The parts' models are looked up when a copy is drawn; this model needs none of its own.
        }
    }
}
