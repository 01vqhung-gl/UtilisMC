package net.Utilis.mixin;

import net.Utilis.client.sound.SoundVolumes;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.SoundManager;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Applies the per-sound volume of {@link SoundVolumes} to every sound, when it starts and while it keeps playing. */
@Mixin(SoundManager.class)
public abstract class MixinSoundManager {

    /** A sound set to 0% never starts (music included). */
    @Inject(method = "playSound", at = @At("HEAD"), cancellable = true)
    private void utilis$muted(ISound sound, CallbackInfo ci) {
        if (sound != null && SoundVolumes.factor(sound) <= 0.0f) {
            ci.cancel();
        }
    }

    @Inject(method = "getClampedVolume", at = @At("RETURN"), cancellable = true)
    private void utilis$volume(ISound sound, CallbackInfoReturnable<Float> cir) {
        float factor = SoundVolumes.factor(sound);
        if (factor != 1.0f) {
            cir.setReturnValue(MathHelper.clamp(cir.getReturnValue() * factor, 0.0f, 1.0f));
        }
    }
}
