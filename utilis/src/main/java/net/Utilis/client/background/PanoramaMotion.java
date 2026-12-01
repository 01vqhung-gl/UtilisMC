package net.Utilis.client.background;

import java.util.Locale;

/** How the camera of the main menu panorama moves horizontally. Pitch, roll, zoom and mouse parallax are separate. */
public enum PanoramaMotion {
    /** Endless turn at a constant speed (vanilla); a negative speed turns the other way. */
    SPIN,
    /** Smooth swing left and right over a limited angle. */
    SWAY,
    /** Slow wandering made of several unrelated waves, so the same path practically never repeats. */
    DRIFT,
    /** No automatic movement. */
    STILL;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static PanoramaMotion parse(String s) {
        if (s != null) {
            for (PanoramaMotion m : values()) {
                if (m.id().equalsIgnoreCase(s.trim())) {
                    return m;
                }
            }
        }
        return SPIN;
    }
}
