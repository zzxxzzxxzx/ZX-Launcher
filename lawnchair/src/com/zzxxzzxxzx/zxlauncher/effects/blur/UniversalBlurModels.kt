package com.zzxxzzxxzx.zxlauncher.effects.blur

import androidx.annotation.Keep
import kotlinx.serialization.Serializable

/**
 * Context modes for Universal Background Blur & Dimming profiles
 * (used both at runtime and in the Live Settings Preview).
 */
@Keep
@Serializable
enum class BlurContextMode {
    HOME,
    APP_DRAWER,
    FOLDER_VAULT,
    NIGHT_MODE,
}

/**
 * Unified configuration for the Universal Background Blur, Smart Night Dimming,
 * and Adaptive Text Contrast Engine.
 */
@Keep
@Serializable
data class UniversalBlurConfig(
    /** Master switch for Universal Background Blur & Contrast. */
    val enabled: Boolean = false,
    /** Home Screen background blur intensity (0..100%). */
    val homeBlurPercent: Int = 0,
    /** App Drawer automatic background blur intensity (0..100%). */
    val drawerBlurPercent: Int = 55,
    /** Folders & Smart App Vault glassmorphism backdrop blur intensity (0..100%). */
    val folderVaultBlurPercent: Int = 70,
    /** Smart Night Dimming darkness level (0..70%). */
    val nightDimmingPercent: Int = 20,
    /** Automatically apply Smart Night Dimming only when system Dark Mode is active. */
    val autoDimInDarkMode: Boolean = true,
    /** Dynamically switch workspace/drawer/folder text color and soft text scrim for readability. */
    val adaptiveTextContrast: Boolean = true,
) {
    fun clamped(): UniversalBlurConfig = copy(
        homeBlurPercent = homeBlurPercent.coerceIn(0, 100),
        drawerBlurPercent = drawerBlurPercent.coerceIn(0, 100),
        folderVaultBlurPercent = folderVaultBlurPercent.coerceIn(0, 100),
        nightDimmingPercent = nightDimmingPercent.coerceIn(0, MAX_DIMMING_PERCENT),
    )

    companion object {
        const val MAX_DIMMING_PERCENT = 70
        const val MAX_BLUR_RADIUS_DP = 36f
        const val MAX_WINDOW_BLUR_RADIUS_PX = 96
    }
}
