package com.zzxxzzxxzx.zxlauncher.sidebar

import androidx.annotation.Keep
import kotlinx.serialization.Serializable

@Keep
@Serializable
enum class EdgeSidebarSide {
    LEFT,
    RIGHT,
}

@Keep
@Serializable
data class EdgeSidebarConfig(
    val enabled: Boolean = false,
    val side: EdgeSidebarSide = EdgeSidebarSide.RIGHT,
    /** Normalized vertical anchor from top of screen (0.15f .. 0.85f). */
    val verticalPositionFraction: Float = 0.45f,
    /** Edge handle opacity (0.20f .. 1.0f). */
    val handleOpacity: Float = 0.55f,
    /** Up to 8 favorite app package names. */
    val favoritePackages: List<String> = emptyList(),
) {
    companion object {
        const val MAX_FAVORITE_APPS = 8
        const val MIN_VERTICAL_FRACTION = 0.15f
        const val MAX_VERTICAL_FRACTION = 0.85f
        const val MIN_OPACITY = 0.20f
        const val MAX_OPACITY = 1.0f
    }
}
