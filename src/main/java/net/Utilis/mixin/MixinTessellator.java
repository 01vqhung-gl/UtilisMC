package net.Utilis.mixin;

import net.Utilis.client.background.BackgroundManager;
import net.minecraft.client.renderer.Tessellator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Tessellator.class)
public abstract class MixinTessellator {

    /** The dirt background is exactly one draw call; turn our program off right after it. */
    @Inject(method = "draw", at = @At("RETURN"))
    private void utilis$afterDraw(CallbackInfo ci) {
        if (BackgroundManager.active) {
            BackgroundManager.INSTANCE.end();
        }
    }
}
