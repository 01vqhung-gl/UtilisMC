package net.Utilis.client;

import net.Utilis.client.background.BackgroundManager;
import net.Utilis.client.font.FontSystem;
import net.Utilis.client.background.MainMenuMode;
import net.Utilis.client.background.PanoramaMotion;
import net.Utilis.client.background.MainMenuRenderer;
import net.minecraftforge.common.config.ConfigCategory;
import net.minecraftforge.common.config.ConfigElement;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;
import net.minecraftforge.fml.client.config.GuiConfigEntries;
import net.minecraftforge.fml.client.config.DummyConfigElement.DummyCategoryElement;
import net.minecraftforge.fml.client.config.IConfigElement;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Settings stored in {@code utilis/utilis.cfg}. Also the data object edited by the optional Celeritas page.
 * <p>
 * Brightness, zoom and speed are stored as whole percentages (integer properties), because Forge's config
 * screen shows float properties as rounded integers and cannot show a unit.
 */
public final class UtilisConfig {

    public static final UtilisConfig INSTANCE = new UtilisConfig();
    private static final String CAT = "general";
    private static final String MM = "mainmenu";
    private static final String HUD = "hud";
    private static final String PANO = "panorama";
    private static final String FONT = "font";
    private static final String DEBUG = "debug";
    private static final String CHAT = "chat";
    private static final String SOUND = "sound";
    private static final List<String> PANO_ORDER = Arrays.asList("motion", "yawSpeed", "swayRange", "swayPeriod",
            "driftRange", "driftSpeed", "pitchBase", "pitchRange", "pitchPeriod", "rollRange", "breathePercent",
            "mouseParallax", "randomStart");
    private static final List<String> MM_ORDER = Arrays.asList("mode", "background", "brightnessPercent", "overlayPercent",
            "zoomPercent", "speedPercent", "fpsLimit", "panoramaSet", "panoramaBlur", "slideshowInterval",
            "slideshowFade", "slideshowShuffle");
    private static final List<String> ORDER = Arrays.asList(
            "useMainMenuBackground", "enabled", "background", "brightnessPercent", "zoomPercent", "speedPercent", "worldTransparent", "worldListDimPercent", "worldBlurPercent", "worldBlurFadeMs", "menuFpsLimit", "safetyMarker");

    public boolean enabled = true;
    /** File name inside the backgrounds folder; empty = first supported file. */
    public String background = "";
    /** 0.5 = 50 %. */
    public float brightness = 0.5f;
    /** FPS cap while a shader/image background is shown in a menu without a world. 0 = leave vanilla's value. */
    public int menuFpsLimit = 0;
    /** Outside a world, every dirt screen shows the main menu background. */
    public boolean useMenuBackground = false;
    /** Inside a world, dirt screens are transparent (the world shows through). */
    public boolean worldTransparent = false;
    /** Darkness (0-100) of the middle of lists on transparent in-world screens; 0 = fully transparent. */
    public int worldListDim = 50;
    /** Blur (0-100) of the world behind GUIs opened in a world; 0 = off. */
    public int worldBlur = 0;
    /** Fade-in/out time of the world blur in milliseconds. */
    public int worldBlurFadeMs = 200;
    /** Blur (0-100) of the world behind inventories, chests and chat; 0 = off. Separate from {@link #worldBlur}. */
    public int hudBlur = 0;
    /** Fade-in/out time of the HUD-screen blur in milliseconds. */
    public int hudBlurFadeMs = 200;
    /** 1.0 = normal, above zooms in, below zooms out. */
    public float zoom = 1.0f;
    /** Animation speed multiplier for shaders; 0 freezes the animation. */
    public float speed = 1.0f;
    public boolean safetyMarker = true;

