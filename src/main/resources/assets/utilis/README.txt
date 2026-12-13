UTILIS
======
Replaces the dirt background of every menu screen, and the main menu panorama, with shaders, images,
a 6-image panorama or a slideshow. Everything is configured from files in this folder or in game.

FOLDERS (inside <.minecraft>/utilis/)
  backgrounds/       Your shader and image files (used by the GUI backgrounds and by the main menu "background" mode).
  MainMenu/panorama/ Main menu panorama: panorama_0 ... panorama_5 (.png or .jpg), plus optional sub-folders as extra sets.
  MainMenu/slideshow/ Images for the main menu slideshow.
  backgrounds/shadersExample/  Sample shaders. Copy one into "backgrounds" to use it.
  Font/              One sub-folder per font (default.json + its PNG sheets); chosen with the Font slider.
  utilis.cfg         Settings.
The log is utilis/latest.log in this folder (previous run: previous.log). Shader errors and uniform
warnings are written there, not to the Minecraft log.

SETTINGS
  In game:  Mods > Utilis > Config (screens "Backgrounds" and "Main Menu"), or, with Celeritas installed,
            the "Backgrounds" and "Main Menu" pages of its video settings.
  Pages:    "Backgrounds", "Main Menu" and "HUD".
  By hand:  edit utilis.cfg. Changes are picked up automatically within a few seconds; F3+T reloads resources.

1) BACKGROUNDS  ([general] in utilis.cfg)  - every screen that vanilla draws with the dirt texture
  enabled, background (file name or "auto" = first file alphabetically), brightnessPercent (default 50),
  zoomPercent (25-400), speedPercent (0-400, 0 freezes shaders), menuFpsLimit, safetyMarker.
  Supported files:
    Shaders: .fsh .frag .glsl  (GLSL #version 120, or Shadertoy-style mainImage)
    Images:  .png .jpg .jpeg .bmp .gif (first frame)
  Edits to the selected file are applied automatically within about a second.
  If a shader fails to compile, the vanilla dirt background is used and the error is in the Utilis log.

  Extra options (all off by default):
    useMainMenuBackground  Outside a world, every dirt screen shows the Main Menu background instead (see 2).
    worldTransparent       In a world, dirt screens (Controls, Language, Resource Packs, Statistics...) have no
                           background, so the world shows through.
    worldListDimPercent    Darkness (0-100, default 50) of the middle of lists when worldTransparent is on; 0 = fully
                           transparent, 100 = black.
    worldBlurPercent       Blur (0-100) of the world behind screens opened in a world; books are not blurred, and
                           inventories, chests and chat use the HUD blur (see HUD) instead. Dual-filter Kawase blur: smooth, cheap, and the radius grows continuously.
    worldBlurFadeMs        Milliseconds the blur takes to fade in when a screen opens and out when it closes.

2) MAIN MENU  ([mainmenu] in utilis.cfg)  - independent from the Backgrounds settings
  mode = vanilla | background | panorama | slideshow
    vanilla    Unchanged.
    background A shader or image from the "backgrounds" folder (background=<file or auto>).
               Has its own brightnessPercent (default 100), zoomPercent, speedPercent and fpsLimit.
    panorama   Six images forming a 3D cube. Put panorama_0.png ... panorama_5.png in MainMenu/panorama
               (.jpg also works) and keep panoramaSet=auto. Extra sets: create a sub-folder with the same six
               files and set panoramaSet=<folder name>. panoramaSet=vanilla uses the resource pack's panorama.
               Options: panoramaBlur (0-100), zoomPercent, speedPercent (camera rotation), brightnessPercent.
               Rendered in a single pass (vanilla needs many); blur is free. Images are limited to 2048 px.
    slideshow  Images from MainMenu/slideshow, shown in alphabetical order (or random with slideshowShuffle).
               slideshowInterval = seconds per image, slideshowFade = cross-fade seconds (0 = instant).
  overlayPercent (0-100, default 100) is the strength of the whitish/dark gradient vanilla draws over the main menu
  background; lower it (0 = none) for a clearer picture.
  fpsLimit caps the frame rate on the main menu while a custom mode is active (0 = game default).
  If a mode cannot be loaded (no files, missing panorama face, broken shader) the vanilla panorama is used and
  the reason is in the Utilis log.

2b) PANORAMA MOTION  ([panorama] in utilis.cfg)  - used when the Main Menu mode is panorama
  motion = spin | sway | drift | still
    spin   Endless turn at yawSpeed (tenths of a degree per second, negative = other way). Defaults = vanilla.
    sway   Smooth swing left and right: swayRange (degrees to each side) and swayPeriod (seconds per swing).
    drift  Slow wandering that practically never repeats: driftRange (degrees) and driftSpeed (percent).
    still  No automatic turning.
  Vertical: pitchBase (look angle, vanilla 20), pitchRange (nod amplitude, vanilla 25), pitchPeriod (seconds, vanilla 126),
  rollRange (horizon tilt in degrees). breathePercent: slow zoom in and out. mouseParallax (-100..100): the view
  leans towards the cursor (negative = away). randomStart: start every game from a random heading and phase.
  Zoom and Animation Speed of the Main Menu page apply on top (speed scales all motion).

