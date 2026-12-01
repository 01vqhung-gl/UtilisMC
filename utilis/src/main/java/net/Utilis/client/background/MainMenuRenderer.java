package net.Utilis.client.background;

import net.Utilis.UtilisLog;
import net.Utilis.client.UtilisConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL20;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Replaces the main menu panorama ({@code GuiMainMenu.renderSkybox}). Settings are independent of the
 * dirt-background ones. Any failure is logged once and the vanilla panorama is used until the settings or
 * the files change.
 */
public final class MainMenuRenderer {

    public static final MainMenuRenderer INSTANCE = new MainMenuRenderer();
    private static final String[] IMAGE_EXT = {".png", ".jpg", ".jpeg", ".bmp", ".gif"};

    private final UtilisConfig cfg = UtilisConfig.INSTANCE;
    private File backgrounds;
    private File panoramas;
    private File slideshowDir;
    private File marker;
    private boolean ready;

    private volatile boolean refreshRequested = true;
    private long lastRefresh;
    private long lastNanos = System.nanoTime();
    private float animTime;
    private float delta;
    private int frame;

    private String key = "";
    private String failedKey = "";
    private String blockedKey = "";
    private MainMenuMode lastMode = MainMenuMode.VANILLA;

    private BackgroundProgram program;
    private String programKey = "";
    private File programFile;
    private final PanoramaRenderer panorama = new PanoramaRenderer();
    private final SlideshowRenderer slideshow = new SlideshowRenderer();
    private boolean markerWritten;
    private boolean lastDrawn;
    private int okFrames = -1;

    private MainMenuRenderer() {
    }

    void init(File root) {
        backgrounds = new File(root, "backgrounds");
        File menu = new File(root, "MainMenu");
        panoramas = new File(menu, "panorama");
        slideshowDir = new File(menu, "slideshow");
        marker = new File(menu, ".shader_active");
        menu.mkdirs();
        panoramas.mkdirs();
        slideshowDir.mkdirs();
        if (marker.isFile()) {
            try {
                blockedKey = new String(Files.readAllBytes(marker.toPath()), StandardCharsets.UTF_8).trim();
            } catch (IOException ignored) {
            }
            marker.delete();
            UtilisLog.warn("The previous session did not exit cleanly while the main menu background '{}' was active; "
                    + "that file version is skipped (edit it or set safetyMarker=false to retry).", blockedKey);
        }
        Runtime.getRuntime().addShutdownHook(new Thread(new Runnable() {
            @Override
            public void run() {
                marker.delete();
            }
        }, "Utilis main menu cleanup"));
        ready = true;
    }

    void requestReload() {
        refreshRequested = true;
    }

    /** Names of the sub-folders of utilis/panoramas (used by the settings screens). */
    public List<String> listPanoramaSets() {
        List<String> names = new ArrayList<String>();
        File[] dirs = panoramas == null ? null : panoramas.listFiles();
        if (dirs != null) {
            for (File d : dirs) {
                if (d.isDirectory()) {
                    names.add(d.getName());
                }
            }
        }
        Collections.sort(names, String.CASE_INSENSITIVE_ORDER);
        return names;
    }

    /** FPS cap for the main menu, or -1 to leave the game's value alone. */
    int fpsLimit() {
        if (!ready || cfg.mmMode == MainMenuMode.VANILLA || cfg.mmFpsLimit <= 0 || key.equals(failedKey)) {
            return -1;
        }
        return cfg.mmFpsLimit;
    }

    // ---- file helpers ----

    private static boolean isImage(File f) {
        String n = f.getName().toLowerCase();
        for (String e : IMAGE_EXT) {
            if (n.endsWith(e)) {
                return f.isFile();
            }
        }
        return false;
    }

