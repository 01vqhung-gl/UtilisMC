package net.Utilis.mixin;

import net.Utilis.client.UtilisConfig;
import net.Utilis.client.toast.ToastManager;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.gui.toasts.GuiToast;
import net.minecraft.client.gui.toasts.IToast;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hands the toast queue to {@link ToastManager} so each toast can have its own size. */
@Mixin(GuiToast.class)
public abstract class MixinGuiToast {

    @Inject(method = "drawToast", at = @At("HEAD"), cancellable = true)
    private void utilis$draw(ScaledResolution resolution, CallbackInfo ci) {
        if (!UtilisConfig.INSTANCE.hudToastModern && !ToastManager.active()) {
            return;
        }
        ToastManager.draw((GuiToast) (Object) this, resolution);
        ci.cancel();
    }

    @Inject(method = "add", at = @At("HEAD"), cancellable = true)
    private void utilis$add(IToast toast, CallbackInfo ci) {
        if (UtilisConfig.INSTANCE.hudToastModern) {
            ToastManager.add(toast);
            ci.cancel();
        }
    }

    @Inject(method = "getToast", at = @At("HEAD"), cancellable = true, require = 0)
    private void utilis$get(Class<?> clazz, Object type, CallbackInfoReturnable<IToast> cir) {
        IToast found = ToastManager.find(clazz, type);
        if (found != null) {
            cir.setReturnValue(found);
        }
    }

    @Inject(method = "clear", at = @At("HEAD"), require = 0)
    private void utilis$clear(CallbackInfo ci) {
        ToastManager.clear();
    }
}
