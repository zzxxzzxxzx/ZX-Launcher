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
import com.zzxxzzxxzx.zxlauncher.tools.wellbeing.MindfulLaunchActivity
import com.zzxxzzxxzx.zxlauncher.tools.wellbeing.MindfulLaunchPolicy
import com.zzxxzzxxzx.zxlauncher.tools.wellbeing.WellbeingBlockReason
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

object AppLockManager {

    const val TIMEOUT_IMMEDIATELY = 0L
    const val TIMEOUT_1_MIN_MS = 60_000L
    const val TIMEOUT_5_MIN_MS = 300_000L
    const val TIMEOUT_SCREEN_OFF = -1L

    private const val PENDING_LAUNCH_TTL_MS = 5 * 60_000L

    internal enum class PendingLaunchType {
        APP_LOCK,
        WELLBEING,
        BOTH,
    }

    internal data class PendingLaunch(
        val packageName: String,
        val onUnlocked: Runnable,
        val type: PendingLaunchType = PendingLaunchType.APP_LOCK,
        val createdAtElapsedMs: Long = SystemClock.elapsedRealtime(),
        val onCancelled: Runnable? = null,
    )

    private val unlockedTimestamps = ConcurrentHashMap<String, Long>()
    private val wellbeingUnlockedTimestamps = ConcurrentHashMap<String, Long>()
    private val mindfulPassExpiries = ConcurrentHashMap<String, Long>()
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
        val check = AppWellbeingStorage.evaluateAppBlock(context, packageName)
        return when (check.reason) {
            WellbeingBlockReason.NONE -> false
            WellbeingBlockReason.MINDFUL_PAUSE -> !isMindfulPassActive(packageName)
            WellbeingBlockReason.FOCUS_MODE,
            WellbeingBlockReason.DAILY_LIMIT_EXCEEDED,
            -> !isWellbeingTemporarilyUnlocked(context, packageName)
        }
    }

    private fun isMindfulPassActive(packageName: String): Boolean {
        return MindfulLaunchPolicy.isPassActive(
            mindfulPassExpiries[packageName],
            SystemClock.elapsedRealtime(),
        )
    }

    @JvmStatic
    fun markMindfulPassed(packageName: String?, durationMs: Long) {
        if (!packageName.isNullOrEmpty() && durationMs > 0L) {
            mindfulPassExpiries[packageName] = SystemClock.elapsedRealtime() + durationMs
        }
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

    private fun isWellbeingTemporarilyUnlocked(context: Context, packageName: String): Boolean {
        ensureScreenOffReceiver(context)
        val lastUnlocked = wellbeingUnlockedTimestamps[packageName] ?: return false
        return SystemClock.elapsedRealtime() - lastUnlocked < TIMEOUT_5_MIN_MS
    }

    @JvmStatic
    fun markUnlocked(packageName: String?) {
        if (!packageName.isNullOrEmpty()) {
            unlockedTimestamps[packageName] = SystemClock.elapsedRealtime()
        }
    }

    @JvmStatic
    fun markWellbeingUnlocked(packageName: String?) {
        if (!packageName.isNullOrEmpty()) {
            wellbeingUnlockedTimestamps[packageName] = SystemClock.elapsedRealtime()
        }
    }

    @JvmOverloads
    @JvmStatic
    fun clearUnlocked(packageName: String? = null) {
        if (packageName.isNullOrEmpty()) {
            unlockedTimestamps.clear()
            wellbeingUnlockedTimestamps.clear()
            mindfulPassExpiries.clear()
            val cancelled = pendingLaunches.values.toList()
            pendingLaunches.clear()
            cancelled.forEach { runCatching { it.onCancelled?.run() } }
        } else {
            unlockedTimestamps.remove(packageName)
            wellbeingUnlockedTimestamps.remove(packageName)
            mindfulPassExpiries.remove(packageName)
        }
    }

    private fun pruneStalePendingLaunches() {
        val now = SystemClock.elapsedRealtime()
        val iterator = pendingLaunches.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (now - entry.value.createdAtElapsedMs > PENDING_LAUNCH_TTL_MS) {
                iterator.remove()
                runCatching { entry.value.onCancelled?.run() }
            }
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

    @JvmOverloads
    @JvmStatic
    fun launchWithAppLock(
        context: Context,
        packageName: String?,
        onUnlocked: Runnable,
        onCancelled: Runnable? = null,
    ) {
        if (packageName.isNullOrEmpty()) {
            onUnlocked.run()
            return
        }
        pruneStalePendingLaunches()
        val needsLock = needsBiometricLock(context, packageName)
        val wellbeingResult = AppWellbeingStorage.evaluateAppBlock(context, packageName)

        if (wellbeingResult.reason == WellbeingBlockReason.MINDFUL_PAUSE) {
            if (!isMindfulPassActive(packageName)) {
                val opensToday = AppWellbeingStorage.recordMindfulOpenAttempt(context, packageName)
                val requestId = nextRequestId.incrementAndGet()
                val type = if (needsLock) PendingLaunchType.APP_LOCK else PendingLaunchType.WELLBEING
                pendingLaunches[requestId] = PendingLaunch(
                    packageName = packageName,
                    onUnlocked = onUnlocked,
                    type = type,
                    onCancelled = onCancelled,
                )
                val started = MindfulLaunchActivity.start(
                    context = context,
                    packageName = packageName,
                    requestId = requestId,
                    result = wellbeingResult.copy(opensToday = opensToday),
                    requiresBiometricAfter = needsLock,
                )
                if (!started) {
                    cancelPendingLaunch(requestId)
                }
                return
            }
        } else if (wellbeingResult.isBlocked && !isWellbeingTemporarilyUnlocked(context, packageName)) {
            val requestId = nextRequestId.incrementAndGet()
            val type = if (needsLock) PendingLaunchType.BOTH else PendingLaunchType.WELLBEING
            pendingLaunches[requestId] = PendingLaunch(
                packageName = packageName,
                onUnlocked = onUnlocked,
                type = type,
                onCancelled = onCancelled,
            )
            val started = AppUsageGuardActivity.start(context, packageName, requestId, wellbeingResult)
            if (!started) {
                cancelPendingLaunch(requestId)
            }
            return
        }
        if (!needsLock) {
            onUnlocked.run()
            return
        }
        val requestId = nextRequestId.incrementAndGet()
        pendingLaunches[requestId] = PendingLaunch(
            packageName = packageName,
            onUnlocked = onUnlocked,
            type = PendingLaunchType.APP_LOCK,
            onCancelled = onCancelled,
        )
        val started = AppLockAuthActivity.startForAppLaunch(context, packageName, requestId)
        if (!started) {
            cancelPendingLaunch(requestId)
        }
    }

    @JvmSynthetic
    fun launchWithAppLock(context: Context, packageName: String?, onUnlocked: () -> Unit) {
        launchWithAppLock(context, packageName, Runnable(onUnlocked), null)
    }

    internal fun completeMindfulLaunch(
        context: Context,
        requestId: Long,
        packageName: String,
        durationMs: Long,
        requiresBiometricAfter: Boolean,
    ): Boolean {
        markMindfulPassed(packageName, durationMs)
        if (requiresBiometricAfter) {
            val started = AppLockAuthActivity.startForAppLaunch(context, packageName, requestId)
            if (!started) {
                cancelPendingLaunch(requestId)
            }
            return started
        }
        val pending = pendingLaunches.remove(requestId)
        pending?.onUnlocked?.run()
        return true
    }

    internal fun consumePendingLaunch(requestId: Long): PendingLaunch? =
        pendingLaunches.remove(requestId)

    internal fun cancelPendingLaunch(requestId: Long) {
        val removed = pendingLaunches.remove(requestId)
        runCatching { removed?.onCancelled?.run() }
    }
}
