package net.Utilis.compat.celeritas;

import com.google.common.collect.ImmutableList;
import net.Utilis.Reference;
import net.Utilis.client.UtilisConfig;
import net.Utilis.client.background.BackgroundManager;
import net.Utilis.client.background.MainMenuMode;
import net.Utilis.client.background.PanoramaMotion;
import net.Utilis.client.font.FontSystem;
import net.Utilis.client.background.MainMenuRenderer;
import net.Utilis.client.UtilisText;
import org.embeddedt.embeddium.impl.gui.framework.TextComponent;
import org.taumc.celeritas.api.OptionGUIConstructionEvent;
import org.taumc.celeritas.api.options.OptionIdentifier;
import org.taumc.celeritas.api.options.control.CyclingControl;
import org.taumc.celeritas.api.options.control.SliderControl;
import org.taumc.celeritas.api.options.control.TickBoxControl;
import org.taumc.celeritas.api.options.structure.OptionGroup;
import org.taumc.celeritas.api.options.structure.OptionImpl;
import org.taumc.celeritas.api.options.structure.OptionPage;

import java.util.ArrayList;
import java.util.List;

/** Builds the "Utilis" page of the Celeritas options screen. */
public final class UtilisOptionPages {

    private static final UtilisOptionsStorage STORAGE = new UtilisOptionsStorage();
    private static final OptionIdentifier<Void> PAGE = OptionIdentifier.create(Reference.MOD_ID, "backgrounds");
    private static final OptionIdentifier<Void> HUD_PAGE = OptionIdentifier.create(Reference.MOD_ID, "hud");
    private static final OptionIdentifier<Void> PANO_PAGE = OptionIdentifier.create(Reference.MOD_ID, "panorama");
    private static final OptionIdentifier<Void> CHAT_PAGE = OptionIdentifier.create(Reference.MOD_ID, "chat");
    private static final OptionIdentifier<Void> FONT_PAGE = OptionIdentifier.create(Reference.MOD_ID, "font");
    private static final OptionIdentifier<Void> MM_PAGE = OptionIdentifier.create(Reference.MOD_ID, "mainmenu");

    private UtilisOptionPages() {
    }

    public static void onConstruct(OptionGUIConstructionEvent event) {
        event.addPage(backgrounds());
        event.addPage(mainMenu());
        event.addPage(panorama());
        event.addPage(font());
        event.addPage(chat());
        event.addPage(hud());
    }

    private static TextComponent text(String key) {
        return TextComponent.literal(UtilisText.format(key));
    }

    private static OptionGroup.Builder group(String id) {
        return OptionGroup.createBuilder().setId(OptionIdentifier.create(Reference.MOD_ID, id));
    }

