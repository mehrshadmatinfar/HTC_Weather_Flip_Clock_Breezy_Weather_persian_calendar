package com.htc.widget.weatherclock.openmeteo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

internal class Forecast(val ctx: Context, val row: JSONObject?, val metric: Boolean = TemperatureUnit.isCelsius(ctx)) {
    val unit = if (metric) "C" else "F"
    val code = row?.optInt("curConditionId") ?: 0
    val sky = OneIcon.condition(code, code < 33)
    val backdrop = NotificationCard.backdrop(code.takeIf { it>0 } ?: 3, code < 33)
    val city = row?.optString("curLocName").orEmpty().ifEmpty { "Set up weather" }
    fun degrees(key: String) = row?.optString(key+unit)?.takeIf { it.isNotBlank() }?.let { "$it°" } ?: "–"
    val temp = if (row==null) "" else (if (BreezyWeather.feelsLike(ctx)) "≈" else "") + degrees("curTemp")
    val actual = if (row?.has("actual$unit")==true) degrees("actual") else degrees("curTemp")
    val range = "H ${degrees("highTemp")}    L ${degrees("lowTemp")}"
    val zone: TimeZone = row?.optString("curLocTimezoneId")?.let { TimeZone.getTimeZone(it) } ?: TimeZone.getDefault()
    fun field(key: String, i: Int=0) = row?.optString(key)?.split(';')?.getOrNull(i).orEmpty()
    fun time(epoch: Long, pattern: String) = SimpleDateFormat(pattern, Locale.US).apply { timeZone = zone }.format(Date(epoch))
    fun hour(epoch: Long) = time(epoch, if (ClockPrefs.is24HourFormat(ctx)) "HH:mm" else "h a")
    data class Point(val label: String, val degrees: String, val code: Int, val rain: String)
    fun points(byHour: Boolean, limit: Int): List<Point> {
        val prefix = if (byHour) "hour" else "fst"
        val epochs = row?.optString(if (byHour) "hourEpochDateTime" else "fstEpochDate") ?: return emptyList()
        val now = System.currentTimeMillis()
        val today = time(now,"yyyyMMdd")
        return epochs.split(';').mapIndexedNotNull { i, part ->
            val t = (part.toLongOrNull() ?: return@mapIndexedNotNull null)*1000
            if (if (byHour) t < now - 3600000 else time(t, "yyyyMMdd") <= today) return@mapIndexedNotNull null
            val degrees = if (byHour) field("hourTemp$unit",i)+"°" else
                field("fstHighTemp$unit",i)+"° / "+field("fstLowTemp$unit",i)+"°"
            Point(if (byHour) hour(t) else time(t,"EEE"), degrees,
                field(prefix+"ConditionId",i).toIntOrNull() ?: 0, field(prefix+"Precip",i)+"%")
        }.take(limit)
    }
    companion object {
        fun read(ctx: Context): JSONObject? = if (BreezyWeather.quickState(ctx) == BreezyWeather.State.READY)
            BreezyWeather.mainRow(ctx)?.takeIf { it.optInt("provider",1) == WeatherSource.provider(ctx) } else null
    }
}

/** Draw the rounded mask into one small bitmap. No launcher-specific clipping APIs required. */
internal object Backdrops {
    fun image(c: Context, name: String, sample: Int = 2): Bitmap? = runCatching {
        c.assets.open("notif_bg/$name.webp").use {
            BitmapFactory.decodeStream(it,null,BitmapFactory.Options().apply { inSampleSize=sample })
        }
    }.getOrNull()

    fun panel(c: Context, color: Int, radius: Int, width: Int, height: Int, scene: String?): Bitmap {
        val w = 360f
        val h = (w*height/width.coerceAtLeast(1)).coerceIn(64f,340f)
        val r = radius*w/width.coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(w.toInt(),h.toInt(),Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val pen = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        scene?.let { image(c,it,4) }?.let { photo ->
            val s = maxOf(w/photo.width,h/photo.height)
            pen.shader = BitmapShader(photo,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP).apply {
                setLocalMatrix(Matrix().apply {
                    setScale(s,s)
                    postTranslate((w-photo.width*s)/2,(h-photo.height*s)/2)
                })
            }
            canvas.drawRoundRect(0f,0f,w,h,r,r,pen)
            pen.shader = null
        }
        pen.color = color
        canvas.drawRoundRect(0f,0f,w,h,r,r,pen)
        return bitmap
    }
}
