package net.Utilis.client.background;

import net.Utilis.UtilisLog;
import net.Utilis.client.UtilisConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.glu.Project;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * Cube-map panorama, drawn with a single pass: six textured quads at full resolution.
 * <p>
 * Vanilla renders the cube 64 times into a 256x256 viewport, copies it, blurs it with 8 more passes and
 * finally stretches the result over the screen. Here the cube is drawn once per frame straight into the
 * framebuffer, and blur is a texture LOD bias on mipmapped textures (no extra passes at all).
 */
final class PanoramaRenderer {

    private static final int CAP = 2048;
    private static final String[] EXT = {".png", ".jpg", ".jpeg"};

    private GlTexture[] faces;
    private String loadedKey = "";
    private int appliedBlur = -1;

    // Camera state. Everything is accumulated frame by frame (angle += speed * dt) instead of computed from the total
    // time, so changing a setting while the menu is open never makes the picture jump.
    private final java.util.Random random = new java.util.Random();
    private float lastAnim = -1.0f;
    private long lastNanos;
    private float yawDeg;        // SPIN / STILL: current heading
    private float swayPhase;     // SWAY
    private float driftT;        // DRIFT: its own slow clock
    private float pitchPhase;
    private float rollPhase;
    private float breathePhase;
    private float mouseYaw;      // smoothed mouse offset, degrees
    private float mousePitch;

    boolean isLoaded(String key) {
        return faces != null && key.equals(loadedKey);
    }

    /** Decoding threads for the six faces (daemon threads, created on demand and discarded when idle). */
    private static final ExecutorService POOL = new ThreadPoolExecutor(0, 6, 5L, TimeUnit.SECONDS,
            new SynchronousQueue<Runnable>(), new ThreadFactory() {
                private int n;

                @Override
                public synchronized Thread newThread(Runnable r) {
                    Thread t = new Thread(r, "Utilis panorama loader " + (++n));
                    t.setDaemon(true);
                    return t;
                }
            }, new ThreadPoolExecutor.CallerRunsPolicy());

    /**
     * Loads six faces from a folder, or the active resource pack's vanilla panorama when {@code dir} is null.
     * The faces of a folder are decoded and converted in parallel; only the OpenGL upload runs on this thread.
     */
    void load(String key, final File dir) throws IOException {
        dispose();
        long t0 = System.nanoTime();
        GlTexture.Pixels[] px = new GlTexture.Pixels[6];
        final int max = Math.min(GL11.glGetInteger(GL11.GL_MAX_TEXTURE_SIZE), CAP); // OpenGL: render thread only
        if (dir == null) {
            for (int i = 0; i < 6; i++) {
                px[i] = GlTexture.prepare(BackgroundProgram.limit(readVanilla(i), CAP));
            }
        } else {
            @SuppressWarnings("unchecked")
            Future<GlTexture.Pixels>[] jobs = new Future[6];
            for (int i = 0; i < 6; i++) {
                final int face = i;
                jobs[i] = POOL.submit(new Callable<GlTexture.Pixels>() {
                    @Override
                    public GlTexture.Pixels call() throws Exception {
                        return GlTexture.prepare(BackgroundProgram.limitTo(readFile(dir, face), max));
                    }
                });
            }
            for (int i = 0; i < 6; i++) {
                try {
                    px[i] = jobs[i].get();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IOException("Interrupted while loading the panorama");
                } catch (ExecutionException e) {
                    Throwable c = e.getCause();
                    throw c instanceof IOException ? (IOException) c : new IOException(String.valueOf(c), c);
                }
            }
        }
        UtilisLog.perf("Panorama '" + key.split("\\|")[0] + "': 6 faces decoded and converted", t0);
        GlTexture[] t = new GlTexture[6];
        for (int i = 0; i < 6; i++) {
            t[i] = GlTexture.create(px[i], true);
            px[i] = null;
        }
        faces = t;
        resetCamera();
        UtilisLog.perf("Panorama loaded in total", t0);
        loadedKey = key;
        appliedBlur = -1;
    }

    private static BufferedImage readVanilla(int i) throws IOException {
        InputStream in = Minecraft.getMinecraft().getResourceManager()
                .getResource(new ResourceLocation("textures/gui/title/background/panorama_" + i + ".png"))
                .getInputStream();
        try {
            return check(ImageIO.read(in), "panorama_" + i + ".png");
        } finally {
            in.close();
        }
    }

