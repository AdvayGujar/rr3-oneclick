# One-app RR3 installer — design plan

## MVP status (2026-12-09)

- Built `rr3-oneclick.apk` (103 MB), same package/version/signing key
  as the installed game.
- New launcher `BootstrapActivity` (`classes6.dex`), first-run downloader,
  ZIP extractor into the game's own `Android/data`, optional rich save.
- Emulator-tested: UI, **corrected 5.8 GB/44,750-entry ZIP64 extraction to
  the right `.depot`**, seed skip, marker, game handoff.
- **Installed over the real Pixel 9**: update succeeded, 8.6 GB data and save
  preserved, launch went straight to the game (existing-data path).
- GPU picker added (Auto / Mali / Adreno / PowerVR / Xclipse), with matching
  b62 pack URLs and a GPU marker. Adreno hardware testing is user-report
  based; the Pixel is Mali.
- Clean-install mechanics test in progress on an ARM64 emulator with a real
  5.8 GB ZIP served locally (DownloadManager → ZIP64 → extract → launch).
- Pending: full 4.9 GB b62 clean download, own CDN/SHA, foreground extraction
  service. Details: `BOOTSTRAP.md`.

Goal: a user downloads **one APK**, opens it, taps one button, and plays the
full offline game. No ADB, no Shizuku, no file managers, no manual extraction.

## Recommended architecture

**One game APK with a first-run bootstrap + data downloader inside it.**

The bootstrap is part of the game's own package, so it can write directly to
its own `Android/data/com.ea.games.r3_row/files` directory. That avoids the
Android 11+ restriction that forces separate installers to use Shizuku/root.

```
RR3.apk (≈110 MB)
├── game code/assets/libs        (Project Resurrection b62)
├── BootstrapActivity            (new launcher)
├── DownloadService              (foreground, resumable)
├── ExtractService               (ZIP -> Android/data/.../files)
└── tiny save manager            (fresh / max resources)

First launch:
  check data marker
    -> missing: download data pack (≈4.9 GB) to app external files
    -> verify SHA-256
    -> extract into getExternalFilesDir(null)  (= .../files)
    -> delete ZIP, write marker
    -> start com.firemint.realracing.MainActivity
    -> later launches: straight to game
```

This is still "one application" to install. The data download happens inside
the app, like a normal game's first-run asset download.

## Why not put all 8 GB inside the APK

- APK is a ZIP; Android tooling and some devices are unreliable above ~2–4 GB
  (ZIP64/package-parser/installer limits).
- Peak storage: ~5.8 GB APK + ~7–8.5 GB extracted + install temp ≈ 14–20 GB.
- Install time, failure recovery, and updates are much worse.
- A first-run download is resumable, delta-updatable, and can use mirrors.

## Do not use a separate installer app unless you accept Shizuku

A separate installer APK cannot write another package's `Android/data` on
Android 11+ without Shizuku/root. That means two apps, wireless-debugging
pairing, and the exact hassle this project wants to remove.

## Data source (important)

Use the **matching b62 data pack**, not a Project_RR3/b62 mix:

- `https://rr3-upload.devel60.net/asset_zips/com.ea.games.r3_row_mali.zip`
  (and Adreno/Xclipse/PowerVR variants)
- ~4.9 GB compressed, ~7.3 GB `.depot` extracted
- Same build as the b62 APK, so **no 274 MB asset-list prompt**

For a general audience:
- detect GPU (`GL_RENDERER` / `ro.hardware.egl`) and download the matching
  pack, or use Project RETR0's universal ATC/ETC/PVR/DXT pack.
- host mirrors and a small JSON config so the URL can change without a new APK.

## Fresh career vs all-cars seed

The b62 data pack contains a **100% all-cars `character.2.dat`** inside
`files/.depot`. For a fresh career the bootstrap must **exclude/remove**
`.depot/character.2.dat` and `.depot/character.2.dat.bak` and let the game
create a new 0% save. Offer an optional "max resources / all cars" import as a
separate choice, not the default.

The current project has both saves:
- fresh: `save/fresh/character.active.dat` (2 starter cars, max resources)
- all-cars: `save/allcars/` (540 cars, 100%)

## Components to build

1. **BootstrapActivity** — new launcher in the game APK.
   - Checks `getExternalFilesDir(null)/.data-ready` marker/version.
   - Shows: Install / Repair / Play / Backup save.
   - Requests notification permission (foreground service).
