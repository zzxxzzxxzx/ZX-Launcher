package com.zzxxzzxxzx.zxlauncher

import com.zzxxzzxxzx.zxlauncher.widgets.core.SmartStackCardType
import com.zzxxzzxxzx.zxlauncher.widgets.core.SmartStackPolicy
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxWidgetSurfaceStyle
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetM3StyleAndStackTest {

    @Test
    fun resolvesSurfaceStylesAndFallsBackToTonal() {
        assertEquals(5, ZxWidgetSurfaceStyle.entries.size)
        assertEquals(ZxWidgetSurfaceStyle.SURFACE_TONAL, ZxWidgetSurfaceStyle.fromKey(null))
        assertEquals(ZxWidgetSurfaceStyle.SURFACE_TONAL, ZxWidgetSurfaceStyle.fromKey("unknown_key"))
        for (style in ZxWidgetSurfaceStyle.entries) {
            assertEquals(style, ZxWidgetSurfaceStyle.fromKey(style.key))
        }
    }

    @Test
    fun encodesDecodesAndPrioritizesEightCardSmartStack() {
        assertEquals(8, SmartStackCardType.entries.size)
        val subset = listOf(
            SmartStackCardType.FOCUS_TIMER,
            SmartStackCardType.HABIT_COUNTDOWN,
            SmartStackCardType.GLANCE,
        )
        val encoded = SmartStackPolicy.encodeEnabledCards(subset)
        assertEquals(subset, SmartStackPolicy.decodeEnabledCards(encoded))
        assertEquals(SmartStackCardType.entries, SmartStackPolicy.decodeEnabledCards(""))

        assertEquals(SmartStackCardType.HABIT_COUNTDOWN, SmartStackPolicy.nextCard(SmartStackCardType.FOCUS_TIMER, subset))
        assertEquals(SmartStackCardType.GLANCE, SmartStackPolicy.previousCard(SmartStackCardType.FOCUS_TIMER, subset))

        // Active Focus Session overrides media playback and low battery
        val displayed = SmartStackPolicy.resolveDisplayedCard(
            manualCard = SmartStackCardType.GLANCE,
            autoContextEnabled = true,
            lastManualSwitchElapsedMs = 0L,
            nowElapsedMs = 10_000L,
            isMediaPlaying = true,
            batteryPercent = 12,
            isCharging = false,
            focusModeEnabled = true,
            enabledCards = SmartStackCardType.entries,
            isFocusSessionRunning = true,
        )
        assertEquals(SmartStackCardType.FOCUS_TIMER, displayed)
    }
}
