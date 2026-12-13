# Changelog

All notable changes to Utilis are documented in this file.
Format based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [2.0.0] - 2026-12-13

### Changed
- **Fonts are now a choice of folders.** The Extended Font switch became a slider (Forge config and the Celeritas Font page, like the panorama set): the first position is the vanilla 1.12.2 font, the others are the sub-folders of `utilis/Font`. Each font is a folder with a `default.json` (providers) and the PNG sheets it names. Config: `[font]` key `set` replaces `style` (old value dropped; default `vanilla`). F3+T re-reads the font.
- The three font sheets (`ascii.png`, `accented.png`, `nonlatin_european.png`) are no longer in the source or in the jar. The mod creates `utilis/Font/Extended/default.json`; put the sheets next to it. A font whose sheet is missing skips that provider (logged); characters then fall back to Unifont.
- The sample shaders moved from `utilis/examples` to `utilis/backgrounds/shadersExample` (old folders are not migrated; delete `utilis/examples` and `utilis/font` by hand). `font_default.json` is gone (now `Font/Extended/default.json`).

### Added
- Five sample shaders: aurora, starfield, lava_blobs, tunnel, caustics.
- Hidden setting `[debug] perfLog` (default `false`, only in `utilis.cfg`, not in any screen): the `[perf]` timing lines in `utilis/latest.log` (screen opening, shader compiles, image decodes, GPU uploads...) are written only when it is `true`.

### Fixed
- The shader / background animation no longer freezes on the world loading screen (and the saving screen). Those screens are drawn from a blocking loop outside the normal frame loop, so the animation clock never advanced; it now advances there too, and the loading screen is redrawn every ~16 ms instead of every 200 ms while a custom background is shown.

## [1.5.0] - 2026-12-09

### Added
- **Modern Toasts** (HUD page of the Forge config and of Celeritas; `[hud]` keys `modernToasts`, default `true`, and `toastMaxWidth`, 160-400 px, default 200). Text toasts (the vanilla narrator toast and any toast of the same kind) now resize to their content like in modern Minecraft: they grow up to the maximum width and wrap long text onto more lines, instead of the fixed 160x32 box of 1.12.2 that cuts off what does not fit. The toast list was rewritten so every toast has its own width and height (same five slots, slide animation and sounds). Advancement and recipe toasts keep their normal size; with the option off everything is vanilla.
- Client command `/utilistoast [title | subtitle]` shows a toast, to try the settings.

### Changed
- Mixin list: new `MixinGuiToast` and `MixinSystemToast`.

## [1.4.2] - 2026-12-08

### Fixed
- A sound set to 0% (music included) now never starts, and changing a volume applies at once to sounds that are already playing (music that was playing used to continue).
- The preview played with the ">" button is stopped when the Individual Sounds screen is closed (or another preview starts).

## [1.4.1] - 2026-12-07

### Changed
- The "Individual Sounds..." button in the sound options now takes the free slot after the category sliders (same size and grid as the sliders) instead of a wide button above Done.
- The Forge config "Sound" category has an "Individual Sounds..." button that opens the same screen.

## [1.4.0] - 2026-12-07

### Added
- **Individual Sounds** (`[sound]` key `individualSounds`, default `true`; Forge config, EN/VI; deliberately not on the Celeritas pages, which are for video settings). The vanilla sound options get an "Individual Sounds..." button that opens a list with a volume slider (0-200%) for every sound of the game, mods included, on top of the category sliders. Search (all words must appear), a "Changed Only" filter, a play button, a reset button per sound and "Reset All". 0% mutes a sound. The values are saved in `utilis/sound_volumes.json` (only the changed sounds). Applies when a sound starts and while it keeps playing (moving and looping sounds). Idea from the mod Sound Controller (BVengo).

### Changed
- Mixin list: new `MixinSoundManager` (hooks `getClampedVolume`) and `MixinGuiScreenOptionsSounds`.

## [1.3.2] - 2026-12-04