3) HUD  ([hud] in utilis.cfg)
  hideWithGui (default true): like modern Minecraft, a HUD hidden with F1 stays hidden while a GUI (chat, inventory...)
  is open. Vanilla 1.12.2 draws the HUD again whenever a GUI opens.
  keepChat (default true): the chat history stays visible while the HUD is forced hidden.
  guiDimPercent (0-150, default 100): strength of the dark gradient vanilla draws behind a GUI opened in a world
  (inventory, chat, ...). 100 = vanilla, 0 = no dimming, above 100 = darker.
  blurPercent (0-100, default 0) and blurFadeMs (0-2000, default 200): blur of the world behind inventories, chests,
  other containers and chat, with its own fade time. Independent from worldBlurPercent on the Backgrounds page.
  hideMenuWithF1 (default true): outside a world, F1 hides the buttons, texts and overlays of the menu and shows only the
  background; ESC (or F1) brings them back. F2 and F11 still work meanwhile.
  Mods that draw their own HUD without Forge's overlay events are not affected.

SHADER UNIFORMS
  Native:        u_time, u_resolution, u_mouse, u_texture (vanilla dirt)
  Shadertoy:     iResolution, iTime, iTimeDelta, iFrame, iMouse
  GLSL Sandbox:  time, resolution, mouse (0..1)
  The output is multiplied by the GUI dimming and the brightness setting automatically.

FONT
  Settings > Font (or Celeritas > Utilis > Font): a slider over the fonts. The first position is the unchanged 1.12.2
  font; the others are the sub-folders of utilis/Font. Each font folder holds a default.json (the list of providers:
  space, bitmap, unihex, like modern Minecraft) and the PNG sheets that file names (ascii.png, accented.png,
  nonlatin_european.png for the sample "Extended" font: put them next to its default.json; the mod does not ship them).
  A Utilis font draws thick glyphs for Vietnamese and many other languages. Force Unicode Font off = thick glyphs,
  on = thin Unifont. To make another font, copy the "Extended" folder, rename it and edit its files; F3+T re-reads it.
  Restart the game after changing them.

CHAT
  Settings > Chat (or Celeritas > Utilis > Chat): "Command Suggestions" shows a list of suggestions above the chat input
  while you type a command (text starting with "/"), like modern Minecraft.
  Up / Down or the mouse wheel: select. Tab or a click: insert the selection. Escape: hide the list.
  Up / Down walk through the sent-message history again when no list is shown (also after Escape).
  Tab no longer prints every match into the chat history. Plain chat text (player names with Tab) is unchanged.
  Off = vanilla 1.12.2 behaviour. Visible Suggestions: rows shown at once. Ghost Text: grey rest of the selection.

  Keep Chat History (keepHistory, default on): the chat is kept when you leave a world or server and when you restart the
  game. Messages are saved to utilis/chat_history.log and shown again when you join (old lines: not on the HUD, visible
  while the chat is open, followed by a separator). One history is shared by all worlds and servers. Saved Messages
  (historyLimit, 100-3000, default 500) is also the length of the chat; vanilla keeps only 100 lines.
  Chat Search (search, default on; needs keepHistory): Ctrl+F in the chat opens a search bar and a panel with the
  matching messages (every word must appear, case ignored, with the time of each message). Mouse wheel or Page Up /
  Page Down scroll, a click copies the message, Escape or Ctrl+F closes it.
  searchDimPercent (0-100, default 85): darkness of the search panel. searchHideChat (default true): hides the normal
  chat lines behind the panel while the search is open.

SOUND
  Settings > Sound (Forge config): "Individual Sounds" (individualSounds, default on) adds an
  "Individual Sounds..." button to the vanilla sound options. It opens a list with a volume slider (0-200%) for every
  sound of the game, modded ones included, on top of the category sliders. Drag the slider (5% steps, hold Shift for 1%
  steps); right-click it or click the R button to go back to 100%; > plays the sound; the search box finds sounds (all words must
  appear); "Changed Only" lists just the sounds you changed. 0% mutes a sound completely. Values are saved in
  utilis/sound_volumes.json (only the changed ones). A boost above 100% only has an effect while the sound is not
  already at the maximum volume (the game caps the final volume at 100%).

DEBUG (hidden, only in utilis.cfg)
  [debug] perfLog (default false): writes [perf] lines to latest.log (how long screens take to open and draw their first
  frames, shader compiles, image decodes, GPU uploads...). Turn it on only to look for hitches.
