package com.htc.widget.weatherclock.openmeteo

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.htc.widget.weatherclock.R

internal val Context.prefs get() = getSharedPreferences("breezy", Context.MODE_PRIVATE)
internal fun Context.tap(request: Int, intent: Intent): PendingIntent =
    PendingIntent.getActivity(this, request, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

object WeatherBarStyle {
    fun date(ctx: Context, views: RemoteViews): Boolean {
        val alt = ClockPrefs.date(ctx, 1)
        views.setTextViewText(R.id.week_date, ClockPrefs.date(ctx, 0))
        views.setViewVisibility(R.id.week_date_right, if (alt.isBlank()) View.GONE else View.VISIBLE)
        views.setTextViewText(R.id.week_date_right, alt)
        if (BreezyWeather.dateOpensCalendar(ctx)) {
            views.setOnClickPendingIntent(R.id.week_date_right, ctx.tap(8101, ClockPrefs.tap(ctx, 1)))
        } else views.setOnClickPendingIntent(R.id.week_date_right, null)
        return alt.isNotEmpty()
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
