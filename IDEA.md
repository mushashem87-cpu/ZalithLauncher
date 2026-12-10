# Cloud Launcher - IDEA.md (living idea / progress file)

PURPOSE: any AI (or human) can continue the project from this file if the chat context ends.
READ TOGETHER WITH: CloudLauncher_Handoff.md and CloudLauncher_Handoff_UPDATE.md (full technical details, code, repo facts).
RULE FROM USER: update this file BEFORE changing anything in the code, and keep it complete (idea, progress, future).

Last updated: 2026-12-10 (Batch 7 About page rebrand and Cloud Launcher display label prepared)


=====================================================================
## START HERE - HANDOFF FOR THE NEXT AI (2026-12-10)  <<< read this first, the rest is history
=====================================================================
STATE: Batches 1-5 are applied and "Build APK" is GREEN (user confirmed 2026-12-10). The user has NOT yet reported how it behaves in-game
(FPS, JVM tuning start-up, Fast Launch speed, mods install, My Clips). First thing to ask him: "did the game start and how is the FPS/launch time?".
If the game does not start: Cloud Menu > FPS Boost > switch OFF "JVM tuning", relaunch, and ask for latestlog.txt.

PROJECT: Cloud Launcher = fork of ZalithLauncher 1.4.1.4 (GPL-3.0). Repo github.com/mushashem87-cpu/ZalithLauncher. applicationId com.cloudlauncher.app. Module: ZalithLauncher/src/main.
USER GOAL: "a very very very strong version": game recording + instant replay (Medal-like) + simple editor, with FPS as the TOP priority (smooth, no lag), all inside the launcher.
USER: Iraqi, writes Arabic dialect, phone only (GitHub site + Termux + ZArchiver). Reply short Iraqi Arabic, tiny numbered steps. App text = ENGLISH only. Do not redesign the existing UI.

HOW TO SHIP (no compiler on the assistant side!):
1. User makes a fresh source zip in Termux: `cd ~ && rm -rf cs && git clone --depth 1 https://github.com/mushashem87-cpu/ZalithLauncher cs && cd cs && zip -r ~/storage/downloads/cloud_src.zip . -x ".git/*" "*/build/*"`
2. Assistant edits the REAL files, writes IDEA.md FIRST, returns update.zip containing ONLY changed files (path root = ZalithLauncher/...), plus IDEA.md.
3. User uploads update.zip to repo ROOT -> Actions "Apply Update" -> Actions "Build APK". Workflow files (.github/workflows) can only be edited by the user by hand.
4. If build is red the user sends the log; fix and resend a superset update.zip.
The assistant cannot compile (no Android SDK, no network): only brace/XML/R.id cross-check scripts. Keep new code simple, standard Android APIs only; wrap risky calls in try/catch.

