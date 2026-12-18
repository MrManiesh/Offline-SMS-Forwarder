#!/usr/bin/env bash
set -euo pipefail

PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ANDROID_JAR="${ANDROID_JAR:-/data/user/0/ai.antigem/files/home/.android-sdk/platforms/android-34/android.jar}"

BUILD_DIR="$PROJECT_DIR/build"
GEN_DIR="$BUILD_DIR/gen"
OBJ_DIR="$BUILD_DIR/obj"
DEX_DIR="$BUILD_DIR/dex"
KEYSTORE="${KEYSTORE:-$HOME/.android/smsforwarder.keystore}"
FINAL_APK="$PROJECT_DIR/Offline-SMS-Forwarder.apk"

if [ ! -f "$ANDROID_JAR" ]; then
    echo "Error: android.jar not found at $ANDROID_JAR" >&2
    exit 1
fi

rm -rf "$BUILD_DIR"
mkdir -p "$GEN_DIR" "$OBJ_DIR" "$DEX_DIR"

echo "[1/6] Compiling resources with aapt2..."
aapt2 compile --dir "$PROJECT_DIR/app/src/main/res" -o "$BUILD_DIR/res.zip"

echo "[2/6] Linking resources and generating R.java..."
aapt2 link \
    -I "$ANDROID_JAR" \
    --manifest "$PROJECT_DIR/app/src/main/AndroidManifest.xml" \
    --java "$GEN_DIR" \
    --min-sdk-version 24 \
    --target-sdk-version 34 \
    --auto-add-overlay \
    -o "$BUILD_DIR/unaligned.apk" \
    "$BUILD_DIR/res.zip"

echo "[3/6] Compiling Java sources..."
mapfile -t JAVA_FILES < <(find "$PROJECT_DIR/app/src/main/java" "$GEN_DIR" -name "*.java")
javac \
    --release 8 \
    -classpath "$ANDROID_JAR" \
    -d "$OBJ_DIR" \
    "${JAVA_FILES[@]}"

echo "[4/6] Converting bytecode to DEX with d8..."
mapfile -t CLASS_FILES < <(find "$OBJ_DIR" -name "*.class")
d8 \
    --release \
    --min-api 24 \
    --lib "$ANDROID_JAR" \
    --output "$DEX_DIR" \
    "${CLASS_FILES[@]}"

echo "[5/6] Packaging and 4-byte aligning APK..."
cp "$BUILD_DIR/unaligned.apk" "$BUILD_DIR/with_dex.apk"
zip -j "$BUILD_DIR/with_dex.apk" "$DEX_DIR/classes.dex" >/dev/null
python3 "$PROJECT_DIR/tools/zipalign.py" "$BUILD_DIR/with_dex.apk" "$BUILD_DIR/aligned.apk"

echo "[6/6] Signing and verifying APK..."
mkdir -p "$(dirname "$KEYSTORE")"
if [ ! -f "$KEYSTORE" ]; then
    echo "Generating persistent signing keystore at $KEYSTORE..."
    keytool -genkeypair \
        -v \
        -keystore "$KEYSTORE" \
        -storepass android \
        -keypass android \
        -alias androiddebugkey \
        -keyalg RSA \
        -keysize 2048 \
        -validity 10000 \
        -dname "CN=Offline SMS Forwarder,O=Android,C=US" >/dev/null 2>&1
fi

apksigner sign \
    --ks "$KEYSTORE" \
    --ks-pass pass:android \
    --ks-key-alias androiddebugkey \
    --key-pass pass:android \
    --out "$FINAL_APK" \
    "$BUILD_DIR/aligned.apk"

apksigner verify --verbose --print-certs "$FINAL_APK"
echo "Build complete: $FINAL_APK"
