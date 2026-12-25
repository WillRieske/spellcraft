package io.github.willrieske.spellcraft.client.morph;

import com.google.common.base.Splitter;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.willrieske.spellcraft.spell.rules.ArmorFit.Box;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Where the head and the body of a mob's model are, measured once per baked model: the part's names from the root, and
 * the box around its own cubes in the part's own pixels. Morph Part 4 spec §6 ("Finding the parts"). The model is
 * measured in its initial pose, with the root given no offset, turn or scale, so the answer does not depend on how the
 * model was posed; its pose is put back as it was. No
 * tester has seen the boxes in play; stills of some kinds were taken (docs/pictures.md).
 */
public final class GearAnchors {
    /** Head names, the first name in the list winning. */
    private static final List<String> HEAD_NAMES = List.of("head", "center_head");

    /** Body names, the first name in the list winning. */
    private static final List<String> BODY_NAMES = List.of("body", "ribcage", "upper_body", "body1", "body0");

    /** The name of the child whose box joins its parent's (villagers, witches). */
    private static final String JACKET = "jacket";

    /** A part whose own y axis points this much up or down in the root's space is still upright. */
    private static final float UPRIGHT = 0.7F;

    private static final float PIXELS_PER_BLOCK = 16.0F;

    /**
     * A part of a model and the box measured there.
     *
     * @param path the names of the part from the root, outermost first; empty for the root itself
     * @param box the box, in the part's own pixels
     * @param mayLie whether the part's own y axis still points mostly up or down in the root's space; false for a
     *     part already turned onto its side, which armor must not turn again
     */
    public record Anchor(List<String> path, Box box, boolean mayLie) {
        /** Copies the path, so the record cannot change. */
        public Anchor {
            path = List.copyOf(path);
        }

        /**
         * Moves the pose stack into this part's space: the root's own offset and turn, then each named child's.
         *
         * @param root the root of the model this anchor was measured on
         * @param poseStack the pose stack, as the model is drawn with
         * @throws java.util.NoSuchElementException if the model has no such child
         */
        public void enter(ModelPart root, PoseStack poseStack) {
            root.translateAndRotate(poseStack);
            ModelPart part = root;
            for (String name : path) {
                part = part.getChild(name);
                part.translateAndRotate(poseStack);
            }
        }
    }

    /** What is measured of one part that has cubes; {@code front} is the box of its cube that reaches furthest forward. */
    private record Measured(Box box, Box front, boolean mayLie) {}

    /** The paths ("/a/b"; the root's is empty) of every part with cubes, sorted, with what was measured there. */
    private final Map<String, Measured> measured;

    /** Every path above or equal to one in {@code measured}: parts without cubes of their own are in here. */
    private final List<String> paths;

    /** The offset of each jacket child, by path, in pixels. */
    private final Map<String, float[]> jacketOffsets;

    private final Anchor whole;
    private final @Nullable Anchor head;
    private final @Nullable Anchor body;

    private GearAnchors(Map<String, Measured> measured, Map<String, float[]> jacketOffsets, Box whole) {
        this.measured = measured;
        this.jacketOffsets = jacketOffsets;
        List<String> all = new ArrayList<>();
        for (String path : measured.keySet()) {
            for (String prefix = path; ; prefix = prefix.substring(0, prefix.lastIndexOf('/'))) {
                if (!all.contains(prefix)) {
                    all.add(prefix);
                }
                if (prefix.isEmpty()) {
                    break;
                }
            }
        }
        all.sort(Comparator.comparingInt(GearAnchors::depth).thenComparing(Comparator.naturalOrder()));
        this.paths = List.copyOf(all);
        this.whole = new Anchor(List.of(), whole, true);
        this.head = find(HEAD_NAMES);
        this.body = find(BODY_NAMES);
    }

