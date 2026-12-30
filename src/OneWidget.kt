package com.htc.widget.weatherclock.openmeteo

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.AlarmClock
import android.view.View
import android.widget.RemoteViews
import com.htc.widget.weatherclock.R

/** The launcher owns both the ticking TextClock and the ViewFlipper. No per-frame broadcasts. */
class OneWidget : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_DATE_CHANGED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_LOCALE_CHANGED, Intent.ACTION_MY_PACKAGE_REPLACED -> refresh(context)
            else -> super.onReceive(context, intent)
        }
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        refresh(context)
        OpenMeteoBridge.requestSync(context)
    }

    override fun onAppWidgetOptionsChanged(ctx: Context, manager: AppWidgetManager, id: Int, options: Bundle) {
        refresh(ctx)
    }

    companion object {
        fun component(ctx: Context) = ComponentName(ctx, OneWidget::class.java)

        @JvmStatic fun refresh(ctx: Context) {
            val manager = AppWidgetManager.getInstance(ctx) ?: return
            val ids = manager.getAppWidgetIds(component(ctx))
            if (ids.isEmpty()) return
            val views = RemoteViews(ctx.packageName, R.layout.specific_local_theme0_digital_rotate)
            val settings = Intent(ctx, WeatherSettingsActivity::class.java)
            val setup = Intent(ctx, ClockSetupActivity::class.java)
            val state = BreezyWeather.quickState(ctx)
            val row = if (state == BreezyWeather.State.READY) BreezyWeather.mainRow(ctx) else null
            val alarm = Intent(AlarmClock.ACTION_SHOW_ALARMS)
            views.setOnClickPendingIntent(R.id.clock_area, ctx.tap(8201,
                if (alarm.resolveActivity(ctx.packageManager) != null) alarm else settings))
            views.setOnClickPendingIntent(R.id.week_date, if (BreezyWeather.dateOpensCalendar(ctx))
                ctx.tap(8202, Intent().setClassName(ctx, "com.htc.widget.weatherclock.openmeteo.CalendarTapActivity")) else null)
            WeatherBarStyle.date(ctx, views)
            val city = row?.optString("curLocName") ?: when (state) {
                BreezyWeather.State.MISSING -> "Install Breezy"
                BreezyWeather.State.NO_PERMISSION -> "Allow Breezy"
                BreezyWeather.State.NO_LOCATION -> "Add location"
                else -> "Set up"
            }
            views.setTextViewText(R.id.city_name, city)
            views.setOnClickPendingIntent(R.id.city_name, ctx.tap(8203, if (row == null) setup else settings))
            val unit = if (TemperatureUnit.isCelsius(ctx)) "C" else "F"
            val t = row?.optString("curTemp$unit").orEmpty()
            val temp = if (t.isEmpty()) "" else (if (BreezyWeather.feelsLike(ctx)) "≈" else "") + "$t°"
            views.setTextViewText(R.id.temperature, temp)
            views.setViewVisibility(R.id.temperature, if (temp.isEmpty()) View.GONE else View.VISIBLE)
            views.setOnClickPendingIntent(R.id.temperature, ctx.tap(8204,
                ctx.packageManager.getLaunchIntentForPackage(BreezyWeather.PKG) ?: setup))

            val code = row?.optInt("curConditionId", 0) ?: 0
            val day = BreezyWeather.isDay(code < 33)
            val normalized = if (day) WeatherAnim.toDay(code) else WeatherAnim.toNight(code)
            val weather = if (row == null) setup else WeatherAnim.getIntent(ctx, setup, code, day)
            views.setOnClickPendingIntent(R.id.weather_block, ctx.tap(8205, weather))
            val icon = OneIcon.condition(normalized, day)
            views.setContentDescription(R.id.weather_block, if (row == null) city else "$city, ${icon.description}, $temp$unit")
            OneIcon.bind(views, icon, ctx.prefs.getBoolean("one_motion", true))
            manager.updateAppWidget(ids, views)
        }
    }
}
