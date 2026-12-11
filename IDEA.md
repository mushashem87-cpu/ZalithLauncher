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
