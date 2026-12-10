package com.zzxxzzxxzx.zxlauncher.effects

import android.graphics.Color
import androidx.annotation.Keep
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * Shared graphics & shader math utilities for all 7 Edge Glow styles,
 * ensuring identical ultra-smooth rendering in both the live Home Screen overlay
 * and the Settings live preview canvas.
 */
@Keep
object EdgeGlowMath {

    /** 600ms smooth cubic ease-in envelope. */
    const val FADE_IN_DURATION_MS = 600f

    /** 800ms smooth cubic ease-out envelope. */
    const val FADE_OUT_DURATION_MS = 800f

    /** Multi-stop Gaussian alpha LUT for Dual Comet Trail (0.0 -> 0.25 -> 0.85 -> 1.0 -> 0.85 -> 0.25 -> 0.0). */
    private val GAUSSIAN_STOPS = floatArrayOf(0.0f, 0.25f, 0.85f, 1.0f, 0.85f, 0.25f, 0.0f)

    /**
     * Smooth Cubic Ease-In: gentle zero-slope acceleration from 0 -> 1.
     */
    fun cubicEaseIn(t: Float): Float {
        val c = t.coerceIn(0f, 1f)
        return c * c * c
    }

    /**
     * Smooth Cubic Ease-Out: silky deceleration from 0 -> 1.
     */
    fun cubicEaseOut(t: Float): Float {
        val inv = 1f - t.coerceIn(0f, 1f)
        return 1f - inv * inv * inv
    }

    /**
     * Smooth Cubic Ease-In-Out: symmetric S-curve from 0 -> 1.
     */
    fun cubicEaseInOut(t: Float): Float {
        val c = t.coerceIn(0f, 1f)
        return if (c < 0.5f) {
            4f * c * c * c
        } else {
            val f = -2f * c + 2f
            1f - (f * f * f) / 2f
        }
    }

    /**
     * Symmetric Cubic Ease-In-Out radial pulse (0.34f..1.0f) for Corner Prism Bloom.
     * Each corner expands and contracts smoothly as the clockwise prism wave passes through it.
     */
    fun cornerPrismPulse(phase: Float): Float {
        val p = ((phase % 1f) + 1f) % 1f
        val envelope = if (p < 0.5f) {
            cubicEaseInOut(p * 2f)
        } else {
            cubicEaseInOut((1f - p) * 2f)
        }
        return (0.34f + 0.66f * envelope).coerceIn(0f, 1f)
    }

    /**
     * Organic sine wave vertical focal position (0.22f..0.78f of height) for Side Wave Breathe.
     * Pass [phaseOffset] = 0f for the left edge and 0.5f for the right edge so both sides
     * glide smoothly in opposing vertical directions while leaving top & bottom edges clear.
     */
    fun organicSideWaveCenter(cycles: Float, phaseOffset: Float = 0f): Float {
        val theta = (cycles + phaseOffset) * 2.0 * PI
        val primary = sin(theta).toFloat()
        val harmonic = sin(theta * 2.0 + 0.65).toFloat()
        val combined = (0.80f * primary + 0.20f * harmonic).coerceIn(-1f, 1f)
        return (0.50f + 0.28f * combined).coerceIn(0.20f, 0.80f)
    }

    /**
     * Samples a cyclic color palette smoothly with cosine interpolation at normalized [t] (0f..1f),
     * ensuring seamless color transitions with zero discontinuity across the loop boundary.
     */
    fun samplePeriodicPalette(palette: IntArray, t: Float): Int {
        if (palette.isEmpty()) return Color.CYAN
        if (palette.size == 1) return palette[0]
        val wrapped = ((t % 1f) + 1f) % 1f
        val n = palette.size
        val scaled = wrapped * n
        val idx0 = scaled.toInt() % n
        val idx1 = (idx0 + 1) % n
        val localFrac = scaled - scaled.toInt()
        val smoothFrac = ((1.0 - cos(localFrac * PI)) * 0.5).toFloat()
        return lerpColorArgb(palette[idx0], palette[idx1], smoothFrac)
    }

    /**
     * Computes the lifecycle fade alpha (0f..1f) with 600ms Cubic Ease-In fade-in
     * and 800ms Cubic Ease-Out fade-out over the given total duration.
     */
    fun lifecycleEnvelopeAlpha(progress: Float, durationMs: Long): Float {
        val safeDur = durationMs.coerceAtLeast(1600L).toFloat()
        val elapsedMs = progress.coerceIn(0f, 1f) * safeDur
        val remainingMs = safeDur - elapsedMs
        return when {
            elapsedMs < FADE_IN_DURATION_MS -> {
                cubicEaseIn(elapsedMs / FADE_IN_DURATION_MS)
            }
            remainingMs < FADE_OUT_DURATION_MS -> {
                // Smooth cubic ease-out from 1.0 down to 0.0
                val decayProgress = (1f - remainingMs / FADE_OUT_DURATION_MS).coerceIn(0f, 1f)
                (1f - cubicEaseOut(decayProgress)).coerceIn(0f, 1f)
            }
            else -> 1f
        }
    }

