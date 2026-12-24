package com.zzxxzzxxzx.zxlauncher

import com.zzxxzzxxzx.zxlauncher.palette.PaletteQuickActionType
import com.zzxxzzxxzx.zxlauncher.palette.QuickPaletteActionParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class QuickPaletteActionParserTest {

    @Test
    fun parsesTimerInEnglishAndThai() {
        val m = QuickPaletteActionParser.parse("timer 10m")
        assertNotNull(m)
        assertEquals(PaletteQuickActionType.SET_TIMER, m!!.type)
        assertEquals(600, m.arg1)

        val s = QuickPaletteActionParser.parse("จับเวลา 45 วิ")
        assertNotNull(s)
        assertEquals(PaletteQuickActionType.SET_TIMER, s!!.type)
        assertEquals(45, s.arg1)

        val h = QuickPaletteActionParser.parse("timer 2h")
        assertNotNull(h)
        assertEquals(7200, h!!.arg1)
    }

    @Test
    fun parsesAlarmTimes() {
        val alarm = QuickPaletteActionParser.parse("alarm 7:30")
        assertNotNull(alarm)
        assertEquals(PaletteQuickActionType.SET_ALARM, alarm!!.type)
        assertEquals(7, alarm.arg1)
        assertEquals(30, alarm.arg2)

        val thaiAlarm = QuickPaletteActionParser.parse("ปลุก 22.15")
        assertNotNull(thaiAlarm)
        assertEquals(22, thaiAlarm!!.arg1)
        assertEquals(15, thaiAlarm.arg2)

        assertNull(QuickPaletteActionParser.parse("alarm 25:00"))
        assertNull(QuickPaletteActionParser.parse("alarm 12:60"))
    }

    @Test
    fun parsesSystemAndZxCommands() {
        assertEquals(PaletteQuickActionType.OPEN_WIFI, QuickPaletteActionParser.parse("wifi")?.type)
        assertEquals(PaletteQuickActionType.OPEN_BLUETOOTH, QuickPaletteActionParser.parse("บลูทูธ")?.type)
        assertEquals(PaletteQuickActionType.OPEN_DND, QuickPaletteActionParser.parse("dnd")?.type)
        assertEquals(PaletteQuickActionType.OPEN_ROUTINES, QuickPaletteActionParser.parse("routines")?.type)
        assertEquals(PaletteQuickActionType.OPEN_MINDFUL, QuickPaletteActionParser.parse("mindful")?.type)
        assertEquals(PaletteQuickActionType.OPEN_ONBOARDING, QuickPaletteActionParser.parse("setup")?.type)
        assertNull(QuickPaletteActionParser.parse("random app name"))
    }
}
