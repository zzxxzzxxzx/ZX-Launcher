package com.zzxxzzxxzx.zxlauncher.media_notify

import androidx.annotation.Keep
import java.util.Locale

/**
 * Pure-Kotlin helper for Scheduled Notification Digest slot timing and summary formatting.
 */
@Keep
object NotificationDigestHelper {

    val DEFAULT_SLOT_MINUTES: List<Int> = listOf(9 * 60, 12 * 60, 18 * 60, 21 * 60)
    private const val MINUTES_PER_DAY = 24 * 60
    private const val MIN_DELAY_MS = 60_000L

    /**
     * Computes milliseconds from now until the next scheduled digest slot.
     * Returns null when [scheduleMinutes] contains no valid entries in 0..1439.
     */
    fun computeNextDigestDelayMs(
        nowMinutesOfDay: Int,
        nowSecondOfMinute: Int,
        scheduleMinutes: List<Int>,
    ): Long? {
        val validSlots = scheduleMinutes
            .filter { it in 0 until MINUTES_PER_DAY }
            .distinct()
            .sorted()
        if (validSlots.isEmpty()) return null

        val safeNowSeconds = (nowMinutesOfDay.coerceIn(0, MINUTES_PER_DAY - 1) * 60) +
            nowSecondOfMinute.coerceIn(0, 59)

        val nextSlotTodaySeconds = validSlots
            .map { it * 60 }
            .firstOrNull { it > safeNowSeconds }

        val deltaSeconds = if (nextSlotTodaySeconds != null) {
            nextSlotTodaySeconds - safeNowSeconds
        } else {
            val firstTomorrowSeconds = validSlots.first() * 60 + MINUTES_PER_DAY * 60
            firstTomorrowSeconds - safeNowSeconds
        }
        return (deltaSeconds * 1000L).coerceAtLeast(MIN_DELAY_MS)
    }

    fun collectUndeliveredDigestEntries(
        entries: List<NotificationVaultEntry>,
        lastDeliveredAtMillis: Long,
    ): List<NotificationVaultEntry> {
        return entries
            .filter { it.reason == VaultCaptureReason.DIGEST_BATCH && it.postedAtMillis > lastDeliveredAtMillis }
            .sortedByDescending { it.postedAtMillis }
    }

    fun buildDigestSummaryLines(
        entries: List<NotificationVaultEntry>,
        maxLines: Int = 5,
    ): List<String> {
        if (maxLines <= 0) return emptyList()
        return entries.take(maxLines).map { entry ->
            val preview = when {
                entry.title.isNotBlank() && entry.text.isNotBlank() -> "${entry.title} — ${entry.text}"
                entry.title.isNotBlank() -> entry.title
                else -> entry.text
            }.trim().replace('\n', ' ').take(96)
            "${entry.appLabel}: $preview"
        }
    }

    fun formatSlotMinutes(minutesOfDay: Int): String {
        val clamped = minutesOfDay.coerceIn(0, MINUTES_PER_DAY - 1)
        val hours = clamped / 60
        val minutes = clamped % 60
        return String.format(Locale.US, "%02d:%02d", hours, minutes)
    }
}
