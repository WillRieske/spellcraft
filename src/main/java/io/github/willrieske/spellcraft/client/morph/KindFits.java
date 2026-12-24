package io.github.willrieske.spellcraft.client.morph;

import io.github.willrieske.spellcraft.client.morph.GearAnchors.Anchor;
import io.github.willrieske.spellcraft.spell.rules.ArmorFit.Box;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import org.jspecify.annotations.Nullable;

/**
 * The hand fits: for the kinds whose measured parts are wrong, which part to use and, where the part's own box is wrong,
 * a box in that part's pixels. A kind with no row gets the measured anchors. Morph Part 4 spec §6 ("Hand fits").
 *
 * <p>These are first guesses from the models' numbers, read from the Minecraft 26.4.1 model classes. No number here was
 * ever seen on screen: the tester judges every one. A row names only parts that exist in the baked model of every layer
 * its renderer can use (adult, baby, and the variants: cold, warm and baby cows, wool and no wool); where a part is
 * missing, the row falls back to the measured anchors. Renderers read for the layers: {@code EnderDragonRenderer},
 * {@code WitherBossRenderer}, {@code WolfRenderer}, {@code SheepRenderer} with {@code SheepWoolLayer}, {@code
 * SlimeRenderer}, {@code MagmaCubeRenderer}, {@code SulfurCubeRenderer} with {@code SulfurCubeInnerLayer}, {@code
 * ShulkerRenderer}, {@code GuardianRenderer} and {@code ElderGuardianRenderer}.
 *
 * <p>The magma cube and the sulfur cube have no row on purpose: the measured {@code whole} box is already right for both.
 * The magma cube has no outer cube. The sulfur cube's renderer is built on {@code ModelLayers.SULFUR_CUBE} (and
 * {@code SULFUR_CUBE_SMALL} for a baby), which is the larger, outer cube, so its whole box is the outer cube at both
 * sizes; the cube inside it belongs to the inner layer. Their tests pin the default.
 */
public final class KindFits {
    /** The share of a body's length the chestplate covers, unless a row says otherwise (spec §6: the first 70%). */
    private static final float CHEST_SHARE = 0.7F;

    /** The wool's growth on the sheep's body, in pixels ({@code SheepFurModel}). */
    private static final float WOOL_ON_BODY = 1.75F;

    /** The wool's growth on the sheep's head, in pixels ({@code SheepFurModel}). */
    private static final float WOOL_ON_HEAD = 0.6F;

    private static final Map<String, Row> ROWS = Map.of(
            "ender_dragon", Row.ENDER_DRAGON,
            "wither", Row.WITHER,
            "wolf", Row.WOLF,
            "sheep", Row.SHEEP,
            "slime", Row.SLIME,
            "shulker", Row.SHULKER,
            "guardian", Row.GUARDIAN,
            "elder_guardian", Row.GUARDIAN);

    private KindFits() {}

    /**
     * What a kind wears where.
     *
     * @param head where the helmet goes (and, with the other two heads, the wither's extra helmets)
     * @param rightHead the wither's right head, or null for every other kind
     * @param leftHead the wither's left head, or null for every other kind
     * @param chest where the chestplate goes
     * @param chestShare the part of the chest's length the chestplate covers, above 0 and at most 1
     * @param legs where the leggings go (all of it)
     * @param mouth where a held item hangs: the bottom front edge of its box
     */
    public record Outfit(
            Anchor head,
            @Nullable Anchor rightHead,
            @Nullable Anchor leftHead,
            Anchor chest,
            float chestShare,
            Anchor legs,
            Anchor mouth) {}

    /** The kinds that have a row of their own. Public so a unit test, which cannot load the entity types, can name one. */
    public enum Row {
        /** A kind with no row: the measured anchors. */
        NONE,
        /** The ender dragon. */
        ENDER_DRAGON,
        /** The wither. */
        WITHER,
        /** The wolf. */
        WOLF,
        /** The sheep. */
        SHEEP,
        /** The slime. */
        SLIME,
        /** The shulker. */
        SHULKER,
        /** The guardian and the elder guardian. */
        GUARDIAN
    }

    /**
     * The table of kinds with a row, by registry path (the namespace is always {@code minecraft}). Data, so a unit test
     * and {@link KindFitsCheck} can say exactly which kinds are in it.
     *
     * @return the table, which cannot be changed
     */
    public static Map<String, Row> table() {
        return ROWS;
    }

    /**
     * The row of a kind.
     *
     * @param kind the kind of the shell
     * @return its row, {@link Row#NONE} for a kind with none and for a kind of another namespace
     */
    public static Row rowOf(EntityType<?> kind) {
        Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(kind);
        if (!"minecraft".equals(id.getNamespace())) {
            return Row.NONE;
        }
        return ROWS.getOrDefault(id.getPath(), Row.NONE);
    }

