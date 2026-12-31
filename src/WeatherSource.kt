package com.htc.widget.weatherclock.openmeteo

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import kotlin.math.abs

/** Short, bounded requests. Never forward a provider credential to another host. */
internal object Network {
    class Status(val status: Int) : Exception()
    fun read(url: String, key: String = "") = bytes(url, key).toString(Charsets.UTF_8)
    fun bytes(url: String, key: String = ""): ByteArray {
        val conn = URL(url).openConnection() as HttpsURLConnection
        try {
            conn.connectTimeout = 6500
            conn.readTimeout = 8500
            conn.instanceFollowRedirects = false
            conn.setRequestProperty("User-Agent", "HTCWeather/1.3.1 Android")
            if (key.isNotEmpty()) {
                require(conn.url.host == "dataservice.accuweather.com")
                conn.setRequestProperty("Authorization", "Bearer $key")
            }
            if (conn.responseCode !in 200..299) throw Status(conn.responseCode)
            return conn.inputStream.use {
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                while (true) {
                    val n = it.read(buf)
                    if (n < 0) break
                    require(out.size() + n <= 2_000_000)
                    out.write(buf, 0, n)
                }
                out.toByteArray()
            }
        } finally {
            conn.disconnect()
        }
    }

    fun message(e: Exception) = when ((e as? Status)?.status) {
        401, 403 -> "Access denied. Check the API key and plan."
        429 -> "Request limit reached. Try again later."
        else -> "Couldn’t load data. Check your connection and try again."
    }
}

object WeatherSource {
    val names = listOf("Automatic", "Breezy Weather", "AccuWeather", "Open-Meteo")
    const val AUTO = 0
    const val BREEZY = 1
    const val ACCU = 2
    const val OPEN = 3
    private const val ACCU_URL = "https://dataservice.accuweather.com/"
    private const val CACHE_TIME = 60 * 60_000L

    fun key(c: Context) = c.getSharedPreferences("access", 0).getString("accu", "").orEmpty()
    fun selected(c: Context) = c.prefs.getInt("provider", AUTO)
    fun provider(c: Context): Int {
        val mode = selected(c)
        if (mode != AUTO) return mode
        if (BreezyWeather.installed(c) && BreezyWeather.permitted(c)) return BREEZY
        return if (key(c).isBlank()) OPEN else ACCU
    }
    @JvmStatic fun local(c: Context) = provider(c) != BREEZY
    fun city(c: Context, mode: Int = provider(c)): JSONObject? =
        c.prefs.getString("city_$mode", null)?.let { JSONObject(it) }

    fun choose(c: Context, mode: Int, place: JSONObject? = null, cityMode: Int = mode) {
        c.prefs.edit().apply {
            putInt("provider", mode)
            if (place != null) putString("city_$cityMode", place.toString())
            remove("source_error")
            remove("last_summary")
            remove("last_sync")
            remove("no_location")
            remove("weather_cache")
            remove("attempt")
        }.apply()
        c.getSharedPreferences("openmeteo_weather", 0).edit().remove("data").apply()
        OpenMeteoBridge.requestSync(c, true)
    }

    @JvmStatic fun places(c: Context): List<BreezyWeather.Place> {
        val o = city(c) ?: return emptyList()
        return listOf(BreezyWeather.Place().apply {
            id = o.getString("id")
            name = o.getString("name")
            country = o.optString("country")
            state = o.optString("region")
            timezone = o.getString("tz")
            lat = o.getDouble("lat")
            lon = o.getDouble("lon")
            current = true
        })
    }

