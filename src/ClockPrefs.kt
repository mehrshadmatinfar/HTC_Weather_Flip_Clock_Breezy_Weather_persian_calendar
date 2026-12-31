package com.htc.widget.weatherclock.openmeteo

import android.content.Context
import android.content.Intent
import android.icu.text.SimpleDateFormat
import android.icu.util.ULocale
import android.text.format.DateFormat
import java.util.Date
import java.util.Locale

object ClockPrefs {
    val calendars = linkedMapOf("gregorian" to "Gregorian", "persian" to "Persian", "chinese" to "Chinese",
        "islamic-civil" to "Islamic civil", "islamic-umalqura" to "Umm al-Qura", "hebrew" to "Hebrew",
        "indian" to "Indian", "buddhist" to "Buddhist", "japanese" to "Japanese", "coptic" to "Coptic")
    val patterns = listOf("EEE, MMM d", "EEEE, MMMM d", "d MMMM", "d MMM", "MMM d", "MM/dd",
        "dd/MM/yyyy", "yyyy-MM-dd", "EEEE", "EEE", "MMMM", "MMM", "MM", "d")
    val hours = listOf("System default", "12-hour", "24-hour")
    const val PERSIAN_APP = "com.byagowi.persiancalendar"

    @JvmStatic fun is24HourFormat(ctx: Context): Boolean = when (ctx.prefs.getInt("hours", 0)) {
        1 -> false
        2 -> true
        else -> DateFormat.is24HourFormat(ctx)
    }

    fun calendar(c: Context, slot: Int) = c.prefs.getString("calendar$slot", if (slot==0) "gregorian"
        else if (c.prefs.getBoolean("persian_date", false)) "persian" else "off")!!
    fun pattern(c: Context, slot: Int) = c.prefs.getString("pattern$slot", if (slot==0) patterns.first() else "d MMMM")!!
    fun format(cal: String, pattern: String, millis: Long = System.currentTimeMillis()): String {
        if (cal == "off") return ""
        val locale = ULocale("en_US@calendar=$cal")
        return SimpleDateFormat(pattern, locale).format(Date(millis))
    }
    fun date(c: Context, slot: Int, at: Long = System.currentTimeMillis()): String {
        val formatted = format(calendar(c, slot), pattern(c, slot), at)
        return if (c.prefs.getBoolean("upper$slot", false)) formatted.uppercase(Locale.US) else formatted
    }
    fun tap(c: Context, slot: Int): Intent {
        if (calendar(c,slot)=="persian" && c.prefs.getBoolean("persian_link", true)) {
            c.packageManager.getLaunchIntentForPackage(PERSIAN_APP)?.let { return it }
        }
        return Intent().setClassName(c, "com.htc.widget.weatherclock.openmeteo.CalendarTapActivity")
    }
}
