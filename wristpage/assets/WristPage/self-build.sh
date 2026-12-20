#!/usr/bin/env bash
set -euo pipefail
umask 077
cd "$(dirname "$0")"
for tool in java keytool python3 curl unzip zip sha256sum openssl; do
 command -v "$tool" >/dev/null || { echo "Missing $tool"; exit 1; }
done
cache="${WRIST_CACHE:-$HOME/.cache/wristpage}"
mkdir -p "$cache"
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
cp -R app check.py build.sh "$work/"
fetch(){
 local dest="$cache/$1"
 if [[ ! -f "$dest" ]]; then
   curl --fail --location --retry 2 --proto '=https' "$2" -o "$work/$1"
   echo "$3  $work/$1" | sha256sum -c -
   cp "$work/$1" "$dest"
 fi
 echo "$3  $dest" | sha256sum -c -
}
fetch build-tools_r35_linux.zip https://dl.google.com/android/repository/build-tools_r35_linux.zip bd3a4966912eb8b30ed0d00b0cda6b6543b949d5ffe00bea54c04c81e1561d88
fetch platform-35_r02.zip https://dl.google.com/android/repository/platform-35_r02.zip 0988cacad01b38a18a47bac14a0695f246bc76c1b06c0eeb8eb0dc825ab0c8e0
fetch ecj.jar https://repo.maven.apache.org/maven2/org/eclipse/jdt/ecj/3.39.0/ecj-3.39.0.jar 01f5a92ac19bb2b3bf85e295a68f2c73c264369109158b566ce9b490af982948
target="$PWD/out"
mkdir -p "$target"
cd "$work"
unzip -q "$cache/build-tools_r35_linux.zip"
unzip -q "$cache/platform-35_r02.zip"
cp "$cache/ecj.jar" .
python3 check.py
java -jar ecj.jar -proc:none -nowarn -1.8 Test.java
java -ea Test
openssl rand -hex 24 > pass.txt
keytool -genkeypair -storetype PKCS12 -alias wristpage -keystore key.p12 -keyalg RSA -keysize 3072 -validity 10000 -dname 'CN=WristPage Personal Test' -storepass:file pass.txt
bash build.sh
android-15/zipalign -c 4 out/WristPage-1.0.0.apk
dest="$target/WristPage-1.0.0-$(date -u +%Y%m%dT%H%M%SZ).apk"
cp out/WristPage-1.0.0.apk "$dest"
sha256sum "$dest"
