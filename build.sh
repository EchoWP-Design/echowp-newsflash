#!/bin/bash
# Baut EchoWP-Newsflash.apk ohne Gradle: aapt -> javac -> dx -> zipalign -> apksigner
set -e
cd "$(dirname "$0")"
AJAR=/usr/lib/android-sdk/platforms/android-23/android.jar
unset JAVA_TOOL_OPTIONS
rm -rf build && mkdir -p build/gen build/obj build/dex
aapt package -f -m -J build/gen -M AndroidManifest.xml -S res -I $AJAR
javac -nowarn -Xlint:-options -source 8 -target 8 -bootclasspath $AJAR -encoding UTF-8 -d build/obj \
  build/gen/de/echowp/newsflash/R.java src/de/echowp/newsflash/*.java
dalvik-exchange --dex --min-sdk-version=26 --output=build/dex/classes.dex build/obj
aapt package -f -M AndroidManifest.xml -S res -I $AJAR -F build/unsigned.apk
(cd build/dex && aapt add ../unsigned.apk classes.dex >/dev/null)
zipalign -f 4 build/unsigned.apk build/aligned.apk
# Passwort des Signierschlüssels: aus der Umgebungsvariable KEYSTORE_PASS oder per Abfrage
if [ -z "$KEYSTORE_PASS" ]; then
  read -r -s -p "Passwort für release.keystore: " KEYSTORE_PASS || true
  echo
fi
[ -n "$KEYSTORE_PASS" ] || { echo "Kein Passwort angegeben, Abbruch." >&2; exit 1; }
export KEYSTORE_PASS
[ -f release.keystore ] || keytool -genkeypair -keystore release.keystore -storepass:env KEYSTORE_PASS \
  -keypass:env KEYSTORE_PASS -alias newsflash -keyalg RSA -keysize 2048 -validity 10000 \
  -dname "CN=EchoWP Newsflash" >/dev/null 2>&1
apksigner sign --ks release.keystore --ks-pass env:KEYSTORE_PASS --key-pass env:KEYSTORE_PASS \
  --min-sdk-version 26 --out EchoWP-Newsflash.apk build/aligned.apk
apksigner verify --min-sdk-version 26 --verbose EchoWP-Newsflash.apk | head -5
ls -la EchoWP-Newsflash.apk
