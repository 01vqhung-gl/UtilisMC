package net.Utilis.mixin;

import net.Utilis.client.background.MainMenuRenderer;
import net.Utilis.client.hud.MenuHider;
import net.minecraft.client.gui.GuiMainMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiMainMenu.class)
public abstract class MixinGuiMainMenu {

    /** Skips the vanilla panorama when Utilis drew its own main menu background. */
    @Inject(method = "renderSkybox", at = @At("HEAD"), cancellable = true)
    private void utilis$renderSkybox(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        if (MainMenuRenderer.INSTANCE.render()) {
            MenuHider.afterBackground();
            ci.cancel();
        }
    }

    /** Vanilla panorama path: F1 hides everything drawn after the background. */
    @Inject(method = "renderSkybox", at = @At("RETURN"))
    private void utilis$afterSkybox(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        MenuHider.afterBackground();
    }
}
