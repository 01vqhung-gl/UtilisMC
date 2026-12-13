package net.Utilis.client.background;

import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import net.Utilis.UtilisLog;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Map;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** One loaded background: either a GLSL fragment shader or a static image drawn by a built-in shader. */
final class BackgroundProgram {

    static final Set<String> SHADER_EXT = new HashSet<String>(Arrays.asList("fsh", "frag", "glsl"));
    static final Set<String> IMAGE_EXT = new HashSet<String>(Arrays.asList("png", "jpg", "jpeg", "bmp", "gif"));

    private static final Set<String> PROVIDED = new HashSet<String>(Arrays.asList(
            "u_time", "u_resolution", "u_mouse", "u_texture", "u_image", "u_imageSize",
            "iResolution", "iTime", "iTimeDelta", "iFrame", "iMouse",
            "time", "resolution", "mouse", "utilis_brightness", "utilis_zoom", "utilis_viewport"));
    private static final String PROVIDED_TEXT =
            "u_time, u_resolution, u_mouse, u_texture | iResolution, iTime, iTimeDelta, iFrame, iMouse | time, resolution, mouse";

    private final ShaderProgram program;
    private final GlTexture image; // null for shaders
    private final int imageW;
    private final int imageH;
    final String description;

    private BackgroundProgram(ShaderProgram program, GlTexture image, int w, int h, String description) {
        this.program = program;
        this.image = image;
        this.imageW = w;
        this.imageH = h;
        this.description = description;
    }

    static String extension(File f) {
        String n = f.getName();
        int dot = n.lastIndexOf('.');
        return dot < 0 ? "" : n.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    static boolean isSupported(File f) {
        String e = extension(f);
        return f.isFile() && !f.getName().startsWith(".") && (SHADER_EXT.contains(e) || IMAGE_EXT.contains(e));
    }

    static BackgroundProgram load(File file) throws Exception {
        String ext = extension(file);
        if (IMAGE_EXT.contains(ext)) {
            long t0 = System.nanoTime();
            BufferedImage img = ImageIO.read(file);
            if (img == null) {
                throw new IOException("Unsupported or corrupt image: " + file.getName());
            }
            UtilisLog.perf("Image '" + file.getName() + "' decoded (" + img.getWidth() + "x" + img.getHeight() + ")", t0);
            t0 = System.nanoTime();
            img = limit(img, 4096);
            UtilisLog.perf("Image '" + file.getName() + "' resized/limited", t0);
            ShaderProgram sp = ShaderProgram.compile("utilis:image", ShaderSources.VERTEX, ShaderSources.IMAGE_FRAGMENT);
            GlTexture tex = GlTexture.create(img, false);
            return new BackgroundProgram(sp, tex, img.getWidth(), img.getHeight(),
                    "image " + img.getWidth() + "x" + img.getHeight());
        }
        String src = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
        boolean toy = ShaderSources.isShadertoy(src);
        ShaderProgram sp;
        boolean zoomOk = true;
        try {
            sp = ShaderProgram.compile(file.getName(), ShaderSources.VERTEX, ShaderSources.buildFragment(src, true));
        } catch (ShaderProgram.ShaderException withZoom) {
            if (toy) {
                throw withZoom;
            }
            // Retry without the zoom macro; if that works the shader is fine and only zoom is unavailable.
            sp = ShaderProgram.compile(file.getName(), ShaderSources.VERTEX, ShaderSources.buildFragment(src, false));
            zoomOk = false;
            UtilisLog.warn("{}: zoom is not available for this shader (compiling with zoom support failed: {}). "
                    + "Zoom is ignored for this file.", file.getName(), withZoom.getMessage());
        }
        checkUniforms(file.getName(), sp);
        return new BackgroundProgram(sp, null, 0, 0,
                (toy ? "Shadertoy-style shader" : "GLSL shader") + (zoomOk ? "" : ", zoom unavailable"));
    }

    /** Warns about uniforms the shader uses that Utilis cannot fill; they would silently stay 0 (often a black screen). */
    private static void checkUniforms(String name, ShaderProgram sp) {
        for (Map.Entry<String, Integer> e : sp.uniformTypes().entrySet()) {
            String u = e.getKey();
            int t = e.getValue();
            if (u.startsWith("gl_")) {
                continue;
            }
            if (!PROVIDED.contains(u)) {
                if (u.startsWith("iChannel") || t == 0x8B5E) {
                    UtilisLog.warn("{}: texture input '{}' ({}) is not supported and will read black.",
                            name, u, ShaderProgram.typeName(t));
                } else {
                    UtilisLog.warn("{}: uniform '{}' ({}) is not provided by Utilis and stays 0. Provided: {}",
                            name, u, ShaderProgram.typeName(t), PROVIDED_TEXT);
                }
            } else if (!ShaderProgram.isSupportedType(t)) {
                UtilisLog.warn("{}: uniform '{}' has type {} which Utilis cannot fill.", name, u, ShaderProgram.typeName(t));
            }
        }
    }

    static BufferedImage limit(BufferedImage src, int cap) {
        return limitTo(src, Math.min(GL11.glGetInteger(GL11.GL_MAX_TEXTURE_SIZE), cap));
    }

    /** Pure Java (no OpenGL): safe on any thread. */
    static BufferedImage limitTo(BufferedImage src, int max) {
        int w = src.getWidth();
        int h = src.getHeight();
        if (w <= max && h <= max) {
            return src;
        }
        double s = Math.min((double) max / w, (double) max / h);
        int nw = Math.max(1, (int) Math.round(w * s));
        int nh = Math.max(1, (int) Math.round(h * s));
        BufferedImage out = new BufferedImage(nw, nh, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(src, 0, 0, nw, nh, null);
        g.dispose();
        return out;
    }

    /** Activates the program and sets all uniforms. Called right after vanilla bound the dirt texture. */
    void bind(int width, int height, float time, float delta, int frame, int mouseX, int mouseY, float brightness, float zoom) {
        program.use();
        program.f1("utilis_brightness", brightness);
        program.f1("utilis_zoom", zoom);
        program.f2("utilis_viewport", width, height);
        program.f2("u_resolution", width, height);
        program.f1("u_time", time);
        program.f2("u_mouse", mouseX, mouseY);
        program.i1("u_texture", 0);
        program.i1("u_image", 0);
        program.f2("u_imageSize", imageW, imageH);
        program.f3("iResolution", width, height, 1.0f);
        program.f1("iTime", time);
        program.f1("iTimeDelta", delta);
        program.i1("iFrame", frame);
        program.f4("iMouse", mouseX, mouseY, 0.0f, 0.0f);
        // GLSL Sandbox / Book of Shaders names; "mouse" is normalised to 0..1 there.
        program.f1("time", time);
        program.f2("resolution", width, height);
        program.f2("mouse", width > 0 ? (float) mouseX / width : 0.0f, height > 0 ? (float) mouseY / height : 0.0f);
        if (image != null) {
            GlStateManager.bindTexture(image.id);
        }
        GL11.glGetError(); // swallow harmless uniform type mismatches from user shaders
    }

    void dispose() {
        program.dispose();
        if (image != null) {
            image.delete();
        }
    }
}
