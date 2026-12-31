#!/usr/bin/env bash
set -euo pipefail

PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ANDROID_JAR="${ANDROID_JAR:-/data/user/0/ai.antigem/files/home/.android-sdk/platforms/android-34/android.jar}"

RELEASE_KEYSTORE="${RELEASE_KEYSTORE:-$HOME/.android/smsforwarder.keystore}"
DEBUG_KEYSTORE="${DEBUG_KEYSTORE:-$HOME/.android/debug.keystore}"
BUILD_DIR="$PROJECT_DIR/build"

if [ ! -f "$ANDROID_JAR" ]; then
    echo "Error: android.jar not found at $ANDROID_JAR" >&2
    exit 1
fi

ensure_keystore() {
    local ks_path="$1"
    local dname="$2"
    mkdir -p "$(dirname "$ks_path")"
    if [ ! -f "$ks_path" ]; then
        echo "Generating persistent keystore at $ks_path..."
        keytool -genkeypair \
            -v \
            -keystore "$ks_path" \
            -storepass android \
            -keypass android \
            -alias androiddebugkey \
            -keyalg RSA \
            -keysize 2048 \
            -validity 10000 \
            -dname "$dname" >/dev/null 2>&1
    fi
}

build_variant() {
    local mode="$1"
    local var_dir="$BUILD_DIR/$mode"
    local gen_dir="$var_dir/gen"
    local obj_dir="$var_dir/obj"
    local dex_dir="$var_dir/dex"
    local final_apk="$PROJECT_DIR/Offline-SMS-Forwarder-$mode.apk"

    local aapt_flags=()
    local javac_flags=()
    local d8_flag="--release"
    local ks_path="$RELEASE_KEYSTORE"
    local ks_dname="CN=Offline SMS Forwarder,O=Android,C=US"

    if [ "$mode" = "debug" ]; then
        aapt_flags+=(--debug-mode)
        javac_flags+=(-g)
        d8_flag="--debug"
        ks_path="$DEBUG_KEYSTORE"
        ks_dname="CN=Android Debug,O=Android,C=US"
    fi

    rm -rf "$var_dir"
    mkdir -p "$gen_dir" "$obj_dir" "$dex_dir"

    echo "=== Building $mode APK ==="
    echo "[1/6] Compiling resources with aapt2 ($mode)..."
    aapt2 compile --dir "$PROJECT_DIR/app/src/main/res" -o "$var_dir/res.zip"

    echo "[2/6] Linking resources and generating R.java ($mode)..."
    aapt2 link \
        -I "$ANDROID_JAR" \
        --manifest "$PROJECT_DIR/app/src/main/AndroidManifest.xml" \
        --java "$gen_dir" \
        --min-sdk-version 24 \
        --target-sdk-version 34 \
        --auto-add-overlay \
        "${aapt_flags[@]}" \
        -o "$var_dir/unaligned.apk" \
        "$var_dir/res.zip"

    echo "[3/6] Compiling Java sources ($mode)..."
    mapfile -t JAVA_FILES < <(find "$PROJECT_DIR/app/src/main/java" "$gen_dir" -name "*.java")
    javac \
        --release 8 \
        "${javac_flags[@]}" \
        -classpath "$ANDROID_JAR" \
        -d "$obj_dir" \
        "${JAVA_FILES[@]}"

    echo "[4/6] Converting bytecode to DEX with d8 ($mode)..."
    mapfile -t CLASS_FILES < <(find "$obj_dir" -name "*.class")
    d8 \
        "$d8_flag" \
        --min-api 24 \
        --lib "$ANDROID_JAR" \
        --output "$dex_dir" \
        "${CLASS_FILES[@]}"

    echo "[5/6] Packaging and 4-byte aligning APK ($mode)..."
    cp "$var_dir/unaligned.apk" "$var_dir/with_dex.apk"
    zip -j "$var_dir/with_dex.apk" "$dex_dir/classes.dex" >/dev/null
    python3 "$PROJECT_DIR/tools/zipalign.py" "$var_dir/with_dex.apk" "$var_dir/aligned.apk"

    echo "[6/6] Signing and verifying APK ($mode)..."
    ensure_keystore "$ks_path" "$ks_dname"
    apksigner sign \
        --ks "$ks_path" \
        --ks-pass pass:android \
        --ks-key-alias androiddebugkey \
        --key-pass pass:android \
        --out "$final_apk" \
        "$var_dir/aligned.apk"

    apksigner verify --verbose --print-certs "$final_apk"
    echo "Build complete: $final_apk"
}

TARGET="${1:-all}"
case "$TARGET" in
    release)
        build_variant release
        ;;
    debug)
        build_variant debug
        ;;
    all)
        build_variant release
        build_variant debug
        ;;
    *)
        echo "Usage: $0 [all|release|debug]" >&2
        exit 1
        ;;
esac
