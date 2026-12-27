package com.zzxxzzxxzx.zxlauncher.widgets.core

import androidx.annotation.DrawableRes
import androidx.annotation.Keep
import androidx.annotation.StringRes
import com.android.launcher3.R
import kotlinx.serialization.Serializable

/**
 * Material 3 Expressive surface styles available globally or per-widget across all 13 ZX widgets.
 * All styles map directly to system Dynamic Color tokens (API 31+) with ZX Sky Blue M3 fallbacks.
 */
@Keep
@Serializable
enum class ZxWidgetSurfaceStyle(
    val key: String,
    @StringRes val labelRes: Int,
    @DrawableRes val cardDrawableRes: Int,
    @DrawableRes val pillDrawableRes: Int,
) {
    SURFACE_TONAL(
        key = "surface_tonal",
        labelRes = R.string.zx_widget_style_surface,
        cardDrawableRes = R.drawable.zx_widget_card_bg,
        pillDrawableRes = R.drawable.zx_widget_pill_bg,
    ),
    PRIMARY_TONAL(
        key = "primary_tonal",
        labelRes = R.string.zx_widget_style_primary,
        cardDrawableRes = R.drawable.zx_widget_card_bg_primary_tonal,
        pillDrawableRes = R.drawable.zx_widget_pill_bg_primary,
    ),
    SECONDARY_TONAL(
        key = "secondary_tonal",
        labelRes = R.string.zx_widget_style_secondary,
        cardDrawableRes = R.drawable.zx_widget_card_bg_secondary_tonal,
        pillDrawableRes = R.drawable.zx_widget_pill_bg_secondary,
    ),
    TERTIARY_TONAL(
        key = "tertiary_tonal",
        labelRes = R.string.zx_widget_style_tertiary,
        cardDrawableRes = R.drawable.zx_widget_card_bg_tertiary_tonal,
        pillDrawableRes = R.drawable.zx_widget_pill_bg_tertiary,
    ),
    OUTLINED_GLASS(
        key = "outlined_glass",
        labelRes = R.string.zx_widget_style_outlined,
        cardDrawableRes = R.drawable.zx_widget_card_bg_outlined,
        pillDrawableRes = R.drawable.zx_widget_pill_bg_outlined,
    ),
    ;

    @Keep
    companion object {
        val DEFAULT = SURFACE_TONAL

        fun fromKey(raw: String?): ZxWidgetSurfaceStyle {
            if (raw.isNullOrBlank()) return DEFAULT
            return entries.firstOrNull { it.key == raw } ?: DEFAULT
        }
    }
}
