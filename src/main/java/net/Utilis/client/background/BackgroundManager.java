package net.Utilis.client.background;

import net.Utilis.Reference;
import net.Utilis.UtilisLog;
import net.Utilis.client.UtilisConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.ITextureObject;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Replaces the dirt background of every vanilla screen.
 * <p>
 * Vanilla draws that background by binding {@code textures/gui/options_background.png} and then issuing
 * exactly one {@code Tessellator.draw()} (GuiScreen, GuiSlot lists, loading screens, ...). We hook both
 * points: when the texture is bound we activate our program, and right after the next draw call we
 * switch it off again. The shader uses {@code gl_FragCoord}, so the picture is screen-space and
 * independent of the quad's texture coordinates.
 */
public final class BackgroundManager {

    public static final BackgroundManager INSTANCE = new BackgroundManager();
    private static final ResourceLocation DIRT = new ResourceLocation("textures/gui/options_background.png");

    /** Read by the Tessellator mixin after every draw call. */
    public static boolean active;

    private File root;
    private File dir;
    private File marker;
    private final UtilisConfig cfg = UtilisConfig.INSTANCE;
    private boolean ready;
    private boolean glLogged;
    private String blockedKey = "";
    private String loadedKey = "";
    private String failedKey = "";
    private boolean loggedNoFiles;

    private volatile boolean reloadRequested = true;
    private BackgroundProgram current;
    private File currentFile;
    private long currentStamp;
    private long lastStatCheck;
    private boolean markerWritten;
    private int okFrames = -1;
    private boolean usedThisFrame;
    private boolean masked;

    private long lastFrameNanos = System.nanoTime();
    private float animTime;
    private float scaledDelta;
    private int frame;
    private boolean inside;
    private int savedDirt = -1;

    private BackgroundManager() {
    }

    public void init(File utilisRoot) {
        this.root = utilisRoot;
        this.dir = new File(utilisRoot, "backgrounds");
        this.marker = new File(utilisRoot, ".shader_active");
        dir.mkdirs();
        cfg.init(utilisRoot);
        MainMenuRenderer.INSTANCE.init(utilisRoot);
        if (marker.isFile()) {
            try {
                blockedKey = new String(Files.readAllBytes(marker.toPath()), StandardCharsets.UTF_8).trim();
            } catch (IOException ignored) {
            }
            marker.delete();
            UtilisLog.warn("The previous session did not exit cleanly while background '{}' was active. "
                    + "That exact file version is skipped; edit/save it (or set safetyMarker=false) to retry.", blockedKey);
        }
        Runtime.getRuntime().addShutdownHook(new Thread(new Runnable() {
            @Override
            public void run() {
                deleteMarker();
            }
        }, "Utilis cleanup"));
        ready = true;
    }

    public void requestReload() {
        reloadRequested = true;
        MainMenuRenderer.INSTANCE.requestReload();
    }

    /** Names of all supported files in the backgrounds folder, sorted (used by the options page). */
    public List<String> listFiles() {
        List<String> names = new ArrayList<String>();
        for (File f : listSupported()) {
            names.add(f.getName());
        }
        return names;
    }

    File dir() {
        return dir;
    }

    public int menuFpsLimit() {
        Minecraft cur = Minecraft.getMinecraft();
        if (cur.currentScreen instanceof net.minecraft.client.gui.GuiMainMenu) {
            return MainMenuRenderer.INSTANCE.fpsLimit();
        }
        if (cur.world == null && cur.currentScreen != null && cfg.useMenuBackground
                && MenuBackdrop.INSTANCE.isActive()) {
            return MainMenuRenderer.INSTANCE.backdropFpsLimit();
        }
        if (!ready || !cfg.enabled || cfg.menuFpsLimit <= 0 || current == null) {
            return -1;
        }
        Minecraft mc = Minecraft.getMinecraft();
        return mc.world == null && mc.currentScreen != null ? cfg.menuFpsLimit : -1;
    }

