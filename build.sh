#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p build
cd build
fetch() {
    if [[ ! -f "$1" ]]; then
        curl -fsSL --retry 3 "$2" -o "$1.tmp"
        mv "$1.tmp" "$1"
    fi
}

fetch apktool.jar https://github.com/iBotPeaches/Apktool/releases/download/v2.11.1/apktool_2.11.1.jar
fetch android.jar https://raw.githubusercontent.com/Sable/android-platforms/master/android-35/android.jar
fetch ecj.jar https://repo.maven.apache.org/maven2/org/eclipse/jdt/ecj/3.39.0/ecj-3.39.0.jar
fetch r8-8.7.18.jar https://storage.googleapis.com/r8-releases/raw/8.7.18/r8.jar
fetch kotlin.zip https://github.com/JetBrains/kotlin/releases/download/v2.1.21/kotlin-compiler-2.1.21.zip
fetch bridge.zip https://codeload.github.com/BuksaPC/htc-honor-weather-flip-clock/zip/refs/tags/v1.2.13-breezy
apk=HTC-WeatherClock-10.10.1059527-android36-v1.2.13-breezy.apk
fetch "$apk" "https://github.com/BuksaPC/htc-honor-weather-flip-clock/releases/download/v1.2.13-breezy/$apk"
sha256sum -c ../checksums
unzip -p apktool.jar prebuilt/linux/aapt2_64 >aapt2
chmod +x aapt2
unzip -qo kotlin.zip
java -jar apktool.jar d -f -s "$apk" -o base
java -jar apktool.jar d -r -f "$apk" -o code
python3 ../clocks.py
java -jar apktool.jar b code -o clocks.apk
rm -rf classes dex stubs patch src generated
mkdir -p classes dex stubs patch/res/{layout,values,xml} src generated
unzip -q bridge.zip '*/source/breezybridge/*' -d src
mv src/*/source/breezybridge src/bridge
bridge=src/bridge/src/com/htc/widget/weatherclock/openmeteo
# The Kotlin compatibility object retains only the static placement entry point.
rm "$bridge/WeatherSettingsActivity.java"
patch --fuzz=0 -d "$bridge" -p0 <../bridge.patch
python3 ../branding.py
bash ../link
python3 ../check_rows.py
bash ../compile
python3 ../package.py "$apk"
python3 ../tests/verify.py "$apk"
./aapt2 dump badging unsigned.apk 2>/dev/null | grep -E '^package:|^application:|^launchable-activity:'
