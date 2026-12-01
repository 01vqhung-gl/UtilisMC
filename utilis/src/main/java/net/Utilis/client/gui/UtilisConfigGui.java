package net.Utilis.client.gui;

import net.Utilis.Reference;
import net.Utilis.client.UtilisConfig;
import net.Utilis.client.UtilisText;
import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.fml.client.config.GuiConfig;

/** Settings screen opened from Forge's mod list (Mods > Utilis > Config). Works without Celeritas. */
public class UtilisConfigGui extends GuiConfig {

    public UtilisConfigGui(GuiScreen parent) {
        super(parent, UtilisConfig.INSTANCE.elements(), Reference.MOD_ID, false, false,
                UtilisText.format("utilis.config.title"));
    }
}
