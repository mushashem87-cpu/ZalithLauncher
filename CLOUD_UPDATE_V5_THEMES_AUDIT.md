# Cloud Launcher — Update V5 HD Themes Audit

## Included changes
- Replaced all eight bundled theme ZIPs with the exact user-supplied HD packages: Jin-Woo, Gojo, Sukuna, Killua, Raiden, Makima, 2B, and Boa.
- Each package was ZIP-tested and checked for `theme.json`, matching ID, all six required slots, and non-empty slot files.
- Added local JPG preview cards generated from each package's main video. The launcher already loads `assets/themes/preview/<id>.jpg`.
- Added verified SHA-256 values, package byte sizes, and source resolution summaries to `assets/themes/catalog.json`.
- First-run setup now quietly installs all missing bundled themes from APK assets after the intro. The forced theme-download dialog is no longer invoked.
- Theme Store cards now identify bundled packages as INCLUDED/INSTALL and show preview art and source resolutions.
- Preserved the in-launcher web theme browser/search and per-slot download flow for other themes. No changes were made to its search/download implementation.
- Updated `IDEA.md` with the batch note before source changes.

## Verified source media
- All 8 ZIP archives passed CRC validation.
- All 8 manifests contain exactly the six required slots and matching IDs.
- Every slot file is at least 512 bytes.
- Main videos are H.264 1280×720. Other slot dimensions are recorded per theme in `catalog.json`.
- All 8 local card preview JPGs were generated and checked.
- JSON and XML resources parse successfully.

## Important build limitation
This is a source overlay update ZIP, not an APK. The uploaded update archive does not include the complete Android Gradle project/root build configuration, so Kotlin/Java compilation, APK build, and on-device runtime testing cannot be honestly marked as passed. Build it in the full repository using the existing Apply Update workflow, then run the APK on-device to verify first-run installation and web theme downloads.

## Package details
- `jinwoo`: 1,538,632 bytes; Main 1280×720 · Sidebar 720×406 · Other slots 720×406; SHA-256 `8c2fd30c87a41894ac0b206270ea14d4edd59d63b9d57b50c821343ea7d0103d`\n- `gojo`: 3,248,161 bytes; Main 1280×720 · Sidebar 720×406 · Other slots 720×406; SHA-256 `958c68abc1ebd7ab83409688f1c06f631c69eba397f9e212d514b22a5a93c948`\n- `sukuna`: 1,794,986 bytes; Main 1280×720 · Sidebar 720×406 · Other slots 720×406; SHA-256 `6ed0d42a2f8e63336b1072adcd12ee339c25ba7a2da5bd135af27aea31e87a16`\n- `killua`: 2,338,361 bytes; Main 1280×720 · Sidebar 720×406 · Other slots 720×406; SHA-256 `7345275f77eb540f263188bd2c52f86458119864c9a5a4171e43b63c063bfb1f`\n- `raiden`: 1,900,308 bytes; Main 1280×720 · Sidebar 720×406 · Other slots 720×406; SHA-256 `333d915040bfc246d7ec8cad546bef93927cdd87c758e72f04c44b99442438d1`\n- `makima`: 1,262,575 bytes; Main 1280×720 · Sidebar 720×1280 · Other slots 720×406; SHA-256 `77cd7c404d7c65963d7469060187615180039ba5c1101aeb8636a554af33b431`\n- `2b`: 2,046,661 bytes; Main 1280×720 · Sidebar 1080×1920 · Other slots 720×406; SHA-256 `2e7d8cda1ffc5aa0ca67c417ce6568592ca49d8697c456b3869c6ec10ad7b4aa`\n- `boa`: 1,454,799 bytes; Main 1280×720 · Sidebar 1080×2279 · Other slots 720×406; SHA-256 `c58eca4bdd91b604b30fab47e2723c39dd6266e110fe96e48cde84b0e04805a0`\n