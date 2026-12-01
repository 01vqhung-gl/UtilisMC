package net.Utilis.compat.celeritas;

import org.taumc.celeritas.api.OptionGUIConstructionEvent;

/** Loaded only when Celeritas is installed. */
public final class CeleritasCompat {
    private CeleritasCompat() {
    }

    public static void register() {
        OptionGUIConstructionEvent.BUS.addListener(UtilisOptionPages::onConstruct);
    }
}
