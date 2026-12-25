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
 * <p>These are first guesses from the models' numbers, read from the Minecraft 26.4.1 model classes. Some were looked at
 * in still pictures ({@code docs/pictures.md}); the tester judges every one. A row names only parts that exist in the
 * baked model of every layer its renderer can use (adult, baby, and the variants: cold, warm and baby cows, wool and no
 * wool); where a part is missing, the row falls back to the measured anchors. Renderers read for the layers: {@code
 * EnderDragonRenderer}, {@code WitherBossRenderer}, {@code WolfRenderer}, {@code SheepRenderer} with {@code
 * SheepWoolLayer}, {@code SlimeRenderer}, {@code MagmaCubeRenderer}, {@code SulfurCubeRenderer} with {@code
 * SulfurCubeInnerLayer}, {@code ShulkerRenderer}, {@code GuardianRenderer}, {@code ElderGuardianRenderer}, {@code
 * HorseRenderer}, {@code DonkeyRenderer} (the mule's too), {@code UndeadHorseRenderer}, {@code CamelRenderer}, {@code
 * CamelHuskRenderer}, {@code LlamaRenderer} (the trader llama's too), {@code NautilusRenderer}, {@code
 * ZombieNautilusRenderer}, {@code GoatRenderer}, {@code CreakingRenderer} and {@code CopperGolemRenderer}.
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

    private static final Map<String, Row> ROWS = Map.ofEntries(
            Map.entry("ender_dragon", Row.ENDER_DRAGON),
            Map.entry("wither", Row.WITHER),
            Map.entry("wolf", Row.WOLF),
            Map.entry("sheep", Row.SHEEP),
            Map.entry("slime", Row.SLIME),
            Map.entry("shulker", Row.SHULKER),
            Map.entry("guardian", Row.GUARDIAN),
            Map.entry("elder_guardian", Row.GUARDIAN),
            Map.entry("horse", Row.HORSE),
            Map.entry("donkey", Row.HORSE),
            Map.entry("mule", Row.HORSE),
            Map.entry("skeleton_horse", Row.HORSE),
            Map.entry("zombie_horse", Row.HORSE),
            Map.entry("camel", Row.LONG_NECK),
            Map.entry("camel_husk", Row.LONG_NECK),
            Map.entry("llama", Row.LONG_NECK),
            Map.entry("trader_llama", Row.LONG_NECK),
            Map.entry("nautilus", Row.NAUTILUS),
            Map.entry("zombie_nautilus", Row.NAUTILUS),
            Map.entry("goat", Row.GOAT),
            Map.entry("creaking", Row.CREAKING),
            Map.entry("copper_golem", Row.COPPER_GOLEM));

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
        GUARDIAN,
        /** The horse, the donkey, the mule, the skeleton horse and the zombie horse. */
        HORSE,
        /** The camel, the camel husk, the llama and the trader llama. */
        LONG_NECK,
        /** The nautilus and the zombie nautilus. */
        NAUTILUS,
        /** The goat. */
        GOAT,
        /** The creaking. */
        CREAKING,
        /** The copper golem. */
        COPPER_GOLEM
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
            // The skull without the snout, and the body without the back plates. The item hangs just under the jaw, its
            // spot four pixels past the tip, in the jaw's own space: the jaw is half open at rest, and a spot fixed to
            // the head was inside it.
            Anchor dragonHead = anchors.part("head");
            Anchor dragonBody = anchors.part("body");
            if (dragonHead != null) {
                helmet = withBox(dragonHead, new Box(-8, -8, -10, 8, 8, 6));
            }
            Anchor jaw = anchors.part("jaw");
            if (jaw != null) {
                mouth = withBox(jaw, new Box(-6, 0, -20, 6, 4.5F, 0));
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
            // The helmet goes on the head's own cube: the measured box has the snout (and the grown wolf's ears) in
            // it, so a helmet on it hung over the snout with a gap below. The baby wolf has no upper_body: it keeps
            // the measured chest and the usual share.
            Anchor upper = anchors.part("upper_body");
            if (upper != null) {
                chest = upper;
                share = 1.0F;
            }
            if (head != null) {
                helmet = withBox(
                        head, upper != null ? new Box(-2, -3, -2, 4, 3, 2) : new Box(-3, -3.25F, -3, 3, 1.75F, 2));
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
            // in the root's space: armor and an item on the inner cube would be inside the jelly. The item hangs at
            // half height and a little in front: at the jelly's own edge the armor covered it.
            Anchor jelly = new Anchor(List.of(), new Box(-4, 16, -4, 4, 24, 4), true);
            helmet = jelly;
            mouth = withBox(jelly, new Box(-4, 16, -5.75F, 4, 20, 4));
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
        } else if (row == Row.HORSE) {
            // The snout is a part beside the head, in the same space: at the head's own front edge the item would be
            // inside the snout. The baby's head is one long cube with the snout in it: the item hangs at its front,
            // and the helmet covers as much of its back as it is wide.
            Anchor snout = anchors.part("upper_mouth");
            if (head != null && snout != null) {
                Box skull = head.box();
                mouth = withBox(
                        head,
                        new Box(
                                skull.minX(),
                                skull.minY(),
                                snout.box().minZ(),
                                skull.maxX(),
                                skull.maxY(),
                                skull.maxZ()));
            }
            if (head != null && snout == null) {
                helmet = backOf(head);
            }
        } else if (row == Row.LONG_NECK) {
            // The head part holds the neck too. The skull is taken as the snout and, behind it, as much as the head is
            // wide: a helmet on the whole box would reach down the neck, and an item at its bottom would hang in air.
            Box front = anchors.headFront();
            if (head != null && front != null) {
                Box box = head.box();
                float back = Math.min(box.maxZ(), front.maxZ() + box.maxX() - box.minX());
                helmet = withBox(head, new Box(box.minX(), box.minY(), front.minZ(), box.maxX(), front.maxY(), back));
                mouth = helmet;
            }
        } else if (row == Row.NAUTILUS) {
            // It swims shell first: its mouth is at the back, and the body's front edge is deep in the shell. The flat
            // box at the outer end of the lower lip's top puts the item between the lips; under the lip is the ground.
            Anchor lip = anchors.part("lower_mouth");
            if (lip != null) {
                Box box = lip.box();
                mouth = withBox(lip, new Box(box.minX(), box.minY(), box.maxZ(), box.maxX(), box.minY(), box.maxZ()));
            }
        } else if (row == Row.GOAT) {
            // The grown goat's head part holds the ears and the beard only; the skull and the snout are one long cube,
            // the nose. The kid (the baby goat) has a head cube and no nose: it keeps the measured head.
            Anchor nose = anchors.part("nose");
            if (nose != null) {
                helmet = backOf(nose);
                // The cube is turned nose down, so its lower front edge is the throat, behind the beard: the item hangs
                // just ahead of the front face, under the tip of the snout.
                Box box = nose.box();
                mouth = withBox(
                        nose,
                        new Box(box.minX(), box.minY(), box.minZ() - 1.5F, box.maxX(), box.minY() + 2, box.maxZ()));
            }
        } else if (row == Row.CREAKING) {
            // The two flat branches beside the skull are in the head part too.
            if (head != null) {
                helmet = withBox(head, new Box(-3, -13, -3, 3, 0, 3));
            }
        } else if (row == Row.COPPER_GOLEM) {
            // Without the lightning rod on top and the nose: with them the helmet hung over the head.
            if (head != null) {
                helmet = withBox(head, new Box(-4, -5, -5, 4, 0, 5));
            }
        }
        return new Outfit(helmet, right, left, chest, share, legs, mouth);
    }

    /** The back of a long cube that is skull and snout in one: as deep as the cube is wide. */
    private static Anchor backOf(Anchor anchor) {
        Box box = anchor.box();
        float front = Math.max(box.minZ(), box.maxZ() - (box.maxX() - box.minX()));
        return withBox(anchor, new Box(box.minX(), box.minY(), front, box.maxX(), box.maxY(), box.maxZ()));
    }

    private static Anchor withBox(Anchor anchor, Box box) {
        return new Anchor(anchor.path(), box, anchor.mayLie());
    }
}