2. **DownloadService**
   - Use `DownloadManager` with `setDestinationInExternalFilesDir()` for
     resumable HTTP downloads, or OkHttp + `Range` for full control.
   - Wi-Fi-only toggle, storage check (need ~15 GB free peak), progress,
     pause/resume, mirror fallback.
   - Verify SHA-256 from a signed/remote manifest before extraction.
3. **ExtractService**
   - `zip4j` or Apache Commons Compress (ZIP64 support).
   - Strip the ZIP prefix `com.ea.games.r3_row_mali/com.ea.games.r3_row/files/`
     and write into `getExternalFilesDir(null)`.
   - 42k files; show progress; keep a foreground notification; handle
     interruption by re-extracting missing files.
4. **Launch**
   - `startActivity` the original `com.firemint.realracing.MainActivity`.
   - Keep the offline-patched b62 lib (forced "load only" hook); no server
     dependency after install.
5. **Save manager (optional but valuable)**
   - Backup/restore `doc/character.2.dat` (and `TempSaveGame.dat` copy if
     needed).
   - Install fresh or max-resources save.
   - Port `rr3_wallet.py` XOR/checksum logic to Java/Kotlin; never edit while
     the game is running.

## Build mechanics

- Base APK: `rr3-b62-forced-signed.apk` (already offline-patched, re-signed
  with `rr3.keystore`).
- Decode manifest/resources with `apktool`; add bootstrap `BootstrapActivity`
  and services; either add smali directly or compile Java/Kotlin to a
  `classes2.dex` with `d8` and inject it.
- Change the launcher activity in `AndroidManifest.xml` from
  `com.firemint.realracing.MainActivity` to `BootstrapActivity`; keep the game
  activity exported=false/launchable internally.
- Add manifest permissions for foreground data-sync service/notifications.
- Repack preserving compression methods, `zipalign -p 4`, sign with the same
  key. Signature changes require uninstall (so never change keys after release).
- Test extraction from the **original b62 data ZIP**; no Project_RR3 delta.

## UX

1. Install APK; open.
2. "Real Racing 3 needs ~7.5 GB of game data. Wi-Fi recommended."
   [Download] [I have a data backup]
3. Download 4.9 GB with progress/resume; verify.
4. "Installing…" extraction progress (5–15 min).
5. Optional: "Start with max resources" toggle.
6. Game launches; later launches go straight in.
7. Settings: Repair data, Backup save, Change save, Clear downloaded ZIP.

## Robustness checklist

- 15 GB free before download; abort with a clear message.
- Resume after app kill / reboot / network loss.
- SHA-256 verify; refuse corrupted ZIPs; keep partial for retry.
- Wi-Fi-only and metered-network warning.
- Screen off / foreground service; notification permission on Android 13+.
- Android 11–17; Mali/Adreno/Xclipse/PowerVR; 6/8/12 GB RAM.
- Reinstall/update: same signing key, keep `doc` save.
- Play Protect "can't verify" explainer; never update from Play Store.
- Legal: assets are EA's copyrighted content; keep the project
  non-commercial and takedown-responsive.

## Alternatives (and why they are worse)

| Approach | Verdict |
|---|---|
| One 6 GB APK with embedded data | Fragile ZIP64/install/storage; bad UX |
| APK + `.xapk`/`.apks` + SAI/APKMirror Installer | Two apps + manual steps |
| Installer app + Shizuku | Two apps + wireless debugging pairing |
| Desktop `adb` one-click installer | Needs a computer/USB |
| WebADB browser installer | Still needs USB debugging + browser |
| Emulator app with preloaded game | Heavy, poor performance |
| Cloud streaming | Server cost/latency; not offline |

## MVP order

1. Bootstrap screen + DownloadManager + ZIP extract + game launch on Pixel 9.
2. Add SHA/version manifest + resume + storage checks.
3. Host b62 Mali data on a CDN/mirror; add Adreno/Xclipse/PowerVR.
4. Add fresh/all-cars save chooser and backup.
5. Test on a clean Android 13/14/15/16 device with no ADB.
6. Package and publish APK + short install page.

## Key references

- Technical findings: `NOTES.md`
- Installed APK: `rr3-b62-forced-signed.apk`
- Data: `com.ea.games.r3_row_MALI.zip` (original) and b62 data URL above
- Tools: `rr3-tools/` (`rr3_wallet.py`, `rr3_cars.py`, `rr3_dat.py`)
