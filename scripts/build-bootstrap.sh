#!/bin/bash
# Build the one-app bootstrap APK from a Project Resurrection b62 base APK.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
BUILD="$ROOT/build"
DIST="$ROOT/dist"

: "${ANDROID_HOME:?set ANDROID_HOME}"
: "${BASE_APK:?set BASE_APK to the b62 arm64 APK}"
: "${KEYSTORE:?set KEYSTORE}"
: "${KS_PASS:?set KS_PASS}"
: "${KEY_PASS:?set KEY_PASS}"

OUT="${OUT:-$DIST/rr3-oneclick.apk}"
APKTOOL_JAR="${APKTOOL_JAR:-$ROOT/apktool.jar}"
RICH_SAVE="${RICH_SAVE:-}"

if [ -f "$APKTOOL_JAR" ]; then
  APKTOOL=(java -jar "$APKTOOL_JAR")
elif command -v apktool >/dev/null 2>&1; then
  APKTOOL=(apktool)
else
  echo "Need apktool.jar or apktool in PATH" >&2
  exit 1
fi

BUILD_TOOLS="$(find "$ANDROID_HOME/build-tools" -maxdepth 1 -mindepth 1 -type d -name '[0-9]*' | sort -V | tail -1)"
ANDROID_JAR="$(find "$ANDROID_HOME/platforms" -maxdepth 2 -name android.jar | sort -V | tail -1)"
[ -x "$BUILD_TOOLS/d8" ] || { echo "d8 not found in $BUILD_TOOLS" >&2; exit 1; }
[ -f "$ANDROID_JAR" ] || { echo "android.jar not found" >&2; exit 1; }

rm -rf "$BUILD"
mkdir -p "$DIST"
"${APKTOOL[@]}" d -s -f -o "$BUILD" "$BASE_APK" >/dev/null
python3 "$ROOT/scripts/patch_manifest.py" "$BUILD/AndroidManifest.xml"

if [ -n "$RICH_SAVE" ] && [ -f "$RICH_SAVE" ]; then
  cp "$RICH_SAVE" "$BUILD/assets/rr3-rich-save.dat"
  echo "including optional rich save"
fi

mkdir -p "$ROOT/.classes" "$ROOT/.dex"
rm -rf "$ROOT/.classes" "$ROOT/.dex"
mkdir -p "$ROOT/.classes" "$ROOT/.dex"
javac -source 8 -target 8 -Xlint:-options -classpath "$ANDROID_JAR" \
  -d "$ROOT/.classes" $(find "$ROOT/bootstrap-src" -name '*.java')
"$BUILD_TOOLS/d8" --lib "$ANDROID_JAR" --min-api 26 \
  --output "$ROOT/.dex" $(find "$ROOT/.classes" -name '*.class')
cp "$ROOT/.dex/classes.dex" "$BUILD/classes6.dex"

"${APKTOOL[@]}" b "$BUILD" -o "$ROOT/.unsigned.apk" >/dev/null
"$BUILD_TOOLS/zipalign" -f -p 4 "$ROOT/.unsigned.apk" "$ROOT/.aligned.apk"
"$BUILD_TOOLS/apksigner" sign \
  --ks "$KEYSTORE" \
  --ks-pass "pass:$KS_PASS" \
  --key-pass "pass:$KEY_PASS" \
  --out "$OUT" "$ROOT/.aligned.apk"

rm -f "$ROOT/.unsigned.apk" "$ROOT/.aligned.apk"
echo "built: $OUT"
"$BUILD_TOOLS/apksigner" verify --print-certs "$OUT" | grep -E 'certificate DN|Verifies' || true
