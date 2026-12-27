package com.zzxxzzxxzx.zxlauncher

import com.zzxxzzxxzx.zxlauncher.effects.EdgeGlowMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EdgeGlowMathTest {

    @Test
    fun cubicEasingBoundariesAreExact() {
        assertEquals(0f, EdgeGlowMath.cubicEaseIn(0f), 1e-5f)
        assertEquals(1f, EdgeGlowMath.cubicEaseIn(1f), 1e-5f)
        assertEquals(0f, EdgeGlowMath.cubicEaseOut(0f), 1e-5f)
        assertEquals(1f, EdgeGlowMath.cubicEaseOut(1f), 1e-5f)
    }

    @Test
    fun lifecycleEnvelopeFadesInAndOutSmoothly() {
        assertEquals(0f, EdgeGlowMath.lifecycleEnvelopeAlpha(0f, 4000L), 1e-5f)
        assertEquals(1f, EdgeGlowMath.lifecycleEnvelopeAlpha(0.5f, 4000L), 1e-5f)
        assertEquals(0f, EdgeGlowMath.lifecycleEnvelopeAlpha(1f, 4000L), 1e-5f)
    }

    @Test
    fun periodicSweepRingStopsAreNormalizedAndSeamless() {
        val (colors, positions) = EdgeGlowMath.buildPeriodicSweepRing(
            palette = intArrayOf(0xFF00E5FF.toInt(), 0xFFD500F9.toInt()),
            sampleCount = 36,
        )
        assertEquals(37, colors.size)
        assertEquals(37, positions.size)
        assertEquals(0f, positions.first(), 1e-5f)
        assertEquals(1f, positions.last(), 1e-5f)
        assertEquals(colors.first(), colors.last())
        assertTrue(positions.toList().zipWithNext().all { (a, b) -> b > a })
    }
}