    /**
     * Measures a baked model. Parts are put back in the pose they had, even when measuring throws.
     *
     * <p>Call it only on the render thread, between draws: it moves the parts of the shared model while it measures.
     * The caller keeps the result per model, the adult and the baby model apart; this method does not cache.
     *
     * @param root the root part of the model
     * @return the anchors, or null when the model has no cube
     */
    public static @Nullable GearAnchors of(ModelPart root) {
        List<ModelPart> parts = root.getAllParts();
        List<float[]> saved = new ArrayList<>();
        for (ModelPart part : parts) {
            saved.add(new float[] {
                part.x, part.y, part.z, part.xRot, part.yRot, part.zRot, part.xScale, part.yScale, part.zScale
            });
        }
        try {
            for (ModelPart part : parts) {
                part.resetPose();
            }
            root.setPos(0.0F, 0.0F, 0.0F);
            root.setRotation(0.0F, 0.0F, 0.0F);
            root.xScale = 1.0F;
            root.yScale = 1.0F;
            root.zScale = 1.0F;
            return measure(root);
        } finally {
            for (int i = 0; i < parts.size(); i++) {
                ModelPart part = parts.get(i);
                float[] s = saved.get(i);
                part.x = s[0];
                part.y = s[1];
                part.z = s[2];
                part.xRot = s[3];
                part.yRot = s[4];
                part.zRot = s[5];
                part.xScale = s[6];
                part.yScale = s[7];
                part.zScale = s[8];
            }
        }
    }

    private static @Nullable GearAnchors measure(ModelPart root) {
        Map<String, float[]> own = new TreeMap<>();
        Map<String, Box> fronts = new TreeMap<>();
        Map<String, Boolean> upright = new TreeMap<>();
        float[] whole = {
            Float.POSITIVE_INFINITY,
            Float.POSITIVE_INFINITY,
            Float.POSITIVE_INFINITY,
            Float.NEGATIVE_INFINITY,
            Float.NEGATIVE_INFINITY,
            Float.NEGATIVE_INFINITY
        };
        Vector3f corner = new Vector3f();
        root.visit(new PoseStack(), (pose, path, index, cube) -> {
            float[] single = {
                Float.POSITIVE_INFINITY,
                Float.POSITIVE_INFINITY,
                Float.POSITIVE_INFINITY,
                Float.NEGATIVE_INFINITY,
                Float.NEGATIVE_INFINITY,
                Float.NEGATIVE_INFINITY
            };
            float[] box = null;
            for (ModelPart.Polygon polygon : cube.polygons) {
                for (ModelPart.Vertex vertex : polygon.vertices()) {
                    if (box == null) {
                        box = own.computeIfAbsent(path, p -> new float[] {
                            Float.POSITIVE_INFINITY,
                            Float.POSITIVE_INFINITY,
                            Float.POSITIVE_INFINITY,
                            Float.NEGATIVE_INFINITY,
                            Float.NEGATIVE_INFINITY,
                            Float.NEGATIVE_INFINITY
                        });
                        upright.computeIfAbsent(path, p -> isUpright(pose));
                    }
                    grow(box, vertex.x(), vertex.y(), vertex.z());
                    grow(single, vertex.x(), vertex.y(), vertex.z());
                    pose.pose().transformPosition(vertex.worldX(), vertex.worldY(), vertex.worldZ(), corner);
                    grow(
                            whole,
                            corner.x() * PIXELS_PER_BLOCK,
                            corner.y() * PIXELS_PER_BLOCK,
                            corner.z() * PIXELS_PER_BLOCK);
                }
            }
            if (box != null) {
                fronts.merge(path, box(single), (old, next) -> next.minZ() < old.minZ() ? next : old);
            }
        });
        if (own.isEmpty()) {
            return null;
        }
        Map<String, Measured> measured = new TreeMap<>();
        own.forEach((path, b) -> measured.put(path, new Measured(box(b), fronts.get(path), upright.get(path))));
        Map<String, float[]> jackets = new TreeMap<>();
        for (String path : measured.keySet()) {
            if (path.endsWith("/" + JACKET)) {
                ModelPart jacket = partAt(root, path);
                jackets.put(path, new float[] {jacket.x, jacket.y, jacket.z});
            }
        }
        return new GearAnchors(measured, jackets, box(whole));
    }

    private static ModelPart partAt(ModelPart root, String path) {
        ModelPart part = root;
        for (String name : names(path)) {
            part = part.getChild(name);
        }
        return part;
    }

    private static boolean isUpright(PoseStack.Pose pose) {
        Vector3f up = pose.pose().transformDirection(0.0F, 1.0F, 0.0F, new Vector3f());
        float length = up.length();
        return length < 1.0E-6F || Math.abs(up.y()) / length > UPRIGHT;
    }

