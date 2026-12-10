package com.zzxxzzxxzx.zxlauncher.webapps

import androidx.annotation.Keep
import kotlinx.serialization.Serializable

@Keep
@Serializable
data class WebAppShortcut(
    val id: String,
    val label: String,
    val url: String,
    val iconPresetId: String = WebAppIconPreset.GLOBE.id,
    val backgroundColorArgb: Long = 0L, // 0L = use system MaterialTheme primary color
    val faviconBase64: String? = null,
    val browserMode: String = BROWSER_MODE_CUSTOM_TABS,
    val browserPackage: String? = null,
    val drawerTabIds: Set<String> = emptySet(),
    val createdAtMillis: Long = System.currentTimeMillis(),
) {
    @Keep
    companion object {
        const val BROWSER_MODE_CUSTOM_TABS = "custom_tabs"
        const val BROWSER_MODE_DEFAULT = "default"
        const val BROWSER_MODE_SPECIFIC = "specific"
    }
}

@Keep
enum class WebAppIconPreset(val id: String) {
    GLOBE("globe"),
    NEWS("news"),
    WORK("work"),
    VIDEO("video"),
    MUSIC("music"),
    SHOPPING("shopping"),
    CHAT("chat"),
    CODE("code"),
    MAIL("mail"),
    BANK("bank"),
    ;

    @Keep
    companion object {
        fun fromId(id: String): WebAppIconPreset = entries.firstOrNull { it.id == id } ?: GLOBE
    }
}

@Keep
data class BrowserAppOption(
    val packageName: String,
    val label: String,
)
