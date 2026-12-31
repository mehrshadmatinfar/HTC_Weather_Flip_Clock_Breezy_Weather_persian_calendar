package com.htc.widget.weatherclock.openmeteo

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.view.View
import android.widget.RemoteViews
import com.htc.widget.weatherclock.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Original white line artwork. One cached cycle costs at most 12 × 112² × 4 bytes. */
internal object OneIcon {
    enum class Sky(val description: String) {
        SUN("Sunny"), MOON("Clear night"), PARTIAL("Partly cloudy"), NIGHT("Partly cloudy night"),
        CLOUD("Cloudy"), RAIN("Rain"), SNOW("Snow"), ICE("Sleet or hail"), STORM("Thunderstorm"),
        MIST("Fog or haze"), WIND("Windy"), EMPTY("Waiting for weather")
    }

    fun condition(code: Int, day: Boolean): Sky = when (code) {
        0 -> Sky.EMPTY
        1, 2, 30, 33, 34 -> if (day) Sky.SUN else Sky.MOON
        3, 4, 35, 36 -> if (day) Sky.PARTIAL else Sky.NIGHT
        5, 11, 37 -> Sky.MIST
        in 12..14, 18, 39, 40 -> Sky.RAIN
        in 15..17, 41, 42 -> Sky.STORM
        in 19..23, 29, 31, 43, 44 -> Sky.SNOW
        in 24..26 -> Sky.ICE
        32 -> Sky.WIND
        else -> Sky.CLOUD
    }

    // Local child IDs in the M8 layout. The original forecast lives in a separate RemoteViews tree.
    private val frames = intArrayOf(R.id.fc_day_0, R.id.fc_icon_0, R.id.fc_temp_0,
        R.id.fc_day_1, R.id.fc_icon_1, R.id.fc_temp_1, R.id.fc_day_2, R.id.fc_icon_2,
        R.id.fc_temp_2, R.id.fc_day_3, R.id.fc_icon_3, R.id.fc_temp_3)
    private var previous: Sky? = null
    private var lastColor = Color.WHITE
    private var cycle = emptyList<Bitmap>()

    @Synchronized fun bind(views: RemoteViews, sky: Sky, motion: Boolean, ink: Int) {
        val animate = motion && sky != Sky.EMPTY
        val count = if (animate) frames.size else 1
        if (previous != sky || cycle.size != count || lastColor != ink) {
            cycle = List(count) { draw(sky, it.toFloat()/count, ink) }
            previous = sky
            lastColor = ink
        }
        views.setViewVisibility(R.id.icon_group, if (animate) View.VISIBLE else View.GONE)
        views.setViewVisibility(R.id.icon, if (animate) View.GONE else View.VISIBLE)
        if (animate) cycle.forEachIndexed { index, bmp -> views.setImageViewBitmap(frames[index], bmp) }
        else views.setImageViewBitmap(R.id.icon, cycle.first())
    }

    private fun draw(sky: Sky, phase: Float, ink: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(112, 112, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            style = Paint.Style.STROKE
            strokeWidth = 4f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val drift = sin(phase * 2 * PI).toFloat()
        fun line(x: Float, y: Float, u: Float, v: Float) = canvas.drawLine(x, y, u, v, pen)
        fun cloud(x: Float, y: Float, foreground: Boolean = false) {
            canvas.save()
            canvas.translate(x, y)
            if (foreground) {
                canvas.scale(.61f, .61f)
                pen.style = Paint.Style.FILL
            }
            val outline = Path().apply {
                moveTo(17f, 40f)
                cubicTo(-3f, 40f, -3f, 12f, 16f, 12f)
                cubicTo(22f, -7f, 51f, -5f, 54f, 16f)
                cubicTo(73f, 13f, 75f, 40f, 57f, 40f)
                close()
            }
            if (!foreground) {
                // Occlude the sun or moon behind the moving cloud.
                pen.style = Paint.Style.FILL
                pen.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
                canvas.drawPath(outline, pen)
                pen.xfermode = null
                pen.style = Paint.Style.STROKE
            }
            canvas.drawPath(outline, pen)
            pen.style = Paint.Style.STROKE
            canvas.restore()
        }
        fun sun(partial: Boolean) {
            canvas.save()
            canvas.translate(if (partial) 68f else 56f, if (partial) 49f else 56f)
            val r = if (partial) 17f else 25f
            canvas.drawCircle(0f, 0f, r, pen)
            if (partial) canvas.clipRect(-46f, -48f, 46f, 7f)
            canvas.rotate(phase * 30f)
            repeat(12) {
                line(0f, -r-8, 0f, -r-17)
                canvas.rotate(30f)
            }
            canvas.restore()
        }
        fun moon(partial: Boolean) {
            canvas.save()
            canvas.translate(if (partial) 48f else 22f, (if (partial) 7f else 21f) + 3*drift)
            if (partial) canvas.scale(.68f,.68f)
            canvas.drawPath(Path().apply {
                moveTo(32f, 2f)
                cubicTo(14f, 32f, 44f, 56f, 67f, 43f)
                cubicTo(57f, 81f, 2f, 73f, 2f, 35f)
                quadTo(2f, 8f, 32f, 2f)
                close()
            }, pen)
            canvas.restore()
        }
        when (sky) {
            Sky.SUN -> sun(false)
            Sky.MOON -> moon(false)
            Sky.PARTIAL, Sky.NIGHT -> {
                if (sky == Sky.PARTIAL) sun(true) else moon(true)
                cloud(10f+4*drift, 47f)
                cloud(57f-3*drift, 66f, foreground = true)
            }
            Sky.CLOUD, Sky.EMPTY -> {
                cloud(16f+5*drift, 34f)
                if (sky == Sky.CLOUD) cloud(56f-3*drift, 55f, foreground = true)
                if (sky == Sky.EMPTY) line(56f,48f,56f,61f)
                if (sky == Sky.EMPTY) canvas.drawPoint(56f,67f,pen)
            }
            Sky.WIND -> repeat(3) {
                val x = 16f + 6*drift + it*4
                val y = 38f + 19*it
                val end = if (it == 1) 91f else 76f
                line(x,y,end,y)
                canvas.drawArc(end-8,y-16,end+8,y,90f,-230f,false,pen)
            }
            Sky.MIST -> {
                cloud(21f,18f)
                repeat(3) {
                    val x = 20f + (if (it == 1) -7 else 7)*drift
                    line(x,69f+10*it,x+71,69f+10*it)
                }
            }
            Sky.STORM -> {
                cloud(21f,18f)
                pen.alpha = if (phase > .33f && phase < .82f) 100 else 255
                canvas.drawPath(Path().apply {
                    moveTo(56f,62f); lineTo(43f,79f); lineTo(62f,79f); lineTo(50f,99f)
                }, pen)
            }
            Sky.SNOW, Sky.RAIN, Sky.ICE -> {
                cloud(21f,17f)
                repeat(6) {
                    val f = (phase + it * .37f) % 1
                    val x = 39f + (it%3)*19 - 9*f
                    val y = 62f + 35*f
                    pen.alpha = (255*sin(PI*f)).toInt().coerceIn(0,255)
                    when (sky) {
                        Sky.RAIN -> line(x,y,x-4,y+9)
                        Sky.SNOW -> { line(x-3,y,x+3,y); line(x,y-3,x,y+3) }
                        else -> canvas.drawCircle(x,y,2f,pen)
                    }
                }
            }
        }
        return bitmap
    }
}
