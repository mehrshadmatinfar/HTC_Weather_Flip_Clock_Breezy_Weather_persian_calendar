# HTC Weather 1.2

A home-screen weather clock for Android 7.0 and later. Choose a classic flip clock or a green HTC One M8–style clock. Both use [Breezy Weather](https://github.com/breezy-weather/breezy-weather) and can show a Solar Hijri date alongside the Gregorian date.

## Set up the widgets

1. Install [Breezy Weather](https://github.com/breezy-weather/breezy-weather/releases) and add a location. HTC Weather follows the current location entry or, if there is none, the first saved location.
2. Install the signed APK. Open **HTC Weather → Set up** and grant access to the Breezy Weather provider.
3. Long-press the home screen, choose **Widgets → HTC Weather**, and place **HTC One • Weather Clock** or **Flip Clock**. Supported launchers also offer direct placement from HTC Weather settings.
4. For instant refreshes, open Breezy Weather and enable HTC Weather under **Settings → External modules → Data sharing → Send Breezy Weather Location Update Notifier data**.
5. To see a date such as **9 Dey**, install [Persian Calendar](https://github.com/persian-calendar/persian-calendar) and enable **Dates and weather text → Show the Persian date**. Tap the date to open the calendar. Android ICU calculates the date in the phone’s time zone.

Version 1.2 uses package `com.htc.widget.weatherclock` and version code `663091326`. Android requires the same signing key for an in-place update. If a differently signed copy is installed, record your settings before removing it. Removing the old app also removes its widgets and preferences.

## Controls

| Tap | HTC One | Flip Clock |
| --- | --- | --- |
| Time | Open alarms | Open alarms or flip the cards |
| Weather icon | Play the current scene, show the forecast after playback, or open Breezy | Same |
| City | Open settings | Open settings |
| Temperature | Open Breezy | Open Breezy |
| Gregorian date | Open the system calendar if enabled | Open the calendar or the active weather alert |
| Persian date | Open Persian Calendar | Open Persian Calendar |

**HTC One** uses a thin system clock and animated white line icons. The launcher plays the frames locally. Switch off **Animate the HTC One weather icon** for a still icon. The ≈ symbol indicates the feels-like value. This widget is an independent implementation inspired by the [M8 BlinkFeed clock](https://www.fido.ca/cms/pdf/en/userguides/HTC_One_M8_CA_User_Guide_EEMR_EN.pdf#page=54). It runs without HTC Sense or BlinkFeed. See the [widget and animation file inventory](docs/HTC-One.md).

**Flip Clock** supports the Modern and Classic designs, three text sizes, the optional five-day forecast, and unlock effects. Stretch the widget one row taller for the forecast. Weather and forecast icon sizing requires Android 12 or later.

## Data and permissions

The APK requests no Internet or location permission. Breezy supplies weather through its on-device provider. The inherited clock can request calendar events, notifications and exact alarms. Unlock effects may require usage access and permission to draw over other apps. Keep debug logging off unless you are diagnosing a problem.

## Build from source

Use Linux x86-64, Java 21, Python 3.9+, Bash, curl, unzip, patch and sha256sum. The first build needs network access. Build inputs are cached under `build/` and verified against `checksums`.

```bash
bash build.sh
```

The build verifies widget metadata, date layouts and animation assets, then produces `build/unsigned.apk`. To sign, point these variables at your Android SDK build tools and your private single-key keystore. The signing tool prompts for the password.

```bash
export ANDROID_BUILD_TOOLS="$ANDROID_HOME/build-tools/35.0.0"
export KEYSTORE="$HOME/keys/HTC-Weather-Release.p12"
bash sign-release.sh
```

Keep the key and its password private. The resulting file is `build/HTC-Weather-1.2.apk`.

## Implementation and credits

- [Kotlin sources](src/) implement the settings screen, launcher, Persian date, text sizing, HTC One provider and weather artwork. The One widget uses Android TextClock and a ViewFlipper with a single cached cycle. It shares the existing weather cache and schedules no per-frame updates.
- [Layouts](res/layout/) include the M8 widget, picker preview and shared flip-clock weather bar. [layout.py](layout.py) maps them onto stable resource IDs in the pinned APK.
- [BuksaPC’s v1.2.13-breezy release](https://github.com/BuksaPC/htc-honor-weather-flip-clock/tree/v1.2.13-breezy) supplies the Java bridge, two precompiled DEX files, artwork and Sense animation assets. [bridge.patch](bridge.patch) connects Kotlin to the upstream redraw and weather-refresh paths. R8 removes unused Kotlin runtime code. The APK is a hybrid build and depends on the pinned release.
- The [MIT license](LICENSE) covers the source contributions. HTC names, artwork, scenes, videos and sounds remain with their respective owners. This is an unofficial personal-use project independent of HTC, Breezy Weather and Persian Calendar.

Maintained by **Mehrshad Matinfar**. For [bug reports](https://t.me/mehrshadmatinfar), include the device, launcher, Android version and steps to reproduce. Remove private details from screenshots and logs.
