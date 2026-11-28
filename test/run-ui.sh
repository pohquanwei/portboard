#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
: "${ANDROID_FRAMEWORK_JAR:?Set to org.robolectric android-all 14-robolectric-10818077 jar}"
work="$PWD/.tools"
mkdir -p "$work/ui"
cp="$(cat "$work/test-cp"):$ANDROID_FRAMEWORK_JAR"
IFS=: read -ra entries <<< "$cp"
for path in "${entries[@]}"; do
  if [[ "$path" == *.aar ]]; then
    unpacked="$work/ui/$(basename "$path").jar"
    unzip -p "$path" classes.jar > "$unpacked"
    cp="$cp:$unpacked"
  fi
done
java -m jdk.compiler/com.sun.tools.javac.Main -cp "$cp" -d "$work/ui" src/xiaoke/portboard/*.java test/LauncherTest.java
java -Drobolectric.offline=true -Drobolectric.dependency.dir="$work/robo-sdk" -cp "$work/ui:$cp" org.junit.runner.JUnitCore xiaoke.portboard.LauncherTest