    public static OptionPage backgrounds() {
        List<OptionGroup> groups = new ArrayList<OptionGroup>();

        OptionImpl<UtilisConfig, Boolean> enabled = OptionImpl.createBuilder(boolean.class, STORAGE)
                .setId(OptionIdentifier.create(Reference.MOD_ID, "enabled", boolean.class))
                .setName(text("utilis.option.enabled"))
                .setTooltip(text("utilis.option.enabled.tooltip"))
                .setControl(TickBoxControl::new)
                .setBinding((c, v) -> c.enabled = v, c -> c.enabled)
                .build();

        // "Main Menu Background in other GUIs" sits above "Custom GUI Backgrounds".
        OptionGroup.Builder first = group("groups/backgrounds/0")
                .add(OptionImpl.createBuilder(boolean.class, STORAGE)
                        .setId(OptionIdentifier.create(Reference.MOD_ID, "use_main_menu_background", boolean.class))
                        .setName(text("utilis.bg.main_menu"))
                        .setTooltip(text("utilis.bg.main_menu.tooltip"))
                        .setControl(TickBoxControl::new)
                        .setBinding((c, v) -> c.useMenuBackground = v, c -> c.useMenuBackground)
                        .build())
                .add(enabled);

        // Index 0 = automatic (first file), 1..n = the files currently in the backgrounds folder.
        final List<String> names = BackgroundManager.INSTANCE.listFiles();
        if (!names.isEmpty()) {
            first.add(OptionImpl.createBuilder(int.class, STORAGE)
                    .setId(OptionIdentifier.create(Reference.MOD_ID, "background", int.class))
                    .setName(text("utilis.option.background"))
                    .setTooltip(text("utilis.option.background.tooltip"))
                    .setControl(option -> new SliderControl(option, 0, names.size(), 1, v -> TextComponent.literal(
                            v <= 0 || v > names.size() ? UtilisText.format("utilis.option.background.auto") : shorten(names.get(v - 1)))))
                    .setBinding((c, v) -> c.background = v <= 0 || v > names.size() ? "" : names.get(v - 1),
                            c -> indexOf(names, c.background))
                    .setEnabledPredicate(() -> enabled.getValue())
                    .build());
        }
        groups.add(first.build());

        groups.add(group("groups/backgrounds/1")
                .add(OptionImpl.createBuilder(int.class, STORAGE)
                        .setId(OptionIdentifier.create(Reference.MOD_ID, "brightness", int.class))
                        .setName(text("utilis.option.brightness"))
                        .setTooltip(text("utilis.option.brightness.tooltip"))
                        .setControl(option -> new SliderControl(option, 0, 200, 5, v -> TextComponent.literal(v + "%")))
                        .setBinding((c, v) -> c.brightness = v / 100.0f, c -> Math.round(c.brightness * 100.0f))
                        .setEnabledPredicate(() -> enabled.getValue())
                        .build())
                .add(OptionImpl.createBuilder(int.class, STORAGE)
                        .setId(OptionIdentifier.create(Reference.MOD_ID, "zoom", int.class))
                        .setName(text("utilis.option.zoom"))
                        .setTooltip(text("utilis.option.zoom.tooltip"))
                        .setControl(option -> new SliderControl(option, 25, 400, 5, v -> TextComponent.literal(v + "%")))
                        .setBinding((c, v) -> c.zoom = v / 100.0f, c -> Math.round(c.zoom * 100.0f))
                        .setEnabledPredicate(() -> enabled.getValue())
                        .build())
                .add(OptionImpl.createBuilder(int.class, STORAGE)
                        .setId(OptionIdentifier.create(Reference.MOD_ID, "speed", int.class))
                        .setName(text("utilis.option.speed"))
                        .setTooltip(text("utilis.option.speed.tooltip"))
                        .setControl(option -> new SliderControl(option, 0, 400, 5, v -> TextComponent.literal(v + "%")))
                        .setBinding((c, v) -> c.speed = v / 100.0f, c -> Math.round(c.speed * 100.0f))
                        .setEnabledPredicate(() -> enabled.getValue())
                        .build())
                .add(OptionImpl.createBuilder(int.class, STORAGE)
                        .setId(OptionIdentifier.create(Reference.MOD_ID, "menu_fps_limit", int.class))
                        .setName(text("utilis.option.fps_limit"))
                        .setTooltip(text("utilis.option.fps_limit.tooltip"))
                        .setControl(option -> new SliderControl(option, 0, 240, 5, v -> TextComponent.literal(
                                v == 0 ? UtilisText.format("utilis.option.fps_limit.default") : UtilisText.format("utilis.option.fps_limit.value", v))))
                        .setBinding((c, v) -> c.menuFpsLimit = v, c -> c.menuFpsLimit)
                        .setEnabledPredicate(() -> enabled.getValue())
                        .build())
                .build());

        OptionImpl<UtilisConfig, Boolean> transparent = OptionImpl.createBuilder(boolean.class, STORAGE)
                .setId(OptionIdentifier.create(Reference.MOD_ID, "world_transparent", boolean.class))
                .setName(text("utilis.bg.world_transparent"))
                .setTooltip(text("utilis.bg.world_transparent.tooltip"))
                .setControl(TickBoxControl::new)
                .setBinding((c, v) -> c.worldTransparent = v, c -> c.worldTransparent)
                .build();

        groups.add(group("groups/backgrounds/2")
                .add(transparent)
                .add(percent("world_list_dim", "utilis.bg.list_dim", 0, 100,
                        (c, v) -> c.worldListDim = v, c -> c.worldListDim)
                        .setEnabledPredicate(() -> transparent.getValue()).build())
                .add(percent("world_blur", "utilis.bg.world_blur", 0, 100,
                        (c, v) -> c.worldBlur = v, c -> c.worldBlur).build())
                .add(OptionImpl.createBuilder(int.class, STORAGE)
                        .setId(OptionIdentifier.create(Reference.MOD_ID, "world_blur_fade", int.class))
                        .setName(text("utilis.bg.world_blur_fade"))
                        .setTooltip(text("utilis.bg.world_blur_fade.tooltip"))
                        .setControl(option -> new SliderControl(option, 0, 2000, 50, v -> TextComponent.literal(v + " ms")))
                        .setBinding((c, v) -> c.worldBlurFadeMs = v, c -> c.worldBlurFadeMs)
                        .build())
                .build());

        return new OptionPage(PAGE, text("utilis.option.page"), ImmutableList.copyOf(groups));
    }


