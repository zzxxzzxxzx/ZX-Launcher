package com.zzxxzzxxzx.zxlauncher.widgets.core

import androidx.annotation.Keep

@Keep
enum class SmartStackCardType(val index: Int) {
    GLANCE(0),
    NOW_PLAYING(1),
    BATTERY(2),
    SCREEN_TIME(3),
    CALENDAR(4),
    QUICK_NOTE(5),
    ;

    companion object {
        fun fromIndex(index: Int): SmartStackCardType {
            val entriesList = entries
            val safe = ((index % entriesList.size) + entriesList.size) % entriesList.size
            return entriesList[safe]
        }
    }
}

/**
 * Pure-Kotlin card cycling and smart context priority rules for [ZxSmartStackWidgetProvider].
 */
@Keep
object SmartStackPolicy {

    const val MANUAL_PIN_GRACE_MS: Long = 3 * 60_000L
    const val LOW_BATTERY_THRESHOLD_PERCENT: Int = 20

    fun nextCard(current: SmartStackCardType): SmartStackCardType {
        return SmartStackCardType.fromIndex(current.index + 1)
    }

    fun previousCard(current: SmartStackCardType): SmartStackCardType {
        return SmartStackCardType.fromIndex(current.index - 1)
    }

    /**
     * Resolves which card should be shown:
     * - If auto-context is disabled or the user manually flipped within [MANUAL_PIN_GRACE_MS],
     *   show [manualCard].
     * - Otherwise prioritize active media playback -> low battery warning -> active Focus Mode ->
     *   fall back to [manualCard].
     */
    fun resolveDisplayedCard(
        manualCard: SmartStackCardType,
        autoContextEnabled: Boolean,
        lastManualSwitchElapsedMs: Long,
        nowElapsedMs: Long,
        isMediaPlaying: Boolean,
        batteryPercent: Int,
        isCharging: Boolean,
        focusModeEnabled: Boolean,
    ): SmartStackCardType {
        if (!autoContextEnabled) return manualCard
        val withinManualGrace = lastManualSwitchElapsedMs > 0L &&
            nowElapsedMs >= lastManualSwitchElapsedMs &&
            (nowElapsedMs - lastManualSwitchElapsedMs) < MANUAL_PIN_GRACE_MS
        if (withinManualGrace) return manualCard

        return when {
            isMediaPlaying -> SmartStackCardType.NOW_PLAYING
            !isCharging && batteryPercent in 1 until LOW_BATTERY_THRESHOLD_PERCENT -> SmartStackCardType.BATTERY
            focusModeEnabled -> SmartStackCardType.SCREEN_TIME
            else -> manualCard
        }
    }
}
