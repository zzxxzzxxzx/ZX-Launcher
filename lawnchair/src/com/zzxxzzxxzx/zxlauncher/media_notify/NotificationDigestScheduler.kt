package com.zzxxzzxxzx.zxlauncher.media_notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.annotation.Keep
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.android.launcher3.R
import java.util.Calendar

/**
 * Zero-idle-drain single-shot JobScheduler coordinator for Scheduled Notification Digest.
 * Schedules only the next upcoming slot when Digest is enabled with at least one batched app.
 */
@Keep
object NotificationDigestScheduler {

    const val JOB_ID_NOTIFICATION_DIGEST = 74112
    const val CHANNEL_ID = "zx_notification_digest"
    const val NOTIFICATION_ID = 74113
    private const val FLEX_DEADLINE_MS = 15 * 60_000L

    @JvmStatic
    fun sync(context: Context) {
        val appContext = context.applicationContext
        val scheduler = appContext.getSystemService(JobScheduler::class.java) ?: return
        val settings = MediaNotifyStorage.ensureLoaded(appContext).settings
        if (!settings.digestEnabled || settings.digestPackages.isEmpty() || settings.digestScheduleMinutes.isEmpty()) {
            runCatching { scheduler.cancel(JOB_ID_NOTIFICATION_DIGEST) }
            return
        }

        val cal = Calendar.getInstance()
        val nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val nowSeconds = cal.get(Calendar.SECOND)
        val delayMs = NotificationDigestHelper.computeNextDigestDelayMs(
            nowMinutesOfDay = nowMinutes,
            nowSecondOfMinute = nowSeconds,
            scheduleMinutes = settings.digestScheduleMinutes,
        )
        if (delayMs == null) {
            runCatching { scheduler.cancel(JOB_ID_NOTIFICATION_DIGEST) }
            return
        }

        val jobInfo = JobInfo.Builder(
            JOB_ID_NOTIFICATION_DIGEST,
            ComponentName(appContext, NotificationDigestJobService::class.java),
        )
            .setMinimumLatency(delayMs)
            .setOverrideDeadline(delayMs + FLEX_DEADLINE_MS)
            .setPersisted(true)
            .build()

        runCatching { scheduler.schedule(jobInfo) }
    }

    @JvmStatic
    fun deliverDigestNow(context: Context): Int {
        val appContext = context.applicationContext
        val persisted = MediaNotifyStorage.ensureLoaded(appContext)
        val undelivered = NotificationDigestHelper.collectUndeliveredDigestEntries(
            entries = persisted.entries,
            lastDeliveredAtMillis = persisted.settings.lastDigestDeliveredAtMillis,
        )
        if (undelivered.isEmpty()) return 0

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return 0
        }

        ensureChannel(appContext)
        val lines = NotificationDigestHelper.buildDigestSummaryLines(undelivered, maxLines = 5)
        val openVaultIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("zxlauncher://settings/notification-vault"),
        ).apply {
            `package` = appContext.packageName
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val pendingIntent = PendingIntent.getActivity(
            appContext,
            NOTIFICATION_ID,
            openVaultIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val inboxStyle = NotificationCompat.InboxStyle()
            .setBigContentTitle(appContext.getString(R.string.zx_digest_notification_title, undelivered.size))
        lines.forEach { inboxStyle.addLine(it) }
        if (undelivered.size > lines.size) {
            inboxStyle.setSummaryText(
                appContext.getString(R.string.zx_digest_notification_more, undelivered.size - lines.size),
            )
        }

        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_home)
            .setContentTitle(appContext.getString(R.string.zx_digest_notification_title, undelivered.size))
            .setContentText(lines.firstOrNull().orEmpty())
            .setStyle(inboxStyle)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        val posted = runCatching {
            NotificationManagerCompat.from(appContext).notify(NOTIFICATION_ID, notification)
        }.isSuccess
        if (!posted) return 0

        MediaNotifyStorage.updateSettings(appContext) {
            it.copy(lastDigestDeliveredAtMillis = System.currentTimeMillis())
        }
        return undelivered.size
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.zx_digest_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.zx_digest_enable_desc)
        }
        nm.createNotificationChannel(channel)
    }
}
