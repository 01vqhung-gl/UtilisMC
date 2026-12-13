package net.Utilis.mixin;

import net.Utilis.client.UtilisConfig;
import net.Utilis.client.toast.ToastLayout;
import net.minecraft.client.gui.toasts.GuiToast;
import net.minecraft.client.gui.toasts.IToast;
import net.minecraft.client.gui.toasts.SystemToast;
import net.minecraft.client.renderer.GlStateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Draws the vanilla text toast with the modern, content-sized look. Vanilla's own draw still runs (invisibly) because it
 * decides how long the toast stays; only what is painted is replaced.
 */
@Mixin(SystemToast.class)
public abstract class MixinSystemToast {

    private boolean utilis$busy;

    @Inject(method = "draw", at = @At("HEAD"), cancellable = true)
    private void utilis$draw(GuiToast gui, long delta, CallbackInfoReturnable<IToast.Visibility> cir) {
        if (utilis$busy || !UtilisConfig.INSTANCE.hudToastModern) {
            return;
        }
        IToast self = (IToast) (Object) this;
        ToastLayout.Layout layout = ToastLayout.of(self);
        if (layout == null) {
            return;
        }
        IToast.Visibility result;
        utilis$busy = true;
        try {
            GlStateManager.colorMask(false, false, false, false);
            try {
                result = self.draw(gui, delta);
            } finally {
                GlStateManager.colorMask(true, true, true, true);
            }
        } finally {
            utilis$busy = false;
        }
        ToastLayout.draw(layout);
        cir.setReturnValue(result);
    }
}