    // ---- Main menu (category "mainmenu"); independent of the GUI background values above ----
    public MainMenuMode mmMode = MainMenuMode.VANILLA;
    /** File name from the backgrounds folder used in BACKGROUND mode; empty = first supported file. */
    public String mmBackground = "";
    public float mmBrightness = 1.0f;
    /** Strength of vanilla's white/dark gradient overlay on the main menu, 0..100 (100 = vanilla). */
    public int mmOverlay = 100;
    public float mmZoom = 1.0f;
    public float mmSpeed = 1.0f;
    public int mmFpsLimit = 0;
    /** "auto", "vanilla" or a sub-folder of utilis/MainMenu/panorama. */
    public String mmPanoramaSet = "auto";
    /** 0..100 blur of the panorama (done with mipmaps, practically free). */
    public int mmPanoramaBlur = 0;
    public int mmSlideInterval = 10;
    // ---- Panorama motion (category "panorama"); used when the main menu mode is panorama ----
    public PanoramaMotion panoMotion = PanoramaMotion.SPIN;
    /** SPIN: turning speed in tenths of a degree per second (20 = vanilla 2 deg/s), negative = the other way. */
    public int panoYawSpeed = 20;
    public int panoSwayRange = 45;
    public int panoSwayPeriod = 60;
    public int panoDriftRange = 60;
    public int panoDriftSpeed = 100;
    public int panoPitchBase = 20;
    public int panoPitchRange = 25;
    public int panoPitchPeriod = 126;
    public int panoRoll = 0;
    public int panoBreathe = 0;
    public int panoMouse = 0;
    public boolean panoRandomStart = false;
    // ---- Font (category "font") ----
    /** "vanilla" (the unchanged 1.12.2 font) or the name of a folder in utilis/Font. */
    public volatile String fontSet = "vanilla";

    // ---- Debug (category "debug", not shown in any screen; edit utilis.cfg) ----
    /** Writes [perf] timing lines (screen opening, loading, GPU uploads...) to utilis/latest.log. Off by default. */
    public volatile boolean perfLog = false;
    // ---- Chat (category "chat") ----
    public volatile boolean chatSuggest = true;
    public volatile int chatSuggestRows = 7;
    public volatile boolean chatGhost = true;
    public volatile boolean chatHistory = true;
    public volatile int chatHistoryLimit = 500;
    public volatile boolean chatSearch = true;
    public volatile int chatSearchDim = 85;
    public volatile boolean chatSearchHideChat = true;

    // ---- Sound (category "sound") ----
    /** Per-sound volume sliders ("Individual Sounds" in the sound options). */
    public volatile boolean soundVolumes = true;
    // ---- HUD (category "hud") ----
    public boolean hudHideWithGui = true;
    public boolean hudKeepChat = true;
    /** F1 outside a world hides the screen's buttons and overlays and leaves only the background. */
    public boolean hudMenuF1 = true;
    /** Strength of the dark gradient behind in-world GUIs, in percent (100 = vanilla). */
    public int hudGuiDim = 100;
    /** Modern toasts: text toasts resize to their content and wrap long text instead of cutting it. */
    public volatile boolean hudToastModern = true;
    /** Widest a modern toast may become, in GUI pixels; longer text wraps onto more lines. */
    public volatile int hudToastMaxWidth = 200;
    public int mmSlideFade = 1;
    public boolean mmSlideShuffle = false;

    private File file;
    private Configuration cfg;
    private long stamp;

    private UtilisConfig() {
    }

    public synchronized void init(File root) {
        file = new File(root, "utilis.cfg");
        cfg = new Configuration(file);
        load();
    }

    public synchronized void load() {
        cfg.load();
        read();
    }

    /** Re-reads the fields after the Forge config screen changed the properties. */
    public synchronized void applyFromGui() {
        read();
    }

    /** Converts the 0.1.0 float properties (brightness, zoom, speed) to percentages. */
    private boolean migrate(String legacy, String current) {
        ConfigCategory cat = cfg.getCategory(CAT);
        if (!cat.containsKey(legacy)) {
            return false;
        }
        if (!cat.containsKey(current)) {
            try {
                double v = Double.parseDouble(cat.get(legacy).getString().trim());
                Property p = cfg.get(CAT, current, "0", null, Property.Type.INTEGER);
                p.set((int) Math.round(v * 100.0));
            } catch (NumberFormatException ignored) {
                // fall back to the default
            }
        }
        cat.remove(legacy);
        return true;
    }

