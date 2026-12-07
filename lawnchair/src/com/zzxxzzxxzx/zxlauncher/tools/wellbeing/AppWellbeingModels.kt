package com.zzxxzzxxzx.zxlauncher.tools.wellbeing

import androidx.annotation.Keep
import kotlinx.serialization.Serializable

@Keep
@Serializable
data class AppWellbeingState(
    val focusModeEnabled: Boolean = false,
    val focusModePackages: Set<String> = emptySet(),
    /** Daily usage limit per package in minutes (> 0 means active). */
    val dailyLimitsMinutes: Map<String, Int> = emptyMap(),
)

@Keep
enum class WellbeingBlockReason {
    NONE,
    FOCUS_MODE,
    DAILY_LIMIT_EXCEEDED,
}

@Keep
data class WellbeingCheckResult(
    val reason: WellbeingBlockReason,
    val usedMinutesToday: Int = 0,
    val limitMinutes: Int = 0,
) {
    val isBlocked: Boolean
        get() = reason != WellbeingBlockReason.NONE
}
