#!/bin/bash
# Upload the release APK to Internet Archive as a free mirror.
# One-time setup: ia configure (enter your own Archive.org credentials).
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
IA="${IA:-ia}"
APK="${1:-$ROOT/dist/rr3-oneclick.apk}"
ID="${ID:-rr3-oneclick}"

if [ ! -f "$APK" ]; then
  echo "APK not found: $APK" >&2
  echo "Build it with scripts/build-bootstrap.sh or pass a path." >&2
  exit 1
fi

if ! command -v "$IA" >/dev/null 2>&1; then
  echo "The 'ia' CLI is not installed. Install it with:" >&2
  echo "  python3 -m venv .ia-venv && .ia-venv/bin/pip install internetarchive" >&2
  exit 1
fi

DESCRIPTION="RR3 One-Click — a free, unofficial, non-commercial one-app installer for the preserved offline Real Racing 3 v14.0.1 Android build.

The APK adds a bootstrap installer to the Project Resurrection b62 build. On first launch it downloads a GPU-matched data pack (Mali/Adreno/PowerVR/Xclipse) into its own Android/data folder and starts the game. No ADB, Shizuku, root or manual extraction is required.

Alpha status: existing-data update and clean local-ZIP extraction tested; full in-app DownloadManager path is still being hardened. Adreno/PowerVR/Xclipse hardware testers are needed.

Source and issue tracker: https://github.com/AdvayGujar/rr3-oneclick
GitHub release: https://github.com/AdvayGujar/rr3-oneclick/releases

This is not affiliated with or endorsed by Electronic Arts or Firemonkeys. Game assets belong to their owners. No paid services are used."

"$IA" upload "$ID" "$APK" \
  --metadata="mediatype:software" \
  --metadata="collection:open_source_software" \
  --metadata="title:RR3 One-Click — offline Real Racing 3 installer (alpha)" \
  --metadata="creator:AdvayGujar" \
  --metadata="date:2026-12-10" \
  --metadata="language:eng" \
  --metadata="subject:Real Racing 3; Android; APK; preservation; offline" \
  --metadata="description:$DESCRIPTION" \
  --retries 10 \
  --checksum \
  --verify

echo "Uploaded. Direct URL:"
echo "https://archive.org/download/$ID/rr3-oneclick.apk"
