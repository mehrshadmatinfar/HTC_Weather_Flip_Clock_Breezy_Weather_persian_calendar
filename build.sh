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
fetch r8.jar https://storage.googleapis.com/r8-releases/raw/8.3.37/r8.jar
apk=HTC-WeatherClock-10.10.1059527-android36-v1.2.13-breezy.apk
fetch "$apk" "https://github.com/BuksaPC/htc-honor-weather-flip-clock/releases/download/v1.2.13-breezy/$apk"
sha256sum -c ../checksums
unzip -p apktool.jar prebuilt/linux/aapt2_64 >aapt2
chmod +x aapt2
java -jar apktool.jar d -f -s "$apk" -o base
rm -rf classes dex stubs patch src
mkdir -p classes dex stubs patch/res/{layout,values} src
cp -r ../breezybridge src/
cp ../layout.py .
python3 ../branding.py
bash ../link
python3 ../check_rows.py
bash ../compile
python3 ../package.py
./aapt2 dump badging unsigned.apk | grep -E '^application:|^launchable-activity:'
