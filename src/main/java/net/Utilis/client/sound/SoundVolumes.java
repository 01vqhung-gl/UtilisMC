package net.Utilis.client.sound;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.Utilis.Reference;
import net.Utilis.UtilisLog;
import net.Utilis.client.UtilisConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.SoundHandler;
import net.minecraft.client.audio.SoundRegistry;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Volume of every single sound, on top of the category sliders of the vanilla sound options.
 * <p>
 * Only the sounds that differ from 100 % are stored, in {@code <.minecraft>/utilis/sound_volumes.json}
 * ({@code {"volumes": {"minecraft:entity.pig.ambient": 50}}}). The value is a percentage, 0 (muted) to 200.
 */
public final class SoundVolumes {

    public static final int MIN = 0;
    public static final int MAX = 200;
    public static final int DEFAULT = 100;

    private static final Map<String, Integer> VOLUMES = new ConcurrentHashMap<String, Integer>();
    private static boolean loaded;
    private static boolean ioFailed;
    private static Field registryField;
    private static boolean registrySearched;

    private SoundVolumes() {
    }

    public static boolean enabled() {
        return UtilisConfig.INSTANCE.soundVolumes;
    }

    // ------------------------------------------------------------------ lookup

    /** The factor to apply to a playing sound (1.0 = unchanged). */
    public static float factor(ISound sound) {
        if (sound == null || !enabled()) {
            return 1.0f;
        }
        ensureLoaded();
        if (VOLUMES.isEmpty()) {
            return 1.0f;
        }
        ResourceLocation id = sound.getSoundLocation();
        if (id == null) {
            return 1.0f;
        }
        Integer v = VOLUMES.get(id.toString());
        return v == null ? 1.0f : v / 100.0f;
    }

    public static int get(String id) {
        ensureLoaded();
        Integer v = VOLUMES.get(id);
        return v == null ? DEFAULT : v;
    }

    public static boolean isModified(String id) {
        ensureLoaded();
        return VOLUMES.containsKey(id);
    }

    public static int modifiedCount() {
        ensureLoaded();
        return VOLUMES.size();
    }

    public static void set(String id, int percent) {
        ensureLoaded();
        int p = Math.max(MIN, Math.min(MAX, percent));
        if (p == DEFAULT) {
            VOLUMES.remove(id);
        } else {
            VOLUMES.put(id, p);
        }
        refreshPlaying();
    }

    /**
     * Re-applies the volumes to the sounds that are already playing (music keeps its old volume otherwise).
     * The vanilla category setter recomputes every playing sound through getClampedVolume and stops the silent ones.
     */
    public static void refreshPlaying() {
        try {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc == null || mc.gameSettings == null || mc.getSoundHandler() == null) {
                return;
            }
            for (net.minecraft.util.SoundCategory category : net.minecraft.util.SoundCategory.values()) {
                if (category != net.minecraft.util.SoundCategory.MASTER) {
                    mc.getSoundHandler().setSoundLevel(category, mc.gameSettings.getSoundLevel(category));
                }
            }
        } catch (RuntimeException ignored) {
            // sound system not ready
        }
    }

    public static void resetAll() {
        ensureLoaded();
        VOLUMES.clear();
        save();
        refreshPlaying();
    }

    // ------------------------------------------------------------------ the list of sounds

    /** Every sound id the game knows (sounds.json of all resource packs and mods), sorted. */
    public static List<String> allSounds() {
        TreeSet<String> ids = new TreeSet<String>();
        try {
            SoundRegistry registry = registry();
            if (registry != null) {
                for (ResourceLocation rl : registry.getKeys()) {
                    ids.add(rl.toString());
                }
            }
        } catch (RuntimeException e) {
            UtilisLog.warn("Could not list the sound registry", e);
        }
        try {
            for (ResourceLocation rl : SoundEvent.REGISTRY.getKeys()) {
                ids.add(rl.toString());
            }
        } catch (RuntimeException ignored) {
            // the registered sound events are only a supplement
        }
        ensureLoaded();
        ids.addAll(VOLUMES.keySet());
        return new ArrayList<String>(ids);
    }

    private static SoundRegistry registry() {
        SoundHandler handler = Minecraft.getMinecraft().getSoundHandler();
        if (handler == null) {
            return null;
        }
        if (!registrySearched) {
            registrySearched = true;
            for (Field f : SoundHandler.class.getDeclaredFields()) {
                if (SoundRegistry.class.isAssignableFrom(f.getType())) {
                    f.setAccessible(true);
                    registryField = f;
                    break;
                }
            }
        }
        if (registryField == null) {
            return null;
        }
        try {
            return (SoundRegistry) registryField.get(handler);
        } catch (IllegalAccessException e) {
            return null;
        }
    }

    // ------------------------------------------------------------------ file

    private static File file() {
        return new File(new File(Minecraft.getMinecraft().mcDataDir, Reference.MOD_ID), "sound_volumes.json");
    }

    private static synchronized void ensureLoaded() {
        if (loaded) {
            return;
        }
        loaded = true;
        File f = file();
        if (!f.isFile()) {
            return;
        }
        try {
            String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
            JsonElement root = new JsonParser().parse(text);
            if (!root.isJsonObject() || !root.getAsJsonObject().has("volumes")) {
                return;
            }
            JsonObject volumes = root.getAsJsonObject().getAsJsonObject("volumes");
            for (Map.Entry<String, JsonElement> e : volumes.entrySet()) {
                try {
                    int p = Math.max(MIN, Math.min(MAX, e.getValue().getAsInt()));
                    if (p != DEFAULT) {
                        VOLUMES.put(e.getKey(), p);
                    }
                } catch (RuntimeException ignored) {
                    // damaged entry: skip it
                }
            }
            UtilisLog.info("Sound volumes: {} modified sounds loaded", VOLUMES.size());
        } catch (IOException | RuntimeException ex) {
            UtilisLog.warn("Could not read the sound volumes file {}", f, ex);
        }
    }

    public static synchronized void save() {
        try {
            List<String> keys = new ArrayList<String>(VOLUMES.keySet());
            Collections.sort(keys);
            JsonObject volumes = new JsonObject();
            for (String k : keys) {
                volumes.addProperty(k, VOLUMES.get(k));
            }
            JsonObject root = new JsonObject();
            root.addProperty("version", 1);
            root.add("volumes", volumes);
            File f = file();
            f.getParentFile().mkdirs();
            File tmp = new File(f.getParentFile(), f.getName() + ".tmp");
            Files.write(tmp.toPath(), root.toString().getBytes(StandardCharsets.UTF_8));
            Files.move(tmp.toPath(), f.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException | RuntimeException ex) {
            if (!ioFailed) {
                ioFailed = true;
                UtilisLog.warn("Could not write the sound volumes file", ex);
            }
        }
    }
}
