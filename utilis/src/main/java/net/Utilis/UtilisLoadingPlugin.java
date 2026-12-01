package net.Utilis.core;

import net.minecraft.launchwrapper.Launch;
import net.minecraftforge.fml.relauncher.IFMLLoadingPlugin;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.spongepowered.asm.launch.MixinBootstrap;
import org.spongepowered.asm.mixin.Mixins;

import java.util.Map;

/**
 * Early entry point. Utilis bundles Mixin in its own jar, so it does not need MixinBooter:
 * the jar manifest starts the Mixin tweaker and this plugin registers the Mixin config.
 * If MixinBooter (or another mod that ships Mixin) is installed, the same bootstrap is reused.
 * Must not touch Minecraft classes.
 */
@IFMLLoadingPlugin.MCVersion("1.12.2")
@IFMLLoadingPlugin.Name("Utilis")
public class UtilisLoadingPlugin implements IFMLLoadingPlugin {

    private static final Logger LOG = LogManager.getLogger("Utilis");

    public UtilisLoadingPlugin() {
        // Both calls are safe to repeat: the bootstrap runs once and a config name is registered once.
        MixinBootstrap.init();
        Mixins.addConfiguration("utilis.mixin.json");

        boolean booter = Launch.classLoader.getResource("zone/rong/mixinbooter/MixinBooterPlugin.class") != null;
        String source = "unknown";
        try {
            source = String.valueOf(MixinBootstrap.class.getProtectionDomain().getCodeSource().getLocation());
        } catch (Throwable ignored) {
        }
        LOG.info("Mixin config registered (MixinBooter present: {}, Mixin loaded from: {})", booter, source);
    }

    @Override
    public String[] getASMTransformerClass() {
        return new String[0];
    }

    @Override
    public String getModContainerClass() {
        return null;
    }

    @Override
    public String getSetupClass() {
        return null;
    }

    @Override
    public void injectData(Map<String, Object> data) {
    }

    @Override
    public String getAccessTransformerClass() {
        return null;
    }
}