    /**
     * Builds a C1-continuous periodic color ring with explicit normalized positions (0f..1f)
     * so [android.graphics.SweepGradient] wraps across 360° -> 0° with zero visible seam.
     */
    fun buildPeriodicSweepRing(palette: IntArray, sampleCount: Int = 36): Pair<IntArray, FloatArray> {
        val basePalette = when {
            palette.isEmpty() -> intArrayOf(Color.CYAN, Color.MAGENTA)
            palette.size == 1 -> {
                val base = palette[0]
                val soft = withAlpha(base, 0.42f)
                intArrayOf(base, soft, base, soft)
            }
            else -> palette
        }

        val count = sampleCount.coerceAtLeast(16)
        val colors = IntArray(count + 1)
        val positions = FloatArray(count + 1)
        val n = basePalette.size

        for (i in 0..count) {
            val pos = i.toFloat() / count.toFloat()
            positions[i] = pos
            val scaled = (pos * n) % n
            val idx0 = scaled.toInt() % n
            val idx1 = (idx0 + 1) % n
            val localFrac = scaled - scaled.toInt()
            // Cosine smooth interpolation eliminates derivative kinks at every stop and at 360° -> 0°
            val smoothFrac = ((1.0 - cos(localFrac * PI)) * 0.5).toFloat()
            colors[i] = lerpColorArgb(basePalette[idx0], basePalette[idx1], smoothFrac)
        }
        // Guarantee exact identity at 0.0 and 1.0
        colors[count] = colors[0]
        return colors to positions
    }

    /**
     * Samples the multi-stop Gaussian alpha curve (0.0 -> 0.25 -> 0.85 -> 1.0 -> 0.85 -> 0.25 -> 0.0)
     * smoothly for Dual Comet Trail segments, where u = 0 is the trailing tail tip and u = 1 is the leading tip.
     * The peak is biased slightly toward the leading head (u ~ 0.72) for a natural luminous comet silhouette.
     */
    fun gaussianCometAlpha(u: Float): Float {
        val clamped = u.coerceIn(0f, 1f)
        // Map u in [0..1] asymmetrically so the tail is longer and the leading tip is softly feathered
        val mapped = if (clamped < 0.72f) {
            (clamped / 0.72f) * 0.5f
        } else {
            0.5f + ((clamped - 0.72f) / 0.28f) * 0.5f
        }
        val maxIdx = GAUSSIAN_STOPS.lastIndex
        val pos = mapped * maxIdx
        val i0 = pos.toInt().coerceIn(0, maxIdx - 1)
        val i1 = (i0 + 1).coerceAtMost(maxIdx)
        val frac = pos - i0
        val smoothFrac = ((1.0 - cos(frac * PI)) * 0.5).toFloat()
        return GAUSSIAN_STOPS[i0] + (GAUSSIAN_STOPS[i1] - GAUSSIAN_STOPS[i0]) * smoothFrac
    }

    /**
     * Organic harmonic sine breathing wave (0.64f..1.0f) for Ambient Bloom & Horizon Glow.
     */
    fun organicBreathWave(cycles: Float): Float {
        val theta = cycles * 2.0 * PI
        val primary = 0.5f + 0.5f * sin(theta).toFloat()
        val overtone = 0.5f + 0.5f * sin(theta * 2.0 + 0.75).toFloat()
        return (0.62f + 0.28f * primary + 0.10f * overtone).coerceIn(0f, 1f)
    }

    /**
     * Smooth damped-spring expansion curve (0f..1f) for Ripple Pulse waves.
     */
    fun dampedSpringExpand(t: Float): Float {
        val c = t.coerceIn(0f, 1f)
        // Smooth under-damped spring rise clamped cleanly to [0, 1]
        val decay = exp(-4.8 * c.toDouble())
        val wave = cos(3.2 * c.toDouble())
        return (1.0 - decay * wave).toFloat().coerceIn(0f, 1f)
    }

    fun lerpColorArgb(c0: Int, c1: Int, t: Float): Int {
        val f = t.coerceIn(0f, 1f)
        val a = (Color.alpha(c0) + (Color.alpha(c1) - Color.alpha(c0)) * f).toInt().coerceIn(0, 255)
        val r = (Color.red(c0) + (Color.red(c1) - Color.red(c0)) * f).toInt().coerceIn(0, 255)
        val g = (Color.green(c0) + (Color.green(c1) - Color.green(c0)) * f).toInt().coerceIn(0, 255)
        val b = (Color.blue(c0) + (Color.blue(c1) - Color.blue(c0)) * f).toInt().coerceIn(0, 255)
        return Color.argb(a, r, g, b)
    }

    fun withAlpha(color: Int, alphaFraction: Float): Int {
        val a = (alphaFraction.coerceIn(0f, 1f) * 255f).toInt().coerceIn(0, 255)
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color))
    }
}
