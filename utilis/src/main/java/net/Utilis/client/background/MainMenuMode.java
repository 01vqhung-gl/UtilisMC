package net.Utilis.client.background;

import java.util.Locale;

/** What replaces the vanilla panorama on the main menu. */
public enum MainMenuMode {
    VANILLA, BACKGROUND, PANORAMA, SLIDESHOW;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static MainMenuMode parse(String s) {
        if (s != null) {
            for (MainMenuMode m : values()) {
                if (m.id().equalsIgnoreCase(s.trim())) {
                    return m;
                }
            }
        }
        return VANILLA;
    }
}