### Fixed
- Thin flickering lines under the characters (seen on the Credits screen) and, rarely, a single flickering stroke in long texts. The Extended Font glyph quads used the exact edge of their cell in the font sheet as texture coordinates; at a fractional screen position (scrolling text, GUI scale) the sampling rounded into the neighbouring cell. Texture coordinates are now kept a hundredth of a texel inside the cell, for the bitmap sheets and for Unifont.
- "Hide Chat Behind Search" had no effect while the HUD blur is on, because the chat is then drawn separately after the blur. That path now respects it too.

## [1.3.1] - 2026-12-04

### Fixed
- The chat history showed through the search panel because the panel was too transparent. The normal chat lines are now hidden while the search is open (`searchHideChat`, default `true`), and the panel darkness is adjustable (`searchDimPercent`, 0-100, default 85). Both are in the Forge config and on the Celeritas "Chat" page (EN/VI).

## [1.3.0] - 2026-12-04

### Added
- **Chat history** (`[chat]` keys `keepHistory` (default `true`) and `historyLimit` (100-3000, default 500); Forge config and Celeritas "Chat" page, EN/VI). Every chat message is saved to `utilis/chat_history.log` (time + JSON text component, one line each, old lines trimmed) and put back into the chat when you join a world or server, followed by a separator line. The history survives leaving a world, switching servers and restarting the game; it is one list shared by all worlds and servers. Restored lines are not shown on the HUD, only while the chat is open. F3+D still clears the chat as in vanilla.
- The chat now keeps `historyLimit` lines instead of vanilla's 100.
- **Chat search** (`search`, default `true`, needs `keepHistory`). Ctrl+F in the chat opens a search bar and a panel with the matching saved messages, with time stamps (date too for older ones). All words must appear, case is ignored. Mouse wheel / Page Up / Page Down scroll, a click copies the message text, Escape or Ctrl+F closes.

### Changed
- Mixin list: new `MixinGuiNewChat` (hooks `setChatLine`); `MixinGuiChat` also hooks `updateScreen`.

## [1.2.1] - 2026-12-03

### Fixed
- Broken text on Forge's loading screen (memory bar, "Loading 1/7...") once Utilis had loaded its config. The loading screen draws with its own font renderer on a separate thread, which the Extended Font hooks were also taking over. The font system is now used only on the game's render thread.

## [1.2.0] - 2026-12-03

### Added
- **Command Suggestions** (new `[chat]` category, "Chat" screen in the Forge config and "Chat" page on Celeritas, EN/VI; keys `commandSuggestions` (default `true`), `suggestionRows` (3-12, default 7), `ghostText` (default `true`)). Modern-Minecraft style suggestion list for commands in the chat:
  - While the text starts with "/", a list appears above the input line, placed under the word being typed. The first entry is selected.
  - Up / Down or the mouse wheel select (wrapping), Tab or a click inserts the selection, Escape hides the list. Enter still sends the message as typed.
  - Tab no longer prints every match into the chat history (vanilla 1.12.2 did, which pushed the real chat out of view).
  - Suggestions come from the server and from Forge client commands, like vanilla's Tab. The request is repeated on every change; outdated answers are ignored.
  - Up / Down walk through the sent-message history when no list is shown, and after history navigation no list appears until you edit the text.
  - Optional grey "ghost text" after the cursor shows the rest of the selected suggestion.
  - Plain chat (no "/"): vanilla Tab for player names is unchanged. Off = fully vanilla.

### Changed
- Mixin list: new `MixinGuiChat` (hooks `initGui`, `keyTyped`, `drawScreen`, `mouseClicked`, `handleMouseInput`, `setCompletions` of the chat screen).

## [1.1.0] - 2026-12-02

