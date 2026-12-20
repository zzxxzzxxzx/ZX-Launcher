package com.zzxxzzxxzx.zxlauncher.effects

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.view.ViewGroup
import androidx.annotation.Keep
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import app.lawnchair.LawnchairLauncher
import com.android.launcher3.views.BaseDragLayer
import com.zzxxzzxxzx.zxlauncher.sidebar.EdgeSidebarHandleView
import com.zzxxzzxxzx.zxlauncher.tools.power.SmartBatterySaverManager
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxWidgetSystemInfo
import java.lang.ref.WeakReference

/**
 * Manages Edge Glow & Charging Aura strictly while LawnchairLauncher is resumed.
 * Receivers are registered in onResume and unregistered in onPause/onStop.
 * The overlay view is attached ONLY while an animation is actively playing and detached
 * immediately when finished, paused, stopped, or when the screen turns off (zero idle GPU/RAM drain).
 */
@Keep
class EdgeGlowController(
    private val launcher: LawnchairLauncher,
) {
    private val powerManager: PowerManager? by lazy {
        launcher.getSystemService(Context.POWER_SERVICE) as? PowerManager
    }
    private val keyguardManager: KeyguardManager? by lazy {
        launcher.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
    }

    private var overlayView: EdgeGlowOverlayView? = null
    private var receiverRegistered = false
    private var wasLockedOrScreenOff = false
    private var lastUnlockTriggerMs = 0L
    private var lastNotificationTriggerMs = 0L

    private val eventReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            if (action == Intent.ACTION_SCREEN_OFF) {
                wasLockedOrScreenOff = true
                detachOverlay()
                return
            }

            val config = ZxEffectsStorage.ensureLoaded(launcher).edgeGlow
            if (!config.enabled) return

            when (action) {
                Intent.ACTION_POWER_CONNECTED -> {
                    if (config.triggerOnCharging) {
                        triggerChargingGlow(config)
                    }
                }
                Intent.ACTION_USER_PRESENT -> {
                    if (config.triggerOnUnlock) {
                        triggerUnlockGlowDebounced(config)
                    }
                }
            }
        }
    }

    fun onResume() {
        activeController = WeakReference(this)
        val config = ZxEffectsStorage.ensureLoaded(launcher).edgeGlow
        if (!config.enabled) {
            unregisterReceiverIfNeeded()
            detachOverlay()
            return
        }

        registerReceiverIfNeeded()

        // Show unlock aura only when returning from a locked / screen-off state (not ordinary app switches).
        if (wasLockedOrScreenOff && config.triggerOnUnlock) {
            wasLockedOrScreenOff = false
            triggerUnlockGlowDebounced(config)
        }
    }

    fun onPause() {
        if (activeController?.get() === this) {
            activeController = null
        }
        val isLocked = runCatching { keyguardManager?.isKeyguardLocked == true }.getOrDefault(false)
        val isScreenOff = runCatching { powerManager?.isInteractive == false }.getOrDefault(false)
        if (isLocked || isScreenOff) {
            wasLockedOrScreenOff = true
        }
        unregisterReceiverIfNeeded()
        detachOverlay()
    }

    fun onStop() {
        if (activeController?.get() === this) {
            activeController = null
        }
        val isLocked = runCatching { keyguardManager?.isKeyguardLocked == true }.getOrDefault(false)
        val isScreenOff = runCatching { powerManager?.isInteractive == false }.getOrDefault(false)
        if (isLocked || isScreenOff) {
            wasLockedOrScreenOff = true
        }
        unregisterReceiverIfNeeded()
        detachOverlay()
    }

    fun refreshForPowerState() {
        if (SmartBatterySaverManager.isPowerSavingActive(launcher)) {
            detachOverlay()
        } else if (launcher.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            val config = ZxEffectsStorage.ensureLoaded(launcher).edgeGlow
            if (config.enabled) {
                registerReceiverIfNeeded()
            }
        }
    }

    fun onDestroy() {
        if (activeController?.get() === this) {
            activeController = null
        }
        mainHandler.removeCallbacksAndMessages(null)
        unregisterReceiverIfNeeded()
        detachOverlay()
    }

    private fun triggerChargingGlow(config: EdgeGlowConfig) {
        if (!config.batteryReactiveChargingColor) {
            triggerGlow(config)
            return
        }
        val level = ZxWidgetSystemInfo.readBatteryState(launcher).levelPercent
        val reactiveColors = when {
            level < 20 -> listOf(0xFFFF5252.toInt(), 0xFFFF8A65.toInt())
            level <= 50 -> listOf(0xFFFFB300.toInt(), 0xFFFFD54F.toInt())
            else -> listOf(0xFF00E676.toInt(), 0xFF1DE9B6.toInt())
        }
        val oneShotConfig = config.copy(
            colorMode = EdgeGlowColorMode.CUSTOM_GRADIENT,
            customGradientColors = reactiveColors,
            durationMs = 3000L,
        )
        triggerGlow(oneShotConfig)
    }

    private fun triggerNotificationGlowDebounced() {
        val config = ZxEffectsStorage.ensureLoaded(launcher).edgeGlow
        if (!config.enabled || !config.triggerOnNotification) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastNotificationTriggerMs < NOTIFICATION_DEBOUNCE_MS) return
        lastNotificationTriggerMs = now
        val oneShotConfig = config.copy(durationMs = 3000L)
        triggerGlow(oneShotConfig)
    }

    private fun triggerUnlockGlowDebounced(config: EdgeGlowConfig) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastUnlockTriggerMs < UNLOCK_DEBOUNCE_MS) return
        lastUnlockTriggerMs = now
        wasLockedOrScreenOff = false
        triggerGlow(config)
    }

    fun triggerGlow(config: EdgeGlowConfig = ZxEffectsStorage.ensureLoaded(launcher).edgeGlow) {
        if (!config.enabled || launcher.isFinishing || launcher.isDestroyed) return
        if (SmartBatterySaverManager.isPowerSavingActive(launcher)) {
            detachOverlay()
            return
        }
        if (!launcher.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
        if (runCatching { powerManager?.isInteractive == false }.getOrDefault(false)) return
        ensureOverlayAttached()
        positionOverlayBehindEdgeSidebar()
        overlayView?.playGlow(config) {
            detachOverlay()
        }
    }

    private fun ensureOverlayAttached() {
        if (overlayView != null) return
        val dragLayer = launcher.dragLayer ?: return
        val view = EdgeGlowOverlayView(launcher).apply {
            elevation = 0f
            translationZ = 0f
        }
        val lp = BaseDragLayer.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        ).apply {
            ignoreInsets = true
        }
        runCatching {
            val sidebarIdx = findEdgeSidebarIndex(dragLayer)
            if (sidebarIdx >= 0) {
                dragLayer.addView(view, sidebarIdx, lp)
            } else {
                dragLayer.addView(view, lp)
            }
            overlayView = view
        }
    }

    private fun positionOverlayBehindEdgeSidebar() {
        val dragLayer = launcher.dragLayer ?: return
        val glow = overlayView ?: return
        runCatching {
            val childCount = dragLayer.childCount
            if (childCount <= 1) return
            val glowIdx = dragLayer.indexOfChild(glow)
            val sidebarIdx = findEdgeSidebarIndex(dragLayer)
            if (sidebarIdx >= 0) {
                val sidebarView = dragLayer.getChildAt(sidebarIdx)
                // Only reorder if glow isn't already directly behind the top-most sidebar handle.
                if (glowIdx != childCount - 2 || sidebarIdx != childCount - 1) {
                    glow.bringToFront()
                    sidebarView.bringToFront()
                }
            } else if (glowIdx != childCount - 1) {
                glow.bringToFront()
            }
        }
    }

    private fun findEdgeSidebarIndex(dragLayer: ViewGroup): Int {
        for (i in 0 until dragLayer.childCount) {
            if (dragLayer.getChildAt(i) is EdgeSidebarHandleView) {
                return i
            }
        }
        return -1
    }

    private fun detachOverlay() {
        val view = overlayView ?: return
        overlayView = null
        runCatching {
            view.stopGlow()
            (view.parent as? ViewGroup)?.removeView(view)
        }
    }

    private fun registerReceiverIfNeeded() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        runCatching {
            ContextCompat.registerReceiver(
                launcher,
                eventReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            receiverRegistered = true
        }
    }

    private fun unregisterReceiverIfNeeded() {
        if (!receiverRegistered) return
        runCatching { launcher.unregisterReceiver(eventReceiver) }
        receiverRegistered = false
    }

    companion object {
        private const val UNLOCK_DEBOUNCE_MS = 1_500L
        private const val NOTIFICATION_DEBOUNCE_MS = 2_500L
        private val mainHandler = Handler(Looper.getMainLooper())

        @Volatile
        private var activeController: WeakReference<EdgeGlowController>? = null

        @JvmStatic
        fun notifyNotificationArrived(context: Context) {
            if (SmartBatterySaverManager.isPowerSavingActive(context)) return
            val controller = activeController?.get() ?: return
            mainHandler.post {
                controller.triggerNotificationGlowDebounced()
            }
        }
    }
}
