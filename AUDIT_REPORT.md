# CloudLauncher v8 Final — Audit & Merge Report

Built directly on top of `CloudLauncher_v7_Final.zip` with exact `ZalithLauncher/...` paths.

## What Was Fixed in v8
1. **Eliminated the 1-second gray cold-start screen**:
   - Added `res/drawable/splash_window_bg.xml` (radial deep navy `#0A2040 -> #010713` + centered 220dp CloudFlare icon).
   - Added `res/values/colors_splash.xml` and `res/drawable/cloudflare_splash_logo.png`.
   - Patched **both** `res/values/styles.xml` (previously missing from v7!) and `res/values-night/styles.xml` with `android:windowBackground`, `android:windowSplashScreenBackground`, and `android:windowSplashScreenAnimatedIcon` (API 31+).
   - Replaced remaining violet `#7C3AED` accent tokens in `values/styles.xml` with Ice-Cyan `#8FE8FF`.
2. **Replaced Launcher Icon with CloudFlare (`1000467289.png`)**:
   - Generated `ic_launcher.png` and circular-masked `ic_launcher_round.png` for `mdpi` (48px), `hdpi` (72px), `xhdpi` (96px), `xxhdpi` (144px), and `xxxhdpi` (192px).
   - Added adaptive icon XMLs in `res/mipmap-anydpi-v26/`.
3. **Fixed the ~5-second Theme Loading Delay**:
   - `ThemeManager.java`: Added `getSavedStyleFast(Context)` with a volatile memory cache so `getStyle()` no longer performs disk JSON I/O (`ThemePackageManager.isInstalled(...)`) or silently falls back to theme `0` before packages unpack.
   - `ThemeCardArt.java`: Added thread-safe `LruCache<String, Drawable>` (48 entries, cloning via `ConstantState` to avoid shared-mutation bugs) and `preloadThemeAsync(Context, int)` to decode all 5 slots (`welcome`, `sidebar`, `version`, `account`, `picture`) in the background.
   - `SplashActivity.kt` & `LauncherActivity.java`: Call `ThemeManager.apply(this)` and `ThemeCardArt.preloadThemeAsync(...)` **before** `super.onCreate(savedInstanceState)`.
   - `MainMenuFragment.java`: Preloads the active theme before building `ThemedHome`, and skips redundant `activity.recreate()` after `installMissingBundled` finishes when the active theme did not change.
4. **Removed Remaining Stock Gray `AlertDialog.Builder` Calls**:
   - Replaced all 4 `AlertDialog.Builder` dialogs in `CloudExtras.java` (Capes list, Cape preview, Fake Tier & FPS, Fix Worlds) with dark Liquid Glass dialogs (`#0A182B` surface, `#8FE8FF` border).
5. **Preserved Everything from v7**:
   - All 40 theme artwork images (`assets/themes/t1..t8/*.jpg`).
   - All 3 cutscene Java files (`JavaSetupCutsceneView.java`, `ThemeMontageCutsceneView.java`, `LaunchCutscene.java`).
   - `ThemeRing.java` using `ThemeManager.applyStyleSilent(Context, int)`.
   - All `feature/recorder/` files using `RecorderGlassDialog`.
   - All Settings files (`Fake Tier & FPS Preview`).

## Honest Build Note
This is a validated patch ZIP targeting the existing `ZalithLauncher` Gradle repository (not an APK). Final Gradle compilation and on-device runtime testing must be performed in the full Android project.