    /** The file panorama_{i}.png/.jpg/.jpeg inside {@code dir}, or null. */
    static File find(File dir, int i) {
        File[] all = dir.listFiles();
        if (all != null) {
            for (File f : all) {
                String n = f.getName().toLowerCase();
                for (String e : EXT) {
                    if (n.equals("panorama_" + i + e) && f.isFile()) {
                        return f;
                    }
                }
            }
        }
        return null;
    }

    /** True when all six faces exist in the folder. */
    static boolean hasAllFaces(File dir) {
        for (int i = 0; i < 6; i++) {
            if (find(dir, i) == null) {
                return false;
            }
        }
        return true;
    }

    private static BufferedImage readFile(File dir, int i) throws IOException {
        File f = find(dir, i);
        if (f == null) {
            throw new IOException("Missing panorama_" + i + ".png/.jpg in " + dir);
        }
        return check(ImageIO.read(f), f.getName());
    }

    private static BufferedImage check(BufferedImage img, String name) throws IOException {
        if (img == null) {
            throw new IOException("Unsupported or corrupt image: " + name);
        }
        return img;
    }

    /** Starts the camera from its first position, or from a random one when "random start" is on. */
    private void resetCamera() {
        boolean r = UtilisConfig.INSTANCE.panoRandomStart;
        lastAnim = -1.0f;
        lastNanos = 0L;
        yawDeg = r ? random.nextFloat() * 360.0f : 0.0f;
        swayPhase = r ? random.nextFloat() * 6.2831855f : 0.0f;
        driftT = r ? random.nextFloat() * 10000.0f : 0.0f;
        pitchPhase = r ? random.nextFloat() * 6.2831855f : 0.0f;
        rollPhase = r ? random.nextFloat() * 6.2831855f : 0.0f;
        breathePhase = 0.0f;
        mouseYaw = 0.0f;
        mousePitch = 0.0f;
    }

    private static float wave(float phase) {
        return (float) Math.sin(phase);
    }

