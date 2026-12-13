package net.Utilis.mixin;

import net.Utilis.client.font.FontSystem;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Routes the text of the main font to {@link FontSystem} when the Extended Font is on. */
@Mixin(FontRenderer.class)
public abstract class MixinFontRenderer {

    @Shadow
    protected float posX;
    @Shadow
    protected float posY;
    @Shadow
    protected ResourceLocation locationFontTexture;

    @Unique
    private boolean utilis$shadow;

    @Shadow
    public abstract boolean getUnicodeFlag();

    /**
     * 1.12.2 switches the font to Unicode by itself for languages with many non-ASCII characters (Vietnamese, ...),
     * so the Force Unicode Font button changes nothing there. With the Extended Font only the button decides.
     */
    @ModifyVariable(method = "setUnicodeFlag", at = @At("HEAD"), argsOnly = true)
    private boolean utilis$unicodeFlag(boolean flag) {
        return FontSystem.isMainFont(locationFontTexture) ? FontSystem.effectiveUnicode(flag) : flag;
    }

    /** Remembers whether the string being drawn is the shadow pass. */
    @Inject(method = "renderStringAtPos", at = @At("HEAD"))
    private void utilis$shadowPass(String text, boolean shadow, CallbackInfo ci) {
        utilis$shadow = shadow;
    }

    @Inject(method = "getCharWidth", at = @At("HEAD"), cancellable = true)
    private void utilis$charWidth(char c, CallbackInfoReturnable<Integer> cir) {
        if (FontSystem.isMainFont(locationFontTexture)) {
            int w = FontSystem.width(c, getUnicodeFlag());
            if (w != FontSystem.NOT_HANDLED) {
                cir.setReturnValue(w);
            }
        }
    }

    @Inject(method = "renderChar", at = @At("HEAD"), cancellable = true)
    private void utilis$renderChar(char c, boolean italic, CallbackInfoReturnable<Float> cir) {
        if (FontSystem.isMainFont(locationFontTexture)) {
            boolean unicode = getUnicodeFlag();
            float shift = utilis$shadow && !unicode && FontSystem.shadowNeedsShift(c) ? 0.5f : 0.0f;
            float adv = FontSystem.render(c, italic, unicode, posX + shift, posY + shift);
            if (adv != FontSystem.NOT_HANDLED) {
                cir.setReturnValue(adv);
            }
        }
    }
}
