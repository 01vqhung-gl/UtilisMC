package net.Utilis.client.chat;

import net.minecraft.util.text.ITextComponent;

/** Implemented by {@code MixinGuiNewChat} on the game's chat component. */
public interface ChatAccess {

    /** True when the chat holds no message. */
    boolean utilis$isEmpty();

    /** Adds a saved message as an old line (hidden from the HUD, visible when the chat is opened). */
    void utilis$addRestored(ITextComponent component);
}