    fun search(query: String, mode: Int, token: String): List<JSONObject> {
        val q = Uri.encode(query.trim())
        val accu = mode == ACCU
        val cities = if (accu) JSONArray(Network.read(ACCU_URL+"locations/v1/cities/search?q=$q", token))
        else JSONObject(Network.read("https://geocoding-api.open-meteo.com/v1/search?name=$q&count=6&language=en"))
            .optJSONArray("results") ?: return emptyList()
        return List(minOf(8, cities.length())) { i ->
            val item = cities.getJSONObject(i)
            val point = if (accu) item.getJSONObject("GeoPosition") else item
            JSONObject()
                .put("name", item.getString(if (accu) "LocalizedName" else "name"))
                .put("id", item.getString(if (accu) "Key" else "id"))
                .put("country", if (accu) item.getJSONObject("Country").getString("LocalizedName") else item.optString("country"))
                .put("region", if (accu) item.optJSONObject("AdministrativeArea")?.optString("LocalizedName") else item.optString("admin1"))
                .put("lat", point.getDouble(if (accu) "Latitude" else "latitude"))
                .put("lon", point.getDouble(if (accu) "Longitude" else "longitude"))
                .put("tz", if (accu) item.getJSONObject("TimeZone").getString("Name") else item.getString("timezone"))
        }
    }

    private fun identity(c: Context) = "${provider(c)}#${city(c)?.optString("id")}"
    @JvmStatic fun cached(c: Context): JSONObject? {
        if (c.prefs.getString("cache_id", "") != identity(c)) return null
        return c.prefs.getString("weather_cache", null)?.let { JSONObject(it) }
    }

    // Only called by the sync worker, before acquiring the HTC database lock.
    @JvmStatic @Synchronized fun download(c: Context) {
        if (!local(c)) return
        val place = city(c) ?: return
        val source = identity(c)
        val now = System.currentTimeMillis()
        if (c.prefs.getString("cache_id", "") == source &&
            now-c.prefs.getLong("attempt", 0) in 0 until
            (if (c.prefs.contains("source_error")) 300_000L else CACHE_TIME)) return
        val edit = c.prefs.edit().putString("cache_id", source).putLong("attempt", now)
        try {
            val result = if (provider(c) == ACCU) accu(place.getString("id"), key(c))
                         else openMeteo(place.getDouble("lat"), place.getDouble("lon"))
            edit.putString("weather_cache", result.put("refreshTime", now).toString()).remove("source_error")
        } catch (e: Exception) {
            edit.putString("source_error", Network.message(e))
        }
        if (identity(c) == source) edit.apply()
    }

    private fun value(v: Number) = JSONObject().put("value", v)
    private fun condition(code: String, temp: Double, feels: Double = temp, rain: Int = 0) =
        JSONObject().put("weatherCode", code)
            .put("temperature", JSONObject().put("temperature", value(temp)).put("sourceFeelsLike", value(feels)))
            .put("precipitationProbability", JSONObject().put("total", value(rain)))

    private fun details(row: JSONObject, humidity: Int, speed: Double, angle: Int, miles: Double) =
        row.put("relativeHumidity", value(humidity)).put("visibility", value(miles))
            .put("wind", JSONObject().put("speed", value(speed)).put("degree", angle))

    private fun wmo(code: Int) = when (code) {
        0 -> "clear"
        1, 2 -> "partly_cloudy"
        45, 48 -> "fog"
        56, 57, 66, 67 -> "sleet"
        in 51..65, in 80..82 -> "rain"
        in 71..77, 85, 86 -> "snow"
        in 95..99 -> "thunderstorm"
        else -> "cloudy"
    }

    private fun openMeteo(lat: Double, lon: Double): JSONObject {
        val url = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&timezone=auto" +
            "&timeformat=unixtime&wind_speed_unit=mph&current=temperature_2m,apparent_temperature," +
            "relative_humidity_2m,weather_code,wind_speed_10m,wind_direction_10m" +
            "&hourly=temperature_2m,weather_code,is_day,precipitation_probability,visibility" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max&forecast_days=7"
        return fromOpen(JSONObject(Network.read(url)))
    }