### Added
- **Extended Font** (new `[font]` category, "Font" screen in the Forge config and "Font" page on Celeritas, EN/VI; config key `style = vanilla | extended`, default `vanilla`). A font system modelled on modern Minecraft's, driven by a JSON list of providers (`assets/utilis/font/default.json`): `space`, `bitmap` (PNG sheets with a `chars` table, `height`, `ascent`) and `unihex` (bundled GNU Unifont with `size_overrides`). The first provider with a character draws it. Bundled sheets: `ascii.png`, `accented.png` (Latin including Vietnamese, Greek, Cyrillic, Georgian, Armenian, Hebrew and more) and `nonlatin_european.png`.
  - Force Unicode Font **off**: thick bitmap glyphs for every character the sheets have; the rest comes from Unifont (thin).
  - Force Unicode Font **on**: everything is drawn thin from Unifont.
  - 1.12.2 turns Unicode on by itself for languages with many non-ASCII characters (Vietnamese, ...), which made the Force Unicode Font button useless there; with the Extended Font only the button decides.
  - Applies to all normal game text (GUI, chat, signs, items, books); the enchanting table font is not touched. Text already on screen (chat history) changes when it is redrawn.
- Custom fonts: put your own `default.json` and sheets into `utilis/font/` (a copy of the built-in `default.json` is written to `utilis/examples/font_default.json`). A sheet with the same file name in `utilis/font/` replaces the bundled one. Restart the game after changing them.
- The Unifont glyph data (BMP, about 57,000 glyphs, 0.8 MB) is bundled under the font's licence (`assets/utilis/font/UNIFONT-LICENSE.txt`); `tools/make_unifont.py` regenerates it.

### Changed
- Mixin list: new `MixinFontRenderer` (hooks `getCharWidth`, `renderChar`, `setUnicodeFlag`, `renderStringAtPos`).

## [1.0.0] - 2026-12-01

### Changed
- **MixinBooter is no longer required.** Mixin 0.8.5 is now bundled inside the Utilis jar (with its `META-INF/services` entries) and started by the jar manifest (`TweakClass: org.spongepowered.asm.launch.MixinTweaker`), the same way embedded-Mixin mods work. The core plugin no longer implements MixinBooter's `IEarlyMixinLoader`; it starts the Mixin bootstrap and registers `utilis.mixin.json` itself. Utilis works with or without MixinBooter installed: when another Mixin is present the bootstrap and the tweaker are shared, and the log line `Mixin config registered (MixinBooter present: ..., Mixin loaded from: ...)` shows which one was used.
- Build: Mixin is an `embed` dependency copied into the jar; Java 9+ classes (`module-info`, `META-INF/versions`, ModLauncher entry points) are left out so Forge's ASM 5 scan of the jar does not fail. The MixinBooter compile dependency and the CleanroomMC repository were removed. The dev run configuration now starts the Mixin tweaker and the core plugin.
- Removed `after:mixinbooter` from the mod dependencies.

## [0.5.0] - 2026-11-16

### Fixed
- **HUD Blur also blurred the chat history.** The chat is drawn with the HUD overlay, before the screen, so the blur of the whole frame covered it. While the HUD blur is active (an inventory, chest or chat screen is open, and while the blur fades out after closing) the overlay now skips the chat and it is drawn right after the blur, so it stays sharp. The rest of the HUD (hotbar, health, ...) is still blurred with the world.

### Added
- **Panorama motion settings** (new `[panorama]` category, new "Panorama Motion" screen in the Forge config and new "Panorama Motion" page on Celeritas, EN/VI). The panorama camera is no longer one fixed repeating movement. Used when the Main Menu Mode is Panorama:
  - `motion`: **spin** (endless turn at a constant speed; default values reproduce vanilla exactly), **sway** (smooth swing left and right over a set angle and period), **drift** (slow wandering built from several unrelated waves, so the path practically never repeats) or **still**.
  - `yawSpeed` (-30.0 to 30.0 deg/s, negative turns the other way), `swayRange`, `swayPeriod`, `driftRange`, `driftSpeed`.
  - Vertical: `pitchBase` (look angle), `pitchRange` (nod amplitude), `pitchPeriod`, plus `rollRange` (gentle horizon tilt).
  - `breathePercent`: slow zoom in and out.
  - `mouseParallax` (-100 to 100): the view leans towards the cursor (negative = away), smoothed.
  - `randomStart`: start every game from a random heading and phase.
  - The existing Zoom and Animation Speed of the Main Menu page still apply on top (speed scales all motion). Angles are accumulated frame by frame, so changing a setting while the menu is open never makes the picture jump.

