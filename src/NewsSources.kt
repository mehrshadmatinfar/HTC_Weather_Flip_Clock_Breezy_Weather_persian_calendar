package com.htc.widget.weatherclock.openmeteo

import android.net.Uri
import android.util.Xml
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.util.Locale

/** Stable positions keep existing Google choices. Slot zero is now a photo edition. */
object NewsSources {
    data class Edition(val name: String, val url: String, val host: String)
    private fun guardian(topic: String, name: String)=
        Edition("The Guardian · $name","https://www.theguardian.com/$topic/rss","www.theguardian.com")
    private const val google="https://news.google.com/rss"
    private const val us="?hl=en-US&gl=US&ceid=US:en"
    val editions=listOf(
        Edition("Photo mix","",""),
        Edition("Google News",google+us,"news.google.com"),
        Edition("Google News · Technology","$google/headlines/section/topic/TECHNOLOGY$us","news.google.com"),
        guardian("world","World"),
        Edition("France 24","https://www.france24.com/en/rss","www.france24.com"),
        Edition("Sky News","https://feeds.skynews.com/feeds/rss/world.xml","news.sky.com"),
        Edition("Al Jazeera","https://www.aljazeera.com/xml/rss/all.xml","www.aljazeera.com"),
        Edition("Euronews","https://www.euronews.com/rss?level=theme&name=news","www.euronews.com"),
        Edition("NPR","https://feeds.npr.org/1001/rss.xml","www.npr.org"),
        Edition("Tehran Times","https://www.tehrantimes.com/rss","www.tehrantimes.com"),
        Edition("ISNA · فارسی","https://www.isna.ir/rss","www.isna.ir"),
        Edition("IRNA · فارسی","https://www.irna.ir/rss","www.irna.ir"),
        Edition("Ars Technica","https://feeds.arstechnica.com/arstechnica/index","arstechnica.com"),
        Edition("Android Authority","https://www.androidauthority.com/feed/","www.androidauthority.com"),
        Edition("Engadget","https://www.engadget.com/rss.xml","www.engadget.com"),
        Edition("WIRED","https://www.wired.com/feed/rss","www.wired.com"),
        Edition("TechCrunch","https://techcrunch.com/feed/","techcrunch.com"),
        Edition("Space.com","https://www.space.com/feeds.xml","www.space.com"),
        Edition("ScienceDaily","https://www.sciencedaily.com/rss/top/science.xml","www.sciencedaily.com"),
        guardian("uk/business","Business"),
        guardian("uk/environment","Environment"),
        guardian("science","Science"),
        guardian("uk/sport","Sport"),
        Edition("ESPN","https://www.espn.com/espn/rss/news","www.espn.com")
    )
    val mix=listOf(3,4,12,9)
    private val hosts=editions.map { it.host }.filter(String::isNotBlank).toSet()
    private val images=setOf("i.guim.co.uk","s.france24.com","e3.365dm.com","cdn.arstechnica.net",
        "media.tehrantimes.com","media.mehrnews.com","img9.irna.ir","www.irna.ir","cdn.isna.ir",
        "www.androidauthority.com","www.engadget.com","media.wired.com","cdn.mos.cms.futurecdn.net")
    private val blocked=Regex("""(?i)(?:^|[^a-z0-9])(?:bbc(?:i|news|world)?|cnn(?:i|news|international)?)(?:$|[^a-z0-9])""")

    private fun host(url: String): String? {
        if (url.length>4096 || url.any { it<=' ' || it.code==92 }) return null
        val uri=Uri.parse(url)
        val domain=uri.host?.lowercase(Locale.US) ?: return null
        return domain.takeIf { uri.scheme=="https" && uri.encodedAuthority.equals(domain,true) }
    }
    fun allowed(link: String)=host(link) in hosts
    fun picture(link: String)=host(link) in images
    private fun accepted(item: JSONObject, edition: Edition?): Boolean {
        val link=item.optString("link")
        val domain=host(link)
        if (domain !in hosts || (edition!=null && domain!=edition.host)) return false
        if (item.optString("title").isBlank()) return false
        val by=item.optString("source")
        if (domain=="news.google.com" && by.isBlank()) return false
        return !blocked.containsMatchIn(by+" "+item.optString("origin")+" "+
            item.optString("title").substringAfterLast(" - ",""))
    }

    /** Parse RSS and Media RSS without resolving external document types or executing HTML. */
    fun parse(xml: String, edition: Edition?=null): JSONArray {
        require(!xml.contains("<!DOCTYPE",ignoreCase=true))
        val parser=Xml.newPullParser()
        parser.setInput(StringReader(xml))
        val result=JSONArray()
        val seen=hashSetOf<String>()
        var item: JSONObject?=null
        var distance=Int.MAX_VALUE
        while (parser.next()!=XmlPullParser.END_DOCUMENT && result.length()<24) {
            if (parser.eventType==XmlPullParser.START_TAG) {
                val name=parser.name.substringAfter(':')
                if (name=="item") {
                    item=JSONObject()
                    distance=Int.MAX_VALUE
                    continue
                }
                val record=item ?: continue
                when (name) {
                    "source" -> {
                        record.put("origin",parser.getAttributeValue(null,"url").orEmpty())
                        record.put("source",parser.nextText().trim())
                    }
                    "title","link" -> if (!record.has(name)) record.put(name,parser.nextText().trim().take(4096))
                    "thumbnail","content","enclosure" -> {
                        val url=parser.getAttributeValue(null,"url").orEmpty()
                        val type=parser.getAttributeValue(null,"type").orEmpty()
                        val width=parser.getAttributeValue(null,"width")?.toIntOrNull() ?: 720
                        val score=kotlin.math.abs(width.coerceIn(0,20000)-480)
                        if (picture(url) && score<distance && (type.isEmpty() || type.startsWith("image/"))) {
                            record.put("photo",url)
                            distance=score
                        }
                    }
                }
            } else if (parser.eventType==XmlPullParser.END_TAG && parser.name=="item") {
                item?.let {
                    if (accepted(it,edition) && seen.add(it.optString("link"))) {
                        if (it.optString("source").isBlank()) it.put("source",edition?.name.orEmpty())
                        result.put(it)
                    }
                }
                item=null
            }
        }
        return result
    }
}
