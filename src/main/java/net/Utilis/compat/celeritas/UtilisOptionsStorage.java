package net.Utilis.compat.celeritas;

import net.Utilis.client.UtilisConfig;
import net.Utilis.client.background.BackgroundManager;
import org.taumc.celeritas.api.options.structure.OptionStorage;

/** Lets the Celeritas options screen read and persist Utilis' settings. */
public class UtilisOptionsStorage implements OptionStorage<UtilisConfig> {

    @Override
    public UtilisConfig getData() {
        return UtilisConfig.INSTANCE;
    }

    @Override
    public void save() {
        UtilisConfig.INSTANCE.write();
        BackgroundManager.INSTANCE.requestReload();
        net.Utilis.client.font.FontSystem.refreshFlag();
    }
}