    private void read() {
        boolean migrated = migrate("brightness", "brightnessPercent");
        migrated |= migrate("zoom", "zoomPercent");
        migrated |= migrate("speed", "speedPercent");

        enabled = cfg.getBoolean("enabled", CAT, true,
                "Master switch. When false the vanilla dirt background is used.");
        String bg = cfg.getString("background", CAT, "auto",
                "File name inside the 'backgrounds' folder (e.g. plasma.fsh or wallpaper.png). "
                        + "'auto' (or empty) = the first supported file in alphabetical order.").trim();
        background = bg.equalsIgnoreCase("auto") ? "" : bg;
        brightness = cfg.getInt("brightnessPercent", CAT, 50, 0, 200,
                "Brightness in percent. Vanilla darkens the dirt texture heavily; 50 keeps text readable.") / 100.0f;
        zoom = cfg.getInt("zoomPercent", CAT, 100, 25, 400,
                "Zoom of the background around the screen centre, in percent. 100 = normal, above zooms in, "
                        + "below zooms out. Shaders are re-rendered at the new scale, so they stay sharp.") / 100.0f;
        speed = cfg.getInt("speedPercent", CAT, 100, 0, 400,
                "Animation speed of shaders, in percent. 100 = normal, 0 = frozen, 200 = twice as fast. "
                        + "Does not affect images.") / 100.0f;
        useMenuBackground = cfg.getBoolean("useMainMenuBackground", CAT, false,
                "Outside a world, show the Main Menu background (shader, image, panorama or slideshow, as set in the "
                        + "Main Menu settings) behind every screen that vanilla draws with the dirt texture. "
                        + "Screens opened in a world are not affected.");
        worldTransparent = cfg.getBoolean("worldTransparent", CAT, false,
                "Inside a world, screens that vanilla draws with the dirt texture (Controls, Language, Resource Packs, "
                        + "Statistics...) get no background at all, so the world shows through.");
        worldListDim = cfg.getInt("worldListDimPercent", CAT, 50, 0, 100,
                "Darkness in percent of the middle of lists (Controls, Statistics, Language...) when Transparent GUIs In World "
                        + "is on. Vanilla draws a dark panel there to keep the text readable. 0 = fully transparent, "
                        + "100 = black.");
        worldBlur = cfg.getInt("worldBlurPercent", CAT, 0, 0, 100,
                "Blur in percent of the world behind screens opened in a world (not inventories, books or chat; those use the HUD blur). 0 = off.");
        worldBlurFadeMs = cfg.getInt("worldBlurFadeMs", CAT, 200, 0, 2000,
                "Time in milliseconds the world blur takes to fade in when a screen opens and to fade out when it closes. "
                        + "0 = instant.");
        menuFpsLimit = cfg.getInt("menuFpsLimit", CAT, 0, 0, 240,
                "FPS cap while the custom background is shown on a screen without a world (main menu, world list...). "
                        + "0 = do not change the game's own limit. Lower values save GPU with heavy shaders.");
        safetyMarker = cfg.getBoolean("safetyMarker", CAT, true,
                "Skip a shader automatically if the previous session died while it was running (GPU hang protection).");
        cfg.setCategoryPropertyOrder(CAT, ORDER);
        readMainMenu();
        readPanorama();
        readHud();
        readFont();
        readChat();
        readSound();
        decorate();
        if (migrated || cfg.hasChanged()) {
            cfg.save();
        }
        stamp = file.lastModified();
    }

