package net.Utilis.client.hud;

import net.Utilis.client.UtilisConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiControls;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;

/**
 * F1 outside a world: hides the buttons, texts and overlays of the screen and leaves only its background (panorama,
 * slideshow, shader, ...), like F1 hides the HUD in a world. ESC (or F1 again) brings the screen back.
 * <p>
 * The background is drawn first and everything drawn after it is made invisible by turning colour writes off until
 * the screen has finished drawing. The main menu is hooked right after its panorama (see MixinGuiMainMenu); other
 * screens right after Forge's "background drawn" event. A screen that never draws a background is blanked from the
 * start (from its second hidden frame on). While hidden, keyboard and mouse input is blocked so nothing invisible can be
 * clicked; F2 (screenshot) and F11 (fullscreen) still work.
 */
public final class MenuHider {

    private static final MenuHider INSTANCE = new MenuHider();

    private GuiScreen hidden;
    private boolean sawBackground;
    private boolean maskFromStart;
    private boolean masked;

    public static void register() {
        MinecraftForge.EVENT_BUS.register(INSTANCE);
    }

    /** Called by the main menu mixin right after the panorama / background has been drawn. */
    public static void afterBackground() {
        INSTANCE.backgroundDrawn(Minecraft.getMinecraft().currentScreen);
    }

    private boolean isHiddenFor(GuiScreen s) {
        return s != null && hidden == s && Minecraft.getMinecraft().currentScreen == s;
    }

    private void backgroundDrawn(GuiScreen s) {
        if (isHiddenFor(s)) {
            sawBackground = true;
            mask();
        }
    }

    private void mask() {
        GlStateManager.colorMask(false, false, false, false);
        masked = true;
    }

    private void unmask() {
        if (masked) {
            masked = false;
            GlStateManager.colorMask(true, true, true, true);
        }
    }

    private void show() {
        hidden = null;
        sawBackground = false;
        maskFromStart = false;
        unmask();
    }

    @SubscribeEvent
    public void onKey(GuiScreenEvent.KeyboardInputEvent.Pre event) {
        Minecraft mc = Minecraft.getMinecraft();
        GuiScreen s = event.getGui();
        if (!UtilisConfig.INSTANCE.hudMenuF1 || mc.world != null) {
            if (hidden != null) {
                show();
            }
            return;
        }
        int key = Keyboard.getEventKey();
        boolean down = Keyboard.getEventKeyState();
        boolean repeat = Keyboard.isRepeatEvent();
        if (isHiddenFor(s)) {
            if (down && !repeat && (key == Keyboard.KEY_ESCAPE || key == Keyboard.KEY_F1)) {
                show();
            } else if (key == Keyboard.KEY_F2 || key == Keyboard.KEY_F11) {
                return; // screenshot / fullscreen keep working
            }
            event.setCanceled(true);
            return;
        }
        if (down && !repeat && key == Keyboard.KEY_F1 && !isBindingKey(s)) {
            hidden = s;
            sawBackground = false;
            maskFromStart = false;
            event.setCanceled(true);
        }
    }

    /** F1 can be a key binding: do not steal it while the controls screen waits for a key. */
    private static boolean isBindingKey(GuiScreen s) {
        return s instanceof GuiControls && ((GuiControls) s).buttonId != null;
    }

    @SubscribeEvent
    public void onMouse(GuiScreenEvent.MouseInputEvent.Pre event) {
        if (isHiddenFor(event.getGui())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onDrawPre(GuiScreenEvent.DrawScreenEvent.Pre event) {
        GuiScreen s = event.getGui();
        if (!isHiddenFor(s)) {
            if (hidden != null && hidden != s) {
                show(); // another screen replaced the hidden one
            }
            unmask();
            return;
        }
        sawBackground = false;
        if (maskFromStart && !(s instanceof GuiMainMenu)) {
            mask();
        }
    }

    @SubscribeEvent
    public void onBackground(GuiScreenEvent.BackgroundDrawnEvent event) {
        backgroundDrawn(event.getGui());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onDrawPost(GuiScreenEvent.DrawScreenEvent.Post event) {
        unmask();
        if (isHiddenFor(event.getGui()) && !sawBackground) {
            maskFromStart = true; // this screen draws no background: blank it entirely from the next frame
        }
    }

    /** Safety net: never leave colour writes off. */
    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent event) {
        unmask();
    }
}
