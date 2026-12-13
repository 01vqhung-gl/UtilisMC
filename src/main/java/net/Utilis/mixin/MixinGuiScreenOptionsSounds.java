package net.Utilis.mixin;

import net.Utilis.client.UtilisText;
import net.Utilis.client.sound.GuiSoundVolumes;
import net.Utilis.client.sound.SoundVolumes;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiScreenOptionsSounds;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Adds the "Individual Sounds" button to the vanilla sound options, in the free slot after the category sliders. */
@Mixin(GuiScreenOptionsSounds.class)
public abstract class MixinGuiScreenOptionsSounds extends GuiScreen {

    private static final int UTILIS_BUTTON = 9100;

    @Inject(method = "initGui", at = @At("RETURN"))
    private void utilis$init(CallbackInfo ci) {
        if (SoundVolumes.enabled()) {
            buttonList.add(new GuiButton(UTILIS_BUTTON, width / 2 - 155 + 160, height / 6 - 12 + 24 * 5, 150, 20,
                    UtilisText.format("utilis.sound.button")));
        }
    }

    @Inject(method = "actionPerformed", at = @At("HEAD"), cancellable = true)
    private void utilis$action(GuiButton button, CallbackInfo ci) {
        if (button.enabled && button.id == UTILIS_BUTTON) {
            mc.displayGuiScreen(new GuiSoundVolumes(this));
            ci.cancel();
        }
    }
}
