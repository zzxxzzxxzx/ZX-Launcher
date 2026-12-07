package com.zzxxzzxxzx.zxlauncher.backup

import androidx.annotation.Keep
import kotlinx.serialization.Serializable

@Keep
@Serializable
enum class AutoBackupFrequency(
    val intervalMillis: Long,
    val flexMillis: Long,
) {
    DAILY(
        intervalMillis = 24L * 60L * 60L * 1000L,
        flexMillis = 2L * 60L * 60L * 1000L,
    ),
    WEEKLY(
        intervalMillis = 7L * 24L * 60L * 60L * 1000L,
        flexMillis = 6L * 60L * 60L * 1000L,
    ),
}

@Keep
@Serializable
data class AutoBackupConfig(
    val enabled: Boolean = false,
    val frequency: AutoBackupFrequency = AutoBackupFrequency.WEEKLY,
    val lastBackupMillis: Long = 0L,
    val lastBackupFileName: String = "",
    val lastBackupSuccess: Boolean = true,
    val lastBackupError: String = "",
)
