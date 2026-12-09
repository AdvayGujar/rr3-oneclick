# Real Racing 3 preservation — technical findings

Date: 2026-12-03
Device: Google Pixel 9 (`tokay`), Android 17 / SDK 37, arm64-v8a, Mali GPU
Game: Real Racing 3 v14.0.1 (versionCode 14001), package `com.ea.games.r3_row`

## What ended up working

- **APK:** Project Resurrection **b62**, `RR3 v14.0.1`, 107,558,708 bytes.
  Source: `https://rr3-apk.devel60.net/rr3-b62.apk`
  It already contains the offline asset-download patch. We additionally forced
  its “load only” hook on, then re-signed it with a local key.
- **Data:** Project_RR3 Mali archive `com.ea.games.r3_row_MALI.zip`,
  5,808,584,640 bytes, SHA-256
  `17f8e17b0225305f85676e175aed01aa2ed44c79a9ed1df653c13f5d8e83d186`.
  Source: `https://archive.org/details/com.ea.games.r3_row_MALI_14.0.1`
- **Additional b62 data:** selected files from
  `https://rr3-upload.devel60.net/asset_zips/com.ea.games.r3_row_mali.zip`
  (4,894,725,063 bytes). Only the `.depot` delta was needed:
  - `gui_assets`: ~423 MB, 3,920 files
  - `asset_list_base.txtCache.txt`: ~11.7 MB
  - `customisation`, `Shaders`, small track/vehicle fixes: ~40 MB total
- **Save:** fresh career profile with max resources; all-cars save kept as a
  separate backup.

## Why the first Project_RR3 attempt failed

1. The Project_RR3 APK (SHA-256 `724103…c9c5`) installed, but still ran the
   asset-download service. It requested:
   `https://firemonkeys.akamaized.net/rr3/live/asset_list_base/10a2829c2abd31ec9a59da64ba0801d7.bin`
   and received **HTTP 403** for every asset.
2. CloudCell requests (`0037-connect.cloudcell.com`) fail with **NXDOMAIN**.
   The APK bypasses social/login, not the asset downloader.
3. With partial data it first showed “additional 1 MB”, then “274 MB”.
4. The 274 MB prompt was caused by a **nested `adb push`**:
   `adb push b62-delta /.../.depot/` created `.depot/b62-delta/gui_assets/...`
   instead of merging. Always push with a trailing `/.`:
   `adb push b62-delta/. /.../.depot/`
5. After merging the b62 `gui_assets` + `asset_list_base.txtCache.txt`, the
   prompt disappeared.

## ADB / Android 17 notes

- Pushing into `Android/data` works as `shell`, but **new directories are
  owned by `shell:ext_data_rw` with mode 2770**. The game process is
  `u0_aNNN` and is **not** in group `ext_data_rw`, so it gets
  `search permission is denied` when traversing them.
  Fix (works on shell-owned files only):
  `adb shell "chmod -R a+rX /sdcard/Android/data/com.ea.games.r3_row/files/.depot"`
  `chmod` fails on app-owned paths; ignore those errors.
- `chown` to the app UID is not permitted on FUSE.
- Large `adb push` runs dropped the USB link around 70% twice. Workarounds:
  - extract the ZIP **on the phone** with `/system/bin/unzip`:
    `nohup unzip -o '/sdcard/Game/com.ea...zip' 'com.ea.games.r3_row/files/.depot/*' -d /sdcard/Android/data/ > /sdcard/Game/unzip.log 2>&1 &`
  - or push in smaller chunks and use `adb push --sync`.
- The phone’s `/sdcard` is a symlink; `find /sdcard` does not descend.
  Use `/storage/emulated/0`.
- `adb` no longer sees the device if USB mode is “No data transfer”; choose
  **File transfer** and keep the cable direct.

## The b62 offline patch (APK level)

`b62` library `lib/arm64-v8a/libRealRacing3.so` MD5 `7a2dc9a829797d7d48eea903a3c4de47`
already contains Project Resurrection’s `rr3_offline.py` v1 hooks. The hook
checks a runtime “PRR|Offline” flag. To make it unconditional, patch the
code cave at file offset `0xFEC9C8` (ARM64):

```
original: 88 86 40 39 09 7c 00 d0 29 f1 42 f9 29 01 40 39
patched:  28 00 80 52 c0 03 5f d6 1f 20 03 d5 1f 20 03 d5
```

That is `mov w8, #1; ret; nop; nop; nop; nop`, forcing the asset downloader
into “load only” mode.

Re-signing recipe used:

1. Extract `rr3-b62.apk`, replace the lib.
2. Repack preserving each entry’s compression method (Python `zipfile`),
   dropping old `META-INF/*.SF/*.RSA/*.MF`.
3. `zipalign -f -p 4 in.apk aligned.apk`
4. `apksigner sign --ks rr3.keystore ...`
5. Uninstall old package (signature change), install new APK.
6. Launch once to create `Android/data`, force-stop, restore data/save.

Signing: the released APK is signed by the maintainer's key. The keystore and
password are **not** published here. Builds need your own keystore; never
commit a keystore or its password. Updates must use the same key or Android
will refuse to install over the existing package.

## GPU variants (Android)

ZIP prefix note: the extractor must handle both
`com.ea.games.r3_row/files/...` (Project_RR3 root layout) and
`<prefix>/com.ea.games.r3_row/files/...` (b62 packs). The first clean test
used a leading-slash-only match and nested the output one level too deep;
`findPrefix()` is now layout-agnostic. ZIP64 extraction of the 5.8 GB/44,750
file Project_RR3 archive itself was verified (8.2 GB extracted).

