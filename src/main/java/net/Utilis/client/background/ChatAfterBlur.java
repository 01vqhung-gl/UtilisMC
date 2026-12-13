package net.Utilis.client.background;

import net.minecraft.client.Minecraft;

/**
 * Keeps the chat history sharp under the HUD blur. The chat is part of the HUD overlay, which is drawn before the
 * screen, so the blur (which blurs the whole frame behind the screen) used to blur it too. While the HUD blur is
 * active the overlay skips the chat (see HudHider) and it is drawn here instead, right after the blur.
 */
public final class ChatAfterBlur {

    private ChatAfterBlur() {
    }

    /** True when the overlay must not draw the chat this frame because it is drawn after the blur. */
    public static boolean deferred() {
        return WorldBlur.INSTANCE.deferChat(Minecraft.getMinecraft());
    }
}
