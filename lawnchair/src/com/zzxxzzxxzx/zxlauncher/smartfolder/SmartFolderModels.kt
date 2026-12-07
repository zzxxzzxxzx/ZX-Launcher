package com.zzxxzzxxzx.zxlauncher.smartfolder

import androidx.annotation.Keep
import kotlinx.serialization.Serializable

@Keep
@Serializable
enum class SmartFolderMode(val span: Int, val id: String) {
    NORMAL_1X1(span = 1, id = "normal_1x1"),
    EXPANDED_2X2(span = 2, id = "expanded_2x2"),
    EXPANDED_3X3(span = 3, id = "expanded_3x3"),
    ;

    val isExpanded: Boolean
        get() = span > 1

    @Keep
    companion object {
        fun fromId(id: String?): SmartFolderMode {
            return entries.firstOrNull { it.id == id } ?: NORMAL_1X1
        }

        fun fromSpan(spanX: Int, spanY: Int): SmartFolderMode {
            return when {
                spanX >= 3 && spanY >= 3 -> EXPANDED_3X3
                spanX >= 2 && spanY >= 2 -> EXPANDED_2X2
                else -> NORMAL_1X1
            }
        }
    }
}

@Keep
@Serializable
data class SmartFolderBackupState(
    val folderModes: Map<Int, String> = emptyMap(),
) {
    @Keep
    companion object
}

@Keep
data class HomeAutoGroupResult(
    val groupedAppCount: Int,
    val createdFolderCount: Int,
)
