# BATCH 34 (written before changing)
User: remove the claw slashes from control keys and keyboards. Keep theme ring, cutscene effects, Java progress. No gear or turbo restyle.

---
# BATCH 33 (written before changing)
User: keep batches 30-32, remove only the custom gear icon and the game-turbo menu style. Keep claws, theme ring, cutscene effects, Java progress.

---
# BATCH 32 PLAN (written before coding)
Replace key frame with three staggered cracked lion-claw slashes (theme colour) on control keys and both keyboards. Restyle the gear menu contents like a RedMagic game-turbo panel: action tile grid, cut-corner cards. Preview without WASD. Not compiled.

---
# BATCH 31 PLAN (written before coding)
Repo ZIP checked: batches 28-30 were NOT applied; this update.zip carries them.
Add: themed in-game gear (static, one spin, no FPS cost), themed frame on every control key, real byte progress for Java 8/17/21/25.
Later: video on a key, card layout/symbols on other pages. Nothing compiled or device tested.

---
# BATCH 30 PLAN (written before coding)
3D theme ring (Home > Themes). Theme welcome art + per-theme effect in the welcome cutscene.
Blocked: card layout and symbol removal on other pages (their sources are not in update.zip; need the full repo ZIP). Batch 29 result: not built yet.

---
# BATCH 29 PLAN (written before coding)
Liquid glass + theme accent on every screen through the shared background drawables, including the in-game gear button and game menu.
Real progress on the first-run install screen. Themed burst after the intro and on PLAY. Not yet: 3D theme ring.

---
# BATCH 28 PLAN (written before coding, 2026-12-27)
User approved bringing the new preview design into the app (this replaces the old "no design change" rule for this redesign).
Part 1 (this batch): stronger liquid glass; Home navigation on the right; words only (no symbols); theme art shown whole (never cropped);
cards pop in; entry cutscene colours follow the chosen theme. Title stays white with black outline. No feature removed.
Later: other pages, 3D theme ring, first-run Java screen wired to real install progress, second cutscene, PLAY animation.

---
# BATCH 27 PLAN (written before coding)
Worlds copied into saves do not show: auto-repair nested world folders on the home screen, and add "Fix Worlds" (extracts zips left in saves, flags Bedrock worlds, shows the real saves path).

---
# BATCH 26 PLAN (written before coding)
Wire capes (preview + selection), Fake Tier/FPS (launcher preview only) and safe world ZIP import into the existing More menu. New rows only, no design change.

---
# BATCH 25 NOTE (2026-12-27)
Merged all supplied update zips onto the latest update.zip (no code change: it already holds the newest copy of every source file). .github workflows and UPDATE_README_AR.txt from the old v24 overlay left out. Not compiled, not device-tested.
Still unwired: cloud/ classes (capes, fake tier/FPS, world import fixer) and their layouts.

---
# BATCH 24 NOTE (written before coding)
Bundle all eight supplied HD theme ZIPs for offline first-run installation, remove the forced startup download dialog, keep in-launcher web theme search/download, and add local theme preview art plus resolution details.

---
# Cloud Launcher - IDEA.md (updated 2026-12-27, batch 23)

## BATCH 23 PLAN (written before coding)
Ship the 8 user-supplied compressed themes in assets/themes/packages so one cumulative update.zip holds everything.

---
# Cloud Launcher - IDEA.md (updated 2026-12-27, batch 22)

## BATCH 22 PLAN (written before coding)
Compressed theme zips are about 1 MB, so they can ship in the APK: assets/themes/packages/<id>.zip.
If the file is there it is installed offline (same validation); otherwise download as before.

---
# Cloud Launcher - IDEA.md (updated 2026-12-27, batch 21)

## BATCH 21 PLAN (written before coding)
User's theme zips are 46-311 MB. Raise limits: package 180 -> 400 MB, expanded 260 -> 600 MB, messages too.

---
# Cloud Launcher - IDEA.md (updated 2026-12-27, batch 20)

## BATCH 20 PLAN (written before coding)
User asked for character pictures on the 8 vault cards. The user supplies the files:
assets/themes/preview/{jinwoo,gojo,sukuna,killua,raiden,makima,2b,boa}.{jpg,png,webp}. No file = card unchanged.

---
# Cloud Launcher - IDEA.md (updated 2026-12-27, batch 19)