## [0.4.1] - 2026-11-13

### Fixed
- **Transparent GUIs In World: list rows still overflowed on the Statistics screen.** The frame copy of 0.4.0 was only taken while a screen kept drawing dirt. Statistics first shows a plain gradient ("Downloading statistics"), which draws no dirt, so the copy stopped and was never resumed when the list appeared. The frame is now copied every frame while a screen is open in a world (one GPU-side texture copy), so this and any other screen that shows its list late are covered.

### Added
- **F1 hides the menu UI outside a world** (`[hud] hideMenuWithF1`, default on): on the main menu and every other screen outside a world, F1 hides the buttons, texts, logo and overlays and leaves only the background (panorama, slideshow, shader or image), like F1 hides the HUD in a world. ESC (or F1 again) brings them back. While hidden, keyboard and mouse input is blocked so nothing invisible can be clicked; F2 (screenshot) and F11 (fullscreen) still work. F1 is left alone while the Controls screen waits for a key to bind. Forge config (HUD) and Celeritas "HUD" page, EN/VI.
- **List background darkness** (`[general] worldListDimPercent`, 0 to 100, default 50): with Transparent GUIs In World the middle of lists (Controls, Statistics, Language, ...) was completely transparent. Vanilla draws a dark panel there to keep the text readable; this setting darkens that area (0 = fully transparent, 100 = black) without touching the rest of the screen. In the Forge config (Backgrounds) and on the Celeritas "Backgrounds" page (greyed out while Transparent GUIs In World is off), EN/VI.

## [0.4.0] - 2026-11-12

### Fixed
- **Transparent GUIs In World: rows of scrolling lists showed outside the list** (Controls, Statistics, Language, ...). Vanilla draws the rows first and then hides the parts that stick out above and below the list with dirt-textured bars; the transparent mode made those bars invisible, so the overflow was visible. The frame (world and blur) is now copied right before the screen draws, and the dirt draws are filled with that copy: the area still looks transparent, but the overflow is hidden again. The copy is only taken for screens that draw dirt. If it ever fails, the old behaviour is used as a fallback.

### Changed (smoother loading)
- **Panorama loading**: the six faces are decoded and converted on background threads in parallel; only the GPU upload happens on the render thread. Expect the main menu start-up freeze to drop from roughly 0.85 s to a fraction of it.
- **Texture upload**: images are converted row by row into a native buffer (no big temporary arrays, which also lowers garbage collection) and uploaded directly with `glTexImage2D` instead of vanilla's chunked path. Slideshow images are converted on the loader thread, so the render thread only uploads.
- **Log**: each screen line now also shows `opened -> first draw`, the time spent opening the screen (its initialisation) before it is drawn for the first time.

## [0.3.2] - 2026-11-11

### Added
- **HUD screen blur** (`[hud] blurPercent`, 0 to 100, default 0, and `[hud] blurFadeMs`, 0 to 2000 ms, default 200): a separate blur and fade time for screens that belong to the HUD side of the game: inventories, chests and other containers, and chat. The world blur settings of the Backgrounds page now apply only to the other screens (options, pause menu, ...); books are still never blurred. Available in the Forge config (HUD) and on the Celeritas "HUD" page, EN/VI.
- **Timing lines in the Utilis log** (`utilis/latest.log`, level `PERF`): time to decode and upload images, compile and link shaders, create the blur and backdrop framebuffers, load the panorama and decode slideshow images. For every screen that opens, the render time of its first three frames and the garbage collection time meanwhile are logged (always the first time a screen type opens, afterwards only when a frame takes more than 40 ms). Use these to find where a hitch comes from.

