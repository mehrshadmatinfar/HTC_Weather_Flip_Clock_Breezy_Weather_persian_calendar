package com.htc.widget.weatherclock.openmeteo

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.format.DateUtils
import android.view.View
import android.widget.*
import com.htc.widget.weatherclock.util.WidgetUtils

/** Settings and launcher configuration for the weather clocks. */
class WeatherSettingsActivity : Activity() {
    companion object {
        // HtcClockSetting calls this exact signature from the original DEX.
        @JvmStatic fun redirect(activity: Activity, widgetType: Int): Boolean {
            val source = activity.intent
            val type = if (widgetType == -1) source?.getIntExtra("index", 6) ?: 6 else widgetType
            if (type !in 5..9) return false
            val target = Intent(activity, WeatherSettingsActivity::class.java)
            source?.extras?.let { target.putExtras(it) }
            activity.startActivity(target.putExtra("index", type).addFlags(Intent.FLAG_ACTIVITY_FORWARD_RESULT))
            return true
        }
    }

    private lateinit var list: LinearLayout
    private lateinit var status: TextView
    private lateinit var action: Button
    private lateinit var allow: Button
    private lateinit var restriction: TextView
    private var accent = 0
    private var statusRequest = 0
    private val dp get() = resources.displayMetrics.density
    private fun px(value: Int) = (value * dp + .5f).toInt()
    private var dirty = false
    private val redraw = Runnable {
        dirty = false
        OpenMeteoBridge.requestSync(applicationContext, true)
    }

