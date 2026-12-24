package com.zzxxzzxxzx.zxlauncher.widgets.core

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import com.zzxxzzxxzx.zxlauncher.widgets.providers.ZxAnalogClockWidgetProvider
import com.zzxxzzxxzx.zxlauncher.widgets.providers.ZxBatteryGaugeWidgetProvider
import com.zzxxzzxxzx.zxlauncher.widgets.providers.ZxCalendarCardWidgetProvider
import com.zzxxzzxxzx.zxlauncher.widgets.providers.ZxHabitCountdownWidgetProvider
import com.zzxxzzxxzx.zxlauncher.widgets.providers.ZxNowPlayingWidgetProvider
import com.zzxxzzxxzx.zxlauncher.widgets.providers.ZxQuickNoteWidgetProvider
import com.zzxxzzxxzx.zxlauncher.widgets.providers.ZxQuickTogglesWidgetProvider
import com.zzxxzzxxzx.zxlauncher.widgets.providers.ZxScreenTimeWidgetProvider
import com.zzxxzzxxzx.zxlauncher.widgets.providers.ZxSearchPillWidgetProvider
import com.zzxxzzxxzx.zxlauncher.widgets.providers.ZxSmartStackWidgetProvider
import com.zzxxzzxxzx.zxlauncher.widgets.providers.ZxSystemMonitorWidgetProvider
import com.zzxxzzxxzx.zxlauncher.widgets.providers.ZxVerticalClockWidgetProvider

object ZxWidgetRegistry {

    val allProviders: List<Class<out BaseZxWidgetProvider>> = listOf(
        ZxAnalogClockWidgetProvider::class.java,
        ZxVerticalClockWidgetProvider::class.java,
        ZxSearchPillWidgetProvider::class.java,
        ZxSystemMonitorWidgetProvider::class.java,
        ZxQuickTogglesWidgetProvider::class.java,
        ZxCalendarCardWidgetProvider::class.java,
        ZxQuickNoteWidgetProvider::class.java,
        ZxBatteryGaugeWidgetProvider::class.java,
        ZxScreenTimeWidgetProvider::class.java,
        ZxHabitCountdownWidgetProvider::class.java,
        ZxNowPlayingWidgetProvider::class.java,
        ZxSmartStackWidgetProvider::class.java,
    )

    fun getAllActiveWidgetIds(context: Context): List<Pair<Class<out BaseZxWidgetProvider>, IntArray>> {
        val manager = AppWidgetManager.getInstance(context) ?: return emptyList()
        return allProviders.mapNotNull { providerClass ->
            val ids = manager.getAppWidgetIds(ComponentName(context, providerClass))
            if (ids.isNotEmpty()) providerClass to ids else null
        }
    }

    fun hasAnyActiveWidgets(context: Context): Boolean {
        return getAllActiveWidgetIds(context).isNotEmpty()
    }

    fun resolveProviderForWidget(
        context: Context,
        appWidgetId: Int,
    ): Class<out BaseZxWidgetProvider>? {
        val info = AppWidgetManager.getInstance(context)?.getAppWidgetInfo(appWidgetId) ?: return null
        val className = info.provider.className
        return allProviders.firstOrNull { it.name == className }
    }
}
