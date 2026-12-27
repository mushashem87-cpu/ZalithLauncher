# Cloud Launcher theme packages

All eight character packages are bundled in this update and copied into the APK assets:
`assets/themes/packages/{jinwoo,gojo,sukuna,killua,raiden,makima,2b,boa}.zip`.

On first launcher startup, missing bundled packages are installed quietly/offline after the intro. No forced theme-download dialog is shown. Users can still open Themes → Theme Store to install/apply these packages, and use the in-launcher web browser/search to find and download other theme media into individual slots.

Each package contains `theme.json` and all six required slots: main, sidebar, welcome, version, account, picture. SHA-256 values in `catalog.json` are generated from the supplied ZIPs.