    private static OptionImpl.Builder<UtilisConfig, Integer> percent(String id, String key, int min, int max,
            java.util.function.BiConsumer<UtilisConfig, Integer> set, java.util.function.Function<UtilisConfig, Integer> get) {
        return OptionImpl.createBuilder(int.class, STORAGE)
                .setId(OptionIdentifier.create(Reference.MOD_ID, id, int.class))
                .setName(text(key))
                .setTooltip(text(key + ".tooltip"))
                .setControl(option -> new SliderControl(option, min, max, 5, v -> TextComponent.literal(v + "%")))
                .setBinding(set, get);
    }

    private static OptionImpl.Builder<UtilisConfig, Integer> seconds(String id, String key, int min, int max,
            java.util.function.BiConsumer<UtilisConfig, Integer> set, java.util.function.Function<UtilisConfig, Integer> get) {
        return OptionImpl.createBuilder(int.class, STORAGE)
                .setId(OptionIdentifier.create(Reference.MOD_ID, id, int.class))
                .setName(text(key))
                .setTooltip(text(key + ".tooltip"))
                .setControl(option -> new SliderControl(option, min, max, 1, v -> TextComponent.literal(v + " s")))
                .setBinding(set, get);
    }

    /** The "Chat" page. */
    public static OptionPage chat() {
        OptionImpl<UtilisConfig, Boolean> suggest = OptionImpl.createBuilder(boolean.class, STORAGE)
                .setId(OptionIdentifier.create(Reference.MOD_ID, "chat_suggest", boolean.class))
                .setName(text("utilis.chat.suggest"))
                .setTooltip(text("utilis.chat.suggest.tooltip"))
                .setControl(TickBoxControl::new)
                .setBinding((c, v) -> c.chatSuggest = v, c -> c.chatSuggest)
                .build();
        OptionImpl<UtilisConfig, Integer> rows = number("chat_rows", "utilis.chat.rows", 3, 12, 1,
                v -> String.valueOf(v), (c, v) -> c.chatSuggestRows = v, c -> c.chatSuggestRows)
                .setEnabledPredicate(() -> suggest.getValue())
                .build();
        OptionImpl<UtilisConfig, Boolean> ghost = OptionImpl.createBuilder(boolean.class, STORAGE)
                .setId(OptionIdentifier.create(Reference.MOD_ID, "chat_ghost", boolean.class))
                .setName(text("utilis.chat.ghost"))
                .setTooltip(text("utilis.chat.ghost.tooltip"))
                .setControl(TickBoxControl::new)
                .setBinding((c, v) -> c.chatGhost = v, c -> c.chatGhost)
                .setEnabledPredicate(() -> suggest.getValue())
                .build();
        OptionImpl<UtilisConfig, Boolean> history = OptionImpl.createBuilder(boolean.class, STORAGE)
                .setId(OptionIdentifier.create(Reference.MOD_ID, "chat_history", boolean.class))
                .setName(text("utilis.chat.history"))
                .setTooltip(text("utilis.chat.history.tooltip"))
                .setControl(TickBoxControl::new)
                .setBinding((c, v) -> c.chatHistory = v, c -> c.chatHistory)
                .build();
        OptionImpl<UtilisConfig, Integer> limit = number("chat_history_limit", "utilis.chat.history_limit", 100, 3000, 100,
                v -> String.valueOf(v), (c, v) -> c.chatHistoryLimit = v, c -> c.chatHistoryLimit)
                .setEnabledPredicate(() -> history.getValue())
                .build();
        OptionImpl<UtilisConfig, Boolean> search = OptionImpl.createBuilder(boolean.class, STORAGE)
                .setId(OptionIdentifier.create(Reference.MOD_ID, "chat_search", boolean.class))
                .setName(text("utilis.chat.search"))
                .setTooltip(text("utilis.chat.search.tooltip"))
                .setControl(TickBoxControl::new)
                .setBinding((c, v) -> c.chatSearch = v, c -> c.chatSearch)
                .setEnabledPredicate(() -> history.getValue())
                .build();
        OptionImpl<UtilisConfig, Integer> dim = percent("chat_search_dim", "utilis.chat.search_dim", 0, 100,
                (c, v) -> c.chatSearchDim = v, c -> c.chatSearchDim)
                .setEnabledPredicate(() -> history.getValue() && search.getValue())
                .build();
        OptionImpl<UtilisConfig, Boolean> hide = OptionImpl.createBuilder(boolean.class, STORAGE)
                .setId(OptionIdentifier.create(Reference.MOD_ID, "chat_search_hide", boolean.class))
                .setName(text("utilis.chat.search_hide"))
                .setTooltip(text("utilis.chat.search_hide.tooltip"))
                .setControl(TickBoxControl::new)
                .setBinding((c, v) -> c.chatSearchHideChat = v, c -> c.chatSearchHideChat)
                .setEnabledPredicate(() -> history.getValue() && search.getValue())
                .build();
        return new OptionPage(CHAT_PAGE, text("utilis.chat.page"),
                ImmutableList.of(group("groups/chat/0").add(suggest).add(rows).add(ghost).build(),
                        group("groups/chat/1").add(history).add(limit).add(search).add(dim).add(hide).build()));
    }

