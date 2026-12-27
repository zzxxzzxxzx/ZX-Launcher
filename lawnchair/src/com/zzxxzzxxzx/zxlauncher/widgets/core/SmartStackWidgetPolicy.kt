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
    HABIT_COUNTDOWN(6),
    FOCUS_TIMER(7),
    ;

    companion object {
        fun fromIndex(index: Int): SmartStackCardType {
            val entriesList = entries
            val safe = ((index % entriesList.size) + entriesList.size) % entriesList.size
            return entriesList[safe]
        }

        fun fromNameOrNull(name: String): SmartStackCardType? {
            return entries.firstOrNull { it.name == name.trim() }
        }
    }
}

/**
 * Pure-Kotlin card cycling, custom ordering, and smart context priority rules
 * for [ZxSmartStackWidgetProvider].
 */
@Keep
object SmartStackPolicy {

    const val MANUAL_PIN_GRACE_MS: Long = 3 * 60_000L
    const val LOW_BATTERY_THRESHOLD_PERCENT: Int = 20

    fun normalizeEnabledCards(cards: List<SmartStackCardType>): List<SmartStackCardType> {
        val unique = cards.distinct()
        return if (unique.isEmpty()) SmartStackCardType.entries else unique
    }

    fun encodeEnabledCards(cards: List<SmartStackCardType>): String {
        return normalizeEnabledCards(cards).joinToString(",") { it.name }
    }

    fun decodeEnabledCards(raw: String?): List<SmartStackCardType> {
        if (raw.isNullOrBlank()) return SmartStackCardType.entries
        val parsed = raw.split(',').mapNotNull { SmartStackCardType.fromNameOrNull(it) }
        return normalizeEnabledCards(parsed)
    }

    fun nextCard(
        current: SmartStackCardType,
        enabledCards: List<SmartStackCardType> = SmartStackCardType.entries,
    ): SmartStackCardType {
        val list = normalizeEnabledCards(enabledCards)
        val pos = list.indexOf(current)
        if (pos < 0) return list.first()
        return list[(pos + 1) % list.size]
    }

    fun previousCard(
        current: SmartStackCardType,
        enabledCards: List<SmartStackCardType> = SmartStackCardType.entries,
    ): SmartStackCardType {
        val list = normalizeEnabledCards(enabledCards)
        val pos = list.indexOf(current)
        if (pos < 0) return list.last()
        return list[(pos - 1 + list.size) % list.size]
    }

    /**
     * Resolves which card should be shown:
     * - Ensures the returned card is always contained in [enabledCards].
     * - If auto-context is disabled or the user manually flipped within [MANUAL_PIN_GRACE_MS],
     *   show [manualCard] (or the first enabled card if disabled).
     * - Otherwise prioritize active Focus Session -> active media playback -> low battery warning ->
     *   active Focus Mode -> fall back to [manualCard].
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
        enabledCards: List<SmartStackCardType> = SmartStackCardType.entries,
        isFocusSessionRunning: Boolean = false,
    ): SmartStackCardType {
        val list = normalizeEnabledCards(enabledCards)
        val safeManual = if (manualCard in list) manualCard else list.first()
        if (!autoContextEnabled) return safeManual

        val withinManualGrace = lastManualSwitchElapsedMs > 0L &&
            nowElapsedMs >= lastManualSwitchElapsedMs &&
            (nowElapsedMs - lastManualSwitchElapsedMs) < MANUAL_PIN_GRACE_MS
        if (withinManualGrace) return safeManual

        return when {
            isFocusSessionRunning && SmartStackCardType.FOCUS_TIMER in list ->
                SmartStackCardType.FOCUS_TIMER
            isMediaPlaying && SmartStackCardType.NOW_PLAYING in list ->
                SmartStackCardType.NOW_PLAYING
            !isCharging && batteryPercent in 1 until LOW_BATTERY_THRESHOLD_PERCENT &&
                SmartStackCardType.BATTERY in list ->
                SmartStackCardType.BATTERY
            focusModeEnabled && SmartStackCardType.SCREEN_TIME in list ->
                SmartStackCardType.SCREEN_TIME
            else -> safeManual
        }
    }
}
