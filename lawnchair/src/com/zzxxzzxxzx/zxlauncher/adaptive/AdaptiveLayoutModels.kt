package com.zzxxzzxxzx.zxlauncher.adaptive

import androidx.annotation.Keep
import kotlinx.serialization.Serializable

@Keep
@Serializable
data class AdaptiveLayoutConfig(
    val enabled: Boolean = false,
    val landscapeColumns: Int = 7,
    val landscapeRows: Int = 4,
    val landscapeHotseatColumns: Int = 6,
    val landscapeIconSizeFactor: Float = 0.95f,
    val applyOnLargeScreen: Boolean = true,
    val landscapeNavRailEnabled: Boolean = true,
) {
    @Keep
    companion object {
        const val MIN_GRID_SIZE = 3
        const val MAX_LANDSCAPE_COLUMNS = 12
        const val MAX_LANDSCAPE_ROWS = 10
        const val MIN_ICON_SCALE = 0.5f
        const val MAX_ICON_SCALE = 1.5f
    }
}
