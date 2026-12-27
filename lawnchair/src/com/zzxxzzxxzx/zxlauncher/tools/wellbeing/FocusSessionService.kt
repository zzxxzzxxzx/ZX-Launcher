package com.zzxxzzxxzx.zxlauncher.tools.wellbeing

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.service.quicksettings.TileService
import androidx.annotation.Keep
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.media_notify.MediaNotifyStorage
import com.zzxxzzxxzx.zxlauncher.tiles.CaffeineService
import com.zzxxzzxxzx.zxlauncher.tiles.FocusSessionTileService
import com.zzxxzzxxzx.zxlauncher.widgets.core.WidgetUpdateScheduler
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Zero-idle-drain foreground timer service for Focus Session / Deep Work Mode.
 * Only runs while a session is active or paused; snapshots and restores prior wellbeing settings
 * cleanly on finish or cancel, then stops itself immediately.
 */
@Keep
class FocusSessionService : Service() {

    private val serviceScope = CoroutineScope(
        SupervisorJob() + Dispatchers.Main.immediate + CoroutineExceptionHandler { _, _ -> },
    )

    private var timerJob: Job? = null
    private var endElapsedMs: Long = 0L
    private var lastWidgetPushElapsedMs: Long = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val durationMinutes = FocusSessionPolicy.clampDurationMinutes(
                    intent.getIntExtra(EXTRA_DURATION_MINUTES, 25),
                )
                val config = FocusSessionConfig(
                    durationMinutes = durationMinutes,
                    enableFocusMode = intent.getBooleanExtra(EXTRA_ENABLE_FOCUS_MODE, true),
                    enableMindfulLaunch = intent.getBooleanExtra(EXTRA_ENABLE_MINDFUL_LAUNCH, true),
                    silenceNotifications = intent.getBooleanExtra(EXTRA_SILENCE_NOTIFS, true),
                    keepScreenAwake = intent.getBooleanExtra(EXTRA_KEEP_SCREEN_AWAKE, false),
                )
                beginSession(config)
            }
            ACTION_PAUSE -> pauseCurrentSession()
            ACTION_RESUME -> resumeCurrentSession()
            ACTION_STOP -> finishSession(completed = false)
            else -> {
                if (!_state.value.isActive) {
                    stopSelf()
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun beginSession(config: FocusSessionConfig) {
        timerJob?.cancel()
        timerJob = null

        val current = _state.value
        val snapshot = if (current.isActive && current.snapshot != null) {
            current.snapshot
        } else {
            val wellbeing = AppWellbeingStorage.ensureLoaded(this)
            val notify = MediaNotifyStorage.ensureLoaded(this).settings
            FocusSessionSnapshot(
                priorFocusModeEnabled = wellbeing.focusModeEnabled,
                priorMindfulLaunchEnabled = wellbeing.mindfulLaunchEnabled,
                priorQuietAutoSilence = notify.quietModeAutoSilence,
            )
        }

        FocusSessionStorage.saveLastConfig(this, config)
        if (config.enableFocusMode) {
            AppWellbeingStorage.setFocusModeEnabled(this, true)
        }
        if (config.enableMindfulLaunch) {
            AppWellbeingStorage.setMindfulLaunchEnabled(this, true)
        }
        if (config.silenceNotifications) {
            MediaNotifyStorage.updateSettings(this) {
                it.copy(quietModeAutoSilence = true)
            }
        }
        if (config.keepScreenAwake) {
            CaffeineService.start(this, config.durationMinutes, autoOffOnScreenOff = true)
        }

        val totalSeconds = config.durationMinutes * 60L
        endElapsedMs = SystemClock.elapsedRealtime() + totalSeconds * 1000L
        _state.value = FocusSessionState(
            isRunning = true,
            isPaused = false,
            totalSeconds = totalSeconds,
            remainingSeconds = totalSeconds,
            startedAtWallMs = System.currentTimeMillis(),
            config = config,
            snapshot = snapshot,
            shieldedNotificationCount = 0,
        )

        ensureChannels()
        val notification = buildOngoingNotification(_state.value)
        runCatching { startForegroundCompat(notification) }.onFailure {
            restoreSnapshot(snapshot)
            _state.value = FocusSessionState()
            stopSelf()
            return
        }

        notifySurfaces(this)
        startCountdownLoop()
    }

    private fun pauseCurrentSession() {
        val current = _state.value
        if (!current.isRunning || current.isPaused) return
        timerJob?.cancel()
        timerJob = null
        val remaining = ((endElapsedMs - SystemClock.elapsedRealtime() + 999L) / 1000L)
            .coerceAtLeast(1L)
        _state.value = current.copy(
            isRunning = false,
            isPaused = true,
            remainingSeconds = remaining,
        )
        updateOngoingNotification(_state.value)
        notifySurfaces(this)
    }

    private fun resumeCurrentSession() {
        val current = _state.value
        if (!current.isPaused || current.remainingSeconds <= 0L) return
        endElapsedMs = SystemClock.elapsedRealtime() + current.remainingSeconds * 1000L
        _state.value = current.copy(
            isRunning = true,
            isPaused = false,
        )
        updateOngoingNotification(_state.value)
        notifySurfaces(this)
        startCountdownLoop()
    }

    private fun startCountdownLoop() {
        timerJob?.cancel()
        lastWidgetPushElapsedMs = SystemClock.elapsedRealtime()
        timerJob = serviceScope.launch {
            while (isActive) {
                val remaining = ((endElapsedMs - SystemClock.elapsedRealtime() + 999L) / 1000L)
                    .coerceAtLeast(0L)
                val current = _state.value
                if (!current.isRunning) return@launch
                if (remaining <= 0L) {
                    finishSession(completed = true)
                    return@launch
                }
                val updated = current.copy(remainingSeconds = remaining)
                _state.value = updated
                updateOngoingNotification(updated)

                val nowElapsed = SystemClock.elapsedRealtime()
                if (nowElapsed - lastWidgetPushElapsedMs >= WIDGET_REFRESH_INTERVAL_MS) {
                    lastWidgetPushElapsedMs = nowElapsed
                    notifySurfaces(this@FocusSessionService)
                }
                delay(1000L)
            }
        }
    }

    private fun finishSession(completed: Boolean) {
        timerJob?.cancel()
        timerJob = null

        val current = _state.value
        val elapsedSeconds = (current.totalSeconds - current.remainingSeconds).coerceAtLeast(0L)
        val focusedMinutes = if (completed) {
            current.config.durationMinutes
        } else {
            TimeUnit.SECONDS.toMinutes(elapsedSeconds).toInt()
        }

        if (current.config.keepScreenAwake) {
            CaffeineService.stop(this)
        }
        current.snapshot?.let { restoreSnapshot(it) }

        val shouldRecord = completed || focusedMinutes >= FocusSessionPolicy.MIN_PARTIAL_RECORD_MINUTES
        if (shouldRecord && focusedMinutes > 0) {
            FocusSessionStorage.recordCompleted(this, focusedMinutes)
        }
        if (completed) {
            postCompletionNotification(focusedMinutes, current.shieldedNotificationCount)
        }

        _state.value = FocusSessionState()
        notifySurfaces(this)
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        stopSelf()
    }

    private fun restoreSnapshot(snapshot: FocusSessionSnapshot) {
        AppWellbeingStorage.setFocusModeEnabled(this, snapshot.priorFocusModeEnabled)
        AppWellbeingStorage.setMindfulLaunchEnabled(this, snapshot.priorMindfulLaunchEnabled)
        MediaNotifyStorage.updateSettings(this) {
            it.copy(quietModeAutoSilence = snapshot.priorQuietAutoSilence)
        }
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID_ONGOING,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIFICATION_ID_ONGOING, notification)
        }
    }

    private fun ensureChannels() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL_ONGOING) == null) {
            val channel = NotificationChannel(
                CHANNEL_ONGOING,
                getString(R.string.zx_focus_session_title),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                setShowBadge(false)
                description = getString(R.string.zx_focus_session_subtitle)
            }
            nm.createNotificationChannel(channel)
        }
        if (nm.getNotificationChannel(CHANNEL_SUMMARY) == null) {
            val channel = NotificationChannel(
                CHANNEL_SUMMARY,
                getString(R.string.zx_focus_session_done_title),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                setShowBadge(true)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildOngoingNotification(session: FocusSessionState): Notification {
        val openIntent = Intent(this, FocusSessionActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val contentPi = PendingIntent.getActivity(
            this,
            RC_CONTENT,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val pauseResumeAction = if (session.isPaused) ACTION_RESUME else ACTION_PAUSE
        val pauseResumeLabel = getString(
            if (session.isPaused) R.string.zx_focus_session_resume else R.string.zx_focus_session_pause,
        )
        val pauseResumePi = PendingIntent.getService(
            this,
            RC_PAUSE_RESUME,
            Intent(this, FocusSessionService::class.java).apply { action = pauseResumeAction },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stopPi = PendingIntent.getService(
            this,
            RC_STOP,
            Intent(this, FocusSessionService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val formattedTime = FocusSessionPolicy.formatRemainingMmSs(session.remainingSeconds)
        val title = if (session.isPaused) {
            getString(R.string.zx_focus_session_notif_paused, formattedTime)
        } else {
            getString(R.string.zx_focus_session_notif_running, formattedTime)
        }
        val body = if (session.shieldedNotificationCount > 0) {
            getString(R.string.zx_focus_session_notif_shielded, session.shieldedNotificationCount)
        } else {
            getString(R.string.zx_focus_session_subtitle)
        }
        return NotificationCompat.Builder(this, CHANNEL_ONGOING)
            .setSmallIcon(R.drawable.ic_qs_focus_session)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(contentPi)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setProgress(
                100,
                FocusSessionPolicy.progressPercent(session.totalSeconds, session.remainingSeconds),
                false,
            )
            .addAction(0, pauseResumeLabel, pauseResumePi)
            .addAction(0, getString(R.string.zx_focus_session_stop), stopPi)
            .build()
    }

    private fun updateOngoingNotification(session: FocusSessionState) {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        runCatching { nm.notify(NOTIFICATION_ID_ONGOING, buildOngoingNotification(session)) }
    }

    private fun postCompletionNotification(minutes: Int, shieldedCount: Int) {
        ensureChannels()
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val targetUri = if (shieldedCount > 0) {
            "zxlauncher://settings/notification-vault"
        } else {
            "zxlauncher://settings/weekly-usage-report"
        }
        val tapIntent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUri)).apply {
            `package` = packageName
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val tapPi = PendingIntent.getActivity(
            this,
            RC_DONE,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val body = if (shieldedCount > 0) {
            getString(R.string.zx_focus_session_done_body_shielded, minutes, shieldedCount)
        } else {
            getString(R.string.zx_focus_session_done_body, minutes)
        }
        val notification = NotificationCompat.Builder(this, CHANNEL_SUMMARY)
            .setSmallIcon(R.drawable.ic_qs_focus_session)
            .setContentTitle(getString(R.string.zx_focus_session_done_title))
            .setContentText(body)
            .setContentIntent(tapPi)
            .setAutoCancel(true)
            .build()
        runCatching { nm.notify(NOTIFICATION_ID_SUMMARY, notification) }
    }

    override fun onDestroy() {
        timerJob?.cancel()
        val current = _state.value
        if (current.isActive) {
            current.snapshot?.let { restoreSnapshot(it) }
            _state.value = FocusSessionState()
            notifySurfaces(this)
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.zzxxzzxxzx.zxlauncher.focus.ACTION_START"
        const val ACTION_PAUSE = "com.zzxxzzxxzx.zxlauncher.focus.ACTION_PAUSE"
        const val ACTION_RESUME = "com.zzxxzzxxzx.zxlauncher.focus.ACTION_RESUME"
        const val ACTION_STOP = "com.zzxxzzxxzx.zxlauncher.focus.ACTION_STOP"

        const val EXTRA_DURATION_MINUTES = "extra_duration_minutes"
        const val EXTRA_ENABLE_FOCUS_MODE = "extra_enable_focus_mode"
        const val EXTRA_ENABLE_MINDFUL_LAUNCH = "extra_enable_mindful_launch"
        const val EXTRA_SILENCE_NOTIFS = "extra_silence_notifs"
        const val EXTRA_KEEP_SCREEN_AWAKE = "extra_keep_screen_awake"

        private const val CHANNEL_ONGOING = "zx_focus_session_ongoing"
        private const val CHANNEL_SUMMARY = "zx_focus_session_summary"
        private const val NOTIFICATION_ID_ONGOING = 74201
        private const val NOTIFICATION_ID_SUMMARY = 74202
        private const val WIDGET_REFRESH_INTERVAL_MS = 15_000L

        private const val RC_CONTENT = 7421
        private const val RC_PAUSE_RESUME = 7422
        private const val RC_STOP = 7423
        private const val RC_DONE = 7424

        private val _state = MutableStateFlow(FocusSessionState())
        val state: StateFlow<FocusSessionState> = _state.asStateFlow()

        @JvmStatic
        fun startSession(context: Context, config: FocusSessionConfig = FocusSessionConfig()) {
            val appContext = context.applicationContext
            val intent = Intent(appContext, FocusSessionService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_DURATION_MINUTES, FocusSessionPolicy.clampDurationMinutes(config.durationMinutes))
                putExtra(EXTRA_ENABLE_FOCUS_MODE, config.enableFocusMode)
                putExtra(EXTRA_ENABLE_MINDFUL_LAUNCH, config.enableMindfulLaunch)
                putExtra(EXTRA_SILENCE_NOTIFS, config.silenceNotifications)
                putExtra(EXTRA_KEEP_SCREEN_AWAKE, config.keepScreenAwake)
            }
            runCatching { ContextCompat.startForegroundService(appContext, intent) }
        }

        @JvmStatic
        fun pauseSession(context: Context) {
            val appContext = context.applicationContext
            runCatching {
                appContext.startService(
                    Intent(appContext, FocusSessionService::class.java).apply { action = ACTION_PAUSE },
                )
            }
        }

        @JvmStatic
        fun resumeSession(context: Context) {
            val appContext = context.applicationContext
            runCatching {
                appContext.startService(
                    Intent(appContext, FocusSessionService::class.java).apply { action = ACTION_RESUME },
                )
            }
        }

        @JvmStatic
        fun stopSession(context: Context) {
            val appContext = context.applicationContext
            runCatching {
                appContext.startService(
                    Intent(appContext, FocusSessionService::class.java).apply { action = ACTION_STOP },
                )
            }
        }

        @JvmStatic
        fun recordShieldedNotification() {
            val current = _state.value
            if (!current.isRunning) return
            _state.value = current.copy(
                shieldedNotificationCount = current.shieldedNotificationCount + 1,
            )
        }

        @JvmStatic
        fun notifySurfaces(context: Context) {
            val appContext = context.applicationContext
            WidgetUpdateScheduler.refreshScreenTimeWidgetsAsync(appContext)
            runCatching {
                TileService.requestListeningState(
                    appContext,
                    ComponentName(appContext, FocusSessionTileService::class.java),
                )
            }
        }
    }
}
