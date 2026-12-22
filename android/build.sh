#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")" && pwd)"
SDK="${ANDROID_SDK_ROOT:-/home/user/android-sdk}"
BT="$SDK/build-tools/34.0.0"
PLATFORM="$SDK/platforms/android-34/android.jar"
JDK="${JAVA_HOME_17:-/home/user/jdk/jdk-17.0.21.1+2}"
JAVAC="$JDK/bin/javac"
JAVA="$JDK/bin/java"
KEYTOOL="$JDK/bin/keytool"
BUILD="$ROOT/build"
OUT="$ROOT/../人亲礼簿-v2.3.0.apk"

rm -rf "$BUILD"
mkdir -p "$BUILD/res" "$BUILD/gen" "$BUILD/classes" "$BUILD/dex"

echo "[1/6] aapt2 compile resources"
"$BT/aapt2" compile --dir "$ROOT/res" -o "$BUILD/res.zip"

echo "[2/6] aapt2 link + generate R.java"
"$BT/aapt2" link -o "$BUILD/unsigned.apk" \
  -I "$PLATFORM" \
  --manifest "$ROOT/AndroidManifest.xml" \
  --java "$BUILD/gen" \
  --min-sdk-version 26 --target-sdk-version 34 \
  --version-code 6 --version-name 2.3.0 \
  --auto-add-overlay \
  "$BUILD/res.zip"

echo "[3/6] javac compile"
SOURCES=$(find "$ROOT/java" "$BUILD/gen" -name '*.java' | tr '\n' ' ')
"$JAVAC" -encoding UTF-8 -source 8 -target 8 -Xlint:-options \
  -classpath "$PLATFORM" -d "$BUILD/classes" $SOURCES

echo "[4/6] d8 dex"
"$JDK/bin/jar" cf "$BUILD/classes.jar" -C "$BUILD/classes" .
"$BT/d8" --release --min-api 26 --lib "$PLATFORM" --output "$BUILD/dex" "$BUILD/classes.jar"

echo "[5/6] package + zipalign"
python3 - "$BUILD/unsigned.apk" "$BUILD/dex/classes.dex" <<'PY'
import sys, zipfile
apk, dex = sys.argv[1], sys.argv[2]
with zipfile.ZipFile(apk, 'a', zipfile.ZIP_DEFLATED) as z:
    z.write(dex, 'classes.dex')
PY
"$BT/zipalign" -f -p 4 "$BUILD/unsigned.apk" "$BUILD/aligned.apk"

echo "[6/6] sign"
KS="$ROOT/signing/release.keystore"
mkdir -p "$ROOT/signing"
if [ ! -f "$KS" ]; then
  "$KEYTOOL" -genkeypair -keystore "$KS" -alias renqin -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass renqin123456 -keypass renqin123456 \
    -dname "CN=RenQin LiBu, OU=Personal, O=RenQin, L=Chongqing, S=Chongqing, C=CN" >/dev/null 2>&1
fi
"$BT/apksigner" sign --ks "$KS" --ks-key-alias renqin \
  --ks-pass pass:renqin123456 --key-pass pass:renqin123456 \
  --out "$OUT" "$BUILD/aligned.apk"
"$BT/apksigner" verify --verbose "$OUT"
ls -lh "$OUT"
