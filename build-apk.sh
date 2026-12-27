#!/usr/bin/env bash
# Builds dist/Zyro-Photo-PDF-Tools-v<version>.apk with SDK build tools directly
# (aapt2 -> javac -> d8 -> zipalign -> apksigner). No Gradle needed.
set -e
cd "$(dirname "$0")"

if [ -x "$HOME/workspace/tools/jdk/bin/javac" ]; then
  JAVA_HOME="$HOME/workspace/tools/jdk"
elif [ -n "$JAVA_HOME" ] && [ -x "$JAVA_HOME/bin/javac" ]; then
  :
else
  echo "Java not found." >&2; exit 1
fi
export JAVA_HOME PATH="$JAVA_HOME/bin:$PATH"

SDK=""
for cand in "$ANDROID_HOME" "$ANDROID_SDK_ROOT" "$HOME/workspace/tools/android-sdk"; do
  if [ -n "$cand" ] && [ -d "$cand/build-tools" ]; then SDK="$cand"; break; fi
done
[ -n "$SDK" ] || { echo "Android SDK not found." >&2; exit 1; }
BT="$(ls -d "$SDK"/build-tools/*/ | sort -V | tail -1)"; BT="${BT%/}"
ANDROID_JAR="$(ls "$SDK"/platforms/*/android.jar | sort -V | tail -1)"
echo "build-tools: $BT  platform: $ANDROID_JAR"

SRC=app/src/main
OUT=build
VERSION="$(grep -o 'android:versionName="[^"]*"' "$SRC/AndroidManifest.xml" | head -1 | cut -d'"' -f2)"
APK="dist/Zyro-Photo-PDF-Tools-v${VERSION}.apk"
echo "version: $VERSION -> $APK"
rm -rf "$OUT/apk" && mkdir -p "$OUT/apk/gen" "$OUT/apk/classes" "$OUT/apk/dex" dist signing

echo "== aapt2 compile =="
"$BT/aapt2" compile --dir "$SRC/res" -o "$OUT/apk/res.zip"
echo "== aapt2 link =="
"$BT/aapt2" link -o "$OUT/apk/unsigned.apk" -I "$ANDROID_JAR" \
  --manifest "$SRC/AndroidManifest.xml" --java "$OUT/apk/gen" -A "$SRC/assets" "$OUT/apk/res.zip"
echo "== javac =="
find "$SRC/java" "$OUT/apk/gen" -name '*.java' > "$OUT/apk/sources.txt"
"$JAVA_HOME/bin/javac" -encoding UTF-8 --release 11 -nowarn \
  -classpath "$ANDROID_JAR" -d "$OUT/apk/classes" @"$OUT/apk/sources.txt"
echo "== d8 =="
find "$OUT/apk/classes" -name '*.class' > "$OUT/apk/classes.txt"
"$BT/d8" --min-api 29 --lib "$ANDROID_JAR" --output "$OUT/apk/dex" @"$OUT/apk/classes.txt"
echo "== package =="
cp "$OUT/apk/unsigned.apk" "$OUT/apk/with-dex.apk"
(cd "$OUT/apk/dex" && zip -q ../with-dex.apk classes.dex)
"$BT/zipalign" -f 4 "$OUT/apk/with-dex.apk" "$OUT/apk/aligned.apk"

echo "== sign =="
# Default: signing/release.keystore with passwords from the LOCAL
# signing/release-credentials.txt (never committed). Env vars always win:
# KEYSTORE_PATH + KEYSTORE_PASSWORD + KEY_ALIAS + KEY_PASSWORD
# (GitHub Actions repo secrets use the same names, see README).
# Falls back to signing/debug.keystore only when no release keystore exists.
if [ -z "$KEYSTORE_PATH" ] && [ -f signing/release.keystore ]; then
  KEYSTORE="signing/release.keystore"
  if [ -f signing/release-credentials.txt ]; then
    while IFS='=' read -r k v; do
      case "$k" in
        KEYSTORE_PASSWORD) [ -z "$KEYSTORE_PASSWORD" ] && KEYSTORE_PASSWORD="$v" ;;
        KEY_PASSWORD) [ -z "$KEY_PASSWORD" ] && KEY_PASSWORD="$v" ;;
        KEY_ALIAS) [ -z "$KEY_ALIAS" ] && KEY_ALIAS="$v" ;;
      esac
    done < signing/release-credentials.txt
  fi
else
  KEYSTORE="${KEYSTORE_PATH:-signing/debug.keystore}"
fi
KS_PASS="${KEYSTORE_PASSWORD:-android}"
KEY_ALIAS_NAME="${KEY_ALIAS:-zyrophoto}"
KEY_PASS="${KEY_PASSWORD:-$KS_PASS}"
echo "signing with: $KEYSTORE (alias $KEY_ALIAS_NAME)"
if [ ! -f "$KEYSTORE" ]; then
  if [ -n "$KEYSTORE_PATH" ]; then
    echo "KEYSTORE_PATH set but file missing: $KEYSTORE" >&2; exit 1
  fi
  "$JAVA_HOME/bin/keytool" -genkeypair -keystore "$KEYSTORE" \
    -storepass "$KS_PASS" -keypass "$KEY_PASS" -alias "$KEY_ALIAS_NAME" \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Zyro Debug,O=Zyro,C=PK" > /dev/null 2>&1
fi
"$BT/apksigner" sign --ks "$KEYSTORE" --ks-pass "pass:$KS_PASS" \
  --ks-key-alias "$KEY_ALIAS_NAME" --key-pass "pass:$KEY_PASS" \
  --out "$APK" "$OUT/apk/aligned.apk"

echo "== verify =="
"$BT/apksigner" verify --verbose "$APK" | head -3
"$BT/zipalign" -c 4 "$APK" && echo "zipalign OK"
"$BT/aapt2" dump badging "$APK" | head -8
echo "-- permissions (internet = updates only) --"
"$BT/aapt2" dump permissions "$APK" || true
ls -lh "$APK"
sha256sum "$APK"
