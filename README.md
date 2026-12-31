# HTC Weather 1.3.1

An Android weather dashboard and nine home-screen widgets. Version 1.3.1 runs on Android 7.0 or later. It can show weather and two dates without installing any companion apps.

## First launch

1. Open **HTC Weather**. Choose a city and select the correct region from the results.
2. Switch between **Now**, **Hourly** and **4-day**. Tap the city to change it or the refresh arrow to request new data.
3. Open **Widgets**. Choose **Design & effects** for HTC Flip Clock, **Default design** for a One widget or an entry under **More HTC widgets**. Then choose **Add to home screen**. You can also use your launcher’s widget picker.
4. To customize a placed HTC One widget, tap its city or choose the numbered copy under **Widgets**. A copy inherits each default until you change that field. **Use design defaults** resets that copy.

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
| HTC One • Weather & News | A pinned clock over a scrolling Metro layout. Large lead photos alternate with pairs of smaller tiles. Tap a tile to open the article. Choose a feed independently for each copy. |
| HTC One X • Full Weather | Current conditions over a weather scene with four upcoming days or hours. Tap the strip for the dashboard. |
| HTC Flip Clock | Under **Widgets → HTC Flip Clock → Design & effects**, preview the clock, switch between Modern and Classic, change bar text and icon sizes, add the five-day strip and configure sounds, taps and unlock effects. The settings apply to all flip clocks. |
| Other original widgets | **Widgets → More HTC widgets** has a separate menu for Weather, Weather Clock, Digital Clock, Travel Clock and Analog Clock. Set the default location or edit a placed copy. The Travel Clock supports separate cities on its left and right sides. Time and temperature preferences marked **Shared settings** apply across the app. |

The three One designs support a solid preset, custom RGB hex color, transparent surface, daily color or weather scene. The daily color is stable for the local day. The **Weather & News** background controls apply to its clock header. On One and M9 headers, including the news header, the weather icon and temperature open HTC Weather directly. The time opens alarms. The Flip Clock has a separate tap action and can still play a weather scene.

The launcher keeps time with Android TextClock. The brief slide and fade uses the existing minute broadcast while the app process is alive. If the launcher suspends animation or Android stops the process the time can still advance. No extra per-frame alarms are used.

### Flip clock in 1.3.1

The flip clock uses a single weather image. In sunny conditions the animation rotates a transparent ring of rays around the sun. A condition change animates the incoming image in place. The city aligns with the date and condition, without a location pin. The clock keeps its original digit artwork. The bar uses regular text and a lighter temperature with a raised unit. A reading marked **≈** is the feels-like temperature.

The old menu has been removed. Use **Settings** for weather, calendars, notifications and troubleshooting. Dragging a flip clock to the home screen connects it to the active forecast. To see the optional five-day forecast, resize the widget one row taller.

### News sources

In **Widgets → Weather & News**, open a design and select **News source**. **Photo mix** interleaves four feeds. The first stories use photos from the publishers when available. Text-only stories use solid color tiles. The feed retains the last successful edition offline.

| Edition | Choices |
| --- | --- |
| Photo mix | The Guardian World, France 24, Ars Technica and Tehran Times |
| World and regional | The Guardian World, France 24, Sky News, Al Jazeera, Euronews, NPR and Tehran Times |
| Persian | ISNA and IRNA |
| Technology and science | Ars Technica, Android Authority, Engadget, WIRED, TechCrunch, Space.com, ScienceDaily and The Guardian Science |
| Business, environment and sports | The Guardian Business, Environment and Sport, plus ESPN |
| Aggregated headlines | Google News and Google News Technology |

The source list contains 23 public RSS feeds and the mix. It filters BBC and CNN publisher labels and domains in aggregated stories. Google News is a public edition, independent of a personal Discover account. Source availability and photo coverage vary by region.

### Dates and time

