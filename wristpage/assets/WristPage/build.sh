#!/bin/bash
set -eu
cd "$(dirname "$0")"
B="$PWD/android-15"
J="$PWD/android-35/android.jar"
mkdir -p out
rm -rf out/classes out/dex; rm -f out/classes.jar
mkdir out/classes out/dex; mkdir -p out/generated
"$B/aapt2" compile --dir app/res -o out/res.zip
"$B/aapt2" link --java out/generated -I "$J" -A app/assets --manifest app/AndroidManifest.xml -o out/app.apk out/res.zip
java -jar ecj.jar -proc:none -nowarn -source 1.8 -target 1.8 -encoding UTF-8 -bootclasspath "$J:$B/core-lambda-stubs.jar" -d out/classes $(find app/src out/generated -name '*.java')
(cd out/classes && zip -qr ../classes.jar .)
"$B/d8" --min-api 28 --lib "$J" --output out/dex out/classes.jar
(cd out/dex && zip -q -0 ../app.apk classes.dex)
"$B/zipalign" -f -p 4 out/app.apk out/aligned.apk
"$B/apksigner" sign --v4-signing-enabled false --ks key.p12 --ks-pass file:pass.txt --out out/WristPage-Lab-0.3.1.apk out/aligned.apk
"$B/apksigner" verify --verbose out/WristPage-Lab-0.3.1.apk
"$B/aapt" dump badging out/WristPage-Lab-0.3.1.apk | head -15
