package com.htc.widget.weatherclock.openmeteo

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import com.htc.widget.weatherclock.util.WidgetUtils

/**
 * Binary entry point called by HTC's HtcClockSetting. No activity or menu is registered
 * under this name. Complete launcher placement directly, using the active forecast.
 */
object WeatherSettingsActivity {
    @JvmStatic fun redirect(activity: Activity, widgetType: Int): Boolean {
        val source = activity.intent
        val type = if (widgetType == -1) source?.getIntExtra("index",6) ?: 6 else widgetType
        val menu=ClockMenu.entries.firstOrNull { it.type==type || (type==3 && it==ClockMenu.TRAVEL) }
        if (menu==null && type !in 5..9) {
            activity.startActivity(Intent(activity,LauncherActivity::class.java).putExtra("flip",true))
            return true
        }
        val id = source?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,0) ?: 0
        if (id<=0 || source?.action?.startsWith("action_click_")==true) {
            val target=Intent(activity,LauncherActivity::class.java)
            if (menu==null) target.putExtra("flip",true)
            else target.putExtra("clock",menu.type).putExtra("clockId",id)
            activity.startActivity(target)
            return true
        }
        val manager = AppWidgetManager.getInstance(activity)
        val provider=manager.getAppWidgetInfo(id)?.provider
        if (provider?.packageName!=activity.packageName ||
            (menu!=null && provider!=menu.component(activity))) {
            activity.setResult(Activity.RESULT_CANCELED)
            return true
        }
        if (menu!=null) {
            activity.setResult(Activity.RESULT_OK,menu.bind(activity,id))
            OpenMeteoBridge.refreshWidgets(activity)
            return true
        }
        val city=Bundle().apply {
            putString("code_", "Current City")
            putBoolean("currentLocation", true)
            putInt("index",type)
            putInt(AppWidgetManager.EXTRA_APPWIDGET_ID,id)
        }
        val result=runCatching {
            WidgetUtils.updateWidgetOptions(activity,city,id,type)
            WidgetUtils.getBackupIntent(Intent().putExtras(city),id,type)
        }.getOrNull() ?: Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id)
        activity.setResult(Activity.RESULT_OK,result)
        activity.sendBroadcast(Intent("com.htc.sync.provider.weather.trigger.weatherwidget")
            .setPackage(activity.packageName))
        return true
    }
}