## BATCH 19 PLAN (written before coding)
User: no theme is bundled; on first entry the player MUST download one of the 8 (his choice), then enters the launcher.
- ThemeStoreDialog: required mode (not cancelable, no CLOSE), same look and texts.
- MainMenuFragment: replace the "Jin-Woo / Later" popup with the required vault when no theme is installed.
- ThemeAutoSorter: recognise a hand-downloaded main wallpaper ("Cloud N Name.ext").
- Cutscene button: waiting for the user to say where (menu already has Replay and ON/OFF).

---
# Cloud Launcher - IDEA.md (updated 2026-12-27, batch 18: review + hardening)

## BATCH 18 PLAN (written before coding)
Base = update_merged_all_reviewed.zip (A). No design, text, color or animation changes.
- Fix CloudWorldImportFixer.kt Char literal (build breaker) and ThemePackageManager.safeInstalledName backslash check.
- Theme install: swap package first, then wallpaper; roll back on failure.
- Theme browser: per-hop HTTPS redirects with cookies (cookie support restored), reject HTML pages, unique temp file, WebView renderer crash + destroy handling.
- Atomic writes for ThemeAutoSorter and the Home picture; destroyed-activity check in ThemeStoreDialog.
- ApiHandler: a network timeout must not interrupt the thread.
- sort_themes.py: main wallpaper = MP4 only, copied losslessly; theme slot mapping unchanged.

## BATCH 18 RESULT (2026-12-27)
Done: everything in the plan above.
Tested: filtered javac pass over the Java overlay (no Android SDK, so types from Android/base are unresolved); XML/JSON/Python parse; sort_themes.py run on sample files.
NOT tested: Kotlin compile (no kotlinc), Gradle/APK build, any device. Base source was not reachable, so R ids, ZipUtils path safety and external signatures are unverified.
Not working features: classes in cloud/ are not called from outside cloud/; the native CMake file may not be part of the build. res/raw/cloud_wall_* is not read by any code in this overlay.

---
# Cloud Launcher - IDEA.md (updated 2026-12-27, batch 17)
Any AI/human continues from this file. Deep details: CLOUD_LAUNCHER_IDEA_MASTER.md.
RULES FROM USER: update this file BEFORE changing code. App text = ENGLISH. Reply in short Iraqi Arabic. Phone only (GitHub site + Termux + ZArchiver).
SHIP: update.zip (changed files only, paths from repo root) -> upload to repo ROOT -> Actions "Apply Update" -> "Build APK". Red build = user sends log.

## BATCH 17 PLAN (written before coding)
Goal: rebuild the entry cutscene to follow the reference video 1000466426.mp4 (voxel / Minecraft look). Replaces the batch 16 scene.
- Base = `update (19).zip` (batch 16). Repo HEAD does not have it applied yet, so this update.zip stays cumulative.
- Files: feature/cutscene/{CutsceneScene (pure Java), CutsceneView, LaunchCutscene}; LauncherActivity only to delay the update-package popup until the intro ends.
- Accent = ThemeManager.accent(activity): aurora, star glow, shockwave rings, title glow. Aurora also mixes polar teal/green.
- World = real blocks with procedural 16x16 textures made in code (snow, reflective blue ice, stone), stepped mountain summit, blocky distant ridges. No Mojang / Cryogenic assets.
- Timeline: 0.0-1.5 aurora sky + glowing star falls to the middle; 1.5-2.6 low angle on the player (real skin, steve.png fallback, slim/hat) on the summit looking up; 2.6-4.3 wide shot, player on the left on reflective ice, camera moves behind, star descends to the horizon; 4.3-5.2 flash + concentric rings that reveal Home.
- No text inside the cutscene (no PLAYER, no player name, no THE JOURNEY BEGINS).
- After a natural end: ~1.5 s "WELCOME TO" / "CLOUD LAUNCHER" over Home, fade in/out, tap or back closes it at once.
- Keep: SKIP, back key, Animations setting, once per process, menu replay, runWhenFinished.
- Verify: render a frame strip + MP4 through a Java2D back-end, javac check against stubs. State honestly what was not tested.
- CHANGE asked by user: the "CLOUD LAUNCHER" name in the welcome title is WHITE with a BLACK outline, no accent glow on the letters. Nothing else changes.

