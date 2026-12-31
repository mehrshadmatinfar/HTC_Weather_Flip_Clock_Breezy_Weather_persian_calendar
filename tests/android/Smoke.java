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
   long fresh=System.currentTimeMillis();
   c.getSharedPreferences("headlines",0).edit().putString("feed1",Headlines.INSTANCE.parse(read("google.xml")).toString()).putLong("when1",fresh).apply();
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
       RemoteViews partial=new RemoteViews(c.getPackageName(),s.getLayout());
       partial.setDisplayedChild(R.id.clock_area,0);partial.reapply(c,v);
       ViewFlipper flipper=v.findViewById(R.id.clock_area);
       assertNotNull(flipper.getCurrentView().getAnimation());
       assertSame(flipper.getInAnimation(),flipper.getCurrentView().getAnimation());
       flipper.getCurrentView().clearAnimation();
     } else assertEquals(4,((ViewGroup)v.findViewById(R.id.forecast_row)).getChildCount());
     shot(v,680,kind==WidgetKind.ONE?224:620,kind.name()+version);root.removeView(hostView);
   }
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
   go.invoke(a,1,new kotlin.Pair<>(WidgetKind.NEWS,0));shot(home,720,1420,"editor");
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
