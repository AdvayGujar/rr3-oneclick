# One-app bootstrap installer

Artifact: `rr3-oneclick.apk` (103 MB)

- Package/version: `com.ea.games.r3_row` v14.0.1 (14001)
- Launcher: `com.ea.games.r3_row.BootstrapActivity` (`classes6.dex`)
- Base: Project Resurrection **b62**, offline-patched, re-signed with the
  project key

## Design decisions

- **One app, not an installer.** The bootstrap lives inside the game package,
  so it can write the game's own `Android/data/com.ea.games.r3_row/files`
  without ADB, Shizuku, root, or a second app.
- **Data on first run.** The APK stays ~103 MB; the 4.7–6.7 GB data pack is
  downloaded once and extracted in place. This is resumable and keeps the APK
  under Android's fragile multi-GB package limits.
- **Matching b62 data only.** The b62 APK and b62 packs share an asset list.
  Mixing Project_RR3 data with a b62 APK triggers a 274 MB asset prompt.
- **Fresh career by default.** The all-cars seed inside `.depot` is skipped;
  the optional rich save is opt-in.

Why not a separate installer app, an embedded 6 GB APK, an `.xapk`, or a
desktop/WebADB flow: each adds a second app, a computer, wireless debugging,
or multi-GB install failure modes. The pre-implementation comparison is kept
in git history.

## What it does

- On launch, checks for the data marker or an existing `.depot/data` +
  `apk/res.zip`.
- If data exists: starts `com.firemint.realracing.UnpackAssetsActivity`
  immediately.
- If data is missing: shows a one-screen installer:
  - storage / Wi-Fi check
  - **Download game data** via `DownloadManager` (Wi-Fi only)
  - **I already have the data ZIP** (system file picker)
  - optional **Start with max resources**
- Downloads the matching b62 data pack from
  `https://rr3-upload.devel60.net/asset_zips/`.
- Extracts the ZIP into `getExternalFilesDir(null)` = the game's own
  `Android/data/com.ea.games.r3_row/files` (no ADB/Shizuku).
- Strips the ZIP prefix `.../com.ea.games.r3_row/files/`.
- **Skips** `.depot/character.2.dat` and `.depot/character.2.dat.bak` so a
  clean install starts at 0%, not the all-cars seed.
- Optional rich save is bundled as `assets/rr3-rich-save.dat` (2 starter cars,
  max resources) and copied to `doc/character.2.dat` if selected.
- Writes `.rr3_data_ready` and starts the game.

## GPU picker

- **Auto** reads `GLES20.glGetString(GL_RENDERER)` (EGL pbuffer) and maps
  `Mali`, `Adreno`, `PowerVR`, `Xclipse`; fallback is `Build.HARDWARE`.
- The user can override it manually; the choice is saved in preferences.
- Pack mapping:
  - Mali: `com.ea.games.r3_row_mali.zip` (4,894,725,063 bytes)
  - Adreno: `com.ea.games.r3_row_adreno.zip` (5,082,876,088 bytes)
  - PowerVR: `com.ea.games.r3_row_powervr-002.zip` (6,715,371,936 bytes)
  - Xclipse: `com.ea.games.r3_row_xclipse-002.zip` (6,310,079,877 bytes)
- The marker stores `gpu=`. If the installed data is for a different GPU than
  the current selection, the bootstrap refuses to launch and asks the user to
  select that GPU or reinstall.
- Adreno/PowerVR/Xclipse URLs were HEAD-checked live, but no Adreno/PowerVR/
  Xclipse hardware has been tested yet.

## Tested

On an ARM64 Android 36 emulator (headless, 4 GB RAM):

- Bootstrap UI renders correctly.
- Synthetic ZIP extraction writes `.depot`, `doc`, `apk`.
- All-cars seed `character.2.dat` is correctly skipped.
- Marker is written; subsequent launch hands off to the game.
- Local ZIP test path works.
- **ZIP64 extraction of the full 5.8 GB Project_RR3 ZIP works**:
  44,750 entries / 8.2 GB extracted by the BootstrapActivity.
- **Corrected clean local-ZIP test passes**: the 8.2 GB lands in
  `files/.depot` (not nested), the marker is written, and the next launch
  hands off to `UnpackAssetsActivity`.
- DownloadManager path is alpha: one run downloaded 5.5 GB and extracted, a
  later local-HTTP run produced an unusable ZIP. A size/SHA check and retry
  are still needed; the local-ZIP fallback is verified.
- An earlier run exposed a prefix-layout bug: the extractor only matched
  `/com.ea.games.r3_row/files/` (with a leading slash), so a ZIP whose entries
  start directly with `com.ea.games.r3_row/files/` extracted one level too
  deep. `findPrefix()` now matches both layouts.

On the **real Pixel 9**:

- Installed over the existing game with `adb install -r` — same
  package/version/key, update succeeded.
- Existing 8.6 GB data and current save were preserved.
- Launch went straight to the game with no installer screen and no download;
  `.rr3_data_ready` was written.
- Post-install save: level 20, ~996k Gold, ~995M R$/M$.

## Not yet tested / TODO

- Real 4.9 GB b62 download on a clean phone (DownloadManager path).
- SHA-256 manifest verification (currently relies on ZIP integrity/HTTPS).
- Foreground service for extraction if the user backgrounds the app.
- Mirrors/mobile-data option; own CDN hosting instead of devel60.
- Data version marker and repair/update flow.
- Save backup/restore UI (the optional rich save is the first step).

## Build

Use the reproducible script:

```sh
cd ~/rr3-github
export ANDROID_HOME="$HOME/Library/Android/sdk"
export BASE_APK="$HOME/rr3/rr3-b62-original.apk"
export KEYSTORE="$HOME/rr3/rr3.keystore"
export KS_PASS="..."          # enter locally; never commit
export KEY_PASS="..."
export APKTOOL_JAR="$HOME/rr3/apktool.jar"
export RICH_SAVE="$HOME/rr3/save/fresh/character.rich.dat"   # optional
./scripts/build-bootstrap.sh
```

The script decodes the base APK, patches the manifest, compiles
`BootstrapActivity` to `classes6.dex`, repacks, zipaligns, and signs. Manual
equivalent:

1. `apktool d -s -f -o build "$BASE_APK"`
2. `python3 scripts/patch_manifest.py build/AndroidManifest.xml`
3. `javac -source 8 -target 8 -classpath android.jar ...`
4. `d8 --lib android.jar --min-api 26 --output .dex ...` → `classes6.dex`
5. Optional: copy the rich save to `assets/rr3-rich-save.dat`.
6. `apktool b build`, `zipalign -p 4`, `apksigner sign`.

Source: `bootstrap-src/com/ea/games/r3_row/BootstrapActivity.java`

## Install over existing data

```sh
adb install -r rr3-oneclick.apk
```

Same package/version/key, so Android updates in place and keeps
`Android/data`. On first launch the bootstrap sees the existing data and goes
straight to the game; it will not force a download. A clean device gets the
installer screen and downloads the data once.

## Test ZIP format

The extractor looks for the first path containing
`/com.ea.games.r3_row/files/`; entries must be under that prefix. The real b62
ZIP already has this layout. A minimal test ZIP is:

```
com.ea.games.r3_row_mali/com.ea.games.r3_row/files/.depot/test.txt
com.ea.games.r3_row_mali/com.ea.games.r3_row/files/.depot/data/cardesc.list.nct
com.ea.games.r3_row_mali/com.ea.games.r3_row/files/doc/keep.txt
com.ea.games.r3_row_mali/com.ea.games.r3_row/files/apk/res.zip
```
