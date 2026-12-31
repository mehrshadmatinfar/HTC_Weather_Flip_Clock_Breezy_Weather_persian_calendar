# HTC Weather 1.3

An Android weather dashboard and nine home-screen widgets. Version 1.3 runs on Android 7.0 or later. It can show weather and two dates without installing any companion apps.

## First launch

1. Open **HTC Weather**. Choose a city and select the correct region from the results.
2. Switch between **Now**, **Hourly** and **4-day**. Tap the city to change it or the refresh arrow to request new data.
3. Open **Widgets**. Choose **Default design** for a widget type, then **Add to home screen**. You can also use your launcher’s widget picker.
4. To customize a placed widget, tap its city or choose the numbered copy under **Widgets**. A copy inherits each default until you change that field. **Use design defaults** resets that copy.

### Weather sources

| Settings → Weather source | How it works |
| --- | --- |
| Automatic | Reads Breezy Weather when installed and permitted. Otherwise uses AccuWeather if you supplied a key, or Open-Meteo without a key. |
| Breezy Weather | Install [Breezy Weather](https://github.com/breezy-weather/breezy-weather/releases), add a location there and grant read access in HTC Weather. Uses the current location entry or the first saved place. |
| AccuWeather | Enter a personal [developer key](https://developer.accuweather.com/) in **Settings → AccuWeather key** and choose a city. Requires city search, detailed current conditions and five-day daily forecasts. The hourly tab also needs access to the 12-hour endpoint. |
| Open-Meteo | Search for a city using the [Open-Meteo geocoder](https://open-meteo.com/en/docs/geocoding-api) and GeoNames data. Forecasts come from [Open-Meteo](https://open-meteo.com/). |

Provider city selections are separate. A missing Breezy location can be added in Breezy, or choose another source in HTC Weather. To receive Breezy updates promptly, enable HTC Weather under **Breezy → Settings → External modules → Data sharing → Send Breezy Weather Location Update Notifier data**.

Built-in forecasts normally refresh at most once per hour when active. Refreshing manually can use additional requests from your provider plan. The last successful reading stays available during network failures. Android may defer updates when idle.

### Widgets

| Design | Controls |
| --- | --- |
| HTC One • Weather Clock | M8 with the icon on the right, or M9 with the icon on the left. Set clock format, minute transitions, icon motion, units, corners and background per copy. |
| HTC One • Weather & News | A fixed clock above a scrolling list. Choose BBC World, Google News or Google News Technology. Tap a headline to open the article. The feeds are public English-language RSS editions. This widget has no access to personal Google Discover recommendations. |
| HTC One X • Full Weather | Current conditions over a weather scene with four upcoming days or hours. Tap the strip for the dashboard. |
| Classic widgets | The six original HTC entries remain available in the launcher. **Classic clocks & effects** controls flip styles, notifications, sounds, weather scenes, text sizes and the optional five-day strip. These preferences are shared. |

The three One designs support a solid preset, custom RGB hex color, transparent surface, daily color or weather scene. The daily color is stable for the local day. The **Weather & News** background controls apply to its clock header. Tap the weather icon for the configured animation or open action. On the One clocks, the time opens alarms and the temperature opens the dashboard.

The launcher keeps time with Android TextClock. The brief slide and fade uses the existing minute broadcast while the app process is alive. If the launcher suspends animation or Android stops the process the time can still advance. No extra per-frame alarms are used.

### Dates and time

Choose **Settings → Primary date** and **Alternative date** independently. Select Gregorian, Persian, Chinese, Islamic civil, Umm al-Qura, Hebrew, Indian, Buddhist, Japanese or Coptic. Turn the second line off if you prefer one date. Android ICU calculates dates in the phone’s time zone. The dashboard and One designs show both dates, as does the 4×2 flip weather bar. The smaller legacy layouts retain their original space limits.

Each date supports presets, uppercase and a custom ICU pattern. For example, choose `MMM` and uppercase for **DEC**, `MM` for **12**, `EEEE` for **Wednesday**, or `EEE` and uppercase for **WED**. Choose short patterns for smaller widgets. Persian dates can open [Persian Calendar](https://github.com/persian-calendar/persian-calendar) if installed. Other dates use the system calendar. Date display requires no calendar permission.

**Time format** offers system default, 12 hours and 24 hours. Each One clock can inherit this value or override it. Weather times follow the forecast city.

## Data and permissions

The application requests Internet access for the selected weather service and news feeds. City searches and forecast requests go to the provider you choose. BBC thumbnails load from the BBC image service. The app does not request GPS access. It stores the AccuWeather key in private preferences with app backup disabled. To remove the key, clear the field and save. No key ships in the repository.

The classic clock can request calendar event access, notifications and exact alarms. Unlock effects may need usage access and permission to draw over other apps. Keep debug logging off unless diagnosing a problem.

## Updating

The application ID is `com.htc.widget.weatherclock` and version code is `663091327`. Android requires the previous signing key for an in-place update. Uninstalling an older build removes its widgets and settings.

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

Keep the key and its password private. The resulting file is `build/HTC-Weather-1.3.apk`.

## Android framework tests

After the build, run `bash tests/android/run.sh` to test Android 11 and 15 with Robolectric. The first run downloads about 500 MB of test dependencies and checks them against [pinned hashes](tests/android/dependencies). Test data is synthetic and no provider credentials are needed. Screenshots are saved in `build/android-tests/`. The suite exercises both adapters, the clock animation, calendar output, widget profiles, headline rows and dashboard navigation. The precompiled HTC interfaces use test doubles in these framework tests. Actual launcher restrictions, account permissions and video decoding still need a device check.

## Implementation and credits

- [Kotlin sources](src/) implement the dashboard, source adapters, calendar and clock preferences, widget editor, news collection and animated artwork. See the [widget inventory](docs/HTC-One.md).
- [BuksaPC’s v1.2.13-breezy](https://github.com/BuksaPC/htc-honor-weather-flip-clock/tree/v1.2.13-breezy) supplies the original clock code, Java weather bridge and assets. This is a hybrid build. [clocks.py](clocks.py) redirects time-format checks before rebuilding the two legacy DEX files. [bridge.patch](bridge.patch) connects the bridge to Kotlin.
- [resources.py](resources.py) appends file entries to the pinned table. [widget_layouts.py](widget_layouts.py) builds layouts from shared templates. Packaging checks verify the original resource IDs, DEX interfaces, all nine providers and unchanged assets.
- The [Sense 4 Weather project](https://github.com/neptaligonzalez7-afk/htc-sense4-weather-app) and [One X widget reference](https://www.youtube.com/watch?v=fbZIsBQZvBM) inspired the dashboard and extended weather widget.
- The [MIT license](LICENSE) covers the source contributions. HTC names, artwork, scenes, videos and sounds remain with their respective owners. News and weather content belong to their providers. This is an unofficial independent project.

Maintained by **Mehrshad Matinfar**. For [bug reports](https://t.me/mehrshadmatinfar), include the device, launcher, Android version and steps to reproduce. Remove private details from screenshots and logs.