    private void readPanorama() {
        panoMotion = PanoramaMotion.parse(cfg.getString("motion", PANO, "spin",
                "How the panorama camera turns: spin (endless, constant speed; the default matches vanilla), sway "
                        + "(smooth swing left and right), drift (slow wandering that practically never repeats) or still."));
        panoYawSpeed = cfg.getInt("yawSpeed", PANO, 20, -300, 300,
                "Spin: turning speed in tenths of a degree per second (20 = 2 deg/s like vanilla). Negative turns the other way.");
        panoSwayRange = cfg.getInt("swayRange", PANO, 45, 5, 180,
                "Sway: how far the camera swings to each side, in degrees.");
        panoSwayPeriod = cfg.getInt("swayPeriod", PANO, 60, 10, 600,
                "Sway: seconds for one full swing (left, right and back).");
        panoDriftRange = cfg.getInt("driftRange", PANO, 60, 5, 180,
                "Drift: how far the camera may wander from the start heading, in degrees.");
        panoDriftSpeed = cfg.getInt("driftSpeed", PANO, 100, 10, 400,
                "Drift: speed of the wandering in percent.");
        panoPitchBase = cfg.getInt("pitchBase", PANO, 20, -80, 80,
                "Looking up/down angle the camera is centred on, in degrees (vanilla 20).");
        panoPitchRange = cfg.getInt("pitchRange", PANO, 25, 0, 60,
                "How far the camera nods up and down around that angle, in degrees (vanilla 25). 0 = fixed angle.");
        panoPitchPeriod = cfg.getInt("pitchPeriod", PANO, 126, 10, 600,
                "Seconds for one full nod up and down (vanilla about 126).");
        panoRoll = cfg.getInt("rollRange", PANO, 0, 0, 15,
                "Gentle tilt of the horizon to each side, in degrees. 0 = off.");
        panoBreathe = cfg.getInt("breathePercent", PANO, 0, 0, 30,
                "Slow zoom in and out (a 16 second cycle), in percent. 0 = off.");
        panoMouse = cfg.getInt("mouseParallax", PANO, 0, -100, 100,
                "The view leans towards the mouse cursor, in percent of the maximum lean. Negative leans away. 0 = off.");
        panoRandomStart = cfg.getBoolean("randomStart", PANO, false,
                "Start every game from a random heading and phase instead of always from the same view.");
        cfg.setCategoryPropertyOrder(PANO, PANO_ORDER);
        ConfigCategory c = cfg.getCategory(PANO);
        c.get("motion").setLanguageKey("utilis.pano.motion");
        slider(c.get("yawSpeed"), "utilis.pano.yaw_speed");
        slider(c.get("swayRange"), "utilis.pano.sway_range");
        slider(c.get("swayPeriod"), "utilis.pano.sway_period");
        slider(c.get("driftRange"), "utilis.pano.drift_range");
        slider(c.get("driftSpeed"), "utilis.pano.drift_speed");
        slider(c.get("pitchBase"), "utilis.pano.pitch_base");
        slider(c.get("pitchRange"), "utilis.pano.pitch_range");
        slider(c.get("pitchPeriod"), "utilis.pano.pitch_period");
        slider(c.get("rollRange"), "utilis.pano.roll");
        slider(c.get("breathePercent"), "utilis.pano.breathe");
        slider(c.get("mouseParallax"), "utilis.pano.mouse");
        c.get("randomStart").setLanguageKey("utilis.pano.random_start");
    }

    private void readFont() {
        // 2.0.0 replaced the vanilla/extended switch ("style") with a choice of font folders.
        ConfigCategory fontCat = cfg.getCategory(FONT);
        if (fontCat.containsKey("style")) {
            cfg.removeCategory(fontCat);
        }
        String set = cfg.getString("set", FONT, "vanilla",
                "vanilla = the unchanged 1.12.2 font. Otherwise the name of a folder in utilis/Font that holds a default.json "
                        + "(font providers, like modern Minecraft) and the PNG sheets it names: thick glyphs for Latin letters "
                        + "including Vietnamese, Greek, Cyrillic, Armenian, Georgian, Hebrew, runes and many symbols; "
                        + "characters without one (CJK, Arabic, ...) use Unifont. Force Unicode Font off keeps the thick "
                        + "glyphs, on draws everything thin from Unifont, also for languages that 1.12.2 switches to "
                        + "Unicode by itself, such as Vietnamese.").trim();
        fontSet = set.isEmpty() ? FontSystem.VANILLA : set;
        cfg.setCategoryPropertyOrder(FONT, Arrays.asList("set"));
        cfg.getCategory(FONT).get("set").setLanguageKey("utilis.font.set");
        perfLog = cfg.getBoolean("perfLog", DEBUG, false,
                "Write [perf] lines to utilis/latest.log: how long screens take to open and draw their first frames, shader "
                        + "compiles, image decodes, GPU uploads... Only needed to look for hitches; off by default.");
    }

