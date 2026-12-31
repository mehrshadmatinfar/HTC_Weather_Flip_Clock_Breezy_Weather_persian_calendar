package com.htc.widget.weatherclock.openmeteo

import android.app.Activity
import android.app.AlertDialog
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.text.format.DateUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import com.htc.widget.weatherclock.util.LocalStateResources
import org.json.JSONObject
import android.window.OnBackInvokedDispatcher
import java.util.Locale
import kotlin.math.roundToInt

private const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
private const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
private val ink = 0xff172d39.toInt()
private val muted = 0xff526876.toInt()
private val accent = 0xff007769.toInt()
private val paper = 0xffeff4f5.toInt()

/** Entry point and navigation. Only IDs returned by the widget host can be edited. */
class LauncherActivity : Activity(), SharedPreferences.OnSharedPreferenceChangeListener {
    private var page = 0
    private var tab = 0
    private var clock=ClockMenu.WEATHER
    private var clockId=0
    private var editing: Pair<WidgetKind,Int>? = null
    private lateinit var root: LinearLayout
    private lateinit var section: LinearLayout
    private lateinit var body: LinearLayout
    private var sky: SkyView? = null
    private var offset = 0
    private var refreshText: TextView? = null
    private val weatherStore by lazy { getSharedPreferences("openmeteo_weather",0) }
    private val ticker = object : Runnable {
        override fun run() {
            if (page == 0) {
                val last=Forecast.read(this@LauncherActivity)?.optLong("lastUpdate") ?: 0L
                val now=System.currentTimeMillis()
                if (last>0 && now-last>=60000L)
                    refreshText?.text=WeatherSource.names[WeatherSource.provider(this@LauncherActivity)]+"  ·  "+
                        DateUtils.getRelativeTimeSpanString(last,now,60000L)
                if (last>0 && now-last>=3600000L) OpenMeteoBridge.requestSync(applicationContext)
            }
            root.postDelayed(this,60000)
        }
    }
    private val update = Runnable { if (page==0 && !isFinishing && !isDestroyed) draw() }

