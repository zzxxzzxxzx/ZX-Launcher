package com.zzxxzzxxzx.zxlauncher.media_notify

import android.app.Activity
import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.session.MediaSessionManager
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.annotation.Keep
import app.lawnchair.applock.AppLockManager
import com.zzxxzzxxzx.zxlauncher.effects.EdgeGlowController
import com.zzxxzzxxzx.zxlauncher.effects.ZxEffectsStorage
import com.zzxxzzxxzx.zxlauncher.tools.wellbeing.AppWellbeingStorage
import com.zzxxzzxxzx.zxlauncher.tools.wellbeing.FocusSessionService
import com.zzxxzzxxzx.zxlauncher.widgets.core.WidgetUpdateScheduler
import java.lang.ref.WeakReference
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * NotificationListenerService for Notification Vault:
 * Captures notifications from App Lock & Focus Mode apps into Notification Vault.
 *
 * Disabled by default in Manifest and dynamically enabled only when Notification Vault is active
 * to guarantee zero background wakeups when unused.
 * Completely independent from AOSP's com.android.launcher3.notification.NotificationListener.
 */
@Keep
class ZXNotificationService : NotificationListenerService() {

    private var mediaSessionListener: MediaSessionManager.OnActiveSessionsChangedListener? = null

    override fun onListenerConnected() {
        super.onListenerConnected()
        if (!isAnyFeatureNeedingListener(applicationContext)) {
            _isServiceConnected.value = false
            if (activeInstance?.get() === this) activeInstance = null
            // Unbind cleanly without disabling the component mid-grant while user is in Settings.
            runCatching { requestUnbind() }
            return
        }
        activeInstance = WeakReference(this)
        _isServiceConnected.value = true
        registerMediaSessionListenerIfNeeded()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        unregisterMediaSessionListener()
        if (activeInstance?.get() === this) activeInstance = null
        _isServiceConnected.value = false
    }

    override fun onDestroy() {
        unregisterMediaSessionListener()
        if (activeInstance?.get() === this) activeInstance = null
        _isServiceConnected.value = false
        super.onDestroy()
    }

    internal fun registerMediaSessionListenerIfNeeded() {
        if (mediaSessionListener != null) return
        if (WidgetUpdateScheduler.getActiveNowPlayingWidgetIds(applicationContext).isEmpty()) return
        runCatching {
            val msm = getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager ?: return
            val listener = MediaSessionManager.OnActiveSessionsChangedListener {
                WidgetUpdateScheduler.refreshNowPlayingWidgetsAsync(applicationContext)
            }
            msm.addOnActiveSessionsChangedListener(listener, componentName(applicationContext))
            mediaSessionListener = listener
            WidgetUpdateScheduler.refreshNowPlayingWidgetsAsync(applicationContext)
        }
    }

