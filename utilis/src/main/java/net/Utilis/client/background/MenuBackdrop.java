package net.Utilis.client.background;

import net.Utilis.UtilisLog;
import net.Utilis.client.UtilisConfig;
import net.Utilis.client.hud.HudHider;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

/**
 * Renders the main menu background once per frame into an offscreen buffer while a screen without a world is open.
 * The dirt draws of that screen are then filled from this buffer (in screen space, like the shaders), so lists and
 * every other dirt panel show the same picture.
 */
public final class MenuBackdrop {

    public static final MenuBackdrop INSTANCE = new MenuBackdrop();

    private final UtilisConfig cfg = UtilisConfig.INSTANCE;
    private Framebuffer fbo;
    private ShaderProgram blit;
    private boolean failed;
    private int tex = -1;

    private MenuBackdrop() {
    }

    void invalidate() {
        tex = -1;
    }

    /** True when a backdrop was rendered for the current frame. */
    public boolean isActive() {
        return tex > 0;
    }

    void prepare(Minecraft mc, GuiScreen screen) {
        tex = -1;
        if (failed || !cfg.useMenuBackground || screen instanceof GuiMainMenu || !OpenGlHelper.isFramebufferEnabled()) {
            return;
        }
        Framebuffer main = mc.getFramebuffer();
        try {
            if (fbo == null || fbo.framebufferWidth != main.framebufferWidth
                    || fbo.framebufferHeight != main.framebufferHeight) {
                if (fbo != null) {
                    fbo.deleteFramebuffer();
                }
                long t0 = System.nanoTime();
                fbo = new Framebuffer(main.framebufferWidth, main.framebufferHeight, false);
                UtilisLog.perf("Backdrop framebuffer created (" + main.framebufferWidth + "x" + main.framebufferHeight + ")", t0);
            }
            fbo.framebufferClear();
            fbo.bindFramebuffer(true);
            boolean drawn = MainMenuRenderer.INSTANCE.renderBackdrop();
            main.bindFramebuffer(true);
            HudHider.restoreState();
            if (drawn) {
                tex = fbo.framebufferTexture;
            }
        } catch (Throwable t) {
            failed = true;
            GL20.glUseProgram(0);
            main.bindFramebuffer(true);
            UtilisLog.error("Main menu background behind other GUIs failed; the normal GUI background is used instead.", t);
        }
    }

    /** Activates the blit program with the backdrop texture; false when there is no backdrop this frame. */
    boolean bindBlit(int width, int height, float brightness) {
        if (tex <= 0) {
            return false;
        }
        try {
            if (blit == null) {
                blit = ShaderProgram.compile("utilis:backdrop", ShaderSources.VERTEX, ShaderSources.BLIT_FRAGMENT);
            }
            blit.use();
            blit.f2("u_resolution", width, height);
            blit.f1("utilis_brightness", brightness);
            blit.i1("u_image", 0);
            GlStateManager.bindTexture(tex);
            GL11.glGetError();
            return true;
        } catch (Throwable t) {
            failed = true;
            tex = -1;
            GL20.glUseProgram(0);
            UtilisLog.error("Main menu background behind other GUIs failed; the normal GUI background is used instead.", t);
            return false;
        }
    }
}
