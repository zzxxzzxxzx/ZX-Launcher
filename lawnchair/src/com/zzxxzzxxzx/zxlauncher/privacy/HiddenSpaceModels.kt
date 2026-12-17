package com.zzxxzzxxzx.zxlauncher.privacy

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Keep
enum class HiddenSpaceUnlockResult {
    DENIED,
    REAL_SPACE,
    DECOY_SPACE,
}

@Keep
@Immutable
@Serializable
data class HiddenSpaceConfig(
    val enabled: Boolean = false,
    val hiddenPackages: Set<String> = emptySet(),
    val decoyPackages: Set<String> = emptySet(),
    val accessBySecretCode: Boolean = true,
    val secretCode: String = DEFAULT_SECRET_CODE,
    val accessByEdgeShortcut: Boolean = true,
    val requireBiometric: Boolean = true,
    /** Salted PBKDF2-HMAC-SHA256 digest (or legacy SHA-256) of the Master PIN (empty if not set). */
    val masterPinHash: String = "",
    /** Salted PBKDF2-HMAC-SHA256 digest (or legacy SHA-256) of the Decoy PIN (empty if not set). */
    val decoyPinHash: String = "",
) {
    companion object {
        const val DEFAULT_SECRET_CODE = "#zx"
    }
}
