package net.Utilis.client.toast;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.toasts.GuiToast;
import net.minecraft.client.gui.toasts.IToast;

/** A plain text toast (title and optional subtitle) that sizes itself to its content. */
public final class UtilisToast implements IToast, ToastLayout.Text {

    private final String title;
    private final String subtitle;

    public UtilisToast(String title, String subtitle) {
        this.title = title;
        this.subtitle = subtitle;
    }

    public static void show(String title, String subtitle) {
        Minecraft.getMinecraft().getToastGui().add(new UtilisToast(title, subtitle));
    }

    @Override
    public String toastTitle() {
        return title;
    }

    @Override
    public String toastSubtitle() {
        return subtitle;
    }

    @Override
    public Visibility draw(GuiToast gui, long delta) {
        ToastLayout.draw(ToastLayout.of(this));
        return delta < 5000L + Math.min(4000L, 40L * (title.length() + (subtitle == null ? 0 : subtitle.length())))
                ? Visibility.SHOW : Visibility.HIDE;
    }
}
