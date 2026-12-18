#!/usr/bin/env bash
# TokiPlay manual build chain (sama seperti TokiClone).
# Kenapa bukan Gradle? Sandbox memblokir koneksi TCP Java, daemon Gradle
# tidak bisa dihubungi. Script ini memakai build-tools yang sama persis
# dengan yang dipanggil Gradle/AGP, semua lokal. Proyek tetap proyek
# Gradle standar: di GitHub Actions / mesin normal, ./gradlew assembleDebug
# bekerja apa adanya (lihat .github/workflows/build.yml).
set -euo pipefail

TC="$HOME/workspace/android-toolchain"
export JAVA_HOME="$TC/jdk-17.0.21.1+2"
export PATH="$JAVA_HOME/bin:$PATH"
# build-tools 35: d8-nya paham metadata Kotlin 2.0 (34 memberi warning, hasil tetap jalan).
BT="$TC/sdk/build-tools/35.0.0"
[ -d "$BT" ] || BT="$TC/sdk/build-tools/34.0.0"
ANDROID_JAR="$TC/sdk/platforms/android-34/android.jar"
GRADLE_LIB="$TC/gradle-8.14.5/lib"
KOTLIN_STDLIB="$GRADLE_LIB/kotlin-stdlib-2.0.21.jar"
PROJ="$HOME/workspace/tokiplay"
OUT="$PROJ/build/manual"
rm -rf "$OUT"
mkdir -p "$OUT/res" "$OUT/gen" "$OUT/classes" "$OUT/dex"

echo "== aapt2 compile =="
"$BT/aapt2" compile --dir "$PROJ/app/src/main/res" -o "$OUT/res/compiled.zip"

echo "== aapt2 link =="
# AGP menyuntikkan package dari namespace Gradle; aapt2 manual butuh di manifest.
sed 's|<manifest |<manifest package="com.dapih.tokiplay" |' \
  "$PROJ/app/src/main/AndroidManifest.xml" > "$OUT/AndroidManifest.xml"
"$BT/aapt2" link \
  -o "$OUT/base.apk" \
  -I "$ANDROID_JAR" \
  --manifest "$OUT/AndroidManifest.xml" \
  --java "$OUT/gen" \
  --min-sdk-version 26 \
  --target-sdk-version 34 \
  --version-code 15 \
  --version-name 2.0.1 \
  "$OUT/res/compiled.zip"

echo "== javac (R.java) =="
find "$OUT/gen" -name '*.java' > "$OUT/sources.txt"
javac -source 17 -target 17 -cp "$ANDROID_JAR" -d "$OUT/classes" @"$OUT/sources.txt"

echo "== kotlinc (embeddable dari distribusi Gradle) =="
java -cp "$GRADLE_LIB/kotlin-compiler-embeddable-2.0.21.jar:$KOTLIN_STDLIB:$GRADLE_LIB/annotations-24.0.1.jar:$GRADLE_LIB/kotlinx-coroutines-core-jvm-1.6.4.jar:$GRADLE_LIB/trove4j-1.0.20200330.jar" \
  org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
  -no-stdlib -no-reflect \
  -jvm-target 17 \
  -cp "$ANDROID_JAR:$KOTLIN_STDLIB:$OUT/classes" \
  -d "$OUT/classes" \
  "$PROJ/app/src/main/java/com/dapih/tokiplay/Model.kt" \
  "$PROJ/app/src/main/java/com/dapih/tokiplay/Views.kt" \
  "$PROJ/app/src/main/java/com/dapih/tokiplay/Player.kt" \
  "$PROJ/app/src/main/java/com/dapih/tokiplay/MainActivity.kt"

echo "== d8 =="
"$BT/d8" --lib "$ANDROID_JAR" --min-api 26 --output "$OUT/dex" \
  $(find "$OUT/classes" -name '*.class') "$KOTLIN_STDLIB"

echo "== package =="
cp "$OUT/base.apk" "$OUT/unsigned.apk"
(cd "$OUT/dex" && zip -q "$OUT/unsigned.apk" classes*.dex)
"$BT/zipalign" -f 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"

echo "== sign (debug key) =="
KEYSTORE="$PROJ/debug.keystore"
if [ ! -f "$KEYSTORE" ]; then
  keytool -genkeypair -keystore "$KEYSTORE" -storepass android -keypass android \
    -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Android Debug,O=Android,C=US" > /dev/null 2>&1
fi
"$BT/apksigner" sign --ks "$KEYSTORE" --ks-pass pass:android \
  --key-pass pass:android --out "$OUT/tokiplay-2.0.1.apk" "$OUT/aligned.apk"

echo "== verify =="
"$BT/apksigner" verify --verbose "$OUT/tokiplay-2.0.1.apk"
"$BT/aapt" dump badging "$OUT/tokiplay-2.0.1.apk" | head -8
"$BT/aapt" dump permissions "$OUT/tokiplay-2.0.1.apk"
ls -lh "$OUT/tokiplay-2.0.1.apk"