### Changed
- "Main Menu Background in other GUIs" is now the first option of the Backgrounds page (above "Custom GUI Backgrounds"), both in the Celeritas page and in the Forge config.
- World blur (Backgrounds page) no longer skips inventories, chests and chat by itself; those screens now use the HUD blur settings. Books are still never blurred.

## [0.3.1] - 2026-11-10

### Changed
- **World blur rewritten as a dual-filter Kawase blur.** The frame is downsampled through a chain of five framebuffers (1/2, 1/4, 1/8, 1/16, 1/32; the main framebuffer is level 0) and upsampled back, with the last upsample blended over the screen. The shaders sample at half-texel offsets scaled by a tap offset, which spreads the blur widely without breaking up the picture. The radius now grows smoothly with `worldBlurPercent` (more levels plus a tap offset from 1 to 2) instead of jumping at fixed steps. The framebuffer chain is rebuilt automatically when the window is resized.

### Added
- **Blur fade** (`[general] worldBlurFadeMs`, 0 to 2000 ms, default 200): the blur fades in when a screen opens and fades out after it closes. 0 = instant. Available in the Forge config (Backgrounds) and on the Celeritas "Backgrounds" page, EN/VI.

## [0.3.0] - 2026-11-08

### Added
- **Main Menu background in other GUIs** (`[general] useMainMenuBackground`, default off): outside a world, every screen vanilla draws with the dirt texture (options, world list, server list, ...) shows the Main Menu background (shader, image, panorama or slideshow, with the Main Menu settings; a vanilla main menu mode uses the panorama). The background is rendered once per frame into an offscreen buffer and used to fill all dirt panels, lists included. Screens opened in a world are not affected. The brightness of the GUI backgrounds setting still applies.
- **Transparent GUIs in a world** (`[general] worldTransparent`, default off): screens that vanilla draws with the dirt texture (Controls, Language, Resource Packs, Statistics, ...) get no background when opened in a world, so the world shows through.
- **World blur** (`[general] worldBlurPercent`, 0 to 100, default 0): blurs the world behind screens opened in a world (inventories, books and chat are excluded). Done at reduced resolution with a separable Gaussian blur, so it is cheap.
- The new options are in the Forge config (Backgrounds) and on the Celeritas "Backgrounds" page, EN/VI.

## [0.2.1] - 2026-11-07

### Added
- **GUI background dim** (`[hud] guiDimPercent`, 0 to 150, default 100): strength of the dark gradient vanilla draws behind a GUI opened in a world (inventory, chat, creative menu...). 100 is vanilla, 0 removes the dimming, above 100 is darker. Available in the Forge config (HUD) and on the Celeritas "HUD" page.

### Fixed
- The player model in the inventory rendered wrongly (dark face, black transparent skin layers) while a HUD hidden with F1 was kept hidden. Drawing the chat history ourselves switches alpha testing and blending off, and a cancelled overlay skips the GL setup the screen drawn afterwards relies on. Utilis now restores that state (alpha, blend, depth, colour) after handling the overlay.

## [0.2.0] - 2026-11-07

### Added
- **HUD hidden stays hidden in GUIs** (`[hud] hideWithGui`, default on): like modern Minecraft, a HUD hidden with F1 no longer comes back when a GUI (chat, inventory, ...) is opened. Vanilla 1.12.2 draws the whole in-game overlay whenever a screen is open. Implemented by cancelling Forge's `RenderGameOverlayEvent.Pre` (type ALL), so no Mixin is involved.
- **Keep chat history** (`[hud] keepChat`, default on): the chat history stays visible while the HUD is forced hidden (modern Minecraft hides it too).
- New "HUD" screen in the Forge config and "HUD" page in Celeritas, EN/VI.

## [0.1.2] - 2026-11-07

