package net.Utilis.client.background;

import net.Utilis.UtilisLog;
import net.Utilis.client.UtilisConfig;
import net.Utilis.client.hud.HudHider;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiScreenBook;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.shader.Framebuffer;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL20;

/**
 * Dual-filter Kawase blur of the frame behind a screen opened in a world.
 * <p>
 * The frame (world and HUD) is downsampled through a chain of framebuffers, each half the size of the previous one,
 * and then upsampled back up the same chain; the last upsample is blended over the main framebuffer. Index 0 of the
 * chain is the main framebuffer itself (full size, 1), indices 1..5 are owned by this class (1/2, 1/4, 1/8, 1/16, 1/32).
 * The blur radius grows smoothly with the setting: more levels and a larger tap offset. A fade multiplies the blend
 * factor so the blur fades in when a screen opens and out when it closes.
 */
final class WorldBlur {

    static final WorldBlur INSTANCE = new WorldBlur();

    private static final int MAX_LEVELS = 5;

    private final UtilisConfig cfg = UtilisConfig.INSTANCE;
    private final Framebuffer[] chain = new Framebuffer[MAX_LEVELS + 1]; // [0] unused: the main framebuffer is level 0
    private int baseW = -1;
    private int baseH = -1;
    private ShaderProgram down;
    private ShaderProgram up;
    private boolean failed;

    private float fade;       // 0..1, how visible the blur currently is
    private boolean chatSkipped; // the HUD overlay left the chat out this frame (see deferChat)
    private boolean hudScreen; // the screen driving the fade: true = inventory/chest/chat (HUD blur settings)
    private long lastNanos;

    private WorldBlur() {
    }

    /** Inventories, chests and chat use the HUD blur settings; other screens (except books) use the world blur ones. */
    private static boolean isHudScreen(GuiScreen s) {
        return s instanceof GuiContainer || s instanceof GuiChat;
    }

    private static boolean eligible(GuiScreen s) {
        return s != null && !(s instanceof GuiScreenBook);
    }

    private int percent() {
        return hudScreen ? cfg.hudBlur : cfg.worldBlur;
    }

    private int fadeMs() {
        return hudScreen ? cfg.hudBlurFadeMs : cfg.worldBlurFadeMs;
    }

    /** Called before a screen opened in a world draws itself. */
    void onScreen(Minecraft mc, GuiScreen screen) {
        hudScreen = isHudScreen(screen);
        boolean want = !failed && percent() > 0 && eligible(screen) && OpenGlHelper.isFramebufferEnabled();
        if (!want) {
            fade = 0.0f;
            lastNanos = 0L;
            return;
        }
        step(1.0f);
        if (fade > 0.0f) {
            render(mc);
        }
    }

    /** Called at the end of every frame: fades the blur out after the screen has closed. */
    void afterFrame(Minecraft mc) {
        boolean skipped = chatSkipped; // the overlay left the chat out this frame, it is drawn here (no screen open)
        chatSkipped = false;
        afterFrameBlur(mc);
        if (skipped && mc.currentScreen == null) {
            drawDeferredChat(mc, true);
        }
    }

    private void afterFrameBlur(Minecraft mc) {
        if (mc.currentScreen != null) {
            return; // a screen is open: onScreen() drives the fade (and its timer) on its own
        }
        if (fade <= 0.0f) {
            lastNanos = 0L;
            return;
        }
        if (failed || mc.world == null || percent() <= 0) {
            fade = 0.0f;
            lastNanos = 0L;
            return;
        }
        step(0.0f);
        if (fade > 0.0f) {
            render(mc);
        } else {
            lastNanos = 0L;
        }
    }

    /**
     * True while the chat must be drawn after the blur instead of with the HUD overlay: the HUD blur is on and either a
     * container / chat screen is open or the blur is still fading out after one closed.
     */
    boolean deferChat(Minecraft mc) {
        if (failed || cfg.hudBlur <= 0 || mc.world == null || !OpenGlHelper.isFramebufferEnabled()) {
            return false;
        }
        GuiScreen s = mc.currentScreen;
        boolean defer = s != null ? isHudScreen(s) : (hudScreen && fade > 0.0f);
        if (defer) {
            chatSkipped = true;
        }
        return defer;
    }

    /** Draws the chat the way the overlay would have, on top of the blurred frame. Call right after the blur. */
    void drawDeferredChat(Minecraft mc, boolean force) {
        if (!force && !deferChat(mc)) {
            return;
        }
        UtilisConfig c = cfg;
        boolean wanted = mc.currentScreen != null
                ? !(c.hudHideWithGui && mc.gameSettings.hideGUI && !c.hudKeepChat)
                : !mc.gameSettings.hideGUI;
        if (!wanted) {
            return;
        }
        if (mc.currentScreen == null) {
            mc.entityRenderer.setupOverlayRendering(); // normally set up before the screen / overlay is drawn
        }
        HudHider.drawChat(mc, new net.minecraft.client.gui.ScaledResolution(mc));
        HudHider.restoreState();
    }

    private void step(float target) {
        long n = System.nanoTime();
        float dt = lastNanos == 0L ? 0.0f : Math.min((n - lastNanos) / 1.0e9f, 0.1f);
        lastNanos = n;
        int ms = fadeMs();
        if (ms <= 0) {
            fade = target;
            return;
        }
        float d = dt * 1000.0f / ms;
        fade = target > fade ? Math.min(target, fade + d) : Math.max(target, fade - d);
    }

