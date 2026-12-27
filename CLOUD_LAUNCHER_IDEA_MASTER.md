# BATCH 15 (newest, overrides older statements below, including "cutscene not implemented" and "apply over" steps)
Ship with update.zip through the Apply Update workflow.

## BATCH 15 RESULT (2026-12-27)
Done:
- Merged the two unapplied overlays onto the current repo.
- FIXED a build error inside that overlay: ContextAwareDoneListener used an undefined `context` (now ContextExecutor.getApplication()).
- Cutscene: feature/cutscene/{CutsceneScene (pure Java), CutsceneView, LaunchCutscene}. Hooked in LauncherActivity; theme prompt and notification permission wait for it. More menu: Replay Intro, Intro on startup ON/OFF.
- PerfBoost: sustained-performance mode only from the user's Video setting.
- CurseForge: null-safe allowModDistribution.
- Themes: catalog URLs -> github.com/mushashem87-cpu/cloud-themes/releases/download/v1/<id>.zip (repo must be PUBLIC, user creates it); 404 message; optional sha256; tools/make_theme_package.py.
Tested on a computer:
- CutsceneScene rendered to video with steve.png through a Java2D back-end (not Android).
- CutsceneView + LaunchCutscene compiled with javac against hand-written stubs.
- javac error comparison, green base vs merged: used to find the `context` bug (Android SDK missing, so this cannot catch everything).
- make_theme_package.py produced a valid ZIP from dummy files.
NOT tested: Gradle build, any phone run, Kotlin compile, CurseForge request, theme download, FPS.
Not done: replay/editor, HUD, gamepad, backup review; videos 1000466666/7.mp4 and the other listed zips were not uploaded.
Next: user builds; on red build send log. Compare FPS A/B on the same spot (Sustained performance off/on).

---

# CLOUD LAUNCHER — MASTER ENGINEERING HANDOFF

Last updated: 2026-12-27
Release artifact: `CloudLauncher_Complete_Update.zip` (flat-root source overlay)

## 1. Source of truth and merge result

- Canonical full source used as the base: `ZalithLauncher-main (1).zip` supplied by the project owner.
- Also inspected: `update (16).zip`. It is not a complete source archive. A file-level comparison found **200 files from the full source absent from update (16)** and one differing shared source file: `ModChecker.kt`.
- The update (16) `ModChecker.kt` change made the “no more reminders” checkbox visible, but also removed Cloud's compatibility findings from the warning dialog. The completed source keeps the checkbox behavior **and** retains the compatibility findings. The full source's missing files, wrapper, license, and runtime assets were not deleted or replaced.
- Cryogenic reference inspected: `Cryogenic-Launcher-main.zip` r2.1.0. It was used as a feature/architecture reference only. No Cryogenic source file, logo, Hyoka mascot, artwork, or original documentation was copied into this patch.
- No signing keystore or private signing key from update (16) is included in this patch.

## 2. Non-negotiable preservation rules

- Keep Zalith/Cloud account authentication, Minecraft version selection, mod-loader installation, downloads, game directory selection, renderer setup, and game launch pipeline.
- Keep user's downloaded mods, saves, screenshots, recordings, custom controls, custom themes, and settings intact.
- Compatibility scan is advisory: it never removes/disables mods and never blocks launch.
- FPS presets back up and restore settings; only known settings already present are tuned.
- Theme reordering migrates old indexes and keeps the old physical artwork filenames/folders mapped to their intended characters.
- Recording microphone capture is opt-in. GPU capture is described accurately as GPU surface/framebuffer blit, not literal memory zero-copy.
- Do not claim FPS gains or successful real game launch without an actual device benchmark/test.

## 3. Implemented in the unified update

### Home / launcher UI
- `ThemedHome.java` is a landscape-friendly unified launch console: Minecraft profile/loader/version and primary Play action are grouped together; account and the character artwork remain accessible without duplicating version cards.
- Existing navigation targets and original launcher launch intent remain in use. The update does not replace the Android launcher with an HTML mockup.
- `view_cloud_menu.xml` groups Cloud in-game actions under the CLOUD ARENA identity while preserving the existing view IDs and handlers.
- Account, download, settings, version and skin actions remain connected to their existing implementations.

### FPS / responsiveness
- `FpsBoost.java` tunes only option keys that already exist in the user's `options.txt` and known Sodium/ImmediatelyFast keys that exist in installed config versions.
- Stores original values and restores the managed values when FPS Boost is switched OFF.
- JSON settings restore is selective: values changed by Cloud are restored, while unrelated settings subsequently changed by the user or another mod are retained.
- Removed the unsafe `experimental_disable_error_checking` write; Cloud does not turn off renderer error checking as a performance “tweak”.
- `PerfBoost.java` requests supported sustained-performance mode and the highest refresh mode for the current display resolution, requests unbuffered touch dispatch, and restores the original per-window refresh preference and calling UI-thread priority when Smooth Mode is turned off. It does not pin CPU cores or reprioritize Minecraft's renderer thread.
- `NetStats.java` labels its TCP probe as “Internet RTT”; it is not represented as the connected Minecraft server's ping.