    private List<File> slideshowImages() {
        List<File> list = new ArrayList<File>();
        File[] all = slideshowDir.listFiles();
        if (all != null) {
            for (File f : all) {
                if (isImage(f)) {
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

    private File pickBackground() {
        List<File> list = BackgroundManager.INSTANCE.listSupported();
        if (list.isEmpty()) {
            return null;
        }
        String want = cfg.mmBackground;
        if (!want.isEmpty()) {
            for (File f : list) {
                if (f.getName().equalsIgnoreCase(want)) {
                    return f;
                }
            }
        }
        return list.get(0);
    }

    /**
     * Where the panorama faces come from: null = the resource pack's vanilla panorama. "auto" uses the six images
     * placed directly in MainMenu/panorama when they are all there; any other value is a sub-folder name.
     */
    private File panoramaSource() {
        String set = cfg.mmPanoramaSet;
        if ("vanilla".equalsIgnoreCase(set)) {
            return null;
        }
        if ("auto".equalsIgnoreCase(set) || set.isEmpty()) {
            return PanoramaRenderer.hasAllFaces(panoramas) ? panoramas : null;
        }
        return new File(panoramas, set);
    }

    private static String stamp(File dir, boolean onlyImages) {
        File[] all = dir.listFiles();
        if (all == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        List<File> sorted = new ArrayList<File>();
        Collections.addAll(sorted, all);
        Collections.sort(sorted);
        for (File f : sorted) {
            if (f.isFile() && (!onlyImages || isImage(f))) {
                sb.append(f.getName()).append(':').append(f.lastModified()).append(':').append(f.length()).append(';');
            }
        }
        return sb.toString();
    }

    /** Settings + file signature; when it changes the active renderer reloads. Cheap, runs every 2 s. */
    private void refresh() {
        refreshRequested = false;
        if (cfg.changedOnDisk()) {
            cfg.load();
        }
        MainMenuMode mode = cfg.mmMode;
        // With "use the main menu background in other GUIs", vanilla mode means the (vanilla or custom) panorama.
        MainMenuMode eff = mode == MainMenuMode.VANILLA ? MainMenuMode.PANORAMA : mode;
        String k = eff.id();
        switch (eff) {
            case BACKGROUND: {
                File f = pickBackground();
                k += "|" + (f == null ? "-" : f.getName() + "|" + f.lastModified());
                break;
            }
            case PANORAMA: {
                File src = panoramaSource();
                k += "|" + cfg.mmPanoramaSet + "|" + (src == null ? "" : stamp(src, false));
                break;
            }
            case SLIDESHOW:
                k += "|" + cfg.mmSlideShuffle + "|" + stamp(slideshowDir, true);
                break;
            default:
                break;
        }
        key = k;
        if (mode != lastMode) {
            lastMode = mode;
            disposeAll();
        }
    }

    private void disposeAll() {
        if (program != null) {
            try {
                program.dispose();
            } catch (Throwable ignored) {
            }
            program = null;
        }
        programKey = "";
        panorama.dispose();
        slideshow.dispose();
    }

    // ---- rendering (render thread) ----

    /** Called at the start of {@code GuiMainMenu.renderSkybox}. Returns true when the vanilla panorama must be skipped. */
    public boolean render() {
        lastDrawn = renderInternal(false);
        return lastDrawn;
    }

    /** Draws the main menu background for use behind other GUIs (into an offscreen buffer). */
    public boolean renderBackdrop() {
        return renderInternal(true);
    }

    /** FPS cap while the main menu background is shown behind other GUIs, or -1. */
    int backdropFpsLimit() {
        return ready && cfg.mmFpsLimit > 0 && !key.equals(failedKey) ? cfg.mmFpsLimit : -1;
    }

    /** Factor (0..1) for the alpha of vanilla's main menu gradients; 1 = untouched. */
    public float overlayFactor() {
        return ready && lastDrawn ? cfg.mmOverlay / 100.0f : 1.0f;
    }

    /** Multiplies the alpha channel of an ARGB colour. */
    public static int scaleAlpha(int argb, float f) {
        int a = Math.round(((argb >>> 24) & 255) * f);
        return (Math.min(Math.max(a, 0), 255) << 24) | (argb & 0xFFFFFF);
    }

    private boolean renderInternal(boolean backdrop) {
        if (!ready) {
            return false;
        }
        long now = System.currentTimeMillis();
        if (refreshRequested || now - lastRefresh > 2000L) {
            lastRefresh = now;
            refresh();
        }
        long n = System.nanoTime();
        float dt = Math.min((n - lastNanos) / 1.0e9f, 0.25f);
        lastNanos = n;
        frame++;
        MainMenuMode mode = cfg.mmMode;
        if (backdrop && mode == MainMenuMode.VANILLA) {
            mode = MainMenuMode.PANORAMA;
        }
        if (mode == MainMenuMode.VANILLA || key.equals(failedKey)) {
            return false;
        }
        Minecraft mc = Minecraft.getMinecraft();
        boolean drawn = false;
        try {
            switch (mode) {
                case BACKGROUND:
                    delta = dt * cfg.mmSpeed;
                    animTime += delta;
                    drawn = drawBackground(mc);
                    break;
                case PANORAMA:
                    animTime += dt * cfg.mmSpeed;
                    drawn = drawPanorama(mc);
                    break;
                case SLIDESHOW:
                    drawn = drawSlideshow(mc, dt);
                    break;
                default:
                    break;
            }
        } catch (Throwable t) {
            GL20.glUseProgram(0);
            UtilisLog.error("Main menu mode '{}' failed; using the vanilla panorama "
                    + "(change the settings or the files to try again).", mode.id(), t);
            failedKey = key;
            disposeAll();
            return false;
        }
        if (!drawn) {
            if (!key.equals(failedKey)) {
                failedKey = key; // nothing usable (no files, missing faces...): already logged by the loader
            }
        }
        return drawn;
    }

    private boolean drawBackground(Minecraft mc) {
        File f = pickBackground();
        if (f == null) {
            UtilisLog.info("Main menu: no files in {}; using the vanilla panorama", backgrounds);
            return false;
        }
        String fk = f.getName() + "|" + f.lastModified();
        if (program == null || !fk.equals(programKey)) {
            if (program != null) {
                program.dispose();
                program = null;
            }
            programKey = fk;
            markerWritten = false;
            if (fk.equals(blockedKey)) {
                UtilisLog.warn("Main menu: skipping '{}' (unclean exit last time)", f.getName());
                return false;
            }
            try {
                program = BackgroundProgram.load(f);
                programFile = f;
                UtilisLog.info("Main menu background loaded: '{}' ({})", f.getName(), program.description);
            } catch (Throwable t) {
                if (t instanceof ShaderProgram.ShaderException) {
                    UtilisLog.error("Main menu: could not load '{}'; using the vanilla panorama.\n{}", f.getName(), t.getMessage());
                } else {
                    UtilisLog.error("Main menu: could not load '{}'; using the vanilla panorama.", f.getName(), t);
                }
                return false;
            }
        }
        ScaledResolution sr = new ScaledResolution(mc);
        GlStateManager.disableDepth();
        GlStateManager.disableBlend();
        GlStateManager.disableAlpha();
        GlStateManager.disableLighting();
        GlStateManager.color(0.25f, 0.25f, 0.25f, 1.0f); // the shader wrapper multiplies this back to 1.0
        program.bind(mc.displayWidth, mc.displayHeight, animTime, delta, frame, Mouse.getX(), Mouse.getY(),
                cfg.mmBrightness, cfg.mmZoom);
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder b = tess.getBuffer();
        int w = sr.getScaledWidth();
        int h = sr.getScaledHeight();
        b.begin(7, DefaultVertexFormats.POSITION_TEX_COLOR);
        b.pos(0.0, h, 0.0).tex(0.0, 1.0).color(64, 64, 64, 255).endVertex();
        b.pos(w, h, 0.0).tex(1.0, 1.0).color(64, 64, 64, 255).endVertex();
        b.pos(w, 0.0, 0.0).tex(1.0, 0.0).color(64, 64, 64, 255).endVertex();
        b.pos(0.0, 0.0, 0.0).tex(0.0, 0.0).color(64, 64, 64, 255).endVertex();
        tess.draw();
        GL20.glUseProgram(0);
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
        GlStateManager.enableBlend();
        GlStateManager.enableDepth();
        if (cfg.safetyMarker && program != null && !markerWritten) {
            markerWritten = true;
            try {
                Files.write(marker.toPath(), programKey.getBytes(StandardCharsets.UTF_8));
                okFrames = 0;
            } catch (IOException ignored) {
            }
        }
        if (okFrames >= 0 && ++okFrames >= 300) {
            okFrames = -1;
            marker.delete();
        }
        return true;
    }

    private boolean drawPanorama(Minecraft mc) throws IOException {
        if (!panorama.isLoaded(key)) {
            File src = panoramaSource();
            try {
                panorama.load(key, src);
                UtilisLog.info("Main menu panorama loaded ({})", src == null ? "vanilla faces" : src.getAbsolutePath());
            } catch (Throwable t) {
                UtilisLog.error("Main menu: could not load panorama set '{}'; using the vanilla panorama. {}",
                        cfg.mmPanoramaSet, t.getMessage());
                return false;
            }
        }
        panorama.render(mc, animTime, cfg.mmZoom, cfg.mmPanoramaBlur, Math.min(cfg.mmBrightness, 1.0f));
        return true;
    }

    private boolean drawSlideshow(Minecraft mc, float dt) {
        if (!slideshow.isLoaded(key)) {
            List<File> images = slideshowImages();
            if (images.isEmpty()) {
                UtilisLog.info("Main menu: no images in {}; using the vanilla panorama", slideshowDir);
                return false;
            }
            slideshow.load(key, images, cfg.mmSlideShuffle);
            if (!slideshow.hasImage()) {
                UtilisLog.error("Main menu: none of the slideshow images could be loaded; using the vanilla panorama");
                return false;
            }
            UtilisLog.info("Main menu slideshow started with {} image(s)", images.size());
        }
        ScaledResolution sr = new ScaledResolution(mc);
        slideshow.render(dt, sr.getScaledWidth(), sr.getScaledHeight(), cfg.mmBrightness, cfg.mmSlideInterval,
                cfg.mmSlideFade, mc.displayWidth, mc.displayHeight);
        return true;
    }
}
