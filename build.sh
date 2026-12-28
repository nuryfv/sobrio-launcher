#!/usr/bin/env bash
# Compila sin Android Studio en Debian/Ubuntu:
#   sudo apt install openjdk-21-jdk-headless aapt apksigner zipalign dalvik-exchange libandroid-23-java
set -euo pipefail
cd "$(dirname "$0")"
VERSION_CODE=2 VERSION_NAME=2.0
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
apksigner sign --ks sobrio.keystore --ks-pass pass:sobrio123 --ks-key-alias sobrio \
  --out sobrio-launcher.apk $OUT/aligned.apk
rm -f sobrio-launcher.apk.idsig
echo "Listo: sobrio-launcher.apk"
