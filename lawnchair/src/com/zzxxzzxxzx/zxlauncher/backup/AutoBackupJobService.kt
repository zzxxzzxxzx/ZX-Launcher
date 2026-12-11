package com.zzxxzzxxzx.zxlauncher.backup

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
 * Battery-efficient periodic [JobService] that creates automatic `.zxbackup`
 * snapshots in Downloads and enforces the 3-file retention policy.
 */
@Keep
class AutoBackupJobService : JobService() {

    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.w(TAG, "Unhandled error in AutoBackupJobService", throwable)
    }
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)
    private var runningJob: Job? = null

    override fun onStartJob(params: JobParameters?): Boolean {
        if (params == null) return false
        val appContext = applicationContext
        val config = AutoBackupStorage.ensureLoaded(appContext)
        if (!config.enabled) {
            AutoBackupScheduler.cancel(appContext)
            return false
        }

        val pm = appContext.getSystemService(PowerManager::class.java)
        if (pm?.isPowerSaveMode == true) {
            return false
        }

        runningJob?.cancel()
        runningJob = serviceScope.launch {
            try {
                AutoBackupExecutor.performAutoBackup(appContext)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.w(TAG, "Scheduled auto-backup failed", e)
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
        private const val TAG = "AutoBackupJobService"
    }
}

@Keep
object AutoBackupScheduler {

    const val JOB_ID_AUTO_BACKUP = 74105

    fun sync(context: Context) {
        val appContext = context.applicationContext
        val config = AutoBackupStorage.ensureLoaded(appContext)
        if (config.enabled) {
            schedule(appContext, config.frequency, forceReschedule = false)
        } else {
            cancel(appContext)
        }
    }

    fun reschedule(context: Context, frequency: AutoBackupFrequency) {
        schedule(context.applicationContext, frequency, forceReschedule = true)
    }

    fun schedule(
        context: Context,
        frequency: AutoBackupFrequency,
        forceReschedule: Boolean = false,
    ) {
        val appContext = context.applicationContext
        val scheduler = appContext.getSystemService(JobScheduler::class.java) ?: return

        if (!forceReschedule && scheduler.getPendingJob(JOB_ID_AUTO_BACKUP) != null) {
            return
        }

        val jobInfo = JobInfo.Builder(
            JOB_ID_AUTO_BACKUP,
            ComponentName(appContext, AutoBackupJobService::class.java),
        )
            .setPeriodic(frequency.intervalMillis, frequency.flexMillis)
            .setPersisted(true)
            .setRequiresBatteryNotLow(true)
            .build()

        runCatching {
            scheduler.schedule(jobInfo)
        }
    }

    fun cancel(context: Context) {
        val appContext = context.applicationContext
        val scheduler = appContext.getSystemService(JobScheduler::class.java) ?: return
        runCatching {
            scheduler.cancel(JOB_ID_AUTO_BACKUP)
        }
    }
}
