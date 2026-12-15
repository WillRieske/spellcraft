package io.github.willrieske.spellcraft.inventing;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.willrieske.spellcraft.inventing.rules.Kind;
import io.github.willrieske.spellcraft.inventing.rules.PageCover;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.item.ItemStack;

/**
 * Everything that defines one invention. Every copy carries it as the data component
 * {@link ModInventing#DESCRIPTION}, and all of a copy's vanilla data is worked out from it.
 *
 * <p>Inventing spec §4.1.
 *
 * <p>Format policy: the codec reads the current field shapes and never fails on an unknown id (an item or potion id is
 * only a name, never looked up). A later format may add optional fields, but must not change the shape of an
 * existing field: a description that fails to decode is dropped from the stack on load.
 *
 * @param body what the invention is
 * @param name its name, as typed
 * @param inventorName the inventor's name when it was invented
 * @param inventorId the inventor's UUID
 * @param pageId the id of its page in the book
 */
public record Description(Body body, String name, String inventorName, UUID inventorId, UUID pageId) {
    /** Reads and writes a whole description. */
    public static final Codec<Description> CODEC = RecordCodecBuilder.create(i -> i.group(
                    Body.MAP_CODEC.forGetter(Description::body),
                    Codec.STRING.fieldOf("name").forGetter(Description::name),
                    Codec.STRING.fieldOf("inventor_name").forGetter(Description::inventorName),
                    UUIDUtil.STRING_CODEC.fieldOf("inventor_id").forGetter(Description::inventorId),
                    UUIDUtil.STRING_CODEC.fieldOf("page_id").forGetter(Description::pageId))
            .apply(i, Description::new));

    /**
     * A description whose every id is known here.
     *
     * @param kind the kind
     * @param shape one new item of the shape part
     * @param power one new item of the power part
     *
     * <p>the plan and later tasks name this type Description.Readable; it is only ever used qualified
     */
    @SuppressWarnings("AvoidCommonTypeNames")
    public record Readable(Kind kind, ItemStack shape, ItemStack power) {}

    /**
     * The cover of this invention's page.
     *
     * @return the cover
     */
    public PageCover cover() {
        return new PageCover(pageId, name, inventorName, inventorId);
    }

    /**
     * Looks up everything this description names. A description is read whole or not at all: an unknown kind, item or
     * potion, any enchantment (this step knows none), or a format newer than this build writes, gives nothing, and the
     * copy is then a blank invention here.
     *
     * @return what the description names, or nothing when any of it is unknown here
     */
    public Optional<Readable> read() {
        if (body.format() > Body.FORMAT) {
            return Optional.empty();
        }
        Optional<Kind> kind = body.kindOf();
        Optional<ItemStack> shape = body.shape().stack();
        Optional<ItemStack> power = body.power().stack();
        // step 1a knows no enchantments (Inventing spec §4.1)
        if (kind.isEmpty()
                || shape.isEmpty()
                || power.isEmpty()
                || !body.enchantments().isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new Readable(kind.get(), shape.get(), power.get()));
    }
}
