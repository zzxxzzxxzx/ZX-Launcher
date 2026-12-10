package com.zzxxzzxxzx.zxlauncher.ui.accessibility

import android.app.UiModeManager
import android.content.Context
import android.os.Build
import android.provider.Settings
import androidx.annotation.Keep
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

/**
 * Accessibility helpers for High Contrast mode and FontScale adaptation.
 */
@Keep
object AccessibilityUtils {

    private const val SECURE_HIGH_TEXT_CONTRAST_ENABLED = "high_text_contrast_enabled"

    fun isHighContrastEnabled(context: Context): Boolean {
        val highTextContrast = runCatching {
            Settings.Secure.getInt(
                context.contentResolver,
                SECURE_HIGH_TEXT_CONTRAST_ENABLED,
                0,
            ) == 1
        }.getOrDefault(false)
        if (highTextContrast) return true

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val uiContrast = runCatching {
                val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
                (uiModeManager?.contrast ?: 0f) >= 0.5f
            }.getOrDefault(false)
            if (uiContrast) return true
        }
        return false
    }
}

@Composable
fun rememberIsHighContrastEnabled(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        AccessibilityUtils.isHighContrastEnabled(context)
    }
}

@Composable
fun rememberIsLargeFontScale(threshold: Float = 1.25f): Boolean {
    return LocalDensity.current.fontScale >= threshold
}

@Composable
fun highContrastBorderStroke(
    enabled: Boolean = rememberIsHighContrastEnabled(),
    color: Color = MaterialTheme.colorScheme.outline,
): BorderStroke? {
    return if (enabled) BorderStroke(1.5.dp, color) else null
}

@Composable
fun Modifier.highContrastOutline(
    shape: Shape,
    enabled: Boolean = rememberIsHighContrastEnabled(),
    color: Color = MaterialTheme.colorScheme.outline,
): Modifier {
    return if (enabled) {
        this.border(width = 1.5.dp, color = color, shape = shape)
    } else {
        this
    }
}
