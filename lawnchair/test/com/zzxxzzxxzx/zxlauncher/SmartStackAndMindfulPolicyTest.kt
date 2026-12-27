package com.zzxxzzxxzx.zxlauncher

import com.zzxxzzxxzx.zxlauncher.tools.wellbeing.MindfulLaunchPolicy
import com.zzxxzzxxzx.zxlauncher.widgets.core.SmartStackCardType
import com.zzxxzzxxzx.zxlauncher.widgets.core.SmartStackPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartStackAndMindfulPolicyTest {

    @Test
    fun smartStackCyclesForwardAndBackwardWithWrapAround() {
        assertEquals(SmartStackCardType.NOW_PLAYING, SmartStackPolicy.nextCard(SmartStackCardType.GLANCE))
        assertEquals(SmartStackCardType.HABIT_COUNTDOWN, SmartStackPolicy.nextCard(SmartStackCardType.QUICK_NOTE))
        assertEquals(SmartStackCardType.GLANCE, SmartStackPolicy.nextCard(SmartStackCardType.FOCUS_TIMER))
        assertEquals(SmartStackCardType.FOCUS_TIMER, SmartStackPolicy.previousCard(SmartStackCardType.GLANCE))
    }

    @Test
    fun smartStackAutoContextPrioritizesMediaThenLowBatteryThenFocusAndHonorsGraceWindow() {
        val media = SmartStackPolicy.resolveDisplayedCard(
            manualCard = SmartStackCardType.GLANCE,
            autoContextEnabled = true,
            lastManualSwitchElapsedMs = 0L,
            nowElapsedMs = 500_000L,
            isMediaPlaying = true,
            batteryPercent = 10,
            isCharging = false,
            focusModeEnabled = true,
        )
        assertEquals(SmartStackCardType.NOW_PLAYING, media)

        val lowBattery = SmartStackPolicy.resolveDisplayedCard(
            manualCard = SmartStackCardType.GLANCE,
            autoContextEnabled = true,
            lastManualSwitchElapsedMs = 0L,
            nowElapsedMs = 500_000L,
            isMediaPlaying = false,
            batteryPercent = 15,
            isCharging = false,
            focusModeEnabled = true,
        )
        assertEquals(SmartStackCardType.BATTERY, lowBattery)

        val manualPinGrace = SmartStackPolicy.resolveDisplayedCard(
            manualCard = SmartStackCardType.CALENDAR,
            autoContextEnabled = true,
            lastManualSwitchElapsedMs = 450_000L,
            nowElapsedMs = 500_000L,
            isMediaPlaying = true,
            batteryPercent = 10,
            isCharging = false,
            focusModeEnabled = true,
        )
        assertEquals(SmartStackCardType.CALENDAR, manualPinGrace)
    }

    @Test
    fun mindfulLaunchPolicyHandlesDelayClampingPassExpiryAndMidnightReset() {
        assertEquals(5, MindfulLaunchPolicy.clampDelaySeconds(4))
        assertEquals(10, MindfulLaunchPolicy.clampDelaySeconds(20))
        assertTrue(MindfulLaunchPolicy.isPassActive(10_000L, 5_000L))
        assertFalse(MindfulLaunchPolicy.isPassActive(5_000L, 5_000L))

        val (sameDay, count1) = MindfulLaunchPolicy.incrementOpenCount(
            counts = mapOf("com.example.app" to 2),
            savedDayKey = "2026-12-24",
            todayKey = "2026-12-24",
            packageName = "com.example.app",
        )
        assertEquals(3, count1)
        assertEquals(3, sameDay["com.example.app"])

        val (nextDay, count2) = MindfulLaunchPolicy.incrementOpenCount(
            counts = sameDay,
            savedDayKey = "2026-12-24",
            todayKey = "2026-12-25",
            packageName = "com.example.app",
        )
        assertEquals(1, count2)
        assertEquals(1, nextDay.size)
    }
}
