package com.htc.widget.weatherclock.openmeteo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import android.widget.RemoteViews
import com.htc.widget.weatherclock.R
import com.htc.widget.weatherclock.util.LocalStateResources
import org.json.JSONObject
import java.util.Calendar

/** Inflate the actual widget, including the HTC digit assets, at its native size. */
object FlipPreview {
    fun views(c: Context, row: JSONObject, hour: Int, minute: Int): RemoteViews {
        val rv=RemoteViews(c.packageName,FlipStyle.layout4x2(c))
        val is24=ClockPrefs.is24HourFormat(c)
        FlipAnimV3.base(rv,c.resources,c.packageName,if (is24) hour else (hour+11)%12+1,minute)
        rv.setViewVisibility(R.id.digital_am_pm,if (is24) View.GONE else View.VISIBLE)
        if (!is24) {
            val label=if (hour<12) "clock_weather_am" else "clock_weather_pm"
            val id=c.resources.getIdentifier(label,"drawable",c.packageName)
            rv.setImageViewResource(R.id.digital_am_pm,FlipStyle.digit(c,id))
        }
        val f=Forecast(c,row)
        rv.setTextViewText(R.id.city_name,f.city)
        rv.setTextViewText(R.id.condition_text,if (f.code==3) "Partly Sunny" else f.sky.description)
        rv.setTextViewText(R.id.temperature,f.temp.removeSuffix("°"))
        rv.setTextViewText(R.id.temperature_degree,"°"+f.unit)
        rv.setTextViewText(R.id.high_temperature,f.degrees("highTemp")+" / "+f.degrees("lowTemp"))
        rv.setImageViewResource(R.id.sun,LocalStateResources.getConditionResourceId_Color(f.code))
        WidgetLook.apply(c,rv)
        WeatherBarStyle.apply(c,rv)
        return rv
    }

    fun render(c: Context, row: JSONObject?): Bitmap {
        val now=Calendar.getInstance()
        val weather=row ?: JSONObject("""{"curLocName":"Tehran","curConditionId":3,"curTempC":8,
            "highTempC":9,"lowTempC":1,"curTempF":46,"highTempF":48,"lowTempF":34}""")
        val rv=views(c,weather,now.get(Calendar.HOUR_OF_DAY),now.get(Calendar.MINUTE))
        val widget=rv.apply(c,FrameLayout(c))
        fun px(name: String)=c.resources.getDimensionPixelSize(c.resources.getIdentifier(name,"dimen",c.packageName))
        val width=px("weatherclock_digitalclock_width")
        val height=px("weatherclock_base_margin_top")+px("weatherclock_base_height")
        fun exact(n: Int)=View.MeasureSpec.makeMeasureSpec(n,View.MeasureSpec.EXACTLY)
        widget.measure(exact(width),exact(height))
        widget.layout(0,0,width,height)
        return Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888).also { widget.draw(Canvas(it)) }
    }
}
