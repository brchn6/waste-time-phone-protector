#!/usr/bin/env bash
# Build WasteTimeProtector.apk without gradle, using the local Android SDK directly.
set -euo pipefail
cd "$(dirname "$0")"

SDK="${ANDROID_HOME:-/home/barc/Android/Sdk}"
BT="$SDK/build-tools/35.0.0"
PLATFORM="$SDK/platforms/android-35/android.jar"
OUT="out/apk"

JAVA_HOME="${JAVA_HOME:-/home/barc/tools/jdk17}"
JAVAC="$JAVA_HOME/bin/javac"
KEYTOOL="$JAVA_HOME/bin/keytool"
[ -x "$JAVAC" ] || { echo "ERROR: javac not found in $JAVA_HOME"; exit 1; }

rm -rf "$OUT"
mkdir -p "$OUT/classes" "$OUT/gen" "$OUT/dex"

echo "[1/6] aapt2 compile+link resources"
"$BT/aapt2" compile --dir res -o "$OUT/res.zip"
"$BT/aapt2" link -o "$OUT/app-unsigned.apk" \
    -I "$PLATFORM" \
    --manifest AndroidManifest.xml \
    --java "$OUT/gen" \
    "$OUT/res.zip"

echo "[2/6] javac ($JAVA_HOME)"
"$JAVAC" --release 17 -cp "$PLATFORM" \
    -d "$OUT/classes" \
    java/com/wastetimeprotector/*.java

echo "[3/6] d8 dex"
"$BT/d8" --release --lib "$PLATFORM" \
    --output "$OUT/dex" \
    $(find "$OUT/classes" -name '*.class')

echo "[4/6] package dex into apk"
zip -ujq "$OUT/app-unsigned.apk" "$OUT/dex/classes.dex"

echo "[5/6] zipalign"
"$BT/zipalign" -f 4 "$OUT/app-unsigned.apk" "$OUT/app-aligned.apk"

echo "[6/6] sign"
# The key lives outside out/ (wiped every build) so updates install over the
# old app. Losing it means uninstalling the app before the next update.
KS="${WTP_KEYSTORE:-$HOME/.config/waste-time-phone-protector/debug.keystore}"
mkdir -p "$(dirname "$KS")"
if [ ! -f "$KS" ]; then
    "$KEYTOOL" -genkeypair -keystore "$KS" -storepass android \
        -alias androiddebugkey -keypass android \
        -dname "CN=Android Debug,O=Android,C=US" \
        -keyalg RSA -keysize 2048 -validity 10000 >/dev/null 2>&1
fi
"$BT/apksigner" sign --ks "$KS" --ks-pass pass:android \
    --ks-key-alias androiddebugkey --key-pass pass:android \
    --out "out/WasteTimeProtector.apk" "$OUT/app-aligned.apk"

echo
echo "DONE: out/WasteTimeProtector.apk"
