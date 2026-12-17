package com.zzxxzzxxzx.zxlauncher.widgets.core

import android.app.job.JobParameters
import android.app.job.JobService
import android.os.PowerManager
import androidx.annotation.Keep
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

@Keep
class ZxWidgetUpdateJobService : JobService() {

    private var serviceScope: CoroutineScope? = null

    override fun onStartJob(params: JobParameters?): Boolean {
        if (params == null) return false
        val appContext = applicationContext

        // Cancel background work immediately if user has no placed widgets
        if (ZxWidgetRegistry.getAllActiveWidgetIds(appContext).isEmpty()) {
            WidgetUpdateScheduler.sync(appContext)
            return false
        }

        // Respect Battery Saver & Screen-Off Doze state
        val pm = appContext.getSystemService(PowerManager::class.java)
        if (pm != null && (pm.isPowerSaveMode || !pm.isInteractive)) {
            return false
        }

        serviceScope?.cancel()
        val scope = CoroutineScope(
            SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, _ -> },
        )
        serviceScope = scope
        scope.launch {
            try {
                runCatching {
                    WidgetUpdateScheduler.refreshAllWidgetsSuspend(
                        context = appContext,
                        onlyAutoEligible = true,
                        smartOnly = false,
                    )
                }
            } finally {
                runCatching { jobFinished(params, false) }
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        serviceScope?.cancel()
        serviceScope = null
        return false
    }

    override fun onDestroy() {
        serviceScope?.cancel()
        serviceScope = null
        super.onDestroy()
    }
}
