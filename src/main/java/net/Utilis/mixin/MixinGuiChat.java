package net.Utilis.mixin;

import net.Utilis.client.chat.ChatSearch;
import net.Utilis.client.chat.CommandSuggestions;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import org.lwjgl.input.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Modern-style command suggestion list in the chat screen (see {@link CommandSuggestions}). */
@Mixin(GuiChat.class)
public abstract class MixinGuiChat extends GuiScreen {

    @Shadow
    protected GuiTextField inputField;

    @Unique
    private CommandSuggestions utilis$suggest;

    @Unique
    private ChatSearch utilis$search;

    @Inject(method = "initGui", at = @At("RETURN"))
    private void utilis$init(CallbackInfo ci) {
        utilis$suggest = new CommandSuggestions(inputField);
        utilis$search = new ChatSearch();
        utilis$suggest.update();
    }

    @Inject(method = "updateScreen", at = @At("RETURN"))
    private void utilis$tick(CallbackInfo ci) {
        if (utilis$search != null) {
            utilis$search.tick();
        }
    }

    @Inject(method = "keyTyped", at = @At("HEAD"), cancellable = true)
    private void utilis$keyBefore(char typedChar, int keyCode, CallbackInfo ci) {
        if (utilis$search != null && utilis$search.keyTyped(typedChar, keyCode)) {
            inputField.setFocused(!utilis$search.isActive());
            ci.cancel();
            return;
        }
        if (utilis$suggest != null && utilis$suggest.keyTyped(keyCode)) {
            ci.cancel();
        }
    }

    @Inject(method = "keyTyped", at = @At("RETURN"))
    private void utilis$keyAfter(char typedChar, int keyCode, CallbackInfo ci) {
        if (utilis$suggest != null && CommandSuggestions.enabled() && mc.currentScreen == (Object) this) {
            utilis$suggest.afterKey(keyCode);
        }
    }

    @Inject(method = "drawScreen", at = @At("RETURN"))
    private void utilis$draw(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        if (utilis$search != null && utilis$search.isActive()) {
            utilis$search.render(mouseX, mouseY, width, height);
        } else if (utilis$suggest != null) {
            utilis$suggest.render(mouseX, mouseY, width, height);
        }
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void utilis$click(int mouseX, int mouseY, int mouseButton, CallbackInfo ci) {
        if (utilis$search != null && utilis$search.mouseClicked(mouseX, mouseY, mouseButton)) {
            ci.cancel();
            return;
        }
        if (utilis$suggest != null && utilis$suggest.mouseClicked(mouseX, mouseY, mouseButton)) {
            ci.cancel();
        }
    }

    @Inject(method = "handleMouseInput", at = @At("HEAD"), cancellable = true)
    private void utilis$wheel(CallbackInfo ci) {
        if (utilis$suggest == null) {
            return;
        }
        int dw = Mouse.getEventDWheel();
        if (dw == 0) {
            return;
        }
        if (utilis$search != null && utilis$search.wheel(dw)) {
            ci.cancel();
            return;
        }
        int x = Mouse.getEventX() * width / mc.displayWidth;
        int y = height - Mouse.getEventY() * height / mc.displayHeight - 1;
        if (utilis$suggest.wheel(dw, x, y)) {
            ci.cancel();
        }
    }

    /** The server's answer to a request made by the suggestion list must not reach vanilla's Tab handling. */
    @Inject(method = "setCompletions", at = @At("HEAD"), cancellable = true)
    private void utilis$completions(String[] newCompletions, CallbackInfo ci) {
        if (utilis$suggest != null && CommandSuggestions.enabled() && utilis$suggest.onResponse(newCompletions)) {
            ci.cancel();
        }
    }
}
