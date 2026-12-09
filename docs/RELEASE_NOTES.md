# RR3 One-Click — v0.1.0-alpha

One installable APK for the preserved offline **Real Racing 3 v14.0.1**.
The app downloads a GPU-matched data pack into its own `Android/data` folder
and launches the game. No ADB, Shizuku, root, or manual file movement.

**APK:** `rr3-oneclick.apk` (103 MB)
**SHA-256:** `09cb505c2b1aadcee413dea6f0f6199d8e4399d919c441ba5b12081948dc2dc9`

**Internet Archive mirror:**
https://archive.org/details/rr3-oneclick
https://archive.org/download/rr3-oneclick/rr3-oneclick.apk

## Status

- Existing-data update tested on Pixel 9 (Mali): 8.6 GB data and save kept.
- Clean local-ZIP test on ARM64 Android 36 emulator: 44,750 entries / 8.2 GB
  extracted to the correct `.depot`, marker written, game handed off.
- DownloadManager full-pack path is **alpha**; add SHA/retry hardening. Use
  **“I already have the data ZIP”** if the download fails.
- Adreno / PowerVR / Xclipse packs are linked and valid; hardware testers
  are needed.
- GPU picker: Auto / Mali / Adreno / PowerVR / Xclipse. A GPU marker prevents
  silently reusing the wrong textures.

## Install

1. Download the APK and allow install from your browser/file manager.
2. Open it, choose the GPU, connect to Wi-Fi.
3. Download the matching pack (4.7–6.7 GB), or pick a downloaded ZIP.
4. Let it extract and launch. Later launches go straight into the game.

Requires Android 11+, arm64, and ~15 GB free (20 GB for PowerVR/Xclipse).
Back up `Android/data/com.ea.games.r3_row/files/doc/` before uninstalling.

## Data packs

Mali: https://rr3-upload.devel60.net/asset_zips/com.ea.games.r3_row_mali.zip
Adreno: https://rr3-upload.devel60.net/asset_zips/com.ea.games.r3_row_adreno.zip
PowerVR: https://rr3-upload.devel60.net/asset_zips/com.ea.games.r3_row_powervr-002.zip
Xclipse: https://rr3-upload.devel60.net/asset_zips/com.ea.games.r3_row_xclipse-002.zip

No paid services are used: GitHub Releases hosts the APK; the data packs are
on free external mirrors. Source contains no game files.

## Third-party licensing

Project Resurrection’s repository is GPL-3.0, but its game APK/data are not
part of that repository. Project_RR3’s repository is MIT; its Archive.org
items have no `licenseurl`. **Neither publishes an explicit redistribution
license for the APK/data.** This release is therefore a community alpha
mirror **pending written permission**; rights holders can request removal.
See `THIRD_PARTY_NOTICES.md` and `docs/PERMISSION_REQUEST.md`.

## Notes

Play Protect may warn that the APK cannot be verified; it is locally signed,
not a Play Store build. This is an unofficial preservation project, not
affiliated with EA/Firemonkeys. See `DISCLAIMER.md`.