    void render(Minecraft mc, float animTime, float zoom, int blur, float brightness) {
        if (faces == null) {
            return;
        }
        if (blur != appliedBlur) {
            appliedBlur = blur;
            float bias = blur / 100.0f * 5.0f; // up to 32x downsampling
            for (GlTexture t : faces) {
                t.setLodBias(bias);
            }
        }
        float aspect = mc.displayHeight == 0 ? 1.0f : (float) mc.displayWidth / mc.displayHeight;
        UtilisConfig c = UtilisConfig.INSTANCE;
        // dt in animation time (already scaled by the speed setting) and in real time (for the mouse smoothing)
        long nowN = System.nanoTime();
        float realDt = lastNanos == 0L ? 0.0f : Math.min((nowN - lastNanos) / 1.0e9f, 0.1f);
        lastNanos = nowN;
        float dt = lastAnim < 0.0f ? 0.0f : Math.min(Math.max(animTime - lastAnim, 0.0f), 0.1f);
        lastAnim = animTime;
        final float tau = 6.2831855f;

        float yaw;
        float pitch;
        pitchPhase += dt * tau / c.panoPitchPeriod;
        switch (c.panoMotion) {
            case SWAY:
                swayPhase += dt * tau / c.panoSwayPeriod;
                yaw = c.panoSwayRange * wave(swayPhase);
                pitch = c.panoPitchBase + c.panoPitchRange * wave(pitchPhase);
                break;
            case DRIFT:
                driftT += dt * c.panoDriftSpeed / 100.0f;
                yaw = c.panoDriftRange * (0.55f * wave(0.1370f * driftT + 0.4f) + 0.30f * wave(0.0531f * driftT + 1.9f)
                        + 0.15f * wave(0.0233f * driftT + 4.1f));
                pitch = c.panoPitchBase + c.panoPitchRange * (0.6f * wave(0.0917f * driftT + 2.2f)
                        + 0.4f * wave(0.0389f * driftT + 0.7f));
                break;
            case STILL:
                yaw = yawDeg;
                pitch = c.panoPitchBase + c.panoPitchRange * wave(pitchPhase);
                break;
            case SPIN:
            default:
                yawDeg += c.panoYawSpeed * 0.1f * dt;
                yaw = yawDeg;
                pitch = c.panoPitchBase + c.panoPitchRange * wave(pitchPhase);
                break;
        }

        // Mouse parallax: the view leans towards the cursor (negative strength = the other way), smoothed.
        float strength = c.panoMouse / 100.0f;
        float mx = mc.displayWidth == 0 ? 0.0f : (float) org.lwjgl.input.Mouse.getX() / mc.displayWidth * 2.0f - 1.0f;
        float my = mc.displayHeight == 0 ? 0.0f : (float) org.lwjgl.input.Mouse.getY() / mc.displayHeight * 2.0f - 1.0f;
        float smooth = 1.0f - (float) Math.exp(-realDt * 5.0f);
        mouseYaw += (strength * 20.0f * Math.max(-1.0f, Math.min(1.0f, mx)) - mouseYaw) * smooth;
        mousePitch += (strength * 12.0f * Math.max(-1.0f, Math.min(1.0f, -my)) - mousePitch) * smooth;
        yaw += mouseYaw;
        pitch = Math.max(-89.0f, Math.min(89.0f, pitch + mousePitch));

        rollPhase += dt * tau / (c.panoPitchPeriod * 0.73f);
        float roll = c.panoRoll * wave(rollPhase);
        breathePhase += dt * tau / 16.0f;
        float z = zoom * (1.0f + c.panoBreathe / 100.0f * wave(breathePhase));
        float fov = (float) Math.toDegrees(2.0 * Math.atan(Math.tan(Math.toRadians(42.5)) / z));

        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        Project.gluPerspective(fov, aspect, 0.05f, 10.0f);
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        GlStateManager.rotate(180.0f, 1.0f, 0.0f, 0.0f);
        // Vanilla also rolls the scene by 90 degrees here and undoes it when it stretches the 256x256 copy onto the
        // screen. We draw straight to the screen, so the roll (and its compensation) is simply left out.
        GlStateManager.disableBlend();
        GlStateManager.disableAlpha();
        GlStateManager.disableCull();
        GlStateManager.disableDepth();
        GlStateManager.depthMask(false);
        GlStateManager.disableLighting();
        GlStateManager.color(brightness, brightness, brightness, 1.0f);

        GlStateManager.rotate(roll, 0.0f, 0.0f, 1.0f);
        GlStateManager.rotate(pitch, 1.0f, 0.0f, 0.0f);
        GlStateManager.rotate(-yaw, 0.0f, 1.0f, 0.0f);
        Tessellator tess = Tessellator.getInstance();
        for (int k = 0; k < 6; k++) {
            GlStateManager.pushMatrix();
            switch (k) {
                case 1: GlStateManager.rotate(90.0f, 0.0f, 1.0f, 0.0f); break;
                case 2: GlStateManager.rotate(180.0f, 0.0f, 1.0f, 0.0f); break;
                case 3: GlStateManager.rotate(-90.0f, 0.0f, 1.0f, 0.0f); break;
                case 4: GlStateManager.rotate(90.0f, 1.0f, 0.0f, 0.0f); break;
                case 5: GlStateManager.rotate(-90.0f, 1.0f, 0.0f, 0.0f); break;
                default: break;
            }
            GlStateManager.bindTexture(faces[k].id);
            BufferBuilder b = tess.getBuffer();
            b.begin(7, DefaultVertexFormats.POSITION_TEX);
            b.pos(-1.0, -1.0, 1.0).tex(0.0, 0.0).endVertex();
            b.pos(-1.0, 1.0, 1.0).tex(0.0, 1.0).endVertex();
            b.pos(1.0, 1.0, 1.0).tex(1.0, 1.0).endVertex();
            b.pos(1.0, -1.0, 1.0).tex(1.0, 0.0).endVertex();
            tess.draw();
            GlStateManager.popMatrix();
        }

        GlStateManager.popMatrix();
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.popMatrix();
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
        GlStateManager.depthMask(true);
        GlStateManager.enableDepth();
        GlStateManager.enableCull();
        GlStateManager.enableBlend();
    }

    void dispose() {
        if (faces != null) {
            for (GlTexture t : faces) {
                if (t != null) {
                    t.delete();
                }
            }
            faces = null;
        }
        loadedKey = "";
    }
}
