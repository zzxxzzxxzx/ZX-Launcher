package com.zzxxzzxxzx.zxlauncher.tabs

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

/**
 * Defines how newly installed apps are handled when App Drawer Custom Tabs are configured.
 */
@Keep
@Serializable
enum class DrawerTabNewAppBehavior(val id: String) {
    /** Collect newly installed / unassigned apps in the Uncategorized Queue card (default). */
    UNCATEGORIZED_QUEUE("uncategorized_queue"),

    /** Automatically add newly installed apps to a matching existing tab using ApplicationInfo.category. */
    AUTO_ASSIGN("auto_assign"),
    ;

    @Keep
    companion object {
        @Keep
        fun fromId(id: String?): DrawerTabNewAppBehavior =
            entries.firstOrNull { it.id == id } ?: UNCATEGORIZED_QUEUE
    }
}

/**
 * Lightweight, immutable UI model for an app shown in the Uncategorized Apps card.
 */
@Keep
@Immutable
data class UncategorizedAppItem(
    val packageName: String,
    val label: String,
    val suggestedTabId: String? = null,
)
