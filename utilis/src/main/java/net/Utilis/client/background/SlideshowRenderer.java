package net.Utilis.client.background;

import net.Utilis.UtilisLog;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadFactory;

/**
 * Image slideshow. Only two textures are alive at a time; the next image is decoded on a background thread
 * and uploaded on the render thread, so switching never stalls a frame. Drawing is one or two textured quads.
 */
final class SlideshowRenderer {

    private static final int CAP = 2560;
    private static final ExecutorService POOL = Executors.newSingleThreadExecutor(new ThreadFactory() {
        @Override
        public Thread newThread(Runnable r) {
            Thread t = new Thread(r, "Utilis slideshow loader");
            t.setDaemon(true);
            return t;
        }
    });

    private List<File> files = new ArrayList<File>();
    private int index = -1;
    private GlTexture cur;
    private GlTexture next;
    private Future<GlTexture.Pixels> pending;
    private File pendingFile;
    private float shown;
    private float fade;
    private boolean fading;
    private String loadedKey = "";
    private final Random random = new Random();
    private int failures;

    boolean isLoaded(String key) {
        return key.equals(loadedKey);
    }

    /** (Re)starts the slideshow with the given images; the first image is loaded synchronously. */
    void load(String key, List<File> images, boolean shuffle) {
        dispose();
        loadedKey = key;
        files = new ArrayList<File>(images);
        if (shuffle) {
            Collections.shuffle(files, random);
        }
        index = -1;
        failures = 0;
        while (cur == null && !files.isEmpty() && failures < files.size()) {
            index = (index + 1) % files.size();
            try {
                cur = upload(decode(files.get(index)));
            } catch (Throwable t) {
                failures++;
                UtilisLog.warn("Slideshow: skipping '{}' ({})", files.get(index).getName(), t.toString());
            }
        }
        shown = 0.0f;
        fading = false;
        startNext();
    }

    boolean hasImage() {
        return cur != null;
    }

    private static GlTexture.Pixels decode(File f) throws Exception {
        long t0 = System.nanoTime();
        BufferedImage img = ImageIO.read(f);
        if (img == null) {
            throw new IllegalStateException("unsupported or corrupt image");
        }
        UtilisLog.perf("Slideshow image '" + f.getName() + "' decoded off-thread (" + img.getWidth() + "x" + img.getHeight() + ")", t0);
        // Limit with the same cap used for the GL texture; GL_MAX_TEXTURE_SIZE is checked on the render thread.
        int w = img.getWidth();
        int h = img.getHeight();
        if (w > CAP || h > CAP) {
            double s = Math.min((double) CAP / w, (double) CAP / h);
            int nw = Math.max(1, (int) Math.round(w * s));
            int nh = Math.max(1, (int) Math.round(h * s));
            BufferedImage out = new BufferedImage(nw, nh, BufferedImage.TYPE_INT_ARGB);
            java.awt.Graphics2D g = out.createGraphics();
            g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,
                    java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(img, 0, 0, nw, nh, null);
            g.dispose();
            return GlTexture.prepare(out);
        }
        return GlTexture.prepare(img);
    }

    private static GlTexture upload(GlTexture.Pixels px) {
        return GlTexture.create(px, true);
    }

    private void startNext() {
        if (files.size() < 2 || pending != null || next != null) {
            return;
        }
        final File f = files.get((index + 1) % files.size());
        pendingFile = f;
        pending = POOL.submit(new Callable<GlTexture.Pixels>() {
            @Override
            public GlTexture.Pixels call() throws Exception {
                return decode(f);
            }
        });
    }

    /** Advances the timers and draws. {@code w}/{@code h} are the GUI-space size of the screen. */
    void render(float dt, int w, int h, float brightness, int intervalSec, int fadeSec, int displayW, int displayH) {
        if (cur == null) {
            return;
        }
        if (pending != null && pending.isDone()) {
            try {
                next = upload(pending.get());
            } catch (Throwable t) {
                UtilisLog.warn("Slideshow: skipping '{}' ({})", pendingFile == null ? "?" : pendingFile.getName(), t.toString());
                // Pretend it was shown so the index moves past the broken file.
                index = (index + 1) % files.size();
                failures++;
            }
            pending = null;
            if (next == null && failures < files.size() * 2) {
                startNext();
            }
        }
        shown += dt;
        if (!fading && next != null && shown >= intervalSec) {
            fading = true;
            fade = 0.0f;
        }
        float alpha = 0.0f;
        if (fading) {
            fade += dt;
            alpha = fadeSec <= 0 ? 1.0f : Math.min(fade / fadeSec, 1.0f);
        }

        GlStateManager.disableDepth();
        GlStateManager.disableAlpha();
        GlStateManager.disableLighting();
        GlStateManager.disableBlend();
        quad(cur, w, h, brightness, 1.0f, displayW, displayH);
        if (fading && next != null) {
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
            quad(next, w, h, brightness, alpha, displayW, displayH);
        }
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
        GlStateManager.enableBlend();
        GlStateManager.enableDepth();

        if (fading && alpha >= 1.0f) {
            cur.delete();
            cur = next;
            next = null;
            fading = false;
            shown = 0.0f;
            index = (index + 1) % files.size();
            startNext();
        }
    }

    /** Draws the image covering the whole screen (cropped, never stretched). */
    private static void quad(GlTexture t, int w, int h, float brightness, float alpha, int dw, int dh) {
        float sa = dh == 0 ? 1.0f : (float) dw / dh;
        float ia = (float) t.width / t.height;
        float u0 = 0.0f;
        float u1 = 1.0f;
        float v0 = 0.0f;
        float v1 = 1.0f;
        if (ia > sa) {
            float f = sa / ia;
            u0 = (1.0f - f) / 2.0f;
            u1 = u0 + f;
        } else {
            float f = ia / sa;
            v0 = (1.0f - f) / 2.0f;
            v1 = v0 + f;
        }
        float b = Math.min(brightness, 1.0f);
        GlStateManager.bindTexture(t.id);
        GlStateManager.color(b, b, b, alpha);
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buf = tess.getBuffer();
        buf.begin(7, DefaultVertexFormats.POSITION_TEX);
        buf.pos(0.0, h, 0.0).tex(u0, v1).endVertex();
        buf.pos(w, h, 0.0).tex(u1, v1).endVertex();
        buf.pos(w, 0.0, 0.0).tex(u1, v0).endVertex();
        buf.pos(0.0, 0.0, 0.0).tex(u0, v0).endVertex();
        tess.draw();
    }

    void dispose() {
        if (cur != null) {
            cur.delete();
            cur = null;
        }
        if (next != null) {
            next.delete();
            next = null;
        }
        if (pending != null) {
            pending.cancel(true);
            pending = null;
        }
        fading = false;
        loadedKey = "";
    }
}
