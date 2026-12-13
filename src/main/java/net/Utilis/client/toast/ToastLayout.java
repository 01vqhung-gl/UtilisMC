package net.Utilis.client.toast;

import net.Utilis.client.UtilisConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.toasts.IToast;
import net.minecraft.client.gui.toasts.SystemToast;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.text.ITextComponent;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Size and look of the modern text toasts: the toast grows with its text and long lines wrap, instead of the single
 * 160x32 box of vanilla 1.12.2 that cuts whatever does not fit.
 */
public final class ToastLayout {

    /** Implemented by toasts that provide their own text (the vanilla SystemToast is read by reflection). */
    public interface Text {
        String toastTitle();

        String toastSubtitle();
    }

    public static final class Layout {
        public final int width;
        public final int height;
        final List<String> title;
        final List<String> subtitle;
        final int textHeight;
        private final String key;

        Layout(int width, int height, List<String> title, List<String> subtitle, int textHeight, String key) {
            this.width = width;
            this.height = height;
            this.title = title;
            this.subtitle = subtitle;
            this.textHeight = textHeight;
            this.key = key;
        }
    }

    private static final int PAD_X = 10;
    private static final int PAD_Y = 6;
    private static final int LINE = 10;
    private static final int GAP = 2;
    private static final int MIN_W = 160;
    private static final int MIN_H = 32;
    private static final int TITLE_COLOR = 0xFFFFFF00;
    private static final int TEXT_COLOR = 0xFFFFFFFF;
    private static final int BORDER = 0xFF555555;
    private static final int FILL = 0xF0141414;

    private static final Map<IToast, Layout> CACHE = new WeakHashMap<IToast, Layout>();
    private static Field[] systemFields;

    private ToastLayout() {
    }

    /** The layout of a text toast, or null for toasts that are not text toasts (they keep vanilla's 160x32). */
    public static Layout of(IToast toast) {
        String[] t = texts(toast);
        if (t == null) {
            return null;
        }
        UtilisConfig cfg = UtilisConfig.INSTANCE;
        boolean modern = cfg.hudToastModern;
        int max = Math.max(MIN_W, cfg.hudToastMaxWidth);
        String key = (modern ? max : 0) + "|" + t[0] + "|" + t[1];
        Layout old = CACHE.get(toast);
        if (old != null && old.key.equals(key)) {
            return old;
        }
        FontRenderer fr = Minecraft.getMinecraft().fontRenderer;
        Layout l;
        if (modern) {
            int inner = Math.max(40, max - 2 * PAD_X);
            List<String> title = wrap(fr, t[0], inner);
            List<String> sub = wrap(fr, t[1], inner);
            int widest = 0;
            for (String s : title) {
                widest = Math.max(widest, fr.getStringWidth(s));
            }
            for (String s : sub) {
                widest = Math.max(widest, fr.getStringWidth(s));
            }
            int w = Math.min(max, Math.max(MIN_W, widest + 2 * PAD_X));
            int th = (title.size() + sub.size()) * LINE;
            if (!title.isEmpty() && !sub.isEmpty()) {
                th += GAP;
            }
            l = new Layout(w, Math.max(MIN_H, th + 2 * PAD_Y), title, sub, th, key);
        } else {
            List<String> title = t[0].isEmpty() ? Collections.<String>emptyList() : Collections.singletonList(t[0]);
            List<String> sub = t[1].isEmpty() ? Collections.<String>emptyList() : Collections.singletonList(t[1]);
            int th = (title.size() + sub.size()) * LINE;
            l = new Layout(MIN_W, MIN_H, title, sub, th, key);
        }
        CACHE.put(toast, l);
        return l;
    }

    /** {width, height} the toast needs on screen. */
    public static int[] size(IToast toast) {
        Layout l = of(toast);
        return l == null ? new int[] {MIN_W, MIN_H} : new int[] {l.width, l.height};
    }

    private static List<String> wrap(FontRenderer fr, String text, int width) {
        if (text == null || text.isEmpty()) {
            return Collections.emptyList();
        }
        return new ArrayList<String>(fr.listFormattedStringToWidth(text, width));
    }

    /** Draws the background and text at the current matrix origin. */
    public static void draw(Layout l) {
        int w = l.width;
        int h = l.height;
        Gui.drawRect(1, 0, w - 1, h, BORDER);
        Gui.drawRect(0, 1, w, h - 1, BORDER);
        Gui.drawRect(1, 1, w - 1, h - 1, FILL);
        FontRenderer fr = Minecraft.getMinecraft().fontRenderer;
        int y = (h - l.textHeight) / 2 + 1;
        for (String s : l.title) {
            fr.drawString(s, PAD_X, y, TITLE_COLOR);
            y += LINE;
        }
        if (!l.title.isEmpty() && !l.subtitle.isEmpty()) {
            y += GAP;
        }
        for (String s : l.subtitle) {
            fr.drawString(s, PAD_X, y, TEXT_COLOR);
            y += LINE;
        }
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
    }

    private static String[] texts(IToast toast) {
        if (toast instanceof Text) {
            Text t = (Text) toast;
            return new String[] {nz(t.toastTitle()), nz(t.toastSubtitle())};
        }
        if (toast instanceof SystemToast) {
            return systemTexts(toast);
        }
        return null;
    }

    /**
     * Reads the title and subtitle of a SystemToast: its String / ITextComponent fields, in declaration order.
     * Going by type instead of name keeps this independent of obfuscation.
     */
    private static String[] systemTexts(IToast toast) {
        try {
            if (systemFields == null) {
                List<Field> list = new ArrayList<Field>();
                for (Field f : SystemToast.class.getDeclaredFields()) {
                    Class<?> c = f.getType();
                    if (!Modifier.isStatic(f.getModifiers())
                            && (c == String.class || ITextComponent.class.isAssignableFrom(c))) {
                        f.setAccessible(true);
                        list.add(f);
                    }
                }
                systemFields = list.toArray(new Field[0]);
            }
            if (systemFields.length == 0) {
                return null;
            }
            String[] out = {"", ""};
            for (int i = 0; i < 2 && i < systemFields.length; i++) {
                Object v = systemFields[i].get(toast);
                out[i] = v instanceof ITextComponent ? ((ITextComponent) v).getFormattedText() : nz((String) v);
            }
            return out;
        } catch (Exception e) {
            return null;
        }
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }
}
