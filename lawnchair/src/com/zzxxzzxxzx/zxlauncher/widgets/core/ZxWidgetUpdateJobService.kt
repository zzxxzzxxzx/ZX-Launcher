package com.zzxxzzxxzx.zxlauncher.widgets.core

import android.app.job.JobParameters
import android.app.job.JobService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class ZxWidgetUpdateJobService : JobService() {

    private var serviceScope: CoroutineScope? = null

    override fun onStartJob(params: JobParameters): Boolean {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        serviceScope = scope
        scope.launch {
            runCatching {
                WidgetUpdateScheduler.refreshAllWidgets(
                    context = applicationContext,
                    onlyAutoEligible = true,
                    smartOnly = false,
                )
            }
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        serviceScope?.cancel()
        serviceScope = null
        return false
    }
}
