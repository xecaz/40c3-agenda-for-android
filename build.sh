#!/bin/sh
# Builds c3agenda.apk with the SDK tools only (no Gradle, no downloads).
set -eu
cd "$(dirname "$0")"
SDK="${ANDROID_HOME:-$HOME/Android/Sdk}"; BT="$SDK/build-tools/36.0.0"; JAR="$SDK/platforms/android-35/android.jar"
JDK="${JAVA_HOME:-/opt/android-studio/jbr}"; export PATH="$JDK/bin:$PATH"
rm -rf build; mkdir -p build/gen build/cls build/dex
"$BT/aapt2" compile --dir res -o build/res.zip
"$BT/aapt2" link -I "$JAR" --manifest AndroidManifest.xml -A assets --java build/gen -o build/base.apk build/res.zip \
  --min-sdk-version 26 --target-sdk-version 34 --version-code "${VC:-9}" --version-name "${VN:-1.8}"
SRC=src; OUT="${OUT:-c3agenda.apk}"
if [ "${PERSONAL:-0}" = 1 ]; then
  # The owner's copy: the same app with the stars from local/Picks.java (not in the repository).
  cp -r src build/src; SRC=build/src; OUT=local/c3agenda-personal.apk
  cp local/Picks.java build/src/com/manonbrokenhorse/c3agenda/Picks.java
fi
javac -Xlint:-options -source 17 -target 17 -classpath "$JAR" -d build/cls $(find $SRC build/gen -name '*.java')
"$BT/d8" --release --lib "$JAR" --min-api 26 --output build/dex $(find build/cls -name '*.class')
(cd build/dex && zip -q -j ../base.apk classes.dex)
"$BT/zipalign" -f 4 build/base.apk build/aligned.apk
"$BT/apksigner" sign --ks "$HOME/.android/debug.keystore" --ks-pass pass:android --key-pass pass:android \
  --ks-key-alias androiddebugkey --out "$OUT" build/aligned.apk
"$BT/apksigner" verify "$OUT" && ls -l "$OUT"
