package com.zzxxzzxxzx.zxlauncher.media_notify

import android.app.job.JobParameters
import android.app.job.JobService
import androidx.annotation.Keep
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@Keep
class NotificationDigestJobService : JobService() {

    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, _ -> },
    )
    private var activeJob: Job? = null

    override fun onStartJob(params: JobParameters?): Boolean {
        val appContext = applicationContext
        activeJob?.cancel()
        activeJob = scope.launch {
            try {
                runCatching { NotificationDigestScheduler.deliverDigestNow(appContext) }
                runCatching { NotificationDigestScheduler.sync(appContext) }
            } finally {
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        activeJob?.cancel()
        activeJob = null
        return false
    }
}
