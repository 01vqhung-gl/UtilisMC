package net.Utilis.mixin;

import net.Utilis.client.background.MainMenuRenderer;
import net.Utilis.client.hud.HudHider;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiMainMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public abstract class MixinGui {

    @Shadow
    protected abstract void drawGradientRect(int left, int top, int right, int bottom, int startColor, int endColor);

    private boolean utilis$busy;

    /** Scales the gradients vanilla draws over the main menu background and behind in-world GUIs. */
    @Inject(method = "drawGradientRect", at = @At("HEAD"), cancellable = true)
    private void utilis$mainMenuOverlay(int left, int top, int right, int bottom, int startColor, int endColor,
            CallbackInfo ci) {
        if (utilis$busy) {
            return;
        }
        float f;
        if ((Object) this instanceof GuiMainMenu) {
            f = MainMenuRenderer.INSTANCE.overlayFactor();
        } else if (startColor == HudHider.DIM_START && endColor == HudHider.DIM_END) {
            f = HudHider.guiDimFactor();
        } else {
            return;
        }
        if (f == 1.0f) {
            return;
        }
        utilis$busy = true;
        try {
            drawGradientRect(left, top, right, bottom, MainMenuRenderer.scaleAlpha(startColor, f),
                    MainMenuRenderer.scaleAlpha(endColor, f));
        } finally {
            utilis$busy = false;
        }
        ci.cancel();
    }
}
