#!/bin/bash
# Builds docs/longwire.apk. Needs a JDK (17 or newer) and the Android SDK with build-tools and platform 34.
# "./build.sh debug" also lets you inspect the page inside the app with Chrome's developer tools.
set -e
cd "$(dirname "$(readlink -f "$0")")"
: "${ANDROID_HOME:?Set ANDROID_HOME to your Android SDK}"
TOOLS=${BUILD_TOOLS:-$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)}
JAR=${ANDROID_JAR:-$(ls "$ANDROID_HOME"/platforms/*/android.jar | sort -V | tail -1)}
KEY=${KEYSTORE:-$PWD/key.jks}; export PASS=${KEYSTORE_PASS:-changeit}
[ -f "$KEY" ] || keytool -genkeypair -keystore "$KEY" -storepass:env PASS -alias key -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=longwire" 2>/dev/null
rm -rf out; mkdir -p out/classes out/test
"$TOOLS/aapt2" compile --dir app/res -o out/res.zip
"$TOOLS/aapt2" link out/res.zip -o out/a.apk -I "$JAR" --manifest app/AndroidManifest.xml -A app/assets $([ "$1" = debug ] && echo --debug-mode)
javac -nowarn --release 17 -cp "$JAR" -d out/classes $(find app/src -name '*.java')
javac -nowarn --release 17 -cp out/classes -d out/test test/ButtonsTest.java
java -cp out/classes:out/test lab.kp.longwire.ButtonsTest
"$TOOLS/d8" --lib "$JAR" --min-api 32 --output out $(find out/classes -name '*.class')
(cd out && jar uf a.apk classes.dex)
"$TOOLS/zipalign" -f 4 out/a.apk out/b.apk
"$TOOLS/apksigner" sign --ks "$KEY" --ks-pass env:PASS --out docs/longwire.apk out/b.apk
rm -f docs/longwire.apk.idsig
echo "docs/longwire.apk"
