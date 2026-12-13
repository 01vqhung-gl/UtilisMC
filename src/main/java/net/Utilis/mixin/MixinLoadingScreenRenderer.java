package net.Utilis.mixin;

import net.Utilis.client.background.BackgroundManager;
import net.minecraft.client.LoadingScreenRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(LoadingScreenRenderer.class)
public abstract class MixinLoadingScreenRenderer {

    /** Vanilla draws the loading screen at most every 100 ms; with a custom background draw it every frame. */
    @ModifyConstant(method = "setLoadingProgress", constant = @Constant(longValue = 100L), require = 0)
    private long utilis$throttle(long original) {
        return BackgroundManager.INSTANCE.smoothLoading() ? 0L : original;
    }
}
