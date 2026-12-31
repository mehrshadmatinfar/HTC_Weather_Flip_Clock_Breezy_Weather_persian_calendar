#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"/../../build
mkdir -p android-tests/lib
cd android-tests
b=..
tests=../../tests/android
python3 "$tests/fixtures.py"
cp "$tests/Smoke.java" .
s=$b/src/bridge/stubs/com/htc/widget/weatherclock
mkdir -p classes/com/android/tools
cat >classes/com/android/tools/test_config.properties <<EOF
android_resource_apk=$PWD/$b/unsigned.apk
android_merged_manifest=$PWD/$b/patch/AndroidManifest.xml
android_merged_resources=$PWD/$b/patch/res
android_merged_assets=$PWD/$b/base/assets
android_custom_package=com.htc.widget.weatherclock
EOF
sed 's/public class FlipClockTicker {/public class FlipClockTicker extends android.content.BroadcastReceiver { public void onReceive(android.content.Context context, android.content.Intent intent) {}/' $s/openmeteo/FlipClockTicker.java >FlipClockTicker.java
sed 's/return null;/return java.util.Locale.US;/1' $s/openmeteo/WeatherLocale.java|sed '/SimpleDateFormat/s/return java.util.Locale.US;/return new java.text.SimpleDateFormat("EEE");/' >WeatherLocale.java
sed 's/return 0;/return c(conditionId);/;s/public class LocalStateResources {/public class LocalStateResources { public static int c(int i) {return 0x7f020ade+i-1;}/' $s/util/LocalStateResources.java >LocalStateResources.java
cp="classes:$b/classes:$b/stubs:$b/kotlinc/lib/kotlin-stdlib.jar:$(find lib -name '*.jar' ! -name 'android-all*' | paste -sd: -)"
java -jar $b/ecj.jar -1.8 -proc:none -nowarn -cp "$cp:$b/android.jar" -d classes *.java
java -Drobolectric.offline=true -Drobolectric.dependency.dir=$PWD/lib -cp "$cp:lib/android-all-instrumented-15-robolectric-12650502-i7.jar" org.junit.runner.JUnitCore com.htc.widget.weatherclock.openmeteo.Smoke
