# HTC One clock files

The green clock appears in the [HTC One M8 user guide, page 54](https://www.fido.ca/cms/pdf/en/userguides/HTC_One_M8_CA_User_Guide_EEMR_EN.pdf#page=54) as part of BlinkFeed. The pinned Breezy release includes a different transparent 4×1 clock. Its receiver is absent from the manifest and its provider XML is missing from the APK. No original BlinkFeed implementation was identified in that release. This edition uses a separate Android widget with a new Kotlin renderer.

## Source map

| File | Purpose |
| --- | --- |
| [components.xml](../res/components.xml) | Launcher activity, system events and picker registration |
| [one_widget.xml](../res/xml/one_widget.xml) | Provider dimensions, resizing, initial layout and picker preview |
| [one_widget.xml layout](../res/layout/one_widget.xml) | Launcher-managed time, date and twelve animation frames |
| [one_preview.xml](../res/layout/one_preview.xml) | Android 12+ picker preview with sample data |
| [OneWidget.kt](../src/OneWidget.kt) | Weather selection, temperature units, sizing events and tap actions |
| [OneIcon.kt](../src/OneIcon.kt) | Kotlin Canvas artwork, motion and bounded bitmap cache |
| [WeatherBarStyle.kt](../src/WeatherBarStyle.kt) | Primary and alternative dates on the weather bar |
| [LauncherActivity.kt](../src/LauncherActivity.kt) | Dashboard, widget picker and individual settings |
| [WeatherSettingsActivity.kt](../src/WeatherSettingsActivity.kt) | Compatibility hook for adding existing weather widgets from a launcher. It has no settings screen. |
| [FlipPreview.kt](../src/FlipPreview.kt) | Renders the selected flip face in the Widgets editor using the home-screen layout and digit resources |
| [flip_bar.xml](../res/layout/flip_bar.xml) | Reserves the high/low row and gives the rest to the temperature when the alternative date is off |
| [sun_rays.xml](../res/drawable/sun_rays.xml) | Transparent-centered ray animation for the flip clock |
| [ClockPrefs.kt](../src/ClockPrefs.kt) | ICU calendars, date patterns, optional calendar link and clock mode |
| [WeatherSource.kt](../src/WeatherSource.kt) | Source selection, city search, HTTPS clients and forecast cache |
| [Forecast.kt](../src/Forecast.kt) | Display data, forecast intervals and rounded backgrounds |
| [SkyView.kt](../src/SkyView.kt) | Dashboard video and surface lifecycle |
| [NewsService.kt](../src/NewsService.kt) | Metro layout, story images, bounded caches and the news collection |
| [NewsSources.kt](../src/NewsSources.kt) | RSS editions, feed parsing, excluded publishers and image hosts |
| [ClockMenu.kt](../src/ClockMenu.kt) | Launcher placement and city settings for the other five HTC providers |
| [widget_layouts.py](../widget_layouts.py) | Shared clock, M9, news and forecast layouts |
| [resources.py](../resources.py) | Append-only file IDs for new widget resources |
| [bridge.patch](../bridge.patch) | Refresh HTC One after the shared weather provider updates |
| [layout.py](../layout.py) | Resolve resource slots and check that no upstream file is overwritten |

## Pinned files

The APK preserves the original resource IDs. These file IDs had no backing files in v1.2.13-breezy and are populated during the build.

| ID | APK path | Contents |
| --- | --- | --- |
| `0x7f070007` | `res/xml/weather_trans_clock_4x1.xml` | HTC One provider |
| `0x7f04008f` | `res/layout/specific_local_theme0_digital_rotate.xml` | HTC One widget |
| `0x7f040090` | `res/layout/specific_local_theme0_digital_rotate_down.xml` | HTC One preview |

The 19 legacy weather layouts and nine transparent-clock classes below remain in the base. Their names identify the original 4×1 implementation. The M8 widget uses its own provider and does not depend on the old HTC city picker.

### Transparent clock classes in classes.dex

- `com.htc.widget.weatherclock.WeatherTransClock4x1`
- `com.htc.widget.weatherclock.res.WeatherTransClock4x1Res`
- `com.htc.widget.weatherclock.res.WeatherTransClock4x1ResLeft`
- `com.htc.widget.weatherclock.res.WeatherTransClock4x1ResRight`
- `com.htc.widget.weatherclock.setting.ConfigWeatherTransClock4x1`
- `com.htc.widget.weatherclock.theme.WeatherTransClock4x1Theme`
- `com.htc.widget.weatherclock.view.WeatherTransClock4x1View`
- `com.htc.widget.weatherclock.view.WeatherTransClock4x1ViewDual`
- `com.htc.widget.weatherclock.view.WeatherTransClock4x1ViewSingle`

### Legacy layouts

- `res/layout-land/specific_local_theme_weather_clock_4x1_info.xml`
- `res/layout/specific_local_theme0_weather_clock_4x1.xml`
- `res/layout/specific_local_theme0_weather_clock_4x1_city.xml`
- `res/layout/specific_local_theme0_weather_clock_4x1_date.xml`
- `res/layout/specific_local_theme0_weather_clock_4x1_digital_body.xml`
- `res/layout/specific_local_theme0_weather_clock_4x1_info.xml`
- `res/layout/specific_local_theme0_weather_clock_4x1_location.xml`
- `res/layout/specific_local_theme0_weather_clock_4x1_temp.xml`
- `res/layout/specific_local_theme1_weather_clock_4x1.xml`
- `res/layout/specific_local_theme1_weather_clock_4x1_digital_body.xml`
- `res/layout/specific_local_theme1_weather_clock_4x1_info.xml`
- `res/layout/specific_local_theme1_weather_clock_4x1_temp.xml`
- `res/layout/specific_local_theme2_weather_clock_4x1.xml`
- `res/layout/specific_local_theme2_weather_clock_4x1_digital_body.xml`
- `res/layout/specific_local_theme_weather_clock_4x1_city.xml`
- `res/layout/specific_local_theme_weather_clock_4x1_date.xml`
- `res/layout/specific_local_theme_weather_clock_4x1_info.xml`
- `res/layout/specific_local_theme_weather_clock_4x1_location.xml`
- `res/layout/specific_local_theme_weather_clock_4x1_temp.xml`

## Shared playback files

Tapping an HTC One or M9 weather icon opens the HTC Weather dashboard. The flip clock alone has a configurable animation on tap. It uses the [Breezy bridge](https://github.com/BuksaPC/htc-honor-weather-flip-clock/tree/v1.2.13-breezy/source/breezybridge/src/com/htc/widget/weatherclock/openmeteo) playback path in `WeatherAnim.java` and `AnimScene.java`. The build checks each original asset against the pinned APK. The clock’s small icons are drawn separately in Kotlin.

<details>
<summary>Sense scenes (44)</summary>

- `assets/weather_anim/01.hws`
- `assets/weather_anim/02.hws`
- `assets/weather_anim/03.hws`
- `assets/weather_anim/04.hws`
- `assets/weather_anim/05.hws`
- `assets/weather_anim/06.hws`
- `assets/weather_anim/07.hws`
- `assets/weather_anim/08.hws`
- `assets/weather_anim/11.hws`
- `assets/weather_anim/12.hws`
- `assets/weather_anim/13.hws`
- `assets/weather_anim/14.hws`
- `assets/weather_anim/15.hws`
- `assets/weather_anim/16.hws`
- `assets/weather_anim/17.hws`
- `assets/weather_anim/18.hws`
- `assets/weather_anim/19.hws`
- `assets/weather_anim/20.hws`
- `assets/weather_anim/21.hws`
- `assets/weather_anim/22.hws`
- `assets/weather_anim/23.hws`
- `assets/weather_anim/24.hws`
- `assets/weather_anim/25.hws`
- `assets/weather_anim/26.hws`
- `assets/weather_anim/29.hws`
- `assets/weather_anim/30.hws`
- `assets/weather_anim/31.hws`
- `assets/weather_anim/32.hws`
- `assets/weather_anim/33.hws`
- `assets/weather_anim/34.hws`
- `assets/weather_anim/35.hws`
- `assets/weather_anim/36.hws`
- `assets/weather_anim/37.hws`
- `assets/weather_anim/38.hws`
- `assets/weather_anim/39.hws`
- `assets/weather_anim/40.hws`
- `assets/weather_anim/41.hws`
- `assets/weather_anim/42.hws`
- `assets/weather_anim/43.hws`
- `assets/weather_anim/44.hws`
- `assets/weather_anim/51.hws`
- `assets/weather_anim/52.hws`
- `assets/weather_anim/53.hws`
- `assets/weather_anim/54.hws`

</details>

<details>
<summary>Scene textures (62)</summary>

- `assets/weather_anim/tex/028a0a16.webp`
- `assets/weather_anim/tex/04841554.webp`
- `assets/weather_anim/tex/06eb88e9.webp`
- `assets/weather_anim/tex/0acd5220.webp`
- `assets/weather_anim/tex/1272d2e3.webp`
- `assets/weather_anim/tex/25966f67.webp`
- `assets/weather_anim/tex/27f21658.webp`
- `assets/weather_anim/tex/2a2a1347.webp`
- `assets/weather_anim/tex/2c0bddd0.webp`
- `assets/weather_anim/tex/2c1df651.webp`
- `assets/weather_anim/tex/2c300ed2.webp`
- `assets/weather_anim/tex/2c422753.webp`
- `assets/weather_anim/tex/2c665855.webp`
- `assets/weather_anim/tex/2c7870d6.webp`
- `assets/weather_anim/tex/31254c0a.webp`
- `assets/weather_anim/tex/32370bf5.webp`
- `assets/weather_anim/tex/32492476.webp`
- `assets/weather_anim/tex/325b3cf7.webp`
- `assets/weather_anim/tex/326d5578.webp`
- `assets/weather_anim/tex/33476c44.webp`
- `assets/weather_anim/tex/335984c5.webp`
- `assets/weather_anim/tex/37777e0f.webp`
- `assets/weather_anim/tex/38227835.webp`
- `assets/weather_anim/tex/390832cb.webp`
- `assets/weather_anim/tex/3973a223.webp`
- `assets/weather_anim/tex/3985baa4.webp`
- `assets/weather_anim/tex/39c0bab4.webp`
- `assets/weather_anim/tex/3c3d2c3f.webp`
- `assets/weather_anim/tex/3cbc4cb4.webp`
- `assets/weather_anim/tex/3e223cf8.webp`
- `assets/weather_anim/tex/3e345579.webp`
- `assets/weather_anim/tex/3e466dfa.webp`
- `assets/weather_anim/tex/3e58867b.webp`
- `assets/weather_anim/tex/3e6a9efc.webp`
- `assets/weather_anim/tex/3e8bc928.webp`
- `assets/weather_anim/tex/442d1cfc.webp`
- `assets/weather_anim/tex/4516f6a0.webp`
- `assets/weather_anim/tex/4a29c783.webp`
- `assets/weather_anim/tex/4ad80bc2.webp`
- `assets/weather_anim/tex/50e3634c.webp`
- `assets/weather_anim/tex/540cf9a7.webp`
- `assets/weather_anim/tex/556e120f.webp`
- `assets/weather_anim/tex/55802a90.webp`
- `assets/weather_anim/tex/55924311.webp`
- `assets/weather_anim/tex/55c88c94.webp`
- `assets/weather_anim/tex/55daa515.webp`
- `assets/weather_anim/tex/5d62239a.webp`
- `assets/weather_anim/tex/5d743c1b.webp`
- `assets/weather_anim/tex/5d86549c.webp`
- `assets/weather_anim/tex/5d986d1d.webp`
- `assets/weather_anim/tex/61f4f7c3.webp`
- `assets/weather_anim/tex/636454af.webp`
- `assets/weather_anim/tex/69b9702a.webp`
- `assets/weather_anim/tex/6a61e4ae.webp`
- `assets/weather_anim/tex/6ac7601e.webp`
- `assets/weather_anim/tex/6c40d254.webp`
- `assets/weather_anim/tex/75cadd59.webp`
- `assets/weather_anim/tex/7af33add.webp`
- `assets/weather_anim/tex/7b05535e.webp`
- `assets/weather_anim/tex/7b176bdf.webp`
- `assets/weather_anim/tex/7f3da272.webp`
- `assets/weather_anim/tex/7f67a855.webp`

</details>

<details>
<summary>Weather effects (9)</summary>

- `assets/weather_anim/sound/sound_clouds.flac`
- `assets/weather_anim/sound/sound_cold.flac`
- `assets/weather_anim/sound/sound_fog.flac`
- `assets/weather_anim/sound/sound_hot.flac`
- `assets/weather_anim/sound/sound_showers.flac`
- `assets/weather_anim/sound/sound_snow.flac`
- `assets/weather_anim/sound/sound_sunny.flac`
- `assets/weather_anim/sound/sound_thunder.flac`
- `assets/weather_anim/sound/sound_windy.flac`

</details>

<details>
<summary>Full-screen video clips (18)</summary>

- `assets/weather_video/clear.mp4`
- `assets/weather_video/cloudy_day.mp4`
- `assets/weather_video/cloudy_night.mp4`
- `assets/weather_video/fog_day.mp4`
- `assets/weather_video/fog_night.mp4`
- `assets/weather_video/hot.mp4`
- `assets/weather_video/partly_cloud.mp4`
- `assets/weather_video/partly_cloud_night.mp4`
- `assets/weather_video/partly_sunny.mp4`
- `assets/weather_video/rain_day.mp4`
- `assets/weather_video/rain_night.mp4`
- `assets/weather_video/snow_day.mp4`
- `assets/weather_video/snow_night.mp4`
- `assets/weather_video/sunny.mp4`
- `assets/weather_video/thunderstorm_day.mp4`
- `assets/weather_video/thunderstorm_night.mp4`
- `assets/weather_video/windy_day.mp4`
- `assets/weather_video/windy_night.mp4`

</details>