### Added
- **Main menu overlay** (`overlayPercent`, 0 to 100, default 100): strength of the whitish and dark gradients that vanilla draws over the main menu background. Lower it, down to 0, for a clearer shader, image, panorama or slideshow. Only applies while a custom main menu mode is shown. Available in the Forge config (Main Menu) and on the Celeritas "Main Menu" page.

### Changed
- The Utilis log is now written directly into the data folder: `<.minecraft>/utilis/latest.log` and `previous.log`. The `utilis/logs` folder is no longer used.

## [0.1.1] - 2026-11-04

### Added
- **Zoom** (`zoomPercent`, 25 to 400, default 100): zooms the background in or out around the screen centre.
  - Shaders are re-rendered at the new scale, so they stay sharp. Native shaders get a redirected `gl_FragCoord`; Shadertoy-style shaders receive the zoomed coordinate in `mainImage`.
  - If a shader cannot be compiled with zoom support, Utilis retries without it, keeps the shader working and writes a warning to `utilis/latest.log` (zoom is then ignored for that file).
  - Zooming out mirrors the background (shaders and images), so the whole screen is always filled and a shader is only evaluated on-screen.
- **Animation speed** (`speedPercent`, 0 to 400, default 100): scales the time given to shaders (`u_time`, `iTime`, `time`, `iTimeDelta`). 0 freezes the animation. Changing it does not make the animation jump, and long hitches (loading, dragging the window) are clamped.
- Both options are available in the Forge config screen (sliders) and on the Utilis page of the Celeritas settings (percent sliders), with English and Vietnamese texts.
- New uniforms set by Utilis: `utilis_zoom`, `utilis_viewport` (used internally; no warning is logged for them).

### Added (Main Menu)
- **Main menu background** with its own settings category (`[mainmenu]` in `utilis.cfg`, "Main Menu" screen in the Forge config, "Utilis Main Menu" page in Celeritas). Values are independent of the GUI background ones. `mode` selects:
  - `vanilla`: unchanged.
  - `background`: a shader or image from the `backgrounds` folder, with its own brightness, zoom, speed and FPS limit.
  - `panorama`: your own 6 images (`utilis/MainMenu/panorama/panorama_0..5.png|jpg`, or sub-folders as extra sets) or the vanilla faces, with zoom, speed, blur and brightness. Rewritten to save GPU: one pass of six quads at the real resolution instead of vanilla's 64 cube draws into 256x256, a copy and 8 blur passes. Blur uses mipmaps (no extra passes).
  - `slideshow`: images from `utilis/MainMenu/slideshow` with duration, cross-fade and shuffle. Only two textures are alive; the next image is decoded on a background thread.
- Main menu FPS limit, GPU-hang protection for main menu shaders (`MainMenu/.shader_active`), automatic reload when the files or settings change, and a fallback to the vanilla panorama (logged once) on any error.
- Forge config now has two sub-screens: "GUI Backgrounds" and "Main Menu".
- Image backgrounds use a plain GL texture (no CPU copy of the pixels kept in memory).

- All main menu files live in `utilis/MainMenu/` (`panorama/`, `slideshow/`); folders from earlier dev builds (`utilis/slideshow`, `utilis/panoramas`) are moved there automatically. `panoramaSet=auto` (default) uses the six images placed directly in `MainMenu/panorama`.
- The settings pages are named "Backgrounds" and "Main Menu" in both Celeritas and the Forge config.

### Fixed
- Main menu panorama was drawn rotated by 90 degrees: vanilla rolls the scene and compensates when it copies the result to the screen, which does not apply when drawing directly.
- Forge config screen: the sliders showed rounded or meaningless numbers (for example `0`, `-1`, `-2147483648`) and hid fractional values, because Forge treats float properties as strings. Brightness, zoom and speed are now whole-percent integer properties (`brightnessPercent`, `zoomPercent`, `speedPercent`) with proper ranges. Old `brightness`, `zoom` and `speed` values in `utilis.cfg` are converted automatically.
- Forge config screen: tooltips said "No tooltip defined" and ranges were lost after applying settings from the Celeritas page, which reset the property comments and ranges. The Celeritas page now updates properties in place, and the config screen re-applies ranges, comments and language keys every time it opens.
- Forge config screen: option names and tooltips showed raw names when the resource manager did not load the mod's lang files. Utilis now adds its texts to Minecraft's language table after every resource reload.
- Options in the Forge config screen are shown in a fixed, logical order.

