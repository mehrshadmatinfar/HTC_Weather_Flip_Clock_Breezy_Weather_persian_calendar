package com.htc.widget.weatherclock.openmeteo

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import com.htc.widget.weatherclock.util.WidgetUtils
import org.json.JSONObject

/** The five other HTC providers have separate defaults and separate placed copies. */
enum class ClockMenu(val type: Int,val title: String,val cells: String,val provider: String,val preview: String) {
    WEATHER(5,"Weather","2 × 1","Weather","preview_weather_xsmall"),
    COMPACT(9,"Weather Clock","3 × 2","WeatherClock3x2","preview_clock_flushright"),
    DIGITAL(1,"Digital Clock","2 × 1","ClockDigital","preview_clock_digital_xsmall"),
    TRAVEL(2,"Travel Clock","4 × 2","ClockDual","preview_clock_dual_half"),
    ANALOG(4,"Analog Clock","1 × 1","ClockResize","preview_clock_analog_a");

    fun component(c: Context)=ComponentName(c.packageName,c.packageName+"."+provider)
    fun ids(c: Context)=AppWidgetManager.getInstance(c).getAppWidgetIds(component(c)) ?: intArrayOf()
    fun prefs(c: Context,id: Int)=c.getSharedPreferences("clock_${type}_$id",0)
    fun location(c: Context,id: Int,slot: Int): JSONObject? {
        val key="location$slot"
        val choice=prefs(c,id).getString(key,prefs(c,0).getString(key,"")).orEmpty()
        if (choice.isEmpty()) return null
        return runCatching { JSONObject(choice) }.getOrNull()
    }

    /** Use the city bundle expected by WidgetService. The travel clock has two sides. */
    fun options(c: Context,id: Int)=Bundle().apply {
        putInt(AppWidgetManager.EXTRA_APPWIDGET_ID,id)
        putInt("index",type)
        for (slot in 0..(if (this@ClockMenu==TRAVEL) 1 else 0)) {
            val suffix=if (slot==0) "_" else "2_"
            val city=location(c,id,slot)
            if (slot==0) putBoolean("currentLocation",city==null)
            if (city==null) {
                putString("code$suffix","Current City")
                continue
            }
            val lat=OpenMeteoBridge.formatCoord(city.getDouble("lat"))
            val lon=OpenMeteoBridge.formatCoord(city.getDouble("lon"))
            putString("code$suffix","$lat,$lon")
            putString("name$suffix",city.optString("name"))
            putString("timezone$suffix",city.optString("tz"))
            putString("country$suffix",city.optString("country"))
            putString("state$suffix",city.optString("region"))
            putString("latitude$suffix",lat)
            putString("longitude$suffix",lon)
            putString("app$suffix","com.htc.elroy.Weather")
        }
        if (this@ClockMenu==TRAVEL) putBoolean("travel_mode",false)
    }

    fun bind(c: Context,id: Int): Intent {
        val data=options(c,id)
        WidgetUtils.updateWidgetOptions(c,data,id,type)
        return runCatching { WidgetUtils.getBackupIntent(Intent().putExtras(data),id,type) }
            .getOrNull() ?: Intent().putExtras(data)
    }

    fun update(c: Context,id: Int) {
        ids(c).filter { id==0 || it==id }.forEach { bind(c,it) }
        OpenMeteoBridge.refreshWidgets(c)
    }

    fun pin(c: Context): Boolean {
        if (Build.VERSION.SDK_INT<26) return false
        val mgr=AppWidgetManager.getInstance(c)
        if (!mgr.isRequestPinAppWidgetSupported) return false
        val callback=Intent(c,ClockPinned::class.java).putExtra("type",type)
        val flags=PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT>=31) PendingIntent.FLAG_MUTABLE else 0)
        return mgr.requestPinAppWidget(component(c),null,PendingIntent.getBroadcast(c,type,callback,flags))
    }
}

class ClockPinned : BroadcastReceiver() {
    override fun onReceive(c: Context,intent: Intent) {
        val id=intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,0)
        val menu=ClockMenu.entries.firstOrNull { it.type==intent.getIntExtra("type",-1) } ?: return
        if (id<=0 || AppWidgetManager.getInstance(c).getAppWidgetInfo(id)?.provider!=menu.component(c)) return
        menu.bind(c,id)
        OpenMeteoBridge.refreshWidgets(c)
    }
}
