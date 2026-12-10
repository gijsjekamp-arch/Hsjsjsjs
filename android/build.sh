#!/usr/bin/env bash
# Builds PPL.apk without Gradle.
# Needs: JDK, Android build-tools ($BT, e.g. .../android-15 from build-tools_r35) and platform android.jar ($JAR, from platform-35).
# Signing key: $KEYSTORE with $KS_PASS (never commit the keystore).
set -euo pipefail
cd "$(dirname "$0")"
: "${BT:?set BT to the build-tools dir}" "${JAR:?set JAR to android.jar}" "${KEYSTORE:?set KEYSTORE}" "${KS_PASS:?set KS_PASS}"
VERSION_CODE="${VERSION_CODE:-7}"; VERSION_NAME="${VERSION_NAME:-1.6}"  # raise for every release
python3 make_html.py
rm -rf build && mkdir -p build/gen build/classes build/dex
"$BT/aapt2" compile --dir res -o build/res.zip
"$BT/aapt2" link -o build/base.apk -I "$JAR" --manifest AndroidManifest.xml -A assets --java build/gen build/res.zip \
  --min-sdk-version 24 --target-sdk-version 34 --version-code "$VERSION_CODE" --version-name "$VERSION_NAME"
javac -nowarn -source 11 -target 11 -classpath "$JAR" -d build/classes $(find src build/gen -name '*.java') 2>&1 | grep -v "bootstrap classpath\|^1 warning\|^warning" || true
"$BT/d8" --release --min-api 24 --lib "$JAR" --output build/dex $(find build/classes -name '*.class')
cp build/base.apk build/unsigned.apk
(cd build/dex && zip -q -u ../unsigned.apk classes.dex)
"$BT/zipalign" -p -f 4 build/unsigned.apk build/aligned.apk
"$BT/apksigner" sign --ks "$KEYSTORE" --ks-pass "pass:$KS_PASS" --out PPL.apk build/aligned.apk
"$BT/apksigner" verify PPL.apk && echo "Built $(pwd)/PPL.apk"
