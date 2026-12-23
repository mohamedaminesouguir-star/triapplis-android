#!/usr/bin/env bash
set -euo pipefail

PROJECT_DIR="$(cd "$(dirname "$0")" && pwd)"
SDK="${ANDROID_HOME:-/opt/android-sdk}"
BUILD_TOOLS="$SDK/build-tools/35.0.0"
ANDROID_JAR="$SDK/platforms/android-35/android.jar"

BUILD_DIR="$PROJECT_DIR/build"
rm -rf "$BUILD_DIR"
mkdir -p "$BUILD_DIR/res_compiled" "$BUILD_DIR/gen" "$BUILD_DIR/classes" "$BUILD_DIR/dex"

echo "1) Compiling resources with aapt2..."
"$BUILD_TOOLS/aapt2" compile --dir "$PROJECT_DIR/res" -o "$BUILD_DIR/res_compiled/resources.zip"

echo "2) Linking resources and generating R.java..."
"$BUILD_TOOLS/aapt2" link \
    -o "$BUILD_DIR/app-unsigned.apk" \
    -I "$ANDROID_JAR" \
    --manifest "$PROJECT_DIR/AndroidManifest.xml" \
    --java "$BUILD_DIR/gen" \
    --min-sdk-version 26 \
    --target-sdk-version 35 \
    "$BUILD_DIR/res_compiled/resources.zip"

echo "3) Compiling Java sources..."
javac -source 11 -target 11 \
    -classpath "$ANDROID_JAR" \
    -d "$BUILD_DIR/classes" \
    "$BUILD_DIR/gen/com/triapplis/organizer/R.java" \
    "$PROJECT_DIR/src/com/triapplis/organizer/"*.java

echo "4) Converting bytecode to DEX with d8..."
"$BUILD_TOOLS/d8" \
    --min-api 26 \
    --lib "$ANDROID_JAR" \
    --output "$BUILD_DIR/dex" \
    "$BUILD_DIR/classes/com/triapplis/organizer/"*.class

echo "5) Packaging classes.dex into APK..."
cp "$BUILD_DIR/app-unsigned.apk" "$BUILD_DIR/app-unaligned.apk"
(cd "$BUILD_DIR/dex" && zip -u "$BUILD_DIR/app-unaligned.apk" classes.dex)

echo "6) Aligning APK with zipalign..."
"$BUILD_TOOLS/zipalign" -f -p 4 "$BUILD_DIR/app-unaligned.apk" "$BUILD_DIR/app-aligned.apk"

KEYSTORE="$PROJECT_DIR/triapplis-release.keystore"
if [ ! -f "$KEYSTORE" ]; then
    echo "7) Generating signing keystore..."
    keytool -genkeypair -v \
        -keystore "$KEYSTORE" \
        -alias triapplis \
        -keyalg RSA \
        -keysize 2048 \
        -validity 10000 \
        -storepass triapplis2026 \
        -keypass triapplis2026 \
        -dname "CN=TriApplis, OU=Mobile, O=TriApplis, L=Tunis, C=TN"
fi

echo "8) Signing APK with apksigner..."
OUT_APK="$PROJECT_DIR/TriApplis.apk"
"$BUILD_TOOLS/apksigner" sign \
    --ks "$KEYSTORE" \
    --ks-key-alias triapplis \
    --ks-pass pass:triapplis2026 \
    --key-pass pass:triapplis2026 \
    --out "$OUT_APK" \
    "$BUILD_DIR/app-aligned.apk"

echo "9) Verifying APK signature and metadata..."
"$BUILD_TOOLS/apksigner" verify --verbose "$OUT_APK"
"$BUILD_TOOLS/aapt2" dump badging "$OUT_APK" | head -n 30
ls -lh "$OUT_APK"