### Capture / Replay
- `GameRecordingController.java`, `RecordingSettings.java`, and `GameRecorder.java` now pass the user's GPU-capture, microphone, and quality/codec preferences through to the recorder.
- H.264 is preferred for the lower-overhead default; HEVC is preferred for the quality preset, with fallback to the other encoder.
- Optional microphone recording is OFF by default and requests `RECORD_AUDIO` only when enabled.
- GPU surface capture is opt-in and used only for compatible `SurfaceView` / non-cropped capture paths. The EGL bridge attempts the GL framebuffer blit path; `PixelCopy` remains the fallback when native capture is unavailable.
- Native successful swap count feeds the recorder's frame counter. Java polling is stopped after native capture becomes active rather than waking the Java handler for every frame.
- Instant Replay now sizes its encoded RAM ring against device total/available memory (a 20–112 MiB cap) instead of a fixed 160 MiB ceiling, reducing the risk of large replay buffers causing memory pressure or OOM on lower-RAM phones. A memory-limited buffer can hold less than the selected look-back duration; the saved duration callback reports the actual clip length.
- The correct name is **GPU Surface Capture**: a GPU blit avoids the CPU PixelCopy readback; it is not claimed as a strict zero-copy DMA path.
- Internal game playback audio is not claimed as captured. Current optional audio path is microphone capture; internal playback audio requires a separate Android MediaProjection consent path.

### Mod compatibility / launch preflight
- `ModCompatibilityScanner.kt` checks duplicate IDs, declared Fabric/Quilt conflicts and breaks, declared required dependencies, Forge/NeoForge dependency metadata, and known renderer/shader replacement families.
- The scan is read-only and advisory. Existing device-specific ModChecker warnings remain intact.
- Findings are cached using a SHA-256 fingerprint over mod paths, file sizes and modification timestamps, so unchanged archives do not need to be reopened by this additional scanner each launch.
- The single-mod/missing-required-dependency case is covered; the scanner does not incorrectly skip a scan when only one mod is installed.
- `ModChecker.kt` keeps update (16)'s visible “no more reminders” checkbox but does not lose the Cloud compatibility warning section.

### CurseForge
- `CurseForgeCommonUtils.kt` now requests `pageSize=50`, bounded by the documented maximum pagination offset, advances by the number actually returned, and handles empty/malformed responses explicitly. The official API's maximum page size is 50 (official documentation: https://docs.curseforge.com/rest-api/).
- `ApiHandler.java` now reads HTTP error streams, logs meaningful 401/403/429 hints and `Retry-After`, handles 404 cleanly, disconnects in `finally`, and avoids logging query strings.
- Added a masked CurseForge API-key field and a background “Test CurseForge Connection” action in Cloud features. The key stays in app preferences and is not logged or hard-coded by this update.
- If no key is configured, the existing public mirror route remains available. Official API live verification still requires a valid key and device network access.
- `CurseForgeModPackInstallHelper.kt` handles missing or malformed loader IDs without a crash.

### Themes / media / artwork
- Logical catalog order is **Jin-Woo #1 → Gojo #2 → Sukuna #3 → Killua #4 → Raiden Shogun #5 → Makima #6 → 2B #7 → Boa Hancock #8**.
- Existing physical artwork files are not renamed. Logical Gojo #2 maps to physical folder/file #3, and Sukuna #3 maps to physical #2.
- Preferences, card-mix slots, stored theme presets, and imported legacy presets are migrated/versioned to preserve the selected character after reordering. Preset application triggers preference migration before writing any card slots, avoiding a first-run swap of newly selected themes.
- The motion setting immediately starts/stops currently attached hero animation, and entrance animations respect the same setting. Only the welcome/hero art is animated; side/version/account cards and the custom home-picture preview are static.
- `ThemeAutoSorter.java` and `sort_themes.py` use the same logical order and physical mapping.
- `ThemeStoreDialog.java` is now a complete package Theme Vault with URL editing, download progress and Apply. `ThemePickerDialog.java` shows missing themes as Download and blocks applying an uninstalled package. `ThemePackageManager.java` owns catalog parsing, downloading, validation, extraction, install state, and package persistence.
- `BuiltinWallpapers.java` is now a compatibility no-op; run `tools/REMOVE_OLD_THEME_MEDIA.py` before building to remove old character media resources 1..8 from the source.
- Character theme media is now download-on-demand and is not shipped in the APK. `assets/themes/catalog.json` defines eight IDs and editable package URLs. The user can also set each HTTPS ZIP URL from Theme Vault without rebuilding.
- The default Sung Jin-Woo package is requested on first launcher entry. Other seven packages remain NOT DOWNLOADED until the user requests them.
- A theme ZIP must contain `theme.json` and six complete slots: main, sidebar, welcome, version, account, picture. Downloads are size-bounded, HTTPS-only, validated, path-traversal guarded, staged, and installed atomically under app-private `files/themes/<id>/`.
- ThemeCardArt reads downloaded package assets; BackgroundManager applies the downloaded main background. Existing custom user wallpapers are preserved.
- MP4 artwork posters are extracted in a background executor and cached; only the welcome/hero art animates by default. Other small cards use cached still artwork to reduce simultaneous decoders/GPU work.

