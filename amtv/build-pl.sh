#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
: "${JAVA_HOME:?Set JAVA_HOME to JDK 17}"
: "${KEYSTORE:?Set KEYSTORE to a local PKCS12 keystore file}"
: "${KEY_PASSWORD_FILE:?Set KEY_PASSWORD_FILE to a private password file}"
BT="${BT:-${ANDROID_HOME:-}/build-tools/36.0.0}"
PLATFORM="${PLATFORM:-${ANDROID_HOME:-}/platforms/android-36/android.jar}"
export PATH="$JAVA_HOME/bin:$PATH"
mkdir -p build
B=$(mktemp -d "build/tmp.XXXXXX")
mkdir -p "$B/classes" "$B/assets"
if [[ ! -f build/webkit.aar ]]; then
    curl -fsSL "https://dl.google.com/dl/android/maven2/androidx/webkit/webkit/1.10.0/webkit-1.10.0.aar" -o build/webkit.aar
fi
echo 'fdc05992036d0665090b77d7050f9babce74dce95b5364c79026d1df4dc46aba  build/webkit.aar' | shasum -a 256 -c -
unzip -p build/webkit.aar classes.jar > "$B/webkit.jar"
cp NOTICE LICENSE Apache-2.0.txt "$B/assets/"
"$BT/aapt2" compile --dir res -o "$B/res.zip"
"$BT/aapt2" link -I "$PLATFORM" --manifest AndroidManifest.xml -A "$B/assets" -o "$B/base.apk" "$B/res.zip"
javac -source 8 -target 8 -parameters -Xlint:-options -encoding UTF-8 -bootclasspath "$PLATFORM:$BT/core-lambda-stubs.jar" -classpath "$B/webkit.jar" -d "$B/classes" src/pl/dom/amtv/*.java
"$BT/d8" --release --min-api 29 --lib "$PLATFORM" --output "$B" "$B/webkit.jar" "$B"/classes/pl/dom/amtv/*.class
(cd "$B" && zip -q base.apk classes.dex)
"$BT/zipalign" -f -P 16 4 "$B/base.apk" "$B/aligned.apk"
"$BT/apksigner" sign --ks "$KEYSTORE" --ks-pass "file:$KEY_PASSWORD_FILE" --ks-key-alias amtvpl --v4-signing-enabled false --out "$B/AMTV-PL.apk" "$B/aligned.apk"
"$BT/apksigner" verify --verbose --print-certs "$B/AMTV-PL.apk"
"$BT/zipalign" -c -P 16 4 "$B/AMTV-PL.apk"
"$BT/aapt2" dump badging "$B/AMTV-PL.apk" | grep -E '^(package:|application-label(-pl)?:|launchable-activity|leanback-launchable-activity|uses-permission|sdkVersion|targetSdkVersion)'
cp "$B/AMTV-PL.apk" build/AMTV-PL.apk
shasum -a 256 build/AMTV-PL.apk
