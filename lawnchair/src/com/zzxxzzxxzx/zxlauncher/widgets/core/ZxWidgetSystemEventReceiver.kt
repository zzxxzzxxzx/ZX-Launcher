package com.zzxxzzxxzx.zxlauncher.widgets.core

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.annotation.Keep
import app.lawnchair.widget.zxglance.ZxMinimalGlanceProvider

/**
 * Centralized non-exported receiver for power and package-replaced events so all 12 widgets
 * refresh exactly once instead of firing 12 duplicate broadcasts per event.
 */
@Keep
class ZxWidgetSystemEventReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_POWER_CONNECTED,
            Intent.ACTION_POWER_DISCONNECTED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            -> {
                val appContext = context.applicationContext
                val pendingResult = runCatching { goAsync() }.getOrNull()
                WidgetUpdateScheduler.runAsyncWithPendingResult(pendingResult) {
                    WidgetUpdateScheduler.syncSuspend(appContext)
                    runCatching { ZxMinimalGlanceProvider.ensureBatteryMonitorRegistered(appContext) }
                    WidgetUpdateScheduler.refreshAllWidgetsSuspend(
                        context = appContext,
                        onlyAutoEligible = true,
                    )
                }
            }
        }
    }
}
