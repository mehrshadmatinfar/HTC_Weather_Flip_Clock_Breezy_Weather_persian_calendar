package com.htc.widget.weatherclock.openmeteo

import android.annotation.TargetApi
import android.app.Activity
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.LruCache
import android.util.Xml
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.htc.widget.weatherclock.R
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.util.Locale

/** The scrolling collection is separate from the weather header. Links only open on an explicit tap. */
object Headlines {
    val labels = listOf("BBC World", "Google News", "Google News · Technology")
    private val sources = listOf("https://feeds.bbci.co.uk/news/world/rss.xml",
        "https://news.google.com/rss?hl=en-US&gl=US&ceid=US:en",
        "https://news.google.com/rss/headlines/section/topic/TECHNOLOGY?hl=en-US&gl=US&ceid=US:en")
    private val photos = LruCache<String, Bitmap>(10)

    private val pending = mutableSetOf<Int>()

    // Android 12+ can send the collection directly. Feed I/O never runs in the launcher
    // or in the widget update callback, and minute transitions never replace the list.
    @TargetApi(31)
    private fun collection(c: Context, rv: RemoteViews, source: Int, items: JSONArray, failed: Boolean) {
        val list = RemoteViews.RemoteCollectionItems.Builder().setViewTypeCount(1)
        if (failed && items.length()==0) list.addItem(0, row(c,source,null,0,null))
        for (i in 0 until items.length()) {
            val item = items.getJSONObject(i)
            val photo = if (i<3) photos.get(item.optString("photo")) else null
            list.addItem(i.toLong(),row(c,source,item,i,photo))
        }
        rv.setRemoteAdapter(R.id.list,list.build())
    }

    private fun publish(c: Context, source: Int, data: JSONArray) {
        if (Build.VERSION.SDK_INT < 31) return
        val manager = AppWidgetManager.getInstance(c)
        for (id in WidgetKind.NEWS.ids(c)) {
            val style = WidgetStyle(c,WidgetKind.NEWS,id)
            if (style.feed!=source) continue
            val update = RemoteViews(c.packageName,style.layout)
            collection(c,update,source,data,true)
            manager.partiallyUpdateAppWidget(id,update)
        }
    }

    fun request(c: Context, source: Int, force: Boolean=false) {
        val app = c.applicationContext
        val prefs = app.getSharedPreferences("headlines",0)
        if (!force && System.currentTimeMillis()-prefs.getLong("when$source",0) in 0L until 1_800_000L) return
        synchronized(pending) { if (!pending.add(source)) return }
        Thread({
            try {
                val data = load(app,source)
                publish(app,source,data)
                // Bound bitmap use across the whole collection, even for long feeds.
                var changed = false
                for (i in 0 until minOf(data.length(),3)) {
                    val url = data.getJSONObject(i).optString("photo")
                    if (url.isNotEmpty() && photo(url)!=null) changed=true
                }
                if (changed) publish(app,source,data)
            } finally {
                synchronized(pending) { pending.remove(source) }
            }
        }, "headline-refresh").start()
    }

    @Suppress("DEPRECATION")
    fun bind(c: Context, rv: RemoteViews, id: Int, source: Int) {
        if (Build.VERSION.SDK_INT>=31) {
            val data=JSONArray(c.getSharedPreferences("headlines",0).getString("feed$source","[]"))
            collection(c,rv,source,data,false)
        } else {
            val service = Intent(c, NewsService::class.java)
                .setData(Uri.parse("htcnews://feed/$id/$source")).putExtra("source", source)
            rv.setRemoteAdapter(R.id.list, service)
        }
        rv.setEmptyView(R.id.list, R.id.empty_view)
        val mutable = if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
        rv.setPendingIntentTemplate(R.id.list, PendingIntent.getActivity(c,id,
            Intent(c,StoryActivity::class.java).setAction("view.story.$id"), PendingIntent.FLAG_UPDATE_CURRENT or mutable))
    }

    fun allowed(link: String): Boolean {
        val uri = Uri.parse(link)
        return uri.scheme == "https" && uri.host in setOf("www.bbc.com","www.bbc.co.uk","bbc.com","news.google.com")
    }

