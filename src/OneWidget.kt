package com.htc.widget.weatherclock.openmeteo

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.AlarmClock
import android.view.View
import android.widget.RemoteViews
import com.htc.widget.weatherclock.R
import com.htc.widget.weatherclock.util.LocalStateResources
import org.json.JSONObject
import java.util.Calendar

enum class WidgetKind(val title: String, val receiver: Class<*>) {
    ONE("HTC One", OneWidget::class.java),
    NEWS("Weather & News", NewsWidget::class.java),
    FULL("One X · Full Weather", FullWidget::class.java);

    fun component(c: Context) = ComponentName(c, receiver)
    fun ids(c: Context): IntArray = AppWidgetManager.getInstance(c)?.getAppWidgetIds(component(c)) ?: intArrayOf()
}

/** Defaults belong to the design. Placed widgets override only fields the user changed. */
class WidgetStyle(val c: Context, val kind: WidgetKind, val id: Int) {
    private val defaults = c.getSharedPreferences("default_${kind.name}",0)
    val prefs = if (id==0) defaults else c.getSharedPreferences("widget_$id",0)
    fun value(key: String, fallback: Int) = prefs.getInt(key, defaults.getInt(key, fallback))
    val m9 = value("layout", if (kind==WidgetKind.NEWS) 1 else 0)==1
    val radius = value("radius", 18)
    val feed = value("feed",0)
    val motion = value("motion", if (c.prefs.getBoolean("one_motion",true)) 1 else 0)==1
    val transition = value("transition",1)==1
    val hours = value("time",-1).takeIf { it>=0 } ?: c.prefs.getInt("hours",0)
    val units = value("units",0)
    val style = value("style",if (kind==WidgetKind.FULL) 3 else 0)
    val solid = value("color",Color.parseColor(if (kind==WidgetKind.NEWS) "#067F9D" else "#419E73"))
    val forecast = value("forecast",0)
    val layout = when (kind) {
        WidgetKind.ONE -> if (m9) R.layout.one_m9 else R.layout.specific_local_theme0_digital_rotate
        WidgetKind.NEWS -> if (m9) R.layout.news_m9 else R.layout.news_widget
        WidgetKind.FULL -> R.layout.full_widget
    }
    fun color(): Int = when (style) {
        1 -> Color.TRANSPARENT
        2 -> {
            val now = Calendar.getInstance()
            val seed = now[Calendar.YEAR]*367L + now[Calendar.DAY_OF_YEAR] + id*503L
            val hue = ((seed*137.508) % 360).toFloat()
            Color.HSVToColor(floatArrayOf(hue,.71f,.64f))
        }
        3 -> 0x660a1c30
        else -> solid
    }
}