    /** The "HUD" page. */
    /** The "Font" page: a slider over "vanilla" and the font folders found in utilis/Font. */
    public static OptionPage font() {
        final List<String> fonts = new ArrayList<String>();
        fonts.add(FontSystem.VANILLA);
        fonts.addAll(FontSystem.listFonts());
        OptionImpl<UtilisConfig, Integer> set = OptionImpl.createBuilder(int.class, STORAGE)
                .setId(OptionIdentifier.create(Reference.MOD_ID, "font_set", int.class))
                .setName(text("utilis.font.set"))
                .setTooltip(text("utilis.font.set.tooltip"))
                .setControl(option -> new SliderControl(option, 0, fonts.size() - 1, 1, v -> TextComponent.literal(
                        v <= 0 ? UtilisText.format("utilis.font.set.vanilla")
                                : shorten(fonts.get(Math.min(v, fonts.size() - 1))))))
                .setBinding((c, v) -> c.fontSet = fonts.get(Math.min(Math.max(v, 0), fonts.size() - 1)),
                        c -> Math.max(0, indexOfIgnoreCase(fonts, c.fontSet)))
                .build();
        return new OptionPage(FONT_PAGE, text("utilis.font.page"), ImmutableList.of(group("groups/font/0").add(set).build()));
    }

