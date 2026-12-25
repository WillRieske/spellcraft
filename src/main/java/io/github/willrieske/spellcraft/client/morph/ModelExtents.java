package io.github.willrieske.spellcraft.client.morph;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.function.Function;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.EntityType;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/**
 * How far a mob's model reaches: the largest horizontal distance of any point from the upright axis, and the lowest and
 * highest point, in the entity's own frame (feet at the origin, up positive), which a turn about the axis leaves as it
 * is. Taken by submitting the mob's render state to a collector that draws nothing, and reading the extents of every
 * model and model part submitted, with the pose it was submitted with. Name tags, shadows, leashes, text and custom
 * geometry are ignored. Morph spec §4.10.
 */
final class ModelExtents {
    private static final Logger LOGGER = LogUtils.getLogger();

    /**
     * What was measured.
     *
     * @param radius the largest horizontal distance from the upright axis, in blocks
     * @param lowest the lowest point, in blocks up from the feet
     * @param highest the highest point, in blocks up from the feet
     */
    record Reach(float radius, float lowest, float highest) {}

    private float farthestSquared;
    private float lowest = Float.POSITIVE_INFINITY;
    private float highest = Float.NEGATIVE_INFINITY;
    private boolean any;

    /**
     * Measures a prepared render state.
     *
     * @param dispatcher the entity render dispatcher
     * @param state the render state, set up as it will be drawn
     * @return what the model reaches, or null when no model was submitted
     */
    static @Nullable Reach measure(EntityRenderDispatcher dispatcher, EntityRenderState state) {
        ModelExtents extents = new ModelExtents();
        dispatcher.submit(state, new CameraRenderState(), 0.0, 0.0, 0.0, new PoseStack(), extents.collector());
        return extents.result();
    }

    /**
     * Measures a prepared render state for a picture, and says once why when it cannot be measured. A state that
     * throws, a state that submits no model, and a reach that {@code fit} refuses are all answered with null, and the
     * caller sizes its picture by the mob's box instead.
     *
     * @param dispatcher the entity render dispatcher
     * @param state the render state, set up as it will be drawn
     * @param kind the kind of mob, for the log line
     * @param label what the picture is for ("the inventory"), for the log line
     * @param fit sizes the picture from what the model reaches; it throws {@link IllegalArgumentException} for a reach
     *     no picture fits
     * @param <T> what {@code fit} makes
     * @return what {@code fit} made, or null
     */
    static <T> @Nullable T measureAndFit(
            EntityRenderDispatcher dispatcher,
            EntityRenderState state,
            EntityType<?> kind,
            String label,
            Function<Reach, T> fit) {
        Reach reach;
        try {
            reach = measure(dispatcher, state);
        } catch (RuntimeException e) {
            LOGGER.warn("Morph: cannot measure {} for {}; sizing its picture by its box", kind, label, e);
            return null;
        }
        if (reach == null) {
            LOGGER.warn("Morph: {} submitted no model to measure for {}; sizing its picture by its box", kind, label);
            return null;
        }
        try {
            return fit.apply(reach);
        } catch (IllegalArgumentException e) {
            LOGGER.warn(
                    "Morph: {} measures {}, which no picture of {} fits; sizing it by its box", kind, reach, label, e);
            return null;
        }
    }

    /**
     * Adds a model, posed for {@code state}, as submitted with {@code poseStack}.
     *
     * @param model the model
     * @param state the state to pose it by
     * @param poseStack the pose it was submitted with
     * @param <S> the state's type
     */
    <S> void addModel(Model<? super S> model, S state, PoseStack poseStack) {
        model.setupAnim(state);
        addPart(model.root(), poseStack);
    }

    /**
     * Adds a model part as submitted with {@code poseStack}.
     *
     * @param part the part
     * @param poseStack the pose it was submitted with
     */
    void addPart(ModelPart part, PoseStack poseStack) {
        part.getExtentsForGui(poseStack, this::add);
    }

    private void add(Vector3fc point) {
        float x = point.x();
        float z = point.z();
        farthestSquared = Math.max(farthestSquared, x * x + z * z);
        lowest = Math.min(lowest, point.y());
        highest = Math.max(highest, point.y());
        any = true;
    }

    /**
     * What has been added.
     *
     * @return the reach, or null when nothing was added
     */
    @Nullable
    Reach result() {
        return any ? new Reach((float) Math.sqrt(farthestSquared), lowest, highest) : null;
    }

    /**
     * A collector that draws nothing and records every submitted model and model part. A proxy, because the interface
     * has some thirty abstract methods and only two names matter: every {@code submitModel} overload has the model, its
     * state and the pose as its first three arguments, and every {@code submitModelPart} the part and the pose as its
     * first two. A proxy hands default methods to its handler too, and their bodies never run, so the handler matches
     * every overload of those two names by name, the default ones included; a new default overload is caught only if
     * it keeps the name and those leading arguments. Every other method (shadows, text, leashes, flames, custom
     * geometry, {@code submitCrumblingOverlay}, {@code submitBlockModel}) is ignored on purpose. {@code order} answers
     * the collector itself, so an ordered submit lands here too. Package-private for its tests.
     */
    SubmitNodeCollector collector() {
        InvocationHandler handler = new InvocationHandler() {
            @Override
            @SuppressWarnings("ReferenceEquality") // proxy.equals would call this method again
            public @Nullable Object invoke(Object proxy, Method method, Object @Nullable [] args) {
                String name = method.getName();
                if (method.getDeclaringClass() == Object.class) {
                    return switch (name) {
                        case "equals" -> proxy == args[0];
                        case "hashCode" -> System.identityHashCode(proxy);
                        default -> "ModelExtents collector";
                    };
                }
                if (name.equals("order")) {
                    return proxy;
                }
                if (args != null && args.length >= 3 && name.equals("submitModel")) {
                    if (args[0] instanceof Model<?> model && args[2] instanceof PoseStack stack) {
                        addUnchecked(model, args[1], stack);
                    }
                } else if (args != null && args.length >= 2 && name.equals("submitModelPart")) {
                    if (args[0] instanceof ModelPart part && args[1] instanceof PoseStack stack) {
                        addPart(part, stack);
                    }
                }
                return null;
            }
        };
        return (SubmitNodeCollector) Proxy.newProxyInstance(
                SubmitNodeCollector.class.getClassLoader(), new Class<?>[] {SubmitNodeCollector.class}, handler);
    }

    @SuppressWarnings({"unchecked", "rawtypes"}) // the submitted state is the type the submitted model was built for
    private void addUnchecked(Model model, Object state, PoseStack stack) {
        addModel(model, state, stack);
    }
}