    private fun unregisterMediaSessionListener() {
        val listener = mediaSessionListener ?: return
        mediaSessionListener = null
        runCatching {
            val msm = getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
            msm?.removeOnActiveSessionsChangedListener(listener)
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return

        val notification = sbn.notification ?: return

        // Refresh Now Playing widgets if media notification updates
        if (notification.category == Notification.CATEGORY_TRANSPORT ||
            notification.extras?.containsKey(Notification.EXTRA_MEDIA_SESSION) == true
        ) {
            if (WidgetUpdateScheduler.getActiveNowPlayingWidgetIds(applicationContext).isNotEmpty()) {
                WidgetUpdateScheduler.refreshNowPlayingWidgetsAsync(applicationContext)
            }
        }

        if (sbn.isOngoing || (notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) {
            return
        }

        // Trigger One-Shot Edge Glow for incoming notifications only when Home Screen is active
        val edgeGlow = ZxEffectsStorage.ensureLoaded(applicationContext).edgeGlow
        if (edgeGlow.enabled && edgeGlow.triggerOnNotification) {
            EdgeGlowController.notifyNotificationArrived(applicationContext)
        }

        val persisted = MediaNotifyStorage.ensureLoaded(applicationContext)
        val focusState = FocusSessionService.state.value
        val shouldProcessDigest = persisted.settings.digestEnabled && pkg in persisted.settings.digestPackages
        val shouldProcessFocusShield = focusState.isRunning && focusState.config.silenceNotifications
        if (!persisted.settings.notificationVaultEnabled && !shouldProcessDigest && !shouldProcessFocusShield) {
            return
        }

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

        if (captureReason == VaultCaptureReason.FOCUS_MODE && focusState.isRunning) {
            FocusSessionService.recordShieldedNotification()
        }

        val isProtectedNotification = pkg in persisted.settings.protectedNotificationPackages
        val shouldAutoSilence = persisted.settings.quietModeAutoSilence ||
            isProtectedNotification ||
            captureReason == VaultCaptureReason.DIGEST_BATCH ||
            (captureReason == VaultCaptureReason.FOCUS_MODE && shouldProcessFocusShield)
        if (shouldAutoSilence && sbn.isClearable) {
            runCatching { cancelNotification(sbn.key) }
        }
    }

    private fun resolveCaptureReason(context: Context, packageName: String): VaultCaptureReason? {
        val persisted = MediaNotifyStorage.ensureLoaded(context)
        if (packageName in persisted.settings.protectedNotificationPackages) {
            return VaultCaptureReason.PROTECTED_APP
        }
        if (AppLockManager.isAppLocked(context, packageName)) {
            return VaultCaptureReason.LOCKED_APP
        }
        val wellbeing = AppWellbeingStorage.ensureLoaded(context)
        if (wellbeing.focusModeEnabled && packageName in wellbeing.focusModePackages) {
            return VaultCaptureReason.FOCUS_MODE
        }
        if (persisted.settings.digestEnabled && packageName in persisted.settings.digestPackages) {
            return VaultCaptureReason.DIGEST_BATCH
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
        @Volatile
        private var activeInstance: WeakReference<ZXNotificationService>? = null

        private val _isServiceConnected = MutableStateFlow(false)
        val isServiceConnected: StateFlow<Boolean> = _isServiceConnected.asStateFlow()

        @JvmStatic
        fun componentName(context: Context): ComponentName =
            ComponentName(context.applicationContext, ZXNotificationService::class.java)

        @JvmStatic
        fun isAnyFeatureNeedingListener(context: Context): Boolean {
            val settings = MediaNotifyStorage.ensureLoaded(context).settings
            if (settings.notificationVaultEnabled) return true
            if (settings.digestEnabled && settings.digestPackages.isNotEmpty()) return true
            if (FocusSessionService.state.value.isRunning) return true
            val edgeGlow = ZxEffectsStorage.ensureLoaded(context).edgeGlow
            if (edgeGlow.enabled && edgeGlow.triggerOnNotification) return true
            return WidgetUpdateScheduler.getActiveNowPlayingWidgetIds(context).isNotEmpty()
        }

        @JvmStatic
        fun syncServiceNeed(context: Context) {
            val needed = isAnyFeatureNeedingListener(context)
            syncComponentState(context, needed)
            if (needed) {
                activeInstance?.get()?.registerMediaSessionListenerIfNeeded()
            }
        }

        /**
         * Enables or disables ZXNotificationService at the PackageManager component level
         * so Android never binds or wakes it in the background when no listener feature is active.
         */
        @JvmStatic
        fun syncComponentState(context: Context, enabled: Boolean) {
            runCatching {
                val appContext = context.applicationContext
                val newState = if (enabled) {
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                } else {
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                }
                val pm = appContext.packageManager
                val comp = componentName(appContext)
                if (pm.getComponentEnabledSetting(comp) != newState) {
                    pm.setComponentEnabledSetting(comp, newState, PackageManager.DONT_KILL_APP)
                }
                if (enabled && isNotificationAccessGranted(appContext)) {
                    runCatching { NotificationListenerService.requestRebind(comp) }
                }
            }
        }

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
