package net.Utilis.mixin;

import net.Utilis.client.chat.ChatAccess;
import net.Utilis.client.chat.ChatHistory;
import net.minecraft.client.gui.ChatLine;
import net.minecraft.client.gui.GuiNewChat;
import net.minecraft.util.text.ITextComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** Remembers every chat message for {@link ChatHistory} and raises vanilla's 100-line limit. */
@Mixin(GuiNewChat.class)
public abstract class MixinGuiNewChat implements ChatAccess {

    @Shadow
    @org.spongepowered.asm.mixin.Final
    private List<ChatLine> chatLines;

    @Shadow
    private void setChatLine(ITextComponent chatComponent, int chatLineId, int updateCounter, boolean displayOnly) {
    }

    @Inject(method = "setChatLine", at = @At("HEAD"))
    private void utilis$record(ITextComponent chatComponent, int chatLineId, int updateCounter, boolean displayOnly,
            CallbackInfo ci) {
        if (!displayOnly) {
            ChatHistory.record(chatComponent);
        }
    }

    @ModifyConstant(method = "setChatLine", constant = @Constant(intValue = 100))
    private int utilis$limit(int vanilla) {
        return ChatHistory.enabled() ? ChatHistory.limit() : vanilla;
    }

    @Override
    public boolean utilis$isEmpty() {
        return chatLines.isEmpty();
    }

    @Override
    public void utilis$addRestored(ITextComponent component) {
        // an update counter far in the past: the line stays off the HUD and shows only while the chat is open
        setChatLine(component, 0, -100000, false);
    }
}
