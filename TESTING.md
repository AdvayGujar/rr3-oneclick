# Testing RR3 One-Click

Thanks for testing. This is an **alpha**; please report what worked and what did not.

## Before you start

- Back up `Android/data/com.ea.games.r3_row/files/doc/` if you already have a career.
- Use Wi-Fi. The data pack is 4.7–6.7 GB.
- Keep 15 GB free (20 GB for PowerVR/Xclipse).
- Do not install over a differently-signed RR3 build; this APK has its own key.

## Report template

Please include:

```
Device / model:
Android version:
GPU (from AIDA64 or a GL info app):
Selected GPU pack: Mali / Adreno / PowerVR / Xclipse
Fresh install or update:
Data path: in-app download / local ZIP
Download completed: yes/no
Extraction completed: yes/no
Game reached: installer / MainActivity / menu / race
Error text or logcat:
Screenshot (if possible):
```

## GPU-specific notes

- **Mali**: tested on Pixel 9 (existing data). Clean local-ZIP extraction tested
  on an ARM64 emulator.
- **Adreno**: pack URL and structure validated, but no Adreno hardware test.
  If textures are missing/black, report the exact device and renderer string.
- **PowerVR / Xclipse**: same — hardware reports needed.

## Known alpha issues

- The primary DownloadManager path has not completed a full b62 download in
  our test environment. If it fails, use **“I already have the data ZIP”**.
- A downloaded ZIP can rarely be unusable; a size/SHA check and retry are
  planned. The app reports `Install failed` in that case.
- Play Protect may warn that the APK can’t be verified. This is expected for
  a locally signed build.
- No multiplayer/cloud; servers are gone.

## Where to report

Open an issue at:
https://github.com/AdvayGujar/rr3-oneclick/issues

Do not attach copyrighted game data or full saves. Logs and screenshots are
fine.
