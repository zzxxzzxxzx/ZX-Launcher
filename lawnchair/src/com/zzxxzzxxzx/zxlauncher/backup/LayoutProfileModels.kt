package com.zzxxzzxxzx.zxlauncher.backup

import androidx.annotation.Keep
import kotlinx.serialization.Serializable

@Keep
@Serializable
data class LayoutProfile(
    val id: String,
    val name: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val gridColumns: Int,
    val gridRows: Int,
    val fileName: String,
) {
    @Keep
    companion object
}

@Keep
@Serializable
data class LayoutProfileRegistry(
    val activeProfileId: String? = null,
    val profiles: List<LayoutProfile> = emptyList(),
) {
    @Keep
    companion object
}
