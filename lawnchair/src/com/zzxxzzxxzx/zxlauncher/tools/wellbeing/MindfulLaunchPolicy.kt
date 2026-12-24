package com.zzxxzzxxzx.zxlauncher.tools.wellbeing

import androidx.annotation.Keep

/**
 * Pure-Kotlin policy helpers for Mindful Launch pause duration, temporary pass expiration,
 * and midnight-resetting daily open counters (unit-testable without Android dependencies).
 */
@Keep
object MindfulLaunchPolicy {

    val ALLOWED_DELAY_SECONDS: List<Int> = listOf(3, 5, 8, 10)
    const val DEFAULT_DELAY_SECONDS: Int = 5
    const val PASS_DURATION_5_MIN_MS: Long = 5 * 60_000L
    const val PASS_DURATION_15_MIN_MS: Long = 15 * 60_000L

    fun clampDelaySeconds(seconds: Int): Int =
        ALLOWED_DELAY_SECONDS.minByOrNull { kotlin.math.abs(it - seconds) } ?: DEFAULT_DELAY_SECONDS

    fun isPassActive(expiresAtElapsedMs: Long?, nowElapsedMs: Long): Boolean {
        return expiresAtElapsedMs != null && expiresAtElapsedMs > nowElapsedMs
    }

    /**
     * Increments the open count for [packageName], resetting all counts when [savedDayKey] != [todayKey].
     * Returns the updated map and the new open count for [packageName].
     */
    fun incrementOpenCount(
        counts: Map<String, Int>,
        savedDayKey: String,
        todayKey: String,
        packageName: String,
    ): Pair<Map<String, Int>, Int> {
        val base = if (savedDayKey == todayKey) counts.toMutableMap() else mutableMapOf()
        val nextCount = (base[packageName] ?: 0) + 1
        base[packageName] = nextCount
        return base to nextCount
    }

    fun readTodayCount(
        counts: Map<String, Int>,
        savedDayKey: String,
        todayKey: String,
        packageName: String,
    ): Int {
        if (savedDayKey != todayKey) return 0
        return (counts[packageName] ?: 0).coerceAtLeast(0)
    }
}
