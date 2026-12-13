package net.Utilis.client;

import net.Utilis.Reference;
import net.Utilis.UtilisLog;
import net.Utilis.client.background.BackgroundManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.IResourceManagerReloadListener;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Loader;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

/** Client-side bootstrap. Everything the mod stores lives in {@code <.minecraft>/utilis/}. */
public final class UtilisClient {

    private static final String[] EXAMPLES = {"plasma.fsh", "shadertoy_waves.fsh", "dirt_tint.fsh", "aurora.fsh",
            "starfield.fsh", "lava_blobs.fsh", "tunnel.fsh", "caustics.fsh"};

    private UtilisClient() {
    }

    public static void preInit() {
        File root = new File(Minecraft.getMinecraft().mcDataDir, Reference.MOD_ID);
        UtilisLog.init(root);
        File examples = new File(root, "backgrounds/shadersExample");
        examples.mkdirs();
        migrateOldFolders(root);
        new File(root, "MainMenu/slideshow").mkdirs();
        new File(root, "MainMenu/panorama").mkdirs();
        for (String name : EXAMPLES) {
            copyIfMissing("/assets/utilis/shadersExample/" + name, new File(examples, name));
        }
        // Fonts: one folder per font. The jar carries only the definition; the PNG sheets are put there by the user.
        File sampleFont = new File(root, "Font/Extended");
        sampleFont.mkdirs();
        copyIfMissing("/assets/utilis/font/default.json", new File(sampleFont, "default.json"));
        copyIfMissing("/assets/utilis/README.txt", new File(root, "README.txt"));
        BackgroundManager.INSTANCE.init(root);
    }

    public static void init() {
        MinecraftForge.EVENT_BUS.register(BackgroundManager.INSTANCE);
        MinecraftForge.EVENT_BUS.register(new ConfigEvents());
        if (net.Utilis.client.font.FontSystem.enabled()) {
            net.Utilis.client.font.FontSystem.preload();
        }
        net.Utilis.client.chat.ChatHistory.register();
        net.Utilis.client.hud.HudHider.register();
        net.Utilis.client.hud.MenuHider.register();
        net.minecraftforge.client.ClientCommandHandler.instance.registerCommand(new net.Utilis.client.toast.ToastCommand());
        MinecraftForge.EVENT_BUS.register(new net.Utilis.client.background.ScreenBackdrops());
        if (Loader.isModLoaded("celeritas")) {
            try {
                net.Utilis.compat.celeritas.CeleritasCompat.register();
                UtilisLog.info("Celeritas detected: added the Utilis page to its options screen");
            } catch (Throwable t) {
                UtilisLog.error("Celeritas integration failed; use utilis.cfg instead", t);
            }
        } else {
            UtilisLog.info("Celeritas not installed: no in-game options page, edit utilis.cfg");
        }
        ((IReloadableResourceManager) Minecraft.getMinecraft().getResourceManager())
                .registerReloadListener(new IResourceManagerReloadListener() {
                    @Override
                    public void onResourceManagerReload(IResourceManager manager) {
                        UtilisText.injectIntoMinecraft(); // runs after the language manager has reloaded
                        BackgroundManager.INSTANCE.requestReload(); // F3+T
                        net.Utilis.client.font.FontSystem.reload(); // the font folder is read again
                    }
                });
    }

    /** 0.1.1 development builds used utilis/slideshow and utilis/panoramas; everything now lives in utilis/MainMenu. */
    private static void migrateOldFolders(File root) {
        new File(root, "MainMenu").mkdirs();
        moveDir(new File(root, "slideshow"), new File(root, "MainMenu/slideshow"));
        moveDir(new File(root, "panoramas"), new File(root, "MainMenu/panorama"));
    }

    private static void moveDir(File from, File to) {
        if (!from.isDirectory()) {
            return;
        }
        String[] existing = to.list();
        if (existing != null && existing.length > 0) {
            return;
        }
        try {
            if (to.exists()) {
                to.delete();
            }
            Files.move(from.toPath(), to.toPath());
            UtilisLog.info("Moved {} to {}", from, to);
        } catch (IOException e) {
            UtilisLog.warn("Could not move {} to {}", from, to, e);
        }
    }

    private static void copyIfMissing(String resource, File target) {
        if (target.exists()) {
            return;
        }
        InputStream in = UtilisClient.class.getResourceAsStream(resource);
        if (in == null) {
            return;
        }
        try {
            Files.copy(in, target.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            UtilisLog.warn("Could not write {}", target, e);
        } finally {
            try {
                in.close();
            } catch (IOException ignored) {
            }
        }
    }
}
