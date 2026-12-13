package net.Utilis.client.hud;

import net.Utilis.client.UtilisConfig;
import net.Utilis.client.background.ChatAfterBlur;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * Modern behaviour for F1: when the HUD is hidden it stays hidden while a GUI is open.
 * <p>
 * Vanilla 1.12.2 draws the whole in-game overlay whenever a screen is open, even with F1 pressed. We cancel the
 * overlay in that situation and, optionally, draw the chat history ourselves so it stays visible.
 */
public final class HudHider {

    public static void register() {
        MinecraftForge.EVENT_BUS.register(new HudHider());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onOverlay(RenderGameOverlayEvent.Pre event) {
        if (event.getType() == RenderGameOverlayEvent.ElementType.CHAT) {
            if (ChatAfterBlur.deferred()) {
                event.setCanceled(true); // drawn after the HUD blur, so the chat history stays sharp
            }
            return;
        }
        if (event.getType() != RenderGameOverlayEvent.ElementType.ALL) {
            return;
        }
        UtilisConfig cfg = UtilisConfig.INSTANCE;
        Minecraft mc = Minecraft.getMinecraft();
        if (!cfg.hudHideWithGui || !mc.gameSettings.hideGUI || mc.currentScreen == null) {
            return;
        }
        event.setCanceled(true);
        if (cfg.hudKeepChat && !ChatAfterBlur.deferred()) {
            drawChat(mc, event.getResolution());
        }
        restoreState();
    }

    /**
     * The overlay normally ends in a known GL state and the screen drawn afterwards relies on it (for example the
     * inventory's player model needs alpha testing, otherwise the transparent skin layers turn black). Chat rendering
     * switches alpha and blending off, and a cancelled overlay skips Forge's own setup, so set the state explicitly.
     */
    public static void restoreState() {
        GlStateManager.enableTexture2D();
        GlStateManager.enableAlpha();
        GlStateManager.alphaFunc(516, 0.1f);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE,
                GlStateManager.DestFactor.ZERO);
        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
    }

    /** Vanilla's dimming gradient behind in-world GUIs (GuiScreen.drawWorldBackground). */
    public static final int DIM_START = -1072689136;
    public static final int DIM_END = -804253680;

    /** Alpha factor for the dimming gradient behind in-world GUIs (1 = vanilla). */
    public static float guiDimFactor() {
        return UtilisConfig.INSTANCE.hudGuiDim / 100.0f;
    }

    /** Same call Forge's GuiIngameForge.renderChat makes. */
    public static void drawChat(Minecraft mc, ScaledResolution res) {
        if (net.Utilis.client.chat.ChatSearch.hidingChat()) {
            return; // the chat search panel covers the chat
        }
        GlStateManager.enableBlend();
        GlStateManager.pushMatrix();
        GlStateManager.translate(0.0f, (float) (res.getScaledHeight() - 48), 0.0f);
        mc.ingameGUI.getChatGUI().drawChat(mc.ingameGUI.getUpdateCounter());
        GlStateManager.popMatrix();
    }
}
