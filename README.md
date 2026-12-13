# UtilisMC
MC mod coding with LLMs

I am suck at coding and English so i ask LLMs do that for me.

# Utilis (Forge 1.12.2, Java 8)

Client-side mod.
Build: JDK 8, `./gradlew build` -> `build/libs/utilis-2.0.0.jar`. Mixin is bundled in the jar; MixinBooter is optional.
The font sheets (PNG) are not part of the source: put them in `<.minecraft>/utilis/Font/<font name>/` next to its `default.json`.
Optional: Celeritas adds an in-game options page (the Celeritas jar in `libs/` is compile-only).
Data folder: `<.minecraft>/utilis/` (config, backgrounds with shadersExample, MainMenu, Font; see README.txt created there). The log is `<.minecraft>/utilis/latest.log`.