    fun parse(xml: String): JSONArray {
        require(!xml.contains("<!DOCTYPE", ignoreCase = true))
        val parser = Xml.newPullParser()
        parser.setInput(StringReader(xml))
        val items = JSONArray()
        var item: JSONObject? = null
        while (parser.next() != XmlPullParser.END_DOCUMENT && items.length() < 30) {
            if (parser.eventType == XmlPullParser.START_TAG) {
                when (val tag = parser.name) {
                    "item" -> item = JSONObject()
                    "title", "source", "link" -> item?.put(tag, parser.nextText().trim())
                    "thumbnail" -> item?.put("photo", parser.getAttributeValue(null,"url"))
                }
            } else if (parser.eventType == XmlPullParser.END_TAG && parser.name == "item") {
                item?.let { if (allowed(it.optString("link")) && it.optString("title").isNotBlank()) items.put(it) }
                item = null
            }
        }
        return items
    }

    @Synchronized fun load(c: Context, source: Int): JSONArray {
        val prefs = c.getSharedPreferences("headlines", 0)
        val now = System.currentTimeMillis()
        if (now-prefs.getLong("when$source", 0L) !in 0L until 1_800_000L) {
            try {
                val rows = parse(Network.read(sources[source]))
                if (rows.length() > 0) {
                    prefs.edit().putString("feed$source",rows.toString()).putLong("when$source",now).apply()
                    return rows
                }
            } catch (_: Exception) {
                // A failed refresh keeps the last successful edition.
            }
        }
        return JSONArray(prefs.getString("feed$source", "[]"))
    }

    fun photo(url: String): Bitmap? {
        if (!url.startsWith("https://ichef.bbci.co.uk/")) return null
        return photos.get(url) ?: runCatching {
            val data = Network.bytes(url)
            BitmapFactory.decodeByteArray(data,0,data.size)?.let { image ->
                Bitmap.createScaledBitmap(image, 192, 108, true).also { photos.put(url,it) }
            }
        }.getOrNull()
    }

    fun row(c: Context, source: Int, item: JSONObject?, pos: Int, image: Bitmap?): RemoteViews {
        val rv = RemoteViews(c.packageName, R.layout.news_story)
        val label = item?.optString("source",labels[source]) ?: labels[source]
        rv.setTextViewText(R.id.text, label.uppercase(Locale.US))
        rv.setTextViewText(R.id.item_text, item?.optString("title")?.removeSuffix(" - $label")
            ?: "Headlines unavailable. Tap to retry.")
        rv.setInt(R.id.list_item, "setBackgroundColor",
            if (image!=null) 0xff081621.toInt() else intArrayOf(0xff126889.toInt(),0xff204753.toInt(),
                0xff594a72.toInt(),0xff24675c.toInt())[pos%4])
        rv.setImageViewBitmap(R.id.image, image)
        rv.setOnClickFillInIntent(R.id.list_item, Intent().putExtra("url", item?.optString("link").orEmpty()))
        return rv
    }
}

class NewsService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory = object : RemoteViewsFactory {
        private val source = intent.getIntExtra("source",0).coerceIn(Headlines.labels.indices)
        private var items = JSONArray()
        override fun onCreate() {}
        override fun onDataSetChanged() { items = Headlines.load(applicationContext, source) }
        override fun onDestroy() { items = JSONArray() }
        override fun getCount() = maxOf(1, items.length())
        override fun getViewAt(position: Int): RemoteViews {
            val item = items.optJSONObject(position)
            return Headlines.row(applicationContext, source, item, position,
                item?.optString("photo")?.let(Headlines::photo))
        }
        override fun getLoadingView(): RemoteViews? = null
        override fun getViewTypeCount() = 1
        override fun getItemId(position: Int) = position.toLong()
        override fun hasStableIds() = false
    }
}

class StoryActivity : Activity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val url = intent.getStringExtra("url").orEmpty()
        if (Headlines.allowed(url)) {
            runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        } else {
            val ids = WidgetKind.NEWS.ids(this)
            if (Build.VERSION.SDK_INT>=31) ids.map { WidgetStyle(this,WidgetKind.NEWS,it).feed }
                .distinct().forEach { Headlines.request(this,it,true) }
            else {
                @Suppress("DEPRECATION")
                AppWidgetManager.getInstance(this).notifyAppWidgetViewDataChanged(ids, R.id.list)
            }
        }
        finish()
    }
}