Choose **Settings → Primary date** and **Alternative date** independently. Select Gregorian, Persian, Chinese, Islamic civil, Umm al-Qura, Hebrew, Indian, Buddhist, Japanese or Coptic. The alternative calendar starts off. An upgrade keeps an explicit calendar choice. Choose **Settings → Alternative date → Calendar → Off** for a larger current temperature spanning the two upper rows of the flip clock. The high and low stay on the bottom row. Android ICU calculates dates in the phone’s time zone. The dashboard and One designs show both dates, as does the 4×2 flip weather bar. The smaller legacy layouts retain their original space limits.

Each date supports presets, uppercase and a custom ICU pattern. For example, choose `MMM` and uppercase for **DEC**, `MM` for **12**, `EEEE` for **Wednesday**, or `EEE` and uppercase for **WED**. Choose short patterns for smaller widgets. Persian dates can open [Persian Calendar](https://github.com/persian-calendar/persian-calendar) if installed. Other dates use the system calendar. Date display requires no calendar permission.

**Time format** offers system default, 12 hours and 24 hours. Each One clock can inherit this value or override it. Weather times follow the forecast city.

## Data and permissions

The application requests Internet access for the selected weather service and news feeds. City searches and forecast requests go to the provider you choose. News requests go to the selected feeds and their image hosts. The app caches resized pictures on the device. A separate clock city lookup uses Open-Meteo geocoding. The app does not request GPS access. It stores the AccuWeather key in private preferences with app backup disabled. To remove the key, clear the field and save. No key ships in the repository.

The classic clock can request calendar event access, notifications and exact alarms. Unlock effects may need usage access and permission to draw over other apps. Keep debug logging off unless diagnosing a problem.

## Updating

The application ID is `com.htc.widget.weatherclock` and version code is `663091328`. Android requires the previous signing key for an in-place update. Uninstalling an older build removes its widgets and settings.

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

Keep the key and its password private. The resulting file is `build/HTC-Weather-1.3.1.apk`.

## Android framework tests

After the build, run `bash tests/android/run.sh` to test Android 11 and 15 with Robolectric. The first run downloads about 500 MB of test dependencies and checks them against [pinned hashes](tests/android/dependencies). Test data is synthetic and no provider credentials are needed. Screenshots are saved in `build/android-tests/`. The tests render the flip clock with and without a second calendar, check that the rays have a transparent center, verify the city pin is cleared and exercise all nine widget menus. They also check One and M9 tap targets, news source filtering and paired tiles. The suite also exercises both adapters, the clock animation, calendar output, widget profiles, headline rows and dashboard navigation. The precompiled HTC interfaces use test doubles in these framework tests. Actual launcher restrictions, account permissions and video decoding still need a device check.

## Implementation and credits

- [Kotlin sources](src/) implement the dashboard, source adapters, calendar and clock preferences, widget editor, news collection and animated artwork. See the [widget inventory](docs/HTC-One.md).
- [BuksaPC’s v1.2.13-breezy](https://github.com/BuksaPC/htc-honor-weather-flip-clock/tree/v1.2.13-breezy) supplies the original clock code, Java weather bridge and assets. This is a hybrid build. [clocks.py](clocks.py) redirects time-format checks before rebuilding the two legacy DEX files. [bridge.patch](bridge.patch) connects the bridge to Kotlin.
- [resources.py](resources.py) appends file entries to the pinned table. [widget_layouts.py](widget_layouts.py) builds layouts from shared templates. Packaging checks verify the original resource IDs, DEX interfaces, all nine providers and unchanged assets.
- The [Sense 4 Weather project](https://github.com/neptaligonzalez7-afk/htc-sense4-weather-app) and [One X widget reference](https://www.youtube.com/watch?v=fbZIsBQZvBM) inspired the dashboard and extended weather widget.
- The [MIT license](LICENSE) covers the source contributions. HTC names, artwork, scenes, videos and sounds remain with their respective owners. News and weather content belong to their providers. This is an unofficial independent project.

Maintained by **Mehrshad Matinfar**. For [bug reports](https://t.me/mehrshadmatinfar), include the device, launcher, Android version and steps to reproduce. Remove private details from screenshots and logs.