    private void readChat() {
        chatSuggest = cfg.getBoolean("commandSuggestions", CHAT, true,
                "Like modern Minecraft: while you type a command in the chat, a small list of suggestions appears above the "
                        + "input line. Up/Down or the mouse wheel select, Tab or a click inserts the selection, Escape hides the "
                        + "list. Tab no longer prints every match into the chat history. false = vanilla 1.12.2 behaviour.");
        chatSuggestRows = cfg.getInt("suggestionRows", CHAT, 7, 3, 12,
                "Number of suggestions visible at once; longer lists scroll.");
        chatGhost = cfg.getBoolean("ghostText", CHAT, true,
                "Show the rest of the selected suggestion in grey after the cursor.");
        chatHistory = cfg.getBoolean("keepHistory", CHAT, true,
                "Keep the chat history when you leave a world or server and when you restart the game: the messages are saved to "
                        + "utilis/chat_history.log and shown again (as old lines, visible while the chat is open) when you join. "
                        + "Also lifts vanilla's limit of 100 chat lines.");
        chatHistoryLimit = cfg.getInt("historyLimit", CHAT, 500, 100, 3000,
                "Number of messages kept (in the chat and in the saved file).");
        chatSearch = cfg.getBoolean("search", CHAT, true,
                "Ctrl+F in the chat opens a search through the saved history: every word must appear in the message, case does "
                        + "not matter. Mouse wheel / Page Up / Page Down scroll, a click copies the message, Escape closes. "
                        + "Needs keepHistory.");
        chatSearchDim = cfg.getInt("searchDimPercent", CHAT, 85, 0, 100,
                "Darkness of the search panel in percent: 0 = transparent, 100 = black.");
        chatSearchHideChat = cfg.getBoolean("searchHideChat", CHAT, true,
                "Hide the normal chat lines behind the search panel while the search is open.");
        cfg.setCategoryPropertyOrder(CHAT, Arrays.asList("commandSuggestions", "suggestionRows", "ghostText",
                "keepHistory", "historyLimit", "search", "searchDimPercent", "searchHideChat"));
        ConfigCategory c = cfg.getCategory(CHAT);
        c.get("commandSuggestions").setLanguageKey("utilis.chat.suggest");
        slider(c.get("suggestionRows"), "utilis.chat.rows");
        c.get("ghostText").setLanguageKey("utilis.chat.ghost");
        c.get("keepHistory").setLanguageKey("utilis.chat.history");
        slider(c.get("historyLimit"), "utilis.chat.history_limit");
        c.get("search").setLanguageKey("utilis.chat.search");
        slider(c.get("searchDimPercent"), "utilis.chat.search_dim");
        c.get("searchHideChat").setLanguageKey("utilis.chat.search_hide");
    }

    private void readSound() {
        soundVolumes = cfg.getBoolean("individualSounds", SOUND, true,
                "Adds an \"Individual Sounds\" button to the sound options with a volume slider (0-200 %) for every sound of the "
                        + "game, including modded ones, on top of the category sliders. The values are saved in "
                        + "utilis/sound_volumes.json. A boost above 100 % only has an effect while the sound is not already at the "
                        + "maximum volume. false = vanilla behaviour.");
        cfg.setCategoryPropertyOrder(SOUND, Arrays.asList("individualSounds"));
        cfg.getCategory(SOUND).get("individualSounds").setLanguageKey("utilis.sound.enable");
    }

    private void readHud() {
        hudHideWithGui = cfg.getBoolean("hideWithGui", HUD, true,
                "Like modern Minecraft: when the HUD is hidden with F1 it stays hidden while a GUI (chat, inventory...) "
                        + "is open. Vanilla 1.12.2 shows the HUD again as soon as a GUI opens.");
        hudKeepChat = cfg.getBoolean("keepChat", HUD, true,
                "Keep the chat history visible while the HUD is forced hidden.");
        hudMenuF1 = cfg.getBoolean("hideMenuWithF1", HUD, true,
                "Outside a world, F1 hides the buttons, texts and overlays of the screen (main menu, options, ...) and "
                        + "shows only its background, like F1 hides the HUD in a world. ESC or F1 brings them back.");
        hudGuiDim = cfg.getInt("guiDimPercent", HUD, 100, 0, 150,
                "Strength in percent of the dark gradient vanilla draws behind a GUI opened in a world (inventory, chat, ...). "
                        + "100 = vanilla, 0 = no dimming, above 100 = darker.");
        hudBlur = cfg.getInt("blurPercent", HUD, 0, 0, 100,
                "Blur in percent of the world behind screens that show the HUD side of the game: inventories, chests, "
                        + "other containers and chat. Independent from the world blur of the Backgrounds page. 0 = off.");
        hudBlurFadeMs = cfg.getInt("blurFadeMs", HUD, 200, 0, 2000,
                "Time in milliseconds this blur takes to fade in when the screen opens and to fade out when it closes. "
                        + "0 = instant.");
        hudToastModern = cfg.getBoolean("modernToasts", HUD, true,
                "Like modern Minecraft: text toasts (narrator, notifications from Utilis and from mods that use them) resize "
                        + "to their content and wrap long text onto several lines. Vanilla 1.12.2 has one fixed size and cuts long text.");
        hudToastMaxWidth = cfg.getInt("toastMaxWidth", HUD, 200, 160, 400,
                "Widest a modern toast may become, in GUI pixels. Text longer than this wraps onto more lines.");
        cfg.setCategoryPropertyOrder(HUD, Arrays.asList("hideWithGui", "keepChat", "guiDimPercent", "blurPercent", "blurFadeMs", "hideMenuWithF1", "modernToasts", "toastMaxWidth"));
        ConfigCategory c = cfg.getCategory(HUD);
        c.get("hideWithGui").setLanguageKey("utilis.hud.hide_with_gui");
        c.get("keepChat").setLanguageKey("utilis.hud.keep_chat");
        c.get("hideMenuWithF1").setLanguageKey("utilis.hud.menu_f1");
        slider(c.get("guiDimPercent"), "utilis.hud.gui_dim");
        slider(c.get("blurPercent"), "utilis.hud.blur");
        slider(c.get("blurFadeMs"), "utilis.hud.blur_fade");
        c.get("modernToasts").setLanguageKey("utilis.hud.toast_modern");
        slider(c.get("toastMaxWidth"), "utilis.hud.toast_width");
    }