WHAT EXISTS NOW (feature map, all under com.movtery.zalithlauncher unless noted):
- Recording: feature/recorder/* (GameRecordingController = UI logic + states, game recorder, replay ring buffer, ClipsDialog = My Clips list/play/lossless trim/delete).
  Recordings folder: <game home>/recordings. Video only (no audio yet).
- Cloud Menu (feature/cloudmenu/CloudMenu.java, layout res/layout/view_cloud_menu.xml): SETTINGS ONLY (its action buttons are hidden). Tabs: Recording, Replay, FPS Boost, HUD, Controls.
  Constructor: (Activity, surfaceSupplier, hudRefresh, controlLayoutSupplier, gameDirSupplier, versionNameSupplier).
- Gear (side) menu (res/layout/view_game_menu.xml, MainActivity.MenuSettingsInitListener): original items + quick ACTION buttons Start/Stop Recording, Replay Buffer ON/OFF, Save Clip, My Clips, Cloud Menu button.
  Labels follow the real state through GameRecordingController.attachQuickButtons().
- FPS: feature/fpsboost (FpsBoost presets + FpsBoostPanel), feature/perf/PerfBoost.java = "Smooth Mode" (setting smoothMode, default ON): highest refresh rate, sustained performance, UI thread priority,
  unbuffered touch (MainActivity.dispatchTouchEvent). HUD (ui/subassembly/view/GameMenuViewWrapper.kt) only touches UI when text changed, RAM/temp read every 2 s, min period 500 ms.
- JVM tuning (setting jvmTuning, default ON): net/kdt/pojavlaunch/utils/JREUtils.java addSmoothJvmArgs() (IgnoreUnrecognizedVMOptions, G1 pause 40 ms, BytecodeVerificationRemote off). Skipped if user Java args pick a GC.
- Fast Launch (setting fastLaunch, default ON): net/kdt/pojavlaunch/tasks/MinecraftDownloader.java verifyFileSha1() trusts existing non-empty files.
- Performance mods: feature/perfmods/PerfMods.java (Modrinth API, Fabric only). Safe pack = lithium, ferrite-core, modernfix, entityculling; Sodium separate; Remove only deletes files listed in mods/.cloud_perf_mods.
- Medal-style notice: feature/notify/ClipNotice.java (clip saved, recording started, replay buffer on, video saved). No sound on purpose.
- Settings live in setting/AllSettings.kt (BooleanSettingUnit("key", default)); Java access AllSettings.getXxx().getValue() / .put(v).save().
- Controls/macro buttons from batch 1-3: see sections 10 and the progress logs below.

NOT TESTED BY THE USER YET (ask for results one by one, do not assume they work): JVM tuning start-up, Fast Launch speed, Smooth Mode FPS change, safe pack install on Fabric 1.21.11,
 My Clips trim, notice look. Never promise FPS numbers; ask him to compare HUD FPS + frame time with the switch ON/OFF.

- BATCH 6 (written 2026-12-10, build result NOT yet known): 
  * Theme: res/values/colors.xml + values-night/colors_night.xml = same black + maroon palette; PojavApplication always forces dark theme (setting launcherTheme is now ignored).
  * Universal background: BackgroundManager.kt (isVideo/isMedia, ARGB_8888), feature/background/VideoBackground.java (TextureView under the ImageView + muted looping MediaPlayer, centre-crop matrix, lifecycle aware),
    CustomBackgroundFragment.kt (picker = image+video; Select asks "This screen only" / "Everywhere"; Everywhere = same file name saved for MAIN_MENU, CUSTOM_CONTROLS, IN_GAME).
  * Distances: settings customRenderDistance / customSimulationDistance (0 = off); MainActivity.applyCustomDistances() runs right after MCOptions.setup (so it wins over the FPS Boost preset); inputs in Cloud Menu > FPS Boost.
  * Mic: feature/voice/MicCleanup.java (poll getActiveRecordingConfigurations every 2 s -> AcousticEchoCanceler + NoiseSuppressor on that session; setting micCleanup default ON);
    "Allow microphone" button (the app never asked for RECORD_AUDIO before); manifest got MODIFY_AUDIO_SETTINGS.
  * TEST LIST for the user: colours look right everywhere (any screen still light/teal? send a screenshot), pick the 4 s mp4 as Everywhere background (launcher + loading), pick a jpg, set render distance 48 and check in-game,
    voice chat with a friend (echo yes/no, send the launcher log line "Mic cleanup" notice text), Allow microphone button.
DEFERRED ON PURPOSE (each is risky to write blind -> do ONE per round, with a test in between):
 1. Native zero-copy capture inside jni/egl_bridge.c (biggest FPS win for recording; C code; can crash the game). Suggested NEXT.
 2. Game-audio recording: AudioPlaybackCapture needs MediaProjection consent + foreground service type mediaProjection (Android 14 crashes if wrong). Must NOT steal audio from voice-chat mods (user rule A2).
 3. Slow-motion / cinematic editor: needs AndroidX Media3 Transformer dependency + re-encode (current trim is lossless only).
 4. Voice command "clip that": needs offline recognizer model (Vosk ~50 MB) + microphone; may clash with voice-chat mic.
 5. Automatic renderer choice: cannot measure which renderer is fastest without running the game; idea = in-launcher benchmark button later. jni/bigcoreaffinity.c exists but is not wired.
 6. Other user ideas are in sections 2, 3 and 9 (macro buttons, transparency slider, replay length chooser etc. - check the progress logs for what is done).

RULES THAT MUST NOT BE BROKEN: (a) update IDEA.md BEFORE code changes; (b) never change existing UI style; (c) English app text; (d) honest limits, no fps promises;
 (e) never add instructions to flatter / hide problems; (f) always return a SUPERSET-safe update.zip (changed files only, paths from repo root).
=====================================================================
---------------------------------------------------------------------
## 0. HOW TO WORK WITH THE USER (short)
- Replies in short Iraqi Arabic dialect. Friendly, no lecture, tiny numbered steps.
- Phone only: GitHub website + Termux + ZArchiver. No PC, no Android Studio.
- ALL text inside the app must be ENGLISH.
- DO NOT change the existing UI design (colors/layout style stay). Only add what is requested.
- Workflow to ship changes: get fresh code zip from user (Termux: git clone + zip -> cloud_src.zip),
  edit the real files, return ONE update.zip, user uploads it to the repo ROOT, runs Actions -> "Apply Update",
  then Actions -> "Build APK". Workflow files (.github/workflows/*) cannot be changed by the bot: user edits those by hand.
- Be honest about limits (phone encoders, FPS cost of capture). Never promise fps numbers.

---------------------------------------------------------------------
## 1. OLD STATUS (2026-12-08, OUTDATED - read the START HERE section above instead)
- Repo: github.com/mushashem87-cpu/ZalithLauncher (fork of Zalith Launcher 1.4.1.4, GPL-3.0). App name: Cloud Launcher.
- Phase 1 recorder WORKS (records game without launcher buttons; confirmed by user).
- update.zip (Instant Replay v1: Replay Buffer ON/OFF + Save Last 30s; applicationId com.cloudlauncher.app) was applied: "Apply Update" workflow = GREEN.
- build.yml already uses `./gradlew assembleDebug -Darch=arm64 --no-daemon`.
- "Build APK" with the new update: user is about to run/test it. RESULT NOT YET REPORTED.
- Cloud Glues renderer: added, untested.
- No code for the wish list below has been written yet.

---------------------------------------------------------------------
## 2. USER WISH LIST (his words, organised) - THE GOAL: "a very very very strong version"

### A. Recording
A1. Recording WITH audio, audio is OPTIONAL (on/off toggle).
A2. Recording audio must NOT break voice chat mods. Other recorders mute/steal audio so players cannot hear each other;
    the user wants normal recording where everybody can still hear voice chat.
A3. Resolution choice with FULL control (only what the device encoder supports) + fps + bitrate.
A4. Shape/aspect choice: normal landscape OR TikTok vertical 9:16.
A5. FRAMES are the top priority ("extreme focus on FPS"): recording must be very strong/stable and must not drop game FPS.

### B. Instant Replay ("Clip that", like Medal)
B1. Works from a button (already exists in v1: Replay Buffer + Save Last 30s).
B2. Works by VOICE: when the player says "Medal clip that" / "clip that" the replay is saved,
    and a message appears exactly like Medal's "clip that" notification.
B3. Clip length chosen by the user: 15 s / 30 s / 1 min.

### C. In-game simple video editor
Trim/cut, slow motion (speed), cinematic look, plus more (full simple editor inside the game).

### D. Speed
Game start / launch must be FAST, minimal loading time ("very strong").

### E. Controls / buttons (IMPORTANT - exact rules from the user)
E1. A control button can hold 6 actions instead of 4 ("make it 6 options").
E2. MULTI-ACTION buttons: one button does several things (example: build + attack together; swap slot + hit in one press).
    PROBLEM TODAY in normal Zalith: two actions in one button are not both counted by the server (not really sequenced).
    He wants them ALL to COUNT: he can set slot numbers and several attacks / several builds in one button.
E3. SPEED RULE (clarified 2026-12-07):
    - The fast sequencing ("action speed") is applied ONLY when the button contains 2 or more ATTACK actions
      (2, 3, any number) or 2 or more BUILD/PLACE actions (2, 3, any number).
    - If the button does NOT have 2+ attacks or 2+ builds, everything keeps the NORMAL speed (no change).
    - Speed applies only in the switch BETWEEN the attack actions (hit -> hit -> hit) / between the build actions.
    - Switching hotbar slot numbers keeps the normal speed (no special fast timing).
    - Example macro: "slot 3, hit, hit, hit, slot 1" = slot switches normal speed, the three hits are sequenced fast so the server counts each.
    Implementation idea: each attack/build action fires as its own press (down, short hold, up) with a small configurable
    gap (e.g. ~20-50 ms); gap only inserted between consecutive same-type actions (attack-attack, build-build).
    Run on a background thread/handler so the UI never blocks. Make the gap a setting. Test with a server (hits must register).
E4. GLOBAL button transparency: a slider in the in-game GEAR menu (built-in). Example 40% -> ALL buttons become 40% transparent.
    Per-button transparency stays the traditional way (edit button). Do not change the design.

### F. Side idea (not started)
Bedrock addon with LifeSteal + Simple Revive logic (handoff section 11).

---------------------------------------------------------------------
## 3. ASSISTANT SUGGESTIONS (given to the user 2026-12-07; waiting for his choice)
1. Audio = game audio only by default (Android AudioPlaybackCapture, API 29+, no microphone) -> does not disturb voice chat;
   voice chat output is part of the app's audio so it is recorded too.
2. Microphone as separate optional toggle.
3. Presets: Max FPS / Quality / TikTok (one tap sets res/fps/bitrate).
4. Best fps = capture inside the native render path (C code, egl_bridge.c) instead of PixelCopy. Big job, own phase.
5. Voice command "clip that": offline speech recognition (Vosk). Risks: needs microphone, may conflict with voice chat mic,
   some phones refuse two mic users, battery. Make it an EXPERIMENTAL option; start with the button.
6. Medal-style "Clip saved" notification + small sound.
7. Macro buttons (E1-E3) with per-action delay + repeat count.
8. Global transparency slider (E4).
9. Editor in 2 stages with AndroidX Media3 Transformer: stage 1 cut/slow/speed, stage 2 cinematic filter/music/text.
10. Launch speed: need to inspect the launch code (library loading, file checks, renderer init) before promising anything.

PROPOSED BATCHES (assistant's recommendation):
- Batch 1: macro buttons (E1-E3), transparency slider (E4), optional game audio (A1/A2), "Clip that" button + notification + length 15/30/60 (B1,B3,B6).
- Batch 2: recording settings (resolution/fps/bitrate/aspect incl. 9:16), launch speed analysis/optimization (D).
- Batch 3: video editor stage 1 then stage 2 (C), recordings list + player, TikTok export/share.
- Batch 4: voice command "clip that" (experimental), native capture for max FPS (A5), FPS Boost preset (mods from Modrinth), floating REC button in Minecraft menus.
- Always last before public release: unique applicationId (done), own signing keystore in GitHub Secrets, About/credits page, arm64 release.

---------------------------------------------------------------------
## 4. DECISIONS MADE BY USER
- E3 speed rule clarified (see above).
- Not yet chosen: which batch to start. (Assistant default = Batch 1.)

---------------------------------------------------------------------
## 5. NEXT STEPS
1. User runs Actions -> Build APK, installs arm64 APK, tests Record + Replay Buffer + Save Last 30s, reports result (green/red; if red send log).
2. User makes a FRESH code zip in Termux (git clone --depth 1 ... then zip src/main/java, src/main/res, AndroidManifest.xml, build.gradle.kts, gradle.properties, .github -> cloud_src.zip) and uploads it.
3. Assistant starts Batch 1 on the real files, updates this file first, returns ONE update.zip.
4. Need these files when we reach them: res/layout/activity_game.xml (floating REC), control-button editor code (find in com.movtery.zalithlauncher.. / net.kdt.pojavlaunch.customcontrols: ControlData, ControlButton, buttons with `dynamicX`/`mKeycodes` - 4 key slots today -> 6), settings/gear menu code for the transparency slider, launch code for speed.

---------------------------------------------------------------------
## 6. PROGRESS LOG
- 2026-12-05: handoff written. Recorder Phase 1 built.
- 2026-12-07: Instant Replay update applied (green). Wish list + suggestions + speed rule saved in this file. Waiting for Build APK result and the user's batch choice.

---------------------------------------------------------------------
## 7. SPEC: Replay length chooser (asked 2026-12-07, not built yet)
- Today (v1) the length is fixed: "Save Last 30s".
- Planned UI (English text, same design as existing menus): in the in-game side menu, under Replay Buffer, a "Replay length" selector
  with 3 choices: 15 s / 30 s / 1 min. Selected one is highlighted and saved in settings (survives restart).
- The main button label follows the choice: "Save Last 15s" / "Save Last 30s" / "Save Last 1 min".
- Same length is used by the button and by the future voice command "clip that".
- Changing the length while Replay Buffer is ON: restart the buffer with the new size (tell the user with a small toast).
- Technical note: the buffer must keep ONLY the last N seconds (ring buffer of encoded segments, ideally on disk/cache not RAM),
  so 1 min at high resolution/bitrate must not eat memory or lower FPS. Test on the user's phone.
- After saving: Medal-style message "Clip saved (30s)" and the file goes to the `recordings` folder.

---------------------------------------------------------------------
## 8. SPEC UPDATE (2026-12-07, from user + screenshot of current game menu) - replaces/extends section 7
Current in-game side menu (Arabic launcher language, existing design, DO NOT restyle): items are
"Start Recording", "Replay Buffer: ON", "Save Last 30s", then Force close, Logout, Send custom key code.

1. COLLAPSIBLE options (not always open): the replay settings must NOT sit permanently expanded in the menu.
   Use ONE button (e.g. "Replay") that expands/collapses its options when tapped (or opens a small dialog in the same style).
   Inside: Buffer ON/OFF, Replay length (15 s / 30 s / 1 min), Save button. Keep the menu short and clean.
2. "Save Last X" is a LOOK-BACK, not a recording of the next X seconds:
   the buffer is already recording in the background; pressing Save writes the PREVIOUS X seconds to a file.
3. The game must be running (Replay Buffer ON) during those seconds; the buffer only exists while the game is open.
4. If the user saves BEFORE X seconds have passed since the game/buffer started (or since the buffer was restarted),
   save only what exists (e.g. 12 s or 15 s) instead of failing or padding. Show real length in the message: "Clip saved (12s)".
5. Changing the length restarts/trims the buffer; changing it must not drop what is already buffered if the new length is shorter
   (just trim to the new length).
6. The "next feature" the user asked to add = this collapsible replay options + the look-back behaviour; it goes into Batch 1.

---------------------------------------------------------------------
## 9. FPS = TOP PRIORITY, "LEGENDARY" (user, 2026-12-07)
User said: add FPS work even if it takes an hour of development; the most important thing is that it is LEGENDARY.
Two goals: (1) game FPS as high/stable as the phone allows, (2) recording / replay must cost ~0 FPS.
Be honest with the user: results depend on the phone (chip, heat); never promise numbers; measure before/after with the FPS overlay.

### 9.1 Game FPS Boost (one-tap preset "FPS Boost", can be undone)
- Renderer choice per phone: test Cloud Glues / GL4ES / ANGLE / Zink; pick best default, let user switch.
- Performance mods auto-installed for the chosen MC version (Fabric): Sodium (or Embeddium on Forge), Lithium, ModernFix, EntityCulling, ImmediatelyFast, FerriteCore.
  Check version availability (1.21.11) first; only install what exists; keep a mod list the user can see/remove.
- Auto-set Minecraft options: render distance / simulation distance, graphics Fast, particles Minimal, biome blend 0-1,
  entity distance, clouds off, smooth lighting, max framerate unlimited, VSync off, mipmaps low (user can restore the original options.txt backup).
- JVM tuning: heap size from device RAM, GC choice/flags tested on phone (avoid stutter), no excessive heap.
- Thermal/battery guard: read temperature; if the phone throttles, optionally drop a preset level before FPS collapses.
- Presets: Battery / Balanced / Max FPS (and "Ultra" only if the phone can hold it).

### 9.2 Overlay (measure everything)
- In-game FPS counter + frame time + RAM + temperature (optional, collapsible, same design style). Needed to prove the boost works.

### 9.3 Recording with ~0 FPS cost (the strong way)
- Replace PixelCopy/Surface copy with zero-copy capture: render the game frame also into the MediaCodec input Surface
  through a shared EGL context in the native render path (egl_bridge.c / swap-buffers hook). Hardware encoder H.264/HEVC.
- Encoder on its own thread, fixed fps (30/60 selectable), adaptive bitrate; never block the render thread.
- Replay buffer = ring buffer of encoded segments in cache (not RAM), same encoder.
- If device cannot do the chosen resolution/fps: fall back automatically one step and tell the user.
- Audio: AudioPlaybackCapture (game audio incl. voice chat output), mic optional.

### 9.4 Launch speed (part of the same "speed" goal)
- Profile launch: library extraction, file hash checks, JVM start, renderer init, mod loading. Remove/skip repeated work (cache after first run),
  parallelize prep tasks, show a fast loading screen. Measure seconds before/after.

### 9.5 Order
Batch 1 (controls/transparency/replay UI) first. Then the FPS batch (9.1 + 9.2 + launch speed 9.4), then native recording (9.3).
The FPS batch may take a long time: that is fine for the user, quality over speed.

---------------------------------------------------------------------
## 10. BATCH 1 WORK PLAN + CODE MAP (started 2026-12-08; written BEFORE editing code)
Base used: cloud_src_1.zip (old base) + update__1_.zip overlaid on top (update already applied on GitHub, so overlay = current repo state).
NOTE: user's zip uploads are the same files as before; always overlay update.zip files over cloud_src to get the current state,
and ask for a fresh clone only if the repo changed after (check GameRecorder.java etc.).

### Code map (module ZalithLauncher/src/main)
- Button data: java/net/kdt/pojavlaunch/customcontrols/ControlData.java  (keycodes[] of 4 via inflateKeycodeArray; GLFW_KEY_UNKNOWN = 0 = empty slot;
  specials negative: SPECIALBTN_MOUSEPRI=-3 (attack / left click), SPECIALBTN_MOUSESEC=-4 (place/use / right click), -1..-9 others).
- Button press logic: customcontrols/buttons/ControlButton.java  sendKeyPresses(isDown) loops all keycodes at once (this is why 2 hits in one button count once).
- Edit dialog: customcontrols/handleview/EditControlPopup.java (mKeycodeSpinners[4], mKeycodeTextviews[4]) + res/layout/dialog_control_button_setting.xml (spinner_1..4, mapping_1..4_textview, plus signs).
- Other users of keycodes: ControlLayout.hasMenuButton (loops array, fine), gamepad classes use their own short[4] (do not touch).
- Game menu (side menu with Start Recording / Replay Buffer / Save Last 30s): res/layout/view_game_menu.xml + ui/subassembly/view/GameMenuViewWrapper.kt + MainActivity.java.
- Recorder: feature/recorder/GameRecorder.java, GameRecordingController.java.

### Decisions for the macro button (E1-E3)
1. keycodes length 4 -> 6 (KEYCODE_SLOTS = 6). Old layouts (4 saved) are padded to 6 with 0 on load (ControlData.ensureKeycodeSlots()).
2. Sequence mode is active ONLY IF the button has >=2 attack (MOUSEPRI) actions OR >=2 place (MOUSESEC) actions and is not a toggle.
   Otherwise old behaviour is kept 100% (all keys down together, up on release).
3. In sequence mode (runs once per press on a background thread, never the UI thread):
   - hotbar keys (GLFW 1-9) and other "tap" keys are tapped in listed order (normal timing, one game tick ~50 ms between a slot change and the next click so order is kept;
     Minecraft processes hotbar keys before attack inside one tick, so without this gap "slot3,hit,slot1" would hit with slot 1).
   - attack/place clicks: down, short hold, up; the gap BETWEEN CONSECUTIVE SAME-TYPE clicks = per-button "action speed" (ms, default 40, range 5-500).
   - modifier/movement keys (Shift, Ctrl, W...) in the same button are held from the start and released after the sequence ends AND the finger is up.
4. New field ControlData.actionSpeedMs (0 = default). New EditText row in the edit dialog "Action speed (ms)", shown only for normal buttons. English text.
5. Edit dialog gets spinner/textview 5 and 6 in a third row, same style. Orientation section constraint moves under row 3.

### Next in Batch 1 (after macro): global transparency slider in gear menu (E4); Replay collapsible menu + length 15/30/60 + look-back save (B, sections 7-8); optional game-audio toggle (A1/A2) if recorder code allows.

### PROGRESS LOG (batch 1)
- 2026-12-08: code read; plan written. Implementing macro buttons first.

- 2026-12-08 (evening): user confirmed "start" + repeated: FPS is the #1 priority, must be LEGENDARY, time is no issue (section 9 stays the plan).
  Base = cloud_src.zip overlaid with update.zip (verified: overlay touches build.gradle.kts, MainActivity.java, GameRecorder*.java, view_game_menu.xml).
  Macro button design refined BEFORE coding (details of section 10 plus):
  * Sequence mode only when button (non-toggle) has >=2 MOUSEPRI or >=2 MOUSESEC. Otherwise old behaviour 100%.
  * In sequence mode: hotbar keys 1-9 = tapped in order (hold 20 ms), attack/place = click (down, hold, up), gap between consecutive SAME-type clicks = actionSpeedMs
    (start-to-start), any other gap = one game tick (55 ms) so order is kept. All OTHER keys (Shift, W, Q...) are held from press until sequence ended AND finger up (old behaviour).
  * Other specials (middle click, scroll, keyboard, GUI, menu) are tapped in order (UI ones posted to the UI thread).
  * A new press while the previous sequence still runs is ignored (with its matching release), so actions never overlap.
  * ControlData: KEYCODE_SLOTS=6, ensureKeycodeSlots() pads old 4-slot layouts, new field actionSpeedMs (0 = default 40, clamp 5..500).
  * Edit dialog: row 3 (mapping 5/6) + "Action speed (ms)" field (hidden for drawers/joysticks).
  * KNOWN LIMIT: in sequence mode clicks are taps (no "hold finger = keep mining"). Cannot be tested here (no server/phone) - user must test hits on a server.

- 2026-12-09: BATCH 1 CODE WRITTEN (update2.zip, syntax-checked only, NOT built/tested - no Android SDK here):
  * Macro buttons: ControlData (6 slots, actionSpeedMs, isSequenceMode), ControlButton (sequence thread), EditControlPopup + dialog_control_button_setting.xml (slots 5-6, "Action speed (ms)").
  * Global button opacity: AllSettings.buttonGlobalOpacity (10-100%), slider in game menu (Control section), live preview, ControlLayout.refreshGlobalOpacity(). Final alpha = per-button opacity x global.
  * Replay menu: ONE collapsible "Replay +/-" button; inside: Buffer ON/OFF, length 15s/30s/1min (saved in SharedPreferences cloud_replay), Save Last X.
    DESIGN CHOICE (differs from section 8.5): buffer always keeps the last 60 s (max bitrate lowered 25->18 Mbps so 60 s fits the 160 MB RAM cap);
    the chosen length only decides how much is SAVED (look-back). So changing length never restarts or drops the buffer.
    If less exists than chosen, the real length is saved and shown: "Clip saved (12s)". Message is still a normal Toast (Medal-style overlay = later).
  * NEXT: user builds + tests (macro hits on a server, 6 slots in editor, old layouts still load, opacity slider, replay save at 15/30/60).
    Then audio toggle (A1/A2), then FPS batch (section 9).

- 2026-12-09 (11:20): Batch 1 BUILD = GREEN (user confirmed). User asked for ONE BIG batch instead of many small updates. Starting Batch 2 (written BEFORE coding):
  B2-1 Recording settings (panel "Rec Settings +/-" in game menu, saved in SharedPreferences cloud_rec): preset (Max FPS / Balanced / Quality / TikTok),
       fps 30/60, resolution scale 35/50/75/100 % of the game window, bitrate Auto/6/12/20 Mbps, shape Landscape / Vertical 9:16 (centre crop).
       Applies to the NEXT recording / buffer start (not mid-recording). Replay buffer uses the same settings, bitrate still capped at 18 Mbps for RAM.
       Honest limits: PixelCopy path is unchanged, 60 fps depends on the phone; encoder may lower the size automatically (toast shows real size);
       vertical = centre crop of the screen, so its resolution depends on screen height.
  B2-2 FPS overlay: frame time (ms) and battery temperature added to the existing FPS/RAM overlay line (collapsible with the existing switches).
  B2-3 FPS Boost: ONE collapsible panel with presets Battery / Balanced / Max FPS that rewrite Minecraft options.txt
       (render distance, simulation distance, graphics fast, particles, clouds, biome blend, entity distance, vsync off, max fps, smooth lighting, mipmaps)
       and a "Restore original" button. First time a backup options.txt.cloud_backup is created (never overwritten). Takes effect on next game launch
       (options.txt is read at start), so the UI says so. Needs the game folder path of the running instance.
  B2-4 NOT in this batch (separate, riskier): game-audio recording (needs MediaProjection consent dialog + foreground service), mods auto-install,
       JVM/GC tuning, thermal auto-downgrade, native zero-copy capture, voice "clip that", video editor, launch-speed profiling.

- 2026-12-09 (afternoon): BATCH 2 CODE WRITTEN (update.zip, syntax-checked; FpsBoost logic run-tested with a sample options.txt; Android parts NOT built):
  * RecordingSettings.java (new) + GameRecorder (setBitrate, setVerticalCrop = centre 9:16 crop via PixelCopy srcRect / TextureView crop) + GameRecordingController
    ("Rec Settings +/-" panel: presets Max FPS/Balanced/Quality/TikTok, fps 30/60, scale 35/50/75/100, bitrate Auto/6/12/20, shape Landscape/Vertical).
  * Overlay (GameMenuViewWrapper.kt): "FPS: 58 (17.2 ms)  38.5C" (battery temperature).
  * FPS Boost: feature/fpsboost/FpsBoost.java (engine) + FpsBoostPanel.java (menu block). Setting AllSettings.fpsBoostPreset (0 off,1 battery,2 balanced,3 max).
    Applied in MainActivity.onCreate BEFORE the game starts. Backup of ORIGINAL values only: options.txt.cloud_backup. Only keys already in options.txt are changed.
    LIMIT: needs one earlier launch (options.txt must exist); while a level is ON, those keys are re-applied at every launch.
  * STILL TO DO: game audio recording (MediaProjection), perf mods auto-install, JVM/GC tuning, thermal auto-downgrade, renderer comparison, launch-speed profiling,
    native zero-copy capture, voice "clip that", video editor, Medal-style overlay notification.

- 2026-12-09 (afternoon, 2nd request - user was angry: "focus on FPS, do not dump every feature as buttons in the launcher menu"). PLAN written BEFORE coding (Batch 3):
  C1 ONE button "Cloud Menu" in the in-game side menu opens a real tabbed dialog (left tabs, right content, Close). Tabs: Recording | Replay | FPS Boost | HUD | Controls.
     Everything built so far moves INTO it: Start/Stop Recording + Rec Settings, Replay Buffer + length + Save, FPS Boost levels, HUD toggles, Button opacity slider.
     The side menu loses all the buttons I added before (only the single Cloud Menu button stays). Original Zalith items are untouched.
  C2 HUD (floating info box, same one Zalith uses for FPS/RAM): SEPARATE switch for each line: FPS, Frame time, Temperature, RAM, Ping, Network speed.
     Ping = TCP connect time to 1.1.1.1:443 (internet latency, NOT the Minecraft server ping). Network speed = TrafficStats delta (whole phone).
  C3 FPS Boost is ON BY DEFAULT (Max FPS, default preset 3). User can still lower/off it in the Cloud Menu. More keys added (improvedTransparency, cutoutLeaves, autosave indicator).
  C4 Still NOT done (ask/offer next): perf mods auto-install, JVM/GC tuning, renderer comparison, thermal auto-downgrade, launch speed profiling, game audio recording,
     native zero-copy capture, voice clip, video editor, Medal-style overlay notice.

- 2026-12-09 (evening): BATCH 3 CODE WRITTEN (update.zip is a SUPERSET: contains all batch 2 files too, so it is safe whether or not batch 2 was applied). Syntax + id cross-check only, NOT built.
  * New: feature/cloudmenu/CloudMenu.java + res/layout/view_cloud_menu.xml (tabbed dialog: Recording | Replay | FPS Boost | HUD | Controls | Close).
  * Side menu (view_game_menu.xml): all my old buttons removed; ONE "Cloud Menu" button (id cloud_menu_button) -> MainActivity.onOpenCloudMenu().
  * GameRecordingController now binds its views from the Cloud Menu root (constructor: Activity, View menuRoot, Supplier<View> surface, Runnable closeMenu); collapsible header code removed.
  * Opacity slider moved into Controls tab (live preview + saved).
  * HUD: view_game_menu_window.xml is now a vertical list (fps_text, frametime_text, temp_text, memory_text, ping_text, net_text); each has its own switch in the HUD tab
    (settings: gameMenuShowFPS, hudShowFrameTime, hudShowTemp, gameMenuShowMemory, hudShowPing, hudShowNet). feature/hud/NetStats.java = ping (TCP 1.1.1.1:443) + speed (TrafficStats).
  * FPS Boost default = 3 (Max FPS) = ON from the first launch; FpsBoostPanel now lives in the Cloud Menu (status line shows the current level).
    Extra keys: showAutosaveIndicator, improvedTransparency, cutoutLeaves. First launch of a NEW version: options.txt does not exist yet, so boost starts from the 2nd launch.
  * FPS/RAM switches of the ORIGINAL side menu are kept (originals); the Cloud Menu HUD tab re-syncs from settings every time it opens.


- 2026-12-10: USER REQUEST (written BEFORE coding, Batch 4 = "SMOOTH + FPS"):
  User said (Arabic): improve the game, it is not smooth in movement/animation -> make it VERY smooth with no lag; keep the Cloud Menu only for EDITING/ADJUSTING settings,
  the MAIN (quick action) buttons must live in the GEAR menu (the in-game side menu); FPS, FPS, FPS = total focus; add the pending features too.
  My reading (to confirm with user): the gear/side menu gets the quick ACTION buttons (Record start/stop, Replay save clip) next to the original items;
  the Cloud Menu keeps only settings tabs (Recording settings, Replay length, FPS Boost, HUD, Controls). If he meant something else, adjust.
  PLAN (D1-D5):
  D1 New feature/perf/PerfBoost.java, applied in MainActivity.onCreate/onResume (default ON, switch in Cloud Menu > FPS Boost tab):
     highest display refresh rate (preferredDisplayModeId / preferredRefreshRate + Surface.setFrameRate API30+), sustained-performance mode when supported,
     high priority for the UI thread, keep screen on. All wrapped in try/catch so it can never crash the game.
  D2 Smooth camera/touch: request unbuffered input dispatch + use ALL historical touch samples (no dropped movement) in the touchpad code; no extra smoothing lag.
  D3 HUD cost: update the floating info box only when something is visible and not faster than needed (no per-frame work).
  D4 Side menu: quick buttons "Record" and "Save Clip" in the gear menu; Cloud Menu stays settings-only.
  D5 Still NOT possible from the files we have (only update.zip files, not the full repo): JVM/GC flags, renderer switch, launch-speed profiling,
     perf-mods auto install, native zero-copy capture. Needs a fresh cloud_src.zip (git clone + zip) to touch those.
  Honesty: nothing built/tested here (no Android SDK); results depend on the phone; never promise fps numbers.

- 2026-12-10 (later): BATCH 4 CODE WRITTEN (update.zip = superset, so safe on top of any earlier batch). Brace/XML/id cross-check only, NOT built, NOT tested on a phone.
  * NEW feature/perf/PerfBoost.java = "Smooth Mode" (setting AllSettings.smoothMode, default ON): highest refresh rate of the current resolution
    (preferredDisplayModeId), sustained-performance mode if supported, UI thread priority, unbuffered touch (MainActivity.dispatchTouchEvent -> requestUnbufferedDispatch on ACTION_DOWN).
    Applied in onCreate + onResume; switch in Cloud Menu > FPS Boost tab (applies right away; OFF restores system defaults). All in try/catch.
  * HUD (GameMenuViewWrapper.kt): UI is touched only when a text changed; RAM + temperature read at most every 2 s; timer period minimum 500 ms.
  * Gear menu (view_game_menu.xml) now has 3 quick ACTION buttons above "Cloud Menu": Start/Stop Recording, Replay Buffer ON/OFF, Save Clip (labels follow real state,
    wired through CloudMenu.attachQuickButtons / quickToggleRecording / quickToggleReplayBuffer / quickSaveClip). Cloud Menu keeps ONLY settings (its 3 action buttons are hidden).
  * NOT done (needs full repo files, ask user for fresh cloud_src.zip): JVM/GC flags, renderer comparison, launch-speed profiling, perf-mods auto install, native zero-copy capture,
    game audio recording, voice "clip that", video editor, Medal-style overlay notice.
  * ASSUMPTION to confirm: user's sentence about the Cloud Menu was read as "quick action buttons in the gear menu, Cloud Menu = settings only".

---------------------------------------------------------------------
## 11. BATCH 5 (2026-12-10) - user uploaded the FULL cloud_src.zip; plan written BEFORE coding
Base check: fresh cloud_src.zip == repo state after batch 3 (CloudMenu, FpsBoost exist; PerfBoost / quick buttons from batch 4 NOT in it).
=> Batch 5 update.zip = fresh source files + batch 4 overlay + new work. It is a superset of everything (safe to apply on top of the repo).
Facts learned from the real code:
- JVM args are built in net/kdt/pojavlaunch/utils/JREUtils.java launchJavaVM() (Xms/Xmx = ramAllocation, ActiveProcessorCount, user args purge list).
- MinecraftDownloader hashes EVERY existing library/asset file on every launch (settings checkLibraries=true, verifyManifest=true by default) -> slow launch.
- Renderers: GL4ES, CloudGlues, Zink(Vulkan), VirGL, Freedreno, Panfrost. Default setting renderer = opengles2. bigcoreaffinity.c exists (not wired).
- No compiler/Android SDK here: only brace/XML/id cross-checks. Keep new code simple, standard Android APIs only.

PLAN (all FPS-first):
E1 JVM tuning (setting jvmTuning, default ON, switch in Cloud Menu > FPS Boost): adds -XX:+IgnoreUnrecognizedVMOptions (so an unsupported flag can never stop the JVM),
   G1 pause tuning (MaxGCPauseMillis, young gen sizes, ParallelRefProcEnabled), -XX:-BytecodeVerificationRemote (faster class/mod loading).
   Skipped automatically if the user's own Java args already choose a GC. UNMEASURED: no phone here, user must compare FPS/stutter with the switch ON/OFF.
E2 Fast Launch (setting fastLaunch, default ON): existing non-empty libraries/assets are trusted, no SHA1 re-hash at every launch (new downloads are still verified).
   Switch in Cloud Menu. Trade-off: a silently corrupted file is not auto-repaired (turn the switch OFF once to repair).
E3 Performance mods installer (Modrinth API, Fabric only): "Safe pack" = Lithium, FerriteCore, ModernFix, EntityCulling; separate button for Sodium (needs a strong renderer, warning shown);
   "Remove" deletes only files this feature installed (tracked in mods/.cloud_perf_mods). Needs internet + a Fabric version selected.
E4 Medal-style overlay notice ("Clip saved (30s)", "Recording started") instead of plain Toast: small dark card, slides in from the top, no sound (cannot disturb voice chat).
E5 "My Clips" button in the gear menu: list recordings, play, lossless TRIM (MediaExtractor+MediaMuxer, cuts snap to the previous keyframe), delete.
DEFERRED ON PURPOSE (too risky to write blind, each needs a test round with the user):
- Game-audio recording (AudioPlaybackCapture needs MediaProjection consent + foreground service type mediaProjection on Android 14; wrong setup = crash).
- Voice command "clip that" (needs Vosk model ~50 MB + mic; can conflict with voice-chat mic).
- Native zero-copy capture inside egl_bridge.c (C code, cannot be tested here).
- Slow-motion / cinematic editor (needs AndroidX Media3 Transformer dependency + re-encode).
- Automatic renderer switching (cannot measure which renderer is fastest on the phone without running the game).

### BATCH 5 PROGRESS (2026-12-10) - CODE WRITTEN, NOT BUILT, NOT TESTED (no Android SDK here; only brace/XML/id cross-checks)
update.zip contains ONLY the files changed vs the user's cloud_src.zip (includes batch 4 files: PerfBoost, quick buttons, HUD throttle).
Files: JREUtils.java (E1 addSmoothJvmArgs), MinecraftDownloader.java (E2 fast launch), AllSettings.kt (jvmTuning, fastLaunch, smoothMode),
 feature/perfmods/PerfMods.java (E3), feature/notify/ClipNotice.java (E4), feature/recorder/ClipsDialog.java (E5), FpsBoostPanel.java, CloudMenu.java (new ctor params gameDir, versionName),
 GameRecordingController.java (ClipNotice instead of Toast for clip/recording/replay/video saved), MainActivity.java (My Clips button, quick buttons, touch/perf hooks),
 view_game_menu.xml (gear: Start Recording, Replay Buffer, Save Clip, My Clips, Cloud Menu + originals), view_cloud_menu.xml (FPS tab: Smooth Mode, JVM tuning, Fast Launch, mods buttons).
Things to TEST on the phone: (1) game still starts with JVM tuning ON (if not: switch it OFF, send latestlog.txt), (2) launch time with Fast Launch ON vs OFF,
 (3) Install safe pack on a Fabric 1.21.11 version, (4) My Clips: play + trim + delete, (5) clip notice looks right, (6) FPS/stutter with Smooth Mode ON vs OFF (use HUD FPS + frame time).
STILL DEFERRED (see section 11): game audio, voice "clip that", native zero-copy capture, slow-mo/cinematic editor, auto renderer switch.
Suggested next order: native zero-copy capture is the biggest FPS win for recording -> needs C code, do alone with test rounds; then audio (MediaProjection); then Media3 editor; then voice.


---------------------------------------------------------------------
## 12. BATCH 6 (2026-12-10) - plan written BEFORE coding. Base = repo after batch 5 (build GREEN, user confirmed).
USER REQUEST (Arabic, organised):
 F1 Render distance must be unlimited, not only up to 32 (type any number).
 F2 Voice-chat mod microphone must have NO echo.
 F3 ONE background file (image OR video) chosen from the launcher files, used for the launcher, the loading screen and the game background; "legendary" quality.
 F4 Redesign colours: from gray + light blue to BLACK + MAROON RED like his 2 reference pictures (red cave crown figure, black veiled figure on red glow).
    (This is the one explicit exception to the old rule "do not change the UI design": only COLOURS change, layouts stay.)
 Uploaded: 1000454156.jpg (735x410), 1000453834.jpg (736x1308) = colour references only (too small to ship as backgrounds); 1000454157.mp4 (1280x720, 4 s, 12 MB) = test video for the new video background.
FACTS FROM REAL CODE:
 - Colours are centralised: res/values/colors.xml (day) + res/values-night/colors_night.xml (night). Theme follows setting launcherTheme (system/light/dark) in PojavApplication.
 - Backgrounds: feature/background/BackgroundManager.kt (3 types MAIN_MENU, CUSTOM_CONTROLS, IN_GAME; file names in background.properties; folder = <game home>/background, public).
   UI = ui/fragment/CustomBackgroundFragment.kt (picker is image only). The ImageView R.id.background_view exists in activity_launcher / activity_game / activity_custom_controls.
   In game the background is cleared by MainActivity when rendering starts (so a video there only plays while loading = no FPS cost).
 - Minecraft 1.18+ renderDistance/simulationDistance are "ClampingLazyMaxIntRange": the slider stops at 32 but options.txt accepts bigger numbers. MCOptions.kt can set/save options.txt.
 - Mic: the app declares RECORD_AUDIO but NEVER asks for it at runtime (only storage) -> voice chat may get silence unless the user granted it by hand. Audio = OpenAL Soft 1.24.3 (prebuilt aar, OpenSL capture, recording preset hard-coded, no config switch for echo cancel) -> cannot change the preset.
PLAN:
 G1 THEME: same dark palette in colors.xml and colors_night.xml (near-black with red tint, maroon accents, crimson highlights); PojavApplication forces dark theme (icons are white-tinted only in night mode).
 G2 UNIVERSAL BACKGROUND: picker accepts image + video; selecting a file asks "This screen only" / "Everywhere (launcher, loading, game)" (Everywhere = same file saved for all 3 types = no new storage format).
    Video support: new feature/background/VideoBackground.java (TextureView inserted under the ImageView + looping muted MediaPlayer, cropped to fill, pauses with the activity, released when the game starts rendering).
    Images decoded ARGB_8888 at the view size. Top bar colour for video = default theme colour.
 G3 RENDER DISTANCE: settings customRenderDistance / customSimulationDistance (0 = leave the game alone). Written into options.txt right after MCOptions.setup at game start. Inputs in Cloud Menu > FPS Boost. Warning text about RAM/heat/server limits.
 G4 MIC: feature/voice/MicCleanup.java (setting micCleanup, default ON): every 2 s looks at AudioManager.getActiveRecordingConfigurations(); when the game opens the mic it attaches AcousticEchoCanceler + NoiseSuppressor to that audio session.
    Button "Allow microphone" (runtime permission) + status line in Cloud Menu. HONEST LIMIT: unverified on real phones; some phones ignore AEC on a non voice-communication stream. Headphones always remove echo 100%.
STILL DEFERRED: see section START HERE (native zero-copy capture, game audio, Media3 editor, voice "clip that", auto renderer).


---------------------------------------------------------------------
## 13. CLOUD BRANDING + MAROON THEME (2026-12-10)

USER REQUEST:
- Remove the visible launcher name "Zalith" and use "Cloud".
- Remove the light-blue/teal palette and use the black + maroon/crimson palette from the uploaded reference image.
- Preserve the existing layouts and component arrangement.

IMPLEMENTED IN THIS UPDATE:
- `ZalithLauncher/gradle.properties`: `launcher_name=Cloud` (internal game folder stays stable) and `launcher_app_name=Cloud Launcher`; manifest now uses the separate display-name placeholder.
- `res/values/colors.xml` and `res/values-night/colors_night.xml`: unified dark black/maroon palette; no teal/light-blue accent values remain in these central palettes.
- `PojavApplication.java`: force Android night mode so system light mode cannot reintroduce bright/light surfaces against the dark palette.
- No package/class namespace rename was attempted. `com.movtery.zalithlauncher` is an internal code namespace used throughout hundreds of source files; changing it is a separate high-risk migration and is not needed to remove the visible app branding.
- Generated launcher metadata uses `Cloud Launcher`; internal `LAUNCHER_NAME` remains `Cloud` to preserve game folders and paths.

VALIDATION:
- XML resources and Gradle properties were reviewed structurally.
- No Android SDK/build environment is available here, so the APK is NOT built or runtime-tested.
- Apply update, then run GitHub Actions -> Build APK. Check launcher label and all screens for any remaining blue/teal colors.


## 13. FULL CLOUD BRANDING PASS (2026-12-10) - USER CLARIFICATION
USER clarified that “remove Zalith and make it Cloud” means a complete visible rebrand, NOT only changing the Android app label.
Scope for this pass: every user-facing brand surface in the Android app (launcher label/name, splash/about wordmark, app icons, day/night/system theme colours, buttons/progress/scrollbars/dialogs/status bars, and any visible product label found in resources). Use the supplied black + maroon/crimson reference aesthetic. No light-blue/cyan/teal accent should remain in the app UI or Cloud logo assets. Preserve layouts and functionality.
Important compatibility boundary: do NOT mass-rename Java/Kotlin package namespaces, generated R/InfoDistributor package, manifest component class names, Gradle module directory, or applicationId in this branding pass. Those are internal identifiers and changing them blindly can break imports, saved app identity, providers, and update installation. Visible user-facing strings and branding must say Cloud.
The app icon and splash/about title should use Cloud branding. The existing cloud_logo is the starting artwork; recolour cyan/blue glow details to maroon/crimson while retaining the dark figure.
Validation: scan resource XML and Gradle properties for user-visible Zalith/blue/teal branding; check all color resource names remain intact; check adaptive icon XML references; package only changed files plus this IDEA.md in update.zip. Build still must be run by the user via GitHub Actions.


## BATCH 7 (2026-12-10) - ABOUT PAGE / COMPLETE VISIBLE BRANDING PASS
USER REQUEST: make the About page genuinely Cloud Launcher, not merely replace the app label. Replace the Zalith wordmark with a Cloud Launcher sword-inspired wordmark; remove Discord, GitHub, QQ, sponsor/support buttons, sponsor list, and all third-party contributor cards; show only creator identity CloudFlareiq and the TikTok channel https://www.tiktok.com/@cloudflareiq. Rewrite the About copy so it is original Cloud Launcher wording. Keep the maroon/near-black palette and do not change the app's core layouts outside this page.
IMPLEMENTATION RULES: keep package/class namespaces and legacy storage paths stable to avoid breaking imports, JNI, saved game data, or launcher integrations. Keep GPL-3.0 license text and LICENSE file because redistribution obligations cannot be removed by a branding change; remove only the external license button/link from the About UI. Keep upstream copyright/license notices in source. App display label should read Cloud Launcher while internal launcher folder name remains Cloud.
FILES TO CHANGE: build.gradle.kts (display-name manifest placeholder); AndroidManifest.xml (label placeholder); AboutFragment.kt; AboutInfoPageFragment.kt; fragment_about.xml; fragment_about_info_page.xml; base + Arabic strings; app_name_title.png; this IDEA.md.
STATUS: implemented below; Build not run here; user must run GitHub Actions Build APK.


BATCH 7 IMPLEMENTED (2026-12-10):
- Android app label is `Cloud Launcher`; internal launcher folder remains `Cloud` so existing game data paths are not moved. `build.gradle.kts` now supplies both manifest placeholders.
- Rebuilt `app_name_title.png` as a Cloud Launcher wordmark with a sword/blade underline, using white/silver and maroon rather than the Zalith blue logo.
- Reworked About copy in English and Arabic; it now describes Cloud Launcher in original wording.
- Removed Discord, GitHub, QQ, external GPL button, support-development button, sponsor page navigation, sponsor list, and third-party contributor cards from the active About screen. The only About external action is the TikTok channel for `CloudFlareiq`.
- About creator card displays only `CloudFlareiq`. GPL-3.0 license text and repository LICENSE file remain to preserve required licensing notices; no legal notice was stripped.
- `AboutFragment` now hosts one About page; `AboutInfoPageFragment` opens `https://www.tiktok.com/@cloudflareiq`.
- Updated the non-visible crash report tag to `CloudCrashReport`. Internal package namespaces and legacy renderer/version identifiers remain for compatibility and are not user-facing labels.
VALIDATION: 207 Android XML resource files parse successfully; all XML @string references resolve; About binding IDs and manifest placeholders were checked. Android APK build/runtime still requires the user's GitHub Actions workflow.

## 2026-12-10 - About page cleanup correction (user clarification)
- User clarified that the previous About cleanup was incomplete: remove every legacy brand/partner/support presentation from the visible app, not just rename the heading.
- About page must show only Cloud Launcher description, CloudFlareiq as the sole developer, and the user's TikTok channel. Remove the GPL paragraph from the About UI, old sponsor/supporter section, old Discord/GitHub/QQ buttons, and all contributor/supporter listings.
- Preserve the actual LICENSE file and legally required upstream copyright/license notices in source distributions. A GPL label can be removed from the About screen, but the GPL license and notices cannot be deleted from a GPL-derived distribution unless the user has a separate written relicensing grant covering all relevant copyright holders/contributors. A permission from one project maintainer alone may not cover every contributor.
- Keep internal Java/Kotlin package names and namespaces unchanged in this cleanup to avoid breaking imports, generated R references, saved paths, and integrations. This is an internal implementation identifier, not user-facing branding.
- User-facing branding target: Cloud Launcher / CloudFlareiq only. No Zalith/Pojav branding, partner links, sponsor pages, contributor lists, Discord, GitHub, QQ, or GPL label in About.
