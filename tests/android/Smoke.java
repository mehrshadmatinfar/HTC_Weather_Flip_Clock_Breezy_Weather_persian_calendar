package com.htc.widget.weatherclock.openmeteo;
import android.content.*;
import android.app.*;
import android.widget.*;
import android.view.*;
import android.graphics.*;
import java.io.*;
import java.nio.file.*;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.junit.*;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import org.json.*;
import com.htc.widget.weatherclock.R;
@RunWith(RobolectricTestRunner.class)
@Config(shadows={Smoke.PlatformAnimator.class},sdk={30,35},qualifiers="w360dp-h720dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Smoke {
 // The default Robolectric shadow skips animations. Exercise the platform implementation.
 @Implements(ViewAnimator.class) public static class PlatformAnimator extends org.robolectric.shadows.ShadowViewGroup {}
 static String read(String s) throws Exception {return new String(Files.readAllBytes(Paths.get(s)),"UTF-8");}
 static void shot(View v, int width, int height, String name) throws Exception {
   v.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.EXACTLY));
   v.layout(0,0,width,height);
   Bitmap img=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
   v.draw(new Canvas(img));try(FileOutputStream s=new FileOutputStream(name+".png")) {img.compress(Bitmap.CompressFormat.PNG,100,s);}
 }
 static int dimension(Context c,String key) {
   return c.getResources().getDimensionPixelSize(c.getResources().getIdentifier(key,"dimen",c.getPackageName()));
 }
 static void flip(Context c, FrameLayout root, JSONObject data, SharedPreferences p) throws Exception {
   int w=dimension(c,"weatherclock_digitalclock_width");
   int h=dimension(c,"weatherclock_base_margin_top")+dimension(c,"weatherclock_base_height");
   int previous=0,range=0;
   float font=0;
   assertEquals("off",ClockPrefs.INSTANCE.calendar(c,1));
   p.edit().putInt("hours",1).putInt("fx_test_code",3).apply();
   IconFx.setMode(c,IconFx.ALWAYS);
   JSONObject row=new JSONObject(data.toString()).put("curConditionId",3).put("curTempC","12")
        .put("highTempC","16").put("lowTempC","8");
   for (boolean dual:new boolean[]{false,true}) {
     if (dual) p.edit().putString("calendar1","persian").apply();
     RemoteViews rv=FlipPreview.INSTANCE.views(c,row,10,8);
     // Simulate the compound drawable installed by HTC's original city binder.
     rv.setTextViewCompoundDrawables(R.id.city_name,android.R.drawable.ic_menu_mylocation,0,0,0);
     WeatherBarStyle.apply(c,rv);
     IconFx.apply(c,rv);
     View v=rv.apply(c,root);
     shot(v,w,h,dual?"Flip-Dual":"Flip-Clock");
     TextView city=v.findViewById(R.id.city_name);
     assertNull(city.getCompoundDrawables()[0]);
     TextView date=v.findViewById(R.id.week_date_right);
     assertEquals(dual?View.VISIBLE:View.GONE,date.getVisibility());
     assertEquals(View.VISIBLE,v.findViewById(R.id.sun).getVisibility());
     assertEquals(View.GONE,v.findViewById(R.id.action_bar_spinner).getVisibility());
     assertEquals(View.GONE,v.findViewById(R.id.search_plate).getVisibility());
     if (android.os.Build.VERSION.SDK_INT>=31) {
       ProgressBar rays=v.findViewById(R.id.action_bar_title);
       assertEquals(View.VISIBLE,rays.getVisibility());
       android.graphics.drawable.Drawable halo=rays.getIndeterminateDrawable();
       Bitmap bounds=Bitmap.createBitmap(128,128,Bitmap.Config.ARGB_8888);
       halo.setBounds(0,0,128,128);
       halo.draw(new Canvas(bounds));
       int visible=0;
       for(int x=0;x<128;x++) for(int y=0;y<128;y++) {
         int alpha=Color.alpha(bounds.getPixel(x,y));
         if(Math.hypot(x-64,y-64)<36) assertEquals(0,alpha);
         if(alpha>0) visible++;
       }
       assertTrue(visible>0);
     }
     TextView temp=v.findViewById(R.id.temperature);
     int low=v.findViewById(R.id.high_low_temp).getHeight();
     if(!dual) {
       previous=temp.getHeight(); range=low; font=temp.getTextSize();
     } else {
       assertEquals("10 Dey",date.getText().toString());
       assertEquals(previous,temp.getHeight()+date.getHeight());
       assertEquals(range,low);
       assertTrue(font>1.5*temp.getTextSize());
     }
   }
   if (android.os.Build.VERSION.SDK_INT>=31) {
     IconFx.setMode(c,IconFx.HD2_ORIGINAL);
     RemoteViews original=FlipPreview.INSTANCE.views(c,row,10,8);
     IconFx.apply(c,original);
     View hd=original.apply(c,root);
     assertEquals(View.INVISIBLE,hd.findViewById(R.id.sun).getVisibility());
     assertEquals(View.GONE,hd.findViewById(R.id.action_bar_title).getVisibility());
     assertEquals(View.VISIBLE,hd.findViewById(R.id.spacer).getVisibility());
   }
   p.edit().putString("calendar1","off").putBoolean("persian_date",true).putInt("hours",2).apply();
   assertEquals("off",ClockPrefs.INSTANCE.calendar(c,1));
   FlipStyle.setClassic(c,true);
   IconFx.setMode(c,IconFx.OFF);
   RemoteViews original=FlipPreview.INSTANCE.views(c,row,22,18);
   IconFx.apply(c,original);
   View classic=original.apply(c,root);
   shot(classic,w,h,"Classic");
   assertEquals(View.GONE,classic.findViewById(R.id.week_date_right).getVisibility());
   assertEquals(View.GONE,classic.findViewById(R.id.digital_am_pm).getVisibility());
   assertEquals(View.GONE,classic.findViewById(R.id.action_bar_title).getVisibility());
   FlipStyle.setClassic(c,false);
   p.edit().remove("persian_date").apply();
   p.edit().remove("hours").remove("calendar1").remove("fx_test_code").remove("icon_fx_mode").apply();
 }
 static void sampleTiles(Context c, FrameLayout root) throws Exception {
   if (android.os.Build.VERSION.SDK_INT<31) return;
   boolean photos=new File("samples/gallery.json").isFile();
   JSONArray samples=photos?new JSONArray(read("samples/gallery.json")):Headlines.INSTANCE.parse(read("google.xml"));
   ByteArrayOutputStream fallback=new ByteArrayOutputStream();
   Bitmap blank=Bitmap.createBitmap(32,32,Bitmap.Config.ARGB_8888);
   blank.eraseColor(Color.rgb(25,124,134));
   blank.compress(Bitmap.CompressFormat.PNG,100,fallback);
   java.lang.reflect.Field field=Headlines.class.getDeclaredField("photos");
   field.setAccessible(true);
   android.util.LruCache<String,Bitmap> images=(android.util.LruCache<String,Bitmap>)field.get(null);
   for(int i=0;i<samples.length();i++){
     JSONObject story=samples.getJSONObject(i);
     boolean wide=i%3==0;
     if(!photos) story.put("photo","https://i.guim.co.uk/test/"+i+".jpg");
     images.put((wide?"w":"s")+story.getString("photo"),
        Headlines.INSTANCE.thumbnail(photos?Files.readAllBytes(Paths.get("samples/picture"+i)):fallback.toByteArray(),wide));
   }
   c.getSharedPreferences("metro_news",0).edit().putString("feed0",samples.toString())
       .putLong("when0",System.currentTimeMillis()).apply();
   WidgetStyle profile=new WidgetStyle(c,WidgetKind.NEWS,93);
   JSONObject row=new JSONObject("{curLocName:'Tehran',curConditionId:3,curTempC:12,highTempC:16,lowTempC:8}");
   RemoteViews widget=OneWidget.Companion.render(profile,row,340,400,false);
   android.appwidget.AppWidgetHostView host=new android.appwidget.AppWidgetHostView(c);
   root.addView(host);
   View header=widget.apply(c,host);
   host.addView(header);
   ListView list=header.findViewById(R.id.list);
   shot(header,680,800,"Metro");
   assertEquals(photos?4:6,list.getCount());
   assertTrue(list.getChildCount()>=2);
   assertNotNull(((ImageView)list.getChildAt(0).findViewById(R.id.image)).getDrawable());
   View pair=list.getChildAt(1);
   for(int index:new int[]{1,2}) {
     assertTrue(pair.findViewById(index==1?R.id.list_item:R.id.contentPanel).performClick());
     Intent story=org.robolectric.Shadows.shadowOf((Application)c).getNextStartedActivity();
     assertNotNull(story);
     assertEquals(StoryActivity.class.getName(),story.getComponent().getClassName());
     assertEquals(samples.getJSONObject(index).getString("link"),story.getStringExtra("url"));
   }
   int[] before=new int[2],after=new int[2];
   header.findViewById(R.id.weather_block).getLocationInWindow(before);
   list.setSelection(2);
   shot(header,680,800,"Metro-second");
   header.findViewById(R.id.weather_block).getLocationInWindow(after);
   assertArrayEquals(before,after);
   assertEquals(2,list.getFirstVisiblePosition());
   root.removeView(host);
 }
 static void checkFeeds(Context c, FrameLayout root) throws Exception {
   Headlines h=Headlines.INSTANCE;
   String xml="<rss xmlns:media='http://search.yahoo.com/mrss/'><channel>";
   for(String source:new String[]{"BBC News","CNN","Another outlet"}) {
      xml+="<item><title>Local news - "+source+"</title><source>"+source+"</source>"+
        "<link>https://news.google.com/articles/"+source.substring(0,2)+"</link></item>";
   }
   xml+="<item><title>Photo</title><link>https://www.theguardian.com/news/1</link>"+
     "<media:content width='460' url='https://i.guim.co.uk/test.jpg'/></item></channel></rss>";
   JSONArray clean=h.parse(xml);
   assertEquals(2,clean.length());
   assertEquals("Another outlet",clean.getJSONObject(0).getString("source"));
   assertEquals("https://i.guim.co.uk/test.jpg",clean.getJSONObject(1).getString("photo"));
   assertFalse(h.allowed("https://www.bbc.com/news"));
   assertFalse(h.allowed("https://edition.cnn.com/example"));
   assertFalse(h.allowed("https://example.com@news.google.com/news"));
   assertFalse(NewsSources.INSTANCE.picture("https://i.guim.co.uk.fake.example/news.jpg"));
   assertFalse(NewsSources.INSTANCE.picture("http://i.guim.co.uk/news.jpg"));
   View pair=h.tiles(c,1,h.parse(read("google.xml")),1,false).apply(c,root);
   assertEquals(View.VISIBLE,pair.findViewById(R.id.contentPanel).getVisibility());
   assertEquals("Test headline 1",((TextView)pair.findViewById(R.id.item_text)).getText().toString());
   assertEquals("Test headline 2",((TextView)pair.findViewById(R.id.title)).getText().toString());
   Bitmap swatch=Bitmap.createBitmap(32,32,Bitmap.Config.ARGB_8888);
   swatch.eraseColor(Color.CYAN);
   ByteArrayOutputStream bytes=new ByteArrayOutputStream();
   swatch.compress(Bitmap.CompressFormat.PNG,100,bytes);
   Bitmap preview=h.thumbnail(bytes.toByteArray(),true);
   assertEquals(312,preview.getWidth());
   assertTrue(Color.green(preview.getPixel(10,12))>Color.green(preview.getPixel(10,134)));
   if (new File("samples/feeds.tsv").isFile()) {
     for(String line:read("samples/feeds.tsv").trim().split("\n")) {
        String[] parts=line.split("\t");
        int idx=Integer.parseInt(parts[0]);
        JSONArray stories=NewsSources.INSTANCE.parse(read("samples/"+parts[1]+".xml"),NewsSources.INSTANCE.getEditions().get(idx));
        System.out.println("Source "+idx+" passed with "+stories.length()+" stories");
        assertTrue("Source "+idx,stories.length()>0);
     }
   }
 }
 @Test public void render() throws Exception {
   Context c=RuntimeEnvironment.getApplication();
   java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Asia/Tehran"));
   android.os.SystemClock.setCurrentTimeMillis(1798701300000L);
   assertTrue(Headlines.INSTANCE.parse(read("news.xml")).length()>1);
   assertTrue(Headlines.INSTANCE.parse(read("google.xml")).length()>1);
   assertFalse(Headlines.INSTANCE.allowed("https://news.google.com.bad.com/path"));
   JSONObject weather=WeatherSource.INSTANCE.fromOpen(new JSONObject(read("forecast.json")));
   assertEquals(7,weather.getJSONArray("daily").length());
   JSONObject place=new JSONObject("{\"id\":\"1\",\"name\":\"Tehran\",\"lat\":35.69,\"lon\":51.42,\"tz\":\"Asia/Tehran\"}");
   SharedPreferences p=c.getSharedPreferences("breezy",0);
   p.edit().putString("city_3",place.toString()).putInt("provider",3).putLong("attempt",System.currentTimeMillis()).putString("cache_id","3#1").putString("weather_cache",weather.toString()).apply();
   JSONObject row=BreezyWeather.toRow(c,WeatherSource.places(c).get(0),weather,"1","","");
   assertEquals("7",row.getString("curTempC"));
   assertEquals("45",row.getString("curTempF"));
   c.getSharedPreferences("openmeteo_weather",0).edit().putString("data",new JSONArray().put(row).toString()).apply();
   Forecast f=new Forecast(c,row,true);
   assertEquals(4,f.points(false,4).size());
   assertTrue(f.points(true,24).size()>=12);
   System.out.println("Dates: "+ClockPrefs.INSTANCE.format("persian","d MMMM",1798701300000L)+" / "+ClockPrefs.INSTANCE.format("chinese","MMMM d",1798701300000L));
   Activity host=Robolectric.buildActivity(Activity.class).setup().get();
   FrameLayout root=new FrameLayout(host);
   host.setTheme(android.R.style.Theme_Material_Light_NoActionBar); host.setContentView(root);
   flip(c,root,row,p);
   checkFeeds(c,root);
   long fresh=System.currentTimeMillis();
   c.getSharedPreferences("metro_news",0).edit().putString("feed1",Headlines.INSTANCE.parse(read("google.xml")).toString()).putLong("when1",fresh).apply();
   NewsService svc=Robolectric.buildService(NewsService.class).create().get();
   RemoteViewsService.RemoteViewsFactory rows=svc.onGetViewFactory(new Intent().putExtra("source",1));
   rows.onDataSetChanged();
   assertTrue(rows.getCount()>1);
   assertFalse(Headlines.INSTANCE.allowed("file:///data/local"));
   View story=rows.getViewAt(0).apply(c,root);
   assertFalse(((TextView)story.findViewById(R.id.item_text)).getText().toString().isEmpty());
   shot(story,680,232,"story");
   for(WidgetKind kind:WidgetKind.values())for(int version=0;version<2;version++){
     int id=version+1;
     c.getSharedPreferences("widget_"+id,0).edit().putInt("feed",1).putInt("layout",version).putInt("time",version+1).apply();
     WidgetStyle s=new WidgetStyle(c,kind,id);
     RemoteViews rv=OneWidget.Companion.render(s,row,340,kind==WidgetKind.ONE?112:310,false);
     android.appwidget.AppWidgetHostView hostView=new android.appwidget.AppWidgetHostView(host);
     root.addView(hostView);
     View v=rv.apply(c,hostView);
     hostView.addView(v);
     if(kind==WidgetKind.NEWS && android.os.Build.VERSION.SDK_INT>=31){
       ListView stories=v.findViewById(R.id.list);
       assertTrue(stories.getCount()>1);
     }
     if(kind!=WidgetKind.FULL){
       assertTrue(v.findViewById(R.id.weather_block).performClick());
       Intent opened=org.robolectric.Shadows.shadowOf((Application)c).getNextStartedActivity();
       assertNotNull(opened);
       assertEquals(LauncherActivity.class.getName(),opened.getComponent().getClassName());
       RemoteViews partial=new RemoteViews(c.getPackageName(),s.getLayout());
       partial.setDisplayedChild(R.id.clock_area,0);partial.reapply(c,v);
       ViewFlipper flipper=v.findViewById(R.id.clock_area);
       assertNotNull(flipper.getCurrentView().getAnimation());
       assertSame(flipper.getInAnimation(),flipper.getCurrentView().getAnimation());
       flipper.getCurrentView().clearAnimation();
     } else assertEquals(4,((ViewGroup)v.findViewById(R.id.forecast_row)).getChildCount());
     shot(v,680,kind==WidgetKind.ONE?224:620,kind.name()+version);root.removeView(hostView);
   }
   sampleTiles(c,root);
   SharedPreferences style1=c.getSharedPreferences("widget_1",0);
   style1.edit().putInt("style",1).apply();
   assertEquals(0,new WidgetStyle(c,WidgetKind.ONE,1).color());
   assertNotEquals(0,new WidgetStyle(c,WidgetKind.ONE,2).color());
   style1.edit().putInt("style",2).apply();
   WidgetStyle style=new WidgetStyle(c,WidgetKind.ONE,1);
   assertEquals(style.color(),style.color());
   LauncherActivity a=Robolectric.buildActivity(LauncherActivity.class).setup().get();
   View home=a.findViewById(android.R.id.content);
   shot(home,720,1420,"home");
   java.lang.reflect.Method go=a.getClass().getDeclaredMethod("navigate",int.class,kotlin.Pair.class);
   go.setAccessible(true);
   go.invoke(a,1,null);shot(home,720,1420,"widgets");
   go.invoke(a,3,null);shot(home,720,1420,"flip-editor");
   for(WidgetKind kind:WidgetKind.values()) {
      go.invoke(a,1,new kotlin.Pair<>(kind,0));
      shot(home,720,1420,kind==WidgetKind.NEWS?"editor":"menu-"+kind.name());
   }
   java.lang.reflect.Field clock=a.getClass().getDeclaredField("clock");clock.setAccessible(true);
   for(ClockMenu menu:ClockMenu.values()) {
      clock.set(a,menu);
      go.invoke(a,4,null);
      shot(home,720,1420,"menu-"+menu.name());
      android.os.Bundle opts=menu.options(c,78);
      assertEquals(78,opts.getInt("appWidgetId"));
      assertEquals("Current City",opts.getString("code_"));
      assertEquals(menu.getType(),opts.getInt("index"));
   }
   ClockMenu travel=ClockMenu.TRAVEL;
   travel.prefs(c,88).edit().putString("location1",place.toString()).apply();
   assertEquals("Asia/Tehran",travel.options(c,88).getString("timezone2_"));
   assertEquals("Current City",travel.options(c,89).getString("code2_"));
   go.invoke(a,2,null);shot(home,720,1420,"settings");
   p.edit().putInt("hours",1).apply();
   assertFalse(ClockPrefs.is24HourFormat(c));
   p.edit().putInt("hours",2).apply();
   assertTrue(ClockPrefs.is24HourFormat(c));
   p.edit().putString("calendar0","persian").putString("calendar1","chinese").apply();
   assertEquals("10 Dey",ClockPrefs.INSTANCE.format("persian","d MMMM",1798701300000L));
   assertTrue(ClockPrefs.INSTANCE.format("chinese","MMMM d",1798701300000L).contains("23"));
   go.invoke(a,0,null);
   java.lang.reflect.Field tab=a.getClass().getDeclaredField("tab");tab.setAccessible(true);
   tab.setInt(a,2);go.invoke(a,0,null);shot(home,720,1420,"days");
   tab.setInt(a,1);go.invoke(a,0,null);shot(home,720,1420,"hours");
   c.getSharedPreferences("openmeteo_weather",0).edit().remove("data").apply();
   p.edit().remove("city_3").apply();
   go.invoke(a,0,null);shot(home,720,1420,"empty");
   JSONObject acu=WeatherSource.INSTANCE.fromAccu(new JSONObject("{WeatherIcon:12,Temperature:{Metric:{Value:15}},RealFeelTemperature:{Metric:{Value:14}},Wind:{Speed:{Metric:{Value:16}},Direction:{Degrees:30}},Visibility:{Metric:{Value:5}},RelativeHumidity:60}"),
      new JSONArray("[{EpochDate:1798662600,Day:{Icon:3},Night:{Icon:33},Temperature:{Minimum:{Value:3},Maximum:{Value:16}}}]"),
      new JSONArray("[{WeatherIcon:12,Temperature:{Value:13},EpochDateTime:1798702200,IsDaylight:true}]"));
   assertEquals("rain",acu.getJSONObject("current").getString("weatherCode"));
   assertEquals(1,acu.getJSONArray("hourly").length());
   assertEquals("clear",acu.getJSONArray("daily").getJSONObject(0).getJSONObject("night").getString("weatherCode"));
 }
}
