package io.github.willrieske.spellcraft.pictures;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import io.github.willrieske.spellcraft.effect.ModEffects;
import io.github.willrieske.spellcraft.morph.ExtraGear;
import io.github.willrieske.spellcraft.morph.MorphAttachments;
import io.github.willrieske.spellcraft.morph.MorphEntry;
import io.github.willrieske.spellcraft.morph.MorphState;
import io.github.willrieske.spellcraft.morph.Morphing;
import io.github.willrieske.spellcraft.morph.Shells;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Takes the pictures of {@link Scene#ofThisRun}, one step per client tick: it opens a fresh flat world, puts the player in
 * each shape, waits until the change has ended and the gear has arrived, saves the frame and quits. A scene that does
 * not get ready in time ends the run; the Gradle task then finds a picture missing and fails.
 */
@EventBusSubscriber(modid = PicturesMod.MODID, value = Dist.CLIENT)
public final class PictureSession {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String WORLD = "pictures";
    private static final Path OUTPUT = Path.of(System.getProperty("spellcraft.pictures.output", "pictures"));

    /** Ticks for the world's chunks and light to arrive before the first scene. */
    private static final int WORLD_SETTLE = 100;

    /** Ticks after the change for the extra gear, the smoke and the camera to settle. */
    private static final int SCENE_SETTLE = 60;

    /** Ticks a scene may take in all. */
    private static final int SCENE_LIMIT = 600;

    /** Frames of a walk, and the ticks between two of them. */
    private static final int WALK_FRAMES = 9;

    private static final int WALK_EVERY = 2;

    /** How far a walking shape nods, in degrees, and how fast, in radians a tick. */
    private static final float NOD = 25;

    private static final float NOD_SPEED = 0.35F;

    /** Pixels of the finished pictures of the world: 4:3. */
    private static final int WIDTH = 800;

    private static final int HEIGHT = 600;

    /** The part of the frame's height that a picture of the world shows; the camera stands back for a flatter view. */
    private static final float SHOWN = 0.6F;

    private static final int GUI_SCALE = 3;

    private static final List<Scene> SCENES = Scene.ofThisRun();

    private static final ContactSheet SHEET = new ContactSheet(SCENES.size());

    private static boolean opened;
    private static boolean finished;
    private static int worldTicks;
    private static int index;
    private static int sceneTicks;
    private static int settled;
    private static @Nullable Entity camera;

    /** The frames of the present walk, or null between walks. */
    private static @Nullable ContactSheet walk;

    /** The height of the ground, read at the first scene. Only the server's thread uses it. */
    private static double ground = Double.NaN;

    /** Set by the server's thread once the present scene's shape is whole and wears its extra gear. */
    private static volatile boolean ready;

    /** Pictures still being read back from the graphics card. */
    private static int pending;

    private PictureSession() {}

    /**
     * Takes the next step.
     *
     * @param event the client's end of tick
     */
    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!opened) {
            if (minecraft.gui.overlay() == null && minecraft.gui.screen() != null) {
                opened = true;
                openWorld(minecraft);
            }
            return;
        }
        LocalPlayer player = minecraft.player;
        IntegratedServer server = minecraft.getSingleplayerServer();
        if (player == null || server == null) {
            return;
        }
        if (++worldTicks == 1) {
            server.execute(() -> prepareWorld(server));
        }
        if (worldTicks < WORLD_SETTLE) {
            return;
        }
        if (index == SCENES.size()) {
            if (pending == 0 && !finished) {
                finished = true; // the game ticks once more after stop
                SHEET.save(OUTPUT.resolve("sheet.png"));
                minecraft.stop();
            }
            return;
        }
        step(minecraft, server, player, SCENES.get(index));
    }

    private static void openWorld(Minecraft minecraft) {
        minecraft.options.pauseOnLostFocus = false;
        minecraft.options.tutorialStep = TutorialSteps.NONE;
        minecraft.options.guiScale().set(GUI_SCALE);
        minecraft.options.cloudStatus().set(CloudStatus.OFF);
        minecraft.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.0);
        minecraft.resizeGui();
        LevelStorageSource storage = minecraft.getLevelSource();
        if (storage.levelExists(WORLD)) {
            try (LevelStorageSource.LevelStorageAccess old = storage.createAccess(WORLD)) {
                old.deleteLevel();
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        minecraft
                .createWorldOpenFlows()
                .createFreshLevel(
                        WORLD,
                        new LevelSettings(
                                WORLD,
                                GameType.SURVIVAL,
                                LevelSettings.DifficultySettings.DEFAULT,
                                true,
                                WorldDataConfiguration.DEFAULT),
                        new WorldOptions(0, false, false),
                        WorldPresets::createTestWorldDimensions,
                        new TitleScreen());
    }

    private static void prepareWorld(IntegratedServer server) {
        for (String command : new String[] {
            "gamerule spawn_mobs false",
            "gamerule advance_time false",
            "gamerule advance_weather false",
            "time set 4000",
            "weather clear"
        }) {
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
        }
    }

    private static void step(Minecraft minecraft, IntegratedServer server, LocalPlayer player, Scene scene) {
        if (sceneTicks++ == 0) {
            ready = false;
            settled = 0;
            server.execute(() -> enter(server, scene));
            return;
        }
        if (sceneTicks > SCENE_LIMIT) {
            LOGGER.error("The scene {} did not get ready", scene.name());
            minecraft.stop();
            return;
        }
        player.setYRot(0);
        player.setXRot(0);
        Mob shell = Shells.shellOf(player);
        if (shell != null) {
            aim(minecraft, shell, scene);
        }
        if (!ready) {
            server.execute(() -> finish(server, scene));
            return;
        }
        settled++;
        if (settled == SCENE_SETTLE / 2 && scene.inventory()) {
            minecraft.gui.setScreen(new InventoryScreen(player));
        }
        if (scene.walking()) {
            walk(minecraft, player, scene);
        } else if (settled == SCENE_SETTLE) {
            save(minecraft, scene);
            minecraft.gui.setScreen(null);
            index++;
            sceneTicks = 0;
        }
    }

    /** One tick of a walk: forward and nodding, a frame every {@link #WALK_EVERY} ticks once it is in full stride. */
    private static void walk(Minecraft minecraft, LocalPlayer player, Scene scene) {
        player.setXRot(NOD * (float) Math.sin(settled * NOD_SPEED));
        player.zza = 1; // the walk key does nothing while the camera is not the player's own
        int since = settled - SCENE_SETTLE;
        if (since < 0 || since % WALK_EVERY != 0) {
            return;
        }
        if (walk == null) {
            walk = new ContactSheet(WALK_FRAMES);
        }
        ContactSheet frames = walk;
        boolean last = since / WALK_EVERY == WALK_FRAMES - 1;
        capture(minecraft, scene, picture -> {
            frames.add(picture);
            if (last) {
                SHEET.add(picture);
                frames.save(OUTPUT.resolve(scene.name() + ".png"));
                LOGGER.info("Saved the walk {}", scene.name());
            }
        });
        if (last) {
            player.zza = 0;
            walk = null;
            index++;
            sceneTicks = 0;
        }
    }

    private static ServerPlayer player(IntegratedServer server) {
        return server.getPlayerList().getPlayers().getFirst();
    }

    /** Gives the player the scene's ordinary gear and asks for its shape, through the same door as the library. */
    private static void enter(IntegratedServer server, Scene scene) {
        ServerPlayer player = player(server);
        ExtraGear extra = player.getData(MorphAttachments.EXTRA_GEAR);
        for (int slot = 0; slot < ExtraGear.SIZE; slot++) {
            extra.set(slot, ItemStack.EMPTY);
        }
        player.getInventory().clearContent();
        Scene.GEAR.forEach((slot, item) -> player.setItemSlot(slot, item.getDefaultInstance()));
        if (Double.isNaN(ground)) {
            ground = player.getY();
        }
        // The new shell starts at the feet of the shape being left.
        Mob old = Shells.shellOf(player);
        Entity leaving = old != null ? old : player;
        leaving.setPos(leaving.getX(), ground + scene.lift(), leaving.getZ());
        player.addEffect(
                // No swirls: they would cover the gear.
                new MobEffectInstance(ModEffects.MORPHATION, MobEffectInstance.INFINITE_DURATION, 0, false, false));
        CompoundTag details = new CompoundTag();
        if (scene.baby()) {
            details.putBoolean(MorphEntry.BABY, true);
        }
        player.getData(MorphAttachments.LIBRARY).put(new MorphEntry(scene.kind(), details, ""));
        Morphing.request(player, Optional.of(BuiltInRegistries.ENTITY_TYPE.getKey(scene.kind())));
    }

    /** Once the change has ended, fills the extra slots: the settle would hand back what the old shape cannot take. */
    private static void finish(IntegratedServer server, Scene scene) {
        ServerPlayer player = player(server);
        Optional<MorphState> state = player.getExistingData(MorphAttachments.MORPH_STATE);
        if (ready
                || state.isEmpty()
                || !state.get().kind().equals(scene.kind())
                || state.get().change().isPresent()) {
            return;
        }
        ExtraGear extra = player.getData(MorphAttachments.EXTRA_GEAR);
        scene.extra().forEach((slot, item) -> extra.set(slot, item.getDefaultInstance()));
        ready = true;
    }

    /** Puts the camera at the scene's angle and distance from the middle of the mob, looking at it. */
    private static void aim(Minecraft minecraft, Mob shell, Scene scene) {
        if (camera == null) {
            // Never added to the level: it only gives the camera a place that is not the hidden player's.
            camera = EntityTypes.MARKER.create(shell.level(), EntitySpawnReason.COMMAND);
        }
        if (camera == null) {
            throw new IllegalStateException("No camera entity");
        }
        camera.setId(-1); // comparing entities reads the id, which only a level hands out
        float size = Math.max(shell.getBbWidth(), shell.getBbHeight());
        Vec3 middle = shell.position().add(0, shell.getBbHeight() / 2, 0);
        double angle = Math.toRadians(scene.angle());
        double away = size * scene.distance() + 0.5;
        Vec3 place = middle.add(Math.sin(angle) * away, size * scene.height(), Math.cos(angle) * away);
        Vec3 look = middle.subtract(place);
        camera.setOldPosAndRot(); // it moves between two ticks as the mob does
        camera.setPos(place.subtract(0, camera.getEyeHeight(), 0));
        camera.setYRot((float) Math.toDegrees(Math.atan2(-look.x, look.z)));
        camera.setXRot((float) -Math.toDegrees(Math.atan2(look.y, look.horizontalDistance())));
        if (!camera.equals(minecraft.getCameraEntity())) {
            minecraft.setCameraEntity(camera);
        }
        if (!minecraft.gui.hud.isHidden()) {
            minecraft.gui.hud.toggle();
        }
    }

    /** Saves the picture of a scene that stands still. */
    private static void save(Minecraft minecraft, Scene scene) {
        Path file = OUTPUT.resolve(scene.name() + ".png");
        capture(minecraft, scene, picture -> {
            picture.writeToFile(file);
            SHEET.add(picture);
            LOGGER.info("Saved {}", file);
        });
    }

    /** What to do with a picture; it is freed afterward. */
    private interface Use {
        void accept(NativeImage picture) throws IOException;
    }

    /** Takes the middle of the last frame, or the inventory's panel with a small margin. */
    private static void capture(Minecraft minecraft, Scene scene, Use use) {
        pending++;
        Screenshot.takeScreenshot(minecraft.gameRenderer.mainRenderTarget(), frame -> {
            int height = scene.inventory() ? 172 * GUI_SCALE : Math.round(frame.getHeight() * SHOWN);
            int width = scene.inventory() ? 180 * GUI_SCALE : height * WIDTH / HEIGHT;
            try (frame;
                    NativeImage picture = new NativeImage(
                            scene.inventory() ? width : WIDTH, scene.inventory() ? height : HEIGHT, false)) {
                frame.resizeSubRectTo(
                        (frame.getWidth() - width) / 2, (frame.getHeight() - height) / 2, width, height, picture);
                Files.createDirectories(OUTPUT);
                use.accept(picture);
            } catch (IOException e) {
                LOGGER.error("Could not save the picture {}", scene.name(), e);
            } finally {
                pending--; // whatever went wrong, the run must end
            }
        });
    }
}
