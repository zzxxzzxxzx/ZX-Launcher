package com.zzxxzzxxzx.zxlauncher.ui.motion

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.annotation.Keep

/**
 * Centralized Material 3 Expressive Haptic Feedback utility.
 * Uses Android 14–17 standard HapticFeedbackConstants with safe API-level fallbacks,
 * strictly respects both the user's Expressive Motion & Haptics toggle and the Android
 * system haptic feedback setting (never uses FLAG_IGNORE_GLOBAL_SETTING).
 */
@Keep
object ZXHaptics {

    private fun canVibrate(context: Context?): Boolean {
        if (context == null) return false
        if (!ZXMotionPreferences.isEnabled(context)) return false
        return isSystemHapticsEnabled(context)
    }

    private fun isSystemHapticsEnabled(context: Context): Boolean {
        return runCatching {
            Settings.System.getInt(
                context.contentResolver,
                Settings.System.HAPTIC_FEEDBACK_ENABLED,
                1,
            ) != 0
        }.getOrDefault(true)
    }

    private fun perform(view: View?, constant: Int) {
        if (view == null) return
        if (!canVibrate(view.context)) return
        runCatching {
            view.performHapticFeedback(constant)
        }
    }

    /** Subtle crisp tick for tab switching, scrubbing across favorite icons, and step changes. */
    @JvmStatic
    fun clockTick(view: View?) {
        perform(view, HapticFeedbackConstants.CLOCK_TICK)
    }

    /** Tactile click for secondary actions, swipe-to-delete, pin toggles, and switches. */
    @JvmStatic
    fun contextClick(view: View?) {
        perform(view, HapticFeedbackConstants.CONTEXT_CLICK)
    }

    /** Positive confirmation pulse for biometric/PIN unlock, copy success, and saved actions. */
    @JvmStatic
    fun confirm(view: View?) {
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.CONTEXT_CLICK
        }
        perform(view, code)
    }

    /** Sharp double-pulse rejection for wrong PIN or failed authentication. */
    @JvmStatic
    fun reject(view: View?) {
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.REJECT
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }
        perform(view, code)
    }

    /** Gentle lift feedback when touching or pulling the Edge Sidebar handle. */
    @JvmStatic
    fun gestureStart(view: View?) {
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.GESTURE_START
        } else {
            HapticFeedbackConstants.VIRTUAL_KEY
        }
        perform(view, code)
    }

    /** Clean release feedback when completing a swipe/gesture trigger. */
    @JvmStatic
    fun gestureEnd(view: View?) {
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.GESTURE_END
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            HapticFeedbackConstants.VIRTUAL_KEY_RELEASE
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        perform(view, code)
    }

    /**
     * Context-only crisp tactile pulse for RemoteViews AppWidgets (e.g. Quick Toggles Widget)
     * where no active View reference is available.
     */
    @JvmStatic
    fun widgetToggleClick(context: Context) {
        if (!canVibrate(context)) return
        runCatching {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator == null || !vibrator.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(14L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(14L)
            }
        }
    }
}
