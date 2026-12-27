# update-v4 follow-up fixes

- Canonical Kotlin/JNI package: `com.movtery.zalithlauncher.cloud`.
- JNI methods: `nativeAdd`, `nativeFpsHint`, `nativeWarmAsset`, `nativeFnv1a64`.
- Native load failure falls back to Kotlin; asset warm-up falls back to `AssetManager.open`.
- `jni/CMakeLists.txt` builds the C++ shared library and links an ABI-specific Rust static archive when present; otherwise C++ FNV-1a fallback is used.
- Cape catalog references are reconciled with packaged files; MP4 durations are checked against the 90-second (90,000 ms) maximum and invalid/overlong optional clips are rejected and removed from the catalog. Runtime cache validation deletes corrupt materialized copies because APK assets themselves are immutable.
- `CloudWorldImportFixer.quickRepairReport(savesDir)` safely scans worlds and only flattens a unique nested `level.dat` layout when no files would be overwritten; returns repaired/valid/skipped report text.

## Native build
Point the Android module's externalNativeBuild CMake path to `ZalithLauncher/src/main/jni/CMakeLists.txt` or include its target in the existing CMake project. Build the Rust crate per ABI and place `libcloud_native_rust.a` in `cloud_native_rust/prebuilt/<ABI>/`. If no archive is present the native bridge still builds with its C++ hash fallback.

- `CloudCapeManager.MAX_VIDEO_DURATION_MS` is `90_000L`; unreadable/corrupt and over-90-second MP4 cache copies are deleted during scanning.
- Added `CloudThemeManager.kt` and the unified `assets/cloud/themes/` directory. It discovers PNG/JPG/JPEG/WEBP/MP4 assets and returns them in case-insensitive alphabetical filename order. Theme MP4 files are also validated against 90,000 ms; invalid extracted cache copies are deleted.

- ZIP world import now rejects oversized archives, excessive entry counts, duplicate paths, traversal paths, and expanded data above 1 GiB; it requires exactly one non-empty `level.dat` so multi-world archives cannot silently import an arbitrary world.
- `sort_themes.py` preserves still-image extensions for main backgrounds instead of copying PNG/JPEG/WebP bytes into an `.mp4` filename, removes stale alternate raw-resource extensions, and skips duplicate/full slots instead of overwriting an existing theme slot.
- Archive scope clarification: this source overlay does not contain `.github/workflows`, Gradle wrapper/settings, or an Android manifest. A standalone build and GitHub Actions merge workflow are not included.
