package com.zzxxzzxxzx.zxlauncher.tools.wellbeing

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Keep
@Immutable
@Serializable
data class AppWellbeingState(
    val focusModeEnabled: Boolean = false,
    val focusModePackages: Set<String> = emptySet(),
    /** Daily usage limit per package in minutes (> 0 means active). */
    val dailyLimitsMinutes: Map<String, Int> = emptyMap(),
    val mindfulLaunchEnabled: Boolean = false,
    val mindfulDelaySeconds: Int = 5,
    val mindfulPackages: Set<String> = emptySet(),
)

@Keep
enum class WellbeingBlockReason {
    NONE,
    FOCUS_MODE,
    DAILY_LIMIT_EXCEEDED,
    MINDFUL_PAUSE,
}

@Keep
@Immutable
data class WellbeingCheckResult(
    val reason: WellbeingBlockReason,
    val usedMinutesToday: Int = 0,
    val limitMinutes: Int = 0,
    val opensToday: Int = 0,
    val pauseSeconds: Int = 0,
) {
    val isBlocked: Boolean
        get() = reason != WellbeingBlockReason.NONE
}
