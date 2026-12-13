package net.Utilis.client.background;

import net.Utilis.UtilisLog;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.TextureUtil;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GLContext;

import java.awt.image.BufferedImage;
import java.nio.IntBuffer;

/**
 * A plain OpenGL texture created from an image. Unlike DynamicTexture it does not keep a CPU copy of the pixels.
 * <p>
 * Loading is split in two: {@link #prepare(BufferedImage)} converts the pixels to a native buffer and can run on any
 * thread; {@link #create(Pixels, boolean)} only calls OpenGL and must run on the render thread.
 */
final class GlTexture {

    /** Pixels converted to the layout OpenGL wants (BGRA, 8 bits each), ready to upload. */
    static final class Pixels {
        final IntBuffer data;
        final int width;
        final int height;

        private Pixels(IntBuffer data, int width, int height) {
            this.data = data;
            this.width = width;
            this.height = height;
        }
    }

    final int id;
    final int width;
    final int height;
    final boolean mipmapped;

    private GlTexture(int id, int width, int height, boolean mipmapped) {
        this.id = id;
        this.width = width;
        this.height = height;
        this.mipmapped = mipmapped;
    }

    /** Converts the image row by row into a direct buffer (no large temporary arrays). Safe on any thread. */
    static Pixels prepare(BufferedImage img) {
        int w = img.getWidth();
        int h = img.getHeight();
        IntBuffer buf = BufferUtils.createIntBuffer(w * h);
        int[] row = new int[w];
        for (int y = 0; y < h; y++) {
            img.getRGB(0, y, w, 1, row, 0, w); // ARGB, same byte order OpenGL reads as BGRA / 8_8_8_8_REV
            buf.put(row);
        }
        buf.flip();
        return new Pixels(buf, w, h);
    }

    static GlTexture create(BufferedImage img, boolean mip) {
        return create(prepare(img), mip);
    }

    /** Uploads the pixels; with {@code mip} the mipmap chain is generated when the GPU supports it. */
    static GlTexture create(Pixels px, boolean mip) {
        long t0 = System.nanoTime();
        int id = TextureUtil.glGenTextures();
        GlStateManager.bindTexture(id);
        GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, px.width, px.height, 0, GL12.GL_BGRA,
                GL12.GL_UNSIGNED_INT_8_8_8_8_REV, px.data);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 1000);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LOD, 1000);
        boolean m = mip && GLContext.getCapabilities().OpenGL30;
        if (m) {
            GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
        }
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER,
                m ? GL11.GL_LINEAR_MIPMAP_LINEAR : GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        UtilisLog.perf("Texture " + px.width + "x" + px.height + (m ? " (mipmapped)" : "") + " uploaded to the GPU", t0);
        return new GlTexture(id, px.width, px.height, m);
    }

    /** Positive bias = blurrier (only has an effect on mipmapped textures). */
    void setLodBias(float bias) {
        if (mipmapped) {
            GlStateManager.bindTexture(id);
            GL11.glTexParameterf(GL11.GL_TEXTURE_2D, GL14.GL_TEXTURE_LOD_BIAS, bias);
        }
    }

    void delete() {
        TextureUtil.deleteTexture(id);
    }
}
