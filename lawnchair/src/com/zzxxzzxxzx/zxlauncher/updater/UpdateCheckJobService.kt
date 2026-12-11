package com.zzxxzzxxzx.zxlauncher.updater

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.os.PowerManager
import android.util.Log
import androidx.annotation.Keep
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Battery-efficient background [JobService] that periodically checks GitHub Releases
 * for ZX Launcher updates when connected to a network and posts a notification
 * if a new version is found.
 */
@Keep
class UpdateCheckJobService : JobService() {

    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.w(TAG, "Unhandled error in UpdateCheckJobService", throwable)
    }
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)
    private var runningJob: Job? = null

    override fun onStartJob(params: JobParameters?): Boolean {
        if (params == null) return false
        val appContext = applicationContext

        if (!UpdatePreferences.isNotificationsEnabled(appContext)) {
            UpdateCheckScheduler.cancel(appContext)
            return false
        }

        val pm = appContext.getSystemService(PowerManager::class.java)
        if (pm?.isPowerSaveMode == true) {
            return false
        }

        runningJob?.cancel()
        runningJob = serviceScope.launch {
            try {
                val includePreReleases = UpdatePreferences.getIncludePreReleases(appContext)
                val result = GitHubUpdateRepository.checkForUpdate(
                    includePreReleases = includePreReleases,
                )
                UpdatePreferences.setLastCheckedMillis(appContext, System.currentTimeMillis())

                if (result is UpdateCheckResult.UpdateAvailable) {
                    UpdateNotificationHelper.notifyIfNewVersion(appContext, result.release)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.w(TAG, "Background update check failed", e)
            } finally {
                runCatching { jobFinished(params, false) }
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        runningJob?.cancel()
        runningJob = null
        return true
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    companion object {
        private const val TAG = "UpdateCheckJobService"
    }
}

@Keep
object UpdateCheckScheduler {

    const val JOB_ID_UPDATE_CHECK = 74099
    private const val PERIOD_MILLIS = 12L * 60L * 60L * 1000L // 12 hours
    private const val FLEX_MILLIS = 2L * 60L * 60L * 1000L // 2 hours flex

    fun sync(context: Context) {
        val appContext = context.applicationContext
        if (UpdatePreferences.isNotificationsEnabled(appContext)) {
            schedule(appContext)
        } else {
            cancel(appContext)
        }
    }

    fun schedule(context: Context) {
        val appContext = context.applicationContext
        val scheduler = appContext.getSystemService(JobScheduler::class.java) ?: return
        UpdateNotificationHelper.ensureChannel(appContext)

        if (scheduler.getPendingJob(JOB_ID_UPDATE_CHECK) != null) {
            return
        }

        val jobInfo = JobInfo.Builder(
            JOB_ID_UPDATE_CHECK,
            ComponentName(appContext, UpdateCheckJobService::class.java),
        )
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setRequiresBatteryNotLow(true)
            .setPeriodic(PERIOD_MILLIS, FLEX_MILLIS)
            .setPersisted(true)
            .build()

        runCatching {
            scheduler.schedule(jobInfo)
        }
    }

    fun cancel(context: Context) {
        val appContext = context.applicationContext
        val scheduler = appContext.getSystemService(JobScheduler::class.java) ?: return
        runCatching {
            scheduler.cancel(JOB_ID_UPDATE_CHECK)
        }
    }
}
