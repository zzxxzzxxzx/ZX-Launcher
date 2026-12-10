package com.zzxxzzxxzx.zxlauncher.effects.blur

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import androidx.annotation.Keep
import kotlin.math.abs
import kotlin.math.pow

/**
 * Computed foreground text & soft scrim styling derived from post-blur, post-dimming
 * wallpaper luminance so labels, clocks, and drawer text remain legible on any wallpaper.
 */
@Keep
data class AdaptiveContrastStyle(
    /** Estimated net background luminance after blur and dimming (0f = black, 1f = white). */
    val effectiveLuminance: Float,
    /** True when the backdrop is dark/dimmed and bright white foreground text should be used. */
    val useLightText: Boolean,
    /** Primary foreground text color (bright white or deep ink). */
    val textColor: Int,
    /** Secondary foreground text color (e.g. dates, subtitles). */
    val secondaryTextColor: Int,
    /** Dynamic Soft Text Scrim (opposing halo/shadow) for crisp readability over high-contrast wallpapers. */
    val scrimColor: Int,
    /** Shadow blur radius in dp. */
    val scrimRadiusDp: Float,
    /** Vertical shadow offset in dp. */
    val scrimDyDp: Float,
)

/**
 * Adaptive Text Contrast Engine:
 * Calculates net background luminance AFTER blur and dimming layers are applied,
 * using [WallpaperManager] color hints and current dimming strength.
 */
@Keep
object AdaptiveTextContrastEngine {

    private const val LUMINANCE_THRESHOLD = 0.46f

    private const val LIGHT_TEXT_PRIMARY = 0xFFF8FAFC.toInt()
    private const val LIGHT_TEXT_SECONDARY = 0xD9E2E8F0.toInt()
    private const val DARK_TEXT_PRIMARY = 0xFF111318.toInt()
    private const val DARK_TEXT_SECONDARY = 0xCC1E242E.toInt()

    /**
     * Checks whether system Dark Mode is currently active.
     */
    fun isSystemDarkMode(context: Context): Boolean {
        val uiMode = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return uiMode == Configuration.UI_MODE_NIGHT_YES
    }

    /**
     * Extracts base wallpaper relative luminance (0f..1f) from [WallpaperColors].
     * Uses WCAG ITU-R BT.709 luminance weighting across primary/secondary/tertiary swatches,
     * falling back to system hints or night mode when wallpaper colors are unavailable.
     */
    fun extractWallpaperLuminance(
        colors: WallpaperColors?,
        fallbackDarkMode: Boolean,
    ): Float {
        if (colors == null) {
            return if (fallbackDarkMode) 0.22f else 0.72f
        }

        val primaryLum = relativeLuminance(colors.primaryColor.toArgb())
        val secondary = colors.secondaryColor?.toArgb()?.let { relativeLuminance(it) }
        val tertiary = colors.tertiaryColor?.toArgb()?.let { relativeLuminance(it) }

        var weightedLum = when {
            secondary != null && tertiary != null ->
                primaryLum * 0.60f + secondary * 0.25f + tertiary * 0.15f
            secondary != null ->
                primaryLum * 0.72f + secondary * 0.28f
            else -> primaryLum
        }

        // Respect Android's WallpaperColors dark-text hint when present (API 31+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val hints = colors.colorHints
            val supportsDarkText = (hints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT) != 0
            if (supportsDarkText && weightedLum < 0.55f) {
                weightedLum = (weightedLum * 0.5f + 0.68f * 0.5f)
            }
        }