The b62 APK is shared; the data pack is GPU-specific:

- Mali: `com.ea.games.r3_row_mali.zip` — 4,894,725,063 bytes
- Adreno: `com.ea.games.r3_row_adreno.zip` — 5,082,876,088 bytes
- PowerVR: `com.ea.games.r3_row_powervr-002.zip` — 6,715,371,936 bytes
- Xclipse: `com.ea.games.r3_row_xclipse-002.zip` — 6,310,079,877 bytes

All four URLs were HEAD-checked on `rr3-upload.devel60.net` and return 200.
The bootstrap reads `GLES20.glGetString(GL_RENDERER)` via an EGL pbuffer,
falls back to `Build.HARDWARE`, and offers a manual picker. The data marker
stores `gpu=...`; a mismatch stops launch instead of silently using wrong
textures. Mali is tested on the Pixel 9; Adreno/PowerVR/Xclipse need hardware
testers. The storage check must be raised for the larger PowerVR/Xclipse
packs (peak download + extract can exceed 15 GB).

## Save files

- Standard path:
  `Android/data/com.ea.games.r3_row/files/doc/character.2.dat`
- The b62 data pack also ships a save at
  `files/.depot/character.2.dat` (all-cars, 4.4 MB). If `doc` is empty the
  game may use it as a seed; renaming/removing it forces a fresh profile.
- `TempSaveGame.dat` in `doc` is not a full save; don’t overwrite it with a
  `character.2.dat`.
- A save with a bad final XOR checksum is silently ignored. Use
  `rr3_wallet.py`/`rr3_dat.py`, never hand-edit.

### Fresh career reset

1. Force-stop the game.
2. Move `files/doc/*` to `files/doc-allcars-backup/` (on phone).
3. Rename `files/.depot/character.2.dat` → `.allcars` and `.bak` → `.bak.allcars`.
4. Launch once. The game creates a new small save (~362 KB) with 2 cars.
5. Edit/push the new save, relaunch.

### Wallet / cars

```sh
python3 rr3-tools/tools/rr3_wallet.py show character.2.dat
python3 rr3-tools/tools/rr3_wallet.py set character.2.dat out.dat \
  --gold 999999 --rd 999999999 --md 999999999
python3 rr3-tools/tools/rr3_cars.py list character.2.dat
```

- M$ is capped/displayed at **999,999,999**; the game shows an “M$ Max”
  notice after races (tap it once to suppress).
- Fresh save has **2 live car slots**. `rr3_cars.py own` cannot add a car
  with no slot; the game itself appends slots when buying/winning cars.
- The all-cars save has **540 live slots, all owned**, max uint32 balances.
  It is the source for any “special car” that turns out not to be purchasable
  or winnable; adding one to a fresh save needs an extra slot, which the tool
  cannot create.

## Artifacts kept

Mac (`~/rr3`):
- `Real Racing 3.apk` — original Project_RR3 APK (checksum `724103…c9c5`)
- `com.ea.games.r3_row_MALI.zip` — original 5.8 GB data archive, verified
- `rr3-b62-forced-signed.apk` — installed b62 APK
- `rr3-oneclick.apk` — one-app bootstrap MVP (same package/key)
- `bootstrap-src/` — BootstrapActivity Java source
- `BOOTSTRAP.md` / `INSTALLER_PLAN.md` — MVP status and full installer plan
- `apktool.jar` — APK decode/rebuild tool
- `rr3.keystore`
- `rr3-tools/` — Project Resurrection save/data tools
- `save/fresh/` — current 0% career saves
- `save/allcars/` — 100% all-cars save + full `doc` backup
- helper scripts: `b62_delta.py`, `extract_gui_assets.py`,
  `extract_delta_rest.py`, `remote_zip_mb.py`, download/push scripts
- `README.md` — user-facing setup

Phone:
- Installed game + 8.6 GB data
- `files/doc/character.2.dat` — active fresh save
- `files/doc-allcars-backup/` — 100% doc backup
- `files/.depot/character.2.dat.allcars` / `.bak.allcars`

## Future one-click installer idea

Package:
1. b62 APK already patched + signed with a fixed preservation key.
2. b62 Mali/Adreno data ZIP (same build) so no delta/274 MB step is needed.
3. A small Android/Termux or desktop script that:
   - installs APK via `adb install` / Shizuku,
   - extracts ZIP directly into `Android/data/com.ea.games.r3_row`,
   - applies `chmod -R a+rX`,
   - optionally installs a chosen save (fresh/all-cars),
   - verifies SHA-256 of APK and ZIP.
4. Avoid mixing Project_RR3 APK with b62 data or vice versa; the asset list
   hash mismatch is what triggers the download prompt.
5. Warn about Play Protect (“can’t verify”) and never update from Play Store;
   signature changes wipe Android/data.

## URLs / checksums

- APK b62: `https://rr3-apk.devel60.net/rr3-b62.apk` (107,558,708 bytes)
- Data packs: `https://rr3-upload.devel60.net/asset_zips/`
- Project_RR3 APK SHA-256: `724103c66b32c1c782a52eae686d5ae4ee85581b860be7015f6b45d84829c9c5`
- Project_RR3 Mali ZIP SHA-256: `17f8e17b0225305f85676e175aed01aa2ed44c79a9ed1df653c13f5d8e83d186`
