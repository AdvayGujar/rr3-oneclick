# RR3 One-Click

A one-app installer for the preserved offline Android build of **Real Racing 3 v14.0.1**.

> **Alpha / testers wanted.** This is a fan preservation project, not an EA product. Read the disclaimer before installing.

## Download

**APK:** [Latest release](https://github.com/AdvayGujar/rr3-oneclick/releases/latest)

**Internet Archive mirror:** [item](https://archive.org/details/rr3-oneclick) · [direct APK](https://archive.org/download/rr3-oneclick/rr3-oneclick.apk)

The APK is ~103 MB and contains the offline-patched b62 game plus a bootstrap installer. The game data is downloaded by the app on first launch, directly into its own `Android/data` folder. **No ADB, Shizuku, root, or manual file moving.**

## How it works

1. Install the APK and open it.
2. Choose your GPU (Auto detects the GL renderer; manual choices are Mali, Adreno, PowerVR, Xclipse).
3. Connect to Wi-Fi and tap **Download game data** (~4.7–6.7 GB depending on GPU).
4. The app downloads, verifies, and extracts the matching data pack, then launches the game.
5. Later launches go straight to the game.

If the download fails, use **I already have the data ZIP** and select a pack you downloaded separately. The app extracts it the same way.

## Requirements

- Android 11+ (tested on Android 17 / Pixel 9)
- arm64 device
- At least 15 GB free during install (20 GB recommended for PowerVR/Xclipse)
- Wi-Fi recommended
- Existing game saves are not touched by an update; back up `files/doc/` anyway

## GPU data packs

| GPU | Free pack | Size |
|---|---|---|
| Mali | [`com.ea.games.r3_row_mali.zip`](https://rr3-upload.devel60.net/asset_zips/com.ea.games.r3_row_mali.zip) | 4.89 GB |
| Adreno | [`com.ea.games.r3_row_adreno.zip`](https://rr3-upload.devel60.net/asset_zips/com.ea.games.r3_row_adreno.zip) | 5.08 GB |
| PowerVR | [`com.ea.games.r3_row_powervr-002.zip`](https://rr3-upload.devel60.net/asset_zips/com.ea.games.r3_row_powervr-002.zip) | 6.72 GB |
| Xclipse | [`com.ea.games.r3_row_xclipse-002.zip`](https://rr3-upload.devel60.net/asset_zips/com.ea.games.r3_row_xclipse-002.zip) | 6.31 GB |

The Project_RR3 preservation archive is also on [Internet Archive](https://archive.org/details/com.ea.games.r3_row_MALI_14.0.1). These are free mirrors; nothing in this project requires a paid service. Exact sizes and filenames are in [`docs/DATA.md`](docs/DATA.md).

## Status

| Area | Status |
|---|---|
| Existing-data update on Pixel 9 (Mali) | Tested: data/save preserved, launches directly |
| Clean local-ZIP install (emulator) | Tested: 44,750 entries / 8.2 GB extracted, marker, game handoff |
| DownloadManager full b62 download | Alpha: progress tested; add SHA/retry hardening |
| Adreno / PowerVR / Xclipse | Pack URLs valid; **hardware testing needed** |
| Save manager / repair flow | Planned |

The game is offline by design. Multiplayer, cloud saves, and live services are gone.

## Known issues

- Android may show a Play Protect "can't verify" warning. This is normal for a locally signed APK; the app is not from Google Play.
- The full b62 download has not yet completed end-to-end in our test environment; use the local-ZIP fallback if it fails. A SHA-256/size check and retry are on the roadmap.
- GPU auto-detection is best-effort; if it is wrong, choose the correct GPU manually. Wrong textures will result from the wrong pack.
- Do not uninstall or clear game data without backing up `Android/data/com.ea.games.r3_row/files/doc/`.

## Build from source

The repository contains **no game APK and no game data**. To build, you need the Project Resurrection **b62** base APK and your own signing key.

```sh
export ANDROID_HOME="$HOME/Library/Android/sdk"
export BASE_APK="/path/to/rr3-b62.apk"
export KEYSTORE="/path/to/your.keystore"
export KS_PASS="..."
export KEY_PASS="..."
export APKTOOL_JAR="/path/to/apktool.jar"
./scripts/build-bootstrap.sh
```

The script decodes the base APK, injects `BootstrapActivity`, adds `classes6.dex`, repacks, zipaligns, and signs. See `docs/BOOTSTRAP.md` and `docs/NOTES.md`.

## Repo layout

```
bootstrap-src/     BootstrapActivity.java
scripts/           manifest patch + reproducible build
docs/              bootstrap/build notes, data packs, licensing, release notes
index.html         GitHub Pages landing page
```

Testing guide: [`TESTING.md`](TESTING.md). Third-party status:
[`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md).

## Credits

- Project_RR3 / Project Resurrection preservation work and the b62 offline-patched APK
- The community tools and mirrors that keep the game installable
- EA / Firemonkeys for the original game

## License / disclaimer

The bootstrap source and documentation are MIT-licensed. The game, its assets, and third-party components are **not** covered by that license. This project is unofficial, non-commercial, and not affiliated with or endorsed by EA or Firemonkeys. See `DISCLAIMER.md`.

**Third-party licensing:** the base b62 APK and data mirrors do not publish an explicit redistribution license; their repositories license only code (Project Resurrection GPL-3.0, Project_RR3 MIT). The release APK is therefore a community alpha mirror pending permission. Details and the permission-request draft are in `THIRD_PARTY_NOTICES.md` and `docs/PERMISSION_REQUEST.md`. Rights holders can request removal.
