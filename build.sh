#!/bin/sh
# Ubuntu: apt install default-jdk-headless aapt apksigner zipalign dalvik-exchange android-sdk-platform-23
set -e
cd "$(dirname "$0")"
JAR=/usr/lib/android-sdk/platforms/android-23/android.jar
KEY=${KEYSTORE:-leki.keystore}
PASS=${KEYPASS:-android}
rm -rf build && mkdir -p build/gen build/classes build/test
javac -encoding utf-8 -d build/test src/pl/leki/zapas/Med.java src/pl/leki/zapas/Book.java src/pl/leki/zapas/Repeats.java test/CalcTest.java
java -cp build/test CalcTest
aapt package -f -m -M AndroidManifest.xml -S res -A assets -I $JAR -J build/gen -F build/base.apk
javac -encoding utf-8 -source 8 -target 8 -bootclasspath $JAR -d build/classes src/pl/leki/zapas/*.java build/gen/pl/leki/zapas/R.java
dalvik-exchange --dex --min-sdk-version=26 --output=build/classes.dex build/classes
(cd build && zip -q base.apk classes.dex)
zipalign -f 4 build/base.apk build/aligned.apk
[ -f "$KEY" ] || keytool -genkeypair -keystore "$KEY" -storepass "$PASS" -keypass "$PASS" -alias leki -keyalg RSA -keysize 2048 -validity 10000 -dname CN=Leki
apksigner sign --ks "$KEY" --ks-pass pass:"$PASS" --out Pastylka.apk build/aligned.apk
apksigner verify Pastylka.apk
