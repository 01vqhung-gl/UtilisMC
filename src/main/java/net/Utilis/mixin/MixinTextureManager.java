package net.Utilis.mixin;

import net.Utilis.client.background.BackgroundManager;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TextureManager.class)
public abstract class MixinTextureManager {

    @Inject(method = "bindTexture", at = @At("HEAD"))
    private void utilis$beforeBind(ResourceLocation location, CallbackInfo ci) {
        BackgroundManager.INSTANCE.beforeBind();
    }

    @Inject(method = "bindTexture", at = @At("RETURN"))
    private void utilis$afterBind(ResourceLocation location, CallbackInfo ci) {
        BackgroundManager.INSTANCE.afterBind(location);
    }
}
