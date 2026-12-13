package net.Utilis.client.toast;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.gui.toasts.GuiToast;
import net.minecraft.client.gui.toasts.IToast;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.MathHelper;

import java.lang.reflect.Method;
import java.util.ArrayDeque;

/**
 * Replacement for the toast list of {@link GuiToast} (same five slots, same slide animation and sounds) in which every
 * toast has its own width and height. Vanilla slides every toast 160 pixels and places each one 32 pixels below the
 * previous, which cannot hold a resized toast.
 */
public final class ToastManager {

    private static final int SLOTS = 5;
    private static final Entry[] SLOT = new Entry[SLOTS];
    private static final ArrayDeque<IToast> QUEUE = new ArrayDeque<IToast>();
    private static Method typeMethod;
    private static boolean typeLooked;

    private ToastManager() {
    }

    public static boolean active() {
        if (!QUEUE.isEmpty()) {
            return true;
        }
        for (Entry e : SLOT) {
            if (e != null) {
                return true;
            }
        }
        return false;
    }

    public static void add(IToast toast) {
        QUEUE.addLast(toast);
    }

    public static void clear() {
        QUEUE.clear();
        for (int i = 0; i < SLOTS; i++) {
            SLOT[i] = null;
        }
    }

    /** Like GuiToast.getToast: the toast of that class with that type token (used to update a toast in place). */
    public static IToast find(Class<?> clazz, Object type) {
        for (Entry e : SLOT) {
            if (e != null && matches(e.toast, clazz, type)) {
                return e.toast;
            }
        }
        for (IToast t : QUEUE) {
            if (matches(t, clazz, type)) {
                return t;
            }
        }
        return null;
    }

    private static boolean matches(IToast toast, Class<?> clazz, Object type) {
        if (!clazz.isAssignableFrom(toast.getClass())) {
            return false;
        }
        try {
            if (!typeLooked) {
                typeLooked = true;
                for (Method m : IToast.class.getDeclaredMethods()) { // the only no-argument method returning Object
                    if (m.getParameterTypes().length == 0 && m.getReturnType() == Object.class) {
                        typeMethod = m;
                    }
                }
            }
            return typeMethod != null && type != null && type.equals(typeMethod.invoke(toast));
        } catch (Exception e) {
            return false;
        }
    }

    public static void draw(GuiToast gui, ScaledResolution res) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.gameSettings.hideGUI) {
            return;
        }
        RenderHelper.disableStandardItemLighting();
        int y = 0;
        for (int i = 0; i < SLOTS; i++) {
            Entry e = SLOT[i];
            if (e != null && e.render(gui, res.getScaledWidth(), y, 500 + i)) {
                SLOT[i] = null;
            }
            if (SLOT[i] == null && !QUEUE.isEmpty()) {
                SLOT[i] = new Entry(QUEUE.pollFirst());
            }
            y += SLOT[i] != null ? SLOT[i].height : 32;
        }
    }

    private static void play(SoundEvent sound) {
        Minecraft.getMinecraft().getSoundHandler().playSound(PositionedSoundRecord.getMasterRecord(sound, 1.0F));
    }

    private static final class Entry {
        final IToast toast;
        long animationTime = -1L;
        long visibleTime = -1L;
        IToast.Visibility visibility = IToast.Visibility.SHOW;
        int width = 160;
        int height = 32;

        Entry(IToast toast) {
            this.toast = toast;
        }

        private float slide(long now) {
            float f = MathHelper.clamp((float) (now - animationTime) / 600.0F, 0.0F, 1.0F);
            f = f * f;
            return visibility == IToast.Visibility.HIDE ? 1.0F - f : f;
        }

        /** Same sequence as vanilla's ToastInstance.render; returns true once the toast has slid out. */
        boolean render(GuiToast gui, int screenWidth, int y, int z) {
            int[] size = ToastLayout.size(toast);
            width = size[0];
            height = size[1];
            long now = Minecraft.getSystemTime();
            if (animationTime == -1L) {
                animationTime = now;
                play(visibility == IToast.Visibility.SHOW ? SoundEvents.UI_TOAST_IN : SoundEvents.UI_TOAST_OUT);
            }
            if (visibility == IToast.Visibility.SHOW && now - animationTime <= 600L) {
                visibleTime = now;
            }
            GlStateManager.pushMatrix();
            GlStateManager.translate((float) screenWidth - (float) width * slide(now), (float) y, (float) z);
            IToast.Visibility next = toast.draw(gui, now - visibleTime);
            GlStateManager.popMatrix();
            if (next != visibility) {
                animationTime = now - (long) ((int) ((1.0F - slide(now)) * 600.0F));
                visibility = next;
                play(next == IToast.Visibility.SHOW ? SoundEvents.UI_TOAST_IN : SoundEvents.UI_TOAST_OUT);
            }
            return visibility == IToast.Visibility.HIDE && now - animationTime > 600L;
        }
    }
}
