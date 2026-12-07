package com.zzxxzzxxzx.zxlauncher.media_notify

import android.app.Activity
import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.annotation.Keep
import app.lawnchair.applock.AppLockManager
import com.zzxxzzxxzx.zxlauncher.tools.wellbeing.AppWellbeingStorage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Central NotificationListenerService for ZX Launcher Phase 2:
 * 1) Captures notifications from Biometric App Lock & Focus Mode apps into Notification Vault.
 * 2) Powers MediaSessionManager in NowPlayingMediaManager for the floating Now Playing Pill.
 *
 * Completely independent from AOSP's com.android.launcher3.notification.NotificationListener.
 */
@Keep
class ZXNotificationService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        _isServiceConnected.value = true
        MediaNotifyStorage.ensureLoaded(applicationContext)
        NowPlayingMediaManager.start(applicationContext)
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        _isServiceConnected.value = false
        NowPlayingMediaManager.stop()
    }

    override fun onDestroy() {
        _isServiceConnected.value = false
        NowPlayingMediaManager.stop()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return

        val notification = sbn.notification ?: return
        if (sbn.isOngoing || (notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) {
            return
        }

        val persisted = MediaNotifyStorage.ensureLoaded(applicationContext)
        if (!persisted.settings.notificationVaultEnabled) return

        val captureReason = resolveCaptureReason(applicationContext, pkg) ?: return

        val extras = notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = (
            extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
                ?: extras.getCharSequence(Notification.EXTRA_TEXT)
                ?: extras.getCharSequence(Notification.EXTRA_SUB_TEXT)
            )?.toString().orEmpty()

        if (title.isBlank() && text.isBlank()) return

        val appLabel = resolveAppLabel(applicationContext, pkg)
        MediaNotifyStorage.recordNotification(
            context = applicationContext,
            packageName = pkg,
            appLabel = appLabel,
            title = title,
            text = text,
            postedAtMillis = sbn.postTime.takeIf { it > 0L } ?: System.currentTimeMillis(),
            reason = captureReason,
        )

        if (persisted.settings.quietModeAutoSilence && sbn.isClearable) {
            runCatching { cancelNotification(sbn.key) }
        }
    }

    private fun resolveCaptureReason(context: Context, packageName: String): VaultCaptureReason? {
        if (AppLockManager.isAppLocked(context, packageName)) {
            return VaultCaptureReason.LOCKED_APP
        }
        val wellbeing = AppWellbeingStorage.ensureLoaded(context)
        if (wellbeing.focusModeEnabled && packageName in wellbeing.focusModePackages) {
            return VaultCaptureReason.FOCUS_MODE
        }
        return null
    }

    private fun resolveAppLabel(context: Context, packageName: String): String {
        return try {
            val info = context.packageManager.getApplicationInfo(packageName, 0)
            context.packageManager.getApplicationLabel(info).toString()
        } catch (_: PackageManager.NameNotFoundException) {
            packageName
        }
    }

    companion object {
        private val _isServiceConnected = MutableStateFlow(false)
        val isServiceConnected: StateFlow<Boolean> = _isServiceConnected.asStateFlow()

        @JvmStatic
        fun componentName(context: Context): ComponentName =
            ComponentName(context.applicationContext, ZXNotificationService::class.java)

        /**
         * Checks whether ZXNotificationService specifically is enabled in Android Notification Access.
         */
        @JvmStatic
        fun isNotificationAccessGranted(context: Context): Boolean {
            val enabledListeners = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners",
            ) ?: return false
            val target = componentName(context)
            val flattened = target.flattenToString()
            val shortFlattened = target.flattenToShortString()
            return enabledListeners.split(':').any { entry ->
                entry.equals(flattened, ignoreCase = true) ||
                    entry.equals(shortFlattened, ignoreCase = true)
            }
        }

        @JvmStatic
        fun openNotificationAccessSettings(context: Context) {
            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            runCatching { context.startActivity(intent) }
        }
    }
}
