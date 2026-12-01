package net.Utilis.client.background;

import net.Utilis.UtilisLog;
import net.Utilis.client.UtilisConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiScreenBook;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

/**
 * Copy of the frame (world, blur) taken just before a screen draws itself, used for "Transparent GUIs In World".
 * <p>
 * Vanilla lists (Controls, Statistics, Language...) draw their rows first and then cover the parts that stick out above
 * and below the list with dirt-textured bars. Making every dirt draw invisible would show those overflowing rows. So
 * instead of skipping the dirt draws, they are filled with this snapshot: the covered area shows exactly what was
 * behind the screen, which looks transparent but still hides the overflow.
 */
final class WorldSnapshot {

    static final WorldSnapshot INSTANCE = new WorldSnapshot();

    private final UtilisConfig cfg = UtilisConfig.INSTANCE;
    private Framebuffer fbo;
    private ShaderProgram blit;
    private int tex = -1;
    private boolean failed;

    private WorldSnapshot() {
    }

    /** Forget the snapshot of the previous frame. */
    void invalidate() {
        tex = -1;
    }

    /**
     * Copies the current frame, every frame while a screen is open. A screen cannot be asked in advance whether it will
     * draw dirt (Statistics, for one, shows a plain gradient while its data downloads and the list afterwards), so the
     * copy is not skipped; it is a single GPU-side texture copy.
     */
    void capture(Minecraft mc, GuiScreen screen) {
        tex = -1;
        if (failed || !cfg.worldTransparent || screen == null || mc.world == null || !OpenGlHelper.isFramebufferEnabled()
                || screen instanceof GuiContainer || screen instanceof GuiChat || screen instanceof GuiScreenBook) {
            return;
        }
        try {
            Framebuffer main = mc.getFramebuffer();
            int w = main.framebufferWidth;
            int h = main.framebufferHeight;
            if (fbo == null || fbo.framebufferWidth != w || fbo.framebufferHeight != h) {
                long t0 = System.nanoTime();
                if (fbo != null) {
                    fbo.deleteFramebuffer();
                }
                fbo = new Framebuffer(w, h, false);
                fbo.setFramebufferFilter(GL11.GL_NEAREST);
                UtilisLog.perf("Transparent-GUI snapshot buffer created (" + w + "x" + h + ")", t0);
            }
            main.bindFramebuffer(false);
            GlStateManager.bindTexture(fbo.framebufferTexture);
            GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, w, h);
            tex = fbo.framebufferTexture;
        } catch (Throwable t) {
            failed = true;
            tex = -1;
            UtilisLog.error("Snapshot for transparent GUIs failed; they fall back to skipping the background draw.", t);
        }
    }

    /** Activates the program that paints the snapshot over a dirt draw; false when there is no snapshot this frame. */
    boolean bind(int width, int height, float listDim) {
        if (tex <= 0) {
            return false;
        }
        try {
            if (blit == null) {
                blit = ShaderProgram.compile("utilis:snapshot", ShaderSources.VERTEX, ShaderSources.SNAPSHOT_FRAGMENT);
            }
            blit.use();
            blit.f2("u_resolution", width, height);
            blit.f1("u_listDim", listDim);
            blit.i1("u_image", 0);
            GlStateManager.bindTexture(tex);
            GL11.glGetError();
            return true;
        } catch (Throwable t) {
            failed = true;
            tex = -1;
            GL20.glUseProgram(0);
            UtilisLog.error("Snapshot for transparent GUIs failed; they fall back to skipping the background draw.", t);
            return false;
        }
    }
}
