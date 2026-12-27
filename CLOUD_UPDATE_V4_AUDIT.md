# Cloud Update V4 — audit and patch notes

## Scope
Reviewed the 106 entries in the supplied `update_merged_all.zip`. The archive is a
source overlay, not a complete Android project. The following checks were possible
without the upstream checkout.

## Changes applied
- `CloudWorldImportFixer.kt`: added compressed archive, entry-count and expanded-size
  limits; rejected duplicate/traversal paths; required exactly one non-empty
  `level.dat`; selected the ZIP filename when `level.dat` is at archive root; made
  nested-world repair roll back moved files if flattening fails.
- `ThemeBrowserDialog.java`: HTTPS-only navigation/downloads, disabled WebView file
  and content access, blocked mixed content, rejected non-HTTPS redirects, capped
  downloaded media at 100 MiB, synced temporary output, atomically replaced files,
  and disconnected the HTTP connection.
- `ThemePackageManager.java`: validated installed manifest filenames before using
  them, preventing path-like values from being treated as installed theme files.
- `FakeTierManager.kt`: avoided integer overflow when generating a random display-only
  FPS value at the upper integer boundary.
- `sort_themes.py`: preserved real image extensions for still main backgrounds,
  removed stale alternate raw-resource extensions, and skipped duplicate/full slots
  instead of silently overwriting existing theme media.
- Updated README/fix notes to remove the nonexistent GitHub Actions workflow claim
  and document integration/build limitations.

## Validation performed
- ZIP container integrity: passed (`unzip -t`).
- JSON catalog parsing: passed.
- XML parsing: passed.
- Python syntax compilation: passed.
- Cape catalog image/video references: passed.
- Raster image decoding: 34 images passed.
- MP4 probing: 10 clips readable; each measured 2.0 seconds.
- Theme sorter edge tests: passed for static-image extension preservation and
  full-slot handling.

## Remaining release blockers / unverified items
- No Gradle wrapper, root Gradle settings/build files, Android manifest, or upstream
  source tree are included. Java/Kotlin compilation, APK assembly, lint, and device
  runtime tests could not be run.
- Helper classes `CloudCapeManager`, `CloudThemeManager`, `CloudWorldImportFixer`,
  `FakeTierManager`, `CloudNativeBridge`, and `CloudIntroHelper` have no call sites
  elsewhere in the supplied source overlay. They are not proven to be exposed or
  activated in the launcher UI.
- The XML layouts still need their adapters/navigation integration.
- CMake/Rust native code is not wired into the Android Gradle external-native build;
  no ABI-specific Rust static archives are included.
- The eight theme package URLs point to a GitHub release path, but package ZIPs are
  not included in this archive and were not network-verified. All catalog SHA-256
  fields are empty, so checksum verification is not active for the default URLs.
- The version catalog is explicitly a starter list, not a live Mojang manifest.

## Release recommendation
Do not label this overlay as a fully integrated or build-verified launcher update.
Integrate it into the exact upstream ZalithLauncher revision, wire the helper/UI/native
components, publish the theme ZIPs and checksums, then run Gradle build, lint, and
device tests before release.