    List<File> listSupported() {
        File[] files = dir.listFiles();
        List<File> list = new ArrayList<File>();
        if (files != null) {
            for (File f : files) {
                if (BackgroundProgram.isSupported(f)) {
                    list.add(f);
                }
            }
        }
        Collections.sort(list, new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                return a.getName().compareToIgnoreCase(b.getName());
            }
        });
        return list;
    }

    private File pick() {
        List<File> list = listSupported();
        if (list.isEmpty()) {
            return null;
        }
        String selected = cfg.background;
        if (!selected.isEmpty()) {
            for (File f : list) {
                if (f.getName().equalsIgnoreCase(selected)) {
                    return f;
                }
            }
            UtilisLog.warn("Configured background '{}' was not found in {}; using '{}'", selected, dir, list.get(0).getName());
        }
        return list.get(0);
    }

    private void disposeCurrent() {
        if (current != null) {
            try {
                current.dispose();
            } catch (Throwable ignored) {
            }
            current = null;
        }
        currentFile = null;
    }

    private void logGlInfo() {
        if (glLogged) {
            return;
        }
        glLogged = true;
        UtilisLog.info("GL renderer: {} | GL version: {} | GLSL: {}", GL11.glGetString(GL11.GL_RENDERER),
                GL11.glGetString(GL11.GL_VERSION), GL11.glGetString(GL20.GL_SHADING_LANGUAGE_VERSION));
    }

    /**
     * Re-reads the settings and (re)loads the background only when the selected file or its contents changed.
     * Changing only brightness, zoom, speed or the FPS cap does not recompile anything, and repeated reloads of
     * the same file or the same failure are not logged again.
     */
    private void reloadNow() {
        reloadRequested = false;
        if (cfg.changedOnDisk()) {
            cfg.load();
        }
        logGlInfo();
        if (!cfg.enabled) {
            disposeCurrent();
            loadedKey = "";
            return;
        }
        File f = pick();
        if (f == null) {
            disposeCurrent();
            loadedKey = "";
            if (!loggedNoFiles) {
                loggedNoFiles = true;
                UtilisLog.info("No background files in {}; using the vanilla dirt background", dir);
            }
            return;
        }
        loggedNoFiles = false;
        String key = f.getName() + "|" + f.lastModified();
        currentFile = f;
        currentStamp = f.lastModified();
        if (key.equals(loadedKey) && (current != null || key.equals(failedKey))) {
            return; // same file version already loaded, or already known to fail: nothing to do
        }
        disposeCurrent();
        currentFile = f;
        currentStamp = f.lastModified();
        loadedKey = key;
        markerWritten = false;
        if (key.equals(blockedKey)) {
            failedKey = key;
            UtilisLog.warn("Skipping '{}' (see earlier warning about the unclean exit)", f.getName());
            return;
        }
        try {
            current = BackgroundProgram.load(f);
            failedKey = "";
            UtilisLog.info("Loaded background '{}' ({})", f.getName(), current.description);
        } catch (Throwable t) {
            current = null;
            failedKey = key;
            if (t instanceof ShaderProgram.ShaderException) {
                UtilisLog.error("Could not load background '{}'; using the vanilla dirt background "
                        + "(edit and save the file to try again).\n{}", f.getName(), t.getMessage());
            } else {
                UtilisLog.error("Could not load background '{}'; using the vanilla dirt background "
                        + "(edit and save the file to try again).", f.getName(), t);
            }
        }
    }

    private void checkReload() {
        if (reloadRequested) {
            reloadNow();
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastStatCheck < 1000L) {
            return;
        }
        lastStatCheck = now;
        if (cfg.changedOnDisk()) {
            reloadNow(); // utilis.cfg edited by hand
            return;
        }
        if (currentFile != null) {
            if (currentFile.lastModified() != currentStamp || !currentFile.exists()) {
                reloadNow(); // hot reload while the file is being edited
            }
        } else if (cfg.enabled && dir.isDirectory() && pick() != null) {
            reloadNow();
        }
    }

    // ---- hooks (render thread) ----

    public void beforeBind() {
        if (active) {
            end();
        }
    }

    public void afterBind(ResourceLocation location) {
        if (ready && !inside && DIRT.equals(location)) {
            begin();
        }
    }

    /**
     * The animation clock normally advances once per frame in the render tick. The world loading screen is drawn from
     * inside a blocking loop (Minecraft.launchIntegratedServer, the saving screen on exit...) that never reaches the
     * render tick, so the clock would stand still and the shader would look like a screenshot. When no frame has been
     * counted for a while, advance the clock here instead.
     */
    private void advanceIfStalled() {
        long n = System.nanoTime();
        if (n - lastFrameNanos > 40_000_000L) {
            float dt = Math.min((n - lastFrameNanos) / 1.0e9f, 0.25f);
            scaledDelta = dt * cfg.speed;
            animTime += scaledDelta;
            lastFrameNanos = n;
            frame++;
        }
    }

    /** True when a custom background is shown, so the world loading screen is worth redrawing at full speed. */
    public boolean smoothLoading() {
        return ready && cfg.enabled && current != null;
    }

    private void begin() {
        inside = true;
        try {
            advanceIfStalled();
            Minecraft mc = Minecraft.getMinecraft();
            ITextureObject dirt = mc.getTextureManager().getTexture(DIRT);
            savedDirt = dirt == null ? -1 : dirt.getGlTextureId();
            if (mc.world != null) {
                if (cfg.worldTransparent) {
                    // Preferred: paint the saved frame over the dirt draw. Looks transparent, but still hides list rows
                    // that stick out above/below a scrolling list (vanilla covers them with dirt bars).
                    if (WorldSnapshot.INSTANCE.bind(mc.displayWidth, mc.displayHeight, cfg.worldListDim / 100.0f)) {
                        active = true;
                        return;
                    }
                    // Fallback (no snapshot): the vanilla draw still happens but writes no colour.
                    GlStateManager.colorMask(false, false, false, false);
                    masked = true;
                    active = true;
                    return;
                }
            } else if (cfg.useMenuBackground
                    && MenuBackdrop.INSTANCE.bindBlit(mc.displayWidth, mc.displayHeight, cfg.brightness)) {
                active = true;
                return;
            }
            checkReload();
            BackgroundProgram p = current;
            if (!cfg.enabled || p == null) {
                return;
            }
            p.bind(mc.displayWidth, mc.displayHeight, animTime, scaledDelta, frame, Mouse.getX(), Mouse.getY(),
                    cfg.brightness, cfg.zoom);
            active = true;
            usedThisFrame = true;
            ensureMarker();
        } catch (Throwable t) {
            UtilisLog.error("Background rendering failed; falling back to the vanilla dirt background", t);
            active = false;
            GL20.glUseProgram(0);
            failedKey = loadedKey; // do not retry (and re-log) until the file is edited
            disposeCurrent();
        } finally {
            inside = false;
        }
    }

    /** Switches the program off and restores the vanilla texture binding. */
    public void end() {
        active = false;
        if (masked) {
            masked = false;
            GlStateManager.colorMask(true, true, true, true);
        }
        GL20.glUseProgram(0);
        if (savedDirt >= 0) {
            GlStateManager.bindTexture(savedDirt);
        }
    }

    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent e) {
        if (e.phase == TickEvent.Phase.START) {
            MenuBackdrop.INSTANCE.invalidate();
            WorldSnapshot.INSTANCE.invalidate();
            long n = System.nanoTime();
            // Clamp so a long hitch (loading, window drag) does not make the animation jump.
            float dt = Math.min((n - lastFrameNanos) / 1.0e9f, 0.25f);
            scaledDelta = dt * cfg.speed;
            animTime += scaledDelta;
            lastFrameNanos = n;
            frame++;
        }
        if (active) {
            end(); // safety net: never leave our program bound
        }
        if (e.phase == TickEvent.Phase.END && usedThisFrame) {
            usedThisFrame = false;
            if (okFrames >= 0 && ++okFrames >= 300) {
                okFrames = -1;
                deleteMarker();
            }
        }
    }

    // ---- GPU hang protection ----

    private void ensureMarker() {
        if (!cfg.safetyMarker || markerWritten || currentFile == null) {
            return;
        }
        markerWritten = true;
        try {
            Files.write(marker.toPath(),
                    (currentFile.getName() + "|" + currentFile.lastModified()).getBytes(StandardCharsets.UTF_8));
            okFrames = 0;
        } catch (IOException ignored) {
        }
    }

    private void deleteMarker() {
        if (marker != null) {
            marker.delete();
        }
    }

    public File getRoot() {
        return root;
    }
}