    private void readMainMenu() {
        mmMode = MainMenuMode.parse(cfg.getString("mode", MM, "vanilla",
                "What the main menu shows instead of the panorama: vanilla, background (a shader or image from the "
                        + "'backgrounds' folder), panorama (your own 6 images, or the vanilla ones with blur/zoom/speed) "
                        + "or slideshow (images from the 'slideshow' folder)."));
        String bg = cfg.getString("background", MM, "auto",
                "Background mode: file name inside the 'backgrounds' folder. 'auto' = first supported file.").trim();
        mmBackground = bg.equalsIgnoreCase("auto") ? "" : bg;
        mmBrightness = cfg.getInt("brightnessPercent", MM, 100, 0, 200,
                "Brightness in percent (background, panorama and slideshow modes).") / 100.0f;
        mmOverlay = cfg.getInt("overlayPercent", MM, 100, 0, 100,
                "Strength in percent of the whitish/dark gradient that vanilla draws over the main menu background. "
                        + "100 = vanilla, 0 = no overlay (clearest picture). Only applies while a custom mode is shown.");
        mmZoom = cfg.getInt("zoomPercent", MM, 100, 25, 400,
                "Zoom in percent (background and panorama modes). 100 = normal.") / 100.0f;
        mmSpeed = cfg.getInt("speedPercent", MM, 100, 0, 400,
                "Animation speed in percent: shader time (background mode) or camera rotation (panorama mode). 0 = frozen.") / 100.0f;
        mmFpsLimit = cfg.getInt("fpsLimit", MM, 0, 0, 240,
                "FPS cap while the main menu is shown with a custom mode. 0 = do not change the game's own limit.");
        String set = cfg.getString("panoramaSet", MM, "auto",
                "Panorama mode: 'auto' = the six images panorama_0 to panorama_5 (.png/.jpg) placed in MainMenu/panorama "
                        + "(vanilla faces if they are not all there), 'vanilla', or the name of a sub-folder of MainMenu/panorama "
                        + "that contains the six images.").trim();
        mmPanoramaSet = set.isEmpty() ? "auto" : set;
        mmPanoramaBlur = cfg.getInt("panoramaBlur", MM, 0, 0, 100,
                "Panorama blur in percent. Uses mipmaps, so it costs nothing (vanilla blurs with 8 extra passes).");
        mmSlideInterval = cfg.getInt("slideshowInterval", MM, 10, 3, 300,
                "Seconds each image stays on screen.");
        mmSlideFade = cfg.getInt("slideshowFade", MM, 1, 0, 5,
                "Cross-fade duration in seconds. 0 = instant switch.");
        mmSlideShuffle = cfg.getBoolean("slideshowShuffle", MM, false,
                "Show the slideshow images in random order.");
        cfg.setCategoryPropertyOrder(MM, MM_ORDER);
        ConfigCategory c = cfg.getCategory(MM);
        c.get("mode").setLanguageKey("utilis.mm.mode");
        c.get("background").setLanguageKey("utilis.mm.background");
        slider(c.get("brightnessPercent"), "utilis.config.brightness");
        slider(c.get("overlayPercent"), "utilis.mm.overlay");
        slider(c.get("zoomPercent"), "utilis.config.zoom");
        slider(c.get("speedPercent"), "utilis.config.speed");
        slider(c.get("fpsLimit"), "utilis.mm.fps_limit");
        c.get("panoramaSet").setLanguageKey("utilis.mm.panorama_set");
        slider(c.get("panoramaBlur"), "utilis.mm.panorama_blur");
        slider(c.get("slideshowInterval"), "utilis.mm.slide_interval");
        slider(c.get("slideshowFade"), "utilis.mm.slide_fade");
        c.get("slideshowShuffle").setLanguageKey("utilis.mm.slide_shuffle");
    }

