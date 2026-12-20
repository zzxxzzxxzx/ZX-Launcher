package com.zzxxzzxxzx.zxlauncher.tiles

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.service.quicksettings.TileService
import androidx.annotation.Keep
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.android.launcher3.R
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

@Keep
data class CaffeineState(
    val isActive: Boolean = false,
    val selectedDurationMinutes: Int? = null,
    val remainingSeconds: Long = 0L,
)

@Keep
class CaffeineService : Service() {

    private val serviceScope = CoroutineScope(
        SupervisorJob() + Dispatchers.Main.immediate + CoroutineExceptionHandler { _, _ -> },
    )
    private var wakeLock: PowerManager.WakeLock? = null
    private var countdownJob: Job? = null
    private var screenOffReceiverRegistered = false
    private var autoOffOnScreenOff = true

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF && autoOffOnScreenOff) {
                stopCaffeineAndSelf()
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopCaffeineAndSelf()
                return START_NOT_STICKY
            }

            ACTION_START -> {
                val durationMinutes = intent.getIntExtra(
                    EXTRA_DURATION_MINUTES,
                    QuickTilesDataStore.DEFAULT_DURATIONS_MINUTES.first(),
                )
                autoOffOnScreenOff = intent.getBooleanExtra(EXTRA_AUTO_OFF_SCREEN_OFF, true)
                startCaffeine(durationMinutes)
            }

            else -> {
                stopCaffeineAndSelf()
                return START_NOT_STICKY
            }
        }
        return START_NOT_STICKY
    }

    private fun startCaffeine(durationMinutes: Int) {
        countdownJob?.cancel()
        countdownJob = null

        val isInfinite = durationMinutes == QuickTilesDataStore.DURATION_INFINITE
        val initialRemainingSeconds = if (isInfinite) 0L else durationMinutes.coerceAtLeast(1) * 60L
        val endWallTimeMs = if (isInfinite) 0L else System.currentTimeMillis() + initialRemainingSeconds * 1000L
        val endElapsedMs = if (isInfinite) 0L else android.os.SystemClock.elapsedRealtime() + initialRemainingSeconds * 1000L

        // Call startForeground first so Android 12+/14+ never throws ForegroundServiceDidNotStartInTimeException.
        ensureNotificationChannel()
        val notification = buildNotification(durationMinutes, initialRemainingSeconds, endWallTimeMs)
        runCatching { startForegroundCompat(notification) }.onFailure {
            stopCaffeineAndSelf()
            return
        }

        acquireScreenWakeLock(if (isInfinite) null else initialRemainingSeconds * 1000L)
        registerScreenOffReceiverIfNeeded()

        _state.value = CaffeineState(
            isActive = true,
            selectedDurationMinutes = durationMinutes,
            remainingSeconds = initialRemainingSeconds,
        )
        requestTileRefresh(this)

        if (!isInfinite) {
            countdownJob = serviceScope.launch {
                while (isActive) {
                    val remaining = ((endElapsedMs - android.os.SystemClock.elapsedRealtime() + 999L) / 1000L)
                        .coerceAtLeast(0L)
                    if (remaining <= 0L) {
                        stopCaffeineAndSelf()
                        return@launch
                    }
                    _state.value = CaffeineState(
                        isActive = true,
                        selectedDurationMinutes = durationMinutes,
                        remainingSeconds = remaining,
                    )
                    val stepSeconds = if (remaining > 60L) {
                        val mod = remaining % 15L
                        if (mod == 0L) 15L else mod
                    } else {
                        val mod = remaining % 10L
                        if (mod == 0L) 10L else mod
                    }
                    delay(minOf(stepSeconds, remaining) * 1000L)
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun acquireScreenWakeLock(timeoutMs: Long?) {
        releaseWakeLock()
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        runCatching {
            val lock = pm.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ON_AFTER_RELEASE,
                WAKELOCK_TAG,
            ).apply {
                setReferenceCounted(false)
            }
            if (timeoutMs != null && timeoutMs > 0L) {
                lock.acquire(timeoutMs + 5_000L)
            } else {
                lock.acquire()
            }
            wakeLock = lock
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            wakeLock?.let { lock ->
                if (lock.isHeld) {
                    lock.release()
                }
            }
        }
        wakeLock = null
    }

    private fun registerScreenOffReceiverIfNeeded() {
        if (screenOffReceiverRegistered) return
        runCatching {
            val filter = IntentFilter(Intent.ACTION_SCREEN_OFF)
            ContextCompat.registerReceiver(
                this,
                screenOffReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            screenOffReceiverRegistered = true
        }
    }

    private fun unregisterScreenOffReceiver() {
        if (!screenOffReceiverRegistered) return
        runCatching {
            unregisterReceiver(screenOffReceiver)
        }
        screenOffReceiverRegistered = false
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.qs_caffeine_notification_channel_name),
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description = getString(R.string.qs_caffeine_notification_channel_desc)
                    setShowBadge(false)
                    enableVibration(false)
                    setSound(null, null)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    private fun buildNotification(
        durationMinutes: Int,
        remainingSeconds: Long,
        endWallTimeMs: Long = 0L,
    ): Notification {
        val stopIntent = Intent(this, CaffeineService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            STOP_REQUEST_CODE,
            stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val isInfinite = durationMinutes == QuickTilesDataStore.DURATION_INFINITE
        val contentText = if (isInfinite) {
            getString(R.string.qs_caffeine_notification_infinite)
        } else {
            val formatted = QuickTilesDataStore.formatRemainingSubtitle(
                context = this,
                durationMinutes = durationMinutes,
                remainingSeconds = remainingSeconds,
            )
            getString(R.string.qs_caffeine_notification_remaining, formatted)
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_qs_caffeine)
            .setContentTitle(getString(R.string.qs_tile_caffeine_label))
            .setContentText(contentText)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .addAction(
                0,
                getString(R.string.qs_caffeine_action_stop),
                stopPendingIntent,
            )
        if (!isInfinite && endWallTimeMs > 0L) {
            builder
                .setWhen(endWallTimeMs)
                .setShowWhen(true)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
        }
        return builder.build()
    }

    private fun stopCaffeineAndSelf() {
        countdownJob?.cancel()
        countdownJob = null
        releaseWakeLock()
        unregisterScreenOffReceiver()
        _state.value = CaffeineState(isActive = false)
        runCatching {
            stopForeground(STOP_FOREGROUND_REMOVE)
        }
        requestTileRefresh(this)
        stopSelf()
    }

    override fun onDestroy() {
        countdownJob?.cancel()
        countdownJob = null
        releaseWakeLock()
        unregisterScreenOffReceiver()
        _state.value = CaffeineState(isActive = false)
        requestTileRefresh(this)
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val ACTION_START = "com.zzxxzzxxzx.zxlauncher.tiles.ACTION_CAFFEINE_START"
        private const val ACTION_STOP = "com.zzxxzzxxzx.zxlauncher.tiles.ACTION_CAFFEINE_STOP"
        private const val EXTRA_DURATION_MINUTES = "extra_duration_minutes"
        private const val EXTRA_AUTO_OFF_SCREEN_OFF = "extra_auto_off_screen_off"

        private const val CHANNEL_ID = "qs_caffeine_channel"
        private const val NOTIFICATION_ID = 41001
        private const val STOP_REQUEST_CODE = 41002
        private const val WAKELOCK_TAG = "Launcher:CaffeineWakeLock"

        private val _state = MutableStateFlow(CaffeineState())
        val state: StateFlow<CaffeineState> = _state.asStateFlow()

        fun start(context: Context, durationMinutes: Int, autoOffOnScreenOff: Boolean): Boolean {
            val appContext = context.applicationContext
            val intent = Intent(appContext, CaffeineService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_DURATION_MINUTES, durationMinutes)
                putExtra(EXTRA_AUTO_OFF_SCREEN_OFF, autoOffOnScreenOff)
            }
            return runCatching {
                ContextCompat.startForegroundService(appContext, intent)
                true
            }.getOrDefault(false)
        }

        fun stop(context: Context) {
            val appContext = context.applicationContext
            if (!_state.value.isActive) {
                requestTileRefresh(appContext)
                return
            }
            runCatching {
                appContext.stopService(Intent(appContext, CaffeineService::class.java))
            }
            _state.value = CaffeineState(isActive = false)
            requestTileRefresh(appContext)
        }

        fun requestTileRefresh(context: Context) {
            runCatching {
                TileService.requestListeningState(
                    context.applicationContext,
                    ComponentName(context.applicationContext, CaffeineTileService::class.java),
                )
            }
        }
    }
}