### Other integration
- `MainMenuFragment.java` exposes the existing skin manager as the Skin Wardrobe entry; it reuses the existing skin implementation rather than a mock.
- About and Cloud menu labels reflect the Cloud identity and feature groupings.

## 4. Files changed / added

The overlay ZIP is generated by byte-comparing the final worktree with the canonical full source. It contains only changed/new project-relative files, plus this handoff and notices. It does not contain a nested project folder, rebuilt APK, user data, or signing keys.

The principal source areas changed are:
- `ZalithLauncher/src/main/java/com/movtery/zalithlauncher/feature/fpsboost/`
- `ZalithLauncher/src/main/java/com/movtery/zalithlauncher/feature/perf/`
- `ZalithLauncher/src/main/java/com/movtery/zalithlauncher/feature/recorder/`
- `ZalithLauncher/src/main/java/com/movtery/zalithlauncher/feature/hud/`
- `ZalithLauncher/src/main/java/com/movtery/zalithlauncher/feature/mod/parser/`
- `ZalithLauncher/src/main/java/com/movtery/zalithlauncher/feature/download/platform/curseforge/`
- `ZalithLauncher/src/main/java/com/movtery/zalithlauncher/feature/theme/`
- `ZalithLauncher/src/main/java/net/kdt/pojavlaunch/modloaders/modpacks/api/`
- `ZalithLauncher/src/main/jni/ctxbridges/gl_bridge.c`
- `ZalithLauncher/src/main/res/layout/` and `res/raw/`
- `ZalithLauncher/src/main/assets/themes/t1/` and `t3/`
- `sort_themes.py`

## 5. Validation actually performed

- `ModCompatibilityScanner.kt` compiled with local stubs for the existing Cloud model/TOML interfaces and bundled Gson; fixture tests passed for duplicate IDs, declared conflicts, missing dependencies with one mod and multiple mods, and cache write/read.
- `FpsBoost.java` compiled with a local `org.json` compatibility stub and passed a fixture test: known option changes apply, unknown options remain, managed Sodium/ImmediatelyFast settings restore, and unrelated mod settings edited while the preset is active survive restoration.
- `ApiHandler.java` compiled with local Android/network dependency stubs and bundled Gson.
- Changed XML files `view_cloud_menu.xml` and `fragment_about_info_page.xml` parsed as well-formed XML.
- `sort_themes.py` passed Python compilation and a functional mapping check for Gojo #2 / Sukuna #3 while retaining original physical artwork folders.
- No character artwork packages are included in the new APK assets. Only the catalog and package-format documentation are bundled.
- ZIP structure and file paths are checked before delivery.

## 6. Not verified / not claimed

- Full Android Gradle build could not run: Gradle Wrapper attempted to fetch Gradle 8.11.1 but DNS/network access to `services.gradle.org` was unavailable. No Android SDK is configured in this environment.
- Android NDK/native `gl_bridge.c` compilation could not be run here.
- No APK was produced; no physical Android device/emulator was available for runtime validation.
- No actual CurseForge request was verified with the owner's API key. Use the in-app Test CurseForge Connection action on-device.
- No real Minecraft start, mod-loader install, Microsoft sign-in, full download, replay export, or touch/gamepad hardware test was run.
- ThemePackageManager compiled with local stubs, but no actual remote HTTPS ZIP was downloaded and installed on Android. Package hosting URLs still need to be configured by the owner.
- A dedicated cinematic launcher cutscene sequence has NOT been implemented in this patch. Existing animated welcome/background media is not the same as a scripted cutscene.
- No FPS benchmark was run; no FPS improvement number is claimed.
- The work does not claim to add a complete live streaming service, multiplayer room hosting, extension SDK, or native chunk editor. Those are not implemented by this update.

## 7. Delivery rules

- Apply `CloudLauncher_Complete_Update.zip` over the root of the canonical full source tree from `ZalithLauncher-main (1).zip`.
- Do not apply it over the incomplete `update (16).zip` archive.
- Preserve the full source `LICENSE`, `gradle/`, Wrapper, `jre_lwjgl3glfw/`, `ZalithLauncher/libs/`, and all runtime assets.
- Keep this document and `IDEA.md` accurate in the delivered source. Do not promote “not verified” items to “done” without real test evidence.

## 8. Exact package files
- `PATCH_MANIFEST.txt` lists every changed and added project-relative path in this overlay.
- `APPLY_PATCH.txt` gives the canonical base archive and safe extraction procedure.