    /** Language keys and slider widgets for the Forge config screen (Mods > Utilis > Config). */
    private void decorate() {
        ConfigCategory c = cfg.getCategory(CAT);
        c.get("enabled").setLanguageKey("utilis.option.enabled");
        c.get("background").setLanguageKey("utilis.option.background");
        c.get("safetyMarker").setLanguageKey("utilis.option.safety_marker");
        c.get("useMainMenuBackground").setLanguageKey("utilis.bg.main_menu");
        c.get("worldTransparent").setLanguageKey("utilis.bg.world_transparent");
        slider(c.get("worldListDimPercent"), "utilis.bg.list_dim");
        slider(c.get("worldBlurPercent"), "utilis.bg.world_blur");
        slider(c.get("worldBlurFadeMs"), "utilis.bg.world_blur_fade");
        slider(c.get("brightnessPercent"), "utilis.config.brightness");
        slider(c.get("zoomPercent"), "utilis.config.zoom");
        slider(c.get("speedPercent"), "utilis.config.speed");
        slider(c.get("menuFpsLimit"), "utilis.config.fps_limit");
    }

    private static void slider(Property p, String languageKey) {
        p.setLanguageKey(languageKey);
        p.setConfigEntryClass(GuiConfigEntries.NumberSliderEntry.class);
    }

    /** Elements shown by the Forge config screen; the background property cycles through the files present. */
    public synchronized List<IConfigElement> elements() {
        // Re-apply ranges, comments and language keys: other code paths may have reset them.
        read();
        List<String> values = new ArrayList<String>();
        values.add("auto");
        values.addAll(BackgroundManager.INSTANCE.listFiles());
        String[] files = values.toArray(new String[0]);
        cfg.getCategory(CAT).get("background").setValidValues(files);
        ConfigCategory mm = cfg.getCategory(MM);
        mm.get("background").setValidValues(files);
        mm.get("mode").setValidValues(new String[] {"vanilla", "background", "panorama", "slideshow"});
        List<String> sets = new ArrayList<String>();
        sets.add("auto");
        sets.add("vanilla");
        sets.addAll(MainMenuRenderer.INSTANCE.listPanoramaSets());
        mm.get("panoramaSet").setValidValues(sets.toArray(new String[0]));
        cfg.getCategory(PANO).get("motion").setValidValues(new String[] {"spin", "sway", "drift", "still"});
        List<String> fonts = new ArrayList<String>();
        fonts.add(FontSystem.VANILLA);
        fonts.addAll(FontSystem.listFonts());
        cfg.getCategory(FONT).get("set").setValidValues(fonts.toArray(new String[0]));
        List<IConfigElement> top = new ArrayList<IConfigElement>();
        top.add(new DummyCategoryElement("guiBackgrounds", "utilis.category.gui",
                new ConfigElement(cfg.getCategory(CAT)).getChildElements()));
        top.add(new DummyCategoryElement("mainMenu", "utilis.category.mainmenu",
                new ConfigElement(mm).getChildElements()));
        top.add(new DummyCategoryElement("panoramaMotion", "utilis.category.panorama",
                new ConfigElement(cfg.getCategory(PANO)).getChildElements()));
        top.add(new DummyCategoryElement("font", "utilis.category.font",
                new ConfigElement(cfg.getCategory(FONT)).getChildElements()));
        top.add(new DummyCategoryElement("chat", "utilis.category.chat",
                new ConfigElement(cfg.getCategory(CHAT)).getChildElements()));
        List<IConfigElement> soundElements = new ArrayList<IConfigElement>(
                new ConfigElement(cfg.getCategory(SOUND)).getChildElements());
        soundElements.add(new DummyCategoryElement("individualSoundsScreen", "utilis.sound.button",
                net.Utilis.client.gui.SoundScreenEntry.class));
        top.add(new DummyCategoryElement("sound", "utilis.category.sound", soundElements));
        top.add(new DummyCategoryElement("hud", "utilis.category.hud",
                new ConfigElement(cfg.getCategory(HUD)).getChildElements()));
        return top;
    }