## BATCH 17 RESULT (2026-12-27)
Done:
- New CutsceneScene (voxel world, procedural 16x16 textures, one baked aurora texture tinted by the theme), CutsceneView and LaunchCutscene (welcome title over Home, 1.5 s). LauncherActivity delays the update-package popup until the intro ends.
- SKIP and back key close the intro without showing the title.
Tested in the sandbox (no Android SDK):
- javac of the 3 cutscene files against hand-written Android/app stubs: pass.
- Stress run of the scene logic on 6 screen sizes with all skin flags: no errors.
- Java2D preview renders of the timeline and all 8 accent colours.
NOT tested: Gradle/APK build, any real device (speed, real Home + title look, back key, lifecycle). The title and Home in the preview are imitations.

---
# Cloud Launcher - IDEA.md (updated 2026-12-27, batch 16)
Any AI/human continues from this file. Deep details: CLOUD_LAUNCHER_IDEA_MASTER.md.
RULES FROM USER: update this file BEFORE changing code. App text = ENGLISH. Reply in short Iraqi Arabic. Phone only (GitHub site + Termux + ZArchiver).
SHIP: update.zip (changed files only, paths from repo root) -> upload to repo ROOT -> Actions "Apply Update" -> "Build APK". Red build = user sends log.

## BATCH 16 PLAN (written before coding)
- Merge all latest uploaded updates cleanly onto batch 15 base (`update (18).zip`, which is identical to `update (17).zip` and already includes `Complete_Update` + `ThemePackages`).
- Upgrade entry cutscene (`CutsceneScene.java`, `LaunchCutscene.java`):
  - Full theme-adaptive palette driven by `ThemeManager.accent(activity)` (matches all 8 themes).
  - Replace flat dark arena & stuck swords with a polar aurora borealis sky, twinkling stars, crescent moon, diagonal falling meteors/shooting stars, layered distant mountains, and a sculpted 3D snow-dusted mountain peak directly beneath the hero.
  - Keep the 3D jointed character fall, impact shockwave/snow burst/shake, hero landing, rise, turn to camera, and heroic breathing idle centered on the mountain summit.
  - Remove mid-cutscene `"PLAYER" / <name>` slab and `"THE JOURNEY BEGINS"` text.
  - After the cutscene ends naturally and transitions back to Main Menu, briefly fade in/out a sleek theme-tinted **`CLOUD LAUNCHER`** title reveal over Home (dismissible on tap).
- No Cryogenic code or art copied.
- Syntax/balance check only (no Android SDK/Gradle in sandbox).

## BATCH 16 RESULT (2026-12-27)
- Merged batch 15 (`update (18).zip`, identical to `update (17).zip`, already including `Complete_Update` + `ThemePackages`).
- Upgraded `CutsceneScene.java`: polar aurora borealis ribbons, twinkling starfield, crescent moon, 12+ diagonal falling meteors + hero volley, 3 distant mountain layers, sculpted 3D snow-dusted mountain peak under `(0,0,0)`, full `ThemeManager.accent` adaptation, centered hero framing, removed mid-cutscene `PLAYER` / name slab & `THE JOURNEY BEGINS` & stuck swords/arena ring.
- Upgraded `LaunchCutscene.java`: after natural cutscene finish, fades smoothly into Home and briefly reveals a sleek theme-tinted `CLOUD LAUNCHER` title badge (tap to dismiss).
- Verified: stripped comments/strings brace/paren/bracket balance = 0 on all 3 cutscene Java files. NOT Gradle-compiled in this sandbox (no Android SDK).

---
# Cloud Launcher - IDEA.md (updated 2026-12-27, batch 15)
Any AI/human continues from this file. Deep details: CLOUD_LAUNCHER_IDEA_MASTER.md.
RULES FROM USER: update this file BEFORE changing code. App text = ENGLISH. Reply in short Iraqi Arabic. Phone only (GitHub site + Termux + ZArchiver).
SHIP: update.zip (changed files only, paths from repo root) -> upload to repo ROOT -> Actions "Apply Update" -> "Build APK". Red build = user sends log.