    private static int indexOfIgnoreCase(List<String> list, String value) {
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).equalsIgnoreCase(value)) {
                return i;
            }
        }
        return -1;
    }

    public static OptionPage hud() {
        OptionImpl<UtilisConfig, Boolean> hide = OptionImpl.createBuilder(boolean.class, STORAGE)
                .setId(OptionIdentifier.create(Reference.MOD_ID, "hud_hide_with_gui", boolean.class))
                .setName(text("utilis.hud.hide_with_gui"))
                .setTooltip(text("utilis.hud.hide_with_gui.tooltip"))
                .setControl(TickBoxControl::new)
                .setBinding((c, v) -> c.hudHideWithGui = v, c -> c.hudHideWithGui)
                .build();
        OptionImpl<UtilisConfig, Boolean> chat = OptionImpl.createBuilder(boolean.class, STORAGE)
                .setId(OptionIdentifier.create(Reference.MOD_ID, "hud_keep_chat", boolean.class))
                .setName(text("utilis.hud.keep_chat"))
                .setTooltip(text("utilis.hud.keep_chat.tooltip"))
                .setControl(TickBoxControl::new)
                .setBinding((c, v) -> c.hudKeepChat = v, c -> c.hudKeepChat)
                .setEnabledPredicate(() -> hide.getValue())
                .build();
        OptionGroup dim = group("groups/hud/1")
                .add(percent("hud_gui_dim", "utilis.hud.gui_dim", 0, 150,
                        (c, v) -> c.hudGuiDim = v, c -> c.hudGuiDim).build())
                .build();
        OptionGroup blur = group("groups/hud/2")
                .add(percent("hud_blur", "utilis.hud.blur", 0, 100,
                        (c, v) -> c.hudBlur = v, c -> c.hudBlur).build())
                .add(OptionImpl.createBuilder(int.class, STORAGE)
                        .setId(OptionIdentifier.create(Reference.MOD_ID, "hud_blur_fade", int.class))
                        .setName(text("utilis.hud.blur_fade"))
                        .setTooltip(text("utilis.hud.blur_fade.tooltip"))
                        .setControl(option -> new SliderControl(option, 0, 2000, 50, v -> TextComponent.literal(v + " ms")))
                        .setBinding((c, v) -> c.hudBlurFadeMs = v, c -> c.hudBlurFadeMs)
                        .build())
                .build();
        OptionGroup menu = group("groups/hud/3")
                .add(OptionImpl.createBuilder(boolean.class, STORAGE)
                        .setId(OptionIdentifier.create(Reference.MOD_ID, "hud_menu_f1", boolean.class))
                        .setName(text("utilis.hud.menu_f1"))
                        .setTooltip(text("utilis.hud.menu_f1.tooltip"))
                        .setControl(TickBoxControl::new)
                        .setBinding((c, v) -> c.hudMenuF1 = v, c -> c.hudMenuF1)
                        .build())
                .build();
        OptionImpl<UtilisConfig, Boolean> toastModern = OptionImpl.createBuilder(boolean.class, STORAGE)
                .setId(OptionIdentifier.create(Reference.MOD_ID, "hud_toast_modern", boolean.class))
                .setName(text("utilis.hud.toast_modern"))
                .setTooltip(text("utilis.hud.toast_modern.tooltip"))
                .setControl(TickBoxControl::new)
                .setBinding((c, v) -> c.hudToastModern = v, c -> c.hudToastModern)
                .build();
        OptionGroup toast = group("groups/hud/4")
                .add(toastModern)
                .add(OptionImpl.createBuilder(int.class, STORAGE)
                        .setId(OptionIdentifier.create(Reference.MOD_ID, "hud_toast_width", int.class))
                        .setName(text("utilis.hud.toast_width"))
                        .setTooltip(text("utilis.hud.toast_width.tooltip"))
                        .setControl(option -> new SliderControl(option, 160, 400, 10, v -> TextComponent.literal(v + " px")))
                        .setBinding((c, v) -> c.hudToastMaxWidth = v, c -> c.hudToastMaxWidth)
                        .setEnabledPredicate(() -> toastModern.getValue())
                        .build())
                .build();
        return new OptionPage(HUD_PAGE, text("utilis.hud.page"),
                ImmutableList.of(group("groups/hud/0").add(hide).add(chat).build(), dim, blur, menu, toast));
    }

    private static OptionImpl.Builder<UtilisConfig, Integer> number(String id, String key, int min, int max, int step,
            java.util.function.Function<Integer, String> format,
            java.util.function.BiConsumer<UtilisConfig, Integer> set, java.util.function.Function<UtilisConfig, Integer> get) {
        return OptionImpl.createBuilder(int.class, STORAGE)
                .setId(OptionIdentifier.create(Reference.MOD_ID, id, int.class))
                .setName(text(key))
                .setTooltip(text(key + ".tooltip"))
                .setControl(option -> new SliderControl(option, min, max, step, v -> TextComponent.literal(format.apply(v))))
                .setBinding(set, get);
    }

    /** The "Panorama Motion" page: how the camera of the main menu panorama moves. */
    public static OptionPage panorama() {
        OptionImpl<UtilisConfig, PanoramaMotion> motion = OptionImpl.createBuilder(PanoramaMotion.class, STORAGE)
                .setId(OptionIdentifier.create(Reference.MOD_ID, "pano_motion", PanoramaMotion.class))
                .setName(text("utilis.pano.motion"))
                .setTooltip(text("utilis.pano.motion.tooltip"))
                .setControl(option -> new CyclingControl<>(option, PanoramaMotion.class, new TextComponent[] {
                        text("utilis.pano.motion.spin"), text("utilis.pano.motion.sway"),
                        text("utilis.pano.motion.drift"), text("utilis.pano.motion.still")}))
                .setBinding((c, v) -> c.panoMotion = v, c -> c.panoMotion)
                .build();
        OptionGroup horizontal = group("groups/pano/0")
                .add(motion)
                .add(number("pano_yaw_speed", "utilis.pano.yaw_speed", -300, 300, 5,
                        v -> String.format(java.util.Locale.ROOT, "%.1f\u00b0/s", v / 10.0f),
                        (c, v) -> c.panoYawSpeed = v, c -> c.panoYawSpeed)
                        .setEnabledPredicate(() -> motion.getValue() == PanoramaMotion.SPIN).build())
                .add(number("pano_sway_range", "utilis.pano.sway_range", 5, 180, 5, v -> v + "\u00b0",
                        (c, v) -> c.panoSwayRange = v, c -> c.panoSwayRange)
                        .setEnabledPredicate(() -> motion.getValue() == PanoramaMotion.SWAY).build())
                .add(number("pano_sway_period", "utilis.pano.sway_period", 10, 600, 5, v -> v + " s",
                        (c, v) -> c.panoSwayPeriod = v, c -> c.panoSwayPeriod)
                        .setEnabledPredicate(() -> motion.getValue() == PanoramaMotion.SWAY).build())
                .add(number("pano_drift_range", "utilis.pano.drift_range", 5, 180, 5, v -> v + "\u00b0",
                        (c, v) -> c.panoDriftRange = v, c -> c.panoDriftRange)
                        .setEnabledPredicate(() -> motion.getValue() == PanoramaMotion.DRIFT).build())
                .add(number("pano_drift_speed", "utilis.pano.drift_speed", 10, 400, 10, v -> v + "%",
                        (c, v) -> c.panoDriftSpeed = v, c -> c.panoDriftSpeed)
                        .setEnabledPredicate(() -> motion.getValue() == PanoramaMotion.DRIFT).build())
                .build();
        OptionGroup vertical = group("groups/pano/1")
                .add(number("pano_pitch_base", "utilis.pano.pitch_base", -80, 80, 1, v -> v + "\u00b0",
                        (c, v) -> c.panoPitchBase = v, c -> c.panoPitchBase).build())
                .add(number("pano_pitch_range", "utilis.pano.pitch_range", 0, 60, 1, v -> v + "\u00b0",
                        (c, v) -> c.panoPitchRange = v, c -> c.panoPitchRange).build())
                .add(number("pano_pitch_period", "utilis.pano.pitch_period", 10, 600, 5, v -> v + " s",
                        (c, v) -> c.panoPitchPeriod = v, c -> c.panoPitchPeriod).build())
                .add(number("pano_roll", "utilis.pano.roll", 0, 15, 1, v -> v + "\u00b0",
                        (c, v) -> c.panoRoll = v, c -> c.panoRoll).build())
                .build();
        OptionGroup extras = group("groups/pano/2")
                .add(number("pano_breathe", "utilis.pano.breathe", 0, 30, 1, v -> v + "%",
                        (c, v) -> c.panoBreathe = v, c -> c.panoBreathe).build())
                .add(number("pano_mouse", "utilis.pano.mouse", -100, 100, 5, v -> v + "%",
                        (c, v) -> c.panoMouse = v, c -> c.panoMouse).build())
                .add(OptionImpl.createBuilder(boolean.class, STORAGE)
                        .setId(OptionIdentifier.create(Reference.MOD_ID, "pano_random_start", boolean.class))
                        .setName(text("utilis.pano.random_start"))
                        .setTooltip(text("utilis.pano.random_start.tooltip"))
                        .setControl(TickBoxControl::new)
                        .setBinding((c, v) -> c.panoRandomStart = v, c -> c.panoRandomStart)
                        .build())
                .build();
        return new OptionPage(PANO_PAGE, text("utilis.pano.page"), ImmutableList.of(horizontal, vertical, extras));
    }

    /** The "Utilis Main Menu" page. */
    public static OptionPage mainMenu() {
        List<OptionGroup> groups = new ArrayList<OptionGroup>();

        OptionImpl<UtilisConfig, MainMenuMode> mode = OptionImpl.createBuilder(MainMenuMode.class, STORAGE)
                .setId(OptionIdentifier.create(Reference.MOD_ID, "mm_mode", MainMenuMode.class))
                .setName(text("utilis.mm.mode"))
                .setTooltip(text("utilis.mm.mode.tooltip"))
                .setControl(option -> new CyclingControl<>(option, MainMenuMode.class, new TextComponent[] {
                        text("utilis.mm.mode.vanilla"), text("utilis.mm.mode.background"),
                        text("utilis.mm.mode.panorama"), text("utilis.mm.mode.slideshow")}))
                .setBinding((c, v) -> c.mmMode = v, c -> c.mmMode)
                .build();
        groups.add(group("groups/mainmenu/0").add(mode).build());

        OptionGroup.Builder common = group("groups/mainmenu/1");
        common.add(percent("mm_brightness", "utilis.option.brightness", 0, 200,
                (c, v) -> c.mmBrightness = v / 100.0f, c -> Math.round(c.mmBrightness * 100.0f))
                .setEnabledPredicate(() -> mode.getValue() != MainMenuMode.VANILLA).build());
        common.add(percent("mm_overlay", "utilis.mm.overlay", 0, 100,
                (c, v) -> c.mmOverlay = v, c -> c.mmOverlay)
                .setEnabledPredicate(() -> mode.getValue() != MainMenuMode.VANILLA).build());
        common.add(percent("mm_zoom", "utilis.option.zoom", 25, 400,
                (c, v) -> c.mmZoom = v / 100.0f, c -> Math.round(c.mmZoom * 100.0f))
                .setEnabledPredicate(() -> mode.getValue() == MainMenuMode.BACKGROUND
                        || mode.getValue() == MainMenuMode.PANORAMA).build());
        common.add(percent("mm_speed", "utilis.option.speed", 0, 400,
                (c, v) -> c.mmSpeed = v / 100.0f, c -> Math.round(c.mmSpeed * 100.0f))
                .setEnabledPredicate(() -> mode.getValue() == MainMenuMode.BACKGROUND
                        || mode.getValue() == MainMenuMode.PANORAMA).build());
        common.add(OptionImpl.createBuilder(int.class, STORAGE)
                .setId(OptionIdentifier.create(Reference.MOD_ID, "mm_fps_limit", int.class))
                .setName(text("utilis.mm.fps_limit"))
                .setTooltip(text("utilis.mm.fps_limit.tooltip"))
                .setControl(option -> new SliderControl(option, 0, 240, 5, v -> TextComponent.literal(
                        v == 0 ? UtilisText.format("utilis.option.fps_limit.default") : UtilisText.format("utilis.option.fps_limit.value", v))))
                .setBinding((c, v) -> c.mmFpsLimit = v, c -> c.mmFpsLimit)
                .setEnabledPredicate(() -> mode.getValue() != MainMenuMode.VANILLA)
                .build());
        groups.add(common.build());

        // Shader / image
        final List<String> names = BackgroundManager.INSTANCE.listFiles();
        if (!names.isEmpty()) {
            groups.add(group("groups/mainmenu/2").add(OptionImpl.createBuilder(int.class, STORAGE)
                    .setId(OptionIdentifier.create(Reference.MOD_ID, "mm_background", int.class))
                    .setName(text("utilis.mm.background"))
                    .setTooltip(text("utilis.mm.background.tooltip"))
                    .setControl(option -> new SliderControl(option, 0, names.size(), 1, v -> TextComponent.literal(
                            v <= 0 || v > names.size() ? UtilisText.format("utilis.option.background.auto") : shorten(names.get(v - 1)))))
                    .setBinding((c, v) -> c.mmBackground = v <= 0 || v > names.size() ? "" : names.get(v - 1),
                            c -> indexOf(names, c.mmBackground))
                    .setEnabledPredicate(() -> mode.getValue() == MainMenuMode.BACKGROUND)
                    .build()).build());
        }

        // Panorama: index 0 = auto, 1 = vanilla, 2..n = sub-folders of MainMenu/panorama
        final List<String> sets = new ArrayList<String>();
        sets.add("auto");
        sets.add("vanilla");
        sets.addAll(MainMenuRenderer.INSTANCE.listPanoramaSets());
        OptionGroup.Builder pano = group("groups/mainmenu/3");
        pano.add(OptionImpl.createBuilder(int.class, STORAGE)
                .setId(OptionIdentifier.create(Reference.MOD_ID, "mm_panorama_set", int.class))
                .setName(text("utilis.mm.panorama_set"))
                .setTooltip(text("utilis.mm.panorama_set.tooltip"))
                .setControl(option -> new SliderControl(option, 0, sets.size() - 1, 1, v -> TextComponent.literal(
                        v == 0 ? UtilisText.format("utilis.mm.panorama_set.auto")
                                : v == 1 ? UtilisText.format("utilis.mm.panorama_set.vanilla")
                                : shorten(sets.get(Math.min(Math.max(v, 0), sets.size() - 1))))))
                .setBinding((c, v) -> c.mmPanoramaSet = sets.get(Math.min(Math.max(v, 0), sets.size() - 1)),
                        c -> Math.max(0, sets.indexOf(c.mmPanoramaSet.toLowerCase().equals("auto") ? "auto"
                                : c.mmPanoramaSet.toLowerCase().equals("vanilla") ? "vanilla" : c.mmPanoramaSet)))
                .setEnabledPredicate(() -> mode.getValue() == MainMenuMode.PANORAMA)
                .build());
        pano.add(percent("mm_panorama_blur", "utilis.mm.panorama_blur", 0, 100,
                (c, v) -> c.mmPanoramaBlur = v, c -> c.mmPanoramaBlur)
                .setEnabledPredicate(() -> mode.getValue() == MainMenuMode.PANORAMA).build());
        groups.add(pano.build());

        // Slideshow
        groups.add(group("groups/mainmenu/4")
                .add(seconds("mm_slide_interval", "utilis.mm.slide_interval", 3, 120,
                        (c, v) -> c.mmSlideInterval = v, c -> c.mmSlideInterval)
                        .setEnabledPredicate(() -> mode.getValue() == MainMenuMode.SLIDESHOW).build())
                .add(seconds("mm_slide_fade", "utilis.mm.slide_fade", 0, 5,
                        (c, v) -> c.mmSlideFade = v, c -> c.mmSlideFade)
                        .setEnabledPredicate(() -> mode.getValue() == MainMenuMode.SLIDESHOW).build())
                .add(OptionImpl.createBuilder(boolean.class, STORAGE)
                        .setId(OptionIdentifier.create(Reference.MOD_ID, "mm_slide_shuffle", boolean.class))
                        .setName(text("utilis.mm.slide_shuffle"))
                        .setTooltip(text("utilis.mm.slide_shuffle.tooltip"))
                        .setControl(TickBoxControl::new)
                        .setBinding((c, v) -> c.mmSlideShuffle = v, c -> c.mmSlideShuffle)
                        .setEnabledPredicate(() -> mode.getValue() == MainMenuMode.SLIDESHOW)
                        .build())
                .build());

        return new OptionPage(MM_PAGE, text("utilis.mm.page"), ImmutableList.copyOf(groups));
    }

    private static int indexOf(List<String> names, String file) {
        if (file == null || file.isEmpty()) {
            return 0;
        }
        for (int i = 0; i < names.size(); i++) {
            if (names.get(i).equalsIgnoreCase(file)) {
                return i + 1;
            }
        }
        return 0;
    }

    private static String shorten(String name) {
        return name.length() > 28 ? name.substring(0, 25) + "..." : name;
    }
}
