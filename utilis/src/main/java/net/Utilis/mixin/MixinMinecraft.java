package net.Utilis.mixin;

import net.Utilis.client.background.BackgroundManager;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class MixinMinecraft {

    /** Applies the configured FPS cap while the custom background is visible in a world-less menu. */
    @Inject(method = "getLimitFramerate", at = @At("RETURN"), cancellable = true)
    private void utilis$menuFpsLimit(CallbackInfoReturnable<Integer> cir) {
        int limit = BackgroundManager.INSTANCE.menuFpsLimit();
        if (limit > 0) {
            cir.setReturnValue(limit);
        }
    }
}