open class OneWidget : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_DATE_CHANGED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_LOCALE_CHANGED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_BOOT_COMPLETED -> refresh(context)
            else -> super.onReceive(context, intent)
        }
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        refresh(context)
        if (this is NewsWidget && android.os.Build.VERSION.SDK_INT<31) {
            @Suppress("DEPRECATION")
            manager.notifyAppWidgetViewDataChanged(ids, R.id.list)
        }
        OpenMeteoBridge.requestSync(context)
    }

    override fun onAppWidgetOptionsChanged(ctx: Context, manager: AppWidgetManager, id: Int, options: Bundle) {
        refresh(ctx)
    }

    override fun onDeleted(c: Context, ids: IntArray) {
        ids.forEach { c.deleteSharedPreferences("widget_$it") }
    }

    override fun onRestored(c: Context, old: IntArray, ids: IntArray) {
        old.zip(ids).forEach { (from,to) ->
            val editor = c.getSharedPreferences("widget_$to",0).edit()
            c.getSharedPreferences("widget_$from",0).all.forEach { (name,value) ->
                if (value is Int) editor.putInt(name,value)
            }
            editor.apply()
        }
    }

    companion object {
        @JvmStatic fun refresh(ctx: Context) {
            val manager = AppWidgetManager.getInstance(ctx) ?: return
            val row by lazy { Forecast.read(ctx) }
            for (kind in WidgetKind.entries) for (id in kind.ids(ctx)) {
                val options = manager.getAppWidgetOptions(id)
                val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,320)
                val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT,if (kind==WidgetKind.ONE) 112 else 300)
                val style = WidgetStyle(ctx,kind,id)
                manager.updateAppWidget(id,render(style,row,width,height))
                if (kind==WidgetKind.NEWS && android.os.Build.VERSION.SDK_INT>=31)
                    Headlines.request(ctx,style.feed)
            }
        }

        // Let TextClock own the actual time even if Android suspends the application.
        // On the existing TIME_TICK, animate only the clock child, preserving the feed position.
        @JvmStatic fun minute(ctx: Context) {
            val manager = AppWidgetManager.getInstance(ctx) ?: return
            for (kind in listOf(WidgetKind.ONE,WidgetKind.NEWS)) for (id in kind.ids(ctx)) {
                val s = WidgetStyle(ctx,kind,id)
                if (s.transition) {
                    val delta = RemoteViews(ctx.packageName,s.layout)
                    delta.setDisplayedChild(R.id.clock_area,0)
                    manager.partiallyUpdateAppWidget(id,delta)
                }
            }
        }

        fun render(s: WidgetStyle, row: JSONObject?, width: Int, height: Int, preview: Boolean = false): RemoteViews {
            val c = s.c
            val f = Forecast(c,row,when (s.units) {1->true; 2->false; else->TemperatureUnit.isCelsius(c)})
            val v = RemoteViews(c.packageName,if (preview && s.kind==WidgetKind.NEWS) { if(s.m9) R.layout.one_m9 else R.layout.specific_local_theme0_digital_rotate } else s.layout)
            val dashboard = Intent(c,LauncherActivity::class.java)
            val config = Intent(c,LauncherActivity::class.java).putExtra("edit",s.id)
            val demo = s.id==0
            val full = s.kind==WidgetKind.FULL
            val header = when (s.kind) { WidgetKind.NEWS->102; WidgetKind.FULL->height*66/100; else->height }
            val color = s.color()
            v.setImageViewBitmap(R.id.background_panel,Backdrops.panel(c,color,s.radius,width,header,
                if (s.style==3) f.backdrop else null))
            v.setOnClickPendingIntent(R.id.background_panel,c.tap(8210,dashboard))
            v.setTextViewText(R.id.city_name, f.city)
            v.setOnClickPendingIntent(R.id.city_name,c.tap(90000+s.id,if(row==null) dashboard else config))
            v.setTextViewText(R.id.temperature,f.temp+if (full && row!=null) f.unit else "")
            v.setOnClickPendingIntent(R.id.temperature,c.tap(8204,dashboard))
            WeatherBarStyle.date(c,v)
            if (s.value("alt",1)==0) v.setViewVisibility(R.id.week_date_right,View.GONE)
            v.setOnClickPendingIntent(R.id.week_date,if (BreezyWeather.dateOpensCalendar(c))
                c.tap(8202, ClockPrefs.tap(c,0)) else null)
            val anim = if (row==null) dashboard else WeatherAnim.getIntent(c,
                Intent(c,ClockSetupActivity::class.java), f.code, f.code<33)
            v.setOnClickPendingIntent(R.id.weather_block,c.tap(8205,anim))
            v.setContentDescription(R.id.weather_block,"${f.city}, ${f.sky.description}, ${f.temp}")
            val dark = s.style==0 && Color.luminance(color)>.46f
            val ink = if (dark) 0xff162738.toInt() else Color.WHITE
            OneIcon.bind(v,f.sky,s.motion,ink)
            for (id in intArrayOf(R.id.city_name,R.id.temperature,R.id.week_date,R.id.week_date_right))
                v.setTextColor(id,ink)
            if (full) {
                v.setTextColor(R.id.high_temperature,ink)
                v.setTextColor(R.id.condition_text,ink)
                v.setTextViewText(R.id.high_temperature,if (row==null) "" else f.range)
                v.setTextViewText(R.id.condition_text,f.sky.description)
                v.removeAllViews(R.id.forecast_row)
                val hours = s.forecast==1
                val points = f.points(hours,4)
                for (p in points) {
                    val day = RemoteViews(c.packageName,R.layout.forecast_day)
                    day.setTextViewText(R.id.day,p.label)
                    day.setTextViewText(R.id.text,p.degrees)
                    day.setImageViewResource(R.id.icon,LocalStateResources.getConditionResourceId_Color(p.code))
                    v.addView(R.id.forecast_row,day)
                }
                if (points.isEmpty()) {
                    val info = RemoteViews(c.packageName,R.layout.forecast_day)
                    info.setTextViewText(R.id.day, if (row==null) "Choose a city" else "Forecast unavailable")
                    info.setTextViewText(R.id.text,"Open HTC Weather")
                    v.addView(R.id.forecast_row,info)
                }
                v.setOnClickPendingIntent(R.id.forecast_row,c.tap(8210,dashboard))
            } else {
                val alarm = Intent(AlarmClock.ACTION_SHOW_ALARMS)
                v.setOnClickPendingIntent(R.id.clock_area,c.tap(8201,
                    if (alarm.resolveActivity(c.packageManager)!=null) alarm else dashboard))
                val clocks = intArrayOf(R.id.time,R.id.digital_clock_left,R.id.digital_clock_right,
                    R.id.digital_am_pm,R.id.location_text)
                clocks.forEachIndexed { index,id ->
                    v.setTextColor(id,ink)
                    v.setViewVisibility(id,if (index==s.hours || index==s.hours+3) View.VISIBLE else View.GONE)
                    if (index<3) v.setViewPadding(id,0,0,if (s.hours==2) 0 else (18*c.resources.displayMetrics.density).toInt(),0)
                }
                if (s.kind==WidgetKind.NEWS && !demo && !preview) Headlines.bind(c,v,s.id,s.feed)
            }
            return v
        }
    }
}

class NewsWidget : OneWidget()
class FullWidget : OneWidget()