    private static void grow(float[] box, float x, float y, float z) {
        box[0] = Math.min(box[0], x);
        box[1] = Math.min(box[1], y);
        box[2] = Math.min(box[2], z);
        box[3] = Math.max(box[3], x);
        box[4] = Math.max(box[4], y);
        box[5] = Math.max(box[5], z);
    }

    private static Box box(float[] b) {
        return new Box(b[0], b[1], b[2], b[3], b[4], b[5]);
    }

    private static int depth(String path) {
        return names(path).size();
    }

    private static List<String> names(String path) {
        List<String> names = new ArrayList<>();
        for (String name : Splitter.on('/').omitEmptyStrings().split(path)) {
            names.add(name);
        }
        return names;
    }

    private static String last(String path) {
        return path.substring(path.lastIndexOf('/') + 1);
    }

    /**
     * The first name of the list that has a part: among the paths ending in that name, the shortest (fewest names),
     * then the one that sorts first. Only paths with cubes at or below them are known.
     */
    private @Nullable Anchor find(List<String> wanted) {
        for (String name : wanted) {
            for (String path : paths) {
                if (!path.isEmpty() && last(path).equals(name)) {
                    return resolve(path);
                }
            }
        }
        return null;
    }

    /**
     * The part at a path, or when it has no cubes, the part below it whose box has the largest volume (a tie going to
     * the path that sorts first). Every known path has cubes itself or below it, so there is always one; a part with
     * none below it is not a known path and so never matches. A child named {@code jacket} adds its box, moved by its
     * offset.
     */
    private Anchor resolve(String path) {
        String at = path;
        Measured found = measured.get(path);
        if (found == null) {
            Comparator<String> byVolume = Comparator.comparingDouble(
                    below -> volume(measured.get(below).box()));
            at = measured.keySet().stream()
                    .filter(below -> below.startsWith(path + "/"))
                    .max(byVolume.thenComparing(
                            Comparator.<String>naturalOrder().reversed()))
                    .orElseThrow();
            found = measured.get(at);
        }
        Box box = found.box();
        Measured jacket = measured.get(at + "/" + JACKET);
        if (jacket != null) {
            float[] offset = jacketOffsets.get(at + "/" + JACKET);
            Box moved = new Box(
                    jacket.box().minX() + offset[0],
                    jacket.box().minY() + offset[1],
                    jacket.box().minZ() + offset[2],
                    jacket.box().maxX() + offset[0],
                    jacket.box().maxY() + offset[1],
                    jacket.box().maxZ() + offset[2]);
            box = box.union(moved);
        }
        return new Anchor(names(at), box, found.mayLie());
    }

    private static float volume(Box b) {
        return (b.maxX() - b.minX()) * (b.maxY() - b.minY()) * (b.maxZ() - b.minZ());
    }

    /**
     * The head: {@code head} or else {@code center_head}.
     *
     * @return the head, or null when the model has none
     */
    public @Nullable Anchor head() {
        return head;
    }

    /**
     * The box of the head's cube that reaches furthest forward (the snout), in the head's own pixels. A head whose part
     * holds the neck too (a llama, a camel) has its mouth here and not at the bottom of its whole box.
     *
     * @return the box, or null when the model has no head
     */
    public @Nullable Box headFront() {
        return head == null
                ? null
                : measured.get("/" + String.join("/", head.path())).front();
    }

    /**
     * The body: {@code body}, {@code ribcage}, {@code upper_body}, {@code body1} or {@code body0}, the first name of
     * the list winning.
     *
     * @return the body, or null when the model has none
     */
    public @Nullable Anchor body() {
        return body;
    }

    /**
     * The box around the whole model, in the root's pixels.
     *
     * @return the root anchor, which may lie
     */
    public Anchor whole() {
        return whole;
    }

    /**
     * A part by its name, found as the head and body are: the shortest path ending in the name, a part without cubes
     * handing over to its largest descendant.
     *
     * @param name the part's own name
     * @return the part, or null when the model has none of that name
     */
    public @Nullable Anchor part(String name) {
        return find(List.of(name));
    }
}
