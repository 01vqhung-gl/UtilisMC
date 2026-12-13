package net.Utilis.client;

import net.Utilis.Reference;
import net.Utilis.client.background.BackgroundManager;
import net.minecraftforge.fml.client.event.ConfigChangedEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** Applies changes made in the Forge config screen. */
public class ConfigEvents {

    @SubscribeEvent
    public void onConfigChanged(ConfigChangedEvent.OnConfigChangedEvent event) {
        if (Reference.MOD_ID.equals(event.getModID())) {
            UtilisConfig.INSTANCE.applyFromGui();
            BackgroundManager.INSTANCE.requestReload();
            net.Utilis.client.font.FontSystem.refreshFlag();
        }
    }
}
