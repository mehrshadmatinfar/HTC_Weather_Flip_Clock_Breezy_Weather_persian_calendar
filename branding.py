from pathlib import Path
manifest = Path('base/AndroidManifest.xml').read_text()
manifest = manifest.replace('<manifest ', '<manifest android:versionCode="663091325" android:versionName="3.0" ')
manifest = manifest.replace('    <uses-feature', '    <uses-sdk android:minSdkVersion="24" android:targetSdkVersion="36"/>\n    <uses-feature', 1)
manifest = manifest.replace('<queries>', '<queries>\n        <package android:name="com.byagowi.persiancalendar"/>')
manifest = manifest.replace('@string/weather_clock_widget', 'HTC Weather')
manifest = manifest.replace('</application>', '''    <activity android:name="com.htc.widget.weatherclock.openmeteo.LauncherActivity"
            android:theme="@android:style/Theme.NoDisplay" android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN"/>
                <category android:name="android.intent.category.LAUNCHER"/>
            </intent-filter>
        </activity>
    </application>''')
Path('patch/AndroidManifest.xml').write_text(manifest)
