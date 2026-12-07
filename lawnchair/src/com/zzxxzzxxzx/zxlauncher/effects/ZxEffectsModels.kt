package com.zzxxzzxxzx.zxlauncher.effects

import androidx.annotation.Keep
import kotlinx.serialization.Serializable

@Keep
@Serializable
enum class ShakeActionType {
    NONE,
    TOGGLE_FLASHLIGHT,
    OPEN_CAMERA,
    LOCK_SCREEN,
    GO_TO_FIRST_HOME,
}

@Keep
@Serializable
data class EdgeGlowConfig(
    val enabled: Boolean = false,
    val triggerOnCharging: Boolean = true,
    val triggerOnUnlock: Boolean = true,
    /** Stroke thickness in dp (2f..12f). */
    val strokeWidthDp: Float = 5f,
    /** Rotation speed multiplier (0.5f..2.5f). */
    val speedMultiplier: Float = 1.0f,
    /** Duration in milliseconds (3000L..5000L). */
    val durationMs: Long = 4000L,
)

@Keep
@Serializable
data class ShakeActionConfig(
    val enabled: Boolean = false,
    val action: ShakeActionType = ShakeActionType.TOGGLE_FLASHLIGHT,
    /** 0.0f = requires stronger shake, 1.0f = more sensitive. */
    val sensitivity: Float = 0.5f,
)

@Keep
@Serializable
data class ZxEffectsState(
    val edgeGlow: EdgeGlowConfig = EdgeGlowConfig(),
    val shakeAction: ShakeActionConfig = ShakeActionConfig(),
)