    fun fromOpen(data: JSONObject): JSONObject {
        val c = data.getJSONObject("current")
        val d = data.getJSONObject("daily")
        val h = data.getJSONObject("hourly")
        val daily = JSONArray()
        for (i in 0 until d.getJSONArray("time").length()) {
            val code = wmo(d.getJSONArray("weather_code").getInt(i))
            val rain = d.getJSONArray("precipitation_probability_max").optInt(i)
            fun half(part: String) = condition(code, d.getJSONArray("temperature_2m_$part").getDouble(i), rain = rain)
            daily.put(JSONObject().put("date", d.getJSONArray("time").getLong(i)*1000)
                .put("day", half("max")).put("night", half("min")))
        }
        val hourly = JSONArray()
        val times = h.getJSONArray("time")
        val first = (0 until times.length()).minBy { abs(times.getLong(it)-c.getLong("time")) }
        for (i in maxOf(0, first-1) until minOf(first+26, times.length())) {
            hourly.put(condition(wmo(h.getJSONArray("weather_code").getInt(i)),
                h.getJSONArray("temperature_2m").getDouble(i), rain = h.getJSONArray("precipitation_probability").optInt(i))
                .put("date", times.getLong(i)*1000).put("isDaylight", h.getJSONArray("is_day").getInt(i)==1))
        }
        val current = details(condition(wmo(c.getInt("weather_code")), c.getDouble("temperature_2m"),
            c.getDouble("apparent_temperature")), c.getInt("relative_humidity_2m"),
            c.getDouble("wind_speed_10m"), c.getInt("wind_direction_10m"),
            h.getJSONArray("visibility").optDouble(first, 16093.44)/1609.344)
        return JSONObject().put("current", current).put("daily", daily).put("hourly", hourly)
    }

    private fun accuCode(icon: Int) = when (icon) {
        1, 2, 30, 33, 34 -> "clear"
        3, 4, 35, 36 -> "partly_cloudy"
        5, 37 -> "haze"
        11 -> "fog"
        in 12..14, 18, 39, 40 -> "rain"
        in 15..17, 41, 42 -> "thunderstorm"
        in 19..23, 29, 31, 43, 44 -> "snow"
        in 24..26 -> "sleet"
        32 -> "wind"
        else -> "cloudy"
    }

    private fun accu(id: String, token: String): JSONObject {
        require(token.isNotBlank())
        val loc = Uri.encode(id)
        fun get(path: String) = Network.read(ACCU_URL+path, token)
        val c = JSONArray(get("currentconditions/v1/$loc?details=true")).getJSONObject(0)
        val d = JSONObject(get("forecasts/v1/daily/5day/$loc?metric=true&details=true")).getJSONArray("DailyForecasts")
        val h = runCatching { JSONArray(get("forecasts/v1/hourly/12hour/$loc?metric=true")) }.getOrDefault(JSONArray())
        return fromAccu(c, d, h)
    }

    fun fromAccu(c: JSONObject, d: JSONArray, h: JSONArray): JSONObject {
        fun JSONObject.metric(field: String) = getJSONObject(field).getJSONObject("Metric").getDouble("Value")
        val wind = c.getJSONObject("Wind")
        val current = details(condition(accuCode(c.getInt("WeatherIcon")), c.metric("Temperature"),
            c.metric("RealFeelTemperature")), c.getInt("RelativeHumidity"), wind.metric("Speed")/1.609344,
            wind.getJSONObject("Direction").getInt("Degrees"), c.metric("Visibility")/1.609344)
        val daily = JSONArray()
        for (i in 0 until d.length()) {
            val item = d.getJSONObject(i)
            fun half(key: String, which: String): JSONObject {
                val half = item.getJSONObject(key)
                return condition(accuCode(half.getInt("Icon")),
                    item.getJSONObject("Temperature").getJSONObject(which).getDouble("Value"),
                    rain = half.optInt("PrecipitationProbability"))
            }
            daily.put(JSONObject().put("date", item.getLong("EpochDate")*1000)
                .put("day", half("Day","Maximum")).put("night", half("Night","Minimum")))
        }
        val hourly = JSONArray()
        for (i in 0 until h.length()) {
            val item = h.getJSONObject(i)
            hourly.put(condition(accuCode(item.getInt("WeatherIcon")), item.getJSONObject("Temperature").getDouble("Value"),
                rain = item.optInt("PrecipitationProbability")).put("date", item.getLong("EpochDateTime")*1000)
                .put("isDaylight", item.getBoolean("IsDaylight")))
        }
        return JSONObject().put("current", current).put("daily", daily).put("hourly", hourly)
    }
}
