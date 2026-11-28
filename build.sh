#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$PWD/.tools/sdk}}
tools="$sdk/build-tools/34.0.0"
platform="$sdk/platforms/android-34/android.jar"
out="$PWD/build"
mkdir -p "$out/classes" "$out/dex"
java -m jdk.compiler/com.sun.tools.javac.Main -source 8 -target 8 -Xlint:-options -bootclasspath "$platform:$tools/core-lambda-stubs.jar" -d "$out/classes" src/xiaoke/portboard/*.java
(cd "$out/classes" && zip -q -r -FS "$out/portboard-classes.jar" xiaoke)
"${D8:-$tools/d8}" --min-api 28 --lib "$platform" --output "$out/dex" "$out/portboard-classes.jar"
"$tools/aapt2" link --manifest AndroidManifest.xml -I "$platform" -o "$out/resources.apk"
cp "$out/resources.apk" "$out/unsigned.apk"
(cd "$out/dex" && zip -q -0 "$out/unsigned.apk" classes.dex)
"$tools/zipalign" -f 4 "$out/unsigned.apk" "$out/aligned.apk"
if [[ ! -f "$out/debug.jks" ]]; then
  keytool -genkeypair -keystore "$out/debug.jks" -alias debug -keyalg RSA -keysize 2048 -validity 3650 -storepass android -keypass android -dname "CN=PortBoard Local Debug"
fi
"$tools/apksigner" sign --ks "$out/debug.jks" --ks-pass pass:android --out "$out/PortBoard-debug.apk" "$out/aligned.apk"
"$tools/apksigner" verify --verbose "$out/PortBoard-debug.apk"
"$tools/aapt" dump badging "$out/PortBoard-debug.apk"
