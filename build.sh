#!/bin/bash
# Builds Lune without Gradle, using the Android tools packaged by Debian/Ubuntu:
#   sudo apt install aapt apksigner dalvik-exchange android-sdk-platform-23 zipalign openjdk-17-jdk
# Output: bin/lune.apk
#
# Signing: a keystore is created on first run (lune.keystore). Keep it private and
# keep it backed up -- Android only installs updates signed with the same key.
# Set LUNE_KS_PASS to the keystore password (e.g. LUNE_KS_PASS=yourpass ./build.sh).
set -euo pipefail
cd "$(dirname "$0")"
SDK=${ANDROID_SDK:-/usr/lib/android-sdk}
JAR=$SDK/platforms/android-23/android.jar
BT=$(ls -d $SDK/build-tools/* | head -1)
PASS=${LUNE_KS_PASS:?Set LUNE_KS_PASS to your keystore password}

rm -rf gen obj bin; mkdir -p gen obj bin
aapt package -f -m -J gen -M AndroidManifest.xml -S res -I $JAR
javac -Xlint:-options --release 8 -classpath $JAR -d obj $(find src gen -name '*.java')
$BT/dx --dex --min-sdk-version=23 --output=bin/classes.dex obj
aapt package -f -M AndroidManifest.xml -S res -I $JAR -F bin/unsigned.apk \
  --min-sdk-version 23 --target-sdk-version 34 --version-code 10 --version-name 1.9
(cd bin && aapt add unsigned.apk classes.dex >/dev/null)
zipalign -f -p 4 bin/unsigned.apk bin/aligned.apk
[ -f lune.keystore ] || keytool -genkeypair -keystore lune.keystore -alias lune -keyalg RSA \
  -keysize 2048 -validity 10000 -storepass "$PASS" -keypass "$PASS" -dname "CN=Lune"
apksigner sign --ks lune.keystore --ks-pass pass:"$PASS" --out bin/lune.apk bin/aligned.apk
apksigner verify bin/lune.apk && echo "Built bin/lune.apk"
