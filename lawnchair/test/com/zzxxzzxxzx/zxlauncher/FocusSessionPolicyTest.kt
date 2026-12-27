package com.zzxxzzxxzx.zxlauncher

import com.zzxxzzxxzx.zxlauncher.tools.wellbeing.FocusHistoryDay
import com.zzxxzzxxzx.zxlauncher.tools.wellbeing.FocusHistoryPersisted
import com.zzxxzzxxzx.zxlauncher.tools.wellbeing.FocusSessionPolicy
import org.junit.Assert.assertEquals
import org.junit.Test

class FocusSessionPolicyTest {

    @Test
    fun clampsDurationsAndFormatsMmSs() {
        assertEquals(5, FocusSessionPolicy.clampDurationMinutes(1))
        assertEquals(180, FocusSessionPolicy.clampDurationMinutes(500))
        assertEquals("25:00", FocusSessionPolicy.formatRemainingMmSs(25 * 60L))
        assertEquals("1:05:09", FocusSessionPolicy.formatRemainingMmSs(3909L))
        assertEquals(0, FocusSessionPolicy.progressPercent(0L, 0L))
        assertEquals(50, FocusSessionPolicy.progressPercent(100L, 50L))
    }

    @Test
    fun recordsSessionsAndComputesActiveStreak() {
        var history = FocusHistoryPersisted()
        history = FocusSessionPolicy.recordCompletedSession(history, "2026-12-25", 25)
        history = FocusSessionPolicy.recordCompletedSession(history, "2026-12-26", 30)
        history = FocusSessionPolicy.recordCompletedSession(history, "2026-12-26", 15)

        assertEquals(3, history.totalSessions)
        assertEquals(70, history.totalFocusedMinutes)
        assertEquals(2, FocusSessionPolicy.computeStreakDays(history.days, todayIso = "2026-12-27"))
        assertEquals(2, FocusSessionPolicy.computeStreakDays(history.days, todayIso = "2026-12-26"))
        assertEquals(0, FocusSessionPolicy.computeStreakDays(history.days, todayIso = "2026-12-29"))
        assertEquals(70, FocusSessionPolicy.lastSevenDaysMinutes(history.days, todayIso = "2026-12-27"))
        assertEquals(3, FocusSessionPolicy.lastSevenDaysSessions(history.days, todayIso = "2026-12-27"))
    }
}
