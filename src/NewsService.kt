package com.htc.widget.weatherclock.openmeteo

import android.annotation.TargetApi
import android.app.Activity
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.LruCache
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.htc.widget.weatherclock.R
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.concurrent.Callable
import java.util.concurrent.Executors

/** The weather header is never a child of the scrolling collection. */
object Headlines {
    val labels=NewsSources.editions.map { it.name }
    private val photos=LruCache<String,Bitmap>(24)
    private val pending=mutableSetOf<Int>()
    private val workers=Executors.newFixedThreadPool(4)
    private val colors=intArrayOf(0xff066679.toInt(),0xff18546d.toInt(),0xff524382.toInt(),
        0xff18745e.toInt(),0xff90453f.toInt(),0xff255693.toInt())
    private const val PHOTO_COUNT=9
    private const val TTL=1_800_000L
    // A separate store prevents old editions from being shown after an upgrade.
    private fun store(c: Context)=c.getSharedPreferences("metro_news",0)
    private fun fresh(c: Context, source: Int)=System.currentTimeMillis()-store(c).getLong("when$source",0) in 0L until TTL
    fun cached(c: Context, source: Int)=runCatching {
        JSONArray(store(c).getString("feed$source","[]"))
    }.getOrElse { JSONArray() }
    fun allowed(link: String)=NewsSources.allowed(link)
    fun parse(xml: String)=NewsSources.parse(xml)

    fun load(c: Context, source: Int, force: Boolean=false): JSONArray {
        if (!force && fresh(c,source)) return cached(c,source)
        val feeds=if (source==0) NewsSources.mix else listOf(source)
        val tasks=feeds.map { index -> Callable {
            val edition=NewsSources.editions[index]
            runCatching { NewsSources.parse(Network.read(edition.url),edition) }.getOrElse { JSONArray() }
        } }
        val editions=workers.invokeAll(tasks).map { it.get() }
        val items=JSONArray()
        for (i in 0 until 24) for (edition in editions) {
            if (items.length()<24) edition.optJSONObject(i)?.let { items.put(it) }
        }
        if (items.length()==0) return cached(c,source)
        store(c).edit().putString("feed$source",items.toString())
            .putLong("when$source",System.currentTimeMillis()).apply()
        return items
    }

    /** Decode sampled images and bake a contrast gradient into bounded RGB thumbnails. */
    fun thumbnail(data: ByteArray, wide: Boolean): Bitmap {
        val w=if (wide) 312 else 172
        val h=144
        val opts=BitmapFactory.Options().apply { inJustDecodeBounds=true }
        BitmapFactory.decodeByteArray(data,0,data.size,opts)
        require(opts.outWidth in 1..16000 && opts.outHeight in 1..16000)
        opts.inJustDecodeBounds=false
        opts.inSampleSize=1
        while (opts.outWidth/opts.inSampleSize>900 || opts.outHeight/opts.inSampleSize>900)
            opts.inSampleSize*=2
        val input=requireNotNull(BitmapFactory.decodeByteArray(data,0,data.size,opts))
        val out=Bitmap.createBitmap(w,h,Bitmap.Config.RGB_565)
        val scale=maxOf(w.toFloat()/input.width,h.toFloat()/input.height)
        val x=(w-input.width*scale)/2
        val y=(h-input.height*scale)/2
        val brush=Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
        Canvas(out).apply {
            drawBitmap(input,null,RectF(x,y,w-x,h-y),brush)
            brush.shader=LinearGradient(0f,0f,0f,h.toFloat(),intArrayOf(0x04041119,0x6405111b,0xf003101b.toInt()),
                floatArrayOf(0f,.38f,1f),Shader.TileMode.CLAMP)
            drawRect(0f,0f,w.toFloat(),h.toFloat(),brush)
        }
        input.recycle()
        return out
    }