    private void render(Minecraft mc) {
        Framebuffer main = mc.getFramebuffer();
        int oldFilter = main.framebufferFilter;
        try {
            if (down == null) {
                down = ShaderProgram.compile("utilis:kawase-down", ShaderSources.VERTEX, ShaderSources.DOWNSAMPLE_FRAGMENT);
                up = ShaderProgram.compile("utilis:kawase-up", ShaderSources.VERTEX, ShaderSources.UPSAMPLE_FRAGMENT);
            }
            ensure(main);

            // Setting 0..100 -> t in 0..MAX_LEVELS. Levels = ceil(t); the tap offset runs 1..2 inside each level, which is
            // continuous with the next level (one more level at offset 1 is as wide as the current one at offset 2).
            float t = percent() / 100.0f * MAX_LEVELS;
            int levels = Math.min(MAX_LEVELS, Math.max(1, (int) Math.ceil(t)));
            float offset = 1.0f + (t - (levels - 1));
            if (offset > 2.0f) {
                offset = 2.0f;
            }
            float eased = fade * fade * (3.0f - 2.0f * fade);
            float mix = Math.min(1.0f, t) * eased;

            main.setFramebufferFilter(GL11.GL_LINEAR); // the Kawase taps rely on bilinear filtering
            GlStateManager.disableDepth();
            GlStateManager.disableAlpha();
            GlStateManager.disableLighting();
            GlStateManager.enableTexture2D();
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);

            // Downsample: main -> 1/2 -> 1/4 ... -> 1/2^levels
            down.use();
            down.i1("u_image", 0);
            int srcTex = main.framebufferTexture;
            for (int i = 1; i <= levels; i++) {
                Framebuffer dst = chain[i];
                down.f2("u_halfPixel", 0.5f / dst.framebufferWidth, 0.5f / dst.framebufferHeight);
                down.f1("u_offset", offset);
                pass(srcTex, dst, false);
                srcTex = dst.framebufferTexture;
            }

            // Upsample: 1/2^levels -> ... -> 1/2
            up.use();
            up.i1("u_image", 0);
            up.f1("u_alpha", 1.0f);
            for (int i = levels; i >= 2; i--) {
                Framebuffer src = chain[i];
                up.f2("u_halfPixel", 0.5f / src.framebufferWidth, 0.5f / src.framebufferHeight);
                up.f1("u_offset", offset);
                pass(src.framebufferTexture, chain[i - 1], false);
            }

            // Last upsample goes straight over the main framebuffer, blended by the fade.
            Framebuffer first = chain[1];
            up.f2("u_halfPixel", 0.5f / first.framebufferWidth, 0.5f / first.framebufferHeight);
            up.f1("u_offset", offset);
            up.f1("u_alpha", mix);
            pass(first.framebufferTexture, main, true);

            GL20.glUseProgram(0);
            main.setFramebufferFilter(oldFilter);
            main.bindFramebuffer(true);
            HudHider.restoreState();
        } catch (Throwable t) {
            failed = true;
            GL20.glUseProgram(0);
            main.setFramebufferFilter(oldFilter);
            main.bindFramebuffer(true);
            UtilisLog.error("World blur failed and was turned off for this session.", t);
        }
    }

    /** (Re)creates the chain when the window size changed. */
    private void ensure(Framebuffer main) {
        int w = main.framebufferWidth;
        int h = main.framebufferHeight;
        if (w == baseW && h == baseH && chain[1] != null) {
            return;
        }
        long t0 = System.nanoTime();
        for (int i = 1; i <= MAX_LEVELS; i++) {
            if (chain[i] != null) {
                chain[i].deleteFramebuffer();
            }
            Framebuffer f = new Framebuffer(Math.max(1, w >> i), Math.max(1, h >> i), false);
            f.setFramebufferFilter(GL11.GL_LINEAR);
            GlStateManager.bindTexture(f.framebufferTexture);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            chain[i] = f;
        }
        baseW = w;
        baseH = h;
        UtilisLog.perf("Blur framebuffer chain created (" + w + "x" + h + ", " + MAX_LEVELS + " levels)", t0);
        // The main framebuffer is sampled too; make sure its edges clamp instead of fading to black.
        Minecraft mc = Minecraft.getMinecraft();
        GlStateManager.bindTexture(mc.getFramebuffer().framebufferTexture);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
    }

    private void pass(int srcTexture, Framebuffer dst, boolean blend) {
        dst.bindFramebuffer(true);
        if (blend) {
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                    GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ZERO,
                    GlStateManager.DestFactor.ONE);
        } else {
            GlStateManager.disableBlend();
        }
        GlStateManager.bindTexture(srcTexture);
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        GlStateManager.ortho(0.0, 1.0, 0.0, 1.0, -1.0, 1.0);
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buf = tess.getBuffer();
        buf.begin(7, DefaultVertexFormats.POSITION_TEX_COLOR);
        buf.pos(0.0, 0.0, 0.0).tex(0.0, 0.0).color(255, 255, 255, 255).endVertex();
        buf.pos(1.0, 0.0, 0.0).tex(1.0, 0.0).color(255, 255, 255, 255).endVertex();
        buf.pos(1.0, 1.0, 0.0).tex(1.0, 1.0).color(255, 255, 255, 255).endVertex();
        buf.pos(0.0, 1.0, 0.0).tex(0.0, 1.0).color(255, 255, 255, 255).endVertex();
        tess.draw();
        GlStateManager.popMatrix();
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.popMatrix();
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
    }
}
