package app.lawnchair.applock

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.SystemClock
import androidx.core.content.ContextCompat
import app.lawnchair.preferences2.PreferenceManager2
import app.lawnchair.preferences2.firstCached
import com.android.launcher3.model.data.ItemInfo
import com.zzxxzzxxzx.zxlauncher.tools.wellbeing.AppUsageGuardActivity
import com.zzxxzzxxzx.zxlauncher.tools.wellbeing.AppWellbeingStorage
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

object AppLockManager {

    const val TIMEOUT_IMMEDIATELY = 0L
    const val TIMEOUT_1_MIN_MS = 60_000L
    const val TIMEOUT_5_MIN_MS = 300_000L
    const val TIMEOUT_SCREEN_OFF = -1L

    internal data class PendingLaunch(
        val packageName: String,
        val onUnlocked: Runnable,
    )

    private val unlockedTimestamps = ConcurrentHashMap<String, Long>()
    private val pendingLaunches = ConcurrentHashMap<Long, PendingLaunch>()
    private val nextRequestId = AtomicLong(0L)
    private val screenOffReceiverRegistered = AtomicBoolean(false)

    private fun ensureScreenOffReceiver(context: Context) {
        if (screenOffReceiverRegistered.compareAndSet(false, true)) {
            val appContext = context.applicationContext
            val filter = IntentFilter(Intent.ACTION_SCREEN_OFF)
            ContextCompat.registerReceiver(
                appContext,
                object : BroadcastReceiver() {
                    override fun onReceive(ctx: Context?, intent: Intent?) {
                        if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                            clearUnlocked()
                        }
                    }
                },
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }
    }

    @JvmStatic
    fun isAppLocked(context: Context, packageName: String?): Boolean {
        if (packageName.isNullOrEmpty()) return false
        val prefs2 = PreferenceManager2.getInstance(context)
        return prefs2.lockedApps.firstCached(prefs2).contains(packageName)
    }

    private fun needsBiometricLock(context: Context, packageName: String?): Boolean {
        ensureScreenOffReceiver(context)
        if (packageName.isNullOrEmpty() || !isAppLocked(context, packageName)) return false
        return !isTemporarilyUnlocked(context, packageName)
    }

    @JvmStatic
    fun needsAuthentication(context: Context, packageName: String?): Boolean {
        if (packageName.isNullOrEmpty()) return false
        if (needsBiometricLock(context, packageName)) return true
        if (isTemporarilyUnlocked(context, packageName)) return false
        return AppWellbeingStorage.evaluateAppBlock(context, packageName).isBlocked
    }

    private fun isTemporarilyUnlocked(context: Context, packageName: String): Boolean {
        ensureScreenOffReceiver(context)
        val prefs2 = PreferenceManager2.getInstance(context)
        val timeoutMs = prefs2.appLockTimeoutMs.firstCached(prefs2)
        if (timeoutMs == TIMEOUT_IMMEDIATELY) return false
        val lastUnlocked = unlockedTimestamps[packageName] ?: return false
        if (timeoutMs == TIMEOUT_SCREEN_OFF) return true
        return SystemClock.elapsedRealtime() - lastUnlocked < timeoutMs
    }

    @JvmStatic
    fun markUnlocked(packageName: String?) {
        if (!packageName.isNullOrEmpty()) {
            unlockedTimestamps[packageName] = SystemClock.elapsedRealtime()
        }
    }

    @JvmOverloads
    @JvmStatic
    fun clearUnlocked(packageName: String? = null) {
        if (packageName.isNullOrEmpty()) {
            unlockedTimestamps.clear()
        } else {
            unlockedTimestamps.remove(packageName)
        }
    }

    @JvmStatic
    fun shouldHideFromSearch(context: Context, packageName: String?): Boolean {
        if (!isAppLocked(context, packageName)) return false
        val prefs2 = PreferenceManager2.getInstance(context)
        return prefs2.appLockHideFromSearch.firstCached(prefs2)
    }

    @JvmStatic
    fun shouldHideNotifications(context: Context, packageName: String?): Boolean {
        if (!isAppLocked(context, packageName)) return false
        val prefs2 = PreferenceManager2.getInstance(context)
        return prefs2.appLockHideNotifications.firstCached(prefs2)
    }

    @JvmStatic
    fun extractPackageName(intent: Intent?, itemInfo: ItemInfo?): String? {
        return itemInfo?.targetPackage?.takeIf { it.isNotEmpty() }
            ?: itemInfo?.targetComponent?.packageName?.takeIf { it.isNotEmpty() }
            ?: intent?.component?.packageName?.takeIf { it.isNotEmpty() }
            ?: intent?.`package`?.takeIf { it.isNotEmpty() }
    }

    @JvmStatic
    fun launchWithAppLock(context: Context, packageName: String?, onUnlocked: Runnable) {
        if (packageName.isNullOrEmpty()) {
            onUnlocked.run()
            return
        }
        val wellbeingResult = AppWellbeingStorage.evaluateAppBlock(context, packageName)
        if (wellbeingResult.isBlocked && !isTemporarilyUnlocked(context, packageName)) {
            val requestId = nextRequestId.incrementAndGet()
            pendingLaunches[requestId] = PendingLaunch(packageName, onUnlocked)
            val started = AppUsageGuardActivity.start(context, packageName, requestId, wellbeingResult)
            if (!started) {
                cancelPendingLaunch(requestId)
            }
            return
        }
        if (!needsBiometricLock(context, packageName)) {
            onUnlocked.run()
            return
        }
        val requestId = nextRequestId.incrementAndGet()
        pendingLaunches[requestId] = PendingLaunch(packageName, onUnlocked)
        val started = AppLockAuthActivity.startForAppLaunch(context, packageName, requestId)
        if (!started) {
            cancelPendingLaunch(requestId)
        }
    }

    @JvmSynthetic
    fun launchWithAppLock(context: Context, packageName: String?, onUnlocked: () -> Unit) {
        launchWithAppLock(context, packageName, Runnable(onUnlocked))
    }

    internal fun consumePendingLaunch(requestId: Long): PendingLaunch? =
        pendingLaunches.remove(requestId)

    internal fun cancelPendingLaunch(requestId: Long) {
        pendingLaunches.remove(requestId)
    }
}