    private fun wide(i: Int)=i%3==0
    private fun key(url: String,i: Int)=(if (wide(i)) "w" else "s")+url
    fun image(c: Context, item: JSONObject?, i: Int, download: Boolean=false): Bitmap? {
        val url=item?.optString("photo").orEmpty()
        if (!NewsSources.picture(url)) return null
        val id=key(url,i)
        photos.get(id)?.let { return it }
        if (!download) return null
        return runCatching {
            val dir=File(c.cacheDir,"news").apply { mkdirs() }
            val name=java.security.MessageDigest.getInstance("SHA-256").digest(id.toByteArray())
                .joinToString("") { "%02x".format(it) }
            val target=File(dir,name)
            val cached=if (target.isFile) BitmapFactory.decodeFile(target.path) else null
            val bitmap=cached ?: thumbnail(Network.bytes(url),wide(i))
            photos.put(id,bitmap)
            if (cached==null) runCatching {
                val temp=File.createTempFile("tile",".tmp",dir)
                temp.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG,87,it) }
                if (!temp.renameTo(target)) temp.delete()
                dir.listFiles()?.filter { it.name.length==64 }?.sortedByDescending { it.lastModified() }
                    ?.drop(72)?.forEach { it.delete() }
            }
            bitmap
        }.getOrNull()
    }

    private fun rows(size: Int)=maxOf(1,(size/3)*2+size%3)
    private fun offset(row: Int)=row/2*3+row%2
    fun tiles(c: Context, source: Int, items: JSONArray, pos: Int, download: Boolean=false): RemoteViews {
        val start=offset(pos)
        val first=items.optJSONObject(start)
        val second=if (wide(start)) null else items.optJSONObject(start+1)
        return row(c,source,first,start,image(c,first,start,download),second,image(c,second,start+1,download))
    }

    fun row(c: Context, source: Int, item: JSONObject?, pos: Int, image: Bitmap?,
            other: JSONObject?=null, otherImage: Bitmap?=null): RemoteViews {
        val rv=RemoteViews(c.packageName,R.layout.news_story)
        fun tile(data: JSONObject?, i: Int, bitmap: Bitmap?, panel: Int, picture: Int, label: Int, headline: Int) {
            val by=data?.optString("source").orEmpty().ifBlank { labels[source] }
            val title=data?.optString("title")?.removeSuffix(" - $by") ?: "Headlines unavailable. Tap to retry."
            rv.setTextViewText(label,by.uppercase(Locale.US))
            rv.setTextViewText(headline,title)
            rv.setTextViewTextSize(headline,TypedValue.COMPLEX_UNIT_SP,if (other==null) 17f else 14f)
            rv.setInt(headline,"setMaxLines",if (other==null) 3 else 4)
            rv.setInt(panel,"setBackgroundColor",colors[i%colors.size])
            rv.setImageViewBitmap(picture,bitmap)
            rv.setContentDescription(panel,"$by. $title")
            rv.setOnClickFillInIntent(panel,Intent().putExtra("url",data?.optString("link").orEmpty()))
        }
        tile(item,pos,image,R.id.list_item,R.id.image,R.id.text,R.id.item_text)
        rv.setViewVisibility(R.id.contentPanel,if (other==null) View.GONE else View.VISIBLE)
        if (other!=null) tile(other,pos+1,otherImage,R.id.contentPanel,R.id.icon,R.id.text2,R.id.title)
        return rv
    }

    @TargetApi(31)
    private fun collection(c: Context,rv: RemoteViews,source: Int,items: JSONArray,failed: Boolean) {
        val list=RemoteViews.RemoteCollectionItems.Builder().setViewTypeCount(1)
        if (failed || items.length()>0) for (pos in 0 until rows(items.length()))
            list.addItem(pos.toLong(),tiles(c,source,items,pos))
        rv.setRemoteAdapter(R.id.list,list.build())
    }
    private fun publish(c: Context,source: Int,data: JSONArray) {
        if (Build.VERSION.SDK_INT<31) return
        val manager=AppWidgetManager.getInstance(c)
        for (id in WidgetKind.NEWS.ids(c)) {
            val style=WidgetStyle(c,WidgetKind.NEWS,id)
            if (style.feed!=source) continue
            val update=RemoteViews(c.packageName,style.layout)
            collection(c,update,source,data,true)
            manager.partiallyUpdateAppWidget(id,update)
        }
    }

    fun request(c: Context,source: Int,force: Boolean=false) {
        val app=c.applicationContext
        synchronized(pending) { if (!pending.add(source)) return }
        Thread({
            try {
                val refresh=force || !fresh(app,source)
                val data=load(app,source,force)
                if (refresh) publish(app,source,data)
                val missing=(0 until minOf(data.length(),PHOTO_COUNT)).filter {
                    val item=data.getJSONObject(it)
                    item.has("photo") && image(app,item,it)==null
                }
                for (batch in missing.chunked(3)) {
                    val jobs=batch.map { i -> Callable { image(app,data.getJSONObject(i),i,true)!=null } }
                    if (workers.invokeAll(jobs).any { it.get() }) publish(app,source,data)
                }
            } catch (e: Exception) {
                android.util.Log.w("HTCWeather","News refresh interrupted",e)
            } finally { synchronized(pending) { pending.remove(source) } }
        },"headline-refresh").start()
    }

    @Suppress("DEPRECATION")
    fun bind(c: Context,rv: RemoteViews,id: Int,source: Int) {
        if (Build.VERSION.SDK_INT>=31) collection(c,rv,source,cached(c,source),false)
        else {
            val service=Intent(c,NewsService::class.java)
                .setData(Uri.parse("htcnews://feed/$id/$source")).putExtra("source",source)
            rv.setRemoteAdapter(R.id.list,service)
        }
        rv.setEmptyView(R.id.list,R.id.empty_view)
        val mutable=if (Build.VERSION.SDK_INT>=31) PendingIntent.FLAG_MUTABLE else 0
        rv.setPendingIntentTemplate(R.id.list,PendingIntent.getActivity(c,id,
            Intent(c,StoryActivity::class.java).setAction("view.story.$id"),PendingIntent.FLAG_UPDATE_CURRENT or mutable))
    }

    class Factory(private val app: Context,private val source: Int) : RemoteViewsService.RemoteViewsFactory {
        private var items=JSONArray()
        override fun onCreate() {}
        override fun onDataSetChanged() { items=load(app,source) }
        override fun onDestroy() { items=JSONArray() }
        override fun getCount()=rows(items.length())
        override fun getViewAt(position: Int)=tiles(app,source,items,position,true)
        override fun getLoadingView(): RemoteViews?=null
        override fun getViewTypeCount()=1
        override fun getItemId(position: Int)=position.toLong()
        override fun hasStableIds()=false
    }
}

class NewsService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        Headlines.Factory(applicationContext,intent.getIntExtra("source",0).coerceIn(Headlines.labels.indices))
}

class StoryActivity : Activity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val url=intent.getStringExtra("url").orEmpty()
        if (Headlines.allowed(url)) {
            runCatching { startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(url))) }
        } else {
            val ids=WidgetKind.NEWS.ids(this)
            if (Build.VERSION.SDK_INT>=31) ids.map { WidgetStyle(this,WidgetKind.NEWS,it).feed }
                .distinct().forEach { Headlines.request(this,it,true) }
            else {
                @Suppress("DEPRECATION")
                AppWidgetManager.getInstance(this).notifyAppWidgetViewDataChanged(ids,R.id.list)
            }
        }
        finish()
    }
}