    /**
     * The outfit of a kind on a measured model.
     *
     * @param kind the kind of the shell
     * @param anchors the measured model that is drawn (baby and adult models are measured apart)
     * @param woolly see {@link #outfit(Row, GearAnchors, boolean)}
     * @return the outfit
     */
    public static Outfit outfit(EntityType<?> kind, GearAnchors anchors, boolean woolly) {
        return outfit(rowOf(kind), anchors, woolly);
    }

    /**
     * The outfit of a row on a measured model.
     *
     * @param row the row
     * @param anchors the measured model that is drawn (baby and adult models are measured apart)
     * @param woolly whether the kind draws a layer of grown wool over this model: true for a sheep that is not
     *     sheared and not a baby (the baby's wool layer draws the baby model itself, {@code SHEEP_BABY_WOOL})
     * @return the outfit
     */
    public static Outfit outfit(Row row, GearAnchors anchors, boolean woolly) {
        Anchor whole = anchors.whole();
        Anchor body = anchors.body();
        Anchor head = anchors.head();
        // A model with a body and no head (a bee) wears the helmet on its body; with neither, on its whole box.
        Anchor measuredHead = head != null ? head : body != null ? body : whole;
        Anchor measuredChest = body != null ? body : whole;
        Anchor mouth = measuredHead;
        Anchor chest = measuredChest;
        Anchor legs = measuredChest;
        Anchor helmet = measuredHead;
        Anchor right = null;
        Anchor left = null;
        float share = CHEST_SHARE;

        if (row == Row.ENDER_DRAGON) {
            // The skull without the snout, and the body without the back plates; the item hangs under the snout's tip:
            // the mouth box spans the upper lip and the jaw cube (y 4 to 8 in head space), so its bottom edge is the
            // jaw's underside and the item is not inside the jaw. The swinging jaw may still clip it.
            Anchor dragonHead = anchors.part("head");
            Anchor dragonBody = anchors.part("body");
            if (dragonHead != null) {
                helmet = withBox(dragonHead, new Box(-8, -8, -10, 8, 8, 6));
                mouth = withBox(dragonHead, new Box(-6, -1, -24, 6, 8, -8));
            }
            if (dragonBody != null) {
                chest = withBox(dragonBody, new Box(-12, -16, -16, 12, 8, 48));
                legs = chest;
            }
        } else if (row == Row.WITHER) {
            Anchor center = anchors.part("center_head");
            Anchor rightHead = anchors.part("right_head");
            Anchor leftHead = anchors.part("left_head");
            Anchor ribcage = anchors.part("ribcage");
            if (center != null && rightHead != null && leftHead != null) {
                helmet = center;
                mouth = center;
                right = rightHead;
                left = leftHead;
            }
            if (ribcage != null) {
                chest = ribcage;
                legs = ribcage;
            }
        } else if (row == Row.WOLF) {
            // The baby wolf has no upper_body: it keeps the measured anchors and the usual share.
            Anchor upper = anchors.part("upper_body");
            if (upper != null) {
                chest = upper;
                share = 1.0F;
            }
        } else if (row == Row.SHEEP) {
            if (woolly) {
                if (head != null) {
                    helmet = withBox(head, head.box().grown(WOOL_ON_HEAD));
                }
                if (body != null) {
                    chest = withBox(body, body.box().grown(WOOL_ON_BODY));
                    legs = chest;
                }
            }
        } else if (row == Row.SLIME) {
            // The outer jelly is another layer's model (SlimeModel.createOuterBodyLayer), so its box is a constant
            // in the root's space: armor on the inner cube would be inside the jelly.
            Anchor jelly = new Anchor(List.of(), new Box(-4, 16, -4, 4, 24, 4), true);
            helmet = jelly;
            chest = jelly;
            legs = jelly;
        } else if (row == Row.SHULKER) {
            // Its head is hidden in the shell: the helmet and the held item go on the lid, which can be seen.
            Anchor lid = anchors.part("lid");
            if (lid != null) {
                helmet = lid;
                mouth = lid;
            }
        } else if (row == Row.GUARDIAN) {
            // The head is the whole fish; the whole box has the spikes and the tail.
            if (head != null) {
                chest = head;
                legs = head;
            }
        }
        return new Outfit(helmet, right, left, chest, share, legs, mouth);
    }

    private static Anchor withBox(Anchor anchor, Box box) {
        return new Anchor(anchor.path(), box, anchor.mayLie());
    }
}
