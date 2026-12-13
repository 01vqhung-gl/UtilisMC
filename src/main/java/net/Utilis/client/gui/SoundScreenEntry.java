package net.Utilis.client.gui;

import net.Utilis.client.sound.GuiSoundVolumes;
import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.fml.client.config.GuiConfig;
import net.minecraftforge.fml.client.config.GuiConfigEntries;
import net.minecraftforge.fml.client.config.IConfigElement;

/** A button in the Forge config that opens the "Individual Sounds" screen. */
public class SoundScreenEntry extends GuiConfigEntries.CategoryEntry {

    public SoundScreenEntry(GuiConfig owningScreen, GuiConfigEntries owningEntryList, IConfigElement configElement) {
        super(owningScreen, owningEntryList, configElement);
    }

    @Override
    protected GuiScreen buildChildScreen() {
        return new GuiSoundVolumes(this.owningScreen);
    }
}
