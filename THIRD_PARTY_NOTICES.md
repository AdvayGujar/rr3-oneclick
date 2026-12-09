# Third-party resources and licensing status

This repository’s **bootstrap source and documentation** are MIT-licensed
(see `LICENSE`). That license does not cover the game, its assets, or
third-party binaries.

## Bundled / redistributed

- **Project Resurrection b62 APK** — used as the base for the release APK.
  The public Project Resurrection repository is **GPL-3.0**, but it states
  that the game files are not part of the repository. The APK/data mirrors do
  not publish a separate redistribution license. The release APK rehosts a
  build derived from it, with attribution and takedown responsiveness.
- **Optional rich save** — generated from game data for this project; not a
  third-party code license. If you redistribute it, treat it as game data and
  keep the disclaimer.
- **Data packs** — the app links to free external mirrors; this repository
  does not store or rehost the multi-GB packs.

## Referenced / build-time only

- **Project Resurrection tooling/docs** — GPL-3.0. We do not copy their
  source into this repository; the release APK contains their patched build.
  Source: https://github.com/GodOfWards/Project_Resurrection_RR3_Public
- **Project_RR3** — repository is MIT; the Archive.org APK/data items have
  `licenseurl: null` and a preservation/research disclaimer, not a
  redistribution license. Source: https://github.com/viduxsh/Project_RR3
- **apktool** — Apache-2.0 (build tool, not bundled).
- **internetarchive CLI** — Apache-2.0 (publishing tool, not bundled).
- **Android SDK/build tools** — under their own terms (build environment only).

## Game rights

Real Racing 3, its code and assets belong to their respective owners. Per
project scope, EA’s terms are **not audited here**; see `DISCLAIMER.md`.

## What this means

- Public availability of a mirror is **not** permission to redistribute.
- If you rehost the APK, obtain written permission from the relevant
  preservation maintainers (or use a link-only/build-from-base model) and keep
  attribution. The release APK is currently a community alpha mirror pending
  explicit permission; rights holders can request removal.
- If Project Resurrection’s GPL-3.0 code is part of the distributed APK,
  provide the corresponding source link and comply with GPL-3.0 for that code.
  The MIT bootstrap source is separate and does not relicense the game.
