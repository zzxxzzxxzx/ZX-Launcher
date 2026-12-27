package com.zzxxzzxxzx.zxlauncher

import com.zzxxzzxxzx.zxlauncher.media_notify.NotificationDigestHelper
import com.zzxxzzxxzx.zxlauncher.media_notify.NotificationVaultEntry
import com.zzxxzzxxzx.zxlauncher.media_notify.VaultCaptureReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NotificationDigestHelperTest {

    @Test
    fun computesNextDigestDelayTodayAndTomorrow() {
        assertNull(NotificationDigestHelper.computeNextDigestDelayMs(10 * 60, 0, emptyList()))
        assertEquals(
            2 * 60 * 60_000L,
            NotificationDigestHelper.computeNextDigestDelayMs(10 * 60, 0, listOf(12 * 60, 18 * 60)),
        )
        // Past last slot wraps to next day's earliest slot
        assertEquals(
            11 * 60 * 60_000L,
            NotificationDigestHelper.computeNextDigestDelayMs(22 * 60, 0, listOf(9 * 60, 18 * 60)),
        )
        assertEquals("09:05", NotificationDigestHelper.formatSlotMinutes(9 * 60 + 5))
    }

    @Test
    fun collectsOnlyUndeliveredDigestEntriesAndFormatsLines() {
        val entries = listOf(
            NotificationVaultEntry("1", "a", "Mail", "Hi", "Body", 1000L, VaultCaptureReason.DIGEST_BATCH),
            NotificationVaultEntry("2", "b", "Chat", "Ping", "Later", 5000L, VaultCaptureReason.DIGEST_BATCH),
            NotificationVaultEntry("3", "c", "Bank", "OTP", "1234", 9000L, VaultCaptureReason.LOCKED_APP),
        )
        val pending = NotificationDigestHelper.collectUndeliveredDigestEntries(entries, lastDeliveredAtMillis = 2000L)
        assertEquals(1, pending.size)
        assertEquals("2", pending.first().id)

        val lines = NotificationDigestHelper.buildDigestSummaryLines(pending)
        assertEquals(listOf("Chat: Ping — Later"), lines)
    }
}