        return weightedLum.coerceIn(0f, 1f)
    }

    /**
     * Reads current system wallpaper luminance safely without requiring storage permissions.
     */
    fun readCurrentWallpaperLuminance(context: Context): Float {
        val darkMode = isSystemDarkMode(context)
        val colors = runCatching {
            val wm = WallpaperManager.getInstance(context.applicationContext)
            wm.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
        }.getOrNull()
        return extractWallpaperLuminance(colors, fallbackDarkMode = darkMode)
    }

    /**
     * Computes effective dimming alpha (0f..0.70f) considering Smart Night Dimming
     * and the "Auto-Dim in Dark Mode" switch.
     */
    fun computeEffectiveDimFraction(
        config: UniversalBlurConfig,
        isDarkMode: Boolean,
        forceNightPreview: Boolean = false,
    ): Float {
        if (!config.enabled) return 0f
        val dimActive = forceNightPreview || !config.autoDimInDarkMode || isDarkMode
        if (!dimActive) return 0f
        return (config.nightDimmingPercent.coerceIn(0, UniversalBlurConfig.MAX_DIMMING_PERCENT) / 100f)
    }

    /**
     * Computes the final [AdaptiveContrastStyle] given base wallpaper luminance,
     * active blur fraction (0f..1f), and effective dimming fraction (0f..0.70f).
     */
    fun computeContrastStyle(
        baseWallpaperLuminance: Float,
        blurFraction: Float,
        dimFraction: Float,
    ): AdaptiveContrastStyle {
        val safeBase = baseWallpaperLuminance.coerceIn(0f, 1f)
        val safeBlur = blurFraction.coerceIn(0f, 1f)
        val safeDim = dimFraction.coerceIn(0f, 0.75f)

        // Heavy blur slightly averages local highlights/shadows toward mid-luminance.
        val blurredLum = safeBase * (1f - 0.14f * safeBlur) + 0.36f * (0.14f * safeBlur)
        // Black dimming layer linearly attenuates perceived luminance.
        val effectiveLum = (blurredLum * (1f - safeDim)).coerceIn(0f, 1f)

        val useLightText = effectiveLum < LUMINANCE_THRESHOLD

        // Stronger opposing soft text scrim when background sits in the tricky mid-luminance band (0.30..0.62)
        val midProximity = (1f - (abs(effectiveLum - LUMINANCE_THRESHOLD) / 0.35f)).coerceIn(0f, 1f)
        val scrimAlpha = if (useLightText) {
            (0.42f + 0.30f * midProximity).coerceIn(0.32f, 0.75f)
        } else {
            (0.46f + 0.28f * midProximity).coerceIn(0.36f, 0.76f)
        }
        val scrimColor = if (useLightText) {
            Color.argb((scrimAlpha * 255f).toInt(), 0, 0, 0)
        } else {
            Color.argb((scrimAlpha * 255f).toInt(), 255, 255, 255)
        }

        val scrimRadiusDp = 2.6f + 1.8f * midProximity
        val scrimDyDp = if (useLightText) 1.0f else 0.5f

        return AdaptiveContrastStyle(
            effectiveLuminance = effectiveLum,
            useLightText = useLightText,
            textColor = if (useLightText) LIGHT_TEXT_PRIMARY else DARK_TEXT_PRIMARY,
            secondaryTextColor = if (useLightText) LIGHT_TEXT_SECONDARY else DARK_TEXT_SECONDARY,
            scrimColor = scrimColor,
            scrimRadiusDp = scrimRadiusDp,
            scrimDyDp = scrimDyDp,
        )
    }

    /**
     * Smooth Cubic Ease-In-Out interpolation (C1 continuous at 0 and 1).
     */
    fun cubicEaseInOut(t: Float): Float {
        val c = t.coerceIn(0f, 1f)
        return if (c < 0.5f) {
            4f * c * c * c
        } else {
            val inv = -2f * c + 2f
            1f - (inv * inv * inv) / 2f
        }
    }

    /**
     * WCAG relative luminance for an sRGB color int.
     */
    fun relativeLuminance(colorInt: Int): Float {
        val r = linearizeChannel(Color.red(colorInt) / 255f)
        val g = linearizeChannel(Color.green(colorInt) / 255f)
        val b = linearizeChannel(Color.blue(colorInt) / 255f)
        return (0.2126f * r + 0.7152f * g + 0.0722f * b).coerceIn(0f, 1f)
    }

    private fun linearizeChannel(c: Float): Float {
        return if (c <= 0.03928f) {
            c / 12.92f
        } else {
            ((c + 0.055f) / 1.055f).toDouble().pow(2.4).toFloat()
        }
    }
}
