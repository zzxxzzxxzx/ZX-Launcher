package com.zzxxzzxxzx.zxlauncher

import com.zzxxzzxxzx.zxlauncher.routines.RoutineTriggerType
import com.zzxxzzxxzx.zxlauncher.routines.SmartRoutineEngine
import com.zzxxzzxxzx.zxlauncher.routines.SmartRoutinesState
import com.zzxxzzxxzx.zxlauncher.routines.ZxRoutine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartRoutineEngineTest {

    @Test
    fun evaluatesDaytimeAndOvernightWindows() {
        assertTrue(SmartRoutineEngine.isTimeInWindow(9 * 60, 9 * 60, 17 * 60))
        assertTrue(SmartRoutineEngine.isTimeInWindow(16 * 60 + 59, 9 * 60, 17 * 60))
        assertFalse(SmartRoutineEngine.isTimeInWindow(17 * 60, 9 * 60, 17 * 60))

        // Overnight window: 23:00 - 06:30
        assertTrue(SmartRoutineEngine.isTimeInWindow(23 * 60 + 30, 23 * 60, 6 * 60 + 30))
        assertTrue(SmartRoutineEngine.isTimeInWindow(2 * 60, 23 * 60, 6 * 60 + 30))
        assertFalse(SmartRoutineEngine.isTimeInWindow(12 * 60, 23 * 60, 6 * 60 + 30))
    }

    @Test
    fun overnightDayOfWeekRollsBackToStartDayAfterMidnight() {
        val fridayNight = ZxRoutine(
            id = "fri_night",
            name = "Friday Night",
            enabled = true,
            triggerType = RoutineTriggerType.TIME_WINDOW,
            startMinutesOfDay = 23 * 60,
            endMinutesOfDay = 6 * 60,
            daysOfWeek = setOf(5), // Friday
        )
        // Saturday 01:00 should still match Friday's overnight routine
        assertTrue(
            SmartRoutineEngine.matchesRoutine(
                routine = fridayNight,
                nowMinutes = 1 * 60,
                isoDayOfWeek = 6,
                isCharging = false,
                batteryPercent = 80,
            ),
        )
        // Sunday 01:00 should NOT match Friday's overnight routine
        assertFalse(
            SmartRoutineEngine.matchesRoutine(
                routine = fridayNight,
                nowMinutes = 1 * 60,
                isoDayOfWeek = 7,
                isCharging = false,
                batteryPercent = 80,
            ),
        )
    }

    @Test
    fun selectsHighestPriorityMatchingRoutineAndRespectsMasterToggle() {
        val lowPrio = ZxRoutine(
            id = "charging",
            name = "Charging",
            enabled = true,
            triggerType = RoutineTriggerType.CHARGING,
            priority = 10,
        )
        val highPrio = ZxRoutine(
            id = "bedtime",
            name = "Bedtime",
            enabled = true,
            triggerType = RoutineTriggerType.TIME_WINDOW,
            startMinutesOfDay = 22 * 60,
            endMinutesOfDay = 7 * 60,
            priority = 30,
        )
        val state = SmartRoutinesState(
            masterEnabled = true,
            routines = listOf(lowPrio, highPrio),
        )
        assertEquals(
            "bedtime",
            SmartRoutineEngine.selectWinningRoutine(state, 23 * 60, 1, isCharging = true, batteryPercent = 50)?.id,
        )
        assertNull(
            SmartRoutineEngine.selectWinningRoutine(
                state.copy(masterEnabled = false),
                23 * 60,
                1,
                isCharging = true,
                batteryPercent = 50,
            ),
        )
    }

    @Test
    fun matchesBluetoothAudioAndPrioritizesManualOverride() {
        val audio = ZxRoutine(
            id = "audio_focus",
            name = "Commute Audio",
            enabled = true,
            triggerType = RoutineTriggerType.BLUETOOTH_AUDIO,
            priority = 20,
        )
        val manual = ZxRoutine(
            id = "manual_study",
            name = "Study",
            enabled = true,
            triggerType = RoutineTriggerType.MANUAL,
            priority = 1,
        )
        assertTrue(
            SmartRoutineEngine.matchesRoutine(
                routine = audio,
                nowMinutes = 10 * 60,
                isoDayOfWeek = 2,
                isCharging = false,
                batteryPercent = 80,
                isBluetoothAudioConnected = true,
            ),
        )
        assertFalse(
            SmartRoutineEngine.matchesRoutine(
                routine = audio,
                nowMinutes = 10 * 60,
                isoDayOfWeek = 2,
                isCharging = false,
                batteryPercent = 80,
                isBluetoothAudioConnected = false,
            ),
        )
        val state = SmartRoutinesState(
            masterEnabled = true,
            manualActiveRoutineId = "manual_study",
            routines = listOf(audio, manual),
        )
        assertEquals(
            "manual_study",
            SmartRoutineEngine.selectWinningRoutine(
                state = state,
                nowMinutes = 10 * 60,
                isoDayOfWeek = 2,
                isCharging = false,
                batteryPercent = 80,
                isBluetoothAudioConnected = true,
            )?.id,
        )
    }
}