## BATCH 15 PLAN (written before coding)
- Base = current repo (ZalithLauncher-main (1).zip). Merge the previous assistant's two unapplied overlays (Complete_Update, then ThemePackages).
- Entry cutscene: real account skin (Steve fallback, slim arms), 3D jointed model, dark battle arena, fall, shockwave/dust/shake, hero landing, turn to camera, name reveal, THE JOURNEY BEGINS, fade to Home. SKIP button, back key skips, honours Animations setting, once per process.
- Themes: catalog links preset to GitHub Releases (repo cloud-themes, tag v1); optional sha256 check; tools/make_theme_package.py.
- FPS: Smooth Mode must not force Android sustained-performance mode (it caps clocks); only the user's Video setting turns it on.
- CurseForge: fix crash-on-missing-field; real fix for reliability is an official API key.
- NOT in this batch: replay/editor rewrite, gamepad, backup system (not reviewed).
- No Cryogenic code or art copied.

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
# PREVIOUS NOTES (repo IDEA.md, batch 14)
# Cloud Launcher - IDEA.md (SHORT, new version, 2026-12-11, batch 14 written)
Any AI/human can continue from this file. Old long file = IDEA_old.md (sections 0-14, the user keeps it). Read CloudLauncher_Handoff*.md for deep technical facts.
RULE FROM USER: update this file BEFORE changing code. App text = ENGLISH. Reply to the user in short Iraqi Arabic, tiny numbered steps, phone only (GitHub site + Termux + ZArchiver).

## 1. PROJECT + HOW TO SHIP
Fork of ZalithLauncher 1.4.1.4 (GPL-3.0), repo github.com/mushashem87-cpu/ZalithLauncher, applicationId com.cloudlauncher.app, module ZalithLauncher/src/main. Goal: "very very strong" launcher: FPS first, recording + instant replay + editor, themes.
Assistant has NO compiler/Android SDK (only brace/XML/id checks) -> honest, small, try/catch, standard APIs. Never promise FPS numbers.
Ship: (1) user makes a SMALL source zip in Termux (upload limit 30 MB, so exclude binaries):
  cd ~ && rm -rf cs && git clone --depth 1 https://github.com/mushashem87-cpu/ZalithLauncher cs && cd cs && git ls-files | grep -Ev '\.(so|jar|aar|png|jpg|jpeg|webp|gif|mp4|ogg|mp3|zip|ttf|otf|bin|gz|xz|7z|a|dex|apk)$' | zip ~/storage/downloads/cloud_src_small.zip -@
 (2) assistant edits real files, returns update.zip = changed files only (paths from repo root) + IDEA.md; (3) user uploads zip to repo ROOT -> Actions "Apply Update" -> "Build APK"; (4) red build = user sends log. Workflow files only by user.

## 2. STATE (2026-12-11)
Built + green: batches 1-6. Crash fixes IN REPO already: X1, X2.
Batches 8-14 (superset in update.zip):
- Cloud Glues default renderer.
- 23 Themes: 1..7 Cloud themes (incl. Toxic Rain 7), 8..15 original/Hana/Ren themes, 16..23 full-bleed 16:9 anime girl animated mp4 wallpapers (Crimson Rose, Frost Queen, Neon Cyber, Violet Witch, Ember Fox, Emerald Wind, Golden Sunset, Midnight Moon).
- ThemedHome.java: 4 layout families (sidebar, dock, neon bar, icon rail) + per-theme corner shapes/fonts/mirror/play pulse + Per-Card Mix (Play, Version, Account, Sidebar, Background can each have their own theme/accent).
- Unlimited actions per control button (6..256 with +/Remove).
- On-Screen Virtual Keyboard (Half/Full/Custom, GLFW key sending, Keystrokes highlight, Learn mode, drag/scale/opacity, only-while-recording) + PixelCopy recording hides typing UI.

## 13. BATCH 14 (2026-12-11, written BEFORE coding, NOT compiled)
- Regenerated cloud_wall_16.mp4 (Crimson Rose) and cloud_wall_23.mp4 (Midnight Moon) as full-bleed 16:9 widescreen scenes (no blurred sidebars); converted all 8 anime girl themes (16..23) to crisp 1280x720 4s animated mp4 wallpapers.
- ThemedHome.java: assigned varied layout families [0,1,2,3,0,1,2,3] to themes 16..23 and wired CardThemeManager per-slot accents (Play, Version, Account, Sidebar).
- CardThemeManager.java + ThemePickerDialog.java: added "Mix Card Themes" picker so each Home card/button can have its own independent theme.
- Merged OnScreenKeyboardOverlay.java (Half/Full/Custom, Keystrokes, Learn mode) + gear menu quick_virtual_keyboard + CloudMenu Controls button + ControlButton/GameRecordingController hooks.
