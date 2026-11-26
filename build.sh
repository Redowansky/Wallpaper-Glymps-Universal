#!/bin/bash
# Manual (no-Gradle) build for Glymps clone — see ~/workspace/custom-skills/manual_android_builds/
set -e
cd "$(dirname "$0")"
export JAVA_HOME="${JAVA_HOME:-$HOME/workspace/.jdk/jdk-17.0.20.1+1}"
export PATH="$JAVA_HOME/bin:$PATH"
export ANDROID_SDK_ROOT="${ANDROID_SDK_ROOT:-$HOME/workspace/.android-sdk}"

PLATFORM="$ANDROID_SDK_ROOT/platforms/android-34/android.jar"
BT="$ANDROID_SDK_ROOT/build-tools/34.0.0"
AAPT2="$BT/aapt2"
D8="$BT/d8"
ZIPALIGN="$BT/zipalign"
APKSIGNER="$BT/apksigner"

for f in "$PLATFORM" "$AAPT2" "$D8" "$ZIPALIGN" "$APKSIGNER"; do
  [ -e "$f" ] || { echo "MISSING: $f"; exit 1; }
done
command -v javac >/dev/null || { echo "MISSING: javac"; exit 1; }

rm -rf build
mkdir -p build/gen build/classes build/dex

echo "== aapt2 compile =="
"$AAPT2" compile --dir res -o build/res.zip

echo "== aapt2 link =="
"$AAPT2" link -o build/base.apk \
  --manifest AndroidManifest.xml \
  -I "$PLATFORM" \
  --java build/gen \
  --min-sdk-version 26 --target-sdk-version 29 \
  build/res.zip

echo "== javac =="
find src build/gen -name '*.java' > build/sources.txt
javac -encoding UTF-8 -source 8 -target 8 -nowarn -cp "$PLATFORM" -d build/classes @build/sources.txt

echo "== d8 =="
"$D8" --min-api 26 --lib "$PLATFORM" --output build/dex $(find build/classes -name '*.class')

echo "== package =="
cp build/base.apk build/unsigned.apk
( cd build/dex && zip -q ../unsigned.apk classes.dex )
"$ZIPALIGN" -f -p 4 build/unsigned.apk build/aligned.apk

if [ ! -f debug.keystore ]; then
  keytool -genkeypair -keystore debug.keystore -alias androiddebugkey \
    -storepass android -keypass android -keyalg RSA -keysize 2048 -validity 10950 \
    -dname "CN=Pepper Debug,O=Pepper,C=US"
fi

cp build/aligned.apk Glymps.apk
"$APKSIGNER" sign --ks debug.keystore --ks-pass pass:android --key-pass pass:android Glymps.apk

echo "== verify =="
"$APKSIGNER" verify --print-certs Glymps.apk | head -4
"$BT/aapt2" dump badging Glymps.apk | head -8
ls -lh Glymps.apk
echo "BUILD OK"