### Changed
- Shader time is now accumulated per frame instead of being measured from game start.
- Settings-only changes (brightness, zoom, speed, FPS limit) no longer recompile the background; it is reloaded only when the selected file or its contents change.
- Log: "Loaded background" is written once per file version, and a failing file is reported once (edit and save it to retry) instead of on every reload.

## [0.1.0] - 2026-11-03

First release. Target: Minecraft Forge 1.12.2 (14.23.5.2860), Java 8. Client-side only.

### Added
- **Custom GUI backgrounds.** Replaces the dirt background (`textures/gui/options_background.png`) on every screen that uses it: menus, option screens, world/server/mod/resource-pack lists and loading screens. Applied automatically; no per-screen setup.
- **Shader backgrounds** (`.fsh`, `.frag`, `.glsl`):
  - GLSL `#version 120` shaders, with `main()` or Shadertoy-style `mainImage()`.
  - Uniforms: `u_time`, `u_resolution`, `u_mouse`, `u_texture` (vanilla dirt); `iResolution`, `iTime`, `iTimeDelta`, `iFrame`, `iMouse`; `time`, `resolution`, `mouse` (GLSL Sandbox).
  - Uniforms are filled according to the type the shader declares (for example `iResolution` as `vec2` or `vec3`, `iFrame` as `int` or `float`).
  - Output is multiplied by the GUI dimming and the `brightness` setting.
- **Image backgrounds** (`.png`, `.jpg`, `.jpeg`, `.bmp`, `.gif` first frame): scaled to cover the screen without stretching; images larger than 4096 px are downscaled.
- **Own data folder** `<.minecraft>/utilis/`, created automatically: `backgrounds/` (your files), `examples/` (sample shaders), `utilis.cfg`, `logs/`, `README.txt`.
- **Hot reload.** Editing a background file or `utilis.cfg` is applied within about one second; F3+T also re-reads the config.
- **Own log file** `utilis/logs/latest.log` (previous run in `previous.log`), separate from the Minecraft log. Records GPU/OpenGL/GLSL info, loaded backgrounds, shader compile errors and warnings.
- **Uniform warnings.** The log lists uniforms a shader uses that Utilis does not provide, unsupported uniform types and unsupported texture inputs (`iChannel`).
- **Menu FPS limit** (`menuFpsLimit`, 0-240): caps the frame rate on screens without a world while a custom background is shown. 0 keeps the game's own limit.
- **Settings screens:**
  - Forge config screen (Mods > Utilis > Config), works with or without Celeritas.
  - Optional "Utilis" page in the Celeritas video settings when Celeritas is installed.
  - English and Vietnamese translations; texts fall back to the built-in lang files if Minecraft does not load them.
- **Safety:**
  - A shader that fails to compile or link falls back to the vanilla dirt background.
  - GPU hang protection (`safetyMarker`): if the previous session ended abruptly while a shader was active, that exact file version is skipped until it is edited.
- Mod icon.

### Technical notes
- Mod ID `utilis`, package `net.Utilis`.
- Two Mixins (`TextureManager.bindTexture`, `Tessellator.draw`) switch the shader on when the dirt texture is bound and off after the single draw call that follows; a third (`Minecraft.getLimitFramerate`) applies the FPS cap. No Mixin targets `GuiScreen`.
- Requires MixinBooter. Celeritas is optional.

### Known limitations
- Shadertoy shaders that read texture inputs (`iChannel0..3`) are not supported.
- The background replaces dirt only; the in-world gradient behind menus is unchanged.
- Shader errors that only appear at run time (for example a division by zero giving a black screen) cannot be detected automatically.