    private fun refresh() {
        // A quick sequence of radio button selections needs only one provider read.
        dirty = true
        list.removeCallbacks(redraw)
        list.postDelayed(redraw, 180)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(if (Build.VERSION.SDK_INT >= 29) android.R.style.Theme_DeviceDefault_DayNight
            else android.R.style.Theme_DeviceDefault_Light)
        super.onCreate(savedInstanceState)
        title = "HTC Weather"
        bindWidget()
        val colors = obtainStyledAttributes(intArrayOf(android.R.attr.colorAccent))
        accent = colors.getColor(0, 0xff297557.toInt())
        colors.recycle()
        list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(20), px(12), px(20), px(32))
        }
        setContentView(ScrollView(this).apply { fitsSystemWindows = true; addView(list) })
        header("Weather source")
        status = text("Checking Breezy Weather…")
        val row = LinearLayout(this)
        list.addView(row)
        action = button("Set up", row) { setup() }
        button("Breezy settings", row) {
            val intent = Intent().setClassName(BreezyWeather.PKG, BreezyWeather.PKG + ".ui.settings.activities.SettingsActivity")
            if (!open(intent) && !BreezyWeather.open(this)) setup()
        }
        header("Temperature")
        choices(listOf("Celsius (°C)", "Fahrenheit (°F)"), if (TemperatureUnit.isCelsius(this)) 0 else 1) {
            TemperatureUnit.set(this, if (it == 0) "c" else "f")
            refresh()
        }
        toggle("Show the feels-like temperature (≈ on HTC One)", BreezyWeather.feelsLike(this)) {
            BreezyWeather.setFeelsLike(this, it)
            refresh()
        }
        header("HTC One")
        text("The green clock is a separate widget. Tap the time for alarms, the city for settings or the icon for weather.")
        toggle("Animate the HTC One weather icon", prefs.getBoolean("one_motion", true)) {
            prefs.edit().putBoolean("one_motion", it).apply()
            OneWidget.refresh(this)
        }
        if (PinWidget.supported(this)) {
            button("Add HTC One to the home screen") {
                if (Build.VERSION.SDK_INT >= 26 &&
                    !AppWidgetManager.getInstance(this).requestPinAppWidget(OneWidget.component(this), null, null))
                    toast("Add HTC One from your home screen’s widget list.")
            }
            button("Add Flip Clock to the home screen") { PinWidget.request(this) }
        } else text("Long-press the home screen and open Widgets → HTC Weather to add a clock.")

        header("Flip clock design")
        choices(listOf("Modern HTC (thin digits)", "Classic HTC (Desire)"), if (FlipStyle.classic(this)) 1 else 0) {
            FlipStyle.setClassic(this, it == 1)
            refresh()
        }
        header("After unlocking")
        val unlockMode = (if (FlipStyle.unlockFlip(this)) 1 else 0) + (if (UnlockWeather.enabled(this)) 2 else 0)
        choices(listOf("Nothing", "Flip the clock", "Play the weather animation", "Flip the clock and play the weather animation"), unlockMode) {
            FlipStyle.setUnlockFlip(this, it == 1 || it == 3)
            UnlockWeather.setEnabled(this, it >= 2)
            permissions()
            if (it >= 2) allowUnlock()
        }
        toggle("Flip sound when the ringer is on", FlipSound.enabled(this)) {
            FlipSound.setEnabled(this, it)
            permissions()
            if (it) allowUnlock()
        }
        allow = button("Allow") { allowUnlock() }
        header("Weather on the flip clock")
        toggle("Animate changes to the icon and temperature", WeatherChange.enabled(this)) {
            WeatherChange.setEnabled(this, it)
        }
        toggle("Show the 5-day forecast (stretch the widget one row taller)", WidgetForecast.enabled(this)) {
            WidgetForecast.setEnabled(this, it)
            refresh()
        }
        text("Animated weather icon", true)
        val fx = listOf(IconFx.OFF, IconFx.AFTER_UNLOCK, IconFx.HD2_ORIGINAL, IconFx.ALWAYS)
        choices(listOf("Off", "HD2 style after unlocking", "Original HD2 animation on unlock and weather changes",
            "Always animate (uses more battery)"), fx.indexOf(IconFx.mode(this))) {
            IconFx.setMode(this, fx[it])
            refresh()
        }

        header("Dates and weather text")
        toggle("Show the Persian date when Persian Calendar is installed. Tap the date to open it.",
            prefs.getBoolean("persian_date", true)) {
            prefs.edit().putBoolean("persian_date", it).apply()
            refresh()
        }
        text("Weather bar text size", true)
        choices(listOf("Compact", "Balanced", "Large"), prefs.getInt("bar_size", 2)) {
            prefs.edit().putInt("bar_size", it).apply()
            refresh()
        }
        if (Build.VERSION.SDK_INT >= 31) {
            text("Weather icon size", true)
            choices(listOf("Small","Normal","Large","Extra large"), WidgetLook.ICON_SIZES.indexOf(WidgetLook.iconSize(this))) {
                WidgetLook.setIconSize(this, WidgetLook.ICON_SIZES[it])
                refresh()
            }
            text("Forecast icon size", true)
            choices(listOf("Small","Medium","Large"), WidgetLook.forecastIcons(this)) {
                WidgetLook.setForecastIcons(this, it)
                refresh()
            }
        } else text("Changing icon sizes requires Android 12 or later.")
        toggle("Show weather alerts in place of the flip clock date", BreezyWeather.alertsOnWidget(this)) {
            BreezyWeather.setAlertsOnWidget(this, it)
            refresh()
        }
        toggle("Tapping the date opens the calendar", BreezyWeather.dateOpensCalendar(this)) {
            BreezyWeather.setDateOpensCalendar(this, it)
            refresh()
        }
        toggle("Weather in notifications and on the lock screen", WeatherNotification.enabled(this)) {
            if (it) notifyPermission()
            WeatherNotification.setEnabled(this, it)
        }
        toggle("Warn me about rain, snow or storms within two hours", RainWarning.enabled(this)) {
            if (it) notifyPermission()
            RainWarning.setEnabled(this, it)
        }
        header("Tapping the weather")
        val modes = listOf(BreezyWeather.TAP_ANIMATION, BreezyWeather.TAP_ANIMATION_FORECAST, BreezyWeather.TAP_BREEZY)
        choices(listOf("Play the Sense weather animation", "Play the animation, then show the forecast",
            "Open Breezy Weather"), modes.indexOf(BreezyWeather.tapMode(this))) {
            BreezyWeather.setTapMode(this, modes[it])
        }
        header("Tapping the flip clock")
        choices(listOf("Open the alarm clock", "Flip the clock"), if (ClockTap.flips(this)) 1 else 0) {
            ClockTap.setFlips(this, it == 1)
            refresh()
        }
        header("Weather animation")
        choices(listOf("Sense 3 over the home screen", "HTC Weather video (full screen)"),
            if (BreezyWeather.animationVideo(this)) 1 else 0) { BreezyWeather.setAnimationVideo(this, it == 1) }
        text("Sense 3 animation size", true)
        choices(listOf("Grow from the weather icon", "Full screen"), if (WidgetLook.animFullScreen(this)) 1 else 0) {
            WidgetLook.setAnimFullScreen(this, it == 1)
        }
        toggle("Hide the flip clock icon during playback", WidgetLook.hideIcon(this)) { WidgetLook.setHideIcon(this, it) }
        toggle("Animation sound when the ringer is on", BreezyWeather.animationSound(this)) { BreezyWeather.setAnimationSound(this, it) }
        text("Tap the temperature to open Breezy Weather. Unlock animations start where you last tapped the icon.")
        header("Updates")
        text("Set Background updates in Breezy Weather. For instant updates, allow HTC Weather in Settings → External modules → Data sharing → Send Breezy Weather Location Update Notifier data.")
        header("Troubleshooting")
        restriction = text("")
        button("Unlock & battery check") { startActivity(Intent(this, DiagnosticsActivity::class.java)) }
        toggle("Debug log for bug reports", ClockLog.enabled(this)) { ClockLog.setEnabled(this, it) }
        text("Logs clock events to Android/data/$packageName/files/clock_ticks.txt. Leave this off unless diagnosing a problem.")
        header("About HTC Weather")
        text("Version 1.2  ·  Mehrshad Matinfar", true)
        text("Based on BuksaPC’s Breezy edition. For a bug report, include your phone, Android version and steps to reproduce the issue.")
        button("Report a bug on Telegram") {
            if (!open(Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/mehrshadmatinfar")))) toast("@mehrshadmatinfar")
        }
        button("Done") { finish() }
    }

    private fun bindWidget() {
        val id = intent.getIntExtra("appWidgetId", 0)
        val type = intent.getIntExtra("index", 6)
        if (id <= 0) return
        val city = Bundle().apply {
            putString("code_", "Current City")
            putBoolean("currentLocation", true)
            putInt("index", type)
            putInt("appWidgetId", id)
        }
        ClockLog.tick(this, "SETTINGS #$id type $type")
        val result = runCatching {
            WidgetUtils.updateWidgetOptions(this, city, id, type)
            WidgetUtils.getBackupIntent(Intent().putExtras(city), id, type)
        }.getOrNull() ?: Intent().putExtra("appWidgetId", id)
        setResult(RESULT_OK, result)
    }

    override fun onResume() {
        super.onResume()
        permissions()
        // A remote ContentProvider can take time to start. Keep the first draw independent of it.
        val token = ++statusRequest
        Thread({
            val state = BreezyWeather.state(applicationContext)
            runOnUiThread {
                if (token != statusRequest || isFinishing || isDestroyed) return@runOnUiThread
                status.text = when (state) {
                    BreezyWeather.State.MISSING -> "Install Breezy Weather to see local conditions."
                    BreezyWeather.State.NO_PERMISSION -> "Allow HTC Weather to read Breezy Weather."
                    BreezyWeather.State.NO_LOCATION -> "Add a location in Breezy Weather."
                    else -> {
                        val last = BreezyWeather.lastSync(this)
                        val age = if (last > 0) " · updated " + DateUtils.getRelativeTimeSpanString(last) else ""
                        "Breezy Weather · " + BreezyWeather.lastSummary(this).ifEmpty { "Connected" } + age
                    }
                }
                val ready = state == BreezyWeather.State.READY
                action.text = if (ready) "Open Breezy" else "Set up"
                action.setOnClickListener { if (!ready || !BreezyWeather.open(this)) setup() }
            }
        }, "weather-status").start()
    }

    override fun onPause() {
        statusRequest++
        if (dirty) {
            list.removeCallbacks(redraw)
            redraw.run()
        }
        super.onPause()
    }

    private fun permissions() {
        val overlay = UnlockWeather.enabled(this) && !UnlockWeather.canOverlay(this)
        val usage = (UnlockWeather.enabled(this) || FlipSound.enabled(this)) && !UnlockWeather.hasUsageAccess(this)
        allow.visibility = if (overlay || usage) View.VISIBLE else View.GONE
        allow.text = if (overlay) "Allow display over other apps" else "Allow usage access for home screen detection"
        val warning = DiagnosticsActivity.restriction(this)
        restriction.text = warning
        restriction.visibility = if (warning == null) View.GONE else View.VISIBLE
    }

    private fun allowUnlock() {
        val request = UnlockWeather.missingPermission(this, UnlockWeather.enabled(this)) ?: return
        if (!open(request) && !open(Intent(request.action))) toast("Open Android settings to grant access.")
    }

    private fun notifyPermission() {
        if (Build.VERSION.SDK_INT >= 33 && !WeatherNotification.permitted(this))
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1)
    }

    override fun onRequestPermissionsResult(code: Int, permissions: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(code, permissions, results)
        WeatherNotification.update(this)
        RainWarning.check(this)
    }

    private fun open(intent: Intent) = runCatching { startActivity(intent) }.isSuccess
    private fun setup() = startActivity(Intent(this, ClockSetupActivity::class.java))
    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()

    private fun text(label: String, bold: Boolean = false) = TextView(this).also {
        it.text = label
        it.textSize = 14f
        if (bold) it.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        it.setPadding(0, px(6), 0, px(4))
        list.addView(it)
    }

    private fun header(label: String) {
        text(label, true).apply {
            setTextColor(accent)
            setPadding(0, px(24), 0, px(6))
        }
    }

    private fun button(label: String, parent: LinearLayout = list, click: () -> Unit) =
        Button(this, null, android.R.attr.borderlessButtonStyle).also {
            it.text = label
            it.isAllCaps = false
            it.setTextColor(accent)
            it.setOnClickListener { click() }
            parent.addView(it)
        }

    private fun choices(labels: List<String>, index: Int, picked: (Int) -> Unit) {
        val group = RadioGroup(this)
        labels.forEach { label ->
            group.addView(RadioButton(this).apply {
                id = View.generateViewId()
                text = label
                textSize = 16f
                setPadding(px(8), px(10), 0, px(10))
            })
        }
        group.check(group.getChildAt(index.coerceIn(labels.indices)).id)
        group.setOnCheckedChangeListener { _, id ->
            val item = group.indexOfChild(group.findViewById<View>(id))
            if (item >= 0) picked(item)
        }
        list.addView(group)
    }

    private fun toggle(label: String, value: Boolean, changed: (Boolean) -> Unit) {
        list.addView(Switch(this).apply {
            text = label
            textSize = 16f
            isChecked = value
            setPadding(px(8), px(12), 0, px(12))
            setOnCheckedChangeListener { _, checked -> changed(checked) }
        })
    }
}