    private fun dp(n: Int) = if (n<0) n else (n*resources.displayMetrics.density).roundToInt()
    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    private fun row() = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; isBaselineAligned = false }
    private fun LinearLayout.put(view: View, w: Int=MATCH, h: Int=WRAP, weight: Float=0f, top: Int=0) {
        addView(view, LinearLayout.LayoutParams(dp(w),dp(h),weight).apply { topMargin=dp(top) })
    }
    private fun View.pad(x: Int, y: Int) = setPadding(dp(x),dp(y),dp(x),dp(y))
    private fun rounded(color: Int, radius: Int=16) = GradientDrawable().apply {
        cornerRadius = dp(radius).toFloat()
        setColor(color)
    }
    private fun label(s: String, size: Int=15, color: Int=ink, bold: Boolean=false) =
        TextView(this).apply {
            text=s
            textSize=size.toFloat()
            setTextColor(color)
            typeface = Typeface.create(if (bold) "sans-serif-medium" else "sans-serif", Typeface.NORMAL)
            gravity=Gravity.CENTER_VERTICAL
        }

    private fun action(s: String, solid: Boolean=false, run: ()->Unit) =
        label(s,14,if (solid) Color.WHITE else accent,true).apply {
            gravity=Gravity.CENTER
            background=rounded(if (solid) accent else 0xffe6f4f0.toInt(),12)
            pad(12,10)
            minHeight=dp(45)
            setOnClickListener { run() }
        }

    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved)
        if (Build.VERSION.SDK_INT>=33) {
            onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT) { back() }
        }
        root=column().apply { fitsSystemWindows=true; setBackgroundColor(paper) }
        setContentView(root)
        page=saved?.getInt("page") ?: if (intent.getBooleanExtra("flip",false)) 3 else 0
        tab=saved?.getInt("tab") ?: 0
        val clockType=saved?.getInt("clock") ?: intent.getIntExtra("clock",0)
        ClockMenu.entries.firstOrNull { it.type==clockType }?.let {
            clock=it
            val wanted=saved?.getInt("clockId") ?: intent.getIntExtra("clockId",0)
            clockId=if (wanted in it.ids(this)) wanted else 0
            if (saved==null) page=4
        }
        val id=saved?.getInt("id",-1) ?: intent.getIntExtra("edit",-1)
        val kind=WidgetKind.entries.firstOrNull {
            if (id==0) saved?.getString("kind")==it.name else id>0 && id in it.ids(this)
        }
        if (kind!=null) { editing=kind to id; page=1 }
        OpenMeteoBridge.requestSync(applicationContext)
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putInt("page",page)
        out.putInt("tab",tab)
        out.putInt("clock",clock.type)
        out.putInt("clockId",clockId)
        editing?.let { out.putString("kind",it.first.name); out.putInt("id",it.second) }
    }

    override fun onResume() {
        super.onResume()
        root.postDelayed(ticker,60000)
        weatherStore.registerOnSharedPreferenceChangeListener(this)
        prefs.registerOnSharedPreferenceChangeListener(this)
        draw()
    }

    override fun onPause() {
        prefs.unregisterOnSharedPreferenceChangeListener(this)
        root.removeCallbacks(ticker)
        weatherStore.unregisterOnSharedPreferenceChangeListener(this)
        root.removeCallbacks(update)
        sky?.release()
        super.onPause()
    }

    override fun onSharedPreferenceChanged(shared: SharedPreferences?, key: String?) {
        if (key in listOf("data","source_error","last_sync","no_location")) {
            root.removeCallbacks(update)
            root.postDelayed(update,120)
        }
    }

    @Deprecated("Compatibility with older Android versions")
    override fun onBackPressed() = back()

    private fun back() {
        if (editing!=null || page==3 || page==4) navigate(1) else if (page!=0) navigate(0) else finish()
    }

    private fun navigate(p: Int, target: Pair<WidgetKind,Int>?=null) {
        page=p
        offset=0
        editing=target
        draw()
    }

    private fun draw() {
        sky?.release()
        sky=null
        root.removeAllViews()
        refreshText=null
        val scroll=ScrollView(this).apply { isFillViewport=true; isVerticalScrollBarEnabled=false }
        body=column()
        scroll.addView(body)
        root.put(scroll,MATCH,0,1f)
        if (page==0) weather() else {
            body.pad(16,16)
            when (page) {
                2 -> settings()
                3 -> flipEditor()
                4 -> clockMenu(clock,clockId)
                else -> editing?.let { editor(it.first,it.second) } ?: widgets()
            }
        }
        val nav=row().apply { setBackgroundColor(Color.WHITE) }
        listOf("Weather","Widgets","Settings").forEachIndexed { index,title ->
            val selected = index==page || (index==1 && page in 3..4)
            val color = if (selected) accent else muted
            val cell=column().apply {
                gravity=Gravity.CENTER
                if (selected) background=rounded(0xffe9f6f1.toInt(),18)
                put(NavIcon(this@LauncherActivity,index,color),24,24)
                put(label(title,12,color,true),WRAP)
                setOnClickListener { navigate(index) }
            }
            nav.put(cell,0,52,1f)
        }
        nav.pad(10,6)
        root.put(nav)
        val pos=offset
        scroll.post { scroll.scrollTo(0,pos) }
        scroll.setOnScrollChangeListener { _,_,y,_,_ -> if (scroll.parent!=null) offset=y }
    }

    private fun weather() {
        val forecast=Forecast(this,Forecast.read(this))
        val data=forecast.row
        val frame=FrameLayout(this)
        frame.setBackgroundColor(0xff315976.toInt())
        frame.addView(ImageView(this).apply {
            scaleType=ImageView.ScaleType.CENTER_CROP
            setImageBitmap(Backdrops.image(context,forecast.backdrop))
        })
        if (prefs.getBoolean("sky_motion",true)) {
            sky=SkyView(this,forecast.backdrop)
            frame.addView(sky)
        }
        val hero=column().apply {
            background=GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0x750f2535,0x33172a3a,0xb40a1f31.toInt()))
            pad(21,19)
        }
        frame.addView(hero)
        body.put(frame,MATCH,0,1f)
        frame.minimumHeight=dp(if (data==null) 345 else 326)
        val bar=row()
        val source=WeatherSource.provider(this)
        val place=WeatherSource.city(this)?.optString("name")
        val city=data?.optString("curLocName") ?: place ?: "HTC Weather"
        bar.put(label("$city  ⌄",22,Color.WHITE,true).apply {
            setOnClickListener { if (source==WeatherSource.BREEZY) navigate(2) else search(source) }
        },0,WRAP,1f)
        val refresh=label("↻",30,Color.WHITE).apply {
            contentDescription="Refresh weather"
            gravity=Gravity.CENTER
            setOnClickListener {
                prefs.edit().remove("attempt").apply()
                refreshText?.text="Updating…"
                OpenMeteoBridge.requestSync(applicationContext,true)
                postDelayed({ if (page==0 && !isDestroyed) draw() },12000)
            }
        }
        bar.put(refresh,46,46)
        hero.put(bar)
        val dates=listOf(ClockPrefs.date(this,0),ClockPrefs.date(this,1)).filter { it.isNotBlank() }.joinToString("   ·   ")
        hero.put(label(dates,14,Color.WHITE).apply { setOnClickListener { navigate(2) } })
        hero.put(View(this),1,0,1f)
        val error=prefs.getString("source_error",null)
        if (data==null) {
            val awaiting = source!=WeatherSource.BREEZY && place!=null
            hero.put(label(if (awaiting) "Weather for $city" else "Your local forecast",29,Color.WHITE,true))
            hero.put(label(error ?: when {
                awaiting -> "Getting conditions from ${WeatherSource.names[source]}…"
                source==WeatherSource.BREEZY -> "Connect Breezy Weather or choose a built-in source."
                source==WeatherSource.ACCU && WeatherSource.key(this).isBlank() -> "Add your AccuWeather key in Settings."
                else -> "Search for a city to see the weather here and on your home screen."
            },16,Color.WHITE),top=10)
            val connect = source==WeatherSource.BREEZY || (source==WeatherSource.ACCU && WeatherSource.key(this).isBlank())
            hero.put(action(if (connect) "Weather settings" else "Choose city") {
                if (connect) navigate(2) else search(source)
            },WRAP,top=20)
            body.put(label("Weather source",14,muted,true).apply { pad(20,12) })
            body.put(action("${WeatherSource.names[source]}   ·   Change source") { navigate(2) }.apply { setBackgroundColor(Color.WHITE) })
            body.put(label("Choose Open-Meteo for weather without an account. Breezy Weather and AccuWeather are optional.",14,muted)
                .apply { pad(20,16) })
            return
        }
        val now=row()
        now.put(label(forecast.actual,84,Color.WHITE).apply {
            typeface=Typeface.create("sans-serif-thin",0)
            includeFontPadding=false
            setSingleLine()
            if (Build.VERSION.SDK_INT>=26) setAutoSizeTextTypeUniformWithConfiguration(42,94,1,2)
        },0,105,1.15f)
        val note=column().apply { gravity=Gravity.END }
        note.put(label(forecast.sky.description,17,Color.WHITE,true),WRAP)
        note.put(label(forecast.range,14,Color.WHITE),WRAP,top=5)
        now.put(note,0,WRAP,1f)
        hero.put(now)
        val nowMillis=System.currentTimeMillis()
        val age=if (nowMillis-data.optLong("lastUpdate") in 0..59999L) "Just updated" else
            DateUtils.getRelativeTimeSpanString(data.optLong("lastUpdate"),nowMillis,60000L)
        refreshText=label(WeatherSource.names[source]+"  ·  "+age,13,Color.WHITE)
        hero.put(refreshText!!,top=6)
        if (error!=null) hero.put(label(error,12,Color.WHITE),top=4)
        val tabs=row().apply { setBackgroundColor(Color.WHITE) }
        listOf("Now","Hourly","4-day").forEachIndexed { i,name ->
            val item=column()
            item.put(label(name,15,if (i==tab) accent else muted,true).apply { gravity=Gravity.CENTER },MATCH,46)
            item.put(View(this).apply { setBackgroundColor(if (i==tab) accent else paper) },MATCH,3)
            item.setOnClickListener { tab=i; draw() }
            tabs.put(item,0,WRAP,1f)
        }
        body.put(tabs)
        if (tab==0) details(forecast) else timeline(forecast)
    }

    private fun details(f: Forecast) {
        val toKm=if (f.metric) 1.609344 else 1.0
        fun distance(field: String) = ((f.field(field).toDoubleOrNull() ?: 0.0)*toKm).roundToInt().toString()
        fun sun(field: String): String {
            val raw=f.field(field).replace(Regex("^0:"),"12:")
            if (!ClockPrefs.is24HourFormat(this)) return raw
            val hour=raw.substringBefore(':').toIntOrNull() ?: return raw
            return "%02d:%s".format(Locale.US,hour%12+(if(raw.endsWith("PM")) 12 else 0),raw.substringAfter(':').take(2))
        }
        val stats=listOf("Feels like" to f.degrees("curFeelTemp"), "Humidity" to (f.field("curHumidity")+"%"),
            "Wind · "+f.field("curWinddirection") to (distance("curWindspeed")+if(f.metric) " km/h" else " mph"),
            "Visibility" to (distance("curVisibility")+if(f.metric) " km" else " mi"),
            "Sunrise" to sun("fstSunrise"),"Sunset" to sun("fstSunset"))
        val grid=column().apply { setBackgroundColor(Color.WHITE); pad(10,8) }
        for (pair in stats.chunked(3)) {
            val line=row()
            for ((key,value) in pair) {
                val cell=column().apply { gravity=Gravity.CENTER; pad(2,9) }
                cell.put(label(key,12,muted),WRAP)
                cell.put(label(value,17,ink,true),WRAP,top=3)
                line.put(cell,0,WRAP,1f)
            }
            grid.put(line)
        }
        body.put(grid)
    }

    private fun timeline(f: Forecast) {
        val hours=tab==1
        val line=row().apply { setBackgroundColor(Color.WHITE); pad(6,10) }
        val points=f.points(hours,if (hours) 24 else 4)
        if (points.isEmpty()) line.put(label("No forecast available from this source.",14,muted).apply { pad(14,32) })
        for (p in points) {
            val cell=column().apply { gravity=Gravity.CENTER }
            cell.put(label(p.label,14,ink,true),WRAP)
            cell.put(ImageView(this).apply {
                setImageResource(LocalStateResources.getConditionResourceId_Color(p.code))
                contentDescription=OneIcon.condition(p.code,p.code<33).description
            },58,58)
            cell.put(label(p.degrees,14,ink,true),WRAP)
            cell.put(label(p.rain,12,muted),WRAP,top=5)
            if (hours) line.put(cell,78) else line.put(cell,0,WRAP,1f)
        }
        body.put(if (hours) HorizontalScrollView(this).apply { addView(line); isFillViewport=true } else line)
    }

    private fun title(name: String) {
        body.put(label(name,27,ink,true).apply { pad(3,4) })
    }

    private fun group(name: String) {
        body.put(label(name,14,accent,true).apply { pad(5,6) },top=13)
        section=column().apply { background=rounded(Color.WHITE); pad(14,3) }
        body.put(section)
    }

    private fun note(text: String) = section.put(label(text,13,muted).apply { pad(1,10) })

    private fun entry(title: String, value: String="", clicked: ()->Unit) {
        val box=row().apply {
            minimumHeight=dp(55)
            pad(0,10)
            setOnClickListener { clicked() }
        }
        val text=column()
        text.put(label(title,16))
        if (value.isNotEmpty()) text.put(label(value,14,muted),top=2)
        box.put(text,0,WRAP,1f)
        box.put(label("›",24,accent),WRAP)
        section.put(box)
    }

    private fun toggle(title: String, checked: Boolean, change: (Boolean)->Unit) {
        val switch=Switch(this).apply {
            text=title
            textSize=16f
            setTextColor(ink)
            isChecked=checked
            minHeight=dp(54)
            switchPadding=dp(9)
            setOnCheckedChangeListener { _,b -> change(b) }
        }
        section.put(switch)
    }

    private fun options(title: String, items: List<String>, current: Int, choose: (Int)->Unit) {
        AlertDialog.Builder(this).setTitle(title).setSingleChoiceItems(items.toTypedArray(),current) { d,i ->
            d.dismiss()
            choose(i)
        }.setNegativeButton("Cancel",null).show()
    }

    private fun choice(title: String, items: List<String>, current: Int, choose: (Int)->Unit) {
        entry(title,items[current]) { options(title,items,current,choose) }
    }

    private fun prompt(title: String, hint: String, initial: String="", password: Boolean=false, submit: (String)->Unit) {
        val field=EditText(this).apply {
            this.hint=hint
            setSingleLine()
            if (password) inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setText(initial)
            selectAll()
        }
        AlertDialog.Builder(this).setTitle(title).setView(column().apply { pad(22,4); put(field) })
            .setPositiveButton(if (title=="Find city") "Search" else "Save") { _,_ -> submit(field.text.toString().trim()) }
            .setNegativeButton("Cancel",null).show()
    }

    private fun toast(msg: String) = Toast.makeText(this,msg,Toast.LENGTH_LONG).show()

    private fun search(mode: Int, pick: ((JSONObject)->Unit)?=null) {
        val token=WeatherSource.key(this)
        if (mode==WeatherSource.ACCU && token.isEmpty()) { apiKey(); return }
        prompt("Find city","City name") { query ->
            if (query.length<2) { toast("Enter at least two characters."); return@prompt }
            val dialog=AlertDialog.Builder(this).setTitle("Finding $query…")
                .setView(ProgressBar(this).apply { pad(12,18) }).setNegativeButton("Cancel",null).show()
            Thread({
                val result=runCatching { WeatherSource.search(query,mode,token) }
                runOnUiThread {
                    if (isFinishing || isDestroyed || !dialog.isShowing) return@runOnUiThread
                    dialog.dismiss()
                    val cities=result.getOrElse {
                        toast(Network.message(it as? Exception ?: Exception()))
                        return@runOnUiThread
                    }
                    if (cities.isEmpty()) { toast("No matches. Try another spelling."); return@runOnUiThread }
                    val names=cities.map { city -> listOf("name","region","country").map { city.optString(it) }
                        .filter { it.isNotBlank() }.distinct().joinToString(", ") }
                    options("Choose a city",names,-1) { i ->
                        if (pick!=null) pick(cities[i]) else {
                            WeatherSource.choose(this, if (WeatherSource.selected(this)==0) 0 else mode, cities[i], mode)
                            navigate(0)
                        }
                    }
                }
            },"city-search").start()
        }
    }

    private fun apiKey() {
        prompt("AccuWeather API key","Paste a key or leave blank to remove",WeatherSource.key(this),true) {
            getSharedPreferences("access",0).edit().putString("accu",it).apply()
            WeatherSource.choose(this,WeatherSource.selected(this))
            draw()
        }
    }

    private fun syncSettings() {
        OneWidget.refresh(this)
        OpenMeteoBridge.requestSync(applicationContext,true)
        draw()
    }

    private fun settings() {
        title("Settings")
        group("Weather")
        val provider=WeatherSource.provider(this)
        choice("Weather source",WeatherSource.names,WeatherSource.selected(this)) { mode ->
            WeatherSource.choose(this,mode)
            draw()
            if (mode==WeatherSource.BREEZY) connect()
            if (mode==WeatherSource.ACCU && WeatherSource.key(this).isEmpty()) apiKey()
        }
        if (WeatherSource.selected(this)==0) note("Using ${WeatherSource.names[provider]}. Automatic uses connected Breezy Weather first, then AccuWeather with your key, or Open-Meteo.")
        if (provider!=WeatherSource.BREEZY) {
            entry("City", WeatherSource.city(this)?.optString("name") ?: "Select a location") { search(provider) }
        }
        entry("Breezy Weather",when {
            !BreezyWeather.installed(this) -> "Optional · Get the app"
            !BreezyWeather.permitted(this) -> "Allow weather data access"
            else -> "Connected · Open Breezy"
        }) { connect() }
        entry("AccuWeather key",if (WeatherSource.key(this).isBlank()) "Optional · Stored on this device" else "Saved · Edit or remove") { apiKey() }
        choice("Temperature",listOf("Celsius (°C)","Fahrenheit (°F)"),if(TemperatureUnit.isCelsius(this)) 0 else 1) {
            TemperatureUnit.set(this,if(it==0) "c" else "f")
            syncSettings()
        }
        toggle("Use feels-like temperature (≈)",BreezyWeather.feelsLike(this)) {
            BreezyWeather.setFeelsLike(this,it)
            syncSettings()
        }
        toggle("Animated weather scene",prefs.getBoolean("sky_motion",true)) {
            prefs.edit().putBoolean("sky_motion",it).apply()
        }
        group("Clock")
        choice("Time format",ClockPrefs.hours,prefs.getInt("hours",0)) {
            prefs.edit().putInt("hours",it).apply()
            syncSettings()
        }
        for (slot in 0..1) {
            group(if (slot==0) "Primary date" else "Alternative date")
            val codes=ClockPrefs.calendars.keys.toMutableList()
            val names=ClockPrefs.calendars.values.toMutableList()
            if (slot==1) { codes.add(0,"off"); names.add(0,"Off") }
            val selected=ClockPrefs.calendar(this,slot)
            choice("Calendar",names,codes.indexOf(selected)) {
                prefs.edit().putString("calendar$slot",codes[it]).apply()
                syncSettings()
            }
            if (selected=="off") continue
            val pattern=ClockPrefs.pattern(this,slot)
            entry("Date format",ClockPrefs.date(this,slot)+"   ·   "+pattern) {
                val formats=ClockPrefs.patterns
                val examples=formats.map { ClockPrefs.format(selected,it)+"   ·   "+it }+"Custom format…"
                fun setPattern(value: String) {
                    if (value.length !in 1..36 || !value.matches(Regex("[dMyEGUuL ,./()–-]+")) ||
                        runCatching { ClockPrefs.format(selected,value) }.getOrNull().isNullOrBlank()) {
                        toast("Use date fields such as EEE, d, MMMM and yyyy.")
                        return
                    }
                    prefs.edit().putString("pattern$slot",value).apply()
                    syncSettings()
                }
                options("Date format",examples,formats.indexOf(pattern)) {
                    if (it==formats.size) prompt("Custom date format","EEE, d MMM yyyy",pattern,submit=::setPattern)
                    else setPattern(formats[it])
                }
            }
            toggle("Uppercase",prefs.getBoolean("upper$slot",false)) {
                prefs.edit().putBoolean("upper$slot",it).apply()
                syncSettings()
            }
        }
        group("Calendar links")
        toggle("Open calendar when tapping the date",BreezyWeather.dateOpensCalendar(this)) {
            BreezyWeather.setDateOpensCalendar(this,it)
            syncSettings()
        }
        toggle("Open Persian dates in Persian Calendar",prefs.getBoolean("persian_link",true)) {
            prefs.edit().putBoolean("persian_link",it).apply()
            syncSettings()
        }
        note("Dates are calculated on this device. Taps fall back to your calendar app when Persian Calendar is unavailable.")
        group("Notifications")
        toggle("Weather in notifications and on the lock screen",WeatherNotification.enabled(this)) {
            WeatherNotification.setEnabled(this,it)
            if (it) notifyPermission()
        }
        toggle("Warn of rain, snow or storms in the next two hours",RainWarning.enabled(this)) {
            RainWarning.setEnabled(this,it)
            if (it) notifyPermission()
        }
        group("Troubleshooting")
        DiagnosticsActivity.restriction(this)?.let { note(it) }
        entry("Unlock & battery check","Check background permissions") {
            startActivity(Intent(this,DiagnosticsActivity::class.java))
        }
        toggle("Record debug log",ClockLog.enabled(this)) { ClockLog.setEnabled(this,it) }
        note("Logs clock updates every minute. Turn this off after troubleshooting.")
        group("About HTC Weather")
        note("Version 1.3.1  ·  Mehrshad Matinfar\nBased on BuksaPC’s Breezy edition. Weather from your selected provider. Open-Meteo uses GeoNames for city search.")
        entry("Report a bug on Telegram","@mehrshadmatinfar") { link("https://t.me/mehrshadmatinfar") }
        entry("Weather data by Open-Meteo","open-meteo.com") { link("https://open-meteo.com/") }
        entry("AccuWeather developer portal") { link("https://developer.accuweather.com/") }
    }

    private fun link(url: String) {
        runCatching { startActivity(Intent(Intent.ACTION_VIEW,android.net.Uri.parse(url))) }
            .onFailure { toast("No browser available.") }
    }

    private fun connect() {
        when {
            !BreezyWeather.installed(this) -> link(BreezyWeather.GITHUB_URL)
            !BreezyWeather.permitted(this) -> requestPermissions(arrayOf(BreezyWeather.PERMISSION),42)
            else -> packageManager.getLaunchIntentForPackage(BreezyWeather.PKG)?.let { startActivity(it) }
        }
    }

    override fun onRequestPermissionsResult(code: Int, permissions: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(code,permissions,results)
        if (code==42) syncSettings()
        if (code==43) {
            WeatherNotification.update(this)
            RainWarning.check(this)
        }
    }

    private fun notifyPermission() {
        if (Build.VERSION.SDK_INT>=33 && !WeatherNotification.permitted(this))
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),43)
    }

    private fun allowUnlock() {
        val request=UnlockWeather.missingPermission(this,UnlockWeather.enabled(this)) ?: return
        runCatching { startActivity(request) }
            .recoverCatching { startActivity(Intent(request.action)) }
            .onFailure { toast("Open Android settings to grant access.") }
    }

    private fun widgets() {
        title("Widgets")
        group("HTC Flip Clock")
        entry("Design & effects","Clock face, weather bar, forecast and animations") { navigate(3) }
        section.put(action("＋  Add to home screen") { PinWidget.request(this) },top=4)
        section.put(View(this),MATCH,7)
        for (kind in WidgetKind.entries) {
            group(kind.title)
            val ids=kind.ids(this)
            entry("Default design",when(kind) {
                WidgetKind.ONE -> "One or M9 · Clock and weather"
                WidgetKind.NEWS -> "Fixed clock over scrolling photo tiles"
                WidgetKind.FULL -> "Weather scene and four forecasts"
            }) { navigate(1,kind to 0) }
            ids.forEachIndexed { index,id ->
                entry("Home screen · ${index+1}", "Edit widget #$id") { navigate(1,kind to id) }
            }
            section.put(action("＋  Add to home screen") { pin(kind) },top=4)
            section.put(View(this),MATCH,7)
        }
        group("More HTC widgets")
        for (menu in ClockMenu.entries) {
            val ids=menu.ids(this)
            fun edit(id: Int) {
                clock=menu
                clockId=id
                navigate(4)
            }
            entry(menu.title,menu.cells+"   ·   Settings and placement") { edit(0) }
            ids.forEachIndexed { index,id ->
                entry(menu.title+" · "+(index+1),"Edit home screen widget #$id") { edit(id) }
            }
        }
    }

    private fun clockMenu(menu: ClockMenu, id: Int) {
        body.put(label("‹   All widgets",15,accent,true).apply {
            pad(4,8)
            setOnClickListener { navigate(1) }
        })
        title(menu.title)
        val picture=resources.getIdentifier(menu.preview,"drawable",packageName)
        if (picture!=0) body.put(ImageView(this).apply {
            contentDescription=menu.title+" · "+menu.cells
            background=rounded(0xff506475.toInt())
            setImageResource(picture)
            scaleType=ImageView.ScaleType.FIT_CENTER
            pad(12,12)
        },MATCH,162,top=10)
        group(if (id==0) "Default settings · "+menu.cells else "Home screen widget #$id")
        fun city(slot: Int, title: String) {
            val current=menu.location(this,id,slot)
            entry(title,current?.optString("name") ?: "Follow weather location") {
                val choices=mutableListOf("Follow weather location")
                val canSearch=menu!=ClockMenu.WEATHER && menu!=ClockMenu.COMPACT
                if (canSearch) choices.add("Find another city…")
                if (WeatherSource.provider(this)==WeatherSource.BREEZY) choices.add("Saved Breezy locations…")
                fun select(data: JSONObject?) {
                    menu.prefs(this,id).edit().putString("location$slot",data?.toString().orEmpty()).apply()
                    menu.update(this,id)
                    draw()
                }
                options(title,choices,if (current==null) 0 else -1) { which ->
                    when {
                        which==0 -> select(null)
                        canSearch && which==1 -> search(WeatherSource.OPEN,::select)
                        else -> Thread({
                            val places=BreezyWeather.places(applicationContext)
                            runOnUiThread {
                                if (isFinishing || isDestroyed || page!=4) return@runOnUiThread
                                if (places.isEmpty()) toast("Add a city in Breezy Weather first.")
                                else options("Breezy locations",places.map { it.name },-1) { index ->
                                    val p=places[index]
                                    select(JSONObject().put("name",p.name).put("tz",p.timezone)
                                        .put("country",p.country).put("region",p.state).put("lat",p.lat).put("lon",p.lon))
                                }
                            }
                        },"saved-cities").start()
                    }
                }
            }
        }
        if (menu==ClockMenu.TRAVEL) {
            city(0,"Left city")
            city(1,"Right city")
        } else if (menu!=ClockMenu.WEATHER && menu!=ClockMenu.COMPACT ||
            WeatherSource.provider(this)==WeatherSource.BREEZY || menu.location(this,id,0)!=null) city(0,"City")
        if (menu==ClockMenu.ANALOG) note("Resize the clock on the home screen by dragging its edges.")
        if (menu==ClockMenu.WEATHER || menu==ClockMenu.COMPACT) {
            entry("Weather location",Forecast.read(this)?.optString("curLocName") ?: "Choose in Settings") { navigate(2) }
        }
        group("Shared settings")
        if (menu!=ClockMenu.ANALOG && menu!=ClockMenu.WEATHER) {
            choice("Time format",ClockPrefs.hours,prefs.getInt("hours",0)) {
                prefs.edit().putInt("hours",it).apply()
                refreshDesign()
            }
        }
        if (menu==ClockMenu.WEATHER || menu==ClockMenu.COMPACT || menu==ClockMenu.TRAVEL) {
            choice("Temperature",listOf("Celsius (°C)","Fahrenheit (°F)"),if (TemperatureUnit.isCelsius(this)) 0 else 1) {
                TemperatureUnit.set(this,if (it==0) "c" else "f")
                syncSettings()
            }
            toggle("Use feels-like temperature",BreezyWeather.feelsLike(this)) {
                BreezyWeather.setFeelsLike(this,it)
                syncSettings()
            }
        }
        entry("Weather source",WeatherSource.names[WeatherSource.provider(this)]) { navigate(2) }
        body.put(action(if (id==0) "Add to home screen" else "Done",true) {
            if (id!=0) navigate(1)
            else if (!menu.pin(this)) toast("Long-press the home screen and choose Widgets → HTC Weather.")
        },top=16)
        body.put(action(if (id==0) "Reset location defaults" else "Use location defaults") {
            menu.prefs(this,id).edit().clear().apply()
            menu.update(this,id)
            draw()
        },top=8)
    }

    private fun refreshDesign() {
        // Redraw from the existing forecast. Appearance changes require no provider calls.
        OpenMeteoBridge.refreshWidgets(applicationContext)
        draw()
    }

    private fun flipEditor() {
        body.put(label("‹   All widgets",15,accent,true).apply {
            pad(4,8)
            setOnClickListener { navigate(1) }
        })
        title("HTC Flip Clock")
        val row=Forecast.read(this)
        runCatching { FlipPreview.render(this,row) }.onSuccess { bitmap ->
            body.put(ImageView(this).apply {
                setImageBitmap(bitmap)
                adjustViewBounds=true
                scaleType=ImageView.ScaleType.FIT_CENTER
                contentDescription="Flip clock preview"
            },top=10)
            if (row==null) body.put(label("Sample weather",13,muted).apply { gravity=Gravity.CENTER })
        }.onFailure { android.util.Log.w("HTCWeather","Flip preview unavailable",it) }

        group("Design")
        choice("Clock face",listOf("Modern HTC","Classic Desire"),if (FlipStyle.classic(this)) 1 else 0) {
            FlipStyle.setClassic(this,it==1)
            refreshDesign()
        }
        choice("Weather bar text",listOf("Compact","Balanced","Large"),prefs.getInt("bar_size",2)) {
            prefs.edit().putInt("bar_size",it).apply()
            refreshDesign()
        }
        if (Build.VERSION.SDK_INT>=31) {
            choice("Weather icon",listOf("Small","Normal","Large","Extra large"),
                WidgetLook.ICON_SIZES.indexOf(WidgetLook.iconSize(this)).coerceAtLeast(0)) {
                WidgetLook.setIconSize(this,WidgetLook.ICON_SIZES[it])
                refreshDesign()
            }
            choice("Forecast icons",listOf("Small","Medium","Large"),WidgetLook.forecastIcons(this)) {
                WidgetLook.setForecastIcons(this,it)
                refreshDesign()
            }
        }
        toggle("Five-day forecast",WidgetForecast.enabled(this)) {
            WidgetForecast.setEnabled(this,it)
            refreshDesign()
        }
        toggle("Show alerts in place of the date",BreezyWeather.alertsOnWidget(this)) {
            BreezyWeather.setAlertsOnWidget(this,it)
            refreshDesign()
        }
        note("These settings apply to all flip clocks. Stretch the widget one row taller to see the forecast.")
        entry("Dates & time","Choose calendars and time format in Settings") { navigate(2) }

        group("Motion & sound")
        val unlock=(if (FlipStyle.unlockFlip(this)) 1 else 0) + (if (UnlockWeather.enabled(this)) 2 else 0)
        choice("After unlocking",listOf("Nothing","Flip clock","Weather animation","Flip clock and weather"),unlock) {
            FlipStyle.setUnlockFlip(this,it==1 || it==3)
            UnlockWeather.setEnabled(this,it>=2)
            draw()
            if (it>=2) allowUnlock()
        }
        toggle("Flip sound when the ringer is on",FlipSound.enabled(this)) {
            FlipSound.setEnabled(this,it)
            draw()
            if (it) allowUnlock()
        }
        if ((UnlockWeather.enabled(this) || FlipSound.enabled(this)) &&
            UnlockWeather.missingPermission(this,UnlockWeather.enabled(this))!=null)
            entry("Allow unlock effects","Review Android permissions") { allowUnlock() }
        toggle("Animate weather changes",WeatherChange.enabled(this)) { WeatherChange.setEnabled(this,it) }
        val effects=listOf(IconFx.OFF,IconFx.AFTER_UNLOCK,IconFx.HD2_ORIGINAL,IconFx.ALWAYS)
        choice("Animated icon",listOf("Off","After unlocking","Original HD2","Always"),
            effects.indexOf(IconFx.mode(this)).coerceAtLeast(0)) {
            IconFx.setMode(this,effects[it])
            refreshDesign()
        }
        group("Tap actions")
        choice("Clock",listOf("Open alarms","Flip the clock"),if (ClockTap.flips(this)) 1 else 0) {
            ClockTap.setFlips(this,it==1)
            refreshDesign()
        }
        val taps=listOf(BreezyWeather.TAP_ANIMATION,BreezyWeather.TAP_ANIMATION_FORECAST,BreezyWeather.TAP_BREEZY)
        choice("Weather icon",listOf("Animate","Animate, then show forecast","Open weather app"),
            taps.indexOf(BreezyWeather.tapMode(this)).coerceAtLeast(0)) {
            BreezyWeather.setTapMode(this,taps[it])
            refreshDesign()
        }
        choice("Weather animation",listOf("Sense 3","HTC Weather video"),if (BreezyWeather.animationVideo(this)) 1 else 0) {
            BreezyWeather.setAnimationVideo(this,it==1)
            draw()
        }
        if (!BreezyWeather.animationVideo(this)) {
            choice("Animation size",listOf("Grow from icon","Full screen"),if (WidgetLook.animFullScreen(this)) 1 else 0) {
                WidgetLook.setAnimFullScreen(this,it==1)
                draw()
            }
        }
        toggle("Hide icon during playback",WidgetLook.hideIcon(this)) { WidgetLook.setHideIcon(this,it) }
        toggle("Weather sound when the ringer is on",BreezyWeather.animationSound(this)) {
            BreezyWeather.setAnimationSound(this,it)
        }
    }

    private fun pin(kind: WidgetKind) {
        val manager=AppWidgetManager.getInstance(this)
        if (Build.VERSION.SDK_INT>=26 && manager.isRequestPinAppWidgetSupported &&
            manager.requestPinAppWidget(kind.component(this),null,null)) return
        toast("Long-press the home screen and choose Widgets → HTC Weather.")
    }

    private fun editor(kind: WidgetKind, id: Int) {
        val s=WidgetStyle(this,kind,id)
        body.put(label("‹   All widgets",15,accent,true).apply { pad(4,8); setOnClickListener { navigate(1) } })
        title(kind.title)
        val info=if (id==0) "Default design" else "Home screen widget #$id"
        val preview=FrameLayout(this).apply { background=rounded(0xff506475.toInt()); pad(5,5) }
        val h=if (kind==WidgetKind.FULL) 259 else 106

        val demo=Forecast.read(this) ?: JSONObject().put("curLocName","Preview").put("curConditionId",3)
            .put("curTempC",19).put("curTempF",66).put("highTempC",23).put("lowTempC",11)
            .put("highTempF",73).put("lowTempF",52)
        val views=OneWidget.render(s,demo,320,h,preview=true)
        preview.addView(views.apply(this,preview))
        preview.addView(View(this).apply { isClickable=true })
        body.put(preview,MATCH,h+10,top=12)
        if (kind==WidgetKind.NEWS) {
            val stories=Headlines.cached(this,s.feed)
            val tiles=if (stories.length()>0) Headlines.tiles(this,s.feed,stories,if (stories.length()>2) 1 else 0)
                else {
                    val left=JSONObject().put("source",Headlines.labels[s.feed]).put("title","World headlines")
                    val right=JSONObject().put("source","Preview").put("title","Science and technology")
                    Headlines.row(this,s.feed,left,1,null,right,null)
                }
            val panel=FrameLayout(this)
            panel.addView(tiles.apply(this,panel))
            panel.addView(View(this).apply { isClickable=true })
            body.put(panel,MATCH,146,top=3)
        }
        group(info)
        fun save(key: String, value: Int) {
            s.prefs.edit().putInt(key,value).apply()
            OneWidget.refresh(this)
            draw()
        }
        if (kind==WidgetKind.NEWS) {
            choice("News source",Headlines.labels,s.feed) { save("feed",it) }
            note("Photo mix combines The Guardian, France 24, Ars Technica and Tehran Times. Swipe the tiles below the clock. Tap a story to read it.")
            group("Clock header")
        }
        if (kind!=WidgetKind.FULL) {
            choice("Layout",listOf("HTC One · Icon right","One M9 · Icon left"),if (s.m9) 1 else 0) { save("layout",it) }
            choice("Time format",listOf("Use app setting")+ClockPrefs.hours,s.value("time",-1)+1) { save("time",it-1) }
            toggle("Animate minute changes",s.transition) { save("transition",if(it) 1 else 0) }
        } else choice("Forecast strip",listOf("Next four days","Next four hours"),s.forecast) { save("forecast",it) }
        choice("Temperature",listOf("Use app setting","Celsius","Fahrenheit"),s.units) { save("units",it) }
        if (ClockPrefs.calendar(this,1)!="off") {
            toggle("Show alternative date",s.value("alt",1)==1) { save("alt",if(it) 1 else 0) }
        }
        toggle("Weather icon animation",s.motion) { save("motion",if(it) 1 else 0) }
        note("Tap the weather icon on your home screen to open HTC Weather.")
        group("Background")
        choice("Style",listOf("Solid color","Transparent","Random daily color","Weather scene"),s.style) { save("style",it) }
        if (s.style==0) {
            val hex="#%06X".format(Locale.US,s.solid and 0xffffff)
            entry("Custom color",hex) {
                prompt("Color · #RRGGBB","#419E73",hex) {
                    val value=it.removePrefix("#")
                    if (value.matches(Regex("[a-fA-F0-9]{6}"))) save("color",Color.parseColor("#$value"))
                    else toast("Enter six hex digits, for example #087E96.")
                }
            }
            val colors=row()
            for (color in listOf("#419E73","#087E96","#315F9A","#273748","#6C528B","#97404E","#AA5429")) {
                val button=FrameLayout(this).apply {
                    pad(3,5)
                    contentDescription=color
                    addView(View(context).apply { background=rounded(Color.parseColor(color),12) })
                    setOnClickListener { save("color",Color.parseColor(color)) }
                }
                colors.put(button,0,46,1f)
            }
            section.put(colors)
        }
        if (s.style!=1) {
            val radii=listOf(0,8,12,18,24,32)
            choice("Corner radius",radii.map { "$it dp" },radii.indexOf(s.radius)) { save("radius",radii[it]) }
        }
        body.put(action(if(id==0) "Add to home screen" else "Done",true) {
            if (id==0) pin(kind) else navigate(1)
        },top=18)
        body.put(action(if(id==0) "Restore original design" else "Use design defaults") {
            s.prefs.edit().clear().apply()
            OneWidget.refresh(this)
            draw()
        },top=8)
    }
}

private class NavIcon(c: Context, private val index: Int, inkColor: Int) : View(c) {
    private val pen=Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color=inkColor
        style=Paint.Style.STROKE
        strokeWidth=1.8f
        strokeCap=Paint.Cap.ROUND
        strokeJoin=Paint.Join.ROUND
    }
    override fun onDraw(canvas: Canvas) = with(canvas) {
        scale(this@NavIcon.width/24f,this@NavIcon.height/24f)
        when(index) {
            0 -> {
                drawCircle(12f,12f,5f,pen)
                repeat(8) { drawLine(12f,2f,12f,4f,pen); rotate(45f,12f,12f) }
            }
            1 -> for (x in listOf(3f,14f)) for (y in listOf(3f,14f))
                drawRoundRect(x,y,x+7,y+7,1.8f,1.8f,pen)
            else -> for (i in 0..2) {
                val y=5f+7*i
                val x=if (i==1) 15f else 8f
                drawLine(3f,y,x-2.5f,y,pen)
                drawCircle(x,y,2.4f,pen)
                drawLine(x+2.5f,y,21f,y,pen)
            }
        }
    }
}
