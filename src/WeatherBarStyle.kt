package com.htc.widget.weatherclock.openmeteo

import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.icu.util.Calendar
import android.icu.util.ULocale
import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.htc.widget.weatherclock.R

class LauncherActivity : Activity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        // Do not pass arbitrary widget IDs from the exported launcher to the setup activity.
        startActivity(Intent(this, WeatherSettingsActivity::class.java))
        finish()
    }
}

internal val Context.prefs get() = getSharedPreferences("breezy", Context.MODE_PRIVATE)
internal fun Context.tap(request: Int, intent: Intent): PendingIntent =
    PendingIntent.getActivity(this, request, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

object WeatherBarStyle {
    private const val CALENDAR = "com.byagowi.persiancalendar"
    private val months = listOf("Farvardin", "Ordibehesht", "Khordad", "Tir", "Mordad", "Shahrivar",
        "Mehr", "Aban", "Azar", "Dey", "Bahman", "Esfand")

    fun date(ctx: Context, views: RemoteViews): Boolean {
        val launch = if (ctx.prefs.getBoolean("persian_date", true))
            ctx.packageManager.getLaunchIntentForPackage(CALENDAR) else null
        val id = R.id.week_date_right
        views.setViewVisibility(id, if (launch == null) View.GONE else View.VISIBLE)
        if (launch == null) return false
        val today = Calendar.getInstance(ULocale("en_US@calendar=persian"))
        views.setTextViewText(id, "${today[Calendar.DAY_OF_MONTH]} ${months[today[Calendar.MONTH]]}")
        views.setOnClickPendingIntent(id, ctx.tap(8101, launch))
        return true
    }

    @JvmStatic fun apply(ctx: Context, views: RemoteViews) {
        val showDate = date(ctx, views)
        val factor = when (ctx.prefs.getInt("bar_size", 2)) {
            0 -> 0.78f
            1 -> 0.90f
            else -> 1f
        }
        val height = ctx.resources.getDimension(R.dimen.weatherclock_base_height) /
            ctx.resources.displayMetrics.density - 5f
        fun size(id: Int, proportion: Float) {
            views.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_DIP, height * factor * proportion)
        }
        size(R.id.week_date, .21f)
        size(R.id.week_date_right, .21f)
        size(R.id.city_name, .275f)
        size(R.id.condition_text, .275f)
        val temp = if (showDate) .36f else .49f
        size(R.id.temperature, temp)
        size(R.id.split_action_bar, temp)
        size(R.id.temperature_degree, temp * .65f)
        size(R.id.high_temperature, .21f)
    }
}
