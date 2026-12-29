#!/usr/bin/env bash
# Builds the APK without Android Studio, on Debian or Ubuntu:
#   sudo apt install openjdk-21-jdk-headless aapt apksigner zipalign dalvik-exchange libandroid-23-java
# Signs with a throwaway local key unless SOBRIO_KEYSTORE and SOBRIO_KEYSTORE_PASSWORD are set.
set -euo pipefail
cd "$(dirname "$0")"
VERSION_CODE=3 VERSION_NAME=3.0
SDK=/usr/lib/android-sdk/platforms/android-23/android.jar
OUT=build/manual
rm -rf $OUT; mkdir -p $OUT/gen $OUT/classes
sed 's/<manifest /<manifest package="app.sobrio.launcher" /' app/src/main/AndroidManifest.xml > $OUT/AndroidManifest.xml
aapt package -f -m -J $OUT/gen -M $OUT/AndroidManifest.xml -S app/src/main/res -I $SDK \
  --min-sdk-version 23 --target-sdk-version 34 --version-code $VERSION_CODE --version-name $VERSION_NAME \
  -0 arsc -F $OUT/base.apk
mkdir -p $OUT/stubs
javac -nowarn -Xlint:-options -source 8 -target 8 -d $OUT/stubs $(find stubs -name '*.java')
javac -nowarn -Xlint:-options -source 8 -target 8 -bootclasspath $SDK -cp $OUT/stubs -encoding UTF-8 -d $OUT/classes \
  $(find app/src/main/java $OUT/gen -name '*.java')
dalvik-exchange --dex --min-sdk-version=23 --output=$OUT/classes.dex $OUT/classes
(cd $OUT && aapt add base.apk classes.dex >/dev/null)
zipalign -f -p 4 $OUT/base.apk $OUT/aligned.apk
if [ -n "${SOBRIO_KEYSTORE:-}" ]; then
  KEY=$SOBRIO_KEYSTORE KEY_ALIAS=${SOBRIO_KEY_ALIAS:-sobrio}
  : "${SOBRIO_KEYSTORE_PASSWORD:?Set SOBRIO_KEYSTORE_PASSWORD}"
else
  KEY=debug.keystore KEY_ALIAS=debug SOBRIO_KEYSTORE_PASSWORD=android
  [ -f $KEY ] || keytool -genkeypair -keystore $KEY -storetype PKCS12 -storepass android -alias debug \
    -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Sobrio Debug"
fi
export SOBRIO_KEYSTORE_PASSWORD
apksigner sign --ks "$KEY" --ks-pass env:SOBRIO_KEYSTORE_PASSWORD --ks-key-alias "$KEY_ALIAS" \
  --out sobrio-launcher.apk $OUT/aligned.apk
rm -f sobrio-launcher.apk.idsig
echo "Done: sobrio-launcher.apk"
