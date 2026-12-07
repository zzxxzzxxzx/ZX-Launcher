package com.zzxxzzxxzx.zxlauncher.effects

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import app.lawnchair.LawnchairLauncher
import com.android.launcher3.InsettableFrameLayout

/**
 * Manages ZX Edge Glow & Charging Aura strictly while LawnchairLauncher is resumed.
 * Receivers are registered in onResume and unregistered in onPause for zero background drain.
 */
class EdgeGlowController(
    private val launcher: LawnchairLauncher,
) {
    private var overlayView: EdgeGlowOverlayView? = null
    private var receiverRegistered = false
    private var wasPaused = false

    private val eventReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            val config = ZxEffectsStorage.ensureLoaded(launcher).edgeGlow
            if (!config.enabled) return

            when (action) {
                Intent.ACTION_POWER_CONNECTED -> {
                    if (config.triggerOnCharging) {
                        triggerGlow(config)
                    }
                }
                Intent.ACTION_USER_PRESENT -> {
                    if (config.triggerOnUnlock) {
                        triggerGlow(config)
                    }
                }
            }
        }
    }

    fun onResume() {
        val config = ZxEffectsStorage.ensureLoaded(launcher).edgeGlow
        if (!config.enabled) {
            unregisterReceiverIfNeeded()
            overlayView?.stopGlow()
            return
        }

        ensureOverlayAttached()
        registerReceiverIfNeeded()

        // Also show a brief welcome aura when returning/unlocking directly into Home
        if (wasPaused && config.triggerOnUnlock) {
            wasPaused = false
            triggerGlow(config)
        }
    }

    fun onPause() {
        wasPaused = true
        unregisterReceiverIfNeeded()
        overlayView?.stopGlow()
    }

    fun onDestroy() {
        unregisterReceiverIfNeeded()
        overlayView?.stopGlow()
        val view = overlayView
        if (view != null) {
            (view.parent as? ViewGroup)?.removeView(view)
            overlayView = null
        }
    }

    fun triggerGlow(config: EdgeGlowConfig = ZxEffectsStorage.ensureLoaded(launcher).edgeGlow) {
        if (!config.enabled) return
        ensureOverlayAttached()
        overlayView?.bringToFront()
        overlayView?.playGlow(config)
    }

    private fun ensureOverlayAttached() {
        if (overlayView != null) return
        val dragLayer = launcher.dragLayer ?: return
        val view = EdgeGlowOverlayView(launcher)
        val lp = InsettableFrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        ).apply {
            ignoreInsets = true
        }
        dragLayer.addView(view, lp)
        overlayView = view
    }

    private fun registerReceiverIfNeeded() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(
            launcher,
            eventReceiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED,
        )
        receiverRegistered = true
    }

    private fun unregisterReceiverIfNeeded() {
        if (!receiverRegistered) return
        runCatching { launcher.unregisterReceiver(eventReceiver) }
        receiverRegistered = false
    }
}
