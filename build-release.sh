#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
sdk=${ANDROID_HOME:-$PWD/.tools/sdk}
tools="$sdk/build-tools/36.0.0"
platform="$sdk/platforms/android-36/android.jar"
bundletool=${BUNDLETOOL_JAR:-$PWD/.tools/bundletool.jar}
out="$PWD/build/release"
mkdir -p "$out"
work=$(mktemp -d "$out/work.XXXXXX")
mkdir -p "$work/classes" "$work/module/dex" "$work/module/manifest"
sed -e 's/ android:debuggable="true"//' -e 's/targetSdkVersion="34"/targetSdkVersion="36"/' AndroidManifest.xml > "$work/AndroidManifest.xml"
java -m jdk.compiler/com.sun.tools.javac.Main -source 8 -target 8 -Xlint:-options -bootclasspath "$platform:$tools/core-lambda-stubs.jar" -d "$work/classes" src/xiaoke/portboard/*.java
(cd "$work/classes" && zip -qr "$work/classes.jar" xiaoke)
"$tools/d8" --release --min-api 28 --lib "$platform" --output "$work/module/dex" "$work/classes.jar"
"$tools/aapt2" link --proto-format -I "$platform" --manifest "$work/AndroidManifest.xml" --version-code 1 --version-name 0.1.0 -o "$work/resources.apk"
unzip -p "$work/resources.apk" AndroidManifest.xml > "$work/module/manifest/AndroidManifest.xml"
unzip -p "$work/resources.apk" resources.pb > "$work/module/resources.pb"
(cd "$work/module" && zip -qr "$work/base.zip" .)
java -jar "$bundletool" build-bundle --modules="$work/base.zip" --output="$work/app.aab"
java -m jdk.jartool/sun.security.tools.jarsigner.Main -keystore "${PORTBOARD_UPLOAD_KEYSTORE:?}" -storepass:file "${PORTBOARD_UPLOAD_PASSWORD_FILE:?}" -signedjar "$out/PortBoard-0.1.0.aab" "$work/app.aab" portboard-upload
java -jar "$bundletool" validate --bundle="$out/PortBoard-0.1.0.aab"
java -m jdk.jartool/sun.security.tools.jarsigner.Main -verify "$out/PortBoard-0.1.0.aab"
java -jar "$bundletool" dump manifest --bundle="$out/PortBoard-0.1.0.aab"