    /**
     * Writes the current values (used by the in-game options page). Properties are updated in place;
     * {@code Configuration.get(...)} must not be used here because it resets comments and ranges.
     */
    public synchronized void write() {
        ConfigCategory c = cfg.getCategory(CAT);
        c.get("enabled").set(enabled);
        c.get("background").set(background.isEmpty() ? "auto" : background);
        c.get("brightnessPercent").set(Math.round(brightness * 100.0f));
        c.get("zoomPercent").set(Math.round(zoom * 100.0f));
        c.get("speedPercent").set(Math.round(speed * 100.0f));
        c.get("menuFpsLimit").set(menuFpsLimit);
        c.get("useMainMenuBackground").set(useMenuBackground);
        c.get("worldTransparent").set(worldTransparent);
        c.get("worldListDimPercent").set(worldListDim);
        c.get("worldBlurPercent").set(worldBlur);
        c.get("worldBlurFadeMs").set(worldBlurFadeMs);
        c.get("safetyMarker").set(safetyMarker);
        ConfigCategory m = cfg.getCategory(MM);
        m.get("mode").set(mmMode.id());
        m.get("background").set(mmBackground.isEmpty() ? "auto" : mmBackground);
        m.get("brightnessPercent").set(Math.round(mmBrightness * 100.0f));
        m.get("overlayPercent").set(mmOverlay);
        m.get("zoomPercent").set(Math.round(mmZoom * 100.0f));
        m.get("speedPercent").set(Math.round(mmSpeed * 100.0f));
        m.get("fpsLimit").set(mmFpsLimit);
        m.get("panoramaSet").set(mmPanoramaSet);
        m.get("panoramaBlur").set(mmPanoramaBlur);
        m.get("slideshowInterval").set(mmSlideInterval);
        m.get("slideshowFade").set(mmSlideFade);
        m.get("slideshowShuffle").set(mmSlideShuffle);
        ConfigCategory p = cfg.getCategory(PANO);
        p.get("motion").set(panoMotion.id());
        p.get("yawSpeed").set(panoYawSpeed);
        p.get("swayRange").set(panoSwayRange);
        p.get("swayPeriod").set(panoSwayPeriod);
        p.get("driftRange").set(panoDriftRange);
        p.get("driftSpeed").set(panoDriftSpeed);
        p.get("pitchBase").set(panoPitchBase);
        p.get("pitchRange").set(panoPitchRange);
        p.get("pitchPeriod").set(panoPitchPeriod);
        p.get("rollRange").set(panoRoll);
        p.get("breathePercent").set(panoBreathe);
        p.get("mouseParallax").set(panoMouse);
        p.get("randomStart").set(panoRandomStart);
        cfg.getCategory(FONT).get("set").set(fontSet);
        cfg.getCategory(DEBUG).get("perfLog").set(perfLog);
        ConfigCategory ch = cfg.getCategory(CHAT);
        ch.get("commandSuggestions").set(chatSuggest);
        ch.get("suggestionRows").set(chatSuggestRows);
        ch.get("ghostText").set(chatGhost);
        ch.get("keepHistory").set(chatHistory);
        ch.get("historyLimit").set(chatHistoryLimit);
        ch.get("search").set(chatSearch);
        ch.get("searchDimPercent").set(chatSearchDim);
        ch.get("searchHideChat").set(chatSearchHideChat);
        cfg.getCategory(SOUND).get("individualSounds").set(soundVolumes);
        ConfigCategory h = cfg.getCategory(HUD);
        h.get("hideWithGui").set(hudHideWithGui);
        h.get("keepChat").set(hudKeepChat);
        h.get("hideMenuWithF1").set(hudMenuF1);
        h.get("guiDimPercent").set(hudGuiDim);
        h.get("blurPercent").set(hudBlur);
        h.get("blurFadeMs").set(hudBlurFadeMs);
        h.get("modernToasts").set(hudToastModern);
        h.get("toastMaxWidth").set(hudToastMaxWidth);
        cfg.save();
        stamp = file.lastModified();
    }

    public synchronized boolean changedOnDisk() {
        return file != null && file.lastModified() != stamp;
    }
}
