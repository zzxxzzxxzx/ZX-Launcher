package com.zzxxzzxxzx.zxlauncher.dock

import androidx.annotation.Keep
import kotlinx.serialization.Serializable

@Keep
@Serializable
enum class DockStyleMode(val id: String) {
    CLASSIC("classic"),
    FLOATING("floating"),
    ;

    @Keep
    companion object {
        fun fromId(id: String?): DockStyleMode =
            entries.firstOrNull { it.id == id } ?: CLASSIC
    }
}

@Keep
@Serializable
data class DockStyleConfig(
    val mode: DockStyleMode = DockStyleMode.CLASSIC,
    val pageCount: Int = DEFAULT_PAGE_COUNT,
    val backgroundOpacity: Float = DEFAULT_BG_OPACITY,
    val cornerRadiusDp: Float = DEFAULT_CORNER_RADIUS_DP,
) {
    fun sanitized(): DockStyleConfig = copy(
        pageCount = pageCount.coerceIn(MIN_PAGE_COUNT, MAX_PAGE_COUNT),
        backgroundOpacity = backgroundOpacity.coerceIn(MIN_BG_OPACITY, MAX_BG_OPACITY),
        cornerRadiusDp = cornerRadiusDp.coerceIn(MIN_CORNER_RADIUS_DP, MAX_CORNER_RADIUS_DP),
    )

    @Keep
    companion object {
        const val MIN_PAGE_COUNT = 1
        const val MAX_PAGE_COUNT = 3
        const val DEFAULT_PAGE_COUNT = 1

        const val MIN_BG_OPACITY = 0f
        const val MAX_BG_OPACITY = 1f
        const val DEFAULT_BG_OPACITY = 0.78f

        const val MIN_CORNER_RADIUS_DP = 12f
        const val MAX_CORNER_RADIUS_DP = 40f
        const val DEFAULT_CORNER_RADIUS_DP = 28f

        const val MAX_ITEMS_PER_EXTRA_PAGE = 6
    }
}

/**
 * Serializable app shortcut stored on Floating Dock extra pages (Page 2 & Page 3).
 * Stores ComponentName, Intent URI, and UserHandle serial number independently of Launcher3's Hotseat DB.
 */
@Keep
@Serializable
data class DockShortcutItem(
    val id: String,
    val componentName: String,
    val intentUri: String,
    val userSerialNumber: Long = 0L,
    val label: String = "",
) {
    @Keep
    companion object
}

@Keep
@Serializable
data class DockExtraPagesState(
    val page2: List<DockShortcutItem> = emptyList(),
    val page3: List<DockShortcutItem> = emptyList(),
) {
    fun itemsForPage(pageIndex: Int): List<DockShortcutItem> = when (pageIndex) {
        1 -> page2
        2 -> page3
        else -> emptyList()
    }

    @Keep
    companion object
}

@Keep
@Serializable
data class DockBackupPayload(
    val config: DockStyleConfig = DockStyleConfig(),
    val extraPages: DockExtraPagesState = DockExtraPagesState(),
) {
    @Keep
    companion object
}
